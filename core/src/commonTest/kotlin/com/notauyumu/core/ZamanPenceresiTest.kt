package com.notauyumu.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K-082 B: müzikal zaman penceresi (ön-kayıt docs/olcumler/k082-B-onkayit.md). */
class ZamanPenceresiTest {
    private fun olculer(n: Int) = (0 until n).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }

    /** 0,3 sn'lik bitişik notalar, perdeler sırayla. */
    private fun parti(perdeler: List<Int>) = VoiceLine("a", "Alto", "Alto",
        perdeler.mapIndexed { i, m -> Note(m, i * 0.3, 0.3, (i * 0.3 / 2.0).toInt() + 1, null, i + 1) })

    /** Her notaya [gecikme] sn geç geçen söyleyiş (10 ms kare); [perdeOf] notanın söylenen perdesi. */
    private fun soyle(p: VoiceLine, gecikme: Double, perdeOf: (Int) -> Double? = { p.notes[it].midi.toDouble() }): List<PitchSample> {
        val son = p.notes.last().endSec
        return (0 until (son * 100).toInt()).map { k ->
            val t = k * 0.01
            val i = p.notes.indexOfLast { it.startSec + gecikme <= t }.coerceAtLeast(0)
            PitchSample(t, perdeOf(i))
        }
    }

    private val perdeler = listOf(57, 62, 59, 64, 60, 65, 62, 57, 64, 60, 62, 59)

    @Test
    fun deltaTempoyaBagli() {
        assertEquals(0.12, ZamanPenceresi.B1.delta(0.5), 1e-9)
        assertEquals(0.125, ZamanPenceresi.B1.delta(1.0), 1e-9)
        assertEquals(0.22, ZamanPenceresi.B2.delta(0.5), 1e-9)
        assertEquals(0.25, ZamanPenceresi.B3.delta(0.5), 1e-9)
        assertEquals(0.35, ZamanPenceresi.B3.delta(1.0), 1e-9)
        assertEquals(0.12, ZamanPenceresi.B3.delta(0.2), 1e-9)
    }

    @Test
    fun gecGirisSinirlariBulunur() {
        val p = parti(perdeler)
        val o = soyle(p, 0.09)
        val h = ZamanPenceresi.hizala(p, olculer(2), o, ZamanPenceresi.B1)
        // iç sınırlar (ilk ve son sınır hariç: orada komşu yok) şarkıcının geçtiği yerde
        for (k in 1 until h.yazili.size - 1) assertTrue(abs(h.hizali[k] - (h.yazili[k] + 0.09)) <= 0.02, "sınır $k: ${h.hizali[k]} yazılı ${h.yazili[k]}")
    }

    @Test
    fun gecGirisKirmiziUretmez() {
        val p = parti(perdeler)
        val o = soyle(p, 0.11)
        for (a in ZamanPenceresi.ADAYLAR) {
            val r = Scorer.evaluate(p, olculer(2), o, ScoringSettings(zamanPenceresi = a))
            assertTrue(r.notes.filter { it.evaluated }.all { it.accuracy >= 0.5 }, "${a.ad}: ${r.notes.map { it.medyanSapma }}")
        }
    }

    @Test
    fun yanlisNotaKirmiziKalir() {
        val p = parti(perdeler)
        // 5. nota (60) bir önceki notanın perdesinde (64) söylenir; 7. nota yarım ses tiz
        val o = soyle(p, 0.05) { i -> when (i) { 4 -> 64.0; 6 -> 63.0; else -> p.notes[i].midi.toDouble() } }
        for (a in ZamanPenceresi.ADAYLAR) {
            val r = Scorer.evaluate(p, olculer(2), o, ScoringSettings(zamanPenceresi = a)).notes
            assertTrue(r[4].evaluated && r[4].accuracy < 0.5, "${a.ad}: komşu perdesindeki yanlış nota kırmızı değil ${r[4]}")
            assertTrue(r[6].evaluated && r[6].accuracy < 0.5, "${a.ad}: yarım ses tiz nota kırmızı değil ${r[6]}")
        }
    }

    @Test
    fun kapaliykenAyni() {
        val p = parti(perdeler)
        val o = soyle(p, 0.07) { i -> p.notes[i].midi + 0.1 * (i % 3) }
        assertEquals(Scorer.evaluate(p, olculer(2), o, ScoringSettings()), Scorer.evaluate(p, olculer(2), o, ScoringSettings(zamanPenceresi = null)))
    }
}
