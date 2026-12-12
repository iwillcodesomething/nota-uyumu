package com.notauyumu.studio

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.Deneme
import com.notauyumu.core.MeasureResult
import com.notauyumu.core.Note
import com.notauyumu.core.NoteResult
import com.notauyumu.core.OlcuPuani
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Score
import com.notauyumu.studio.ui.CALISMA_PLANI
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.ResultContent
import com.notauyumu.studio.ui.ONCE_DINLE
import com.notauyumu.studio.ui.ZOR_YER_IPUCU
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertTextEquals
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** K-091–K-093 (v7 pedagoji): sonuç ekranındaki çalışma planı, tempo basamağı ve zor yer ipucu (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class CalismaPlaniEkraniTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val rapor = PerformanceReport(
        "Bas", 0.75, emptyList(),
        listOf(MeasureResult(1, "1", 0.92), MeasureResult(2, "2", 0.90), MeasureResult(3, "3", 0.30)),
        tendencyCents = null, voicedRatio = 1.0,
    )

    private fun deneme(t: Long, ucuncu: Double) = Deneme(t, 0.7, listOf(OlcuPuani(1, "1", 0.92), OlcuPuani(2, "2", 0.9), OlcuPuani(3, "3", ucuncu)))

    private fun ciz(gecmis: List<Deneme>, tempo: Int = 100, dinle: (IntRange, Int?) -> Unit = { _, _ -> }, secilen: (IntRange, Int?) -> Unit = { _, _ -> }) {
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {},
                    gecmis = gecmis, simdiMs = 10_000L, tempoYuzde = tempo, onCalismaPlani = secilen, onCalismaPlaniDinle = dinle)
            }
        }
        rule.mainClock.advanceTimeBy(2000)
    }

    @Test
    fun israrliZayifOlcuYavasTempoylaAcilir() {
        var aralik: IntRange? = null; var tempo: Int? = null
        ciz(listOf(deneme(1_000, 0.3), deneme(2_000, 0.4), deneme(3_000, 0.3)), 100) { r, t -> aralik = r; tempo = t }
        rule.onAllNodesWithTag(CALISMA_PLANI).assertCountEquals(1)
        rule.onNodeWithText("3. ölçü, tempo %70").performScrollTo().performClick()
        assertEquals(3..3, aralik)
        assertEquals(70, tempo)
    }

    @Test
    fun ikiDenemedePlanYok() {
        ciz(listOf(deneme(1_000, 0.3), deneme(2_000, 0.3)))
        rule.onAllNodesWithTag(CALISMA_PLANI).assertCountEquals(0)
    }

    @Test
    fun yavasTempodaTemizIkiDenemeBasamakDugmesi() {
        fun temiz(t: Long) = Deneme(t, 0.95, listOf(OlcuPuani(2, "2", 0.9), OlcuPuani(3, "3", 0.92)), tempo = 70)
        var aralik: IntRange? = null; var tempo: Int? = null
        ciz(listOf(deneme(1_000, 0.3), temiz(2_000), temiz(3_000)), 70) { r, t -> aralik = r; tempo = t }
        rule.onNodeWithText("Tempo %80 ile çalış").performScrollTo().performClick()
        assertEquals(2..3, aralik)
        assertEquals(80, tempo)
    }

    @Test
    fun zorYerinPesIpucuGorunur() {
        val notalar = (1..3).map { NoteResult(Note(60, it.toDouble(), 1.0, 3, null, it), 0.2, -40.0, 1.0, medyanSapma = -40.0) }
        val r = rapor.copy(notes = notalar)
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(r, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {})
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithTag(ZOR_YER_IPUCU).performScrollTo().assertTextEquals("3. ölçü: notaların çoğu pes kaldı (ortanca 40 cent).")
    }

    @Test
    fun cokZayifDongudeOnceDinleDugmesi() {
        // K-105: ortalama %33 -> "Önce dinle" görünür, döngü ve önerilen tempoyla dinletir
        var aralik: IntRange? = null; var tempo: Int? = null
        ciz(listOf(deneme(1_000, 0.3), deneme(2_000, 0.4), deneme(3_000, 0.3)), 100, dinle = { r, t -> aralik = r; tempo = t })
        rule.onNodeWithTag(ONCE_DINLE).performScrollTo().performClick()
        assertEquals(3..3, aralik)
        assertEquals(70, tempo)
    }

    @Test
    fun ortaZayifliktaOnceDinleYok() {
        ciz(listOf(deneme(1_000, 0.7), deneme(2_000, 0.72), deneme(3_000, 0.7)))
        rule.onAllNodesWithTag(ONCE_DINLE).assertCountEquals(0)
    }

    @Test
    fun zorYerinAtlamaIpucuGorunur() {
        // K-104: 60 -> 67 -> 60 -> 72, atlamaların vardığı notalar karışık yöne sapıyor
        val m = listOf(60 to 5.0, 67 to 60.0, 60 to -55.0, 72 to -70.0)
        val notalar = m.mapIndexed { i, (midi, c) -> NoteResult(Note(midi, i.toDouble(), 1.0, 3, null, i), 0.2, c, 1.0, medyanSapma = c) }
        val r = rapor.copy(notes = notalar)
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(r, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {})
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithTag(ZOR_YER_IPUCU).performScrollTo().assertTextEquals(
            "3. ölçü: sapan notaların çoğu geniş bir atlamadan sonra geliyor (en genişi oktav). Atlamanın iki notasını önce ayrı ayrı, yavaşça söylemek önerilir.")
    }
}
