package com.notauyumu.studio

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.MeasureResult
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Score
import com.notauyumu.core.ZamanliSes
import com.notauyumu.core.hata.HataAnalizi
import com.notauyumu.core.hata.HataBilgisi
import com.notauyumu.core.hata.HataPaketi
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.HATA_DUGMESI
import com.notauyumu.studio.ui.HATA_HAZIRLA
import com.notauyumu.studio.ui.HATA_KAYIT_KUTUSU
import com.notauyumu.studio.ui.HATA_SORUN
import com.notauyumu.core.hata.HataSorunu
import com.notauyumu.studio.ui.KoristDurumu
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.ResultContent
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.zip.ZipFile

/** EK3 X0: "Bu sonuç yanlış" düğmesinin görünürlüğü ve hata paketinin içeriği (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class HataPaketiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private val rapor = PerformanceReport("Bas", 0.75, emptyList(), listOf(MeasureResult(1, "1", 0.75)), tendencyCents = null, voicedRatio = 1.0)

    private fun ciz(gorunur: Boolean, sonuc: (String, Boolean, String?) -> Unit = { _, _, _ -> }) {
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {},
                    hataGorunur = gorunur, onHataPaketi = sonuc)
            }
        }
    }

    @Test
    fun gorunurlukKurali() {
        // V1: düğme herkese görünür (korist modu, geliştirici yardımı kapalı da)
        assertTrue(KoristDurumu.hataDugmesiGorunur(hazirlayan = false, gelistiriciYardimi = false))
        assertTrue(KoristDurumu.hataDugmesiGorunur(hazirlayan = true, gelistiriciYardimi = false))
        assertTrue(KoristDurumu.hataDugmesiGorunur(hazirlayan = false, gelistiriciYardimi = true))
        val k = KoristDurumu(app)
        assertTrue("varsayılan: korist modu, geliştirici yardımı kapalı", k.hataDugmesiGorunur)
        k.gelistiriciYardimiAyarla(true)
        assertTrue(KoristDurumu(app).gelistiriciYardimi) // kalıcı
        assertTrue(k.hataDugmesiGorunur)
        k.gelistiriciYardimiAyarla(false); k.hazirlayanAyarla(true)
        assertTrue(k.hataDugmesiGorunur)
    }

    @Test
    fun dugmeYalnizGorunurkenVar() {
        ciz(false)
        rule.onNodeWithTag(HATA_DUGMESI).assertDoesNotExist()
    }

    @Test
    fun pencereKayitVarsayilanKapali() {
        var gelen: Pair<String, Boolean>? = null
        var gelenSorun: String? = "ilk"
        ciz(true) { n, k, s -> gelen = n to k; gelenSorun = s }
        rule.onNodeWithTag(HATA_DUGMESI).assertExists().performScrollTo().performClick()
        pencereAcilsin()
        rule.onNodeWithTag(HATA_HAZIRLA).performClick()
        // Pencere (AlertDialog) ayrı bir pencerede; Robolectric'te tıklama ana döngü boşalınca işlenir
        rule.waitForIdle(); bekle("pencere geri çağrısı") { gelen != null }
        assertEquals("" to false, gelen)
        assertEquals("sorun seçilmediyse null", null, gelenSorun)
        // İşaretlenirse onay true gelir
        gelen = null
        rule.onNodeWithTag(HATA_DUGMESI).performScrollTo().performClick()
        pencereAcilsin()
        // V1'de sorun satırları eklendi, pencere kayar: her satır tıklanmadan önce görünür yere kaydırılır
        rule.onNodeWithTag(HATA_SORUN + HataSorunu.DOGRU_KIRMIZI).performScrollTo().performClick()
        rule.onNodeWithTag(HATA_KAYIT_KUTUSU).performScrollTo().performClick()
        rule.onNodeWithTag(HATA_HAZIRLA).performClick()
        rule.waitForIdle(); bekle("pencere geri çağrısı (kayıt işaretli)") { gelen != null }
        assertEquals("" to true, gelen)
        assertEquals(HataSorunu.DOGRU_KIRMIZI, gelenSorun)
    }

    /** AlertDialog ayrı pencerede açılır; açılmasını bekler. Düğme sonuç ekranının altında: tıklamadan önce kaydırılır. */
    private fun pencereAcilsin() {
        rule.waitForIdle()
        bekle("pencere açılır") { runCatching { rule.onNodeWithTag(HATA_HAZIRLA).assertExists() }.isSuccess }
    }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    @Test
    fun paketIcerigiOnaysizKayitYok() {
        val vm = AppViewModel(app)
        vm.korist.gelistiriciYardimiAyarla(true)
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("örnek eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
        OrnekVeri.sonucGoster(vm)
        bekle("sonuç") { vm.screen == Screen.Result }
        val r = vm.report!!
        // Oturumun sesi (cihazda hedefli söylemede PracticeEngine.sesKaydi): 1 sn, 22,05 kHz
        vm.hataSesi = ZamanliSes(22050).apply { ekle(FloatArray(22050) { kotlin.math.sin(it * 0.06).toFloat() * 0.3f }, 1.0) }

        val onaysiz = vm.hataPaketiKur("arkada TV vardı", kayitEkle = false, simdi = java.util.Date(0))!!
        assertTrue(onaysiz.name.matches(Regex("""nota-uyumu-hata-\d{8}-\d{6}\.zip""")))
        ZipFile(onaysiz).use { z ->
            assertEquals(setOf("hata.json", "analiz.json"), z.entries().toList().map { it.name }.toSet())
            val b = HataBilgisi.oku(z.getInputStream(z.getEntry("hata.json")).readBytes().decodeToString())
            assertEquals("android", b.platform)
            assertEquals(vm.piece!!.entry.id, b.eserId)
            assertEquals(vm.lineId, b.lineId)
            assertEquals("arkada TV vardı", b.not)
            assertFalse(b.hamKayitVar); assertFalse(b.onay)
            assertEquals("kulaklik", b.ayarlar["yol"])
            assertNotNull(b.ayarlar["tempoYuzde"]); assertNotNull(b.ayarlar["gecikmeMs"])
            val a = HataAnalizi.oku(z.getInputStream(z.getEntry("analiz.json")).readBytes().decodeToString())
            assertEquals(r.notes.size, a.notalar.size)
            assertEquals(r.overall, a.genel, 1e-6)
            assertTrue("kare kare perde", a.kareler.size > 50)
        }

        val onayli = vm.hataPaketiKur("", kayitEkle = true, sorun = HataSorunu.GRI)!!
        ZipFile(onayli).use { z ->
            assertNotNull(z.getEntry("kayit.wav"))
            val b = HataBilgisi.oku(z.getInputStream(z.getEntry("hata.json")).readBytes().decodeToString())
            assertEquals(HataSorunu.GRI, b.sorun)
            assertTrue(b.hamKayitVar); assertTrue(b.onay)
            val (pcm, hiz) = HataPaketi.wavOku(z.getInputStream(z.getEntry("kayit.wav")).readBytes())
            assertEquals(22050, hiz); assertEquals(22050, pcm.size)
        }
        // Eski paket silinir (ses içerebilir); yalnız sonuncusu kalır
        assertEquals(1, onayli.parentFile!!.listFiles { f -> f.name.startsWith("nota-uyumu-hata-") }!!.size)

        // Paylaşım isteği zip olarak açılır
        vm.hataPaketiPaylas("", kayitEkle = false, sorun = null)
        bekle("paylaşım") { vm.share != null }
        assertEquals("application/zip", vm.share!!.mime)
        assertTrue(vm.share!!.file.name.endsWith(".zip"))
    }
}
