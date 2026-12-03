"""EK3 X2 (K-043 madde a) ses türü sınıflandırıcısı fizibilitesi: korist susarken yabancı sesi (konuşma, TV, başka şarkıcı)
tür sınıflandırıcısının pencere başına AudioSet sınıf olasılıklarıyla ayırmak. Kişiye özgü değil (K-040, Y-21); hedef
notaya bakılmaz (Y-1). Keşif, ölçüt değil.

Adaylar ONNX olarak (ağırlıklar repoda DEĞİL; model dizini commit edilmez):
  yamnet.onnx  YAMNet çekirdeği (Apache-2.0; giriş log-mel yaması [N,96,64], 16 kHz; çıkış 521 sigmoid)
  mn04.onnx (varsa mn01.onnx, mn10.onnx)  EfficientAT MobileNetV3 AudioSet (MIT; giriş log-mel [N,1,128,T], 32 kHz;
               çıkış 527 logit). mn10 kısa pencerede bozuk (özgün torch modelinde de: 1 sn'de en büyük logit 104, 3 sn'de
               6,1, 10 sn'de 0,76); 1 sn pencereli ölçüme alınmadı.
  yamnet_class_map.csv, class_labels_indices.csv  sınıf adları
Ön işleme (log-mel) burada numpy ile yazılıdır (özgün TF / torchaudio kodunun eşi; Kotlin'e aktarılacak olan da budur);
--dogrula ile özgün çerçevenin kaydettiği referansla karşılaştırılır.

Pencereler: YAMNet 0,975 sn / 0,48 sn adım; EfficientAT 1,0 sn / 0,5 sn adım (tüm dosyanın log-mel'inden dilim).
Etiket: temiz (korist) penceresi, süresinin ≥ yarısı korist notası içindeyse; sus_* (yabancı) penceresi, ≥ yarısı yabancı
sesin etkin aralığındaysa (x2.json). melodi_5 / konusma_5: korist penceresi (temiz'deki tanım) kalma oranı.
Kurallar: tek puan eşikleri (korist pencerelerinin %95'i kalacak biçimde, bütün parçalardan) ve bütün logitlerle lojistik
bağlanım (parça grubu dışarıda bırakmalı 3 katlı çapraz doğrulama; eşik eğitim katlarından). Birleşim: SwiftF0 sesli
karesi (x2_kapi_kesif2 tanımı) + kesintisiz dizi + karenin en yakın pencere puanı.

Kullanım:
  python3 -I scripts/x2_siniflandirici_fizibilite.py <külliyat/dev> <model dizini> <swift_f0 paket dizini> [parça] [ilk]
  python3 -I scripts/x2_siniflandirici_fizibilite.py --dogrula <model dizini>
Yeniden üretim (03.12.2026, PROGRESS "EK3 X2 ses türü sınıflandırıcısı fizibilitesi"):
  python3 -I scripts/x2_siniflandirici_fizibilite.py testdata-ozel/kulliyat/dev <model dizini> <swift_f0 paket> 15
Model dizininin hazırlanışı (bir kez, ağ gerekir; ayrı sanal ortamlarda): YAMNet: tensorflow/models research/audioset/yamnet
kaynakları + storage.googleapis.com/audioset/yamnet.h5, tf2onnx.convert.from_keras(çekirdek, [None,96,64], opset 17).
EfficientAT: fschmid56/EfficientAT models/mn + releases v0.0.1 mnXX_as_*.pt, torch.onnx.export(model, [1,1,128,100],
dinamik N ve T, opset 17). Hesaplar önbelleğe (<model dizini>/onbellek) yazılır.
"""
import sys, os, glob, json, csv, time, itertools
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2

YABANCI = ['sus_konusma', 'sus_tv', 'sus_sarkici']
BIRLIKTE = ['melodi_5', 'konusma_5']
SARKI = ['Singing', 'Choir', 'Yodeling', 'Chant', 'Mantra', 'Male singing', 'Female singing', 'Child singing',
         'Synthetic singing', 'Humming', 'Vocal music', 'A capella']
KONUSMA = ['Speech', 'Male speech, man speaking', 'Female speech, woman speaking', 'Child speech, kid speaking',
           'Conversation', 'Narration, monologue', 'Babbling', 'Speech synthesizer']
TV = ['Television', 'Radio']
L2 = float(os.environ.get('X2_L2', '10'))  # lojistik bağlanımın L2 katsayısı


def yeniden_ornekle(x, sr, hedef):
    n = int(len(x) * hedef / sr)
    return np.interp(np.arange(n) * sr / hedef, np.arange(len(x)), x).astype(np.float32)


# ------------------------------------------------------------------ YAMNet ön işleme (features.py eşi)

def _mel_tf(n_mel, n_bin, sr, lo, hi):
    """tf.signal.linear_to_mel_weight_matrix eşi (HTK mel, DC satırı sıfır)."""
    mel = lambda f: 1127.0 * np.log1p(f / 700.0)
    f = np.linspace(0, sr / 2, n_bin)[1:]
    bm = mel(f)[:, None]
    kenar = np.linspace(mel(lo), mel(hi), n_mel + 2)
    a, m, u = kenar[:-2], kenar[1:-1], kenar[2:]
    w = np.maximum(0, np.minimum((bm - a) / (m - a), (u - bm) / (u - m)))
    return np.vstack([np.zeros((1, n_mel)), w]).astype(np.float32)


_YM = _mel_tf(64, 257, 16000, 125.0, 7500.0)
_HANN400 = (0.5 - 0.5 * np.cos(2 * np.pi * np.arange(400) / 400)).astype(np.float32)  # periyodik


def yamnet_logmel(a16):
    n = len(a16); en_az = int(0.975 * 16000)
    n2 = max(n, en_az); sonra = n2 - en_az; hop = int(0.48 * 16000)
    ek = max(0, en_az - n) + hop * int(np.ceil(sonra / hop)) - sonra
    a = np.concatenate([a16, np.zeros(ek, np.float32)])
    nf = 1 + (len(a) - 400) // 160
    idx = np.arange(400)[None] + 160 * np.arange(nf)[:, None]
    S = np.abs(np.fft.rfft(a[idx] * _HANN400, 512)).astype(np.float32)
    return np.log(S @ _YM + 0.001).astype(np.float32)


def yamnet_yamalar(lm):
    n = 1 + (len(lm) - 96) // 48
    return np.stack([lm[i * 48:i * 48 + 96] for i in range(n)]), np.arange(n) * 0.48, 0.975


# ------------------------------------------------------------------ EfficientAT ön işleme (preprocess.py eşi, eval)

def _mel_kaldi(n_mel, n_fft, sr, lo, hi):
    """torchaudio.compliance.kaldi.get_mel_banks eşi + sağa bir sıfır sütun."""
    mel = lambda f: 1127.0 * np.log(1 + f / 700.0)
    nb = n_fft // 2; genislik = sr / n_fft
    mlo, mhi = mel(lo), mel(hi); d = (mhi - mlo) / (n_mel + 1)
    i = np.arange(n_mel)[:, None]
    sol, mer, sag = mlo + i * d, mlo + (i + 1) * d, mlo + (i + 2) * d
    m = mel(genislik * np.arange(nb))[None]
    w = np.maximum(0, np.minimum((m - sol) / (mer - sol), (sag - m) / (sag - mer)))
    return np.hstack([w, np.zeros((n_mel, 1))]).astype(np.float32)


_EM = _mel_kaldi(128, 1024, 32000, 0.0, 15000.0)
_HANN800 = np.zeros(1024, np.float32)
_HANN800[112:912] = 0.5 - 0.5 * np.cos(2 * np.pi * np.arange(800) / 799)  # periyodik değil, 1024'e ortalı


def eat_logmel(a32):
    x = a32[1:] - 0.97 * a32[:-1]
    x = np.pad(x, 512, mode='reflect')
    nf = 1 + (len(x) - 1024) // 320
    idx = np.arange(1024)[None] + 320 * np.arange(nf)[:, None]
    P = np.abs(np.fft.rfft(x[idx] * _HANN800, 1024)) ** 2
    return ((np.log(_EM @ P.T.astype(np.float32) + 1e-5) + 4.5) / 5.0).astype(np.float32)  # [128, T]


def eat_pencereler(lm, pen=100, adim=50):
    T = lm.shape[1]; n = max(1, 1 + (T - pen) // adim)
    return np.stack([lm[None, :, i * adim:i * adim + pen] for i in range(n)]), np.arange(n) * adim * 0.01, pen * 0.01


# ------------------------------------------------------------------ modeller

class Model:
    def __init__(self, ad, yol, siniflar):
        import onnxruntime as ort
        so = ort.SessionOptions(); so.intra_op_num_threads = 1; so.inter_op_num_threads = 1; so.log_severity_level = 3
        self.ad, self.s = ad, ort.InferenceSession(yol, so, providers=['CPUExecutionProvider'])
        self.boyut = os.path.getsize(yol) / 1e6
        self.siniflar = siniflar
        self.yamnet = ad == 'yamnet'

    def logit(self, x, sr):
        """Pencere başına logit [N, sınıf], pencere başları (sn), pencere süresi."""
        if self.yamnet:
            y, bas, sure = yamnet_yamalar(yamnet_logmel(yeniden_ornekle(x, sr, 16000)))
            p = np.clip(self.s.run(None, {self.s.get_inputs()[0].name: y})[0].astype(np.float64), 1e-7, 1 - 1e-7)
            return np.log(p / (1 - p)), bas, sure
        y, bas, sure = eat_pencereler(eat_logmel(yeniden_ornekle(x, sr, 32000)))
        out = []
        for i in range(0, len(y), 64):
            out.append(self.s.run(['logits'], {'mel': y[i:i + 64]})[0].reshape(-1, len(self.siniflar)))
        return np.concatenate(out).astype(np.float64), bas, sure


def siniflari_oku(md):
    ym = [r[2] for r in list(csv.reader(open(os.path.join(md, 'yamnet_class_map.csv'))))[1:]]
    a = [r[2] for r in list(csv.reader(open(os.path.join(md, 'class_labels_indices.csv'))))[1:]]
    return ym, a


def modelleri_ac(md):
    ym, a = siniflari_oku(md)
    ms = [Model('yamnet', os.path.join(md, 'yamnet.onnx'), ym)]
    for ad in ('mn01', 'mn04', 'mn10'):
        if os.path.exists(os.path.join(md, ad + '.onnx')):
            ms.append(Model(ad, os.path.join(md, ad + '.onnx'), a))
    return ms


# ------------------------------------------------------------------ etiketler, öznitelikler

def kaplama(bas, sure, araliklar):
    out = np.zeros(len(bas))
    for b, s in araliklar:
        out += np.clip(np.minimum(bas + sure, s) - np.maximum(bas, b), 0, None)
    return out / sure


def puanlar(L, siniflar):
    i = {a: k for k, a in enumerate(siniflar)}
    s = L[:, [i[a] for a in SARKI if a in i]].max(1)
    k = L[:, [i[a] for a in KONUSMA if a in i]].max(1)
    t = L[:, [i[a] for a in TV if a in i]].max(1)
    m = L[:, i['Music']]
    return {'şarkı': s, 'konuşma yok': -k, 'şarkı − konuşma': s - k, 'şarkı − max(konuşma, TV)': s - np.maximum(k, t),
            'şarkı − max(konuşma, TV, müzik)': s - np.maximum(np.maximum(k, t), m)}


def lojistik(X, y, l2=1.0, adim=300):
    """L2 düzenlemeli lojistik bağlanım (Newton yerine sabit adımlı gradyan; ölçekli X)."""
    w = np.zeros(X.shape[1]); b = 0.0; lr = 0.5
    for _ in range(adim):
        p = 1 / (1 + np.exp(-(X @ w + b)))
        g = X.T @ (p - y) / len(y) + l2 * w / len(y)
        w -= lr * g; b -= lr * np.mean(p - y)
    return w, b


def onbellekli(md, m, yol):
    ob = os.path.join(md, 'onbellek'); os.makedirs(ob, exist_ok=True)
    anahtar = os.path.join(ob, m.ad + '_' + yol.replace('/', '_') + '.npz')
    if os.path.exists(anahtar):
        z = np.load(anahtar); return z['L'], z['bas'], float(z['sure'])
    x, sr = x2.wav_oku(yol)
    L, bas, sure = m.logit(x, sr)
    np.savez(anahtar, L=L.astype(np.float32), bas=bas, sure=sure)
    return L, bas, sure


def swift_kareler(sw, md, yol, notalar):
    """x2_kapi_kesif2 tanımı: SwiftF0 güven ≥ 0,5 ve korist notası anındaki kareler: (zaman, güven, dizi)."""
    from x2_kapi_kesif import diziler
    ob = os.path.join(md, 'onbellek', 'swift_' + yol.replace('/', '_') + '.npz')
    if os.path.exists(ob):
        z = np.load(ob); t, c, p = z['t'], z['c'], z['p']
    else:
        x, sr = x2.wav_oku(yol)
        a = yeniden_ornekle(x, sr, 16000)
        p, c = sw.s.run(['pitch', 'confidence'], {'audio': a[None], 'fmin': np.asarray(46.875, dtype=np.float32), 'fmax': np.asarray(2093.75, dtype=np.float32)})
        p, c = p[0].astype(np.float64), c[0].astype(np.float64); t = np.arange(len(c)) * 256 / 16000
        np.savez(ob, t=t, c=c, p=p)
    m = np.where(c >= 0.5, 69 + 12 * np.log2(np.maximum(p, 1e-6) / 440), np.nan)
    ic = np.zeros(len(t), bool)
    for b, s in notalar: ic |= (t >= b) & (t < s)
    sec = ~np.isnan(m) & ic
    return t[sec], c[sec], diziler(m)[sec]


# ------------------------------------------------------------------ doğrulama

def dogrula(md):
    ms = {m.ad: m for m in modelleri_ac(md)}
    a = np.load(os.path.join(md, 'yamnet.onnx.ref_audio16.npy'))
    lm = yamnet_logmel(a); ref = np.load(os.path.join(md, 'yamnet.onnx.ref_logmel.npy'))
    print(f'YAMNet log-mel: en büyük |Δ| {np.abs(lm - ref).max():.2e} (şekil {lm.shape} / {ref.shape})')
    y, _, _ = yamnet_yamalar(lm)
    p = ms['yamnet'].s.run(None, {ms['yamnet'].s.get_inputs()[0].name: y})[0]
    print(f'YAMNet puan (ONNX + numpy ön işleme / TF tam model): en büyük |Δ| {np.abs(p - np.load(os.path.join(md, "yamnet.onnx.ref_scores.npy"))).max():.2e}')
    for ad in ('mn01', 'mn04', 'mn10'):
        if ad not in ms or not os.path.exists(os.path.join(md, ad + '.onnx.ref_mel.npy')): continue
        a = np.load(os.path.join(md, ad + '.onnx.ref_audio32.npy'))
        lm = eat_logmel(a); ref = np.load(os.path.join(md, ad + '.onnx.ref_mel.npy'))[0]
        lo = ms[ad].s.run(['logits'], {'mel': lm[None, None]})[0]
        lo2 = ms[ad].s.run(['logits'], {'mel': np.repeat(lm[None, None], 3, 0)})[0].reshape(3, -1)
        print(f'{ad} log-mel |Δ| {np.abs(lm - ref).max():.2e}; logit (ONNX + numpy / torch) |Δ| '
              f'{np.abs(lo - np.load(os.path.join(md, ad + ".onnx.ref_logits.npy"))).max():.2e}; toplu (N=3) |Δ| {np.abs(lo2 - lo).max():.2e}')


# ------------------------------------------------------------------ ana

def main():
    if sys.argv[1] == '--dogrula':
        return dogrula(sys.argv[2])
    kok, md, paket = sys.argv[1], sys.argv[2], sys.argv[3]
    say = int(sys.argv[4]) if len(sys.argv) > 4 else 15
    ilk = int(sys.argv[5]) if len(sys.argv) > 5 else 0
    from x2_perde_karsilastir import Swift
    sw = Swift(paket)
    ms = modelleri_ac(md)
    parcalar = sorted(glob.glob(kok + '/*/ses'))[ilk:ilk + say]

    # Hız: ilk parçanın temiz.wav'ı, tek iş parçacığı, ön işleme dahil
    x, sr = x2.wav_oku(parcalar[0] + '/temiz.wav')
    print('| Aday | ONNX boyutu (MB) | Pencere | Süre / ses saniyesi (ms, 1 çekirdek, ön işleme dahil) |')
    print('|---|---|---|---|')
    for m in ms:
        m.logit(x[:sr * 5], sr); t0 = time.perf_counter(); _, _, sure = m.logit(x, sr); dt = time.perf_counter() - t0
        print(f'| {m.ad} | {m.boyut:.1f} | {sure:.3f} sn | {1000 * dt / (len(x) / sr):.1f} |')

    # Pencere verisi: veri[model][senaryo] = liste (parça no, logit, korist/yabancı maskesi, bas, sure)
    veri = {m.ad: {} for m in ms}
    kare = {}
    for pi, d in enumerate(parcalar):
        et = json.load(open(d + '/etiket.json')); xj = json.load(open(d + '/x2/x2.json'))['senaryolar']
        notalar = [(n['bas'], n['son']) for n in et['notalar']]
        for sen in ['temiz'] + YABANCI + BIRLIKTE:
            yol = f'{d}/{sen}.wav' if sen == 'temiz' else f'{d}/x2/{sen}.wav'
            ar = xj[sen]['araliklar'] if sen in YABANCI else notalar
            for m in ms:
                L, bas, sure = onbellekli(md, m, yol)
                veri[m.ad].setdefault(sen, []).append((pi, L, kaplama(bas, sure, ar) >= 0.5, bas, sure))
            if sen in ['temiz'] + YABANCI + BIRLIKTE:
                kare.setdefault(sen, []).append((pi,) + swift_kareler(sw, md, yol, notalar))
        print(f'  parça {pi + 1}/{len(parcalar)} {os.path.basename(os.path.dirname(d))}', file=sys.stderr)

    def sec(ad, sen, f):
        return np.concatenate([f(L)[k] for _, L, k, _, _ in veri[ad][sen]])

    print('\nn (pencere): ' + '; '.join(f'{m.ad}: ' + ', '.join(f'{s} {sum(k.sum() for _, _, k, _, _ in veri[m.ad][s])}' for s in ['temiz'] + YABANCI + BIRLIKTE) for m in ms))

    # Sınıf ortalamaları (sigmoid), senaryo başına en yüksek 6
    print('\nSenaryo başına ortalama olasılığı en yüksek sınıflar (etiketli pencereler):')
    for m in ms:
        for sen in ['temiz'] + YABANCI:
            P = 1 / (1 + np.exp(-sec(m.ad, sen, lambda L: L)))
            o = P.mean(0); en = np.argsort(-o)[:6]
            print(f'  {m.ad:6s} {sen:12s} ' + ', '.join(f'{m.siniflar[j]} {o[j]:.2f}' for j in en))

    # Tek puan kuralları
    print('\n| Aday ve kural | Korist kalan | Konuşma geçen | TV geçen | Başka şarkıcı geçen | melodi_5 korist kalan | konusma_5 korist kalan |')
    print('|---|---|---|---|---|---|---|')
    eniyi = {}
    for m in ms:
        f = lambda L, m=m: puanlar(L, m.siniflar)
        for kural in f(veri[m.ad]['temiz'][0][1]).keys():
            g = lambda L, kural=kural, f=f: f(L)[kural]
            k = sec(m.ad, 'temiz', g); esik = np.percentile(k, 5)
            ys = [np.mean(sec(m.ad, s, g) >= esik) for s in YABANCI]
            bs = [np.mean(sec(m.ad, s, g) >= esik) for s in BIRLIKTE]
            print(f'| {m.ad}: {kural} | %{100 * np.mean(k >= esik):.1f} | ' + ' | '.join(f'%{100 * v:.1f}' for v in ys + bs) + ' |')
            if m.ad not in eniyi or max(ys) < eniyi[m.ad][0]: eniyi[m.ad] = (max(ys), kural)

    # Lojistik bağlanım, parça grubu dışarıda bırakmalı 3 katlı
    cv = {}
    for m in ms:
        pis = sorted({p for p, *_ in veri[m.ad]['temiz']}); kat = {p: i % 3 for i, p in enumerate(pis)}
        cikti = {s: [] for s in ['temiz'] + YABANCI + BIRLIKTE}
        for kk in range(3):
            def X(sen, egitim):
                return [(p, L[k], L, bas, sure) for p, L, k, bas, sure in veri[m.ad][sen] if (kat[p] != kk) == egitim]
            Xk = np.concatenate([r[1] for r in X('temiz', True)]); Xy = np.concatenate([r[1] for s in YABANCI for r in X(s, True)])
            A = np.vstack([Xk, Xy]); mu, sd = A.mean(0), A.std(0) + 1e-6
            w, b = lojistik((A - mu) / sd, np.r_[np.ones(len(Xk)), np.zeros(len(Xy))], l2=L2)
            puan = lambda L: ((L - mu) / sd) @ w + b
            esik = np.percentile(puan(Xk), 5)
            for s in cikti:
                for p, Lk, L, bas, sure in X(s, False):
                    cikti[s].append(puan(Lk) - esik)
                    cv.setdefault((m.ad, s, p), (bas, sure, puan(L) - esik))
        ys = [np.mean(np.concatenate(cikti[s]) >= 0) for s in YABANCI]; bs = [np.mean(np.concatenate(cikti[s]) >= 0) for s in BIRLIKTE]
        print(f'| {m.ad}: lojistik, bütün logitler (3 kat ÇD) | %{100 * np.mean(np.concatenate(cikti["temiz"]) >= 0):.1f} | ' + ' | '.join(f'%{100 * v:.1f}' for v in ys + bs) + ' |')
    print('\nEn iyi tek puan kuralı (yabancı geçen en büyüğü en küçük):', {k: (v[1], f'%{100 * v[0]:.1f}') for k, v in eniyi.items()})

    # Birleşim: SwiftF0 sesli karesi + dizi + lojistik ÇD puanı (karenin merkezine en yakın pencere)
    print('\n| Aday | güven ≥ | dizi ≥ | sınıflandırıcı eşiği (korist %) | Korist kalan | Konuşma geçen | TV geçen | Başka şarkıcı geçen | melodi_5 korist kalan | konusma_5 korist kalan |')
    print('|---|---|---|---|---|---|---|---|---|---|')
    for m in ms:
        F = {}
        for s in ['temiz'] + YABANCI + BIRLIKTE:
            rows = []
            for p, t, c, uz in kare[s]:
                bas, sure, pu = cv[(m.ad, s, p)]
                j = np.clip(np.round((t - sure / 2 - bas[0]) / (bas[1] - bas[0])).astype(int), 0, len(bas) - 1)
                rows.append(np.stack([c, uz, pu[j]], 1))
            F[s] = np.concatenate(rows)
        sonuc = []
        for g, dz, q in itertools.product((0.5, 0.7, 0.9), (0, 7, 13, 19), (0, 1, 2, 3, 5)):
            e = -np.inf if q == 0 else np.percentile(F['temiz'][:, 2], q)
            gec = lambda v: (v[:, 0] >= g) & (v[:, 1] >= dz) & (v[:, 2] >= e)
            kal = np.mean(gec(F['temiz']))
            if kal < 0.95: continue
            ys = [np.mean(gec(F[s])) for s in YABANCI]; bs = [np.mean(gec(F[s])) for s in BIRLIKTE]
            sonuc.append((max(ys), -kal, g, dz, q, kal, ys, bs))
        sonuc.sort(key=lambda r: r[:2])
        for r in sonuc[:3]:
            print(f'| {m.ad} | {r[2]} | {r[3]} | %{r[4]} | %{100 * r[5]:.1f} | ' + ' | '.join(f'%{100 * v:.1f}' for v in r[6] + r[7]) + ' |')
    print('n (SwiftF0 sesli kare):', {s: sum(len(r[1]) for r in kare[s]) for s in kare})


if __name__ == '__main__':
    main()
