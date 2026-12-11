package com.notauyumu.core.omr

import org.junit.Test
import java.io.File

/** K-095 tanı (yalnız eğitim yarısının bant dökümleri): TANI_BANT=<png,...> TANI_U=<u>; ölçüm değil. */
class TempoRakamTaniDokum {
    @Test
    fun dokum() {
        val l = System.getenv("TANI_BANT") ?: return
        System.getenv("TANI_ACIK")?.let { if (it == "0") TempoRakamTanici.ayrinti = null else TempoRakamTanici.ayrinti = { println("TANI| $it") } } ?: run { TempoRakamTanici.ayrinti = { println("TANI| $it") } }
        System.getenv("TANI_SIGMA")?.let { TempoRakamTanici.bulanikSigma = it.split(':').map(String::toDouble) }
        System.getenv("TANI_OLCEK")?.let { TempoRakamTanici.olcekler = it.split(':').map(String::toDouble) }
        System.getenv("TANI_ESIK")?.let { val e = it.split(':').map(String::toDouble); TempoRakamTanici.esikEsit = e[0]; TempoRakamTanici.esikRakam = e[1] }
        for (f in l.split(',')) {
            val bi = javax.imageio.ImageIO.read(File(f)); val r = bi.raster
            val g = GrayImage(bi.width, bi.height, ByteArray(bi.width * bi.height) { r.getSample(it % bi.width, it / bi.width, 0).toByte() }); val u = System.getenv("TANI_U")?.toDouble() ?: (g.height / 7.0)
            println("TANI| == $f u=$u")
            println("TANI| ${TempoRakamTanici.oku(g, u, sozcuk = true)}")
        }
        TempoRakamTanici.ayrinti = null; TempoRakamTanici.bulanikSigma = listOf(0.0); TempoRakamTanici.olcekler = listOf(1.0)
    }
}
