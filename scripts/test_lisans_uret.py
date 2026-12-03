#!/usr/bin/env python3
"""GOREV-7 B1: lisans bildirimi üreticisi. Yeni bağımlılık bildirime yansımazsa üretici hata verir (uyum_kontrol: lisans
bunu --kontrol kipinde çalıştırır). uyum_kontrol.py (lisans) bu testi de çalıştırır."""
import importlib.util, json, os, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("lisans_uret", os.path.join(KOK, "scripts", "lisans_uret.py"))
lu = importlib.util.module_from_spec(spec); spec.loader.exec_module(lu)
LISTE = open(lu.LISTE, encoding="utf-8").read()


class LisansUretTest(unittest.TestCase):
    def test_kayitli_cikti_guncel(self):
        for yol, icerik in lu.hedefler(LISTE).items():
            with open(yol, encoding="utf-8") as f:
                self.assertEqual(f.read(), icerik, os.path.relpath(yol, KOK))

    def test_yeni_maven_paketi_ailesizse_hata(self):
        with self.assertRaisesRegex(lu.Hata, "com.ornek:yeni"):
            lu.uret(LISTE + "com.ornek:yeni:1.0\tApache-2.0\n")

    def test_ailesinin_lisansindan_farkli_paket_hata(self):
        with self.assertRaisesRegex(lu.Hata, "POM lisansı"):
            lu.uret(LISTE + "androidx.ornek:ornek:1.0\tGPL-3.0\n")

    def test_yeni_npm_uretim_paketi_metinsizse_hata(self):
        eski = lu.npm_paketleri
        lu.npm_paketleri = lambda: eski() + [{"ad": "yeni-paket", "surum": "1.0.0", "lisans": "MIT", "gelistirme": False, "dogrudan": True}]
        try:
            with self.assertRaisesRegex(lu.Hata, "yeni-paket"):
                lu.uret(LISTE)
        finally:
            lu.npm_paketleri = eski

    def test_izinsiz_npm_lisansi_hata(self):
        eski = lu.npm_paketleri
        lu.npm_paketleri = lambda: eski() + [{"ad": "gpl-arac", "surum": "1.0.0", "lisans": "GPL-3.0", "gelistirme": True, "dogrudan": False}]
        try:
            with self.assertRaisesRegex(lu.Hata, "izin listesinde"):
                lu.uret(LISTE)
        finally:
            lu.npm_paketleri = eski

    def test_ekran_verisi_gorevin_istedigi_bilesenleri_icerir(self):
        _, ekran = lu.uret(LISTE)
        adlar = {b["ad"] for g in json.loads(ekran)["gruplar"] for b in g["bilesenler"]}
        for ad in ("homr", "Basic Pitch", "ONNX Runtime", "Material Icons", "Jetpack Compose", "AndroidX", "AndroidX ExifInterface",
                   "kotlinx-coroutines", "Kotlin standart kitaplığı", "Atkinson Hyperlegible Next", "Verovio", "Tesseract OCR", "fflate"):
            self.assertIn(ad, adlar)

    def test_dagitilan_bilesenlerin_lisans_metni_var(self):
        _, ekran = lu.uret(LISTE)
        veri = json.loads(ekran)
        for g in veri["gruplar"]:
            if g["id"] == "gelistirme":
                continue
            for b in g["bilesenler"]:
                self.assertTrue(b.get("metin") or b.get("npm_metin"), b["ad"])
                if b.get("metin"):
                    self.assertTrue(os.path.exists(os.path.join(lu.VARLIK, veri["lisans_metinleri"][b["metin"]])), b["ad"])


if __name__ == "__main__":
    unittest.main()
