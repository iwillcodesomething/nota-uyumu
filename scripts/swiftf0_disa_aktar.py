#!/usr/bin/env python3
"""SwiftF0 0.3.0 (MIT, Lars Nieradzik) ONNX modelinden ağırlıkları ve sabit tabloları Kotlin kaynağına çıkarır (EK3 X2.3).

Girdi:  core/src/jvmTest/resources/swiftf0/model.onnx (swift-f0 0.3.0 tekerleğindeki `swift_f0/model.onnx`, değiştirilmeden;
        SHA-256 aşağıda). Model aynı yerde altın testin (SwiftF0AltinTest) ONNX Runtime karşılaştırmasında da kullanılır.
Çıktı:  core/src/commonMain/kotlin/com/notauyumu/core/SwiftF0Agirliklar.kt
        Tek ikili blok (küçük sonlu float32/int32/float64), base64 parçaları olarak. Kotlin kaynağı olduğu için Android (APK)
        ve web (Kotlin/JS paketi) aynı veriyi kaynak dosyası yüklemeden alır; ortak kodda kaynak okuma yolu yok.

Grafiğin yapısı (her çalıştırmada aşağıdaki denetimlerle doğrulanır; değişirse betik durur):
  3 STFT (pencere 1024/2048/512, atlama 256, periyodik Hann, sıfır dolgulu merkezleme) → genlik → seyrek süzgeç matrisi
  [n/2+1 × 128] → log(x + 1e-8); 3 kanallı [128 frekans × T] girdi. Conv 3×3 (3→12) + 6 artık blok (12 kanal; 7×3,
  7×1 genişleme 17, 5×1 g. 27, 3×1 g. 40, 3×1 g. 48, 7×3 g. 2) → ilk 96 frekans → Conv 3×3 (12→4, dolgu üst 1 alt 0)
  → (a) Conv 1×1 (4→1): 95 perde logit'i; (b) Conv 5×1 (4→4) → frekansta en büyük + girdinin ortalaması → Conv1d 3
  (5→16) → Conv1d 1 (16→1) → Sigmoid: güven. Perde: [fmin, fmax] bandında ArgMax ±1 komşu, Softmax ağırlıklı log-perde
  ortalaması, exp. Banttaki olmayan ArgMax'ta güven 0.

Kullanım: python3 -I scripts/swiftf0_disa_aktar.py [--model YOL] [--kontrol]
  --kontrol   yazmaz; üretilen dosya güncel değilse 1 ile çıkar.
Gerekir: onnx, numpy. Ağ çağrısı yapmaz.
"""
import argparse, base64, hashlib, os, sys

import numpy as np
import onnx
from onnx import numpy_helper

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = os.path.join(KOK, "core", "src", "jvmTest", "resources", "swiftf0", "model.onnx")
CIKTI = os.path.join(KOK, "core", "src", "commonMain", "kotlin", "com", "notauyumu", "core", "SwiftF0Agirliklar.kt")
SHA256 = "6385e8c2ebc3872e82c9ff5946228de44cd3be77a750ea53698b7dbfe94b0a22"
PARCA = 60000  # JVM sabit havuzunda bir dizgi en çok 65535 bayt

# (Kotlin adı, ONNX başlatıcı adı, beklenen biçim)
TENSORLER = [
    ("pencere1024", "v41", (1024,)), ("pencere2048", "v161", (2048,)), ("pencere512", "v262", (512,)),
    ("suzgec1024Indis", "v123", (1032,)), ("suzgec1024Deger", "v124", (1032,)),
    ("suzgec2048Indis", "v241", (2036,)), ("suzgec2048Deger", "v242", (2036,)),
    ("suzgec512Indis", "v342", (539,)), ("suzgec512Deger", "v343", (539,)),
    ("giris.w", "v353", (12, 3, 3, 3)), ("giris.b", "v354", (12,)),
    ("blok1a.w", "v357", (12, 12, 7, 3)), ("blok1a.b", "v358", (12,)), ("blok1b.w", "v361", (12, 12, 7, 3)), ("blok1b.b", "v362", (12,)),
    ("blok2a.w", "v366", (12, 12, 7, 1)), ("blok2a.b", "v367", (12,)), ("blok2b.w", "v370", (12, 12, 7, 1)), ("blok2b.b", "v371", (12,)),
    ("blok3a.w", "v375", (12, 12, 5, 1)), ("blok3a.b", "v376", (12,)), ("blok3b.w", "v379", (12, 12, 5, 1)), ("blok3b.b", "v380", (12,)),
    ("blok4a.w", "v384", (12, 12, 3, 1)), ("blok4a.b", "v385", (12,)), ("blok4b.w", "v388", (12, 12, 3, 1)), ("blok4b.b", "v389", (12,)),
    ("blok5a.w", "v393", (12, 12, 3, 1)), ("blok5a.b", "v394", (12,)), ("blok5b.w", "v397", (12, 12, 3, 1)), ("blok5b.b", "v398", (12,)),
    ("blok6a.w", "v402", (12, 12, 7, 3)), ("blok6a.b", "v403", (12,)), ("blok6b.w", "v406", (12, 12, 7, 3)), ("blok6b.b", "v407", (12,)),
    ("bas.w", "v413", (4, 12, 3, 3)), ("bas.b", "v414", (4,)),
    ("perde.w", "v425", (1, 4, 1, 1)), ("perde.b", "v426", (1,)),
    ("guvenA.w", "v417", (4, 4, 5, 1)), ("guvenA.b", "v418", (4,)),
    ("guvenB.w", "v430", (16, 5, 3)), ("guvenB.b", "v431", (16,)),
    ("guvenC.w", "v434", (1, 16, 1)), ("guvenC.b", "v435", (1,)),
    ("perdeHz", "v438", (95,)), ("perdeLog", "v455", (95,)),
]

# Sırayla Conv düğümleri: (çekirdek, dolgu, genişleme)
CONVLAR = [
    ([3, 3], [1, 1, 1, 1], [1, 1]), ([7, 3], [3, 1, 3, 1], [1, 1]), ([7, 3], [3, 1, 3, 1], [1, 1]),
    ([7, 1], [51, 0, 51, 0], [17, 1]), ([7, 1], [51, 0, 51, 0], [17, 1]),
    ([5, 1], [54, 0, 54, 0], [27, 1]), ([5, 1], [54, 0, 54, 0], [27, 1]),
    ([3, 1], [40, 0, 40, 0], [40, 1]), ([3, 1], [40, 0, 40, 0], [40, 1]),
    ([3, 1], [48, 0, 48, 0], [48, 1]), ([3, 1], [48, 0, 48, 0], [48, 1]),
    ([7, 3], [6, 1, 6, 1], [2, 1]), ([7, 3], [6, 1, 6, 1], [2, 1]),
    ([3, 3], [1, 1, 0, 1], [1, 1]), ([5, 1], [2, 0, 2, 0], [1, 1]), ([1, 1], [0, 0, 0, 0], [1, 1]),
    ([3], [1, 1], [1]), ([1], [0, 0], [1]),
]
# Kotlin uygulamasının varsaydığı sabitler: (başlatıcı, değer)
SABITLER = [("v3", 256), ("v129", 1e-8), ("v411", 96), ("v53", 2 * np.pi / 32), ("v73", 2 * np.pi / 1024),
            ("v192", 2 * np.pi / 2048), ("v290", 2 * np.pi / 512), ("v442", -np.inf), ("v453", 94)]


def denetle(m, ini):
    hatalar = []
    for _, ad, bicim in TENSORLER:
        if ad not in ini or ini[ad].shape != bicim:
            hatalar.append(f"{ad}: biçim {getattr(ini.get(ad), 'shape', None)}, beklenen {bicim}")
    for ad, deger in SABITLER:
        if not np.allclose(ini[ad].astype(np.float64), deger, rtol=1e-6):
            hatalar.append(f"{ad}: {ini[ad]} != {deger}")
    convlar = [n for n in m.graph.node if n.op_type == "Conv"]
    if len(convlar) != len(CONVLAR):
        hatalar.append(f"Conv sayısı {len(convlar)}, beklenen {len(CONVLAR)}")
    for n, (k, p, d) in zip(convlar, CONVLAR):
        a = {x.name: list(onnx.helper.get_attribute_value(x)) for x in n.attribute if x.name in ("kernel_shape", "pads", "dilations")}
        if a != {"kernel_shape": k, "pads": p, "dilations": d}:
            hatalar.append(f"{n.output[0]}: {a}")
    turler = [n.op_type for n in m.graph.node]
    for op, sayi in (("Softmax", 1), ("Sigmoid", 1), ("ArgMax", 2), ("Log", 3), ("ReduceMax", 1), ("ReduceMean", 1), ("Relu", 15)):
        if turler.count(op) != sayi:
            hatalar.append(f"{op} sayısı {turler.count(op)}, beklenen {sayi}")
    # Periyodik Hann ve log-perde tablosu (Kotlin yalnız saklanan değerleri kullanır; bu yalnız yapı denetimi)
    for ad, n in (("v41", 1024), ("v161", 2048), ("v262", 512)):
        hann = 0.5 - 0.5 * np.cos(2 * np.pi * np.arange(n) / n)
        if np.abs(ini[ad] - hann).max() > 1e-7:
            hatalar.append(f"{ad} periyodik Hann değil")
    if np.abs(np.log(ini["v438"].astype(np.float64)) - ini["v455"]).max() > 1e-12:
        hatalar.append("v455 = log(v438) değil")
    return hatalar


def kotlin(ini):
    blok = bytearray()
    satirlar = []
    for kad, ad, _ in TENSORLER:
        a = ini[ad]
        if a.dtype == np.float32:
            tur, veri = "F32", a.astype("<f4").tobytes()
        elif a.dtype == np.int32:
            tur, veri = "I32", a.astype("<i4").tobytes()
        elif a.dtype == np.float64:
            tur, veri = "F64", a.astype("<f8").tobytes()
        else:
            raise SystemExit(f"{ad}: beklenmeyen tür {a.dtype}")
        satirlar.append(f'        "{kad}" to intArrayOf({len(blok)}, {a.size}, {tur}),')
        blok += veri
    b64 = base64.b64encode(bytes(blok)).decode("ascii")
    parcalar = [b64[i:i + PARCA] for i in range(0, len(b64), PARCA)]
    out = [
        "// Üretildi: python3 -I scripts/swiftf0_disa_aktar.py. Elle düzenleme.",
        f"// Kaynak: SwiftF0 0.3.0 `swift_f0/model.onnx` (MIT, Lars Nieradzik), SHA-256 {SHA256}.",
        f"// {len(TENSORLER)} tensör, {len(blok)} bayt (küçük sonlu), base64 {len(b64)} karakter.",
        "package com.notauyumu.core",
        "",
        "/** SwiftF0 ağırlıkları ve sabit tabloları ([SwiftF0] okur). Değerler ONNX modelindekiyle bit bit aynıdır. */",
        "internal object SwiftF0Agirliklar {",
        f'    const val MODEL_SHA256 = "{SHA256}"',
        "    const val F32 = 0",
        "    const val I32 = 1",
        "    const val F64 = 2",
        "",
        "    /** ad → (bayt konumu, öğe sayısı, tür) */",
        "    val TENSORLER: Map<String, IntArray> = mapOf(",
        *satirlar,
        "    )",
        "",
        f"    const val BAYT = {len(blok)}",
        "",
        "    val PARCALAR: Array<String> = arrayOf(",
        *[f'        "{p}",' for p in parcalar],
        "    )",
        "}",
        "",
    ]
    return "\n".join(out)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--model", default=MODEL)
    ap.add_argument("--kontrol", action="store_true")
    a = ap.parse_args()
    veri = open(a.model, "rb").read()
    if hashlib.sha256(veri).hexdigest() != SHA256:
        raise SystemExit(f"{a.model}: SHA-256 {hashlib.sha256(veri).hexdigest()} beklenen {SHA256} değil")
    m = onnx.load_from_string(veri)
    ini = {t.name: numpy_helper.to_array(t) for t in m.graph.initializer}
    hatalar = denetle(m, ini)
    if hatalar:
        raise SystemExit("Grafik beklenen yapıda değil:\n  " + "\n  ".join(hatalar))
    metin = kotlin(ini)
    eski = open(CIKTI, encoding="utf-8").read() if os.path.exists(CIKTI) else ""
    if a.kontrol:
        if eski != metin:
            print(f"{os.path.relpath(CIKTI, KOK)} güncel değil: python3 -I scripts/swiftf0_disa_aktar.py")
            sys.exit(1)
        print("güncel")
        return
    with open(CIKTI, "w", encoding="utf-8") as f:
        f.write(metin)
    print(f"Yazıldı: {os.path.relpath(CIKTI, KOK)} ({len(metin)} bayt)")


if __name__ == "__main__":
    main()
