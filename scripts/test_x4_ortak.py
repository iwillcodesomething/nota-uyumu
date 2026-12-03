#!/usr/bin/env python3
"""EK3 X4 araştırma yardımcılarının (scripts/x4_ortak.py) birim testleri. Basic Pitch aktarımının beklentileri
core/src/jvmTest/.../TranscribeLogicTest.kt'dekilerle aynıdır (Kotlin ↔ Python aynı davranış)."""
import importlib.util
import os
import unittest

import numpy as np

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("x4_ortak", os.path.join(KOK, "scripts", "x4_ortak.py"))
xo = importlib.util.module_from_spec(spec)
spec.loader.exec_module(xo)


class BasicPitchAktarimTest(unittest.TestCase):
    def test_onset_ve_melodia_yollari(self):
        n = 300
        note, onset = np.zeros((n, 88), np.float32), np.zeros((n, 88), np.float32)
        p60, p67 = 60 - 21, 67 - 21
        note[20:80, p60] = 0.8
        onset[19, p60], onset[20, p60], onset[21, p60] = 0.2, 0.9, 0.3
        for t in range(150, 200):
            note[t, p67] = min(0.6, (t - 149) * 0.05)
        note[250:255, 30] = 0.9
        ev = xo.bp_notalar(note, onset, melodia=True)
        self.assertEqual([e[2] for e in ev], [60, 67])
        self.assertAlmostEqual(ev[0][0], float(xo.bp_kare_zamani(20)), places=9)
        self.assertAlmostEqual(ev[0][1], float(xo.bp_kare_zamani(80)), places=9)
        self.assertAlmostEqual(ev[0][3], 0.8, places=5)
        self.assertEqual([e[2] for e in xo.bp_notalar(note, onset, melodia=False)], [60])
        self.assertEqual([e[2] for e in xo.bp_notalar(note, onset, min_midi=62)], [67])

    def test_monofonik(self):
        ev = [(0.0, 1.0, 60, 0.9), (0.1, 0.9, 72, 0.3), (1.0, 2.0, 62, 0.8), (1.9, 2.6, 64, 0.7),
              (2.6, 2.62, 65, 0.9), (2.65, 3.0, 64, 0.6)]
        m = xo.monofonik(ev)
        self.assertEqual([e[2] for e in m], [60, 62, 64])
        self.assertAlmostEqual(m[2][0], 2.0, places=9)

    def test_pencere_birlestir_uzunluk(self):
        x = np.zeros(int(5.0 * xo.BP_SR), np.float32)
        ws = xo.bp_pencereler(x)
        out = xo.bp_birlestir([np.zeros((xo.BP_ANNOT_N, 88), np.float32) for _ in ws], len(x))
        self.assertEqual(out.shape[0], 432)  # TranscribeLogicTest ile aynı


class OlcutTest(unittest.TestCase):
    def test_nota_eslestirme_birebir_ve_tolerans(self):
        ref = [(0.0, 0.5, 60, 6000.0), (0.5, 1.0, 62, 6200.0), (1.0, 1.5, 64, 6440.0)]
        tah = [(0.04, 0.5, 60), (0.045, 0.3, 60), (0.56, 1.0, 62), (1.0, 1.5, 65)]
        o = xo.nota_olcutu(ref, tah)
        # 1. eşleşir (ikinci 60 aynı ref'e bağlanamaz), 2. başlangıç 60 ms geç, 3. perde 64,4 → 65 = 60 c > 50 c
        self.assertEqual(o["eslesen"], 1)
        self.assertAlmostEqual(o["duyarlik"], 1 / 3)
        self.assertAlmostEqual(o["kesinlik"], 1 / 4)
        self.assertEqual(o["deg_yok"], 0.0)

    def test_rpa(self):
        z = np.arange(0, 1, 0.01)
        ref_m = np.full(len(z), 69.0)
        ses = np.ones(len(z), bool)
        hz = np.full(len(z), 440.0)
        hz[:10] = 440 * 2 ** (0.6 / 12)       # 60 c: yanlış
        hz[10:20] = 880.0                        # oktav: yanlış, oktavsızda doğru
        tah_ses = np.ones(len(z), bool)
        tah_ses[20:30] = False                   # sessiz: yanlış ve değerlendirilemedi
        o = xo.rpa(z, ref_m, ses, z, hz, tah_ses)
        self.assertAlmostEqual(o["rpa"], 0.7)
        self.assertAlmostEqual(o["rpa_oktavsiz"], 0.8)
        self.assertAlmostEqual(o["deg_yok"], 0.1)
        self.assertAlmostEqual(o["rpa_ham"], 0.8)


class BolutleyiciTest(unittest.TestCase):
    def test_vibratolu_iki_nota(self):
        dt = 0.016
        z = np.arange(0, 2.0, dt)
        m = np.where(z < 1.0, 60.0, 62.0) + 0.5 * np.sin(2 * np.pi * 6 * z)   # ±50 c vibrato
        hz = 440 * 2 ** ((m - 69) / 12)
        g = np.where((z > 0.05) & (z < 1.95), 0.95, 0.0)
        out = xo.perdeden_notalar(z, hz, g, ayar={"bas_kayma": 0.0})
        self.assertEqual([o[2] for o in out], [60, 62])
        self.assertLess(abs(out[1][0] - 1.0), 0.06)


if __name__ == "__main__":
    unittest.main()
