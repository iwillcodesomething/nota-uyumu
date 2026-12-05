#!/usr/bin/env python3
"""v5 sızıntı (b) — hazır AEC adaylarının çevrimdışı vekil ölçümü (ön-kayıt `docs/olcumler/v5-sizinti-b-onkayit.md`).

Telifsiz sentetik örnek: korist (kulliyat_ses sentezi + oda) + referans (hoca sesi / piyano; kontrol_refustu_kulliyat
tarifiyle) → saat kayması → hoparlör bandı + doyma → ayrı oda tepkisi → toplam + pembe gürültü → mikrofon modeli → kodek.
Bileşenler ayrı tutulur: korist hedefi (mikrofon modelinden geçmiş korist) ve "susar" karışımı (aynı sızıntı + gürültü,
korist yok). Hizalama bilinir: AEC'ye verilen referans çalınan sinyaldir (ofset + kayma uygulanmış referans dosyası).

Adaylar dış ikili olarak çağrılır (ham float32 ref, mik → çıktı):
  speex:  <speex_aec> ref mik cik sr kare L onisleme gecis ileri [bastir bastir_etkin]   (SpeexDSP mdf/preprocess, BSD-3)
  webrtc: <webrtc_aec> ref mik cik sr gecis ileri                                       (WebRTC AEC3, BSD-3 + abseil Apache-2.0)
  kotlin: jvmTest SizintiCikarmaOlcum (SIZINTI_B_DIZIN) ile önceden yazılmış çıktılar (--kotlin-dizin)
İkililer paket yöneticisinden alınan kaynaktan yerelde derlenir (ön-kayıt §1); bu depoya girmez.

Ölçüler: ERLE (susar karışımında, referansın etkin olduğu 20 ms karelerde, P(mik)/P(çıktı)), ölçek değişmez SDR (karışımda
çıktı ↔ korist hedefi; ±25 ms gecikme taraması) ve ΔSDR. Yalnız dev eserleri.

Kullanım: python3 -I scripts/sizinti_b_olc.py --speex BIN [--webrtc BIN] [--n 24] [--cikti DIZIN]
"""
import argparse, json, math, os, random, subprocess, sys, tempfile, time

import numpy as np
from scipy.signal import resample_poly

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402
import kontrol_kulliyat as kk  # noqa: E402

SR = ks.SR
REF_TURLERI = ["tek_parti_piyano", "tutti_piyano", "partili_hoca", "diger_partiler_piyano", "yalniz_piyano"]
HOPARLOR = {"telefon": ((300, 450), (6000, 8000), (2.0, 3.0)), "bluetooth": ((70, 120), (12000, 16000), (1.1, 1.6)),
            "dizustu": ((180, 280), (9000, 12000), (1.5, 2.2))}
SURE_SINIR = 60.0


def _guc(x):
    return ks._aktif_guc(x, SR) or 1e-12


def _ffmpeg(*a):
    subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-y", *a], check=True)


def kodek(x, bicim, kbps):
    """float → kodek → float (aynı uzunluk). wav: 16 bit nicemleme."""
    if bicim == "wav":
        return np.round(np.clip(x, -1, 1) * 32767) / 32767
    with tempfile.TemporaryDirectory() as td:
        w, y = os.path.join(td, "g.wav"), os.path.join(td, "g." + bicim)
        ks.wav_yaz(w, x, SR)
        kod = ["-c:a", "aac", "-b:a", f"{kbps}k"] if bicim == "m4a" else ["-c:a", "libopus", "-b:a", f"{kbps}k", "-ar", "48000"]
        _ffmpeg("-i", w, "-map_metadata", "-1", *kod, y)
        p = subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-i", y, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                           check=True, capture_output=True)
    z = np.frombuffer(p.stdout, dtype="<f4").astype(np.float64)
    return np.pad(z, (0, max(0, len(x) - len(z))))[: len(x)]


def hoparlor(x, hp, lp, doyma):
    N = len(x)
    L = ks._L(N)
    f = np.fft.rfftfreq(L, 1 / SR) + 1e-3
    H = (f / hp) ** 2 / np.sqrt(1 + (f / hp) ** 4) / np.sqrt(1 + (f / lp) ** 8)
    y = np.fft.irfft(np.fft.rfft(x, L) * H, L)[:N]
    y /= (np.max(np.abs(y)) or 1.0)
    return np.tanh(doyma * y) / math.tanh(doyma)


def referans(eser, korist_lid, tur, rh, lead, sure):
    """kontrol_refustu_kulliyat.referans_uret ile aynı tarif (hoca sesi farklı tını tohumu + piyano)."""
    N = int(sure * SR)
    egim = rh.uniform(0.55, 1.1)

    def vokal(l):
        sar = ks.Sarkici.rastgele(rh, ks.tini_ad(l["ad"]))
        sar.kayma_cent_dk = 0.0
        nl = kk._notalar_uret(eser, l["id"], sar, sar.tohum)
        ns = [ks.SesNota(c["midi"], c["bas"] + lead, c["son"] + lead, c["sesli"], c["dogal"], c["legato"], c["sozlu"])
              for c in nl if c["bas"] + lead < sure - 0.1]
        y = ks.sentezle(ns, sar, SR, np.random.default_rng(sar.tohum), sure, egim=egim)[:N]
        return np.pad(y, (0, N - len(y)))

    def piyano(lidler):
        ns = []
        for l in eser.skor["partiler"]:
            if l["id"] in lidler:
                ns += [ks.SesNota(m, eser.esle(b) + lead, eser.esle(b + d) + lead - 0.04) for (m, b, d, *_r) in eser.notalar[l["id"]]
                       if eser.esle(b) + lead < sure - 0.1]
        y = ks.eslik_sentezle(ns, SR, sure)[:N] if ns else np.zeros(N)
        return np.pad(y, (0, N - len(y)))

    vok = eser.partiler
    es = [l["id"] for l in eser.skor["partiler"] if l["parti"] == kn.ESLIK]
    if tur == "tek_parti_piyano":
        sv, pi = [l for l in vok if l["id"] == korist_lid], [l["id"] for l in vok] + es
    elif tur == "tutti_piyano":
        sv, pi = list(vok), [l["id"] for l in vok] + es
    elif tur == "partili_hoca":
        sv, pi = list(vok), []
    elif tur == "diger_partiler_piyano":
        sv, pi = [l for l in vok if l["id"] != korist_lid], [l["id"] for l in vok if l["id"] != korist_lid] + es
    else:
        sv, pi = [], [l["id"] for l in vok] + es
    ref = np.zeros(N)
    for l in sv:
        v = vokal(l)
        ref += v * math.sqrt(10 ** (rh.uniform(-1.5, 1.5) / 10) / _guc(v)) * 0.1
    if pi:
        p = piyano(set(pi))
        if sv:
            p *= math.sqrt(_guc(ref) * 10 ** (rh.uniform(-8.0, -3.0) / 10) / _guc(p))
        ref += p
    return ref * (0.8 / (np.max(np.abs(ref)) or 1.0))


def ornek(eser, i, tohum):
    """Dönüş: sözlük (16 kHz ve 22,05 kHz: ref, mik, mik_susar, hedef, etkin) + üstveri."""
    rnd = random.Random(tohum)
    nrng = np.random.default_rng(tohum)
    rh = random.Random(tohum ^ 0x40CA)
    hedef = rnd.choice(eser.partiler)
    sar = ks.Sarkici.rastgele(rnd, ks.tini_ad(hedef["ad"]))
    sar.kayma_cent_dk = 0.0
    ortam = ks.Ortam.rastgele(rnd)
    ortam.snr_db, ortam.rt60, ortam.drr_db = rnd.uniform(28, 40), rnd.uniform(0.2, 0.9), rnd.uniform(0.0, 8.0)
    tur = REF_TURLERI[i % 5]
    h_ad = ["telefon", "bluetooth", "dizustu"][(i // 5) % 3]
    (hp0, hp1), (lp0, lp1), (d0, d1) = HOPARLOR[h_ad]
    hp, lp, doy = rnd.uniform(hp0, hp1), rnd.uniform(lp0, lp1), rnd.uniform(d0, d1)
    hop_drr = rnd.uniform(-4.0, 4.0)
    k_bicim, k_kbps = [("m4a", rnd.choice([64, 96, 128])), ("ogg", rnd.randint(24, 32)), ("wav", None)][i % 3]
    r_bicim = "ogg" if rnd.random() < 0.30 else "wav"
    duzey = rnd.uniform(-6.0, 12.0)
    hiz = 1.0 + rnd.choice([-1, 1]) * rnd.uniform(0.0001, 0.001)
    lead = rh.uniform(0.3, 2.0)
    ofset = rnd.uniform(0.5, 3.0)
    sure_ref = min(eser.sure, SURE_SINIR) + lead + 0.5
    ref = referans(eser, hedef["id"], tur, rh, lead, sure_ref)
    if r_bicim == "ogg":
        ref = kodek(ref, "ogg", rnd.randint(24, 32))
    Lrec = ofset + sure_ref / hiz + 0.5
    N = int(Lrec * SR)
    # çalınan sinyal (kayıt zaman çizgisinde): hizalanmış referans
    n0 = int(ofset * SR)
    poz = np.arange(N - n0) * hiz
    calan = np.zeros(N)
    calan[n0:] = np.interp(poz, np.arange(len(ref)), ref, right=0.0)
    # korist (eser zamanı → kayıt zamanı: ofset + (e + lead)/hiz)
    nl = kk._notalar_uret(eser, hedef["id"], sar, sar.tohum)
    ns = []
    for c in nl:
        if not c["var"]:
            continue
        b, s = ofset + (c["bas"] + lead) / hiz, ofset + (c["son"] + lead) / hiz
        if s < Lrec - 0.6:
            ns.append(ks.SesNota(c["midi"], b, s, c["sesli"], c["dogal"], c["legato"], c["sozlu"]))
    xk = ks.sentezle(ns, sar, SR, np.random.default_rng(sar.tohum), Lrec)[:N]
    xk = np.pad(xk, (0, N - len(xk)))
    xk = ks._evrisim(xk, ks.oda_tepkisi(ortam.rt60, SR, nrng, ortam.drr_db))
    xh = ks._evrisim(hoparlor(calan, hp, lp, doy), ks.oda_tepkisi(ortam.rt60, SR, nrng, hop_drr))
    xh *= math.sqrt(_guc(xk) / 10 ** (duzey / 10) / _guc(xh))
    _, g = ks.gurultu_ekle(xk + xh, ortam.snr_db, nrng, SR, ayri=True)
    olc = 0.5 / (np.max(np.abs(ks.mikrofon(xk + xh + g, ortam, SR))) or 1.0)
    hedef_s = ks.mikrofon(xk, ortam, SR) * olc
    mik = kodek(ks.mikrofon(xk + xh + g, ortam, SR) * olc, k_bicim, k_kbps)
    mik_s = kodek(ks.mikrofon(xh + g, ortam, SR) * olc, k_bicim, k_kbps)
    ust = {"ornek": i, "eser": eser.p.kimlik, "tur": tur, "hoparlor": h_ad, "rt60": round(ortam.rt60, 3), "duzey_db": round(duzey, 2),
           "kodek": f"{k_bicim}{k_kbps or ''}", "ref_kodek": r_bicim, "kayma": round(hiz - 1, 6), "sure_sn": round(Lrec, 2)}
    out = {}
    for sr, (u, d) in ((16000, (160, 441)), (SR, (1, 1))):
        rs = (lambda x: resample_poly(x, u, d)) if u != d else (lambda x: x)
        out[sr] = {"ref": rs(calan), "mik": rs(mik), "mik_s": rs(mik_s), "hedef": rs(hedef_s)}
    return ust, out


def _kareler(x, sr, ms=20):
    k = int(sr * ms / 1000)
    n = len(x) // k
    return (x[: n * k] ** 2).reshape(n, k).mean(1)


def erle(mik_s, cik, ref, sr):
    pr, pm, pc = _kareler(ref, sr), _kareler(mik_s, sr), _kareler(cik, sr)
    n = min(len(pr), len(pm), len(pc))
    et = pr[:n] > pr[:n].max() * 1e-4
    return 10 * math.log10(pm[:n][et].sum() / max(pc[:n][et].sum(), 1e-20))


def si_sdr(y, s, sr):
    """Ölçek değişmez SDR; gecikme ±25 ms içinde çapraz ilinti tepesinden (AEC/son süzgeç gecikmesi)."""
    n = len(y)
    L = 1 << int(math.ceil(math.log2(2 * n)))
    cc = np.fft.irfft(np.fft.rfft(y, L) * np.conj(np.fft.rfft(s, L)), L)
    m = int(0.025 * sr)
    adaylar = np.r_[cc[: m + 1], cc[-m:]]
    k = int(np.argmax(adaylar))
    lag = k if k <= m else k - len(adaylar)
    ss = np.roll(s, lag)
    a = np.dot(y, ss) / (np.dot(ss, ss) or 1e-20)
    e = y - a * ss
    return 10 * math.log10((a * a * np.dot(ss, ss)) / (np.dot(e, e) or 1e-20))


def calistir(bin_, ref, mik, sr, arg):
    with tempfile.TemporaryDirectory() as td:
        a, b, c = (os.path.join(td, n) for n in ("r.f32", "m.f32", "c.f32"))
        ref.astype("<f4").tofile(a)
        mik.astype("<f4").tofile(b)
        p = subprocess.run([bin_, a, b, c, str(sr), *map(str, arg)], check=True, capture_output=True, text=True)
        sn = float(p.stderr.split("sure_sn")[-1].split()[0]) if "sure_sn" in p.stderr else float("nan")
        return np.fromfile(c, dtype="<f4").astype(np.float64)[: len(mik)], sn


def yapilandirmalar(g):
    out = []
    if g.speex:
        for sr in (16000, SR):
            kare = 256 if sr == 16000 else 512   # Kotlin portuyla aynı (radix-2, ≈ 20 ms)
            for Ls in (0.25, 0.5):
                for pp in (0, 1):
                    for gec in (1, 2):
                        for il in (0, 10):
                            if sr == SR and (gec == 1 or il == 0 or Ls != 0.5):
                                continue
                            out.append((f"speex sr{sr//1000} L{Ls} pp{pp} g{gec} il{il}", g.speex, sr,
                                        [kare, int(Ls * sr), pp, gec, int(il * sr / 1000)]))
    if g.webrtc:
        for gec in (1, 2):
            for il in (0, 10):
                out.append((f"webrtc-aec3 sr16 g{gec} il{il}", g.webrtc, 16000, [gec, int(il * 16)]))
    return out


def _is(is_):
    """Bir örnek: üret, yaz, (gerekirse) adayları koş. Dönüş: satırlar."""
    i, kaynak, g, yap = is_
    eser = kk._yukle(g.tohum, kaynak)
    t0 = time.time()
    ust, s = ornek(eser, i, g.tohum + i)
    od = os.path.join(g.cikti, f"o{i:03d}")
    os.makedirs(od, exist_ok=True)
    for sr, d in s.items():
        for k, v in d.items():
            v.astype("<f4").tofile(os.path.join(od, f"{k}_{sr}.f32"))
    with open(os.path.join(od, "ust.json"), "w") as f:
        json.dump(ust, f)
    satir = []
    if not g.yalniz_uret:
        for sr, d in s.items():
            ust[f"sdr_giris_{sr}"] = si_sdr(d["mik"], d["hedef"], sr)
        for ad, bin_, sr, arg in yap:
            d = s[sr]
            cik, sn = calistir(bin_, d["ref"], d["mik"], sr, arg)
            cik_s, _ = calistir(bin_, d["ref"], d["mik_s"], sr, arg)
            r = dict(ust, yap=ad, erle=erle(d["mik_s"], cik_s, d["ref"], sr), sdr=si_sdr(cik, d["hedef"], sr),
                     sdr_giris=ust[f"sdr_giris_{sr}"], sure_sn_islem=sn)
            r["dsdr"] = r["sdr"] - r["sdr_giris"]
            satir.append(r)
    print(f"o{i:03d} {ust['tur']} {ust['hoparlor']} rt60 {ust['rt60']} düzey {ust['duzey_db']} {ust['kodek']} "
          f"{time.time() - t0:.1f} sn", flush=True)
    return satir


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--speex")
    a.add_argument("--webrtc")
    a.add_argument("--n", type=int, default=12)
    a.add_argument("--is", dest="is_sayisi", type=int, default=3)
    a.add_argument("--tohum", type=int, default=5822)
    a.add_argument("--pro", type=int, default=60)
    a.add_argument("--cikti", default=os.path.join(kk.VERI, "kontrol-refustu", "sizinti-b"))
    a.add_argument("--yalniz-uret", action="store_true", help="örnekleri (f32) yaz, aday koşma (Kotlin ölçümü için)")
    a.add_argument("--yalniz-olc", action="store_true", help="--cikti/sonuc.json'dan yalnız özet")
    g = a.parse_args()
    if g.yalniz_olc:
        with open(os.path.join(g.cikti, "sonuc.json")) as f:
            ozet(json.load(f))
        return
    os.makedirs(g.cikti, exist_ok=True)
    kaynaklar = [k for k in kk.havuz(kk.BACH, g.tohum, g.pro) if kn.kume(k[0]) == "dev"]
    yap = yapilandirmalar(g)
    isler = [(i, kaynaklar[(i * 7 + 3) % len(kaynaklar)], g, yap) for i in range(g.n)]
    if g.is_sayisi > 1:
        from concurrent.futures import ProcessPoolExecutor
        with ProcessPoolExecutor(g.is_sayisi) as h:
            satir = [r for rr in h.map(_is, isler) for r in rr]
    else:
        satir = [r for x in isler for r in _is(x)]
    if g.yalniz_uret:
        return
    with open(os.path.join(g.cikti, "sonuc.json"), "w") as f:
        json.dump(satir, f)
    ozet(satir)


def ozet(satir):
    print(f"{'yapılandırma':40s} {'ERLE med':>8s} {'ERLE p10':>8s} {'SDR med':>8s} {'ΔSDR med':>8s} {'ΔSDR min':>8s} {'sn/dk':>6s}")
    for ad in dict.fromkeys(r["yap"] for r in satir):
        rr = [r for r in satir if r["yap"] == ad]
        e = np.array([r["erle"] for r in rr])
        s = np.array([r["sdr"] for r in rr])
        d = np.array([r["dsdr"] for r in rr])
        hz = np.nansum([r["sure_sn_islem"] for r in rr]) / sum(r["sure_sn"] for r in rr) * 60
        print(f"{ad:40s} {np.median(e):8.1f} {np.percentile(e, 10):8.1f} {np.median(s):8.1f} {np.median(d):8.1f} "
              f"{d.min():8.1f} {hz:6.3f}")


if __name__ == "__main__":
    main()
