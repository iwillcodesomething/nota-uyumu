package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.App
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KONTROL_KAYMA
import com.notauyumu.studio.ui.KONTROL_SATIR
import com.notauyumu.studio.ui.KontrolDurumu
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v5 DoD "ekran görüntüleri gerçek zincirden" (Android): Kontrol ekranları telefon boyutunda (412×915 dp), aydınlık ve
 * karanlık. Sonuç ÜRÜN motoruyla ([KontrolMotorlari.varsayilan]: perde izi → notalar → yer → hizalama → ton → sınıflama)
 * üretilir; sahte motor yok. Robolectric'te ses çözücü olmadığından yalnız çözme adımı kancayla sentetik söylenmiş sesi
 * verir (giderek 60 cent pesleşen, bir notası iki yarım ses yanlış; gerçek kayıt yok, telif yok).
 * Yalnız etiketle koşar (zorunlu koşuda değil):
 *   ./gradlew :app:testDebugUnitTest --tests '*KontrolEkranGoruntuleriTest*' -PekranEtiket=v5-kontrol/android
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class KontrolEkranGoruntuleriTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dizin = System.getProperty("ekran.dizin") ?: "build/ekranlar"
    private val dir = File(dizin)
    private var on = ""
    private val eklenen = ArrayList<String>()

    private val MELODI = listOf(
        listOf(60, 62, 64, 65), listOf(67, 65, 64, 62), listOf(64, 67, 69, 67), listOf(65, 64, 62, 60),
        listOf(62, 65, 69, 72), listOf(71, 69, 67, 65), listOf(64, 62, 60, 64), listOf(67, 64, 62, 60),
    )

    @After fun temizle() {
        KontrolMotorlari.coz = null; KontrolMotorlari.motor = null
        eklenen.forEach { runCatching { Library(app).delete(it) } }
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively()
    }

    private fun shot(ad: String) {
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage(File(dir, "kontrol-$on$ad.png").path)
    }

    private fun bekle(kosul: () -> Boolean) {
        repeat(1200) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(50)
            if (kosul()) return
            Thread.sleep(50)
        }
        error("ekran açılmadı")
    }

    /** Ölçü 1–8'i ♩ = 0,7 sn söyleyen ses (6 harmonik, vibrato, zayıf gürültü); ton 0'dan −60 cente iner, 14. nota +2. */
    private fun soylenmis(hiz: Int): FloatArray {
        val notalar = MELODI.flatten()
        val adim = 0.7
        val x = FloatArray(((0.8 + notalar.size * adim + 0.8) * hiz).toInt())
        notalar.forEachIndexed { k, m0 ->
            val m = if (k == 13) m0 + 2 else m0
            val kayma = -60.0 * k / (notalar.size - 1)
            val i0 = ((0.8 + k * adim) * hiz).toInt()
            val uzun = adim - 0.03
            var faz = 0.0
            for (i in i0 until minOf(x.size, i0 + (uzun * hiz).toInt())) {
                val t = (i - i0).toDouble() / hiz
                val vib = 30.0 * minOf(1.0, maxOf(0.0, (t - 0.15) / 0.15)) * Math.sin(2 * Math.PI * 5.5 * t)
                faz += 2 * Math.PI * 440.0 * Math.pow(2.0, (m - 69 + (vib + kayma) / 100.0) / 12.0) / hiz
                val z = minOf(1.0, t / 0.03) * minOf(1.0, maxOf(0.0, (uzun - t) / 0.04))
                var v = 0.0
                for (h in 1..6) v += Math.sin(h * faz) / h
                x[i] += (0.25 * z * v).toFloat()
            }
        }
        val genlik = Math.pow(10.0, -55.0 / 20.0)
        var d = 5L
        for (i in x.indices) {
            d = (1664525L * d + 1013904223L) and 0xFFFFFFFFL
            x[i] += (genlik * (d.toDouble() / 4294967296.0 - 0.5)).toFloat()
        }
        return x
    }

    private fun eser(): File {
        val adlar = listOf("C" to 0, "C" to 1, "D" to 0, "D" to 1, "E" to 0, "F" to 0, "F" to 1, "G" to 0, "G" to 1, "A" to 0, "A" to 1, "B" to 0)
        fun nota(midi: Int): String {
            val (a, alter) = adlar[midi % 12]
            return "<note><pitch><step>$a</step>${if (alter != 0) "<alter>$alter</alter>" else ""}<octave>${midi / 12 - 1}</octave></pitch><duration>1</duration><type>quarter</type></note>"
        }
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        val olculer = MELODI.withIndex().joinToString("") { (k, ns) -> "<measure number=\"${k + 1}\">${if (k == 0) bas else ""}${ns.joinToString("") { nota(it) }}</measure>" }
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Kontrol örneği</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
        return File(app.cacheDir, "kontrol-ornegi.musicxml").apply { writeText(xml) }
    }

    @Test fun ekranlar() = cek("")

    @Test @Config(qualifiers = "+night") fun ekranlarKaranlik() = cek("karanlik-")

    private fun cek(onEk: String) {
        assumeTrue("yalnız -PekranEtiket ile", !dizin.endsWith("/son"))
        dir.mkdirs()
        on = onEk
        val surum = app.packageManager.getPackageInfo(app.packageName, 0).versionName
        app.getSharedPreferences("surum", android.content.Context.MODE_PRIVATE).edit().putString("gorulen", surum).commit()
        app.getSharedPreferences("kontrol", 0).edit().clear().commit()
        KontrolMotorlari.motor = null // ürün motoru
        KontrolMotorlari.coz = { _, _ -> soylenmis(22050) to 22050 }
        val vm = AppViewModel(app)
        rule.mainClock.autoAdvance = false
        rule.setContent { NotaUyumuTheme { App(vm) } }
        rule.runOnUiThread { vm.partiSecildi("A1"); vm.import(Uri.fromFile(eser())) }
        bekle { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        val id = vm.piece!!.entry.id.also { eklenen += it }
        rule.runOnUiThread { vm.ekranaGit(Screen.Kontrol) }
        bekle { vm.screen == Screen.Kontrol }
        shot("1-kontrol")
        rule.runOnUiThread {
            vm.kontrol.gelenHazir(vm.kontrol.depo.gelenDosya("wav").apply { writeBytes(ByteArray(2048)) })
            vm.kontrol.onayla()
            vm.kontrol.eserSecildi(vm.entries.first { it.id == id })
        }
        bekle { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        rule.runOnUiThread { vm.kontrol.partiSecildi(vm.kontrol.partiler.first()) }
        bekle { vm.screen == Screen.KontrolSonuc && vm.kontrol.acik != null }
        check(vm.kontrol.acik!!.kayit.sonuc.yer is YerSonucu.Bulundu) { "ürün motoru yeri bulamadı" }
        shot("2-sonuc")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(KONTROL_KAYMA))
        shot("3-kayma")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(KONTROL_SATIR))
        shot("4-hatalar")
        rule.runOnUiThread { vm.back() }
        bekle { vm.screen == Screen.Kontrol }
        shot("5-gecmis")
    }
}
