#!/usr/bin/env python3
"""GOREV-7 EK1 §5.4: belirlenimcilik karşılaştırıcısının birim testleri (sahte komutlarla). uyum_kontrol (surec) çalıştırır."""
import importlib.util, os, sys, tempfile, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("belirlenimcilik", os.path.join(KOK, "scripts", "belirlenimcilik.py"))
bl = importlib.util.module_from_spec(spec); spec.loader.exec_module(bl)


class FarkTest(unittest.TestCase):
    def test_ayni_degerlerde_fark_yok(self):
        self.assertEqual(bl.farklar({"a": [1.5, {"b": 2}]}, {"a": [1.5, {"b": 2}]}), [])

    def test_en_kucuk_sayi_farki_bile_yakalanir(self):
        f = bl.farklar({"p": {"haksiz": 0.1 + 0.2}}, {"p": {"haksiz": 0.3}})
        self.assertEqual(len(f), 1)
        self.assertIn("p.haksiz", f[0])

    def test_liste_uzunlugu_ve_eksik_anahtar(self):
        self.assertTrue(bl.farklar([1, 2], [1, 2, 3]))
        self.assertTrue(bl.farklar({"a": 1}, {"b": 1}))

    def test_yoksayilan_anahtarlar(self):
        self.assertEqual(bl.farklar({"tarih": "x", "s": 1}, {"tarih": "y", "s": 1}, yoksay={"tarih"}), [])


class KomutTest(unittest.TestCase):
    def kos(self, komut):
        with tempfile.TemporaryDirectory() as d:
            return bl.iki_kez(["bash", "-c", komut], "CIKTI", d)

    def test_belirlenimci_komut_gecer(self):
        self.assertEqual(self.kos('echo \'{"puan": 98.25}\' > "$CIKTI"'), [])

    def test_rastgele_komut_yakalanir(self):
        self.assertTrue(self.kos('echo "{\\"puan\\": $RANDOM.$RANDOM}" > "$CIKTI"'))

    def test_basarisiz_komut_hata(self):
        with self.assertRaises(RuntimeError):
            self.kos("exit 4")


if __name__ == "__main__":
    unittest.main()
