package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * G5 T7, sentetik: hizalamada "notada yok" durumları (kaydın başında/sonunda notada olmayan bölüm), gözlenemeyen ölçü
 * sınırlarının müzik zamanında yerleşmesi ve tempo sıçraması tanımı.
 */
class NotadaYokTest {
    private fun file(rel: String) = listOf("../$rel", rel).map(::File).first { it.exists() }
    private val eser = MusicXmlParser.parse(file("app/src/main/assets/isinma-korali.musicxml").readBytes())
    private val sr = BasicPitch.SAMPLE_RATE

    private fun sesi(s: Score): FloatArray {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        val r = SynthRenderer(sr, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { out += it }
        return out.toFloatArray()
    }

    private fun etkinlik(x: FloatArray) = OrtBasicPitchModel(file("app/src/main/assets/basic-pitch/nmp.onnx").readBytes()).use { BasicPitch.run(it, x) }

    /**
     * Kaydın başında notada olmayan bir giriş (eserin ilk 4 ölçüsü tritonla aktarılmış: kroması nota ile uyuşmaz) ve sonunda
     * notada olmayan bir kuyruk var. Giriş ve kuyruk hiçbir ölçüye bağlanmaz ("notada yok"), ölçü yolu 1'den sona düz gider,
     * tempo sıçraması yok.
     */
    @Test
    fun girisVeKuyrukNotayaBaglanmaz() {
        val bas = eser.measures[4].startSec
        fun parca(s: Score, a: Double, b: Double, kay: Int) = s.copy(lines = s.lines.map { l ->
            l.copy(notes = l.notes.filter { it.startSec >= a - 1e-6 && it.startSec < b - 1e-6 }.map { it.copy(midi = it.midi + kay, startSec = it.startSec - a) })
        }, measures = s.measures.filter { it.startSec >= a - 1e-6 && it.startSec < b - 1e-6 }.map { it.copy(startSec = it.startSec - a, endSec = it.endSec - a, beats = it.beats.map { b0 -> b0 - a }) })
        val giris = sesi(parca(eser, 0.0, bas, 6))
        val govde = sesi(eser)
        val kuyruk = sesi(parca(eser, 0.0, bas, 6))
        val ses = giris + govde + kuyruk
        val act = etkinlik(ses)
        val es = KayitAnalizi.eslesme(eser, act)!!
        val o = KayitAnalizi.analiz(eser, act, es = es)!!
        val girisSn = giris.size.toDouble() / sr; val kuyrukBas = (giris.size + govde.size).toDouble() / sr
        val yok = es.match.alignment.notadaYok
        println("NOTADAYOK giriş %.1f sn, kuyruk %.1f sn; notada yok: ${yok.joinToString { "%.1f–%.1f".format(it.start, it.endInclusive) }}; yol ${o.eser.measures.map { it.label }}; ilk ölçü %.2f"
            .format(girisSn, kuyrukBas, o.eser.measures.first().startSec))
        assertEquals(eser.measures.map { it.label }, o.eser.measures.map { it.label })
        assertTrue("giriş notada yok sayılmalı: $yok", yok.any { it.start < 1.0 && it.endInclusive > girisSn - 1.0 })
        assertTrue("kuyruk notada yok sayılmalı: $yok", yok.any { it.start < kuyrukBas + 1.0 && it.endInclusive > kuyrukBas + 2.0 })
        assertTrue("ilk ölçü ${o.eser.measures.first().startSec}", abs(o.eser.measures.first().startSec - girisSn) < 0.3)
        assertEquals(0, o.sicramalar.size)
    }

    private fun olcu(i: Int, a: Double, b: Double) = Measure(i, "$i", a, b, listOf(a), 4.0)

    /** Kaydın son ölçüsünün sonu gözlenmez (tutulan ses kaydın sonuna dek sürer): uzun son ölçü sıçrama sayılmaz; ortadaki sayılır. */
    @Test
    fun sonOlcuSicramaSayilmaz() {
        val ms = listOf(olcu(1, 0.0, 2.0), olcu(2, 2.0, 4.0), olcu(3, 4.0, 5.0), olcu(4, 5.0, 7.0), olcu(5, 7.0, 12.0))
        val s = Score("t", null, emptyList(), ms, 120.0)
        val sic = KayitAnalizi.tempoSicramalari(s)
        assertEquals(listOf("2" to "3", "3" to "4"), sic.map { it.olcuBas to it.olcuBit })
    }

    /** Kayıtta var sayılan parti: uyumu yetse de gücü en güçlü partininkinin [KayitAnalizi.GUC_ORANI] katından azsa yok. */
    @Test
    fun zayifPartiVarSayilmaz() {
        val l = { id: String -> VoiceLine(id, id, id, emptyList()) }
        val s = Score("t", null, listOf(l("bas"), l("tenor"), l("alto")), emptyList(), 120.0)
        val v = KayitAnalizi.varolanPartiler(s, mapOf("bas" to 0.98, "tenor" to 0.57, "alto" to 0.2), mapOf("bas" to 0.8, "tenor" to 0.33, "alto" to 0.2))
        assertEquals(listOf("bas"), v.map { it.id })
        val tutti = KayitAnalizi.varolanPartiler(s, mapOf("bas" to 0.9, "tenor" to 0.7, "alto" to 0.8), mapOf("bas" to 0.73, "tenor" to 0.38, "alto" to 0.5))
        assertEquals(listOf("bas", "tenor", "alto"), tutti.map { it.id })
    }
}
