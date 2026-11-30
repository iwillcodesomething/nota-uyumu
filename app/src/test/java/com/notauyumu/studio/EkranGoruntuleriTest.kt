package com.notauyumu.studio

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.App
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import java.io.File

/**
 * Tasarım denetimi için uygulamanın ekranlarını telefon boyutunda (Pixel 7: 412×915 dp) çizer ve
 * docs/ekranlar/<etiket>/ altına yazar. Örnek eser: Isınma Korali (telifsiz).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class EkranGoruntuleriTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val dir = File(System.getProperty("ekran.dizin") ?: "build/ekranlar").apply { mkdirs() }
    private var on = ""
    private fun shot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(dir, "android-$on$name.png").path)
    }

    /** Arka plan iş parçacığındaki yükleme bitene kadar ana döngüyü ilerletir (Robolectric ana döngüsü duraklatılmıştır). */
    private fun bekle(kosul: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.waitForIdle()
            if (kosul()) return
            Thread.sleep(50)
        }
        error("ekran açılmadı")
    }

    @Test
    fun ekranlar() = cek("")

    @Test
    @Config(qualifiers = "+night")
    fun ekranlarKaranlik() = cek("karanlik-")

    private fun cek(onEk: String) {
        on = onEk
        val vm = AppViewModel(ApplicationProvider.getApplicationContext<Application>())
        rule.setContent { NotaUyumuTheme { App(vm) } }
        shot("1-kitaplik")
        rule.runOnIdle { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
        bekle { vm.screen == Screen.Piece }
        shot("2-eser")
        // Sonuç ekranı: örnek bir rapor
        rule.runOnIdle { vm.ornekSonucGoster() }
        bekle { vm.screen == Screen.Result }
        shot("4-sonuc")
        rule.runOnIdle { vm.back(); vm.ornekCalismaGoster(Mode.SING) }
        bekle { vm.screen == Screen.Practice }
        shot("3-calisma")
    }
}
