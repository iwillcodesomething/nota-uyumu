#!/usr/bin/env python3
"""EK3 X3 (c): notada olmayan bölünme için sentetik külliyat. Dış API yok; yalnız numpy ve külliyat üreticisi.

Telifsiz prosedürel SATB parçalardan (scripts/kulliyat_nota.prosedurel; eşliksiz, formsuz) her parça ve her parti
(Soprano, Alto, Tenor, Bas) için bir örnek: porte tek sesli kalır (bölünme notada yok), iki alt parti porteden pasaj
pasaj ayrılır ve iki kayıt AYRI AYRI sentezlenir (farklı şarkıcı, tını, tempo eğrisi ve oda; scripts/kulliyat_ses.py).

Alt partiler (çeyrek nota biriminde, pasaj başına 2–5 nota):
  - %55 ortak (iki alt parti portenin notasını söyler),
  - %20 2. alt parti armoniden aşağıda: o anda öbür partilerin çaldığı akor seslerinden porteden 3–9 yarım ses pes olan
    (yoksa küçük üçlü aşağı),
  - %12 1. alt parti armoniden yukarıda (3–7 yarım ses; yoksa küçük üçlü yukarı),
  - %8 2. alt parti ritmi böler (≥ 1 çeyreklik nota iki eşit parçaya, ikincisi aşağıda bir akor sesi ya da bir ton aşağı),
  - %5 2. alt parti susar.
Perdeler partinin aralığında (±3) tutulur. Kayıtların %15'i notadan bir yarım ses kayık (akort).

Doğru cevap (etiket.json): her alt partinin notaları [midi, başlangıç sn, süre sn] (eser zamanı) ve her notanın kayıttaki
başlangıcı (sn; kayıt süresi sınırını aşan notalar değerlendirilmez). Dev/test ayrımı külliyattaki kural
(kulliyat_nota.kume: parça kimliğinin SHA-1 özeti). Yöntem yalnız dev kümesinde ayarlanır; test kümesi en sonda bir kez.

Çıktı (repoya girmez): testdata-ozel/x3c/<dev|test>/<kimlik>-<S|A|T|B>/{nota.json, etiket.json, ses/alt1.wav, ses/alt2.wav}.
Ölçüm: core jvmTest KulliyatX3cTest (X3C=1 X3C_KUME=dev|test).

Kullanım:
  python3 scripts/x3c_kulliyat.py                     # dev 12 + test 10 parça (× 4 parti), kayıt başına ≤ 40 sn
  python3 scripts/x3c_kulliyat.py --dev 1 --test 0 --sure 20   # duman
"""
import argparse, json, os, random, sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.path.join(KOK, "testdata-ozel", "x3c")
SURUM = 1
AILELER = {"S": "Soprano", "A": "Alto", "T": "Tenor", "B": "Bas"}
TINILAR = (0.45, 0.8, 1.3)


def parcalar(n_dev, n_test, tohum0=9100):
    """Eşliksiz, formsuz SATB prosedürel parçalar; kümeler dolunca durur."""
    kalan = {"dev": n_dev, "test": n_test}
    t = tohum0
    while kalan["dev"] > 0 or kalan["test"] > 0:
        p = kn.prosedurel(t)
        t += 1
        if p.dizilis != "SATB" or p.eslikli or p.form:
            continue
        k = kn.kume(p.kimlik)
        if kalan[k] <= 0:
            continue
        kalan[k] -= 1
        yield k, p


def _calan(p, ad, q):
    """[q] çeyreğinde [ad] dışındaki partilerin çalan perdeleri."""
    out = []
    for l in p.partiler:
        if l.ad == ad:
            continue
        for n in l.notalar:
            if n.bas <= q + 1e-9 < n.bas + n.sure:
                out.append(n.midi)
    return out


def _akor_sesi(p, ad, q, ref, alt, ust, rnd):
    """Öbür partilerin [q]'daki akor seslerinden (oktav kaydırılarak) [ref]'ten [alt]..[ust] yarım ses uzakta olanlar."""
    adaylar = set()
    for m in _calan(p, ad, q):
        for o in range(-3, 4):
            x = m + 12 * o
            d = x - ref
            if alt <= d <= ust:
                adaylar.add(x)
    return rnd.choice(sorted(adaylar)) if adaylar else None


def alt_partiler(p, ad, rnd):
    """Porteden iki alt parti (kulliyat_nota.Nota listeleri, çeyrek). Dönen (u, l, pasaj türleri)."""
    lo, hi = kn.ARALIK[ad]
    lo, hi = lo - 3, hi + 3
    porte = sorted(next(l for l in p.partiler if l.ad == ad).notalar, key=lambda n: n.bas)
    u, l, turler = [], [], []
    i = 0
    while i < len(porte):
        n = rnd.randint(2, 5)
        pasaj = porte[i:i + n]
        z = rnd.random()
        if z < 0.55:
            tur = "ortak"
            u += pasaj; l += pasaj
        elif z < 0.75:
            tur = "alt"
            u += pasaj
            for x in pasaj:
                y = _akor_sesi(p, ad, x.bas, x.midi, -9, -3, rnd) or x.midi - 3
                l.append(kn.Nota(y if y >= lo else x.midi - 3, x.bas, x.sure, x.soz))
        elif z < 0.87:
            tur = "ust"
            l += pasaj
            for x in pasaj:
                y = _akor_sesi(p, ad, x.bas, x.midi, 3, 7, rnd) or x.midi + 3
                u.append(kn.Nota(y if y <= hi else x.midi + 3, x.bas, x.sure, x.soz))
        elif z < 0.95:
            tur = "ritim"
            u += pasaj
            for x in pasaj:
                if x.sure >= 1.0 - 1e-9:
                    h = x.sure / 2
                    y = _akor_sesi(p, ad, x.bas + h, x.midi, -7, -2, rnd) or x.midi - 2
                    l.append(kn.Nota(x.midi, x.bas, h, x.soz))
                    l.append(kn.Nota(y, x.bas + h, h, None))
                else:
                    l.append(x)
        else:
            tur = "sus"
            u += pasaj
        turler.append((tur, len(pasaj)))
        i += n
    return u, l, turler


def kayit(p, skor, notalar_q, aile, sure, rnd):
    """Bir alt partinin kaydı: kendi şarkıcısı, tınısı, tempo eğrisi ve odası. Dönen (ses, [kayıttaki başlangıç sn], kayma)."""
    olculer, notalar_tum = ks.calinan_sira(skor)
    esle, _, _, _ = ks._tempo_egrisi(p, skor, olculer, notalar_tum, rnd)
    sn, _ = kn.tempo_haritasi(p)
    sar = ks.Sarkici.rastgele(rnd, ks.tini_ad(AILELER[aile]))
    sar.kayma_cent_dk = rnd.uniform(-10, 10)
    z = rnd.random()
    kayma = (1 if rnd.random() < 0.5 else -1) if z < 0.15 else 0
    r = random.Random(sar.tohum)
    out, baslar, sesli = [], [], "a"
    ns = sorted(notalar_q, key=lambda n: n.bas)
    for j, x in enumerate(ns):
        b, d = sn(x.bas), sn(x.bas + x.sure) - sn(x.bas)
        lg = j > 0 and ns[j - 1].legato and abs(ns[j - 1].bas + ns[j - 1].sure - x.bas) < 1e-9
        gb = max(0.0, esle(b) + (0.0 if lg else max(-sar.atak_sapma_sn, min(sar.atak_sapma_sn, r.gauss(0, sar.atak_sapma_sn / 2)))))
        bosluk = 0.0 if x.legato else r.uniform(0.03, 0.08)
        gs = max(gb + 0.04, esle(b + d) - bosluk)
        baslar.append(round(gb, 4))
        if gb >= sure:
            continue
        sesli = ks._sesli_of(x.soz, sesli)
        out.append(ks.SesNota(x.midi + kayma, gb, gs, sesli, max(-20.0, min(20.0, r.gauss(0, sar.dogal_sapma_cent))), lg, x.soz is not None))
    ortam = ks.Ortam.rastgele(rnd)
    ortam.snr_db = max(ortam.snr_db, 20.0)
    x = ks.sentezle(out, sar, ks.SR, np.random.default_rng(sar.tohum), sure, egim=rnd.choice(TINILAR))
    y = ks.ortama_koy(x, ortam, np.random.default_rng(rnd.randrange(1 << 30)), ks.SR).astype(np.float32)
    return y, baslar, kayma, {"sarkici": sar.sozluk(), "ortam": ortam.sozluk()}


def ornek(kume, p, aile, sure_siniri, cikti):
    ad = AILELER[aile]
    rnd = random.Random((p.tohum or 0) * 31 + "SATB".index(aile))
    skor = kn.skor_json(p)
    sn, _ = kn.tempo_haritasi(p)
    u, l, turler = alt_partiler(p, ad, rnd)
    d = os.path.join(cikti, kume, f"{p.kimlik}-{aile}")
    os.makedirs(os.path.join(d, "ses"), exist_ok=True)
    son = max(o["son"] for o in skor["olculer"])
    sure = min(sure_siniri, son * 1.25 + 2.0)
    et = {"surum": SURUM, "kimlik": p.kimlik, "kume": kume, "parti": ad, "aile": aile, "pasajlar": turler, "sure": sure, "kayitlar": []}
    for no, ns in ((1, u), (2, l)):
        y, baslar, kayma, bilgi = kayit(p, skor, ns, aile, sure, rnd)
        ks.wav_yaz(os.path.join(d, "ses", f"alt{no}.wav"), y)
        et["kayitlar"].append({
            "no": no, "ses": f"ses/alt{no}.wav", "kayma": kayma, **bilgi,
            "notalar": [[x.midi, round(sn(x.bas), 6), round(sn(x.bas + x.sure) - sn(x.bas), 6), b] for x, b in zip(sorted(ns, key=lambda n: n.bas), baslar)],
        })
    json.dump(skor, open(os.path.join(d, "nota.json"), "w"), ensure_ascii=False)
    json.dump(et, open(os.path.join(d, "etiket.json"), "w"), ensure_ascii=False, indent=1)
    return d


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=CIKTI)
    a.add_argument("--dev", type=int, default=12)
    a.add_argument("--test", type=int, default=10)
    a.add_argument("--sure", type=float, default=40.0, help="kayıt süresi sınırı (sn)")
    a.add_argument("--aileler", default="SATB")
    g = a.parse_args()
    for kume, p in parcalar(g.dev, g.test):
        for aile in g.aileler:
            print(kume, os.path.basename(ornek(kume, p, aile, g.sure, g.cikti)), flush=True)


if __name__ == "__main__":
    main()
