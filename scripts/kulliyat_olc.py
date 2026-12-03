#!/usr/bin/env python3
"""Görev 7 Ek 1 §2.3–2.4: test külliyatında ölçüm, dev/test ayrımı ve genelleme raporu.

Ölçümler (Kotlin, core/src/jvmTest/.../kulliyat): KulliyatPuanTest (puanlama), KulliyatTempoTest (hizalama ve tempo),
KulliyatOmrTest (OMR ve performans). Her biri <külliyat>/sonuc/<küme>/<ad>.json yazar; bu betik toplar.

Ayrım kuralı: dev kümesinde ayar yapılır, istenildiği kadar koşulur. Test kümesi kilometre taşı birleştirmesinden önce
bir kez koşulur: her koşu (kilometre taşı, commit, tarih, gerekçe, sonuç) docs/olcumler/kulliyat-test-kayitlari.json'a
yazılır; aynı kilometre taşında ikinci koşu --gerekce olmadan reddedilir (çıkış 2), gerekçeyle uyarıyla yapılır.

Rapor: docs/olcumler/g7-genelleme.json: her ölçüt için dev, test, gerçek (docs/olcumler/son.json'daki karşılığı),
genelleme açığı (test − dev), aşırı uyum işareti (yüzde ölçütte kötü yönde > 2 puan, ms ölçütte > %20) ve kabul (✓ yalnız
hem dev'de hem test'te hedef tutuyorsa).

Kullanım (ağır: ölçüm kuyruğundan):
  python3 scripts/kulliyat_olc.py --kume dev                  # dev kümesini ölç (puan, tempo, omr)
  python3 scripts/kulliyat_olc.py --kume test                 # test kümesi: kilometre taşında bir kez
  python3 scripts/kulliyat_olc.py --kume test --gerekce "..." # ikinci koşu (uyarılı)
  python3 scripts/kulliyat_olc.py --rapor                     # yalnız topla ve raporla (ölçüm yok)
"""
import argparse, datetime, json, os, re, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OLCUM = os.path.join(KOK, "docs", "olcumler")
KAYIT = os.path.join(OLCUM, "kulliyat-test-kayitlari.json")
RAPOR = os.path.join(OLCUM, "g7-genelleme.json")
VARSAYILAN_KULLIYAT = os.path.join(KOK, "testdata-ozel", "kulliyat")
TESTLER = {"puan": "KulliyatPuanTest", "tempo": "KulliyatTempoTest", "omr": "KulliyatOmrTest"}

# Ölçüt → (hedef, yön, birim, son.json'daki gerçek karşılığı). Hedefi None olan yalnız raporlanır.
# Hedefler: EK §1.1 seçim kuralı (haksız ≤ %5, yakalama ≥ %99, oktav ≥ %98, değerlendirilemeyen ≤ %10), E2 (kısa
# birimde yakalama ≥ %95), Görev 3–6 DoD'ları (tempo medyan ≤ 60 ms, %95 ≤ 150 ms, kaçırma ≤ %2; yol ≥ %98; yanlış
# güvenilir ≤ %1).
TANIM = {
    "haksiz_ceza": (5, "en_cok", "%", None),
    "haksiz_ceza_en_kotu_parti": (5, "en_cok", "%", "t1_haksiz_en_kotu"),
    "hata_yakalama": (99, "en_az", "%", "hata_yakalama"),
    "oktav_yakalama": (98, "en_az", "%", "oktav_yakalama"),
    "degerlendirilemeyen": (10, "en_cok", "%", "t1_degerlendirilemeyen_en_kotu"),
    "degerlendirilemeyen_hatali": (10, "en_cok", "%", None),
    "kontur_yakalama": (95, "en_az", "%", None),
    "kisa_haksiz": (None, "en_cok", "%", None),
    "sinir_gosterim": (None, "en_az", "%", "sinir_gosterim"),
    "arkaplan_haksiz_ceza": (5, "en_cok", "%", None),
    "arkaplan_hata_yakalama": (99, "en_az", "%", None),
    "arkaplan_oktav_yakalama": (98, "en_az", "%", None),
    "arkaplan_degerlendirilemeyen": (10, "en_cok", "%", None),
    "tempo_tek_medyan": (60, "en_cok", "ms", "tempo_tek_medyan"),
    "tempo_tek_p95": (150, "en_cok", "ms", "tempo_tek_p95"),
    "tempo_tek_kacirma": (2, "en_cok", "%", "tempo_tek_kacirma"),
    "tempo_tutti_medyan": (60, "en_cok", "ms", "tempo_tutti_medyan"),
    "tempo_tutti_p95": (150, "en_cok", "ms", "tempo_tutti_p95"),
    "tempo_tutti_kacirma": (2, "en_cok", "%", "tempo_tutti_kacirma"),
    "yol_ortusme": (None, "en_az", "%", None),
    "yol_ortusme_en_dusuk": (98, "en_az", "%", "yol_ortusme_en_dusuk"),
    "hizalama_guveni_yanlis_guvenilir": (1, "en_cok", "%", "hizalama_guveni_yanlis_guvenilir"),
    "hizalama_guveni_kapsama": (None, "en_az", "%", "hizalama_guveni_kapsama"),
    "omr_nota_dogrulugu": (None, "en_az", "%", None),
    "omr_parti_esleme": (None, "en_az", "%", None),
    "omr_piyano_ayrimi": (None, "en_az", "%", None),
    "omr_form": (None, "en_az", "%", "form_isaret"),
    "omr_bag_ayni": (None, "en_az", "%", None),
    "omr_tempo_isareti": (None, "en_az", "%", None),
    "omr_okunamayan": (None, "en_cok", "%", None),
    "omr_sayfa_sure_medyan": (None, "en_cok", "ms", None),
    "omr_bellek_tepe": (None, "en_cok", "MB", None),
}


def kilometre_tasi(gradle_metni):
    m = re.search(r'versionName\s*=\s*"(\d+)\.(\d+)', gradle_metni)
    return f"v{m.group(1)}.{m.group(2)}" if m else "v?"


def test_izni(kayitlar, kt, gerekce):
    """(izin, mesaj). Aynı kilometre taşında önceki test koşusu varsa gerekçe ister."""
    onceki = [k for k in kayitlar if k.get("kilometre_tasi") == kt]
    if not onceki:
        return True, f"{kt}: test kümesinin ilk koşusu"
    ilk = onceki[0]
    if not gerekce:
        return False, (f"{kt} kilometre taşında test kümesi zaten koşuldu ({ilk.get('tarih')}, commit {ilk.get('commit')}). "
                       "Test sonucuna bakarak ayar yapılmaz (GOREV-7-EK1 §2.3). Yeniden koşmak için gerekçe yaz: --gerekce \"...\"")
    return True, f"UYARI: {kt} kilometre taşında {len(onceki) + 1}. test koşusu. Gerekçe: {gerekce}"


def test_kaydet(kayitlar, kt, commit, gerekce, sonuc):
    kayitlar.append({"kilometre_tasi": kt, "commit": commit, "tarih": datetime.datetime.now().isoformat(timespec="seconds"),
                     "gerekce": gerekce, "sira": sum(1 for k in kayitlar if k.get("kilometre_tasi") == kt) + 1, "sonuc": sonuc})
    return kayitlar


def topla(kulliyat, kume):
    """sonuc/<küme>/*.json → {ölçüt: değer}."""
    d = os.path.join(kulliyat, "sonuc", kume)
    out = {}
    if not os.path.isdir(d):
        return out
    for f in sorted(os.listdir(d)):
        if f.endswith(".json"):
            with open(os.path.join(d, f), encoding="utf-8") as h:
                veri = json.load(h)
            for k, v in (veri.get("olcutler") or {}).items():
                if isinstance(v, dict) and isinstance(v.get("deger"), (int, float)):
                    out[k] = v["deger"]
    return out


def _tutar(deger, hedef, yon):
    if hedef is None or deger is None:
        return None
    return deger <= hedef if yon == "en_cok" else deger >= hedef


def genelleme(dev, test, gercek=None):
    satirlar = []
    for ad in sorted(set(dev) | set(test), key=lambda k: (list(TANIM).index(k) if k in TANIM else 999, k)):
        hedef, yon, birim, gk = TANIM.get(ad, (None, "en_cok" if ad.endswith(("ms", "_sure_medyan", "_p95")) else "en_az", "%", None))
        d, t = dev.get(ad), test.get(ad)
        acik = None if d is None or t is None else t - d
        kotu = None if acik is None else (acik if yon == "en_cok" else -acik)
        if kotu is None:
            asiri = None
        elif birim == "%":
            asiri = kotu > 2.0
        else:
            asiri = d not in (0, None) and kotu / abs(d) > 0.20
        kd, kt_ = _tutar(d, hedef, yon), _tutar(t, hedef, yon)
        satirlar.append({"olcut": ad, "birim": birim, "hedef": hedef, "yon": yon, "dev": d, "test": t,
                         "gercek": (gercek or {}).get(gk) if gk else None, "acik": acik, "asiri_uyum": asiri,
                         "kabul": None if kd is None or kt_ is None else (kd and kt_)})
    return satirlar


def _gercek():
    p = os.path.join(OLCUM, "son.json")
    if not os.path.exists(p):
        return {}
    o = json.load(open(p, encoding="utf-8"))
    o = o.get("olcutler", o)
    return {k: v.get("deger") for k, v in o.items() if isinstance(v, dict)}


def _git(*a):
    return subprocess.run(["git", *a], cwd=KOK, capture_output=True, text=True).stdout.strip()


def calistir(kulliyat, kume, olcutler):
    env = dict(os.environ, KULLIYAT="1", KULLIYAT_KUME=kume, KULLIYAT_DIZIN=os.path.abspath(kulliyat))
    args = [os.path.join(KOK, "gradlew"), ":core:jvmTest", "--rerun"]
    for o in olcutler:
        args += ["--tests", f"com.notauyumu.core.kulliyat.{TESTLER[o]}"]
    r = subprocess.run(args, cwd=KOK, env=env)
    return r.returncode


def _tablo(satirlar):
    def f(x):
        return "—" if x is None else (f"{x:.1f}" if isinstance(x, float) else str(x))
    out = ["| Ölçüt | Hedef | Dev | Test | Gerçek | Açık (test − dev) | Aşırı uyum | Kabul |", "|---|---|---|---|---|---|---|---|"]
    for s in satirlar:
        h = "—" if s["hedef"] is None else ("≤ " if s["yon"] == "en_cok" else "≥ ") + f"{s['hedef']} {s['birim']}"
        out.append(f"| {s['olcut']} | {h} | {f(s['dev'])} | {f(s['test'])} | {f(s['gercek'])} | {f(s['acik'])} | "
                   f"{'⚠' if s['asiri_uyum'] else ('—' if s['asiri_uyum'] is None else 'yok')} | "
                   f"{'✓' if s['kabul'] else ('—' if s['kabul'] is None else '✗')} |")
    return "\n".join(out)


def rapor(kulliyat):
    dev, test = topla(kulliyat, "dev"), topla(kulliyat, "test")
    satirlar = genelleme(dev, test, _gercek())
    manifest = os.path.join(kulliyat, "manifest.json")
    m = json.load(open(manifest, encoding="utf-8")) if os.path.exists(manifest) else {}
    os.makedirs(OLCUM, exist_ok=True)
    with open(RAPOR, "w", encoding="utf-8") as f:
        json.dump({"_aciklama": "GOREV-7-EK1 §2: dev/test genelleme raporu (scripts/kulliyat_olc.py)", "kulliyat": m.get("sayilar"),
                   "kulliyat_icerik_ozeti": m.get("icerik_ozeti"), "satirlar": satirlar}, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(_tablo(satirlar))
    return satirlar


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--kume", choices=["dev", "test"])
    a.add_argument("--kulliyat", default=VARSAYILAN_KULLIYAT)
    a.add_argument("--olcut", default="puan,tempo,omr", help="virgülle: puan, tempo, omr")
    a.add_argument("--gerekce", help="aynı kilometre taşında ikinci test koşusunun gerekçesi")
    a.add_argument("--rapor", action="store_true", help="ölçmeden topla ve raporla")
    g = a.parse_args()
    if g.rapor or not g.kume:
        rapor(g.kulliyat)
        return
    olcutler = [x.strip() for x in g.olcut.split(",") if x.strip()]
    if g.kume == "test":
        kt = kilometre_tasi(open(os.path.join(KOK, "app", "build.gradle.kts"), encoding="utf-8").read())
        kayitlar = json.load(open(KAYIT, encoding="utf-8")) if os.path.exists(KAYIT) else []
        izin, mesaj = test_izni(kayitlar, kt, g.gerekce)
        print(mesaj, file=sys.stderr)
        if not izin:
            sys.exit(2)
    kod = calistir(g.kulliyat, g.kume, olcutler)
    sonuc = topla(g.kulliyat, g.kume)
    if g.kume == "test":
        commit = _git("rev-parse", "--short", "HEAD") + ("-kirli" if _git("status", "--porcelain", "--untracked-files=no") else "")
        test_kaydet(kayitlar, kt, commit, g.gerekce, {k: round(v, 3) for k, v in sonuc.items()})
        with open(KAYIT, "w", encoding="utf-8") as f:
            json.dump(kayitlar, f, ensure_ascii=False, indent=1)
            f.write("\n")
    rapor(g.kulliyat)
    sys.exit(kod)


if __name__ == "__main__":
    main()
