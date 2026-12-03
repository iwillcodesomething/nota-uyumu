#!/usr/bin/env python3
"""EK3 X4 (A) ürüne aktarma: üretilen Kotlin ağırlık sabiti ve Kotlin altın testinin beklenti dosyası güncel mi.

- scripts/x4_nota_basi_disa_aktar.py --kontrol: NotaBasiAgirlik.kt, x4_nota_basi_model.json'dan üretilmiş hâliyle aynı.
- scripts/x4_cikarma_altin.py --kontrol: core/src/jvmTest/resources/x4/cikarma-altin.json, Python zincirinin bugünkü
  çıktısıyla aynı (x4_ortak değişip beklenti yenilenmezse Kotlin altın testi eski davranışa karşı sınar). onnxruntime
  ya da scipy yoksa atlanır.
"""
import importlib.util
import os
import subprocess
import sys
import unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def _calistir(betik):
    return subprocess.run([sys.executable, "-I", os.path.join(KOK, "scripts", betik), "--kontrol"],
                          capture_output=True, text=True, cwd=KOK, timeout=300)


class X4CikarmaUretilenlerTest(unittest.TestCase):
    def test_agirlik_sabiti_guncel(self):
        r = _calistir("x4_nota_basi_disa_aktar.py")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    @unittest.skipUnless(importlib.util.find_spec("onnxruntime") and importlib.util.find_spec("scipy"),
                         "onnxruntime/scipy yok")
    def test_altin_beklenti_guncel(self):
        r = _calistir("x4_cikarma_altin.py")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_sentez_belirlenimci(self):
        spec = importlib.util.spec_from_file_location("x4_cikarma_altin", os.path.join(KOK, "scripts", "x4_cikarma_altin.py"))
        if not importlib.util.find_spec("numpy"):
            self.skipTest("numpy yok")
        m = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(m)
        a = m.sentez(16000, 0.3, [(0.05, 0.25, 60)], -50.0, 30.0, 3)
        self.assertEqual(a, m.sentez(16000, 0.3, [(0.05, 0.25, 60)], -50.0, 30.0, 3))
        self.assertEqual(len(a), 4800)
        self.assertTrue(max(abs(v) for v in a) > 1000)


if __name__ == "__main__":
    unittest.main()
