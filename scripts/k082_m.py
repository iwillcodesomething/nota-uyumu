#!/usr/bin/env python3
"""K-082 yöntem M (ölçer katmanı) teşhis ve ölçüm tabloları. Girdi: K082MTest çıktısı (K082M_CIKTI).

Kullanım:
  python3 -I scripts/k082_m.py teshis <dizin>            # alt sınıf teşhisi (taban; ön-kayıt §1)
  python3 -I scripts/k082_m.py tablo <dizin> --kume egitim|disarida|gercek [--adaylar taban,M1,...] [--json f]

Teşhis tanımları (ön-kayıt docs/olcumler/k082-M-onkayit.md §1):
  - haksız kırmızı: doğru eşin (temiz; gerçekte hakem UYUYOR / etiketsiz) değerlendirilen notası, doğruluk < 0,5.
  - sapan kare: notanın ölçülmüş, güvenilir karesi, |ölçülen − (hedef + etiketteki merkez sapması)| > 57 c
    (gerçekte etiket yok: hedef).
  - kare sınıfı (ilk tutan): eşlik sesi (o anda çalan öbür parti notası ±50 c; üst / iç / alt ses), eşlik oktavı (±1200),
    eşlik harmoniği (+1902, +2400, +2786), kendi oktavı/alt harmoniği (hedef ±1200, −1902), kendi harmoniği (+1902),
    diğer. Nota sınıfı: sapan karelerinin çoğunluk sınıfı.
"""
import json, os, sys
from collections import Counter, defaultdict

PARTILER = ['Soprano', 'Alto', 'Tenor', 'Bas', 'S/T*']
SAPMA = 57.0


def parti_ad(p):
    p = (p or '').split(' ')[0].rstrip(',')
    if p in ('Bass', 'Bas'): return 'Bas'
    return p if p in PARTILER else 'S/T*'


def yukle(d, onek):
    for f in sorted(os.listdir(d)):
        if f.startswith(onek) and f.endswith('.json'):
            yield json.load(open(os.path.join(d, f)))


def kirmizi(r): return r is not None and r[0] and r[1] is not None and r[1] < 0.5
def gri(r): return r is None or not r[0]


def kare_sinifi(m, hedef, t, obur):
    """m, hedef: cent (midi × 100). obur: [(midi, bas, son)]."""
    calan = sorted({o[0] for o in obur if o[1] - 0.05 <= t < o[2] + 0.05})
    if calan:
        for o in calan:
            if abs(m - o * 100) <= 50:
                if o == calan[-1] and o * 100 > hedef: return 'eşlik: üst ses'
                if o == calan[0] and o * 100 < hedef: return 'eşlik: alt ses (kök)'
                return 'eşlik: iç ses'
        for o in calan:
            if min(abs(m - o * 100 - 1200), abs(m - o * 100 + 1200)) <= 50: return 'eşlik oktavı'
        for o in calan:
            if any(abs(m - o * 100 - h) <= 50 for h in (1902, 2400, 2786)): return 'eşlik harmoniği'
    d = m - hedef
    if any(abs(d - h) <= 80 for h in (-1200, 1200, -2400)): return 'kendi oktavı'
    if abs(d + 1902) <= 80 or abs(d + 702) <= 80: return 'kendi alt harmoniği'
    if abs(d - 1902) <= 80 or abs(d - 702) <= 80: return 'kendi harmoniği'
    if abs(d) <= 150: return 'yakın (≤ 150 c)'
    return 'diğer'


def teshis(d):
    out = []
    for tur, onek in (('sentetik', 'teshis-insan-'), ('gercek', 'teshis-gercek-')):
        notlar = list(yukle(d, onek))
        if not notlar: continue
        sinif = defaultdict(Counter)       # (koşul, parti) -> nota sınıfı sayısı
        yolc = defaultdict(Counter)        # koşul -> sapan karelerin dalı
        kapsama = defaultdict(lambda: [0, 0, 0, 0, 0, 0])  # koşul -> [sapan kare, gerçek perde 1. adayda, 2-3. adayda, hiçbirinde]
        konum = defaultdict(Counter)
        altharm = Counter()   # koşul -> şarkıcının perdesi ölçülenin harmoniği olan (ölçülen alt harmonik) haksız nota
        gri_s = defaultdict(Counter)
        toplam = defaultdict(lambda: [0, 0, 0])  # (koşul, parti) -> [değerlendirilen, haksız, gri]
        for k in notlar:
            p = parti_ad(k['parti'])
            if tur == 'gercek' and p == 'Bas': p = 'Bas (%s)' % k['kayit'].split('_')[0]
            kos = ('eşlikli' if k['kosul']['eslik'] else 'eşliksiz') if tur == 'sentetik' else 'gerçek'
            # kayıt düzeyi düzey ortancası (düşük enerji ölçütü için)
            dbs = sorted(f[5] for n in k['notalar'] for f in n['kare'] if f[5] is not None and f[4] and f[4] >= 0.5)
            db_ort = dbs[len(dbs) // 2] if dbs else -30
            for n in k['notalar']:
                et = n['etiket']
                if tur == 'sentetik':
                    if et[0] is None: continue
                    hedef = n['midi'] * 100 + (et[3] or 0)
                else:
                    if et[0] not in (None, 'UYUYOR'): continue
                    hedef = n['midi'] * 100
                r = n['r']
                toplam[(kos, p)][2 if gri(r) else 0] += 1
                if gri(r):
                    # gri alt sınıfı
                    kk = n['kare']
                    yollar = Counter(f[3] for f in kk)
                    dbn = [f[5] for f in kk if f[5] is not None]
                    dbm = sorted(dbn)[len(dbn) // 2] if dbn else -99
                    if n['sure'] < 0.25: g = 'kısa nota (< 250 ms)'
                    elif yollar.get('KAPI', 0) >= max(1, len(kk) // 3): g = 'kare kapısı (yabancı ses)'
                    elif yollar.get('HEDEFLI_BELIRSIZ', 0) >= max(1, len(kk) // 3): g = 'hedefli belirsiz (maskeleme)'
                    elif dbm < db_ort - 12: g = 'düşük enerji (≥ 12 dB altı)'
                    else: g = 'diğer (sesli pay / güven)'
                    gri_s[(kos, p)][g] += 1
                    continue
                if not kirmizi(r): continue
                toplam[(kos, p)][1] += 1
                sap = [f for f in n['kare'] if f[1] is not None and f[2] and abs(f[1] - hedef) > SAPMA]
                if not sap:
                    sinif[(kos, p)]['sapan kare yok (sesli pay)'] += 1; continue
                cs = Counter(kare_sinifi(f[1], hedef, f[0], n['obur']) for f in sap)
                ana = cs.most_common(1)[0][0]
                if tur == 'gercek':
                    dbm = sorted(f[5] for f in sap if f[5] is not None)
                    if ana in ('diğer', 'yakın (≤ 150 c)') and n['sure'] < 0.25: ana = 'kısa nota (< 250 ms)'
                    elif ana in ('diğer', 'yakın (≤ 150 c)') and dbm and dbm[len(dbm) // 2] < db_ort - 12: ana = 'düşük enerji'
                sinif[(kos, p)][ana] += 1
                # konum: sapan karelerin notadaki yeri
                t0, t1 = n['t'], n['t'] + n['sure']
                pay = len(sap) / max(1, len([f for f in n['kare'] if f[1] is not None]))
                if pay >= 0.6: konum[kos]['tamamı (≥ %60)'] += 1
                else:
                    orta = sum((f[0] - t0) / max(1e-6, t1 - t0) for f in sap) / len(sap)
                    konum[kos]['baş' if orta < 0.33 else ('son' if orta > 0.67 else 'orta')] += 1
                alt_h = sum(1 for f in sap if any(abs(hedef - f[1] - h) <= 60 for h in (1200, 1902, 2400, 2786)))
                if alt_h * 2 > len(sap): altharm[kos] += 1
                for f in sap:
                    yolc[kos][f[3]] += 1
                    kp = kapsama[kos]; kp[0] += 1
                    ah = f[6] or []
                    yakin = [i for i, a in enumerate(ah) if a is not None and abs(a - hedef) <= 50]
                    if yakin and yakin[0] == 0: kp[1] += 1
                    elif yakin: kp[2] += 1
                    else: kp[3] += 1
                    bp = f[8] if len(f) > 8 else []
                    if any(abs(b[0] * 100 - hedef) <= 60 for b in bp): kp[4] += 1
                    if yakin or any(abs(b[0] * 100 - hedef) <= 60 for b in bp): kp[5] += 1
        out.append('### %s\n' % tur)
        out.append('Nota sayıları (doğru eş): değerlendirilen / haksız / gri\n')
        out.append('| Koşul | Parti | Değ. | Haksız | Gri |\n|---|---|---:|---:|---:|')
        for (kos, p), v in sorted(toplam.items()):
            out.append('| %s | %s | %d | %d | %d |' % (kos, p, v[0] + v[1], v[1], v[2]))
        out.append('\nHaksız kırmızı nota sınıfı (sapan karelerin çoğunluğu):\n')
        siniflar = sorted({c for v in sinif.values() for c in v})
        out.append('| Koşul | Parti | ' + ' | '.join(siniflar) + ' |\n|---|---|' + '---:|' * len(siniflar))
        for (kos, p), v in sorted(sinif.items()):
            out.append('| %s | %s | ' % (kos, p) + ' | '.join(str(v.get(c, 0)) for c in siniflar) + ' |')
        out.append('\nSapan karelerin notadaki yeri (nota): ' + '; '.join('%s: %s' % (k, dict(v)) for k, v in konum.items()))
        out.append('\nŞarkıcının perdesi ölçülen perdenin 2./3./4./5. harmoniği (ölçülen = ortak alt temel) olan haksız nota: ' + str(dict(altharm)))
        out.append('\nSapan karelerin ölçer dalı (kare): ' + '; '.join('%s: %s' % (k, dict(v.most_common())) for k, v in yolc.items()))
        out.append('\nSapan karelerde şarkıcının perdesi (etiket) SwiftF0 adaylarında (kare): 1. aday / 2–3. aday / hiçbiri')
        for kos, v in kapsama.items():
            out.append('- %s: %d kare; 1.: %d, 2–3.: %d (%%%.0f), yok: %d; Basic Pitch tepelerinde (≥ 0,2, ±60 c): %d (%%%.0f); ikisinden birinde: %d (%%%.0f)' % (
                kos, v[0], v[1], v[2], 100 * v[2] / max(1, v[0]), v[3], v[4], 100 * v[4] / max(1, v[0]), v[5], 100 * v[5] / max(1, v[0])))
        out.append('\nGri nota alt sınıfı:\n')
        gs = sorted({c for v in gri_s.values() for c in v})
        out.append('| Koşul | Parti | ' + ' | '.join(gs) + ' |\n|---|---|' + '---:|' * len(gs))
        for (kos, p), v in sorted(gri_s.items()):
            out.append('| %s | %s | ' % (kos, p) + ' | '.join(str(v.get(c, 0)) for c in gs) + ' |')
        out.append('')
    print('\n'.join(out))


YAKALAMA = ('yarim', 'tam', 'oktav', 'yanlis_nota', 'pes_tiz100', 'pes_tiz200')


def hata_turu(h):
    if not h: return None
    t, _, c = h.partition(':')
    return 'pes_tiz' + str(abs(int(float(c)))) if t == 'pes_tiz' else t


class Sayac:
    """k082_a_olc.py ile aynı: oran = kırmızı / değerlendirilen; gri = değerlendirilemeyen / bütün."""
    def __init__(self): self.n = 0; self.deg = 0; self.kir = 0
    def ekle(self, v):
        self.n += 1
        if v is None or not v[0]: return
        self.deg += 1
        if v[1] is not None and v[1] < 0.5: self.kir += 1
    def oran(self): return 100.0 * self.kir / self.deg if self.deg else float('nan')
    def gri(self): return 100.0 * (self.n - self.deg) / self.n if self.n else float('nan')
    def hucre(self):
        return '—' if self.n == 0 else '%%%.1f (%d/%d) / %%%.1f' % (self.oran(), self.kir, self.deg, self.gri())


def topla(d, kume):
    """s[(aday, satır, dilim)] -> Sayac. Dilimler: parti, Toplam, eşlikli/eşliksiz, eşlikli|parti, eşliksiz|parti."""
    s = defaultdict(Sayac); adaylar = []
    onek = 'gercek-' if kume == 'gercek' else 'insan-%s-' % kume
    for k in yukle(d, onek):
        for a in k['adaylar']:
            if a not in adaylar: adaylar.append(a)
        p = parti_ad(k['parti'])
        if kume == 'gercek' and p == 'Bas': p = 'Bas'
        kos = None if kume == 'gercek' else ('eşlikli' if k['kosul']['eslik'] else 'eşliksiz')
        dilimler = [p, 'Toplam'] + ([kos, kos + '|' + p] if kos else ['kayit|' + k['kayit']])
        for n in k['notalar']:
            et = n['etiket']
            if kume == 'gercek':
                h = et[0]
                satir = 'dogru' if h in (None, 'UYUYOR') else ('gercek_hata' if h == 'KAYIT_SAPMASI' else None)
                satirlar = [satir] if satir else []
            else:
                if et[0] is None: continue
                if k['es'] == 'temiz': satirlar = ['dogru'] + (['dogru_hizli'] if et[4] else [])
                else:
                    t = hata_turu(et[1])
                    if t is None: satirlar = ['hatali_es_dogru']
                    elif t in YAKALAMA: satirlar = ['yakalama', t]
                    else: satirlar = [t]
            for a in adaylar:
                v = n['r'].get(a)
                for st in satirlar:
                    for dl in dilimler: s[(a, st, dl)].ekle(v)
    return s, adaylar


def tablo(d, kume, adaylar=None):
    s, hepsi = topla(d, kume)
    adaylar = adaylar or hepsi
    out = []
    dil = [x for x in ['Soprano', 'Alto', 'Tenor', 'Bas', 'S/T*', 'Toplam'] if any(s[(adaylar[0], 'dogru', x)].n for _ in [0])]
    def blok(baslik, satir, dilimler):
        if not any(s[(adaylar[0], satir, x)].n for x in dilimler): return
        out.append('\n**%s** (hücre: oran (kırmızı/değerlendirilen) / gri)\n' % baslik)
        out.append('| Aday | ' + ' | '.join(dilimler) + ' |\n|---|' + '---|' * len(dilimler))
        for a in adaylar:
            out.append('| %s | ' % a + ' | '.join(s[(a, satir, x)].hucre() for x in dilimler) + ' |')
    blok('Haksız kırmızı (doğru nota)', 'dogru', dil)
    if kume != 'gercek':
        for kos in ('eşlikli', 'eşliksiz'):
            blok('Haksız kırmızı, %s' % kos, 'dogru', [kos + '|' + x for x in dil if x != 'Toplam'] + [kos])
        blok('Hızlı nota (< 150 ms) haksız', 'dogru_hizli', dil)
        blok('Yakalama (yarım, tam, oktav, yanlış nota, pes/tiz 100/200)', 'yakalama', dil)
        for kos in ('eşlikli', 'eşliksiz'):
            blok('Yakalama, %s' % kos, 'yakalama', [kos + '|' + x for x in dil if x != 'Toplam'] + [kos])
        for t in ('yarim', 'oktav', 'tam', 'yanlis_nota', 'pes_tiz100', 'pes_tiz200'):
            blok('Yakalama: %s' % t, t, dil)
        blok('Hata eşinde doğru söylenen notada kırmızı', 'hatali_es_dogru', dil)
    else:
        kayitlar = sorted({dl for (a, st, dl) in s if dl.startswith('kayit|')})
        blok('Haksız kırmızı, kayıt başına', 'dogru', kayitlar)
        blok('Gerçek hata (hakem KAYIT_SAPMASI) kırmızı', 'gercek_hata', dil)
    print('\n'.join(out))
    return s


def gizlenen(d, kume):
    """Hata eşinde tabanda kırmızı olup adayda kırmızı olmayan hata notası (tür tür; 'gri' = adayda gri oldu) ve tersi."""
    g = defaultdict(Counter)
    for k in yukle(d, 'insan-%s-' % kume):
        if k['es'] != 'hatali': continue
        for n in k['notalar']:
            t = hata_turu(n['etiket'][1])
            if t not in YAKALAMA: continue
            r0 = n['r']['taban']
            for a, r in n['r'].items():
                if a == 'taban': continue
                if kirmizi(r0) and not kirmizi(r): g[a][t + (' (gri)' if gri(r) else ' (yeşil/sarı)')] += 1
                if not kirmizi(r0) and kirmizi(r): g[a]['yeni yakalanan ' + t] += 1
    for a, c in g.items(): print('- %s: %s' % (a, dict(c) or 'yok'))
    if not g: print('- hiçbir adayda değişen hata notası yok')


def main():
    kip, d = sys.argv[1], sys.argv[2]
    if kip == 'teshis': teshis(d)
    elif kip == 'tablo':
        kume = sys.argv[sys.argv.index('--kume') + 1] if '--kume' in sys.argv else 'egitim'
        kume = {'e': 'egitim', 'd': 'disarida', 'g': 'gercek'}.get(kume, kume)
        ad = sys.argv[sys.argv.index('--adaylar') + 1].split(',') if '--adaylar' in sys.argv else None
        print('### %s\n' % kume)
        tablo(d, kume, ad)
        if kume != 'gercek':
            print('\n**Gizlenen hata** (tabanda kırmızı, adayda değil) / yeni yakalanan:\n')
            gizlenen(d, kume)
    else: sys.exit('kip: ' + kip)


if __name__ == '__main__':
    main()
