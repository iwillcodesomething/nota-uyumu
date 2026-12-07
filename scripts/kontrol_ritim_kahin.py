"""v5 F2 tur 2 kâhin ritim analizi (dev, gerçek başlangıçlar; ölçüt değil, tasarım sorusu). Kullanım: KONTROL_DIZIN=... python3 scripts/kontrol_ritim_kahin.py [K]
Yöntemlerin hatasız/hatalı ayrımı.
a) tek komşu + yerel tempo (tur 1 motoru), iki taraf aynı işaret, küçüğü
b) sol / sağ K komşuya ayrı Theil–Sen doğrusu, dış kestirim; iki taraf aynı işaret, küçüğü
p) plan_bas'a göre (tempo eğrisi kâhinden biliniyor): üst sınır
"""
import json, glob, os, sys, statistics as st

kok = os.environ.get('KONTROL_DIZIN', os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'testdata-ozel', 'kontrol'))


def theil(xs, ys):
    s = [(ys[b] - ys[a]) / (xs[b] - xs[a]) for a in range(len(xs)) for b in range(a + 1, len(xs)) if xs[b] - xs[a] > 1e-3]
    if not s:
        return None
    m = st.median(s)
    return m, st.median([y - m * x for x, y in zip(xs, ys)])


def ikitaraf(d1, d2):
    if d1 is None or d2 is None:
        return None
    if (d1 > 0) != (d2 > 0):
        return 0.0
    return (1 if d1 > 0 else -1) * min(abs(d1), abs(d2))


def yontemler(W, T, j, K):
    out = {}
    n = len(W)
    # a: yerel tempo = komşu IOI oranlarının ortancası (±6)
    if 0 < j < n - 1:
        r = [(T[k] - T[k - 1]) / (W[k] - W[k - 1]) for k in range(max(1, j - 6), min(n, j + 7)) if k != j and k - 1 != j and W[k] - W[k - 1] > 1e-3]
        tp = st.median(r) if r else 1.0
        out['a'] = ikitaraf(T[j] - (T[j - 1] + (W[j] - W[j - 1]) * tp), T[j] - (T[j + 1] - (W[j + 1] - W[j]) * tp))
    else:
        out['a'] = None
    if 0 < j < n - 1:
        r = [(T[k] - T[k - 1]) / (W[k] - W[k - 1]) for k in range(max(1, j - 6), min(n, j + 7)) if k != j and k - 1 != j and W[k] - W[k - 1] > 1e-3]
        tp = st.median(r) if r else 1.0
        for KK in (2, 3):
            L = [T[j] - (T[k] + (W[j] - W[k]) * tp) for k in range(max(0, j - KK), j)]
            R = [T[j] - (T[k] - (W[k] - W[j]) * tp) for k in range(j + 1, min(n, j + KK + 1))]
            out['c%d' % KK] = ikitaraf(st.median(L), st.median(R))
    else:
        out['c2'] = out['c3'] = None
    sol = list(range(max(0, j - K), j)); sag = list(range(j + 1, min(n, j + K + 1)))
    def dis(idx):
        if len(idx) < 2:
            return None
        f = theil([W[k] for k in idx], [T[k] for k in idx])
        return None if f is None else T[j] - (f[1] + f[0] * W[j])
    out['b'] = ikitaraf(dis(sol), dis(sag))
    return out


K = int(sys.argv[1]) if len(sys.argv) > 1 else 3
rows = []
for f in sorted(glob.glob(kok + '/dev/*/dogruluk.json')):
    d = json.load(open(f))
    if not d['yer']['var']:
        continue
    e = json.load(open(kok + '/eserler/%s/nota.json' % d['eser']))
    parti = next(p for p in e['partiler'] if p['id'] == d['parti_id'])
    ol = e['olculer']; esl = d['yer']['olcu_eslemesi']
    cum = [0.0]
    for m in esl:
        cum.append(cum[-1] + ol[m - 1]['son'] - ol[m - 1]['bas'])
    ns = [n for n in d['notalar'] if n.get('kayit_bas') is not None]
    W = [cum[n['olcu'] - 1] + parti['notalar'][n['nota_indeksi']][1] - ol[esl[n['olcu'] - 1] - 1]['bas'] for n in ns]
    T = [n['kayit_bas'] for n in ns]
    for j, n in enumerate(ns):
        h = n['hata']
        if h is None and n['etkilenen']:
            continue
        y = yontemler(W, T, j, K)
        y['p'] = n['zaman_sapma_ms'] / 1000
        rows.append((h['tur'] if h else None, abs(h.get('ms', 0)) if h else 0, y, d['kosul']))

for m in ('a', 'c2', 'c3', 'p'):
    ok = [abs(r[2][m]) * 1000 for r in rows if r[0] is None and r[2][m] is not None]
    nn = sum(1 for r in rows if r[0] is None)
    print('yontem', m, 'K', K, 'hatasiz olculen %d/%d' % (len(ok), nn))
    for E in (50, 60, 70, 80, 100, 120):
        s = ' E %3d haksiz %.3f' % (E, sum(a >= E for a in ok) / len(ok))
        for ms in (100, 200):
            x = [r for r in rows if r[0] in ('ERKEN', 'GEC') and r[1] == ms]
            yak = sum(r[2][m] is not None and abs(r[2][m]) * 1000 >= E and (r[2][m] < 0) == (r[0] == 'ERKEN') for r in x)
            s += '  %dms %d/%d' % (ms, yak, len(x))
        print(s)
