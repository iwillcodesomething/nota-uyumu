package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.kontrol.BolumOlcusu
import com.notauyumu.core.kontrol.GecmisNoktasi
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolGecmisi
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.data.KontrolDeposu
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KONTROL_DENEYSEL_ETIKET
import com.notauyumu.studio.ui.KONTROL_HEDEF
import com.notauyumu.studio.ui.KONTROL_MENU
import com.notauyumu.studio.ui.KontrolSonucScreen
import com.notauyumu.studio.ui.KONTROL_ONCE_SONRA
import com.notauyumu.studio.ui.KONTROL_ZAMAN
import com.notauyumu.studio.ui.KontrolDurumu
import com.notauyumu.studio.ui.KontrolMetni
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.HedefKarti
import com.notauyumu.studio.ui.OnceSonraKarti
import com.notauyumu.studio.ui.Screen
import com.notauyumu.studio.ui.ZamanKarti
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v5 F5: "Bu bölümü çalış", tekrar kontrol, aynı eser için geçmiş (önce/sonra, zaman çizgisi), kitaplık rozeti ve eser
 * sayfasından "Kaydımı kontrol et". Sahte motor ([com.notauyumu.core.kontrol.OrnekKontrol]) ve ağır iş altyapısıyla (Robolectric).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class KontrolTekrarTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val eklenen = ArrayList<String>()

    @Before fun hazirla() {
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
        app.getSharedPreferences("kontrol", 0).edit().clear().apply()
        KontrolMotorlari.coz = { _, _ -> FloatArray(22050 * 6) { 0.1f } to 22050 }
        // ürün motoru gerçek analiz; bu akış testleri sabit sesle arayüzü sınar, belirlenimci sahte motoru kullanır
        KontrolMotorlari.motor = KontrolMotorlari.sahte
    }

    @After fun temizle() {
        KontrolMotorlari.coz = null; KontrolMotorlari.motor = null
        val lib = Library(app)
        eklenen.forEach { runCatching { lib.delete(it) } }
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
    }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(800) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    private fun eserAc(vm: AppViewModel): String {
        fun nota(adim: String) = "<note><pitch><step>$adim</step><octave>4</octave></pitch><duration>1</duration><type>quarter</type></note>"
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        val olculer = (1..20).joinToString("") { i -> "<measure number=\"$i\">${if (i == 1) bas else ""}${listOf("C", "D", "E", "F").joinToString("") { nota(it) }}</measure>" }
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Tekrar denemesi</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
        vm.import(Uri.fromFile(File(app.cacheDir, "kontrol-tekrar.musicxml").apply { writeText(xml) }))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        return vm.piece!!.entry.id.also { eklenen += it }
    }

    private fun ses(vm: AppViewModel): File = vm.kontrol.depo.gelenDosya("wav").apply { writeBytes(ByteArray(2048) { (it % 7).toByte() }) }

    /** Eser ve parti sorularıyla bir kontrol; sonuç ekranına kadar bekler. */
    private fun kontrolEt(vm: AppViewModel, eserId: String, onceki: Int): KontrolDurumu.Acik {
        vm.kontrol.gelenHazir(ses(vm))
        if (vm.kontrol.asama == KontrolDurumu.Asama.ONAY) vm.kontrol.onayla()
        vm.kontrol.eserSecildi(vm.entries.first { it.id == eserId })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        bekle("sonuç $onceki") { vm.kontrol.depo.liste().size == onceki + 1 && vm.kontrol.acik?.kayit?.id == vm.kontrol.depo.liste().first().id }
        return vm.kontrol.acik!!
    }

    @Test fun ikinciKontrolOncekiyleKarsilastirilirVeGecmisZamanCizgisindeGorunur() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val a1 = kontrolEt(vm, id, 0)
        assertNull("ilk kontrolün önceki kaydı yok", a1.onceki)
        assertEquals(1, a1.zaman.size)
        Thread.sleep(5)
        val a2 = kontrolEt(vm, id, 1)
        val o = a2.onceki
        assertNotNull("ikinci kontrol bir öncekiyle yan yana", o)
        assertEquals(KontrolGecmisi.kapsam(a2.kayit.sonuc), o!!.aralik)
        assertEquals(2, a2.zaman.size)
        assertTrue("zaman çizgisi eskiden yeniye", a2.zaman[0].tarih <= a2.zaman[1].tarih)
        assertEquals("yeni kontrol çizginin sonunda", a2.kayit.id, a2.zaman.last().id)
        // R-3: gri oranı doğru oranından ayrı, hücrede iki ayrı satır
        val hucre = KontrolMetni.hucre(app, o.simdi)
        assertEquals(3, hucre.size)
        assertTrue(hucre[0].endsWith("doğru") || hucre[0] == "doğru oranı hesaplanamadı")
        assertTrue(hucre[1].endsWith("değerlendirilemedi"))
    }

    @Test fun bolumuCalisHataliOlculerleEserSayfasiniAcarVeYenidenKontrolHedefKurar() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val a = kontrolEt(vm, id, 0)
        val aralik = vm.kontrol.calisAraligi(a)
        assertNotNull("sahte motor hata üretir", aralik)
        assertEquals(KontrolGecmisi.enHataliAralik(a.kayit.sonuc), aralik)
        // çoklu seçim: işaretlenen satırların aralığı
        val hataSatiri = a.satirlar.first { it.hata != null }
        vm.kontrol.secimDegistir(hataSatiri)
        val h = hataSatiri.hata!!
        assertEquals(h.olcuBas..h.olcuSon, vm.kontrol.calisAraligi(a))
        vm.kontrol.secimDegistir(hataSatiri)
        assertEquals("işaret kalkınca öntanım", aralik, vm.kontrol.calisAraligi(a))
        // gri satır işaretlenmez
        a.satirlar.firstOrNull { it.gri }?.let { vm.kontrol.secimDegistir(it); assertTrue(vm.kontrol.secim.isEmpty()) }

        vm.kontrol.bolumuCalis(a, aralik!!)
        bekle("eser sayfası ve aralık") { vm.screen == Screen.Piece && vm.kontrol.calisilan != null && vm.range == aralik }
        assertEquals(id, vm.piece!!.entry.id)
        assertEquals(a.kayit.sonuc.parti, vm.lineId)
        assertEquals(aralik, vm.kontrol.calisilan!!.bolum)

        // "Bu bölümü yeniden kontrol et": Kontrol sekmesi, eser ve parti seçili; sorulmadan analiz
        vm.kontrol.calisilaniYenidenKontrol()
        assertEquals(Screen.Kontrol, vm.screen)
        assertNull(vm.kontrol.calisilan)
        assertEquals(aralik, vm.kontrol.hedef!!.bolum)
        Thread.sleep(5)
        vm.kontrol.gelenHazir(ses(vm))
        assertEquals("eser ve parti sorulmaz", KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        bekle("yeni sonuç") { vm.kontrol.depo.liste().size == 2 && vm.kontrol.acik?.kayit?.id == vm.kontrol.depo.liste().first().id }
        val yeni = vm.kontrol.acik!!
        assertNull("hedef iş bitince temizlenir", vm.kontrol.hedef)
        assertTrue(yeni.kayit.sonuc.yer is YerSonucu.Bulundu)
        assertNotNull(yeni.onceki)
        assertEquals(2, yeni.zaman.size)
    }

    @Test fun eserSayfasindanKaydimiKontrolEtHedefKurarMikrofonuAcmaz() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val e = vm.entries.first { it.id == id }
        vm.kontrol.hedefeGit(e, vm.lineId!!, "Alto", null)
        assertEquals(Screen.Kontrol, vm.screen)
        assertNotNull(vm.kontrol.hedef)
        assertEquals(false, vm.kontrol.kaydediyor) // R-4: kullanıcı başlatana kadar mikrofon kapalı
        vm.kontrol.gelenHazir(ses(vm))
        assertEquals("ilk kez yalnız ses onayı", KontrolDurumu.Asama.ONAY, vm.kontrol.asama)
        vm.kontrol.onayla()
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        bekle("sonuç") { vm.kontrol.acik != null }
        assertEquals(id, vm.kontrol.acik!!.kayit.eserId)
        // vazgeç
        vm.kontrol.hedefeGit(e, vm.lineId!!, "Alto", null)
        vm.kontrol.hedefiBirak()
        assertNull(vm.kontrol.hedef)
    }

    @Test fun kitapliktaSonKontrolRozeti() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        assertTrue("kontrol yokken rozet yok", vm.kontrol.sonKontroller().isEmpty())
        val a = kontrolEt(vm, id, 0)
        val son = vm.kontrol.sonKontroller()[id]
        assertNotNull(son)
        assertEquals(a.kayit.id, son!!.id)
        val metin = KontrolMetni.rozet(app, son.sonuc, son.tarih)
        assertTrue(metin, metin.startsWith("Son kontrol: "))
        assertTrue(metin, metin.contains("doğru"))
    }

    @Test fun rozetPuanYoksaYalnizTarihYazarGriyiHataSaymaz() {
        val yalnizGri = KontrolSonucu("e", "A", KaynakTuru.NOTA, YerSonucu.Bulundu(1, 1, 0.0),
            listOf(KontrolNotasi(0, 1, 60, null, null, NotaDurumu.DEGERLENDIRILEMEDI)), emptyList(), null)
        val m = KontrolMetni.rozet(app, yalnizGri, 0L)
        assertTrue(m, m.startsWith("Son kontrol: ") && !m.contains("doğru"))
        val eslikli = KontrolSonucu("e", "A", KaynakTuru.NOTA, YerSonucu.Bulundu(1, 1, 0.0),
            listOf(KontrolNotasi(0, 1, 60, 0.0, 1.0, NotaDurumu.DOGRU)), emptyList(), GenelTon(0.0, 0.0), eslikNedeniyleGuvenilmez = true)
        assertTrue(!KontrolMetni.rozet(app, eslikli, 0L).contains("doğru"))
    }

    @Test fun onceSonraZamanVeHedefKartlariGorunur() {
        val once = BolumOlcusu(dogru = 2, hatali = 2, gri = 1, hataSayisi = 2)
        val simdi = BolumOlcusu(dogru = 4, hatali = 0, gri = 1, hataSayisi = 0)
        val sonuc = KontrolSonucu("e", "A", KaynakTuru.NOTA, YerSonucu.Bulundu(1, 4, 0.0), emptyList(), emptyList(), null)
        val acik = KontrolDurumu.Acik(
            KontrolDeposu.Kayit("k2", "e", File("x"), sonuc, "Deneme", 2L), "Alto", null, emptyList(), KontrolMetni.ozet(app, sonuc),
            onceki = KontrolDurumu.Onceki(1L, 1..4, once, simdi),
            zaman = listOf(GecmisNoktasi("k1", 1L, 1, 4, once), GecmisNoktasi("k2", 2L, 1, 4, simdi), GecmisNoktasi("k3", 3L, 1, 4, BolumOlcusu(0, 0, 3, 0))),
        )
        rule.setContent {
            NotaUyumuTheme {
                androidx.compose.foundation.layout.Column {
                    OnceSonraKarti(acik, acik.onceki!!)
                    ZamanKarti(acik)
                    HedefKarti(KontrolDurumu.Hedef(com.notauyumu.studio.data.PieceEntry("e", "Eser", "", listOf("Alto"), 1, false), "A", "Alto", 3..5), onVazgec = {})
                }
            }
        }
        rule.onNodeWithTag(KONTROL_ONCE_SONRA).assertIsDisplayed()
        rule.onNodeWithText("%50 doğru").assertIsDisplayed()
        rule.onNodeWithText("%100 doğru").assertIsDisplayed()
        rule.onNodeWithText("2 hata").assertIsDisplayed()
        rule.onNodeWithTag(KONTROL_ZAMAN).assertIsDisplayed()
        // yalnız gri kontrol: "hesaplanamadı", sıfır doğru yazılmaz (R-3)
        rule.onNodeWithText("ölçü 1–4: doğru oranı hesaplanamadı, %100 değerlendirilemedi", substring = true).assertExists()
        rule.onNodeWithTag(KONTROL_HEDEF).assertIsDisplayed()
        rule.onNodeWithText("Hazır: Eser, Alto partisi").assertIsDisplayed()
    }

    /**
     * K-081 (eski calinanSecimiSecenekleri yerine): "Kaydı alırken hangi kaydı çaldın?" sayfası kaldırıldı. Eski tercih açık
     * olsa da Kontrol ekranında parti seçilince bu soru görünmez, seçenekleri yoktur; analiz doğrudan başlar.
     */
    @Test fun calinanKayitSorusuGorunmez() {
        app.getSharedPreferences("kontrol", 0).edit().putBoolean("deneysel_refustu", true).commit()
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        rule.setContent { NotaUyumuTheme { com.notauyumu.studio.ui.KontrolScreen(vm) } }
        vm.kontrol.gelenHazir(ses(vm))
        if (vm.kontrol.asama == KontrolDurumu.Asama.ONAY) vm.kontrol.onayla()
        vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        rule.waitForIdle()
        rule.onNodeWithText("Kaydı alırken hangi kaydı çaldın?").assertDoesNotExist()
        rule.onNodeWithTag("kontrol-calinan-eser").assertDoesNotExist()
        rule.onNodeWithTag("kontrol-calinan-dosya").assertDoesNotExist()
        rule.onNodeWithTag("kontrol-calinan-yok").assertDoesNotExist()
        bekle("analiz bitti") { vm.kontrol.depo.liste().size == 1 }
        assertTrue("sonuç deneysel değil", !vm.kontrol.depo.liste().single().deneysel)
    }

    /**
     * K-081 (eski deneyselAnahtarVeSonucEtiketi yerine): Kontrol ekranında "Deneysel: referans üstüne kayıt" anahtarı ve
     * "Kontrol ayarları" başlığı yok; kapsam notu var. Eski "deneysel" işaretli kayıtlı sonuç açılınca "Deneysel – doğrulama
     * sürüyor" etiketi ve menüde "Bu sonuç yanlış" görünür; yeni kontrolün sonucunda etiket yok.
     */
    @Test fun deneyselAnahtarYokEskiDeneyselSonucEtiketiyleAcilir() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        var sonucEkrani by androidx.compose.runtime.mutableStateOf(false)
        rule.setContent { NotaUyumuTheme { if (sonucEkrani) KontrolSonucScreen(vm) else com.notauyumu.studio.ui.KontrolScreen(vm) } }
        rule.onNodeWithText("Deneysel: referans üstüne kayıt").assertDoesNotExist()
        rule.onNodeWithTag("kontrol-deneysel-anahtar").assertDoesNotExist()
        rule.onNodeWithText("Kontrol ayarları").assertDoesNotExist()
        rule.onNodeWithTag(com.notauyumu.studio.ui.KONTROL_KAPSAM_NOTU).assertExists()
        // eski (K-076 döneminden) deneysel işaretli kayıt
        val parti = vm.piece!!.score.lines.first().id
        val eskiSonuc = KontrolSonucu(id, parti, KaynakTuru.NOTA, YerSonucu.Bulundu(1, 1, 0.0),
            listOf(KontrolNotasi(0, 1, 60, 0.0, 1.0, NotaDurumu.DOGRU)), emptyList(), GenelTon(0.0, 0.0))
        val eski = vm.kontrol.depo.kaydet(id, "Eski deneysel", eskiSonuc, null, simdi = 1L, deneysel = true)
        vm.kontrol.gecmisiYenile()
        bekle("geçmişte") { vm.kontrol.gecmis.any { it.id == eski.id } }
        vm.kontrol.ac(vm.kontrol.depo.liste().single { it.id == eski.id })
        bekle("eski sonuç açılır") { vm.kontrol.acik?.kayit?.id == eski.id }
        sonucEkrani = true
        rule.waitForIdle()
        rule.onNodeWithTag(KONTROL_DENEYSEL_ETIKET).assertIsDisplayed()
        rule.onNodeWithText("Deneysel – doğrulama sürüyor").assertIsDisplayed()
        rule.onNodeWithTag(KONTROL_MENU).performClick()
        rule.onNodeWithText("Bu sonuç yanlış").assertIsDisplayed()
        // yeni kontrol: etiket yok
        Thread.sleep(5)
        kontrolEt(vm, id, 1)
        rule.waitForIdle()
        assertTrue(!vm.kontrol.acik!!.kayit.deneysel)
        rule.onNodeWithTag(KONTROL_DENEYSEL_ETIKET).assertDoesNotExist()
    }
}
