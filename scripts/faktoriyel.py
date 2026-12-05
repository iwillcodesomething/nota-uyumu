#!/usr/bin/env python3
"""Görev 7 Ek 1 §1.1: A1/A2 faktöriyel deneyi (F-a merkez, F-b güvenlik, F-c kontur; 2×2×2).

Her kombinasyon GercekPuanTest ile ayrı çıktı dizinine ölçülür; perde ölçümleri önbellekte olduğu için yalnız ilk
kombinasyon ölçer, öbürleri yalnız puanlar. Sonuç: docs/olcumler/g7-a-faktoriyel.json (ana etkiler, etkileşimler,
seçim kuralı). Kullanım: python3 scripts/faktoriyel.py [--yalniz-ozet] [--hakem ABC]
"""
import itertools, json, os, subprocess, sys, time

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.environ.get("FAKTORIYEL_CIKTI", os.path.join(KOK, "testdata-ozel", "cikti-faktoriyel"))
KISIT = {"haksiz_en_cok": 5.0, "hata_en_az": 99.0, "oktav_en_az": 98.0, "degyok_en_cok": 10.0}


def kos(abc, hakem=False):
    d = os.path.join(CIKTI, abc + ("-hakem" if hakem else ""))
    os.makedirs(d, exist_ok=True)
    env = dict(os.environ, GERCEK_SES="1", SKOR_DIZIN="skor-g3j", SES_CIKTI=d, F_A=abc[0], F_B=abc[1], F_C=abc[2],
               HAKEM_GUNCELLE="1" if hakem else "0")
    t = time.time()
    with open(os.path.join(d, "gunluk.txt"), "w") as g:
        r = subprocess.run(["./gradlew", "-q", ":core:jvmTest", "--tests", "*GercekPuanTest*", "--rerun", "-i"], cwd=KOK, env=env, stdout=g, stderr=subprocess.STDOUT)
    if r.returncode != 0:
        sys.exit(f"{abc}: GercekPuanTest başarısız ({d}/gunluk.txt)")
    return time.time() - t


def ozet(abc, hakem=False):
    d = os.path.join(CIKTI, abc + ("-hakem" if hakem else ""))
    p = json.load(open(os.path.join(d, "puan-gercek.json")))
    sn = p["siniflar"]
    hata = [t for t in ("hata", "oktav") if t in sn]
    o = {"kombinasyon": abc, "hakem": hakem,
         "hata_yakalama": round(100.0 * sum(sn[t][0] for t in hata) / max(1, sum(sn[t][1] for t in hata)), 2),
         "oktav_yakalama": round(100.0 * sn["oktav"][0] / max(1, sn["oktav"][1]), 2),
         "hata_eklenen_degyok": round(100.0 * p["hataDegerlendirilemeyen"][1] / max(1, p["hataDegerlendirilemeyen"][0]), 2),
         "kisa": dict(zip(["dogrulanmis", "haksiz", "hata_eklenen", "yakalanan"], p.get("kisaBirim", [0, 0, 0, 0]))),
         "neden_kodlari": p.get("nedenKodlari", {}), "kayitlar": {}}
    for k in p["kayitlar"]:
        o["kayitlar"][k["kayit"]] = {"haksiz": round(100 * k["haksizCeza"], 2), "degyok": round(100 * k["degerlendirilemeyen"], 2)}
    o["haksiz_en_kotu"] = max(v["haksiz"] for v in o["kayitlar"].values())
    o["degyok_en_kotu"] = max(v["degyok"] for v in o["kayitlar"].values())
    ihlal = max(0, o["haksiz_en_kotu"] - KISIT["haksiz_en_cok"]) + max(0, KISIT["hata_en_az"] - o["hata_yakalama"]) + \
        max(0, KISIT["oktav_en_az"] - o["oktav_yakalama"]) + max(0, o["degyok_en_kotu"] - KISIT["degyok_en_cok"])
    o["kisit_ihlali"] = round(ihlal, 2)
    return o


def etkiler(sonuc):
    """Ana etkiler ve iki yönlü etkileşimler (her ölçüt için; düzey 1 ortalaması − düzey 0 ortalaması)."""
    olcutler = ["haksiz_en_kotu", "hata_yakalama", "oktav_yakalama", "degyok_en_kotu", "hata_eklenen_degyok"]
    ad = ["F-a merkez", "F-b güvenlik", "F-c kontur"]
    by = {s["kombinasyon"]: s for s in sonuc}
    out = {"ana": {}, "etkilesim": {}}
    for i in range(3):
        out["ana"][ad[i]] = {m: round(sum(by[k][m] for k in by if k[i] == "1") / 4 - sum(by[k][m] for k in by if k[i] == "0") / 4, 2) for m in olcutler}
    for i, j in itertools.combinations(range(3), 2):
        def x(k): return 1 if k[i] == k[j] else -1
        out["etkilesim"][f"{ad[i]} × {ad[j]}"] = {m: round(sum(x(k) * by[k][m] for k in by) / 4, 2) for m in olcutler}
    return out


def main():
    kombs = ["".join(c) for c in itertools.product("01", repeat=3)]
    sureler = {}
    if "--yalniz-ozet" not in sys.argv:
        for abc in kombs:
            sureler[abc] = round(kos(abc))
            print(f"{abc}: {sureler[abc]} sn", flush=True)
    sonuc = [ozet(k) for k in kombs]
    uygun = [s for s in sonuc if s["kisit_ihlali"] == 0]
    secilen = min(uygun, key=lambda s: s["haksiz_en_kotu"]) if uygun else min(sonuc, key=lambda s: (s["kisit_ihlali"], s["haksiz_en_kotu"]))
    rapor = {"kisitlar": KISIT, "kombinasyonlar": sonuc, "etkiler": etkiler(sonuc), "secilen": secilen["kombinasyon"],
             "secim": "bütün kısıtları sağlayan en düşük haksız ceza" if uygun else "kısıt ihlali toplamı en küçük (ENGEL)", "sureler_sn": sureler}
    if "--hakem" in sys.argv:
        abc = secilen["kombinasyon"]
        if "--yalniz-ozet" not in sys.argv:
            kos(abc, hakem=True)
        rapor["hakem_guncellemesi"] = ozet(abc, hakem=True)
    json.dump(rapor, open(os.path.join(KOK, "docs", "olcumler", "g7-a-faktoriyel.json"), "w"), ensure_ascii=False, indent=1)
    for s in sonuc:
        print(s["kombinasyon"], "haksız en kötü", s["haksiz_en_kotu"], "hata", s["hata_yakalama"], "oktav", s["oktav_yakalama"],
              "değ.yok", s["degyok_en_kotu"], "hata-eklenen değ.yok", s["hata_eklenen_degyok"], "ihlal", s["kisit_ihlali"])
    print("seçilen:", rapor["secilen"], "(", rapor["secim"], ")")


if __name__ == "__main__":
    main()
