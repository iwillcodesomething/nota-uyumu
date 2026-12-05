#!/usr/bin/env python3
"""v5 ritim: Ekrem'in gerçek tek parti kayıtlarında doğal zamanlama sapması (yalnız özet istatistik; ses okunmaz).

Girdi (git dışı, ana kopya testdata-ozel): `cikti-v41/dokum/<kayit>.json` — A3 tempo ölçümünün döküm çıktısı; her nota
için yazılı konum `q` (çalınma sırasına açılmış, dörtlük), doğru nota başı `dogru` (A/B/C üç bağımsız nota başı
kestiriminin uzlaşması + elle etiket, `scripts/tempo_etiket_capa.py`), ürün hizalaması `uyg`. `cikti-v41/tum/tum-*.json`
yöntemlerin ayrı kestirimlerini (A, B, C) verir: etiket hatası kestirimi için.

Yöntem: her nota için yazılı konumu ±W dörtlük içindeki komşulara (kendisi hariç; solda ve sağda ≥ 2) Huber ağırlıklı
doğrusal t = a + b·q uydurulur (yerel tempo eğilimi), sapma = gerçek − kestirim (ms). Ayrıca Kontrol motorunun iki
komşulu göreli ölçümü (önceki ve sonraki notanın yazılı konuma göre ara değeri) z. Sonuçlar: medyan, |sapma| p50/p90/p95/
p99, nota aralığına (IOI) ve yerel tempoya göre kovalar, kayıt başına p95.

Kullanım: python3 scripts/kontrol_ritim_gercek.py [--veri testdata-ozel] [--json cikti.json]
"""
import argparse, glob, json, os, sys

import numpy as np

TEK_PARTI = ["Bisiklet_Bass_yeni.wav", "Jentends_le_moulin_soprano-tenor.m4a", "K_z_lc_k_-_Alto.m4a",
             "K_z_lc_k_-_Soprano.m4a", "K_z_lc_klar_Bass_F_rat.mp3"]


def _veri():
    d = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    while os.path.dirname(d) != d:
        if os.path.isdir(os.path.join(d, "testdata-ozel", "cikti-v41")):
            return os.path.join(d, "testdata-ozel")
        d = os.path.dirname(d)
    return "testdata-ozel"


def huber_dogru(q, t, delta=0.04, tur=8):
    w = np.ones_like(q)
    for _ in range(tur):
        W = np.sqrt(w)
        A = np.stack([np.ones_like(q), q], 1) * W[:, None]
        a, b = np.linalg.lstsq(A, t * W, rcond=None)[0]
        r = np.abs(t - (a + b * q))
        w = np.where(r <= delta, 1.0, delta / np.maximum(r, 1e-9))
    return a, b


def kayit_sapmalari(notalar, W, alan="dogru"):
    ns = sorted([n for n in notalar if n.get(alan) is not None], key=lambda n: n["q"])
    q = np.array([n["q"] for n in ns], float)
    t = np.array([n[alan] for n in ns], float)
    out = []
    for i in range(len(ns)):
        m = (np.abs(q - q[i]) <= W) & (np.arange(len(q)) != i)
        if (q[m] < q[i]).sum() < 2 or (q[m] > q[i]).sum() < 2:
            continue
        a, b = huber_dogru(q[m], t[m])
        if b <= 0.05 or b > 2.0:          # 30–1200 dörtlük/dk dışı: uydurma bozuk
            continue
        ioi = (q[i + 1] - q[i]) * b if i + 1 < len(q) else None
        z = None
        if 0 < i < len(q) - 1 and q[i + 1] > q[i - 1]:
            f = (q[i] - q[i - 1]) / (q[i + 1] - q[i - 1])
            z = 1000 * (t[i] - (t[i - 1] + f * (t[i + 1] - t[i - 1])))
        out.append({"r": 1000 * (t[i] - (a + b * q[i])), "z": z, "ioi": ioi, "spq": b})
    return out


def ozet(x):
    x = np.asarray(x, float)
    if len(x) == 0:
        return {"n": 0}
    a = np.abs(x)
    return {"n": int(len(x)), "medyan": round(float(np.median(x)), 1), "sigma_mad": round(float(1.4826 * np.median(np.abs(x - np.median(x)))), 1),
            **{f"abs_p{p}": round(float(np.percentile(a, p)), 1) for p in (50, 90, 95, 99)},
            "ge100": round(float((a >= 100).mean()), 3), "ge50": round(float((a >= 50).mean()), 3)}


def etiket_hatasi(veri):
    """A/B/C yöntemlerinin aynı notadaki ilk kestirimleri arasındaki fark: tek yöntemin hatası ≈ fark / √2."""
    farklar = []
    for k in TEK_PARTI:
        f = os.path.join(veri, "cikti-v41", "tum", f"tum-{k}.json")
        if not os.path.exists(f):
            continue
        for n in json.load(open(f))["notalar"]:
            if n.get("durum") != "otomatik" or n.get("dogru") is None:
                continue
            ks = [min(n[y], key=lambda v: abs(v - n["dogru"])) for y in "ABC" if n.get(y)]
            for i in range(len(ks)):
                for j in range(i + 1, len(ks)):
                    farklar.append(1000 * abs(ks[i] - ks[j]))
    fa = np.array(farklar)
    return {"n_cift": int(len(fa)), "fark_p50": round(float(np.median(fa)), 1), "fark_p95": round(float(np.percentile(fa, 95)), 1),
            "tek_yontem_sigma_ms": round(float(1.4826 * np.median(fa) / np.sqrt(2)), 1)}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--veri", default=_veri())
    ap.add_argument("--json")
    g = ap.parse_args()
    sonuc = {"kayitlar": TEK_PARTI, "etiket": etiket_hatasi(g.veri)}
    for alan in ("dogru", "uyg"):
        for W in (3.0, 4.0, 6.0):
            hepsi, kay = [], {}
            for k in TEK_PARTI:
                d = json.load(open(os.path.join(g.veri, "cikti-v41", "dokum", f"{k}.json")))
                s = kayit_sapmalari(d["notalar"], W, alan)
                hepsi += s
                kay[k] = ozet([x["r"] for x in s])
            blok = {"yerel": ozet([x["r"] for x in hepsi]), "iki_komsu_z": ozet([x["z"] for x in hepsi if x["z"] is not None]),
                    "kayit": kay}
            if alan == "dogru" and W == 4.0:
                kova = {}
                for ad, lo, hi in (("<0,25 sn", 0, .25), ("0,25–0,5", .25, .5), ("0,5–1", .5, 1), ("≥1 sn", 1, 99)):
                    kova["ioi " + ad] = ozet([x["r"] for x in hepsi if x["ioi"] is not None and lo <= x["ioi"] < hi])
                for ad, lo, hi in (("<70 bpm", 60 / 70, 9), ("70–100", 0.6, 60 / 70), ("100–130", 60 / 130, 0.6), (">130", 0, 60 / 130)):
                    kova["tempo " + ad] = ozet([x["r"] for x in hepsi if lo <= x["spq"] < hi])
                blok["kova"] = kova
            sonuc[f"{alan}_W{W:g}"] = blok
    js = json.dumps(sonuc, ensure_ascii=False, indent=1)
    if g.json:
        open(g.json, "w").write(js)
    print(js)


if __name__ == "__main__":
    sys.exit(main())
