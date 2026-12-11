package com.notauyumu.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K-089: kaydın genel zaman kayması (gecikme) ve kısa nota zincirinin sınırı. */
class ZamanKaymasiTest {
    private val desen = listOf(57, 62, 59, 64, 60, 65, 62, 57, 64, 60, 62, 59, 55, 60, 64, 62)

    private fun olculer(sn: Double) = (0 until (sn / 2.0).toInt() + 1).map { i ->
        Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0)
    }

    /** [n] tane [sure] sn'lik bitişik nota; perdeler desenden. */
    private fun parti(n: Int, sure: Double) = VoiceLine("a", "Alto", "Alto",
        (0 until n).map { i -> Note(desen[i % desen.size] + 12 * ((i / desen.size) % 2), i * sure, sure, (i * sure / 2.0).toInt() + 1, null, i + 1) })

    /** Her notayı [gecikme] sn geç söyleyen iz (16 ms kare); [perdeOf] notanın söylenen perdesi. */
    private fun soyle(p: VoiceLine, gecikme: Double, perdeOf: (Int) -> Double? = { p.notes[it].midi.toDouble() }): List<PitchSample> {
        val son = p.notes.last().endSec
        return (0 until (son / 0.016).toInt()).map { k ->
            val t = k * 0.016
            val i = p.notes.indexOfLast { it.startSec + gecikme <= t }
            PitchSample(t, if (i < 0) null else perdeOf(i))
        }
    }

    private fun kirmizi(r: PerformanceReport) = r.notes.filter { it.evaluated && it.accuracy < 0.5 }.map { it.note }

    @Test
    fun gecikmeBulunur() {
        val p = parti(60, 0.25)
        for (g in listOf(0.0, 0.08, 0.15, 0.25, -0.08)) {
            val k = ZamanKaymasi.kestir(p.notes, soyle(p, g))
            assertTrue(abs(k.kayma(5.0) - g) <= 0.03, "gecikme $g: bulunan ${k.kayma(5.0)}")
        }
    }

    @Test
    fun gecikmeliDogruSoyleyisKirmiziUretmez() {
        val p = parti(60, 0.25)
        for (g in listOf(0.08, 0.15, 0.25)) {
            val r = Scorer.evaluate(p, olculer(16.0), soyle(p, g), ScoringSettings())
            assertEquals(emptyList<Int>(), kirmizi(r).map { p.notes.indexOf(it) }, "gecikme $g")
            val eski = Scorer.evaluate(p, olculer(16.0), soyle(p, g), ScoringSettings(zamanKaymasi = null))
            if (g >= 0.15) assertTrue(kirmizi(eski).size > 10, "eski yol gecikmede kırmızı üretiyordu: $g ${kirmizi(eski).size}")
        }
    }

    @Test
    fun yarimSesPesPasajKirmiziKalir() {
        // Bütün pasaj yarım ses pes: kayma "düzeltemez" (akorttan bağımsız eşleşme), notalar kırmızı kalır
        val p = parti(60, 0.25)
        for (g in listOf(0.0, 0.2)) {
            val o = soyle(p, g) { p.notes[it].midi - 1.0 }
            val k = ZamanKaymasi.kestir(p.notes, o)
            assertTrue(abs(k.kayma(5.0) - g) <= 0.03, "pes, gecikme $g: bulunan ${k.kayma(5.0)}")
            val r = Scorer.evaluate(p, olculer(16.0), o, ScoringSettings())
            val deg = r.notes.count { it.evaluated }
            assertTrue(kirmizi(r).size >= deg * 0.9, "pes pasaj kırmızı kalmalı (gecikme $g): ${kirmizi(r).size}/$deg")
        }
    }

    @Test
    fun yanlisNotalarZamanKaydirilarakDuzeltilmez() {
        // Her 6. nota bir önceki notanın perdesinde söylenir (geç geçiş taklidi): kayma sıfır kalır, notalar kırmızı
        val p = parti(60, 0.3)
        val yanlis = (5 until 60 step 6).toSet()
        val o = soyle(p, 0.0) { i -> if (i in yanlis) p.notes[i - 1].midi.toDouble() else p.notes[i].midi.toDouble() }
        val k = ZamanKaymasi.kestir(p.notes, o)
        assertTrue(abs(k.kayma(5.0)) <= 0.02 && abs(k.kayma(15.0)) <= 0.02, "kayma ${k.kayma(5.0)} ${k.kayma(15.0)}")
        val r = Scorer.evaluate(p, olculer(18.0), o, ScoringSettings())
        val kir = kirmizi(r).toSet()
        assertTrue(yanlis.all { p.notes[it] in kir }, "yanlış notalar kırmızı olmalı: $yanlis / ${kir.map { p.notes.indexOf(it) }}")
    }

    @Test
    fun tempoKaymasiIzlenir() {
        // Eşliksiz: korist %3 yavaşlar (sonda ~0,5 sn geride); doğru söyleyiş kırmızı olmaz
        val p = parti(70, 0.25)
        val o = soyle(p, 0.0).map { it }.let { _ ->
            val son = p.notes.last().endSec * 1.03
            (0 until (son / 0.016).toInt()).map { k ->
                val t = k * 0.016
                val i = p.notes.indexOfLast { it.startSec * 1.03 <= t }
                PitchSample(t, if (i < 0) null else p.notes[i].midi.toDouble())
            }
        }
        val r = Scorer.evaluate(p, olculer(19.0), o, ScoringSettings())
        val deg = r.notes.count { it.evaluated }
        assertTrue(kirmizi(r).size <= deg * 0.03, "tempo kayması: ${kirmizi(r).size}/$deg kırmızı")
    }

    @Test
    fun sesYoksaDegismez() {
        val p = parti(20, 0.25)
        val o = (0 until 300).map { PitchSample(it * 0.016, null) }
        assertEquals(o, ZamanKaymasi.uygula(p, o))
    }
}
