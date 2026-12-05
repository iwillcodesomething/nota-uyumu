#!/usr/bin/env python3
"""K-071: okunamayan form işareti için telifsiz sentetik eser (FormDuzeltmeTest'in "toplamEksik ≥ 1" şartı).

Kendi küçük bestemiz (tohumlu, Do majör, 4/4, tek ses, 16 ölçü, sistem başına 4 ölçü) Verovio ile çizilir:
tekrar sonu 4, segno 5, "To Coda ⊕" 8'in sonu, "D.S. al Coda" 12, Coda ⊕ 13. Segno/Coda simgeleri basılı koro
notalarındaki boyuta büyütülür (SIMGE_OLCEK; Verovio'nun varsayılanı 0,72 küçük). Sonra yalnız "To Coda"nın ⊕
simgesinin üstüne mürekkep lekesi basılır (simgenin kutusu, aynı SVG'de o simge kırmızıya boyanarak bulunur; düzen
değişmez); başka hiçbir şey bozulmaz. Denetim (05.12.2026, Tesseract yok): --temiz çizimde FormOkumaTest 5/5 işaret,
lekelide 4/5 (eksik yalnız codayaGit@8). Çıktı gerçek eserlerle aynı düzende:
  <ozel>/cikti/sayfalar/<AD>/sayfa-01.png  (1920 px genişlik, gri)
  <ozel>/dogru/form/<AD>.json              (doğru form)
Gerçek eser değildir; telifsiz, bu betikle yeniden üretilir (VERI-ENVANTERI B). Deterministik: aynı tohum → aynı PNG.
Kullanım: python3 scripts/form_sentetik_uret.py [--ozel testdata-ozel] [--tohum 71] [--temiz]
  --temiz: lekesiz çizim (denetim: okuma kodu bozulmamış simgeyi okuyor mu?).
"""
import argparse, io, json, os, random, re

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

AD = "sentetik_form_coda"
OLCU = 16
DOGRU = {"tekrarBas": [], "tekrarSon": [4], "dolaplar": [], "segno": 5, "coda": 13, "codayaGit": 8, "ds": 12, "dc": None, "fine": None}
BOZULAN = "codayaGit@8"  # "To Coda" ⊕ simgesi
PERDELER = [("C", 4), ("D", 4), ("E", 4), ("F", 4), ("G", 4), ("A", 4), ("B", 4), ("C", 5), ("D", 5), ("E", 5)]
RITIMLER = [[4, 4, 4, 4], [8, 4, 4], [4, 4, 8], [8, 8], [4, 4, 4, 4]]  # divisions=4 (çeyrek = 4)
TUR = {4: "quarter", 8: "half", 16: "whole"}
SIMGE_OLCEK = 1.1


def melodi(rnd):
    """Ölçü başına (perde indeksi, süre) listesi; adım adım yürüyen, son ölçüsü tam nota Do."""
    out, i = [], 2
    for m in range(1, OLCU + 1):
        if m in (4, 16):
            out.append([(0 if m == 16 else 4, 16)])
            i = 4
            continue
        ol = []
        # 8 ve 12: işaretler son çeyreğin üstüne yazılır (ölçü sonundaki yönergeden Verovio boş ölçü çiziyor)
        for d in ([8, 4, 4] if m in (8, 12) else rnd.choice(RITIMLER)):
            i = max(0, min(len(PERDELER) - 1, i + rnd.choice([-2, -1, -1, 1, 1, 2])))
            ol.append((i, d))
        out.append(ol)
    return out


def yon(icerik, yer="above"):
    return f'<direction placement="{yer}"><direction-type>{icerik}</direction-type></direction>'


def musicxml(mel):
    o = ['<?xml version="1.0" encoding="UTF-8"?>',
         '<score-partwise version="4.0"><work><work-title>Form Denemesi</work-title></work>',
         '<identification><creator type="composer">Nota Uyumu (sentetik)</creator></identification>',
         '<part-list><score-part id="P1"><part-name>Soprano</part-name></score-part></part-list><part id="P1">']
    for m, ol in enumerate(mel, 1):
        o.append(f'<measure number="{m}">')
        if m > 1 and (m - 1) % 4 == 0:
            o.append('<print new-system="yes"/>')
        if m == 1:
            o.append('<attributes><divisions>4</divisions><key><fifths>0</fifths></key><time><beats>4</beats><beat-type>4</beat-type></time>'
                     '<clef><sign>G</sign><line>2</line></clef></attributes>')
        if m == 5:
            o.append(yon('<segno/>'))
        if m == 13:
            o.append(yon('<coda/>'))
        for j, (k, d) in enumerate(ol):
            if j == len(ol) - 1 and m == 8:  # önce simge, sonra metin (tek yönergede ya da ters sırada Verovio simgeyi düşürüyor)
                o.append(yon('<coda/>'))
                o.append(yon('<words>To Coda</words>'))
            if j == len(ol) - 1 and m == 12:
                o.append(yon('<words>D.S. al Coda</words>', "below"))
            st, oc = PERDELER[k]
            o.append(f'<note><pitch><step>{st}</step><octave>{oc}</octave></pitch><duration>{d}</duration><voice>1</voice><type>{TUR[d]}</type></note>')
        if m == 4:
            o.append('<barline location="right"><bar-style>light-heavy</bar-style><repeat direction="backward"/></barline>')
        if m == 12:
            o.append('<barline location="right"><bar-style>light-light</bar-style></barline>')
        if m == OLCU:
            o.append('<barline location="right"><bar-style>light-heavy</bar-style></barline>')
        o.append('</measure>')
    o.append('</part></score-partwise>')
    return "\n".join(o)


def svg(xml):
    import verovio
    tk = verovio.toolkit()
    tk.setOptions({"font": "Leipzig", "scale": 40, "pageWidth": 2100, "pageHeight": 2970, "pageMarginLeft": 100,
                   "pageMarginRight": 100, "pageMarginTop": 100, "breaks": "encoded", "spacingSystem": 14,
                   "adjustPageHeight": False, "header": "none", "footer": "none"})
    if not tk.loadData(xml):
        raise SystemExit("Verovio MusicXML'i yükleyemedi")
    if tk.getPageCount() != 1:
        raise SystemExit(f"tek sayfa bekleniyordu: {tk.getPageCount()}")
    # Segno/Coda simgeleri basılı koro notalarındaki boyutta (Verovio 0,72 ölçekle küçük çiziyor): ölçek SIMGE_OLCEK
    return re.sub(r'(class="repeatMark">\s*<use [^>]*scale\()0\.72, 0\.72\)', rf'\g<1>{SIMGE_OLCEK}, {SIMGE_OLCEK})', tk.renderToSVG(1))


def png(s):
    import cairosvg
    im = Image.open(io.BytesIO(cairosvg.svg2png(bytestring=s.encode("utf-8"), output_width=1920))).convert("RGBA")
    return Image.alpha_composite(Image.new("RGBA", im.size, "white"), im).convert("RGB")


def coda_git_boya(s):
    """'To Coda' ⊕'su: belgede ilk Coda glifi (E048) taşıyan repeatMark; aynı SVG'de kırmızıya boyanır (düzen değişmez)."""
    gs = list(re.finditer(r'<g id="[^"]+" class="repeatMark">\s*<use xlink:href="#E048', s))
    if len(gs) != 2:
        raise SystemExit(f"iki Coda simgesi bekleniyordu: {len(gs)}")
    i = gs[0].start() + 3  # "<g " ardı
    return s[:i] + 'fill="#FF0000" color="#FF0000" ' + s[i:]


def leke(im, kutu, rnd):
    """Kutuyu tümüyle örten, enine yayılmış düzensiz mürekkep lekesi (delikleri doldurur; Coda da segno da sayılmaz)."""
    x0, y0, x1, y1 = kutu
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    w, h = (x1 - x0) * 0.85 + 6, (y1 - y0) * 0.6 + 4
    if 2 * w < 1.3 * 2 * h:
        w = 1.3 * h
    d = ImageDraw.Draw(im)
    noktalar = []
    for k in range(24):
        a = 2 * np.pi * k / 24
        r = 1.0 + rnd.uniform(-0.08, 0.12)
        noktalar.append((cx + w * r * np.cos(a), cy + h * r * np.sin(a)))
    d.polygon(noktalar, fill=20)
    # Kenar yumuşaması (taranmış lekeye benzesin); yalnız lekenin çevresinde
    pay = 6
    b = (int(cx - w - pay), int(cy - h - pay), int(cx + w + pay), int(cy + h + pay))
    im.paste(im.crop(b).filter(ImageFilter.GaussianBlur(1.0)), b[:2])
    return im


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ozel", default=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "testdata-ozel"))
    ap.add_argument("--tohum", type=int, default=71)
    ap.add_argument("--temiz", action="store_true", help="lekesiz (denetim)")
    ap.add_argument("--ad", default=AD)
    a = ap.parse_args()
    rnd = random.Random(a.tohum)
    mel = melodi(rnd)
    s = svg(musicxml(mel))
    tam = png(s).convert("L")
    r = np.asarray(png(coda_git_boya(s)), dtype=int)
    kirmizi = np.argwhere((r[:, :, 0] > 150) & (r[:, :, 1] < 100) & (r[:, :, 2] < 100))
    if len(kirmizi) == 0:
        raise SystemExit("To Coda simgesi bulunamadı")
    (y0, x0), (y1, x1) = kirmizi.min(0), kirmizi.max(0)
    im = tam if a.temiz else leke(tam.copy(), (int(x0), int(y0), int(x1), int(y1)), rnd)
    hedef = os.path.join(a.ozel, "cikti", "sayfalar", a.ad)
    os.makedirs(hedef, exist_ok=True)
    im.save(os.path.join(hedef, "sayfa-01.png"), optimize=False)
    df = os.path.join(a.ozel, "dogru", "form")
    os.makedirs(df, exist_ok=True)
    with open(os.path.join(df, a.ad + ".json"), "w", encoding="utf-8") as f:
        json.dump(DOGRU, f, ensure_ascii=False)
    print(f"{a.ad}: {im.size[0]}x{im.size[1]}, bozulan {BOZULAN if not a.temiz else 'yok'} kutu=({x0},{y0})–({x1},{y1}) → {hedef}")


if __name__ == "__main__":
    main()
