"""X2.2 modelsiz: periyodik karelerde yüksek bant (2-5 kHz) harmonikliği; uzak kaynak yankıyla harmonik yapısını yitirir."""
import sys, glob, os
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2

def oznitelik(x, sr, uz=0.04):
    L = int(uz * sr); n = len(x) // L
    F = x[:n * L].reshape(n, L); F = F - F.mean(1, keepdims=True)
    S = np.fft.rfft(F * np.hanning(L), 2 * L, axis=1)
    ac = np.fft.irfft(np.abs(S) ** 2, axis=1)[:, :L]; ac /= np.maximum(ac[:, :1], 1e-12)
    lo, hi = int(sr / 1000), int(sr / 70)
    lag = lo + ac[:, lo:hi].argmax(1); per = ac[:, lo:hi].max(1)
    f = np.fft.rfftfreq(2 * L, 1 / sr); m = (f > 2000) & (f < 5000)
    Sh = np.where(m, S, 0); ah = np.fft.irfft(np.abs(Sh) ** 2, axis=1)[:, :L]
    hh = ah[np.arange(n), lag] / np.maximum(ah[:, 0], 1e-12)
    e = np.sqrt(np.mean(F ** 2, 1))
    ok = (per > 0.7) & (e > 1e-3)
    return hh[ok]

kok = sys.argv[1]; say = int(sys.argv[2]) if len(sys.argv) > 2 else 30
s = {}
for d in sorted(glob.glob(kok + '/*/ses/x2'))[:say]:
    for ad in ['../temiz', 'sus_konusma', 'sus_tv', 'sus_sarkici', 'sus_ayni']:
        x, sr = x2.wav_oku(d + '/' + ad + '.wav')
        s.setdefault(ad, []).extend(oznitelik(x, sr))
k = np.array(s['../temiz'])
for p in (1, 5, 10):
    e = np.percentile(k, p)
    print(f'korist %{100-p} kalır eşik {e:.2f}: ' + ', '.join(f"{a} %{100*np.mean(np.array(s[a]) >= e):.1f} (n={len(s[a])})" for a in s if a != '../temiz'))
