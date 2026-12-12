#!/usr/bin/env python3
"""K-101 (v6 hız): HizOlcumKulliyatTest dökümlerini karşılaştırır.

Kullanım:
  hiz_karsilastir.py ayni A.json B.json [C.json ...]   # çıktı (süre hariç) birebir aynı mı
  hiz_karsilastir.py sure ETIKET=a1.json,a2.json,a3.json [ETIKET=...]   # ortanca süreler (sayfa başına)
  hiz_karsilastir.py resmi HIZ.json NOTA.json           # NotaOkumaKulliyatTest dökümüyle nota özeti / tempo aynı mı

Karşılaştırılan alanlar: parça başına sayfa sayfa sistem boyları ve porte sayısı, nota özeti, tempo işaretleri
(tür, ölçü, bpm, metin), hata. Süre alanları (sure_ns, toplam_ns) karşılaştırılmaz.
"""
import json
import statistics
import sys


def yukle(p):
    with open(p) as f:
        return json.load(f)


def cikti(d):
    out = {}
    for s in d["parcalar"]:
        out[s["parca"]] = {k: v for k, v in s.items() if k != "sure_ns"}
    return out


def ayni(yollar):
    ref = cikti(yukle(yollar[0]))
    tamam = True
    for y in yollar[1:]:
        b = cikti(yukle(y))
        if set(ref) != set(b):
            print(f"FARKLI parça kümesi: {yollar[0]} / {y}")
            tamam = False
            continue
        fark = [p for p in ref if ref[p] != b[p]]
        for p in fark[:10]:
            print(f"FARKLI {p}: {yollar[0]} {json.dumps(ref[p])[:300]}\n         {y} {json.dumps(b[p])[:300]}")
        if fark:
            tamam = False
        print(f"{y}: {len(ref)} parça, {len(fark)} farklı")
    print("BİREBİR AYNI" if tamam else "FARK VAR")
    return 0 if tamam else 1


def sure(args):
    print("| Koşu | sayfa | hazırlama | porte (P3) | hazırlama + porte | tempo (R3Y) | tekrarlar (hazırlama + porte, sn) |")
    print("|---|---|---|---|---|---|---|")
    for a in args:
        et, ys = a.split("=", 1)
        ds = [yukle(y) for y in ys.split(",")]
        n = ds[0]["sayfa_sayisi"]

        def med(k):
            return statistics.median(d["toplam_ns"][k] for d in ds) / 1e6 / n

        hp = [(d["toplam_ns"]["hazirla"] + d["toplam_ns"]["porte"]) / 1e9 for d in ds]
        print(f"| {et} | {n} | {med('hazirla'):.0f} ms | {med('porte'):.0f} ms | "
              f"{statistics.median(hp) * 1000 / n:.0f} ms | {med('tempo'):.0f} ms | {', '.join(f'{x:.1f}' for x in hp)} |")
    return 0


def resmi(hiz, nota):
    h = cikti(yukle(hiz))
    n = {s["parca"]: s for s in yukle(nota)["parcalar"]}
    fark = 0
    for p, s in h.items():
        r = n.get(p)
        if r is None:
            print(f"YOK {p}")
            fark += 1
            continue
        tr = [{k: t[k] for k in ("tur", "olcu", "bpm", "metin")} for t in r.get("tempolar", [])]
        if s.get("nota_ozet") != r.get("nota_ozet") or s.get("tempolar", []) != tr:
            print(f"FARKLI {p}")
            fark += 1
    print(f"{len(h)} parça, resmi dökümden farklı {fark}")
    return 0 if fark == 0 else 1


if __name__ == "__main__":
    k = sys.argv[1]
    if k == "ayni":
        sys.exit(ayni(sys.argv[2:]))
    if k == "sure":
        sys.exit(sure(sys.argv[2:]))
    if k == "resmi":
        sys.exit(resmi(sys.argv[2], sys.argv[3]))
    print(__doc__)
    sys.exit(2)
