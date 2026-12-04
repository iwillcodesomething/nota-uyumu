#!/usr/bin/env python3
"""EK3 X4 araştırma yardımcılarının (scripts/x4_ortak.py) birim testleri. Basic Pitch aktarımının beklentileri
core/src/jvmTest/.../TranscribeLogicTest.kt'dekilerle aynıdır (Kotlin ↔ Python aynı davranış)."""
import importlib.util
import json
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

    def test_kesik_parca_sonu(self):
        # 75 sn'de kesilen parça: son etiketli nota 73,0–74,6; seste 74,52'de etiketsiz bir nota daha başlıyor
        etiket = {"sure": 75.0, "notalar": [{"bas": 72.0, "son": 72.9}, {"bas": 73.0, "son": 74.6}]}
        ks = xo.etiket_kesik_sonu(etiket)
        self.assertEqual(ks, (73.0, 74.6))
        self.assertIsNone(xo.etiket_kesik_sonu({"sure": 64.3, "notalar": etiket["notalar"]}))
        ref = [(72.0, 72.9, 60, 6000.0), (73.0, 74.6, 62, 6200.0)]
        tah = [(72.0, 72.9, 60), (73.01, 74.5, 62), (73.8, 74.5, 62), (74.52, 75.0, 64)]
        o = xo.nota_olcutu(ref, tah, kesik_sonu=ks)
        # 74,52 sayılmaz (etikete giremeyen nota); 73,8'deki sahte bölme sayılır (son notanın içinde, sonundan erken)
        self.assertEqual((o["n_tah"], o["eslesen"], o["n_kesik"]), (3, 2, 1))
        self.assertEqual(xo.nota_olcutu(ref, tah)["n_tah"], 4)

    def test_etiket_oku_kesik_duzeltme(self):
        import tempfile
        with tempfile.TemporaryDirectory() as d:
            os.makedirs(os.path.join(d, "ses"))
            et = {"parca": "p", "parti": "S", "sure": 75.0, "notalar": [{"bas": 72.0, "son": 72.9, "midi": 60}]}
            json.dump(et, open(os.path.join(d, "ses", "etiket.json"), "w"))
            with self.assertRaises(FileNotFoundError):   # kesilen kayıt düzeltmesiz sessizce ölçülmez
                xo.etiket_oku(d)
            self.assertEqual(len(xo.etiket_oku(d, duzelt=False)["notalar"]), 1)
            ek = {"parca": "p", "parti": "S", "ek_notalar": [{"bas": 73.0, "son": 75.0, "midi": 62}]}
            json.dump(ek, open(os.path.join(d, "ses", "etiket_kesik.json"), "w"))
            o = xo.etiket_oku(d)
            self.assertEqual([n["bas"] for n in o["notalar"]], [72.0, 73.0])
            self.assertEqual(o["kesik_ek"], 1)
            json.dump({**et, "sure": 64.0}, open(os.path.join(d, "ses", "etiket.json"), "w"))
            self.assertEqual(len(xo.etiket_oku(d)["notalar"]), 1)   # kesilmeyen kayıtta düzeltme okunmaz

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


def _tekrarli_ses(sr=16000, baslar=(0.2, 0.7, 1.2), sure=0.4, f0=220.0):
    """Aynı perdede üç nota (40 ms atak, 50 ms bırakma, aralarında 100 ms sessizlik)."""
    n = int(1.8 * sr)
    t = np.arange(n) / sr
    x = np.zeros(n)
    for b in baslar:
        i0, i1 = int(b * sr), int((b + sure) * sr)
        e = np.ones(i1 - i0)
        ka, kb = int(0.04 * sr), int(0.05 * sr)
        e[:ka] = np.linspace(0, 1, ka)
        e[-kb:] = np.linspace(1, 0, kb)
        x[i0:i1] = 0.3 * e * np.sin(2 * np.pi * f0 * t[i0:i1])
    x += 1e-3 * np.random.default_rng(0).normal(size=n)      # kayıt gürültüsü (−50 dB): sayısal tabanın üstünde
    z = np.arange(0, 1.8, 0.016)
    g = np.zeros(len(z))
    for b in baslar:
        g[(z >= b + 0.03) & (z < b + sure - 0.03)] = 0.95
    return x.astype(np.float32), z, np.full(len(z), f0), g


class NotaBasiTest(unittest.TestCase):
    def test_ozellikler_boyut_ve_kazanctan_bagimsizlik(self):
        x, z, hz, g = _tekrarli_ses()
        O = xo.nb_ozellikler(x, z, hz, g)
        self.assertEqual(O.shape, (len(x) // 160, len(xo.NB_OZ_ADLARI)))
        self.assertTrue(np.isfinite(O).all())
        O2 = xo.nb_ozellikler(0.1 * x, z, hz, g)   # −20 dB: özellikler (göreli) değişmemeli
        self.assertLess(float(np.abs(O - O2).max()), 1e-2)   # yalnız 1e-7 sayısal taban (≈ 0,01 dB)
        # nota başında zarf artışı (zarf_d3) en büyük değerlerinden birini alır
        d3 = O[:, xo.NB_OZ_ADLARI.index("zarf_d3")]
        for b in (0.2, 0.7, 1.2):
            k = int(round(b / xo.NB_HOP))
            self.assertGreater(d3[k:k + 6].max(), 1.0)

    def test_yigin_ve_etiket(self):
        O = np.arange(10, dtype=np.float32).reshape(5, 2)
        X = xo.nb_yigin(O, 1)
        self.assertEqual(X.shape, (5, 6))
        np.testing.assert_array_equal(X[0], [0, 1, 0, 1, 2, 3])      # sol kenar ilk kareyle dolar
        np.testing.assert_array_equal(X[4], [6, 7, 8, 9, 8, 9])
        y = xo.nb_etiket(20, [0.05, 0.151], yaricap=1)
        self.assertEqual(np.nonzero(y)[0].tolist(), [4, 5, 6, 14, 15, 16])

    def test_olasilik_lojistik_ve_mlp(self):
        O = np.random.default_rng(0).normal(size=(30, 3)).astype(np.float32)
        d = 3 * 3
        loj = {"baglam": 1, "n_oz": 3, "ort": [0.0] * d, "olcek": [1.0] * d, "w": [0.0] * d, "b": 0.0}
        np.testing.assert_allclose(xo.nb_olasilik(loj, O), 0.5)
        mlp = {"baglam": 1, "n_oz": 3, "ort": [0.0] * d, "olcek": [1.0] * d, "W1": np.zeros((d, 4)).tolist(),
               "b1": [1.0] * 4, "W2": [1.0] * 4, "b2": -4.0}
        np.testing.assert_allclose(xo.nb_olasilik(mlp, O), 0.5)
        # n_oz: fazladan sütunlar (sonraki özellik sürümleri) yok sayılır
        np.testing.assert_allclose(xo.nb_olasilik(loj, np.hstack([O, O])), 0.5)

    def test_tepeler(self):
        p = np.array([0, 0.2, 0.9, 0.3, 0, 0, 0.6, 0.65, 0.1, 0, 0, 0, 0.4])
        self.assertEqual(xo.nb_tepeler(p, 0.5, yaricap=1).tolist(), [2, 7])

    def test_uygula_tekrarli_notayi_boler_ve_basi_yaslar(self):
        notalar = [(0.25, 1.6, 57, 0.9)]                       # bölütleyici üç notayı birleştirmiş ve geç başlatmış
        zn = np.arange(0, 1.8, xo.NB_HOP)
        p = np.zeros(len(zn))
        for b in (0.2, 0.7, 1.2):
            p[int(round(b / xo.NB_HOP))] = 0.98
        out = xo.nb_uygula(notalar, zn, p, {"bol_esik": 0.9, "yasla_esik": 0.7, "yasla_once_sn": 0.1,
                                             "yasla_sonra_sn": 0.08, "yasla_secim": "en_yakin"})
        self.assertEqual([round(o[0], 2) for o in out], [0.2, 0.7, 1.2])
        self.assertEqual([o[2] for o in out], [57, 57, 57])
        self.assertAlmostEqual(out[-1][1], 1.6)
        self.assertLessEqual(out[0][1], out[1][0])
        # eşiğin altındaki tepe bölmez; olasılık yoksa liste aynı kalır
        self.assertEqual(len(xo.nb_uygula(notalar, zn, 0.5 * p, {"bol_esik": 0.9, "yasla_esik": 0.9})), 1)
        self.assertEqual(xo.nb_uygula(notalar, zn[:0], p[:0]), notalar)

    def test_uygula_surum2_secenekleri(self):
        zn = np.arange(0, 3.0, xo.NB_HOP)

        def p_tepe(*tepeler):
            p = np.zeros(len(zn))
            for t, v in tepeler:
                p[int(round(t / xo.NB_HOP))] = v
            return p
        kapali = {"bol_esik": 0.93, "yasla_esik": 0.7, "yasla_once_sn": 0.5, "yasla_sonra_sn": 0.08, "yasla_secim": "en_yakin"}
        # varsayılanlar kapalı: eski davranış aynı (sahte bölme kalır)
        bolunmus = [(0.5, 0.65, 60, 0.9), (0.65, 0.8, 60, 0.9), (0.8, 1.5, 60, 0.9)]
        p = p_tepe((0.5, 1.0))
        dar = {**kapali, "yasla_once_sn": 0.06}
        self.assertEqual(len(xo.nb_uygula(bolunmus, zn, p, dar)), 3)
        # birlestir_esik: desteksiz aynı perdeli sınırlar birleşir
        out = xo.nb_uygula(bolunmus, zn, p, {**dar, "birlestir_esik": 0.8})
        self.assertEqual([(round(o[0], 2), round(o[1], 2), o[2]) for o in out], [(0.5, 1.5, 60)])
        # desteği olan sınır (aynı perdeli tekrar) birleşmez
        self.assertEqual(len(xo.nb_uygula(bolunmus[:2], zn, p_tepe((0.5, 1.0), (0.65, 0.95)),
                                          {**dar, "birlestir_esik": 0.8})), 2)
        # uzaklık seçimi: güçlü ama uzak tepe, yakındaki zayıf tepeye yeğlenir; en_yakin yakındakini seçer
        nota = [(1.2, 2.0, 62, 0.9)]
        p = p_tepe((1.0, 1.0), (1.17, 0.75))
        self.assertAlmostEqual(xo.nb_uygula(nota, zn, p, kapali)[0][0], 1.17)
        self.assertAlmostEqual(xo.nb_uygula(nota, zn, p, {**kapali, "yasla_secim": "uzaklik", "yasla_ceza": 0.75})[0][0], 1.0)
        # kısa geçiş parçası: başı desteksizse önceki notaya katılır
        gecis = [(0.5, 1.0, 60, 0.9), (1.0, 1.12, 61, 0.9), (1.12, 2.0, 62, 0.9)]
        p = p_tepe((0.5, 1.0), (1.12, 1.0))
        out = xo.nb_uygula(gecis, zn, p, {**dar, "kisa_sn": 0.2, "kisa_esik": 0.7})
        self.assertEqual([(round(o[0], 2), round(o[1], 2), o[2]) for o in out], [(0.5, 1.12, 60), (1.12, 2.0, 62)])
        # atakta yanlış perdeli kısa parça: başı güçlü, sonraki notanın başı zayıfsa sonraki nota buradan başlar
        atak = [(1.0, 1.15, 55, 0.9), (1.17, 2.0, 67, 0.9)]
        p = p_tepe((1.0, 1.0), (1.17, 0.75))
        out = xo.nb_uygula(atak, zn, p, {**kapali, "kisa_sn": 0.2, "kisa_esik": 0.7, "kisa_ileri_esik": 0.9,
                                          "birlestir_bosluk_sn": 0.05})
        self.assertEqual([(round(o[0], 2), o[2]) for o in out], [(1.0, 67)])
        # desteksiz perde değişimi: baş, önceki (başka perdeli) notanın sonuna alınır
        legato = [(0.5, 1.0, 60, 0.9), (1.09, 2.0, 62, 0.9)]
        p = p_tepe((0.5, 1.0))
        self.assertAlmostEqual(xo.nb_uygula(legato, zn, p, dar)[1][0], 1.09)
        self.assertAlmostEqual(xo.nb_uygula(legato, zn, p, {**dar, "bosluk_yasla_sn": 0.25})[1][0], 1.0)
        # aynı perdeli ya da uzak boşluk taşınmaz
        self.assertAlmostEqual(xo.nb_uygula([(0.5, 1.0, 60, 0.9), (1.4, 2.0, 62, 0.9)], zn, p,
                                            {**dar, "bosluk_yasla_sn": 0.25})[1][0], 1.4)

    def test_uygula_surum3_vibrato_yeniden_baslayinca_boler(self):
        # tur 4: 0,93'ün altındaki tepe (0,6) yalnız vibrato yeniden başlıyorsa (tepeden sonra perde düz) böler
        zn = np.arange(0, 2.5, xo.NB_HOP)
        p = np.zeros(len(zn))
        p[int(round(0.2 / xo.NB_HOP))], p[int(round(1.2 / xo.NB_HOP))] = 1.0, 0.6
        z = np.arange(0, 2.5, 0.016)
        vib = 0.4 * np.sin(2 * np.pi * 5.5 * z)                                   # ±40 cent
        orta = float(np.median(vib[(z >= 0.95) & (z < 1.17)]))                  # yeni nota öncekinin ortanca perdesinde
        hz_tekrar = 440 * 2 ** ((np.where((z >= 1.2) & (z < 1.5), orta, vib)) / 12)  # 1,2'de yeni nota: vibrato 300 ms yok
        hz_ayni = 440 * 2 ** (vib / 12)                                          # vibrato sürüyor: aynı nota
        g = np.ones(len(z))
        nota = [(0.2, 2.3, 69, 0.9)]
        ay = {"bol_esik": 0.93, "yasla_esik": 0.7, "tekrar_bol_esik": 0.5, "tekrar_vstd_cent": 2.0, "tekrar_dc_cent": 8.0}
        out = xo.nb_uygula(nota, zn, p, ay, perde=(z, hz_tekrar, g))
        self.assertEqual([(round(o[0], 2), round(o[1], 2)) for o in out], [(0.2, 1.2), (1.2, 2.3)])
        self.assertEqual(len(xo.nb_uygula(nota, zn, p, ay, perde=(z, hz_ayni, g))), 1)
        self.assertEqual(len(xo.nb_uygula(nota, zn, p, ay)), 1)                  # perde izi yoksa sürüm 3 atlanır
        self.assertEqual(len(xo.nb_uygula(nota, zn, p, {**ay, "tekrar_bol_esik": 0.7}, perde=(z, hz_tekrar, g))), 1)
        hz_kayma = hz_tekrar * 2 ** (0.2 / 12)                                   # sonrası 20 cent yukarı: perde farkı
        hz_kayma[z < 1.2] = hz_tekrar[z < 1.2]
        self.assertEqual(len(xo.nb_uygula(nota, zn, p, ay, perde=(z, hz_kayma, g))), 1)
        vs, dc = xo.nb_tekrar_ozellik(*xo.nb_perde_kare(z, hz_tekrar, g, len(zn)), 120)
        self.assertLess(vs, 0.5)
        self.assertLess(abs(dc), 8.0)

    def test_egitim_ayrilabilir_veride_ogrenir(self):
        spec2 = importlib.util.spec_from_file_location("x4_nota_basi", os.path.join(KOK, "scripts", "x4_nota_basi.py"))
        nb = importlib.util.module_from_spec(spec2)
        spec2.loader.exec_module(nb)
        rng = np.random.default_rng(1)
        O = rng.normal(size=(400, 2)).astype(np.float32)
        y = (O[:, 0] > 1.0).astype(np.float64)
        X = xo.nb_yigin(O, 0).astype(np.float64)
        for gizli in (0, 4):
            m = nb.egit(X, y, gizli=gizli, adim=300, oran=0.05, baglam=0, n_oz=2)
            p = xo.nb_olasilik(m, O)
            self.assertGreater(((p > 0.5) == (y > 0.5)).mean(), 0.95)
        self.assertEqual(json.loads(json.dumps(nb._yuvarla(m)))["n_oz"], 2)


if __name__ == "__main__":
    unittest.main()
