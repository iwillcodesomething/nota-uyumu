#!/usr/bin/env python3
"""K-047 a: sesi 75 sn'de kesilen külliyat kayıtları için etiket düzeltmesi (ses/etiket_kesik.json).

kulliyat_ses.performans kesilen kayıtta etiket.json'a yalnız son ≤ süre − 0,2 sn notaları yazar; kesik bölümde başlayan
(ya da 0,2 sn'den yakın biten) notalar seste var, etikette yok. Bu betik, var olan külliyatın sesine ve etiket.json'una
dokunmadan, parçayı kulliyat_uret'teki gibi yeniden kurup (`performans(ses_uret=False)`; bilgi.json tohumu, Bach için
music21 kaynağı <kok>/kaynak altında) eksik notaları `kulliyat_ses.kesik_etiket` tanımıyla ayrı dosyaya yazar. Yeniden
kurulan etiket kayıtlı etiket.json ile birebir aynı değilse parça yazılmaz (başka üretici sürümü) ve hata verilir.

Yalnız X4 (A) okur (x4_ortak.etiket_oku); X2/X3/E2 ölçümleri ve Kotlin testleri etiket.json'u okur, sayıları değişmez.
Ses üretmez; tüm dev kümesi ~1 sn.

  python3 scripts/x4_etiket_kesik.py [--kok testdata-ozel/kulliyat] [--kume dev] [--denetle]
"""
import argparse
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402
import kulliyat_uret as ku  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SURE_SINIRI = 75.0  # kulliyat_uret varsayılanı (manifest sure_siniri_sn)


def performans_kur(parca_dizin, kok):
    bilgi = json.load(open(os.path.join(parca_dizin, "bilgi.json"), encoding="utf-8"))
    kimlik, tohum = bilgi["kimlik"], bilgi["tohum"]
    if bilgi["kaynak"] == "bach":
        mxl = os.path.join(kok, "kaynak", "music21", "music21", "corpus", "bach", kimlik[len("bach-"):] + ".mxl")
        p = kn.bach_oku(open(mxl, "rb").read(), kimlik, tohum)
    else:
        p = kn.prosedurel(tohum)
    return ks.performans(p, tohum + 2, ses_uret=False)


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--kok", default=os.environ.get("KULLIYAT_DIZIN", os.path.join(KOK, "testdata-ozel", "kulliyat")))
    ap.add_argument("--kume", default="dev", choices=["dev", "test"])
    ap.add_argument("--denetle", action="store_true", help="yazma; var olan dosyalar yeniden üretimle aynı mı")
    a = ap.parse_args(argv)
    d = os.path.join(a.kok, a.kume)
    say = {"kesik": 0, "ek_nota": 0, "kirpik": 0, "atlanan_kisa": 0, "farkli": 0}
    hatalar = []
    for ad in sorted(os.listdir(d)):
        pd = os.path.join(d, ad)
        et_yol = os.path.join(pd, "ses", "etiket.json")
        if not os.path.isfile(et_yol):
            continue
        et = json.load(open(et_yol, encoding="utf-8"))
        if float(et["sure"]) < SURE_SINIRI - 1e-3:
            continue
        pf = performans_kur(pd, a.kok)
        if [(n["midi"], n["bas"], n["son"]) for n in pf.etiket["notalar"]] != [(n["midi"], n["bas"], n["son"]) for n in et["notalar"]]:
            hatalar.append(ad)
            continue
        ek = ks.kesik_etiket(pf)
        yol = os.path.join(pd, "ses", "etiket_kesik.json")
        say["kesik"] += 1
        say["ek_nota"] += len(ek["ek_notalar"])
        say["kirpik"] += sum(1 for n in ek["ek_notalar"] if n["kirpik"])
        say["atlanan_kisa"] += len(pf.kesik_notalar) - len(ek["ek_notalar"]) - sum(
            1 for n in pf.kesik_notalar if n["bas"] >= float(et["sure"]))
        if a.denetle:
            if not os.path.exists(yol) or json.load(open(yol, encoding="utf-8")) != json.loads(json.dumps(ek)):
                say["farkli"] += 1
                print("farklı:", ad)
            continue
        ku._yaz_json(yol, ek)
        print(ad, "ek", len(ek["ek_notalar"]), [(n["bas"], n["son"], n["midi"]) for n in ek["ek_notalar"]], flush=True)
    print(json.dumps({"kume": a.kume, **say, "yeniden_uretilemeyen": hatalar}, ensure_ascii=False))
    if hatalar or say["farkli"]:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
