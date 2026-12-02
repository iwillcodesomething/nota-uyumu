package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Test
import java.io.File

/** G6 T7 inceleme (yerel; CAPA_KAYIT=<kayıt> CAPA_ESER=<eser> CAPA_ARALIK=a,b sn): aralıktaki aday ve seçilen çapalar, ölçü sınırları, notalar. */
class CapaIncelemeTest {
    @Test
    fun capalar() {
        val ad = System.getenv("CAPA_KAYIT") ?: return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val (a, b) = System.getenv("CAPA_ARALIK")!!.split(',').map { it.toDouble() }
        val eser = System.getenv("CAPA_ESER")!!
        val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eser.json").readText())
        val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
        GercekSesTest.ortamAyarlari()
        ScoreAligner.capaDinleyici = { aday, secilen ->
            aday.filter { it.second in a..b }.forEach { println("CAPA aday ${"%.3f".format(it.first)} → ${"%.3f".format(it.second)}${if (it in secilen) " *" else ""}") }
        }
        val o = KayitAnalizi.analiz(score, act) ?: return
        ScoreAligner.capaDinleyici = null
        o.eser.measures.filter { it.endSec > a && it.startSec < b }.forEach { println("CAPA ölçü ${it.label} ${"%.3f".format(it.startSec)}–${"%.3f".format(it.endSec)}") }
        for (l in o.eser.lines.filter { it.id in o.partiler }) l.notes.filter { it.startSec in a..b }.forEach { println("CAPA nota ${l.id} ${it.midi} ${"%.3f".format(it.startSec)}") }
    }
}
