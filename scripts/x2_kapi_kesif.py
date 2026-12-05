"""EK3 X2 (K-040 madde 2) kare kapısı keşfi: hedef notaya bakmayan öznitelikler (SwiftF0 güveni, kesintisiz perde
dizisinin uzunluğu, düzey). Korist (temiz) karelerinden ne kadarının kaldığı ve korist susarken (sus_*) yabancı sesli
karelerden ne kadarının kapıdan geçtiği. Ölçüt değil; eşik seçimi için. Kullanım:
  python3 -I scripts/x2_kapi_kesif.py <külliyat/dev> <swift_f0 paket dizini> [parça sayısı]"""
import sys, glob, os, json
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kulliyat as x2
from x2_perde_karsilastir import Swift

def diziler(m, sicrama_c=80.0):
    """Kesintisiz perde dizilerinin uzunluğu (kare): komşu kare sesli ve |Δ| < sicrama_c."""
    n = len(m); uz = np.zeros(n, int); i = 0
    while i < n:
        if np.isnan(m[i]): i += 1; continue
        j = i + 1
        while j < n and not np.isnan(m[j]) and abs(m[j] - m[j - 1]) * 100 < sicrama_c: j += 1
        uz[i:j] = j - i; i = j
    return uz

def main():
    kok, paket = sys.argv[1], sys.argv[2]; say = int(sys.argv[3]) if len(sys.argv) > 3 else 20
    sw = Swift(paket)
    veri = {}
    for d in sorted(glob.glob(kok + '/*/ses'))[:say]:
        et = json.load(open(d + '/etiket.json'))
        for ad in ['temiz', 'x2/sus_konusma', 'x2/sus_tv', 'x2/sus_sarkici']:
            x, sr = x2.wav_oku(f'{d}/{ad}.wav')
            t, m = sw(x, sr, esik=0.0)
            _, mm = sw(x, sr, esik=0.5)
            # güven: esik=0 ile perde hep var; güveni ayrıca almak için ikinci çağrıdaki NaN'lardan çıkarılır
            uz = diziler(mm)
            # yalnız nota anları (korist söylemesi gereken an): etiketteki notaların içi
            ic = np.zeros(len(t), bool)
            for n in et['notalar']:
                ic |= (t >= n['bas']) & (t < n['son'])
            sesli = ~np.isnan(mm) & ic
            veri.setdefault(ad, []).append(uz[sesli])
    for ad in veri: veri[ad] = np.concatenate(veri[ad])
    k = veri['temiz']
    print('| Kesintisiz dizi ≥ | Korist kalan | Konuşma geçen | TV geçen | Farklı melodi geçen |')
    print('|---|---|---|---|---|')
    for ms in (0, 100, 150, 200, 300, 400, 600):
        e = int(np.ceil(ms / 16.0))
        print(f'| {ms} ms | %{100*np.mean(k >= e):.1f} | ' + ' | '.join(f'%{100*np.mean(veri[a] >= e):.1f}' for a in ['x2/sus_konusma', 'x2/sus_tv', 'x2/sus_sarkici']) + ' |')
    print('n (sesli kare):', {a: len(v) for a, v in veri.items()})

if __name__ == '__main__':
    main()
