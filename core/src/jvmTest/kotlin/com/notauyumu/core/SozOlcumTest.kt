package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.GrayImage
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.omr.SozOkuyucu
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File

/**
 * G5 T11 ölçümü (yerel, DENEYSEL; K-019 gereği uygulamada yazı okuma yok). SOZ_DIZIN ve SOZ_ESER verilirse eserin
 * sayfalarını homr (önbellek: BAG_DIZIN/homr ya da SOZ_DIZIN/homr) ve Tesseract hece okuyucusuyla okur; her hattın
 * notalarını [ölçü, midi, hece] olarak SOZ_DIZIN/soz/<eser>.json'a yazar. Karşılaştırma `scripts/soz_olcum.py`.
 */
class SozOlcumTest {
    @Test
    fun sozOlcumu() {
        val cikis = System.getenv("SOZ_DIZIN")?.let(::File) ?: return
        val eserler = System.getenv("SOZ_ESER")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: return
        val dil = System.getenv("SOZ_DIL") ?: "tur"
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.exists() }
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
        File(cikis, "soz").mkdirs()
        if (System.getenv("SOZ_AYRINTI") != null) SozOkuyucu.ayrinti = { println("SOZ| $it") }
        val onbellek = System.getenv("BAG_DIZIN")?.let { File(it, "homr") } ?: File(cikis, "homr")
        HomrModel(f("encoder.onnx"), f("decoder.onnx")).use { m ->
            val okuyucu = OmrBagOlcumTest.onbellekli(onbellek, m)
            for (ad in eserler) {
                val pages = File(ozel, "cikti/sayfalar/$ad").listFiles { x -> x.extension == "png" }!!.sorted().map { loadGray(it) }
                val t = System.nanoTime()
                val s = OmrPipeline.read(ad, pages, okuyucu, soz = TesseractHece(dil))
                File(cikis, "soz/$ad.json").writeText(Json.write(s.lines.map { l ->
                    linkedMapOf("id" to l.id, "ad" to l.name, "notalar" to l.notes.map { listOf(it.measureIndex, it.midi, it.lyric) })
                }))
                println("SOZ $ad: ${s.lines.sumOf { l -> l.notes.count { it.lyric != null } }} heceli nota, ${(System.nanoTime() - t) / 1e9} sn")
            }
        }
    }

    /** Tesseract komut satırı, tek sözcük kipi (--psm 8); tek iş parçacığı (paylaşımlı makinede OpenMP beklemesi olmasın). */
    class TesseractHece(private val dil: String) : SozOkuyucu.HeceOkuyucu {
        override fun hecele(metin: String): List<String> = if (dil.startsWith("tur")) SozOkuyucu.turkceHecele(metin) else listOf(metin)

        override fun oku(img: GrayImage): String {
            // Küçük kırpıntılar çift doğrusal büyütülür (harf boyu ~40 piksel) ve beyaz kenar eklenir
            val k = maxOf(1.0, 64.0 / maxOf(1, img.height))
            val b = img.resized((img.width * k).toInt().coerceAtLeast(1), (img.height * k).toInt().coerceAtLeast(1))
            val pad = 16
            val bi = java.awt.image.BufferedImage(b.width + 2 * pad, b.height + 2 * pad, java.awt.image.BufferedImage.TYPE_BYTE_GRAY)
            for (y in 0 until bi.height) for (x in 0 until bi.width) {
                val sx = x - pad; val sy = y - pad
                bi.raster.setSample(x, y, 0, if (sx < 0 || sy < 0 || sx >= b.width || sy >= b.height) 255 else b[sx, sy])
            }
            val tmp = File.createTempFile("hece", ".png"); javax.imageio.ImageIO.write(bi, "png", tmp)
            return try {
                val pb = ProcessBuilder("tesseract", tmp.path, "stdout", "-l", dil, "--psm", if (img.width < 0.9 * img.height) "10" else "8").redirectError(ProcessBuilder.Redirect.DISCARD)
                pb.environment()["OMP_THREAD_LIMIT"] = "1"
                val p = pb.start()
                val out = p.inputStream.bufferedReader().readText(); p.waitFor()
                out.trim().replace(Regex("\\s+"), "")
            } catch (e: Exception) { "" } finally { tmp.delete() }
        }
    }
}
