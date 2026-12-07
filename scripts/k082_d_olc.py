#!/usr/bin/env python3
"""K-082 yöntem D sayımı (ön-kayıt docs/olcumler/k082-D-onkayit.md).

Girdi: CanliAlgisalOlcumTest dökümleri (CANLI_D_CIKTI). Kullanım:
  python3 -I scripts/k082_d_olc.py <döküm dizini> [--sentetik-kok testdata-ozel/insan-dogrusu-v1] [--aday A,B] [--json çıktı]
Satırlar: sentetik-<küme>, gerçek-<eğitim|dış> (eser bazlı bölme ön-kayıtta). Yanıp sönme tanımı teşhisle aynı
(scripts/insan_dogrusu_teshis.py canli_bolumler).
"""
import argparse
import glob
import json
import os
import sys
from collections import defaultdict

KARE = 512 / 22050
DOGRU_HAKEM = (None, 'UYUYOR')
GERCEK_EGITIM_ESER = {'k_z_lc_klar_oldu_mu_1'}
GERCEK_DIS_ESER = {'Bisiklet_SSATB', 'jentends_le_moulin'}
GIRDI_GECIKME = {'YIN': 0.023, 'SW': 0.176, 'SWK': 0.176}  # ön-kayıt EK 1 (akış gecikmesi, sn)
TUR_AD = {'yarim': 'yarım ses', 'tam': 'tam ses', 'oktav': 'oktav', 'yanlis_nota': 'yanlış nota', 'pes_tiz': 'pes/tiz'}


def bolumler(t, g):
    """Ardışık M kareleri (> 60 ms boşluk ya da başka derece keser): [(t0, t1)]."""
    out = []; cur = None; son = None
    for ti, gi in zip(t, g):
        if gi == 'M' and cur is not None and ti - son <= 0.06:
            son = ti
        else:
            if cur is not None: out.append((cur, son + KARE))
            cur, son = (ti, ti) if gi == 'M' else (None, None)
    if cur is not None: out.append((cur, son + KARE))
    return out


def med(v):
    s = sorted(v); n = len(s)
    if not n: return None
    return s[n // 2] if n % 2 else (s[n // 2 - 1] + s[n // 2]) / 2


def pct(v, q):
    s = sorted(v)
    if not s: return None
    return s[min(len(s) - 1, int(q * (len(s) - 1) + 0.5))]


class Satir:
    def __init__(self):
        self.dk = 0.0; self.blink = defaultdict(int); self.blink200 = defaultdict(int)
        self.kare = defaultdict(int); self.gri = defaultdict(int)
        self.hata = defaultdict(list)  # aday → [(tür, kesişim süresi, gecikme | None)]
        # çelişki (EK 1): aday → [değerlendirilen, a (canlı kırmızı, sonuç değil), b (sonuç kırmızı, canlı hiç)]
        self.cel = defaultdict(lambda: [0, 0, 0]); self.cel_h = defaultdict(lambda: [0, 0, 0])
        self.cpu = defaultdict(float); self.ses_sn = 0.0


def dogru_say(S, es, notalar, dogru_mu, adaylar, dk_say=True):
    """Doğru söyleyişte yanıp sönme ve gri (notalar: [(bas, sure, midi, hakem?)]); es: {girdi: kareler}."""
    if not notalar: return
    bas = min(n[0] for n in notalar); bit = max(n[0] + n[1] for n in notalar)
    if dk_say: S.dk += (bit - bas) / 60.0
    for g in GIRDI_GECIKME:
        if g in es: _dogru_say(S, es[g], g, notalar, dogru_mu, adaylar)


def _dogru_say(S, kar, gir, notalar, dogru_mu, adaylar):
    sirali = sorted(notalar, key=lambda n: n[0])
    import bisect
    baslar = [n[0] for n in sirali]

    def nota_at(x):
        i = bisect.bisect_right(baslar, x) - 1
        for j in range(i, max(-1, i - 4), -1):
            n = sirali[j]
            if n[0] <= x < n[0] + n[1]: return n
        return None

    t = kar['t']
    at = [nota_at(x) for x in t]
    for a0 in ['taban'] + adaylar:
        a = gir + '/' + a0
        g = kar[a0]
        for n, gi in zip(at, g):
            if n is not None and dogru_mu(n):
                S.kare[a] += 1
                if gi == 'S': S.gri[a] += 1
        for b in bolumler(t, g):
            n = nota_at((b[0] + b[1]) / 2)
            if n is None or not dogru_mu(n): continue
            S.blink[a] += 1
            if b[1] - b[0] >= 0.2: S.blink200[a] += 1


def hata_say(S, es, araliklar, adaylar):
    """araliklar: [(tür, a, b)] hata notasının söylenen ∩ yazılı aralığı. Gecikme girdi akış gecikmesiyle (EK 1)."""
    for gir in GIRDI_GECIKME:
        if gir in es: _hata_say(S, es[gir], gir, araliklar, adaylar)


def _hata_say(S, kar, gir, araliklar, adaylar):
    t = kar['t']
    for a0 in ['taban'] + adaylar:
        a = gir + '/' + a0
        g = kar[a0]
        for tur, x0, x1 in araliklar:
            ilk = None
            for ti, gi in zip(t, g):
                if ti < x0: continue
                if ti >= x1: break
                if gi == 'M': ilk = ti; break
            S.hata[a].append((tur, x1 - x0, None if ilk is None else ilk - x0 + GIRDI_GECIKME[gir]))


def celiski_say(S, es, notalar, dogru_mu, adaylar, hatali=False):
    """EK 1 çelişki: Söyle sonucu (es['sonuc']: [t, değ, doğruluk]) ile canlı (notanın yazılı aralığında ≥ 1 M) nota nota."""
    son = es.get('sonuc')
    if not son: return
    sk = {round(x[0], 3): x for x in son}
    C = S.cel_h if hatali else S.cel
    for gir in GIRDI_GECIKME:
        if gir not in es: continue
        kar = es[gir]; t = kar['t']
        import bisect
        for a0 in ['taban'] + adaylar:
            a = gir + '/' + a0; g = kar[a0]
            for n in notalar:
                if not dogru_mu(n): continue
                r = sk.get(round(n[0], 3))
                if r is None or not r[1]: continue
                i0 = bisect.bisect_left(t, n[0]); i1 = bisect.bisect_left(t, n[0] + n[1])
                canli_k = 'M' in g[i0:i1]
                sonuc_k = (r[2] or 0) < 0.5
                C[a][0] += 1
                if canli_k and not sonuc_k: C[a][1] += 1
                if sonuc_k and not canli_k: C[a][2] += 1


def cpu_say(S, es):
    S.ses_sn += es.get('sure_sn', 0.0)
    for g, v in (es.get('cpu_ms') or {}).items(): S.cpu[g] += v


def bas_mi(parti):
    return str(parti or '').lower().startswith(('bas', 'bass', 'b '))


def sentetik(dosyalar, kok, adaylar):
    SS = {'hepsi': Satir(), 'Bas': Satir()}
    for f in dosyalar:
        d = json.load(open(f))
        for S in [SS['hepsi']] + ([SS['Bas']] if bas_mi(d['parti']) else []):
            _sentetik1(S, d, kok, adaylar)
    return SS


def _sentetik1(S, d, kok, adaylar):
    if True:
        et = json.load(open(os.path.join(kok, d['kume'], d['kayit'], 'ses', 'etiket.json')))
        en = et['notalar']; ln = d['notalar']
        # Kayıt süre sınırında (40 sn) kesilir: etiket yalnız söylenen notaları taşır (sırayla, i. etiket = i. nota)
        assert len(en) <= len(ln), d['kayit']
        ln = ln[:len(en)]
        dogru_say(S, d['temiz'], [(n[0], n[1], n[2], None) for n in ln], lambda n: True, adaylar)
        celiski_say(S, d['temiz'], [(n[0], n[1], n[2], None) for n in ln], lambda n: True, adaylar)
        hatali_n = {round(n[0], 3) for e, n in zip(en, ln) if e.get('hata')}
        celiski_say(S, d['hatali'], [(n[0], n[1], n[2], None) for n in ln], lambda n: round(n[0], 3) in hatali_n, adaylar, hatali=True)
        cpu_say(S, d['temiz']); cpu_say(S, d['hatali'])
        ar = []
        for e, n in zip(en, ln):
            h = e.get('hata')
            if not h or h == 'eksik': continue
            tur = h.split(':')[0]
            if tur not in TUR_AD: continue
            if tur == 'pes_tiz' and abs(e['hata_cent']) < 100: tur = 'pes_tiz_50'
            x0 = max(e['bas'], n[0]); x1 = min(e['son'], n[0] + n[1])
            if x1 - x0 < 0.03: continue
            ar.append((tur, x0, x1))
        hata_say(S, d['hatali'], ar, adaylar)


def gercek(dosyalar, adaylar):
    SS = {'hepsi': Satir(), 'Bas': Satir()}
    for f in dosyalar:
        d = json.load(open(f))
        ln = [tuple(n) for n in d['notalar']]
        for S in [SS['hepsi']] + ([SS['Bas']] if bas_mi(d['parti']) else []):
            dogru_say(S, d['temiz'], ln, lambda n: n[3] in DOGRU_HAKEM, adaylar)
            celiski_say(S, d['temiz'], ln, lambda n: n[3] in DOGRU_HAKEM, adaylar)
            hata_say(S, d['temiz'], [('kayıt sapması', n[0], n[0] + n[1]) for n in ln if n[3] == 'KAYIT_SAPMASI'], adaylar)
            cpu_say(S, d['temiz'])
    return SS


def ozet(S, a):
    dk = S.dk or 1e-9
    h = S.hata.get(a, [])
    ana = [x for x in h if x[0] in TUR_AD]
    uzun = [x for x in ana if x[1] >= 0.4]
    gec = [x[2] for x in ana if x[2] is not None]
    turler = {}
    for tur in list(TUR_AD) + ['pes_tiz_50', 'kayıt sapması']:
        v = [x for x in h if x[0] == tur]
        if not v: continue
        vu = [x for x in v if x[1] >= 0.4]
        g = [x[2] for x in v if x[2] is not None]
        turler[tur] = dict(n=len(v), goster=sum(x[2] is not None for x in v) / len(v),
                           n_uzun=len(vu), goster_uzun=(sum(x[2] is not None for x in vu) / len(vu)) if vu else None,
                           gec_med=med(g), gec_p90=pct(g, 0.9))
    gir = a.split('/')[0]
    c = S.cel[a]; ch = S.cel_h[a]
    return dict(cel=(c[1] + c[2]) / c[0] if c[0] else None, cel_a=c[1] / c[0] if c[0] else None, cel_b=c[2] / c[0] if c[0] else None, cel_n=c[0],
                celh=(ch[1] + ch[2]) / ch[0] if ch[0] else None, celh_b=ch[2] / ch[0] if ch[0] else None,
                cpu_x=(S.cpu[gir] / 1000 / S.ses_sn) if S.ses_sn else None,
                dk=S.dk, blink_dk=S.blink[a] / dk, blink200_dk=S.blink200[a] / dk, blink=S.blink[a],
                gri=S.gri[a] / S.kare[a] if S.kare[a] else None,
                hata_n=len(ana), goster=(sum(x[2] is not None for x in ana) / len(ana)) if ana else None,
                goster_uzun=(sum(x[2] is not None for x in uzun) / len(uzun)) if uzun else None,
                gec_med=med(gec), gec_p90=pct(gec, 0.9), turler=turler)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('dizin')
    ap.add_argument('--sentetik-kok', default='testdata-ozel/insan-dogrusu-v1')
    ap.add_argument('--aday')
    ap.add_argument('--json')
    o = ap.parse_args()
    ornek = next(iter(glob.glob(os.path.join(o.dizin, '*.json'))))
    d0 = json.load(open(ornek))
    g0 = next(g for g in GIRDI_GECIKME if g in d0['temiz'])
    adaylar = o.aday.split(',') if o.aday else [k for k in d0['temiz'][g0] if k not in ('t', 'm', 'taban')]
    girdiler = [g for g in GIRDI_GECIKME if g in d0['temiz']]
    anahtar = [g + '/' + a for g in girdiler for a in ['taban'] + adaylar]
    satirlar = {}
    for kume in ('egitim', 'disarida'):
        fs = sorted(glob.glob(os.path.join(o.dizin, f'sentetik-{kume}-*.json')))
        if fs:
            SS = sentetik(fs, o.sentetik_kok, adaylar)
            for k, S in SS.items(): satirlar[f'sentetik-{kume}' + ('' if k == 'hepsi' else '-' + k)] = (S, len(fs))
    gfs = sorted(glob.glob(os.path.join(o.dizin, 'gercek-*.json')))
    for ad, eserler in (('gercek-egitim', GERCEK_EGITIM_ESER), ('gercek-disarida', GERCEK_DIS_ESER)):
        fs = [f for f in gfs if json.load(open(f))['eser'] in eserler]
        if fs:
            SS = gercek(fs, adaylar)
            for k, S in SS.items(): satirlar[ad + ('' if k == 'hepsi' else '-' + k)] = (S, len(fs))
    sonuc = {s: {'kayit': n, **{a: ozet(S, a) for a in anahtar}} for s, (S, n) in satirlar.items() if S.dk > 0}
    if o.json: json.dump(sonuc, open(o.json, 'w'), ensure_ascii=False, indent=1)
    f = lambda x, k=1: '—' if x is None else f'{x:.{k}f}'
    p = lambda x: '—' if x is None else f'%{100 * x:.1f}'
    ms = lambda x: '—' if x is None else f'{1000 * x:.0f}'
    for s, r in sonuc.items():
        print(f'\n## {s} ({r["kayit"]} kayıt, {f(r[anahtar[0]]["dk"])} dk)')
        print('| Girdi/aday | yanıp sönme/dk | ≥200 ms/dk | gri | hata gösterme | ≥400 ms gösterme | toplam gecikme ort./p90 ms | oktav göst. (≥400) | yarım göst. (≥400) | çelişki doğru (a/b) | çelişki hatalı, sonuç kırmızı canlı değil | CPU × gerçek zaman |')
        print('|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|')
        for a in anahtar:
            z = r[a]; tu = z['turler']
            print(f"| {a} | {f(z['blink_dk'])} | {f(z['blink200_dk'])} | {p(z['gri'])} | {p(z['goster'])} | {p(z['goster_uzun'])} | {ms(z['gec_med'])} / {ms(z['gec_p90'])} | "
                  f"{p(tu.get('oktav', {}).get('goster_uzun'))} | {p(tu.get('yarim', {}).get('goster_uzun'))} | {p(z['cel'])} ({p(z['cel_a'])}/{p(z['cel_b'])}) | {p(z['celh_b'])} | {f(z['cpu_x'], 3)} |")


if __name__ == '__main__':
    sys.exit(main())
