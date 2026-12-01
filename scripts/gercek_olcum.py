"""Gerçek koro eserleriyle ölçüm (yerel; telifli dosyalar git'e girmez).

    python scripts/gercek_olcum.py --etiket "başlangıç" [--eser jentends_le_moulin,...] [--sayfa 4]

1. testdata-ozel/*.pdf sayfalarını Android'deki gibi 1920 piksel genişlikte gri görüntüye çevirir
   (testdata-ozel/cikti/sayfalar/<eser>/).
2. Uygulamanın OMR hattını çalıştırır (Gradle: GercekOlcumTest).
3. testdata-ozel/dogru/<kısa ad>.txt varsa karşılaştırır:
   - koro doğruluğu: her doğru parti için okunan ses partileri arasından en benzeyeninin perde dizisi
     benzerliği (2·LCS/(|a|+|b|)), doğru notanın kapsadığı ölçülerle sınırlı;
   - piyanonun ses partisi sanılması: doğru notada karşılığı olmayan (benzerlik < 0,5) okunan ses partisi sayısı;
   - parti eşleme: doğru parti ölçü ölçü, okunan karşılığında en çok kendi notasına mı benziyor.
4. Sonuçları docs/gercek-test-gecmisi.json'a ekler ve docs/GERCEK-TEST-SONUCLARI.md tablosunu yeniden yazar.
   Repoya yalnızca sayılar ve dosya adları girer.
"""
import argparse, datetime, json, os, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OZEL = os.path.join(KOK, "testdata-ozel")
CIKTI = os.path.join(OZEL, "cikti")
SAYFALAR = os.path.join(CIKTI, "sayfalar")
GECMIS = os.path.join(KOK, "docs", "gercek-test-gecmisi.json")
RAPOR = os.path.join(KOK, "docs", "GERCEK-TEST-SONUCLARI.md")
sys.path.insert(0, os.path.join(KOK, "scripts"))
import dogru_nota  # noqa: E402

# PDF dosya adı → doğru nota dosyası (kısa ad) ve tür
ESERLER = {
    "jentends_le_moulin": ("jentends", "piyanolu"),
    "10.s_n_f_c_ok_sesli_koro_10": ("kirlara_dogru", "koro"),
    "Viva-La-Vida": ("viva_la_vida", "piyanolu"),
    "Bisiklet_SSATB": ("bisiklet", "koro"),
    "Derik_Sac__n_O_rmezler_Acapella": ("derik", "koro"),
    "Hat_rla_Ey_Peri_-_O_zcan_So_nmez_1": ("hatirla_ey_peri", "koro"),
    "k_z_lc_klar_oldu_mu_1": ("kizilciklar", "koro"),
    "Brahms_Werke_Band_20_Breitkopf_JB_104_Op_52_filter": ("brahms_op52", "piyanolu"),
    "Jennifer-Lucy-Cook-Time": ("time", "piyanolu"),
    "Ad_Astra_2_1": ("ad_astra", "piyanolu"),
}


def sayfalari_hazirla(ad, en_fazla):
    import pymupdf
    hedef = os.path.join(SAYFALAR, ad)
    pdf = os.path.join(OZEL, ad + ".pdf")
    os.makedirs(hedef, exist_ok=True)
    d = pymupdf.open(pdf)
    n = min(d.page_count, en_fazla) if en_fazla else d.page_count
    mevcut = sorted(f for f in os.listdir(hedef) if f.endswith(".png"))
    if len(mevcut) == n:
        return n
    for f in mevcut:
        os.remove(os.path.join(hedef, f))
    for i in range(n):
        p = d[i]
        z = 1920 / p.rect.width
        pix = p.get_pixmap(matrix=pymupdf.Matrix(z, z), colorspace=pymupdf.csGRAY, alpha=False)
        pix.save(os.path.join(hedef, f"sayfa-{i + 1:02d}.png"))
    return n


def lcs(a, b):
    prev = [0] * (len(b) + 1)
    for x in a:
        cur = [0]
        for j, y in enumerate(b):
            cur.append(prev[j] + 1 if x == y else max(prev[j + 1], cur[-1]))
        prev = cur
    return prev[-1]


def benzer(a, b):
    return 2.0 * lcs(a, b) / max(1, len(a) + len(b))


def karsilastir(okunan, dogru_yolu):
    meta, parts = dogru_nota.parse(dogru_yolu)
    aralik = dogru_nota.olcu_araligi(meta)
    seqs = dogru_nota.pitch_sequences(parts)
    araliklar = aralik if aralik else [(1, 10**6)]

    def kes(notalar):
        return [(m, p) for m, p in notalar if any(a <= m <= b for a, b in araliklar)]

    ses = [l for l in okunan.get("partiler", []) if l["rol"] == "ses"]
    eslik = [l for l in okunan.get("partiler", []) if l["rol"] != "ses"]
    okunan_seq = {l["id"]: kes([tuple(x) for x in l["notalar"]]) for l in ses}
    dogru_seq = {p: [(m, x) for m, x, emin in s if emin] for p, s in seqs.items()}

    sonuc, eslesen = {}, {}
    for p, ts in dogru_seq.items():
        en = max(((benzer([x for _, x in ts], [x for _, x in os_]), lid) for lid, os_ in okunan_seq.items()), default=(0.0, None))
        sonuc[p] = round(en[0], 3)
        eslesen[p] = en[1]
    # Karşılığı olmayan (piyano ya da fazladan) ses partileri
    fazla = 0
    for lid, os_ in okunan_seq.items():
        if not os_:
            continue
        en = max((benzer([x for _, x in os_], [x for _, x in ts]) for ts in dogru_seq.values()), default=0.0)
        if en < 0.5:
            fazla += 1
    # Parti eşleme: ölçü ölçü
    dogru_olcu, toplam_olcu = 0, 0
    for p, ts in dogru_seq.items():
        lid = eslesen[p]
        if lid is None:
            continue
        olculer = sorted({m for m, _ in ts})
        for m in olculer:
            hedef = [x for mm, x in ts if mm == m]
            oku = [x for mm, x in okunan_seq[lid] if mm == m]
            if not hedef:
                continue
            toplam_olcu += 1
            kendi = benzer(oku, hedef)
            baska = max((benzer(oku, [x for mm, x in dogru_seq[q] if mm == m]) for q in dogru_seq if q != p), default=0.0)
            if kendi > 0 and kendi >= baska:
                dogru_olcu += 1
    ort = round(sum(sonuc.values()) / max(1, len(sonuc)), 3)
    return {
        "koro_dogruluk": ort,
        "partiler": sonuc,
        "fazla_ses_partisi": fazla,
        "eslik_partisi": len(eslik),
        "parti_esleme": round(dogru_olcu / max(1, toplam_olcu), 3),
        "aralik": ",".join(f"{a}-{b}" for a, b in araliklar) if aralik else "tümü",
    }


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--etiket", required=True)
    ap.add_argument("--eser", default="")
    ap.add_argument("--sayfa", type=int, default=0, help="eser başına en fazla sayfa (0: hepsi)")
    ap.add_argument("--okuma-yok", action="store_true", help="OMR'yi çalıştırma, var olan çıktıyı karşılaştır")
    args = ap.parse_args()
    secili = [e for e in ESERLER if not args.eser or e in args.eser.split(",")]
    sayfa_sayisi = {e: sayfalari_hazirla(e, args.sayfa) for e in secili}
    if not args.okuma_yok:
        env = dict(os.environ, GERCEK_DIR=SAYFALAR, GERCEK_ESER=",".join(secili))
        r = subprocess.run([os.path.join(KOK, "gradlew"), "--no-daemon", "-q", ":core:jvmTest", "--tests", "*GercekOlcumTest*", "--rerun"],
                           cwd=KOK, env=env, capture_output=True, text=True)
        if r.returncode != 0:
            print(r.stdout[-3000:], r.stderr[-3000:])
            sys.exit(1)
    kayit = {"tarih": datetime.datetime.now().strftime("%Y-%m-%d %H:%M"), "etiket": args.etiket, "eserler": {}}
    for e in secili:
        yol = os.path.join(SAYFALAR, "cikti", e + ".json")
        if not os.path.exists(yol):
            continue
        ok = json.load(open(yol, encoding="utf-8"))
        satir = {
            "tur": ESERLER[e][1], "sayfa": sayfa_sayisi[e], "sure_sayfa": round(ok.get("sure", 0) / max(1, sayfa_sayisi[e]), 1),
            "hata": ok.get("hata"), "ses_partisi": sum(1 for l in ok.get("partiler", []) if l["rol"] == "ses"),
            "eslik_partisi": sum(1 for l in ok.get("partiler", []) if l["rol"] != "ses"), "olcu": ok.get("olcuSayisi"),
        }
        dogru = os.path.join(OZEL, "dogru", ESERLER[e][0] + ".txt")
        if os.path.exists(dogru) and not ok.get("hata"):
            satir.update(karsilastir(ok, dogru))
        kayit["eserler"][e] = satir
        print(e, json.dumps(satir, ensure_ascii=False))
    gecmis = json.load(open(GECMIS, encoding="utf-8")) if os.path.exists(GECMIS) else []
    gecmis.append(kayit)
    json.dump(gecmis, open(GECMIS, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    rapor_yaz(gecmis)


def yuzde(x):
    return "—" if x is None else f"%{x * 100:.1f}"


def rapor_yaz(gecmis):
    L = ["# Gerçek eserlerle test sonuçları", "",
         "Bu dosya `scripts/gercek_olcum.py` tarafından yazılır. Eserler telifli olduğu için repoda yalnızca **sayılar ve dosya adları** bulunur; "
         "PDF'ler, doğru notalar ve okunan çıktılar `testdata-ozel/` altında, git dışındadır.", "",
         "**Ölçütler:** *Koro doğruluğu*: doğru notası hazırlanmış ölçülerde, her koro partisinin perde dizisi benzerliği (2·LCS/(|a|+|b|)), elle düzeltmeden önce. "
         "*Fazla ses partisi*: doğru notada karşılığı olmayan okunan ses partisi (piyano ya da bölünmüş porte); hedef 0. "
         "*Parti eşleme*: doğru partinin ölçülerinden kaçında okunan karşılığı en çok o partinin notalarına benziyor; hedef %100.", ""]
    son = gecmis[-1]
    L += [f"## Son ölçüm: {son['etiket']} ({son['tarih']})", "",
          "| Eser | Tür | Sayfa | Doğru nota | Koro doğruluğu | Partiler | Fazla ses partisi | Eşlik partisi | Parti eşleme | Sayfa başı süre |",
          "|---|---|---|---|---|---|---|---|---|---|"]
    for e, s in son["eserler"].items():
        if s.get("hata"):
            L.append(f"| {e} | {s['tur']} | {s['sayfa']} | — | okunamadı: {s['hata'][:60]} | | | | | {s['sure_sayfa']} sn |")
            continue
        parts = ", ".join(f"{k} {v * 100:.0f}" for k, v in s.get("partiler", {}).items()) or f"{s['ses_partisi']} ses partisi okundu"
        L.append(f"| {e} | {s['tur']} | {s['sayfa']} | {s.get('aralik', 'yok')} | {yuzde(s.get('koro_dogruluk'))} | {parts} | "
                 f"{s.get('fazla_ses_partisi', '—')} | {s.get('eslik_partisi', 0)} | {yuzde(s.get('parti_esleme'))} | {s['sure_sayfa']} sn |")
    L += ["", "## Geçmiş (önce / sonra)", "", "| Tarih | Ölçüm | Eser | Koro doğruluğu | Fazla ses partisi | Parti eşleme |", "|---|---|---|---|---|---|"]
    for k in gecmis:
        for e, s in k["eserler"].items():
            if "koro_dogruluk" in s:
                L.append(f"| {k['tarih']} | {k['etiket']} | {e} | {yuzde(s['koro_dogruluk'])} | {s['fazla_ses_partisi']} | {yuzde(s['parti_esleme'])} |")
    L += ses_envanteri()
    L += kayitla_olcumler()
    open(RAPOR, "w", encoding="utf-8").write("\n".join(L) + "\n")


def kayitla_olcumler():
    """Ek görev 3 §2a–b: kayıtlı eserlerde eserin tamamında kayıtla uyum ve elle düzeltme yükü (scripts/ses_olcum.py)."""
    import ses_olcum
    r = ses_olcum.olc(ESERLER)
    if not r:
        return []
    L = ["", "## Kayıtla ölçümler (Ek görev 3 §2)", "",
         "**a) Eserin tamamında kayıtla uyum.** Partinin bulunduğu kayıtlarda duyulmayan (düzeltme ekranında kırmızı) nota oranı; "
         "doğru notası olmayan ölçüler dâhil, kaydın kapsadığı bütün notalar. Partinin yalnız başka partilerin çalışma kaydında arkada "
         "duyulduğu durumlarda (ör. Bisiklet tenor) oran yüksek çıkar; bu OMR hatası değildir. Kızılcıklar'da kırmızı notaların hepsi "
         "sayfada tek tek incelendi: nota sayfayla aynı, kayıtta farklı söylenmiş ya da zayıf duyuluyor (OMR hatası yok). Bisiklet 17–32'de "
         "kırmızı işaretlenen iki nota gerçek OMR hatasıydı (31. ölçü MS ve A: bağla uzayan natürel nota diyezli okundu).", "",
         "| Eser | Kayıt sayısı | Parti: duyulmayan oran (kapsanan nota) |", "|---|---|---|"]
    for e, x in r.items():
        u = ", ".join(f"{p} %{o * 100:.1f} ({n})" for p, (o, n) in x["uyum"].items())
        L.append(f"| {e} | {len(x['kayitlar'])} | {u} |")
    L += ["", "**b) Elle düzeltme yükü.** \"Eser Hazırla\" akışı başsız: PDF → OMR → kayıtla eşleme → öneriler. Doğru notanın "
          "kapsadığı ölçülerde okunan her nota doğru notayla karşılaştırılır. *Tek dokunuş*: uygulamanın önerisi doğru perde; "
          "*otomatik*: kayıt bütün partiyi oktav kaydırarak düzeltti; *elle*: öneri yok/yanlış, eksik ya da fazla nota. Hedef: elle ≤ %1.", "",
         "| Eser | Doğru nota ölçüleri | Nota | Doğru okunan | Tek dokunuş | Otomatik | Elle | Elle oranı |", "|---|---|---|---|---|---|---|---|"]
    for e, x in r.items():
        y = x.get("yuk")
        if not y:
            continue
        L.append(f"| {e} | {y['aralik']} | {y['toplam']} | {y['dogru']} | {y['tek_dokunus']} | {y['otomatik']} | {y['elle']} | %{100 * y['elle'] / max(1, y['toplam']):.2f} |")
    return L


def ses_envanteri():
    """Ek görev 3 §1.4: gerçek çalışma kayıtlarının envanteri (docs/ses-envanteri.json; scripts/ses_envanteri.py --analiz)."""
    yol = os.path.join(KOK, "docs", "ses-envanteri.json")
    if not os.path.exists(yol):
        return []
    L = ["", "## Ses envanteri", "",
         "Kayıtlar `testdata-ozel/ses/` altında, git dışında. Eşleştirme dosya adına değil içeriğe göre: her kayıt bütün eserlerle "
         "(bütün partiler, yalnız sesler, tek parti ve parti çiftleri) eşlenir, en düşük maliyetli eser seçilir. *Maliyet*: 0 tam uyum; "
         "parantezde ikinci en iyi eser. *Notada olmayan ses*: kayıtta duyulup o anda notadaki hiçbir partinin açıklamadığı seslerin payı; "
         "%12 ve üstü başka bir düzenleme olabileceğini gösterir. *Ölçü yolu*: kaydın notada izlediği ölçüler (tekrarlar dâhil).", "",
         "| Kayıt | Süre | Örnekleme | Eser | Maliyet (ikinci) | Tür | Partiler | Ton farkı | Ölçü yolu | Tempo (♩/dk) | Tempo değişimleri | Notada olmayan ses |",
         "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    for k in json.load(open(yol))["kayitlar"]:
        ton = "aynı" if not k.get("yarimSes") else f"{k['yarimSes']:+d} yarım ses"
        deg = "; ".join(f"{d['bas']}–{d['bit']} {d['tur']} ×{d['oran']:.2f}" for d in (k.get("tempoDegisimleri") or [])[:4])
        if len(k.get("tempoDegisimleri") or []) > 4:
            deg += f"; +{len(k['tempoDegisimleri']) - 4}"
        L.append(f"| {k['kayit']} | {k['sure']:.0f} sn | {k['ornekleme']} Hz, {k['kanal']} kanal | {k['eser']} | {k['maliyet']:.3f} ({k['ikinciMaliyet']:.3f}) | "
                 f"{k['tur']} | {', '.join(k.get('partiler') or [])} | {ton} | {k.get('yol', '')} | {k['tempo']:.0f} | {deg or '—'} | %{k['aciklanmayan'] * 100:.0f} |")
    return L


if __name__ == "__main__":
    main()
