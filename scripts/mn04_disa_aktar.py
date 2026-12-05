#!/usr/bin/env python3
"""EfficientAT mn04_as (MIT, Florian Schmid) ONNX modelinden ağırlıkları ürün ikili dosyasına çıkarır (EK3 X2, K-043).

Girdi:  core/src/jvmTest/resources/siniflandirici/mn04.onnx (ölçüm prototipi ve altın testin ORT modeli; SHA-256 aşağıda).
Çıktı:  app/src/main/assets/siniflandirici/mn04.bin
        Android bu dosyayı varlık olarak okur; web aynı dosyayı Vite ile pakete alır (web/src/siniflandirici.ts).
        Çekirdek (`core/src/commonMain/.../siniflandirici/SesTuruSiniflandirici.kt`) ByteArray olarak alır.
        Ağırlıklar Kotlin kaynağına gömülmez (≈3,9 MB; derleyici/JVM sabit havuzu sınırları).

Ağırlıklar ONNX'teki gibidir (BatchNorm dışa aktarımda Conv'a katlanmış; değerler bit bit aynı, float32).

Biçim (hepsi küçük sonlu):
  "NUSC"                 4 bayt sihirli sözcük
  int32 surum            = 1
  int32 katman sayısı    K
  int32 float sayısı     F (bütün katmanların toplamı; okuyucu denetler)
  K kez:  int32 tur, int32 p, p × int32 parametre, ardından float32 veri (boyu parametrelerden çıkar)
  "SON."                 4 bayt
Katman türleri (giriş/çıkış tek tensör [C][H][W]; H mel, W zaman):
  1 CONV  [cin, cout, k, adim, dolgu, grup, akt]  veri: w[cout][cin/grup][k][k], b[cout]   (kare çekirdek, simetrik dolgu)
  2 SE    [c, s]                                  veri: w1[s][c], b1[s], w2[c][s], b2[c]
                                                  ölçek = sigmoid(w2·relu(w1·ortalama(x) + b1) + b2); x *= ölçek
  3 KAYDET []                                     o anki tensörü yığına koyar (artık bağlantı)
  4 EKLE   []                                     yığından alıp o anki tensöre ekler
  5 GAP    []                                     [C][H][W] → [C] (H·W ortalaması)
  6 GEMM   [giris, cikis, akt]                    veri: w[cikis][giris], b[cikis]; y = w·x + b
Etkinleştirme (akt): 0 yok, 1 ReLU, 2 HardSwish (x · min(max(x/6 + 0,5; 0); 1)).
Son katmanın çıkışı 527 AudioSet logitidir. ONNX'in ikinci çıkışı `emb` (GAP) ürün tarafından kullanılmaz.

Grafik her çalıştırmada yürünerek bu katman dizisine çevrilir; tanınmayan bir düğüm/bağlantı görülürse betik durur.
--dogrula: çıkarılan katman dizisini numpy ile koşturup ORT'ye karşılaştırır (birkaç sentetik giriş).

Ayrıca lojistik kapı ağırlıkları (core/src/jvmTest/resources/siniflandirici/kapi-lojistik.json; x2_kapi_egit.py üretir)
ürün kaynağına Kotlin sabiti olarak yazılır: core/src/commonMain/.../siniflandirici/KapiLojistikAgirlik.kt. Gerekçe: 527
sayı küçük (≈10 KB kaynak); ortak kod varlık okumadan alır, Android ve web'de ayrı yükleme yolu gerekmez.

Kullanım: python3 -I scripts/mn04_disa_aktar.py [--model YOL] [--kontrol] [--dogrula]
  --kontrol   yazmaz; üretilen dosya güncel değilse 1 ile çıkar.
Gerekir: onnx, numpy (--dogrula için onnxruntime). Ağ çağrısı yapmaz.
"""
import argparse, hashlib, json, os, struct, sys

import numpy as np
import onnx
from onnx import numpy_helper

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = os.path.join(KOK, "core", "src", "jvmTest", "resources", "siniflandirici", "mn04.onnx")
CIKTI = os.path.join(KOK, "app", "src", "main", "assets", "siniflandirici", "mn04.bin")
LOJISTIK = os.path.join(KOK, "core", "src", "jvmTest", "resources", "siniflandirici", "kapi-lojistik.json")
LOJISTIK_KT = os.path.join(KOK, "core", "src", "commonMain", "kotlin", "com", "notauyumu", "core", "siniflandirici",
                           "KapiLojistikAgirlik.kt")
SHA256 = "69085074a3217ed6e7ac80ac121ba7175b7088c0bd7e289326c4b7fd666ea2d7"
SURUM = 1
CONV, SE, KAYDET, EKLE, GAP, GEMM = 1, 2, 3, 4, 5, 6
YOK, RELU, HSWISH = 0, 1, 2
AKT = {"Relu": RELU, "HardSwish": HSWISH}
TESISAT = {"Constant", "Shape", "Gather", "Unsqueeze", "Concat", "Squeeze", "Reshape"}


def katmanlar(m):
    """ONNX grafiği → [(tur, [parametre], [float32 dizileri])]. Beklenmeyen yapıda SystemExit."""
    g = m.graph
    ini = {t.name: numpy_helper.to_array(t) for t in g.initializer}
    tuketen = {}
    for n in g.node:
        for x in n.input:
            tuketen.setdefault(x, []).append(n)
    dugum = [n for n in g.node if n.op_type not in TESISAT]
    oznitelik = lambda n: {a.name: onnx.helper.get_attribute_value(a) for a in n.attribute}

    def hata(n, neden):
        raise SystemExit(f"beklenmeyen grafik: {n.op_type} {list(n.output)}: {neden}")

    out = []
    kaydedilen = []   # yığın: KAYDET'in tensör adı
    akim = g.input[0].name
    if akim != "mel":
        raise SystemExit(f"giriş adı {akim}")
    i = 0
    while i < len(dugum):
        n = dugum[i]
        if n.op_type == "Conv":
            if n.input[0] != akim:
                hata(n, f"giriş {n.input[0]} akan tensör {akim} değil")
            a = oznitelik(n)
            w, b = ini[n.input[1]], ini[n.input[2]]
            k = a["kernel_shape"]
            if k[0] != k[1] or a.get("dilations", [1, 1]) != [1, 1] or len(set(a["pads"])) != 1 or a["strides"][0] != a["strides"][1]:
                hata(n, f"desteklenmeyen öznitelik {a}")
            cout, cing = w.shape[0], w.shape[1]
            grup = a.get("group", 1)
            cin = cing * grup
            akt, cikis = YOK, n.output[0]
            if i + 1 < len(dugum) and dugum[i + 1].op_type in AKT and dugum[i + 1].input[0] == cikis:
                akt, cikis = AKT[dugum[i + 1].op_type], dugum[i + 1].output[0]
                i += 1
            out.append((CONV, [cin, cout, k[0], a["strides"][0], a["pads"][0], grup, akt], [w, b]))
            akim = cikis
            i += 1
        elif n.op_type == "ReduceMean":
            # SE: ReduceMean(2,3) → Gemm → Relu → Gemm → Sigmoid → Mul(ölçek, giriş) → (Unsqueeze, Concat) → ReduceMax(0)
            ops = [d.op_type for d in dugum[i:i + 7]]
            if ops != ["ReduceMean", "Gemm", "Relu", "Gemm", "Sigmoid", "Mul", "ReduceMax"]:
                hata(n, f"SE dizisi {ops}")
            rm, g1, _, g2, _, mul, rmax = dugum[i:i + 7]
            if rm.input[0] != akim or oznitelik(rm).get("axes") != [2, 3] or akim not in mul.input:
                hata(n, "SE girişi")
            for gm in (g1, g2):
                a = oznitelik(gm)
                if a.get("transB") != 1 or a.get("alpha", 1.0) != 1.0 or a.get("beta", 1.0) != 1.0:
                    hata(gm, f"Gemm {a}")
            if oznitelik(rmax).get("axes") != [0]:
                hata(rmax, "ReduceMax ekseni")
            # ReduceMax tek öğeli Concat üzerinde (EfficientAT "concurrent SE", tek SE katmanı): özdeşlik
            ust = next(x for x in g.node if rmax.input[0] in x.output)
            if ust.op_type != "Concat" or len(ust.input) != 1:
                hata(rmax, "ReduceMax girişi tek öğeli Concat değil")
            w1, b1, w2, b2 = ini[g1.input[1]], ini[g1.input[2]], ini[g2.input[1]], ini[g2.input[2]]
            c, s = w1.shape[1], w1.shape[0]
            if w2.shape != (c, s):
                hata(g2, f"biçim {w2.shape}")
            out.append((SE, [c, s], [w1, b1, w2, b2]))
            akim = rmax.output[0]
            i += 7
        elif n.op_type == "Add":
            diger = [x for x in n.input if x != akim]
            if len(diger) != 1 or diger[0] not in kaydedilen:
                hata(n, f"artık bağlantı girişleri {list(n.input)}")
            if kaydedilen[-1] != diger[0]:
                hata(n, "artık bağlantılar iç içe değil")
            kaydedilen.pop()
            out.append((EKLE, [], []))
            akim = n.output[0]
            i += 1
        elif n.op_type == "GlobalAveragePool":
            if n.input[0] != akim:
                hata(n, "giriş")
            fl = dugum[i + 1] if i + 1 < len(dugum) else None
            if fl is None or fl.op_type != "Flatten" or fl.input[0] != n.output[0]:
                # Sınıflandırıcıya gitmeyen GAP yalnız tesisat düğümleriyle `emb` çıkışına varmalı (ürün kullanmaz)
                ucu, x = [n.output[0]], set()
                while ucu:
                    t = ucu.pop()
                    x.add(t)
                    for c in tuketen.get(t, []):
                        if c.op_type not in TESISAT:
                            hata(n, f"GAP çıkışı {c.op_type} düğümüne gidiyor")
                        ucu += list(c.output)
                if "emb" not in x:
                    hata(n, "GAP ne sınıflandırıcıya ne emb'e gidiyor")
                i += 1
                continue
            out.append((GAP, [], []))
            akim = fl.output[0]
            i += 2
        elif n.op_type == "Gemm":
            a = oznitelik(n)
            if n.input[0] != akim or a.get("transB") != 1 or a.get("alpha", 1.0) != 1.0 or a.get("beta", 1.0) != 1.0:
                hata(n, f"Gemm {a}")
            w, b = ini[n.input[1]], ini[n.input[2]]
            akt, cikis = YOK, n.output[0]
            if i + 1 < len(dugum) and dugum[i + 1].op_type in AKT and dugum[i + 1].input[0] == cikis:
                akt, cikis = AKT[dugum[i + 1].op_type], dugum[i + 1].output[0]
                i += 1
            out.append((GEMM, [w.shape[1], w.shape[0], akt], [w, b]))
            akim = cikis
            i += 1
        else:
            hata(n, "tanınmayan düğüm")
        # Bu noktadaki akan tensör daha sonra bir Add'e artık olarak giriyorsa KAYDET (Add'in öbür girişi değilse)
        artik = [c for c in tuketen.get(akim, []) if c.op_type == "Add"]
        if artik and len(tuketen[akim]) >= 2:
            kaydedilen.append(akim)
            out.append((KAYDET, [], []))
    # Son Gemm'den `logits`'e yalnız tesisat düğümleri (Squeeze/Reshape) gider
    t = akim
    while t != "logits":
        c = tuketen.get(t, [])
        if len(c) != 1 or c[0].op_type not in TESISAT:
            raise SystemExit(f"son tensör {akim} logits'e yalnız tesisatla varmıyor")
        t = c[0].output[0]
    if kaydedilen:
        raise SystemExit("kapanmamış artık bağlantı")
    return out


def ikili(ks):
    govde = bytearray()
    nf = 0
    for tur, p, veri in ks:
        govde += struct.pack("<ii", tur, len(p)) + struct.pack(f"<{len(p)}i", *p)
        for v in veri:
            if v.dtype != np.float32:
                raise SystemExit(f"float32 olmayan ağırlık {v.dtype}")
            govde += v.astype("<f4").tobytes()
            nf += v.size
    return b"NUSC" + struct.pack("<iii", SURUM, len(ks), nf) + bytes(govde) + b"SON."


# ---------------------------------------------------------------- numpy başvuru (--dogrula; Kotlin'in yaptığının aynısı)
def _akt(x, a):
    if a == RELU:
        return np.maximum(x, 0)
    if a == HSWISH:
        return x * np.clip(x / 6 + 0.5, 0, 1)
    return x


def _conv(x, w, b, k, adim, dolgu, grup):
    c, h, wd = x.shape
    xp = np.pad(x, ((0, 0), (dolgu, dolgu), (dolgu, dolgu)))
    ho = (h + 2 * dolgu - k) // adim + 1
    wo = (wd + 2 * dolgu - k) // adim + 1
    cout = w.shape[0]
    cg, og = c // grup, cout // grup
    y = np.zeros((cout, ho, wo), np.float64)
    for gi in range(grup):
        xs = xp[gi * cg:(gi + 1) * cg]
        ws = w[gi * og:(gi + 1) * og]
        for dy in range(k):
            for dx in range(k):
                parca = xs[:, dy:dy + adim * ho:adim, dx:dx + adim * wo:adim]
                y[gi * og:(gi + 1) * og] += np.einsum("oc,chw->ohw", ws[:, :, dy, dx], parca)
    return y + b[:, None, None]


def numpy_ileri(ks, mel):
    x = mel.astype(np.float64)[None]
    yigin = []
    for tur, p, v in ks:
        if tur == CONV:
            x = _akt(_conv(x, v[0].astype(np.float64), v[1], p[2], p[3], p[4], p[5]), p[6])
        elif tur == SE:
            o = x.mean(axis=(1, 2))
            s = np.maximum(v[0] @ o + v[1], 0)
            x = x * (1 / (1 + np.exp(-(v[2] @ s + v[3]))))[:, None, None]
        elif tur == KAYDET:
            yigin.append(x)
        elif tur == EKLE:
            x = x + yigin.pop()
        elif tur == GAP:
            x = x.mean(axis=(1, 2))
        elif tur == GEMM:
            x = _akt(v[0].astype(np.float64) @ x + v[1], p[2])
    return x


def dogrula(model_bayt, ks):
    import onnxruntime as ort
    o = ort.InferenceSession(model_bayt, providers=["CPUExecutionProvider"])
    r = np.random.default_rng(7)
    en = 0.0
    for t in (100, 37, 250):
        mel = (r.standard_normal((128, t)) * 1.2 - 0.5).astype(np.float32)
        b = o.run(["logits"], {"mel": mel[None, None]})[0].reshape(-1)
        a = numpy_ileri(ks, mel)
        en = max(en, float(np.abs(a - b).max()))
        print(f"T={t}: numpy/ORT logit en büyük |Δ| {np.abs(a - b).max():.2e}")
    if en > 1e-3:
        raise SystemExit("doğrulama başarısız")


def lojistik_kotlin(yol=LOJISTIK):
    """kapi-lojistik.json → KapiLojistikAgirlik.kt (527 ağırlık + sabit + eşik; double, Python repr'i Kotlin'de aynı sayı)."""
    j = json.load(open(yol, encoding="utf-8"))
    w = [float(v) for v in j["agirlik"]]
    if len(w) != 527:
        raise SystemExit(f"{yol}: 527 ağırlık bekleniyor, {len(w)}")
    satir = [", ".join(repr(v) for v in w[i:i + 6]) + "," for i in range(0, len(w), 6)]
    return "\n".join([
        "// Üretildi: python3 -I scripts/mn04_disa_aktar.py (kaynak core/src/jvmTest/resources/siniflandirici/kapi-lojistik.json,",
        "// eğitim scripts/x2_kapi_egit.py). Elle düzenleme.",
        "package com.notauyumu.core.siniflandirici",
        "",
        "/** Lojistik kapının ürün ağırlıkları ([LojistikKapi.VARSAYILAN]). */",
        "internal object KapiLojistikAgirlik {",
        f"    const val SABIT = {float(j['sabit'])!r}",
        f"    const val ESIK = {float(j['esik'])!r}",
        "    val AGIRLIK: DoubleArray = doubleArrayOf(",
        *["        " + s for s in satir],
        "    )",
        "}",
        "",
    ])


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=MODEL)
    ap.add_argument("--kontrol", action="store_true")
    ap.add_argument("--dogrula", action="store_true")
    a = ap.parse_args()
    veri = open(a.model, "rb").read()
    if hashlib.sha256(veri).hexdigest() != SHA256:
        raise SystemExit(f"{a.model}: SHA-256 {hashlib.sha256(veri).hexdigest()} beklenen {SHA256} değil")
    ks = katmanlar(onnx.load_from_string(veri))
    b = ikili(ks)
    if a.dogrula:
        dogrula(veri, ks)
    lk = lojistik_kotlin().encode("utf-8")
    if a.kontrol:
        guncel = True
        for yol, icerik in ((CIKTI, b), (LOJISTIK_KT, lk)):
            if not os.path.exists(yol) or open(yol, "rb").read() != icerik:
                print(f"{os.path.relpath(yol, KOK)} güncel değil: python3 -I scripts/mn04_disa_aktar.py")
                guncel = False
        if not guncel:
            sys.exit(1)
        print("güncel")
        return
    os.makedirs(os.path.dirname(CIKTI), exist_ok=True)
    with open(CIKTI, "wb") as f:
        f.write(b)
    with open(LOJISTIK_KT, "wb") as f:
        f.write(lk)
    sayac = {}
    for t, _, _ in ks:
        sayac[t] = sayac.get(t, 0) + 1
    print(f"Yazıldı: {os.path.relpath(CIKTI, KOK)} ({len(b)} bayt, {len(ks)} katman {sayac}), SHA-256 {hashlib.sha256(b).hexdigest()}")


if __name__ == "__main__":
    main()
