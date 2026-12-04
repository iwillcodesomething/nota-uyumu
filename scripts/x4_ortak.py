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

ETIKET_SURE_SINIRI = 75.0     # kulliyat_ses.performans(sure_siniri=75): ses burada kesilir


def etiket_oku(parca_dizin, duzelt=True):
    """X4 (A) doğru cevabı: ses/etiket.json, kesilen kayıtta ses/etiket_kesik.json'un ek notalarıyla (K-047 a).

    Ses 75 sn'de kesildiyse etiket.json kesik bölümde başlayan notaları tutmaz (kulliyat_ses.performans); düzeltme
    dosyası onları ekler (kulliyat_ses.kesik_etiket; üretim scripts/x4_etiket_kesik.py). etiket.json'u okuyan X2/X3/E2
    ölçümleri değişmez; ek yalnız burada birleşir. duzelt=False: eski etiket (bilgi, `--eski-etiket`).
    Kesilen kayıtta düzeltme dosyası yoksa hata (eski etiketle sessizce ölçülmesin)."""
    et = json.load(open(os.path.join(parca_dizin, "ses", "etiket.json"), encoding="utf-8"))
    et["kesik_ek"] = 0
    if not duzelt or float(et.get("sure", 0.0)) < ETIKET_SURE_SINIRI - 1e-3:
        return et
    yol = os.path.join(parca_dizin, "ses", "etiket_kesik.json")
    if not os.path.exists(yol):
        raise FileNotFoundError(f"{yol} yok: kesilen kayıt için etiket düzeltmesi üretilmemiş "
                                f"(python3 scripts/x4_etiket_kesik.py --kume <dev|test>)")
    ek = json.load(open(yol, encoding="utf-8"))
    if ek.get("parca") != et.get("parca") or ek.get("parti") != et.get("parti"):
        raise ValueError(f"{yol}: etiket.json ile parça/parti uyuşmuyor")
    ekler = ek["ek_notalar"]   # performans()'ın süzgecinin tümleyeni: etiket.json'daki notalarla kesişmez
    et["notalar"] = sorted(et["notalar"] + ekler, key=lambda n: n["bas"])
    et["kesik_ek"] = len(ekler)
    return et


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


def referans_perde_izi(parca_dizin, ozel_kok, hop_sn, notalar=None):
    """RPA için doğru perde izi: (zamanlar, midi_float, sesli_maske); sesli = bir notanın [bas, son) aralığı.
    notalar: sesli maskenin nota listesi (etiket_oku'nun düzeltilmiş listesi; None: etiket.json'unki).
    Sentez yeniden üretilemezse None (o parça RPA'da değerlendirilemedi sayılır)."""
    r = sentez_perde_izi(parca_dizin, ozel_kok)
    if r is None:
        return None
    c, sr, ns = r
    if notalar is not None:
        ns = notalar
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


ATAK_SAPMA_MAKS = 0.12        # kulliyat_ses: şarkıcının atak sapması ≤ 0,12 sn (sonraki nota öncekinin sonundan bu kadar önce başlayabilir)


def etiket_kesik_sonu(etiket):
    """Ses ETIKET_SURE_SINIRI'nda kesildiyse etiket yalnız son ≤ süre − 0,2 sn notaları tutar (kulliyat_ses.performans);
    kesik bölümde başlayan notalar seste VAR, etikette YOK. Dönüş: kesik parçada son etiketli notanın (bas, son), yoksa None.
    nota_olcutu bunu, etikete giremeyecek notalara düşen tahminleri saymamak için kullanır. Yalnız BİLGİ, eski etiketle
    (`--kesik-duzelt`): K-047 a ile ölçüt değişmez, etiket düzeltilir (etiket_oku + etiket_kesik.json)."""
    if not etiket.get("notalar") or float(etiket.get("sure", 0.0)) < ETIKET_SURE_SINIRI - 1e-3:
        return None
    son = max(etiket["notalar"], key=lambda n: n["bas"])
    return float(son["bas"]), float(son["son"])


def nota_olcutu(ref, tah, kesik_sonu=None):
    """M-X4.1: F1 (ana), kesinlik, duyarlık. Değerlendirilemeyen: hiçbir tahmin notasıyla zamanda örtüşmeyen ref notası
    oranı (yöntem o notada çıktı vermedi; bu notalar yine kaçırma sayılır, oran yalnız bilgi içindir).

    kesik_sonu (etiket_kesik_sonu): ses 75 sn'de kesilmiş parçada, son etiketli notadan SONRAKİ (etikette olmayan) notalara
    düşen tahminler sayılmaz: başlangıcı son etiketli notanın başından onset toleransından fazla sonra VE o notanın
    sonundan en çok ATAK_SAPMA_MAKS önce ya da sonra olan tahmin. Böyle bir tahmin hiçbir ref notasıyla eşleşemez; seste
    gerçekten var olan nota etiket kuralı yüzünden yoktur (ölçüt yapıtı, sahte fazla tahmin). Sayılmayan tahmin sayısı
    "n_kesik" alanında."""
    n_kesik = 0
    if kesik_sonu is not None:
        sb, ss = kesik_sonu
        tut = [t for t in tah if not (t[0] > sb + 0.05 and t[0] >= ss - ATAK_SAPMA_MAKS)]
        n_kesik = len(tah) - len(tut)
        tah = tut
    e = nota_eslestir(ref, tah)
    p = e / len(tah) if tah else 0.0
    r = e / len(ref) if ref else 0.0
    f = 2 * p * r / (p + r) if p + r > 0 else 0.0
    bos = sum(1 for (b, s, _, _) in ref if not any(t[0] < s and t[1] > b for t in tah))
    return {"n_ref": len(ref), "n_tah": len(tah), "eslesen": e, "f1": f, "kesinlik": p, "duyarlik": r,
            "deg_yok": bos / len(ref) if ref else 0.0, "hata": hata_siniflari(ref, tah), "n_kesik": n_kesik}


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


# ------------------------------------------------------------------------- nota başı (onset) dedektörü (X4 A)

NB_HOP = 0.01          # kare aralığı (sn); kare k'nin zamanı k · NB_HOP
NB_BAGLAM = 6          # ±6 kare (±60 ms) bağlam yığılır
NB_OZ_ADLARI = ["zarf_db", "zarf_d1", "zarf_d3", "cukur", "tiz_oran", "aki", "guven", "guven_d2", "perde_sicrama",
                "sesli",
                # sürüm 2 ekleri (ilk 10 sütun sürüm 1 ile aynı; model "n_oz" kadarını kullanır)
                "zarf_taban", "aki_dusuk", "aki_orta", "aki_yuksek", "aki_tiz", "perde_sicrama1", "perde_sicrama6",
                # sürüm 3: vibrato (gerçek nota başından sonra vibrato 150–350 ms gecikir; vibrato başlangıcı sahte baş verir)
                "vib_once", "vib_sonra",
                # sürüm 4 (tur 3): aynı perdeli tekrar için hece sınırı ipuçları: tayf şekli (ünlü/formant) değişimi,
                # vibratonun kesilmesi (yeni notada vibrato 150–350 ms gecikir), perde izinde ani kırılma
                "sekil_deg3", "sekil_deg6", "sekil_deg12", "vstd_once", "vstd_sonra", "vstd_oran", "perde_jerk",
                "mfcc_deg6"]
NB_SEKIL_BANT = 24     # 150–6000 Hz log aralıklı bant
NB_MFCC = 8            # şeklin DCT katsayıları 1..8
NB_VSTD_W = 20         # vstd penceresi (kare, 200 ms)


def nb_ozellikler(x16, swift_z, swift_hz, swift_g, n_kare=None):
    """Kare başına (10 ms) nota başı özellikleri, [n_kare, len(NB_OZ_ADLARI)] float32. Yalnız 16 kHz ses ve SwiftF0
    çıktısı (zaman, hz, güven) kullanılır; hepsi kazançtan bağımsız (dB farkı ya da parça içi göreli; kayıt gürültüsü
    sayısal tabanın, −140 dB, üstündeyken).

    zarf_db: 20 ms RMS (dB), parçanın 95. yüzdeliğine göre; zarf_d1/d3: 1 ve 3 karelik artış; cukur: zarf çukuru (dB,
    _cukur 2..12 kare); tiz_oran: 2,5–8 kHz bandı − 0,1–2,5 kHz bandı (dB; ünsüz/nefes gürültüsü); aki: log genlik
    tayfının yarım dalga doğrultulmuş farkı (spektral akı, 0,1–5 kHz), parça ortancasına göre; guven: SwiftF0 güveni;
    guven_d2: 2 karelik güven değişimi; perde_sicrama: |m(k+3) − m(k−3)| (yarım ses, ≤ 3; iki uç da sesli değilse 0);
    sesli: güven ≥ 0,5. Sürüm 2 ekleri: zarf_taban: zarf − parçanın 10. yüzdeliği (gürültü tabanına göre düzey);
    aki_dusuk/orta/yuksek/tiz: 0,1–0,6 / 0,6–2 / 2–5 / 2,5–8 kHz bantlarında ayrı spektral akı; perde_sicrama1/6:
    |m(k+1) − m(k−1)| ve |m(k+6) − m(k−6)|. Sürüm 3: vib_once/vib_sonra: perdenin kare farkının (sesli, |Δ| < 0,5 yarım
    ses) önceki ve sonraki 150 ms'deki RMS'i ×10 (vibrato şiddeti). Sürüm 4 (tur 3; aynı perdeli tekrar): sekil_deg3/6/12
    ve mfcc_deg6 (_nb_sekil_degisim, /5 ölçekli; mfcc ölçeksiz), vstd_once/vstd_sonra (×5), vstd_oran, perde_jerk (×5)
    (_nb_perde_kirilma)."""
    x = np.asarray(x16, dtype=np.float64)
    sr, h, w = 16000, 160, 512
    if n_kare is None:
        n_kare = max(1, len(x) // h)
    pad = np.concatenate([np.zeros(w // 2), x, np.zeros(w)])
    idx = np.arange(n_kare)[:, None] * h + np.arange(w)[None, :]
    fr = pad[idx] * np.hanning(w)[None, :]
    S = np.abs(np.fft.rfft(fr, axis=1))
    f = np.fft.rfftfreq(w, 1 / sr)
    alc, tiz, aki_b = (f >= 100) & (f < 2500), (f >= 2500) & (f < 8000), (f >= 100) & (f < 5000)
    eps = 1e-10
    w2 = 320  # 20 ms RMS zarfı (kare merkezli)
    idx2 = np.clip(np.arange(n_kare)[:, None] * h + np.arange(w2)[None, :] - w2 // 2 + w // 2, 0, len(pad) - 1)
    rms = np.sqrt(np.mean(pad[idx2] ** 2, axis=1))
    db = 20 * np.log10(rms + 1e-7)
    db = np.maximum(db - np.percentile(db, 95), -60.0)
    d1 = np.zeros(n_kare); d1[1:] = db[1:] - db[:-1]
    d3 = np.zeros(n_kare); d3[3:] = db[3:] - db[:-3]
    cuk = _cukur(db, 2, 12)
    e_alc = 10 * np.log10((S[:, alc] ** 2).sum(1) + eps)
    e_tiz = 10 * np.log10((S[:, tiz] ** 2).sum(1) + eps)
    tiz_oran = np.clip(e_tiz - e_alc, -60, 20)
    def _aki(bant):
        L = np.log1p(1000 * S[:, bant] / (S[:, bant].max() + eps))
        a_ = np.zeros(n_kare)
        a_[1:] = np.maximum(L[1:] - L[:-1], 0).sum(1)
        if (a_ > 0).any():
            a_ = a_ / (np.median(a_[a_ > 0]) + eps)
        return np.log1p(a_)
    aki = _aki(aki_b)
    t = np.arange(n_kare) * NB_HOP
    sz = np.asarray(swift_z, dtype=np.float64)
    g = np.interp(t, sz, np.asarray(swift_g, dtype=np.float64), left=0.0, right=0.0)
    hz = np.asarray(swift_hz, dtype=np.float64)
    j = np.clip(np.searchsorted(sz, t), 0, len(sz) - 1)
    m = np.where(hz[j] > 0, 69 + 12 * np.log2(np.maximum(hz[j], 1e-9) / 440.0), 0.0)
    ses = (g >= 0.5) & (m > 0)
    g2 = np.zeros(n_kare); g2[2:] = g[2:] - g[:-2]
    ps = np.zeros(n_kare)
    ai, bi = np.arange(n_kare) - 3, np.arange(n_kare) + 3
    ok = (ai >= 0) & (bi < n_kare)
    ai, bi = np.clip(ai, 0, n_kare - 1), np.clip(bi, 0, n_kare - 1)
    ok &= ses[ai] & ses[bi]
    ps[ok] = np.minimum(np.abs(m[bi] - m[ai])[ok], 3.0)

    def _sicrama(d):
        r = np.zeros(n_kare)
        a_, b_ = np.arange(n_kare) - d, np.arange(n_kare) + d
        k_ = (a_ >= 0) & (b_ < n_kare)
        a_, b_ = np.clip(a_, 0, n_kare - 1), np.clip(b_, 0, n_kare - 1)
        k_ &= ses[a_] & ses[b_]
        r[k_] = np.minimum(np.abs(m[b_] - m[a_])[k_], 3.0)
        return r
    taban = db - np.percentile(db, 10)
    dm = np.zeros(n_kare)
    gec = np.zeros(n_kare)
    dm[1:] = m[1:] - m[:-1]
    gec[1:] = (ses[1:] & ses[:-1] & (np.abs(dm[1:]) < 0.5)).astype(float)
    dm = np.where(gec > 0, dm, 0.0)
    W = 15
    cs2 = np.concatenate([[0.0], np.cumsum(dm * dm)])
    csn = np.concatenate([[0.0], np.cumsum(gec)])
    ii = np.arange(n_kare)
    a0, a1 = np.clip(ii - W, 0, n_kare), ii
    b0, b1 = ii, np.clip(ii + W, 0, n_kare)
    vib_o = np.sqrt((cs2[a1] - cs2[a0]) / np.maximum(csn[a1] - csn[a0], 1.0))
    vib_s = np.sqrt((cs2[b1] - cs2[b0]) / np.maximum(csn[b1] - csn[b0], 1.0))
    s3, s6, s12, mf6 = _nb_sekil_degisim(S, f, n_kare)
    vo, vs, oran, jerk = _nb_perde_kirilma(sz, np.asarray(swift_hz, dtype=np.float64), np.asarray(swift_g, dtype=np.float64),
                                           g, n_kare)
    O = np.stack([db / 10, d1 / 5, d3 / 10, cuk / 5, tiz_oran / 10, aki, g, g2, ps, ses.astype(float),
                  taban / 10, _aki((f >= 100) & (f < 600)), _aki((f >= 600) & (f < 2000)), _aki((f >= 2000) & (f < 5000)),
                  _aki(tiz), _sicrama(1), _sicrama(6), 10 * vib_o, 10 * vib_s,
                  s3 / 5, s6 / 5, s12 / 5, 5 * vo, 5 * vs, oran, 5 * jerk, mf6], axis=1)
    return O.astype(np.float32)


def _nb_perde_kirilma(sz, shz, sg, g, n_kare):
    """Sürüm 4: vibrato kesilmesi ve perde kırılması. SwiftF0 örneklerinden sesli olanlar (güven ≥ 0,5, hz > 0) midi'ye
    çevrilir ve kare ızgarasına doğrusal ara değerlenir (m); kare sesli: kare güveni ≥ 0,5 ve sağdaki ilk SwiftF0 örneği
    sesli. vstd_once/vstd_sonra: önceki / sonraki 20 karede (200 ms; en az 14'ü sesli) doğrusal eğilimden arındırılmış
    perdenin std'si (yarım ses; pencere parçadan taşarsa 0); vstd_oran = ln((önce + 0,02) / (sonra + 0,02)) (gerçek tekrarda
    önceki notanın vibratosu var, yeni notada yok); perde_jerk: |m(k+1) − 2·m(k) + m(k−1)| (üçü sesli; ≤ 1)."""
    t = np.arange(n_kare) * NB_HOP
    ses_s = (sg >= 0.5) & (shz > 0)
    if ses_s.sum() > 1:
        ms = 69 + 12 * np.log2(np.maximum(shz[ses_s], 1e-9) / 440.0)
        m = np.interp(t, sz[ses_s], ms)
    else:
        m = np.zeros(n_kare)
    j = np.clip(np.searchsorted(sz, t), 0, len(sz) - 1)
    ses = (g >= 0.5) & ses_s[j]
    W = NB_VSTD_W
    std = np.zeros(n_kare + 1)   # std[a]: [a, a + W) penceresi
    if n_kare >= W:
        from numpy.lib.stride_tricks import sliding_window_view
        Mw = sliding_window_view(m, W)
        Sw = sliding_window_view(ses, W).astype(np.float64)
        x = np.arange(W, dtype=np.float64)
        c = Sw.sum(1)
        cs = np.maximum(c, 1.0)
        xo_ = (Sw * x).sum(1) / cs
        yo = (Sw * Mw).sum(1) / cs
        dx = (x[None, :] - xo_[:, None]) * Sw
        dy = (Mw - yo[:, None]) * Sw
        sxx = (dx * dx).sum(1)
        sxy = (dx * dy).sum(1)
        syy = (dy * dy).sum(1)
        v = np.where(sxx > 0, syy - sxy * sxy / np.where(sxx > 0, sxx, 1.0), syy) / cs
        s_ = np.where(c >= W * 0.7, np.sqrt(np.maximum(v, 0.0)), 0.0)
        std[:len(s_)] = s_
    i = np.arange(n_kare)
    vo = np.where(i - W >= 0, std[np.clip(i - W, 0, n_kare)], 0.0)
    vs = np.where(i + W <= n_kare, std[np.clip(i, 0, n_kare)], 0.0)
    oran = np.log((vo + 0.02) / (vs + 0.02))
    jerk = np.zeros(n_kare)
    if n_kare >= 3:
        ok = ses[2:] & ses[1:-1] & ses[:-2]
        jerk[1:-1] = np.where(ok, np.minimum(np.abs(m[2:] - 2 * m[1:-1] + m[:-2]), 1.0), 0.0)
    return vo, vs, oran, jerk


def _nb_sekil_degisim(S, f, n_kare):
    """Sürüm 4: tayf şekli değişimi. Güç tayfı 24 log aralıklı banda (150–6000 Hz, kenarlar geomspace) toplanır, dB'ye
    çevrilir ve karenin bant ortalaması çıkarılır (kazançtan bağımsız şekil: ünlü formantları). Sessiz kareler (0,1–5 kHz
    enerjisi parçanın 95. yüzdeliğinin 45 dB altında) 0 sayılır. sekil_degW: sonraki W karenin ortalama şekli ile önceki W
    karenin ortalama şekli arasındaki RMS farkı (dB; iki pencereden biri parçanın dışına taşıyorsa 0); mfcc_deg6: aynısı
    şeklin DCT-II katsayılarında (1..8, /24), W = 6. Aynı perdeli tekrarda hece değişir (başka ünlü, ünsüz), vibrato
    şekli az değiştirir."""
    P = S.astype(np.float64) ** 2
    kenar = np.geomspace(150.0, 6000.0, NB_SEKIL_BANT + 1)
    B = np.stack([P[:, (f >= kenar[i]) & (f < kenar[i + 1])].sum(1) for i in range(NB_SEKIL_BANT)], axis=1)
    L = 10 * np.log10(B + 1e-10)
    L = L - L.mean(1, keepdims=True)
    enerji = 10 * np.log10(P[:, (f >= 100) & (f < 5000)].sum(1) + 1e-10)
    sessiz = enerji < np.percentile(enerji, 95) - 45
    q = np.arange(NB_SEKIL_BANT)
    C = np.stack([np.cos(np.pi * k * (q + 0.5) / NB_SEKIL_BANT) for k in range(1, NB_MFCC + 1)], axis=1)
    L = np.where(sessiz[:, None], 0.0, L)
    M = L @ C / NB_SEKIL_BANT

    def degisim(F, W):
        cs = np.concatenate([np.zeros((1, F.shape[1])), np.cumsum(F, 0)])
        i = np.arange(n_kare)
        a0, a1 = np.clip(i - W, 0, n_kare), i
        b0, b1 = i + 1, np.clip(i + 1 + W, 0, n_kare)
        on = (cs[a1] - cs[a0]) / np.maximum(a1 - a0, 1)[:, None]
        so = (cs[b1] - cs[b0]) / np.maximum(b1 - b0, 1)[:, None]
        d = np.sqrt(((so - on) ** 2).mean(1))
        d[(a1 - a0 < W) | (b1 - b0 < W)] = 0
        return d
    return degisim(L, 3), degisim(L, 6), degisim(L, 12), degisim(M, 6)


def nb_yigin(O, baglam=NB_BAGLAM):
    """Kare özelliklerini ±baglam kare ile yan yana yığar: [n, (2·baglam + 1) · k]; kenarlar ilk/son kareyle doldurulur."""
    n = len(O)
    return np.concatenate([O[np.clip(np.arange(n) + d, 0, n - 1)] for d in range(-baglam, baglam + 1)], axis=1)


def nb_etiket(n_kare, baslar, yaricap=2):
    """Hedef: ref nota başına ±yaricap kare içindeki kareler 1 (yaricap 2 → ±20 ms)."""
    y = np.zeros(n_kare, dtype=np.float32)
    for b in baslar:
        k = int(round(b / NB_HOP))
        y[max(0, k - yaricap):min(n_kare, k + yaricap + 1)] = 1.0
    return y


def nb_olasilik(model, O):
    """model: {"baglam", "ort", "olcek", "W1", "b1", "W2", "b2"} (W1 yoksa lojistik: "w", "b") → kare başına olasılık."""
    O = np.asarray(O)[:, :model.get("n_oz", 10)]
    X = (nb_yigin(O, model.get("baglam", NB_BAGLAM)) - np.asarray(model["ort"])) / np.asarray(model["olcek"])
    if "W1" in model:
        H = np.maximum(X @ np.asarray(model["W1"]) + np.asarray(model["b1"]), 0.0)
        z = H @ np.asarray(model["W2"]).reshape(-1) + float(model["b2"])
    else:
        z = X @ np.asarray(model["w"]) + float(model["b"])
    return 1.0 / (1.0 + np.exp(-np.clip(z, -30, 30)))


def nb_tepeler(p, esik, yaricap=5):
    """p'nin ±yaricap karedeki en büyüğü olan ve ≥ esik kareleri (indeks)."""
    from scipy.ndimage import maximum_filter1d
    p = np.asarray(p, dtype=np.float64)
    mx = maximum_filter1d(p, size=2 * yaricap + 1, mode="nearest")
    return np.nonzero((p >= esik) & (p >= mx))[0]


def nb_uygula(notalar, zaman_nb, p_nb, ayar=None, perde=None):
    """Bölütleyici çıktısına öğrenilmiş nota başını uygular → yeni nota listesi [(bas, son, midi, güven)].

    1) Yaslama: her notanın başı [bas − yasla_once, bas + yasla_sonra] içindeki en büyük p tepesine (≥ yasla_esik)
       taşınır (yasla_secim "en_yakin": pencerede bas'a en yakın tepe); tepe yoksa yerinde kalır. 2) Bölme: notanın içinde (kenarlardan ≥ bol_kenar_sn içeride) p tepesi
       ≥ bol_esik varsa nota orada bölünür (aynı perdeli tekrar). Önceki notanın sonu sonrakinin başını geçmez.
    Sürüm 2 ekleri (hepsi isteğe bağlı; varsayılanlar kapalı, eski davranış aynı):
    - yasla_secim "uzaklik": pencerede p − yasla_ceza · |t − bas| en büyük olan tepe (güçlü ama biraz uzak gerçek baş,
      yakındaki zayıf "perde oturması" tepesine yeğlenir).
    - bosluk_yasla_sn > 0: yaslama penceresinde tepe yoksa ve önceki (başka perdeli) bölütleyici notası bu notadan en çok
      bosluk_yasla_sn önce bitiyorsa baş, önceki notanın sonuna (+ bosluk_yasla_kayma_sn) alınır (legato perde
      değişiminde SwiftF0 güveni düşer; bölütleyici başı güvensiz geçiş boşluğunun sonuna koyar, gerçek baş boşluğun başındadır).
    - birlestir_esik > 0: art arda aynı perdeli iki nota (arada ≤ birlestir_bosluk_sn) ikincinin başında (±kanit_sn)
      p < birlestir_esik ise birleşir (bölütleyicinin zarf çukurundan gelen vibrato/titreşim kaynaklı sahte bölmesi).
    - kisa_sn > 0: kısa geçiş parçaları (süre < kisa_sn, komşusuna ≤ birlestir_bosluk_sn): başında p < kisa_esik ise
      önceki notaya katılır (portamento/geçiş perdesi); başında p ≥ kisa_esik iken sonraki (başka perdeli) notanın
      başında p < kisa_ileri_esik ise sonraki nota bu parçanın başından başlar (atakta yanlış perdeli kısa parça).
    Sürüm 3 (tur 4, aynı perdeli tekrar; perde = (z, hz, g) SwiftF0 izi gerekir, yoksa atlanır):
    - tekrar_bol_esik > 0: temizlikten sonra notanın içindeki (kenarlardan ≥ bol_kenar_sn) p tepesi ≥ tekrar_bol_esik,
      bol_esik'in altında da olsa, VİBRATO YENİDEN BAŞLIYORSA bölünür: tepeden sonraki 30–180 ms'de doğrusal eğilimden
      arındırılmış perde std'si ≤ tekrar_vstd_cent (yeni notada vibrato 150–350 ms gecikir; aynı notanın içinde
      sürer) ve tepeden önceki 30–250 ms ile sonraki 30–180 ms'nin ortanca perde farkı ≤ tekrar_dc_cent (vibrato
      ortasındaki sahte tepe ya da perde kayması değil). Özellikler `nb_tekrar_ozellik`."""
    a = {"bol_esik": 0.5, "bol_kenar_sn": 0.08, "yasla_esik": 0.3, "yasla_once_sn": 0.06, "yasla_sonra_sn": 0.08,
         "yasla_secim": "en_buyuk", "min_sn": 0.06, "yasla_ceza": 1.0,
         "birlestir_esik": 0.0, "birlestir_bosluk_sn": 0.03, "kanit_sn": 0.03,
         "kisa_sn": 0.0, "kisa_esik": 0.5, "kisa_ileri_esik": 0.9, "bosluk_yasla_sn": 0.0, "bosluk_yasla_kayma_sn": 0.0,
         "tekrar_bol_esik": 0.0, "tekrar_vstd_cent": 2.0, "tekrar_dc_cent": 8.0}
    a.update(ayar or {})
    zaman_nb = np.asarray(zaman_nb, dtype=np.float64)
    p_nb = np.asarray(p_nb, dtype=np.float64)
    if not notalar or len(p_nb) == 0:
        return list(notalar)
    tep = nb_tepeler(p_nb, min(a["bol_esik"], a["yasla_esik"]))
    tz, tp = zaman_nb[tep], p_nb[tep]
    out = []
    onceki = None
    for (b, e, m, g) in notalar:
        bas = b
        sec = np.nonzero((tz >= b - a["yasla_once_sn"]) & (tz <= b + a["yasla_sonra_sn"]) & (tp >= a["yasla_esik"]))[0]
        if (not len(sec) and a["bosluk_yasla_sn"] > 0 and onceki is not None and onceki[2] != m
                and 0 < b - onceki[1] <= a["bosluk_yasla_sn"]):
            bas = onceki[1] + a["bosluk_yasla_kayma_sn"]   # desteksiz perde değişimi: geçiş boşluğunun başına
        onceki = (b, e, m)
        if len(sec):
            if a["yasla_secim"] == "en_yakin":
                bas = float(tz[sec[np.argmin(np.abs(tz[sec] - b))]])
            elif a["yasla_secim"] == "uzaklik":
                bas = float(tz[sec[np.argmax(tp[sec] - a["yasla_ceza"] * np.abs(tz[sec] - b))]])
            else:
                bas = float(tz[sec[np.argmax(tp[sec])]])
        kes = [bas]
        for i in np.nonzero((tz >= bas + a["bol_kenar_sn"]) & (tz <= e - a["bol_kenar_sn"]) & (tp >= a["bol_esik"]))[0]:
            if tz[i] - kes[-1] >= a["bol_kenar_sn"]:
                kes.append(float(tz[i]))
        kes.append(e)
        for u, v in zip(kes[:-1], kes[1:]):
            if v - u >= a["min_sn"]:
                out.append((u, v, m, g))
    out.sort(key=lambda o: o[0])
    for i in range(len(out) - 1):
        if out[i][1] > out[i + 1][0]:
            out[i] = (out[i][0], out[i + 1][0], out[i][2], out[i][3])
    out = [o for o in out if o[1] - o[0] >= a["min_sn"]]
    if a["birlestir_esik"] > 0 or a["kisa_sn"] > 0:
        out = _nb_temizle(out, zaman_nb, p_nb, a)
    if a["tekrar_bol_esik"] > 0 and perde is not None:
        out = _nb_tekrar_bol(out, zaman_nb, p_nb, perde, a)
    return out


def nb_perde_kare(z, hz, g, n_kare):
    """Kare (NB_HOP) başına MIDI (güven ≥ 0,5 sesli SwiftF0 karelerinin arasında doğrusal ara değer) ve sesli bayrağı
    (karenin zamanına searchsorted ile düşen SwiftF0 karesi sesli mi)."""
    z, hz, g = np.asarray(z, np.float64), np.asarray(hz, np.float64), np.asarray(g, np.float64)
    t = np.arange(n_kare) * NB_HOP
    ok = (g >= 0.5) & (hz > 0)
    m = 69.0 + 12.0 * np.log2(np.maximum(hz, 1e-9) / 440.0)
    mm = np.interp(t, z[ok], m[ok]) if ok.sum() > 1 else np.zeros(n_kare)
    j = np.clip(np.searchsorted(z, t), 0, len(z) - 1)
    return mm, ok[j]


def _std_egilimsiz(y):
    """Doğrusal eğilimden arındırılmış std (np.polyfit 1. derece artıkları, np.std); < 4 örnekte 0."""
    n = len(y)
    if n < 4:
        return 0.0
    x = np.arange(n, dtype=np.float64)
    xo_, yo = x.mean(), float(np.mean(y))
    eg = float(np.sum((x - xo_) * (y - yo)) / np.sum((x - xo_) ** 2))
    r = y - (yo + eg * (x - xo_))
    return float(np.sqrt(np.mean((r - r.mean()) ** 2)))


def nb_tekrar_ozellik(mm, ses, j):
    """Kare j'de (aday tekrar başı): (sonraki 30–180 ms perde std'si cent, önceki 30–250 ms ile ortanca perde farkı cent).
    Pencereler: önce [j − 25, j − 3), sonra [j + 3, j + 18); yalnız sesli kareler. Ortanca farkı iki pencerede de > 3
    sesli kare yoksa 0."""
    n = len(mm)
    i0, i1 = max(0, j - 25), max(1, j - 3)
    k0, k1 = min(n - 1, j + 3), min(n, j + 18)
    once = mm[i0:i1][ses[i0:i1]] if i1 > i0 else np.zeros(0)
    sonra = mm[k0:k1][ses[k0:k1]] if k1 > k0 else np.zeros(0)
    dc = 100.0 * (float(np.median(sonra)) - float(np.median(once))) if len(once) > 3 and len(sonra) > 3 else 0.0
    return 100.0 * _std_egilimsiz(sonra), dc


def _nb_tekrar_bol(out, zaman_nb, p_nb, perde, a):
    """nb_uygula sürüm 3 (tekrar_bol_esik; açıklama nb_uygula'da)."""
    z, hz, g = perde
    n = len(p_nb)
    mm, ses = nb_perde_kare(z, hz, g, n)
    tep = nb_tepeler(p_nb, a["tekrar_bol_esik"])
    r = []
    for (b, e, m, gv) in out:
        kes = [b]
        for i in tep:
            t = float(zaman_nb[i])
            if t < b + a["bol_kenar_sn"] or t > e - a["bol_kenar_sn"] or t - kes[-1] < a["bol_kenar_sn"]:
                continue
            vs, dc = nb_tekrar_ozellik(mm, ses, int(i))
            if vs <= a["tekrar_vstd_cent"] and abs(dc) <= a["tekrar_dc_cent"]:
                kes.append(t)
        kes.append(e)
        for u, v in zip(kes[:-1], kes[1:]):
            if v - u >= a["min_sn"]:
                r.append((u, v, m, gv))
    return r


def _nb_kanit(zaman_nb, p_nb, t, w):
    """t ± w içindeki en büyük nota başı olasılığı."""
    i0, i1 = np.searchsorted(zaman_nb, [t - w - 1e-9, t + w + 1e-9])
    return float(p_nb[i0:i1].max()) if i1 > i0 else 0.0


def _nb_temizle(out, zaman_nb, p_nb, a):
    """nb_uygula sürüm 2 sonrası temizlik (birlestir_esik, kisa_sn; açıklama nb_uygula'da)."""
    out = [list(o) for o in out]
    bos, w = a["birlestir_bosluk_sn"], a["kanit_sn"]
    kanit = lambda t: _nb_kanit(zaman_nb, p_nb, t, w)  # noqa: E731
    if a["birlestir_esik"] > 0:
        r = [out[0]]
        for o in out[1:]:
            q = r[-1]
            if q[2] == o[2] and o[0] - q[1] <= bos and kanit(o[0]) < a["birlestir_esik"]:
                q[1] = o[1]
            else:
                r.append(o)
        out = r
    if a["kisa_sn"] > 0:
        r = []
        i = 0
        while i < len(out):
            o = out[i]
            if o[1] - o[0] < a["kisa_sn"]:
                k = kanit(o[0])
                if k < a["kisa_esik"] and r and o[0] - r[-1][1] <= bos:
                    r[-1][1] = o[1]          # geçiş parçası: önceki notaya katılır
                    i += 1
                    continue
                if (k >= a["kisa_esik"] and i + 1 < len(out) and out[i + 1][2] != o[2]
                        and out[i + 1][0] - o[1] <= bos and kanit(out[i + 1][0]) < a["kisa_ileri_esik"]):
                    out[i + 1][0] = o[0]     # atakta yanlış perdeli kısa parça: sonraki nota buradan başlar
                    i += 1
                    continue
            r.append(o)
            i += 1
        out = r
    return [tuple(o) for o in out]
