#!/usr/bin/env python3
"""EK3 X4 yol (B): nota bilgili parti ayırma prototipi ve SDR ölçümü (M-X4.3). Yalnız numpy; ağ çağrısı yok (R-1).

Külliyat: her parçada tek bir hedef partinin temiz kaydı (`ses/temiz.wav`) ve aynı partinin öbür partilerle birlikte
kaydı (`ses/arkaplan_temiz.wav`, öbürleri −3…−20 dB). Karışım = arkaplan_temiz; doğru cevap = karışımdaki hedef,
yani r = g·temiz (g, karışımın temiz üzerine en küçük kareler izdüşümü; iki dosya ayrı ayrı tepe normalize edildiği
için ölçek farkı burada giderilir). Ek koşul `esit` (0 dB tutti): arka = karışım − r; karışım0 = r + β·arka, β öbür
partilerin gücünü hedefinkine eşitler (hocanın tam kaydına daha yakın; aynı ses verisi).

Ölçüt: SDR(x, r) = 10 log10(|r|² / |r − x|²); kestirim ölçeklenmez (ölçek hatası cezalandırılır). M-X4.3 = SDR artışı =
SDR(ayrılmış, r) − SDR(karışım, r). Ek olarak SI-SDR artışı da yazılır.

Notalar: nota.json (yazılı) + etiket.json'daki tempo haritası (yazılı sn → kayıt sn). Bu, hizalamanın kusursuz
olduğu durumdur (DTW yerine tempo haritası, şarkıcının ±atak sapması dahil değil: gerçek başlangıçlar haritadan
±~0,1 sn sapar). Değerlendirilemeyen: parça yüklenemedi/ayırma çöktü (parça); hedef partinin notasının zamanında
hedef bileşenlerinin toplam etkinliği sıfır kaldı (nota).

Yöntemler:
- `mevcut`: core NmfAyirma'nın Python aktarımı (log-frekans 150 kutu, KL, harmonik tarak) + en yalın maske (hedef payı,
  log kutudan doğrusal kutuya; aralık dışı kutular karenin hedef payı). NmfAyirma bugün ses üretmez; bu, "önce".
- `yeni`: doğrusal STFT'de nota koşullu NMF (perde başına harmonik tarak, etkinlik notadaki zaman ± tolerans) + Wiener
  maske (üs p) + ISTFT. Perde başına alt-perde şablonları (vibrato/kayma), pay tabanı. Kotlin karşılığı: NmfAyirma.ayir.
- `irm`: kâhin (doğru cevaptan) Wiener maske, p = 2; maskeli yöntemler için üst sınır (ürün yöntemi değil).
"""
import argparse
import json
import math
import os
import sys
import time

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x4_ortak  # noqa: E402

KOK = "/home/user/nota-uyumu/testdata-ozel/kulliyat"
N_FFT = 2048
HOP = 256


# --------------------------------------------------------------------------------------------------- veri

def calinan_notalar(skor):
    """kulliyat_ses.calinan_sira'nın aynısı (bağımlılık yüklememek için kopya): parti id → [(midi, bas, süre)]."""
    olculer = skor["olculer"]
    if skor.get("form"):
        import kulliyat_nota as kn
        sira = kn.acilim(skor.get("form"), len(olculer))
    else:
        sira = list(range(1, len(olculer) + 1))
    out = {l["id"]: [] for l in skor["partiler"]}
    olcu_notalari = {l["id"]: {} for l in skor["partiler"]}
    for l in skor["partiler"]:
        for n in l["notalar"]:
            olcu_notalari[l["id"]].setdefault(n[3], []).append(n)
    t = olculer[0]["bas"] if olculer else 0.0
    for mi in sira:
        m = olculer[mi - 1]
        kayma = t - m["bas"]
        for lid, d in olcu_notalari.items():
            for n in d.get(mi, []):
                out[lid].append((int(n[0]), n[1] + kayma, n[2]))
        t = m["son"] + kayma
    return out


def parca_yukle(dizin):
    et = json.load(open(os.path.join(dizin, "ses", "etiket.json"), encoding="utf-8"))
    skor = json.load(open(os.path.join(dizin, "nota.json"), encoding="utf-8"))
    karisim, sr = x4_ortak.wav_oku(os.path.join(dizin, "ses", "arkaplan_temiz.wav"))
    temiz, sr2 = x4_ortak.wav_oku(os.path.join(dizin, "ses", "temiz.wav"))
    assert sr == sr2
    n = min(len(karisim), len(temiz))
    karisim, temiz = karisim[:n].astype(np.float64), temiz[:n].astype(np.float64)
    th = np.array(et["tempo_haritasi"], dtype=float)
    # Harita her 0,25 yazılı sn'de bir nokta; son noktadan sonrası son eğimle uzatılır
    egim = (th[-1, 1] - th[-2, 1]) / (th[-1, 0] - th[-2, 0]) if len(th) > 1 else 1.0

    def esle(x):
        return float(np.interp(x, th[:, 0], th[:, 1])) if x <= th[-1, 0] else float(th[-1, 1] + (x - th[-1, 0]) * egim)
    notalar = {}
    for lid, ns in calinan_notalar(skor).items():
        notalar[lid] = [(m, esle(b), esle(b + d)) for m, b, d in ns if esle(b) < n / sr]
    g = float(np.dot(karisim, temiz) / (np.dot(temiz, temiz) or 1.0))
    return {
        "kimlik": et["parca"], "sr": sr, "karisim": karisim, "ref": g * temiz, "hedef": et["parti"],
        "parti_ad": et["parti_ad"], "notalar": notalar, "arkaplan_db": et["ortam"]["arkaplan_db"],
        "rt60": et["ortam"]["rt60"], "partiler": [l["parti"] for l in skor["partiler"]],
        "eslik": {l["id"] for l in skor["partiler"] if l["parti"] == "Piyano"},
    }


def esit_duzey(p):
    """0 dB tutti: öbür partiler hedefle aynı güçte."""
    arka = p["karisim"] - p["ref"]
    ga, gr = float(np.mean(arka ** 2)), float(np.mean(p["ref"] ** 2))
    q = dict(p)
    q["karisim"] = p["ref"] + arka * math.sqrt(gr / (ga or 1.0))
    return q


def dev_parcalari(kok=KOK):
    out = []
    for k in sorted(os.listdir(os.path.join(kok, "dev"))):
        d = os.path.join(kok, "dev", k)
        if os.path.exists(os.path.join(d, "ses", "arkaplan_temiz.wav")) and os.path.exists(os.path.join(d, "ses", "temiz.wav")):
            out.append(d)
    return out


def yari(parcalar, hangi):
    """Sıralı listede 0 tabanlı çift (0, 2, …) ya da tek (1, 3, …) sıralar."""
    return parcalar[0::2] if hangi == "cift" else parcalar[1::2]


# --------------------------------------------------------------------------------------------------- ölçüt

def sdr(x, r):
    e = float(np.sum((r - x) ** 2))
    return 10 * math.log10(float(np.sum(r ** 2)) / max(e, 1e-20))


def si_sdr(x, r):
    a = float(np.dot(x, r) / (np.dot(r, r) or 1.0))
    return sdr(x, a * r) if a != 0 else -math.inf


# --------------------------------------------------------------------------------------------------- STFT

def _pencere(n=N_FFT):
    return (0.5 - 0.5 * np.cos(2 * np.pi * np.arange(n) / n)).astype(np.float64)


def stft(x, n=N_FFT, hop=HOP):
    """Kare f, x[f·hop … f·hop+n) (baş ve sona n/2 sıfır eklenir; yeniden sentez kayıpsız)."""
    w = _pencere(n)
    xp = np.concatenate([np.zeros(n // 2), x, np.zeros(n)])
    nf = (len(xp) - n) // hop + 1
    idx = np.arange(n)[None, :] + hop * np.arange(nf)[:, None]
    return np.fft.rfft(xp[idx] * w, axis=1)  # [kare][kutu]


def istft(X, uzunluk, n=N_FFT, hop=HOP):
    w = _pencere(n)
    fr = np.fft.irfft(X, n=n, axis=1) * w
    nf = X.shape[0]
    L = (nf - 1) * hop + n
    y = np.zeros(L)
    ws = np.zeros(L)
    for f in range(nf):
        y[f * hop:f * hop + n] += fr[f]
        ws[f * hop:f * hop + n] += w * w
    y /= np.maximum(ws, 1e-8)
    return y[n // 2:n // 2 + uzunluk]


# --------------------------------------------------------------------------------------------------- NMF çekirdeği

def nmf_kl(V, W, H, yineleme, w_guncelle=True, eps=1e-9):
    """KL çarpımsal güncelleme; W ve H'deki sıfırlar sıfır kalır (kısıt). W sütunları toplam 1, ölçek H'ye."""
    for _ in range(yineleme):
        R = V / (W @ H + eps)
        H *= (W.T @ R) / (W.sum(axis=0)[:, None] + eps)
        if w_guncelle:
            R = V / (W @ H + eps)
            hs = H.sum(axis=1)
            W *= (R @ H.T) / (hs[None, :] + eps)
            top = W.sum(axis=0)
            iyi = top > 0
            W[:, iyi] /= top[iyi]
            H[iyi, :] *= top[iyi, None]
    return W, H


def etkinlik_maskesi(notalar, nf, sr, hop, on, arka, kare_ofset):
    """Bileşen listesi ve etkinlik maskesi. notalar: parti → [(midi, bas, son)]."""
    bilesen = {}
    for lid, ns in notalar.items():
        for m, b, s in ns:
            bilesen.setdefault((lid, m), len(bilesen))
    A = np.zeros((len(bilesen), nf), dtype=bool)

    def kare(t):
        return int(np.clip(round((t * sr - kare_ofset) / hop), 0, nf - 1))
    for lid, ns in notalar.items():
        for m, b, s in ns:
            A[bilesen[(lid, m)], kare(b - on):kare(s + arka) + 1] = True
    return bilesen, A


# --------------------------------------------------------------------------------------------------- mevcut (önce)

def mevcut_ayir(p, tolerans=0.4, yineleme=30):
    """core NmfAyirma (log-frekans) aktarımı + yalın hedef payı maskesi."""
    ALT, UST, BOLME, HARM = 33, 108, 2, 8
    sr, x = p["sr"], p["karisim"]
    nb = (UST - ALT) * BOLME
    X = stft(x)
    nf = X.shape[0]
    k = np.arange(N_FFT // 2 + 1)
    with np.errstate(divide="ignore"):
        m = 69 + 12 * np.log2(np.maximum(k, 1e-9) * sr / N_FFT / 440.0)
    kutu = np.round((m - ALT) * BOLME).astype(int)
    kutu[(k == 0) | (kutu < 0) | (kutu >= nb) | (k >= N_FFT // 2)] = -1
    P = np.zeros((nb, N_FFT // 2 + 1))
    for i, b in enumerate(kutu):
        if b >= 0:
            P[b, i] = 1.0
    V = P @ np.abs(X).T  # [kutu][kare]
    notalar = {lid: [n for n in ns if 0 <= n[0] - ALT < UST - ALT] for lid, ns in p["notalar"].items()}
    # Kotlin: kare(t) = (t·sr − PENCERE/2)/HOP; burada kare f'nin merkezi f·HOP (n/2 doldurma) → ofset 0
    bilesen, A = etkinlik_maskesi(notalar, nf, sr, HOP, tolerans, tolerans / 2, 0)
    nc = len(bilesen) + 1
    W = np.zeros((nb, nc))
    for (lid, mm), c in bilesen.items():
        for h in range(1, HARM + 1):
            merkez = (mm + 12 * math.log2(h) - ALT) * BOLME
            for b in range(int(round(merkez - 1.5)), int(round(merkez + 1.5)) + 1):
                if 0 <= b < nb and W[b, c] == 0:
                    W[b, c] = math.exp(-(b - merkez) ** 2 / 2.0) / h
    W[:, -1] = 1.0
    W /= W.sum(axis=0)
    ort = V.sum(axis=0).mean()
    H = np.zeros((nc, nf))
    H[:-1][A] = ort / 4
    H[-1] = ort / 4
    W, H = nmf_kl(V, W, H, yineleme)
    hedef_c = [c for (lid, mm), c in bilesen.items() if lid == p["hedef"]]
    Vt = W[:, hedef_c] @ H[hedef_c]
    Va = W @ H + 1e-9
    Mlog = Vt / Va  # [kutu][kare]
    pay = Vt.sum(axis=0) / Va.sum(axis=0)
    M = np.where(kutu[:, None] >= 0, Mlog[np.maximum(kutu, 0)], pay[None, :])  # [doğrusal kutu][kare]
    y = istft(X * M.T, len(x))
    return y, _nota_degerlendirilemedi(p, bilesen, H, sr, 0)


def _nota_degerlendirilemedi(p, bilesen, H, sr, kare_ofset):
    """Hedef partinin notalarından, kendi zamanında (bas…son) bileşen etkinliği toplamı sıfır kalanların oranı."""
    nf = H.shape[1]
    say = bos = 0
    for m, b, s in p["notalar"][p["hedef"]]:
        say += 1
        c = bilesen.get((p["hedef"], m))
        if c is None:
            bos += 1
            continue
        f0 = int(np.clip(round((b * sr - kare_ofset) / HOP), 0, nf - 1))
        f1 = int(np.clip(round((s * sr - kare_ofset) / HOP), 0, nf - 1))
        if H[c, f0:f1 + 1].sum() <= 1e-6 * (H.max() or 1.0):
            bos += 1
    return bos, say


# --------------------------------------------------------------------------------------------------- yeni (sonra)

ATLA_ESIK_DB = 1.5  # K-047 (b) eşiği; dev çift yarıda seçildi (docs/arastirma/ses-cikarma.md "(B) tur 3")
# K-047 (b) tur 4: hedef baskınsa çıkış = α·kayıt + (1 − α)·ayrılmış (1,0: tam atlama, tur 3). Dev çift yarıda seçildi
# (docs/arastirma/ses-cikarma.md "(B) tur 4"); özgün ortalaması α 0,4–0,7 arasında düz (0,78–0,93 dB), ortası.
BASKIN_KARISIM = 0.6

VARSAYILAN = {
    "fmax": 8000.0,       # NMF'nin modellediği üst frekans (üstü: karenin üst bandındaki hedef payı)
    "harmonik": 40,       # fmax altında en çok harmonik
    "genislik_c": 8.0,    # harmonik çevresinde W desteği (± cent; en az ±2 kutu)
    "on": 0.2,            # etkinlik: nota başından önce (sn)
    "arka": 0.2,          # nota sonundan sonra (sn)
    "yineleme": 40,
    "w_ilk": 10,          # ilk bu kadar yinelemede W sabit (yalnız H)
    "p": 2.0,             # Wiener maske üssü
    "gurultu": 0,         # serbest (düz) bileşen sayısı, hiçbir partiye ait değil
    "pay_taban": 0.1,     # maske = (Vt + τ·ort(Vt)) / (V + τ·ort(V)); modellenmeyen kutuda karenin hedef payı
    "alt_adim_c": 15.0,   # perde başına alt-perde şablonları arası (cent): vibrato/kayma izlenir
    "alt_sayi": 9,        # alt-perde şablon sayısı (1: yalnız yazılı perde)
    "eslik_tek": 1,       # 1: eşlik partisine (piyano) yalnız yazılı perdenin şablonu
    "atla_esik_db": ATLA_ESIK_DB,  # K-047 (b): baskınlık ≥ bu (dB) ise baskın yol; None: hiç
    "baskin_karisim": BASKIN_KARISIM,  # baskın yolda çıkışa geri katılan kayıt payı α (1,0: ayırma tümüyle atlanır)
}


def yeni_ayir(p, ayar=None, donus_maske=False):
    a = dict(VARSAYILAN)
    a.update(ayar or {})
    sr, x = p["sr"], p["karisim"]
    X = stft(x)
    nf, nk = X.shape
    df = sr / N_FFT
    kmax = min(nk, int(a["fmax"] / df) + 1)
    V = np.abs(X[:, :kmax]).T  # [kutu][kare]
    notalar = {lid: [n for n in ns if 24 <= n[0] <= 100] for lid, ns in p["notalar"].items()}
    bilesen, A = etkinlik_maskesi(notalar, nf, sr, HOP, a["on"], a["arka"], 0)
    kol = []
    fk = np.arange(kmax) * df
    adim, sayi = float(a["alt_adim_c"]), int(a["alt_sayi"])
    sapmalar = [adim * (j - (sayi - 1) / 2) for j in range(sayi)]
    perde_c = []  # her perde bileşeni (bilesen sırası) için W sütunları
    etk = []
    sahip = []
    eslik = p.get("eslik", set())
    for (lid, mm), c in bilesen.items():
        cs = []
        # Eşlik (piyano) akortludur: vibrato/kayma yok, yalnız yazılı perdenin şablonu
        for d in ([0.0] if a["eslik_tek"] and lid in eslik else sapmalar):
            w = np.zeros(kmax)
            f0 = 440.0 * 2 ** ((mm - 69 + d / 100) / 12)
            for h in range(1, int(a["harmonik"]) + 1):
                fh = f0 * h
                if fh >= a["fmax"]:
                    break
                gen = max(2.0 * df, fh * (2 ** (a["genislik_c"] / 1200) - 1))
                sec = np.abs(fk - fh) <= gen
                # başlangıç: harmonik çevresinde Gauss tepe (ana lob ~2 kutu) + desteğin geri kalanına küçük taban
                w[sec] += (np.exp(-((fk[sec] - fh) / (1.5 * df)) ** 2) + 0.05) / h
            cs.append(len(kol))
            kol.append(w)
            etk.append(A[c])
            sahip.append(lid)
        perde_c.append(cs)
    for j in range(int(a["gurultu"])):
        kol.append(np.ones(kmax) if j == 0 else np.linspace(1.0, 0.05, kmax))
        etk.append(np.ones(nf, bool))
        sahip.append(None)
    W = np.stack(kol, axis=1)
    W /= W.sum(axis=0)
    ort = V.sum(axis=0).mean()
    H = np.where(np.stack(etk), ort / 4, 0.0)
    if a["w_ilk"]:
        W, H = nmf_kl(V, W, H, int(a["w_ilk"]), w_guncelle=False)
    W, H = nmf_kl(V, W, H, int(a["yineleme"]) - int(a["w_ilk"]))
    q = float(a["p"])
    gruplar = {}
    for c, s in enumerate(sahip):
        gruplar.setdefault(s if s is not None else ("g", c), []).append(c)
    Vall = np.zeros((kmax, nf))
    Vt = None
    for g, cs in gruplar.items():
        v = (W[:, cs] @ H[cs]) ** q
        Vall += v
        if g == p["hedef"]:
            Vt = v
    if Vt is None:
        Vt = np.zeros_like(Vall)
    tau = float(a["pay_taban"])
    M = (Vt + tau * Vt.mean(axis=0)) / (Vall + tau * Vall.mean(axis=0) + 1e-12)
    k2 = int(kmax / 2)
    ust = Vt[k2:].sum(axis=0) / (Vall[k2:].sum(axis=0) + 1e-12)
    Mt = np.empty((nf, nk))
    Mt[:, :kmax] = M.T
    Mt[:, kmax:] = ust[:, None]
    y = istft(X * Mt, len(x))
    nd = _nota_degerlendirilemedi(p, bilesen, np.stack([H[cs].sum(axis=0) for cs in perde_c]) if perde_c else H[:0], sr, 0)
    return (y, nd, Mt) if donus_maske else (y, nd)


# --------------------------------------------------------------------------------------------------- baskınlık (K-047 b)

def enerji_payi(x, y):
    """Ayrılmış hedefin kayıttaki enerji payı Σy²/Σx² (kayıt sessizse None)."""
    ex = float(np.dot(x, x))
    return float(np.dot(y, y)) / ex if ex > 0 else None


def sentez_ses(notalar, n, sr):
    """Partisyondan genel ses: her notada 5,5 Hz ±30 c vibrato, 1/h genlikli harmonikler (en yüksek vibratoda < 8 kHz),
    30 ms giriş / 50 ms çıkış. Kotlin: NmfAyirma.sentezSes."""
    x = np.zeros(n)
    for m, b, s in notalar:
        a, e = max(0, int(b * sr)), min(n, int(s * sr))
        if e <= a:
            continue
        t = np.arange(e - a) / sr
        f0 = 440.0 * 2 ** ((m - 69) / 12)
        f = f0 * 2 ** (30 / 1200 * np.sin(2 * np.pi * 5.5 * t))
        ph = np.cumsum(2 * np.pi * f / sr)
        zarf = np.minimum(1.0, t / 0.03) * np.minimum(1.0, (e - np.arange(a, e)) / sr / 0.05)
        hmax = int(8000.0 / (f0 * 2 ** (30 / 1200)))
        y = np.zeros(e - a)
        for h in range(1, hmax + 1):
            y += np.sin(h * ph) / h
        x[a:e] += zarf * y
    return x


def sentez_piyano(notalar, n, sr):
    """Eşlik (piyano) için genel ses: 5 harmonik (0,6^k), üstel sönüm. Kotlin: NmfAyirma.sentezPiyano."""
    x = np.zeros(n)
    for m, b, s in notalar:
        a, e = max(0, int(b * sr)), min(n, int(s * sr))
        if e <= a:
            continue
        t = np.arange(e - a) / sr
        f = 440.0 * 2 ** ((m - 69) / 12)
        x[a:e] += sum(0.6 ** k * np.sin(2 * np.pi * f * (k + 1) * t) for k in range(5)) * np.exp(-2.5 * t)
    return x


def _logit_db(p):
    p = min(max(p, 1e-6), 1 - 1e-6)
    return 10 * math.log10(p / (1 - p))


def baskinlik(p, y, ayar=None):
    """K-047 (b): hedefin baskınlığı (dB), hedef ses düzeyine bakmadan. Ayırmanın kayıttaki hedef payı, aynı
    partisyonun eşit düzeyli sentetik karışımında (hedef gücü = öbürlerinin toplam gücü) aynı ayırmanın verdiği payla
    karşılaştırılır: logit_dB(pay_kayıt) − logit_dB(pay_sentez). Ayırmanın parçaya özgü yanlılığı (ör. Bas'ın
    harmoniklerini üst partilerin şablonlarının alması) böylece düşer; eşit düzeyde ≈ 0 dB. Hesaplanamazsa None."""
    pk = enerji_payi(p["karisim"], y)
    n, sr = len(p["karisim"]), p["sr"]
    eslik = p.get("eslik", set())
    hedef = sentez_ses(p["notalar"].get(p["hedef"], []), n, sr)
    obur = np.zeros(n)
    for lid, ns in p["notalar"].items():
        if lid != p["hedef"]:
            obur += (sentez_piyano if lid in eslik else sentez_ses)(ns, n, sr)
    eh, eo = float(np.dot(hedef, hedef)), float(np.dot(obur, obur))
    if pk is None or eh <= 0 or eo <= 0:
        return None
    q = dict(p)
    q["karisim"] = hedef + obur * math.sqrt(eh / eo)
    ys, _ = yeni_ayir(q, ayar)
    ps = enerji_payi(q["karisim"], ys)
    return _logit_db(pk) - _logit_db(ps)


def baskin_cikis(x, y, alfa):
    """Baskın yolun çıkışı: α·kayıt + (1 − α)·ayrılmış. α = 1 kaydın kendisi (tam atlama). Kotlin: NmfAyirma.ayirHedef."""
    return x.copy() if alfa >= 1 else alfa * x + (1 - alfa) * y


# --------------------------------------------------------------------------------------------------- koşturucu

def olc(parcalar, yontem, ayar=None, kosul="ozgun", log=None):
    satirlar = []
    for d in parcalar:
        t0 = time.time()
        try:
            p = parca_yukle(d)
            if kosul == "esit":
                p = esit_duzey(p)
            if yontem == "karisim":
                y, nd = p["karisim"], (0, len(p["notalar"][p["hedef"]]))
            elif yontem == "mevcut":
                y, nd = mevcut_ayir(p, **(ayar or {}))
            elif yontem == "irm":
                X, R = stft(p["karisim"]), stft(p["ref"])
                M = np.abs(R) ** 2 / (np.abs(R) ** 2 + np.abs(X - R) ** 2 + 1e-12)
                y, nd = istft(X * M, len(p["ref"])), (0, len(p["notalar"][p["hedef"]]))
            else:
                y, nd = yeni_ayir(p, ayar)
            ek = {}
            if yontem == "yeni":
                # K-047 (b): hedef zaten baskınsa ayırma hafifletilir: çıkış = α·kayıt + (1 − α)·ayrılmış
                # (α = 1: kayıt olduğu gibi, artış 0 dB; tur 3)
                aa = {**VARSAYILAN, **(ayar or {})}
                esik = aa["atla_esik_db"]
                b = baskinlik(p, y, ayar) if esik is not None else None
                ek = {"artis_ham": sdr(y, p["ref"]) - sdr(p["karisim"], p["ref"]), "baskinlik_db": b,
                      "atlandi": b is not None and b >= esik}
                if ek["atlandi"]:
                    y = baskin_cikis(p["karisim"], y, aa["baskin_karisim"])
            s0, s1 = sdr(p["karisim"], p["ref"]), sdr(y, p["ref"])
            r = {"parca": p["kimlik"], "parti": p["parti_ad"], "arkaplan_db": p["arkaplan_db"], "rt60": p["rt60"],
                 "eslikli": "Piyano" in p["partiler"], "sdr_karisim": s0, "sdr": s1, "artis": s1 - s0,
                 "si_artis": si_sdr(y, p["ref"]) - si_sdr(p["karisim"], p["ref"]), "nota_bos": nd[0], "nota": nd[1],
                 "sn": time.time() - t0, "hata": None, **ek}
            if not all(math.isfinite(r[k]) for k in ("sdr", "artis")):
                r["hata"] = "sonlu değil"
        except Exception as e:  # değerlendirilemedi (parça)
            r = {"parca": os.path.basename(d), "hata": f"{type(e).__name__}: {e}", "sn": time.time() - t0}
        satirlar.append(r)
        if log:
            print(json.dumps(r, ensure_ascii=False), file=log, flush=True)
    return satirlar


def parti_grubu(ad):
    for g in ("Soprano", "Alto", "Tenor", "Bas"):
        if ad.startswith(g):
            return g
    return ad


def ozet(satirlar):
    """Parti grubu → n, değerlendirilemeyen parça, ortalama/ortanca artış, değ. yok nota oranı."""
    gruplar = {}
    for r in satirlar:
        g = parti_grubu(r["parti"]) if r.get("hata") is None else "?"
        gruplar.setdefault(g, []).append(r)
        gruplar.setdefault("Tümü", []).append(r)
    out = {}
    for g, rs in gruplar.items():
        iyi = [r for r in rs if r.get("hata") is None]
        nb = sum(r["nota_bos"] for r in iyi)
        nn = sum(r["nota"] for r in iyi)
        out[g] = {
            "n": len(rs), "deg_yok_parca": len(rs) - len(iyi),
            "artis_ort": float(np.mean([r["artis"] for r in iyi])) if iyi else None,
            "artis_ortanca": float(np.median([r["artis"] for r in iyi])) if iyi else None,
            "si_artis_ort": float(np.mean([r["si_artis"] for r in iyi])) if iyi else None,
            "sdr_karisim_ort": float(np.mean([r["sdr_karisim"] for r in iyi])) if iyi else None,
            "sdr_ort": float(np.mean([r["sdr"] for r in iyi])) if iyi else None,
            "deg_yok_nota": (nb / nn) if nn else None, "nota": nn,
            # Parça başına bozulan oran (artış < 0); baskın yol (K-047 b) çıkışı α·kayıt + (1 − α)·ayrılmış
            "bozulan_oran": float(np.mean([r["artis"] < 0 for r in iyi])) if iyi else None,
        }
        if iyi and "atlandi" in iyi[0]:
            out[g]["atlanan"] = sum(bool(r["atlandi"]) for r in iyi)
            out[g]["baskinlik_yok"] = sum(r["baskinlik_db"] is None for r in iyi)
            out[g]["artis_ham_ort"] = float(np.mean([r["artis_ham"] for r in iyi]))
            out[g]["bozulan_ham_oran"] = float(np.mean([r["artis_ham"] < 0 for r in iyi]))
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--kok", default=KOK)
    ap.add_argument("--yari", choices=["cift", "tek", "hepsi"], default="tek")
    ap.add_argument("--n", type=int, default=0, help="ilk n parça (0: hepsi)")
    ap.add_argument("--yontem", default="karisim,mevcut,yeni")
    ap.add_argument("--kosul", default="ozgun,esit")
    ap.add_argument("--ayar", default="{}", help="yeni için JSON ayar")
    ap.add_argument("--cikti", required=True)
    ap.add_argument("--paralel", type=int, default=1, help="eşzamanlı süreç sayısı (parça başına)")
    a = ap.parse_args()
    ps = dev_parcalari(a.kok)
    if a.yari != "hepsi":
        ps = yari(ps, a.yari)
    if a.n:
        ps = ps[:a.n]
    ayar = json.loads(a.ayar)
    sonuc = {"yari": a.yari, "n": len(ps), "ayar": {**VARSAYILAN, **ayar}, "tablolar": {}}
    with open(a.cikti + ".jsonl", "w", encoding="utf-8") as log:
        for kosul in a.kosul.split(","):
            for y in a.yontem.split(","):
                if a.paralel > 1:
                    import multiprocessing
                    with multiprocessing.Pool(a.paralel) as havuz:
                        rs = [r for rr in havuz.starmap(olc, [([d], y, ayar if y == "yeni" else None, kosul) for d in ps]) for r in rr]
                    for r in rs:
                        print(json.dumps(r, ensure_ascii=False), file=log, flush=True)
                else:
                    rs = olc(ps, y, ayar if y == "yeni" else None, kosul, log)
                sonuc["tablolar"][f"{kosul}/{y}"] = ozet(rs)
                print(kosul, y, json.dumps(sonuc["tablolar"][f"{kosul}/{y}"]["Tümü"], ensure_ascii=False), flush=True)
    json.dump(sonuc, open(a.cikti, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
