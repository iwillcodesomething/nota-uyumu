#!/usr/bin/env python3
"""G7 A5: doğru başlangıcı bulunamayan notaları elle (görselle) karara bağlamak için inceleme görselleri ve öneri.

Girdi: TempoGercekTest'in TEMPO_TUM_DIZIN dökümü (tum-<kayıt>.json: kayıttaki bütün notalar, adaylar, son doğru zaman) ve
ses dosyası (testdata-ozel/ses/<kayıt>). Hiçbir şey repoya yazılmaz; görseller ve öneriler testdata-ozel/ altına.

Doğru başlangıcı olmayan notaların çoğu aynı perdenin tekrarı (legato hece): perde değişmez, akı ve perdeye özgü enerji
yükselişi tepki vermez. Dördüncü, bağımsız bir kanıt kullanılır: hece sınırı. Notanın perdesinin ilk 4 harmoniğindeki
enerji (E) hece sınırında çukur yapar (ünsüz), yüksek bantta (2,5–8 kHz) ünsüz patlaması (H) görülür. Öneri: pencerede
E'nin en derin çukurundan (≥ 3 dB) sonra E'nin çukur derinliğinin yarısını geri kazandığı an. Uygulamanın zamanı yalnız
pencereyi ortalamak için kullanılır (TempoGercekTest ile aynı), seçimde kullanılmaz.

Panel: üstte perde satırları (notanın perdesi ±6 yarım ses, üstte 2. harmoniği ±1; perdenin en büyüğüne göre 40 dB
ölçek), notanın perdesi yeşil çizgi; altta E (beyaz) ve H (mor) eğrileri.
Dikey işaretler: kırmızı = öneri, sarı noktalı = pencere sınırları, gri kısa = komşu notaların uygulama zamanları.
Uygulamanın zamanı gösterilmez (karar ona bakmadan verilir).

Kullanım: tempo_etiket_gorsel.py <tum-kayıt.json> <ses dosyası> <çıktı dizini> [--hepsi]
Çıktı: <çıktı>/levha-NN.png (6 nota), <çıktı>/oneriler.json (anahtar → öneri, çukur derinliği, panel no).
"""
import json
import math
import os
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw

SR = 22050
HOP = 128
NFFT = 2048


def coz(yol):
    ham = subprocess.run(["ffmpeg", "-v", "quiet", "-i", yol, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"], capture_output=True, check=True).stdout
    return np.frombuffer(ham, dtype=np.float32)


def stft(x):
    w = np.hanning(NFFT).astype(np.float32)
    n = 1 + (len(x) - NFFT) // HOP
    kare = np.lib.stride_tricks.as_strided(x, shape=(n, NFFT), strides=(x.strides[0] * HOP, x.strides[0]))
    return np.abs(np.fft.rfft(kare * w, axis=1)).astype(np.float32)


def hz(midi):
    return 440.0 * 2 ** ((midi - 69) / 12)


def bant(spek, f0, f1):
    a = max(1, int(f0 * NFFT / SR)); b = max(a + 1, int(math.ceil(f1 * NFFT / SR)))
    return spek[:, a:b]


def harmonik(spek, midi, h=4):
    e = np.zeros(spek.shape[0], dtype=np.float64)
    for k in range(1, h + 1):
        f = hz(midi) * k
        e += (bant(spek, f * 2 ** (-0.4 / 12), f * 2 ** (0.4 / 12)) ** 2).sum(axis=1)
    return 10 * np.log10(e + 1e-9)


def yumusat(v, k=5):
    return np.convolve(v, np.ones(k) / k, mode="same")


def oneri(E, t, a, b):
    """[a, b] penceresinde E'nin en derin çukuru (iki yandaki en büyüğe göre ≥ 3 dB) ve sonrasında yarı derinlik."""
    i0 = np.searchsorted(t, a); i1 = np.searchsorted(t, b)
    if i1 - i0 < 10:
        return None, 0.0
    en = None
    for i in range(i0 + 3, i1 - 3):
        if E[i] > E[i - 1] or E[i] > E[i + 1]:
            continue
        sol = E[max(i0, i - 26):i].max(); sag = E[i + 1:min(i1, i + 26)].max()
        d = min(sol, sag) - E[i]
        if d >= 3 and (en is None or d > en[1]):
            en = (i, d)
    if en is None:
        return None, 0.0
    i, d = en
    hedef = E[i] + d / 2
    j = i
    while j < i1 - 1 and E[j] < hedef:
        j += 1
    return float(t[j]), float(d)


def main():
    tum, ses, cikti = sys.argv[1], sys.argv[2], sys.argv[3]
    hepsi = "--hepsi" in sys.argv
    os.makedirs(cikti, exist_ok=True)
    notalar = json.load(open(tum, encoding="utf-8"))["notalar"]
    x = coz(ses)
    spek = stft(x)
    t = (np.arange(spek.shape[0]) * HOP + NFFT / 2) / SR
    H = yumusat(10 * np.log10((bant(spek, 2500, 8000) ** 2).sum(axis=1) + 1e-9))
    hedef = [n for n in notalar if hepsi or n.get("dogru") is None]
    uyg = sorted(n["uyg"] for n in notalar)
    sonuc = {}
    gen, yuk = 520, 300
    for lv in range(0, len(hedef), 6):
        img = Image.new("RGB", (gen * 2, yuk * 3), "black")
        g = ImageDraw.Draw(img)
        for k, n in enumerate(hedef[lv:lv + 6]):
            ox, oy = (k % 2) * gen, (k // 2) * yuk
            u = n["uyg"]
            i = uyg.index(u)
            onceki = uyg[i - 1] if i > 0 else u - 1.5
            sonraki = uyg[i + 1] if i + 1 < len(uyg) else u + 1.5
            a = max(u - 0.6, (onceki + u) / 2); b = min(u + 0.6, (u + sonraki) / 2)
            g0, g1 = u - 0.6, u + 0.6
            E = yumusat(harmonik(spek, n["midi"]))
            o, d = oneri(E, t, a, b)
            sonuc[n["anahtar"]] = {"midi": n["midi"], "perde": n["perde"], "onceki": n["onceki"], "oneri": o, "cukur_db": round(d, 1),
                                   "levha": lv // 6, "panel": k, "pencere": [round(a, 3), round(b, 3)], "uyg": u}
            i0, i1 = np.searchsorted(t, g0), np.searchsorted(t, g1)
            sut = np.arange(i0, i1)
            if len(sut) == 0:
                continue

            def px(z):
                return ox + int((z - g0) / (g1 - g0) * (gen - 4))
            # perde satırları: notanın perdesi ±6 yarım ses ve 2. harmoniği (bir oktav yukarısı) ±1
            alt = n["midi"] - 6
            sira = list(range(alt, alt + 13)) + [n["midi"] + 11, n["midi"] + 12, n["midi"] + 13]
            satir = len(sira); sy = 11
            ref = bant(spek[sut], hz(n["midi"]) * 2 ** (-0.5 / 12), hz(n["midi"]) * 2 ** (0.5 / 12)).max()
            for r, m in enumerate(sira):
                v = (bant(spek[sut], hz(m) * 2 ** (-0.5 / 12), hz(m) * 2 ** (0.5 / 12)).max(axis=1)) / max(ref, 1e-9)
                v = np.clip(1 + np.log10(v + 1e-6) / 2, 0, 1)
                for c, val in zip(sut, v):
                    xx = px(t[c]); yy = oy + (satir - 1 - r) * sy
                    g.rectangle([xx, yy, xx + 1, yy + sy - 1], fill=(int(255 * val),) * 3)
            ry = oy + (satir - 1 - 6) * sy + sy // 2
            g.line([ox, ry, ox + 8, ry], fill=(0, 255, 0), width=2)
            # E ve H eğrileri
            ey0 = oy + satir * sy + 5; eh = yuk - satir * sy - 25
            for vv, renk in ((E, (255, 255, 255)), (H, (200, 80, 255))):
                seg = vv[sut]; lo, hi = seg.min(), seg.max()
                pts = [(px(t[c]), ey0 + eh - int((vv[c] - lo) / max(1e-6, hi - lo) * eh)) for c in sut]
                g.line(pts, fill=renk, width=1)
            for z in (a, b):
                for yy in range(oy, oy + yuk - 20, 6):
                    g.point((px(z), yy), fill=(255, 220, 0))
            for z in uyg:
                if g0 < z < g1 and z != u:
                    g.line([px(z), oy + yuk - 22, px(z), oy + yuk - 15], fill=(150, 150, 150))
            if o is not None:
                g.line([px(o), oy, px(o), oy + yuk - 20], fill=(255, 0, 0))
            # 0,1 sn ölçek çizgileri
            z = math.ceil(g0 * 10) / 10
            while z < g1:
                g.line([px(z), oy + yuk - 14, px(z), oy + yuk - 10 if round(z * 10) % 5 else oy + yuk - 6], fill=(120, 120, 255))
                z += 0.1
            g.text((ox + 12, oy + 2), f"{lv // 6}.{k} {n['anahtar']} {n['perde']} (önce {n['onceki']}) {g0:.2f}-{g1:.2f} çukur {d:.1f} dB", fill=(255, 255, 0))
            g.rectangle([ox, oy, ox + gen - 1, oy + yuk - 1], outline=(80, 80, 80))
        img.save(os.path.join(cikti, f"levha-{lv // 6:02d}.png"))
    json.dump(sonuc, open(os.path.join(cikti, "oneriler.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"{len(hedef)} nota, {sum(1 for v in sonuc.values() if v['oneri'] is not None)} öneri, {math.ceil(len(hedef) / 6)} levha")


if __name__ == "__main__":
    main()
