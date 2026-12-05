#!/usr/bin/env python3
"""EK3 X4 (A): öğrenilmiş nota başı (onset) dedektörü — önbellek, eğitim, hızlı değerlendirme.

Veri yalnız kendi sentetik külliyatımız (testdata-ozel/kulliyat/dev, temiz.wav + etiket.json). Ölçüm disiplini:
dev kümesinin temiz.wav'lı parçaları adla sıralanır; sıra indeksi ÇİFT olanlar EĞİTİM yarısı (dedektör ağırlıkları ve
bölme/yaslama eşikleri yalnız burada seçilir), TEK olanlar ÖLÇÜM yarısı. Test kümesine dokunulmaz. Model küçük:
lojistik ya da tek gizli katmanlı MLP (numpy); dış ağırlık yok, ağ çağrısı yok (R-1).

Alt komutlar:
  onbellek    --yari cift|tek|hepsi [--n N]   SwiftF0 çıktısı, zarf, nota başı özellikleri → <onbellek>/<parça>.npz
  egit        --yari cift [--gizli 16] [--baglam 8] [--nb-ayar JSON] --cikti model.json   (--nb-ayar yoksa eşikler
              depodaki x4_nota_basi_model.json'dan)
  degerlendir --yari tek [--n N] --model model.json [--nb-ayar JSON]   önce (yalın) → sonra (yalın + nota başı)
  ara         --model model.json   eşik ızgarası (yalnız EĞİTİM yarısının katlarında)

Hepsi tek iş parçacığı (OMP_NUM_THREADS=1 önerilir; nice -n 10).
"""
import argparse
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x4_ortak as xo  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
VARSAYILAN_MODEL = os.path.join(KOK, "scripts", "x4_nota_basi_model.json")
IZGARA = {"bol_esik": [0.85, 0.9, 0.93, 0.95, 0.97], "yasla_esik": [0.5, 0.7, 0.8], "yasla_once_sn": [0.2, 0.3, 0.5],
          "yasla_sonra_sn": [0.08], "yasla_secim": ["en_yakin", "en_buyuk"]}


def tum_parcalar(kok, kume="dev"):
    d = os.path.join(kok, kume)
    return [os.path.join(d, p) for p in sorted(os.listdir(d)) if os.path.isfile(os.path.join(d, p, "ses", "temiz.wav"))]


def duman_adlari(kok, kume="dev"):
    """x4_nota_olc --n 10 ile seçilen duman parçaları (bölütleyici varsayılanları bunlarda seçildi)."""
    tum = tum_parcalar(kok, kume)
    return {os.path.basename(tum[i]) for i in np.linspace(0, len(tum) - 1, 10).round().astype(int)}


def yari_sec(kok, yari, kume="dev", n=0):
    """yari: cift (eğitim) | tek (ölçüm) | hepsi. n > 0: o yarıdan eşit aralıklı n parça."""
    tum = tum_parcalar(kok, kume)
    if yari == "cift":
        s = tum[0::2]
    elif yari == "tek":
        s = tum[1::2]
    else:
        s = tum
    if 0 < n < len(s):
        s = [s[i] for i in np.linspace(0, len(s) - 1, n).round().astype(int)]
    return s


def onbellek_yolu(ob, pd):
    return os.path.join(ob, os.path.basename(pd) + ".npz")


def onbellek_kur(parcalar, ob):
    import x4_nota_olc as olc
    os.makedirs(ob, exist_ok=True)
    kaynak = None
    for pd in parcalar:
        yol = onbellek_yolu(ob, pd)
        eski = dict(np.load(yol)) if os.path.exists(yol) else None
        if eski is not None and eski["O"].shape[1] == len(xo.NB_OZ_ADLARI):
            continue
        x, sr = xo.wav_oku(os.path.join(pd, "ses", "temiz.wav"))
        x16 = xo.yeniden_ornekle(x, sr, 16000)
        if eski is not None:  # özellik sürümü değişti: SwiftF0 yeniden koşmaz
            z, hz, g, zt, zdb = eski["z"], eski["hz"], eski["g"], eski["zt"], eski["zdb"]
        else:
            kaynak = kaynak or olc.Kaynak("swiftf0")
            z, hz, g = kaynak.calistir(x16)
            zt, zdb = xo.zarf_db(x, sr)
        O = xo.nb_ozellikler(x16, z, hz, g)
        np.savez(yol, z=z, hz=hz, g=g, zt=zt, zdb=zdb, O=O)
        print("önbellek", os.path.basename(pd), O.shape, flush=True)


ESKI_ETIKET = False   # --eski-etiket / --kesik-duzelt: etiket_kesik.json eklenmez (K-047 a öncesi; yalnız bilgi)


def yukle(pd, ob):
    k = dict(np.load(onbellek_yolu(ob, pd)))
    k["etiket"] = xo.etiket_oku(pd, duzelt=not ESKI_ETIKET)
    return k


# ------------------------------------------------------------------------------------------------ eğitim

def veri(parcalar, ob, baglam=xo.NB_BAGLAM, yaricap=2, n_oz=None):
    X, Y = [], []
    for pd in parcalar:
        k = yukle(pd, ob)
        O = k["O"][:, :n_oz or len(xo.NB_OZ_ADLARI)]
        X.append(xo.nb_yigin(O, baglam))
        Y.append(xo.nb_etiket(len(O), [n["bas"] for n in k["etiket"]["notalar"]], yaricap))
    return np.concatenate(X).astype(np.float64), np.concatenate(Y).astype(np.float64)


def egit(X, Y, gizli=16, l2=1e-4, adim=400, oran=0.01, tohum=0, baglam=xo.NB_BAGLAM, n_oz=None):
    """Ağırlıklı ikili çapraz entropi (pozitif sınıf ağırlığı = negatif/pozitif oranının karekökü), Adam, tam toplu."""
    ort = X.mean(0)
    olcek = X.std(0) + 1e-6
    Xn = (X - ort) / olcek
    pw = float(np.sqrt((1 - Y.mean()) / max(Y.mean(), 1e-9)))
    wt = np.where(Y > 0.5, pw, 1.0)
    wt /= wt.mean()
    rng = np.random.default_rng(tohum)
    d = X.shape[1]
    if gizli > 0:
        P = {"W1": rng.normal(0, np.sqrt(2 / d), (d, gizli)), "b1": np.zeros(gizli),
             "W2": rng.normal(0, np.sqrt(1 / gizli), gizli), "b2": np.zeros(1)}
    else:
        P = {"w": np.zeros(d), "b": np.zeros(1)}
    m = {k: np.zeros_like(v) for k, v in P.items()}
    v = {k: np.zeros_like(v) for k, v in P.items()}
    b1, b2 = 0.9, 0.999
    n = len(Y)
    for it in range(1, adim + 1):
        if gizli > 0:
            A = Xn @ P["W1"] + P["b1"]
            H = np.maximum(A, 0)
            z = H @ P["W2"] + P["b2"][0]
        else:
            z = Xn @ P["w"] + P["b"][0]
        p = 1 / (1 + np.exp(-np.clip(z, -30, 30)))
        dz = wt * (p - Y) / n
        G = {}
        if gizli > 0:
            G["W2"] = H.T @ dz + l2 * P["W2"]
            G["b2"] = np.array([dz.sum()])
            dH = np.outer(dz, P["W2"]) * (A > 0)
            G["W1"] = Xn.T @ dH + l2 * P["W1"]
            G["b1"] = dH.sum(0)
        else:
            G["w"] = Xn.T @ dz + l2 * P["w"]
            G["b"] = np.array([dz.sum()])
        for k in P:
            m[k] = b1 * m[k] + (1 - b1) * G[k]
            v[k] = b2 * v[k] + (1 - b2) * G[k] ** 2
            P[k] -= oran * (m[k] / (1 - b1 ** it)) / (np.sqrt(v[k] / (1 - b2 ** it)) + 1e-8)
        if it % 100 == 0 or it == adim:
            kayip = -np.mean(wt * (Y * np.log(p + 1e-9) + (1 - Y) * np.log(1 - p + 1e-9)))
            print(f"  adım {it} kayıp {kayip:.4f}", flush=True)
    n_oz = n_oz or len(xo.NB_OZ_ADLARI)
    model = {"surum": 1, "baglam": baglam, "n_oz": n_oz, "ozellikler": xo.NB_OZ_ADLARI[:n_oz], "ort": ort.tolist(), "olcek": olcek.tolist()}
    if gizli > 0:
        model.update({"W1": P["W1"].tolist(), "b1": P["b1"].tolist(), "W2": P["W2"].tolist(), "b2": float(P["b2"][0])})
    else:
        model.update({"w": P["w"].tolist(), "b": float(P["b"][0])})
    return model


def _yuvarla(o):
    """JSON'u küçültmek için 6 anlamlı basamak (ağırlıklar float32 doğruluğunda)."""
    if isinstance(o, float):
        return float(f"{o:.6g}")
    if isinstance(o, list):
        return [_yuvarla(v) for v in o]
    if isinstance(o, dict):
        return {k: _yuvarla(v) for k, v in o.items()}
    return o


# ------------------------------------------------------------------------------------------ değerlendirme

def notalar_onces_sonra(k, model, seg_ayar=None, nb_ayar=None):
    """(önce: yalın bölütleyici, sonra: yalın + nota başı) nota listeleri."""
    once = k.get("once")
    if once is None:
        once = xo.perdeden_notalar(k["z"], k["hz"], k["g"], onset=None, zarf=(k["zt"], k["zdb"]), ayar=seg_ayar)
    if model is None:
        return once, once
    p = k.get("p")
    if p is None:
        p = xo.nb_olasilik(model, k["O"])
    zn = np.arange(len(p)) * xo.NB_HOP
    return once, xo.nb_uygula(once, zn, p, nb_ayar, perde=(k["z"], k["hz"], k["g"]))


def topla(sonuclar):
    e = sum(s["eslesen"] for s in sonuclar)
    nr = sum(s["n_ref"] for s in sonuclar)
    nt = sum(s["n_tah"] for s in sonuclar)
    p = e / nt if nt else 0.0
    r = e / nr if nr else 0.0
    hata = {}
    for s in sonuclar:
        for a, b in s["hata"].items():
            hata[a] = hata.get(a, 0) + b
    return {"n_parca": len(sonuclar), "n_ref": nr, "n_tah": nt, "f1": 2 * p * r / (p + r) if p + r else 0.0,
            "kesinlik": p, "duyarlik": r, "deg_yok": sum(s["deg_yok"] * s["n_ref"] for s in sonuclar) / nr if nr else 0.0,
            "hata": hata, "n_kesik": sum(s.get("n_kesik", 0) for s in sonuclar)}


def degerlendir(parcalar, ob, model, seg_ayar=None, nb_ayar=None, onbellek_p=None, kesik_ham=True):
    """kesik_ham: 75 sn'de kesilen parçada etikete giremeyen son notalara düşen tahminleri de say (eski ölçüt;
    x4_ortak.etiket_kesik_sonu)."""
    on, so = [], []
    for pd in parcalar:
        k = yukle(pd, ob)
        if onbellek_p is not None:
            k["p"] = onbellek_p.get(pd)
            k["once"] = onbellek_p.get(("once", pd))
        ref = xo.referans_notalar(k["etiket"])
        a, b = notalar_onces_sonra(k, model, seg_ayar, nb_ayar)
        ks = None if kesik_ham else xo.etiket_kesik_sonu(k["etiket"])
        on.append(xo.nota_olcutu(ref, a, kesik_sonu=ks))
        so.append(xo.nota_olcutu(ref, b, kesik_sonu=ks))
    return topla(on), topla(so)


def satir(ad, o):
    return (f"{ad:28s} F1 {100*o['f1']:6.2f}  kes {100*o['kesinlik']:6.2f}  duy {100*o['duyarlik']:6.2f}  "
            f"değ.yok {100*o['deg_yok']:5.2f}  n_ref {o['n_ref']} n_parça {o['n_parca']}  {o['hata']}")


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("komut", choices=["onbellek", "egit", "degerlendir", "ara"])
    ap.add_argument("--kok", default=os.environ.get("KULLIYAT_DIZIN", os.path.join(KOK, "testdata-ozel", "kulliyat")))
    ap.add_argument("--kume", default="dev")
    ap.add_argument("--yari", default="cift", choices=["cift", "tek", "hepsi"])
    ap.add_argument("--n", type=int, default=0)
    ap.add_argument("--atla-duman", action="store_true")
    ap.add_argument("--onbellek", default=os.path.join(KOK, "testdata-ozel", "x4_nb_onbellek"))
    ap.add_argument("--model", default=VARSAYILAN_MODEL)
    ap.add_argument("--gizli", type=int, default=16)
    ap.add_argument("--adim", type=int, default=800)
    ap.add_argument("--baglam", type=int, default=xo.NB_BAGLAM)
    ap.add_argument("--l2", type=float, default=1e-4)
    ap.add_argument("--tohum", type=int, default=0, help="egit: ağırlık ilklendirme tohumu (tohum farkını ölçmek için)")
    ap.add_argument("--n-oz", type=int, default=None, help="ilk kaç özellik (10 = sürüm 1; varsayılan hepsi)")
    ap.add_argument("--nb-ayar", default="{}")
    ap.add_argument("--izgara", default=json.dumps(IZGARA), help="ara: {ayar: [değerler]} (nb_uygula ayarları)")
    ap.add_argument("--kat", default=None, help="iç katlama 'i/k': sıradaki parçalardan indeks %% k == i olanlar (ara) "
                    "ya da olmayanlar (egit); EĞİTİM yarısı içinde model seçimi için")
    ap.add_argument("--kesik-duzelt", action="store_true",
                    help="BİLGİ (eski etiketle): 75 sn'de kesilen parçada etikete giremeyen son notalara düşen tahminleri "
                         "sayma. Ölçüt satırı varsayılandır: düzeltilmiş etiket (etiket_kesik.json, K-047 a), süzgeçsiz")
    ap.add_argument("--eski-etiket", action="store_true",
                    help="BİLGİ: etiket_kesik.json eklenmeden, yalnız etiket.json (K-047 a öncesi sayılar)")
    ap.add_argument("--cikti", default=None)
    a = ap.parse_args(argv)
    if a.kume == "test":
        raise SystemExit("test kümesine dokunulmaz (ölçüm disiplini)")
    global ESKI_ETIKET
    ESKI_ETIKET = a.eski_etiket or a.kesik_duzelt
    parcalar = yari_sec(a.kok, a.yari, a.kume, a.n)
    if a.atla_duman:
        dm = duman_adlari(a.kok, a.kume)
        parcalar = [p for p in parcalar if os.path.basename(p) not in dm]
    if a.kat:
        i, kk = (int(v) for v in a.kat.split("/"))
        parcalar = [p for j, p in enumerate(parcalar) if (j % kk == i) == (a.komut != "egit")]
    if a.komut == "onbellek":
        onbellek_kur(parcalar, a.onbellek)
        return
    if a.komut == "egit":
        if a.yari != "cift":
            raise SystemExit("eğitim yalnız EĞİTİM (çift) yarısında")
        X, Y = veri(parcalar, a.onbellek, a.baglam, n_oz=a.n_oz)
        print(f"eğitim: {len(parcalar)} parça, {len(Y)} kare, pozitif %{100*Y.mean():.2f}", flush=True)
        model = egit(X, Y, gizli=a.gizli, l2=a.l2, adim=a.adim, baglam=a.baglam, n_oz=a.n_oz, tohum=a.tohum)
        model["egitim"] = {"kume": a.kume, "yari": "cift", "kat": a.kat, "gizli": a.gizli, "adim": a.adim, "l2": a.l2,
                           "tohum": a.tohum, "etiket": "eski" if ESKI_ETIKET else "duzeltilmis (K-047 a)",
                           "parcalar": [os.path.basename(p) for p in parcalar]}
        uygula = json.loads(a.nb_ayar)
        if not uygula and os.path.exists(VARSAYILAN_MODEL):  # bölme/yaslama eşikleri: depodaki modelinkiler
            uygula = json.load(open(VARSAYILAN_MODEL, encoding="utf-8")).get("uygula_ayar", {})
        model["uygula_ayar"] = uygula
        with open(a.cikti or a.model, "w", encoding="utf-8") as f:
            json.dump(_yuvarla(model), f, ensure_ascii=False)
        return
    model = json.load(open(a.model, encoding="utf-8"))
    if a.komut == "degerlendir":
        nb_ayar = {**model.get("uygula_ayar", {}), **json.loads(a.nb_ayar)}
        once, sonra = degerlendir(parcalar, a.onbellek, model, nb_ayar=nb_ayar, kesik_ham=not a.kesik_duzelt)
        print(satir("önce (yalın bölütleyici)", once))
        print(satir("sonra (+ nota başı)", sonra))
        if a.cikti:
            json.dump({"yari": a.yari, "parcalar": [os.path.basename(p) for p in parcalar], "nb_ayar": nb_ayar,
                       "once": once, "sonra": sonra}, open(a.cikti, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
        return
    if a.komut == "ara":
        if a.yari != "cift":
            raise SystemExit("eşik araması yalnız EĞİTİM (çift) yarısında")
        p_ob = {}
        for pd in parcalar:
            k = yukle(pd, a.onbellek)
            p_ob[pd] = xo.nb_olasilik(model, k["O"])
            p_ob[("once", pd)] = notalar_onces_sonra(k, None)[0]
        once, _ = degerlendir(parcalar, a.onbellek, None)
        print(satir("önce", once), flush=True)
        sonuc = []
        izg = json.loads(a.izgara)
        import itertools
        for degerler in itertools.product(*izg.values()):
            ay = dict(zip(izg.keys(), degerler))
            _, s = degerlendir(parcalar, a.onbellek, model, nb_ayar=ay, onbellek_p=p_ob)
            sonuc.append((s["f1"], ay, s))
            print(satir(json.dumps(ay), s), flush=True)
        sonuc.sort(key=lambda r: -r[0])
        print("en iyi:", json.dumps(sonuc[0][1]), f"F1 {100*sonuc[0][0]:.2f}")
        if a.cikti:
            json.dump([{"f1": f, "ayar": ay, "sonuc": s} for f, ay, s in sonuc], open(a.cikti, "w", encoding="utf-8"),
                      ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
