#!/usr/bin/env python3
"""K-082 O: K082OktavTest dökümlerinden tablolar (ön-kayıt docs/olcumler/k082-O-onkayit.md).

Kullanım: python3 -I scripts/k082_oktav.py <döküm dizini> [--ayrinti]

Satırlar: küme (gercek | egitim | disarida) x varyant x parti. Haksız kırmızı = değerlendirilen doğru notada doğruluk < 0,5;
gri = değerlendirilmeyen / bütün doğru nota; oktav sınıfı = haksız kırmızı ve |merkez| >= 600 c; yakalama = değerlendirilen
hatalı notada doğruluk < 0,5. --ayrinti: tabandaki oktav sınıfı notalarının kare düzeyi alt sınıfı.
"""
import glob
import json
import os
import statistics
import sys
from collections import defaultdict

PARTI_SIRA = ["Soprano", "Alto", "Tenor", "Bas", "S/T*"]


def parti_adi(d):
    p = d.get("parti") or "?"
    if d["es"] != "gercek":
        return p
    for a in ("Soprano", "Alto", "Tenor", "Bas"):
        if p.startswith(a):
            return a
    return "S/T*"


def kirmizi(o):
    return o is not None and o[0] and o[1] is not None and o[1] < 0.5


def alt_sinif(n):
    """Tabanda oktav sınıfı notanın alt sınıfı: (kim, neresi, açıklama)."""
    tgt = n["midi"] * 100
    t0, t1 = n["t"], n["t"] + n["sure"]
    once = [(k[0], k[1] - tgt, k[3]) for k in n.get("once", []) if k[1] is not None and k[2] and t0 <= k[0] < t1]
    son = [s[0] - tgt for k, s in zip(n.get("once", []), n.get("son", [])) if s[0] is not None and s[1] and t0 <= k[0] < t1]
    sw = [(s[0], s[1] - tgt, s[2]) for s in n.get("sw", []) if s[1] is not None and s[2] >= 0.2 and t0 <= s[0] < t1]
    if not once:
        return ("?", "?", "ölçüm karesi yok")
    uzak = [k for k in once if abs(k[1]) >= 600]
    yakin = [k for k in once if abs(k[1]) < 600]
    if len(uzak) * 5 < len(once) and son and abs(statistics.median(son)) >= 600:
        return ("OktavKarari", "tamamı", "ölçüm hedef oktavında (%d/%d kare), oktav adımı taşıdı" % (len(yakin), len(once)))
    if not uzak:
        return ("puanlama", "?", "ölçüm hedefe < 600 c; merkez birimin öbür notalarından")
    pay = len(uzak) / len(once)
    orta = statistics.median([k[0] for k in uzak])
    yer = "tamamı" if pay >= 0.85 else ("baş" if orta < t0 + (t1 - t0) * 0.4 else "son" if orta > t0 + (t1 - t0) * 0.6 else "orta")
    oktav = sum(1 for k in uzak if min(abs(abs(k[1]) - 1200), abs(abs(k[1]) - 2400)) <= 150) / len(uzak)
    hedefli = sum(1 for k in uzak if k[2] == "HEDEFLI_BULDU") / len(uzak)
    swu = [s[2] for s in sw if abs(s[1]) >= 600]
    swy = [s[2] for s in sw if abs(s[1]) < 600]
    gu = statistics.mean(swu) if swu else None
    gy = statistics.mean(swy) if swy else None
    ek = "uzak kare %%%d, güven uzak %s / yakın %s" % (round(100 * pay), "-" if gu is None else "%.2f" % gu, "-" if gy is None else "%.2f" % gy)
    if hedefli >= 0.5:
        return ("hedefli ölçer", yer, "uzak kareler HEDEFLI_BULDU; " + ek)
    if oktav >= 0.6:
        return ("kestirici (oktav)", yer, ek)
    if gu is not None and gu < 0.7:
        return ("kestirici (düşük güvenli uzak perde)", yer, ek)
    return ("başka perde (yüksek güven)", yer, ek)


def main():
    dizin = sys.argv[1]
    ayrinti = "--ayrinti" in sys.argv
    # (küme, varyant, parti) -> sayaçlar
    S = defaultdict(lambda: defaultdict(int))
    varyantlar = []
    altlar = []
    for f in sorted(glob.glob(os.path.join(dizin, "*.json"))):
        d = json.load(open(f))
        ad = os.path.basename(f)
        kume = "gercek" if d["es"] == "gercek" else ad.split("-")[0]
        if d["es"] != "gercek" and (d.get("kosul") or {}).get("eslik"):
            kume += "-eslikli"  # kayıtta eşlik (öbür partiler) duyuluyor: ayrı satır
        parti = parti_adi(d)
        for n in d["notalar"]:
            for v in n.get("var", {}):
                if v not in varyantlar:
                    varyantlar.append(v)
            sonuclar = {"taban": n["taban"]}
            sonuclar.update(n.get("var", {}))
            sinif = n["sinif"]
            if sinif == "SOYLENMEDI":
                continue
            for v, o in sonuclar.items():
                s = S[(kume, v, parti)]
                if d["es"] in ("gercek", "temiz"):
                    if sinif not in ("UYUYOR", "ETIKETSIZ"):
                        continue
                    s["dogru"] += 1
                    if o is None or not o[0]:
                        s["gri"] += 1
                        continue
                    s["deg"] += 1
                    if kirmizi(o):
                        s["haksiz"] += 1
                        if o[2] is not None and abs(o[2]) >= 600:
                            s["oktav_sinifi"] += 1
                else:
                    if sinif == "UYUYOR":
                        continue
                    tur = sinif.split(":")[0]
                    grup = [tur] + (["perde"] if tur in ("yarim", "tam", "oktav", "yanlis_nota") else [])
                    for g in grup:
                        s["h_" + g] += 1
                        if o is None or not o[0]:
                            s["hgri_" + g] += 1
                        elif kirmizi(o):
                            s["hyak_" + g] += 1
            if ayrinti and d["es"] in ("gercek", "temiz") and sinif in ("UYUYOR", "ETIKETSIZ") and kirmizi(n["taban"]) and n["taban"][2] is not None and abs(n["taban"][2]) >= 600:
                kim, yer, ek = alt_sinif(n)
                altlar.append((kume, parti, d["kayit"], n["t"], n["sure"], n["midi"], n["taban"][2], kim, yer, ek,
                               {v: ("K" if kirmizi(o) else "gri" if (o is None or not o[0]) else "ok") for v, o in n.get("var", {}).items()}))
        for h in d.get("hata_ekleme", []):
            tur, _, _, tb, vs = h
            sonuclar = {"taban": tb}
            sonuclar.update(vs)
            for v, o in sonuclar.items():
                s = S[(kume, v, parti)]
                s["h_" + tur] += 1
                if o is None or not o[0]:
                    s["hgri_" + tur] += 1
                elif kirmizi(o):
                    s["hyak_" + tur] += 1

    def yz(a, b):
        return "—" if b == 0 else "%%%.1f (%d/%d)" % (100.0 * a / b, a, b)

    kumeler = [k for k in ("gercek", "egitim", "egitim-eslikli", "disarida", "disarida-eslikli") if any(x[0] == k for x in S)]
    for kume in kumeler:
        partiler = [p for p in PARTI_SIRA if any(x[0] == kume and x[2] == p for x in S)]
        print("\n## %s\n" % kume)
        print("| Varyant | Parti | Haksız kırmızı | Oktav sınıfı | Gri (doğru) | Oktav yakalama (gri) | Yarım ses yakalama (gri) | Perde hatası yakalama (gri) |")
        print("|---|---|---:|---:|---:|---:|---:|---:|")
        for v in ["taban"] + varyantlar:
            top = defaultdict(int)
            for p in partiler + ["Toplam"]:
                s = S[(kume, v, p)] if p != "Toplam" else top
                if p != "Toplam":
                    for k, x in s.items():
                        top[k] += x

                def yak(g):
                    n = s["h_" + g]
                    if n == 0:
                        return "—"
                    return "%s (gri %d)" % (yz(s["hyak_" + g], n - s["hgri_" + g]), s["hgri_" + g])
                print("| %s | %s | %s | %d | %s | %s | %s | %s |" % (v, p, yz(s["haksiz"], s["deg"]), s["oktav_sinifi"], yz(s["gri"], s["dogru"]),
                                                                 yak("oktav"), yak("yarim"), yak("perde") if kume != "gercek" else "—"))
    if ayrinti:
        print("\n## Tabanda oktav sınıfı haksız kırmızı: alt sınıflar\n")
        say = defaultdict(int)
        for a in altlar:
            say[(a[0], a[1], a[7], a[8])] += 1
        print("| Küme | Parti | Kim | Notanın neresi | Nota |")
        print("|---|---|---|---|---:|")
        for k in sorted(say):
            print("| %s | %s | %s | %s | %d |" % (k + (say[k],)))
        print()
        for a in altlar:
            print("- %s %s %s t=%.2f süre=%.2f midi=%d merkez=%+.0f: %s, %s (%s) → %s" % (a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9],
                                                                                    " ".join("%s=%s" % kv for kv in a[10].items())))


if __name__ == "__main__":
    main()
