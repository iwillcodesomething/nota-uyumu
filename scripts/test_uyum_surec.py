#!/usr/bin/env python3
"""GOREV-7 B2: uyum_kontrol surec kontrollerinin birim testleri (tek konu sezgisi, son.json farkından önce → sonra,
gönderim öncesi kanca). uyum_kontrol.py (surec) bu testi çalıştırır."""
import importlib.util, json, os, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("uyum_kontrol", os.path.join(KOK, "scripts", "uyum_kontrol.py"))
uk = importlib.util.module_from_spec(spec); spec.loader.exec_module(uk)


def son(**d):
    return json.dumps({"olcutler": {k: {"deger": v} for k, v in d.items()}})


class TekKonuTest(unittest.TestCase):
    def test_kucuk_commit_gecer(self):
        self.assertIsNone(uk.cok_konulu(["core/a.kt", "core/b.kt", "docs/X.md"]))

    def test_cok_dosya_uyari(self):
        self.assertIn("41 dosya", uk.cok_konulu([f"core/{i}.kt" for i in range(41)]))

    def test_dort_alana_dagilan_buyuk_commit_uyari(self):
        d = [f"core/{i}.kt" for i in range(5)] + [f"app/{i}.kt" for i in range(4)] + [f"web/{i}.ts" for i in range(3)] + ["scripts/x.py", "docs/Y.md"]
        self.assertIn("ayrı alan", uk.cok_konulu(d))

    def test_birlikte_uretilen_dosyalar_alan_sayilmaz(self):
        d = [f"core/{i}.kt" for i in range(12)] + ["PROGRESS.md", "docs/olcumler/son.json", "THIRD_PARTY_NOTICES.md", "docs/ekranlar/a/1.png"]
        self.assertIsNone(uk.cok_konulu(d))


class OnceSonraTest(unittest.TestCase):
    def test_fark_yalniz_degisen_olcutler(self):
        self.assertEqual(uk.olcut_farki(son(a=1, b=2), son(a=1, b=3, c=4)), {"b": (2, 3), "c": (None, 4)})

    def test_deger_degisince_sayili_ok_gerekir(self):
        d = {"hata_yakalama": (98.8, 99.1)}
        self.assertIsNotNone(uk.once_sonra_eksik("Hata yakalama iyileşti", d))
        self.assertIsNotNone(uk.once_sonra_eksik("önce → sonra", d))
        self.assertIsNone(uk.once_sonra_eksik("Hata yakalama %98,8 → %99,1", d))
        self.assertIsNone(uk.once_sonra_eksik("oktav — → %98,3", d))
        self.assertIsNone(uk.once_sonra_eksik("sıçrama 5 -> 0", d))

    def test_deger_degismediyse_aynı_notu_yeter(self):
        self.assertIsNone(uk.once_sonra_eksik("Tam ölçüm: önce → sonra aynı", {}))
        self.assertIsNotNone(uk.once_sonra_eksik("Tam ölçüm", {}))


class KancaTest(unittest.TestCase):
    def test_kanca_cekirdek_testlerini_calistirir(self):
        kanca = open(os.path.join(KOK, ".githooks", "pre-push"), encoding="utf-8").read()
        for t in (":core:jvmTest", ":core:jsTest", "uyum_kontrol.py"):
            self.assertIn(t, kanca)
        self.assertTrue(os.access(os.path.join(KOK, ".githooks", "pre-push"), os.X_OK))


class GitignoreTest(unittest.TestCase):
    def test_ajan_calisma_kopyalari_dislanir(self):
        satirlar = open(os.path.join(KOK, ".gitignore"), encoding="utf-8").read().splitlines()
        self.assertIn(".claude/worktrees/", satirlar)
        self.assertIn("testdata-ozel/", satirlar)


if __name__ == "__main__":
    unittest.main()
