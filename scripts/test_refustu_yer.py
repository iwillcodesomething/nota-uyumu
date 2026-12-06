#!/usr/bin/env python3
"""kontrol_refustu_kulliyat yer doğruluğu kuralı (K-076 yer sınıflaması): kenar notası payı ve seçim."""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import kontrol_refustu_kulliyat as R  # noqa: E402


def nota(olcu):
    return {"olcu": olcu, "yazili_olcu": olcu, "nota_indeksi": olcu}


class YerKurali(unittest.TestCase):
    def test_parca_payi(self):
        self.assertAlmostEqual(R.parca_payi(1.0, 2.0, 0.0, 5.0), 1.0)
        self.assertAlmostEqual(R.parca_payi(1.0, 2.0, 1.5, 5.0), 0.5)        # başı kesik
        self.assertAlmostEqual(R.parca_payi(4.0, 6.0, 0.0, 5.5), 0.75)       # sonu kesik
        self.assertAlmostEqual(R.parca_payi(6.0, 7.0, 0.0, 5.0), 0.0)
        self.assertAlmostEqual(R.parca_payi(2.0, 2.0, 0.0, 5.0), 1.0)        # sıfır süre

    def test_kenar_notasi_yarisi_soylenince_yere_girer(self):
        # rd-0019 türü: ilk notanın %84'ü, son notanın %92'si parça içinde → eski kural (tümüyle içinde) 7–17, yeni 6–19
        ad = [(0.84, nota(6)), (1.0, nota(7)), (1.0, nota(17)), (0.92, nota(19))]
        ilk, son = R.yer_secimi(ad)
        self.assertEqual((ilk["olcu"], son["olcu"]), (6, 19))

    def test_az_soylenen_kenar_notasi_girmez(self):
        ad = [(0.36, nota(1)), (1.0, nota(3)), (1.0, nota(11)), (0.18, nota(12))]
        ilk, son = R.yer_secimi(ad)
        self.assertEqual((ilk["olcu"], son["olcu"]), (3, 11))

    def test_aday_yoksa_none(self):
        self.assertIsNone(R.yer_secimi([(0.2, nota(1))]))


if __name__ == "__main__":
    unittest.main()
