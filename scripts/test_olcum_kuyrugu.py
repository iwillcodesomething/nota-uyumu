#!/usr/bin/env python3
"""GOREV-7 EK1 §5: ölçüm kuyruğunun birim testleri. Yalnız küçük sahte işler (echo, sleep) çalıştırır.
uyum_kontrol.py (surec) bu testi çalıştırır."""
import importlib.util, json, os, subprocess, sys, tempfile, threading, time, unittest
# K-077: testler gerçek ağır iş kilidini (/tmp/agir-is) beklemesin: iç içe çağrı gibi davranılır (slot almaz).
os.environ["AGIR_IS_SLOT"] = "test"

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BETIK = os.path.join(KOK, "scripts", "olcum_kuyrugu.py")
spec = importlib.util.spec_from_file_location("olcum_kuyrugu", BETIK)
ok = importlib.util.module_from_spec(spec); spec.loader.exec_module(ok)


class KuyrukTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.dizin = self.tmp.name
        self.k = ok.Kuyruk(self.dizin)

    def tearDown(self):
        self.tmp.cleanup()

    def cli(self, *a, ortam=None):
        e = dict(os.environ, OLCUM_KUYRUK_DIZIN=self.dizin, **(ortam or {}))
        return subprocess.run([sys.executable, BETIK, *a], capture_output=True, text=True, env=e, timeout=60)

    def test_ekle_sirayla_kimlik_verir_ve_bekliyor(self):
        a = self.k.ekle("bir", "echo 1", self.dizin)
        b = self.k.ekle("iki", "echo 2", self.dizin)
        self.assertEqual([a, b], [1, 2])
        self.assertEqual([i["durum"] for i in self.k.isler()], ["bekliyor", "bekliyor"])

    def test_isler_eklenme_sirasiyla_tek_tek_calisir(self):
        # İkinci iş birincinin bitişinden önce başlamamalı
        self.k.ekle("yavaş", "sleep 0.3; echo a >> sira.txt", self.dizin)
        self.k.ekle("hızlı", "echo b >> sira.txt", self.dizin)
        self.k.calistir(bekleme=False)
        self.assertEqual(open(os.path.join(self.dizin, "sira.txt")).read().split(), ["a", "b"])
        i1, i2 = self.k.isler()
        self.assertLessEqual(i1["bitis"], i2["baslama"])
        self.assertEqual((i1["durum"], i2["durum"]), ("bitti", "bitti"))
        self.assertGreaterEqual(i1["sure_sn"], 0.3)

    def test_basarisiz_is_kodu_ve_gunlugu_kaydedilir_sonraki_yine_calisir(self):
        self.k.ekle("kırık", "echo hata-metni; exit 3", self.dizin)
        self.k.ekle("sağlam", "true", self.dizin)
        self.k.calistir(bekleme=False)
        i1, i2 = self.k.isler()
        self.assertEqual((i1["durum"], i1["cikis_kodu"]), ("basarisiz", 3))
        self.assertIn("hata-metni", open(i1["gunluk"], encoding="utf-8").read())
        self.assertEqual(i2["durum"], "bitti")

    def test_olmayan_dizin_eklenemez_silinen_dizin_calistiriciyi_durdurmaz(self):
        with self.assertRaises(ValueError):
            self.k.ekle("yok", "true", os.path.join(self.dizin, "yok"))
        gecici = os.path.join(self.dizin, "silinecek"); os.mkdir(gecici)
        self.k.ekle("silinen", "true", gecici)
        self.k.ekle("sağlam", "true", self.dizin)
        os.rmdir(gecici)
        self.k.calistir(bekleme=False)
        i1, i2 = self.k.isler()
        self.assertEqual((i1["durum"], i2["durum"]), ("basarisiz", "bitti"))
        self.assertIn("başlatılamadı", open(i1["gunluk"], encoding="utf-8").read())

    def test_tek_calistirici_kilidi(self):
        self.k.ekle("uzun", "sleep 1.5", self.dizin)
        t = threading.Thread(target=lambda: self.k.calistir(bekleme=False)); t.start()
        time.sleep(0.4)
        r = self.cli("calistir", "--bekleme-yok")
        t.join()
        self.assertEqual(r.returncode, 3, r.stdout + r.stderr)
        self.assertIn("başka bir çalıştırıcı", r.stdout)

    def test_cli_ekle_ve_durum(self):
        r = self.cli("ekle", "--ad", "deneme", "--komut", "echo merhaba", "--dizin", self.dizin, "--tur", "tam_olcum")
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertIn("#1", r.stdout)
        d = self.cli("durum")
        self.assertIn("deneme", d.stdout)
        self.assertIn("bekliyor", d.stdout)
        j = json.loads(self.cli("durum", "--json").stdout)
        self.assertEqual(j[0]["butce_dk"], 30)

    def test_ortam_degiskeni_isi_isaretler(self):
        self.k.ekle("ortam", "echo $OLCUM_KUYRUGU_IS > ortam.txt", self.dizin)
        self.k.calistir(bekleme=False)
        self.assertEqual(open(os.path.join(self.dizin, "ortam.txt")).read().strip(), "1")

    def test_iptal_bekleyen_isi_atlar(self):
        self.k.ekle("iptal edilecek", "echo x > iptal.txt", self.dizin)
        self.k.iptal(1)
        self.k.calistir(bekleme=False)
        self.assertFalse(os.path.exists(os.path.join(self.dizin, "iptal.txt")))
        self.assertEqual(self.k.isler()[0]["durum"], "iptal")

    def test_olu_calistiricinin_yarim_isi_basarisiz_sayilir(self):
        self.k.ekle("yarım", "true", self.dizin)
        with self.k.durum_kilidi() as d:
            d["isler"][0].update(durum="calisiyor", calistirici_pid=999999999)
        self.k.calistir(bekleme=False)
        i = self.k.isler()[0]
        self.assertEqual(i["durum"], "basarisiz")
        self.assertIn("çalıştırıcı", i["not"])


class AsamaVeButceTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.k = ok.Kuyruk(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def test_varsayilan_butceler(self):
        self.assertEqual(ok.BUTCE_DK["faktoriyel"], 40)
        self.assertEqual(ok.BUTCE_DK["tam_olcum"], 30)
        self.assertEqual(ok.BUTCE_DK["test_kumesi"], 30)

    def test_asama_sureleri_cikti_satirlarindan(self):
        self.k.ekle("aşamalı", "echo '== Hazırlık'; sleep 0.2; echo '== Ölçüm'; sleep 0.4; echo bitti", self.tmp.name)
        self.k.calistir(bekleme=False)
        a = {x["ad"]: x["sure_sn"] for x in self.k.isler()[0]["asamalar"]}
        self.assertEqual(list(a), ["Hazırlık", "Ölçüm"])
        self.assertGreaterEqual(a["Ölçüm"], 0.35)
        self.assertGreaterEqual(a["Hazırlık"], 0.15)

    def test_butce_asimi_raporlanir(self):
        self.k.ekle("aşan", "echo '== Uzun adım'; sleep 0.2", self.tmp.name, tur="tam_olcum", butce_dk=0.001)
        self.k.ekle("tutan", "true", self.tmp.name, tur="tam_olcum")
        self.k.calistir(bekleme=False)
        i1, i2 = self.k.isler()
        self.assertTrue(i1["butce_asildi"])
        self.assertFalse(i2["butce_asildi"])
        r = ok.rapor_metni(self.k.isler())
        self.assertIn("aşan", r)
        self.assertIn("Uzun adım", r)
        self.assertNotIn("tutan", r.split("Bütçe aşımları")[1])


class PerformansGecerlilikTest(unittest.TestCase):
    def test_gecerlilik_karari(self):
        # Başlarken makine boş ve iş sürerken başka süreçler ortalama 0,1 çekirdekten az kullandıysa geçerli
        self.assertTrue(ok.performans_gecerli(yuk_once=0.3, yuk_esik=1.0, diger_cekirdek=0.1, diger_esik=0.5)[0])
        g, neden = ok.performans_gecerli(yuk_once=2.5, yuk_esik=1.0, diger_cekirdek=0.0, diger_esik=0.5)
        self.assertFalse(g); self.assertIn("yük", neden)
        g, neden = ok.performans_gecerli(yuk_once=0.2, yuk_esik=1.0, diger_cekirdek=1.7, diger_esik=0.5)
        self.assertFalse(g); self.assertIn("başka süreç", neden)

    def test_mesgul_makinede_performans_isi_gecersiz_isaretlenir(self):
        with tempfile.TemporaryDirectory() as d:
            k = ok.Kuyruk(d, yuk=lambda: 9.0)
            k.ekle("perf", "true", d, tur="performans")
            k.calistir(bekleme=False, bosluk_bekle_sn=0.2)
            i = k.isler()[0]
            self.assertEqual(i["durum"], "bitti")
            self.assertFalse(i["performans_gecerli"])
            self.assertIn("geçersiz", ok.durum_metni(k.isler()))

    def test_bos_makinede_performans_isi_gecerli(self):
        with tempfile.TemporaryDirectory() as d:
            k = ok.Kuyruk(d, yuk=lambda: 0.0, diger_cpu=lambda pid, sn: 0.0)
            k.ekle("perf", "sleep 0.1", d, tur="performans")
            k.calistir(bekleme=False)
            self.assertTrue(k.isler()[0]["performans_gecerli"])

    def test_performans_disi_iste_gecerlilik_yok(self):
        with tempfile.TemporaryDirectory() as d:
            k = ok.Kuyruk(d, yuk=lambda: 9.0)
            k.ekle("tam", "true", d, tur="tam_olcum")
            k.calistir(bekleme=False)
            self.assertIsNone(k.isler()[0]["performans_gecerli"])


class ProgressBlokTest(unittest.TestCase):
    def test_blok_isaretler_arasina_yazilir(self):
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "PROGRESS.md")
            open(p, "w", encoding="utf-8").write("# P\n\n<!-- KUYRUK-BAS -->\neski\n<!-- KUYRUK-SON -->\n\nson\n")
            k = ok.Kuyruk(d)
            k.ekle("tam ölçüm", "true", d, tur="tam_olcum")
            ok.progress_guncelle(p, k.isler())
            s = open(p, encoding="utf-8").read()
            self.assertNotIn("eski", s)
            self.assertIn("tam ölçüm", s)
            self.assertTrue(s.endswith("<!-- KUYRUK-SON -->\n\nson\n"))
            # PROGRESS.md'deki tablolar yalnız etkin görevin DoD'u olabilir (test_durum_tablosu): kuyruk liste olarak yazılır
            blok = s[s.index("<!-- KUYRUK-BAS -->"):s.index("<!-- KUYRUK-SON -->")]
            self.assertFalse([l for l in blok.splitlines() if l.startswith("|")])
            self.assertIn("- #1 tam ölçüm", blok)

    def test_varsayilan_progress_ana_calisma_kopyasinda(self):
        # Çalıştırıcı hangi çalışma ağacından açılırsa açılsın ana kopyanın PROGRESS.md'sini günceller
        ana = ok.ana_progress()
        self.assertTrue(ana.endswith("PROGRESS.md"))
        self.assertNotIn(os.path.join(".claude", "worktrees"), ana)
        self.assertEqual(ok.ana_progress(ortam={"OLCUM_PROGRESS": "/x/P.md"}), "/x/P.md")

    def test_isaret_yoksa_dosyaya_dokunmaz(self):
        with tempfile.TemporaryDirectory() as d:
            p = os.path.join(d, "PROGRESS.md")
            open(p, "w", encoding="utf-8").write("# P\n")
            self.assertFalse(ok.progress_guncelle(p, []))
            self.assertEqual(open(p, encoding="utf-8").read(), "# P\n")


class TamOlcumBaglantiTest(unittest.TestCase):
    def test_tam_olcum_kuyruk_disinda_kuyruga_ekler(self):
        s = open(os.path.join(KOK, "scripts", "tam_olcum.sh"), encoding="utf-8").read()
        self.assertIn("OLCUM_KUYRUGU_IS", s)
        self.assertIn("olcum_kuyrugu.py ekle", s)


if __name__ == "__main__":
    unittest.main()
