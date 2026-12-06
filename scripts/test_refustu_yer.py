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



class Surum3(unittest.TestCase):
    """--surum 3 üç düzeltmeyi birlikte açar; varsayılan iş listesi eskisiyle aynı (bayrak anahtarı yok)."""

    def _isler(self, **ek):
        from types import SimpleNamespace
        g = SimpleNamespace(kume="duman", duman=4, tohum=7076, cikti="/yok", duzey_min=-6.0, duzey_max=12.0, **ek)
        return R.is_listesi(g, [("pro-a", "pro"), ("pro-b", "pro"), ("bach-c", "bach")])

    def test_varsayilan_eski(self):
        for i in self._isler():
            self.assertFalse({"giris_tam", "fazla_uzak", "yer_pay", "surum"} & set(i[3]))

    def test_surum3_uc_duzeltme(self):
        eski, yeni = self._isler(), self._isler(surum=3, giris_tam_nota=True, fazla_komsu_uzak=True, yer_pay=True)
        for e, y in zip(eski, yeni):
            self.assertEqual(y[3], dict(e[3], giris_tam=True, fazla_uzak=True, yer_pay=True, surum=3))
            self.assertEqual(e[:3] + e[4:], y[:3] + y[4:])   # aynı örnek adı, eser, tohum


class SonGecis(unittest.TestCase):
    """K-079: geri sarmada yalnız son geçiş sayılır; önceki geçişteki söyleyiş işaretlenir."""

    def test_onceki_gecis_isaretlenir(self):
        ns = [{"nota_indeksi": 1, "olcu": 2, "gecis": 0, "hata": {"tur": "PERDE"}},
              {"nota_indeksi": 2, "olcu": 2, "gecis": 0, "hata": None},
              {"nota_indeksi": 1, "olcu": 2, "gecis": 1, "hata": {"tur": "PERDE"}},
              {"nota_indeksi": 1, "olcu": 5, "gecis": 0, "hata": None}]   # aynı indeks başka ölçüde (forma tekrarı): ayrı nota
        self.assertEqual(R.son_gecis_isaretle(ns), 1)
        self.assertEqual([n.get("onceki_gecis") for n in ns], [True, None, None, None])

    def test_varsayilan_bayrak_yok_surum3_acar(self):
        from types import SimpleNamespace
        g = SimpleNamespace(kume="duman", duman=2, tohum=7076, cikti="/yok", duzey_min=-6.0, duzey_max=12.0)
        for i in R.is_listesi(g, [("pro-a", "pro")]):
            self.assertNotIn("son_gecis", i[3])
        g.son_gecis, g.surum = True, 3
        for i in R.is_listesi(g, [("pro-a", "pro")]):
            self.assertTrue(i[3]["son_gecis"])


if __name__ == "__main__":
    unittest.main()
