"""EK3 X2 (K-040 madde 2) kare kapısı keşfi, birleşik: hedef notaya bakmayan öznitelikler birlikte.
Her SwiftF0 sesli karesi (güven ≥ 0,5, nota anı) için: güven, kesintisiz dizi uzunluğu, düzey (dBFS, 32 ms) ve harmoniklik
(SwiftF0 periyodunda normalize öz ilinti; alçak bant < 1,5 kHz ve yüksek bant 1,5–5 kHz, 48 ms). Uzaktaki kaynak yankılıdır
(külliyatta DRR 6–12 dB düşük): yüksek bant harmonikliği düşmeli. Korist (temiz) kalan / yabancı geçen oranları; ölçüt değil,
eşik seçimi için. Kullanım:
  python3 -I scripts/x2_kapi_kesif2.py <külliyat/dev> <swift_f0 paket dizini> [parça sayısı] [ilk parça]"""
import sys, glob, os, json, itertools
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2
from x2_perde_karsilastir import Swift
from x2_kapi_kesif import diziler

YABANCI = ['x2/sus_konusma', 'x2/sus_tv', 'x2/sus_sarkici']


def bant(x, sr, alt, ust):
    X = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / sr)
    X[(f < alt) | (f > ust)] = 0
    return np.fft.irfft(X, len(x))


def harmoniklik(y, sr, t, hz, pen=0.048):
    """Her kare için y'nin t anındaki [pen] penceresinde 1/hz gecikmede normalize öz ilinti (en iyi ±1 örnek)."""
    w = int(pen * sr); out = np.full(len(t), np.nan)
    for i, (tt, f) in enumerate(zip(t, hz)):
        if not (f > 0): continue
        T = sr / f
        b = int(tt * sr - w / 2)
        if b < 0 or b + w + int(T) + 2 > len(y): continue
        a = y[b:b + w]
        best = -1.0
        for L in (int(np.floor(T)) - 1, int(np.floor(T)), int(np.ceil(T)), int(np.ceil(T)) + 1):
            if L < 1: continue
            c = y[b + L:b + L + w]
            d = np.sqrt(np.dot(a, a) * np.dot(c, c)) + 1e-12
            best = max(best, np.dot(a, c) / d)
        out[i] = best
    return out


def duzey(x, sr, t, pen=0.032):
    w = int(pen * sr); out = np.full(len(t), -120.0)
    for i, tt in enumerate(t):
        b = max(0, int(tt * sr - w / 2)); s = x[b:b + w]
        if len(s): out[i] = 10 * np.log10(np.mean(s ** 2) + 1e-12)
    return out


def ozellikler(sw, yol, et):
    x, sr = x2.wav_oku(yol)
    n16 = int(len(x) * 16000 / sr)
    a = np.interp(np.arange(n16) * sr / 16000, np.arange(len(x)), x).astype(np.float32)
    p, c = sw.s.run(['pitch', 'confidence'], {'audio': a[None], 'fmin': np.asarray(46.875, dtype=np.float32), 'fmax': np.asarray(2093.75, dtype=np.float32)})
    p, c = p[0].astype(np.float64), c[0].astype(np.float64)
    t = np.arange(len(c)) * 256 / 16000
    m = np.where(c >= 0.5, 69 + 12 * np.log2(np.maximum(p, 1e-6) / 440), np.nan)
    ic = np.zeros(len(t), bool)
    for n in et['notalar']:
        ic |= (t >= n['bas']) & (t < n['son'])
    sec = ~np.isnan(m) & ic
    uz = diziler(m)[sec]
    ts, hz = t[sec], p[sec]
    yuk = harmoniklik(bant(x, sr, 1500, 5000), sr, ts, hz)
    alc = harmoniklik(bant(x, sr, 60, 1500), sr, ts, hz)
    return np.stack([c[sec], uz.astype(float), duzey(x, sr, ts), alc, yuk], 1)


def main():
    kok, paket = sys.argv[1], sys.argv[2]
    say = int(sys.argv[3]) if len(sys.argv) > 3 else 15
    ilk = int(sys.argv[4]) if len(sys.argv) > 4 else 0
    sw = Swift(paket)
    veri = {}
    for d in sorted(glob.glob(kok + '/*/ses'))[ilk:ilk + say]:
        et = json.load(open(d + '/etiket.json'))
        for ad in ['temiz'] + YABANCI:
            veri.setdefault(ad, []).append(ozellikler(sw, f'{d}/{ad}.wav', et))
    for ad in veri: veri[ad] = np.concatenate(veri[ad])
    adlar = ['güven', 'dizi', 'düzey', 'harm_alçak', 'harm_yüksek']
    print('Öznitelik dağılımı (medyan; %10 / %90):')
    for j, a in enumerate(adlar):
        print(f'  {a:12s} ' + '  '.join(f'{k.split("/")[-1]}: {np.nanmedian(v[:, j]):.2f} ({np.nanpercentile(v[:, j], 10):.2f}/{np.nanpercentile(v[:, j], 90):.2f})' for k, v in veri.items()))
    # Birleşik eşik taraması: korist kalan ≥ %95 olanlar, yabancı geçenin en büyüğüne göre sıralı
    k = veri['temiz']
    sonuc = []
    for g, dz, hy, ha, dd in itertools.product((0.5, 0.7, 0.8, 0.9), (0, 7, 10, 13, 19), (-1, 0.3, 0.4, 0.5, 0.6, 0.7), (-1, 0.5, 0.7, 0.8), (-99, -35, -32, -30, -28)):
        def gec(v):
            h = np.nan_to_num(v[:, 4], nan=-1); l = np.nan_to_num(v[:, 3], nan=-1)
            return (v[:, 0] >= g) & (v[:, 1] >= dz) & (h >= hy) & (l >= ha) & (v[:, 2] >= dd)
        kal = np.mean(gec(k))
        if kal < 0.95: continue
        ys = [np.mean(gec(veri[a])) for a in YABANCI]
        sonuc.append((max(ys), kal, g, dz, hy, ha, dd, ys))
    sonuc.sort(key=lambda r: (r[0], -r[1]))
    print('\n| güven ≥ | dizi ≥ (kare, 16 ms) | harm. yüksek ≥ | harm. alçak ≥ | düzey ≥ (dBFS) | Korist kalan | Konuşma geçen | TV geçen | Farklı melodi geçen |')
    print('|---|---|---|---|---|---|---|---|---|')
    for r in sonuc[:15]:
        print(f'| {r[2]} | {r[3]} | {r[4]} | {r[5]} | {r[6]} | %{100*r[1]:.1f} | ' + ' | '.join(f'%{100*y:.1f}' for y in r[7]) + ' |')
    print('n (sesli kare):', {a: len(v) for a, v in veri.items()})


if __name__ == '__main__':
    main()
