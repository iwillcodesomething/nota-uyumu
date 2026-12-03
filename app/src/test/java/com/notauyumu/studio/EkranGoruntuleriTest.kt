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
    // Yükleme göstergesi ve çalışma ekranının kare döngüsü sürekli kare ister; saat elle ilerletilir, yoksa
    // uygulama hiç "boşta" sayılmaz (AppNotIdleException).
    /** Dokunma hedefi 48 dp altında kalan tıklanabilir öğeler (UYUM #116, M3 ve WCAG 2.5.8). */
    private val kucukHedefler = ArrayList<String>()

    private fun shot(name: String) {
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage(File(dir, "android-$on$name.png").path)
        val yogunluk = ApplicationProvider.getApplicationContext<Application>().resources.displayMetrics.density
        val kok = rule.onRoot().fetchSemanticsNode().boundsInRoot
        for (n in rule.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes()) {
            val b = n.touchBoundsInRoot
            if (b.width <= 0f || b.height <= 0f) continue // ekran dışında (kaydırınca görünür): ölçülemez
            if (b.bottom >= kok.bottom - 1f || b.top <= kok.top + 1f) continue // ekran kenarında kesik: kaydırınca tam görünür
            // Öğenin kendi boyutu (başka bir öğenin arkasında kısmen kalsa da) ve dokunma alanı: büyüğü
            val g = maxOf(b.width, n.size.width.toFloat()) / yogunluk; val y = maxOf(b.height, n.size.height.toFloat()) / yogunluk
            if (g < 47.5f || y < 47.5f) {
                val ad = n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }?.firstOrNull()
                    ?: n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }?.firstOrNull()?.text ?: "?"
                kucukHedefler += "$on$name: '$ad' ${g.toInt()}×${y.toInt()} dp"
            }
        }
    }

    /** Arka plan iş parçacığındaki yükleme bitene kadar ana döngüyü ilerletir (Robolectric ana döngüsü duraklatılmıştır). */
    private fun bekle(kosul: () -> Boolean) {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(50)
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

    /** Büyük yazı (UYUM #117, WCAG 1.4.4): sistem yazı ölçeği 2 kat; görüntüler docs/ekranlar'da incelenir. */
    @Test
    fun ekranlarBuyukYazi() {
        org.robolectric.RuntimeEnvironment.setFontScale(2.0f)
        cek("buyuk-yazi-")
    }

    private fun cek(onEk: String) {
        on = onEk
        val app = ApplicationProvider.getApplicationContext<Application>()
        // "Yenilikler" penceresi görüntüleri örtmesin: bu sürüm görülmüş sayılır (önceki arayüzde bu ayar yok, etkisiz)
        val surum = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        app.getSharedPreferences("surum", android.content.Context.MODE_PRIVATE).edit().putString("gorulen", surum).commit()
        val vm = AppViewModel(app)
        rule.mainClock.autoAdvance = false
        rule.setContent { NotaUyumuTheme { App(vm) } }
        // Görev 6 D3: yeni kurulumda önce "Partin ne?", sonra ilk açılış rehberli kitaplık
        shot("0-ilk-parti")
        rule.runOnUiThread { vm.partiSecildi("B1") }
        bekle { !vm.korist.partiSorulmadi }
        shot("1-kitaplik")
        rule.runOnUiThread { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
        bekle { vm.screen == Screen.Piece }
        shot("2-eser")
        // Sonuç ekranı (G7 §4.1): Isınma Korali'nin bilinen sapmalı sentetik söyleyişi, uygulamanın gerçek ölçüm ve
        // puanlama zinciriyle (OrnekVeri; +40 / +90 cent ve eksik birimler)
        rule.runOnUiThread { OrnekVeri.sonucGoster(vm) }
        bekle { vm.screen == Screen.Result }
        shot("4-sonuc")
        rule.runOnUiThread { vm.back(); OrnekVeri.calismaGoster(vm, Mode.SING) }
        bekle { vm.screen == Screen.Practice }
        shot("3-calisma")
        // Görev 6 D1–D2: Ayarlar (parti, "Eser hazırlayan benim")
        rule.runOnUiThread { vm.back() }
        bekle { vm.screen != Screen.Practice }
        rule.runOnUiThread { if (vm.screen == Screen.Result) vm.back(); vm.back(); vm.ayarlariAc() }
        bekle { vm.screen == Screen.Ayarlar }
        shot("5-ayarlar")
        // Hazırlayan modunda kitaplık: bugünkü bütün araçlar
        rule.runOnUiThread { vm.korist.hazirlayanAyarla(true); vm.back() }
        bekle { vm.screen == Screen.Library }
        shot("6-kitaplik-hazirlayan")
        File(dir, "dokunma-hedefleri-$on.txt").writeText(kucukHedefler.joinToString("\n"))
        org.junit.Assert.assertTrue("48 dp altı dokunma hedefleri:\n" + kucukHedefler.joinToString("\n"), kucukHedefler.isEmpty())
    }
}
