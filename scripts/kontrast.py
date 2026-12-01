#!/usr/bin/env python3
"""tasarim/tokens.json renk çiftlerinin WCAG 2.2 kontrast oranları (1.4.3 yazı 4.5:1, 1.4.11 arayüz öğesi 3:1).
Sonuç karoları ve kartlar renk karışımı (color-mix %10) kullandığı için o çiftler de hesaplanır.
Kullanım: python3 scripts/kontrast.py  (eşiği tutmayan çift varsa 1 ile çıkar)"""
import json
import pathlib
import sys

T = json.loads((pathlib.Path(__file__).resolve().parent.parent / "tasarim/tokens.json").read_text())["renk"]


def lum(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    c = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in c]
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def oran(a, b):
    x, y = sorted([lum(a), lum(b)], reverse=True)
    return (x + 0.05) / (y + 0.05)


def karis(a, b, p):
    a, b = a.lstrip("#"), b.lstrip("#")
    return "#" + "".join("%02x" % round(int(a[i:i + 2], 16) * p + int(b[i:i + 2], 16) * (1 - p)) for i in (0, 2, 4))


# (ad, ön plan, arka plan, eşik); arka plan "x%10" = x rengi %10 + yüzey
CIFTLER = [
    ("metin / zemin", "metin", "zemin", 4.5),
    ("metin / yüzey", "metin", "yuzey", 4.5),
    ("soluk / zemin", "soluk", "zemin", 4.5),
    ("soluk / yüzey", "soluk", "yuzey", 4.5),
    ("soluk / yüzey2", "soluk", "yuzey2", 4.5),
    ("vurgu / zemin (bağlantı, seçili)", "vurgu", "zemin", 4.5),
    ("vurgu üstü / vurgu (birincil düğme)", "vurguUstu", "vurgu", 4.5),
    ("doğru / yüzey", "dogru", "yuzey", 4.5),
    ("yakın / yüzey", "yakin", "yuzey", 4.5),
    ("uzak / yüzey", "uzak", "yuzey", 4.5),
    ("doğru / doğru karosu", "dogru", "dogru%10", 4.5),
    ("yakın / yakın karosu", "yakin", "yakin%10", 4.5),
    ("uzak / uzak karosu", "uzak", "uzak%10", 4.5),
    ("hedef nota çubuğu / yüzey", "hedef", "yuzey", 1.0),
    ("denetim çizgisi / zemin", "cizgi", "zemin", 1.0),
]


def main():
    kotu = 0
    print("| Çift | Aydınlık | Karanlık | Eşik |")
    print("|---|---|---|---|")
    for ad, on, ark, esik in CIFTLER:
        hucre = []
        for tema in ("aydinlik", "karanlik"):
            p = T[tema]
            bg = karis(p[ark[:-3]], p["yuzey"], 0.10) if ark.endswith("%10") else p[ark]
            r = oran(p[on], bg)
            tut = r >= esik
            kotu += not tut
            hucre.append(f"{r:.2f}:1" + ("" if tut else " ✗"))
        print(f"| {ad} | {hucre[0]} | {hucre[1]} | {'—' if esik <= 1 else f'{esik}:1'} |")
    sys.exit(1 if kotu else 0)


if __name__ == "__main__":
    main()
