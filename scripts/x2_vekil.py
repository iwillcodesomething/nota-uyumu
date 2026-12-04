"""EK3 X2 yöntem 4/5 seçimi için vekil ölçüm (YALNIZ dev çift yarı; seçim aracıdır, ölçüt değildir).

Kotlin zincirinin kabası: SwiftF0 (sesli eşik) → DIZI kapısı (lojistik ağırlık, eşik; `DiziKapisi` eşi) → [yöntem 5 sıçrama
filtresi] → nota merkezi (`Scorer.merkezPerde` eşi, akort ve birim yok) → kırmızı (|merkez| ≥ 57 c). Hedefli kanıt
(HedefliAkis) yok sayılır: SwiftF0'ın hedeften uzak perdesi olduğu gibi kalır, bu yüzden kırmızı oranları gerçek zincirden
KÖTÜMSERDİR; yalnız yapılandırmaları birbiriyle karşılaştırmak içindir. Ölçüt sayıları dışarıda tutulan tek yarıda
KulliyatX2Test / KulliyatPuanTest ile (kuyruk) alınır; bu betik tek yarıyı reddeder.

Önbellek: `x2_kapi_egit.py` / `x2_kapi_kural.py` ile aynı (<parça>__<senaryo>.npz mn04 logitleri, <parça>__<senaryo>__sf0.npz
SwiftF0); eksikleri burada hesaplanır (hatali, bagirma_hatali), düzey <parça>__<senaryo>__db.npy.

Satırlar (çift yarı): x2.3 bağırmadan kırmızı / değ. yok (temizde vekil-kırmızı olmayan, bağırmaya değen hatasız nota),
korist kalan (kare; temizde sesli ve kapıdan geçen hatasız nota karesi), değ. yok nota, yabancı geçen (sus_*, nota anı),
haksız ceza, hata yakalama ve oktav yakalama (hatali, bagirma_hatali; değ. yok dahil).

Kullanım: python3 -I scripts/x2_vekil.py <külliyat/dev> <önbellek> <swift_f0 paket> <mn04.onnx> <ağırlık.json|-> <eşik> <sesli>
          [sicrama=<en uzun sn>,<cent>,<dB>]   (dB 0: düzey koşulu yok)
"""
import glob, json, os, sys, wave
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

HATA_CENT = 25 * 80 / 35  # ScoringSettings.hataCent


class Veri:
    def __init__(self, kok, ob, paket, mn04):
        if os.path.basename(os.path.abspath(kok).rstrip('/')) != 'dev':
            raise SystemExit('vekil yalnız dev kümesiyle: ' + kok)
        self.kok, self.ob, self.paket, self.mn04 = kok, ob, paket, mn04
        self._sw = self._m = None

    def parcalar(self):
        l = sorted(glob.glob(self.kok + '/*/ses/x2/x2.json'))
        return [os.path.dirname(os.path.dirname(os.path.dirname(p))) for p in l[0::2]]  # yalnız çift yarı

    @staticmethod
    def yol(p, sen):
        return f'{p}/ses/{sen}.wav' if sen in ('temiz', 'hatali') else f'{p}/ses/x2/{sen}.wav'

    @staticmethod
    def wav(yol):
        with wave.open(yol, 'rb') as w:
            return np.frombuffer(w.readframes(w.getnframes()), dtype='<i2').astype(np.float32) / 32768.0, w.getframerate()

    def _a16(self, p, sen):
        x, sr = self.wav(self.yol(p, sen))
        n16 = int(len(x) * 16000 / sr)
        return np.interp(np.arange(n16) * sr / 16000, np.arange(len(x)), x).astype(np.float32)

    def sf0(self, p, sen):
        """→ t, hz, güven, düzey dB (SwiftF0Sonuc.duzeyDb eşi)."""
        ad = os.path.basename(p)
        f = os.path.join(self.ob, ad + '__' + sen + '__sf0.npz'); fd = os.path.join(self.ob, ad + '__' + sen + '__db.npy')
        a = None
        if os.path.exists(f):
            z = np.load(f); hz, c = z['p'], z['c']
        else:
            import onnxruntime as ort
            if self._sw is None:
                so = ort.SessionOptions(); so.intra_op_num_threads = 1; so.inter_op_num_threads = 1
                self._sw = ort.InferenceSession(self.paket + '/swift_f0/model.onnx', so, providers=['CPUExecutionProvider'])
            a = self._a16(p, sen)
            hz, c = self._sw.run(['pitch', 'confidence'], {'audio': a[None], 'fmin': np.asarray(46.875, dtype=np.float32), 'fmax': np.asarray(2093.75, dtype=np.float32)})
            hz, c = hz[0], c[0]; np.savez(f, p=hz, c=c)
        if os.path.exists(fd):
            db = np.load(fd)
        else:
            a = (self._a16(p, sen) if a is None else a).astype(np.float64)
            g = np.array([float(np.sum(a[k * 256:(k + 1) * 256] ** 2)) for k in range(len(c))])
            db = 20 * np.log10(np.maximum(np.sqrt((np.r_[0.0, g[:-1]] + g) / 512), 1e-7)); np.save(fd, db)
        return np.arange(len(c)) * 256 / 16000, hz.astype(np.float64), c.astype(np.float64), db

    def logit(self, p, sen):
        import x2_kapi_egit as eg
        f = os.path.join(self.ob, os.path.basename(p) + '__' + sen + '.npz')
        if os.path.exists(f):
            z = np.load(f); return z['L'], z['bas']
        if self._m is None: self._m = eg.Mn04(self.mn04)
        x, sr = self.wav(self.yol(p, sen))
        L, bas = self._m.logit(x, sr); np.savez(f, L=L, bas=bas); return L, bas


def midi(hz, c, esik):
    return np.where(c >= esik, 69 + 12 * np.log2(np.maximum(hz, 1e-6) / 440), np.nan)


def diziler(m, sic=80.0):
    out = []; n = len(m); i = 0
    while i < n:
        if np.isnan(m[i]): i += 1; continue
        k = i + 1
        while k < n and not np.isnan(m[k]) and abs(m[k] - m[k - 1]) * 100 < sic: k += 1
        out.append((i, k)); i = k
    return out


def aralikta(t, ar):
    r = np.zeros(len(t), bool)
    for a, b in ar: r |= (t >= a) & (t < b)
    return r


def dizi_kapisi(s_w, bas, t, m):
    """DiziKapisi.DIZI: dizinin [baş − 0,25, son + 0,25] aralığına merkezi düşen pencerelerin ortalaması (NaN: sessiz)."""
    mer = bas + 0.5
    puan = np.full(len(t), np.nan)
    for i, k in diziler(m):
        sec = (mer >= t[i] - 0.25) & (mer <= t[k - 1] + 0.25)
        j = int(np.clip(round((t[i] - 0.5) / 0.25), 0, len(s_w) - 1))
        puan[i:k] = s_w[sec].mean() if sec.any() else s_w[j]
    return puan


def sicrama(t, m, db, dmax=1.0, ctx=0.5, j_cent=300.0, l_db=5.0):
    """Yöntem 5 (geri alınan Kotlin `SicramaFiltresi` ile aynı kural): ≤ dmax sn bölge, iki yandaki ctx sn bağlamın ortanca
    perdesinden ≥ j_cent uzak ve (l_db > 0 ise) ortanca düzeyinden ≥ l_db yüksek → atılır. Hedefe bakmaz."""
    diz = []
    for i, k in diziler(m):
        med = float(np.median(m[i:k]))
        if diz and abs(med - diz[-1][2]) * 100 < 80 and t[i] - t[diz[-1][1] - 1] <= 0.1:
            a = diz[-1][0]; v = m[a:k]; diz[-1] = [a, k, float(np.median(v[~np.isnan(v)]))]
        else:
            diz.append([i, k, med])
    at = np.zeros(len(t), bool); ses = ~np.isnan(m)
    for a, b, med in diz:
        if t[b - 1] - t[a] + 0.016 > dmax: continue
        lo = np.searchsorted(t, t[a] - ctx); hi = np.searchsorted(t, t[b - 1] + ctx, side='right')
        taraf = [np.arange(lo, a)[ses[lo:a]], np.arange(b, hi)[ses[b:hi]]]
        taraf = [x for x in taraf if len(x) >= 5]
        if not taraf or not all(abs(med - np.median(m[x])) * 100 >= j_cent for x in taraf): continue
        if l_db > 0 and np.mean(db[a:b][ses[a:b]]) - np.median(db[np.concatenate(taraf)]) < l_db: continue
        at[a:b] = True
    return at


def merkez(sap):
    o = sorted(sap)[len(sap) // 2]
    a, b = 0, len(sap)
    while a < b - 1 and abs(sap[a] - o) > 50: a += 1
    while b - 1 > a and abs(sap[b - 1] - o) > 50: b -= 1
    tut = sorted(x for x in sap[a:b] if abs(x - o) <= 100) or [o]
    k = len(tut) // 10
    return float(np.mean(tut[k:len(tut) - k]))


def nota(n, t, m, at):
    """→ None (kısa / pencere yok) | 'dy' (değerlendirilemedi) | (kırmızı mı, merkez cent)."""
    b, s = n['plan_bas'], n['plan_son']; d = s - b
    sel = (t >= b + min(0.12, d * 0.2)) & (t < s - min(0.04, d * 0.1))
    if not sel.any(): return None
    w0 = sel.sum(); w = (sel & ~at).sum()
    if w < 0.6 * w0 or w == 0: return 'dy'
    v = m[sel & ~at]; sap = list((v[~np.isnan(v)] - n['midi']) * 100)
    if len(sap) < 3 or d < 0.12: return None
    c = merkez(sap); mc = abs(c)
    perde = 1.0 if mc <= 25 else (0.0 if mc >= HATA_CENT - 1e-6 else 1 - 0.5 * (mc - 25) / (HATA_CENT - 25))
    return (perde * min(1.0, len(sap) / max(1.0, 0.6 * w)) < 0.5, c)


SENARYO = ('temiz', 'konusma_5', 'tv_5', 'bagirma', 'sus_konusma', 'sus_tv', 'sus_bagirma', 'hatali', 'bagirma_hatali')


def calistir(v, agirlik, esik, sesli, sic=None):
    j = json.load(open(agirlik)) if agirlik else None
    w = np.array(j['agirlik']) if j else None; sabit = j['sabit'] if j else 0.0
    S = {}
    def ekle(ad, x): a = S.setdefault(ad, [0, 0]); a[0] += int(bool(x)); a[1] += 1
    for p in v.parcalar():
        et = json.load(open(p + '/ses/etiket.json')); xj = json.load(open(p + '/ses/x2/x2.json'))['senaryolar']
        notalar = [n for n in et['notalar'] if n['plan_son'] <= et['sure']]
        r = {}
        for sen in SENARYO:
            t, hz, c, db = v.sf0(p, sen); m = midi(hz, c, sesli)
            at = np.zeros(len(t), bool)
            if w is not None:
                L, bas = v.logit(p, sen)
                at |= ~np.isnan(m) & (dizi_kapisi(L.astype(np.float64) @ w + sabit, bas, t, m) < esik)
            if sic is not None:
                at |= ~np.isnan(m) & sicrama(t, m, db, *sic)
            r[sen] = (t, m, at)
        tT, mT, aT = r['temiz']
        dT = {n['i']: nota(n, tT, mT, aT) for n in notalar}
        for n in notalar:
            if n['hata'] is None and dT[n['i']] is not None:
                ekle('degyok:temiz', dT[n['i']] == 'dy')
                if dT[n['i']] != 'dy': ekle('haksiz:temiz', dT[n['i']][0])
        for sen in ('konusma_5', 'tv_5', 'bagirma'):
            t, m, at = r[sen]; k = min(len(t), len(tT))
            ic = np.zeros(k, bool)
            for n in notalar:
                if n['hata'] is None: ic |= (tT[:k] >= n['plan_bas']) & (tT[:k] < n['plan_son'])
            ref = ic & ~np.isnan(mT[:k]) & ~aT[:k]
            for x in (~np.isnan(m[:k]) & ~at[:k])[ref]: ekle('kalan:' + sen, x)
            for n in notalar:
                if n['hata'] is not None: continue
                d = nota(n, t, m, at)
                if d is None: continue
                ekle('degyok:' + sen, d == 'dy')
                if sen != 'bagirma' and d != 'dy': ekle('haksiz:' + sen, d[0])
        t, m, at = r['bagirma']; ar = xj['bagirma']['araliklar']
        for n in notalar:
            if n['hata'] is not None or not any(n['plan_bas'] < b and n['plan_son'] > a for a, b in ar): continue
            dt = dT[n['i']]
            if not isinstance(dt, tuple) or dt[0]: continue
            d = nota(n, t, m, at)
            if d is None: continue
            ekle('x2.3_kirmizi', d != 'dy' and d[0]); ekle('x2.3_degyok', d == 'dy')
        for sen in ('sus_konusma', 'sus_tv', 'sus_bagirma'):
            t, m, at = r[sen]
            ic = np.zeros(len(t), bool)
            for n in notalar: ic |= (t >= n['plan_bas']) & (t < n['plan_son'])
            if sen == 'sus_bagirma': ic &= aralikta(t, xj[sen]['araliklar'])
            for x in (~np.isnan(m) & ~at)[ic]: ekle('x2.1:' + sen, x)
        for sen in ('hatali', 'bagirma_hatali'):
            t, m, at = r[sen]
            for n in notalar:
                if n['hata'] is None: continue
                tur = n['hata'].split(':')[0]; dt = dT[n['i']]
                ts = dt[1] if isinstance(dt, tuple) else n['dogal_cent']
                if tur not in ('oktav', 'kisa_aralik') and abs(ts + n['hata_cent']) < 80: continue
                d = nota(n, t, m, at)
                if d is None: continue
                ekle('degyok_hatali:' + sen, d == 'dy')
                if d == 'dy': continue
                ekle('yakalama:' + sen, d[0])
                if tur == 'oktav': ekle('oktav:' + sen, d[0])
    return S


SATIRLAR = [['x2.3_kirmizi', 'x2.3_degyok'], ['kalan:konusma_5', 'kalan:tv_5', 'kalan:bagirma'],
            ['degyok:konusma_5', 'degyok:tv_5', 'degyok:bagirma', 'degyok:temiz'], ['x2.1:sus_konusma', 'x2.1:sus_tv', 'x2.1:sus_bagirma'],
            ['haksiz:temiz', 'haksiz:konusma_5', 'haksiz:tv_5'],
            ['yakalama:hatali', 'oktav:hatali', 'degyok_hatali:hatali', 'yakalama:bagirma_hatali', 'oktav:bagirma_hatali', 'degyok_hatali:bagirma_hatali']]


def main():
    a = sys.argv[1:]
    v = Veri(*a[:4])
    ag = None if a[4] == '-' else a[4]
    sic = next((tuple(float(x) for x in s.split('=')[1].split(',')) for s in a[7:] if s.startswith('sicrama=')), None)
    sic = (sic[0], 0.5, sic[1], sic[2]) if sic else None
    S = calistir(v, ag, float(a[5]), float(a[6]), sic)
    print(f'vekil (dev çift yarı, {len(v.parcalar())} parça): ağırlık {ag}, eşik {a[5]}, sesli {a[6]}, sıçrama {sic}')
    for satir in SATIRLAR:
        print(' | '.join(f'{k} ' + (f'%{100 * S[k][0] / S[k][1]:.2f} (n={S[k][1]})' if k in S else '—') for k in satir))


if __name__ == '__main__':
    main()
