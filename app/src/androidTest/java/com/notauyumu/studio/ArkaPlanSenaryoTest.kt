package com.notauyumu.studio

import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.data.Library
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * EK2 E4: gerçek süreç ölümü senaryosu, iki aşamada (topluca koşulmaz; CI ayrı adımda sırayla çağırır):
 *
 * 1. [a_isBaslat]: 4 sayfalık PDF için nota okuma işi WorkManager kuyruğuna konur; 2. sayfaya gelince test biter.
 *    Enstrümantasyon bitince süreç sistemce öldürülür (ilk ölüm).
 * 2. CI: uygulama açılır (`am start`), ana ekrana dönülür, süreç `am kill` ya da `am force-stop` ile öldürülür.
 * 3. [b_isBitti]: süreç yeniden kurulunca WorkManager işi sürdürür; iş biter (M-E4.3), 4 sayfa okunur ve her yeniden
 *    başlamada modelden yeniden geçen porte sayısı en çok bir sayfanınki kadardır (M-E4.4).
 *
 * Senaryo adı `-e senaryo kill|force` ile verilir (iş kimliği ondan türer).
 */
@RunWith(AndroidJUnit4::class)
class ArkaPlanSenaryoTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val ctx = ins.targetContext
    private val senaryo = InstrumentationRegistry.getArguments().getString("senaryo") ?: "kill"
    private val id = "omr-senaryo-$senaryo"
    private fun log(m: String) { Log.i("NU_TEST", m); println("NU_TEST $m") }

    private fun pdf(sayfa: Int): File {
        val png = File(ctx.cacheDir, "tabi.png").apply { ins.context.assets.open("tabi.png").use { i -> outputStream().use { i.copyTo(it) } } }
        val bmp = BitmapFactory.decodeFile(png.path)
        val h = (595L * bmp.height / bmp.width).toInt()
        val f = File(ctx.cacheDir, "senaryo-$senaryo.pdf")
        PdfDocument().apply {
            repeat(sayfa) { i ->
                val p = startPage(PdfDocument.PageInfo.Builder(595, h + 40, i + 1).create())
                p.canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 8 * i, 595, h + 8 * i), null)
                finishPage(p)
            }
            f.outputStream().use { writeTo(it) }; close()
        }
        bmp.recycle()
        return f
    }

    @Test fun a_isBaslat() {
        AgirIsler.temizle(ctx, id)
        AgirIsler.omrHazirla(ctx, listOf(Uri.fromFile(pdf(4))), pdf = true, baslik = "E4 $senaryo", id = id)
        assertTrue(AgirIsler.kuyrugaAl(ctx, id))
        val son = System.currentTimeMillis() + 600_000
        while (System.currentTimeMillis() < son) {
            val d = AgirIsler.durumlar.value[id]
            if (d?.etiket?.startsWith("Sayfa 2 /") == true) break
            Thread.sleep(200)
        }
        log("E4 senaryo=$senaryo asama=1 etiket=${AgirIsler.durumlar.value[id]?.etiket}")
    }

    @Test fun b_isBitti() {
        val son = System.currentTimeMillis() + 900_000
        var sonuc: AgirIsler.Son? = null
        while (System.currentTimeMillis() < son) { sonuc = AgirIsler.sonuc(ctx, id); if (sonuc != null) break; Thread.sleep(500) }
        val okumalar = File(AgirIsler.klasor(ctx, id), "okumalar.log").takeIf { it.exists() }?.readLines().orEmpty()
        val calismaBasina = okumalar.groupingBy { it.substringBefore(' ').toInt() }.eachCount().toSortedMap()
        val sayfaBasina = (okumalar.size + 3) / 4
        log("E4 senaryo=$senaryo sonuc=$sonuc calisma_basina_porte=$calismaBasina toplam=${okumalar.size}")
        assertTrue("iş bitmedi (M-E4.3)", sonuc is AgirIsler.Son.Tamam)
        assertTrue("4 sayfa", (sonuc as AgirIsler.Son.Tamam).okunan == 4)
        assertTrue("iş en az bir kez kesildi", calismaBasina.size >= 2)
        // İş hiçbir porteyi iki kez okumaz: okuma kayıtlarında tekrar yok (yeniden yapılan model işi ≤ yarım kalan sayfa)
        assertTrue("tekrar okunan porte", okumalar.map { it.substringAfter(' ') }.toSet().size == okumalar.size)
        assertTrue("çalışma başına okuma $calismaBasina", calismaBasina.values.drop(1).all { it <= 4 * sayfaBasina })
        sonuc.eserId?.let { Library(ctx).delete(it) }
        AgirIsler.temizle(ctx, id)
    }
}
