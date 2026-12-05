"""X2.2 modelsiz taban: kare düzeyi, tanıma kaydının etkin kare düzeyi ortancasına göre (dB). Korist (temiz) vs sus_*."""
import sys, glob, os
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2

def kareler(x, sr, uz=0.05):
    L = int(uz * sr)
    n = len(x) // L
    F = x[:n * L].reshape(n, L)
    r = np.sqrt(np.mean(F ** 2, 1))
    # periyodiklik: 60-1000 Hz arası en yüksek normalize özilinti
    F0 = F - F.mean(1, keepdims=True)
    S = np.fft.rfft(F0, 2 * L, axis=1); ac = np.fft.irfft(np.abs(S) ** 2, axis=1)[:, :L]
    ac = ac / np.maximum(ac[:, :1], 1e-12)
    per = ac[:, int(sr / 1000):int(sr / 60)].max(1)
    db = 20 * np.log10(np.maximum(r, 1e-9))
    db[per < 0.7] = -99
    return db

kok = sys.argv[1]; say = int(sys.argv[2]) if len(sys.argv) > 2 else 30
s = {}
for d in sorted(glob.glob(kok + '/*/ses/x2'))[:say]:
    t, sr = x2.wav_oku(d + '/tanima.wav')
    kt = kareler(t, sr); ref = np.median(kt[kt > -90])
    for ad in ['../temiz', 'sus_konusma', 'sus_tv', 'sus_sarkici', 'sus_ayni']:
        x, _ = x2.wav_oku(d + '/' + ad + '.wav')
        k = kareler(x, sr) - ref
        s.setdefault(ad, []).extend(k[k > -40])
k = np.array(s['../temiz'])
for p in (1, 5, 10):
    e = np.percentile(k, p)
    print(f'korist %{100-p} kalır eşik {e:.1f} dB: ' + ', '.join(f"{a} %{100*np.mean(np.array(s[a]) >= e):.1f}" for a in s if a != '../temiz'))
