#!/usr/bin/env python3
"""EK2 E2 (madde 1): parti varlığı algısı için sentetik kayıt kümesi. Dış API yok; yalnız numpy ve külliyat üreticisi.

Telifsiz parçalardan (prosedürel SATB ve music21 Bach koralleri; külliyat kaynağı varsa) her parça için şu kayıtlar
üretilir (kaynak-süzgeç sentezi, değişken vibrato, oda ve mikrofon; scripts/kulliyat_ses.py):
  - tek parti: S, A, T, B ayrı ayrı, parlak (harmonik eğimi 0,45) ve koyu (1,3) tınıyla;
  - en alçak bas: bütün eser, bas partisinin en alçak notası E2 olacak biçimde pes aktarılır (nota_alcak.json),
    yalnız bas söyler (parlak + koyu);
  - tutti (dört parti) ve iki partili karışımlar (T+B, S+A, A+T, S+B).

Dev/test ayrımı külliyattaki kuralla (kulliyat_nota.kume: kimliğin SHA-1 özeti). Eşikler yalnız dev kümesinde ayarlanır.
Çıktı (repoya girmez): testdata-ozel/e2/<dev|test>/<kimlik>/{nota.json, nota_alcak.json, etiket.json, ses/<senaryo>.wav}.

Kullanım:
  python3 scripts/e2_parti_uret.py                  # dev 10 + test 8 parça, kayıt başına ≤ 20 sn
  python3 scripts/e2_parti_uret.py --dev 4 --test 0 --sure 15
  python3 scripts/e2_parti_uret.py --dev 72 --test 0 --atla   # dev'i genişlet (var olanlar aynı kalır)
"""
import argparse, json, os, random, sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kulliyat_nota as kn  # noqa: E402
import kulliyat_ses as ks  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.path.join(KOK, "testdata-ozel", "e2")
BACH = os.path.join(KOK, "testdata-ozel", "kulliyat", "kucuk", "kaynak", "music21", "music21", "corpus", "bach")
TINILAR = {"parlak": 0.45, "koyu": 1.3}
IKILILER = [("Tenor", "Bas"), ("Soprano", "Alto"), ("Alto", "Tenor"), ("Soprano", "Bas")]


def parcalar(n_dev, n_test, tohum0=7000, bach_dizin=None):
    """SATB, eşliksiz parçalar: prosedürel ve (varsa) Bach koralleri sırayla; kümeler dolunca durur."""
    BACH_ = bach_dizin or BACH
    kalan = {"dev": n_dev, "test": n_test}
    bach = sorted(f for f in os.listdir(BACH_) if f.endswith(".mxl")) if os.path.isdir(BACH_) else []
    t, bi = tohum0, 0
    while kalan["dev"] > 0 or kalan["test"] > 0:
        p = None
        if bach and t % 2 == 1 and bi < len(bach):
            f = bach[bi]; bi += 1
            p = kn.bach_oku(open(os.path.join(BACH_, f), "rb").read(), "bach-" + f[:-4], t)
        if p is None:
            p = kn.prosedurel(t)
            if p.dizilis != "SATB" or p.eslikli:
                p = None
        t += 1
        if p is None:
            continue
        k = kn.kume(p.kimlik)
        if kalan[k] <= 0:
            continue
        kalan[k] -= 1
        yield k, p


def aktar(skor, k):
    s = json.loads(json.dumps(skor))
    for l in s["partiler"]:
        for n in l["notalar"]:
            n[0] += k
    return s


def kayitlar(p, skor, sure, rnd):
    olculer, notalar_tum = ks.calinan_sira(skor)
    esle, _, _, ferm = ks._tempo_egrisi(p, skor, olculer, notalar_tum, rnd)
    ad = {l["id"]: l["ad"] for l in skor["partiler"]}
    kimlik = {l["ad"]: l["id"] for l in skor["partiler"]}

    def ses_notalari(lid, sar, kayma=0):
        r = random.Random(sar.tohum)
        out, sesli = [], "a"
        ns = notalar_tum[lid]
        for j, (midi, b, d, _k, _i, soz, lg) in enumerate(ns):
            onceki_lg = j > 0 and ns[j - 1][6] and abs(ns[j - 1][1] + ns[j - 1][2] - b) < 1e-6
            bosluk = 0.0 if lg and j + 1 < len(ns) else (r.uniform(0.15, 0.5) if round(b, 4) in ferm else r.uniform(0.03, 0.08))
            gb = max(0.0, esle(b) + (0.0 if onceki_lg else max(-sar.atak_sapma_sn, min(sar.atak_sapma_sn, r.gauss(0, sar.atak_sapma_sn / 2)))))
            gs = max(gb + 0.04, esle(b + d) - bosluk)
            if gb >= sure:
                break
            sesli = ks._sesli_of(soz, sesli)
            out.append(ks.SesNota(midi + kayma, gb, gs, sesli, max(-20.0, min(20.0, r.gauss(0, sar.dogal_sapma_cent))), onceki_lg, soz is not None))
        return out

    sarkici = {lid: ks.Sarkici.rastgele(rnd, ks.tini_ad(a)) for lid, a in ad.items()}
    for s in sarkici.values():
        s.kayma_cent_dk = 0.0  # parti varlığı denemesi: akort kayması yok (o ayrı ölçüt)
    ortam = ks.Ortam.rastgele(rnd)
    ortam.snr_db = max(ortam.snr_db, 20.0)

    def sentez(lid, egim, kayma=0):
        sar = sarkici[lid]
        return ks.sentezle(ses_notalari(lid, sar, kayma), sar, ks.SR, np.random.default_rng(sar.tohum), sure, egim=egim)

    def ortamla(x, t):
        return ks.ortama_koy(x, ortam, np.random.default_rng(t), ks.SR).astype(np.float32)

    out = []
    for a in ("Soprano", "Alto", "Tenor", "Bas"):
        for tn, eg in TINILAR.items():
            out.append(({"senaryo": f"tek_{a}_{tn}", "tur": "tek", "partiler": [kimlik[a]], "nota": "nota.json", "tini": tn},
                        ortamla(sentez(kimlik[a], eg), rnd.randrange(1 << 30))))
    # en alçak bas: en alçak nota E2 (40)
    bas = [n[0] for n in skor["partiler"][[l["ad"] for l in skor["partiler"]].index("Bas")]["notalar"]]
    k = 40 - min(bas)
    if k < 0:
        for tn, eg in TINILAR.items():
            out.append(({"senaryo": f"tek_Bas_alcak_{tn}", "tur": "tek", "partiler": [kimlik["Bas"]], "nota": "nota_alcak.json",
                         "tini": tn, "aktarim": k}, ortamla(sentez(kimlik["Bas"], eg, k), rnd.randrange(1 << 30))))
    # tutti ve ikililer: her şarkıcıya rastgele tını ve ±3 dB denge
    def karisim(adlar):
        x = 0
        for a in adlar:
            y = sentez(kimlik[a], rnd.choice(list(TINILAR.values())))
            x = x + y * 10 ** (rnd.uniform(-3, 3) / 20)
        return x * (0.3 / (np.max(np.abs(x)) or 1.0))
    out.append(({"senaryo": "tutti", "tur": "tutti", "partiler": [kimlik[a] for a in ("Soprano", "Alto", "Tenor", "Bas")], "nota": "nota.json"},
                ortamla(karisim(("Soprano", "Alto", "Tenor", "Bas")), rnd.randrange(1 << 30))))
    for a, b in IKILILER:
        out.append(({"senaryo": f"ikili_{a}_{b}", "tur": "ikili", "partiler": [kimlik[a], kimlik[b]], "nota": "nota.json"},
                    ortamla(karisim((a, b)), rnd.randrange(1 << 30))))
    return out, k


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--cikti", default=CIKTI)
    a.add_argument("--dev", type=int, default=10)
    a.add_argument("--test", type=int, default=8)
    a.add_argument("--sure", type=float, default=20.0, help="kayıt süresi (sn)")
    a.add_argument("--bach-dizin", default=None, help="music21/corpus/bach klasörü (varsayılan: testdata-ozel/kulliyat/kucuk/kaynak/...)")
    a.add_argument("--atla", action="store_true", help="etiket.json'u olan parçayı yeniden üretme (küme genişletme)")
    g = a.parse_args()
    for kume, p in parcalar(g.dev, g.test, bach_dizin=g.bach_dizin):
        d = os.path.join(g.cikti, kume, p.kimlik)
        if g.atla and os.path.exists(os.path.join(d, "etiket.json")):
            continue
        os.makedirs(os.path.join(d, "ses"), exist_ok=True)
        skor = kn.skor_json(p)
        rnd = random.Random(p.tohum or 0)
        ks_list, k = kayitlar(p, skor, g.sure, rnd)
        json.dump(skor, open(os.path.join(d, "nota.json"), "w"), ensure_ascii=False)
        if k < 0:
            json.dump(aktar(skor, k), open(os.path.join(d, "nota_alcak.json"), "w"), ensure_ascii=False)
        for et, x in ks_list:
            ks.wav_yaz(os.path.join(d, "ses", et["senaryo"] + ".wav"), x)
        json.dump({"kimlik": p.kimlik, "kume": kume, "kaynak": p.kaynak, "kayitlar": [e for e, _ in ks_list]},
                  open(os.path.join(d, "etiket.json"), "w"), ensure_ascii=False, indent=1)
        print(f"{kume} {p.kimlik}: {len(ks_list)} kayıt", flush=True)


if __name__ == "__main__":
    main()
