package com.notauyumu.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K-082 yöntem D: [CanliGosterge] (ön-kayıt docs/olcumler/k082-D-onkayit.md). */
class CanliGostergeTest {
    private val kare = 512.0 / 22050
    private val notalar = listOf(Note(60, 0.0, 1.0, 1, chordGroup = 0), Note(64, 1.0, 1.0, 1, chordGroup = 1))
    private val acik = ScoringSettings.toleransla(25.0).copy(canliAlgisal = CanliAlgisalAyar())

    private fun kos(ayar: ScoringSettings, perde: (Double) -> Double?): List<Pair<Double, Grade>> {
        val g = CanliGosterge(ayar)
        val out = ArrayList<Pair<Double, Grade>>()
        var t = 0.0
        while (t < 2.0) { out += t to g.derece(t, perde(t), Scorer.targetsAt(VoiceLine("s", "S", "S", notalar), t), 0.0); t += kare }
        return out
    }

    private fun hedef(t: Double) = if (t < 1.0) 60.0 else 64.0

    @Test
    fun bayrakKapaliykenEskiDerece() {
        val r = Random(7)
        val ayar = ScoringSettings.toleransla(25.0)
        val g = CanliGosterge(ayar)
        val line = VoiceLine("s", "S", "S", notalar)
        var t = 0.0
        while (t < 2.0) {
            val m = if (r.nextDouble() < 0.1) null else hedef(t) + r.nextDouble(-1.5, 1.5) + (if (r.nextDouble() < 0.1) 12 else 0)
            val h = Scorer.targetsAt(line, t)
            val off = r.nextDouble(-20.0, 20.0)
            assertEquals(Scorer.canliDerece(m, h, ayar, off), g.derece(t, m, h, off))
            t += kare
        }
    }

    @Test
    fun tekKareOktavSicramasiKirmiziDegil() {
        var i = 0
        val r = kos(acik) { t -> i++; hedef(t) + if (i % 7 == 0) 12.0 else 0.0 }
        assertTrue(r.none { it.second == Grade.MISS }, "oktav sıçraması kırmızı oldu")
    }

    @Test
    fun kayarakGirisKirmiziDegil() {
        // Her notanın ilk 120 ms'si 150 c alttan kayarak geliyor
        val r = kos(acik) { t -> val n = if (t < 1.0) 0.0 else 1.0; val u = t - n; hedef(t) - (if (u < 0.12) 1.5 * (1 - u / 0.12) else 0.0) }
        assertTrue(r.none { it.second == Grade.MISS })
    }

    @Test
    fun yarimSesHatasiGecikmeyleKirmizi() {
        val r = kos(acik) { t -> if (t < 1.0) 61.0 else 64.0 }
        val ilk = r.first { it.second == Grade.MISS }.first
        assertTrue(ilk >= 0.2 && ilk <= 0.45, "ilk kırmızı $ilk")
        assertTrue(r.filter { it.first in 0.5..0.99 }.all { it.second == Grade.MISS })
        assertTrue(r.filter { it.first >= 1.0 }.none { it.second == Grade.MISS })
    }

    @Test
    fun butunNotadaOktavHatasiKirmizi() {
        val r = kos(acik) { t -> if (t < 1.0) 48.0 else 64.0 }
        assertTrue(r.filter { it.first in 0.5..0.99 }.all { it.second == Grade.MISS })
    }

    @Test
    fun sessizKareGri() {
        val r = kos(acik) { t -> if (t in 0.3..0.5) null else hedef(t) }
        assertTrue(r.filter { it.first in 0.31..0.49 }.all { it.second == Grade.SILENT })
    }
}
