package com.notauyumu.core

import com.notauyumu.core.paket.ScoreCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * GOREV-3-EK §2.1 (DoD 8): hizalama güveni düşük ölçüler puana katılmaz, sonuçta "değerlendirilen ölçü oranı" yazar,
 * bir bölümün yarısından fazlası güvensizse kaydı ve formu kontrol etme önerisi çıkar.
 */
class OlcuGuveniTest {
    private val dusuk = OlcuGuveni.ESIK / 2
    private val yuksek = (OlcuGuveni.ESIK + 1) / 2

    /** 8 ölçü, ölçü başına iki nota; [etiket] ve [guven] ölçü sırasına göre. */
    private fun eser(etiket: List<String>, guven: List<Double?>): Pair<VoiceLine, List<Measure>> {
        val ms = etiket.indices.map { i -> Measure(i + 1, etiket[i], i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0, guven = guven[i]) }
        val notalar = (0 until etiket.size * 2).map { Note(60 + it % 3, it * 1.0, 1.0, it / 2 + 1, null, it + 1) }
        return VoiceLine("a", "Alto", "Alto", notalar) to ms
    }

    /** Güvenilir ölçülerde doğru, güvensiz ölçülerde bir yarım ses yanlış söyler. */
    private fun soyle(line: VoiceLine, ms: List<Measure>) = (0 until (ms.size * 200)).map { i ->
        val t = i * 0.01
        val n = line.notes.first { t >= it.startSec && t < it.endSec }
        val yanlis = !OlcuGuveni.guvenilir(ms[n.measureIndex - 1])
        PitchSample(t, n.midi + if (yanlis) 1.0 else 0.0)
    }

    @Test
    fun guvensizOlculerPuanaKatilmaz() {
        val (line, ms) = eser((1..8).map { "$it" }, listOf(null, yuksek, dusuk, yuksek, yuksek, dusuk, yuksek, yuksek))
        val r = Scorer.evaluate(line, ms, soyle(line, ms), ScoringSettings(adaptTuning = false))
        assertEquals(1.0, r.overall, 1e-9, "güvensiz ölçülerdeki yanlışlar puanı düşürmemeli")
        assertEquals(6.0 / 8, r.degerlendirilenOlcuOrani, 1e-9)
        val disarida = r.notes.filter { it.note.measureIndex == 3 || it.note.measureIndex == 6 }
        assertEquals(4, disarida.size)
        assertTrue(disarida.all { !it.evaluated && it.hizalamaGuvensiz })
        assertTrue(r.measures.none { it.measureIndex == 3 || it.measureIndex == 6 }, "güvensiz ölçü sonuç listesinde olmamalı")
        // Hoparlör oranı (evaluatedRatio) ayrı bir ölçüdür: hizalama güvensizliği puanın gösterilmesini engellemez
        assertEquals(1.0, r.evaluatedRatio, 1e-9)
        assertFalse(r.kayitKontrolOnerilir)
    }

    @Test
    fun guvenBilinmiyorsaHerOlcuDegerlendirilir() {
        val (line, ms) = eser((1..8).map { "$it" }, List(8) { null })
        val r = Scorer.evaluate(line, ms, soyle(line, ms), ScoringSettings(adaptTuning = false))
        assertEquals(1.0, r.degerlendirilenOlcuOrani, 1e-9)
        assertTrue(r.notes.all { it.evaluated && !it.hizalamaGuvensiz })
    }

    @Test
    fun bolumunYarisindanFazlasiGuvensizseKontrolOnerilir() {
        // İki bölüm (tekrar): 1–4, 1–4. İkinci bölümde 3/4 ölçü güvensiz → öneri
        val et = listOf("1", "2", "3", "4", "1", "2", "3", "4")
        assertEquals(listOf(0..3, 4..7), OlcuGuveni.bolumler(eser(et, List(8) { null }).second))
        val (line, ms) = eser(et, listOf(yuksek, yuksek, yuksek, yuksek, dusuk, yuksek, dusuk, dusuk))
        assertTrue(Scorer.evaluate(line, ms, soyle(line, ms), ScoringSettings(adaptTuning = false)).kayitKontrolOnerilir)
        // Yarısı (2/4) güvensiz: yarıdan fazla değil → öneri yok
        val (line2, ms2) = eser(et, listOf(yuksek, yuksek, yuksek, yuksek, dusuk, yuksek, yuksek, dusuk))
        assertFalse(Scorer.evaluate(line2, ms2, soyle(line2, ms2), ScoringSettings(adaptTuning = false)).kayitKontrolOnerilir)
        // Yalnız çalışılan aralıktaki bölümler sayılır: ilk bölüm çalışıldıysa öneri yok
        val (line3, ms3) = eser(et, listOf(yuksek, yuksek, yuksek, yuksek, dusuk, dusuk, dusuk, dusuk))
        assertFalse(Scorer.evaluate(line3, ms3, soyle(line3, ms3), ScoringSettings(adaptTuning = false), 0.0, 8.0).kayitKontrolOnerilir)
    }

    @Test
    fun guvenNotaDosyasindaTasinir() {
        val (line, ms) = eser((1..8).map { "$it" }, listOf(null, 0.25, 0.9, null, null, null, null, 1.0))
        val s = Score("T", null, listOf(line), ms, 120.0, fromRecording = true)
        val geri = ScoreCodec.decode(ScoreCodec.encode(s))
        assertEquals(ms.map { it.guven }, geri.measures.map { it.guven })
        assertNull(ScoreCodec.decode(ScoreCodec.encode(s.copy(measures = ms.map { it.copy(guven = null) }))).measures[2].guven)
        // Tempo ölçeklemesi güveni korur
        assertEquals(ms.map { it.guven }, s.scaled(0.5).measures.map { it.guven })
    }
}
