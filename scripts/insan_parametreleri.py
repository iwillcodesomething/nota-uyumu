#!/usr/bin/env python3
"""K-082 §4.2: gerçek kayıtlardan "insan doğrusu" parametreleri (uydurma yok).

Kaynak: testdata-ozel/ses içindeki hakem etiketli tek parti kayıtları. Notalar hakemin UYUYOR dediği (doğru söylenmiş)
notalardır (testdata-ozel/hakem/<kayıt>.json); hakem güncellemesindeki notalar (guncelleme-*.json) ve KAYIT_SAPMASI
dışarıda kalır. Notanın kayıttaki yeri ve süresi ürünün hizalamasından (testdata-ozel/cikti/x5-gercek-notalar.json;
hakem dosyasıyla sıra sıra aynı, t eşitliği denetlenir), yazılı yeri skor JSON'undan (testdata-ozel/cikti/skor).

Perde: SwiftF0 (MIT, repodaki core/src/jvmTest/resources/swiftf0/model.onnx; 16 kHz, 16 ms atlama), hedeften bağımsız.
Ölçümler ürünün puanlamasını kullanmaz; yalnız perde eğrisi, güven ve kare enerjisi.

Çıktı: docs/olcumler/insan-parametreleri.json (dağılımların nicelikleri; üreteç bunu okur) ve .md (tablo).
Önbellek: testdata-ozel/insan-dogrusu/onbellek/<kayıt>.npz (git dışı).

Kullanım: python3 scripts/insan_parametreleri.py [--veri testdata-ozel] [--cikti docs/olcumler]
"""
import argparse, json, math, os, subprocess, sys

import numpy as np

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = os.path.join(KOK, "core", "src", "jvmTest", "resources", "swiftf0", "model.onnx")
SR = 16000
HOP = 256
DT = HOP / SR  # 16 ms
GUVEN = 0.6    # sesli kare eşiği (SwiftF0 güveni)
SURUM = 1
UNSUZ_DB = 6.0  # ünsüz karesi: kayıt taban enerjisinin (10. yüzdelik) bu kadar üstü; kayıtların dinamik aralığı dar (≈ 13 dB)

# Hakem etiketli kayıtlar: (dosya, parti grubu, eşlik). Dördü de tek parti, eşliksiz (GERCEK-TEST-SONUCLARI "Ses envanteri").
KAYITLAR = [
    ("Bisiklet_Bass_yeni.wav", "Bas", "eşliksiz", "Bisiklet_SSATB"),
    ("K_z_lc_k_-_Alto.m4a", "Alto", "eşliksiz", "k_z_lc_klar_oldu_mu_1"),
    ("K_z_lc_k_-_Soprano.m4a", "Soprano", "eşliksiz", "k_z_lc_klar_oldu_mu_1"),
    ("K_z_lc_klar_Bass_F_rat.mp3", "Bas", "eşliksiz", "k_z_lc_klar_oldu_mu_1"),
]
NICELIKLER = [5, 10, 25, 50, 75, 90, 95]


# ------------------------------------------------------------------ perde

class SwiftF0:
    """swift-f0 0.3.0 `detect` aktarımı (scripts/x4_nota_olc.py ile aynı parçalama)."""
    PENCERE, SOL, ILERI, SESSIZ = 1875, 11, 10, 1e-3

    def __init__(self):
        import onnxruntime as ort
        o = ort.SessionOptions()
        o.intra_op_num_threads = 2
        self.s = ort.InferenceSession(MODEL, o, providers=["CPUExecutionProvider"])

    def _calis(self, x):
        p, g = self.s.run(["pitch", "confidence"], {"audio": x[None, :].astype(np.float32),
                                                    "fmin": np.asarray(46.875, np.float32), "fmax": np.asarray(2093.75, np.float32)})
        p, g = np.asarray(p[0], np.float64), np.asarray(g[0], np.float64)
        n = len(g)
        h = x[: n * HOP].reshape(n, HOP) if len(x) >= HOP * n else np.pad(x, (0, n * HOP - len(x)))[: n * HOP].reshape(n, HOP)
        g[np.abs(h).max(axis=1) < self.SESSIZ] = 0.0
        return p, g

    def tespit(self, x):
        n = max(1, len(x) // HOP)
        P, G = [], []
        for bas in range(0, n, self.PENCERE):
            son = min(bas + self.PENCERE, n)
            sol = max(0, bas - self.SOL)
            w = x[sol * HOP:(son + self.ILERI) * HOP] if son < n else x[sol * HOP:]
            p, g = self._calis(w)
            P.append(p[bas - sol:son - sol])
            G.append(g[bas - sol:son - sol])
        return np.concatenate(P), np.concatenate(G)


def ses_oku(yol):
    r = subprocess.run(["ffmpeg", "-v", "error", "-i", yol, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                       check=True, stdout=subprocess.PIPE)
    return np.frombuffer(r.stdout, dtype=np.float32).astype(np.float64)


def perde_izi(yol, onbellek, sf):
    os.makedirs(onbellek, exist_ok=True)
    o = os.path.join(onbellek, os.path.basename(yol) + ".npz")
    if os.path.exists(o):
        d = np.load(o)
        return d["hz"], d["guven"], d["db"]
    x = ses_oku(yol)
    hz, g = sf.tespit(x)
    n = len(hz)
    # kare enerjisi (dB), 32 ms pencere, karenin merkezinde
    xp = np.pad(x, (HOP, HOP))
    e = np.array([np.mean(xp[i * HOP: i * HOP + 2 * HOP] ** 2) for i in range(n)])
    db = 10 * np.log10(e + 1e-12)
    np.savez_compressed(o, hz=hz, guven=g, db=db)
    return hz, g, db


# ------------------------------------------------------------------ yardımcılar

def ort_kayan(x, k):
    """NaN'a dayanıklı merkezli kayan ortalama (k tek)."""
    h = k // 2
    out = np.full(len(x), np.nan)
    for i in range(len(x)):
        w = x[max(0, i - h): i + h + 1]
        w = w[~np.isnan(w)]
        if len(w):
            out[i] = w.mean()
    return out


def theil_sen(x, y):
    x, y = np.asarray(x, float), np.asarray(y, float)
    s = [(y[j] - y[i]) / (x[j] - x[i]) for i in range(len(x)) for j in range(i + 1, len(x)) if abs(x[j] - x[i]) > 1e-9]
    if not s:
        return None
    b = float(np.median(s))
    a = float(np.median(y - b * x))
    return a, b


def dagilim(v, aciklama=None):
    v = np.asarray([a for a in v if a is not None and not (isinstance(a, float) and math.isnan(a))], float)
    d = {"n": int(len(v))}
    if len(v):
        d["nicelik"] = {str(q): round(float(np.percentile(v, q)), 3) for q in NICELIKLER}
        d["ortanca"], d["p90"], d["p95"] = d["nicelik"]["50"], d["nicelik"]["90"], d["nicelik"]["95"]
        d["ortalama"] = round(float(v.mean()), 3)
    if aciklama:
        d["aciklama"] = aciklama
    return d


# ------------------------------------------------------------------ nota çözümlemesi

def yazili_yerler(skor, parti_ad, notalar):
    """x5 notalarına yazılı başlangıç/süre (vuruş) ve kesintisiz zincir içindeki birikimli yazılı konum."""
    parti = next(p for p in skor["partiler"] if p["ad"] == parti_ad)
    olcu = {o["etiket"]: (i + 1, o) for i, o in enumerate(skor["olculer"])}
    yazili = {}
    for n in parti["notalar"]:
        yazili.setdefault(n[3], []).append(n)
    for k in yazili:
        yazili[k].sort(key=lambda n: n[1])
    # aynı ölçü etiketli ardışık koşular
    kosular, i = [], 0
    while i < len(notalar):
        j = i
        while j + 1 < len(notalar) and notalar[j + 1]["olcu"] == notalar[i]["olcu"]:
            j += 1
        kosular.append((i, j))
        i = j + 1
    w = [None] * len(notalar)
    for i, j in kosular:
        et = notalar[i]["olcu"]
        if et not in olcu:
            continue
        oi, o = olcu[et]
        yz = yazili.get(oi, [])
        if len(yz) != j - i + 1 or any(yz[k][0] != notalar[i + k]["midi"] for k in range(len(yz))):
            continue
        for k in range(len(yz)):
            w[i + k] = (yz[k][1], yz[k][2], o["bas"], o["son"])
    # birikimli konum (vuruş); zincir bir eşlenmeyen notada kopar
    W, zincir, z = [None] * len(notalar), [None] * len(notalar), 0
    for i in range(len(notalar)):
        if w[i] is None:
            z += 1
            continue
        if i > 0 and w[i - 1] is not None and W[i - 1] is not None:
            a, b = w[i - 1], w[i]
            if a[2] == b[2]:
                d = b[0] - a[0]
            else:
                d = (a[3] - a[0]) + (b[0] - b[2])
            if d <= 0 or d > 12:
                z += 1
                W[i] = 0.0
            else:
                W[i] = W[i - 1] + d
        else:
            z += 1
            W[i] = 0.0
        zincir[i] = z
    return w, W, zincir


def notalar_coz(hz, guven, db, notalar):
    """Her nota için kayıttaki sesli koşu, sabitlenme, çekirdek ve ölçümler."""
    n = len(hz)
    t_kare = np.arange(n) * DT
    gurultu_db = float(np.percentile(db, 10))
    out = []
    for i, nt in enumerate(notalar):
        r = {"i": i}
        out.append(r)
        t0, t1 = nt["t"], nt["t"] + nt["sure"]
        onceki_t1 = notalar[i - 1]["t"] + notalar[i - 1]["sure"] if i else t0 - 1.0
        sonraki_t0 = notalar[i + 1]["t"] if i + 1 < len(notalar) else t1 + 1.0
        onc_n = notalar[i - 1] if i else None
        son_n = notalar[i + 1] if i + 1 < len(notalar) else None
        # pencere: komşu notanın yarısına girmez; aynı perdeli komşuda sınır hizalanmış sınırdır
        lo = t0 - 0.20 if onc_n is None else max(t0 - 0.20, onc_n["t"] + 0.5 * (t0 - onc_n["t"]))
        hi = t1 + 0.20 if son_n is None else min(t1 + 0.20, son_n["t"] + 0.5 * son_n["sure"])
        if onc_n is not None and onc_n["midi"] == nt["midi"]:
            lo = max(lo, min(t0, onceki_t1))
        if son_n is not None and son_n["midi"] == nt["midi"]:
            hi = min(hi, max(t1, sonraki_t0))
        a, b = max(0, int(lo / DT)), min(n, int(math.ceil(hi / DT)) + 1)
        if b - a < 4:
            continue
        f = hz[a:b]
        c = np.where((guven[a:b] >= GUVEN) & (f > 0), 1200 * np.log2(np.maximum(f, 1e-6) / (440 * 2 ** ((nt["midi"] - 69) / 12))), np.nan)
        katlanan = 0
        for k in range(len(c)):
            if not np.isnan(c[k]) and abs(c[k]) > 600:
                kk = c[k] - 1200 * round(c[k] / 1200)
                if abs(kk) < 300:
                    c[k] = kk
                    katlanan += 1
                else:
                    c[k] = np.nan
        gecerli = ~np.isnan(c) & (np.abs(np.nan_to_num(c, nan=1e9)) < 350)
        # komşu notanın perdesine daha yakın kare bu notaya ait değil (adım adım ilerleyişte koşu taşmasın)
        orta_k = int(((t0 + t1) / 2) / DT) - a
        for komsu, yan in ((onc_n, -1), (son_n, 1)):
            if komsu is None or komsu["midi"] == nt["midi"]:
                continue
            dk = 100.0 * (komsu["midi"] - nt["midi"])
            for k in range(len(c)):
                if gecerli[k] and (k - orta_k) * yan > 0 and abs(c[k] - dk) < abs(c[k]):
                    gecerli[k] = False
        # notanın ortasına en yakın geçerli kare; oradan kesintisiz (≤ 2 kare boşluk) koşu
        orta = int(((t0 + t1) / 2) / DT) - a
        idx = np.where(gecerli)[0]
        if not len(idx):
            continue
        m0 = idx[np.argmin(np.abs(idx - orta))]
        if abs(m0 - orta) * DT > max(0.15, 0.4 * (t1 - t0)):
            continue
        s, e = m0, m0
        while s - 1 >= 0 and (gecerli[s - 1] or (s - 2 >= 0 and gecerli[s - 2]) or (s - 3 >= 0 and gecerli[s - 3])):
            s -= 1
            while not gecerli[s]:
                s -= 1
        while e + 1 < len(c) and (gecerli[e + 1] or (e + 2 < len(c) and gecerli[e + 2]) or (e + 3 < len(c) and gecerli[e + 3])):
            e += 1
            while not gecerli[e]:
                e += 1
        kos = c[s:e + 1]
        sure = (e - s + 1) * DT
        r.update({"bas": (a + s) * DT, "son": (a + e + 1) * DT, "kosu_sn": sure, "katlanan": katlanan,
                  "sesli_kare": int(np.sum(~np.isnan(kos)))})
        # legato: koşunun hemen öncesi de sesli (önceki notanın perdesi), sessizlik yok
        onc = a + s - 1
        r["legato_giris"] = bool(onc >= 0 and guven[onc] >= GUVEN and hz[onc] > 0 and (a + s) * DT - onceki_t1 < 0.08 and i > 0)
        if sure < 0.20:
            continue
        L = len(kos)
        cek = kos[int(0.3 * L): max(int(0.3 * L) + 1, int(0.9 * L))]
        cek = cek[~np.isnan(cek)]
        if len(cek) < 3:
            continue
        m = float(np.median(cek))
        r["merkez"] = m
        sm = ort_kayan(kos, 11)
        # sabitlenme: düzleştirilmiş eğri merkezin ±25 c içine girip 3 kare kalır
        stab = None
        for k in range(L - 3):
            if all(not np.isnan(sm[k + q]) and abs(sm[k + q] - m) <= 25 for q in range(4)):
                stab = k
                break
        ilk = kos[~np.isnan(kos)][:2]
        r["giris_derinlik"] = float(np.mean(ilk) - m) if len(ilk) else None
        r["sabitlenme_sn"] = stab * DT if stab is not None else None
        # vibrato: sabitlenme → bırakma − 100 ms
        if stab is not None:
            v0, v1 = stab, L - int(0.10 / DT)
            vs = kos[v0:v1]
            if len(vs) * DT >= 0.5 and np.mean(np.isnan(vs)) < 0.15:
                xs = np.arange(len(vs))
                ok = ~np.isnan(vs)
                vs = np.interp(xs, xs[ok], vs[ok])
                pol = np.polyfit(xs, vs, 2)
                d = vs - np.polyval(pol, xs)
                Nf = 1024
                F = np.abs(np.fft.rfft(d * np.hanning(len(d)), Nf)) ** 2
                fr = np.fft.rfftfreq(Nf, DT)
                band = (fr >= 3.5) & (fr <= 9.0)
                pay = float(F[band].sum() / (F[fr >= 1.0].sum() + 1e-12))
                tepe = float(fr[band][np.argmax(F[band])])
                # bant geçiren bileşenin genliği (sinüs için tepe = √2 · std)
                D = np.fft.rfft(d, Nf)
                frd = np.fft.rfftfreq(Nf, DT)
                D[(frd < 3.5) | (frd > 9.0)] = 0
                bb = np.fft.irfft(D, Nf)[: len(d)]
                r["vib_hz"], r["vib_c"], r["vib_pay"] = tepe, float(math.sqrt(2) * np.std(bb)), pay
            # bas aralığı kararsızlığı: çekirdekte kısa süreli titreme ve ±50 c dışı kare oranı
            cs = kos[stab: L - int(0.10 / DT)]
            cs = cs[~np.isnan(cs)]
            if len(cs) >= 8:
                yuk = cs - ort_kayan(cs, 5)
                r["titreme_c"] = float(np.std(yuk))
                r["kararsiz_oran"] = float(np.mean(np.abs(cs - m) > 50))
        # nota sonu: son 80 ms ortancası − merkez
        son_k = kos[-5:]
        son_k = son_k[~np.isnan(son_k)]
        if len(son_k) >= 3 and sure >= 0.3:
            r["son_dusus"] = float(np.median(son_k) - m)
        # ünlü gecikmesi: perde başlangıcından önce, sessizlikten sonra gelen enerjili ama perdesiz kareler
        gb = a + s
        k = gb - 1
        while k >= 0 and gb - k <= int(0.25 / DT) and db[k] > gurultu_db + UNSUZ_DB and not (guven[k] >= GUVEN and hz[k] > 0):
            k -= 1
        r["unsuz_sn"] = (gb - 1 - k) * DT
        r["unsuz_once_sessiz"] = bool(k >= 0 and db[k] <= gurultu_db + UNSUZ_DB)
    return out


def legato_gecis(hz, guven, notalar, coz):
    """Kesintisiz ardışık iki notada perde geçişi süresi (%15 → %85 aralık) ve hedefi aşma (cent)."""
    out = []
    for i in range(1, len(notalar)):
        p, q = coz[i - 1], coz[i]
        if "merkez" not in p or "merkez" not in q or not q.get("legato_giris"):
            continue
        d = notalar[i]["midi"] - notalar[i - 1]["midi"]
        if d == 0:
            continue
        c_p = 100 * (notalar[i - 1]["midi"] - 69) + p["merkez"]
        c_q = 100 * (notalar[i]["midi"] - 69) + q["merkez"]
        a, b = int((q["bas"] - 0.25) / DT), int((q["bas"] + 0.35) / DT)
        a, b = max(a, 0), min(b, len(hz))
        f = hz[a:b]
        c = np.where((guven[a:b] >= GUVEN) & (f > 0), 1200 * np.log2(np.maximum(f, 1e-6) / 440.0), np.nan)
        c = c - 1200 * np.round((c - c_q) / 1200) * (np.abs(c - c_q) > 700)
        if np.mean(np.isnan(c)) > 0.2:
            continue
        x = np.arange(len(c))
        ok = ~np.isnan(c)
        c = np.interp(x, x[ok], c[ok])
        c = np.convolve(np.pad(c, 1, mode="edge"), np.ones(3) / 3, mode="valid")
        if abs(c_q - c_p) < 50:
            continue
        u = (c - c_p) / (c_q - c_p)
        try:
            k15 = next(k for k in range(len(u)) if u[k] >= 0.15)
            k85 = next(k for k in range(k15, len(u)) if u[k] >= 0.85)
        except StopIteration:
            continue
        asma = float((max(u[k85: k85 + int(0.15 / DT)]) - 1.0) * abs(c_q - c_p)) if k85 < len(u) else 0.0
        out.append({"sure": (k85 - k15) * DT, "asma_c": max(0.0, asma), "aralik": d})
    return out


def zamanlama(coz, W, zincir, w):
    """Yerel tempo doğrusu (±6 komşu, Theil–Sen) etrafında giriş/bitiş artığı (sn)."""
    giris, bitis = [], []
    for i, r in enumerate(coz):
        if "bas" not in r or W[i] is None or not r.get("dogru"):
            continue
        kom = [j for j in range(max(0, i - 6), min(len(coz), i + 7))
               if j != i and W[j] is not None and zincir[j] == zincir[i] and "bas" in coz[j]]
        if len(kom) < 4:
            continue
        fit = theil_sen([W[j] for j in kom], [coz[j]["bas"] for j in kom])
        if fit is None or fit[1] <= 0:
            continue
        a, b = fit
        rg = r["bas"] - (a + b * W[i])
        if abs(rg) < 1.0:
            giris.append(rg)
            rb = r["son"] - (a + b * (W[i] + w[i][1]))
            if abs(rb) < 1.0:
                bitis.append(rb)
    return giris, bitis


def akort_kaymasi(coz, dogru_mask):
    """Kayıt boyunca merkez perdelerinin (yazılıya göre) yavaş genel sapması."""
    t = np.array([r["bas"] for r, d in zip(coz, dogru_mask) if d and "merkez" in r])
    m = np.array([r["merkez"] for r, d in zip(coz, dogru_mask) if d and "merkez" in r])
    if len(t) < 10:
        return None
    sira = np.argsort(t)
    t, m = t[sira], m[sira]
    kay = np.array([np.median(m[np.abs(t - x) <= 10.0]) for x in t])  # ±10 sn kayan ortanca
    ts = theil_sen(t[:: max(1, len(t) // 120)] / 60.0, m[:: max(1, len(t) // 120)])
    return {"genel_c": float(np.median(m)), "egim_c_dk": ts[1] if ts else None,
            "aralik_c": float(kay.max() - kay.min()), "baslangic_c": float(kay[: max(3, len(kay) // 10)].mean()),
            "bitis_c": float(kay[-max(3, len(kay) // 10):].mean()), "dogal": (m - kay).tolist(),
            "sure_dk": float((t[-1] - t[0]) / 60.0)}


# ------------------------------------------------------------------ ana

def olc(veri, onbellek):
    sf = SwiftF0()
    x5 = {k["kayit"]: k for k in json.load(open(os.path.join(veri, "cikti", "x5-gercek-notalar.json")))["kayitlar"]}
    sonuc = {"kayitlar": []}
    havuz = {}  # (parti, ölçüt) → değerler

    def ekle(parti, ad, v):
        if v is None or (isinstance(v, float) and math.isnan(v)):
            return
        for p in (parti, "Hepsi"):
            havuz.setdefault((p, ad), []).append(float(v))
    for dosya, parti, eslik, eser in KAYITLAR:
        hk = json.load(open(os.path.join(veri, "hakem", dosya + ".json")))
        gun = os.path.join(veri, "hakem", "guncelleme-" + dosya + ".json")
        gun_t = [n["t"] for n in json.load(open(gun))["notalar"]] if os.path.exists(gun) else []
        ns = x5[dosya]["notalar"]
        # hakem notası x5 notasına t eşitliğiyle (< 1 ms) bağlanır; eşi olmayan x5 notası "doğru" sayılmaz
        # (Bisiklet Bas 3 notada hizalar ayrışıyor, Kızılcıklar Bas'ta hakemde 1 nota fazla)
        ht = np.array([h["t"] for h in hk["notalar"]])
        dogru, uyusmaz = [], 0
        for a in ns:
            k = int(np.argmin(np.abs(ht - a["t"])))
            h = hk["notalar"][k]
            ayni = abs(h["t"] - a["t"]) < 1e-3
            uyusmaz += not ayni
            dogru.append(ayni and h["sinif"] == "UYUYOR" and not any(abs(h["t"] - g) < 0.05 for g in gun_t))
        hz, g, db = perde_izi(os.path.join(veri, "ses", dosya), onbellek, sf)
        coz = notalar_coz(hz, g, db, ns)
        for r, d in zip(coz, dogru):
            r["dogru"] = d
        skor = json.load(open(os.path.join(veri, "cikti", "skor", eser + ".json")))
        w, W, zincir = yazili_yerler(skor, x5[dosya]["parti"], ns)
        gir, bit = zamanlama(coz, W, zincir, w)
        for v in gir:
            ekle(parti, "zaman_giris_ms", 1000 * v)
            ekle(parti, "zaman_giris_mutlak_ms", 1000 * abs(v))
        for v in bit:
            ekle(parti, "zaman_bitis_ms", 1000 * v)
        ak = akort_kaymasi(coz, dogru)
        bas_araligi_sinir = 55  # Sol3 altı: bas aralığı (K-065, Y-40 ile aynı sınır)
        for i, (r, d) in enumerate(zip(coz, dogru)):
            if not d or "merkez" not in r:
                continue
            nt = ns[i]
            legato = r.get("legato_giris")
            if not legato and r.get("sabitlenme_sn") is not None and r["giris_derinlik"] is not None:
                dr = r["giris_derinlik"]
                kayar = abs(dr) >= 20 and r["sabitlenme_sn"] >= 3 * DT - 1e-9
                ekle(parti, "giris_kayma_var", 1.0 if kayar else 0.0)
                if not kayar:
                    pass
                elif dr <= -20:
                    ekle(parti, "giris_alttan_derinlik_c", -dr)
                    ekle(parti, "giris_alttan_sure_ms", 1000 * r["sabitlenme_sn"])
                    ekle(parti, "giris_yon_alttan", 1.0)
                else:
                    ekle(parti, "giris_ustten_derinlik_c", dr)
                    ekle(parti, "giris_ustten_sure_ms", 1000 * r["sabitlenme_sn"])
                    ekle(parti, "giris_yon_alttan", 0.0)
                ekle(parti, "sabitlenme_ms", 1000 * r["sabitlenme_sn"])
                ekle(parti, "sabitlenme_pay", r["sabitlenme_sn"] / max(r["kosu_sn"], 1e-3))
            if "vib_hz" in r:
                var = r["vib_pay"] >= 0.5 and r["vib_c"] >= 8
                ekle(parti, "vibrato_var", 1.0 if var else 0.0)
                if var:
                    ekle(parti, "vibrato_hz", r["vib_hz"])
                    ekle(parti, "vibrato_c", r["vib_c"])
                ekle(parti, "cekirdek_dalga_c", r["vib_c"])
            if "son_dusus" in r and i + 1 < len(coz) and not coz[i + 1].get("legato_giris"):
                ekle(parti, "son_dusus_c", r["son_dusus"])
            if not legato and r.get("unsuz_once_sessiz"):
                ekle(parti, "unlu_gecikme_ms", 1000 * r["unsuz_sn"])
            if "titreme_c" in r:
                aralik = "bas_araligi" if nt["midi"] < bas_araligi_sinir else "ust_aralik"
                ekle(parti, f"titreme_{aralik}_c", r["titreme_c"])
                ekle(parti, f"kararsiz_{aralik}_oran", r["kararsiz_oran"])
            ekle(parti, "katlanan_kare_oran", r["katlanan"] / max(1, r["sesli_kare"]))
        # nefes / boşluk: ardışık iki doğru nota, yazılıda arada sus yoksa
        for i in range(1, len(coz)):
            p, q = coz[i - 1], coz[i]
            if not (dogru[i - 1] and dogru[i]) or "bas" not in p or "bas" not in q or w[i - 1] is None or w[i] is None:
                continue
            if zincir[i] != zincir[i - 1]:
                continue
            yaz_bosluk = (W[i] - W[i - 1]) - w[i - 1][1]
            if abs(yaz_bosluk) > 1e-6:
                continue
            bos = q["bas"] - p["son"]
            ekle(parti, "bosluk_ms", 1000 * max(0.0, bos))
            ekle(parti, "legato_pay", 1.0 if q.get("legato_giris") else 0.0)
            if not q.get("legato_giris"):
                ekle(parti, "bosluk_kesik_ms", 1000 * max(0.0, bos))
            if bos >= 0.15:
                ekle(parti, "nefes_ms", 1000 * bos)
        for gl in legato_gecis(hz, g, ns, coz):
            ekle(parti, "legato_gecis_ms", 1000 * gl["sure"])
            ekle(parti, "legato_asma_c", gl["asma_c"])
        if ak:
            ekle(parti, "akort_genel_c_eksiz", ak["genel_c"])
            ekle(parti, "akort_aralik_c_eksiz", ak["aralik_c"])
            ekle(parti, "akort_egim_c_dk_eksiz", ak["egim_c_dk"])
            for v in ak["dogal"]:
                ekle(parti, "dogal_sapma_c", v)
        kayit = {"kayit": dosya, "parti": parti, "eslik": eslik, "nota": len(ns), "dogru_nota": int(sum(dogru)),
                 "olculen_nota": int(sum(1 for r, d in zip(coz, dogru) if d and "merkez" in r)),
                 "yazili_eslenen": int(sum(1 for a in w if a is not None)), "hiza_uyusmaz": uyusmaz,
                 "zaman_ornek": len(gir), "akort": {k: (round(v, 2) if isinstance(v, float) else v) for k, v in (ak or {}).items() if k != "dogal"}}
        sonuc["kayitlar"].append(kayit)
        print(dosya, kayit["dogru_nota"], kayit["olculen_nota"], kayit["yazili_eslenen"], kayit["zaman_ornek"], kayit["akort"], file=sys.stderr)
    params = {}
    for (parti, ad), v in sorted(havuz.items()):
        params.setdefault(ad, {})[parti] = dagilim(v)
    sonuc["parametreler"] = params
    return sonuc


ACIKLAMA = [
    # (anahtar, ad, birim, ölçüm tanımı)
    ("vibrato_hz", "Vibrato hızı", "Hz", "çekirdekte (sabitlenme → bırakma − 100 ms, ≥ 0,5 sn) 3,5–9 Hz bandındaki tayf tepesi; yalnız vibratolu notalar"),
    ("vibrato_c", "Vibrato genliği (±)", "cent", "aynı bant geçiren bileşenin √2·std'si (yarım tepe-tepe); yalnız vibratolu notalar"),
    ("vibrato_var", "Vibratolu nota payı", "oran", "bant gücü payı ≥ 0,5 ve genlik ≥ 8 c; ortanca yerine ortalama anlamlıdır"),
    ("cekirdek_dalga_c", "Çekirdek dalgalanması (hepsi)", "cent", "vibrato bandı genliği, vibratosuz notalar dâhil"),
    ("giris_kayma_var", "Kayarak girişli nota payı", "oran", "legato olmayan girişte ilk iki kare merkezden ≥ 20 c uzak VE sabitlenme ≥ 48 ms (3 kare)"),
    ("giris_yon_alttan", "Kayarak girişte alttan payı", "oran", "kayarak girişlerin alttan olanları"),
    ("giris_alttan_derinlik_c", "Kayarak giriş derinliği (alttan)", "cent", "ilk iki kare ortalaması − merkez (işaret çevrilmiş)"),
    ("giris_alttan_sure_ms", "Kayarak giriş süresi (alttan)", "ms", "sesli başlangıç → sabitlenme (11 kare düzleştirilmiş eğri merkezin ±25 c içinde 4 kare)"),
    ("giris_ustten_derinlik_c", "Kayarak giriş derinliği (üstten)", "cent", "ilk iki kare ortalaması − merkez"),
    ("giris_ustten_sure_ms", "Kayarak giriş süresi (üstten)", "ms", "sesli başlangıç → sabitlenme"),
    ("sabitlenme_ms", "Sabitlenme süresi (bütün legato olmayan girişler)", "ms", "sesli başlangıç → sabitlenme"),
    ("sabitlenme_pay", "Sabitlenme / sesli süre", "oran", "§3 üst sınırı (%40) ile karşılaştırma için"),
    ("son_dusus_c", "Nota sonu düşüşü", "cent", "son 80 ms ortancası − merkez (arkasından sus/boşluk gelen notalar); eksi = düşüş"),
    ("akort_genel_c_eksiz", "Akort: kaydın genel sapması (eşliksiz)", "cent", "doğru notaların merkez ortancası (yazılıya göre); örnek = kayıt"),
    ("akort_aralik_c_eksiz", "Akort kayması aralığı (eşliksiz)", "cent", "±10 sn kayan ortancanın en büyük − en küçük; örnek = kayıt"),
    ("akort_egim_c_dk_eksiz", "Akort kayması eğimi (eşliksiz)", "cent/dk", "Theil–Sen; örnek = kayıt"),
    ("dogal_sapma_c", "Nota başına tonlama sapması (kayma çıkarılmış)", "cent", "merkez − ±10 sn kayan ortanca"),
    ("zaman_giris_ms", "Zamanlama: giriş sapması", "ms", "sesli başlangıç − yerel tempo doğrusu (±6 komşu, Theil–Sen, yazılı vuruş konumu)"),
    ("zaman_giris_mutlak_ms", "Zamanlama: |giriş sapması|", "ms", "yukarıdakinin mutlak değeri"),
    ("zaman_bitis_ms", "Zamanlama: bitiş sapması", "ms", "sesli bitiş − yazılı bitişin aynı doğrudaki yeri (eksi = erken bırakma)"),
    ("unlu_gecikme_ms", "Ünlü gecikmesi", "ms", "sessizlikten sonra perde başlamadan önceki perdesiz ama enerjili (taban + 6 dB) kareler; 0 = doğrudan ünlü. Kayıtların dinamik aralığı ≈ 13 dB: yankı/gürültü karışabilir, kaba"),
    ("bosluk_ms", "Notalar arası boşluk (yazılıda sus yok)", "ms", "sesli bitiş → sonraki sesli başlangıç"),
    ("bosluk_kesik_ms", "Kesik geçişte boşluk (yazılıda sus yok)", "ms", "legato olmayan geçişlerde sesli bitiş → sonraki sesli başlangıç"),
    ("nefes_ms", "Nefes boşluğu (≥ 150 ms, yazılıda sus yok)", "ms", "aynı, yalnız ≥ 150 ms"),
    ("legato_pay", "Kesintisiz (legato) geçiş payı", "oran", "yazılıda sus olmayan ardışık notalarda sesin kesilmediği geçişler"),
    ("legato_gecis_ms", "Legato geçiş süresi", "ms", "farklı perdeli kesintisiz geçişte aralığın %15 → %85'i"),
    ("legato_asma_c", "Legato geçişte hedefi aşma", "cent", "%85'ten sonraki 150 ms içinde hedefin ötesine en büyük taşma"),
    ("titreme_bas_araligi_c", "Kısa süreli titreme, bas aralığı (< Sol3)", "cent", "çekirdekte perde − 5 karelik kayan ortalama, std"),
    ("titreme_ust_aralik_c", "Kısa süreli titreme, Sol3 ve üstü", "cent", "aynı"),
    ("kararsiz_bas_araligi_oran", "±50 c dışı çekirdek karesi, bas aralığı", "oran", "çekirdek karelerinden merkezden > 50 c olanların payı"),
    ("kararsiz_ust_aralik_oran", "±50 c dışı çekirdek karesi, Sol3 ve üstü", "oran", "aynı"),
    ("katlanan_kare_oran", "Oktav katlanan kare payı (perde kestirimi)", "oran", "SwiftF0 karesi yazılıdan > 600 c, ±1200 ile katlanınca < 300 c"),
]


def md_yaz(sonuc, yol, json_ad):
    sat = ["# İnsan parametreleri (K-082 §4.2)", "",
           f"Üreten: `scripts/insan_parametreleri.py` (sürüm {SURUM}); ham nicelikler `{json_ad}` (üreteç bunu okur).",
           "Kaynak: hakem etiketli 4 gerçek kayıt (eşliksiz, tek parti), yalnız hakemin UYUYOR dediği notalar;",
           "perde SwiftF0 (hedeften bağımsız), yazılı yer skor JSON'undan. Açık veri kümeleri indirilemedi (zenodo.org ağ",
           "izni yok; `docs/hafiza/VERI-ENVANTERI.md` §D), bu yüzden bütün satırlar bu dört kayıttan.", "",
           "| Kayıt | Parti | Eşlik | Nota | Doğru (hakem) | Ölçülen | Zaman örneği | Akort genel / aralık / eğim |",
           "|---|---|---|---|---|---|---|---|"]
    for k in sonuc["kayitlar"]:
        a = k["akort"]
        sat.append(f"| {k['kayit']} | {k['parti']} | {k['eslik']} | {k['nota']} | {k['dogru_nota']} | {k['olculen_nota']} | "
                   f"{k['zaman_ornek']} | {a.get('genel_c', '—')} c / {a.get('aralik_c', '—')} c / {a.get('egim_c_dk', '—')} c/dk |")
    sat += ["", "**Sınırlar (açıkça):** Tenor partisinin hakem etiketli kaydı yok: Tenor satırı yok, üreteç Tenor için Bas ve Alto",
            "havuzunu birleştirir (varsayım). Eşlikli kayıtta hakem etiketi yok: eşlikli akort kayması ÖLÇÜLMEDİ. Kayıt düzeyindeki",
            "akort satırlarında örnek = kayıt sayısı (en çok 4): dağılım değil, gözlem. Soprano ve Alto tek kayıttan (tek şarkıcı).",
            "n < 30 olan hücreler *italik* ve 'az' işaretli.", ""]
    partiler = ["Soprano", "Alto", "Bas", "Hepsi"]
    sat += ["İşaretli ölçütlerde (sapma, düşüş) alt uç da gerekir: p5 ve p10 ayrı sütunda.", "",
            "| Ölçüt | Birim | Parti | Ortanca | p90 | p95 | p5 / p10 | n | Kaynak | Tanım |", "|---|---|---|---|---|---|---|---|---|---|"]
    P = sonuc["parametreler"]
    for anahtar, ad, birim, tanim in ACIKLAMA:
        if anahtar not in P:
            continue
        ilk = True
        for p in partiler:
            d = P[anahtar].get(p)
            if not d or not d["n"]:
                continue
            az = d["n"] < 30
            f = (lambda v: f"*{v}*") if az else (lambda v: f"{v}")
            kaynak = "4 kayıt" if p == "Hepsi" else {"Soprano": "Kızılcık Soprano", "Alto": "Kızılcık Alto",
                                                      "Bas": "Bisiklet Bas + Kızılcıklar Bas"}[p]
            if birim == "oran" and anahtar.endswith(("_var", "_pay", "alttan")):
                sat.append(f"| {ad if ilk else ''} | {birim if ilk else ''} | {p} | {f('ort. ' + str(round(d['ortalama'], 3)))} | — | — | — | "
                           f"{d['n']}{' (az)' if az else ''} | {kaynak} | {tanim if ilk else ''} |")
                ilk = False
                continue
            sat.append(f"| {ad if ilk else ''} | {birim if ilk else ''} | {p} | {f(d['ortanca'])} | {f(d['p90'])} | {f(d['p95'])} | {d['nicelik']['5']} / {d['nicelik']['10']} | "
                       f"{d['n']}{' (az)' if az else ''} | {kaynak} | {tanim if ilk else ''} |")
            ilk = False
    sat += ["", "Eşlikli akort kayması: ölçülemedi (etiketli eşlikli kayıt yok; jentends_le_moulin.mp3 ve Bisiklet çalışma",
            "kayıtları çok sesli, hakem etiketi yok). Üreteçte eşlikli kayıtta kayma eşliksiz dağılımın yarısıyla sınırlanır",
            "(varsayım, `scripts/insan_korist.py` KAYMA_ESLIKLI_CARPAN).", ""]
    with open(yol, "w", encoding="utf-8") as f:
        f.write("\n".join(sat) + "\n")


# ------------------------------------------------------------------ sentetik külliyatın aynı ölçümle doğrulanması

DOGRULA = ["vibrato_var", "vibrato_hz", "vibrato_c", "cekirdek_dalga_c", "giris_kayma_var", "sabitlenme_ms", "son_dusus_c",
           "unlu_gecikme_ms", "dogal_sapma_c", "titreme_ust_aralik_c", "titreme_bas_araligi_c"]


def sentetik_olc(kulliyat, onbellek, en_cok=40):
    """insan_korist çıktısının doğru eşlerini (temiz) AYNI ölçüm koduyla ölçer; etiketteki hatasız notalar."""
    import glob
    sf = SwiftF0()
    havuz = {}
    yollar = sorted(glob.glob(os.path.join(kulliyat, "*", "*", "ses", "etiket.json")))[:en_cok]
    for y in yollar:
        et = json.load(open(y, encoding="utf-8"))
        ses = os.path.join(os.path.dirname(os.path.dirname(y)), et["dosyalar"]["temiz"])
        ns = [{"t": n["bas"], "sure": n["son"] - n["bas"], "midi": n["midi"], "olcu": str(n["olcu"])} for n in et["notalar"]]
        hz, g, db = perde_izi(ses, os.path.join(onbellek, "sentetik", os.path.basename(os.path.dirname(os.path.dirname(y)))), sf)
        coz = notalar_coz(hz, g, db, ns)
        grup = et["parti_grubu"]
        merkezler = []
        for i, (r, n) in enumerate(zip(coz, et["notalar"])):
            if n["hata"] or "merkez" not in r:
                continue
            def ekle(ad, v):
                for p in (grup, "Hepsi"):
                    havuz.setdefault((p, ad), []).append(float(v))
            if not r.get("legato_giris") and r.get("sabitlenme_sn") is not None and r["giris_derinlik"] is not None:
                ekle("giris_kayma_var", 1.0 if abs(r["giris_derinlik"]) >= 20 else 0.0)
                ekle("sabitlenme_ms", 1000 * r["sabitlenme_sn"])
            if "vib_hz" in r:
                var = r["vib_pay"] >= 0.5 and r["vib_c"] >= 8
                ekle("vibrato_var", 1.0 if var else 0.0)
                ekle("cekirdek_dalga_c", r["vib_c"])
                if var:
                    ekle("vibrato_hz", r["vib_hz"])
                    ekle("vibrato_c", r["vib_c"])
            if "son_dusus" in r and i + 1 < len(coz) and not coz[i + 1].get("legato_giris"):
                ekle("son_dusus_c", r["son_dusus"])
            if not r.get("legato_giris") and r.get("unsuz_once_sessiz"):
                ekle("unlu_gecikme_ms", 1000 * r["unsuz_sn"])
            if "titreme_c" in r:
                ekle("titreme_bas_araligi_c" if n["midi"] < 55 else "titreme_ust_aralik_c", r["titreme_c"])
            merkezler.append((r["bas"], r["merkez"]))
        if len(merkezler) >= 10:
            t = np.array([a for a, _ in merkezler]); m = np.array([b for _, b in merkezler])
            kay = np.array([np.median(m[np.abs(t - x) <= 10.0]) for x in t])
            for v in m - kay:
                for p in (grup, "Hepsi"):
                    havuz.setdefault((p, "dogal_sapma_c"), []).append(float(v))
    return {f"{p}|{ad}": dagilim(v) for (p, ad), v in sorted(havuz.items())}, len(yollar)


def dogrulama_md(gercek, sentetik, n_kayit, yol):
    sat = ["", "## Doğrulama: sentetik külliyat aynı ölçümle (insan-dogrusu-v1, doğru eşler)", "",
           f"`python3 scripts/insan_parametreleri.py --dogrula testdata-ozel/insan-dogrusu-v1` ({n_kayit} kayıt, yalnız hatasız",
           "notalar; etiketteki sesli başlangıç/bitiş kullanılır). Amaç: üretecin örneklediği dağılım ölçüldüğünde gerçeğe yakın",
           "mı? Fark büyükse üreteç ayarı değil, bu tablo bildirilir.", "",
           "| Ölçüt | Gerçek ortanca / p90 (n) | Sentetik ortanca / p90 (n) |", "|---|---|---|"]
    for ad in DOGRULA:
        g = gercek.get(ad, {}).get("Hepsi")
        s_ = sentetik.get(f"Hepsi|{ad}")
        if not g or not s_ or not s_["n"]:
            continue
        gs = f"{g['ortalama'] if ad.endswith('_var') else g['ortanca']} / {g['p90']} ({g['n']})"
        ss = f"{s_['ortalama'] if ad.endswith('_var') else s_['ortanca']} / {s_['p90']} ({s_['n']})"
        sat.append(f"| {ad}{' (ortalama)' if ad.endswith('_var') else ''} | {gs} | {ss} |")
    with open(yol, "a", encoding="utf-8") as f:
        f.write("\n".join(sat) + "\n")


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--veri", default=os.path.join(KOK, "testdata-ozel"))
    a.add_argument("--cikti", default=os.path.join(KOK, "docs", "olcumler"))
    a.add_argument("--dogrula", help="insan_korist külliyatı: doğru eşleri aynı ölçümle ölç, .md'ye ekle")
    a.add_argument("--en-cok", type=int, default=40)
    g = a.parse_args()
    onbellek = os.path.join(g.veri, "insan-dogrusu", "onbellek")
    if g.dogrula:
        gercek = json.load(open(os.path.join(g.cikti, "insan-parametreleri.json"), encoding="utf-8"))["parametreler"]
        sen, n = sentetik_olc(g.dogrula, onbellek, g.en_cok)
        dogrulama_md(gercek, sen, n, os.path.join(g.cikti, "insan-parametreleri.md"))
        with open(os.path.join(g.cikti, "insan-parametreleri-dogrulama.json"), "w", encoding="utf-8") as f:
            json.dump({"kayit": n, "sentetik": sen}, f, ensure_ascii=False, indent=1)
            f.write("\n")
        return
    s = olc(g.veri, onbellek)
    s = {"surum": SURUM, "uretici": "scripts/insan_parametreleri.py", "perde": "SwiftF0 0.3.0 ONNX, güven ≥ 0.6, 16 ms", **s}
    j = os.path.join(g.cikti, "insan-parametreleri.json")
    with open(j, "w", encoding="utf-8") as f:
        json.dump(s, f, ensure_ascii=False, indent=1)
        f.write("\n")
    md_yaz(s, os.path.join(g.cikti, "insan-parametreleri.md"), "docs/olcumler/insan-parametreleri.json")
    print("yazıldı:", j, file=sys.stderr)


if __name__ == "__main__":
    main()
