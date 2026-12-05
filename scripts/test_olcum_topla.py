#!/usr/bin/env python3
"""Görev 7 A5: tempo doğru verisi ölçütü kayıt uzunluğuna göre (K-031). Kayıt başına gereken doğru başlangıç sayısı
150'dir; kayıtta söylenen nota sayısının %95'i 150'den azsa o kadar (bir kayıtta, içindeki notalardan çok başlangıç
olamaz). Çalıştırma: python3 scripts/test_olcum_topla.py (uyum_kontrol.py surec da çalıştırır)."""
import importlib.util, os, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("olcum_topla", os.path.join(KOK, "scripts", "olcum_topla.py"))
ot = importlib.util.module_from_spec(spec); spec.loader.exec_module(ot)


class TempoDogruVeriTest(unittest.TestCase):
    def test_uzun_kayitta_150_gerekir(self):
        self.assertEqual(ot.gereken_dogru(688), 150)
        self.assertEqual(ot.gereken_dogru(410), 150)

    def test_kisa_kayitta_notalarin_yuzde_95i_gerekir(self):
        self.assertEqual(ot.gereken_dogru(126), 120)  # ceil(0,95 × 126) = 119,7 → 120
        self.assertEqual(ot.gereken_dogru(100), 95)

    def test_sinirda_150_asilmaz(self):
        self.assertEqual(ot.gereken_dogru(158), 150)  # 0,95 × 158 = 150,1 → 150
        self.assertEqual(ot.gereken_dogru(157), 150)  # ceil(149,15) = 150

    def test_eksik_kayitlar_olcutu(self):
        kayitlar = [{"kayit": "a", "dogru": 119, "nota": 126}, {"kayit": "b", "dogru": 120, "nota": 126},
                    {"kayit": "c", "dogru": 149, "nota": 410}, {"kayit": "d", "dogru": 291, "nota": 688}]
        m = ot.tempo_dogru_veri_olcutu(kayitlar)
        self.assertEqual(m["deger"], 2)
        self.assertEqual(m["hedef"], 0)
        self.assertEqual(m["dod"], "G7-A5")
        self.assertEqual(sorted(m["kayitlar"]), ["a", "c"])
        self.assertEqual(m["gereken"]["a"], 120)

    def test_bag_devami_notadan_dusulur(self):
        # Notada önceki notaya bağlı (atak yok) 20 nota: kayıtta başlangıcı olan 106 nota, gereken ceil(0,95 × 106) = 101
        m = ot.tempo_dogru_veri_olcutu([{"kayit": "a", "dogru": 100, "nota": 126, "bagDevam": 20}])
        self.assertEqual(m["gereken"]["a"], 101)
        self.assertEqual(m["deger"], 1)


if __name__ == "__main__":
    unittest.main()
