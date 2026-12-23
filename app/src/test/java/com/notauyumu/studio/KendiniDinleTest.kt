package com.notauyumu.studio

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.MeasureResult
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Score
import com.notauyumu.studio.ui.KENDINI_DINLE
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.ResultContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** V10: sonuç ekranında "Söyleyişini dinle" yalnız ses varken görünür; çalarken "Dinlemeyi durdur" yazar (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KendiniDinleTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val rapor = PerformanceReport("Bas", 0.75, emptyList(), listOf(MeasureResult(1, "1", 0.8)), tendencyCents = null, voicedRatio = 1.0)

    private fun ciz(sesVar: Boolean, caliyor: Boolean, tik: () -> Unit = {}) {
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {},
                    kendiSesiVar = sesVar, kendiniDinliyor = caliyor, onKendiniDinle = tik)
            }
        }
        rule.mainClock.advanceTimeBy(2000)
    }

    @Test fun sesYoksaDugmeYok() {
        ciz(sesVar = false, caliyor = false)
        rule.onNodeWithTag(KENDINI_DINLE).assertDoesNotExist()
    }

    @Test fun sesVarsaDugmeVeTiklama() {
        var n = 0
        ciz(sesVar = true, caliyor = false) { n++ }
        rule.onNodeWithTag(KENDINI_DINLE).performScrollTo().assertTextEquals("Söyleyişini dinle").performClick()
        assertEquals(1, n)
    }

    @Test fun calarkenDurdurYazar() {
        ciz(sesVar = true, caliyor = true)
        rule.onNodeWithTag(KENDINI_DINLE).performScrollTo().assertTextEquals("Dinlemeyi durdur")
    }
}
