#!/usr/bin/env python3
"""EK3 X3 (c) hata dökümü: KulliyatX3cTest'in X3C_AYRINTI=1 günlüğünden kayıt, nota ve neden.

Kullanım: python3 scripts/x3c_dokum.py <günlük> [--ayrinti]
Günlük: X3C=1 X3C_KUME=dev X3C_AYRINTI=1 ./gradlew :core:jvmTest --offline --rerun --tests ...KulliyatX3cTest -i
Yarılar: dev'in 12 parçası numara sırasıyla; çift sıradakiler seçim (ayar), tekler rapor (örneklem dışı).
Eşleme testteki gibidir (birebir, perde aynı, başlangıç ±50 ms). Çıktı ham notalar içerir: testdata-ozel dışına yazmayın.
"""
import collections
import re
import sys


def notlar(s, oneri=False):
    out = []
    for t in s.split(', '):
        if not t:
            continue
        if oneri:
            m = re.match(r'(\d+)@([\d.]+)-([\d.]+)([AFC])([\d.]+)', t)
            out.append((int(m[1]), float(m[2]), float(m[3]), m[4], float(m[5])))
        else:
            m = re.match(r'(\d+)@([\d.]+)', t)
            out.append((int(m[1]), float(m[2])))
    return out


def oku(yol):
    kayitlar, cur = [], {}
    for l in open(yol, encoding='utf-8'):
        l = l.strip()
        if l.startswith('X3C_DOGRU '):
            cur['d'] = notlar(l[10:])
        elif l.startswith('X3C_PORTE '):
            cur['p'] = notlar(l[10:])
        elif l.startswith('X3C_ONERI '):
            cur['o'] = notlar(l[10:], True)
        elif l.startswith('X3C pro-'):
            m = re.match(r'X3C ((\S+)-(\w)) no=(\d)', l)
            cur.update(ad=m[1], parca=m[2], parti=m[3], no=int(m[4]), satir=l)
            kayitlar.append(cur)
            cur = {}
    return kayitlar


def sinifla(k):
    d, p = k['d'], k['p']
    n_on = int(re.search(r'önerilen=(\d+)', k['satir'])[1])
    o = k['o'][:n_on]  # testteki gibi kayıt sonundan sonraki öneriler sayılmaz
    pS = [x[1] for x in p]
    kul = [False] * len(o)
    es = [None] * len(d)
    for i, x in enumerate(d):
        for j, y in enumerate(o):
            if not kul[j] and y[0] == x[0] and abs(y[1] - x[1]) <= 0.05:
                kul[j] = True
                es[i] = j
                break
    dg = sum(e is not None for e in es)
    olay = []
    serbest = [j for j in range(len(o)) if not kul[j]]
    alinan = set()
    for i in (i for i in range(len(d)) if es[i] is None):
        x = d[i]
        pm = [q[0] for q in p if abs(q[1] - x[1]) < 1e-3]
        ay = [j for j in serbest if j not in alinan and abs(o[j][1] - x[1]) <= 0.05]
        if ay:
            j = ay[0]
            alinan.add(j)
            y = o[j]
            df = y[0] - x[0]
            if y[3] == 'C':
                t = 'perde: çıkarılamadı (porte perdesi konuldu, doğru farklı)'
            elif abs(df) == 12:
                t = 'perde: oktav'
            elif pm and y[0] == pm[0]:
                t = 'perde: porte perdesi verildi (alt parti farklı)'
            elif abs(df) <= 2:
                t = 'perde: ±1-2 yarım ses'
            else:
                t = 'perde: diğer'
            olay.append((t, f'doğru {x[0]}@{x[1]:.2f} öneri {y[0]}@{y[1]:.2f}{y[3]}{y[4]:.1f} porte {pm}'))
            continue
        ay = [j for j in serbest if j not in alinan and o[j][0] == x[0] and abs(o[j][1] - x[1]) <= 0.4]
        if ay:
            j = ay[0]
            alinan.add(j)
            y = o[j]
            olay.append(('zaman: başlangıç kayık (>50 ms)', f'doğru {x[0]}@{x[1]:.2f} öneri {y[0]}@{y[1]:.2f}{y[3]} Δ={y[1] - x[1]:+.2f}'))
            continue
        ek = ' [portede başlangıç]' if pm else ' [porte dışı başlangıç]'
        ort = [y for y in o if y[1] < x[1] - 0.05 and y[2] > x[1] + 0.05]
        t = ('eksik: önceki nota üstünü örttü' if ort else 'eksik: öneri yok') + ek
        olay.append((t, f'doğru {x[0]}@{x[1]:.2f} örten {[(y[0], round(y[1], 2), y[3]) for y in ort]}'))
    for j in serbest:
        if j in alinan:
            continue
        y = o[j]
        portede = any(abs(t - y[1]) < 1e-3 for t in pS)
        if y[3] == 'C':
            t = 'fazla: çıkarılamadı notası (doğru cevapta yok)'
        else:
            t = 'fazla: sahte nota' + (' [portede başlangıç]' if portede else ' [porte dışı başlangıç]')
        olay.append((t, f'öneri {y[0]}@{y[1]:.2f}-{y[2]:.2f}{y[3]}{y[4]:.1f}'))
    cik = sum(1 for y in o if y[3] == 'C')
    return dg, max(len(d), len(o)), len(o), cik, olay


def main():
    kayitlar = oku(sys.argv[1])
    ayr = '--ayrinti' in sys.argv
    parcalar = sorted({k['parca'] for k in kayitlar})
    secim = {p for i, p in enumerate(parcalar) if (i + 1) % 2 == 0}
    grup = collections.defaultdict(lambda: [0, 0, 0, 0])
    tur = collections.defaultdict(collections.Counter)
    satirlar = []
    for k in kayitlar:
        dg, payda, on, cik, olay = sinifla(k)
        yari = 'secim' if k['parca'] in secim else 'rapor'
        for g in (yari, 'tum', k['parti'], yari + '-' + k['parti']):
            G = grup[g]
            G[0] += dg; G[1] += payda; G[2] += on; G[3] += cik
        for t, _ in olay:
            tur[yari][t] += 1
            tur['tum'][t] += 1
        satirlar.append((k['ad'], k['no'], yari, dg, len(k['d']), on, cik, payda - dg, olay))

    def pct(a, b):
        return f'{100 * a / b:.1f}% ({a}/{b})' if b else '-'
    print('seçim yarısı (çift sıra):', ' '.join(sorted(secim)))
    print('rapor yarısı (tek sıra): ', ' '.join(p for p in parcalar if p not in secim))
    for g in ['secim', 'rapor', 'tum', 'S', 'A', 'T', 'B'] + [y + '-' + p for y in ('secim', 'rapor') for p in 'SATB']:
        G = grup[g]
        print(f'{g:9s} doğruluk {pct(G[0], G[1])}  çıkarılamayan {pct(G[3], G[2])}')
    for y in ('secim', 'rapor', 'tum'):
        print(f'\n== hata türleri ({y}; olay sayısı, hata ≈ max(eksik, fazla) kayıt başına) ==')
        for t, n in tur[y].most_common():
            print(f'{n:4d}  {t}')
    print('\n== kayıt başına (hata = payda - doğru) ==')
    for s in sorted(satirlar, key=lambda s: -s[7]):
        if s[7] == 0 and not s[8]:
            continue
        print(f'{s[0]} no={s[1]} [{s[2]}] doğru {s[3]}/{s[4]} önerilen {s[5]} çık {s[6]} hata {s[7]}')
        if ayr:
            for t, a in s[8]:
                print(f'     - {t}: {a}')


if __name__ == '__main__':
    main()
