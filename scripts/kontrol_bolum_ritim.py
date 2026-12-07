#!/usr/bin/env python3
"""v5 bölüm düzeyi ritim (K-072): gerçek kayıtlarda notalar arası bağımsızlık denetimi ve bölüm uyarısı sayımı.

Ön-kayıt: docs/olcumler/v5-bolum-ritim-onkayit.md. Yalnız özet istatistik; ses okunmaz. Girdi (git dışı):
`testdata-ozel/cikti-v41/dokum/<kayit>.json` (A3 dökümü; `q` yazılı konum dörtlük, `dogru` etiketli nota başı sn).

1. Bağımsızlık: her kayıtta ±8 dörtlük Huber doğrusuna (kendisi hariç) göre artıklar; ardışık artıkların gecikme 1–3
   özilintisi. Aynı yazılı ızgarada bağımsız N(0, σ) nota başlarıyla aynı yordam (benzetim, 200 tekrar) H0 değerini
   verir (uydurmanın kendi ilintisi); düzeltilmiş ρ = ölçülen − H0. VIF(k) = 1 + 2 Σ (1 − l/k) ρ_l.
2. Bölüm uyarısı (çekirdek `BolumRitim`un Python eşi; aynı kurallar): c ızgarasında gerçek kayıtlarda kaç 16 dörtlük
   bölümde uyarı çıkar (bu kayıtlar ritim hatası işaretlenmemiş, "temiz" sayılır; gerçek hata içerebilir — varsayım).

Kullanım: python3 scripts/kontrol_bolum_ritim.py [--veri testdata-ozel] [--json cikti.json]
"""
import argparse, json, math, os, sys

import numpy as np

TEK_PARTI = ["Bisiklet_Bass_yeni.wav", "Jentends_le_moulin_soprano-tenor.m4a", "K_z_lc_k_-_Alto.m4a",
             "K_z_lc_k_-_Soprano.m4a", "K_z_lc_klar_Bass_F_rat.mp3"]

# ---- BolumRitim parametreleri (çekirdekle aynı; ön-kayıt §2)
SIGMA_TABAN_MS = 40.0      # gerçek doğal sapma σ_MAD 40,5 ms (v5-ritim-onkayit §1)
BAGLAM_EN_COK, BAGLAM_EN_AZ = 8, 4
PENCERELER, PENCERE_EN_AZ = (4, 6), 4
SERBEST_SN = 0.35          # ardışık iki nota başı arası beklenenden bu kadar uzunsa (fermata/nefes) bölüm sınırı
UZUN_BOSLUK_SN = 4.0
KIRP_SIGMA = 3.0
HUBER_SIGMA = 1.5
VIF = 1.1                  # bağımsızlık ölçümü: VIF(6) 1,09 (ön-kayıt §1 b)
SURUKLENME_KAT = 0.016     # doğal yerel tempo oynaması: dış kestirim ufku h'de ek sapma κ·h (ön-kayıt §1 c)


def _veri():
    d = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    while os.path.dirname(d) != d:
        if os.path.isdir(os.path.join(d, "testdata-ozel", "cikti-v41")):
            return os.path.join(d, "testdata-ozel")
        d = os.path.dirname(d)
    return "testdata-ozel"


def huber_dogru(x, y, delta, tur=8):
    w = np.ones_like(x)
    a = b = 0.0
    for _ in range(tur):
        W = np.sqrt(w)
        A = np.stack([np.ones_like(x), x], 1) * W[:, None]
        a, b = np.linalg.lstsq(A, y * W, rcond=None)[0]
        r = np.abs(y - (a + b * x))
        w = np.where(r <= delta, 1.0, delta / np.maximum(r, 1e-9))
    return a, b


def artiklar(q, t, W=8.0):
    out = np.full(len(q), np.nan)
    for i in range(len(q)):
        m = (np.abs(q - q[i]) <= W) & (np.arange(len(q)) != i)
        if (q[m] < q[i]).sum() < 3 or (q[m] > q[i]).sum() < 3:
            continue
        a, b = huber_dogru(q[m], t[m], 0.06)
        out[i] = t[i] - (a + b * q[i])
    return out


def ozilinti(r, L=3):
    x = r[~np.isnan(r)]
    x = x - np.median(x)
    # dayanıklı: ±3σ_MAD dışını kırp
    s = 1.4826 * np.median(np.abs(x)) + 1e-12
    x = np.clip(x, -3 * s, 3 * s)
    v = np.mean(x * x)
    return [float(np.mean(x[:-l] * x[l:]) / v) for l in range(1, L + 1)]


def bagimsizlik(veri):
    sonuc, olc, h0 = {}, [], []
    rng = np.random.default_rng(72)
    for k in TEK_PARTI:
        d = json.load(open(os.path.join(veri, "cikti-v41", "dokum", f"{k}.json")))
        ns = sorted([n for n in d["notalar"] if n.get("dogru") is not None], key=lambda n: n["q"])
        q = np.array([n["q"] for n in ns], float); t = np.array([n["dogru"] for n in ns], float)
        if len(q) < 30:
            continue
        r = artiklar(q, t)
        rho = ozilinti(r)
        # H0: aynı ızgara, kaydın kendi tempo eğrisi (±8 dörtlük doğrusu) + bağımsız N(0, 40 ms)
        trend = t - np.nan_to_num(r)
        sim = []
        for _ in range(200):
            ts = trend + rng.normal(0, 0.040, len(q))
            sim.append(ozilinti(artiklar(q, ts)))
        rho0 = list(np.mean(np.array(sim), 0))
        n = int((~np.isnan(r)).sum())
        sonuc[k] = {"n": n, "rho": [round(v, 3) for v in rho], "rho_h0": [round(v, 3) for v in rho0],
                    "rho_duzeltilmis": [round(a - b, 3) for a, b in zip(rho, rho0)]}
        olc.append((n, rho)); h0.append((n, rho0))
    N = sum(n for n, _ in olc)
    rho = [sum(n * r[l] for n, r in olc) / N for l in range(3)]
    rho0 = [sum(n * r[l] for n, r in h0) / N for l in range(3)]
    duz = [a - b for a, b in zip(rho, rho0)]
    vif = {kk: round(1 + 2 * sum((1 - l / kk) * max(0.0, duz[l - 1]) for l in range(1, min(kk, 4))), 3) for kk in (4, 6, 8)}
    return {"kayit": sonuc, "agirlikli_rho": [round(v, 3) for v in rho], "agirlikli_rho_h0": [round(v, 3) for v in rho0],
            "rho_duzeltilmis": [round(v, 3) for v in duz], "vif": vif}


def suruklenme(veri, K=8):
    """Doğal yerel tempo oynaması: önceki K notanın Huber doğrusundan h sn ileriye dış kestirim hatası. Gürültü modeli
    σ²(1 + 1/K + h²/Sxx) üstündeki fazla varyans (κ·h)²; κ ufuk kovalarının (n ≥ 100) ortancası."""
    rows = []
    for k in TEK_PARTI:
        d = json.load(open(os.path.join(veri, "cikti-v41", "dokum", f"{k}.json")))
        ns = sorted([n for n in d["notalar"] if n.get("dogru") is not None], key=lambda n: n["q"])
        q = np.array([n["q"] for n in ns], float); t = np.array([n["dogru"] for n in ns], float)
        spq = float(np.median(np.diff(t) / np.maximum(np.diff(q), 1e-6))); w = q * spq
        for st in range(K, len(w)):
            cw, cb = w[st - K:st], t[st - K:st]
            if np.any(np.diff(cb) - np.diff(cw) >= SERBEST_SN):
                continue
            a, b = huber_dogru(cw, cb, 0.06)
            xm = cw.mean(); sxx = ((cw - xm) ** 2).sum()
            for i in range(st, min(len(w), st + 8)):
                if np.any(np.diff(t[st - 1:i + 1]) - np.diff(w[st - 1:i + 1]) >= SERBEST_SN):
                    break
                rows.append((w[i] - xm, t[i] - (a + b * w[i]), (SIGMA_TABAN_MS / 1000) ** 2 * (1 + 1 / K + (w[i] - xm) ** 2 / sxx)))
    r = np.array(rows)
    kova, kap = [], []
    for lo, hi in [(0, 2), (2, 4), (4, 6), (6, 9), (9, 13)]:
        m = (r[:, 0] >= lo) & (r[:, 0] < hi)
        if m.sum() < 100:
            continue
        s = 1.4826 * float(np.median(np.abs(r[m, 1]))); g = math.sqrt(float(np.median(r[m, 2])))
        k_ = math.sqrt(max(0.0, s * s - g * g)) / ((lo + hi) / 2)
        kova.append({"ufuk_sn": [lo, hi], "n": int(m.sum()), "sigma_mad_ms": round(s * 1000), "gurultu_modeli_ms": round(g * 1000),
                     "kappa": round(k_, 4)})
        kap.append(k_)
    return {"kova": kova, "kappa_ortanca": round(float(np.median(kap)), 4) if kap else None}


# ---------------------------------------------------------------- bölüm uyarısı (çekirdek BolumRitim eşi)

def bolum_uyarilari(w, b, sigma_ms, c, vif=VIF, tempo=None, kappa=SURUKLENME_KAT):
    """w: yazılı nota başları (sn, artan), b: ölçülen nota başları (sn). Dönüş: [(bas_i, son_i, yon, ms, z)]."""
    n = len(w)
    if n < BAGLAM_EN_AZ + PENCERE_EN_AZ:
        return []
    s = max(SIGMA_TABAN_MS, sigma_ms) / 1000.0
    if tempo is None:
        ora = [(b[i] - b[i - 1]) / (w[i] - w[i - 1]) for i in range(1, n) if w[i] - w[i - 1] > 1e-3]
        tempo = float(np.median(ora)) if ora else 1.0
    # bölümlere ayır: serbest sınır (fermata/nefes uzaması) ya da uzun boşluk
    seg, bas = [], 0
    for i in range(1, n):
        fazla = (b[i] - b[i - 1]) - (w[i] - w[i - 1]) * tempo
        if fazla >= SERBEST_SN or (w[i] - w[i - 1]) * tempo >= UZUN_BOSLUK_SN:
            seg.append((bas, i)); bas = i
    seg.append((bas, n))
    alarmlar = []
    for (s0, s1) in seg:
        for st in range(s0 + BAGLAM_EN_AZ, s1 - PENCERE_EN_AZ + 1):
            c0 = max(s0, st - BAGLAM_EN_COK)
            cw, cb = w[c0:st], b[c0:st]
            K = len(cw)
            a_, be = huber_dogru(cw, cb, HUBER_SIGMA * s)
            for e in sorted({min(s1, st + k) for k in PENCERELER}):
                ww, wb = w[st:e], b[st:e]
                d = wb - (a_ + be * ww)
                med = float(np.median(d))
                m = float(np.mean(np.clip(d, med - KIRP_SIGMA * s, med + KIRP_SIGMA * s)))
                xm = float(np.mean(cw)); sxx = float(np.sum((cw - xm) ** 2))
                h = float(np.mean(ww)) - xm
                ext = h * h / sxx if sxx > 1e-9 else 1e9
                var = s * s * (vif / len(ww) + 1.0 / K + ext) + (kappa * h) ** 2
                z = m / math.sqrt(var)
                if abs(z) >= c:
                    alarmlar.append((st, e, 1 if m > 0 else -1, m * 1000, z))
    # birleştir: aynı yönlü, örtüşen / bitişik pencereler (yön başına)
    birlesik = []
    for yon in (-1, 1):
        out = []
        for a in sorted([x for x in alarmlar if x[2] == yon], key=lambda a: a[0]):
            if out and a[0] <= out[-1][1]:
                o = out[-1]
                en = o if abs(o[4]) >= abs(a[4]) else a
                out[-1] = (o[0], max(o[1], a[1]), o[2], en[3], en[4])
            else:
                out.append(a)
        birlesik += out
    # kirli bağlam: önceki ters yönlü uyarının bölgesi bağlamına giren uyarı düşer
    kalan = []
    for u in sorted(birlesik, key=lambda a: (a[0], -abs(a[4]))):
        if not any(k[2] != u[2] and k[0] <= u[0] <= (k[1] - 1) + BAGLAM_EN_COK for k in kalan):
            kalan.append(u)
    return kalan


def gercek_haksiz(veri, c_izgara, vif, sicrama_bol):
    out = {}
    for c in c_izgara:
        blok_n = blok_u = kayit_u = 0
        ayr = {}
        for k in TEK_PARTI:
            d = json.load(open(os.path.join(veri, "cikti-v41", "dokum", f"{k}.json")))
            ns = sorted([n for n in d["notalar"] if n.get("dogru") is not None], key=lambda n: n["q"])
            q = np.array([n["q"] for n in ns], float); t = np.array([n["dogru"] for n in ns], float)
            # yazılı zaman: dörtlük × kaydın ortanca dörtlük süresi (yalnız ölçek; tempo kaydın kendisinden)
            spq = float(np.median(np.diff(t) / np.maximum(np.diff(q), 1e-6)))
            w = q * spq
            # σ̂: iki komşulu z'den (motorun gördüğü) → nota başı σ = σ_z / √1,5
            z = [1000 * (t[i] - (t[i - 1] + (q[i] - q[i - 1]) / (q[i + 1] - q[i - 1]) * (t[i + 1] - t[i - 1])))
                 for i in range(1, len(q) - 1) if q[i + 1] > q[i - 1]]
            sig = 1.4826 * float(np.median(np.abs(z))) / math.sqrt(1.5) if z else 0.0
            parcalar = [(0, len(q))]
            if sicrama_bol and d.get("sicramalar"):
                kes = sorted({int(x.split("→")[1].split()[0]) for x in d["sicramalar"]})
                ol = [n["olcu"] for n in ns]
                sinir = [0] + [next((i for i, o in enumerate(ol) if o >= m), len(ol)) for m in kes] + [len(ol)]
                parcalar = [(sinir[i], sinir[i + 1]) for i in range(len(sinir) - 1) if sinir[i + 1] > sinir[i]]
            uy = []
            for (p0, p1) in parcalar:
                for (a, e, yon, ms, zz) in bolum_uyarilari(w[p0:p1], t[p0:p1], sig, c, vif):
                    uy.append((p0 + a, p0 + e, yon, ms, zz))
            # bölüm birimi: 16 dörtlük blok (≈ 4 ölçü), ≥ 4 notalı
            bloklar = {}
            for i, qq in enumerate(q):
                bloklar.setdefault(int(qq // 16), []).append(i)
            bn = [bk for bk, ix in bloklar.items() if len(ix) >= 4]
            bu = [bk for bk in bn if any(a <= max(bloklar[bk]) and e - 1 >= min(bloklar[bk]) for (a, e, *_r) in uy)]
            blok_n += len(bn); blok_u += len(bu); kayit_u += 1 if uy else 0
            ayr[k] = {"sigma_ms": round(sig, 1), "blok": len(bn), "uyarili_blok": len(bu),
                      "uyarilar": [{"q": [float(q[a]), float(q[e - 1])], "yon": yon, "ms": round(ms), "z": round(zz, 1)} for (a, e, yon, ms, zz) in uy]}
        out[str(c)] = {"blok_n": blok_n, "uyarili_blok": blok_u, "haksiz_blok_orani": round(blok_u / max(1, blok_n), 4),
                       "uyarili_kayit": kayit_u, "kayit_n": len(TEK_PARTI), "ayrinti": ayr}
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--veri", default=_veri())
    ap.add_argument("--json")
    ap.add_argument("--vif", type=float, default=None, help="verilmezse ön-kayıttaki VIF (1,1)")
    ap.add_argument("--yalniz-bagimsizlik", action="store_true")
    g = ap.parse_args()
    bag = bagimsizlik(g.veri)
    sonuc = {"bagimsizlik": bag, "suruklenme": suruklenme(g.veri)}
    if not g.yalniz_bagimsizlik:
        vif = g.vif if g.vif is not None else VIF
        izg = [3.0, 3.5, 4.0, 4.5]
        sonuc["haksiz_gercek"] = gercek_haksiz(g.veri, izg, vif, False)
        sonuc["haksiz_gercek_sicrama_bolumlu"] = gercek_haksiz(g.veri, izg, vif, True)
    js = json.dumps(sonuc, ensure_ascii=False, indent=1)
    if g.json:
        open(g.json, "w").write(js)
    print(js)


if __name__ == "__main__":
    sys.exit(main())
