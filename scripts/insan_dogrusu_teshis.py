"""K-082 §5 teşhisi: InsanDogrusuTeshisTest dökümlerinden (git dışı, kayıttan türetilmiş sayısal JSON) doğru söylenmiş
notalardaki kırmızıları nedene atar ve tabloları Markdown olarak yazar. Ölçüt değildir; seçim yapmaz.

Kullanım: python3 -I scripts/insan_dogrusu_teshis.py <döküm dizini> [--json özet.json]
Döküm dizini: gercek-*.json (INSAN_TESHIS=gercek) ve sentetik-*.json (INSAN_TESHIS=sentetik).

Nüfus: gerçekte hakem sınıfı UYUYOR ya da etiketsiz (hakem dosyasında yok) notalar "doğru"; KAYIT_SAPMASI (gerçek hata),
HIZALAMA_HATASI, OMR_HATASI, BELIRSIZ ayrı satır. Sentetikte doğru eşin (temiz.wav) hata eklenmeyen notaları.
Kırmızı: Söyle sonucu değerlendirilmiş ve doğruluk < 0,5 (ürünün kırmızısı); Kontrol HATALI; canlı gösterge MISS.
Neden kuralları (öncelik sırası) aşağıda NEDENLER ve `neden_soyle` içinde; belge: docs/olcumler/insan-dogrusu-teshis.md.
"""
import glob, json, math, os, statistics as st, sys
from collections import Counter, defaultdict

HATA_C = 25.0 * 80.0 / 35.0   # ürünün kırmızı eşiği (hataCent)
TOL = 25.0
NEDENLER = ['ünsüz/sessiz kare', 'oktav kararı', 'zamanlama/hizalama', 'kayarak giriş/çıkış', 'vibrato tepesi',
            'akort kayması', 'bas aralığı', 'perde kestirim hatası', 'kısa nota', 'tutarlı sapma (gerçek pes/tiz adayı)', 'diğer']
DOGRU_HAKEM = (None, 'UYUYOR', 'HATA_ESI')  # HATA_ESI: sentetik doğru eşte doğru söylenmiş (hata yalnız hatalı eşte)


def med(v):
    return st.median(v) if v else None


def pct(v, q):
    if not v: return None
    v = sorted(v); k = (len(v) - 1) * q; a = int(math.floor(k)); b = min(a + 1, len(v) - 1)
    return v[a] + (v[b] - v[a]) * (k - a)


def kat(c):
    return c - 1200 * round(c / 1200)


def sure_dilimi(s):
    ms = s * 1000
    return '< 150' if ms < 150 else '150–250' if ms < 250 else '250–500' if ms < 500 else '> 500'


def tempo_dilimi(b):
    # gerçekte kaydın dörtlük temposu (ses-analiz.json), sentetikte notanın ölçüsünden (koraller 4/4)
    if b is None: return '?'
    return '< 90' if b < 90 else '90–120' if b < 120 else '120–150' if b < 150 else '≥ 150'


def parti_ad(p):
    p = (p or '').split(' ')[0].rstrip(',')
    p = {'Bas': 'Bas', 'Bass': 'Bas'}.get(p, p)
    # J'entends soprano-tenor kaydının partisi OMR'de yalnız "2. porte" (Do#4–La4; tek ses, hakemsiz)
    return p if p in ('Soprano', 'Alto', 'Tenor', 'Bas') else 'S/T*'


# ---------------------------------------------------------------- yardımcılar: kare dizileri
def sw_kareler(n, a=None, b=None, guv=0.2):
    """Kör SwiftF0 (hedefe bakmadan): (t, cent yazılı notaya göre) güven ≥ guv."""
    a = n['t'] if a is None else a; b = n['t'] + n['sure'] if b is None else b
    return [(t, m - 100 * n['midi']) for t, m, g in n['sw'] if m is not None and g is not None and g >= guv and a <= t < b]


def birim_kareleri(n):
    """Ürünün karar kareleri (tani): (t, ham cent seçilen üyeye göre değil, notaya göre; akort düşülmüş sapma)."""
    out = []
    for t, m, guv, kap, sap, rub in (n.get('kare') or []):
        if m is None or not guv or rub or sap is None: continue
        out.append((t, m - 100 * n['midi'], sap))
    return out


def salinim(seri):
    """Doğrusal eğilimi düşülmüş dizide 4–8 Hz salınım: (hız Hz, genlik ±c, tam döngü ortalaması) ya da None."""
    if len(seri) < 8: return None
    m0 = med([x[1] for x in seri])
    seri = [x for x in seri if abs(x[1] - m0) <= 250]   # ölçerin oktav/harmonik sıçramaları salınım değildir
    if len(seri) < 8: return None
    t = [x[0] for x in seri]; c = [x[1] for x in seri]
    n = len(t); mt = sum(t) / n; mc = sum(c) / n
    vt = sum((x - mt) ** 2 for x in t)
    eg = sum((t[i] - mt) * (c[i] - mc) for i in range(n)) / vt if vt > 0 else 0.0
    r = [c[i] - (mc + eg * (t[i] - mt)) for i in range(n)]
    # sıfır geçişleri (yukarı)
    up = [i for i in range(1, n) if r[i - 1] < 0 <= r[i]]
    if len(up) < 2: return None
    per = (t[up[-1]] - t[up[0]]) / (len(up) - 1)
    if per <= 0: return None
    hz = 1 / per
    if not (3.5 <= hz <= 9.0): return None
    gen = 0.5 * (pct(r, .95) - pct(r, .05))   # ± genlik (saf sinüste ≈ A)
    dongu = c[up[0]:up[-1]]
    return hz, gen, (sum(dongu) / len(dongu) if dongu else None)


def oturma(seri, son_med, esik=35.0, en_cok_pay=0.4, en_cok_sn=0.25):
    """Uyarlamalı sabitlenme: sonrası hep |c − son_med| ≤ esik olan ilk kare (notanın ≤ %40'ı ve ≤ 250 ms içinde)."""
    if not seri: return None
    t0 = seri[0][0]; t1 = seri[-1][0]
    sinir = min(t0 + en_cok_pay * max(t1 - t0, 1e-6), t0 + en_cok_sn)
    for i, (t, c) in enumerate(seri):
        if t > sinir: return None
        if all(abs(x - son_med) <= esik for _, x in seri[i:]): return i
    return None


# ---------------------------------------------------------------- akort: kaydın yerel genel sapması
def yerel_akort(notalar, pencere=10.0):
    """Her nota için ±pencere sn içindeki ÖBÜR notaların kör SwiftF0 çekirdek ortancasının (katlanmış, |c| < 100) ortancası."""
    cek = []
    for n in notalar:
        v = [kat(c) for t, c in sw_kareler(n, n['t'] + min(0.15, 0.3 * n['sure']), n['t'] + n['sure'] - 0.03)]
        m = med(v)
        cek.append(m if m is not None and abs(m) < 100 else None)
    out = []
    for i, n in enumerate(notalar):
        v = [cek[j] for j, x in enumerate(notalar) if j != i and cek[j] is not None and abs(x['t'] - n['t']) <= pencere]
        out.append(med(v) if len(v) >= 4 else None)
    return out, cek


# ---------------------------------------------------------------- Söyle sonucu: kırmızı notanın nedeni
def neden_soyle(n, parti, akort, cek):
    """Öncelik sırasıyla ilk tutan kural (kanıt kare düzeyinde). Dönüş: (neden, ayrıntı)."""
    M = n['merkez']
    kar = birim_kareleri(n)
    # 1) ünsüz/sessiz: karar karesi az ya da merkez eşik altında olduğu hâlde sesli pay düşük (doğruluk = perde × sesli pay)
    if len(kar) < 3: return 'ünsüz/sessiz kare', 'karar karesi < 3'
    if M is not None and abs(M) < HATA_C: return 'ünsüz/sessiz kare', 'merkez eşik altı, sesli pay düşük'
    ham = [c for _, c, _ in kar]
    # 2) oktav: merkez ≥ 600 c; kör SwiftF0 hedef oktavında mı?
    if abs(M) >= 600:
        sw = med([c for _, c in sw_kareler(n)])
        return 'oktav kararı', ('kör SwiftF0 hedef oktavında' if sw is not None and abs(sw) < 300 else 'iki kestirici de oktav dışı')
    # 3) zamanlama/hizalama: karelerin ≥ %30'u komşu notanın perdesinde (±50 c) ve bunlar çıkarılınca merkez eşik altı
    kom = []
    for k in ('onceki', 'sonraki'):
        if n.get(k) and n[k][0] != n['midi']: kom.append(100 * (n[k][0] - n['midi']))
    if kom:
        komsuda = [abs(c - a) <= 50 for (_, c, _) in kar for a in [min(kom, key=lambda a: abs(c - a))]]
        if sum(komsuda) >= 0.3 * len(kar):
            kalan = [s for (x, k) in zip(kar, komsuda) if not k for s in [x[2]]]
            if not kalan or abs(med(kalan)) < HATA_C:
                return 'zamanlama/hizalama', 'komşu notanın perdesi %d/%d kare' % (sum(komsuda), len(kar))
    # 4) geçiş: baştaki/sondaki eşik üstü kare koşuları atılınca çekirdek (≥ 3 kare) eşik altı. Uç kareler komşu notanın
    #    yönünde ve aralığın en az yarısı kadar uzaksa zamanlama (erken geçiş / geç bırakma), değilse kayarak giriş/çıkış.
    seri = [(t, c, s) for t, c, s in kar]
    a = 0
    while a < len(seri) and abs(seri[a][2]) >= HATA_C: a += 1
    b = len(seri)
    while b > a and abs(seri[b - 1][2]) >= HATA_C: b -= 1
    cekirdek = [s for _, _, s in seri[a:b]]
    if (a > 0 or b < len(seri)) and len(cekirdek) >= 3 and abs(med(cekirdek)) < HATA_C:
        def yonunde(parca, kom):
            if not parca or not kom or kom[0] == n['midi']: return False
            iv = 100 * (kom[0] - n['midi'])
            return sum(1 for _, c, _ in parca if c * iv > 0 and abs(c) >= 0.5 * abs(iv)) * 2 > len(parca)
        bas_p, son_p = seri[:a], seri[b:]
        if yonunde(bas_p, n.get('onceki')) or yonunde(son_p, n.get('sonraki')):
            return 'zamanlama/hizalama', 'komşu notaya geçiş: baş %d, son %d kare' % (len(bas_p), len(son_p))
        return 'kayarak giriş/çıkış', ('giriş %d ms' % round(1000 * (seri[a][0] - seri[0][0])) if bas_p else '') + (' çıkış %d kare' % len(son_p) if son_p else '')
    seri = [(t, s) for t, _, s in kar]
    # 5) vibrato tepesi: 4–8 Hz salınım, genlik ≥ 30 c, tam döngü ortalaması eşik altı
    sl = salinim(seri)
    if sl and sl[1] >= 30 and sl[2] is not None and abs(sl[2]) < HATA_C:
        return 'vibrato tepesi', '%.1f Hz ±%.0f c, döngü ort. %+.0f' % sl
    # 6) akort kayması: ham merkez, kaydın yerel genel sapmasına (öbür notalar, ±10 sn) 35 c yakın, ürünün ofseti yetmemiş
    ham_m = med(ham)
    if akort is not None and abs(akort) >= 20 and abs(kat(ham_m) - akort) < 35:
        return 'akort kayması', 'yerel genel sapma %+.0f c, nota %+.0f c' % (akort, kat(ham_m))
    sw = [c for _, c in sw_kareler(n, n['t'] + min(0.12, 0.2 * n['sure']), n['t'] + n['sure'] - 0.03)]
    swm = med(sw)
    ofset = med([c - s for _, c, s in kar]) or 0.0
    yayilim = (pct(ham, .9) - pct(ham, .1)) if len(ham) >= 5 else 0
    # 7) bas aralığı: Bas partisinde Sol3 altı ve kestiriciler ayrışıyor ya da kareler kararsız
    if parti == 'Bas' and n['midi'] < 55 and (swm is None or abs(kat(swm) - kat(ham_m)) > 50 or yayilim > 120):
        return 'bas aralığı', 'kör SwiftF0 %s, ürün %+.0f, yayılım %.0f' % ('yok' if swm is None else '%+.0f' % swm, ham_m, yayilim)
    # 8) perde kestirim: kör SwiftF0 (aynı ofsetle) eşik altında ya da ürün kareleri kararsız
    if swm is not None and abs(swm - ofset) < HATA_C and abs(swm - ham_m) > 30:
        return 'perde kestirim hatası', 'kör SwiftF0 %+.0f, ürün %+.0f' % (swm - ofset, M)
    if yayilim > 150:
        return 'perde kestirim hatası', 'kare yayılımı %.0f c' % yayilim
    # 9) kısa nota
    if n['sure'] < 0.15 or n.get('kisa'):
        return 'kısa nota', '%d ms' % round(1000 * n['sure'])
    # 10) tutarlı sapma: kararlı ve iki kestirici aynı yönde ≥ eşik → kayıtta gerçekten pes/tiz olabilir (hakem perde sınıfına bakar)
    if swm is not None and abs(swm - ofset) >= HATA_C and (swm - ofset) * M > 0:
        return 'tutarlı sapma (gerçek pes/tiz adayı)', 'ürün %+.0f, kör SwiftF0 %+.0f' % (M, swm - ofset)
    return 'diğer', 'merkez %+.0f' % M


# ---------------------------------------------------------------- Kontrol eşlemesi
def kontrol_esle(notalar, kontrol):
    """Kontrol notası → döküm notası (aynı yazılı perde, en büyük zaman örtüşmesi; yoksa başlangıcı ±0,3 sn)."""
    if not kontrol or 'notalar' not in kontrol: return {}
    out = {}
    for kn in kontrol['notalar']:
        ix, midi, kb, ks, durum, sap, zms, gri = kn
        if kb is None: continue
        ks = ks if ks is not None else kb
        best = None; bo = 0.0
        for j, n in enumerate(notalar):
            if n['midi'] != midi: continue
            o = min(ks, n['t'] + n['sure']) - max(kb, n['t'])
            if o > bo: bo, best = o, j
        if best is None:
            c = [(abs(n['t'] - kb), j) for j, n in enumerate(notalar) if n['midi'] == midi and abs(n['t'] - kb) <= 0.3]
            if c: best = min(c)[1]
        if best is not None and best not in out: out[best] = kn
    return out


# ---------------------------------------------------------------- canlı gösterge
def canli_bolumler(kareler):
    """Ardışık MISS kareleri (arada > 60 ms boşluk ya da başka derece keser): [(t0, t1, [kare])]."""
    out = []; cur = []
    for k in kareler:
        if k[2] == 'M' and (not cur or k[0] - cur[-1][0] <= 0.06): cur.append(k)
        else:
            if cur: out.append(cur)
            cur = [k] if k[2] == 'M' else []
    if cur: out.append(cur)
    return [(c[0][0], c[-1][0] + 0.023, c) for c in out]


def neden_canli(b, n, parti, akort, notalar_kare):
    t0, t1, kk = b
    c = [x[1] - 100 * n['midi'] for x in kk if x[1] is not None]
    if not c: return 'ünsüz/sessiz kare'
    cm = med(c); off = med([x[3] for x in kk]) or 0.0
    if abs(cm) >= 600: return 'oktav kararı'
    bas = t0 - n['t']; son = n['t'] + n['sure'] - t1
    for k, yer in (('onceki', bas), ('sonraki', son)):
        if n.get(k) and n[k][0] != n['midi'] and yer < 0.15 and abs(cm - 100 * (n[k][0] - n['midi'])) <= 50:
            return 'zamanlama/hizalama'
    if bas < min(0.25, 0.4 * n['sure']) or son < 0.08:
        # notanın geri kalanı yeşil/sarı ise geçiş
        geri = [x for x in notalar_kare if (x[0] >= t1 if bas < 0.25 else x[0] < t0)]
        if geri and sum(1 for x in geri if x[2] in 'HN') >= 0.6 * len(geri):
            return 'kayarak giriş/çıkış'
    if n['sure'] < 0.15: return 'kısa nota'
    nc = [(x[0], x[1] - 100 * n['midi'] - x[3]) for x in notalar_kare if x[1] is not None and abs(x[1] - 100 * n['midi']) < 300]
    sl = salinim(nc)
    if sl and sl[1] >= 30 and (t1 - t0) <= 0.6 / sl[0] + 0.03 and sl[2] is not None and abs(sl[2]) < HATA_C:
        return 'vibrato tepesi'
    if akort is not None and abs(akort) >= 20 and abs(kat(cm) - akort) < 35: return 'akort kayması'
    sw = [cc for t, cc in sw_kareler(n, t0 - 0.02, t1 + 0.02)]
    swm = med(sw)
    if parti == 'Bas' and n['midi'] < 55 and (swm is None or abs(swm - cm) > 50): return 'bas aralığı'
    if swm is not None and abs(swm - off) < HATA_C: return 'perde kestirim hatası'
    if swm is not None and abs(swm - off) >= HATA_C and (swm - off) * (cm - off) > 0 and (t1 - t0) >= 0.2:
        return 'tutarlı sapma (gerçek pes/tiz adayı)'
    return 'diğer'


# ---------------------------------------------------------------- parametre ölçümü (kör SwiftF0)
def parametreler(notalar):
    vib, giris, sonu = [], [], []
    for i, n in enumerate(notalar):
        if n['sure'] >= 0.6:
            # vibrato çoğunlukla atak sonrası gecikmeyle açılır: notanın 350 ms sonrasından ölçülür
            seri = [(t, c) for t, c in sw_kareler(n, n['t'] + 0.35, n['t'] + n['sure'] - 0.05) if abs(c) < 300]
            sl = salinim(seri)
            if sl and sl[1] >= 8: vib.append(sl)
        onceki = n.get('onceki')
        if n['sure'] >= 0.25 and (onceki is None or onceki[0] != n['midi']):
            seri = [(t, c) for t, c in sw_kareler(n, n['t'], n['t'] + n['sure']) if abs(c) < 400]
            # önceki notanın perdesinde kalan baş kareleri zamanlamadır, kayma değil: atılır
            if onceki is not None:
                while seri and abs(seri[0][1] - 100 * (onceki[0] - n['midi'])) <= 50: seri.pop(0)
            if len(seri) >= 8:
                son_med = med([c for _, c in seri[len(seri) // 2:]])
                # sabitlenme: sonrası 50 ms boyunca |c − son| ≤ 25
                ot = None
                for j, (t, c) in enumerate(seri):
                    pen = [x for tt, x in seri[j:] if tt <= t + 0.05]
                    if pen and all(abs(x - son_med) <= 25 for x in pen): ot = j; break
                if ot is not None:
                    d = seri[0][1] - son_med
                    giris.append((seri[ot][0] - seri[0][0], d))
    return vib, giris


def dagilim(v):
    return '%s / %s / %s' % tuple('—' if x is None else '%.0f' % x for x in (pct(v, .5), pct(v, .9), pct(v, .95))) if v else '—'


# ---------------------------------------------------------------- ana
def yukle(d, onek):
    out = []
    for f in sorted(glob.glob(os.path.join(d, onek + '-*.json'))):
        if f.endswith('-atlanan.json'): continue
        out.append(json.load(open(f)))
    return out


def analiz(kayitlar, tur):
    """tur: 'gercek' | 'sentetik'. Satır sayaçları döner."""
    S = defaultdict(Counter)       # (anahtar) → sayaç
    ayrinti = []
    canli_say = defaultdict(Counter)
    canli_dk = defaultdict(float)
    param = defaultdict(lambda: {'vib': [], 'giris': [], 'akort': [], 'uretec': []})
    kontrol_say = defaultdict(Counter)
    for k in kayitlar:
        parti = parti_ad(k['parti'])
        ns = k['notalar']
        akort, cek = yerel_akort(ns)
        # parametreler
        v, g = parametreler([n for n in ns if n['hakem'] in DOGRU_HAKEM])
        param[parti]['vib'] += v; param[parti]['giris'] += g
        if k.get('sarkici'):
            sk = k['sarkici']
            param[parti]['uretec'].append(((sk['vibrato_cent_min'] + sk['vibrato_cent_max']) / 2, sk['vibrato_hz'], 1000 * sk['portamento_sn'],
                                           1000 * sk['atak_sapma_sn'], sk['kayma_cent_dk'], med([x[1] for x in v])))
        # akort kayması: çekirdek ortancalarının ilk ve son 20 sn ortancası, 10 sn kayan ortancanın aralığı
        cz = [(n['t'], c) for n, c in zip(ns, cek) if c is not None and n['hakem'] in DOGRU_HAKEM]
        if len(cz) >= 10:
            t0 = cz[0][0]; t1 = cz[-1][0]
            ilk = med([c for t, c in cz if t <= t0 + 20]); son = med([c for t, c in cz if t >= t1 - 20])
            yuv = [med([c for tt, c in cz if abs(tt - t) <= 5]) for t, _ in cz]
            param[parti]['akort'].append((k['kayit'], ilk, son, min(yuv), max(yuv)))
        for i, n in enumerate(ns):
            if n['deg'] is None: continue   # puanlama aralığı dışında (kayıt bitti): sonuç yok, nüfusa girmez
            h = n['hakem']
            # sentetikte doğru eşte (temiz.wav) bütün notalar doğru söylenmiştir; HATA_ESI yalnız hatalı eşte bozulur
            nufus = 'dogru' if h in DOGRU_HAKEM or tur == 'sentetik' else h
            anah = [('parti', parti), ('sure', sure_dilimi(n['sure'])), ('tempo', tempo_dilimi(k.get('tempo') or n.get('bpm'))), ('toplam', '')]
            red = n['deg'] and (n['acc'] or 0) < 0.5
            for a in anah:
                S[(nufus,) + a]['n'] += 1
                if not n['deg']: S[(nufus,) + a]['degyok'] += 1
                if red: S[(nufus,) + a]['kirmizi'] += 1
                # varyantlar (yalnız teşhis)
                for vk, vv in (n.get('var') or {}).items():
                    if vv is None: continue
                    if vv[0] and (vv[1] or 0) < 0.5: S[(nufus,) + a]['kirmizi_' + vk] += 1
                    if not vv[0]: S[(nufus,) + a]['degyok_' + vk] += 1
            if red and nufus == 'HIZALAMA_HATASI':
                S[('neden_hiz', 'toplam', '')][neden_soyle(n, parti, akort[i], cek[i])[0]] += 1
            if red and nufus == 'dogru':
                ne, ay = neden_soyle(n, parti, akort[i], cek[i])
                for a in anah: S[('neden',) + a][ne] += 1
                ayrinti.append((k['kayit'], parti, round(n['t'], 2), n['midi'], round(1000 * n['sure']), n['merkez'], ne, ay))
        # Kontrol
        for anahtar in ('kontrol', 'kontrol_eslik_kapali'):
            kon = k.get(anahtar)
            if not kon or 'notalar' not in kon: continue
            es = kontrol_esle(ns, kon)
            ks = kontrol_say[(anahtar, parti)]
            ks['eslik'] += 1 if kon.get('eslik') else 0; ks['kayit'] += 1
            for j, kn in es.items():
                n = ns[j]
                if n['hakem'] not in DOGRU_HAKEM: continue
                ks['n'] += 1
                durum = kn[4]
                if durum == 'DEGERLENDIRILEMEDI': ks['degyok'] += 1
                if durum == 'HATALI':
                    ks['kirmizi'] += 1
                    sap, zms = kn[5], kn[6]
                    if sap is not None and abs(sap) >= 30:
                        ks['perde'] += 1
                        if abs(sap) < HATA_C: nd = 'eşik 30 c: Söyle sarı bandında (30–57 c)'
                        elif n['deg'] and (n['acc'] or 0) < 0.5: nd = 'Söyle de kırmızı: ' + neden_soyle(n, parti, akort[j], cek[j])[0]
                        else: nd = '≥ 57 c ama Söyle yeşil/sarı'
                        ks['p:' + nd] += 1
                    elif zms is not None and abs(zms) >= 100: ks['ritim'] += 1
                    elif sap is None: ks['eksik'] += 1
                    else: ks['diger'] += 1
            ks['eslenmeyen'] += len([1 for kn in kon['notalar']]) - len(es)
        # Canlı gösterge
        kar = k.get('canli') or []
        if kar and ns:
            bas = min(n['t'] for n in ns); bit = max(n['t'] + n['sure'] for n in ns)
            canli_dk[parti] += (bit - bas) / 60.0
            nota_kare = defaultdict(list)
            j = 0
            sirali = sorted(range(len(ns)), key=lambda q: ns[q]['t'])
            def nota_at(t):
                for q in sirali:
                    n = ns[q]
                    if n['t'] <= t < n['t'] + n['sure']: return q
                return None
            for x in kar:
                q = nota_at(x[0])
                if q is not None:
                    nota_kare[q].append(x)
                    if ns[q]['hakem'] in DOGRU_HAKEM:
                        canli_say[parti]['kare_n'] += 1
                        if x[2] == 'S': canli_say[parti]['kare_gri'] += 1
                        if x[2] == 'M': canli_say[parti]['kare_kirmizi'] += 1
            for b in canli_bolumler(kar):
                q = nota_at((b[0] + b[1]) / 2)
                if q is None: continue
                n = ns[q]
                if n['hakem'] not in DOGRU_HAKEM:
                    canli_say[parti]['haklı/ayrı (hakem dışı nota)'] += 1; continue
                ne = neden_canli(b, n, parti, akort[q], nota_kare[q])
                canli_say[parti]['toplam'] += 1
                canli_say[parti][ne] += 1
                if b[1] - b[0] >= 0.2: canli_say[parti]['≥ 200 ms'] += 1; canli_say[parti]['≥200:' + ne] += 1
                if b[1] - b[0] >= 0.1: canli_say[parti]['≥ 100 ms'] += 1
                kk = len(b[2])
                canli_say[parti]['kare:' + ('1' if kk == 1 else '2–4' if kk <= 4 else '≥ 5')] += 1
                if len(b[2][0]) > 4:
                    yol = Counter(x[4] for x in b[2]).most_common(1)[0][0]
                    canli_say[parti]['yol:%s:%s' % (ne, yol)] += 1
    return S, ayrinti, canli_say, canli_dk, param, kontrol_say


def oran(a, b):
    return '—' if not b else '%.1f' % (100.0 * a / b)


def tablolar(baslik, S, ayrinti, canli_say, canli_dk, param, kontrol_say):
    print('\n## %s\n' % baslik)
    # 1) neden × parti
    partiler = sorted({a[2] for a in S if a[0] == 'dogru' and a[1] == 'parti'}, key=lambda p: ['Soprano', 'Alto', 'Tenor', 'Bas', 'S/T*'].index(p))
    print('### Söyle sonucu: doğru notada kırmızı, neden × parti (nota sayısı)\n')
    print('| Neden | ' + ' | '.join(partiler) + ' | Toplam | Pay |')
    print('|---|' + '---:|' * (len(partiler) + 2))
    top = S[('neden', 'toplam', '')]
    tk = sum(top.values())
    for ne in NEDENLER:
        print('| %s | ' % ne + ' | '.join(str(S[('neden', 'parti', p)][ne]) for p in partiler) + ' | %d | %%%s |' % (top[ne], oran(top[ne], tk)))
    print('| **Kırmızı toplam** | ' + ' | '.join(str(S[('dogru', 'parti', p)]['kirmizi']) for p in partiler) + ' | %d | |' % S[('dogru', 'toplam', '')]['kirmizi'])
    def satir(p, key):
        c = S[key]; deg = c['n'] - c['degyok']
        return '%%%s (%d/%d)' % (oran(c['kirmizi'], deg), c['kirmizi'], deg)
    print('| Haksız kırmızı (değerlendirilen doğru notada) | ' + ' | '.join(satir(p, ('dogru', 'parti', p)) for p in partiler) + ' | %s | |' % satir('', ('dogru', 'toplam', '')))
    print('| Değerlendirilemedi | ' + ' | '.join('%%%s' % oran(S[('dogru', 'parti', p)]['degyok'], S[('dogru', 'parti', p)]['n']) for p in partiler) +
          ' | %%%s | |' % oran(S[('dogru', 'toplam', '')]['degyok'], S[('dogru', 'toplam', '')]['n']))
    # 2) süre ve tempo dilimleri
    for ad, anah, sira in (('Nota süresi (ms)', 'sure', ['< 150', '150–250', '250–500', '> 500']), ('Tempo (vuruş/dk)', 'tempo', ['< 90', '90–120', '120–150', '≥ 150', '?'])):
        print('\n### %s dilimi: doğru notada haksız kırmızı ve nedenler\n' % ad)
        print('| Dilim | Nota | Değ. yok | Haksız kırmızı | Başlıca nedenler |')
        print('|---|---:|---:|---:|---|')
        for d in sira:
            c = S[('dogru', anah, d)]
            if not c['n']: continue
            nd = S[('neden', anah, d)]
            enc = ', '.join('%s %d' % (x, y) for x, y in nd.most_common(3))
            print('| %s | %d | %%%s | %%%s (%d) | %s |' % (d, c['n'], oran(c['degyok'], c['n']), oran(c['kirmizi'], c['n'] - c['degyok']), c['kirmizi'], enc or '—'))
    # 3) hakem dışı nüfuslar
    diger = sorted({a[0] for a in S if a[0] not in ('dogru', 'neden', 'neden_hiz')})
    if diger:
        print('\n### Hakem/üretim sınıfı ayrı satırlar (doğru nüfusa katılmaz)\n')
        print('| Sınıf | Nota | Değ. yok | Kırmızı |')
        print('|---|---:|---:|---:|')
        for d in diger:
            c = S[(d, 'toplam', '')]
            print('| %s | %d | %%%s | %%%s (%d) |' % (d, c['n'], oran(c['degyok'], c['n']), oran(c['kirmizi'], c['n'] - c['degyok']), c['kirmizi']))
    nh = S[('neden_hiz', 'toplam', '')]
    if nh:
        print('\nHIZALAMA_HATASI (hakem: doğru perde, zamanı kaymış) notalarındaki kırmızının nedeni: ' + ', '.join('%s %d' % x for x in nh.most_common()))
    # 4) varyantlar (yalnız teşhis)
    print('\n### Ayar varyantları (YALNIZ teşhis; seçim değil): aynı karelerle\n')
    print('| Ayar | ' + ' | '.join(partiler) + ' | Toplam | Değ. yok (toplam) | Gerçek hata notasında kırmızı |')
    print('|---|' + '---:|' * (len(partiler) + 3))
    for vk, ad in (('', 'ürün (varsayılan)'), ('vibOrt', 'vibratoOrtalama=true'), ('porta02', 'portamentoPay=0,2'), ('porta03', 'portamentoPay=0,3'), ('vibOrt_porta02', 'ikisi (0,2)')):
        kk = 'kirmizi' + ('_' + vk if vk else ''); dk = 'degyok' + ('_' + vk if vk else '')
        def h(key):
            c = S[key]; deg = c['n'] - c[dk]
            return '%%%s' % oran(c[kk], deg)
        ger = S[('KAYIT_SAPMASI', 'toplam', '')] if ('KAYIT_SAPMASI', 'toplam', '') in S else S[('HATA_ESI', 'toplam', '')]
        print('| %s | ' % ad + ' | '.join(h(('dogru', 'parti', p)) for p in partiler) + ' | %s | %%%s | %s |' % (
            h(('dogru', 'toplam', '')), oran(S[('dogru', 'toplam', '')][dk], S[('dogru', 'toplam', '')]['n']),
            '%d/%d' % (ger[kk], ger['n'] - ger[dk]) if ger['n'] else '—'))
    # 5) Kontrol
    if kontrol_say:
        print('\n### Kontrol (SembolikKontrolMotoru): doğru notada HATALI\n')
        print('| Yol | Parti | Kayıt (eşlik işaretli) | Eşlenen doğru nota | Değ. yok | HATALI | perde / ritim / eksik nota | Perde kırmızısının dökümü |')
        print('|---|---|---:|---:|---:|---:|---|---|')
        for (yol, p), c in sorted(kontrol_say.items()):
            pn = ', '.join('%s %d' % (x[2:], y) for x, y in sorted(c.items(), key=lambda z: -z[1]) if x.startswith('p:'))
            print('| %s | %s | %d (%d) | %d | %%%s | %%%s (%d) | %d / %d / %d | %s |' % (
                'ürün' if yol == 'kontrol' else 'eşlik kapısı kapalı (teşhis)', p, c['kayit'], c['eslik'], c['n'], oran(c['degyok'], c['n']),
                oran(c['kirmizi'], c['n'] - c['degyok']), c['kirmizi'], c['perde'], c['ritim'], c['eksik'] + c['diger'], pn or '—'))
    # 6) Canlı
    print('\n### Canlı gösterge: doğru söyleyişte kırmızı yanıp sönme\n')
    print('| Parti | Süre (dk) | Yanıp sönme | /dk | ≥ 100 ms /dk | ≥ 200 ms /dk | Kırmızı kare payı | Gri/sessiz kare payı (değ. yok) | Nedenler (adet) | Hakem dışı notada |')
    print('|---|---:|---:|---:|---:|---:|---:|---:|---|---:|')
    tt = Counter(); td = 0.0
    for p in partiler:
        c = canli_say[p]; dk = canli_dk[p]
        if not dk: continue
        tt.update(c); td += dk
        nd = ', '.join('%s %d' % (x, y) for x, y in c.most_common() if x in NEDENLER)
        print('| %s | %.1f | %d | %.1f | %.1f | %.1f | %%%s | %%%s | %s | %d |' % (p, dk, c['toplam'], c['toplam'] / dk, c['≥ 100 ms'] / dk, c['≥ 200 ms'] / dk, oran(c['kare_kirmizi'], c['kare_n']), oran(c['kare_gri'], c['kare_n']), nd, c['haklı/ayrı (hakem dışı nota)']))
    if td:
        nd = ', '.join('%s %d' % (x, y) for x, y in tt.most_common() if x in NEDENLER)
        print('| **Toplam** | %.1f | %d | %.1f | %.1f | %.1f | %%%s | %%%s | %s | %d |' % (td, tt['toplam'], tt['toplam'] / td, tt['≥ 100 ms'] / td, tt['≥ 200 ms'] / td, oran(tt['kare_kirmizi'], tt['kare_n']), oran(tt['kare_gri'], tt['kare_n']), nd, tt['haklı/ayrı (hakem dışı nota)']))
        print('\nCanlı neden payı (toplam yanıp sönme içinde): ' + ', '.join('%s %%%s' % (x, oran(tt[x], tt['toplam'])) for x in NEDENLER if tt[x]))
        print('\nYanıp sönme uzunluğu (kare = 23 ms): ' + ', '.join('%s kare %d (%%%s)' % (x, tt['kare:' + x], oran(tt['kare:' + x], tt['toplam'])) for x in ('1', '2–4', '≥ 5')))
        print('\n≥ 200 ms süren yanıp sönmelerin nedenleri: ' + ', '.join('%s %d' % (x, tt['≥200:' + x]) for x in NEDENLER if tt['≥200:' + x]))
        yollar = Counter({k[4:]: v for k, v in tt.items() if k.startswith('yol:')})
        if yollar:
            print('\nYanıp sönmenin HedefliAkis dalı (neden:dal, en sık 8): ' + ', '.join('%s %d' % (k, v) for k, v in yollar.most_common(8)))
    # 7) Parametreler
    print('\n### İnsan parametreleri (kör SwiftF0, doğru notalar; ortanca / p90 / p95)\n')
    print('| Parti | Vibratolu uzun nota | Vibrato genliği ±c | Vibrato hızı Hz | Kayarak giriş süresi ms | Giriş derinliği |c| | Alttan / üstten |')
    print('|---|---:|---|---|---|---|---|')
    for p in partiler:
        v = param[p]['vib']; g = param[p]['giris']
        vv = [x for x in v if x[1] >= 30]
        print('| %s | %d/%d (≥ ±30 c) | %s | %s | %s | %s | %d / %d |' % (
            p, len(vv), len(v), dagilim([x[1] for x in v]), '%.1f / %.1f / %.1f' % (pct([x[0] for x in v], .5), pct([x[0] for x in v], .9), pct([x[0] for x in v], .95)) if v else '—',
            dagilim([1000 * x[0] for x in g]), dagilim([abs(x[1]) for x in g]), sum(1 for x in g if x[1] < -25), sum(1 for x in g if x[1] > 25)))
    print('\nAkort kayması (çekirdek ortancalarının ilk 20 sn → son 20 sn ortancası; 10 sn kayan ortancanın aralığı):\n')
    for p in partiler:
        for ad, ilk, son, lo, hi in param[p]['akort'][:40]:
            pass
    satirlar = [(p,) + a for p in partiler for a in param[p]['akort']]
    if baslik.startswith('Gerçek'):
        print('| Kayıt | Parti | İlk 20 sn | Son 20 sn | Kayan ortanca aralığı |')
        print('|---|---|---:|---:|---|')
        for p, ad, ilk, son, lo, hi in satirlar:
            print('| %s | %s | %+.0f c | %+.0f c | %+.0f … %+.0f c |' % (ad, p, ilk, son, lo, hi))
    else:
        print('Üreteç (kulliyat_ses.py Sarkici) parametreleri, parça başına: vibrato derinliği (min+max)/2 ±c, hız, portamento (yalnız legato notada), atak sapması, kayma; yanında bu betiğin ölçtüğü vibrato genliği ortancası (yöntem doğrulaması):\n')
        for p in partiler:
            u = param[p]['uretec']
            if u:
                print('- %s: üreteç vibrato ±%s c (ölçülen ±%s c), hız %s Hz, portamento %s ms, atak sapması %s ms, kayma |c/dk| %s (ortanca / p90 / p95)' % (
                    p, dagilim([x[0] for x in u]), dagilim([x[5] for x in u if x[5] is not None]), '%.1f' % pct([x[1] for x in u], .5),
                    dagilim([x[2] for x in u]), dagilim([x[3] for x in u]), dagilim([abs(x[4]) for x in u])))
        print()
        for p in partiler:
            a = param[p]['akort']
            if a:
                print('- %s (%d parça): |son − ilk| ortanca %.0f c, p90 %.0f c; kayan ortanca aralığı ortanca %.0f c' % (
                    p, len(a), pct([abs(x[2] - x[1]) for x in a], .5), pct([abs(x[2] - x[1]) for x in a], .9), pct([x[4] - x[3] for x in a], .5)))
    return ayrinti


def main():
    d = next(a for a in sys.argv[1:] if not a.startswith('--'))
    for onek, baslik in (('gercek', 'Gerçek insan sesi'), ('sentetik', 'Sentetik külliyat (doğru eş, temiz.wav)')):
        ks = yukle(d, onek)
        if not ks: continue
        r = analiz(ks, onek)
        ay = tablolar(baslik + ' (%d kayıt)' % len(ks), *r)
        if '-v' in sys.argv:
            for x in ay: print('AYRINTI', x)


if __name__ == '__main__':
    main()
