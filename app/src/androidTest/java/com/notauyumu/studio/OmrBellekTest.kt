package com.notauyumu.studio

import android.content.ComponentCallbacks2
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PageLoader
import com.notauyumu.studio.ui.AppViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.concurrent.thread

/**
 * G7 §4.4: nota okuma belleği. 24 sayfalık PDF (telifsiz tabi.png sayfası 24 kez) uygulamanın gerçek yoluyla okunur
 * (PdfRenderer → sayfa sayfa OMR → kayıt). CI'da 2 GB RAM'li emülatör profilinde ayrı adımda çalışır
 * (.github/workflows/cihaz-testi.yml, "emulator-2gb"). Sonuçlar NU_TEST satırlarında.
 * Hedef: tepe PSS ≤ 300 MB (ölçülür ve NU_TEST'e yazılır; aşılırsa uyarı). Testin kalma sınırı K-038 ENGEL'de kabul edilen
 * ≤ 544 MB (K-077). Çökme yok; düşük bellek uyarısında okuma durur, okunan sayfalar kaydedilir, kullanıcıya söylenir.
 */
@RunWith(AndroidJUnit4::class)
class OmrBellekTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private val testCtx = ins.context
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }
    private fun <T> ana(f: () -> T): T { var r: T? = null; ins.runOnMainSync { r = f() }; @Suppress("UNCHECKED_CAST") return r as T }

    private fun pdf(sayfa: Int): File {
        val png = File(ctx.cacheDir, "tabi.png").apply { testCtx.assets.open("tabi.png").use { i -> outputStream().use { i.copyTo(it) } } }
        val bmp = BitmapFactory.decodeFile(png.path)
        val h = (595L * bmp.height / bmp.width).toInt()
        val f = File(ctx.cacheDir, "uzun-$sayfa.pdf")
        PdfDocument().apply {
            repeat(sayfa) { i ->
                val p = startPage(PdfDocument.PageInfo.Builder(595, h, i + 1).create())
                p.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, 595, h), null)
                finishPage(p)
            }
            f.outputStream().use { writeTo(it) }; close()
        }
        bmp.recycle()
        return f
    }

    private fun pssMb(): Int = (Debug.getPss() / 1024).toInt()

    /** [blok] sürerken PSS'in tepesi (MB; 100 ms'de bir). */
    private fun <T> pssTepe(blok: () -> T): Pair<T, Int> {
        var tepe = pssMb(); var sur = true
        val izci = thread(isDaemon = true) { while (sur) { tepe = maxOf(tepe, pssMb()); Thread.sleep(100) } }
        try { return blok() to tepe } finally { sur = false; izci.join() }
    }

    @Test fun yirmiDortSayfaCokmedenOkunur() {
        val am = ctx.getSystemService(android.app.ActivityManager::class.java)
        val mi = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val uri = Uri.fromFile(pdf(24))
        val lib = Library(ctx)
        val bas = pssMb()
        val t0 = System.currentTimeMillis()
        val (sonuc, tepe) = pssTepe {
            PageLoader.pdfKaynagi(ctx, uri).use { k -> lib.importScanned("Uzun PDF", k.sayi, k::sayfa, { false }) { _, _ -> } }
        }
        val sn = (System.currentTimeMillis() - t0) / 1000.0
        val s = lib.load(sonuc.entry.id)
        log("G7 omr_24_sayfa toplam_ram=%d MB pss_once=%d MB pss_tepe=%d MB sure=%.0f sn olcu=%d okunan=%d/%d".format(
            mi.totalMem shr 20, bas, tepe, sn, s.measures.size, sonuc.okunanSayfa, sonuc.toplamSayfa))
        assertEquals(24, sonuc.okunanSayfa)
        assertTrue("ölçü yok", s.measures.isNotEmpty() && s.measures.size % 24 == 0)
        // K-038 ENGEL / K-077: 300 MB hedef olarak ölçülüp raporlanır; testin kalma sınırı K-038'de kabul edilen 544 MB
        if (tepe > 300) log("G7 omr_24_sayfa UYARI tepe PSS $tepe MB hedefi aşıyor (hedef ≤ 300, K-038 kabul sınırı ≤ 544)")
        else log("G7 omr_24_sayfa tepe PSS $tepe MB hedef ≤ 300 içinde")
        assertTrue("tepe PSS $tepe MB (K-038 ENGEL kabul sınırı ≤ 544; hedef 300)", tepe <= 544)
    }

    @Test fun dusukBellekUyarisindaDururSayfalarKorunurKullaniciyaSoylenir() {
        val uri = Uri.fromFile(pdf(24))
        val vm = ana { AppViewModel(ctx.applicationContext as android.app.Application) }
        val once = ana { vm.entries.size }
        val onceIdler = ana { vm.entries.map { it.id }.toSet() }
        ana { vm.korist.hazirlayanAyarla(true); vm.importScanned(listOf(uri), PageLoader.Kind.PDF) }
        // 3. sayfa okunurken sistem "bellek azalıyor" der
        val t0 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t0 < 600_000 && ana { vm.importProgress?.second?.startsWith("Sayfa 3 ") != true && vm.importProgress != null }) Thread.sleep(50)
        ana { (ctx.applicationContext as android.app.Application).onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) }
        while (System.currentTimeMillis() - t0 < 600_000 && ana { vm.importProgress != null }) Thread.sleep(100)
        val ileti = ana { vm.message }
        log("G7 dusuk_bellek ileti=\"$ileti\"")
        assertNotNull(ileti)
        assertTrue(ileti!!, ileti.contains("belleği azaldığı için okuma durdu") && ileti.contains("24 sayfanın ilk 3 sayfası"))
        // Okunan sayfalar eser olarak kaydedildi ve açıldı
        assertEquals(once + 1, ana { vm.entries.size })
        val yeniId = ana { vm.entries.map { it.id } }.single { it !in onceIdler }
        // Eser ağır işin sonucunda açılır; openPiece notayı arka planda yükler, piece ilerleme kapandıktan biraz sonra gelir.
        // Açılan eserin okunan eser olduğu kimlikle denetlenir.
        val t1 = System.currentTimeMillis()
        while (System.currentTimeMillis() - t1 < 30_000 && ana { vm.piece?.entry?.id != yeniId }) Thread.sleep(100)
        val p = ana { vm.piece }
        assertEquals("okunan eser açılmadı", yeniId, p?.entry?.id)
        p!!
        // Sayfalardan okunan ölçüler yazılı notadadır (p.yazili). p.score çalınma sırasıdır (Görev 3 A, Library.calinacak:
        // form açılmış, tekrarlar iki kez); sayfa başı ölçü denetimi yazılı nota üzerinden yapılır.
        val s = p.yazili
        log("G7 dusuk_bellek eser=$yeniId yazili_olcu=${s.measures.size} calinan_olcu=${p.score.measures.size} form=${s.form}")
        assertTrue("ölçü ${s.measures.size}", s.measures.isNotEmpty() && s.measures.size % 3 == 0)
    }
}
