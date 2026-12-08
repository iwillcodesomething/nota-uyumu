#!/usr/bin/env python3
"""v5 ritim (b) EĞİLİM (K-075): bölüm boyunca tempo eğimi — yardımcılar ve gerçek kayıt denetimi.

Ön-kayıt: docs/olcumler/v5-ritim-egilim-onkayit.md. Yalnız özet istatistik; ses okunmaz.

  isaret  Sentetik külliyat eserlerinin rit./fermata işaretli YAZILI ölçüleri (nota.json bu işaretleri taşımaz) üreteçten
          (`kulliyat_nota.prosedurel`, ses yok): rit. ölçüsü + sonraki, fermata ölçüsü. Çıktı {eser: [ölçü, …]} (ayrı kök).
  gercek  Çekirdek `RitimEgilim`un Python eşi; Ekrem'in 5 tek parti kaydında (etiketli nota başları `dogru`, motor yok)
          16 dörtlük blokta haksız uyarı oranı, c ızgarasında. Girdi (git dışı): testdata-ozel/cikti-v41/dokum/<kayit>.json
          (q yazılı dörtlük, dogru nota başı, sicramalar = A3 yazılı tempo sıçramaları) ve tum/tum-<kayit>.json (yazılı
          süreler → sus sonrası ilk nota).

Kullanım:
  python3 scripts/kontrol_ritim_egilim.py isaret --eserler testdata-ozel/kontrol-ritim-r2/eserler ... --cikti X.json
  python3 scripts/kontrol_ritim_egilim.py gercek [--veri testdata-ozel] [--json cikti.json]
"""
import argparse, json, math, os, sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

TEK_PARTI = ["Bisiklet_Bass_yeni.wav", "Jentends_le_moulin_soprano-tenor.m4a", "K_z_lc_k_-_Alto.m4a",
             "K_z_lc_k_-_Soprano.m4a", "K_z_lc_klar_Bass_F_rat.mp3"]

# ---- RitimEgilim.Ayar ile aynı (ön-kayıt §1–§2)
SIGMA_TABAN_MS = 40.0
VIF = 1.1
VERIM = 1.1
KAPPA = 0.016
PARCA_EN_AZ, BAGLAM_EN_AZ, BAGLAM_EN_COK = 6, 5, 12
EN_AZ_ACIKLIK_SN = 3.0
SERBEST_SN, UZUN_BOSLUK_SN = 0.35, 4.0
SUS_SN = 0.05
IZGARA = [2.5, 3.0, 3.5, 4.0]


def _veri():
    d = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    while os.path.dirname(d) != d:
        if os.path.isdir(os.path.join(d, "testdata-ozel", "cikti-v41")):
            return os.path.join(d, "testdata-ozel")
        d = os.path.dirname(d)
    return "testdata-ozel"


def theil_sen(x, y):
    e = [(y[k] - y[i]) / (x[k] - x[i]) for i in range(len(x)) for k in range(i + 1, len(x)) if abs(x[k] - x[i]) > 1e-6]
    return float(np.median(e)) if e else 1.0


def _sxx(x):
    x = np.asarray(x, float)
    return max(float(((x - x.mean()) ** 2).sum()), 1e-9)


def egilim_uyarilari(p, sigma_ms, tempo, c):
    """p: [{'w','b','blok','sus','sinir'}] (w'ye göre sıralı). Dönüş (uyarılar [(bas, son, yon, ms, z, d)], parça, sınanan)."""
    n = len(p)
    if n < PARCA_EN_AZ + BAGLAM_EN_AZ:
        return [], 0, 0
    s = max(SIGMA_TABAN_MS, sigma_ms) / 1000.0
    tau = tempo if tempo > 0 else 1.0
    bolumler, b0 = [], 0
    for i in range(1, n):
        dw = p[i]["w"] - p[i - 1]["w"]
        fazla = (p[i]["b"] - p[i - 1]["b"]) - dw * tau
        if p[i]["sinir"] or fazla >= SERBEST_SN or dw * tau >= UZUN_BOSLUK_SN:
            bolumler.append((b0, i - 1)); b0 = i
    bolumler.append((b0, n - 1))
    uyarili, out, parca, sinanan = set(), [], 0, 0

    def yeter(l):
        return len(l) >= 2 and (p[l[-1]]["w"] - p[l[0]]["w"]) * tau >= EN_AZ_ACIKLIK_SN

    for (f, l) in bolumler:
        i = f
        while i <= l:
            e = i
            while e + 1 <= l and p[e + 1]["blok"] == p[i]["blok"]:
                e += 1
            ix = [k for k in range(i, e + 1) if not p[k]["sus"]]
            parca += 1
            if len(ix) >= PARCA_EN_AZ and yeter(ix):
                once = [k for k in range(f, i) if not p[k]["sus"] and k not in uyarili][-BAGLAM_EN_COK:]
                bag = once if len(once) >= BAGLAM_EN_AZ and yeter(once) else None   # yalnız önceki bağlam (ön-kayıt Ek 1)
                if bag is not None:
                    sinanan += 1
                    bp = theil_sen([p[k]["w"] for k in ix], [p[k]["b"] for k in ix])
                    bc = theil_sen([p[k]["w"] for k in bag], [p[k]["b"] for k in bag])
                    if bc > 1e-6:
                        d = bp / bc - 1
                        v = VERIM * VIF * s * s * (1 / _sxx([p[k]["w"] for k in ix]) + 1 / _sxx([p[k]["w"] for k in bag])) / (bc * bc) + KAPPA ** 2
                        z = d / math.sqrt(v)
                        if abs(z) >= c:
                            acik = p[ix[-1]]["b"] - p[ix[0]]["b"]
                            out.append((i, e, -1 if d < 0 else 1, d * acik / 2 * 1000, z, d))
                            uyarili.update(range(i, e + 1))
            i = e + 1
    return out, parca, sinanan


# ---------------------------------------------------------------- isaret

def isaret(eser_kokleri, cikti):
    import kulliyat_nota as kn
    out = {}
    for kok in eser_kokleri:
        for e in sorted(os.listdir(kok)):
            if not e.startswith("pro-") or e in out:
                continue
            p = kn.prosedurel(int(e.split("-")[1]))
            qb = p.olcu_baslari()

            def olcu(q):
                return max(i for i, b in enumerate(qb) if b <= q + 1e-6) + 1
            m = set()
            for q, soz in p.yorum:
                if "rit" in soz.lower():
                    k = olcu(q); m.update({k, min(len(qb), k + 1)})
            for q in p.fermatalar:
                m.add(olcu(q))
            out[e] = sorted(m)
    os.makedirs(os.path.dirname(os.path.abspath(cikti)), exist_ok=True)
    json.dump(out, open(cikti, "w"), ensure_ascii=False, indent=1)
    print(f"{len(out)} eser, işaretli olan {sum(1 for v in out.values() if v)}")


# ---------------------------------------------------------------- gercek

def _kayit_noktalari(veri, k, sicrama):
    d = json.load(open(os.path.join(veri, "cikti-v41", "dokum", f"{k}.json")))
    ns = sorted([n for n in d["notalar"] if n.get("dogru") is not None], key=lambda n: n["q"])
    tum = sorted(json.load(open(os.path.join(veri, "cikti-v41", "tum", f"tum-{k}.json")))["notalar"], key=lambda n: n["uyg"])
    q = np.array([n["q"] for n in ns], float); t = np.array([n["dogru"] for n in ns], float)
    spq = float(np.median(np.diff(t) / np.maximum(np.diff(q), 1e-6)))
    w = q * spq
    # σ̂: iki komşulu z → nota başı σ = σ_z / √1,5 (K-072 ile aynı)
    z = [1000 * (t[i] - (t[i - 1] + (q[i] - q[i - 1]) / (q[i + 1] - q[i - 1]) * (t[i + 1] - t[i - 1])))
         for i in range(1, len(q) - 1) if q[i + 1] > q[i - 1]]
    sig = 1.4826 * float(np.median(np.abs(z))) / math.sqrt(1.5) if z else 0.0
    # işaretli ölçüler: A3 yazılı tempo sıçraması "a→b": a ve b
    isaretli = set()
    if sicrama:
        for x in d.get("sicramalar") or []:
            a, b = x.split("→"); isaretli.update({int(a), int(b.split()[0])})
    # sus sonrası: aynı nota tum'da (midi, uyg ±0,02), tum'daki önceki notanın yazılı bitişinden ≥ SUS_SN sonra
    tum_uyg = np.array([n["uyg"] for n in tum])

    def sus_mu(n):
        i = int(np.argmin(np.abs(tum_uyg - n["uyg"]))) if len(tum_uyg) else -1
        if i <= 0 or abs(tum_uyg[i] - n["uyg"]) > 0.02 or tum[i]["midi"] != n["midi"]:
            return False
        o = tum[i - 1]
        return tum[i]["uyg"] - (o["uyg"] + o["sure"]) >= SUS_SN
    p, sinir = [], False
    for i, n in enumerate(ns):
        if n["olcu"] in isaretli:
            sinir = True
            continue
        p.append({"w": float(w[i]), "b": float(t[i]), "q": float(q[i]), "blok": int(q[i] // 16), "sus": sus_mu(n), "sinir": sinir})
        sinir = False
    return q, p, sig


def gercek(veri, sicrama=True):
    out = {}
    for c in IZGARA:
        blok_n = blok_u = kayit_u = parca_t = sinanan_t = 0
        ayr = {}
        for k in TEK_PARTI:
            q, p, sig = _kayit_noktalari(veri, k, sicrama)
            uy, parca, sinanan = egilim_uyarilari(p, sig, 1.0, c)
            parca_t += parca; sinanan_t += sinanan
            bloklar = {}
            for qq in q:
                bloklar.setdefault(int(qq // 16), []).append(qq)
            bn = [bk for bk, v in bloklar.items() if len(v) >= 4]
            bu = [bk for bk in bn if any(p[a]["q"] <= max(bloklar[bk]) and p[e]["q"] >= min(bloklar[bk]) for (a, e, *_r) in uy)]
            blok_n += len(bn); blok_u += len(bu); kayit_u += 1 if uy else 0
            ayr[k] = {"sigma_ms": round(sig, 1), "blok": len(bn), "uyarili_blok": len(bu), "parca": parca, "sinanan": sinanan,
                      "sus_haric": sum(1 for x in p if x["sus"]),
                      "uyarilar": [{"q": [p[a]["q"], p[e]["q"]], "yon": yon, "d": round(d, 3), "z": round(zz, 1)} for (a, e, yon, ms, zz, d) in uy]}
        out[str(c)] = {"blok_n": blok_n, "uyarili_blok": blok_u, "haksiz_blok_orani": round(blok_u / max(1, blok_n), 4),
                       "uyarili_kayit": kayit_u, "kayit_n": len(TEK_PARTI), "parca": parca_t, "sinanan": sinanan_t,
                       "sinanamayan_orani": round(1 - sinanan_t / max(1, parca_t), 3), "ayrinti": ayr}
    return out


def main():
    ap = argparse.ArgumentParser()
    alt = ap.add_subparsers(dest="komut", required=True)
    a1 = alt.add_parser("isaret")
    a1.add_argument("--eserler", nargs="+", required=True)
    a1.add_argument("--cikti", required=True)
    a2 = alt.add_parser("gercek")
    a2.add_argument("--veri", default=_veri())
    a2.add_argument("--json")
    g = ap.parse_args()
    if g.komut == "isaret":
        return isaret(g.eserler, g.cikti)
    sonuc = {"sicrama_isaretli": gercek(g.veri, True), "sicramasiz": gercek(g.veri, False)}
    js = json.dumps(sonuc, ensure_ascii=False, indent=1)
    if g.json:
        open(g.json, "w").write(js)
    for ad, s in sonuc.items():
        print(ad, {c: (v["uyarili_blok"], v["blok_n"], v["haksiz_blok_orani"], v["sinanamayan_orani"]) for c, v in s.items()})


if __name__ == "__main__":
    sys.exit(main())
