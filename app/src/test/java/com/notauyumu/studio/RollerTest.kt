package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import java.io.File

/**
 * G7 §4.3: korist ve hazırlayan modundaki bütün düğmeler (docs/ROLLER.md). Her ekranda tıklanabilir öğelerin adları
 * toplanır (build/roller/android-<mod>.txt); korist modunda hazırlayan düğmelerinden hiçbiri yoktur, hazırlayan modunda
 * hepsi vardır. Ekranlar: kitaplık, eser (kullanıcının eklediği eser; örnek eser düzeltilemez), söyleme, sonuç, Ayarlar.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class RollerTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    companion object {
        /** Yalnız hazırlayan modunda görünen düğmeler (ROLLER.md tablosu; metinler strings.xml'den). */
        val HAZIRLAYAN_YALNIZ = listOf(
            "Eser hazırla", "Fotoğraf çek", "Galeriden", "Ses kaydından parti çıkar", // kitaplık
            "Notayı düzelt", "Paylaş", "Kayıtla eşleştir", "Formu düzelt", "Parti kaydı ekle", // eser
            "Nota nota ayrıntıyı dışa aktar (CSV)", "Bu sonuç yanlış", // sonuç (EK3 X0: ya da Ayarlar → Geliştirici yardımı)
        )

        /** Düğme adı bu düğme mi: tam ad ya da adın ilk/son parçası (açıklamalı satırlar "Ad Açıklama" diye okunur). */
        fun eslesir(etiket: String, h: String) = etiket == h || etiket.startsWith("$h ") || etiket.endsWith(" $h")
    }

    private fun bekle(kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(50)
            if (kosul()) return
            Thread.sleep(25)
        }
        error("ekran açılmadı")
    }

    /** Ekranın çizildiğini [isaret] metni görünene kadar saati ilerleterek bekler (yük altında kare gecikebilir). */
    private fun dugmeler(isaret: String): List<String> {
        var cizildi = false
        for (i in 0 until 300) {
            // Görünüm modelinin durum değişiklikleri arka plandan da gelir: anlık görüntü bildirimleri elle gönderilir
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(100)
            if (rule.onAllNodes(androidx.compose.ui.test.hasText(isaret, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) { cizildi = true; break }
            Thread.sleep(20)
        }
        check(cizildi) { "ekran çizilmedi: '$isaret' yok" }
        rule.mainClock.advanceTimeBy(600)
        return rule.onAllNodes(hasClickAction(), useUnmergedTree = false).fetchSemanticsNodes().map { n ->
            val c = n.config
            c.getOrElseNullable(SemanticsProperties.ContentDescription) { null }?.joinToString(" ")
                ?: c.getOrElseNullable(SemanticsProperties.Text) { null }?.joinToString(" ") { it.text }
                ?: c.getOrElseNullable(SemanticsActions.OnClick) { null }?.label
                ?: "?"
        }.distinct()
    }

    private fun topla(hazirlayan: Boolean): Map<String, List<String>> {
        val surum = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        app.getSharedPreferences("surum", android.content.Context.MODE_PRIVATE).edit().putString("gorulen", surum).commit()
        val vm = AppViewModel(app)
        vm.korist.partiKaydet("B1")
        vm.korist.hazirlayanAyarla(hazirlayan)
        rule.mainClock.autoAdvance = false
        rule.setContent { NotaUyumuTheme { App(vm) } }
        val out = LinkedHashMap<String, List<String>>()
        // Kullanıcının eklediği eser (örnek eserle aynı nota; örnek eserde düzeltme araçları hiç yoktur)
        val xml = File(app.cacheDir, "Koral.musicxml").apply { writeBytes(app.assets.open("isinma-korali.musicxml").use { it.readBytes() }) }
        rule.runOnUiThread { vm.import(Uri.fromFile(xml)) }
        bekle { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        out["Eser"] = dugmeler("Dinle")
        rule.runOnUiThread { OrnekVeri.calismaGoster(vm, Mode.SING) }
        bekle { vm.screen == Screen.Practice }
        out["Söyleme"] = dugmeler("Bitir")
        rule.runOnUiThread { vm.back() }
        bekle { vm.screen == Screen.Piece }
        rule.runOnUiThread { OrnekVeri.sonucGoster(vm) }
        bekle { vm.screen == Screen.Result }
        out["Sonuç"] = dugmeler("Tekrar söyle")
        rule.runOnUiThread { vm.back(); vm.back() }
        bekle { vm.screen == Screen.Library }
        out["Kitaplık"] = dugmeler("Gruptan gelen eseri aç")
        rule.runOnUiThread { vm.ayarlariAc() }
        bekle { vm.screen == Screen.Ayarlar }
        out["Ayarlar"] = dugmeler("Eser hazırlayan benim")
        val f = File("build/roller/android-${if (hazirlayan) "hazirlayan" else "korist"}.txt").apply { parentFile!!.mkdirs() }
        f.writeText(out.entries.joinToString("\n") { (k, v) -> "$k: ${v.joinToString(" | ")}" } + "\n")
        println(f.readText())
        return out
    }

    @Test
    fun koristModundaHazirlayanDugmesiYok() {
        val hepsi = topla(hazirlayan = false).values.flatten()
        val bulunan = HAZIRLAYAN_YALNIZ.filter { h -> hepsi.any { eslesir(it, h) } }
        assertTrue("korist modunda hazırlayan düğmeleri: $bulunan", bulunan.isEmpty())
    }

    @Test
    fun hazirlayanModundaHepsiVar() {
        val hepsi = topla(hazirlayan = true).values.flatten()
        val eksik = HAZIRLAYAN_YALNIZ.filter { h -> hepsi.none { eslesir(it, h) } }
        assertTrue("hazırlayan modunda eksik: $eksik", eksik.isEmpty())
    }
}
