#!/usr/bin/env python3
"""K-082 yöntem C tabloları (ön-kayıt docs/olcumler/k082-C-onkayit.md).

Girdi: K082COlcumTest (K082C=puan) çıktısı, kayıt başına JSON (git dışı). Kullanım:
    python3 -I scripts/k082c_ozet.py <dizin> --kume egitim[,gercek-egitim]
Her hücre: oran (pay/payda; gri). Parti parti (Bas ayrı). Sonunda ön-kayıt §6 uygunluk denetimi (tabana göre).
"""
import glob
import json
import os
import sys
from collections import defaultdict

A2 = ("yarim", "tam", "yanlis_nota", "pes_tiz100", "pes_tiz200")
YAKALAMA = A2 + ("oktav",)
PARTI = ["Soprano", "Alto", "Tenor", "Bas", "S/T*"]


def parti_ad(p, kayit=""):
    if "soprano-tenor" in kayit:
        return "S/T*"
    p = (p or "").split(" ")[0].rstrip(",")
    if p.startswith("Bas"):
        return "Bas"
    return p if p in ("Soprano", "Alto", "Tenor") else "S/T*"


def hata_turu(h):
    if not h:
        return None
    t, _, c = h.partition(":")
    return "pes_tiz" + str(abs(int(float(c)))) if t == "pes_tiz" else t


class Sayac:
    def __init__(self):
        self.n = self.deg = self.kir = self.yesil = 0

    def ekle(self, v):
        self.n += 1
        if v is None or not v[0]:
            return
        self.deg += 1
        self.kir += v[1] < 0.5
        self.yesil += v[1] >= 0.999

    def oran(self, alan="kir"):
        return getattr(self, alan) / self.deg if self.deg else float("nan")

    def gri(self):
        return (self.n - self.deg) / self.n if self.n else float("nan")

    def hucre(self, alan="kir"):
        if self.n == 0:
            return "—"
        return f"%{100 * self.oran(alan):.1f} ({getattr(self, alan)}/{self.deg}; gri %{100 * self.gri():.1f})"


def topla(dosyalar):
    s = defaultdict(Sayac)  # (varyant, satır, sütun)
    varyantlar, kaydirmalar, kayma = [], [], defaultdict(list)
    for f in dosyalar:
        d = json.load(open(f))
        parti = parti_ad(d.get("parti"), d.get("kayit", ""))
        sutunlar = [parti, "Toplam", "kayit:" + d["kayit"]]
        if d.get("eslik") is not None:
            sutunlar.append("Eşlikli" if d["eslik"] else "Eşliksiz")
        for k, o in (d.get("kayma") or {}).items():
            if o:
                kayma[k].append(o)
        for es, notalar in d["notalar"].items():
            for n in notalar:
                v = n.get("v") or {}
                for k in v:
                    if k not in varyantlar:
                        varyantlar.append(k)
                if "hakem" in n:
                    h = n["hakem"]
                    satir = "dogru" if h in (None, "UYUYOR") else ("gercek_hata" if h == "KAYIT_SAPMASI" else None)
                elif es == "temiz":
                    satir = "dogru"
                else:
                    satir = hata_turu(n.get("hata")) or "hatali_es_dogru"
                if satir is None:
                    continue
                satirlar = [satir]
                if satir in YAKALAMA:
                    satirlar.append("yakalama")
                if satir in A2:
                    satirlar.append("a2")
                for k in varyantlar:
                    for st in satirlar:
                        for p in sutunlar:
                            s[(k, st, p)].ekle(v.get(k))
                if satir == "dogru":
                    for c, kv in (n.get("kaydir") or {}).items():
                        if c not in kaydirmalar:
                            kaydirmalar.append(c)
                        for k in varyantlar:
                            for p in sutunlar:
                                s[(k, "kaydir" + c, p)].ekle(kv.get(k))
    return s, varyantlar, kaydirmalar, kayma


def tablo(s, varyantlar, satir, baslik, sutunlar, alan="kir"):
    sutunlar = [p for p in sutunlar if any(s[(k, satir, p)].n for k in varyantlar)]
    if not sutunlar:
        return
    print(f"\n#### {baslik}\n")
    print("| Varyant | " + " | ".join(p.replace("kayit:", "") for p in sutunlar) + " |")
    print("|---|" + "---|" * len(sutunlar))
    for k in varyantlar:
        print(f"| {k} | " + " | ".join(s[(k, satir, p)].hucre(alan) for p in sutunlar) + " |")


def main():
    dizin = sys.argv[1]
    kumeler = sys.argv[sys.argv.index("--kume") + 1].split(",")
    for kume in kumeler:
        dosyalar = sorted(glob.glob(os.path.join(dizin, kume + "--*.json")))
        s, varyantlar, kaydirmalar, kayma = topla(dosyalar)
        kayitlar = sorted({p for (_, _, p) in s if p.startswith("kayit:")})
        gercek = kume.startswith("gercek")
        genel = PARTI + ["Toplam", "Eşliksiz", "Eşlikli"]
        print(f"\n### {kume}: {len(dosyalar)} kayıt")
        tablo(s, varyantlar, "dogru", "Haksız kırmızı (doğru söylenen notada)", genel)
        if gercek:
            tablo(s, varyantlar, "dogru", "Haksız kırmızı, kayıt kayıt", kayitlar)
            tablo(s, varyantlar, "gercek_hata", "Gerçek hata (hakem KAYIT_SAPMASI) notasında kırmızı", genel)
        tablo(s, varyantlar, "yakalama", "Hata yakalama (yarım, tam, oktav, yanlış nota, pes/tiz 100/200)", genel)
        tablo(s, varyantlar, "a2", "A2: ≥ 80 c hata (oktav dışı)", genel)
        tablo(s, varyantlar, "yarim", "Yakalama: yarım ses", genel)
        tablo(s, varyantlar, "oktav", "Yakalama: oktav", genel)
        tablo(s, varyantlar, "pes_tiz50", "Pes/tiz 50 c (bilgi; kırmızı payı)", genel)
        tablo(s, varyantlar, "hatali_es_dogru", "Hata eşinde doğru söylenen notada kırmızı (bilgi)", genel)
        for c in kaydirmalar:
            tablo(s, varyantlar, "kaydir" + c, f"Genel kaydırma {c} c: KIRMIZI payı", genel)
            tablo(s, varyantlar, "kaydir" + c, f"Genel kaydırma {c} c: YEŞİL payı", genel, "yesil")
        if kayma:
            print("\n#### Kestirilen kayma (cent; kayıtların ortancası [en küçük…en büyük]: baş 10 sn / son 10 sn / en büyük mutlak)\n")
            for k in varyantlar:
                l = kayma.get(k)
                if not l:
                    continue
                def o(i):
                    x = sorted(a[i] for a in l)
                    return f"{x[len(x) // 2]:+.0f} [{x[0]:+.0f}…{x[-1]:+.0f}]"
                print(f"- {k}: {o(0)} / {o(1)} / {o(2)}")
        # Ön-kayıt §6 uygunluk (tabana göre)
        print("\n#### Ön-kayıt §6 denetimi (tabana göre)\n")
        t = "taban"
        for k in varyantlar:
            if k == t:
                continue
            sorun = []
            birim = kayitlar if gercek else [p for p in PARTI if s[(t, "dogru", p)].n]
            for p in birim:  # (a) haksız ≤ taban, (b) gri artmaz
                a, b = s[(k, "dogru", p)], s[(t, "dogru", p)]
                if a.kir > b.kir:
                    sorun.append(f"(a) {p.replace('kayit:', '')} haksız {b.kir}→{a.kir}")
                if 100 * (a.gri() - b.gri()) > 0.1:
                    sorun.append(f"(b) {p} gri +{100 * (a.gri() - b.gri()):.2f}")
            if not gercek:  # (c)
                for st in ("yakalama", "a2"):
                    a, b = s[(k, st, "Toplam")], s[(t, st, "Toplam")]
                    if b.kir - a.kir > 1:
                        sorun.append(f"(c) {st} {b.kir}/{b.deg}→{a.kir}/{a.deg}")
                for st in ("yarim", "oktav"):
                    a, b = s[(k, st, "Toplam")], s[(t, st, "Toplam")]
                    if b.deg and 100 * (b.oran() - a.oran()) > 0.5:
                        sorun.append(f"(c) {st} −{100 * (b.oran() - a.oran()):.2f} puan")
            for c in kaydirmalar:  # (d)
                a, b = s[(k, "kaydir" + c, "Toplam")], s[(t, "kaydir" + c, "Toplam")]
                if abs(int(c)) == 100:
                    if 100 * (b.oran() - a.oran()) > 1:
                        sorun.append(f"(d) {c} kırmızı −{100 * (b.oran() - a.oran()):.2f} puan")
                    if 100 * (a.oran('yesil') - b.oran('yesil')) > 0.5:
                        sorun.append(f"(d) {c} yeşil +{100 * (a.oran('yesil') - b.oran('yesil')):.2f} puan")
                else:
                    a, b = s[(k, "kaydir" + c, "Eşlikli")], s[(t, "kaydir" + c, "Eşlikli")]
                    if b.deg and 100 * (a.oran('yesil') - b.oran('yesil')) > 2:
                        sorun.append(f"(d) eşlikli {c} yeşil +{100 * (a.oran('yesil') - b.oran('yesil')):.2f} puan")
            d = s[(k, "dogru", "Toplam")].kir - s[(t, "dogru", "Toplam")].kir
            bas = s[(k, "dogru", "Bas")].kir - s[(t, "dogru", "Bas")].kir
            print(f"- {k}: haksız toplam {d:+d} nota, Bas {bas:+d} nota; " + ("UYGUN" if not sorun else "UYGUN DEĞİL: " + "; ".join(sorun)))


if __name__ == "__main__":
    main()
