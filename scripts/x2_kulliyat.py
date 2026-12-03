#!/usr/bin/env python3
"""EK3 X2.5: dış ve alakasız ses külliyatı (sentetik, telifsiz; dış API yok, yalnız numpy).

Var olan test külliyatının (kulliyat_uret.py) sesli parçalarına, koristin kaydıyla aynı odada ve aynı telefon
mikrofonundan geçen yabancı sesler eklenir. Yabancı kaynaklar kulliyat_ses'in kaynak-süzgeç sentezleyicisiyle
üretilir:

- konuşma: hece hecelik (0,12–0,28 sn) süzülen perde, ünlü formantları, ünsüz gürültüsü, cümle sonu düşüşü, duraklar;
- TV: konuşma + müzik (eşlik sentezi) + bant sınırı (300–5000 Hz);
- başka şarkıcı, farklı melodi: rastgele bir ton ve aralıkta, korist partisinin notalarından bağımsız ezgi; farklı tını;
- aynı partiyi söyleyen ikinci şarkıcı: aynı notalar, ±60 ms zaman sapması, farklı tını, uzak;
- bağırma: 1–3 kez 0,3–0,7 sn, korist düzeyinin +6…+12 dB üstünde.

Yabancı kaynak koristten uzaktadır: aynı oda tepkisi (RT60) ama doğrudan/yankı oranı (DRR) korist ortamından
6–12 dB düşük. Senaryolar (her parça, <parça>/ses/x2/):

  sus_konusma, sus_tv, sus_sarkici, sus_ayni    korist hiç söylemiyor; yalnız yabancı ses + oda gürültüsü (M-X2.1)
  melodi_0, melodi_5, melodi_10                 temiz korist + farklı melodi (SNR 0/5/10 dB) (M-X2.2)
  melodi_hatali_5, konusma_hatali_5             hatalı korist + yabancı ses (5 dB) (M-X2.4)
  bagirma, bagirma_hatali                       temiz/hatalı korist + bağırma (M-X2.3)
  konusma_5                                     temiz korist + konuşma (5 dB, TV/konuşma açıkken söyleme)
  tanima                                        X2.2 "ses tanıma": aynı korist, aynı oda, 4 sn rahat ünlü (iki nota)

Etiket: <parça>/ses/x2/x2.json: senaryo başına yabancı kaynak türü, düzeyi, yabancı sesin etkin olduğu aralıklar
(bağırma aralıkları dahil). Ses dosyaları testdata-ozel altında kalır (commit edilmez).

Kullanım (ağır: ölçüm kuyruğundan):
  python3 scripts/x2_kulliyat.py [--kulliyat testdata-ozel/kulliyat] [--kume dev|test|hepsi] [--en-cok N] [--is 2]
"""
import argparse, json, math, os, random, sys, wave
from concurrent.futures import ProcessPoolExecutor

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_ses as ks  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VARSAYILAN = os.path.join(KOK, "testdata-ozel", "kulliyat")
SURUM = 1
SR = ks.SR


def wav_oku(yol):
    with wave.open(yol, "rb") as w:
        assert w.getnchannels() == 1 and w.getsampwidth() == 2
        return np.frombuffer(w.readframes(w.getnframes()), dtype="<i2").astype(np.float64) / 32768.0, w.getframerate()


# ------------------------------------------------------------------ yabancı kaynaklar

def konusma(rnd, sure, kadin=None, sr=SR):
    """Konuşma benzeri ses: heceler (perde süzülür, ünlüler değişir), cümleler arasında duraklar."""
    kadin = rnd.random() < 0.5 if kadin is None else kadin
    taban = rnd.uniform(57, 64) if kadin else rnd.uniform(45, 52)   # ≈ 110–165 Hz / 200–330 Hz bölgesi
    sar = ks.Sarkici("soprano" if kadin else "tenor", vibrato_hz=5.0, vibrato_cent_min=0.0, vibrato_cent_max=0.0,
                     portamento_sn=rnd.uniform(0.05, 0.09), nefes=rnd.uniform(0.02, 0.05), unsuz=rnd.uniform(0.2, 0.4),
                     tohum=rnd.randrange(1 << 30))
    notalar, t, araliklar = [], rnd.uniform(0.0, 0.8), []
    while t < sure - 0.3:
        cumle = rnd.uniform(1.0, 3.5)
        bas, son = t, min(sure - 0.2, t + cumle)
        while t < son:
            d = rnd.uniform(0.12, 0.28)
            ilerleme = (t - bas) / max(cumle, 1e-6)
            m = taban + rnd.gauss(0, 1.6) - 2.5 * ilerleme          # cümle boyunca düşüş
            notalar.append(ks.SesNota(int(round(m)), t, t + d * rnd.uniform(0.7, 0.95), rnd.choice(ks.SESLI),
                                      (m - round(m)) * 100 + rnd.uniform(-60, 60), legato=rnd.random() < 0.5, unsuz=rnd.random() < 0.6))
            t += d
        araliklar.append((round(bas, 3), round(t, 3)))
        t += rnd.uniform(0.25, 0.9)
    return ks.sentezle(notalar, sar, sr, np.random.default_rng(sar.tohum), sure, egim=1.0), araliklar


def bant(x, f0, f1, sr=SR):
    L = ks._L(len(x))
    X = np.fft.rfft(x, L)
    f = np.fft.rfftfreq(L, 1 / sr)
    return np.fft.irfft(X * ((f >= f0) & (f <= f1)), L)[: len(x)]


def tv(rnd, sure, sr=SR):
    s, araliklar = konusma(rnd, sure, sr=sr)
    kok = rnd.randrange(48, 60)
    akor = [0, 4, 7] if rnd.random() < 0.5 else [0, 3, 7]
    notalar, t = [], 0.0
    while t < sure:
        d = rnd.choice([0.5, 1.0, 2.0])
        k = kok + rnd.choice([0, 5, 7, -3])
        for a in akor:
            notalar.append(ks.SesNota(k + a, t, t + d))
        t += d
    muzik = ks.eslik_sentezle(notalar, sr, sure)
    y = s + 0.5 * muzik * (np.std(s) / (np.std(muzik) + 1e-12))
    return bant(y, 300, 5000, sr), [(0.0, round(sure, 3))]


def farkli_melodi(rnd, sure, sr=SR):
    """Koristin partisinden bağımsız, rastgele tonda bir ezgi (komşu başka bir şarkı çalışıyor)."""
    tini = rnd.choice(list(ks.TINI))
    alt = {"bas": 43, "tenor": 48, "alto": 53, "soprano": 60}[tini]
    dizi = [0, 2, 4, 5, 7, 9, 11, 12, 14, 16]
    kok = alt + rnd.randrange(0, 5)
    notalar, t, i = [], rnd.uniform(0, 0.5), rnd.randrange(0, 5)
    while t < sure - 0.3:
        d = rnd.choice([0.3, 0.45, 0.6, 0.9, 1.2])
        i = max(0, min(len(dizi) - 1, i + rnd.choice([-2, -1, -1, 0, 1, 1, 2])))
        notalar.append(ks.SesNota(kok + dizi[i], t, t + d * 0.92, rnd.choice("aeiou"), rnd.gauss(0, 8), unsuz=rnd.random() < 0.3))
        t += d
        if rnd.random() < 0.08:
            t += rnd.uniform(0.3, 1.0)
    sar = ks.Sarkici.rastgele(rnd, tini)
    return ks.sentezle(notalar, sar, sr, np.random.default_rng(sar.tohum), sure), [(round(notalar[0].bas, 3), round(notalar[-1].son, 3))]


def ayni_parti(rnd, etiket, tini, sure, sr=SR):
    """Aynı partiyi söyleyen ikinci şarkıcı: aynı notalar, kendi zaman sapması ve tınısı."""
    sar = ks.Sarkici.rastgele(rnd, tini)
    notalar = []
    for e in etiket["notalar"]:
        j = rnd.uniform(-0.06, 0.06)
        notalar.append(ks.SesNota(e["midi"], max(0.0, e["bas"] + j), max(e["bas"] + j + 0.05, e["son"] + j), "a", rnd.gauss(0, 10)))
    return ks.sentezle(notalar, sar, sr, np.random.default_rng(sar.tohum), sure), [(round(notalar[0].bas, 3), round(notalar[-1].son, 3))] if notalar else []


def bagirma(rnd, sure, sr=SR):
    n = rnd.randint(1, 3)
    notalar, araliklar = [], []
    yerler = sorted(rnd.uniform(1.0, max(1.5, sure - 1.0)) for _ in range(n))
    for t in yerler:
        d = rnd.uniform(0.3, 0.7)
        notalar.append(ks.SesNota(rnd.randrange(57, 70), t, t + d, rnd.choice("aeo"), rnd.uniform(-50, 50), unsuz=True))
        araliklar.append((round(t - 0.05, 3), round(t + d + 0.05, 3)))
    sar = ks.Sarkici("tenor", vibrato_hz=6.0, vibrato_cent_min=0.0, vibrato_cent_max=30.0, portamento_sn=0.12, nefes=0.08,
                     unsuz=0.5, tohum=rnd.randrange(1 << 30))
    return ks.sentezle(notalar, sar, sr, np.random.default_rng(sar.tohum), sure, egim=0.6), araliklar


# ------------------------------------------------------------------ oda ve karışım

def uzaktan(x, ortam, rnd, sr=SR):
    """Yabancı kaynak koristle aynı odada ama uzakta: aynı RT60, DRR 6–12 dB düşük; aynı telefon mikrofonu."""
    drr = ortam.drr_db - rnd.uniform(6, 12)
    y = ks._evrisim(x, ks.oda_tepkisi(ortam.rt60, sr, np.random.default_rng(rnd.randrange(1 << 30)), drr))
    return ks.mikrofon(y, ortam, sr)


def karistir(korist, yabanci, snr_db, ref_guc, sr=SR):
    """[yabanci], koristin etkin gücüne ([ref_guc]) göre [snr_db] olacak düzeyde eklenir (SNR = korist / yabancı)."""
    g = ks._aktif_guc(yabanci, sr) or 1e-12
    y = yabanci * math.sqrt(ref_guc / g / 10 ** (snr_db / 10))
    n = min(len(korist), len(y))
    out = korist.copy()
    out[:n] += y[:n]
    return out


def taban_gurultu(n, guc, snr_db, rng, sr=SR):
    L = ks._L(n)
    G = np.fft.rfft(rng.normal(0, 1, L))
    fr = np.fft.rfftfreq(L, 1 / sr)
    g = np.fft.irfft(G / np.sqrt(np.maximum(fr, 20.0)), L)[:n]
    return g * math.sqrt(guc / 10 ** (snr_db / 10) / (np.mean(g ** 2) + 1e-20))


def tanima(et, ortam, ref, rnd, sr=SR):
    """X2.2 ses tanıma adımı: koristin kendisi (etiketteki şarkıcı) partisinin ortanca perdesinde 4 sn rahat ünlü
    söyler; aynı oda ve mikrofon. Düzey, koristin şarkıdaki etkin gücüne göre −3…+1 dB (tanıma adımında biraz farklı
    yüksellikte söylenir)."""
    sar = ks.Sarkici(**et["sarkici"])
    perdeler = sorted(e["midi"] for e in et["notalar"]) or [60]
    m = perdeler[len(perdeler) // 2]
    notalar = [ks.SesNota(m, 0.3, 2.2, "a", rnd.gauss(0, 6)), ks.SesNota(m + rnd.choice([-2, 2, 3]), 2.4, 4.3, "o", rnd.gauss(0, 6))]
    x = ks.sentezle(notalar, sar, sr, np.random.default_rng(sar.tohum + 5), 4.6)
    y = ks._evrisim(x, ks.oda_tepkisi(ortam.rt60, sr, np.random.default_rng(rnd.randrange(1 << 30)), ortam.drr_db))
    y = ks.gurultu_ekle(y, ortam.snr_db, np.random.default_rng(rnd.randrange(1 << 30)), sr)
    y = ks.mikrofon(y, ortam, sr)
    return y * math.sqrt(ref * 10 ** (rnd.uniform(-3, 1) / 10) / (ks._aktif_guc(y, sr) or 1e-12))


def _parca(is_):
    d, kume = is_
    sd = os.path.join(d, "ses")
    et = json.load(open(os.path.join(sd, "etiket.json"), encoding="utf-8"))
    temiz, sr = wav_oku(os.path.join(sd, "temiz.wav"))
    hatali, _ = wav_oku(os.path.join(sd, "hatali.wav"))
    rnd = random.Random(et["tohum"] * 7919 + 17)
    o = et["ortam"]
    ortam = ks.Ortam(**{k: o[k] for k in ("rt60", "snr_db", "arkaplan_db", "drr_db", "mik_hp", "mik_lp", "mik_tepe_hz", "mik_tepe_db")})
    sure = len(temiz) / sr
    ref = ks._aktif_guc(temiz, sr)
    tini = ks.tini_ad(et["parti_ad"])
    xd = os.path.join(sd, "x2")
    os.makedirs(xd, exist_ok=True)
    kaynak = {}
    for ad, fn in (("konusma", lambda: konusma(rnd, sure, sr=sr)), ("tv", lambda: tv(rnd, sure, sr)),
                   ("sarkici", lambda: farkli_melodi(rnd, sure, sr)), ("ayni", lambda: ayni_parti(rnd, et, tini, sure, sr)),
                   ("bagirma", lambda: bagirma(rnd, sure, sr))):
        x, araliklar = fn()
        kaynak[ad] = (uzaktan(x, ortam, rnd, sr) if ad != "bagirma" else ks.mikrofon(x, ortam, sr), araliklar)
    gurultu = taban_gurultu(len(temiz), ref, ortam.snr_db, np.random.default_rng(et["tohum"] + 99), sr)
    senaryolar = {}

    def yaz(ad, x, tur, snr, araliklar):
        y = x * (0.5 / (np.max(np.abs(x)) or 1.0)) if np.max(np.abs(x)) > 0.5 else x
        ks.wav_yaz(os.path.join(xd, ad + ".wav"), y, sr)
        senaryolar[ad] = {"yabanci": tur, "snr_db": snr, "araliklar": araliklar, "korist": "yok" if ad.startswith("sus_") else ("hatali" if "hatali" in ad else "temiz")}

    # Korist susuyor: yabancı ses, koristin olağan düzeyinin 3 ya da 10 dB altında (yakın TV ve uzaktaki konuşma)
    for ad, k, snr in (("sus_konusma", "konusma", 10.0), ("sus_tv", "tv", 3.0), ("sus_sarkici", "sarkici", 6.0), ("sus_ayni", "ayni", 6.0)):
        yaz(ad, karistir(gurultu, kaynak[k][0], snr, ref, sr), k, snr, kaynak[k][1])
    for snr in (0, 5, 10):
        yaz(f"melodi_{snr}", karistir(temiz, kaynak["sarkici"][0], float(snr), ref, sr), "sarkici", float(snr), kaynak["sarkici"][1])
    yaz("melodi_hatali_5", karistir(hatali, kaynak["sarkici"][0], 5.0, ref, sr), "sarkici", 5.0, kaynak["sarkici"][1])
    yaz("konusma_5", karistir(temiz, kaynak["konusma"][0], 5.0, ref, sr), "konusma", 5.0, kaynak["konusma"][1])
    yaz("konusma_hatali_5", karistir(hatali, kaynak["konusma"][0], 5.0, ref, sr), "konusma", 5.0, kaynak["konusma"][1])
    b_snr = -rnd.uniform(6, 12)
    yaz("bagirma", karistir(temiz, kaynak["bagirma"][0], b_snr, ref, sr), "bagirma", round(b_snr, 2), kaynak["bagirma"][1])
    yaz("bagirma_hatali", karistir(hatali, kaynak["bagirma"][0], b_snr, ref, sr), "bagirma", round(b_snr, 2), kaynak["bagirma"][1])
    ks.wav_yaz(os.path.join(xd, "tanima.wav"), tanima(et, ortam, ref, rnd, sr), sr)
    with open(os.path.join(xd, "x2.json"), "w", encoding="utf-8") as f:
        json.dump({"surum": SURUM, "parca": et["parca"], "kume": kume, "sr": sr, "senaryolar": senaryolar}, f, ensure_ascii=False)
    return et["parca"]


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--kulliyat", default=VARSAYILAN)
    a.add_argument("--kume", default="hepsi", choices=["dev", "test", "hepsi"])
    a.add_argument("--en-cok", type=int, default=0, help="küme başına en çok parça (0: hepsi)")
    a.add_argument("--is", dest="is_sayisi", type=int, default=2)
    g = a.parse_args()
    isler = []
    for kume in (["dev", "test"] if g.kume == "hepsi" else [g.kume]):
        kd = os.path.join(g.kulliyat, kume)
        if not os.path.isdir(kd):
            continue
        parcalar = sorted(p for p in os.listdir(kd) if os.path.exists(os.path.join(kd, p, "ses", "temiz.wav")))
        if g.en_cok:
            parcalar = parcalar[: g.en_cok]
        isler += [(os.path.join(kd, p), kume) for p in parcalar]
    if g.is_sayisi > 1:
        with ProcessPoolExecutor(g.is_sayisi) as h:
            sonuc = list(h.map(_parca, isler))
    else:
        sonuc = [_parca(i) for i in isler]
    print(f"x2 külliyatı: {len(sonuc)} parça")


if __name__ == "__main__":
    main()
