package com.notauyumu.studio

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.core.IpucuTuru
import com.notauyumu.core.Pitch
import com.notauyumu.core.Sonuc
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.audio.MikrofonKaynagi
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PageLoader
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.Screen
import com.notauyumu.studio.ui.SoyleYolu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * K-112 (Bitti tanımı B1): koristin bütün akışı tek testte, uygulamanın gerçek veri yollarıyla (PdfRenderer, homr OMR,
 * AudioTrack, Söyle sonrası ölçüm ve puanlama): PDF → parti seç → Dinle → Söyle → puan → zor yer ipucu → o ölçüyü yeniden
 * çalış. Mikrofon yerine enjekte ses (emülatörde mikrofon yok): seçilen partiyi söyleyen sentetik insan sesi
 * (ünlü biçimleyicili, ±25 cent vibratolu), bir ölçüsü bütünüyle yarım ses pes. Beklenen: yalnız o ölçü kırmızı, zor yer
 * olarak önerilir, ipucu "pes" der; o ölçü yeniden doğru söylenince kırmızı kalmaz.
 */
@RunWith(AndroidJUnit4::class)
class KoroAkisiTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private val lib = Library(ctx)
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }
    private fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun bekle(sn: Int, kosul: () -> Boolean): Boolean {
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < sn * 1000L) { if (ana(kosul)) return true; Thread.sleep(50) }
        return false
    }

    private fun pdf(): File {
        val png = File(ctx.cacheDir, "tabi.png")
        ins.context.assets.open("tabi.png").use { i -> png.outputStream().use { i.copyTo(it) } }
        val bmp = BitmapFactory.decodeFile(png.path)
        val h = (595L * bmp.height / bmp.width).toInt()
        val f = File(ctx.cacheDir, "koro-akisi.pdf")
        PdfDocument().apply {
            val p = startPage(PdfDocument.PageInfo.Builder(595, h, 1).create())
            p.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, 595, h), null)
            finishPage(p); f.outputStream().use { writeTo(it) }; close()
        }
        return f
    }

    /** Ünlü biçimleyicili 20 harmonik (UcuncuUcTest.t18 ile aynı model; Söyle sonrası kapı yalın sinüsü insan sesi saymaz). */
    private val unlu = HashMap<Double, Pair<DoubleArray, Double>>()
    private fun unluAgirlik(f: Double) = unlu.getOrPut(f) {
        fun tepe(x: Double, m: Double, s: Double) = Math.exp(-(x - m) * (x - m) / (2 * s * s))
        val a = DoubleArray(20) { i -> val fh = f * (i + 1)
            if (fh >= 20_000) 0.0 else (tepe(fh, 500.0, 200.0) + 0.7 * tepe(fh, 1100.0, 250.0) + 0.3 * tepe(fh, 2500.0, 400.0) + 0.05) / (i + 1) }
        val tepeDeger = (0 until 1024).maxOf { j -> val p = 2 * Math.PI * j / 1024; Math.abs(a.indices.sumOf { i -> a[i] * Math.sin((i + 1) * p) }) }
        a to tepeDeger
    }

    /** [parti]yi söyleyen ses; [pesOlcu] ölçüsündeki notalar 100 cent pes. */
    private fun mikrofon(parti: VoiceLine, pesOlcu: Int?): MikrofonKaynagi {
        var faz = 0.0
        return MikrofonKaynagi { buf, off, n, t ->
            for (k in 0 until n) {
                val te = t + k / 44100.0
                val nota = parti.notes.firstOrNull { te >= it.startSec + 0.02 && te < it.endSec - 0.03 }
                val v = if (nota == null) 0.0 else {
                    val sapma = if (nota.measureIndex == pesOlcu) -1.0 else 0.0
                    val f = Pitch.midiToFreq(nota.midi + sapma)
                    faz += 2 * Math.PI * f * Math.pow(2.0, 25.0 / 1200 * Math.sin(2 * Math.PI * 5.5 * te)) / 44100
                    val (a, tepeDeger) = unluAgirlik(f)
                    var x = 0.0
                    for (i in a.indices) if (a[i] != 0.0) x += a[i] * Math.sin((i + 1) * faz)
                    0.3 * x / tepeDeger
                }
                buf[off + k] = (v * 32767).toInt().toShort()
            }
            Thread.sleep(maxOf(1L, n * 1000L / 44100))
            n
        }
    }

    private fun soyle(vm: AppViewModel, parti: VoiceLine, pesOlcu: Int?) {
        ana { vm.testMikrofonu = mikrofon(parti, pesOlcu); vm.startSession(Mode.SING, SoyleYolu.ESLIKSIZ) }
        assertTrue("Söyle başlamadı: ${ana { vm.message }}", bekle(15) { vm.screen == Screen.Practice })
        val bitti = bekle(120) { vm.tick(); vm.screen == Screen.Result && vm.report != null }
        assertTrue("sonuç ekranı gelmedi: ${ana { vm.message }}", bitti)
    }

    @Test fun pdftenTekrarCalismayaKoroAkisi() {
        ins.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.RECORD_AUDIO)
        // 1. PDF → eser (nota okuma)
        val uri = Uri.fromFile(pdf())
        assertEquals(PageLoader.Kind.PDF, PageLoader.kindOf(ctx, uri))
        val giris = lib.importScanned("Koro akışı", PageLoader.pdfPages(ctx, uri)) { _, _ -> }
        try {
            lateinit var vm: AppViewModel
            ana { vm = AppViewModel(ctx.applicationContext as android.app.Application) }
            ana { vm.openPiece(giris) }
            assertTrue("eser açılmadı", bekle(30) { vm.screen == Screen.Piece && vm.piece?.entry?.id == giris.id })

            // 2. Parti seç: dört ardışık ölçüde notası olan, ikinci ölçüsünde en az üç nota olan ilk parti ve yer
            val skor = ana { vm.piece!!.score }
            val (parti, bas) = skor.voices.firstNotNullOfOrNull { l ->
                val say = l.notes.groupingBy { it.measureIndex }.eachCount()
                (1..skor.measures.size - 3).firstOrNull { m -> (m..m + 3).all { (say[it] ?: 0) >= 1 } && (say[m + 1] ?: 0) >= 3 }?.let { l to it }
            } ?: error("OMR çıktısında uygun yer yok: ${skor.voices.map { l -> l.name to l.notes.size }}")
            val aralik = bas..bas + 3
            val yanlis = bas + 1
            log("K112 parti=${parti.name} aralik=$aralik yanlis_olcu=$yanlis")
            ana { vm.selectLine(parti.id); vm.selectRange(aralik); vm.updatePrefs(vm.prefs.copy(tempoPercent = 100, latencyMs = 0)) }

            // 3. Dinle: çalışma sesi çalar, eser zamanı ilerler
            ana { vm.startSession(Mode.LISTEN) }
            assertTrue("Dinle başlamadı: ${ana { vm.message }}", bekle(15) { vm.screen == Screen.Practice })
            val t0 = ana { vm.motor?.scoreTimeSec() } ?: 0.0
            Thread.sleep(1500)
            val t1 = ana { vm.tick(); vm.motor?.scoreTimeSec() } ?: 0.0
            log("K112 dinle eser_sn $t0 -> $t1")
            assertTrue("Dinle'de eser zamanı ilerlemedi ($t0 → $t1)", t1 > t0 + 0.5)
            ana { vm.stopSession(abandon = true) }
            assertTrue("Dinle'den esere dönülmedi", bekle(15) { vm.screen == Screen.Piece })

            // 4. Söyle (bir ölçü yarım ses pes) → puan
            soyle(vm, parti, yanlis)
            val r = ana { vm.report!! }
            log("K112 ilk deneme puan=${r.overall} olculer=${r.measures.map { it.measureIndex to it.accuracy }}")
            val olcu = r.measures.associateBy { it.measureIndex }
            assertTrue("pes söylenen ölçü $yanlis kırmızı değil: ${olcu[yanlis]?.accuracy}", (olcu[yanlis]?.accuracy ?: 1.0) < 0.5)
            for (m in aralik - yanlis) assertTrue("doğru söylenen ölçü $m kırmızı: ${olcu[m]?.accuracy}", !(olcu[m]!!.accuracy < 0.5))

            // 5. İpucu: zor yer o ölçü, tür "pes"
            val zor = Sonuc.zorYerler(r.measures).firstOrNull { yanlis in it.ilk..it.son }
            assertNotNull("pes ölçü zor yer olarak önerilmedi: ${Sonuc.zorYerler(r.measures)}", zor)
            val ipucu = Sonuc.zorYerIpucu(r, zor!!.ilk, zor.son, ana { vm.prefs.toleranceCents.toDouble() })
            log("K112 zor=${zor.ilk}..${zor.son} ipucu=$ipucu")
            assertEquals("ipucu pes demedi: $ipucu", IpucuTuru.PES, ipucu?.tur)

            // 6. Zor yeri yeniden çalış: o ölçüye dokunmakla aynı eylem; doğru söyleyince kırmızı kalmaz
            ana { vm.practiceMeasures(zor.ilk..zor.son) }
            assertTrue(ana { vm.screen == Screen.Piece && vm.range == zor.ilk..zor.son })
            soyle(vm, parti, pesOlcu = null)
            val r2 = ana { vm.report!! }
            log("K112 tekrar puan=${r2.overall} olculer=${r2.measures.map { it.measureIndex to it.accuracy }}")
            val a2 = r2.measures.first { it.measureIndex == yanlis }.accuracy
            assertTrue("yeniden doğru söylenen ölçü $yanlis hâlâ kırmızı: $a2", !(a2 < 0.5))
        } finally {
            lib.delete(giris.id)
        }
    }
}
