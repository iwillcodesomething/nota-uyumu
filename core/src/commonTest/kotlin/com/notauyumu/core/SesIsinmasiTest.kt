package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V8: ses ısınması eserinin yapısı ve doğru söyleyişin puanı. */
class SesIsinmasiTest {
    private val eser = SesIsinmasi.eser("Ses ısınması")

    @Test fun dortPartiAyniRitimde() {
        assertEquals(listOf("Soprano", "Alto", "Tenor", "Bas"), eser.lines.map { it.partName })
        val ilk = eser.lines.first().notes
        for (l in eser.lines) {
            assertEquals(ilk.size, l.notes.size)
            for (i in ilk.indices) { assertEquals(ilk[i].startSec, l.notes[i].startSec); assertEquals(ilk[i].durationSec, l.notes[i].durationSec) }
        }
    }

    @Test fun notalarCakismazVeOlcuIcinde() {
        for (l in eser.lines) {
            for (i in 1 until l.notes.size) assertTrue(l.notes[i].startSec >= l.notes[i - 1].endSec - 1e-9)
            for (n in l.notes) {
                val m = eser.measures[n.measureIndex - 1]
                assertTrue(n.startSec >= m.startSec - 1e-9 && n.startSec < m.endSec, "$n ölçü ${m.index}")
                assertTrue(n.endSec <= eser.durationSec + 1e-9)
            }
        }
        // akor grupları eşsiz (bir nota bir grup)
        val gruplar = eser.lines.flatMap { l -> l.notes.map { it.chordGroup } }
        assertEquals(gruplar.size, gruplar.toSet().size)
    }

    @Test fun partiAraliklariRahat() {
        val aralik = mapOf("Soprano" to 60..76, "Alto" to 55..71, "Tenor" to 48..64, "Bas" to 43..59)
        for (l in eser.lines) {
            val r = aralik.getValue(l.partName)
            assertTrue(l.lowestMidi >= r.first && l.highestMidi <= r.last, "${l.partName} ${l.rangeLabel}")
            assertEquals(14, l.highestMidi - l.lowestMidi)
        }
    }

    @Test fun cumleArasindaNefesVar() {
        // her cümle yeni ölçüden başlar, öncesinde en az bir vuruş sus
        val n = eser.lines.first().notes
        val vurus = 60.0 / SesIsinmasi.VARSAYILAN_TEMPO
        val boslukSayisi = (1 until n.size).count { n[it].startSec - n[it - 1].endSec >= vurus - 1e-9 }
        assertEquals(4 + 3 + 2 - 1, boslukSayisi)
    }

    @Test fun dogruSoyleyisTamPuan() {
        val ayar = ScoringSettings(adaptTuning = false)
        for (l in eser.lines) {
            val kareler = (0 until (eser.durationSec / 0.01).toInt()).map { i ->
                val t = i * 0.01
                val n = l.notes.lastOrNull { t >= it.startSec && t < it.endSec }
                PitchSample(t, n?.midi?.toDouble())
            }
            val rap = Scorer.evaluate(l, eser.measures, kareler, ayar)
            assertTrue(rap.overall >= 0.99, "${l.partName}: ${rap.overall}")
        }
    }

    @Test fun tempoDegisir() {
        val yavas = SesIsinmasi.eser("x", 60.0)
        assertEquals(eser.lines.first().notes.size, yavas.lines.first().notes.size)
        assertTrue(yavas.durationSec > eser.durationSec)
    }
}
