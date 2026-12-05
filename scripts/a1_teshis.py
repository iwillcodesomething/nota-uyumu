"""Görev 7 A1 teşhisi: A1TeshisTest dökümündeki (testdata-ozel/cikti-a1/a1-teshis.json, git dışı) haksız kırmızı
notaları sınıflandırır (docs/olcumler/a1-bas-onkayit.md §1). Yalnız özet sayı yazdırır; -v yeşil notaları da döker.
Kullanım: python3 scripts/a1_teshis.py [döküm.json] [-v]
"""
import json, statistics as st, sys
d = json.load(open(next((a for a in sys.argv[1:] if not a.startswith('-')), 'testdata-ozel/cikti-a1/a1-teshis.json')))

def med(v): return st.median(v) if v else None
def kat(c): return c - 1200 * round(c / 1200)

def cekirdek(n, kaynak):
    a, b = n['t'], n['t'] + n['sure']
    a2 = a + min(0.2 * n['sure'], 0.12); b2 = b - 0.04
    out = []
    for r in n[kaynak]:
        t, c = r[0], r[1]
        if c is None or not (a2 <= t < b2): continue
        if kaynak == 'kare' and not r[2]: continue
        if kaynak == 'swift' and not r[2]: continue
        out.append(c)
    return out

for k in d['kayitlar']:
    ns = k['notalar']
    ev = [n for n in ns if n['degerlendirildi']]
    for n in ns:
        n['_k'] = med(cekirdek(n, 'kare'))
        n['_s'] = med([kat(c) for c in cekirdek(n, 'swift')])
    sinif = {}
    for n in ev:
        if n['dogruluk'] >= 0.5: continue
        m = n['medyan']
        # komşu bağlam: ±5 sn içindeki öbür değerlendirilmiş notaların çekirdek medyanı (katlanmış)
        kom = [kat(x['_k']) for x in ev if x is not n and abs(x['t'] - n['t']) <= 5 and x['_k'] is not None]
        km = med(kom)
        ilk = [c for t, c, g in n['kare'] if c is not None and g and n['t'] <= t < n['t'] + n['sure']]
        son2 = ilk[len(ilk) // 3:]
        sw = n['_s']
        aralik = []
        for kom_m in (n['onceki'], n['sonraki']):
            if kom_m is not None and kom_m != n['midi']: aralik.append((kom_m - n['midi']) * 100)
        if n['kisaBirim'] or n['neden'] and n['neden'].startswith('KONTUR'):
            s = 'kısa nota (kontur)'
        elif abs(m) > 300 or (ilk and sum(1 for c in ilk if abs(c) > 600) >= max(2, len(ilk) // 4)):
            s = 'oktav/alt harmonik karışımı (ölçer)'
        elif any(abs(m - a) < 50 for a in aralik):
            s = 'hizalama (komşu notanın perdesi)'
        elif sw is None or abs(kat(m) - sw) > 50 and abs(kat(n['_k'] or m) - sw) > 50:
            s = 'ölçüm gürültüsü (SwiftF0 ayrışıyor)'
        elif son2 and abs(med(son2)) < 35:
            s = 'nota başı/geçiş'
        elif 35 <= abs(m) <= 150:
            s = 'ton kayması: yerel eğilim' if km is not None and km * m > 0 and abs(km) >= 20 else 'ton kayması: tek nota'
        else:
            s = 'diğer'
        sinif.setdefault(s, []).append((round(n['t'], 2), round(m), None if km is None else round(km), None if sw is None else round(sw)))
    toplam = sum(len(v) for v in sinif.values())
    dy = sum(1 for n in ns if not n['degerlendirildi'])
    print(f"\n{k['kayit']}: doğrulanmış {len(ns)}, değerlendirilen {len(ev)}, kırmızı {toplam} (%{100*toplam/max(1,len(ev)):.2f}), değ. yok {dy} (%{100*dy/max(1,len(ns)):.2f}), eğilim {k['egilim']:+.1f} c")
    for s, v in sorted(sinif.items(), key=lambda x: -len(x[1])):
        print(f"  {s}: {len(v)} (%{100*len(v)/toplam:.0f})  {v}")
    # yeşil notalarda komşu bağlam ve SwiftF0
    if '-v' in sys.argv:
        for n in ev:
            if n['dogruluk'] >= 0.5 and n['_k'] is not None and abs(kat(n['_k'])) > 30:
                print('   yeşil/sarı büyük çekirdek', round(n['t'], 2), round(n['_k']), n['medyan'] and round(n['medyan']))
