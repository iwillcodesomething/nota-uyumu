#!/usr/bin/env python3
"""v5 ritim (K-075) yöntem (a) GİRİŞ: sus / nefes sonrası girişte erken/geç uyarısı. (b) EĞİLİM ayrı ajanda
(dal v5-ritim-egilim, docs/olcumler/v5-ritim-egilim-onkayit.md); burada yok.

Ön-kayıt: docs/olcumler/v5-ritim-iki-onkayit.md. Yalnız özet istatistik; ses okunmaz. Girdi (git dışı, ana kopya):
`testdata-ozel/cikti-v41/dokum/<kayit>.json` (A3 dökümü: `q` yazılı konum dörtlük, `dogru` etiketli nota başı sn, `olcu`
çalınma ölçüsü sırası, `sicramalar`) ve `testdata-ozel/cikti/skor/<eser>.json` (OMR notası: yazılı süreler → nota
önündeki yazılı sus). Kayıt → eser eşlemesi `cikti-v41/tempo-gercek.json`.

1. `giris`: girişlerin (önünde ≥ 0,5 dörtlük yazılı sus olan nota başı) ve iç notaların doğal sapması; yerel tempo
   referansı girişten ÖNCEKİ ≤ 8 notanın Huber doğrusu (çekirdek `GirisRitim` ile aynı yordam).
2. `denetim`: gerçek 5 kayıtta (ritim hatasız varsayılır) haksız giriş uyarısı sayımı, c ızgarasında. Gerçek veride nota
   sonu yok: nefes girişi ve fermata (önceki notanın tutulma uzaması) denetimi yapılamaz (ön-kayıt §1).

Kullanım: python3 scripts/kontrol_ritim_iki.py [--veri testdata-ozel] [--json cikti.json]
"""
import argparse, collections, json, math, os, sys

import numpy as np

TEK_PARTI = ["Bisiklet_Bass_yeni.wav", "Jentends_le_moulin_soprano-tenor.m4a", "K_z_lc_k_-_Alto.m4a",
             "K_z_lc_k_-_Soprano.m4a", "K_z_lc_klar_Bass_F_rat.mp3"]

# ---- ortak (BolumRitim / v5-ritim-onkayit ile aynı)
SIGMA_TABAN_MS = 40.0
KAPPA = 0.016
VIF = 1.1
SERBEST_SN = 0.35
UZUN_BOSLUK_SN = 4.0
HUBER_SIGMA = 1.5
# ---- (a) GİRİŞ (çekirdek GirisRitim)
SUS_EN_AZ_DORTLUK = 0.5
BAGLAM_EN_COK, BAGLAM_EN_AZ = 8, 4
GIRIS_GRUP = 3            # giriş notası + aynı cümlede sonraki ≤ 2 nota (kalıcı kayma); ön-kayıt §2
GRUP_EN_AZ = 2            # giriş + en az bir sonraki nota (kayma doğrulanmadan uyarı yok; R-3)
EN_AZ_MS = 100.0          # ritim ölçütü 100 ms (değişmez): |d| < 100 ms uyarı değil
C_IZGARA = [3.0, 3.5, 4.0, 4.5, 5.0]


def _veri():
    d = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    while os.path.dirname(d) != d:
        if os.path.isdir(os.path.join(d, "testdata-ozel", "cikti-v41")):
            return os.path.join(d, "testdata-ozel")
        d = os.path.dirname(d)
    return "testdata-ozel"


def huber(x, y, delta, tur=8, kare=False):
    """Huber ağırlıklı doğru (kare=True: ikinci derece). Dönüş: katsayılar, son ağırlıklar."""
    x = np.asarray(x, float); y = np.asarray(y, float)
    A = np.stack([np.ones_like(x), x] + ([x * x] if kare else []), 1)
    w = np.ones_like(x)
    k = None
    for _ in range(tur):
        W = np.sqrt(w)
        k = np.linalg.lstsq(A * W[:, None], y * W, rcond=None)[0]
        r = np.abs(y - A @ k)
        w = np.where(r <= delta, 1.0, delta / np.maximum(r, 1e-9))
    return k, w


# ---------------------------------------------------------------- gerçek veri

def yukle(veri):
    """Kayıt başına etiketli notalar: q (dörtlük), w (yazılı sn), t (nota başı sn), sus (önündeki yazılı sus, dörtlük),
    sinir (A3 tempo sıçraması: yazılı tempo/ölçü uzunluğu değişimi → bölüm sınırı, nota sırası)."""
    eser = {k["kayit"]: k["eser"] for k in json.load(open(os.path.join(veri, "cikti-v41", "tempo-gercek.json")))["kayitlar"]}
    out = {}
    for k in TEK_PARTI:
        d = json.load(open(os.path.join(veri, "cikti-v41", "dokum", f"{k}.json")))
        s = json.load(open(os.path.join(veri, "cikti", "skor", f"{eser[k]}.json")))
        lid = d["notalar"][0]["parti"]
        hat = next(p for p in s["partiler"] if p["id"] == lid)
        ol = s["olculer"]
        etiket = {}
        for i, m in enumerate(ol):
            etiket.setdefault(m["etiket"], i)
        olcude = collections.defaultdict(list)
        for n in hat["notalar"]:
            olcude[n[3] - 1].append(n)
        W = []   # çalınma sırasına açılmış yazılı notalar: (q, süre_q, midi, spq)
        for om in d["olculer"]:
            mi = etiket[om["etiket"]]
            m = ol[mi]
            spq = (m["son"] - m["bas"]) / m["ceyrek"]
            for n in olcude[mi]:
                W.append((om["q0"] + (n[1] - m["bas"]) / spq, n[2] / spq, n[0], spq))
        W.sort()
        ns = sorted([n for n in d["notalar"] if n.get("dogru") is not None], key=lambda n: n["q"])
        q, t, sus, w = [], [], [], []
        for n in ns:
            ix = min(range(len(W)), key=lambda i: abs(W[i][0] - n["q"]) + (0 if W[i][2] == n["midi"] else 9))
            onceki = [x for x in W[:ix] if x[0] < W[ix][0] - 1e-3]
            sus.append(W[ix][0] - max(x[0] + x[1] for x in onceki) if onceki else float("nan"))
            q.append(n["q"]); t.append(n["dogru"]); w.append(n["q"] * W[ix][3])
        q = np.array(q); sinir = set()
        for x in d.get("sicramalar", []):
            m = int(x.split("→")[1].split()[0])
            i = next((i for i, n in enumerate(ns) if n["olcu"] >= m), None)
            if i:
                sinir.add(i)
        out[k] = {"q": q, "w": np.array(w), "t": np.array(t), "sus": np.array(sus), "sinir": sinir}
    return out


def kayit_sigma(q, t):
    """σ̂: motorun iki komşulu z'sinden (nota başı σ = σ_z / √1,5)."""
    z = [1000 * (t[i] - (t[i - 1] + (q[i] - q[i - 1]) / (q[i + 1] - q[i - 1]) * (t[i + 1] - t[i - 1])))
         for i in range(1, len(q) - 1) if q[i + 1] > q[i - 1]]
    return 1.4826 * float(np.median(np.abs(z))) / math.sqrt(1.5) if z else 0.0


def bolumler(w, b, tempo, sinir=()):
    """Bölüm sınırları (BolumRitim ile aynı): serbest uzama ≥ 0,35 sn, ≥ 4 sn ölçülmemiş aralık, yazılı tempo değişimi."""
    kes = [0]
    for i in range(1, len(w)):
        dw = w[i] - w[i - 1]
        if (b[i] - b[i - 1]) - dw * tempo >= SERBEST_SN or dw * tempo >= UZUN_BOSLUK_SN or i in sinir:
            kes.append(i)
    kes.append(len(w))
    return [(kes[i], kes[i + 1]) for i in range(len(kes) - 1) if kes[i + 1] > kes[i]]


def ortanca_tempo(w, b):
    ora = [(b[i] - b[i - 1]) / (w[i] - w[i - 1]) for i in range(1, len(w)) if w[i] - w[i - 1] > 1e-3]
    return float(np.median(ora)) if ora else 1.0


# ---------------------------------------------------------------- (a) GİRİŞ

def giris_olcumleri(w, b, sus_sn, sigma_ms, tempo, sinir=(), grup=GIRIS_GRUP, kappa=KAPPA, giris_mi=None, serbest_onceki=None):
    """Her aday nota (giris_mi[i] True; None ise hepsi) için: bağlam = aynı bölümde önceki ≤ 8 (≥ 4) nota, Huber doğrusu;
    d = giriş grubunun (giriş + sonraki ≤ grup−1 nota, aynı bölümde ve araya yeni sus girmeden) artık ortalaması; z.
    Giriş sınırı (sus) bağlamı bölmez; sınır yalnız serbest uzama (girişin kendisi hariç: o ölçülen şeydir), uzun boşluk ve
    yazılı tempo değişimi. serbest_onceki[i]: girişten önceki notanın tutulma uzaması ≥ 0,35 sn (fermata) → değerlendirilmez."""
    n = len(w)
    s = max(SIGMA_TABAN_MS, sigma_ms) / 1000.0
    kes = set()
    for i in range(1, n):
        dw = w[i] - w[i - 1]
        gir = sus_sn[i] > 0 if giris_mi is None else giris_mi[i]
        if (not gir and (b[i] - b[i - 1]) - dw * tempo >= SERBEST_SN) or dw * tempo >= UZUN_BOSLUK_SN or i in sinir:
            kes.add(i)
    out = []
    for j in range(n):
        if giris_mi is not None and not giris_mi[j]:
            continue
        if serbest_onceki is not None and serbest_onceki[j]:
            continue
        if j in kes:
            continue
        c0 = j - 1          # bağlam: önceki notalar, bir bölüm sınırı başlangıcında durur (sınır notası dahil)
        while c0 > 0 and j - c0 < BAGLAM_EN_COK and c0 not in kes:
            c0 -= 1
        cw, cb = w[c0:j], b[c0:j]
        if len(cw) < BAGLAM_EN_AZ:
            continue
        (a_, be), _ = huber(cw, cb, HUBER_SIGMA * s)
        e = j + 1
        while e < n and e - j < grup and e not in kes and (giris_mi is None or not giris_mi[e]) and \
                (b[e] - b[e - 1]) - (w[e] - w[e - 1]) * be < SERBEST_SN:
            e += 1
        d = b[j:e] - (a_ + be * w[j:e])
        m = float(np.mean(d))
        xm = float(np.mean(cw)); sxx = float(np.sum((cw - xm) ** 2))
        h = float(np.mean(w[j:e])) - xm
        ext = h * h / sxx if sxx > 1e-9 else 1e9
        var = s * s * (VIF / (e - j) + 1.0 / len(cw) + ext) + (kappa * h * be) ** 2
        out.append({"j": j, "k": e - j, "d_ms": m * 1000, "d1_ms": float(d[0]) * 1000, "h_sn": h, "z": m / math.sqrt(var),
                    "sd_ms": 1000 * math.sqrt(var)})
    return out


def giris_dogal(V):
    """Girişler (sus ≥ 0,5 dörtlük) ve iç notalar: aynı yordamla d (giriş grubu) ve d1 (yalnız giriş notası)."""
    gir, ic, kay = [], [], {}
    for k, r in V.items():
        q, w, t = r["q"], r["w"], r["t"]
        sig = kayit_sigma(q, t)
        tempo = ortanca_tempo(w, t)
        spq = w[1] / q[1] if q[1] else 0.6667
        sus_sn = np.nan_to_num(r["sus"], nan=0.0) * spq
        gmi = sus_sn >= SUS_EN_AZ_DORTLUK * spq - 1e-6
        g = giris_olcumleri(w, t, sus_sn, sig, tempo, r["sinir"], giris_mi=gmi)
        # iç notalar: önünde sus olmayan notalar, aynı yordam (grup içinde yeni sus girmez)
        ii = giris_olcumleri(w, t, sus_sn, sig, tempo, r["sinir"], giris_mi=None)
        ii = [x for x in ii if not gmi[x["j"]]]
        gir += g; ic += ii
        kay[k] = {"sigma_ms": round(sig, 1), "giris_n": len(g), "giris_ozet": ozet([x["d_ms"] for x in g])}
    return gir, ic, kay


def ozet(x):
    x = np.asarray(x, float)
    if len(x) == 0:
        return {"n": 0}
    a = np.abs(x)
    return {"n": int(len(x)), "medyan": round(float(np.median(x)), 1),
            "sigma_mad": round(float(1.4826 * np.median(np.abs(x - np.median(x)))), 1),
            **{f"abs_p{p}": round(float(np.percentile(a, p)), 1) for p in (50, 90, 95, 99)}, "abs_max": round(float(a.max()), 1)}


def denetim(V, izgara=C_IZGARA):
    """Gerçek 5 kayıtta haksız giriş uyarısı (birim: değerlendirilen giriş; giriş grubu ≥ GRUP_EN_AZ)."""
    olc = []
    for k, r in V.items():
        q, w, t = r["q"], r["w"], r["t"]
        spq = w[1] / q[1] if q[1] else 0.6667
        sus_sn = np.nan_to_num(r["sus"], nan=0.0) * spq
        gmi = sus_sn >= SUS_EN_AZ_DORTLUK * spq - 1e-6
        for sinirli in (True, False):
            for x in giris_olcumleri(w, t, sus_sn, kayit_sigma(q, t), ortanca_tempo(w, t), r["sinir"] if sinirli else (), giris_mi=gmi):
                olc.append((k, sinirli, x))
    out = {}
    for sinirli in (True, False):
        ss = [(k, x) for (k, s_, x) in olc if s_ == sinirli]
        deg = [(k, x) for (k, x) in ss if x["k"] >= GRUP_EN_AZ]
        satir = {"degerlendirilen": len(deg), "aday": len(ss), "degerlendirilemedi_orani": round(1 - len(deg) / max(1, len(ss)), 3)}
        for c in izgara:
            u = [(k, x) for (k, x) in deg if abs(x["z"]) >= c and abs(x["d_ms"]) >= EN_AZ_MS]
            satir[str(c)] = {"uyari": len(u), "oran": round(len(u) / max(1, len(deg)), 4),
                             "ayrinti": [{"kayit": k[:14], "d_ms": round(x["d_ms"]), "z": round(x["z"], 1)} for (k, x) in u]}
        out["sicrama_sinirli" if sinirli else "sicramasiz"] = satir
    return out


# ---------------------------------------------------------------- sentetik dev değerlendirmesi (motor dökümünden)

def _giris_tani(tani):
    """KONTROL_DOKUM tanısından değerlendirilen girişler: [(nota_indeksi, kayıt_bas, z, ms)]."""
    out = []
    for k, z in tani.items():
        if not k.startswith("giris_z:"):
            continue
        _, i, kb = k.split(":")
        ms = tani.get(f"giris_ms:{i}:{kb}")
        out.append((int(i), None if kb == "null" else float(kb), z, ms))
    return out


def _ritim_turu(s, h):
    """Kotlin BolumRitim.tur / web ritimTuru eşi (gösterilen tür)."""
    ns = s["notalar"]
    ilk = h["notalar"][0]
    k = next((i for i, n in enumerate(ns) if n["i"] == ilk and h["olcuBas"] <= n["olcu"] <= h["olcuSon"] and n["bas"] is not None), -1)
    onceki = next((n for n in reversed(ns[:k]) if n["son"] is not None), None) if k > 0 else None
    giris = onceki is not None and ns[k]["bas"] - onceki["son"] >= 0.25
    return ("ERKEN_GIRIS" if giris else "ACELE") if h["yon"] < 0 else ("GEC_GIRIS" if giris else "SURUKLEME")


def degerlendir(kulliyat, dokum, izgara=C_IZGARA):
    """Bir küme: temiz kayıtlarda haksız giriş uyarısı (birim: değerlendirilen giriş) ve giriş hatası yakalama."""
    sat = {"haksiz": {str(c): 0 for c in izgara}, "giris_n": 0, "aday_giris": 0, "kayit_temiz": 0,
           "kayit_uyarili": {str(c): 0 for c in izgara}, "ayrinti_haksiz": []}
    yak = []
    for o in sorted(os.listdir(kulliyat)):
        df = os.path.join(kulliyat, o, "dogruluk.json")
        kf = os.path.join(dokum, f"{o}.json")
        if not os.path.exists(df) or not os.path.exists(kf):
            continue
        d = json.load(open(df)); s = json.load(open(kf))
        tani = json.load(open(os.path.join(dokum, f"{o}.tani.json")))
        g = _giris_tani(tani)
        ns = d["notalar"]
        aday = sum(1 for a, b in zip(ns, ns[1:]) if a["kayit_son"] is not None and b["kayit_bas"] is not None
                   and b["plan_bas"] - a["kayit_son"] > 0.2 and d["kosul"] == "giris")
        notada_ritim = any(n["hata"] and n["hata"]["tur"] in ("ERKEN", "GEC") for n in ns)
        temiz = d["yer"]["var"] and d["kosul"] != "eslik" and not notada_ritim and not d.get("bolum_hatalari")
        if temiz:
            sat["giris_n"] += len(g); sat["aday_giris"] += aday; sat["kayit_temiz"] += 1
            for c in izgara:
                u = [x for x in g if abs(x[2]) >= c and x[3] is not None and abs(x[3]) >= EN_AZ_MS]
                sat["haksiz"][str(c)] += len(u)
                sat["kayit_uyarili"][str(c)] += 1 if u else 0
                if c == izgara[0]:
                    sat["ayrinti_haksiz"] += [{"ornek": o, "i": x[0], "z": round(x[2], 1), "ms": round(x[3])} for x in u]
        for h in d.get("bolum_hatalari", []):
            if h["tur"] not in ("ERKEN_GIRIS", "GEC_GIRIS"):
                continue
            i0 = h["nota_indeksleri"][0]
            es = [x for x in g if x[0] == i0 and x[1] is not None and abs(x[1] - h["kayit_bas"]) <= 0.5]
            kay = {"ornek": o, "tur": h["tur"], "deger": h["deger"], "yon": h["yon"], "degerlendirildi": bool(es)}
            if es:
                x = es[0]
                kay.update(z=x[2], ms=x[3])
                hh = next((e for e in s["hatalar"] if e["tur"] in ("ERKEN", "GEC") and e["notalar"] and e["notalar"][0] == i0
                           and abs(e["bas"] - x[1]) < 1e-6), None)
                kay["gosterilen"] = _ritim_turu(s, hh) if hh else None
            yak.append(kay)
    n = sat["giris_n"]
    out = {"haksiz": {c: {"uyari": v, "oran": round(v / n, 4) if n else None} for c, v in sat["haksiz"].items()},
           "giris_n": n, "aday_giris": sat["aday_giris"],
           "degerlendirilemedi_orani": round(1 - n / sat["aday_giris"], 3) if sat["aday_giris"] else None,
           "kayit_temiz": sat["kayit_temiz"], "kayit_uyarili": sat["kayit_uyarili"], "ayrinti_haksiz": sat["ayrinti_haksiz"]}
    yk = {}
    for boy, deg in (("buyuk", 250.0), ("kucuk", 150.0)):
        hs = [k for k in yak if k["deger"] == deg]
        dg = [k for k in hs if k["degerlendirildi"]]
        satir = {"n": len(hs), "degerlendirilemedi_orani": round(1 - len(dg) / len(hs), 3) if hs else None}
        for c in izgara:
            t = [k for k in dg if abs(k["z"]) >= c and abs(k["ms"]) >= EN_AZ_MS and (1 if k["ms"] > 0 else -1) == k["yon"]]
            satir[str(c)] = {"yakalanan": len(t), "oran": round(len(t) / len(hs), 4) if hs else None}
        for tur in ("ERKEN_GIRIS", "GEC_GIRIS"):
            ht = [k for k in hs if k["tur"] == tur]
            satir[tur] = {"n": len(ht), **{str(c): sum(1 for k in ht if k["degerlendirildi"] and abs(k["z"]) >= c and abs(k["ms"]) >= EN_AZ_MS
                                                         and (1 if k["ms"] > 0 else -1) == k["yon"]) for c in izgara}}
        yk[boy] = satir
    gos = [k for k in yak if k.get("gosterilen")]
    out["yakalama"] = yk
    out["tur_dogrulugu_c3"] = {"n": len(gos), "dogru": sum(1 for k in gos if k["gosterilen"] == k["tur"])}
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--veri", default=_veri())
    ap.add_argument("--json")
    ap.add_argument("--degerlendir", nargs=2, metavar=("KULLIYAT_KUME", "DOKUM"), help="sentetik dev: motor dökümünden")
    g = ap.parse_args()
    if g.degerlendir:
        js = json.dumps(degerlendir(*g.degerlendir), ensure_ascii=False, indent=1)
        if g.json:
            open(g.json, "w").write(js)
        print(js)
        return
    V = yukle(g.veri)
    gir, ic, kay = giris_dogal(V)
    sonuc = {"giris": {
        "giris_grup_d": ozet([x["d_ms"] for x in gir]), "giris_tek_d1": ozet([x["d1_ms"] for x in gir]),
        "giris_z": ozet([x["z"] for x in gir]), "giris_h_sn": ozet([x["h_sn"] for x in gir]),
        "ic_grup_d": ozet([x["d_ms"] for x in ic]), "ic_tek_d1": ozet([x["d1_ms"] for x in ic]), "ic_z": ozet([x["z"] for x in ic]),
        "ic_h_sn": ozet([x["h_sn"] for x in ic]), "kayit": kay}}
    sonuc["denetim"] = denetim(V)
    js = json.dumps(sonuc, ensure_ascii=False, indent=1)
    if g.json:
        open(g.json, "w").write(js)
    print(js)


if __name__ == "__main__":
    sys.exit(main())
