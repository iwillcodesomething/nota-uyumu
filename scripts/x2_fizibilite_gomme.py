"""X2.2 fizibilite: WeSpeaker gömmesiyle korist (temiz) ve yabancı (sus_*) pencerelerinin tanıma kaydına benzerliği.
Kullanım: python3 gomme.py <külliyat/dev> <model.onnx> [parça sayısı]"""
import sys, os, glob, math
import numpy as np
import onnxruntime as ort
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2


def yeniden_ornekle(x, sr, hedef=16000):
    n = int(len(x) * hedef / sr)
    return np.interp(np.arange(n) * sr / hedef, np.arange(len(x)), x)


def mel_suzgec(n_fft=512, sr=16000, n=80, f0=20.0, f1=7600.0):
    def mel(f): return 1127.0 * np.log(1 + f / 700.0)
    m = np.linspace(mel(f0), mel(f1), n + 2)
    fr = np.fft.rfftfreq(n_fft, 1 / sr)
    mf = mel(fr)
    W = np.zeros((n, len(fr)))
    for i in range(n):
        l, c, r = m[i], m[i + 1], m[i + 2]
        W[i] = np.maximum(0, np.minimum((mf - l) / (c - l), (r - mf) / (r - c)))
    return W


MEL = mel_suzgec()


def fbank(x16):
    """Kaldi benzeri 80 fbank: 25 ms/10 ms, povey penceresi, ön vurgu 0,97, int16 ölçeği, log; sonra ortalama çıkarma."""
    x = x16 * 32768.0
    L, H = 400, 160
    n = 1 + (len(x) - L) // H
    if n <= 0:
        return None
    idx = np.arange(L)[None, :] + H * np.arange(n)[:, None]
    F = x[idx].astype(np.float64)
    F = F - F.mean(1, keepdims=True)
    F = np.concatenate([F[:, :1] - 0.97 * F[:, :1], F[:, 1:] - 0.97 * F[:, :-1]], 1)
    w = (0.5 - 0.5 * np.cos(2 * np.pi * np.arange(L) / (L - 1))) ** 0.85
    S = np.abs(np.fft.rfft(F * w, 512, axis=1)) ** 2
    fb = np.log(np.maximum(S @ MEL.T, 1.1920929e-07))
    return (fb - fb.mean(0, keepdims=True)).astype(np.float32)


class Gomme:
    def __init__(self, yol):
        self.s = ort.InferenceSession(yol, providers=['CPUExecutionProvider'])

    def __call__(self, x16):
        f = fbank(x16)
        e = self.s.run(None, {'feats': f[None]})[0][0]
        return e / (np.linalg.norm(e) + 1e-12)


def pencereler(x16, uz, adim):
    L, H = int(uz * 16000), int(adim * 16000)
    for b in range(0, len(x16) - L + 1, H):
        yield b / 16000, x16[b:b + L]


def etkin(p):
    return np.sqrt(np.mean(p ** 2)) > 0.003


def main():
    kok, model = sys.argv[1], sys.argv[2]
    say = int(sys.argv[3]) if len(sys.argv) > 3 else 20
    g = Gomme(model)
    for uz in (0.5, 1.0):
        sonuc = {}
        for d in sorted(glob.glob(kok + '/*/ses/x2'))[:say]:
            t, sr = x2.wav_oku(d + '/tanima.wav')
            ref = g(yeniden_ornekle(t, sr))
            for ad in ['../temiz', 'sus_konusma', 'sus_tv', 'sus_sarkici', 'sus_ayni']:
                x, _ = x2.wav_oku(d + '/' + ad + '.wav')
                x = yeniden_ornekle(x, sr)
                for _, p in pencereler(x, uz, uz / 2):
                    if etkin(p):
                        sonuc.setdefault(ad, []).append(float(ref @ g(p)))
        k = np.array(sonuc['../temiz'])
        print(f'pencere {uz} sn, korist n={len(k)}: yüzdelikler 1/5/50 = ' + ' '.join(f'{v:.3f}' for v in np.percentile(k, [1, 5, 50])))
        for ad in ['sus_konusma', 'sus_tv', 'sus_sarkici', 'sus_ayni']:
            y = np.array(sonuc.get(ad, [0.0]))
            esik1 = np.percentile(k, 1)
            print(f'  {ad}: n={len(y)} 50/95/99 = ' + ' '.join(f'{v:.3f}' for v in np.percentile(y, [50, 95, 99])) +
                  f' | korist %99 kalacak eşikte ({esik1:.3f}) geçen yabancı %{100 * np.mean(y >= esik1):.1f}')


if __name__ == '__main__':
    main()
