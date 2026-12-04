#!/usr/bin/env python3
"""Görev 7 Ek 1 §2.2 (3, 4): sentetik şarkı sesi, ortam ve hata ekleme. Dış API yok; yalnız numpy.

Ses kaynağı-süzgeç modeliyle üretilir: harmonik kaynak (eğimli tayf, nefes gürültüsü) × ünlü formantları
(partiye göre ölçekli: bas, tenor, alto, soprano). Gerçekçi bozulmalar: değişken vibrato, portamento, nota başı
sapması, akort kayması, doğal tonlama sapması, ünsüz gürültüsü. Ortam: oda yankısı (RT60), gürültü (SNR),
telefon mikrofonu eğrisi; "arka planlı referans kaydı" için öbür partiler karıştırılır.

Etiketler (doğru cevap) üretimden gelir: her notanın gerçek başlangıcı, planlanan başlangıcı (tempo haritası),
gerçek merkez perdesi (doğal sapma + kayma + eklenen hata) ve hata sınıfı.
"""
import math, random
from dataclasses import dataclass, field

import numpy as np

import kulliyat_nota as kn

SR = 22050
# Erkek sesi için ünlü formantları (Hz) ve bant genişlikleri; kadın seslerinde ölçeklenir
FORMANT = {
    "a": [(730, 90), (1090, 110), (2440, 160)], "e": [(530, 70), (1840, 100), (2480, 160)],
    "i": [(290, 50), (2250, 100), (2900, 170)], "ı": [(360, 60), (1520, 90), (2500, 160)],
    "o": [(500, 70), (850, 90), (2400, 160)], "ö": [(420, 60), (1400, 90), (2300, 160)],
    "u": [(330, 50), (870, 80), (2250, 150)], "ü": [(300, 50), (1650, 90), (2200, 150)],
}
TINI = {"bas": 0.92, "tenor": 1.0, "alto": 1.13, "soprano": 1.22}
SESLI = "aeıioöuü"


def tini_ad(parti_ad):
    a = parti_ad.lower()
    return "bas" if a.startswith("bas") else "tenor" if a.startswith("tenor") else "alto" if a.startswith("alto") else "soprano"


@dataclass
class SesNota:
    midi: int
    bas: float
    son: float
    sesli: str = "a"
    merkez_cent: float = 0.0   # yazılı perdeden sapma (doğal + hata); kayma ayrıca eklenir
    legato: bool = False       # önceki notadan kesintisiz geçiş (portamento)
    unsuz: bool = False        # nota başında ünsüz gürültüsü


@dataclass
class Sarkici:
    tini: str
    vibrato_hz: float = 0.0
    vibrato_cent_min: float = 0.0
    vibrato_cent_max: float = 0.0
    portamento_sn: float = 0.0
    atak_sapma_sn: float = 0.0
    kayma_cent_dk: float = 0.0
    dogal_sapma_cent: float = 0.0
    nefes: float = 0.0
    unsuz: float = 0.0
    tohum: int = 0

    @staticmethod
    def duz(tini):
        """Bozulmasız ses (testler için): vibrato, kayma, gürültü yok."""
        return Sarkici(tini, vibrato_cent_min=0.0, vibrato_cent_max=0.0)

    @staticmethod
    def rastgele(rnd, tini):
        v0 = rnd.uniform(15, 60)
        return Sarkici(tini, vibrato_hz=rnd.uniform(4.5, 7.0), vibrato_cent_min=v0, vibrato_cent_max=rnd.uniform(v0, 80),
                       portamento_sn=rnd.uniform(0.040, 0.200), atak_sapma_sn=rnd.uniform(0.0, 0.120),
                       kayma_cent_dk=rnd.uniform(0, 30) * rnd.choice([1, -1]), dogal_sapma_cent=rnd.uniform(3, 10),
                       nefes=rnd.uniform(0.005, 0.04), unsuz=rnd.uniform(0.02, 0.12), tohum=rnd.randrange(1 << 30))

    def sozluk(self):
        return {k: (round(v, 4) if isinstance(v, float) else v) for k, v in self.__dict__.items()}


@dataclass
class Ortam:
    rt60: float
    snr_db: float
    arkaplan_db: float
    drr_db: float
    mik_hp: float
    mik_lp: float
    mik_tepe_hz: float
    mik_tepe_db: float

    @staticmethod
    def rastgele(rnd):
        return Ortam(rt60=rnd.uniform(0.2, 1.2), snr_db=rnd.uniform(10, 40), arkaplan_db=rnd.uniform(-20, -3),
                     drr_db=rnd.uniform(-3, 6), mik_hp=rnd.uniform(120, 300), mik_lp=rnd.uniform(6500, 9000),
                     mik_tepe_hz=rnd.uniform(2000, 4000), mik_tepe_db=rnd.uniform(2, 6))

    def sozluk(self):
        return {k: round(v, 3) for k, v in self.__dict__.items()}


# ------------------------------------------------------------------ sentez

def _L(n):
    """FFT boyu: n'den büyük ilk 2'nin kuvveti (asal çarpanlı uzunlukta FFT çok yavaş)."""
    return 1 << (int(n) - 1).bit_length()

def _zarf(n_ornek, notalar, sr, atak=0.04, birakma=0.05):
    a = np.zeros(n_ornek)
    for i, n in enumerate(notalar):
        s0, s1 = int(n.bas * sr), min(n_ornek, int(n.son * sr))
        if s1 <= s0:
            continue
        L = s1 - s0
        e = np.ones(L)
        ka = 0 if n.legato else min(L // 2, int(atak * sr))
        kb = min(L // 2, int(birakma * sr))
        if i + 1 < len(notalar) and notalar[i + 1].legato and notalar[i + 1].bas - n.son < 0.02:
            kb = 0
        if ka:
            e[:ka] = 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, ka))
        if kb:
            e[-kb:] *= 0.5 + 0.5 * np.cos(np.linspace(0, np.pi, kb))
        a[s0:s1] = np.maximum(a[s0:s1], e)
    return a


def _perde_izi(n_ornek, notalar, sar, sr, rng):
    """Örnek başına cent (A4 = 0 referanslı, 100 × (midi − 69)). Sesli olmayan yerlerde son değer tutulur."""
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
        if n.legato and onceki_c is not None and sar.portamento_sn > 0:
            k = min(s1 - s0, int(sar.portamento_sn * sr))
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
    # boşlukları doldur (faz sürekliliği için)
    gecerli = ~np.isnan(c)
    if not gecerli.any():
        return np.zeros(n_ornek)
    idx = np.where(gecerli, np.arange(n_ornek), 0)
    np.maximum.accumulate(idx, out=idx)
    c = c[idx]
    ilk = np.argmax(gecerli)
    c[:ilk] = c[ilk]
    c = c + sar.kayma_cent_dk * t / 60.0
    return c


def _sesli_izi(n_ornek, notalar, sr):
    v = ["a"] * n_ornek
    out = np.zeros(n_ornek, dtype=np.int8)
    ad = list(FORMANT)
    son = 0
    for n in notalar:
        s0 = max(0, int(n.bas * sr))
        out[son:s0] = out[son - 1] if son > 0 else ad.index(n.sesli if n.sesli in FORMANT else "a")
        s1 = min(n_ornek, int(n.son * sr))
        out[s0:s1] = ad.index(n.sesli if n.sesli in FORMANT else "a")
        son = s1
    if son < n_ornek and son > 0:
        out[son:] = out[son - 1]
    del v
    return out


def _zarf_tayf(f, sesli_idx, olcek):
    """Ünlü formantlarının genlik tepkisi (Lorentz rezonansları + şarkıcı formantı) f (Hz) noktalarında."""
    ad = list(FORMANT)[sesli_idx]
    h = np.full_like(f, 0.02)
    for j, (F, B) in enumerate(FORMANT[ad]):
        F, B = F * olcek, B * olcek
        h += (1.0 / (j + 1)) / (1 + ((f - F) / (B / 2)) ** 2)
    h += 0.25 / (1 + ((f - 2900 * min(olcek, 1.05)) / 250) ** 2)  # şarkıcı formantı
    return h


def sentezle(notalar, sar, sr=SR, rng=None, sure=None, egim=0.8):
    """Nota listesinden tek bir şarkıcının sesi (float64, tepe ≈ 0,3). [egim]: kaynak tayfının harmonik eğimi
    (k^−egim); küçük değer parlak (üst harmonikler güçlü), büyük değer koyu tını (EK2 E2). Varsayılan külliyatınki."""
    rng = rng if rng is not None else np.random.default_rng(sar.tohum)
    notalar = sorted(notalar, key=lambda n: n.bas)
    sure = sure if sure is not None else (max(n.son for n in notalar) + 0.5 if notalar else 1.0)
    N = int(sure * sr)
    c = _perde_izi(N, notalar, sar, sr, rng)
    f0 = 440.0 * 2 ** (c / 1200.0)
    faz = 2 * np.pi * np.cumsum(f0) / sr
    zarf = _zarf(N, notalar, sr)
    sesli = _sesli_izi(N, notalar, sr)
    olcek = TINI[sar.tini]
    B = 256
    nb = (N + B - 1) // B
    merkez = np.minimum(np.arange(nb) * B + B // 2, N - 1)
    f0b, sb = f0[merkez], sesli[merkez]
    kmax = int(min(60, 0.45 * sr / f0.min()))
    # blok × harmonik genlikleri
    A = np.zeros((nb, kmax))
    for s in np.unique(sb):
        m = sb == s
        fk = f0b[m][:, None] * np.arange(1, kmax + 1)[None, :]
        A[m] = _zarf_tayf(fk, int(s), olcek) * (np.arange(1, kmax + 1)[None, :] ** -egim) * (fk < 0.45 * sr)
    x = np.zeros(N)
    for k in range(kmax):
        ak = np.interp(np.arange(N), merkez, A[:, k])
        x += ak * np.sin((k + 1) * faz)
    x *= zarf
    if sar.nefes > 0 or sar.unsuz > 0:
        L = _L(N)
        G = np.fft.rfft(rng.normal(0, 1, L))
        fr = np.fft.rfftfreq(L, 1 / sr)
        nefes = np.fft.irfft(G * ((fr > 800) & (fr < 6000)), L)[:N]
        unsuz = np.fft.irfft(G * (fr > 2500), L)[:N]
        rms = np.sqrt(np.mean(x[zarf > 0.5] ** 2)) if (zarf > 0.5).any() else 0.1
        x += sar.nefes * 4 * rms * nefes / (np.std(nefes) + 1e-12) * zarf
        if sar.unsuz > 0:
            pat = np.zeros(N)
            for n in notalar:
                if n.unsuz:
                    s0 = int(n.bas * sr)
                    k = int(rng.uniform(0.02, 0.06) * sr)
                    a, b = max(0, s0 - k), min(N, s0 + k // 3)
                    if b - a > 1:
                        pat[a:b] = np.hanning(b - a)
            x += sar.unsuz * 8 * rms * unsuz / (np.std(unsuz) + 1e-12) * pat
    tepe = np.max(np.abs(x)) or 1.0
    return x * (0.3 / tepe)


# ------------------------------------------------------------------ ortam

def _evrisim(x, h):
    n = len(x) + len(h) - 1
    L = 1 << (n - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(x, L) * np.fft.rfft(h, L), L)[:len(x)]


def oda_tepkisi(rt60, sr, rng, drr_db=0.0):
    """Üstel sönen gürültü kuyruğu + doğrudan ses. Kuyruk enerjisi doğrudan sesin enerjisine göre −drr_db."""
    L = int(rt60 * 1.3 * sr)
    t = np.arange(L) / sr
    kuyruk = rng.normal(0, 1, L) * np.exp(-6.9078 * t / rt60)
    kuyruk[: int(0.002 * sr)] = 0
    kuyruk *= np.sqrt(10 ** (-drr_db / 10) / np.sum(kuyruk ** 2))
    h = kuyruk
    h[0] = 1.0
    return h


def _aktif_guc(x, sr):
    B = int(0.05 * sr)
    n = len(x) // B
    if n == 0:
        return float(np.mean(x ** 2))
    e = np.mean(x[: n * B].reshape(n, B) ** 2, axis=1)
    return float(np.mean(e[e > e.max() * 1e-4]))


def gurultu_ekle(x, snr_db, rng, sr=SR, ayri=False):
    """Pembe gürültü; güç, sinyalin etkin (sessiz olmayan) bölümlerinin gücüne göre SNR verecek biçimde."""
    N = len(x)
    L = _L(N)
    G = np.fft.rfft(rng.normal(0, 1, L))
    fr = np.fft.rfftfreq(L, 1 / sr)
    G = G / np.sqrt(np.maximum(fr, 20.0))
    g = np.fft.irfft(G, L)[:N]
    g *= np.sqrt(_aktif_guc(x, sr) / 10 ** (snr_db / 10) / np.mean(g ** 2))
    return (x + g, g) if ayri else x + g


def mikrofon(x, o, sr=SR):
    """Telefon mikrofonu: 2. derece yüksek geçiren, alçak geçiren eğim ve 2–4 kHz varlık tepesi."""
    N = len(x)
    L = _L(N)
    X = np.fft.rfft(x, L)
    f = np.fft.rfftfreq(L, 1 / sr) + 1e-3
    hp = (f / o.mik_hp) ** 2 / np.sqrt(1 + (f / o.mik_hp) ** 4)
    lp = 1 / np.sqrt(1 + (f / o.mik_lp) ** 8)
    tepe = 1 + (10 ** (o.mik_tepe_db / 20) - 1) / (1 + ((f - o.mik_tepe_hz) / 900) ** 2)
    return np.fft.irfft(X * hp * lp * tepe, L)[:N]


def ortama_koy(x, o, rng, sr=SR):
    y = _evrisim(x, oda_tepkisi(o.rt60, sr, rng, o.drr_db))
    y = gurultu_ekle(y, o.snr_db, rng, sr)
    y = mikrofon(y, o, sr)
    return y * (0.5 / (np.max(np.abs(y)) or 1.0))


def eslik_sentezle(notalar, sr, sure):
    """Piyano benzeri sönümlü harmonik tonlar (eşlik partisi arka planı için)."""
    N = int(sure * sr)
    x = np.zeros(N)
    for n in notalar:
        s0, s1 = int(n.bas * sr), min(N, int(n.son * sr) + int(0.2 * sr))
        if s1 <= s0:
            continue
        t = np.arange(s1 - s0) / sr
        f = 440 * 2 ** ((n.midi - 69) / 12)
        y = sum((0.6 ** k) * np.sin(2 * np.pi * f * (k + 1) * t) for k in range(5) if f * (k + 1) < 0.45 * sr)
        x[s0:s1] += y * np.exp(-t * 2.5)
    return x * (0.3 / (np.max(np.abs(x)) or 1.0))


# ------------------------------------------------------------------ performans

@dataclass
class Performans:
    etiket: dict
    ses: dict = field(default_factory=dict)
    sr: int = SR
    # sure_siniri'nda kesilen kayıtta etiket.json'a giremeyen notalar (son > süre − 0,2 sn; sesin bir kısmı ya da tamamı
    # kayıtta var). etiket.json'a YAZILMAZ (X2/X3/E2 ölçümleri değişmesin); X4 (A) etiket_kesik.json'u bundan üretir
    # (scripts/x4_etiket_kesik.py, K-047 a).
    kesik_notalar: list = field(default_factory=list)


def calinan_sira(skor):
    """nota JSON (skor_json çıktısı) → çalınma sırası; Kotlin Score.formaGoreAc ile aynı kural.
    Dönüş: (ölçüler [(etiket, bas, son, yazılı ölçü)], {parti id: [(midi, bas, süre, ölçü sırası, yazılı nota sırası, söz, legato)]})."""
    olculer = skor["olculer"]
    sira = kn.acilim(skor.get("form"), len(olculer)) if skor.get("form") else list(range(1, len(olculer) + 1))
    out_o, out_n = [], {l["id"]: [] for l in skor["partiler"]}
    olcu_notalari = {l["id"]: {} for l in skor["partiler"]}
    for l in skor["partiler"]:
        for i, n in enumerate(l["notalar"]):
            olcu_notalari[l["id"]].setdefault(n[3], []).append((i, n))
    t = olculer[0]["bas"] if olculer else 0.0
    for k, mi in enumerate(sira):
        m = olculer[mi - 1]
        kayma = t - m["bas"]
        out_o.append((m["etiket"], t, m["son"] + kayma, mi))
        for lid, d in olcu_notalari.items():
            for i, n in d.get(mi, []):
                out_n[lid].append((n[0], n[1] + kayma, n[2], k + 1, i, n[5] if len(n) > 5 else None, len(n) > 6 and n[6] == 1))
        t = m["son"] + kayma
    return out_o, out_n


def _sesli_of(soz, onceki):
    if not soz:
        return onceki
    for ch in reversed(soz.lower()):
        if ch in SESLI:
            return ch
    return onceki


def _tempo_egrisi(p, skor, olculer, notalar_tum, rnd, adim=0.005):
    """Yazılı (çalınma sıralı) zaman → gerçek zaman. Genel tempo çarpanı, yavaş sürüklenme, rit., fermata tutuşu
    ve fermata sonrası nefes."""
    son = olculer[-1][2] if olculer else 1.0
    n = int(son / adim) + 2
    hiz = np.full(n, 1.0 / rnd.uniform(0.9, 1.12))
    yuruyus = np.cumsum(np.array([rnd.gauss(0, 0.004) for _ in range(n // 100 + 2)]))
    yuruyus = np.clip(yuruyus, -0.06, 0.06)
    hiz *= 1 + np.interp(np.arange(n), np.arange(len(yuruyus)) * 100, yuruyus)
    sn, _ = kn.tempo_haritasi(p)
    # rit.: işaretli yerden itibaren iki ölçü boyunca 1 → 1/0,75
    rit_sn = [sn(q) for q, s in p.yorum if "rit" in s.lower()]
    for et, b, e, mi in olculer:
        yb = skor["olculer"][mi - 1]["bas"]
        for r in rit_sn:
            if abs(yb - r) < 1e-6:
                bitis = min(son, b + 2 * (e - b))
                i0, i1 = int(b / adim), int(bitis / adim)
                hiz[i0:i1] *= np.linspace(1.0, 1 / 0.75, max(1, i1 - i0))
    fermata_sn = {round(sn(q), 4) for q in p.fermatalar}
    ferm = []
    for lid, ns in notalar_tum.items():
        for (midi, b, d, k, i, soz, lg) in ns:
            yb = skor["partiler"][[l["id"] for l in skor["partiler"]].index(lid)]["notalar"][i][1]
            if round(yb, 4) in fermata_sn:
                ferm.append((b, b + d))
    for b, e in sorted(set(ferm)):
        tut = rnd.uniform(1.6, 2.2)
        i0, i1 = int(b / adim), int(e / adim)
        hiz[i0:i1] *= tut
        nefes = rnd.uniform(0.15, 0.5)
        j0 = max(i0, i1 - int(0.05 / adim))
        hiz[j0:i1] += nefes / 0.05
    t = np.concatenate([[0.0], np.cumsum(hiz) * adim])
    tau = np.arange(len(t)) * adim

    def esle(x):
        return float(np.interp(x, tau, t))
    return esle, tau, t, {round(b, 4) for b, _ in ferm}


HATA_TURLERI = [("sinir", [40, -40, 60, -60]), ("yarim", [100, -100]), ("tam", [200, -200]), ("ucluk", [300, -300]),
                ("yanlis_nota", [0]), ("oktav", [0])]


BITISIK_SN, KISA_NOTA_SN = 0.03, 0.15  # Scoring.kt Scorer.birimler ile aynı


def _birimler(notalar, esle=lambda t: t):
    """Scorer.birimler kuralının aktarımı (çalınan zamanla): bitişik notalardan aynı perdeli, 150 ms'den kısa ya da
    (sözlü partide) hecesiz olanlar bir birimdir. Hata bütün birime uygulanır; yoksa birimin merkez perdesi hatayı
    gizler."""
    soz_var = sum(1 for n in notalar if n[5] is not None) * 2 > len(notalar)
    out = []
    for i, n in enumerate(notalar):
        if out:
            o = notalar[out[-1][-1]]
            b0, b1 = esle(n[1]), esle(n[1] + n[2])
            o0, o1 = esle(o[1]), esle(o[1] + o[2])
            bitisik = b0 - o1 < BITISIK_SN
            kisa = (b1 - b0) < KISA_NOTA_SN or (o1 - o0) < KISA_NOTA_SN
            if bitisik and (o[0] == n[0] or kisa or (soz_var and n[5] is None)):
                out[-1].append(i)
                continue
        out.append([i])
    return out


def performans(p, tohum, sure_siniri=75.0, sr=SR, ses_uret=True):
    """Bir parçanın bir partisinin sentetik kaydı: temiz, hatalı, arka planlı temiz/hatalı. Etiketler etiket'te."""
    rnd = random.Random(tohum)
    skor = kn.skor_json(p)
    olculer, notalar_tum = calinan_sira(skor)
    ses_partiler = [l for l in skor["partiler"] if l["parti"] != kn.ESLIK]
    hedef = rnd.choice(ses_partiler)
    esle, tau, t, ferm = _tempo_egrisi(p, skor, olculer, notalar_tum, rnd)
    ortam = Ortam.rastgele(rnd)
    sarkicilar = {l["id"]: Sarkici.rastgele(rnd, tini_ad(l["ad"])) for l in skor["partiler"] if l["parti"] != kn.ESLIK}
    dizi_pc = {n[0] % 12 for n in hedef["notalar"]}

    def ses_notalari(lid, sar, hatalar=None, etiket=None):
        ns = notalar_tum[lid]
        r = random.Random(sar.tohum)
        out, sesli = [], "a"
        for j, (midi, b, d, k, i, soz, lg) in enumerate(ns):
            plan_b = esle(b)
            fermatali = round(b, 4) in ferm
            onceki_lg = j > 0 and ns[j - 1][6] and abs(ns[j - 1][1] + ns[j - 1][2] - b) < 1e-6
            bosluk = 0.0 if lg and j + 1 < len(ns) else (r.uniform(0.15, 0.5) if fermatali else r.uniform(0.03, 0.08))
            plan_s = esle(b + d) - bosluk
            sapma = 0.0 if onceki_lg else max(-sar.atak_sapma_sn, min(sar.atak_sapma_sn, r.gauss(0, sar.atak_sapma_sn / 2)))
            gb = max(0.0, plan_b + sapma)
            gs = max(gb + 0.04, plan_s)
            dogal = max(-20.0, min(20.0, r.gauss(0, sar.dogal_sapma_cent)))
            h = (hatalar or {}).get(j)
            hata_c = h[1] if h else 0.0
            sesli = _sesli_of(soz, sesli)
            out.append(SesNota(midi, gb, gs, sesli, dogal + hata_c, onceki_lg, soz is not None))
            if etiket is not None:
                kayma = sar.kayma_cent_dk * (gb + gs) / 2 / 60.0
                etiket.append({"i": j, "midi": midi, "olcu": k, "yazili_nota": i, "yazili_bas": round(b, 4), "yazili_sure": round(d, 4),
                               "plan_bas": round(plan_b, 4), "plan_son": round(plan_s, 4), "bas": round(gb, 4), "son": round(gs, 4),
                               "dogal_cent": round(dogal, 2), "kayma_cent": round(kayma, 2), "hata_cent": hata_c,
                               "merkez_cent": round(dogal + kayma + hata_c, 2), "hata": h[0] if h else None,
                               "kisa": (gs - gb) < 0.12, "birim": None})
        return out

    # Hata seçimi: birimlere (melizma birlikte); komşu iki birim birden hatalı olmaz
    hn = notalar_tum[hedef["id"]]
    birim = _birimler(hn, esle)
    adaylar = birim[1:-1]

    def sure_sn(u):
        return esle(hn[u[-1]][1] + hn[u[-1]][2]) - esle(hn[u[0]][1])
    uzun = [u for u in adaylar if sure_sn(u) >= 0.25]
    # Kısa birim: kısa (< 0,25 sn) nota içeren ya da toplamı 0,5 sn'den kısa birim (aralık/kontur hatası için)
    kisa = sorted([u for u in birim[1:-1] if sure_sn(u) < 0.5 or min(esle(hn[x][1] + hn[x][2]) - esle(hn[x][1]) for x in u) < 0.25], key=sure_sn)
    rnd.shuffle(uzun)
    hatalar, kullanilan = {}, set()

    def serbest(u):
        bi = birim.index(u)
        return not ({bi - 1, bi, bi + 1} & kullanilan)
    for u in kisa[: max(1, len(kisa) // 5)]:
        if not serbest(u):
            continue
        c = float(rnd.choice([100, -100, 200, -200]))
        for x in u:
            hatalar[x] = (f"kisa_aralik:{int(c):+d}", c)
        kullanilan.add(birim.index(u))

    hedef_sayi = len(kullanilan) + max(len(HATA_TURLERI) + 1, len(uzun) // 4)
    tur_i = 0
    for u in uzun:
        if len(kullanilan) >= hedef_sayi:
            break
        if not serbest(u):
            continue
        tur, kaymalar = HATA_TURLERI[tur_i % len(HATA_TURLERI)]
        tur_i += 1
        midi = hn[u[0]][0]
        if tur == "oktav":
            c = -1200.0 if midi >= 60 else 1200.0
        elif tur == "yanlis_nota":
            yon = rnd.choice([1, -1])
            c = next((100.0 * d * yon for d in (1, 2, 3) if (midi + d * yon) % 12 in dizi_pc), 200.0 * yon)
        else:
            c = float(rnd.choice(kaymalar))
        for x in u:
            hatalar[x] = (f"{tur}:{int(c):+d}", c)
        kullanilan.add(birim.index(u))
    etiket_notalar = []
    sar = sarkicilar[hedef["id"]]
    temiz_n = ses_notalari(hedef["id"], sar, None, etiket_notalar)
    hatali_n = ses_notalari(hedef["id"], sar, hatalar, None)
    for e in etiket_notalar:
        h = hatalar.get(e["i"])
        if h:
            e["hata"], e["hata_cent"] = h[0], h[1]
            e["merkez_cent"] = round(e["dogal_cent"] + e["kayma_cent"] + h[1], 2)
    for bi, u in enumerate(birim):
        for x in u:
            etiket_notalar[x]["birim"] = bi
    toplam = max(n.son for n in temiz_n) + 1.0
    if sure_siniri:
        toplam = min(toplam, sure_siniri)
        kesik_notalar = [e for e in etiket_notalar if e["son"] > toplam - 0.2]
        etiket_notalar = [e for e in etiket_notalar if e["son"] <= toplam - 0.2]
    else:
        kesik_notalar = []
    etiket = {
        "parca": p.kimlik, "parti": hedef["id"], "parti_ad": hedef["ad"], "tohum": tohum, "sr": sr, "sure": round(toplam, 3),
        "sarkici": sar.sozluk(), "ortam": ortam.sozluk(),
        "olculer": [{"etiket": e, "plan_bas": round(esle(b), 4), "plan_son": round(esle(s), 4), "yazili_olcu": mi} for e, b, s, mi in olculer if esle(b) < toplam],
        "tempo_haritasi": [[round(float(a), 3), round(float(b), 4)] for a, b in zip(tau[::50], t[::50])],
        "notalar": etiket_notalar,
    }
    pf = Performans(etiket, sr=sr, kesik_notalar=kesik_notalar)
    if not ses_uret:
        return pf
    np_rng = np.random.default_rng(tohum)
    temiz = sentezle(temiz_n, sar, sr, np.random.default_rng(sar.tohum), toplam)
    hatali = sentezle(hatali_n, sar, sr, np.random.default_rng(sar.tohum), toplam)
    arka = np.zeros_like(temiz)
    for l in skor["partiler"]:
        if l["id"] == hedef["id"]:
            continue
        if l["parti"] == kn.ESLIK:
            ns = [SesNota(m, esle(b), esle(b + d)) for (m, b, d, k, i, soz, lg) in notalar_tum[l["id"]]]
            arka += eslik_sentezle(ns, sr, toplam)[: len(arka)]
        else:
            s2 = sarkicilar[l["id"]]
            arka += sentezle(ses_notalari(l["id"], s2), s2, sr, np.random.default_rng(s2.tohum), toplam)
    g_ana, g_arka = _aktif_guc(temiz, sr), _aktif_guc(arka, sr) or 1.0
    arka *= math.sqrt(g_ana / g_arka * 10 ** (ortam.arkaplan_db / 10))
    for ad, x in (("temiz", temiz), ("hatali", hatali), ("arkaplan_temiz", temiz + arka), ("arkaplan_hatali", hatali + arka)):
        pf.ses[ad] = ortama_koy(x, ortam, np.random.default_rng(tohum + 7), sr).astype(np.float32)
    del np_rng
    return pf


KESIK_DUYULUR_MIN_SN = 0.1   # kesik bölümde başlayan notanın etikete girmesi için kayıtta duyulan en kısa süre


def kesik_etiket(pf):
    """K-047 a: sesi sure_siniri'nda kesilen kayıt için etiket.json'a giremeyen notaların düzeltmesi (ses/etiket_kesik.json).

    performans() kesilen kayıtta etikete yalnız son ≤ süre − 0,2 sn notaları yazar; sonu bundan sonra olan notalar seste
    (tamamı ya da bir kısmı) VAR, etikette YOK. Bu dosya onları ekler: başlangıcı süre − KESIK_DUYULUR_MIN_SN'den önce olan
    her nota (kayıtta en az 100 ms duyulur; daha kısa parçada perde kurulamaz, SwiftF0 + 80 ms düzleştirme), sonu
    süreye kırpılır (özgün sonu "son_ozgun"da). etiket.json'a dokunulmaz: X2/X3/E2 ölçümleri onu okur ve sayıları
    değişmemeli; ek notalar yalnız X4 (A) ölçümünde (x4_ortak.etiket_oku) birleştirilir. Kesilmeyen kayıtta None."""
    et = pf.etiket
    if not pf.kesik_notalar and float(et["sure"]) < 75.0 - 1e-3:
        return None
    sure = float(et["sure"])
    ek = []
    for n in pf.kesik_notalar:
        if n["bas"] > sure - KESIK_DUYULUR_MIN_SN:
            continue
        m = dict(n)
        m["son_ozgun"] = n["son"]
        m["son"] = round(min(n["son"], sure), 4)
        m["kirpik"] = n["son"] > sure
        m["kisa"] = (m["son"] - m["bas"]) < 0.12
        ek.append(m)
    return {"surum": 1, "parca": et["parca"], "parti": et["parti"], "sure": et["sure"],
            "tanim": "etiket.json'a ek: son > süre − 0,2 sn olduğu için yazılmayan, başlangıcı süre − 0,1 sn'den önce "
                     "olan notalar; son süreye kırpılır (K-047 a, kulliyat_ses.kesik_etiket)",
            "duyulur_min_sn": KESIK_DUYULUR_MIN_SN, "ek_notalar": ek}


def wav_yaz(yol, x, sr=SR):
    import wave
    y = np.clip(np.asarray(x) * 32767, -32768, 32767).astype("<i2")
    with wave.open(yol, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(y.tobytes())
