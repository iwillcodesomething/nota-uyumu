#!/usr/bin/env python3
"""K-082 yöntem B özeti (ön-kayıt docs/olcumler/k082-B-onkayit.md §4–5).

Girdi: K082BOlcumTest çıktısı (K082B_CIKTI; insan-<küme>-*.json, gercek-*.json). Kullanım:
  python3 scripts/k082b_ozet.py <cikti_dizini> [--kume egitim|disarida] [--gercek] [--json out.json]
Bütün oranlar yüzde; her satırın yanında değerlendirilemeyen (gri) oranı.
"""
import argparse
import glob
import json
import os
from collections import defaultdict

PARTILER = ["Soprano", "Alto", "Tenor", "Bas"]
HATA_TURLERI = ("yarim", "tam", "yanlis_nota", "pes_tiz")


class S:
    def __init__(self):
        self.n = 0
        self.k = 0

    def ekle(self, b):
        self.n += 1
        self.k += 1 if b else 0

    def oran(self):
        return None if self.n == 0 else 100.0 * self.k / self.n

    def __repr__(self):
        o = self.oran()
        return "—" if o is None else f"%{o:.1f} ({self.k}/{self.n})"


def parti_adi(p):
    p = (p or "").lower()
    if p.startswith("sop"):
        return "Soprano"
    if p.startswith("alt"):
        return "Alto"
    if p.startswith("ten"):
        return "Tenor"
    if p.startswith("bas") or p.startswith("bass"):
        return "Bas"
    return p or "?"


def kirmizi(r):
    return r is not None and r[0] and r[1] < 0.5


def insan(dizin, kume):
    dosyalar = sorted(glob.glob(os.path.join(dizin, f"insan-{kume}-*.json")))
    varyantlar = None
    say = defaultdict(lambda: defaultdict(S))  # varyant -> ölçüt -> S
    for f in dosyalar:
        d = json.load(open(f))
        g = parti_adi(d.get("grup") or d.get("parti"))
        notalar = d["notalar"]
        if varyantlar is None and notalar:
            varyantlar = list(notalar[0]["T"].keys())
        birim_gor = set()
        for n in notalar:
            for v in varyantlar:
                t = n["T"].get(v)
                h = n["H"].get(v)
                if t is None:
                    continue
                hizli = bool(n.get("hizli"))
                if n["hata"] is None:
                    for p in (g, "Toplam"):
                        say[v][f"gri:{p}"].ekle(not t[0])
                        if t[0]:
                            say[v][f"haksiz:{p}"].ekle(kirmizi(t))
                    if hizli:
                        say[v]["hizli_gri"].ekle(not t[0])
                        if t[0]:
                            say[v]["hizli_haksiz"].ekle(kirmizi(t))
                    continue
                tur = n["hata"].split(":")[0]
                anahtar = (n["birim"], tur, v)
                if anahtar in birim_gor or h is None:
                    continue
                birim_gor.add(anahtar)
                if tur == "eksik":
                    say[v]["eksik_kirmizi"].ekle(kirmizi(h))
                    say[v]["eksik_gri"].ekle(not h[0])
                    continue
                say[v][f"gri_hatali:{g}"].ekle(not h[0])
                say[v]["gri_hatali:Toplam"].ekle(not h[0])
                if not h[0]:
                    continue
                if tur == "oktav":
                    say[v]["oktav_yakalama"].ekle(kirmizi(h))
                    say[v][f"yakalama:{g}"].ekle(kirmizi(h))
                    say[v]["yakalama:Toplam"].ekle(kirmizi(h))
                    if hizli:
                        say[v]["hizli_yakalama"].ekle(kirmizi(h))
                    continue
                if tur not in HATA_TURLERI:
                    continue
                temiz_merkez = (t[2] if t and t[2] is not None else 0.0)
                sonuc = abs(temiz_merkez + float(n["hata_cent"]))
                if sonuc >= 80:
                    say[v]["A2_hata_yakalama"].ekle(kirmizi(h))
                    say[v][f"yakalama:{g}"].ekle(kirmizi(h))
                    say[v]["yakalama:Toplam"].ekle(kirmizi(h))
                    if tur == "yarim":
                        say[v]["yarim_yakalama"].ekle(kirmizi(h))
                    if hizli:
                        say[v]["hizli_yakalama"].ekle(kirmizi(h))
        for fz in d.get("fazla", []):
            for v in varyantlar or []:
                o = fz["ortulen"].get(v)
                if fz.get("ev_sahibi_i") is not None:
                    hn = next((n for n in notalar if n["i"] == fz["ev_sahibi_i"]), None)
                    if hn is not None and hn["H"].get(v) is not None:
                        say[v]["fazla_ev_sahibi_kirmizi"].ekle(kirmizi(hn["H"][v]))
                elif o is not None:
                    # boşluktaki fazla notanın karelerinin nota penceresine taşınan payı (ortalama: k/n ≈ pay×100)
                    say[v]["fazla_ortulen_pay"].n += 1
                    say[v]["fazla_ortulen_pay"].k += o
    return len(dosyalar), varyantlar or [], say


def gercek(dizin):
    dosyalar = sorted(glob.glob(os.path.join(dizin, "gercek-*.json")))
    varyantlar = None
    say = defaultdict(lambda: defaultdict(S))
    for f in dosyalar:
        d = json.load(open(f))
        g = "S/T*" if "entends" in d["kayit"] else parti_adi(d["parti"])
        for n in d["notalar"]:
            if varyantlar is None:
                varyantlar = list(n["T"].keys())
            for v in varyantlar:
                t = n["T"].get(v)
                if t is None:
                    continue
                hk = n.get("hakem")
                if hk in (None, "UYUYOR"):
                    for p in (g, "Toplam"):
                        say[v][f"gri:{p}"].ekle(not t[0])
                        if t[0]:
                            say[v][f"haksiz:{p}"].ekle(kirmizi(t))
                    if n["sure"] < 0.15:
                        say[v]["hizli_gri"].ekle(not t[0])
                        if t[0]:
                            say[v]["hizli_haksiz"].ekle(kirmizi(t))
                elif hk == "KAYIT_SAPMASI":
                    say[v]["gercek_hata_kirmizi"].ekle(kirmizi(t))
                    say[v]["gercek_hata_gri"].ekle(not t[0])
                else:
                    say[v][f"hakem:{hk}:kirmizi"].ekle(kirmizi(t))
    return len(dosyalar), varyantlar or [], say


def tablo(baslik, n, varyantlar, say, partiler):
    satirlar = [f"## {baslik} ({n} kayıt)", ""]
    ust = "| Ölçüt | " + " | ".join(varyantlar) + " |"
    satirlar += [ust, "|---|" + "---|" * len(varyantlar)]
    anahtarlar = [f"haksiz:{p}" for p in partiler + ["Toplam"]] + [f"gri:{p}" for p in partiler + ["Toplam"]]
    diger = sorted({k for v in varyantlar for k in say[v]} - set(anahtarlar))
    for k in anahtarlar + diger:
        hucre = []
        for v in varyantlar:
            s = say[v].get(k)
            if s is None or s.n == 0:
                hucre.append("—")
            elif k == "fazla_ortulen_pay":
                hucre.append(f"%{100.0 * s.k / s.n:.1f} (n={s.n})")
            else:
                hucre.append(repr(s))
        satirlar.append(f"| {k} | " + " | ".join(hucre) + " |")
    return "\n".join(satirlar)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("dizin")
    ap.add_argument("--kume")
    ap.add_argument("--gercek", action="store_true")
    ap.add_argument("--json")
    a = ap.parse_args()
    cikti = {}
    if a.kume:
        n, v, say = insan(a.dizin, a.kume)
        print(tablo(f"insan-dogrusu-v1 / {a.kume}", n, v, say, PARTILER))
        cikti[a.kume] = {vv: {k: [s.k, s.n] for k, s in say[vv].items()} for vv in v}
    if a.gercek:
        n, v, say = gercek(a.dizin)
        print()
        print(tablo("gerçek kayıtlar", n, v, say, ["Soprano", "Alto", "Bas", "S/T*"]))
        cikti["gercek"] = {vv: {k: [s.k, s.n] for k, s in say[vv].items()} for vv in v}
    if a.json:
        json.dump(cikti, open(a.json, "w"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
