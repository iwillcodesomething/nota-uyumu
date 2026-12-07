#!/usr/bin/env python3
"""K-082 yöntem P (perde kestirim hatası) ölçüm tabloları. Girdi: K082PerdeGuveniTest çıktısı (K082P_CIKTI).

Kullanım: python3 -I scripts/k082_perde_guveni.py <dizin> [--kume egitim|disarida|gercek] [--json cikti.json]

Tanımlar (ön-kayıt docs/olcumler/k082-P-onkayit.md §4):
  - kırmızı: değerlendirilen ve doğruluk < 0,5; gri: değerlendirilemedi.
  - insan külliyatı: haksız kırmızı ve gri = temiz eşin bütün notaları; yakalama = hatalı eşte |hata| ≥ 80 c perde hatası
    (yarım, tam, yanlış nota, oktav, pes/tiz ≥ 80 c) kırmızı; yarım ses ve oktav ayrı satır; eksik nota ayrı.
  - gerçek kayıt: doğru = hakem UYUYOR ya da etiketsiz; gerçek hata = KAYIT_SAPMASI; öbür hakem sınıfları dışarıda.
"""
import json, os, sys
from collections import defaultdict

PARTILER = ['Soprano', 'Alto', 'Tenor', 'Bas', 'S/T*']


def parti_ad(p):
    p = (p or '').split(' ')[0].rstrip(',')
    if p in ('Bass', 'Bas'): return 'Bas'
    return p if p in PARTILER else 'S/T*'


def yukle(d, kume):
    out = []
    for f in sorted(os.listdir(d)):
        if not f.endswith('.json'): continue
        if kume == 'gercek' and not f.startswith('gercek-'): continue
        if kume in ('egitim', 'disarida') and not f.startswith('insan-%s-' % kume): continue
        out.append(json.load(open(os.path.join(d, f))))
    return out


def kirmizi(r): return r is not None and r[0] and r[1] is not None and r[1] < 0.5
def gri(r): return r is None or not r[0]


def say(kayitlar, kume):
    """S[aday][satır][parti] = [pay, payda]."""
    S = defaultdict(lambda: defaultdict(lambda: defaultdict(lambda: [0, 0])))
    for k in kayitlar:
        p = parti_ad(k['parti'])
        for n in k['notalar']:
            et = n['etiket']
            for a, r in n['r'].items():
                def ekle(satir, kosul):
                    for q in (p, 'Toplam'):
                        S[a][satir][q][1] += 1
                        if kosul: S[a][satir][q][0] += 1
                if kume == 'gercek':
                    h = et[0]
                    if h in (None, 'UYUYOR'):
                        ekle('gri', gri(r))
                        if not gri(r): ekle('haksiz', kirmizi(r))
                    elif h == 'KAYIT_SAPMASI':
                        ekle('yakalama', kirmizi(r)); ekle('hata_gri', gri(r))
                    continue
                midi, hata, hc, merkez, hizli, kisa = et
                if midi is None: continue  # kayıt 40 sn'de kesildi: etiketsiz nota söylenmedi
                if k['es'] == 'temiz':
                    ekle('gri', gri(r))
                    if not gri(r): ekle('haksiz', kirmizi(r))
                    if hizli:
                        ekle('hizli_gri', gri(r))
                        if not gri(r): ekle('hizli_haksiz', kirmizi(r))
                elif hata is not None:
                    hata = hata.split(':')[0]  # etikette 'yarim:-100' biçimi
                    if hata == 'eksik':
                        ekle('eksik_kirmizi', kirmizi(r)); continue
                    if hata == 'fazla': continue
                    if abs(hc or 0) >= 80:
                        ekle('yakalama', kirmizi(r)); ekle('hata_gri', gri(r))
                        if hata == 'yarim': ekle('yakalama_yarim', kirmizi(r))
                        elif hata == 'oktav': ekle('yakalama_oktav', kirmizi(r))
                        else: ekle('yakalama_diger', kirmizi(r))
    return S


SATIRLAR = [('haksiz', 'Haksız kırmızı'), ('gri', 'Değerlendirilemedi'), ('yakalama', 'Yakalama (≥ 80 c)'),
            ('yakalama_yarim', '  yarım ses'), ('yakalama_oktav', '  oktav'), ('yakalama_diger', '  tam/yanlış/pes-tiz'),
            ('hata_gri', 'Hata notasında gri'), ('eksik_kirmizi', 'Eksik nota kırmızı'),
            ('hizli_haksiz', 'Hızlı (< 150 ms) haksız'), ('hizli_gri', 'Hızlı gri')]


def yuzde(x):
    return '—' if x[1] == 0 else '%%%.1f (%d/%d)' % (100 * x[0] / x[1], x[0], x[1])


def tablo(S, adaylar):
    partiler = [p for p in PARTILER + ['Toplam'] if any(S[adaylar[0]][s][p][1] for s, _ in SATIRLAR)]
    satirlar = []
    satirlar.append('| Satır | Aday | ' + ' | '.join(partiler) + ' |')
    satirlar.append('|---|---|' + '---|' * len(partiler))
    for s, ad in SATIRLAR:
        if not any(S[adaylar[0]][s][p][1] for p in partiler): continue
        for a in adaylar:
            satirlar.append('| %s | %s | ' % (ad, a) + ' | '.join(yuzde(S[a][s][p]) for p in partiler) + ' |')
    return '\n'.join(satirlar)


def main():
    d = sys.argv[1]
    kume = 'egitim'
    if '--kume' in sys.argv: kume = sys.argv[sys.argv.index('--kume') + 1]
    k = yukle(d, kume)
    if not k: sys.exit('kayıt yok')
    adaylar = k[0]['adaylar']
    if '--adaylar' in sys.argv: adaylar = sys.argv[sys.argv.index('--adaylar') + 1].split(',')
    S = say(k, kume)
    print('### %s (%d kayıt dosyası)\n' % (kume, len(k)))
    print(tablo(S, adaylar))
    if '--json' in sys.argv:
        j = {a: {s: {p: v for p, v in S[a][s].items()} for s in S[a]} for a in S}
        json.dump(j, open(sys.argv[sys.argv.index('--json') + 1], 'w'), ensure_ascii=False, indent=1)


if __name__ == '__main__':
    main()
