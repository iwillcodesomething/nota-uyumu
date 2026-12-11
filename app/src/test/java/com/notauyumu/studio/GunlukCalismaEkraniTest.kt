package com.notauyumu.studio

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.GunlukOneri
import com.notauyumu.core.KaliciZorYer
import com.notauyumu.studio.ui.BugununCalismasi
import com.notauyumu.studio.ui.GUNLUK_CALISMA
import com.notauyumu.studio.ui.NotaUyumuTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** K-106 (v7 P6): kitaplıktaki "Bugünün çalışması" kartı (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class GunlukCalismaEkraniTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun oneri(ilk: Int, son: Int) =
        GunlukOneri("e1", "alto", KaliciZorYer(ilk, son, "$ilk", "$son", 0.52, 3, 3, onceDinle = true), 70, 1_000L)

    @Test
    fun kartEserDonguVeTempoyuGosterirVeAcar() {
        var acildi = false
        rule.setContent { NotaUyumuTheme { BugununCalismasi(oneri(5, 6), "Uzun İnce Bir Yol", kayittan = false) { acildi = true } } }
        rule.onNodeWithTag(GUNLUK_CALISMA).assertExists()
        rule.onNodeWithText("Bugünün çalışması").assertExists()
        rule.onNodeWithText("Son denemelerinde en çok burada zorlandın (ortalama %52). Dokununca eser bu ölçülerle ve bu tempoyla açılır.").assertExists()
        rule.onNodeWithText("Uzun İnce Bir Yol: 5–6. ölçüler, tempo %70").performClick()
        assertTrue(acildi)
    }

    @Test
    fun kayittanEserdeBolumDenir() {
        rule.setContent { NotaUyumuTheme { BugununCalismasi(oneri(2, 2), "Kayıt", kayittan = true) {} } }
        rule.onNodeWithText("Kayıt: 2. bölüm, tempo %70").assertExists()
    }
}
