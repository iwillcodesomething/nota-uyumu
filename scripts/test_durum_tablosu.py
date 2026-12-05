#!/usr/bin/env python3
"""Görev 6 §0.1: PROGRESS.md'nin başındaki DoD tablosu her zaman etkin görevin DoD'udur; eski görevler yalnız
"Tamamlandı" bölümünde tek satır özet olarak durur. uyum_kontrol.py (surec) bu testi çalıştırır."""
import importlib.util, os, re, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
spec = importlib.util.spec_from_file_location("durum_tablosu", os.path.join(KOK, "scripts", "durum_tablosu.py"))
dt = importlib.util.module_from_spec(spec); spec.loader.exec_module(dt)
PROGRESS = open(os.path.join(KOK, "PROGRESS.md"), encoding="utf-8").read()


def blok(s, bas, son):
    return s[s.index(bas) + len(bas):s.index(son)].strip()


class DurumTablosuTest(unittest.TestCase):
    def test_tek_dod_cifti(self):
        # Görev 7 §0.3: tablo PROGRESS.md'de yalnız bir kez basılır
        self.assertEqual(PROGRESS.count("<!-- DOD-BAS -->"), 1)
        self.assertEqual(PROGRESS.count("<!-- DOD-SON -->"), 1)
        self.assertEqual(PROGRESS.count("_Üretildi: `scripts/durum_tablosu.py`"), 1)

    def test_tablo_etkin_gorevin_maddelerini_sirayla_icerir(self):
        tablo = dt.tablo_aktif(dt.yukle("son.json", {"olcutler": {}}))
        satirlar = [l for l in tablo.splitlines() if l.startswith("| ") and not l.startswith("| #")]
        beklenen = ["—" if no.startswith("—") else no for no, *_ in dt.AKTIF["liste"]]
        self.assertEqual([l.split("|")[1].strip() for l in satirlar], beklenen)

    def test_progress_basindaki_tablo_etkin_gorevin(self):
        self.assertLess(PROGRESS.index("<!-- DOD-BAS -->"), PROGRESS.index("## Tamamlandı"))
        baslik = PROGRESS[:PROGRESS.index("<!-- DOD-BAS -->")].rsplit("## ", 1)[1]
        self.assertIn(dt.AKTIF["ad"].split(" (")[0], baslik)
        self.assertEqual(blok(PROGRESS, "<!-- DOD-BAS -->", "<!-- DOD-SON -->"),
                         dt.tablo_aktif(dt.yukle("son.json", {"olcutler": {}})).strip())

    def test_eski_gorev_tablolari_ustte_yok(self):
        self.assertNotIn("G5-DOD-BAS", PROGRESS)
        etkin = {("—" if no.startswith("—") else no) for no, *_ in dt.AKTIF["liste"]}
        for l in PROGRESS.splitlines():
            m = re.match(r"\| (\S+) \|", l)
            if m and m.group(1) not in ("#",) and not l.startswith("|---"):
                self.assertIn(m.group(1), etkin, f"etkin göreve ait olmayan tablo satırı: {l[:60]}")

    def test_kapanan_gorevler_tamamlandi_bolumunde_ozet(self):
        eski = blok(PROGRESS, "<!-- ESKI-BAS -->", "<!-- ESKI-SON -->")
        self.assertEqual(eski, dt.ozetler().strip())
        for o in dt.yukle("gorev-ozetleri.json", []):
            self.assertIn(o["gorev"], eski)


if __name__ == "__main__":
    unittest.main()
