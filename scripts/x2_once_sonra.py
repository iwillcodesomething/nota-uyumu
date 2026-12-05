"""EK3 X2 (K-045) önce/sonra tablosu: iki KulliyatX2Test + iki KulliyatPuanTest sonuç dosyasından Markdown tablo.
Her satırda değerlendirilemeyen oranı yanında (KURALLAR). Kapsam: konuşma, TV, bağırma (K-045); başka şarkıcı satırı yok.
Kullanım: python3 scripts/x2_once_sonra.py <x2 önce.json> <x2 sonra.json> <puan önce.json> <puan sonra.json> [--baslik A B]"""
import json, sys


def oku(p):
    return json.load(open(p))['olcutler']


def h(o, k):
    v = o.get(k)
    if not v or v.get('n', 0) == 0 or v.get('deger') is None or v['deger'] != v['deger']:
        return '—'
    return f"%{v['deger']:.2f} (n={v['n']})".replace('.', ',')


SATIRLAR = [
    # (ölçüt, hedef, değer anahtarı, değerlendirilemeyen anahtarı, kaynak)
    ('M-X2.1 konuşma: korist susarken puanlanan yabancı kare', '≤ %1', 'x2.1_puanlanan_kare:konusma', 'x2.1_degerlendirilemeyen_kare', 'x2'),
    ('M-X2.1 TV yanında', '≤ %1', 'x2.1_puanlanan_kare:tv', 'x2.1_degerlendirilemeyen_kare', 'x2'),
    ('M-X2.1 bağırma (bağırma anları)', '≤ %1', 'x2.1_puanlanan_kare:bagirma', 'x2.1_degerlendirilemeyen_kare', 'x2'),
    ('M-X2.3 bağırmadan kırmızı nota', '≤ %1', 'x2.3_bagirmadan_kirmizi', 'x2.3_bagirmada_degerlendirilemeyen', 'x2'),
    ('M-X2.4 hata yakalama, konuşma 5 dB', '≥ %98', 'x2.4_yakalama:konusma_hatali_5', 'x2.4_degerlendirilemeyen_hatali:konusma_hatali_5', 'x2'),
    ('M-X2.4 hata yakalama, TV 5 dB', '≥ %98', 'x2.4_yakalama:tv_hatali_5', 'x2.4_degerlendirilemeyen_hatali:tv_hatali_5', 'x2'),
    ('M-X2.4 hata yakalama, bağırma', '≥ %98', 'x2.4_yakalama:bagirma_hatali', 'x2.4_degerlendirilemeyen_hatali:bagirma_hatali', 'x2'),
    ('M-X2.9 korist kalan, konuşma 5 dB', '≥ %90', 'x2.9_korist_kalan:konusma', 'x2.9_degerlendirilemeyen_nota:konusma', 'x2'),
    ('M-X2.9 korist kalan, TV 5 dB', '≥ %90', 'x2.9_korist_kalan:tv', 'x2.9_degerlendirilemeyen_nota:tv', 'x2'),
    ('M-X2.9 korist kalan, bağırma', '≥ %90', 'x2.9_korist_kalan:bagirma', 'x2.9_degerlendirilemeyen_nota:bagirma', 'x2'),
    ('M-X2.2 konuşma 5 dB yanında haksız ceza (bilgi)', 'temizden kötü değil', 'x2.2_haksiz:konusma_5', 'x2.2_degerlendirilemeyen:konusma_5', 'x2'),
    ('M-X2.2 TV 5 dB yanında haksız ceza (bilgi)', 'temizden kötü değil', 'x2.2_haksiz:tv_5', 'x2.2_degerlendirilemeyen:tv_5', 'x2'),
    ('A2 hata yakalama (puan, temiz)', '≥ %99, gerilemez', 'hata_yakalama', 'degerlendirilemeyen_hatali', 'puan'),
    ('Temiz kümede haksız ceza (puan)', 'gerilemez', 'haksiz_ceza', 'degerlendirilemeyen', 'puan'),
    ('Arka planlı kümede haksız ceza (puan, bilgi)', 'gerilemez', 'arkaplan_haksiz_ceza', 'arkaplan_degerlendirilemeyen', 'puan'),
]


def main():
    a = sys.argv[1:]
    bas = ['önce', 'sonra']
    if '--baslik' in a:
        i = a.index('--baslik'); bas = a[i + 1:i + 3]; a = a[:i] + a[i + 3:]
    x0, x1, p0, p1 = (oku(p) for p in a[:4])
    k = {'x2': (x0, x1), 'puan': (p0, p1)}
    print(f'| X2 ölçütü | Hedef | {bas[0]} | {bas[1]} | Değerlendirilemeyen {bas[0]} / {bas[1]} |')
    print('|---|---|---|---|---|')
    for ad, hedef, d, dy, kay in SATIRLAR:
        o0, o1 = k[kay]
        print(f'| {ad} | {hedef} | {h(o0, d)} | {h(o1, d)} | {h(o0, dy)} / {h(o1, dy)} |')


if __name__ == '__main__':
    main()
