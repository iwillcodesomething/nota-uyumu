"""EK3 X2 (K-043 madde b–c): EfficientAT mn04_as (MIT) ses türü sınıflandırıcısının üstüne lojistik kapı katmanı eğitir.
Ölçüm prototipi: çıktı jvmTest'teki `SiniflandiriciKapi` (KareKapisi) tarafından okunur; uygulamaya girmez.

Veri: YALNIZ `testdata-ozel/kulliyat/dev` (test kümesi değerlendirme içindir, burada okunmaz; betik "/test" yolunu reddeder).
Öznitelik: pencere başına mn04 AudioSet logitleri (527). Pencere 1 sn, adım 0,25 sn (Kotlin kapısıyla aynı; `yabanci(t)`
t'ye merkezi en yakın pencereyi kullanır, adım 0,25 sn'de merkez en çok 0,125 sn uzakta kalır).
Ön işleme Kotlin'dekinin eşidir: 22 050 Hz → 32 kHz `YenidenOrnekleyici` (Kaiser sinc, burada numpy aktarımı), EfficientAT
log-mel (preemphasis 0,97, STFT 1024 / pencere 800 / adım 320, kaldi mel 128 bant 0–15 kHz, log(x + 1e-5), (x + 4,5) / 5).
Etiket (K-045: hedef konuşma, TV, ani bağırma; başka şarkıcı kapsam dışı): temiz.wav pencereleri, süresinin ≥ yarısı korist
notası içindeyse korist (1); sus_konusma / sus_tv pencereleri ≥ yarısı, sus_bagirma pencereleri ≥ %30'u yabancı sesin etkin
aralığındaysa yabancı (0; bağırma 0,3–0,7 sn sürer, 1 sn pencerenin yarısını nadiren doldurur). `--birlikte` ile
konusma_5, tv_5 ve bagirma'nın korist pencereleri de korist sayılır (korist söylerken arkada yabancı ses: kapının görevi
koristin sesini geçirmek, M-X2.9); bagirma'da bağırmaya değen pencereler iki sınıfa da girmez. Seçim çıktı JSON'unda.
Lojistik: L2 düzenlemeli, sınıf ağırlıkları dengeli, L-BFGS; standartlaştırma ağırlığa katlanır (527 ağırlık + sabit).
Eşik: dev temiz korist pencerelerinin %95'i kalacak biçimde (örneklem içi). Ayrıca parça grubu dışarıda bırakmalı 3 katlı
çapraz doğrulama sayıları yazılır (eşik eğitim katından).
Seçim (03.12.2026, K-045 öncesi kapsam, `--cv`, 93 dev parçası): `--birlikte` korist söylerken yabancı varken korist kalanını
belirgin artırdı, yabancı geçeni az artırdı; L2 = 1. K-045 kapsamında seçim yeniden yapılır (PROGRESS).

Yöntem 4 (EK3 X2, M-X2.3; `--ust-uste`): bagirma senaryosunda bağırma kaplaması ≥ %30 olan pencereler (korist + bağırma
üst üste) yabancı etiketlenir. Seçim yalnız çift yarıda (X2_YARI=cift; kural/eşik `x2_kapi_kural.py`, vekil `x2_vekil.py`).
Yeniden üretim (04.12.2026): X2_YARI=cift python3 -I scripts/x2_kapi_egit.py testdata-ozel/kulliyat/dev \
  core/src/jvmTest/resources/siniflandirici/mn04.onnx <önbellek> testdata-ozel/x2kapi/kapi-y4-cift.json --birlikte --l2 1 --ust-uste

Kullanım:
  python3 -I scripts/x2_kapi_egit.py <külliyat/dev> <mn04.onnx> <önbellek dizini> <çıktı.json> [--birlikte] [--l2 X] [--is N] [--ust-uste]
  python3 -I scripts/x2_kapi_egit.py --cv <külliyat/dev> <mn04.onnx> <önbellek dizini>   (yalnız çapraz doğrulama tablosu)
Yeniden üretim (03.12.2026): python3 -I scripts/x2_kapi_egit.py testdata-ozel/kulliyat/dev \
  core/src/jvmTest/resources/siniflandirici/mn04.onnx <önbellek> core/src/jvmTest/resources/siniflandirici/kapi-lojistik.json --birlikte --l2 1
"""
import glob, json, os, sys, wave
import numpy as np

SR32 = 32000
PEN, ADIM = 100, 25  # mel karesi (10 ms): 1 sn pencere, 0,25 sn adım
YABANCI = ['sus_konusma', 'sus_tv', 'sus_bagirma']
BIRLIKTE = ['konusma_5', 'tv_5', 'bagirma']
YABANCI_KAPLAMA = {'sus_bagirma': 0.3}  # öbürleri 0,5
# EK3 X2 yöntem 4 (`--ust-uste`): korist söylerken bağırma olan pencereler (bagirma senaryosu, bağırma kaplaması ≥ %30)
# yabancı etiketlenir: kapı korist + bağırma karışımını geçirmesin (M-X2.3). Kapalıyken bu pencereler etiketsizdir.
UST_USTE = 'bagirma_ust'


# ------------------------------------------------------------------ sentetik sinyal (altın test ve uçtan uca örnek)

def sentetik(n, sr):
    """Kotlin `SiniflandiriciKapi.sentetik` ile bit bit aynı: FM'li ses + harmonikler + LCG gürültüsü + sessiz bölüm,
    16 bit nicemlenmiş (round-half-even) / 32768."""
    i = np.arange(n, dtype=np.float64); t = i / sr
    v = (0.3 * np.sin(2 * np.pi * 220.0 * t + 2.0 * np.sin(2 * np.pi * 5.0 * t))
         + 0.15 * np.sin(2 * np.pi * 440.7 * t) + 0.08 * np.sin(2 * np.pi * 1323.0 * t)
         + 0.05 * np.sin(2 * np.pi * (300.0 + 2000.0 * t) * t))
    g = np.empty(n); s = 12345
    for k in range(n):
        s = (s * 6364136223846793005 + 1442695040888963407) & 0xFFFFFFFFFFFFFFFF
        g[k] = (s >> 40) / 16777216.0 - 0.5
    v = v + 0.05 * g
    v[(t >= 1.2) & (t < 1.4)] = 0.0
    return (np.rint(v * 32767.0) / 32768.0).astype(np.float32)


# ------------------------------------------------------------------ YenidenOrnekleyici (core/dsp) numpy aktarımı

def _i0(x):
    toplam = 1.0; terim = 1.0; k = 1; y = x * x / 4
    while terim > 1e-12 * toplam:
        terim *= y / (k * k); toplam += terim; k += 1
    return toplam


_TABLO = {}


def yeniden_ornekle(x, gsr, csr):
    """`YenidenOrnekleyici.donustur` eşi (Kaiser β=8, 16 sıfır geçişi, bant %92; çarpım float32, toplam float64)."""
    x = np.asarray(x, np.float32)
    if gsr == csr:
        return x.copy()
    e = np.gcd(gsr, csr); ag, ac = gsr // e, csr // e
    faz_say = min(ac, 2048)
    fc = 0.5 * min(1.0, csr / gsr) * 0.92
    r = int(np.ceil(16.0 / (2 * fc))); u = 2 * r
    anahtar = (gsr, csr)
    if anahtar not in _TABLO:
        b0 = _i0(8.0); tab = np.zeros((faz_say + 1, u), np.float32)
        for faz in range(faz_say + 1):
            f = faz / faz_say
            h = np.zeros(u)
            for k in range(u):
                d = (k - r + 1) - f; xx = 2 * fc * d
                sinc = 1.0 if abs(xx) < 1e-12 else np.sin(np.pi * xx) / (np.pi * xx)
                rr = d / r
                h[k] = 2 * fc * sinc * (0.0 if abs(rr) >= 1.0 else _i0(8.0 * np.sqrt(1 - rr * rr)) / b0)
            tab[faz] = (h / h.sum()).astype(np.float32)
        _TABLO[anahtar] = tab
    tab = _TABLO[anahtar]
    n = len(x); toplam = (n * ac + ag - 1) // ag
    j = np.arange(toplam, dtype=np.int64); pay = j * ag; taban = pay // ac; kalan = pay - taban * ac
    faz = kalan if faz_say == ac else np.rint(kalan * faz_say / ac).astype(np.int64)
    xp = np.concatenate([np.zeros(r, np.float32), x, np.zeros(u + 1, np.float32)])
    out = np.empty(toplam, np.float32)
    for bas in range(0, toplam, 200000):
        s = slice(bas, min(toplam, bas + 200000))
        idx = (taban[s] + 1)[:, None] + np.arange(u)[None]  # xp'de: x[taban - r + 1 + k] = xp[taban + 1 + k]
        out[s] = (tab[faz[s]] * xp[idx]).astype(np.float64).sum(1).astype(np.float32)
    return out


# ------------------------------------------------------------------ EfficientAT log-mel (preprocess.py, eval kipi)

def _mel_kaldi(n_mel=128, n_fft=1024, sr=SR32, lo=0.0, hi=15000.0):
    mel = lambda f: 1127.0 * np.log(1 + f / 700.0)
    nb = n_fft // 2; gen = sr / n_fft
    mlo, mhi = mel(lo), mel(hi); d = (mhi - mlo) / (n_mel + 1)
    i = np.arange(n_mel)[:, None]
    sol, mer, sag = mlo + i * d, mlo + (i + 1) * d, mlo + (i + 2) * d
    m = mel(gen * np.arange(nb))[None]
    w = np.maximum(0, np.minimum((m - sol) / (mer - sol), (sag - m) / (sag - mer)))
    return np.hstack([w, np.zeros((n_mel, 1))])


_EM = _mel_kaldi()
_HANN = np.zeros(1024)
_HANN[112:912] = 0.5 - 0.5 * np.cos(2 * np.pi * np.arange(800) / 799)


def eat_logmel(a32):
    a32 = np.asarray(a32, np.float32).astype(np.float64)
    x = a32[1:] - 0.97 * a32[:-1]
    x = np.pad(x, 512, mode='reflect')
    nf = 1 + (len(x) - 1024) // 320
    out = np.empty((128, nf), np.float32)
    for bas in range(0, nf, 4096):
        k = np.arange(bas, min(nf, bas + 4096))
        idx = np.arange(1024)[None] + 320 * k[:, None]
        P = np.abs(np.fft.rfft(x[idx] * _HANN, 1024)) ** 2
        out[:, k] = ((np.log(_EM @ P.T + 1e-5) + 4.5) / 5.0).astype(np.float32)
    return out


def pencere_baslari(T):
    n = max(1, 1 + (T - PEN) // ADIM)
    return n, np.arange(n) * ADIM * 0.01


class Mn04:
    def __init__(self, yol):
        import onnxruntime as ort
        so = ort.SessionOptions(); so.intra_op_num_threads = 1; so.inter_op_num_threads = 1; so.log_severity_level = 3
        self.s = ort.InferenceSession(yol, so, providers=['CPUExecutionProvider'])

    def logit(self, x, sr):
        """Kayıt → pencere başına logit [N, 527] (float32), pencere başları (sn)."""
        lm = eat_logmel(yeniden_ornekle(x, sr, SR32))
        n, bas = pencere_baslari(lm.shape[1])
        L = np.empty((n, 527), np.float32)
        for i in range(0, n, 32):  # Kotlin'deki toplu boyutla aynı
            k = range(i, min(n, i + 32))
            y = np.stack([lm[None, :, j * ADIM:j * ADIM + PEN] for j in k])
            L[i:i + len(k)] = self.s.run(['logits'], {'mel': y})[0]
        return L, bas


# ------------------------------------------------------------------ veri

def wav_oku(yol):
    with wave.open(yol, 'rb') as w:
        assert w.getnchannels() == 1 and w.getsampwidth() == 2
        return (np.frombuffer(w.readframes(w.getnframes()), dtype='<i2').astype(np.float32) / 32768.0), w.getframerate()


def kaplama(bas, araliklar, sure=1.0):
    out = np.zeros(len(bas))
    for b, s in araliklar:
        out += np.clip(np.minimum(bas + sure, s) - np.maximum(bas, b), 0, None)
    return out / sure


def _parca_isle(arg):
    d, model, ob = arg
    m = Mn04(model)
    et = json.load(open(d + '/etiket.json')); xj = json.load(open(d + '/x2/x2.json'))['senaryolar']
    notalar = [(n['bas'], n['son']) for n in et['notalar']]
    sonuc = {}
    for sen in ['temiz'] + YABANCI + BIRLIKTE:
        yol = f'{d}/{sen}.wav' if sen == 'temiz' else f'{d}/x2/{sen}.wav'
        if not os.path.exists(yol):
            continue
        anahtar = os.path.join(ob, os.path.basename(os.path.dirname(d)) + '__' + sen + '.npz')
        if os.path.exists(anahtar):
            z = np.load(anahtar); L, bas = z['L'], z['bas']
        else:
            x, sr = wav_oku(yol)
            L, bas = m.logit(x, sr)
            np.savez(anahtar, L=L, bas=bas)
        if sen in YABANCI:
            sec = kaplama(bas, xj[sen]['araliklar']) >= YABANCI_KAPLAMA.get(sen, 0.5)
        else:
            sec = kaplama(bas, notalar) >= 0.5
            if sen == 'bagirma':  # bağırmaya değen korist penceresi etiketsiz
                sec &= kaplama(bas, xj[sen]['araliklar']) == 0
        sonuc[sen] = (L, sec)
        if sen == 'bagirma':
            sonuc[UST_USTE] = (L, kaplama(bas, xj[sen]['araliklar']) >= YABANCI_KAPLAMA['sus_bagirma'])
    return os.path.basename(os.path.dirname(d)), sonuc


def veri_oku(kok, model, ob, is_sayisi=1):
    if os.path.basename(os.path.abspath(kok).rstrip('/')) != 'dev':  # test kümesi değerlendirme içindir (sızıntı yok)
        raise SystemExit('eğitim yalnız dev kümesiyle: ' + kok)
    os.makedirs(ob, exist_ok=True)
    parcalar = sorted(glob.glob(kok + '/*/ses/x2/x2.json'))
    # Dışarıda bırakma (K-043 c): X2_YARI=cift → yalnız çift sıralı parçalarla eğit; tek sıralılar ölçüm için ayrılır
    # (KULLIYAT_YARI=tek ile Kotlin ölçümü aynı ad sırasıyla tek sıralıları seçer). Test kümesinde ses yok.
    yari = os.environ.get('X2_YARI')
    if yari in ('cift', 'tek'):
        parcalar = parcalar[(0 if yari == 'cift' else 1)::2]
    isler = [(os.path.dirname(os.path.dirname(p)), model, ob) for p in parcalar]
    if is_sayisi > 1:
        from concurrent.futures import ProcessPoolExecutor
        with ProcessPoolExecutor(is_sayisi) as ex:
            out = list(ex.map(_parca_isle, isler))
    else:
        out = []
        for k, a in enumerate(isler):
            out.append(_parca_isle(a)); print(f'  {k + 1}/{len(isler)} {out[-1][0]}', file=sys.stderr)
    return out


# ------------------------------------------------------------------ lojistik

def lojistik(X, y, l2):
    """Dengeli sınıf ağırlıklı, L2'li lojistik bağlanım (L-BFGS). X standartlaştırılmış."""
    from scipy.optimize import minimize
    a = np.where(y == 1, 0.5 / max(1, y.sum()), 0.5 / max(1, (1 - y).sum()))
    X = X.astype(np.float64)

    def f(th):
        w, b = th[:-1], th[-1]
        z = X @ w + b
        kayip = np.sum(a * (np.logaddexp(0, z) - y * z)) + 0.5 * l2 * (w @ w) / len(y)
        g = a * (1 / (1 + np.exp(-z)) - y)
        return kayip, np.r_[X.T @ g + l2 * w / len(y), g.sum()]
    r = minimize(f, np.zeros(X.shape[1] + 1), jac=True, method='L-BFGS-B', options={'maxiter': 500})
    return r.x[:-1], r.x[-1]


def egit(veri, birlikte, l2, ust_uste=False):
    """→ (ağırlık [527] ham logit uzayında, sabit). [ust_uste]: yöntem 4, korist + bağırma pencereleri yabancı."""
    K = [s['temiz'][0][s['temiz'][1]] for _, s in veri]
    if birlikte:
        K += [s[b][0][s[b][1]] for _, s in veri for b in BIRLIKTE if b in s]
    Y = [s[y][0][s[y][1]] for _, s in veri for y in YABANCI + ([UST_USTE] if ust_uste else []) if y in s]
    Xk, Xy = np.concatenate(K), np.concatenate(Y)
    A = np.vstack([Xk, Xy]).astype(np.float64); mu, sd = A.mean(0), A.std(0) + 1e-6
    w, b = lojistik((A - mu) / sd, np.r_[np.ones(len(Xk)), np.zeros(len(Xy))], l2)
    return w / sd, b - np.sum(w * mu / sd)


def puan(L, w, b):
    return L.astype(np.float64) @ w + b


def oranlar(veri, w, b, esik):
    r = {'temiz': [], **{s: [] for s in YABANCI + BIRLIKTE + [UST_USTE]}}
    for _, s in veri:
        for sen in r:
            if sen in s:
                L, k = s[sen]; r[sen].append(puan(L[k], w, b) >= esik)
    return {sen: (float(np.mean(np.concatenate(v))), int(sum(len(x) for x in v))) for sen, v in r.items()}


def capraz(veri, birlikte, l2, ust_uste=False):
    """Parça grubu dışarıda bırakmalı 3 kat; eşik eğitim katının korist %5 diliminden."""
    kat = [i % 3 for i in range(len(veri))]
    toplam = {}
    for kk in range(3):
        eg = [v for v, k in zip(veri, kat) if k != kk]; ds = [v for v, k in zip(veri, kat) if k == kk]
        w, b = egit(eg, birlikte, l2, ust_uste)
        esik = np.percentile(np.concatenate([puan(s['temiz'][0][s['temiz'][1]], w, b) for _, s in eg]), 5)
        for sen, (o, n) in oranlar(ds, w, b, esik).items():
            a = toplam.setdefault(sen, [0.0, 0]); a[0] += o * n; a[1] += n
    return {sen: (a[0] / max(1, a[1]), a[1]) for sen, a in toplam.items()}


def tablo_satiri(ad, r):
    return f'| {ad} | ' + ' | '.join(f'%{100 * r[s][0]:.1f} (n={r[s][1]})' for s in ['temiz'] + YABANCI + BIRLIKTE + [UST_USTE]) + ' |'


BASLIK = ('| Kural | Korist kalan (temiz) | Konuşma geçen | TV geçen | Bağırma geçen | konusma_5 korist kalan | '
          'tv_5 korist kalan | bagirma korist kalan | korist + bağırma geçen |\n|---|---|---|---|---|---|---|---|---|')


def main():
    a = sys.argv[1:]
    if a and a[0] == '--cv':
        veri = veri_oku(a[1], a[2], a[3], int(os.environ.get('X2_IS', '1')))
        print(f'{len(veri)} parça (dev), 3 kat ÇD\n' + BASLIK)
        for birlikte in (False, True):
            for l2 in (1.0, 10.0, 100.0, 1000.0):
                print(tablo_satiri(f'{"temiz + konusma_5/tv_5/bagirma" if birlikte else "yalnız temiz"} korist, L2 {l2:g}', capraz(veri, birlikte, l2)), flush=True)
        return
    kok, model, ob, cikti = a[0], a[1], a[2], a[3]
    birlikte = '--birlikte' in a
    ust_uste = '--ust-uste' in a
    l2 = float(a[a.index('--l2') + 1]) if '--l2' in a else 1.0
    is_sayisi = int(a[a.index('--is') + 1]) if '--is' in a else 1
    veri = veri_oku(kok, model, ob, is_sayisi)
    w, b = egit(veri, birlikte, l2, ust_uste)
    kor = np.concatenate([puan(s['temiz'][0][s['temiz'][1]], w, b) for _, s in veri])
    esik = float(np.percentile(kor, 5))
    ic = oranlar(veri, w, b, esik)
    cv = capraz(veri, birlikte, l2, ust_uste)
    print(BASLIK); print(tablo_satiri('örneklem içi (son model)', ic)); print(tablo_satiri('3 kat ÇD', cv))
    # Uçtan uca örnek: sentetik 22 050 Hz sinyal → (Kotlin ile aynı zincir) pencere başına doğrusal puan
    L, bas = Mn04(model).logit(sentetik(3 * 22050, 22050), 22050)
    json.dump({
        '_aciklama': 'EK3 X2 (K-043 b–c) ölçüm prototipi: mn04_as logitleri (527) üstüne lojistik kapı. puan = sabit + Σ agirlik·logit; '
                     'puan < esik ise pencere yabancı. scripts/x2_kapi_egit.py üretir; yalnız dev kümesiyle eğitildi.',
        'model': 'EfficientAT mn04_as (MIT), core/src/jvmTest/resources/siniflandirici/mn04.onnx',
        'pencere_sn': PEN * 0.01, 'adim_sn': ADIM * 0.01,
        'agirlik': [round(float(v), 8) for v in w], 'sabit': round(float(b), 8), 'esik': round(esik, 8),
        'egitim': {'kume': 'dev', 'yari': os.environ.get('X2_YARI', 'hepsi'), 'parca': len(veri), 'l2': l2, 'birlikte_korist': birlikte,
                   'etiket': 'korist: temiz' + (' + konusma_5/tv_5/bagirma (bağırmaya değmeyen)' if birlikte else '') + ' (≥ yarısı nota içinde); yabancı: '
                             + ', '.join(YABANCI) + ' (≥ yarısı etkin aralıkta; sus_bagirma ≥ %30)'
                             + ('; yöntem 4: bagirma senaryosunda bağırma kaplaması ≥ %30 olan pencereler (korist + bağırma) yabancı' if ust_uste else ''),
                   'ust_uste': ust_uste,
                   'esik_kurali': 'dev temiz korist pencerelerinin %95i kalır (örneklem içi)',
                   'orneklem_ici': {s: {'oran': round(o, 4), 'n': n} for s, (o, n) in ic.items()},
                   'capraz_dogrulama_3kat': {s: {'oran': round(o, 4), 'n': n} for s, (o, n) in cv.items()}},
        'ornek': {'giris': 'sentetik(3 * 22050, 22050)', 'puan': [round(float(v), 6) for v in puan(L, w, b)]},
    }, open(cikti, 'w'), ensure_ascii=False, indent=1)
    print('yazıldı:', cikti, 'eşik', esik)


if __name__ == '__main__':
    main()
