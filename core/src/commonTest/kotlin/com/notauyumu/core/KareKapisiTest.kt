package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * EK3 X2 (K-040 madde 2, K-043): kare kapısı. Kapı "yabancı" dediği anda ölçülen perde değerlendirilemedi olur (kırmızı
 * olmaz, R-3); sessizlik etkilenmez (R-2); kapı yokken davranış aynıdır.
 */
class KareKapisiTest {
    private val sr = 22050
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(Note(69, 0.0, 2.0, 1, chordGroup = 0)))

    /** 0–1 sn 440 Hz (hedef), 1–2 sn sessizlik. */
    private val ses = FloatArray(2 * sr) { i -> if (i < sr) (0.3 * sin(2 * PI * 440.0 * i / sr)).toFloat() else 0f }

    private fun olc(kapi: KareKapisi?): Pair<List<PitchSample>, List<HedefliYol>> {
        val yollar = ArrayList<HedefliYol>()
        val s = HedefliOlcer(sr, parti, emptyList(), kapi = kapi).olc(ses) { _, y -> yollar += y }
        return s to yollar
    }

    @Test
    fun kapiYokkenDavranisAyni() {
        val (a, _) = olc(null)
        val (b, _) = olc { false }
        assertEquals(a, b)
    }

    @Test
    fun yabanciSesDegerlendirilemezSessizlikKalir() {
        val (once, _) = olc(null)
        val (sonra, yollar) = olc { t -> t < 1.0 }
        assertTrue(once.any { it.timeSec < 0.9 && it.midi != null }, "kapısız ölçüm sesi bulmalı")
        for ((i, k) in sonra.withIndex()) {
            val o = once[i]
            if (o.midi != null && k.timeSec < 1.0) {
                assertEquals(null, k.midi); assertEquals(false, k.guvenilir); assertEquals(HedefliYol.KAPI, yollar[i])
            }
            if (o.midi == null) assertEquals(o, k, "ses olmayan kare kapıdan etkilenmez")
        }
    }
}
