package com.notauyumu.studio

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.MeasureResult
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.PuanRengi
import com.notauyumu.core.Score
import com.notauyumu.studio.ui.CSV_DUGMESI
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.OLCU_KUTUSU
import com.notauyumu.studio.ui.PUAN_GOSTERGESI
import com.notauyumu.studio.ui.Palette
import com.notauyumu.studio.ui.PuanRengiAnahtari
import com.notauyumu.studio.ui.ResultContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** G7 §4.2–4.3: sonuç ekranının renk kuralı ve rol (korist/hazırlayan) davranışı (Robolectric). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class SonucEkraniTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val rapor = PerformanceReport(
        "Bas", 0.75, emptyList(),
        listOf(MeasureResult(1, "1", 0.92), MeasureResult(2, "2", 0.75), MeasureResult(3, "3", 0.30)),
        tendencyCents = null, voicedRatio = 1.0,
    )

    private fun ciz(hazirlayan: Boolean) {
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {}, hazirlayan = hazirlayan)
            }
        }
        rule.mainClock.advanceTimeBy(2000)
    }

    @Test
    fun yuzdeYetmisBesteGostergeSariKahverengiDegil() {
        ciz(false)
        rule.onNodeWithTag(PUAN_GOSTERGESI).assert(SemanticsMatcher.expectValue(PuanRengiAnahtari, PuanRengi.SARI))
        // Çizilen yayın pikselleri: sarı token var, eski kahverengi (#9A5F06) yok
        val dosya = java.io.File("build/sonuc-ekrani-test/gosterge.png").apply { parentFile!!.mkdirs() }
        rule.onNodeWithTag(PUAN_GOSTERGESI).captureRoboImage(dosya.path)
        val img = android.graphics.BitmapFactory.decodeFile(dosya.path)
        val px = IntArray(img.width * img.height).also { img.getPixels(it, 0, img.width, 0, 0, img.width, img.height) }
        fun yakin(a: Int, b: Int) = abs((a shr 16 and 255) - (b shr 16 and 255)) + abs((a shr 8 and 255) - (b shr 8 and 255)) + abs((a and 255) - (b and 255)) < 24
        val sari = Palette.Sari.toArgb()
        val kahve = 0xFF9A5F06.toInt()
        assertTrue("göstergede sarı yok", px.count { yakin(it, sari) } > 200)
        assertEquals("göstergede kahverengi var", 0, px.count { yakin(it, kahve) })
    }

    @Test
    fun olcuKutulariYesilSariKirmizi() {
        ciz(false)
        val renkler = rule.onAllNodesWithTag(OLCU_KUTUSU).fetchSemanticsNodes().map { it.config[PuanRengiAnahtari] }
        assertEquals(listOf(PuanRengi.YESIL, PuanRengi.SARI, PuanRengi.KIRMIZI), renkler)
    }

    @Test
    fun koristModundaCsvYok() {
        ciz(false)
        rule.onNodeWithTag(CSV_DUGMESI).assertDoesNotExist()
    }

    @Test
    fun hazirlayanModundaCsvVar() {
        ciz(true)
        rule.onNodeWithTag(CSV_DUGMESI).assertExists()
    }
}
