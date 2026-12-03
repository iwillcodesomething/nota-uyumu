package com.notauyumu.studio

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.CalmaKoprusu
import com.notauyumu.studio.arkaplan.KayitServisi
import com.notauyumu.studio.arkaplan.ParcaliKayit
import com.notauyumu.studio.audio.MikrofonKaynagi
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.Screen
import com.notauyumu.studio.ui.SoyleYolu
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * EK2 E4 emülatör senaryoları (CI: .github/workflows/cihaz-testi.yml). Sonuçlar NU_TEST satırlarında "E4" önekiyle.
 * - Dinle sırasında ekran kapatılır (`input keyevent 26`), 2 dk beklenir: çalma kesintisiz sürer (M-E4.1).
 * - Söyle sırasında ekran kilitlenip açılır: diske yazılan kayıtta boşluk yok (M-E4.2).
 * - Doze zorlaması (`dumpsys deviceidle force-idle`) Dinle'yi kesmez.
 * - Nota okuma işi ortada kesilir (süreç ölümü benzetimi), yeniden koşunca okunmuş porteler modelden geçmez ve sonuç
 *   kesintisiz okumayla aynıdır (M-E4.3, M-E4.4). Gerçek `am kill` / `am force-stop`: [ArkaPlanSenaryoTest].
 */
@RunWith(AndroidJUnit4::class)
class ArkaPlanCihazTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }
    private fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }
    private fun kabuk(k: String): String = ins.uiAutomation.executeShellCommand(k).use { fd ->
        android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).bufferedReader().readText()
    }
    private fun bekle(sn: Int, kosul: () -> Boolean): Boolean {
        val son = System.currentTimeMillis() + sn * 1000L
        while (System.currentTimeMillis() < son) { if (kosul()) return true; Thread.sleep(100) }
        return kosul()
    }
    private fun ekraniAc() { kabuk("input keyevent 224"); kabuk("wm dismiss-keyguard") }

    @After fun sonra() { ekraniAc(); kabuk("dumpsys deviceidle unforce") }

    private fun dinleBaslat(senaryo: ActivityScenario<MainActivity>, tempo: Int): AppViewModel {
        lateinit var vm: AppViewModel
        senaryo.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
        ana { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
        assertTrue(bekle(20) { ana { vm.screen == Screen.Piece && vm.piece != null } })
        ana { vm.updatePrefs(vm.prefs.copy(tempoPercent = tempo)) }
        Thread.sleep(1500) // hazırlık
        ana { vm.startSession(Mode.LISTEN) }
        assertTrue(bekle(20) { ana { vm.screen == Screen.Practice && vm.motor != null } })
        return vm
    }

    /** Ekran kapalıyken çalma saatini izler: [sn] boyunca ya da eser bitene kadar en büyük duraksama (sn). */
    private fun kesintiOlc(vm: AppViewModel, sn: Int): Pair<Double, Double> {
        var enBuyuk = 0.0; var onceki = ana { vm.motor?.scoreTimeSec() } ?: return 0.0 to 0.0
        var oncekiDuvar = System.nanoTime(); val bas = onceki
        val son = System.currentTimeMillis() + sn * 1000L
        while (System.currentTimeMillis() < son) {
            Thread.sleep(250)
            val e = ana { vm.motor } ?: break
            if (e.finished) break
            val t = e.scoreTimeSec(); val duvar = System.nanoTime()
            // Duvar saati ilerledi ama çalma saati durdu: kesinti
            val dur = (duvar - oncekiDuvar) / 1e9 - (t - onceki)
            enBuyuk = maxOf(enBuyuk, dur)
            onceki = t; oncekiDuvar = duvar
        }
        return enBuyuk to (onceki - bas)
    }

    @Test fun dinleEkranKapaliykenSurer() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            val vm = dinleBaslat(s, tempo = 50) // yavaş: örnek eser 2 dk'ya yakın sürsün
            assertTrue(bekle(10) { CalmaKoprusu.durum.value?.caliyor == true })
            kabuk("input keyevent 26") // ekran kapanır
            val (kesinti, ilerleme) = kesintiOlc(vm, 120)
            log("E4 dinle_ekran_kapali en_buyuk_kesinti_sn=%.2f ilerleme_sn=%.1f hata=%s".format(kesinti, ilerleme, ana { vm.motor?.failure }))
            ekraniAc()
            assertTrue("çalma ilerlemedi", ilerleme > 10)
            assertTrue("kesinti $kesinti sn", kesinti < 0.5)
            ana { vm.back() }
        }
    }

    @Test fun dozeZorlamasindaDinleSurer() {
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            val vm = dinleBaslat(s, tempo = 50)
            kabuk("input keyevent 26")
            Thread.sleep(1000)
            log("E4 doze " + kabuk("dumpsys deviceidle force-idle").trim())
            val (kesinti, ilerleme) = kesintiOlc(vm, 30)
            log("E4 dinle_doze en_buyuk_kesinti_sn=%.2f ilerleme_sn=%.1f".format(kesinti, ilerleme))
            kabuk("dumpsys deviceidle unforce"); ekraniAc()
            assertTrue(ilerleme > 10)
            assertTrue("kesinti $kesinti sn", kesinti < 0.5)
            ana { vm.back() }
        }
    }

    @Test fun soyleKilitliykenKayitKesintisiz() {
        ins.uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.RECORD_AUDIO)
        ParcaliKayit.kok(ctx.filesDir).deleteRecursively()
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            lateinit var vm: AppViewModel
            s.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
            ana { vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID }) }
            assertTrue(bekle(20) { ana { vm.screen == Screen.Piece } })
            ana { vm.updatePrefs(vm.prefs.copy(tempoPercent = 50)) }
            // Enjekte ses: gerçek zamanda 440 Hz (emülatörde mikrofon yok)
            var n0 = 0L
            ana { vm.testMikrofonu = MikrofonKaynagi { buf, off, n, _ ->
                for (i in 0 until n) buf[off + i] = (8000 * sin(2 * PI * 440 * (n0 + i) / PracticeEngine.IN_RATE)).toInt().toShort()
                n0 += n; Thread.sleep(n * 1000L / PracticeEngine.IN_RATE); n } }
            ana { vm.startSession(Mode.SING, SoyleYolu.ESLIKSIZ) }
            assertTrue(bekle(20) { ana { vm.screen == Screen.Practice } })
            assertTrue("mikrofon servisi", bekle(10) { KayitServisi.calisiyor })
            Thread.sleep(3000)
            kabuk("input keyevent 26") // kilitle
            Thread.sleep(20_000)
            val serviskilitli = KayitServisi.calisiyor
            ekraniAc()
            Thread.sleep(3000)
            val k = ParcaliKayit.yarimKalanlar(ctx.filesDir).first()
            ana { vm.stopSession(abandon = true) } // parçalar kapanır ve silinir; önce oku
            val o = ParcaliKayit.oku(k)
            val bosluk = o?.bloklar?.zipWithNext { a, b -> b.second - a.second }?.maxOrNull() ?: 0.0
            val blokSn = PracticeEngine.HOP.toDouble() / PracticeEngine.ANALYSIS_RATE
            log("E4 soyle_kilitli parca_sn=%.1f en_buyuk_aralik_ms=%.1f blok_ms=%.1f servis_kilitliyken=%s".format(
                o?.sureSn ?: 0.0, bosluk * 1000, blokSn * 1000, serviskilitli))
            assertTrue(serviskilitli)
            assertTrue("kayıt ${o?.sureSn} sn", (o?.sureSn ?: 0.0) > 20)
            // Kayıp örnek yok: art arda blokların eser zamanı farkı bir blok süresi (mikrofon okuması gerçek zamanlı)
            assertTrue("blok arası ${bosluk * 1000} ms", bosluk < 2.5 * blokSn)
            assertTrue("oturum bitince parçalar silinir", bekle(3) { !k.exists() })
        }
    }

    private fun pdf(sayfa: Int, ad: String): File {
        val testCtx = ins.context
        val png = File(ctx.cacheDir, "tabi.png").apply { testCtx.assets.open("tabi.png").use { i -> outputStream().use { i.copyTo(it) } } }
        val bmp = BitmapFactory.decodeFile(png.path)
        val h = (595L * bmp.height / bmp.width).toInt()
        val f = File(ctx.cacheDir, ad)
        PdfDocument().apply {
            repeat(sayfa) { i ->
                val p = startPage(PdfDocument.PageInfo.Builder(595, h + 40, i + 1).create())
                // Sayfalar birbirinden biraz farklı (kayık): her sayfanın portesi ayrı okunur
                p.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 8 * i, 595, h + 8 * i), null)
                finishPage(p)
            }
            f.outputStream().use { writeTo(it) }; close()
        }
        bmp.recycle()
        return f
    }

    @Test fun omrIsiKesilinceKaldigiYerdenSurer() {
        val girdi = Uri.fromFile(pdf(3, "e4-omr.pdf"))
        val kesik = AgirIsler.omrHazirla(ctx, listOf(girdi), pdf = true, baslik = "E4 kesik", id = "omr-e4-kesik")
        val tam = AgirIsler.omrHazirla(ctx, listOf(girdi), pdf = true, baslik = "E4 tam", id = "omr-e4-tam")
        // 2. sayfa okunurken iş durdurulur (süreç ölümü benzetimi: kullanıcı iptali değil)
        var etiket = ""
        val kesildi = runCatching { AgirIsler.calistir(ctx, kesik, durdu = { etiket.startsWith("Sayfa 2 /") }) { _, l -> etiket = l } }
            .exceptionOrNull() is AgirIsler.Kesildi
        assertTrue("iş kesilmedi", kesildi)
        val log = File(AgirIsler.klasor(ctx, kesik), "okumalar.log")
        val ilk = log.readLines().size
        val son = AgirIsler.calistir(ctx, kesik)
        val yeniden = log.readLines().count { it.startsWith("2 ") }
        val tamSon = AgirIsler.calistir(ctx, tam)
        val tamOkuma = File(AgirIsler.klasor(ctx, tam), "okumalar.log").readLines().size
        log("E4 omr_kesinti ilk_calisma_porte=$ilk ikinci_calisma_porte=$yeniden tam_okuma_porte=$tamOkuma sonuc=$son")
        assertTrue(son is AgirIsler.Son.Tamam && tamSon is AgirIsler.Son.Tamam)
        son as AgirIsler.Son.Tamam; tamSon as AgirIsler.Son.Tamam
        assertEquals(3, son.okunan)
        // İş ikiye bölündü ama toplam model okuması kesintisiz okumayla aynı: hiçbir porte iki kez okunmadı (M-E4.4)
        assertEquals(tamOkuma, ilk + yeniden)
        // Sonuç kesintisiz okumayla aynı (idempotent, kontrol noktası sonucu değiştirmez)
        val lib = Library(ctx)
        assertEquals(com.notauyumu.core.paket.ScoreCodec.encode(lib.load(tamSon.eserId).copy(title = "")), com.notauyumu.core.paket.ScoreCodec.encode(lib.load(son.eserId).copy(title = "")))
        // İkinci kez koşsa da yeni eser çıkmaz
        assertEquals(son, AgirIsler.calistir(ctx, kesik))
        listOf(son.eserId, tamSon.eserId).forEach { lib.delete(it) }
        AgirIsler.temizle(ctx, kesik); AgirIsler.temizle(ctx, tam)
    }
}
