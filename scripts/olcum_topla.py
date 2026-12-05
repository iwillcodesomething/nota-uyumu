#!/usr/bin/env python3
"""Görev 3 EK §1.1: bütün gerçek ölçümleri tek dosyada topla, önceki en iyiyle karşılaştır.

Girdi: testdata-ozel/cikti/{form-okuma,ses-analiz,tempo-gercek,puan-gercek,hoparlor-gercek,guven}.json
       (yerel testlerin çıktıları; yalnız sayılar ve dosya adları içerir).
Çıktı: docs/olcumler/son.json (repoya girer: yalnız sayılar ve dosya adları).
En iyi: docs/olcumler/en-iyi.json. Bir ölçüt en iyiden toleransın ötesinde kötüleşirse çıkış kodu 1 ve hangi
ölçütün gerilediği yazılır. --en-iyiyi-guncelle verilirse iyileşen ölçütler en-iyi.json'a yazılır.

Her ölçüt: {"deger", "hedef", "yon": "en_az"|"en_cok", "birim", "tolerans", "dod"}.
  yon "en_az": değer en az hedef olmalı (büyük iyi); "en_cok": değer en çok hedef olmalı (küçük iyi).
"""
import argparse, datetime, json, math, os, subprocess, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.environ.get("SES_CIKTI") or os.path.join(KOK, "testdata-ozel", "cikti")
OLCUM = os.path.join(KOK, "docs", "olcumler")


def oku(ad):
    p = os.path.join(CIKTI, ad)
    if not os.path.exists(p):
        return None
    with open(p, encoding="utf-8") as f:
        return json.load(f)


def olcut(deger, hedef, yon, birim, tolerans, dod, **ek):
    d = {"deger": deger, "hedef": hedef, "yon": yon, "birim": birim, "tolerans": tolerans, "dod": dod}
    d.update(ek)
    return d


def topla():
    o = {}
    f = oku("form-okuma.json")
    # K-073: bilerek bozulmuş işaret taşıyan telifsiz sentetik eserler (FormDuzeltmeTest girdisi, K-071) gerçek eser okuma
    # doğruluğuna katılmaz; ölçüt tanımı (gerçek eserlerde form işareti okuma) aynı kalır.
    if f and f.get("eserler"):
        gercek = [e for e in f["eserler"] if not str(e.get("eser", "")).startswith("sentetik_")]
        if len(gercek) < len(f["eserler"]):
            f = dict(f, dogru=sum(e["dogruOkunan"] for e in gercek), toplam=sum(e["isaret"] for e in gercek),
                     fazla=sum(e["fazla"] for e in gercek))
    if f and f.get("toplam"):
        o["form_isaret"] = olcut(round(100.0 * f["dogru"] / f["toplam"], 1), 95, "en_az", "%", 0.0, "1",
                                 ayrinti=f"{f['dogru']}/{f['toplam']}, fazla {f['fazla']}")
        o["form_fazla"] = olcut(f["fazla"], 0, "en_cok", "işaret", 0, "1")
    s = oku("ses-analiz.json")
    if s:
        yol = {k["kayit"]: k["yolOrtusme"] for k in s["kayitlar"] if "yolOrtusme" in k}
        if yol:
            o["yol_ortusme_en_dusuk"] = olcut(round(100 * min(yol.values()), 1), 98, "en_az", "%", 0.5, "2",
                                              kayitlar={k: round(100 * v, 1) for k, v in yol.items()}, kayit_sayisi=len(yol),
                                              karar=None if len(yol) >= 10 else f"belirsiz: {len(yol)}/10 kayıtta doğru yol var")
        # DoD 6 (EK §2.2): J'entends kayıtlarında ardışık ölçüler arası > ×1,4 tempo sıçraması (KayitAnalizi.tempoSicramalari)
        js = {k["kayit"]: k["tempoSicrama"] for k in s["kayitlar"] if k.get("eser") == "jentends_le_moulin" and "tempoSicrama" in k}
        if js:
            o["jentends_tempo_sicrama"] = olcut(sum(js.values()), 0, "en_cok", "sıçrama", 0, "6", kayitlar=js)
            o["jentends_oktav_ikizi"] = olcut(sum(1 for k in s["kayitlar"] if k.get("eser") == "jentends_le_moulin" and k.get("ikizler")),
                                              1, "en_az", "kayıt", 0, "6",
                                              karar="soprano-tenor kaydında bir oktav aşağıda ses bulunamadı (PROGRESS Aktif iş)")
        # G5 T7: bütün kayıtlarda ardışık ölçüler arası > ×1,4 tempo sıçraması. "tum": ham sayı (ürünün uyarısı);
        # "isaretsiz": notada gözle doğrulanmış tempo işaretli ölçülere (docs/olcumler/tempo-isaretleri.json; OMR okumuyor)
        # değmeyenler — KayitAnalizi.tempoSicramalari'nın kuralı, işaretler okunabilseydi uygulanacak olan.
        ts = {k["kayit"]: k for k in s["kayitlar"] if "tempoSicrama" in k}
        if ts:
            isaret = (oku_docs("tempo-isaretleri.json") or {}).get("eserler", {})

            def isaretli(k, cift):
                a, b = cift.split(" ")[0].split("→")
                ms = isaret.get(k.get("eser"), {})
                serbest = set(ms) | {str(int(x) + 1) for x in ms if x.isdigit()}
                return a in serbest or b in serbest
            kalan = {ad: [c for c in k.get("tempoSicramalari", []) if not isaretli(k, c)] for ad, k in ts.items()}
            o["tempo_sicrama_tum"] = olcut(sum(k["tempoSicrama"] for k in ts.values()), 0, "en_cok", "sıçrama", 0, "T7",
                                           kayitlar={ad: k["tempoSicrama"] for ad, k in ts.items()}, rapor=True)
            o["tempo_sicrama_isaretsiz"] = olcut(sum(len(v) for v in kalan.values()), 0, "en_cok", "sıçrama", 0, "T7",
                                                 kayitlar={ad: v for ad, v in kalan.items() if v})
            # G6 T7: hakemin sınıflaması (testdata-ozel/hakem/tempo-sicrama.json, git dışı). Ölçüt yalnız "hizalama hatası"
            # sınıfını sayar; hakemin hiç görmediği (yeni) sıçrama da temkinle hizalama hatası sayılır. Gerçek müzikal değişim
            # ve notada olmayan bölüm ayrı anahtarlarla raporlanır.
            hk = hakem_sicrama()
            if hk is not None:
                sinif = {"hizalama": {}, "muzikal": {}, "notada_yok": {}}
                for ad, k in ts.items():
                    for c in k.get("tempoSicramalari", []):
                        s = (hk.get(ad) or {}).get(c.split(" ")[0], {}).get("sinif", "hizalama")
                        sinif.setdefault(s, {}).setdefault(ad, []).append(c)
                say = {s: sum(len(v) for v in d.values()) for s, d in sinif.items()}
                o["tempo_sicrama_hizalama_hatasi"] = olcut(say["hizalama"], 0, "en_cok", "sıçrama", 0, "G6-T7", kayitlar=sinif["hizalama"],
                                                          siniflanmamis=sum(1 for ad, k in ts.items() for c in k.get("tempoSicramalari", [])
                                                                            if c.split(" ")[0] not in (hk.get(ad) or {})))
                o["tempo_sicrama_muzikal"] = olcut(say["muzikal"], 0, "en_cok", "sıçrama", 0, "G6-T7", kayitlar=sinif["muzikal"], rapor=True)
                o["tempo_sicrama_notada_yok"] = olcut(say["notada_yok"], 0, "en_cok", "sıçrama", 0, "G6-T7", kayitlar=sinif["notada_yok"], rapor=True)
    p = oku("puan-gercek.json")
    if p:
        for k in p["kayitlar"]:
            ad = k["kayit"]
            deger = k.get("puanDogrulanmis", k["puan"])
            o[f"puan:{ad}"] = olcut(round(deger, 1), 95, "en_az", "puan", 1.0, "3",
                                    dogrulanmis="puanDogrulanmis" in k, nota=k.get("nota"))
        # Görev 5 T1: arka planlı kayıtlar (Kızılcıklar) ve temiz kayıt (Bisiklet) ayrı
        arka = [k for k in p["kayitlar"] if k.get("eser") != "Bisiklet_SSATB"]
        temiz = [k for k in p["kayitlar"] if k.get("eser") == "Bisiklet_SSATB"]
        if any("belirsizlikStd" in k for k in arka):
            o["t1_std_en_kotu"] = olcut(round(max(k["belirsizlikStd"] for k in arka if "belirsizlikStd" in k), 1), 15, "en_cok", "c", 1.0, "G5-T1",
                                        kayitlar={k["kayit"]: k.get("belirsizlikStd") for k in arka})
        if any(k.get("belirsizlikKucukStd") is not None for k in arka):  # Görev 6 T1: ±40/±60 c pencerede
            o["t1_std_kucuk_en_kotu"] = olcut(round(max(k["belirsizlikKucukStd"] for k in arka if k.get("belirsizlikKucukStd") is not None), 1), 15, "en_cok", "c", 1.0, "G6-T1",
                                              kayitlar={k["kayit"]: k.get("belirsizlikKucukStd") for k in arka})
        if any("haksizCeza" in k for k in arka):
            o["t1_haksiz_en_kotu"] = olcut(round(100 * max(k["haksizCeza"] for k in arka if "haksizCeza" in k), 1), 5, "en_cok", "%", 0.5, "G5-T1",
                                           kayitlar={k["kayit"]: round(100 * k["haksizCeza"], 1) for k in arka if "haksizCeza" in k})
        if any("degerlendirilemeyen" in k for k in p["kayitlar"]):
            o["t1_degerlendirilemeyen_en_kotu"] = olcut(round(100 * max(k["degerlendirilemeyen"] for k in p["kayitlar"] if "degerlendirilemeyen" in k), 1), 20, "en_cok", "%", 1.0, "G5-T1")
        if any("degerlendirilemeyen" in k for k in p["kayitlar"]):  # Görev 7: hedef ≤ %10 (A1/A2)
            o["degerlendirilemeyen_en_kotu"] = olcut(round(100 * max(k["degerlendirilemeyen"] for k in p["kayitlar"] if "degerlendirilemeyen" in k), 1), 10, "en_cok", "%", 1.0, "G7-A1",
                                                     kayitlar={k["kayit"]: round(100 * k["degerlendirilemeyen"], 1) for k in p["kayitlar"] if "degerlendirilemeyen" in k})
        if p.get("hataDegerlendirilemeyen"):  # Görev 7 A2: hata eklenen birimlerde değerlendirilemeyen (≤ %10)
            e, d = p["hataDegerlendirilemeyen"]
            o["hata_degerlendirilemeyen"] = olcut(round(100.0 * d / max(1, e), 1), 10, "en_cok", "%", 1.0, "G7-A2", n=e)
        for k in temiz:
            if "haksizCeza" in k:
                o["t1_bisiklet_haksiz"] = olcut(round(100 * k["haksizCeza"], 1), 2, "en_cok", "%", 0.5, "G5-T1")
        sn = p.get("siniflar", {})  # sınıf → [kırmızı, toplam, sarı/kırmızı]; PUANLAMA.md
        hata = [t for t in ("hata", "oktav") if t in sn]
        if hata:
            y = sum(sn[t][0] for t in hata); n = sum(sn[t][1] for t in hata)
            o["hata_yakalama"] = olcut(round(100.0 * y / max(1, n), 1), 99, "en_az", "%", 0.5, "4",
                                       siniflar={t: f"{sn[t][0]}/{sn[t][1]}" for t in hata})
        if "oktav" in sn:  # Görev 6 T2: oktav hatası yakalama ayrıca ≥ %98
            o["oktav_yakalama"] = olcut(round(100.0 * sn["oktav"][0] / max(1, sn["oktav"][1]), 1), 98, "en_az", "%", 1.0, "G6-T2", n=sn["oktav"][1])
        if "hata≥90" in sn:  # ölçüm belirsizliği payıyla (PROGRESS: EKREM'İN KARARI GEREKİYOR, DoD 4 tanımı)
            v = sn["hata≥90"]
            o["hata_yakalama_payli"] = olcut(round(100.0 * v[0] / max(1, v[1]), 1), 99, "en_az", "%", 0.5, "4", n=v[1])
        if "sınır 45–70" in sn:
            v = sn["sınır 45–70"]
            o["sinir_gosterim_payli"] = olcut(round(100.0 * v[2] / max(1, v[1]), 1), 90, "en_az", "%", 1.0, "4a", n=v[1])
        if "sınır" in sn:
            o["sinir_gosterim"] = olcut(round(100.0 * sn["sınır"][2] / max(1, sn["sınır"][1]), 1), 90, "en_az", "%", 1.0, "4a",
                                        n=sn["sınır"][1])
    t = oku("tempo-gercek.json")
    if t and "gruplar" in t:
        for g, ad in (("tek parti", "tek"), ("tutti/piyanolu", "tutti")):
            ist = t["gruplar"].get(g) or {}
            if not ist.get("n"):
                continue
            o[f"tempo_{ad}_medyan"] = olcut(round(ist["medyan"], 1), 60, "en_cok", "ms", 5.0, "5", ga=ist.get("medyanGA"), n=ist["n"],
                                            karar=ist.get("karar", {}).get("medyan"))
            o[f"tempo_{ad}_p95"] = olcut(round(ist["p95"], 1), 150, "en_cok", "ms", 10.0, "5", ga=ist.get("p95GA"), n=ist["n"],
                                         karar=ist.get("karar", {}).get("p95"))
            o[f"tempo_{ad}_kacirma"] = olcut(round(100 * ist["kacirma"], 2), 2, "en_cok", "%", 0.5, "5", n=ist["n"],
                                             karar="belirsiz: doğru veri yöntemi henüz güvenilir değil")
            for k in (f"tempo_{ad}_medyan", f"tempo_{ad}_p95"):
                o[k]["karar"] = "belirsiz: doğru veri yöntemi henüz güvenilir değil"
        az = [k for k in t["kayitlar"] if k.get("dogru", 0) < 150]
        # G7 A5 (K-031): eski ölçüt (150'den az) yalnız rapor; asıl ölçüt kayıt uzunluğuna göre (tempo_dogru_veri_eksik)
        o["tempo_az_dogru_veri"] = olcut(len(az), 0, "en_cok", "kayıt", 0, "5", kayitlar=[k["kayit"] for k in az], rapor=True)
        o["tempo_dogru_veri_eksik"] = tempo_dogru_veri_olcutu(t["kayitlar"])
    h = oku("hoparlor-gercek.json")
    if h and h.get("satirlar"):
        pv = [r for r in h["satirlar"] if not r.get("puanYok")]
        if pv:
            o["hoparlor_haksiz_en_kotu"] = olcut(round(100 * max(r["haksiz"] for r in pv), 1), 1, "en_cok", "%", 0.5, "7")
            o["hoparlor_kacirma_en_kotu"] = olcut(round(100 * max(r["yanlisDogru"] for r in pv), 1), 1, "en_cok", "%", 0.5, "7")
            o["hoparlor_kapsama_en_dusuk"] = olcut(round(100 * min(r["kapsama"] for r in pv), 1), 90, "en_az", "%", 1.0, "7")
            o["hoparlor_puan_farki_en_kotu"] = olcut(round(max(r["puanFarki"] for r in pv), 1), 5, "en_cok", "puan", 0.5, "7")
    g = oku("guven.json") or oku_docs("guven.json")
    if g and g.get("secilen"):
        sec, cv, kay = g["secilen"], g.get("caprazDogrulama", {}), g.get("kaynaklar", {})
        gy = kay.get("gercek-yanlis", {})
        o["hizalama_guveni_yanlis_guvenilir"] = olcut(round(100 * sec["yanlisGuvenilirOrani"], 2), 1, "en_cok", "%", 0.2, "8",
                                                    esik=sec["esik"], n=g["n"]["yanlis"],
                                                    capraz_dogrulama=round(100 * cv.get("yanlisGuvenilirOrani", 0), 2),
                                                    gercek_yanlis=f"{gy.get('guvenilir', 0)}/{gy.get('n', 0)}",
                                                    ayrinti="yanlış hizalanmış ölçülerin çoğu bilerek bozulmuş (yapay); gerçek olanlar ayrıca yazılı")
        # Örneklem içi değer tutsa da çapraz doğrulama ya da yalnız gerçek yanlış hizalanmış ölçüler hedefi aşıyorsa "tuttu" denmez
        m = o["hizalama_guveni_yanlis_guvenilir"]
        gercek_oran = 100.0 * gy.get("guvenilir", 0) / max(1, gy.get("n", 0))
        if m["capraz_dogrulama"] > m["hedef"] or gercek_oran > m["hedef"]:
            m["karar"] = (f"belirsiz: çapraz doğrulamada %{m['capraz_dogrulama']:g}, gerçek yanlış hizalanmış "
                          f"{gy.get('n', 0)} ölçünün {gy.get('guvenilir', 0)} tanesi güvenilir").replace(".", ",")
        o["hizalama_guveni_kapsama"] = olcut(round(100 * sec["kapsama"], 1), 0, "en_az", "%", 1.0, "8", rapor=True,
                                           n=g["n"]["dogru"], capraz_dogrulama=round(100 * cv.get("kapsama", 0), 1))
        # G5 T8: çapraz doğrulamada güvenilir ölçü oranı ≥ %85 (yanlış güvenilir ≤ %1 ile birlikte)
        o["hizalama_guveni_cv_kapsama"] = olcut(round(100 * cv.get("kapsama", 0), 1), 85, "en_az", "%", 1.0, "T8",
                                              n=g["n"]["dogru"], esik=sec["esik"])
        o["hizalama_guveni_cv_yanlis_guvenilir"] = olcut(round(100 * cv.get("yanlisGuvenilirOrani", 0), 2), 1, "en_cok", "%", 0.2, "T8",
                                                       n=g["n"]["yanlis"], gercek_yanlis=f"{gy.get('guvenilir', 0)}/{gy.get('n', 0)}")
    return o


def gereken_dogru(nota):
    """G7 A5 (K-031): bir kayıtta gereken doğru başlangıç sayısı. 150; kayıtta söylenen nota sayısının %95'i bundan azsa o
    kadar (kayıtta içindeki notalardan çok başlangıç olamaz: fiziksel sınır)."""
    return min(150, math.ceil(0.95 * nota - 1e-9))


def tempo_dogru_veri_olcutu(kayitlar):
    """G7 A5: doğru başlangıcı gerekenden az olan kayıt sayısı (hedef 0)."""
    # Kayıtta başlangıcı olan notalar: notada önceki notaya bağlı (bağ devamı; OMR bağı okumuyor, kayıtta atak yok) notalar düşülür
    gereken = {k["kayit"]: gereken_dogru(k.get("nota", 0) - k.get("bagDevam", 0)) for k in kayitlar}
    eksik = [k["kayit"] for k in kayitlar if k.get("dogru", 0) < gereken[k["kayit"]]]
    return olcut(len(eksik), 0, "en_cok", "kayıt", 0, "G7-A5", kayitlar=eksik, gereken=gereken,
                 dogru={k["kayit"]: k.get("dogru", 0) for k in kayitlar}, nota={k["kayit"]: k.get("nota", 0) for k in kayitlar},
                 bag_devami={k["kayit"]: k.get("bagDevam", 0) for k in kayitlar})


def hakem_sicrama():
    """G6 T7: kayıt → {"a→b": {"sinif": ...}} (testdata-ozel/hakem/tempo-sicrama.json); yoksa None."""
    p = os.path.join(KOK, "testdata-ozel", "hakem", "tempo-sicrama.json")
    if not os.path.exists(p):
        return None
    with open(p, encoding="utf-8") as f:
        return json.load(f).get("kayitlar", {})


def oku_docs(ad):
    p = os.path.join(OLCUM, ad)
    if not os.path.exists(p):
        return None
    with open(p, encoding="utf-8") as f:
        return json.load(f)


def tuttu(m):
    return m["deger"] >= m["hedef"] if m["yon"] == "en_az" else m["deger"] <= m["hedef"]


def daha_kotu(yeni, eski):
    if yeni["yon"] == "en_az":
        return yeni["deger"] < eski["deger"] - eski.get("tolerans", 0)
    return yeni["deger"] > eski["deger"] + eski.get("tolerans", 0)


def daha_iyi(yeni, eski):
    return yeni["deger"] > eski["deger"] if yeni["yon"] == "en_az" else yeni["deger"] < eski["deger"]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--en-iyiyi-guncelle", action="store_true")
    ap.add_argument("--etiket", default="")
    a = ap.parse_args()
    olcutler = topla()
    commit = subprocess.run(["git", "rev-parse", "--short", "HEAD"], capture_output=True, text=True, cwd=KOK).stdout.strip()
    son = {"tarih": datetime.date.today().isoformat(), "commit": commit, "etiket": a.etiket, "olcutler": olcutler}
    os.makedirs(OLCUM, exist_ok=True)
    with open(os.path.join(OLCUM, "son.json"), "w", encoding="utf-8") as f:
        json.dump(son, f, ensure_ascii=False, indent=1)
    p = os.path.join(OLCUM, "en-iyi.json")
    en_iyi = json.load(open(p, encoding="utf-8")) if os.path.exists(p) else {"olcutler": {}}
    gerileme = []
    # Gerekçesi yazılı kabul edilen gerilemeler: docs/olcumler/gerileme-kabul.json {"ölçüt": {"deger": ..., "neden": "..."}}
    kp = os.path.join(OLCUM, "gerileme-kabul.json")
    kabul = json.load(open(kp, encoding="utf-8")) if os.path.exists(kp) else {}
    for k, m in olcutler.items():
        e = en_iyi["olcutler"].get(k)
        if e is None:
            continue
        # K-074: "yon": true olan satırda kabul değeri tavandır; ölçülen değer ondan kötü değilse geçer (iyileşme gerileme
        # sayılmaz). Diğer satırlarda tam eşitlik şartı sürer.
        if k in kabul and kabul[k].get("yon") and not daha_kotu(m, dict(m, deger=kabul[k]["deger"], tolerans=0)):
            print(f"KABUL (YÖN) {k}: {e['deger']} → {m['deger']} (tavan {kabul[k]['deger']}; {kabul[k].get('neden')})")
            continue
        if k in kabul and kabul[k].get("deger") == m["deger"]:
            print(f"KABUL EDİLEN GERİLEME {k}: {e['deger']} → {m['deger']} ({kabul[k].get('neden')})")
            continue
        if daha_kotu(m, e):
            gerileme.append(f"{k}: {e['deger']} → {m['deger']} {m['birim']} (en iyi {e.get('commit', '?')})")
    for k, m in olcutler.items():
        d = "✓" if tuttu(m) else "✗"
        print(f"{d} {k}: {m['deger']} {m['birim']} (hedef {'≥' if m['yon'] == 'en_az' else '≤'} {m['hedef']})")
    if a.en_iyiyi_guncelle:
        for k, m in olcutler.items():
            e = en_iyi["olcutler"].get(k)
            if e is None or daha_iyi(m, e):
                en_iyi["olcutler"][k] = dict(m, commit=commit)
        with open(p, "w", encoding="utf-8") as f:
            json.dump(en_iyi, f, ensure_ascii=False, indent=1)
    if gerileme:
        print("GERİLEME:\n  " + "\n  ".join(gerileme))
        sys.exit(1)


if __name__ == "__main__":
    main()
