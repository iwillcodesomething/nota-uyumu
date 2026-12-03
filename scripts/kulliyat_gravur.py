#!/usr/bin/env python3
"""Görev 7 Ek 1 §2.2 (2): OMR için gravür çeşitliliği ve bozulma benzetimi.

Verovio (LGPL-3.0, yalnız üretimde; uygulamaya girmez) ile farklı sayfa düzenleri, yazı tipleri (Leipzig, Bravura,
Petaluma, Gootville), porte boyutları ve sistem başına porte sayıları (açık/kapalı porte) çizilir; cairosvg ile
PNG'ye çevrilir. Bozulmalar: taranmış sayfa (eğim, bulanıklık, gürültü, kontrast, JPEG), telefon fotoğrafı
(perspektif, eğim, gölge, kâğıt eğriliği, masa arka planı), düşük çözünürlük. Her şey verilen tohumdan.
"""
import io, re

import numpy as np
from PIL import Image, ImageFilter

import kulliyat_nota as kn

FONTLAR = ["Leipzig", "Bravura", "Petaluma", "Gootville"]
SAYFALAR = {"A4": (2100, 2970), "Letter": (2159, 2794), "A4-yatay": (2970, 2100)}
BOZULMALAR = ["temiz", "tarama", "telefon", "dusuk"]
# SMuFL metronom glifleri → DejaVu karşılıkları (cairosvg gömülü müzik yazı tipini metin içinde kullanamıyor)
METRONOM = {"": "♩", "": "♪", "": "♩", "": "."}


def svg_duzelt(svg):
    def degis(m):
        metin = "".join(METRONOM.get(c, "♩") for c in m.group(3))
        return f'<tspan font-family="DejaVu Sans" font-size="{int(int(m.group(2)) * 0.6)}px"> {metin}</tspan>'
    return re.sub(r'<tspan font-family="(Leipzig|Bravura|Petaluma|Gootville|Leland)" font-size="(\d+)px">([^<]*)</tspan>', degis, svg)


def duzen_rastgele(rnd, p):
    ses_sayisi = sum(1 for l in p.partiler if not l.eslik)
    return {
        "font": rnd.choice(FONTLAR),
        "olcek": rnd.randrange(28, 56),
        "sayfa": rnd.choices(list(SAYFALAR), [0.6, 0.25, 0.15])[0],
        "kapali": ses_sayisi >= 3 and rnd.random() < 0.35,
        "genislik_px": rnd.choice([1240, 1654, 2480]),
        "sistem_araligi": rnd.randrange(6, 18),
        "porte_araligi": rnd.randrange(6, 14),
        "kenar": rnd.randrange(50, 150),
        "bozulma": rnd.choices(BOZULMALAR, [0.25, 0.3, 0.3, 0.15])[0],
    }


def sayfalari_ciz(p, duzen):
    import cairosvg
    import verovio
    tk = verovio.toolkit()
    w, h = SAYFALAR[duzen.get("sayfa", "A4")]
    k = duzen.get("kenar", 100)
    tk.setOptions({"font": duzen["font"], "scale": duzen["olcek"], "pageWidth": w, "pageHeight": h,
                   "pageMarginLeft": k, "pageMarginRight": k, "pageMarginTop": k, "pageMarginBottom": k,
                   "spacingSystem": duzen.get("sistem_araligi", 12), "spacingStaff": duzen.get("porte_araligi", 8),
                   "footer": "none", "header": "auto", "breaks": "auto", "adjustPageHeight": False})
    if not tk.loadData(kn.musicxml(p, kapali=duzen.get("kapali", False))):
        raise RuntimeError(f"{p.kimlik}: Verovio MusicXML'i okuyamadı")
    out = []
    for i in range(1, tk.getPageCount() + 1):
        png = cairosvg.svg2png(bytestring=svg_duzelt(tk.renderToSVG(i)).encode("utf-8"), output_width=duzen["genislik_px"],
                               background_color="white")
        out.append(Image.open(io.BytesIO(png)).convert("L"))
    return out


def _jpeg(im, q):
    b = io.BytesIO()
    im.save(b, "JPEG", quality=int(q))
    return Image.open(io.BytesIO(b.getvalue())).convert("L")


def _perspektif(dst, src):
    """PIL PERSPECTIVE katsayıları: çıktı noktası (dst) → girdi noktası (src)."""
    A, B = [], []
    for (x, y), (u, v) in zip(dst, src):
        A += [[x, y, 1, 0, 0, 0, -u * x, -u * y], [0, 0, 0, x, y, 1, -v * x, -v * y]]
        B += [u, v]
    return np.linalg.solve(np.array(A, float), np.array(B, float)).tolist()


def boz(im, tur, rnd):
    if tur == "temiz":
        return im
    g = np.random.default_rng(rnd.randrange(1 << 32))
    W, H = im.size
    if tur == "tarama":
        x = im.rotate(rnd.uniform(-0.8, 0.8), resample=Image.BICUBIC, fillcolor=255)
        x = x.filter(ImageFilter.GaussianBlur(rnd.uniform(0.4, 1.2)))
        a = np.asarray(x, dtype=float) / 255
        kagit, murekkep = rnd.uniform(0.86, 0.98), rnd.uniform(0.0, 0.2)
        a = murekkep + (kagit - murekkep) * a ** rnd.uniform(0.7, 1.4)
        a += g.normal(0, rnd.uniform(0.015, 0.06), a.shape)
        lekeler = g.random(a.shape) < rnd.uniform(0, 0.0015)
        a[lekeler] = murekkep
        x = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8))
        return _jpeg(x, rnd.uniform(35, 85))
    if tur == "telefon":
        a = np.asarray(im, dtype=float) / 255
        # kâğıt eğriliği: sütun başına dikey kayma (cilt tarafına doğru artar)
        egri = rnd.uniform(0.004, 0.025) * H
        xs = np.arange(W) / W
        kayma = egri * (xs ** 2 if rnd.random() < 0.5 else (1 - xs) ** 2) + rnd.uniform(-0.3, 0.3) * egri * np.sin(np.pi * xs)
        yy = np.clip((np.arange(H)[:, None] - kayma[None, :]).round().astype(int), 0, H - 1)
        a = a[yy, np.arange(W)[None, :]]
        x = Image.fromarray((a * 255).astype(np.uint8))
        x = x.rotate(rnd.uniform(-6, 6), resample=Image.BICUBIC, fillcolor=255)
        # perspektif: köşeler sayfa boyunun %0–7'si kadar içeri/dışarı
        d = [(rnd.uniform(0, 0.07) * W, rnd.uniform(0, 0.07) * H) for _ in range(4)]
        dst = [(d[0][0], d[0][1]), (W - d[1][0], d[1][1]), (W - d[2][0], H - d[2][1]), (d[3][0], H - d[3][1])]
        masa = int(rnd.uniform(40, 140))
        x = x.transform((W, H), Image.PERSPECTIVE, _perspektif(dst, [(0, 0), (W, 0), (W, H), (0, H)]), Image.BICUBIC, fillcolor=masa)
        a = np.asarray(x, dtype=float) / 255
        # gölge ve düzensiz ışık: bir yönden doğrusal karartma + yumuşak leke
        yon = rnd.uniform(0, 2 * np.pi)
        X, Y = np.meshgrid(np.linspace(-1, 1, W), np.linspace(-1, 1, H))
        golge = 1 - rnd.uniform(0.15, 0.45) * np.clip((X * np.cos(yon) + Y * np.sin(yon) + 1) / 2, 0, 1) ** 2
        cx, cy = rnd.uniform(-1, 1), rnd.uniform(-1, 1)
        golge *= 1 - rnd.uniform(0, 0.25) * np.exp(-((X - cx) ** 2 + (Y - cy) ** 2) / rnd.uniform(0.05, 0.4))
        a = a * golge * rnd.uniform(0.85, 1.0)
        a += g.normal(0, rnd.uniform(0.01, 0.04), a.shape)
        x = Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(rnd.uniform(0.3, 1.0)))
        return _jpeg(x, rnd.uniform(60, 90))
    if tur == "dusuk":
        oran = rnd.uniform(0.4, 0.6)
        x = im.filter(ImageFilter.GaussianBlur(0.6)).resize((int(W * oran), int(H * oran)), Image.BILINEAR)
        return _jpeg(x, rnd.uniform(50, 85))
    raise ValueError(tur)
