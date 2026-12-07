package com.notauyumu.studio

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.Deneme
import com.notauyumu.core.MeasureResult
import com.notauyumu.core.OlcuPuani
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Score
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.GECMIS_GELISME
import com.notauyumu.studio.ui.GECMIS_GRAFIGI
import com.notauyumu.studio.ui.KAYIT_KALITESI_NOTU
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.RENK_ACIKLAMASI
import com.notauyumu.studio.ui.RenkAciklamasi
import com.notauyumu.studio.ui.ResultContent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Görev 7 §5.3 (renk açıklaması) ve §6.1 (ilerleme geçmişi) Android davranışı (Robolectric). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class CalismaEkraniV42Test {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val gun = 24L * 3600 * 1000

    @Before fun temizle() { app.getSharedPreferences("ipuclari", Context.MODE_PRIVATE).edit().clear().commit() }

    private val rapor = PerformanceReport("Bas", 0.9, emptyList(), listOf(MeasureResult(1, "1", 0.9), MeasureResult(2, "2", 0.95)), null, 1.0)

    @Test
    fun gecmisGrafigiVeEnCokGelisenOlcu() {
        val simdi = 100 * gun
        val gecmis = listOf(
            Deneme(simdi - 9 * gun, 0.55, listOf(OlcuPuani(1, "1", 0.8), OlcuPuani(2, "2", 0.3))),
            Deneme(simdi - 1 * gun, 0.7, listOf(OlcuPuani(1, "1", 0.85), OlcuPuani(2, "2", 0.6))),
            Deneme(simdi, 0.9, listOf(OlcuPuani(1, "1", 0.9), OlcuPuani(2, "2", 0.96))),
        )
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {}, gecmis = gecmis, simdiMs = simdi)
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithTag(GECMIS_GRAFIGI).assertIsDisplayed()
        rule.onNodeWithContentDescription("Son 3 denemenin genel sonucu, eskiden yeniye: %55, %70, %90.").assertExists()
        // Ölçü 2: geçen hafta %30, bu hafta (60 + 96) / 2 = %78
        rule.onNodeWithTag(GECMIS_GELISME).assertIsDisplayed()
        rule.onNodeWithText("Geçen haftaya göre en çok gelişen ölçü 2: yüzde 30 iken şimdi yüzde 78.").assertExists()
    }

    @Test
    fun tekDenemedeGrafikYok() {
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {},
                    gecmis = listOf(Deneme(1L, 0.9, emptyList())), simdiMs = 1L)
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithTag(GECMIS_GRAFIGI).assertDoesNotExist()
        rule.onNodeWithTag(GECMIS_GELISME).assertDoesNotExist()
    }

    @Test
    fun kayitKalitesiNotuKoristeGorunur() {
        rule.setContent {
            NotaUyumuTheme {
                ResultContent(rapor, Score("Deneme", null, emptyList(), emptyList(), 72.0), newRecord = false, toleransCent = 25.0,
                    onBack = {}, onPracticeMeasures = {}, onShareResult = {}, onExportCsv = {}, onSingAgain = {}, kayitKalitesiNotu = true)
            }
        }
        rule.mainClock.advanceTimeBy(2000)
        rule.onNodeWithTag(KAYIT_KALITESI_NOTU).assertExists()
        rule.onNodeWithText("Bu eserin çalışma kaydında öbür partiler de duyuluyor; puanlar yol gösterici.").assertExists()
    }

    @Test
    fun renkAciklamasiIlkKezBirKezSonraYalnizSoruIsaretiyle() {
        val vm = AppViewModel(app)
        assertFalse(vm.renkAciklamasiAcik)
        vm.renkAciklamasiIlkKez()
        assertTrue("ilk Söyle'de açılır", vm.renkAciklamasiAcik)
        rule.setContent { NotaUyumuTheme { if (vm.renkAciklamasiAcik) RenkAciklamasi(onKapat = { vm.renkAciklamasiKapat() }) } }
        rule.onNodeWithText("Yeşil: perde yerinde.").assertIsDisplayed()
        rule.onNodeWithText("Sarı: biraz pes ya da tiz.").assertIsDisplayed()
        rule.onNodeWithText("Kırmızı: perde kaçtı.").assertIsDisplayed()
        rule.onNodeWithText("Gri: bu kısım değerlendirilemedi.").assertIsDisplayed()
        rule.onNodeWithText("Anladım").performClick()
        rule.waitForIdle()
        assertFalse(vm.renkAciklamasiAcik)
        assertTrue(app.getSharedPreferences("ipuclari", Context.MODE_PRIVATE).getBoolean(RENK_ACIKLAMASI, false))
        // Yeni görünüm modeli (uygulama yeniden açıldı): kendiliğinden açılmaz, "?" ile açılır
        val vm2 = AppViewModel(app)
        vm2.renkAciklamasiIlkKez()
        assertFalse(vm2.renkAciklamasiAcik)
        vm2.renkAciklamasiAc()
        assertTrue(vm2.renkAciklamasiAcik)
    }
}
