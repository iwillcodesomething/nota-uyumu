#!/usr/bin/env python3
"""GOREV-7 EK1 §4: UYUM sınıflandırması denetiminin birim testleri.
"planlandı (Görev N §x)" durumu, kalıcı sınırın etkin görevle çakışması, Ekrem'e bağlı satırların iş ve süre bilgisi,
docs/EKREM-YAPILACAKLAR.md sırası. uyum_kontrol.py (surec) bu testi çalıştırır."""
import importlib.util, os, unittest

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def yukle(ad):
    spec = importlib.util.spec_from_file_location(ad, os.path.join(KOK, "scripts", ad + ".py"))
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
    return m


ut = yukle("uyum_tablo")
uk = yukle("uyum_kontrol")

KANIT = "Gerekçe yeterince uzun bir açıklama, kırk karakterden fazla olsun diye yazıldı."


def belge(*satirlar):
    """Özet işaretli ve tek gruplu küçük bir UYUM.md."""
    govde = "\n".join(satirlar)
    s = ("# U\n\n<!-- OZET-BAS -->\n<!-- OZET-SON -->\n\n## 1. Grup\n\n| # | Kural | Kaynak | Nasıl | Durum | Kanıt |\n|---|---|---|---|---|---|\n"
         + govde + "\n")
    a = s.index("<!-- OZET-BAS -->") + len("<!-- OZET-BAS -->")
    return s[:a] + "\n" + ut.ozet_metni(s) + "\n" + s[s.index("<!-- OZET-SON -->"):]


def satir(no, kural, durum, kanit=KANIT):
    return f"| {no} | {kural} | G1 | elle | {durum} | {kanit} |"


EKREM = "Ekrem'in yapacağı: telefonda sihirbazı çalıştırıp dosyayı göndermek. Tahmini süre: 10 dk."


class PlanlandiDurumuTest(unittest.TestCase):
    def test_planlandi_gecerli_durum(self):
        for d in ("planlandı (G7 §7.1)", "planlandı (Görev 7 A2 / EK1 §1)"):
            self.assertTrue(ut.gecerli_durum(d), d)
        for d in ("planlandı", "planlandı ()", "planlandı (yakında)", "kısmi"):
            self.assertFalse(ut.gecerli_durum(d), d)

    def test_planlandi_satiri_kontrolden_gecer_ve_ozette_sayilir(self):
        s = belge(satir(1, "a", "✓"), satir(2, "Tempo işaretleri okunur.", "planlandı (G7 §7.1)"))
        self.assertEqual(ut.sorunlar(s), [])
        self.assertIn("| Grup | 2 | 1 | 1 | 0 | 0 | 0 |", ut.ozet_metni(s))

    def test_planlandi_gorev_belgesi_yoksa_hata(self):
        s = belge(satir(2, "x", "planlandı (G99 §1)"))
        self.assertTrue(any("G99" in x for x in ut.sorunlar(s)))

    def test_bolunmus_satir_numarasi(self):
        s = belge(satir("206a", "Teknik kısım", "planlandı (G7 A1)"), satir("206b", "Ekrem kısmı", "Ekrem'e bağlı", EKREM))
        self.assertEqual([h[0] for _, _, h in ut.satirlar(s)], ["206a", "206b"])


class EkremSatiriTest(unittest.TestCase):
    def test_is_ve_sure_yazili_olmali(self):
        s = belge(satir(5, "Cihazda ölç.", "Ekrem'e bağlı", "Gerçek cihaz ister; uzun bir gerekçe metni burada duruyor."))
        self.assertTrue(any("Ekrem'in yapacağı" in x for x in ut.sorunlar(s)))
        self.assertEqual(ut.sorunlar(belge(satir(5, "Cihazda ölç.", "Ekrem'e bağlı", EKREM))), [])

    def test_sure_dakikaya_cevrilir(self):
        self.assertEqual(ut.sure_dk("Tahmini süre: 15 dk."), 15)
        self.assertEqual(ut.sure_dk("Tahmini süre: 2 saat"), 120)
        self.assertEqual(ut.sure_dk("Tahmini süre: 1,5 saat"), 90)
        self.assertIsNone(ut.sure_dk("süre yok"))

    def test_ekrem_listesi_kolaydan_zora_ve_eksiksiz(self):
        s = belge(satir(5, "a", "Ekrem'e bağlı", EKREM), satir(6, "b", "Ekrem'e bağlı", EKREM.replace("10 dk", "1 saat")))
        iyi = "| Sıra | UYUM | İş | Tahmini süre |\n|---|---|---|---|\n| 1 | #5 | a | 10 dk |\n| 2 | #6 | b | 1 saat |\n"
        self.assertEqual(ut.ekrem_listesi_sorunlari(s, iyi), [])
        ters = "| Sıra | UYUM | İş | Tahmini süre |\n|---|---|---|---|\n| 1 | #6 | b | 1 saat |\n| 2 | #5 | a | 10 dk |\n"
        self.assertTrue(any("sıra" in x for x in ut.ekrem_listesi_sorunlari(s, ters)))
        eksik = "| Sıra | UYUM | İş | Tahmini süre |\n|---|---|---|---|\n| 1 | #5 | a | 10 dk |\n"
        self.assertTrue(any("#6" in x for x in ut.ekrem_listesi_sorunlari(s, eksik)))

    def test_listedeki_sure_satirdakiyle_ayni(self):
        s = belge(satir(5, "a", "Ekrem'e bağlı", EKREM))
        farkli = "| Sıra | UYUM | İş | Tahmini süre |\n|---|---|---|---|\n| 1 | #5 | a | 30 dk |\n"
        self.assertTrue(any("süre" in x for x in ut.ekrem_listesi_sorunlari(s, farkli)))


class KaliciSinirCakismaTest(unittest.TestCase):
    ETKIN = {"docs/GOREV-7.md": "## 7. v3.3\n\n1. **Tempo işaretleri (UYUM #186).** Metronom işaretini oku.\n2. **Şarkı sözü.** Hece eşleme.\n"
                                "PR #186 değil, bu bir PR numarası.\n"}

    def test_numarayla_anilan_kalici_sinir_hata(self):
        s = belge(satir(186, "Nota üzerindeki işaretler okunur.", "kalıcı sınır"))
        self.assertTrue(any("#186" in x and "GOREV-7" in x for x in uk.kalici_sinir_cakismalari(s, self.ETKIN)))

    def test_konusu_ayni_maddeye_giren_kalici_sinir_hata(self):
        # Numara anılmasa da kural metnindeki iki ayırt edici sözcük aynı maddede geçiyor
        s = belge(satir(300, "Tempo işaretleri (♩ =, Andante) okunur.", "kalıcı sınır"))
        self.assertTrue(uk.kalici_sinir_cakismalari(s, {"docs/GOREV-7.md": self.ETKIN["docs/GOREV-7.md"].replace("UYUM #186", "")}))

    def test_kanitta_etkin_goreve_atif_hata(self):
        s = belge(satir(301, "Hoparlör yankısı silinir.", "kalıcı sınır", KANIT + " GOREV-7 A4 yeniden deneyecek."))
        self.assertTrue(any("kanıt" in x for x in uk.kalici_sinir_cakismalari(s, {"docs/GOREV-7.md": "başka konu"})))

    def test_ilgisiz_kalici_sinir_gecer(self):
        s = belge(satir(302, "iPhone'da donanım titreşimi ölçülür.", "kalıcı sınır"))
        self.assertEqual(uk.kalici_sinir_cakismalari(s, self.ETKIN), [])

    def test_pr_numarasi_atif_sayilmaz(self):
        s = belge(satir(11, "Bambaşka bir kural metni.", "kalıcı sınır"))
        self.assertEqual(uk.kalici_sinir_cakismalari(s, {"docs/GOREV-7.md": "Çıkış: main = v3.0 (PR #11)."}), [])

    def test_gercek_belgede_cakisma_yok(self):
        uyum = open(os.path.join(KOK, "docs", "UYUM.md"), encoding="utf-8").read()
        self.assertEqual(uk.kalici_sinir_cakismalari(uyum, uk.etkin_gorev_belgeleri()), [])
        self.assertEqual(ut.sorunlar(uyum), [])
        ekrem = open(os.path.join(KOK, "docs", "EKREM-YAPILACAKLAR.md"), encoding="utf-8").read()
        self.assertEqual(ut.ekrem_listesi_sorunlari(uyum, ekrem), [])


if __name__ == "__main__":
    unittest.main()
