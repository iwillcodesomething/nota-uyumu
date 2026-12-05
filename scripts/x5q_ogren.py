#!/usr/bin/env python3
"""X5 aile 2 (bayrak q): hızlı nota öğrenilmiş kararının eğitimi, çapraz doğrulaması ve eşik seçimi (numpy; dış API yok).

Girdi: `X5QOzellikTest` dökümleri (JSONL; her satır bir parçanın bir sürümü). YALNIZ eğitim tarafı: dev ÇİFT yarı + ek
eğitim parçaları (egitim-q, egitim-qz). Dev tek yarı ve test kümesi burada hiç okunmaz (betik `kume == "dev"` satırlarında
parça kimliği paritesini denetler; tek yarı gelirse durur).

Ölçüt sayımı `X5TeshisTest` ile birebir aynıdır (hızlı = etiketteki plan süresi < 250 ms; haksız = hatasız sürümde
değerlendirilen notada doğruluk < 0,5; yakalama = hatalı sürümde hatalı notada; zincirleme aynı tanımlar). q'nun kararı
yalnız `qh` (Kotlin `X5Ogrenilmis.hizliMi`) notalarına uygulanır; öbür notalar dökümdeki Scorer sonucuyla sayılır.

Kullanım:
  python3 scripts/x5q_ogren.py --dokum <cift.jsonl> <eq.jsonl> <eqz.jsonl> --puan c [--model mlp16] [--kotlin] [--cikti rapor.json]
  python3 scripts/x5q_ogren.py --dokum <cift.jsonl> --taban yok     # yalnız taban ölçüt sayımı (X5TeshisTest ile denetim)
"""
import argparse, hashlib, json, math, os, sys

import numpy as np

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL_JSON = os.path.join(KOK, "scripts", "x5q_model.json")
KOTLIN = os.path.join(KOK, "core", "src", "commonMain", "kotlin", "com", "notauyumu", "core", "X5OgrenilmisAgirlik.kt")
HIZLI_SN = 0.25
# True: penceresinde güvenilir sesli kare olmayan hızlı nota (özelliksiz) gri yerine Scorer sonucunu alır (--yedek)
YEDEK = False
DILIMLER = ["<100", "100-150", "150-250", ">250"]
OZELLIK_ADLARI = [
    "d_rel", "abs_rel", "abs_rel_300", "oktav_uzak", "ton",
    "onceki1", "onceki1_var", "sonraki1", "sonraki1_var", "onceki2", "sonraki2",
    "yazili_aralik_once", "yazili_aralik_sonra", "olculen_aralik_once", "olculen_aralik_sonra",
    "aralik_hata_once", "aralik_hata_sonra", "yon_once", "yon_sonra",
    "log_sesli", "sesli_oran", "guvenilir_oran", "iqr", "mad", "kararli_oran", "bas_orta", "son_orta",
    "kalinti_once", "erken_sonra", "sure_100ms", "orta_d",
]


def parite(kimlik):
    return int(hashlib.sha1(kimlik.encode()).hexdigest()[:8], 16) % 2


def dilim(sn):
    return "<100" if sn < 0.100 else "100-150" if sn < 0.150 else "150-250" if sn < 0.250 else ">250"


def yukle(yollar):
    parca = {}
    for y in yollar:
        with open(y, encoding="utf-8") as fh:
            for s in fh:
                if not s.strip():
                    continue
                r = json.loads(s)
                if r["kume"] == "dev" and parite(r["parca"]) != 0:
                    sys.exit(f"HATA: dev tek yarı parçası dökümde ({r['parca']}); tek yarı eğitimde kullanılamaz")
                if r["kume"] == "test":
                    sys.exit("HATA: test kümesi dökümde")
                parca.setdefault((r["kume"], r["parca"]), {})[r["surum"]] = r
    return parca


# ------------------------------------------------------------------ ölçüt sayımı (X5TeshisTest ile aynı)

class Sayac:
    __slots__ = ("n", "k")

    def __init__(self):
        self.n = 0; self.k = 0

    def ekle(self, b):
        self.n += 1; self.k += 1 if b else 0

    def oran(self):
        return None if self.n == 0 else 100.0 * self.k / self.n


def olcutler(parcalar, puan, karar=None):
    """karar: {(kume, parca, surum, i): 0 doğru / 1 hatalı / 2 gri} (q); None: taban. Dönüş: sayaç sözlüğü."""
    s = {}

    def S(ad):
        return s.setdefault(ad, Sayac())

    for (kume, pid), v in parcalar.items():
        if "temiz" not in v or "hatali" not in v:
            continue
        nt, nh = v["temiz"]["notalar"], v["hatali"]["notalar"]
        n = len(nt)
        hizli = [nt[i]["plan_sure"] < HIZLI_SN for i in range(n)]
        hata_idx = {i for i in range(n) if nt[i]["hata_tur"] is not None}

        def sonuc(nl, surum, i):
            if karar is not None and nl[i]["qh"] and nl[i]["aralikta"]:
                k = karar.get((kume, pid, surum, i))
                if k is None and not YEDEK:
                    k = 2
            if karar is not None and nl[i]["qh"] and nl[i]["aralikta"] and k is not None:
                return (k != 2, 0.0 if k == 1 else 1.0)
            r = nl[i]["puan"].get(puan)
            return (False, 0.0) if r is None else (bool(r[0]), float(r[1]))

        komsu = {j for j in range(n) if not hizli[j] and any(hizli[i] and 1 <= abs(i - j) <= 3 for i in range(max(0, j - 3), min(n, j + 4)))}
        hata_komsu = {j for j in range(n) if j not in hata_idx and any(hizli[i] and 1 <= abs(i - j) <= 3 for i in hata_idx)}
        for i in range(n):
            dl = dilim(nt[i]["plan_sure"])
            ek = ["dilim:" + dl, "hizli" if hizli[i] else "yavas", "genel"]
            deg, acc = sonuc(nt, "temiz", i)
            haksiz = deg and acc < 0.5
            for e in ek:
                S("temiz_deg_yok|" + e).ekle(not deg)
                if deg:
                    S("haksiz|" + e).ekle(haksiz)
            if deg and i in komsu:
                S("zincir|komsu_yavas").ekle(haksiz)
            hdeg, hacc = sonuc(nh, "hatali", i)
            if i in hata_idx:
                for e in ek:
                    S("hata_deg_yok|" + e).ekle(not hdeg)
                    if hdeg:
                        S("yakalama|" + e).ekle(hacc < 0.5)
            elif i in hata_komsu:
                if hdeg:
                    S("zincir2|hatali").ekle(hacc < 0.5)
                if deg:
                    S("zincir2|temiz").ekle(haksiz)
    return s


def ozet(s):
    def o(k):
        v = s.get(k)
        return None if v is None else v.oran()

    def n(k):
        v = s.get(k)
        return 0 if v is None else v.n
    d = {}
    for e in DILIMLER + ["hizli", "yavas", "genel"]:
        a = "dilim:" + e if e in DILIMLER else e
        d[e] = {"haksiz": o("haksiz|" + a), "haksiz_n": n("haksiz|" + a), "deg_yok": o("temiz_deg_yok|" + a), "temiz_n": n("temiz_deg_yok|" + a),
                "yakalama": o("yakalama|" + a), "yakalama_n": n("yakalama|" + a), "hata_deg_yok": o("hata_deg_yok|" + a), "hata_n": n("hata_deg_yok|" + a)}
    d["zincir"] = {"komsu_yavas": o("zincir|komsu_yavas"), "komsu_n": n("zincir|komsu_yavas"), "genel": o("haksiz|genel"),
                   "hata_komsusu_hatali": o("zincir2|hatali"), "hata_komsusu_temiz": o("zincir2|temiz"), "hk_n": n("zincir2|hatali")}
    return d


def satir_yaz(ad, d):
    def y(v):
        return "-" if v is None else f"%{v:.1f}"
    h = d["hizli"]
    z = d["zincir"]
    return (f"{ad:28s} hızlı haksız {y(h['haksiz'])} (n={h['haksiz_n']}, değ.yok {y(h['deg_yok'])}) <100 {y(d['<100']['haksiz'])} "
            f"100-150 {y(d['100-150']['haksiz'])} | yakalama {y(h['yakalama'])} (n={h['yakalama_n']}, değ.yok {y(h['hata_deg_yok'])}) | "
            f"genel haksız {y(d['genel']['haksiz'])} | komşu yavaş {y(z['komsu_yavas'])} | hata komşusu {y(z['hata_komsusu_hatali'])}/{y(z['hata_komsusu_temiz'])}")


class Hizli:
    """Eşik ızgarası için olcutler()'in vektörel eşi (aynı sayım; q dışı notalar sabit, q notaları p'den). Denetim: --denetim."""

    def __init__(self, parcalar, puan, anahtar):
        kno = {a: j for j, a in enumerate(anahtar)}
        cols = {k: [] for k in ("sev", "sred", "q", "temiz", "hata", "hk", "komsu", "hizli", "d100", "d150", "genel")}
        for (kume, pid), v in parcalar.items():
            if "temiz" not in v or "hatali" not in v:
                continue
            nt, nh = v["temiz"]["notalar"], v["hatali"]["notalar"]
            n = len(nt)
            hz = [nt[i]["plan_sure"] < HIZLI_SN for i in range(n)]
            hidx = {i for i in range(n) if nt[i]["hata_tur"] is not None}
            komsu = {j for j in range(n) if not hz[j] and any(hz[i] and 1 <= abs(i - j) <= 3 for i in range(max(0, j - 3), min(n, j + 4)))}
            hk = {j for j in range(n) if j not in hidx and any(hz[i] and 1 <= abs(i - j) <= 3 for i in hidx)}
            for surum, nl in (("temiz", nt), ("hatali", nh)):
                for i in range(n):
                    if surum == "hatali" and i not in hidx and i not in hk:
                        continue
                    e = nl[i]
                    if e["qh"] and e["aralikta"]:
                        q = kno.get((kume, pid, surum, i), -2)
                        r = e["puan"].get(puan)
                        ev, red = (False, False) if r is None or not YEDEK else (bool(r[0]), bool(r[0]) and float(r[1]) < 0.5)
                    else:
                        r = e["puan"].get(puan); q = -1
                        ev, red = (False, False) if r is None else (bool(r[0]), bool(r[0]) and float(r[1]) < 0.5)
                    cols["sev"].append(ev); cols["sred"].append(red); cols["q"].append(q)
                    cols["temiz"].append(surum == "temiz"); cols["hata"].append(i in hidx); cols["hk"].append(i in hk)
                    cols["komsu"].append(i in komsu); cols["hizli"].append(hz[i])
                    ps = nt[i]["plan_sure"]
                    cols["d100"].append(ps < 0.1); cols["d150"].append(0.1 <= ps < 0.15); cols["genel"].append(True)
        self.c = {k: np.array(v) for k, v in cols.items()}

    def say(self, p, tlo, thi):
        c = self.c
        q = c["q"]
        pq = np.where(q >= 0, p[np.maximum(q, 0)], 0.5)
        dec_ev = (pq >= thi) | (pq <= tlo)
        dec_red = pq >= thi
        ev = np.where(q == -1, c["sev"], np.where(q == -2, c["sev"], dec_ev))
        red = np.where(q == -1, c["sred"], np.where(q == -2, c["sred"], dec_red))
        t = c["temiz"]; h = ~t

        def oran(m, x):
            n = int(m.sum())
            return (None if n == 0 else 100.0 * float(x[m].sum()) / n), n
        d = {}
        for ad, m in (("hizli", c["hizli"]), ("<100", c["d100"]), ("100-150", c["d150"]), ("genel", c["genel"])):
            hs, hn = oran(t & m & ev, red)
            dy, tn = oran(t & m, ~ev)
            yk, yn = oran(h & m & c["hata"] & ev, red)
            hd, hdn = oran(h & m & c["hata"], ~ev)
            d[ad] = {"haksiz": hs, "haksiz_n": hn, "deg_yok": dy, "temiz_n": tn, "yakalama": yk, "yakalama_n": yn, "hata_deg_yok": hd, "hata_n": hdn}
        ky, kn = oran(t & c["komsu"] & ev, red)
        zh, zn = oran(h & c["hk"] & ev, red)
        zt, _ = oran(t & c["hk"] & ev, red)
        d["zincir"] = {"komsu_yavas": ky, "komsu_n": kn, "genel": d["genel"]["haksiz"], "hata_komsusu_hatali": zh, "hata_komsusu_temiz": zt, "hk_n": zn}
        return d


# ------------------------------------------------------------------ veri kümesi

def veri(parcalar):
    X, y, g, anahtar, kume = [], [], [], [], []
    gruplar = sorted(parcalar)
    gno = {k: j for j, k in enumerate(gruplar)}
    for (km, pid), v in parcalar.items():
        for surum, r in v.items():
            for e in r["notalar"]:
                if e["qh"] and e["aralikta"] and e["x"] is not None:
                    X.append(e["x"]); y.append(1 if e["hata"] else 0); g.append(gno[(km, pid)])
                    anahtar.append((km, pid, surum, e["i"])); kume.append(km)
    return np.array(X, float), np.array(y, float), np.array(g), anahtar, np.array(kume)


# ------------------------------------------------------------------ modeller

def standart(X):
    m = X.mean(0); s = X.std(0); s[s < 1e-9] = 1.0
    return m, s


def sigm(z):
    return 1.0 / (1.0 + np.exp(-np.clip(z, -40, 40)))


def egit(X, y, gizli, l2, tohum=0, adim=1500, lr=0.02):
    """Tam yığın Adam; gizli=0 lojistik, değilse tek gizli katman tanh. Dönüş: (m, s, W1, b1, w2, b2)."""
    m, s = standart(X)
    Z = (X - m) / s
    rng = np.random.default_rng(tohum)
    F = Z.shape[1]
    if gizli == 0:
        P = [np.zeros(F), np.zeros(1)]
    else:
        P = [rng.normal(0, 1 / math.sqrt(F), (gizli, F)), np.zeros(gizli), rng.normal(0, 1 / math.sqrt(gizli), gizli), np.zeros(1)]
    M1 = [np.zeros_like(p) for p in P]; M2 = [np.zeros_like(p) for p in P]
    N = len(y)
    for t in range(1, adim + 1):
        if gizli == 0:
            p = sigm(Z @ P[0] + P[1][0])
            e = (p - y) / N
            G = [Z.T @ e + l2 * P[0], np.array([e.sum()])]
        else:
            H = np.tanh(Z @ P[0].T + P[1])
            p = sigm(H @ P[2] + P[3][0])
            e = (p - y) / N
            gH = np.outer(e, P[2]) * (1 - H * H)
            G = [gH.T @ Z + l2 * P[0], gH.sum(0), H.T @ e + l2 * P[2], np.array([e.sum()])]
        for k in range(len(P)):
            M1[k] = 0.9 * M1[k] + 0.1 * G[k]; M2[k] = 0.999 * M2[k] + 0.001 * G[k] ** 2
            P[k] -= lr * (M1[k] / (1 - 0.9 ** t)) / (np.sqrt(M2[k] / (1 - 0.999 ** t)) + 1e-8)
    if gizli == 0:
        return m, s, None, None, P[0], float(P[1][0])
    return m, s, P[0], P[1], P[2], float(P[3][0])


def tahmin(model, X):
    m, s, W1, b1, w2, b2 = model
    Z = (X - m) / s
    if W1 is None:
        return sigm(Z @ w2 + b2)
    return sigm(np.tanh(Z @ W1.T + b1) @ w2 + b2)


def topluluk(X, y, gizli, l2, tohumlar):
    return [egit(X, y, gizli, l2, t) for t in tohumlar]


def tahmin_t(modeller, X):
    return np.mean([tahmin(mm, X) for mm in modeller], 0)


def logkayip(p, y):
    p = np.clip(p, 1e-6, 1 - 1e-6)
    return float(-np.mean(y * np.log(p) + (1 - y) * np.log(1 - p)))


def katlar(g, k, tohum=11):
    u = np.unique(g)
    rng = np.random.default_rng(tohum)
    rng.shuffle(u)
    return {int(x): j % k for j, x in enumerate(u)}


def oof(X, y, g, gizli, l2, tohumlar, k=5, onem=False):
    kat = katlar(g, k)
    f = np.array([kat[int(x)] for x in g])
    p = np.zeros(len(y))
    perm = np.zeros(X.shape[1]) if onem else None
    rng = np.random.default_rng(5)
    for j in range(k):
        tr, te = f != j, f == j
        mm = topluluk(X[tr], y[tr], gizli, l2, tohumlar)
        p[te] = tahmin_t(mm, X[te])
        if onem:
            taban = logkayip(p[te], y[te])
            for c in range(X.shape[1]):
                Xp = X[te].copy(); Xp[:, c] = rng.permutation(Xp[:, c])
                perm[c] += (logkayip(tahmin_t(mm, Xp), y[te]) - taban) / k
    return p, perm


# ------------------------------------------------------------------ eşik seçimi

def kararlar(anahtar, p, tlo, thi):
    return {a: (1 if q >= thi else 0 if q <= tlo else 2) for a, q in zip(anahtar, p)}


def eslesen(parcalar, kumeler):
    return {k: v for k, v in parcalar.items() if k[0] in kumeler}


def esik_sec(parcalar, puan, anahtar, p, taban_genel):
    temiz_k = {"dev", "egitim-q"}; zor_k = {"egitim-qz"}
    pt, pz = eslesen(parcalar, temiz_k), eslesen(parcalar, zor_k)
    izgara = [round(x, 2) for x in np.arange(0.02, 0.99, 0.02)]
    # q dışındaki sayılar eşikten bağımsız: vektörel sayım (Hizli); önce olcutler() ile birebir denetlenir
    ht = Hizli(pt, puan, anahtar)
    hz = Hizli(pz, puan, anahtar) if pz else None
    kr = kararlar(anahtar, p, 0.3, 0.7)
    for pp, hh in ((pt, ht), (pz, hz)):
        if hh is None:
            continue
        a, b = ozet(olcutler(pp, puan, kr)), hh.say(p, 0.3, 0.7)
        for k in ("hizli", "<100", "100-150", "genel"):
            for m in ("haksiz", "deg_yok", "yakalama", "hata_deg_yok"):
                assert (a[k][m] is None and b[k][m] is None) or abs(a[k][m] - b[k][m]) < 1e-9, (k, m, a[k][m], b[k][m])
        for m in ("komsu_yavas", "hata_komsusu_hatali", "hata_komsusu_temiz"):
            assert (a["zincir"][m] is None and b["zincir"][m] is None) or abs(a["zincir"][m] - b["zincir"][m]) < 1e-9, (m, a["zincir"][m], b["zincir"][m])
    sonuc = []
    for tlo in izgara:
        for thi in izgara:
            if thi < tlo:
                continue
            sonuc.append((tlo, thi, ht.say(p, tlo, thi), hz.say(p, tlo, thi) if hz else None))
    def uygun(dt, dz):
        h = dt["hizli"]; z = dt["zincir"]
        if h["haksiz"] is None or h["haksiz"] > 3.0 or (dt["<100"]["haksiz"] or 0) > 3.0:
            return False
        if h["deg_yok"] > 8.0 or h["hata_deg_yok"] > 8.0:
            return False
        if z["komsu_yavas"] is not None and z["komsu_yavas"] - z["genel"] > 0.8:
            return False
        if dt["genel"]["haksiz"] > taban_genel + 0.3:
            return False
        if dz is not None:
            hz = dz["hizli"]
            if hz["haksiz"] > 5.0 or (dz["<100"]["haksiz"] or 0) > 5.0 or hz["deg_yok"] > 10.0 or hz["hata_deg_yok"] > 10.0:
                return False
        return True
    uyg = [r for r in sonuc if uygun(r[2], r[3])]
    def anahtar_f(r):
        return (r[2]["hizli"]["yakalama"], -(r[2]["hizli"]["haksiz"] + (r[3]["hizli"]["haksiz"] if r[3] else 0)), -r[2]["hizli"]["deg_yok"])
    if uyg:
        return max(uyg, key=anahtar_f), True, len(uyg), len(sonuc)
    # kısıtlar sağlanmazsa (ön-kayıt sapması 1'deki açıklama): haksız (hızlı ve < 100 ms) ve değ. yok kısıtları korunur,
    # zincirleme / genel haksız kısıtları düşer; en yüksek yakalama ("tutmadı")
    # 1. düzey: paylı sınırlar (temiz haksız ≤ 3, değ. yok ≤ 8); 2. düzey: ölçütün kendisi (her iki tarafta haksız ≤ 5, değ. yok ≤ 10)
    def yedek_uygun(dt, dz, hs, dy):
        h = dt["hizli"]
        if h["haksiz"] is None or h["haksiz"] > hs or (dt["<100"]["haksiz"] or 0) > hs or h["deg_yok"] > dy or h["hata_deg_yok"] > dy:
            return False
        if dz is not None:
            hz = dz["hizli"]
            if hz["haksiz"] > 5.0 or (dz["<100"]["haksiz"] or 0) > 5.0 or hz["deg_yok"] > 10.0 or hz["hata_deg_yok"] > 10.0:
                return False
        return True
    yedek = [r for r in sonuc if yedek_uygun(r[2], r[3], 3.0, 8.0)] or [r for r in sonuc if yedek_uygun(r[2], r[3], 5.0, 10.0)]
    return (max(yedek, key=anahtar_f) if yedek else None), False, 0, len(sonuc)


# ------------------------------------------------------------------ dışa aktarım

def kotlin_yaz(model, tlo, thi, bilgi):
    m, s, W1, b1, w2, b2 = model
    gizli = 0 if W1 is None else W1.shape[0]

    def dz(a):
        a = np.asarray(a, float).ravel()
        return "doubleArrayOf(" + ", ".join(repr(float(x)) for x in a) + ")" if len(a) else "DoubleArray(0)"
    lines = []
    for i in range(0, 1):
        pass
    k = f'''package com.notauyumu.core

/**
 * X5 aile 2 (q) ağırlıkları — ÜRETİLDİ (`scripts/x5q_ogren.py --kotlin`; kaynak `scripts/x5q_model.json`), elle düzenlenmez.
 * {bilgi}
 */
object X5OgrenilmisAgirlik {{
    class Model(
        val ort: DoubleArray, val olcek: DoubleArray, val gizli: Int,
        val w1: DoubleArray, val b1: DoubleArray, val w2: DoubleArray, val b2: Double,
        val tLo: Double, val tHi: Double,
    )

    val MODEL: Model = Model(
        ort = {dz(m)},
        olcek = {dz(s)},
        gizli = {gizli},
        w1 = {dz(W1 if W1 is not None else [])},
        b1 = {dz(b1 if b1 is not None else [])},
        w2 = {dz(w2)},
        b2 = {repr(float(b2))},
        tLo = {tlo},
        tHi = {thi},
    )
}}
'''
    with open(KOTLIN, "w", encoding="utf-8") as fh:
        fh.write(k)


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--dokum", nargs="+", required=True)
    a.add_argument("--puan", default="yok", help="yavaş nota puanlama ayarı (dökümdeki anahtar: yok, c, c,h)")
    a.add_argument("--taban", action="store_true", help="yalnız taban (q kapalı) sayımı")
    a.add_argument("--modeller", default="lojistik:1e-4,lojistik:1e-3,lojistik:1e-2,mlp8:1e-4,mlp8:1e-3,mlp16:1e-4,mlp16:1e-3")
    a.add_argument("--tohum", type=int, default=3)
    a.add_argument("--kotlin", action="store_true", help="seçilen modeli Kotlin'e ve scripts/x5q_model.json'a yaz")
    a.add_argument("--cikti", help="rapor JSON")
    a.add_argument("--oof", help="OOF tahminlerini (anahtar, p, y, X) npz olarak kaydet (çözümleme)")
    a.add_argument("--oof-oku", help="--oof ile kaydedilmiş OOF tahminlerini oku (model eğitimi ve CV atlanır; --modeller'in ilki dışa aktarılır)")
    a.add_argument("--yedek", action="store_true", help="özelliksiz hızlı nota: gri yerine Scorer sonucu")
    g = a.parse_args()
    global YEDEK
    YEDEK = g.yedek
    parcalar = yukle(g.dokum)
    kumeler = sorted({k for k, _ in parcalar})
    print("parçalar:", {k: sum(1 for x in parcalar if x[0] == k) for k in kumeler})
    for k in kumeler:
        print(satir_yaz(f"taban [{g.puan}] {k}", ozet(olcutler(eslesen(parcalar, {k}), g.puan))))
    if g.taban:
        return
    X, y, gr, anahtar, km = veri(parcalar)
    print(f"veri: {len(y)} hızlı nota (hatalı {int(y.sum())}), {X.shape[1]} özellik, {len(np.unique(gr))} parça")
    tohumlar = list(range(g.tohum))
    rapor = {"puan": g.puan, "cv": {}}
    if g.oof_oku:
        # önceki koşunun OOF tahminleri (aynı dökümler; model seçimi orada yapıldı): yalnız eşik seçimi / dışa aktarım
        z = np.load(g.oof_oku)
        assert len(z["p"]) == len(y) and np.array_equal(z["y"], y), "OOF dosyası bu dökümlerle uyuşmuyor"
        p = z["p"]; perm = z["perm"] if "perm" in z else np.zeros(X.shape[1])
        md = g.modeller.split(",")[0]
        ad, l2 = md.split(":"); gizli = 0 if ad == "lojistik" else int(ad[3:]); l2 = float(l2)
        print(f"OOF okundu ({g.oof_oku}); model {md}")
    else:
        en = None
        for md in g.modeller.split(","):
            ad, l2 = md.split(":")
            gizli = 0 if ad == "lojistik" else int(ad[3:])
            p, _ = oof(X, y, gr, gizli, float(l2), tohumlar)
            lk = logkayip(p, y)
            kk = {k: logkayip(p[km == k], y[km == k]) for k in kumeler if (km == k).any()}
            rapor["cv"][md] = {"logkayip": lk, "kume": kk}
            print(f"CV {md:16s} log-kayıp {lk:.4f}  " + "  ".join(f"{k} {v:.4f}" for k, v in kk.items()))
            boy = gizli * (X.shape[1] + 2) + X.shape[1] + 1
            if en is None or lk < en[1] * 0.98 or (lk <= en[1] * 1.02 and boy < en[3]):
                en = (md, lk, p, boy, gizli, float(l2))
        md, lk, p, _, gizli, l2 = en
        print(f"seçilen model: {md} (log-kayıp {lk:.4f})")
        p, perm = oof(X, y, gr, gizli, l2, tohumlar, onem=True)
        if g.oof:
            np.savez(g.oof, p=p, y=y, X=X, perm=perm, anahtar=np.array([[str(v) for v in a] for a in anahtar]))
    sira = np.argsort(-perm)
    rapor["onem"] = {OZELLIK_ADLARI[i]: float(perm[i]) for i in sira}
    print("özellik önemi (OOF permütasyon, log-kayıp artışı):", ", ".join(f"{OZELLIK_ADLARI[i]} {perm[i]:.4f}" for i in sira[:12]))
    taban_genel = ozet(olcutler(eslesen(parcalar, {"dev", "egitim-q"}), g.puan))["genel"]["haksiz"]
    sec, tuttu, nu, nt = esik_sec(parcalar, g.puan, anahtar, p, taban_genel)
    print(f"eşik ızgarası {nt} aday, kısıtları sağlayan {nu}; {'TUTTU' if tuttu else 'TUTMADI (haksız kısıtıyla en iyi)'}")
    if sec is None:
        print("aday yok"); return
    tlo, thi, dt, dz = sec
    print(f"seçilen eşik t_lo={tlo} t_hi={thi}")
    kr = kararlar(anahtar, p, tlo, thi)
    for k in kumeler:
        print(satir_yaz(f"q OOF [{g.puan}] {k}", ozet(olcutler(eslesen(parcalar, {k}), g.puan, kr))))
    # k-katlı CV yalnız dev çift: katlar dev çift parçaları üzerinde (eğitim tüm eğitim tarafı)
    rapor.update({"model": md, "tlo": tlo, "thi": thi, "tuttu": tuttu,
                  "oof": {k: ozet(olcutler(eslesen(parcalar, {k}), g.puan, kr)) for k in kumeler},
                  "taban": {k: ozet(olcutler(eslesen(parcalar, {k}), g.puan)) for k in kumeler}})
    if g.kotlin:
        son = topluluk(X, y, gizli, l2, [0])[0]
        mm, ss, W1, b1, w2, b2 = son
        js = {"surum": 1, "model": md, "ozellikler": OZELLIK_ADLARI, "ort": mm.tolist(), "olcek": ss.tolist(), "gizli": gizli,
              "w1": [] if W1 is None else W1.ravel().tolist(), "b1": [] if b1 is None else b1.tolist(), "w2": w2.tolist(), "b2": b2,
              "t_lo": tlo, "t_hi": thi, "puan": g.puan, "egitim": {k: sum(1 for x in parcalar if x[0] == k) for k in kumeler},
              "n": int(len(y)), "n_hatali": int(y.sum())}
        with open(MODEL_JSON, "w", encoding="utf-8") as fh:
            json.dump(js, fh, ensure_ascii=False, indent=1)
        kotlin_yaz(son, tlo, thi, f"Model {md}, eğitim {js['egitim']} ({js['n']} hızlı nota, {js['n_hatali']} hatalı); eşik t_lo={tlo}, t_hi={thi} (OOF, ön-kayıt eki 1).")
        print("yazıldı:", MODEL_JSON, KOTLIN)
    if g.cikti:
        with open(g.cikti, "w", encoding="utf-8") as fh:
            json.dump(rapor, fh, ensure_ascii=False, indent=1, default=float)


if __name__ == "__main__":
    main()
