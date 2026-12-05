#!/usr/bin/env python3
"""X5 aile 2 (bayrak q): öğrenilmiş karar için EK eğitim parçaları (sentetik, telifsiz; dış API yok).

Üretici `x5_kulliyat.py`'nin kendisi (`parca_uret` + `performans`, aynı sürüm); yalnız kimlik öneki (`x5q-`) ve tohum aralığı
(700000+) farklı. Kimlikler dev (tek ve çift yarı) ve test kümesinin kimlikleriyle çakışamaz: önek farklı, ayrıca betik
mevcut dev/test manifestlerindeki kimliklere ve tohumlara karşı denetler. Çıktı testdata-ozel/x5/egitim-q (commit edilmez).

--zor (ana oturum bilgisi, #59: gerçek kayıtta haksız ceza sentetikten çok yüksek): gerçekçi bozulmalı ikinci küme
`egitim-qz` (kimlik `x5qz-`, tohum 800000+): (1) her notaya önceki perdeden kayarak giriş (legato olmasa da, olasılık 0,8;
hızlı notada sürenin %25–55'i, yavaşta en çok 120 ms), (2) yankılı oda (RT60 0,8–2,0 sn, DRR −6…2 dB), (3) MP3 sıkıştırma
(ffmpeg libmp3lame 48–128 kbit/sn, yeniden çözülür). Temiz ve hatalı sürüm aynı bozulmayı alır; etiketler değişmez.
Gerçek kayıtla eğitim YOK.

Kullanım: python3 scripts/x5q_egitim_kulliyat.py --sayi 120 [--is 2] [--zor]
"""
import argparse, json, os, random, subprocess, sys, tempfile, time
from concurrent.futures import ProcessPoolExecutor

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x5_kulliyat as xk  # noqa: E402
import kulliyat_ses as ks  # noqa: E402

KUME = "egitim-q"
TOHUM0 = 700_000
KUME_ZOR = "egitim-qz"
TOHUM0_ZOR = 800_000
_ozgun_perde_izi = xk._perde_izi


def _perde_izi_zor(n_ornek, notalar, sar, sr, rng):
    """x5_kulliyat._perde_izi + her notaya önceki perdeden kayarak giriş (scoop / portamento; legato olmasa da)."""
    import numpy as np
    r = random.Random(int(sar.tohum) + 17)
    yeni = []
    for j, n in enumerate(notalar):
        if j > 0 and not n.legato and r.random() < 0.8:
            sure = n.son - n.bas
            g = sure * r.uniform(0.25, 0.55) if sure < xk.HIZLI_SN else min(0.12, sure * r.uniform(0.1, 0.3))
            n = xk.X5Nota(n.midi, n.bas, n.son, n.sesli, n.merkez_cent, True, n.unsuz, gecis=g)
        yeni.append(n)
    return _ozgun_perde_izi(n_ornek, yeni, sar, sr, rng)


def _ortam_zor(rnd):
    return ks.Ortam(rt60=rnd.uniform(0.8, 2.0), snr_db=rnd.uniform(10, 30), arkaplan_db=rnd.uniform(-20, -3),
                    drr_db=rnd.uniform(-6, 2), mik_hp=rnd.uniform(120, 300), mik_lp=rnd.uniform(6500, 9000),
                    mik_tepe_hz=rnd.uniform(2000, 4000), mik_tepe_db=rnd.uniform(2, 6))


def _mp3(yol, kbit):
    with tempfile.TemporaryDirectory() as d:
        m = os.path.join(d, "a.mp3"); w = os.path.join(d, "a.wav")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", yol, "-codec:a", "libmp3lame", "-b:a", f"{kbit}k", m], check=True)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", m, "-ac", "1", "-ar", str(xk.SR), "-sample_fmt", "s16", w], check=True)
        os.replace(w, yol)


def _parca_zor(is_):
    # yalnız bu işçi sürecinde: perde izi ve oda ortamı bozulmalı (fonksiyonlar çağrı anında modülden okunur)
    ks._perde_izi = _perde_izi_zor
    ks.Ortam.rastgele = staticmethod(_ortam_zor)
    sonuc = xk._parca(is_)
    tohum, kimlik, kume, cikti = is_
    kbit = random.Random(tohum).choice([48, 64, 96, 128])
    for ad in ("temiz", "hatali"):
        _mp3(os.path.join(cikti, kume, kimlik, "ses", ad + ".wav"), kbit)
    sonuc["mp3_kbit"] = kbit
    return sonuc


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=xk.VARSAYILAN)
    a.add_argument("--sayi", type=int, default=120)
    a.add_argument("--is", dest="is_sayisi", type=int, default=2)
    a.add_argument("--zor", action="store_true", help="gerçekçi bozulmalı küme (egitim-qz)")
    g = a.parse_args()
    kume_ad, tohum0, onek, isci = (KUME_ZOR, TOHUM0_ZOR, "x5qz", _parca_zor) if g.zor else (KUME, TOHUM0, "x5q", xk._parca)
    yasak_kimlik, yasak_tohum = set(), set()
    for kume in ("dev", "test"):
        m = os.path.join(g.cikti, kume, "manifest.json")
        if os.path.exists(m):
            for p in json.load(open(m, encoding="utf-8"))["parcalar"]:
                yasak_kimlik.add(p["kimlik"])
                yasak_tohum.add(int(p["kimlik"].split("-")[-1]))
    isler = []
    for i in range(g.sayi):
        t = tohum0 + i
        kimlik = f"{onek}-{t:07d}"
        assert kimlik not in yasak_kimlik and t not in yasak_tohum, kimlik
        isler.append((t, kimlik, kume_ad, g.cikti))
    t0 = time.time()
    with ProcessPoolExecutor(g.is_sayisi) as h:
        sonuc = list(h.map(isci, isler))
    xk._yaz_json(os.path.join(g.cikti, kume_ad, "manifest.json"), {"surum": xk.SURUM, "taban_tohum": tohum0, "kume": kume_ad, "zor": g.zor, "parcalar": sonuc,
                 "sayilar": {k: sum(s[k] for s in sonuc) for k in ("nota", "hizli", "hata", "hizli_hata")}})
    print(f"x5q {kume_ad}: {len(sonuc)} parça, " + ", ".join(f"{k} {sum(s[k] for s in sonuc)}" for k in ("nota", "hizli", "hata", "hizli_hata"))
          + f"; süre {time.time() - t0:.1f} sn")


if __name__ == "__main__":
    main()
