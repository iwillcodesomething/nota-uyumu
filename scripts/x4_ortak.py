#!/usr/bin/env python3
"""EK3 X4 (A) araştırma ölçümleri için ortak parçalar. Yalnız numpy/scipy; ağır kütüphaneler (torch, onnxruntime)
kullanan perde kaynakları x4_nota_olc.py'de tembel yüklenir. Ürün kodu değildir; ağ çağrısı yoktur (R-1).

İçerik:
- Basic Pitch ham çıktılarının not hattı: `core/.../transcribe/BasicPitch.kt` (`notes`, `frameToTime`) ve
  `VoiceSplitter.monophonic` birebir Python aktarımı (uygulamadaki "tek parti kaydı" zinciri = taban çizgisi).
- Perde izinden nota bölütleme (SwiftF0 vb. + Basic Pitch onset'leri): araştırma prototipi `perdeden_notalar`.
- Doğru cevap: etiket.json'dan nota listesi ve sentezdeki perde izinin aynısı (`kulliyat_ses._perde_izi`).
- Ölçütler: nota doğruluğu (perde + başlangıç ±50 ms, birebir eşleme; F1, kesinlik, duyarlık) ve RPA ±50 c.
"""
import json
import math
import os
import sys
import wave

import numpy as np

# ---------------------------------------------------------------------------------------------------- ses

def wav_oku(yol):
    """16 bit mono WAV → (float32 [-1, 1], sr). KulliyatVeri.wav ile aynı ölçek (/32768)."""
    with wave.open(yol, "rb") as w:
        sr, n, ch, sw = w.getframerate(), w.getnframes(), w.getnchannels(), w.getsampwidth()
        b = w.readframes(n)
    if sw != 2:
        raise ValueError(f"16 bit değil: {yol}")
    x = np.frombuffer(b, dtype="<i2").astype(np.float32) / 32768.0
    if ch > 1:
        x = x.reshape(-1, ch).mean(axis=1)
    return x, sr


def yeniden_ornekle(x, sr, hedef):
    if sr == hedef:
        return np.asarray(x, dtype=np.float32)
    from scipy.signal import resample_poly
    g = math.gcd(int(sr), int(hedef))
    return resample_poly(np.asarray(x, dtype=np.float64), hedef // g, sr // g).astype(np.float32)


# ------------------------------------------------------------------------------------------ Basic Pitch

BP_SR = 22050
BP_HOP = 256
BP_NPITCH = 88
BP_MIDI0 = 21
BP_ANNOT_N = (BP_SR // BP_HOP) * 2          # 172
BP_AUDIO_N = BP_SR * 2 - BP_HOP             # 43844
BP_OLAP_FR = 30
BP_OLAP_LEN = BP_OLAP_FR * BP_HOP           # 7680
BP_HOP_SIZE = BP_AUDIO_N - BP_OLAP_LEN      # 36164
BP_MAGIC = 0.0018
BP_ONSET_THR = 0.5
BP_FRAME_THR = 0.3
BP_MIN_NOTE_LEN = int(round(127.7 / 1000.0 * (BP_SR / BP_HOP)))  # 11
BP_ENERGY_TOL = 11
SES_MIN_MIDI, SES_MAX_MIDI = 36, 84          # VoiceSplitter.VOICE_MIN/MAX_MIDI


def bp_pencereler(audio):
    padded = np.zeros(BP_OLAP_LEN // 2 + len(audio), dtype=np.float32)
    padded[BP_OLAP_LEN // 2:] = audio
    out = []
    i = 0
    while i < len(padded):
        w = np.zeros(BP_AUDIO_N, dtype=np.float32)
        n = min(BP_AUDIO_N, len(padded) - i)
        w[:n] = padded[i:i + n]
        out.append(w)
        i += BP_HOP_SIZE
    return out


def bp_birlestir(ciktilar, ozgun_uzunluk):
    """ciktilar: pencere başına [172, k] diziler → [n, k] (BasicPitch.unwrap)."""
    n_olap = BP_OLAP_FR // 2
    parcalar = [c[n_olap:BP_ANNOT_N - n_olap] for c in ciktilar]
    tum = np.concatenate(parcalar, axis=0)
    n = min(len(tum), int(ozgun_uzunluk / BP_HOP_SIZE * (BP_ANNOT_N - BP_OLAP_FR)))
    return tum[:n]


def bp_kare_zamani(f):
    f = np.asarray(f, dtype=np.float64)
    ozgun = f * BP_HOP / BP_SR
    kayma = (BP_HOP / BP_SR) * (BP_ANNOT_N - BP_AUDIO_N / BP_HOP) + BP_MAGIC
    return ozgun - kayma * np.floor(f / BP_ANNOT_N)


def _onset_cikar(onsets, frames, n_diff=2):
    n = len(frames)
    diff = np.full_like(frames, np.inf)
    for k in range(1, n_diff + 1):
        onceki = np.zeros_like(frames)
        onceki[k:] = frames[:-k]
        diff = np.minimum(diff, frames - onceki)
    diff[diff < 0] = 0
    diff[:n_diff] = 0
    md, mo = diff.max(), onsets.max()
    d = mo * diff / md if md > 0 else np.zeros_like(diff)
    return np.maximum(onsets, d)


def bp_notalar(note, onset, onset_thr=BP_ONSET_THR, frame_thr=BP_FRAME_THR, min_len=BP_MIN_NOTE_LEN,
               min_midi=None, max_midi=None, melodia=True):
    """BasicPitch.notes (output_to_notes_polyphonic) aktarımı → [(bas_sn, son_sn, midi, genlik)]."""
    n = len(note)
    if n < 3:
        return []
    frames = np.array(note, dtype=np.float32)
    onsets = np.array(onset, dtype=np.float32)
    lo = max(0, min(BP_NPITCH, min_midi - BP_MIDI0)) if min_midi is not None else 0
    hi = max(0, min(BP_NPITCH, max_midi - BP_MIDI0)) if max_midi is not None else BP_NPITCH
    frames[:, :lo] = 0; frames[:, hi:] = 0
    onsets[:, :lo] = 0; onsets[:, hi:] = 0
    onsets = _onset_cikar(onsets, frames)
    v = onsets[1:-1]
    tepe = (v >= onset_thr) & (v > onsets[:-2]) & (v > onsets[2:])
    tt, pp = np.nonzero(tepe)
    baslar = list(zip((tt + 1).tolist(), pp.tolist()))[::-1]
    enerji = frames.copy()
    olaylar, genlik = [], []
    for start, f in baslar:
        if start >= n - 1:
            continue
        i, k = start + 1, 0
        while i < n - 1 and k < BP_ENERGY_TOL:
            k = k + 1 if enerji[i, f] < frame_thr else 0
            i += 1
        i -= k
        if i - start <= min_len:
            continue
        enerji[start:i, max(0, f - 1):f + 2] = 0
        olaylar.append((start, i, f))
        genlik.append(float(frames[start:i, f].mean()) if i > start else 0.0)
    if melodia:
        satir_max = enerji.max(axis=1)
        while True:
            bt = int(np.argmax(satir_max))
            if satir_max[bt] <= frame_thr:
                break
            bf = int(np.argmax(enerji[bt]))
            enerji[bt, bf] = 0
            i, k = bt + 1, 0
            while i < n - 1 and k < BP_ENERGY_TOL:
                k = k + 1 if enerji[i, bf] < frame_thr else 0
                enerji[i, max(0, bf - 1):bf + 2] = 0
                i += 1
            i_son, ileri_son = i - 1 - k, i
            i, k = bt - 1, 0
            while i > 0 and k < BP_ENERGY_TOL:
                k = k + 1 if enerji[i, bf] < frame_thr else 0
                enerji[i, max(0, bf - 1):bf + 2] = 0
                i -= 1
            i_bas = i + 1 + k
            a, b = max(0, i), min(n - 1, ileri_son)
            satir_max[a:b + 1] = enerji[a:b + 1].max(axis=1)
            if i_son - i_bas <= min_len:
                continue
            olaylar.append((i_bas, i_son, bf))
            genlik.append(float(frames[i_bas:i_son, bf].mean()) if i_son > i_bas else 0.0)
    out = [(float(bp_kare_zamani(s)), float(bp_kare_zamani(e)), f + BP_MIDI0, g) for (s, e, f), g in zip(olaylar, genlik)]
    out.sort(key=lambda o: (o[0], -o[2]))
    return out


def monofonik(olaylar, min_sure=0.09):
    """VoiceSplitter.monophonic aktarımı: güçlü nota kalır, örtüşen zayıf olanlar kırpılır/atılır, tekrarlar birleşir."""
    sirali = sorted(olaylar, key=lambda e: -(e[3] * (e[1] - e[0])))
    kalan = []
    for (s0, e0, m, g) in sirali:
        s, en, at = s0, e0, False
        for (ks, ke, _, _) in kalan:
            if ke <= s or ks >= en:
                continue
            if ks <= s and ke >= en:
                at = True
            elif ks <= s:
                s = ke
            elif ke >= en:
                en = ks
            elif ks - s >= en - ke:
                en = ks
            else:
                s = ke
            if at or en - s < min_sure:
                at = True
                break
        if not at and en - s >= min_sure:
            kalan.append((s, en, m, g))
    kalan.sort(key=lambda e: e[0])
    out = []
    for n in kalan:
        if out and out[-1][2] == n[2] and n[0] - out[-1][1] <= 0.06:
            o = out[-1]
            out[-1] = (o[0], max(o[1], n[1]), o[2], o[3])
        else:
            out.append(n)
    return out


def bp_kontur_f0(kontur):
    """Basic Pitch kontur çıktısı [n, 264] (27,5 Hz'den 3 kutu/yarım ses) → (f0_hz, güven): tepe çevresinde ağırlıklı ortalama."""
    n, k = kontur.shape
    i = np.argmax(kontur, axis=1)
    lo = np.clip(i - 1, 0, k - 1); hi = np.clip(i + 1, 0, k - 1)
    a, b, c = kontur[np.arange(n), lo], kontur[np.arange(n), i], kontur[np.arange(n), hi]
    agirlik = a + b + c + 1e-9
    kutu = (lo * a + i * b + hi * c) / agirlik
    midi = 21 + kutu / 3.0
    f0 = 440.0 * 2 ** ((midi - 69) / 12)
    return f0, b


# ------------------------------------------------------------------------------------------ doğru cevap

def referans_notalar(etiket):
    """Temiz kayıt için doğru notalar: (bas, son, midi, gerçek_merkez_cent_mutlak). Temizde hata yok (merkez = doğal + kayma)."""
    out = []
    for n in etiket["notalar"]:
        merkez = n["dogal_cent"] + n["kayma_cent"]
        out.append((n["bas"], n["son"], n["midi"], 100.0 * n["midi"] + merkez))
    return out


def _kulliyat_moduller():
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import kulliyat_nota as kn
    import kulliyat_ses as ks
    return kn, ks


def sentez_perde_izi(parca_dizin, ozel_kok, sure_siniri=75.0):
    """Temiz kaydın sentezindeki örnek başına perde izini (cent, A4 = 0) birebir yeniden üretir.

    etiket.json'daki zamanlar 4 basamağa yuvarlı olduğundan izi etiketten kurmak rastgele sayı akışını kaydırır (vibrato
    fazı tutmaz). Bu yüzden parça kulliyat_uret'teki gibi yeniden kurulur (bilgi.json tohumu; Bach için music21 kaynağı
    <ozel_kok>/kulliyat/kaynak altında), `kulliyat_ses.performans(ses_uret=False)` koşulur ve hedef partinin temiz
    SesNota listesi ile şarkıcısı yakalanır. Dönüş: (c_örnek, sr, notalar) ya da kaynak yoksa None."""
    kn, ks = _kulliyat_moduller()
    bilgi = json.load(open(os.path.join(parca_dizin, "bilgi.json"), encoding="utf-8"))
    kimlik, tohum = bilgi["kimlik"], bilgi["tohum"]
    if bilgi["kaynak"] == "bach":
        mxl = os.path.join(ozel_kok, "kulliyat", "kaynak", "music21", "music21", "corpus", "bach", kimlik[len("bach-"):] + ".mxl")
        if not os.path.exists(mxl):
            return None
        p = kn.bach_oku(open(mxl, "rb").read(), kimlik, tohum)
    else:
        p = kn.prosedurel(tohum)
    kayit_nota, kayit_sar = [], []
    eski_nota, eski_ras = ks.SesNota, ks.Sarkici.rastgele

    class _Nota(eski_nota):
        def __init__(self, *a, **k):
            super().__init__(*a, **k)
            kayit_nota.append(self)

    def _ras(rnd, tini):
        s = eski_ras(rnd, tini)
        kayit_sar.append(s)
        return s
    ks.SesNota, ks.Sarkici.rastgele = _Nota, staticmethod(_ras)
    try:
        pf = ks.performans(p, tohum + 2, sure_siniri=sure_siniri, ses_uret=False)
    finally:
        ks.SesNota, ks.Sarkici.rastgele = eski_nota, staticmethod(eski_ras)
    et = pf.etiket
    k = len(kayit_nota) // 2           # temiz_n, sonra hatali_n (ses_uret=False iken başka SesNota üretilmez)
    temiz = kayit_nota[:k]
    sar = next(s for s in kayit_sar if s.tohum == et["sarkici"]["tohum"])
    toplam = max(n.son for n in temiz) + 1.0
    if sure_siniri:
        toplam = min(toplam, sure_siniri)
    N = int(toplam * et["sr"])
    kayitli = json.load(open(os.path.join(parca_dizin, "ses", "etiket.json"), encoding="utf-8"))["notalar"]
    if [(n["midi"], n["bas"], n["son"]) for n in kayitli] != [(n["midi"], n["bas"], n["son"]) for n in et["notalar"]]:
        return None  # külliyat başka bir üretici sürümüyle yazılmış: yeniden üretim etiketle aynı değil
    c = ks._perde_izi(N, sorted(temiz, key=lambda n: n.bas), sar, et["sr"], np.random.default_rng(sar.tohum))
    return c, et["sr"], et["notalar"]


def referans_perde_izi(parca_dizin, ozel_kok, hop_sn):
    """RPA için doğru perde izi: (zamanlar, midi_float, sesli_maske); sesli = bir notanın [bas, son) aralığı.
    Sentez yeniden üretilemezse None (o parça RPA'da değerlendirilemedi sayılır)."""
    r = sentez_perde_izi(parca_dizin, ozel_kok)
    if r is None:
        return None
    c, sr, ns = r
    N = len(c)
    zaman = np.arange(0, N / sr, hop_sn)
    idx = np.minimum((zaman * sr).astype(np.int64), N - 1)
    midi = 69.0 + c[idx] / 100.0
    sesli = np.zeros(len(zaman), dtype=bool)
    for n in ns:
        sesli |= (zaman >= n["bas"]) & (zaman < n["son"])
    return zaman, midi, sesli


# ------------------------------------------------------------------------------------------------ ölçüt

def nota_eslestir(ref, tah, onset_tol=0.05, perde_tol_cent=50.0):
    """Birebir eşleme (mir_eval onset-only ile aynı ölçüt; açgözlü, en küçük başlangıç farkından).
    ref: (bas, son, midi, merkez_cent_mutlak); tah: (bas, son, midi, ...). Perde: |100·midi_tah − merkez| ≤ tol.
    Dönüş: eşleşen çift sayısı."""
    ciftler = []
    tb = np.array([t[0] for t in tah]) if tah else np.zeros(0)
    for i, r in enumerate(ref):
        if len(tb) == 0:
            break
        yakin = np.nonzero(np.abs(tb - r[0]) <= onset_tol + 1e-9)[0]
        for j in yakin:
            if abs(100.0 * tah[j][2] - r[3]) <= perde_tol_cent:
                ciftler.append((abs(tb[j] - r[0]), i, int(j)))
    ciftler.sort()
    ri, tj, n = set(), set(), 0
    for _, i, j in ciftler:
        if i in ri or j in tj:
            continue
        ri.add(i); tj.add(j); n += 1
    return n


def nota_olcutu(ref, tah):
    """M-X4.1: F1 (ana), kesinlik, duyarlık. Değerlendirilemeyen: hiçbir tahmin notasıyla zamanda örtüşmeyen ref notası
    oranı (yöntem o notada çıktı vermedi; bu notalar yine kaçırma sayılır, oran yalnız bilgi içindir)."""
    e = nota_eslestir(ref, tah)
    p = e / len(tah) if tah else 0.0
    r = e / len(ref) if ref else 0.0
    f = 2 * p * r / (p + r) if p + r > 0 else 0.0
    bos = sum(1 for (b, s, _, _) in ref if not any(t[0] < s and t[1] > b for t in tah))
    return {"n_ref": len(ref), "n_tah": len(tah), "eslesen": e, "f1": f, "kesinlik": p, "duyarlik": r,
            "deg_yok": bos / len(ref) if ref else 0.0, "hata": hata_siniflari(ref, tah)}


def hata_siniflari(ref, tah, onset_tol=0.05):
    """Kaçırılan ref notalarının sınıfı (tanı için): dogru | perde (başlangıç tutuyor, perde yanlış) | gec / erken
    (aynı perdeli örtüşen tahmin var, başlangıcı ±tol dışında) | birlesik (aynı perdeli tahmin bu notadan önce başlıyor:
    tekrarlanan nota birleşmiş) | yok."""
    c = {"dogru": 0, "perde": 0, "gec": 0, "erken": 0, "birlesik": 0, "yok": 0}
    for (b, s, m, _) in ref:
        if any(abs(q[0] - b) <= onset_tol and q[2] == m for q in tah):
            c["dogru"] += 1
            continue
        if any(abs(q[0] - b) <= onset_tol for q in tah):
            c["perde"] += 1
            continue
        ayni = [q for q in tah if q[2] == m and q[0] < s and q[1] > b]
        if not ayni:
            c["yok"] += 1
            continue
        q = min(ayni, key=lambda q: abs(q[0] - b))
        c["birlesik" if q[0] < b - onset_tol and q[1] > b + onset_tol else ("gec" if q[0] > b else "erken")] += 1
    return c


def rpa(ref_zaman, ref_midi, ref_sesli, tah_zaman, tah_hz, tah_sesli, tol_cent=50.0):
    """M-X4.2: RPA ±50 c (mir_eval tanımı: ref sesli karelerde; tahmin sessizse doğru sayılmaz).
    Tahmin en yakın kareden alınır. Değerlendirilemeyen: ref sesli iken tahminin sessiz olduğu kare oranı (kaçırma sayılır)."""
    tah_zaman = np.asarray(tah_zaman); tah_hz = np.asarray(tah_hz, dtype=np.float64)
    j = np.clip(np.searchsorted(tah_zaman, ref_zaman), 1, len(tah_zaman) - 1)
    j = np.where(np.abs(tah_zaman[j - 1] - ref_zaman) <= np.abs(tah_zaman[j] - ref_zaman), j - 1, j)
    hz = tah_hz[j]; ses = np.asarray(tah_sesli)[j] & (hz > 0)
    tm = np.where(hz > 0, 69 + 12 * np.log2(np.maximum(hz, 1e-9) / 440.0), np.nan)
    m = ref_sesli
    dogru = ses & (np.abs(tm - ref_midi) * 100 <= tol_cent)
    ham = (hz > 0) & (np.abs(tm - ref_midi) * 100 <= tol_cent)
    n = int(m.sum())
    return {"n_kare": n, "rpa": float((dogru & m).sum() / n) if n else 0.0,
            "rpa_ham": float((ham & m).sum() / n) if n else 0.0,
            "rpa_oktavsiz": float((ses & m & (np.abs(((tm - ref_midi) * 100 + 600) % 1200 - 600) <= tol_cent)).sum() / n) if n else 0.0,
            "deg_yok": float((m & ~ses).sum() / n) if n else 0.0}


# ------------------------------------------------------------------------------- perde izinden nota (prototip)

def _hareketli_ort(x, gecerli, w):
    if w <= 1:
        return x.copy()
    k = np.ones(w)
    xs = np.convolve(np.where(gecerli, x, 0.0), k, "same")
    ns = np.convolve(gecerli.astype(float), k, "same")
    return np.where(ns > 0, xs / np.maximum(ns, 1e-9), np.nan)


def zarf_db(x, sr, hop_sn=0.01, pencere_sn=0.02):
    """Geniş bant RMS zarfı (dB) [hop_sn] aralıkla: (zamanlar, dB)."""
    h, w = int(round(hop_sn * sr)), int(round(pencere_sn * sr))
    n = max(1, (len(x) - w) // h + 1)
    idx = np.arange(n)[:, None] * h + np.arange(w)[None, :]
    e = np.sqrt(np.mean(np.asarray(x, dtype=np.float64)[np.minimum(idx, len(x) - 1)] ** 2, axis=1))
    return np.arange(n) * hop_sn + pencere_sn / 2, 20 * np.log10(e + 1e-9)


def _cukur(db, w0, w1):
    """Her karede zarf çukuru: min(önceki [w0, w1] karedeki en büyük, sonraki [w0, w1] karedeki en büyük) − kendisi (dB)."""
    from scipy.ndimage import maximum_filter1d
    L = w1 - w0 + 1
    mx = maximum_filter1d(db, size=L, mode="nearest")          # merkezli
    kay = (w0 + w1) // 2
    once = np.concatenate([np.full(kay, db[0]), mx[:-kay]]) if kay > 0 else mx
    sonra = np.concatenate([mx[kay:], np.full(kay, db[-1])]) if kay > 0 else mx
    return np.maximum(0.0, np.minimum(once, sonra) - db)


def perdeden_notalar(zaman, hz, guven, onset=None, zarf=None, ayar=None):
    """Prototip bölütleyici: perde izi (+ Basic Pitch onset matrisi, + zarf) → [(bas, son, midi, güven)].

    1) Sesli kareler: güven ≥ esik, 36–84 midi. 2) Vibrato bastırma: ~1 vibrato periyodu (yumusat_sn) hareketli ortalama.
    3) Viterbi, durumlar {sessiz, 36..84}: yayım ((m − s)/σ)², perde değişimi cezası λ. 4) Aynı perdeli koşular arasındaki
    kısa sessizlik (< bosluk_sn) köprülenir. 5) Başlangıç kanıtı: kare başına skor = zarf çukuru/10 dB + aynı perdedeki
    Basic Pitch onset'i; koşu içinde skor tepesi ≥ bol_esik ise tekrarlanan nota diye bölünür. 6) Perde değişimi
    sınırı isteğe bağlı olarak ±yasla_sn içindeki en büyük skora yaslanır (varsayılan kapalı). 7) Bütün sınırlar sabit
    bas_kayma kadar öne alınır (perde değişiminin izde geç görünmesi: yankı ve portamento; duman kümesinde −40 ms).
    8) Kısa (< min_sn) parçalar atılır."""
    # Varsayılanlar duman kümesinde (dev, 7–10 parça, SwiftF0) küçük ızgarayla seçildi (örneklem içi; x4_nota_olc
    # --atla-duman ile tam ölçüm bu parçaları dışarıda bırakır). Denenip seçilmeyenler: yumusat_sn 0,03/0,17, lam 6,
    # bol_esik 1,0/2,0, skor tepesine yaslama (yasla, ±60/100 ms), zarf yükselişine yaslama (yukselis): hepsi F1'i düşürdü.
    a = {"esik": 0.5, "yumusat_sn": 0.08, "sigma": 0.35, "lam": 12.0, "sessiz_ceza": 4.0, "min_sn": 0.09,
         "bosluk_sn": 0.15, "bol_esik": 1.5, "bol_kenar_sn": 0.1, "yasla_sn": 0.06, "cukur_db": 10.0, "onset_agirlik": 1.0,
         "yasla": False, "bol": True, "bas_kayma": -0.04,
         "yukselis": False, "yukselis_db": 6.0, "yukselis_once_sn": 0.12, "yukselis_sonra_sn": 0.04}
    a.update(ayar or {})
    zaman = np.asarray(zaman, dtype=np.float64) + a["bas_kayma"]
    hz = np.asarray(hz, dtype=np.float64)
    guven = np.asarray(guven, dtype=np.float64)
    T = len(zaman)
    if T == 0:
        return []
    dt = float(np.median(np.diff(zaman))) if T > 1 else 0.01
    m = np.where(hz > 0, 69 + 12 * np.log2(np.maximum(hz, 1e-9) / 440.0), np.nan)
    sesli = (guven >= a["esik"]) & np.isfinite(m) & (m >= SES_MIN_MIDI - 0.5) & (m <= SES_MAX_MIDI + 0.5)
    w = max(1, int(round(a["yumusat_sn"] / dt)))
    ms = _hareketli_ort(np.nan_to_num(m), sesli, w)
    durumlar = np.arange(SES_MIN_MIDI, SES_MAX_MIDI + 1)
    S = len(durumlar) + 1
    yay = np.empty((T, S))
    d = (np.nan_to_num(ms)[:, None] - durumlar[None, :]) / a["sigma"]
    yay[:, 1:] = np.where(sesli[:, None], np.minimum(d * d, 50.0), a["sessiz_ceza"] * 3)
    yay[:, 0] = np.where(sesli, a["sessiz_ceza"] * 3, 0.0)
    gecis = np.full((S, S), a["lam"])
    np.fill_diagonal(gecis, 0.0)
    gecis[0, 1:] = a["lam"] * 0.5
    gecis[1:, 0] = a["lam"] * 0.5
    D = yay[0].copy()
    geri = np.zeros((T, S), dtype=np.int32)
    for t in range(1, T):
        c = D[:, None] + gecis
        geri[t] = np.argmin(c, axis=0)
        D = c[geri[t], np.arange(S)] + yay[t]
    yol = np.empty(T, dtype=np.int32)
    yol[-1] = int(np.argmin(D))
    for t in range(T - 1, 0, -1):
        yol[t - 1] = geri[t, yol[t]]
    kosular = []
    s = 0
    for t in range(1, T + 1):
        if t == T or yol[t] != yol[s]:
            if yol[s] != 0:
                kosular.append([zaman[s], zaman[t - 1] + dt, int(durumlar[yol[s] - 1])])
            s = t
    birlesik = []
    for k in kosular:
        if birlesik and birlesik[-1][2] == k[2] and k[0] - birlesik[-1][1] < a["bosluk_sn"]:
            birlesik[-1][1] = k[1]
        else:
            birlesik.append(k)
    # başlangıç kanıtı (ortak 10 ms ızgara)
    izg = np.arange(0.0, zaman[-1] + dt + 0.2, 0.01)
    cuk = np.zeros(len(izg))
    yuk = None
    if zarf is not None:
        zt, zdb = zarf
        cuk = np.interp(izg, zt, _cukur(np.asarray(zdb), 2, 12)) / a["cukur_db"]
        zi = np.interp(izg, zt, np.asarray(zdb))
        yuk = np.zeros(len(izg))
        yuk[3:] = zi[3:] - zi[:-3]          # 30 ms'deki dB artışı (zaman: artışın sonu)
    on_mat = None
    if onset is not None:
        oz, om = onset
        j = np.clip(np.searchsorted(oz, izg), 0, len(oz) - 1)
        on_mat = np.asarray(om)[j] * a["onset_agirlik"]

    def skor(p):
        v = cuk.copy()
        if on_mat is not None and 0 <= p - BP_MIDI0 < on_mat.shape[1]:
            v = v + on_mat[:, p - BP_MIDI0]
        return v

    out = []
    for bas, son, p in birlesik:
        sk = skor(p)
        kesimler = [bas]
        if a["yukselis"] and yuk is not None:
            i0, i1 = np.searchsorted(izg, [bas - a["yukselis_once_sn"], bas + a["yukselis_sonra_sn"]])
            if i1 > i0 and yuk[i0:i1].max() >= a["yukselis_db"]:
                kesimler[0] = float(izg[i0 + int(np.argmax(yuk[i0:i1]))]) - 0.03
        elif a["yasla"]:
            i0, i1 = np.searchsorted(izg, [bas - a["yasla_sn"], bas + a["yasla_sn"]])
            if i1 > i0:
                kesimler[0] = float(izg[i0 + int(np.argmax(sk[i0:i1]))])
        if a["bol"]:
            i0, i1 = np.searchsorted(izg, [kesimler[0] + a["bol_kenar_sn"], son - a["bol_kenar_sn"]])
            if i1 - i0 > 2:
                v = sk[i0:i1]
                tp = np.nonzero((v[1:-1] >= a["bol_esik"]) & (v[1:-1] >= v[:-2]) & (v[1:-1] > v[2:]))[0] + 1
                son_kesim = kesimler[0]
                for q in tp:
                    t_ = float(izg[i0 + q])
                    if t_ - son_kesim >= a["bol_kenar_sn"]:
                        kesimler.append(t_)
                        son_kesim = t_
        kesimler.append(son)
        for b, e in zip(kesimler[:-1], kesimler[1:]):
            if e - b >= a["min_sn"]:
                i0, i1 = np.searchsorted(zaman, [b, e])
                g = float(np.mean(guven[i0:i1])) if i1 > i0 else 0.0
                out.append((float(b), float(e), p, g))
    out.sort(key=lambda o: o[0])
    # önceki notanın sonu sonrakinin başını geçmesin
    for i in range(len(out) - 1):
        if out[i][1] > out[i + 1][0]:
            out[i] = (out[i][0], out[i + 1][0], out[i][2], out[i][3])
    return [o for o in out if o[1] - o[0] >= a["min_sn"]]
