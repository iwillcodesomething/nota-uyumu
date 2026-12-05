#!/usr/bin/env python3
"""EK3 X4 (A) altın beklentisi: Python zincirinin (x4_nota_olc.py "swiftf0_yalin_nb" satırı) sentetik seslerdeki çıktısı.

Kotlin `SestenNotaCikarma` (core commonMain) bu dosyayla karşılaştırılır: `SestenNotaCikarmaAltinTest` (jvmTest).
Sesler deterministik sentezlenir (telif yok, ses dosyası commit edilmez): aynı formül Kotlin testinde de var
(`X4Sentez`); 16 bit tamsayıya yuvarlanan örneklerin toplamı ve kareler toplamı JSON'da, Kotlin önce bunu denetler.

Zincir (x4_nota_olc.py ile aynı çağrılar): x16 = yeniden_ornekle(x, sr, 16000) → SwiftF0 (ONNX Runtime, depodaki
model.onnx; swift-f0 0.3.0 `detect` aktarımı `_SwiftF0Ort`) → zarf_db(x, sr) → perdeden_notalar(yalın) →
nb_ozellikler → nb_olasilik → nb_uygula (model x4_nota_basi_model.json, uygula_ayar).

Kullanım: python3 -I scripts/x4_cikarma_altin.py [--kontrol]
  --kontrol  yazmaz; yeniden hesaplanan sonuç dosyadakiyle aynı değilse 1 ile çıkar.
Gerekir: numpy, scipy, onnxruntime. Ağ çağrısı yapmaz.
"""
import argparse
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import x4_ortak as xo  # noqa: E402

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CIKTI = os.path.join(KOK, "core", "src", "jvmTest", "resources", "x4", "cikarma-altin.json")
MODEL = os.path.join(KOK, "scripts", "x4_nota_basi_model.json")

# (ad, sr, süre sn, notalar [(bas, son, midi)], gürültü dB, vibrato cent, tohum)
DURUMLAR = [
    ("tekrar", 16000, 3.0, [(0.20, 0.60, 57), (0.62, 1.00, 57), (1.02, 1.40, 57), (1.45, 2.10, 60), (2.15, 2.80, 55)],
     -50.0, 30.0, 11),
    ("atlama", 16000, 3.2, [(0.10, 0.70, 45), (0.70, 1.20, 52), (1.20, 1.50, 50), (1.50, 2.30, 43), (2.40, 3.00, 47)],
     -40.0, 40.0, 23),
    ("legato", 16000, 2.6, [(0.15, 0.55, 50), (0.55, 0.95, 50), (0.95, 1.35, 50), (1.35, 2.00, 53), (2.00, 2.50, 53)],
     -45.0, 35.0, 5),
    # tur 4: üst üste binen aynı perdeli tekrar (30 ms); bölme vibratonun yeniden başlamasıyla (nb_uygula sürüm 3)
    ("tekrar_ust", 16000, 4.2, [(0.15, 0.98, 59), (0.95, 1.78, 59), (1.75, 2.58, 59), (2.6, 3.03, 62), (3.3, 3.93, 62)],
     -45.0, 30.0, 7),
    ("sr22050", 22050, 2.6, [(0.30, 0.90, 64), (0.90, 1.30, 62), (1.32, 1.70, 62), (1.80, 2.40, 67)], -45.0, 25.0, 37),
]


def sentez(sr, sure, notalar, gurultu_db, vib_cent, tohum):
    """Deterministik ses benzeri sentez → int16 listesi. Kotlin `X4Sentez.uret` ile aynı işlem sırası (skaler döngü)."""
    N = int(sure * sr)
    y = [0.0] * N
    for (bas, son, midi) in notalar:
        i0, i1 = int(bas * sr), min(N, int(son * sr))
        uzun = son - bas
        faz = 0.0
        for i in range(i0, i1):
            t = (i - i0) / sr
            r = min(1.0, max(0.0, (t - 0.15) / 0.15))
            vib = vib_cent * r * math.sin(2.0 * math.pi * 5.5 * t)
            f = 440.0 * 2.0 ** ((midi - 69 + vib / 100.0) / 12.0)
            faz += 2.0 * math.pi * f / sr
            z = min(1.0, t / 0.03) * min(1.0, max(0.0, (uzun - t) / 0.04))
            s = 0.0
            for h in range(1, 7):
                s += math.sin(h * faz) / h
            y[i] += 0.25 * z * s
    genlik = 10.0 ** (gurultu_db / 20.0)
    d = tohum & 0xFFFFFFFF
    out = []
    for i in range(N):
        d = (1664525 * d + 1013904223) & 0xFFFFFFFF
        v = y[i] + genlik * (d / 4294967296.0 - 0.5)
        out.append(max(-32768, min(32767, int(round(v * 32767.0)))))
    return out


def _yuvarla(v, basamak):
    return float(f"{v:.{basamak}g}")


def notalar_json(ns):
    return [[float(b), float(e), int(m), float(g)] for (b, e, m, g) in ns]


def hesapla():
    from x4_nota_olc import _SwiftF0Ort
    model = json.load(open(MODEL, encoding="utf-8"))
    swift = _SwiftF0Ort()
    durumlar = []
    for (ad, sr, sure, notalar, gdb, vib, tohum) in DURUMLAR:
        q = sentez(sr, sure, notalar, gdb, vib, tohum)
        x = np.asarray(q, dtype=np.int16).astype(np.float32) / 32768.0
        x16 = xo.yeniden_ornekle(x, sr, 16000)
        r = swift.detect(x16, 16000)
        z, hz, g = np.asarray(r.timestamps), np.asarray(r.pitch_hz), np.asarray(r.confidence)
        zarf = xo.zarf_db(x, sr)
        yalin = xo.perdeden_notalar(z, hz, g, onset=None, zarf=zarf)
        O = xo.nb_ozellikler(x16, z, hz, g)
        p = xo.nb_olasilik(model, O)
        nb = xo.nb_uygula(yalin, np.arange(len(p)) * xo.NB_HOP, p, model.get("uygula_ayar"), perde=(z, hz, g))
        d = {"ad": ad, "sr": sr, "sure": sure, "notalar": [list(n) for n in notalar], "gurultu_db": gdb, "vib_cent": vib,
             "tohum": tohum, "ornek_sayisi": len(q), "toplam": int(sum(q)), "kare_toplam": int(sum(v * v for v in q)),
             "yalin": notalar_json(yalin), "notalar_nb": notalar_json(nb)}
        if sr == 16000:
            # perde izi ve ara çıktılar yalnız 16 kHz'de (başka hızda Python ve Kotlin yeniden örnekleyicisi farklı)
            d["swift_hz"] = [float(v) for v in hz]
            d["swift_guven"] = [float(v) for v in g]
            d["ozellikler"] = [[_yuvarla(v, 6) for v in satir] for satir in O.tolist()]
            d["olasilik"] = [float(v) for v in p.tolist()]  # tam: tepe seçimi eşit komşularda değişmesin
        else:
            # Kotlin PoliFazOrnekleme = scipy resample_poly: her 37. örnek
            d["x16_n"] = len(x16)
            d["x16_ornek"] = [float(v) for v in x16[::37]]
        durumlar.append(d)
    return {"aciklama": "scripts/x4_cikarma_altin.py ile üretildi; elle düzenleme",
            "model": "scripts/x4_nota_basi_model.json", "ozellik_adlari": xo.NB_OZ_ADLARI, "durumlar": durumlar}


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--kontrol", action="store_true")
    a = ap.parse_args(argv)
    metin = json.dumps(hesapla(), ensure_ascii=False, separators=(",", ":")) + "\n"
    if a.kontrol:
        eski = open(CIKTI, encoding="utf-8").read() if os.path.exists(CIKTI) else ""
        if eski != metin:
            print(f"güncel değil: {os.path.relpath(CIKTI, KOK)}")
            return 1
        print("güncel")
        return 0
    os.makedirs(os.path.dirname(CIKTI), exist_ok=True)
    with open(CIKTI, "w", encoding="utf-8") as f:
        f.write(metin)
    print(f"yazıldı: {os.path.relpath(CIKTI, KOK)} ({len(metin)} bayt)")
    for d in json.loads(metin)["durumlar"]:
        print(d["ad"], "yalın", [(round(b, 3), m) for b, e, m, g in d["yalin"]])
        print(d["ad"], "nb   ", [(round(b, 3), round(e, 3), m) for b, e, m, g in d["notalar_nb"]])
    return 0


if __name__ == "__main__":
    sys.exit(main())
