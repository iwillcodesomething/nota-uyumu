package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.paket.MusicXmlWriter
import org.junit.Test
import java.io.File

/**
 * OMR karşılaştırması (docs/OMR-ARASTIRMA.md): OMR_OLCUM_DIR ortam değişkeni verilirse oradaki her PNG/JPG'yi
 * uygulamanın kendi OMR hattıyla (homr 566 Kotlin aktarımı + StaffFinder) okur ve sonucu
 * OMR_OLCUM_DIR/cikti/kotlin566/<ad>.musicxml olarak yazar; süreyi <ad>.sure dosyasına yazar.
 * Değişken yoksa hiçbir şey yapmaz (normal test çalıştırmasında atlanır).
 */
class OmrOlcumTest {
    @Test
    fun olcumCiktisiUret() {
        val dir = System.getenv("OMR_OLCUM_DIR")?.let(::File)?.takeIf { it.isDirectory } ?: return
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
        val out = File(dir, "cikti/kotlin566").apply { mkdirs() }
        HomrModel(f("encoder.onnx"), f("decoder.onnx")).use { m ->
            dir.listFiles { x -> x.extension.lowercase() in setOf("png", "jpg", "jpeg") }!!.sorted().forEach { img ->
                val t = System.currentTimeMillis()
                val txt = runCatching {
                    val s = OmrPipeline.read(img.nameWithoutExtension, listOf(loadGray(img)), OmrPipeline.Reader { m.read(it) }) { _, _ -> }
                    MusicXmlWriter.write(s)
                }.getOrElse { println("${img.name}: ${it.message}"); null }
                val sec = (System.currentTimeMillis() - t) / 1000.0
                if (txt != null) File(out, img.nameWithoutExtension + ".musicxml").writeText(txt)
                File(out, img.nameWithoutExtension + ".sure").writeText("%.1f".format(java.util.Locale.ROOT, sec))
                println("kotlin566 ${img.name}: ${"%.1f".format(sec)} sn")
            }
        }
    }
}
