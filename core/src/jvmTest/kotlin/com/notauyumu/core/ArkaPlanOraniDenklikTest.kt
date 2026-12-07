package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Görev 7 §6.2: ürün hesabı [ArkaPlanOrani] Görev 3 tanımıyla (`GercekPuanTest`'teki Hakem.belirginlik hesabı,
 * `docs/olcumler/arka-plan.json` değerlerini üreten) aynı sayıyı verir.
 */
class ArkaPlanOraniDenklikTest {
    @Test
    fun hakemHesabiylaAyni() {
        val sr = 22050
        val r = Random(7)
        val sop = VoiceLine("s", "Soprano", "Soprano", (0 until 8).map { Note(62 + r.nextInt(10), it * 0.7, 0.7, it / 4 + 1, chordGroup = it) })
        val alt = VoiceLine("a", "Alto", "Alto", (0 until 8).map { Note(55 + r.nextInt(8), it * 0.7, 0.7, it / 4 + 1, chordGroup = it) })
        val score = Score("Deneme", null, listOf(sop, alt), listOf(Measure(1, "1", 0.0, 2.8, emptyList()), Measure(2, "2", 2.8, 5.6, emptyList())), 60.0)
        val ses = FloatArray(sr * 6 + 4096) { t ->
            val s = t.toDouble() / sr
            var v = 0.0
            for ((l, g) in listOf(sop to 0.3, alt to 0.12)) l.notes.firstOrNull { s >= it.startSec && s < it.endSec }?.let { n ->
                val f = Pitch.midiToFreq(n.midi.toDouble()); for (h in 1..4) v += g / h * sin(2 * PI * f * h * s)
            }
            (v + (r.nextDouble() - 0.5) * 0.01).toFloat()
        }
        // GercekPuanTest'teki hesap, aynen
        val hk = Hakem(ses, sr)
        val oranlar = sop.notes.distinctBy { it.chordGroup }.filter { it.durationSec >= 0.25 }.mapNotNull { n ->
            val t0 = n.startSec + 0.08; val t1 = n.endSec - 0.04
            val obur = score.lines.filter { it.id != sop.id }.flatMap { l -> l.notes.filter { it.startSec < t1 && it.endSec > t0 } }
                .map { it.midi }.filter { (it - n.midi).mod(12) != 0 }.distinct()
            if (obur.isEmpty()) null else {
                val y = hk.belirginlik(n.midi, t0, t1)
                if (y <= 0) null else obur.maxOf { hk.belirginlik(it, t0, t1) } / y
            }
        }.sorted()
        val beklenen = oranlar[oranlar.size / 2]
        assertEquals(beklenen, ArkaPlanOrani.hesapla(ses, sr, score, "s")!!, 1e-6)
    }
}
