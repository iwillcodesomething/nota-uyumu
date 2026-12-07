#!/usr/bin/env python3
"""K-082 yöntem A tabloları (ön-kayıt docs/olcumler/k082-A-onkayit.md).

Girdi: K082AOlcumTest çıktısı (kayıt başına JSON; git dışı). Kullanım:
    python3 -I scripts/k082_a_olc.py <dizin> [--kume egitim|disarida|gercek]
Her hücre: oran (pay/payda) ve gri. Parti parti (Bas ayrı), toplam; hızlı nota (< 150 ms) ayrı satır.
"""
import glob
import json
import os
import sys
from collections import defaultdict

YAKALAMA = {"yarim": "yarım ses (±100)", "tam": "tam ses (±200)", "oktav": "oktav", "yanlis_nota": "yanlış nota",
            "pes_tiz100": "pes/tiz 100 c", "pes_tiz200": "pes/tiz 200 c"}
PARTI = ["Soprano", "Alto", "Tenor", "Bas", "S/T*"]


def parti_ad(p, kayit=""):
    if "soprano-tenor" in kayit:
        return "S/T*"
    p = (p or "").split(" ")[0].rstrip(",")
    if p.startswith("Bas") or p.startswith("Bass"):
        return "Bas"
    if p in ("Soprano", "Alto", "Tenor"):
        return p
    return "S/T*"


def hata_turu(h):
    if not h:
        return None
    t, _, c = h.partition(":")
    if t == "pes_tiz":
        return "pes_tiz" + str(abs(int(float(c))))
    return t


class Sayac:
    def __init__(self):
        self.n = 0; self.deg = 0; self.kir = 0; self.yesil_degil = 0

    def ekle(self, v):
        self.n += 1
        if v is None or not v[0]:
            return
        self.deg += 1
        if v[1] < 0.5:
            self.kir += 1
        if v[1] < 0.999:
            self.yesil_degil += 1

    def hucre(self, yesil=False):
        if self.n == 0:
            return "—"
        p = self.yesil_degil if yesil else self.kir
        oran = 100.0 * p / self.deg if self.deg else float("nan")
        gri = 100.0 * (self.n - self.deg) / self.n
        return f"%{oran:.1f} ({p}/{self.deg}; gri %{gri:.1f})"

    def oran(self):
        return self.kir / self.deg if self.deg else float("nan")

    def gri(self):
        return (self.n - self.deg) / self.n if self.n else float("nan")


def topla(dosyalar):
    # s[(varyant, eş, satır, parti)] -> Sayac
    s = defaultdict(Sayac)
    varyantlar = []
    for f in dosyalar:
        d = json.load(open(f))
        parti = parti_ad(d.get("grup") or d.get("parti"), d.get("kayit", ""))
        kosul = d.get("kosul") or {}
        ek = [] if not kosul else (["Eşlikli"] if kosul.get("eslik") else ["Eşliksiz"])
        for es, notalar in d["notalar"].items():
            for n in notalar:
                v = n.get("v") or {}
                for k in v:
                    if k not in varyantlar:
                        varyantlar.append(k)
                hizli = (n.get("sure") or 1) < 0.15
                if "hakem" in n:  # gerçek
                    h = n["hakem"]
                    satir = "dogru" if h in (None, "UYUYOR") else ("gercek_hata" if h == "KAYIT_SAPMASI" else None)
                else:
                    if not n.get("etiketli"):
                        continue
                    if es == "temiz":
                        satir = "dogru"
                    else:
                        satir = hata_turu(n.get("hata"))
                        if satir is None:
                            satir = "hatali_es_dogru"
                if satir is None:
                    continue
                for k in varyantlar:
                    for p in [parti, "Toplam"] + ek:
                        s[(k, es, satir, p)].ekle(v.get(k))
                        if hizli:
                            s[(k, es, satir + "|hizli", p)].ekle(v.get(k))
                        if satir in YAKALAMA:
                            s[(k, es, "yakalama", p)].ekle(v.get(k))
                            if hizli:
                                s[(k, es, "yakalama|hizli", p)].ekle(v.get(k))
    return s, varyantlar


def tablo(s, varyantlar, es, satir, baslik, yesil=False):
    partiler = [p for p in PARTI if any(s[(k, es, satir, p)].n for k in varyantlar)] + ["Toplam"] + \
        [p for p in ("Eşliksiz", "Eşlikli") if any(s[(k, es, satir, p)].n for k in varyantlar)]
    print(f"\n#### {baslik}\n")
    print("| Varyant | " + " | ".join(partiler) + " |")
    print("|---|" + "---|" * len(partiler))
    for k in varyantlar:
        print(f"| {k} | " + " | ".join(s[(k, es, satir, p)].hucre(yesil) for p in partiler) + " |")


def main():
    dizin = sys.argv[1]
    kume = sys.argv[sys.argv.index("--kume") + 1] if "--kume" in sys.argv else None
    dosyalar = sorted(glob.glob(os.path.join(dizin, (kume + "-" if kume else "") + "*.json")))
    s, varyantlar = topla(dosyalar)
    print(f"### {kume or 'hepsi'}: {len(dosyalar)} kayıt")
    tablo(s, varyantlar, "temiz", "dogru", "Haksız kırmızı (doğru söylenen notada)")
    tablo(s, varyantlar, "temiz", "dogru|hizli", "Haksız kırmızı, hızlı nota (< 150 ms)")
    if any(s[(k, "temiz", "gercek_hata", "Toplam")].n for k in varyantlar):
        tablo(s, varyantlar, "temiz", "gercek_hata", "Gerçek hata (hakem KAYIT_SAPMASI) notasında kırmızı")
    if any(s[(k, "hatali", "yakalama", "Toplam")].n for k in varyantlar):
        tablo(s, varyantlar, "hatali", "yakalama", "Hata yakalama (yarım, tam, oktav, yanlış nota, pes/tiz 100/200)")
        tablo(s, varyantlar, "hatali", "yakalama|hizli", "Hata yakalama, hızlı nota")
        for t, ad in YAKALAMA.items():
            tablo(s, varyantlar, "hatali", t, f"Yakalama: {ad}")
        tablo(s, varyantlar, "hatali", "pes_tiz50", "Pes/tiz 50 c (bilgi; yeşil olmayan payı)", yesil=True)
        tablo(s, varyantlar, "hatali", "eksik", "Eksik nota (bilgi; kırmızı payı)")
        tablo(s, varyantlar, "hatali", "hatali_es_dogru", "Hata eşinde doğru söylenen notada kırmızı")
    # Ön-kayıt §5 uygunluk özeti
    print("\n#### Ön-kayıt §5 denetimi (taban farkı, puan)\n")
    t = "taban"
    for k in varyantlar:
        if k == t:
            continue
        d = lambda es, sat, p="Toplam": 100 * (s[(k, es, sat, p)].oran() - s[(t, es, sat, p)].oran())
        g = lambda es, sat, p="Toplam": 100 * (s[(k, es, sat, p)].gri() - s[(t, es, sat, p)].gri())
        maxgri = max((100 * s[(k, "temiz", "dogru", p)].gri() for p in PARTI if s[(k, "temiz", "dogru", p)].n), default=0)
        parti_kotu = max((d("temiz", "dogru", p) for p in PARTI if s[(k, "temiz", "dogru", p)].deg), default=0)
        satirlar = [f"haksız {d('temiz', 'dogru'):+.2f}", f"en kötü parti {parti_kotu:+.2f}", f"hızlı haksız {d('temiz', 'dogru|hizli'):+.2f}",
                    f"gri doğru {g('temiz', 'dogru'):+.2f} (parti en çok %{maxgri:.1f})"]
        if s[(k, "hatali", "yakalama", "Toplam")].n:
            satirlar += [f"yakalama {d('hatali', 'yakalama'):+.2f}", f"oktav {d('hatali', 'oktav'):+.2f}", f"yarım {d('hatali', 'yarim'):+.2f}",
                         f"gri hata eşi {g('hatali', 'yakalama'):+.2f}"]
        print(f"- {k}: " + ", ".join(satirlar))


if __name__ == "__main__":
    main()
