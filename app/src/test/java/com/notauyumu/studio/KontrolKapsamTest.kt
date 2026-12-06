package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.GriNeden
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolHatasi
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KONTROL_CALIS
import com.notauyumu.studio.ui.KONTROL_DOSYADAN
import com.notauyumu.studio.ui.KONTROL_ESLIK_ILETI
import com.notauyumu.studio.ui.KONTROL_KAPSAM_NOTU
import com.notauyumu.studio.ui.KONTROL_OZET
import com.notauyumu.studio.ui.KONTROL_PORTE
import com.notauyumu.studio.ui.KONTROL_SATIR
import com.notauyumu.studio.ui.KontrolScreen
import com.notauyumu.studio.ui.KontrolSonucScreen
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assert.assertEquals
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
 * K-081: Kontrol yalnız koristin kendi sesinin olduğu kayıtlar içindir. Kontrol ekranında kayıt seçmeden önce kapsam notu
 * görünür; eşlik kapısı kayıtta eşlik algılarsa sonuç ekranında puan, renkli nota ve ölçü ölçü liste yerine ne olduğunu ve
 * ne yapılacağını söyleyen ileti görünür (R-3). Kapının koşulu değişmez; yalnız gösterim.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class KontrolKapsamTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val eklenen = ArrayList<String>()

    private val not = "Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek kaydet; " +
        "hoparlörden çalan eşlik ya da başka sesler varsa sonuç verilemez."
    private val ileti = "Bu kayıtta eşlik ya da başka sesler duyuluyor; sonuç verilemez. Kontrol yalnız kendi sesinin olduğu " +
        "kayıtlarda çalışır. Referansı kulaklıktan dinleyerek yeniden kaydet."

    @Before fun hazirla() {
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
        app.getSharedPreferences("kontrol", 0).edit().clear().apply()
        KontrolMotorlari.coz = { _, _ -> FloatArray(22050 * 6) { 0.1f } to 22050 }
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
        val olculer = (1..4).joinToString("") { i -> "<measure number=\"$i\">${if (i == 1) bas else ""}${listOf("C", "D", "E", "F").joinToString("") { nota(it) }}</measure>" }
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Kapsam denemesi</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
        vm.import(Uri.fromFile(File(app.cacheDir, "kontrol-kapsam.musicxml").apply { writeText(xml) }))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        return vm.piece!!.entry.id.also { eklenen += it }
    }

    /** Kapsam notu Kontrol ekranında, kayıt seçme düğmelerinin üstünde, ekran okuyucunun okuyacağı metinle görünür. */
    @Test fun kapsamNotuKayitSecmedenOnceGorunur() {
        val vm = AppViewModel(app)
        rule.setContent { NotaUyumuTheme { KontrolScreen(vm) } }
        rule.onNodeWithTag(KONTROL_KAPSAM_NOTU).assertIsDisplayed()
        rule.onNodeWithText(not).assertIsDisplayed()
        val notAlt = rule.onNodeWithTag(KONTROL_KAPSAM_NOTU).getUnclippedBoundsInRoot().bottom
        val dugmeUst = rule.onNodeWithTag(KONTROL_DOSYADAN).getUnclippedBoundsInRoot().top
        assertTrue("not, 'Dosyadan seç'ten önce: $notAlt <= $dugmeUst", notAlt <= dugmeUst)
        assertEquals(not, app.getString(R.string.kontrol_kapsam_notu))
    }

    /**
     * Eşlikli sonuç (kapı `eslikNedeniyleGuvenilmez` dedi): ileti görünür; puan, "güvenilir değil" damgası, porte (renkli
     * nota), ölçü ölçü satırlar ve "Bu bölümü çalış" yok. Sonuçta doğru ve hatalı notalar olsa da hiçbiri renkli çizilmez.
     */
    @Test fun eslikliSonuctaIletiGorunurRenkliNotaYok() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        val parti = vm.piece!!.score.lines.first().id
        val s = KontrolSonucu(
            id, parti, KaynakTuru.NOTA, YerSonucu.Bulundu(1, 2, 0.0),
            listOf(
                KontrolNotasi(0, 1, 60, 0.0, 0.5, NotaDurumu.DOGRU, 4.0),
                KontrolNotasi(1, 1, 62, 0.5, 1.0, NotaDurumu.HATALI, -100.0),
                KontrolNotasi(2, 2, 64, null, null, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.ESLIK),
            ),
            listOf(KontrolHatasi(HataTuru.PERDE, 1, 1, listOf(1), -1, -100.0, null, 0.5, 1.0)),
            GenelTon(-15.0, 0.0), eslikNedeniyleGuvenilmez = true,
        )
        val k = vm.kontrol.depo.kaydet(id, "Eşlikli", s, null)
        vm.kontrol.ac(k)
        bekle("sonuç açılır") { vm.kontrol.acik?.kayit?.id == k.id }
        rule.setContent { NotaUyumuTheme { KontrolSonucScreen(vm) } }
        rule.onNodeWithTag(KONTROL_OZET).assertIsDisplayed()
        rule.onNodeWithTag(KONTROL_ESLIK_ILETI).assertIsDisplayed()
        rule.onNodeWithText(ileti).assertIsDisplayed()
        rule.onNodeWithText("Eşlik nedeniyle sonuç güvenilir değil").assertDoesNotExist()
        rule.onNodeWithText("doğru", substring = true).assertDoesNotExist()
        rule.onNodeWithTag(KONTROL_PORTE).assertDoesNotExist()
        rule.onNodeWithText("Yeşil doğru", substring = true).assertDoesNotExist()
        assertEquals("ölçü ölçü satır yok", 0, rule.onAllNodesWithTag(KONTROL_SATIR).fetchSemanticsNodes().size)
        rule.onNodeWithTag(KONTROL_CALIS).assertDoesNotExist()
    }
}
