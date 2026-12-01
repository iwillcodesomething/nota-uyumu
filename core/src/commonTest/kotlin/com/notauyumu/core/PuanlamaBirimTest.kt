package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Görev 4 A: tolerans ±25/±40, nota (birim) düzeyinde merkez perde, bölme sorunu. docs/PUANLAMA.md.
 */
class PuanlamaBirimTest {
    private fun olculer(n: Int) = (0 until n).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }

    /** [notalar] boyunca [perde](t) ile söyler (10 ms adım); perde null ise sessiz. */
    private fun soyle(son: Double, perde: (Double) -> Double?) = (0 until (son * 100).toInt()).map { i -> val t = i * 0.01; PitchSample(t, perde(t)) }

    private fun ayarlar() = listOf(
        ScoringSettings.toleransla(25.0), ScoringSettings.toleransla(40.0),
        ScoringSettings.toleransla(25.0).copy(forgiveOctave = true), ScoringSettings.toleransla(40.0).copy(forgiveOctave = true),
        ScoringSettings.toleransla(25.0).copy(adaptTuning = false), ScoringSettings.toleransla(40.0).copy(adaptTuning = false),
        ScoringSettings(),
    )

    @Test
    fun seksenCentVeUstuHicbirAyardaYesilDegil() {
        val notalar = (0 until 8).map { Note(if (it % 2 == 0) 57 else 60, it * 1.0, 1.0, it / 2 + 1, null, it + 1) }
        val parti = VoiceLine("a", "Alto", "Alto", notalar)
        for (ayar in ayarlar()) for (sapma in listOf(80.0, 85.0, 100.0, -80.0, -120.0, 300.0)) {
            val r = Scorer.evaluate(parti, olculer(4), soyle(8.0) { t -> notalar.first { t >= it.startSec && t < it.endSec }.midi + sapma / 100 }, ayar)
            assertTrue(r.notes.none { it.accuracy >= 0.999 }, "$sapma c yeşil oldu: tol=${ayar.toleranceCents} oktavAffi=${ayar.forgiveOctave} akort=${ayar.adaptTuning}")
            assertTrue(r.notes.all { it.accuracy < 0.5 }, "$sapma c yanlış sayılmadı: tol=${ayar.toleranceCents}")
            assertTrue(Scorer.grade(60 + sapma / 100, listOf(60), ayar) == Grade.MISS, "canlı gösterge $sapma c: tol=${ayar.toleranceCents}")
        }
    }

    @Test
    fun toleransVeSariBantToleranslaOlceklenir() {
        val n25 = ScoringSettings.toleransla(25.0); val n40 = ScoringSettings.toleransla(40.0)
        assertEquals(Grade.HIT, Scorer.grade(60.24, listOf(60), n25))
        assertEquals(Grade.NEAR, Scorer.grade(60.30, listOf(60), n25))
        assertEquals(Grade.HIT, Scorer.grade(60.38, listOf(60), n40))
        assertTrue(n25.hataCent < 80.0 && n40.hataCent == 80.0)
    }

    @Test
    fun bagliVeAyniPerdeliNotalarTekBirim() {
        // Ölçü çizgisini aşan aynı perdeli iki nota (OMR bağı kaybetmiş) + aynı perdeli üç sekizlik + farklı perde
        val notalar = listOf(
            Note(57, 1.5, 0.5, 1, null, 1), Note(57, 2.0, 1.0, 2, null, 2), // bağ adayı
            Note(60, 3.0, 0.25, 2, null, 3), Note(60, 3.25, 0.25, 2, null, 4), Note(60, 3.5, 0.25, 2, null, 5), // legato zinciri
            Note(62, 4.0, 1.0, 3, null, 6),
        )
        val parti = VoiceLine("a", "Alto", "Alto", notalar)
        // Notalar arasında hiç kesinti yok; aynı perdeli zincirin içinde 20 c'lik kayma ve geç giriş (80 ms)
        val o = soyle(5.0) { t -> notalar.firstOrNull { t >= it.startSec && t < it.endSec }?.let { n -> n.midi + (if (n.midi == 60) 0.20 else 0.0) } }
        val r = Scorer.evaluate(parti, olculer(3), o, ScoringSettings.toleransla(25.0))
        val g = r.notes.associate { it.note.chordGroup to it.grup }
        assertTrue(g[1]!! >= 0 && g[1] == g[2], "bağ adayı tek birim: $g")
        assertTrue(g[3]!! >= 0 && g[3] == g[4] && g[4] == g[5], "legato zinciri tek birim: $g")
        assertEquals(-1, g[6], "farklı perde ayrı")
        assertTrue(r.notes.all { it.accuracy == 1.0 }, "${r.notes.map { it.accuracy }}")
    }

    @Test
    fun kisaNotaTekBasinaPuanlanmaz() {
        // 100 ms'lik süs notası komşusuyla birleşir; ayrı bir birim olarak puanlanmaz
        val notalar = listOf(Note(57, 1.0, 0.1, 1, null, 1), Note(59, 1.1, 0.9, 1, null, 2), Note(60, 2.0, 1.0, 2, null, 3))
        val parti = VoiceLine("a", "Alto", "Alto", notalar)
        val r = Scorer.evaluate(parti, olculer(2), soyle(3.0) { t -> notalar.firstOrNull { t >= it.startSec && t < it.endSec }?.midi?.toDouble() }, ScoringSettings.toleransla(25.0))
        val g = r.notes.associate { it.note.chordGroup to it.grup }
        assertTrue(g[1]!! >= 0 && g[1] == g[2], "kısa nota komşusuyla: $g")
    }

    @Test
    fun gecisVeVibratoCezaGetirmez() {
        // Notaya alttan 150 c'den kayarak giriş (120 ms), sonra ±40 c vibrato (5,5 Hz) ortası doğru perdede
        val notalar = listOf(Note(57, 0.5, 1.0, 1, null, 1), Note(62, 1.5, 1.5, 1, null, 2))
        val parti = VoiceLine("a", "Alto", "Alto", notalar)
        val o = soyle(3.0) { t ->
            val n = notalar.firstOrNull { t >= it.startSec && t < it.endSec } ?: return@soyle null
            val ic = t - n.startSec
            val c = if (ic < 0.12) -150.0 * (1 - ic / 0.12) else 40.0 * sin(2 * PI * 5.5 * ic)
            n.midi + c / 100
        }
        val r = Scorer.evaluate(parti, olculer(2), o, ScoringSettings.toleransla(25.0))
        assertTrue(r.notes.all { it.accuracy == 1.0 }, "${r.notes.map { it.accuracy to it.medyanSapma }}")
    }

    @Test
    fun yanlisBirimYakalanir() {
        // Aynı perdeli zincirin tamamı 100 c pes söylenirse birim yanlış
        val notalar = (0 until 4).map { Note(60, 1.0 + it * 0.25, 0.25, 1, null, it + 1) }
        val parti = VoiceLine("a", "Alto", "Alto", notalar)
        val r = Scorer.evaluate(parti, olculer(1), soyle(2.0) { t -> notalar.firstOrNull { t >= it.startSec && t < it.endSec }?.let { it.midi - 1.0 } }, ScoringSettings.toleransla(25.0))
        assertTrue(r.notes.all { it.accuracy < 0.5 }, "${r.notes.map { it.accuracy }}")
    }
}
