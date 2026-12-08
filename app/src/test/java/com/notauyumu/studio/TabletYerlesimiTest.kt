package com.notauyumu.studio

import android.app.Application
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.notauyumu.studio.ui.App
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Görev 7 §6.4: çalışma ekranının yerleşimi pencere genişliğine göre (WindowSizeClass). Tab S10+ yatay (1280×800 dp),
 * bölünmüş ekranın yarısı (640 dp), yatay telefon: iki sütun (solda nota, sağda kontroller); dikey telefon ve dar
 * bölünmüş pencere: tek sütun. Görüntüler build/ekranlar-tablet altına.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletYerlesimiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val dir = File("build/ekranlar-tablet").apply { mkdirs() }

    private fun bekle(kosul: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(50)
            if (kosul()) return
            Thread.sleep(50)
        }
        error("ekran açılmadı")
    }

    private fun calismaAc(ad: String) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val surum = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        app.getSharedPreferences("surum", android.content.Context.MODE_PRIVATE).edit().putString("gorulen", surum).commit()
        val vm = AppViewModel(app)
        rule.mainClock.autoAdvance = false
        rule.setContent { NotaUyumuTheme { App(vm) } }
        rule.runOnUiThread { vm.partiSecildi("B1") }
        bekle { !vm.korist.partiSorulmadi }
        rule.runOnUiThread { vm.openPiece(vm.entries.first { it.id == com.notauyumu.studio.data.Library.DEMO_ID }) }
        bekle { vm.screen == Screen.Piece }
        rule.runOnUiThread { OrnekVeri.calismaGoster(vm, Mode.SING) }
        bekle { vm.screen == Screen.Practice }
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage(File(dir, "android-$ad.png").path)
    }

    private fun ikiSutunOlmali() {
        rule.onNodeWithTag("calisma-iki-sutun").assertExists()
        val nota = rule.onNodeWithTag("calisma-nota").getBoundsInRoot()
        val kontrol = rule.onNodeWithTag("calisma-kontroller").getBoundsInRoot()
        assertTrue("nota solda, kontroller sağda: $nota / $kontrol", nota.right <= kontrol.left)
        assertTrue("nota geniş: ${nota.right - nota.left} > ${kontrol.right - kontrol.left}", nota.right - nota.left > kontrol.right - kontrol.left)
    }

    private fun tekSutunOlmali() {
        rule.onNodeWithTag("calisma-tek-sutun").assertExists()
        val nota = rule.onNodeWithTag("calisma-nota").getBoundsInRoot()
        val kontrol = rule.onNodeWithTag("calisma-kontroller").getBoundsInRoot()
        assertTrue("kontroller notanın altında: $nota / $kontrol", nota.bottom <= kontrol.top)
    }

    @Test @Config(sdk = [34], qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun tabletYatayIkiSutun() { calismaAc("tablet-yatay"); ikiSutunOlmali() }

    @Test @Config(sdk = [34], qualifiers = "w800dp-h1280dp-port-xhdpi")
    fun tabletDikeyIkiSutun() { calismaAc("tablet-dikey"); ikiSutunOlmali() }

    /** Tab S10+ yatayda bölünmüş ekranın yarısı. */
    @Test @Config(sdk = [34], qualifiers = "w640dp-h800dp-xhdpi")
    fun bolunmusEkranYarisiIkiSutun() { calismaAc("tablet-bolunmus"); ikiSutunOlmali() }

    @Test @Config(sdk = [34], qualifiers = "w915dp-h412dp-land-xxhdpi")
    fun yatayTelefonIkiSutun() { calismaAc("telefon-yatay"); ikiSutunOlmali() }

    @Test @Config(sdk = [34], qualifiers = "w412dp-h915dp-port-xxhdpi")
    fun dikeyTelefonTekSutun() { calismaAc("telefon-dikey"); tekSutunOlmali() }

    /** Telefonda bölünmüş ekran (dar pencere). */
    @Test @Config(sdk = [34], qualifiers = "w412dp-h450dp-xxhdpi")
    fun darBolunmusPencereTekSutun() { calismaAc("telefon-bolunmus"); tekSutunOlmali() }
}
