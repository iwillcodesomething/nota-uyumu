#!/usr/bin/env python3
"""v6 K-095: tempo işareti şablonları (rakamlar, "=", "♩", "rit." …) Verovio'nun kendi çizdiği işaretlerden.

Külliyatla aynı çizim yolu (Verovio → SVG → `kulliyat_gravur.svg_duzelt` → cairosvg.svg2png) ile, külliyattan ve
test kümesinden bağımsız, el yapımı küçük bir MusicXML çizilir (her rakamı içeren metronom işaretleri ve italik
yavaşlama sözcükleri). Çizgi aralığı u ölçülür; her işaretin bileşenleri u = SABLON_U piksele (alan ortalamasıyla)
küçültülüp Kotlin kaynağı olarak yazılır (`core/.../omr/TempoSablonlari.kt`). Sabit veri; uygulama ağsız çalışır.

    PYTHONPATH=<cairosvg ya da yedeği> python3 scripts/v6_rakam_sablon.py

Not (K-094/K-095): bu makinede cairosvg yok; depo dışı yerel yedek (librsvg-2 + libcairo) PYTHONPATH ile verilir.
"""
import io, os, sys

import numpy as np
from PIL import Image

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(KOK, "scripts"))
import kulliyat_gravur as kg  # noqa: E402

SABLON_U = 14  # şablon ölçeği: porte çizgi aralığı (piksel)
OLCEK = 100    # çizim ölçeği (u ≈ 50 px)
CIKTI = os.path.join(KOK, "core/src/jvmMain/kotlin/com/notauyumu/core/omr/TempoSablonlari.kt")
METRONOM = [120, 34, 56, 78, 90]
SOZCUK = ["rit.", "rall.", "a tempo"]


def _xml():
    m = []
    n = 0
    for v in METRONOM:
        n += 1
        bas = '<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time><clef><sign>G</sign><line>2</line></clef></attributes>' if n == 1 else ""
        m.append(f'<measure number="{n}">{bas}<direction placement="above"><direction-type><metronome><beat-unit>quarter</beat-unit>'
                 f'<per-minute>{v}</per-minute></metronome></direction-type><sound tempo="{v}"/></direction>'
                 '<note><pitch><step>C</step><octave>5</octave></pitch><duration>4</duration><type>whole</type></note></measure>')
    for s in SOZCUK:
        n += 1
        m.append(f'<measure number="{n}"><direction placement="above"><direction-type><words font-style="italic">{s}</words></direction-type></direction>'
                 '<note><pitch><step>C</step><octave>5</octave></pitch><duration>4</duration><type>whole</type></note></measure>')
    return ('<?xml version="1.0"?><score-partwise version="3.1"><part-list><score-part id="P1"><part-name> </part-name></score-part>'
            '</part-list><part id="P1">' + "".join(m) + "</part></score-partwise>")


def _ciz():
    import cairosvg
    import verovio
    tk = verovio.toolkit()
    tk.setOptions({"font": "Leipzig", "scale": OLCEK, "pageWidth": 6000, "pageHeight": 1500, "pageMarginLeft": 100,
                   "pageMarginRight": 100, "pageMarginTop": 100, "pageMarginBottom": 100, "footer": "none", "header": "none",
                   "breaks": "none", "adjustPageHeight": True})
    if not tk.loadData(_xml()):
        raise RuntimeError("Verovio şablon MusicXML'ini okuyamadı")
    svg = kg.svg_duzelt(tk.renderToSVG(1))
    png = cairosvg.svg2png(bytestring=svg.encode("utf-8"), output_width=6000, background_color="white")
    return np.asarray(Image.open(io.BytesIO(png)).convert("L"), dtype=float)


def _etiketle(m):
    H, W = m.shape
    lab = np.zeros((H, W), int)
    kutular = []
    for y in range(H):
        for x in range(W):
            if m[y, x] and not lab[y, x]:
                n = len(kutular) + 1
                st = [(y, x)]; lab[y, x] = n; y0 = y1 = y; x0 = x1 = x
                while st:
                    cy, cx = st.pop()
                    y0, y1, x0, x1 = min(y0, cy), max(y1, cy), min(x0, cx), max(x1, cx)
                    for dy in (-1, 0, 1):
                        for dx in (-1, 0, 1):
                            yy, xx = cy + dy, cx + dx
                            if 0 <= yy < H and 0 <= xx < W and m[yy, xx] and not lab[yy, xx]:
                                lab[yy, xx] = n; st.append((yy, xx))
                kutular.append([x0, y0, x1 + 1, y1 + 1])
    return kutular


def main():
    a = _ciz()
    ink = np.clip((255 - a) / 255, 0, 1)
    say = (a < 128).sum(1)
    satir = np.where(say > 0.6 * say.max())[0]
    cizgiler = []
    for y in satir:
        if not cizgiler or y > cizgiler[-1][-1] + 1:
            cizgiler.append([y])
        else:
            cizgiler[-1].append(y)
    merkez = [np.mean(c) for c in cizgiler]
    if len(merkez) < 5:
        raise RuntimeError(f"porte çizgisi bulunamadı ({len(merkez)})")
    u = (merkez[4] - merkez[0]) / 4
    ust = merkez[0]
    # Porte üstündeki bölge: işaretler
    y0 = int(ust - 6 * u); y1 = int(ust - 0.15 * u)
    bolge = a[y0:y1] < 128
    k = _etiketle(bolge)
    k = [[b[0], b[1] + y0, b[2], b[3] + y0] for b in k if (b[3] - b[1]) * (b[2] - b[0]) > 4 and b[3] < y1 - y0 - 1]  # porteye değen (anahtar) dışarıda
    k.sort(key=lambda b: b[0])
    # Bileşenleri x örtüşmesiyle işaretlere topla ("=" iki çubuk, "i" noktası); boşluk > 0,6u yeni sözcük
    gruplar = []
    for b in k:
        if gruplar and b[0] < gruplar[-1][-1][2] - 1:
            gruplar[-1].append(b)
        else:
            gruplar.append([b])
    isaret = [[min(b[0] for b in g), min(b[1] for b in g), max(b[2] for b in g), max(b[3] for b in g)] for g in gruplar]
    if os.environ.get('SABLON_AYRINTI'): print([(b[0],b[2],b[3]-b[1]) for b in isaret])
    # Metronom: ♩ = d d (d) beşer kez; sonra sözcükler (italik, harfler bitişik değil → boşlukla birleştir)
    beklenen = []
    for v in METRONOM:
        beklenen += ["nota", "esit"] + list(str(v))
    glif = {}
    taban = None
    i = 0
    merk = []  # (ad, merkez x) metronom sırasıyla
    for ad in beklenen:
        b = isaret[i]; i += 1
        merk.append((ad, (b[0] + b[2]) / 2))
        if ad.isdigit():
            taban = b[3] if taban is None else taban
        glif.setdefault(ad, []).append(b)
    # Sözcükler: kalan işaretler, aralarındaki boşluk < 0,5u ise aynı sözcük
    kalan = isaret[i:]
    sozcukler = []
    for b in kalan:
        if sozcukler and b[0] - sozcukler[-1][2] < 0.5 * u:
            s = sozcukler[-1]; sozcukler[-1] = [s[0], min(s[1], b[1]), b[2], max(s[3], b[3])]
        else:
            sozcukler.append(b)
    # "a tempo": "a" ve "tempo" ayrı sözcük olabilir → birleştir (boşluk < 1,2u)
    birlesik = []
    for b in sozcukler:
        if len(birlesik) == 3 and b[0] - birlesik[-1][2] < 1.2 * u:
            s = birlesik[-1]; birlesik[-1] = [s[0], min(s[1], b[1]), b[2], max(s[3], b[3])]
        else:
            birlesik.append(b)
    if len(birlesik) != len(SOZCUK):
        raise RuntimeError(f"sözcük sayısı {len(birlesik)} ≠ {len(SOZCUK)}: {birlesik}")
    for ad, b in zip(["rit", "rall", "atempo"], birlesik):
        glif[ad] = [b]
    f = SABLON_U / u
    # Aralıklar (merkezden merkeze; rakamlar eş genişlikli): ♩ → "=", "=" → ilk rakam, rakam → rakam
    adim = {"nota": [], "esit": [], "rakam": []}
    for (a1, m1), (a2, m2) in zip(merk, merk[1:]):
        if a1 == "nota" and a2 == "esit": adim["nota"].append(m2 - m1)
        elif a1 == "esit" and a2.isdigit(): adim["esit"].append(m2 - m1)
        elif a1.isdigit() and a2.isdigit(): adim["rakam"].append(m2 - m1)
    adim = {k: float(np.median(v)) * f for k, v in adim.items()}
    kayit = []
    for ad, kutular in glif.items():
        b = kutular[0]  # ilk örnek (aynı yazı tipi; örnekler özdeş)
        x0, yy0, x1, yy1 = b[0] - 1, b[1] - 1, b[2] + 1, b[3] + 1
        im = Image.fromarray((ink[yy0:yy1, x0:x1] * 255).astype(np.uint8))
        w = max(1, int(round((x1 - x0) * f))); h = max(1, int(round((yy1 - yy0) * f)))
        k2 = np.asarray(im.resize((w, h), Image.BOX), dtype=float) / 255
        dy = int(round((yy1 - taban) * f))  # alt kenarın tabandan uzaklığı (aşağı +)
        satirlar = ["".join(str(min(9, int(v * 9.999))) for v in r) for r in k2]
        kayit.append((ad, w, h, dy, satirlar))
    ad_kt = {"nota": "NOTA", "esit": "ESIT", "rit": "RIT", "rall": "RALL", "atempo": "ATEMPO"}
    with open(CIKTI, "w", encoding="utf-8") as o:
        o.write("package com.notauyumu.core.omr\n\n")
        o.write("// ÜRETİLDİ: scripts/v6_rakam_sablon.py (K-095). Elle değiştirmeyin.\n")
        o.write("// Verovio'nun külliyatla aynı yolla çizdiği tempo işaretleri; u = %d px, mürekkep 0–9.\n\n" % SABLON_U)
        o.write("internal object TempoSablonlari {\n")
        o.write("    const val U = %d\n\n" % SABLON_U)
        o.write("    /** Merkezden merkeze aralık (px): ♩ → \"=\", \"=\" → ilk rakam, rakam → rakam (eş genişlikli rakamlar). */\n")
        o.write("    const val NOTA_ADIM = %.2f\n    const val ESIT_ADIM = %.2f\n    const val RAKAM_ADIM = %.2f\n\n" % (adim["nota"], adim["esit"], adim["rakam"]))
        o.write("    /** [ad], genişlik, yükseklik, alt kenarın rakam tabanından uzaklığı (aşağı +), satırlar. */\n")
        o.write("    class Sablon(val ad: String, val w: Int, val h: Int, val altTaban: Int, satirlar: List<String>) {\n")
        o.write("        val m: FloatArray = FloatArray(w * h) { satirlar[it / w][it % w].digitToInt() / 9f }\n    }\n\n")
        for ad, w, h, dy, satirlar in sorted(kayit, key=lambda r: r[0]):
            isim = ("R" + ad) if ad.isdigit() else ad_kt[ad]
            o.write(f'    val {isim} = Sablon("{ad}", {w}, {h}, {dy}, listOf(\n')
            for s in satirlar:
                o.write(f'        "{s}",\n')
            o.write("    ))\n")
        o.write("\n    val RAKAMLAR = listOf(" + ", ".join(f"R{d}" for d in range(10)) + ")\n")
        o.write("}\n")
    print(f"aralıklar {adim}")
    print(f"u = {u:.2f} px, {len(kayit)} şablon → {os.path.relpath(CIKTI, KOK)}")
    for ad, w, h, dy, _ in sorted(kayit):
        print(f"  {ad}: {w}x{h} alt {dy}")


if __name__ == "__main__":
    main()
