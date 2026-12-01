package com.notauyumu.core

import com.notauyumu.core.align.HizalamaGuveni
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * GOREV-3-EK §2.1: ölçü başına hizalama güveni. Yapay bir parti ve ondan "boyanmış" bir kayıt (Basic Pitch
 * etkinlikleri) kullanılır; eserin kayda doğru oturtulduğu ölçüler güvenilir, yanlış yere oturtulanlar güvensiz çıkmalı.
 */
class HizalamaGuveniTest {
    private val frame = 256.0 / 22050
    private val time = { f: Int -> f * frame }

    /** 16 ölçü, 4/4, ♩=100; ölçü başına dört farklı perdeli nota (ölçüden ölçüye farklı ezgi). */
    private fun parti(): Score {
        val rnd = Random(11)
        val beat = 0.6
        val ms = (0 until 16).map { i -> Measure(i + 1, "${i + 1}", i * 4 * beat, (i + 1) * 4 * beat, (0 until 4).map { (i * 4 + it) * beat }, 4.0) }
        val scale = intArrayOf(0, 2, 4, 5, 7, 9, 11)
        var g = 0
        val notes = (0 until 64).map { k ->
            val d = rnd.nextInt(0, 7)
            Note(60 + scale[d], k * beat, beat, k / 4 + 1, null, ++g)
        }
        return Score("Yapay", null, listOf(VoiceLine("a", "Alto", "Alto", notes)), ms, 100.0, fromRecording = true)
    }

    /** Eserin notalarını kayda boyar: notanın perdesinde 0,85 etkinlik, başında başlangıç tepesi; biraz gürültü. */
    private fun boya(s: Score): BasicPitch.Activations {
        val rnd = Random(5)
        val n = ((s.durationSec + 0.5) / frame).toInt()
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) { rnd.nextFloat() * 0.08f } }
        val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) { rnd.nextFloat() * 0.05f } }
        for (x in s.lines.flatMap { it.notes }) {
            val p = x.midi - BasicPitch.MIDI_OFFSET
            val a = (x.startSec / frame).toInt(); val b = ((x.startSec + x.durationSec) / frame).toInt()
            for (f in a until minOf(b, n)) note[f][p] = 0.85f
            for (f in a until minOf(a + 3, n)) onset[f][p] = 0.8f
        }
        return BasicPitch.Activations(n, note, onset)
    }

    @Test
    fun dogruHizalananOlculerGuvenilir() {
        val s = parti()
        val g = HizalamaGuveni.isaretle(s, boya(s), time = time)
        assertTrue(g.measures.joinToString { "%.2f".format(it.guven) }, g.measures.all { OlcuGuveni.guvenilir(it) && it.guven != null })
    }

    @Test
    fun yanlisYereOturanBolumGuvensiz() {
        val s = parti()
        val act = boya(s)
        // Hizalama 9–12. ölçülerin yerine 5–8'i koymuş (kayıt 5–8'i tekrar etmiş sanılmış): içerik kayıtla uyuşmaz
        val kaydir = 4 * 4 * 0.6
        val notes = s.lines[0].notes.filter { it.measureIndex !in 9..12 } +
            s.lines[0].notes.filter { it.measureIndex in 5..8 }.map { it.copy(startSec = it.startSec + kaydir, measureIndex = it.measureIndex + 4) }
        val ms = s.measures.map { if (it.index in 9..12) it.copy(label = "${it.index - 4}") else it }
        val yanlis = s.copy(lines = listOf(s.lines[0].copy(notes = notes.sortedBy { it.startSec })), measures = ms)
        val g = HizalamaGuveni.isaretle(yanlis, act, time = time)
        val guven = g.measures.map { it.guven ?: 1.0 }
        assertTrue("9–12 güvensiz olmalı: $guven", (9..12).all { !OlcuGuveni.guvenilir(g.measures[it - 1]) })
        assertTrue("uzaktaki ölçüler güvenilir olmalı: $guven", ((1..6) + (15..16)).all { OlcuGuveni.guvenilir(g.measures[it - 1]) })
    }

    @Test
    fun ozelliklerTanimaUyar() {
        val s = parti()
        val act = boya(s)
        // 8. ölçü yarı süreye sıkışmış (tempo ×2), 9. ölçü uzamış: tempo özelliği ≥ 1 (akla yatkın değil)
        val d = 4 * 0.6
        val ms = s.measures.map { m ->
            when (m.index) {
                8 -> m.copy(endSec = m.startSec + d / 2.5)
                9 -> m.copy(startSec = m.startSec - d + d / 2.5)
                else -> m
            }
        }
        val o = HizalamaGuveni.ozellikler(s.copy(measures = ms), act, time = time)
        assertTrue("tempo 8: ${o[7]?.tempo}", o[7]!!.tempo >= 1.0)
        assertTrue("tempo 3: ${o[2]?.tempo}", o[2]!!.tempo < 0.5)
        // Doğru oturan ölçülerde kroma benzerliği yüksek, başlangıçlar bulunur, form sıçraması yok
        assertTrue(o[2]!!.kroma > 0.8)
        assertEquals(1.0, o[2]!!.onset, 1e-9)
        assertEquals(0.0, o[2]!!.sicrama, 1e-9)
        // Sıçramanın iki yanındaki ölçüler sıçramaya yakın
        val atlamali = s.copy(measures = s.measures.map { if (it.index >= 9) it.copy(label = "${it.index - 4}") else it })
        val o2 = HizalamaGuveni.ozellikler(atlamali, act, time = time)
        assertEquals(1.0, o2[7]!!.sicrama, 1e-9); assertEquals(1.0, o2[8]!!.sicrama, 1e-9)
        assertTrue(o2[0]!!.sicrama < 0.2)
    }
}
