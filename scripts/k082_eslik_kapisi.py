#!/usr/bin/env python3
"""K-082 K: eşlik kapısı adaylarının kayıt puanları ve ölçütleri (ön-kayıt docs/olcumler/k082-K-onkayit.md).

Girdi: EslikKapisiDokumTest dökümü (ESLIK_DOKUM dizini, *.json.gz; git dışı). Çıktı: aday × ayar × kayıt puanları
(<dizin>/puanlar.json) ve tablolar (stdout). Taban (EslikAlgisi tur 3) yeniden üretilir ve Kotlin puanıyla karşılaştırılır.

Kullanım: python3 -I scripts/k082_eslik_kapisi.py puan <döküm dizini>
          python3 -I scripts/k082_eslik_kapisi.py tablo <döküm dizini> [--yari egitim|dis] [--aday AD --ayar AYAR --esik E]
"""
import gzip
import json
import math
import os
import sys

TOL = 70.0
ORAN = 2 ** (TOL / 1200) - 1
ESIKLER = [0.04, 0.06, 0.08, 0.10, 0.12, 0.15, 0.20, 0.25, 0.30]


def hz(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def yuvarla(x):
    return math.floor(x + 0.5)


def harmonik_mi(f, f0, tol):
    h = yuvarla(f / f0)
    return h >= 1 and abs(f - h * f0) <= tol


def puanlar(d, ayarlar):
    """ayarlar: {ad: dict(gecmis, d1, kalici, dizi)} → {ad: puan}"""
    kutu = d["kutu"]; lo = d["lo"]
    ksn = d["kareSn"]; kmidi = d["kareMidi"]; ort = d["ortanca"]
    sonuc = {}
    for ad, a in ayarlar.items():
        G = a.get("gecmis", 0.3); D = a.get("d1"); P = a.get("kalici", False); dizi = a.get("dizi", False)
        alt = a.get("alt_oktav", False)
        sayi = cok = 0
        gb = 0
        onceki_k = None; onceki_yab = []
        for k, mx, tp in d["kareler"]:
            t = ksn[k]
            while gb < k and ksn[gb] < t - G:
                gb += 1
            refler = [hz(kmidi[k])]
            gor = set()
            for q in range(gb, k + 1):
                mq = kmidi[q]
                if mq is None:
                    continue
                iz = yuvarla(mq * 2)
                if iz not in gor:
                    gor.add(iz); refler.append(hz(iz / 2.0))
            if alt:
                refler = refler + [r / 2 for r in refler]
            yab = []
            for i, rel, bel in tp:
                if rel < -40 or bel < 12:
                    continue
                if D is not None and (rel + mx) - ort[i - lo] < D:
                    continue
                f = i * kutu
                tol = max(f * ORAN, 1.5 * kutu)
                if any(harmonik_mi(f, f0, tol) for f0 in refler):
                    continue
                yab.append(f)
            ham_yab = yab
            if P:
                if onceki_k is not None and onceki_k == k - 2:
                    yab = [f for f in yab if any(abs(1200 * math.log2(f / g)) <= TOL for g in onceki_yab)]
                else:
                    yab = []
            say = len(yab)
            cokmu = say >= 2
            if cokmu and dizi:
                cokmu = False
                for f in yab:
                    for h in range(1, 9):
                        g0 = f / h
                        if g0 < 55 or g0 > 1100:
                            continue
                        uy = sum(1 for x in yab if harmonik_mi(x, g0, max(x * ORAN, 1.5 * kutu)) and yuvarla(x / g0) <= 8)
                        if uy < 2:
                            continue
                        # temel kendi referansın harmoniği ya da 1/2, 1/3 alt harmoniği olmamalı
                        kendi = any(harmonik_mi(g0, r, max(g0 * ORAN, 1.5 * kutu)) or
                                    any(abs(1200 * math.log2(g0 * s / r)) <= TOL for s in (2, 3)) for r in refler)
                        if not kendi:
                            cokmu = True; break
                    if cokmu:
                        break
            sayi += 1
            if cokmu:
                cok += 1
            onceki_k = k; onceki_yab = ham_yab
        sonuc[ad] = cok / sayi if sayi else float("nan")
    return sonuc


AYARLAR = {
    "T0": {},
    "K1-d6": {"d1": 6}, "K1-d10": {"d1": 10},
    "K2-g0.3": {"kalici": True, "gecmis": 0.3}, "K2-g0.8": {"kalici": True, "gecmis": 0.8},
    "K3": {"dizi": True},
    "K4": {"alt_oktav": True},
    # F: eğitimde tutan K1-d10 (0,06) ve K2-g0.3 (0,04) birleşimi (ön-kayıt §4 F)
    "F": {"d1": 10, "kalici": True, "gecmis": 0.3},
}


def oku(dizin):
    for ad in sorted(os.listdir(dizin)):
        if ad.endswith(".json.gz"):
            try:
                with gzip.open(os.path.join(dizin, ad), "rt") as f:
                    d = json.load(f)
            except (EOFError, OSError, ValueError):
                print("okunamadı (yazılıyor?):", ad, file=sys.stderr)
                continue
            yield d


def puan_kos(dizin, ayarlar):
    yol = os.path.join(dizin, "puanlar.json")
    eski = json.load(open(yol)) if os.path.exists(yol) else {}
    for d in oku(dizin):
        anahtar = d["kaynak"] + "/" + d["ad"]
        e = eski.get(anahtar)
        eksik = {a: v for a, v in ayarlar.items() if e is None or a not in e["puan"]}
        if not eksik:
            continue
        p = puanlar(d, eksik)
        if e is None:
            e = {k: d[k] for k in ("kaynak", "ad", "kume", "etiket", "taban", "ek")}; e["puan"] = {}
        e["puan"].update(p)
        eski[anahtar] = e
        print(anahtar, d["etiket"], "taban=%.4f T0=%s" % (d["taban"], p.get("T0", "-")), file=sys.stderr)
    json.dump(eski, open(yol, "w"))
    return eski


def satirlar(k, yari):
    """Kaydın girdiği satır adları (yarı süzgeci uygulanmış)."""
    src = k["kaynak"]; kume = k["kume"]
    if src == "v3":
        y = "egitim" if kume.endswith("-egitim") else "dis"
        if yari and y != yari:
            return []
        return ["R-v3 " + k["ek"]["kosul"]]
    if src == "id":
        y = "egitim" if kume == "egitim" else "dis"
        if yari and y != yari:
            return []
        return ["İD-v1 " + ("eşlikli" if k["etiket"] == "eslik" else "kendi")]
    return ["Gerçek " + ("tek parti" if k["etiket"] == "kendi" else "çok ses")]


def tablo(p, ayar, esik, yari):
    r = {}
    for k in p.values():
        for s in satirlar(k, yari):
            x = k["puan"].get(ayar)
            if x is None:
                continue
            a = r.setdefault(s, [0, 0, 0])
            a[0] += 1
            if isinstance(x, float) and math.isnan(x):
                a[2] += 1
            elif x >= esik:
                a[1] += 1
    return r


def main():
    kip, dizin = sys.argv[1], sys.argv[2]
    if kip == "puan":
        p = puan_kos(dizin, AYARLAR)
        fark = [(a, v["taban"], v["puan"]["T0"]) for a, v in p.items()
                if not (math.isnan(v["taban"]) and math.isnan(v["puan"]["T0"])) and abs(v["taban"] - v["puan"]["T0"]) > 0.005]
        print("taban eşitliği: %d kayıt, |Kotlin − Python| > 0,005: %d" % (len(p), len(fark)))
        for f in fark[:10]:
            print("  ", f)
        return
    p = json.load(open(os.path.join(dizin, "puanlar.json")))
    yari = None
    if "--yari" in sys.argv:
        yari = sys.argv[sys.argv.index("--yari") + 1]
    ayarlar = [sys.argv[sys.argv.index("--ayar") + 1]] if "--ayar" in sys.argv else list(AYARLAR)
    esikler = [float(sys.argv[sys.argv.index("--esik") + 1])] if "--esik" in sys.argv else ESIKLER
    for a in ayarlar:
        for e in esikler:
            r = tablo(p, a, e, yari)
            print(a, e, " | ".join("%s %d/%d%s" % (s, v[1], v[0], (" (değ.yok %d)" % v[2]) if v[2] else "") for s, v in sorted(r.items())))


if __name__ == "__main__":
    main()
