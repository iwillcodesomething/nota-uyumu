package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * G7 A3: tempo sıçramasının olduğu ölçülerde, iki yandaki güçlü çapalar arasında kısıtlı (eğim 0,7–1,4) yerel yeniden
 * hizalama. Sentetik: tek parti, çeyrekler (D3/D4 sırayla), notada ve kayıtta 0,5 sn/çeyrek. 4. ölçünün ilk notasında
 * kayıttaki gerçek başlangıç zayıf (0,6), 0,4 sn önce aynı perdede güçlü sahte tepe var (0,9) ve aynı karede bir oktav pes
 * perdede başlangıç (oktav sızıntısı): eski çapa zinciri sahte tepeye oturur, 3→4 temposu ×0,67 sıçrar.
 */
class YerelHizalamaTest {
    private val fps = 1.0 / (BasicPitch.frameToTime(1) - BasicPitch.frameToTime(0))

    @After fun sifirla() { ScoreAligner.yerelHizalama = true }

    private fun eser(spq: (Double) -> Double): Score {
        val olcu = 6
        val notalar = (0 until olcu * 4).map { q -> Note(if (q % 2 == 0) 50 else 62, spq(q.toDouble()), spq(q + 1.0) - spq(q.toDouble()), q / 4 + 1, chordGroup = q) }
        val m = (0 until olcu).map { i -> Measure(i + 1, "${i + 1}", spq(4.0 * i), spq(4.0 * i + 4), (0 until 4).map { spq(4.0 * i + it) }, 4.0) }
        return Score("deneme", null, listOf(VoiceLine("b", "Bas", "Bas", notalar)), m, 120.0, fromRecording = true)
    }

    private fun etkinlik(tepeler: List<Triple<Double, Int, Float>>, sure: Double): BasicPitch.Activations {
        val n = (sure * fps).toInt() + 10
        val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        for ((t, midi, v) in tepeler) {
            val f = (0 until n).minBy { abs(BasicPitch.frameToTime(it) - t) }
            onset[f][midi - BasicPitch.MIDI_OFFSET] = v
        }
        return BasicPitch.Activations(n, note, onset)
    }

    private fun sahteTepeli(): Pair<Score, BasicPitch.Activations> {
        val s = eser { it * 0.5 }
        val tepeler = ArrayList<Triple<Double, Int, Float>>()
        for (n in s.lines[0].notes) {
            val q = (n.startSec / 0.5).toInt()
            if (q == 12) {
                // Gerçek başlangıç zayıf; 0,4 sn önce güçlü tepe ve aynı karede bir oktav pesteki perdede başlangıç (oktav sızıntısı)
                tepeler += Triple(n.startSec, n.midi, 0.6f)
                tepeler += Triple(n.startSec - 0.4, n.midi, 0.9f)
                tepeler += Triple(n.startSec - 0.4, n.midi - 12, 0.6f)
            } else tepeler += Triple(n.startSec, n.midi, 0.8f)
        }
        return s to etkinlik(tepeler, s.durationSec + 1)
    }

    @Test
    fun sahteTepeSicramasiYereldeDuzelir() {
        val (s, act) = sahteTepeli()
        ScoreAligner.yerelHizalama = false
        val eski = ScoreAligner.refineOnsets(s, act, window = 0.45)
        assertTrue("ön koşul: eski zincir sıçrama üretir", KayitAnalizi.tempoSicramalari(eski).isNotEmpty())
        ScoreAligner.yerelHizalama = true
        val yeni = ScoreAligner.refineOnsets(s, act, window = 0.45)
        assertEquals(emptyList<Any>(), KayitAnalizi.tempoSicramalari(yeni).map { "${it.olcuBas}→${it.olcuBit}" })
        assertEquals(6.0, yeni.lines[0].notes[12].startSec, 0.03)
        // Bölgenin dışındaki notalar değişmez
        for (i in listOf(0, 4, 11, 13, 20, 23)) assertEquals(eski.lines[0].notes[i].startSec, yeni.lines[0].notes[i].startSec, 1e-9)
    }

    @Test
    fun guclu_kanitli_gercek_tempo_degisimi_korunur() {
        // 4. ölçüden sonra gerçekten yavaşlıyor (0,5 → 0,8 sn/çeyrek), bütün başlangıçlar güçlü: sıçrama kalmalı
        val notaZ = eser { it * 0.5 }
        fun kayitZ(q: Double) = if (q <= 12) q * 0.5 else 6.0 + (q - 12) * 0.8
        val kayit = eser(::kayitZ)
        val act = etkinlik(kayit.lines[0].notes.map { Triple(it.startSec, it.midi, 0.8f) }, kayit.durationSec + 1)
        // Hizalamanın kaba sonucu kayda yakın (ölçü sınırları kayıttan), ince ayar çapaları gerçek başlangıçlara oturur
        val yeni = ScoreAligner.refineOnsets(kayit, act)
        assertTrue(KayitAnalizi.tempoSicramalari(yeni).any { it.olcuBas == "3" && it.olcuBit == "4" })
        for ((a, b) in yeni.lines[0].notes.zip(kayit.lines[0].notes)) assertEquals(b.startSec, a.startSec, 0.03)
        assertEquals(notaZ.lines[0].notes.size, yeni.lines[0].notes.size)
    }
}
