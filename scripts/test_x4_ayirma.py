#!/usr/bin/env python3
"""EK3 X4 (B) ayırma prototipinin (scripts/x4_ayirma.py) birim testleri. Kotlin karşılığı NmfAyirmaAyirTest ile aynı
sentetik düzen: iki parti, 12 harmonik, ±40 c vibrato, notadaki zamanlar ±0,06 sn kaymış."""
import importlib.util
import math
import os
import sys
import unittest

import numpy as np

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(KOK, "scripts"))
spec = importlib.util.spec_from_file_location("x4_ayirma", os.path.join(KOK, "scripts", "x4_ayirma.py"))
xa = importlib.util.module_from_spec(spec)
spec.loader.exec_module(xa)

SR = 22050
BAS = [(48, 0.3, 1.2), (43, 1.25, 2.1), (45, 2.15, 3.0), (41, 3.05, 3.9)]
SOP = [(67, 0.3, 0.75), (72, 0.8, 1.2), (71, 1.25, 2.1), (69, 2.15, 3.0), (65, 3.05, 3.9)]


def sentez(notalar, sure, faz):
    x = np.zeros(int(sure * SR))
    for m, b, s in notalar:
        a, e = int(b * SR), min(len(x), int(s * SR))
        t = np.arange(e - a) / SR
        f = 440 * 2 ** ((m - 69) / 12) * 2 ** (40 / 1200 * np.sin(2 * np.pi * 5.5 * t + faz))
        ph = np.cumsum(2 * np.pi * f / SR)
        zarf = np.minimum(1, t / 0.03) * np.minimum(1, (e - a - np.arange(e - a)) / SR / 0.05)
        y = sum(np.sin(h * ph) / h * (f * h < SR / 2.2) for h in range(1, 13))
        x[a:e] += 0.1 * zarf * y
    return x


class StftTest(unittest.TestCase):
    def test_kayipsiz_yeniden_sentez(self):
        x = np.random.default_rng(1).standard_normal(5000)
        y = xa.istft(xa.stft(x), len(x))
        self.assertLess(np.max(np.abs(x - y)), 1e-9)

    def test_sdr(self):
        r = np.ones(100)
        self.assertAlmostEqual(xa.sdr(r * 0.9, r), 20.0, places=9)
        self.assertGreater(xa.si_sdr(r * 0.5, r), 100.0)  # ölçekten bağımsız


class AyirmaTest(unittest.TestCase):
    def setUp(self):
        self.b, self.s = sentez(BAS, 4.4, 0.0), sentez(SOP, 4.4, 1.0)
        self.notalar = {"b": [(m, x + 0.06, y + 0.06) for m, x, y in BAS], "s": [(m, x - 0.06, y - 0.06) for m, x, y in SOP]}

    def test_iki_parti_ayrilir(self):
        karisim = self.b + self.s
        for hedef, ref in (("b", self.b), ("s", self.s)):
            p = {"sr": SR, "karisim": karisim, "ref": ref, "hedef": hedef, "notalar": self.notalar}
            y, (bos, say) = xa.yeni_ayir(p)
            self.assertEqual(len(y), len(karisim))
            self.assertGreater(xa.sdr(y, ref) - xa.sdr(karisim, ref), 8.0, hedef)
            self.assertEqual(bos, 0)
            self.assertEqual(say, len(self.notalar[hedef]))

    def test_alt_perde_yalin_taraktan_iyi(self):
        # Vibratolu seste alt-perde şablonları (varsayılan) tek şablondan daha iyi ayırır
        karisim = self.b + self.s
        p = {"sr": SR, "karisim": karisim, "ref": self.s, "hedef": "s", "notalar": self.notalar}
        yeni = xa.sdr(xa.yeni_ayir(p)[0], self.s)
        tek = xa.sdr(xa.yeni_ayir(p, {"alt_sayi": 1, "genislik_c": 40.0})[0], self.s)
        self.assertGreater(yeni, tek)

    def test_tek_parti_bozulmaz(self):
        p = {"sr": SR, "karisim": self.s, "ref": self.s, "hedef": "s", "notalar": {"s": self.notalar["s"]}}
        y, _ = xa.yeni_ayir(p)
        self.assertGreater(xa.sdr(y, self.s), 20.0)

    def test_yari_bolme(self):
        ps = [f"p{i}" for i in range(7)]
        self.assertEqual(xa.yari(ps, "cift"), ["p0", "p2", "p4", "p6"])
        self.assertEqual(xa.yari(ps, "tek"), ["p1", "p3", "p5"])


if __name__ == "__main__":
    unittest.main()
