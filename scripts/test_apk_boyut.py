"""scripts/apk_boyut.py kuralının testi (uyum_kontrol apk çalıştırır)."""
import os, sys, unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import apk_boyut  # noqa: E402


class ApkBoyutTest(unittest.TestCase):
    def test_on_mb_alti_artis_serbest(self):
        self.assertEqual([], apk_boyut.ihlaller([{"surum": "1", "bayt": 100_000_000}, {"surum": "2", "bayt": 109_900_000}]))

    def test_on_mb_ustu_artis_gerekcesiz_hata(self):
        h = apk_boyut.ihlaller([{"surum": "1", "bayt": 100_000_000}, {"surum": "2", "bayt": 110_500_000, "gerekce": ""}])
        self.assertEqual(1, len(h))
        self.assertIn("+10.5 MB", h[0])

    def test_gerekceli_artis_serbest(self):
        self.assertEqual([], apk_boyut.ihlaller([{"surum": "1", "bayt": 100_000_000}, {"surum": "2", "bayt": 130_000_000, "gerekce": "porte görünümü (Verovio)"}]))

    def test_kucülme_serbest(self):
        self.assertEqual([], apk_boyut.ihlaller([{"surum": "1", "bayt": 130_000_000}, {"surum": "2", "bayt": 90_000_000}]))

    def test_kayit_dosyasi_kurala_uyar(self):
        self.assertEqual([], apk_boyut.ihlaller(apk_boyut.kayitlar()))


if __name__ == "__main__":
    unittest.main()
