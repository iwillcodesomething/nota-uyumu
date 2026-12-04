#!/usr/bin/env python3
"""EK3 X4 (A) nota başı dedektörü ağırlıklarını ürün kaynağına Kotlin sabiti olarak yazar.

Girdi:  scripts/x4_nota_basi_model.json (x4_nota_basi.py egit; 16 gizli birimli MLP, numpy; kendi modelimiz)
Çıktı:  core/src/commonMain/kotlin/com/notauyumu/core/cikarma/NotaBasiAgirlik.kt
        Çekirdek (`cikarma/NotaBasi.kt`) okur; Android ve web aynı kod, varlık okuma yolu gerekmez.

Neden Kotlin kaynağı (ikili varlık değil): 5 848 sayı (≈ 46,8 KB float64) küçük; mn04'ün lojistik kapısı gibi
(`KapiLojistikAgirlik.kt`) ortak kod ağırlığı doğrudan alır. Sayılar doubleArrayOf olarak yazılmaz (JVM'de tek
<clinit> 64 KB bayt kodu sınırına yaklaşır); SwiftF0Agirliklar gibi base64 dizgileri (≤ 60 000 karakterlik parçalar).
float64 seçildi: Python JSON'daki ondalığı float64 olarak okur; Kotlin'de aynı bitler, altın test bit bit aynı girdiyle.

Biçim (küçük sonlu float64, sırayla): ort[D], olcek[D], W1[D][H] (satır öncelikli), b1[H], W2[H], b2; D = n_oz·(2·baglam+1).

Kullanım: python3 -I scripts/x4_nota_basi_disa_aktar.py [--model YOL] [--kontrol]
  --kontrol   yazmaz; üretilen dosya güncel değilse 1 ile çıkar.
Yalnız standart kütüphane. Ağ çağrısı yapmaz.
"""
import argparse
import base64
import hashlib
import json
import os
import struct
import sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODEL = os.path.join(KOK, "scripts", "x4_nota_basi_model.json")
CIKTI = os.path.join(KOK, "core", "src", "commonMain", "kotlin", "com", "notauyumu", "core", "cikarma", "NotaBasiAgirlik.kt")
PARCA = 60000  # JVM sabit havuzunda bir dizgi en çok 65535 bayt
# Ürün kodu bu özellik sırasını hesaplar (NotaBasi.ozellikler); model başka sırayla eğitildiyse betik durur.
OZELLIKLER = ["zarf_db", "zarf_d1", "zarf_d3", "cukur", "tiz_oran", "aki", "guven", "guven_d2", "perde_sicrama", "sesli",
              "zarf_taban", "aki_dusuk", "aki_orta", "aki_yuksek", "aki_tiz", "perde_sicrama1", "perde_sicrama6",
              "vib_once", "vib_sonra", "sekil_deg3", "sekil_deg6", "sekil_deg12", "vstd_once", "vstd_sonra", "vstd_oran",
              "perde_jerk", "mfcc_deg6"]
UYGULA_VARSAYILAN = {"bol_esik": 0.5, "bol_kenar_sn": 0.08, "yasla_esik": 0.3, "yasla_once_sn": 0.06,
                     "yasla_sonra_sn": 0.08, "yasla_secim": "en_buyuk", "min_sn": 0.06, "yasla_ceza": 1.0,
                     "birlestir_esik": 0.0, "birlestir_bosluk_sn": 0.03, "kanit_sn": 0.03,
                     "kisa_sn": 0.0, "kisa_esik": 0.5, "kisa_ileri_esik": 0.9,
                     "bosluk_yasla_sn": 0.0, "bosluk_yasla_kayma_sn": 0.0,
                     "tekrar_bol_esik": 0.0, "tekrar_vstd_cent": 2.0, "tekrar_dc_cent": 8.0}  # x4_ortak.nb_uygula (sürüm 3 dahil)
YASLA_SECIM = {"en_buyuk": 0, "en_yakin": 1, "uzaklik": 2}  # NotaBasi.UygulaAyar.yaslaSecim


def kt_sayi(v):
    s = repr(float(v))
    return s if ("." in s or "e" in s or "inf" in s or "nan" in s) else s + ".0"


def kotlin(yol):
    ham = open(yol, "rb").read()
    m = json.loads(ham)
    if "W1" not in m:
        raise SystemExit("yalnız MLP modeli (W1) aktarılır")
    n_oz, baglam = int(m.get("n_oz", 10)), int(m.get("baglam", 6))
    if m.get("ozellikler", OZELLIKLER)[:n_oz] != OZELLIKLER[:n_oz] or n_oz > len(OZELLIKLER):
        raise SystemExit(f"özellik sırası ürünle aynı değil: {m.get('ozellikler')}")
    D = n_oz * (2 * baglam + 1)
    W1 = m["W1"]
    H = len(W1[0])
    if len(m["ort"]) != D or len(m["olcek"]) != D or len(W1) != D or len(m["b1"]) != H or len(m["W2"]) != H:
        raise SystemExit("boyutlar tutarsız")
    sayilar = list(m["ort"]) + list(m["olcek"]) + [v for satir in W1 for v in satir] + list(m["b1"]) + \
        [float(v[0]) if isinstance(v, list) else float(v) for v in m["W2"]] + [float(m["b2"])]
    blob = struct.pack("<%dd" % len(sayilar), *[float(v) for v in sayilar])
    b64 = base64.b64encode(blob).decode("ascii")
    parcalar = [b64[i:i + PARCA] for i in range(0, len(b64), PARCA)]
    a = dict(UYGULA_VARSAYILAN)
    a.update(m.get("uygula_ayar") or {})
    if a["yasla_secim"] not in YASLA_SECIM:
        raise SystemExit(f"bilinmeyen yasla_secim: {a['yasla_secim']}")
    sha = hashlib.sha256(ham).hexdigest()
    s = []
    s.append("// Üretildi: python3 -I scripts/x4_nota_basi_disa_aktar.py. Elle düzenleme.")
    s.append(f"// Kaynak: scripts/x4_nota_basi_model.json (kendi modelimiz, EK3 X4 (A)), SHA-256 {sha}.")
    s.append(f"// {len(sayilar)} float64 ({len(blob)} bayt, küçük sonlu), base64 {len(b64)} karakter.")
    s.append("package com.notauyumu.core.cikarma")
    s.append("")
    s.append("/** Nota başı dedektörünün ağırlıkları ve uygulama ayarı ([NotaBasi] okur). Değerler JSON'dakiyle bit bit aynıdır. */")
    s.append("internal object NotaBasiAgirlik {")
    s.append(f"    const val MODEL_SHA256 = \"{sha}\"")
    s.append(f"    /** Kare özelliği sayısı (NotaBasi.OZELLIK_ADLARI'nın ilk N_OZ'u). */")
    s.append(f"    const val N_OZ = {n_oz}")
    s.append(f"    /** ±BAGLAM kare yan yana yığılır. */")
    s.append(f"    const val BAGLAM = {baglam}")
    s.append(f"    const val GIZLI = {H}")
    s.append(f"    const val GIRIS = {D}")
    s.append(f"    const val BAYT = {len(blob)}")
    s.append("")
    s.append("    // nb_uygula ayarı (model JSON'daki uygula_ayar + x4_ortak varsayılanları)")
    s.append(f"    const val BOL_ESIK = {kt_sayi(a['bol_esik'])}")
    s.append(f"    const val BOL_KENAR_SN = {kt_sayi(a['bol_kenar_sn'])}")
    s.append(f"    const val YASLA_ESIK = {kt_sayi(a['yasla_esik'])}")
    s.append(f"    const val YASLA_ONCE_SN = {kt_sayi(a['yasla_once_sn'])}")
    s.append(f"    const val YASLA_SONRA_SN = {kt_sayi(a['yasla_sonra_sn'])}")
    s.append(f"    /** 0 en_buyuk, 1 en_yakin, 2 uzaklik (p − YASLA_CEZA · |Δt|). */")
    s.append(f"    const val YASLA_SECIM = {YASLA_SECIM[a['yasla_secim']]}")
    s.append(f"    const val YASLA_CEZA = {kt_sayi(a['yasla_ceza'])}")
    s.append(f"    const val MIN_SN = {kt_sayi(a['min_sn'])}")
    s.append(f"    const val BIRLESTIR_ESIK = {kt_sayi(a['birlestir_esik'])}")
    s.append(f"    const val BIRLESTIR_BOSLUK_SN = {kt_sayi(a['birlestir_bosluk_sn'])}")
    s.append(f"    const val KANIT_SN = {kt_sayi(a['kanit_sn'])}")
    s.append(f"    const val KISA_SN = {kt_sayi(a['kisa_sn'])}")
    s.append(f"    const val KISA_ESIK = {kt_sayi(a['kisa_esik'])}")
    s.append(f"    const val KISA_ILERI_ESIK = {kt_sayi(a['kisa_ileri_esik'])}")
    s.append(f"    const val BOSLUK_YASLA_SN = {kt_sayi(a['bosluk_yasla_sn'])}")
    s.append(f"    const val BOSLUK_YASLA_KAYMA_SN = {kt_sayi(a['bosluk_yasla_kayma_sn'])}")
    s.append(f"    const val TEKRAR_BOL_ESIK = {kt_sayi(a['tekrar_bol_esik'])}")
    s.append(f"    const val TEKRAR_VSTD_CENT = {kt_sayi(a['tekrar_vstd_cent'])}")
    s.append(f"    const val TEKRAR_DC_CENT = {kt_sayi(a['tekrar_dc_cent'])}")
    s.append("")
    s.append("    /** base64(ort, olcek, W1 satır öncelikli, b1, W2, b2), float64 küçük sonlu. */")
    s.append("    val PARCALAR: Array<String> = arrayOf(")
    for p in parcalar:
        s.append(f"        \"{p}\",")
    s.append("    )")
    s.append("}")
    return "\n".join(s) + "\n"


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--model", default=MODEL)
    ap.add_argument("--kontrol", action="store_true")
    a = ap.parse_args(argv)
    metin = kotlin(a.model)
    if a.kontrol:
        eski = open(CIKTI, encoding="utf-8").read() if os.path.exists(CIKTI) else ""
        if eski != metin:
            print(f"güncel değil: {os.path.relpath(CIKTI, KOK)} (python3 -I scripts/x4_nota_basi_disa_aktar.py)")
            return 1
        print("güncel")
        return 0
    os.makedirs(os.path.dirname(CIKTI), exist_ok=True)
    with open(CIKTI, "w", encoding="utf-8") as f:
        f.write(metin)
    print(f"yazıldı: {os.path.relpath(CIKTI, KOK)} ({len(metin)} karakter)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
