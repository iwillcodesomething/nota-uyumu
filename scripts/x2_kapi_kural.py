"""EK3 X2 (K-045) kapı karar kuralı keşfi: mn04 lojistik pencere puanlarından kare kararına giden kural adayları.
Keşif, ölçüt değil; kural ve eşik YALNIZ eğitim yarısında seçilir (X2_YARI=cift ile eğitilen ağırlık + aynı çift yarı),
ölçüt sayıları dışarıda tutulan tek yarıda KulliyatX2Test / KulliyatPuanTest ile (kuyruk) alınır.

Kare: SwiftF0 karesi (16 kHz, adım 256 = 16 ms; güven ≥ 0,5 sesli). Hedef notaya bakılmaz (Y-1): kurallar yalnız pencere
puanını, SwiftF0 güvenini ve perdenin sürekliliğini kullanır; notalar yalnız etiket (hangi kare korist) için okunur.
Kurallar (puan < eşik → kare yabancı, "değerlendirilemedi"):
  A  en yakın pencere (1 sn pencere, 0,25 sn adım; prototip)
  B  yarım saniye: merkezi kareye ±0,25 sn uzaklıktaki pencerelerin ortalaması
  C  ses dizisi: SwiftF0'ın kesintisiz sesli dizisi (komşu |Δ| < 80 c) tek karar alır; dizinin [baş − 0,25, son + 0,25]
     aralığına merkezi düşen pencerelerin ortalaması (nota düzeyinin notaya bakmayan karşılığı)
  D  C + SwiftF0 güveni: dizinin ortalama güveni ≥ 0,9 ise eşik [--guven-pay] kadar gevşek (temiz, yakın ses)
Satırlar: her kural için eşik, korist kalan (temiz ve korist + yabancı), yabancı geçen (korist susarken), bağırma anında
korist karelerinden geçen (bağırma üstünde ölçülen kare: kırmızı riski).
Kullanım: python3 -I scripts/x2_kapi_kural.py <külliyat/dev> <mn04.onnx> <önbellek> <ağırlık.json> <swift_f0 paket> [cift|tek]"""
import glob, json, os, sys
import numpy as np
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x2_kapi_egit as eg
from x2_kapi_kesif import diziler

KORIST = ['temiz', 'konusma_5', 'tv_5', 'bagirma']
YABANCI = eg.YABANCI


def swift(sw, yol, ob, anahtar):
    f = os.path.join(ob, anahtar + '__sf0.npz')
    if os.path.exists(f):
        z = np.load(f); return z['p'], z['c']
    x, sr = eg.wav_oku(yol)
    n16 = int(len(x) * 16000 / sr)
    a = np.interp(np.arange(n16) * sr / 16000, np.arange(len(x)), x).astype(np.float32)
    p, c = sw.s.run(['pitch', 'confidence'], {'audio': a[None], 'fmin': np.asarray(46.875, dtype=np.float32), 'fmax': np.asarray(2093.75, dtype=np.float32)})
    np.savez(f, p=p[0], c=c[0]); return p[0], c[0]


def aralikta(t, ar):
    m = np.zeros(len(t), bool)
    for a, b in ar: m |= (t >= a) & (t < b)
    return m


def kare_puanlari(s_w, bas, t, m, c, guven_pay):
    """→ {kural: kare puanı} (eşikle karşılaştırılacak; D'de gevşetme puana eklenir)."""
    mer = bas + 0.5
    j = np.clip(np.round((t - 0.5) / 0.25).astype(int), 0, len(s_w) - 1)
    A = s_w[j]
    B = np.array([s_w[(mer >= tt - 0.25) & (mer <= tt + 0.25)].mean() if np.any((mer >= tt - 0.25) & (mer <= tt + 0.25)) else s_w[jj] for tt, jj in zip(t, j)])
    C = A.copy(); D = A.copy()
    uz = diziler(m); i = 0; n = len(t)
    while i < n:
        if np.isnan(m[i]): i += 1; continue
        k = i + max(1, uz[i])
        sec = (mer >= t[i] - 0.25) & (mer <= t[k - 1] + 0.25)
        v = s_w[sec].mean() if np.any(sec) else s_w[j[i]]
        C[i:k] = v; D[i:k] = v + (guven_pay if c[i:k].mean() >= 0.9 else 0.0)
        i = k
    return {'A': A, 'B': B, 'C': C, 'D': D}


def main():
    a = sys.argv[1:]
    kok, model, ob, agirlik, paket = a[:5]
    yari = a[5] if len(a) > 5 else 'cift'
    guven_pay = float(os.environ.get('GUVEN_PAY', '1.0'))
    from x2_perde_karsilastir import Swift
    sw = Swift(paket)
    j = json.load(open(agirlik)); w = np.array(j['agirlik']); b = j['sabit']
    os.environ['X2_YARI'] = yari
    veri = eg.veri_oku(kok, model, ob, int(os.environ.get('X2_IS', '1')))  # önbelleği doldurur
    parcalar = sorted(glob.glob(kok + '/*/ses/x2/x2.json'))[(0 if yari == 'cift' else 1)::2]
    parcalar = parcalar[:int(os.environ.get('KESIF_EN_COK', '0')) or None]
    top = {}  # (kural, grup) → liste puan
    for xp in parcalar:
        d = os.path.dirname(os.path.dirname(xp)); ad = os.path.basename(os.path.dirname(d))
        et = json.load(open(d + '/etiket.json')); xj = json.load(open(xp))['senaryolar']
        notalar = [(n['bas'], n['son']) for n in et['notalar']]
        for sen in KORIST + YABANCI:
            yol = f'{d}/{sen}.wav' if sen == 'temiz' else f'{d}/x2/{sen}.wav'
            if not os.path.exists(yol): continue
            z = np.load(os.path.join(ob, ad + '__' + sen + '.npz')); L, bas = z['L'], z['bas']
            s_w = L.astype(np.float64) @ w + b
            p, c = swift(sw, yol, ob, ad + '__' + sen)
            t = np.arange(len(c)) * 256 / 16000
            m = np.where(c >= float(os.environ.get('SESLI', '0.5')), 69 + 12 * np.log2(np.maximum(p, 1e-6) / 440), np.nan)
            ses = ~np.isnan(m)
            kp = kare_puanlari(s_w, bas, t, m, c, guven_pay)
            if sen in KORIST:
                sec = ses & aralikta(t, notalar)
                gruplar = {sen: sec}
                if sen == 'bagirma':
                    bag = aralikta(t, xj[sen]['araliklar'])
                    gruplar = {'bagirma': sec & ~bag, 'bagirma_ani': sec & bag}
            else:
                gruplar = {sen: ses & aralikta(t, xj[sen]['araliklar'])}
            for g, s in gruplar.items():
                for r, v in kp.items():
                    top.setdefault((r, g), []).append(v[s])
    top = {k: np.concatenate(v) for k, v in top.items()}
    gruplar = ['temiz', 'konusma_5', 'tv_5', 'bagirma', 'sus_konusma', 'sus_tv', 'sus_bagirma', 'bagirma_ani']
    print(f'{len(parcalar)} parça ({yari} yarı); n kare: ' + ', '.join(f'{g} {len(top.get(("A", g), []))}' for g in gruplar))
    print('| Kural | Eşik ölçütü | Eşik | Korist kalan temiz | konusma_5 | tv_5 | bagirma (bağırma dışı) | Konuşma geçen | TV geçen | Bağırma geçen | Bağırma anında korist geçen |')
    print('|---|---|---|---|---|---|---|---|---|---|---|')
    for r in 'ABCD':
        kor = np.concatenate([top[(r, g)] for g in ('temiz', 'konusma_5', 'tv_5', 'bagirma') if (r, g) in top])
        for olcut, e in (('temiz %95 kalır', np.percentile(top[(r, 'temiz')], 5)),
                         ('korist (hepsi) %95 kalır', np.percentile(kor, 5)),
                         ('korist (hepsi) %97 kalır', np.percentile(kor, 3)),
                         ('korist (hepsi) %99 kalır', np.percentile(kor, 1)),
                         # M-X2.1 payı: her yabancı türün en çok %0,5 / %0,2 geçtiği en düşük eşik
                         ('her yabancı ≤ %0,5 geçer', max(np.percentile(top[(r, g)], 99.5) for g in ('sus_konusma', 'sus_tv', 'sus_bagirma') if (r, g) in top and len(top[(r, g)]))),
                         ('her yabancı ≤ %0,2 geçer', max(np.percentile(top[(r, g)], 99.8) for g in ('sus_konusma', 'sus_tv', 'sus_bagirma') if (r, g) in top and len(top[(r, g)]))),
                         # M-X2.1 = %0: hiçbir yabancı kare geçmeyen en düşük eşik (en büyük yabancı puanının hemen üstü)
                         ('her yabancı %0 geçer', np.nextafter(max(np.max(top[(r, g)]) for g in ('sus_konusma', 'sus_tv', 'sus_bagirma') if (r, g) in top and len(top[(r, g)])), np.inf))):
            hucre = [f'%{100 * np.mean(top[(r, g)] >= e):.1f}' if (r, g) in top else '—' for g in gruplar]
            print(f'| {r} | {olcut} | {e:.3f} | ' + ' | '.join(hucre) + ' |')


if __name__ == '__main__':
    main()
