"""X2.3 keşif: SwiftF0 ve YIN (PitchTracker'ın numpy eşi) perde doğruluğu (RPA ±50 c), sentetik külliyat.
Doğru perde: notanın iç kısmında (başından 80 ms, sonundan 40 ms atılır) midi + merkez_cent/100 (+ hata_cent hatalıda).
Kullanım: python3 -I rpa.py <külliyat/dev> <swift_f0 paket dizini> [parça sayısı]"""
import sys, glob, json, os
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2
import onnxruntime as ort

def yin_izle(x, sr, window=1024, hop=512, guven=0.75, esik=0.12, fmin=60.0, fmax=1300.0):
    maxTau = min(window // 2, int(sr / fmin) + 2); minTau = max(2, int(sr / fmax)); w = window - maxTau
    zaman, midi = [], []
    buf = []
    for son in range(window, len(x) + 1, hop):
        f = x[son - window:son].astype(np.float64)
        rms = np.sqrt(np.mean(f ** 2))
        m = np.nan
        if rms >= 0.008:
            d = np.array([np.sum((f[:w] - f[t:t + w]) ** 2) for t in range(1, maxTau + 1)])
            d = np.concatenate([[0.0], d])
            run = np.cumsum(d[1:]); dn = np.ones_like(d)
            dn[1:] = np.where(run == 0, 1.0, d[1:] * np.arange(1, maxTau + 1) / np.where(run == 0, 1, run))
            found = -1; t = minTau
            while t <= maxTau:
                if dn[t] < esik:
                    while t + 1 <= maxTau and dn[t + 1] < dn[t]: t += 1
                    found = t; break
                t += 1
            if found < 0:
                b = minTau + int(np.argmin(dn[minTau:maxTau + 1]))
                found = b if dn[b] <= 0.35 else -1
            if found > 0:
                for k in (5, 4, 3, 2):
                    h = found / k
                    if h < minTau: continue
                    a, bb = max(minTau, int(h - 2)), min(maxTau, int(h + 2) + 1)
                    tt = a + int(np.argmin(dn[a:bb + 1]))
                    if dn[tt] <= max(esik * 1.6, dn[found] + 0.08): found = tt; break
                if 1 <= found < maxTau:
                    s0, s1, s2 = dn[found - 1], dn[found], dn[found + 1]; den = 2 * (2 * s1 - s2 - s0)
                    bt = found + (s2 - s0) / den if den != 0 else found
                else: bt = found
                fr = sr / bt
                if fmin <= fr <= fmax and 1 - min(max(dn[found], 0), 1) > guven:
                    m = 69 + 12 * np.log2(fr / 440)
        # medyan süzgeci (5)
        if np.isnan(m): buf = []; sm = np.nan
        else:
            buf.append(m); buf = buf[-5:]; sm = m if len(buf) < 3 else sorted(buf)[len(buf) // 2]
        zaman.append((son - window / 2) / sr); midi.append(sm)
    return np.array(zaman), np.array(midi)

class Swift:
    def __init__(self, paket):
        self.s = ort.InferenceSession(paket + '/swift_f0/model.onnx', providers=['CPUExecutionProvider'])
    def __call__(self, x, sr, esik=0.5):
        n16 = int(len(x) * 16000 / sr)
        a = np.interp(np.arange(n16) * sr / 16000, np.arange(len(x)), x).astype(np.float32)
        p, c = self.s.run(['pitch', 'confidence'], {'audio': a[None], 'fmin': np.asarray(46.875, dtype=np.float32), 'fmax': np.asarray(2093.75, dtype=np.float32)})
        p, c = p[0].astype(np.float64), c[0].astype(np.float64)
        n = len(c); t = np.arange(n) * 256 / 16000  # paketin _timestamps tanımı
        m = np.where(c >= esik, 69 + 12 * np.log2(np.maximum(p, 1e-6) / 440), np.nan)
        return t, m

def dogru_perde(et, hatali):
    out = []
    for n in et['notalar']:
        if n.get('midi') is None: continue
        b, s = n['bas'] + 0.08, n['son'] - 0.04
        if s - b < 0.05: continue
        out.append((b, s, n['midi'] + (n['dogal_cent'] + n['kayma_cent'] + (n['hata_cent'] if hatali else 0)) / 100))
    return out

def rpa(t, m, dogru, vib):
    tam = ses = top = genis = nota = nota_dogru = 0
    for b, s, p in dogru:
        sel = (t >= b) & (t <= s)
        mm = m[sel]; top += len(mm)
        ok = ~np.isnan(mm); ses += ok.sum()
        e = np.abs(mm[ok] - p) * 100
        tam += np.sum(e <= 50); genis += np.sum(e <= 50 + vib)
        nota += 1
        if ok.sum() >= 3 and abs(np.median(mm[ok]) - p) * 100 <= 50: nota_dogru += 1
    return tam, ses, top, genis, nota, nota_dogru

def main():
    kok, paket = sys.argv[1], sys.argv[2]; say = int(sys.argv[3]) if len(sys.argv) > 3 else 20
    sw = Swift(paket)
    senaryolar = ['temiz', 'arkaplan_temiz', 'x2/melodi_10', 'x2/melodi_5', 'x2/melodi_0', 'x2/konusma_5', 'x2/bagirma']
    top = {}
    for d in sorted(glob.glob(kok + '/*/ses'))[:say]:
        et = json.load(open(d + '/etiket.json'))
        dg = dogru_perde(et, False)
        for sc in senaryolar:
            yol = f'{d}/{sc}.wav'
            if not os.path.exists(yol): continue
            x, sr = x2.wav_oku(yol)
            for ad, fn in (('YIN', lambda: yin_izle(x, sr)), ('SwiftF0', lambda: sw(x, sr))):
                r = rpa(*fn(), dg, et['sarkici']['vibrato_cent_max'])
                a = top.setdefault((sc, ad), [0] * 6)
                for i in range(6): a[i] += r[i]
    print('| Senaryo | Yöntem | RPA ±50 c | RPA ±(50 c + vibrato) | Ölçülemeyen kare | Nota ortancası ±50 c | n kare / nota |')
    print('|---|---|---|---|---|---|---|')
    for (sc, ad), (tam, ses, n, gn, nn, nd) in sorted(top.items()):
        print(f'| {sc} | {ad} | %{100*tam/max(n,1):.1f} | %{100*gn/max(n,1):.1f} | %{100*(n-ses)/max(n,1):.1f} | %{100*nd/max(nn,1):.1f} | {n} / {nn} |')

if __name__ == '__main__':
    main()
