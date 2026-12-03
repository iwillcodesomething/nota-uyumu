#!/usr/bin/env python3
"""GOREV-7 EK1 §5.3: ölçüm önbelleği yardımcısının birim testleri. Kotlin karşılığı (core/src/jvmTest/.../Onbellek.kt)
aynı anahtar sözleşmesini OnbellekTest'te aynı sabit örnekle denetler. uyum_kontrol.py (surec) bu testi çalıştırır."""
import importlib.util, os, tempfile, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("onbellek", os.path.join(KOK, "scripts", "onbellek.py"))
ob = importlib.util.module_from_spec(spec); spec.loader.exec_module(ob)

# Sözleşme örneği: Kotlin OnbellekTest'te de aynı ağaç ve aynı beklenen değerler var
ORNEK_KOD = "b4ae6a37e592b61b"  # sha256sum ile elle de doğrulandı
ORNEK_ANAHTAR = "cc241f9784619da519fc36aad65ff5bc8e31925ac67e1957ec688fbf55a6ed7c"


def ornek_agac(d):
    os.makedirs(os.path.join(d, "a"))
    open(os.path.join(d, "a", "x.txt"), "w").write("x")
    open(os.path.join(d, "b.txt"), "w").write("b")


class KodSurumuTest(unittest.TestCase):
    def test_sozlesme_ornegi(self):
        with tempfile.TemporaryDirectory() as d:
            ornek_agac(d)
            self.assertEqual(ob.kod_surumu(["a", "b.txt", "yok.onnx"], kok=d), ORNEK_KOD)
            self.assertEqual(ob.anahtar("abc", ORNEK_KOD, "F-a=1"), ORNEK_ANAHTAR)

    def test_icerik_degisince_surum_degisir_baska_dosya_degisince_degismez(self):
        with tempfile.TemporaryDirectory() as d:
            ornek_agac(d)
            open(os.path.join(d, "ilgisiz.txt"), "w").write("1")
            s1 = ob.kod_surumu(["a", "b.txt"], kok=d)
            open(os.path.join(d, "ilgisiz.txt"), "w").write("2")
            self.assertEqual(ob.kod_surumu(["a", "b.txt"], kok=d), s1)
            open(os.path.join(d, "a", "x.txt"), "w").write("y")
            self.assertNotEqual(ob.kod_surumu(["a", "b.txt"], kok=d), s1)

    def test_eksik_dosya_surume_girer(self):
        with tempfile.TemporaryDirectory() as d:
            ornek_agac(d)
            self.assertNotEqual(ob.kod_surumu(["a", "yok.onnx"], kok=d), ob.kod_surumu(["a"], kok=d))

    def test_asamalar_tanimli_ve_dosyalari_var(self):
        for a in ("omr", "homr", "hizalama", "perde", "basicpitch"):
            self.assertIn(a, ob.ASAMA_YOLLARI)
            for y in ob.ASAMA_YOLLARI[a]:
                if not y.endswith(".onnx"):  # modeller git dışı olabilir (CI indirir)
                    self.assertTrue(os.path.exists(os.path.join(KOK, y)), y)


class OnbellekTest(unittest.TestCase):
    def test_ilk_cagri_hesaplar_ikincisi_okur(self):
        with tempfile.TemporaryDirectory() as d:
            o = ob.Onbellek("perde", kok=d, kod="k1")
            sayac = []
            hesapla = lambda: (sayac.append(1), b"egri")[1]
            self.assertEqual(o.al("sha1", hesapla, ayar="x"), b"egri")
            self.assertEqual(o.al("sha1", hesapla, ayar="x"), b"egri")
            self.assertEqual(len(sayac), 1)

    def test_ayar_kod_ya_da_girdi_degisince_yeniden_hesaplar(self):
        with tempfile.TemporaryDirectory() as d:
            sayac = []
            hesapla = lambda: (sayac.append(1), b"v")[1]
            ob.Onbellek("perde", kok=d, kod="k1").al("g", hesapla, ayar="a")
            ob.Onbellek("perde", kok=d, kod="k1").al("g", hesapla, ayar="b")
            ob.Onbellek("perde", kok=d, kod="k2").al("g", hesapla, ayar="a")
            ob.Onbellek("perde", kok=d, kod="k1").al("h", hesapla, ayar="a")
            self.assertEqual(len(sayac), 4)

    def test_duzen_asama_surum_anahtar(self):
        with tempfile.TemporaryDirectory() as d:
            o = ob.Onbellek("basicpitch", kok=d, kod="k1")
            y = o.yol("g", ayar="", uzanti="act")
            self.assertTrue(y.startswith(os.path.join(d, "basicpitch", "k1") + os.sep))
            self.assertTrue(y.endswith(".act"))

    def test_eski_surumleri_temizle(self):
        with tempfile.TemporaryDirectory() as d:
            ob.Onbellek("perde", kok=d, kod="eski").al("g", lambda: b"1")
            ob.Onbellek("perde", kok=d, kod="yeni").al("g", lambda: b"2")
            silinen = ob.eski_surumleri_temizle(d, {"perde": "yeni"})
            self.assertEqual([os.path.basename(s) for s in silinen], ["eski"])
            self.assertTrue(os.path.isdir(os.path.join(d, "perde", "yeni")))

    def test_birlesik_girdi_sirali_ve_kararli(self):
        self.assertEqual(ob.birlesik("a", "b"), ob.birlesik("a", "b"))
        self.assertNotEqual(ob.birlesik("a", "b"), ob.birlesik("b", "a"))


class EskiDuzenTest(unittest.TestCase):
    def test_act_onbellegi_kayit_shasiyla_aktarilir(self):
        with tempfile.TemporaryDirectory() as d:
            ses = os.path.join(d, "ses"); act = os.path.join(d, "act"); os.makedirs(ses); os.makedirs(act)
            open(os.path.join(ses, "k.wav"), "wb").write(b"RIFF-ses")
            open(os.path.join(act, "k.wav.act"), "wb").write(b"A"); open(os.path.join(act, "k.wav.onset"), "wb").write(b"O")
            o = ob.Onbellek("basicpitch", kok=os.path.join(d, "onbellek"), kod="k1")
            n = ob.eski_act_aktar(act, ses, o)
            self.assertEqual(n, 1)
            g = ob.sha256_dosya(os.path.join(ses, "k.wav"))
            self.assertEqual(o.al(g, lambda: b"yeniden", uzanti="act"), b"A")
            self.assertEqual(o.al(g, lambda: b"yeniden", uzanti="onset"), b"O")


if __name__ == "__main__":
    unittest.main()
