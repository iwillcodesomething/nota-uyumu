package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * EK3 X2: puan verilmeyen sonucun nedeni ([PerformanceReport.puanYokNedeni]). Değerlendirilemeyen sürenin yarıdan
 * fazlasını Söyle sonrası kapı ([PitchSample.kapandi]) kapattıysa KAPI; değilse X2 öncesi metin (HOPARLOR). Kapı işareti
 * olmayan ölçümlerde rapor eskisiyle aynıdır.
 */
class PuanYokNedeniTest {
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
        Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(71, 1.0, 1.0, 1, chordGroup = 1),
        Note(72, 2.0, 1.0, 2, chordGroup = 2), Note(74, 3.0, 1.0, 2, chordGroup = 3)))
    private val olculer = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0)), Measure(2, "2", 2.0, 4.0, listOf(2.0)))

    /** 10 ms'de bir ölçüm; [durum] zamana göre: "iyi" (hedefte, güvenilir), "hop" (güvenilmez), "kapi" (kapı kapattı). */
    private fun kareler(durum: (Double) -> String): List<PitchSample> = (0 until 400).map { i ->
        val t = i * 0.01
        val hedef = parti.notes.first { t >= it.startSec && t < it.endSec }.midi.toDouble()
        when (durum(t)) {
            "iyi" -> PitchSample(t, hedef)
            "hop" -> PitchSample(t, null, guvenilir = false)
            else -> PitchSample(t, null, guvenilir = false, kapandi = true)
        }
    }

    private fun rapor(k: List<PitchSample>) = Scorer.evaluate(parti, olculer, k, ScoringSettings())

    @Test
    fun puanVarkenNedenYok() {
        val r = rapor(kareler { "iyi" })
        assertTrue(r.puanGosterilir)
        assertEquals(null, r.puanYokNedeni)
        assertEquals(0.0, r.kapiDegerlendirilemeyenOran)
    }

    @Test
    fun hepsiniKapiKapattiysaKapi() {
        val r = rapor(kareler { "kapi" })
        assertEquals(0.0, r.evaluatedRatio)
        assertEquals(1.0, r.kapiDegerlendirilemeyenOran, 1e-9)
        assertEquals(PuanYokNedeni.KAPI, r.puanYokNedeni)
    }

    @Test
    fun kapiIsaretiYoksaEskiMetin() {
        val k = kareler { "hop" }
        val r = rapor(k)
        assertEquals(PuanYokNedeni.HOPARLOR, r.puanYokNedeni)
        assertEquals(0.0, r.kapiDegerlendirilemeyenOran)
        // Kapı alanı varsayılanken rapor, kapı alanı verilmeden kurulan ölçümlerle aynı
        assertEquals(r, rapor(k.map { PitchSample(it.timeSec, it.midi, it.guvenilir) }))
    }

    @Test
    fun cogunluguHangisiKapattiysaO() {
        // Üç nota kapıdan, biri hoparlörden: kapı
        assertEquals(PuanYokNedeni.KAPI, rapor(kareler { if (it < 1.0) "hop" else "kapi" }).puanYokNedeni)
        // Üç nota hoparlörden, biri kapıdan: hoparlör
        assertEquals(PuanYokNedeni.HOPARLOR, rapor(kareler { if (it < 3.0) "hop" else "kapi" }).puanYokNedeni)
        // Yarı yarıya: eski metin
        assertEquals(PuanYokNedeni.HOPARLOR, rapor(kareler { if (it < 2.0) "hop" else "kapi" }).puanYokNedeni)
        // Puan gösteriliyorsa (değerlendirilen ≥ %50) neden yok, kapı oranı yine raporda
        val r = rapor(kareler { if (it < 2.0) "iyi" else "kapi" })
        assertTrue(r.puanGosterilir)
        assertEquals(null, r.puanYokNedeni)
        assertEquals(0.5, r.kapiDegerlendirilemeyenOran, 0.05)
    }
}
