#!/usr/bin/env python3
"""X5.1 (v4.1, K-050): hızlı pasaj külliyatı (teşhis; sentetik, telifsiz; dış API yok, yalnız numpy).

Her parça tek bir partidir (Soprano / Alto / Tenor / Bas sırayla), 4/4, tempo 80–176. Yavaş bağlam notaları (> 250 ms)
arasına hızlı pasajlar (nota süresi 60–250 ms) girer. Pasaj türleri:

  dizi      basamaklı koşu (sekizlik / onaltılık / triole), yön dönüşlü
  sicrama   ardışık sıçramalar (üçlü–beşli, kırık akor)
  melizma   tek heceye bağlı süslemeler (çevre notası, dönüş); hafif portamento
  legato    bağlı geçiş, belirgin portamento (kayma notanın %35–55'i)
  staccato  kesik notalar (yazılı sürenin %35–60'ı söylenir)
  tekrar    aynı perdede hızlı tekrar (her biri ünsüzle)

Hızlı notanın yazılı süresi (çalınan zamanda) 60–250 ms aralığına düşecek biçimde bölüm (1/2, 1/3, 1/4, 1/6, 1/8 çeyrek)
seçilir. Şarkıcı vibratolu ya da vibratosuz (parça sırasıyla dönüşümlü), oda/mikrofon kulliyat_ses.Ortam.

Her parça için iki kayıt: temiz.wav (hatasız) ve hatali.wav (aynı söyleyiş + eklenmiş hatalar). Hata TEK notaya eklenir
(hızlı notada birim değil nota: Scorer'ın kısa birim kuralı onu komşularıyla aynı birime katar; X5 DoD "hata kısa birime
düşecek biçimde"); türler ±100 c, ±200 c, oktav. Bağlam (yavaş) notalarına da aynı türlerde hata eklenir (genel
yakalamayla kıyas). Hatalı iki nota arasında en az 3 hatasız nota kalır (komşu 3 notada zincirleme ölçülebilsin).

Etiket <parça>/ses/etiket.json (kulliyat_ses biçimine yakın; X5 alanları ek): her notanın planlanan (ızgara) ve söylenen
başı/sonu, portamento süresi, pasaj türü, hızlı mı, merkez sapması, hata sınıfı. Dev/test ayrımı parça kimliğinin özetiyle
(kulliyat_nota.kume; parça düzeyinde ayrık). Çıktı testdata-ozel/x5 (commit edilmez).

Kullanım:
  python3 scripts/x5_kulliyat.py --dev 40 --test 30              # tam küme (ağır: ölçüm kuyruğundan)
  python3 scripts/x5_kulliyat.py --kume duman --duman 3           # duman: 3 parça (testdata-ozel/x5/duman)
"""
import argparse, json, math, os, random, sys, time
from concurrent.futures import ProcessPoolExecutor
from dataclasses import dataclass

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VARSAYILAN = os.path.join(KOK, "testdata-ozel", "x5")
SURUM = 1
SR = ks.SR
PARTILER = ["Soprano", "Alto", "Tenor", "Bas"]
PASAJLAR = ["dizi", "sicrama", "melizma", "legato", "staccato", "tekrar"]
BOLUMLER = [1 / 2, 1 / 3, 1 / 4, 1 / 6, 1 / 8]   # çeyrek başına
HIZLI_SN = 0.25
HATA_TURLERI = [("yarim", 100.0), ("yarim", -100.0), ("tam", 200.0), ("tam", -200.0), ("oktav", 0.0)]
MAJOR = [0, 2, 4, 5, 7, 9, 11]


@dataclass
class X5Nota(ks.SesNota):
    gecis: float = None   # bu notaya portamento süresi (sn); None: şarkıcınınki (kulliyat_ses davranışı)


def _perde_izi(n_ornek, notalar, sar, sr, rng):
    """kulliyat_ses._perde_izi ile aynı; tek fark portamento süresinin notadan ([X5Nota.gecis]) alınabilmesi
    (hızlı notada kayma nota boyunu aşmasın: gerçek şarkıcı hızlı geçişte kaymayı kısaltır)."""
    c = np.full(n_ornek, np.nan)
    t = np.arange(n_ornek) / sr
    onceki_c = None
    for n in notalar:
        s0, s1 = int(n.bas * sr), min(n_ornek, int(n.son * sr))
        if s1 <= s0:
            continue
        hedef = 100.0 * (n.midi - 69) + n.merkez_cent
        seg = np.full(s1 - s0, hedef)
        tt = t[s0:s1] - n.bas
        porta = getattr(n, "gecis", None)
        porta = sar.portamento_sn if porta is None else porta
        if n.legato and onceki_c is not None and porta > 0:
            k = max(1, min(s1 - s0, int(porta * sr)))
            w = 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, k))
            seg[:k] = onceki_c + (hedef - onceki_c) * w
        if sar.vibrato_cent_max > 0:
            derinlik = rng.uniform(sar.vibrato_cent_min, sar.vibrato_cent_max)
            gecikme = rng.uniform(0.15, 0.35)
            acilis = np.clip((tt - gecikme) / 0.25, 0, 1)
            hz = sar.vibrato_hz + np.cumsum(rng.normal(0, 0.002, len(tt)))
            hz = np.clip(hz, 4.5, 7.0)
            faz = 2 * np.pi * np.cumsum(hz) / sr + rng.uniform(0, 2 * np.pi)
            seg = seg + derinlik * acilis * np.sin(faz)
        c[s0:s1] = seg
        onceki_c = hedef
    gecerli = ~np.isnan(c)
    if not gecerli.any():
        return np.zeros(n_ornek)
    idx = np.where(gecerli, np.arange(n_ornek), 0)
    np.maximum.accumulate(idx, out=idx)
    c = c[idx]
    ilk = np.argmax(gecerli)
    c[:ilk] = c[ilk]
    return c + sar.kayma_cent_dk * t / 60.0


ks._perde_izi = _perde_izi  # yalnız bu süreçte (sentezle bu işlevi çağırır)


# ------------------------------------------------------------------ nota

def _dizi_perdesi(tonik, derece):
    o, d = divmod(derece, 7)
    return tonik + 12 * o + MAJOR[d]


def _bolum_sec(rnd, bpm, f):
    """Hedef süreye (60–250 ms, düzgün) en yakın bölüm; çalınan süre = bölüm × 60 / bpm × f."""
    hedef = rnd.uniform(0.065, 0.235)
    adaylar = [b for b in BOLUMLER if 0.06 <= b * 60 / bpm * f <= HIZLI_SN - 0.01]
    if not adaylar:
        adaylar = [min(BOLUMLER, key=lambda b: abs(b * 60 / bpm * f - 0.15))]
    return min(adaylar, key=lambda b: abs(b * 60 / bpm * f - hedef))


def parca_uret(tohum, kimlik, sure_hedef=30.0):
    rnd = random.Random(tohum)
    parti = PARTILER[tohum % 4]
    vibrato = (tohum // 4) % 2 == 0
    bpm = rnd.randint(80, 176)
    f = rnd.uniform(0.97, 1.03)                       # genel tempo çarpanı (çalınan / yazılı)
    lo, hi = kn.ARALIK[parti]
    lo, hi = lo + 2, hi - 2
    tonik = rnd.randrange(lo, lo + 12)
    # derece aralığı (tonikten)
    dmin = min(d for d in range(-14, 30) if _dizi_perdesi(tonik, d) >= lo)
    dmax = max(d for d in range(-14, 30) if _dizi_perdesi(tonik, d) <= hi)
    derece = rnd.randint(dmin + 2, dmax - 2)
    notalar, q = [], 1.0   # ilk vuruş boş (giriş)
    pasajlar = []          # (tür, ilk nota sırası, son nota sırası + 1, bölüm)
    sira = list(PASAJLAR)
    rnd.shuffle(sira)
    pi = 0
    hece = lambda: rnd.choice(kn.HECELER)  # noqa: E731

    def adim(d, yon, buyukluk=1):
        y = d + yon * buyukluk
        if y < dmin or y > dmax:
            yon = -yon
            y = d + yon * buyukluk
        return max(dmin, min(dmax, y)), yon

    while q * 60 / bpm * f < sure_hedef:
        # yavaş bağlam: 2–5 nota (çeyrek, nokta çeyrek, ikilik)
        for _ in range(rnd.randint(2, 5)):
            s = rnd.choice([1.0, 1.0, 1.5, 2.0])
            derece, _y = adim(derece, rnd.choice([1, -1]), rnd.choice([1, 1, 2]))
            notalar.append(kn.Nota(_dizi_perdesi(tonik, derece), q, s, hece()))
            q += s
        # hızlı pasaj
        tur = sira[pi % len(sira)]
        pi += 1
        b = _bolum_sec(rnd, bpm, f)
        vurus = rnd.randint(1, 3) if b >= 1 / 4 else rnd.randint(1, 2)
        n = max(3, int(round(vurus / b)))
        if tur in ("melizma", "legato"):
            n = min(n, 12)
        ilk = len(notalar)
        yon = rnd.choice([1, -1])
        tekrar_perde = derece
        for k in range(n):
            if tur == "dizi":
                if k > 0:
                    if rnd.random() < 0.12:
                        yon = -yon
                    derece, yon = adim(derece, yon)
            elif tur == "sicrama":
                if k > 0:
                    derece, yon = adim(derece, yon, rnd.choice([2, 2, 3, 4]))
                    if rnd.random() < 0.6:
                        yon = -yon
            elif tur == "melizma":
                desen = [0, 1, 0, -1, 0, 1, 2, 1, 0, -1, -2, -1]
                if k > 0:
                    derece = max(dmin, min(dmax, derece + (desen[k % len(desen)] - desen[(k - 1) % len(desen)])))
            elif tur == "legato":
                if k > 0:
                    derece, yon = adim(derece, yon, rnd.choice([1, 1, 2]))
            elif tur == "staccato":
                if k > 0:
                    derece, yon = adim(derece, yon, rnd.choice([0, 1, 1, 2]))
            elif tur == "tekrar":
                if k > 0 and k % rnd.choice([3, 4]) == 0:
                    tekrar_perde, yon = adim(tekrar_perde, yon, rnd.choice([1, 2]))
                derece = tekrar_perde
            soz = hece() if (tur not in ("melizma", "legato") or k == 0) else None
            legato = tur in ("melizma", "legato") and k < n - 1
            notalar.append(kn.Nota(_dizi_perdesi(tonik, derece), q, b, soz, legato))
            q += b
        pasajlar.append((tur, ilk, len(notalar), b))
    # son: uzun nota ve ölçü tamamlama
    notalar.append(kn.Nota(_dizi_perdesi(tonik, derece), q, 2.0, hece()))
    q += 2.0
    olcu_say = int(math.ceil(q / 4.0 - 1e-9))
    p = kn.Parca(kimlik, f"X5 hızlı pasaj {kimlik}", "sentetik", "x5", [kn.Parti("P1", parti, parti, notalar)],
                 [kn.Olcu(4.0) for _ in range(olcu_say)], tempolar=[(0.0, float(bpm), None)], dizilis=parti, tohum=tohum)
    return p, pasajlar, {"bpm": bpm, "tempo_carpani": round(f, 4), "vibrato": vibrato, "tonik": tonik}


# ------------------------------------------------------------------ performans

def performans(p, pasajlar, meta, tohum):
    rnd = random.Random(tohum * 31 + 7)
    skor = kn.skor_json(p)
    f = meta["tempo_carpani"]
    parti = p.partiler[0]
    sar = ks.Sarkici.rastgele(rnd, ks.tini_ad(parti.ad))
    if not meta["vibrato"]:
        sar.vibrato_cent_min = sar.vibrato_cent_max = 0.0
    sar.kayma_cent_dk *= 0.5
    ortam = ks.Ortam.rastgele(rnd)
    ns = skor["partiler"][0]["notalar"]   # [midi, bas sn, süre sn, ölçü, grup, (söz), (legato)]
    tur_of = {}
    for tur, a, b, bol in pasajlar:
        for i in range(a, b):
            tur_of[i] = (tur, a, b, bol)
    son_yazili = max(n[1] + n[2] for n in ns)

    def esle(x):
        return x * f

    plan = [(esle(n[1]), esle(n[1] + n[2])) for n in ns]
    # Hatalar: hızlı notaların ~1/5'i, bağlam notalarının ~1/5'i; iki hata arasında ≥ 3 hatasız nota; ilk/son nota hariç
    hizli = [i for i in range(len(ns)) if plan[i][1] - plan[i][0] < HIZLI_SN]
    yavas = [i for i in range(1, len(ns) - 1) if i not in set(hizli)]
    adaylar = [i for i in hizli if 0 < i < len(ns) - 1]
    rnd.shuffle(adaylar)
    rnd.shuffle(yavas)
    hatalar, dolu = {}, set()
    ti = 0

    def ekle(i):
        nonlocal ti
        if any(j in dolu for j in range(i - 3, i + 4)):
            return False
        tur, c = HATA_TURLERI[ti % len(HATA_TURLERI)]
        ti += 1
        midi = ns[i][0]
        if tur == "oktav":
            c = -1200.0 if midi >= 60 else 1200.0
        hatalar[i] = (f"{tur}:{int(c):+d}", c)
        dolu.add(i)
        return True
    for i in adaylar[: max(1, len(hizli) // 4)]:
        ekle(i)
    k = 0
    for i in yavas:
        if k >= max(1, len(yavas) // 5):
            break
        k += ekle(i)

    def notalari(hata):
        r = random.Random(sar.tohum)
        out, et = [], []
        sesli = "a"
        for j, n in enumerate(ns):
            midi, b, d = n[0], n[1], n[2]
            soz = n[5] if len(n) > 5 else None
            lg_bu = len(n) > 6 and n[6] == 1
            onceki_lg = j > 0 and len(ns[j - 1]) > 6 and ns[j - 1][6] == 1
            pb, ps = plan[j]
            dur = ps - pb
            tur, a, bb, bol = tur_of.get(j, ("baglam", None, None, None))
            if lg_bu and j + 1 < len(ns):
                bosluk = 0.0
            elif tur == "staccato":
                bosluk = dur * r.uniform(0.40, 0.65)
            elif tur == "baglam":
                bosluk = r.uniform(0.03, 0.08)
            elif tur == "tekrar":
                bosluk = min(dur * 0.3, r.uniform(0.015, 0.035))
            else:
                bosluk = min(dur * 0.25, r.uniform(0.008, 0.025))
            # nota başı sapması: hızlı notada süreyle orantılı (gerçek şarkıcı koşuda ızgaraya yakın kalır)
            if onceki_lg:
                sapma = 0.0
            elif dur < HIZLI_SN:
                sapma = max(-0.2 * dur, min(0.2 * dur, r.gauss(0, 0.08 * dur)))
            else:
                lim = min(sar.atak_sapma_sn, 0.06)
                sapma = max(-lim, min(lim, r.gauss(0, lim / 2)))
            gb = max(0.0, pb + sapma)
            gs = max(gb + 0.035, ps - bosluk)
            if j + 1 < len(ns) and not lg_bu:
                gs = min(gs, plan[j + 1][0] - 0.005)
            gs = max(gb + 0.02, gs)
            gecis = None
            if onceki_lg:
                gecis = (gs - gb) * (r.uniform(0.35, 0.55) if tur == "legato" else r.uniform(0.12, 0.25))
            dogal = max(-15.0, min(15.0, r.gauss(0, sar.dogal_sapma_cent)))
            h = hata.get(j) if hata else None
            hc = h[1] if h else 0.0
            sesli = ks._sesli_of(soz, sesli)
            out.append(X5Nota(midi, gb, gs, sesli, dogal + hc, onceki_lg, soz is not None, gecis=gecis))
            kayma = sar.kayma_cent_dk * (gb + gs) / 2 / 60.0
            et.append({"i": j, "midi": midi, "olcu": n[3], "yazili_bas": round(b, 4), "yazili_sure": round(d, 4),
                       "plan_bas": round(pb, 4), "plan_son": round(ps, 4), "plan_sure": round(ps - pb, 4),
                       "bas": round(gb, 4), "son": round(gs, 4), "gecis": round(gecis, 4) if gecis else 0.0,
                       "dogal_cent": round(dogal, 2), "kayma_cent": round(kayma, 2), "hata_cent": hc,
                       "merkez_cent": round(dogal + kayma + hc, 2), "hata": h[0] if h else None,
                       "pasaj": tur, "pasaj_bas": a, "pasaj_son": bb, "bolum": bol, "hizli": (ps - pb) < HIZLI_SN,
                       "legato": onceki_lg, "kisa": (gs - gb) < 0.12})
        return out, et

    temiz_n, et_temiz = notalari(None)
    hatali_n, et_hatali = notalari(hatalar)
    # etiket: söyleyiş aynı (aynı tohum); hata alanları hatalı sürümden
    for e, h in zip(et_temiz, et_hatali):
        e["hata"], e["hata_cent"], e["merkez_hatali"] = h["hata"], h["hata_cent"], h["merkez_cent"]
        e["merkez_cent"] = e["merkez_cent"]
    toplam = max(n.son for n in temiz_n) + 1.0
    olculer = [{"etiket": o["etiket"], "plan_bas": round(esle(o["bas"]), 4), "plan_son": round(esle(o["son"]), 4), "yazili_olcu": i + 1}
               for i, o in enumerate(skor["olculer"])]
    harita = [[round(x, 3), round(esle(x), 4)] for x in np.arange(0.0, son_yazili + 2.0, 0.25)]
    etiket = {"surum": SURUM, "parca": p.kimlik, "parti": "P1", "parti_ad": parti.ad, "tohum": tohum, "sr": SR, "sure": round(toplam, 3),
              "bpm": meta["bpm"], "tempo_carpani": f, "vibrato": meta["vibrato"], "sarkici": sar.sozluk(), "ortam": ortam.sozluk(),
              "olculer": olculer, "tempo_haritasi": harita,
              "pasajlar": [{"tur": t, "bas": a, "son": b, "bolum": round(bol, 4), "nota_sn": round(bol * 60 / meta["bpm"] * f, 4)} for t, a, b, bol in pasajlar],
              "notalar": et_temiz}
    ses = {}
    for ad, nl in (("temiz", temiz_n), ("hatali", hatali_n)):
        x = ks.sentezle(nl, sar, SR, np.random.default_rng(sar.tohum), toplam)
        ses[ad] = ks.ortama_koy(x, ortam, np.random.default_rng(tohum + 7), SR).astype(np.float32)
    return skor, etiket, ses


def _yaz_json(yol, o):
    with open(yol, "w", encoding="utf-8") as fh:
        json.dump(o, fh, ensure_ascii=False, separators=(",", ":"))
        fh.write("\n")


def _parca(is_):
    tohum, kimlik, kume, cikti = is_
    t0 = time.time()
    p, pasajlar, meta = parca_uret(tohum, kimlik)
    skor, etiket, ses = performans(p, pasajlar, meta, tohum)
    d = os.path.join(cikti, kume, kimlik)
    sd = os.path.join(d, "ses")
    os.makedirs(sd, exist_ok=True)
    _yaz_json(os.path.join(d, "nota.json"), skor)
    for ad, x in ses.items():
        ks.wav_yaz(os.path.join(sd, ad + ".wav"), x, SR)
    _yaz_json(os.path.join(sd, "etiket.json"), etiket)
    nl = etiket["notalar"]
    return {"kimlik": kimlik, "kume": kume, "parti": etiket["parti_ad"], "bpm": meta["bpm"], "vibrato": meta["vibrato"],
            "nota": len(nl), "hizli": sum(e["hizli"] for e in nl), "hata": sum(1 for e in nl if e["hata"]),
            "hizli_hata": sum(1 for e in nl if e["hata"] and e["hizli"]), "sure_sn": etiket["sure"], "uretim_sn": round(time.time() - t0, 2)}


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=VARSAYILAN)
    a.add_argument("--dev", type=int, default=40, help="dev kümesi parça sayısı")
    a.add_argument("--test", type=int, default=30, help="test kümesi parça sayısı")
    a.add_argument("--kume", default="hepsi", choices=["dev", "test", "hepsi", "duman"])
    a.add_argument("--duman", type=int, default=3, help="--kume duman: parça sayısı (dev/test ayrımı yok; ayrı tohum aralığı)")
    a.add_argument("--tohum", type=int, default=5050)
    a.add_argument("--is", dest="is_sayisi", type=int, default=2)
    g = a.parse_args()
    isler = []
    if g.kume == "duman":
        for i in range(g.duman):
            t = 900_000 + g.tohum + i
            isler.append((t, f"x5d-{t:07d}", "duman", g.cikti))
    else:
        istenen = {"dev": g.dev if g.kume in ("dev", "hepsi") else 0, "test": g.test if g.kume in ("test", "hepsi") else 0}
        sayi = {"dev": 0, "test": 0}
        i = 0
        while sayi["dev"] < istenen["dev"] or sayi["test"] < istenen["test"]:
            t = g.tohum + i
            kimlik = f"x5-{t:06d}"
            k = kn.kume(kimlik)   # parça kimliğinin özeti: dev/test parça düzeyinde ayrık
            if sayi[k] < istenen[k]:
                isler.append((t, kimlik, k, g.cikti))
                sayi[k] += 1
            i += 1
    t0 = time.time()
    if g.is_sayisi > 1 and len(isler) > 1:
        with ProcessPoolExecutor(g.is_sayisi) as h:
            sonuc = list(h.map(_parca, isler))
    else:
        sonuc = [_parca(x) for x in isler]
    os.makedirs(g.cikti, exist_ok=True)
    for kume in sorted({s["kume"] for s in sonuc}):
        ss = [s for s in sonuc if s["kume"] == kume]
        _yaz_json(os.path.join(g.cikti, kume, "manifest.json"), {"surum": SURUM, "taban_tohum": g.tohum, "kume": kume, "parcalar": ss,
                  "sayilar": {k: sum(s[k] for s in ss) for k in ("nota", "hizli", "hata", "hizli_hata")}})
        print(f"x5 {kume}: {len(ss)} parça, " + ", ".join(f"{k} {sum(s[k] for s in ss)}" for k in ("nota", "hizli", "hata", "hizli_hata")))
    print(f"süre {time.time() - t0:.1f} sn")


if __name__ == "__main__":
    main()
