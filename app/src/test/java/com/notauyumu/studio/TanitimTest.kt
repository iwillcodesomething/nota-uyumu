package com.notauyumu.studio

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.TanitimKarti
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** K-108 (B): ilk kullanımda üç adımlık tanıtım kartı (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class TanitimTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun kartUcAdimiGosterirVeAnladimKapatir() {
        var kapandi = false
        rule.setContent { NotaUyumuTheme { TanitimKarti { kapandi = true } } }
        rule.onNodeWithText("Üç adımda çalış").assertExists()
        rule.onNodeWithText("1. Eserini aç ve partini seç.").assertExists()
        rule.onNodeWithText("2. Partini önce dinle, sonra kulaklıkla söyle.").assertExists()
        rule.onNodeWithText("3. Sonuçta kırmızı ölçüye dokun, yalnız orayı yeniden çalış. Kendi kaydını Kontrol'den de puanlatabilirsin.").assertExists()
        rule.onNodeWithText("Anladım").performClick()
        assertTrue(kapandi)
    }

    @Test
    fun yeniKurulumdaAcikAnladimdanSonraKaliciKapali() {
        val vm = AppViewModel(app)
        assertTrue(vm.tanitimAcik)
        vm.tanitimiKapat()
        assertFalse(vm.tanitimAcik)
        assertFalse(AppViewModel(app).tanitimAcik)
    }
}
