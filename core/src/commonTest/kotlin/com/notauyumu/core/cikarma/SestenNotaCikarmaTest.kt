package com.notauyumu.core.cikarma

import com.notauyumu.core.SwiftF0
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * EK3 X4 (A) sesten nota çıkarma, JVM ve JS (Node) dumanı: Python zincirinin beklentisi (scripts/x4_cikarma_altin.py,
 * "tekrar" ve "legato" durumları) ve süre. Bire bir karşılaştırma jvmTest'te (`SestenNotaCikarmaAltinTest`). JS'de Float
 * işlemleri float32'ye yuvarlanmadığından SwiftF0 son basamaklarda farklıdır; tolerans bu yüzden 10 ms.
 */
class SestenNotaCikarmaTest {
    private fun kontrol(ad: String, beklenen: List<Triple<Double, Double, Int>>, bulunan: List<CikanNota>) {
        assertEquals(beklenen.size, bulunan.size, "$ad: nota sayısı, bulunan $bulunan")
        for ((i, b) in beklenen.withIndex()) {
            val k = bulunan[i]
            assertEquals(b.third, k.midi, "$ad nota $i midi")
            assertTrue(abs(b.first - k.basSn) <= 0.010 && abs(b.second - k.sonSn) <= 0.010, "$ad nota $i: beklenen $b, bulunan $k")
        }
    }

    @Test
    fun pythonBeklentisiyleAyni() {
        val tekrar = SestenNotaCikarma.cikar(X4Sentez.ses(X4Sentez.uret(16000, 3.0, X4Sentez.TEKRAR, -50.0, 30.0, 11)), 16000)
        kontrol("tekrar", listOf(Triple(0.19, 0.61, 57), Triple(0.62, 1.01, 57), Triple(1.03, 1.368, 57), Triple(1.44, 2.072, 60),
            Triple(2.14, 2.76, 55)), tekrar)
        val legato = SestenNotaCikarma.cikar(X4Sentez.ses(X4Sentez.uret(16000, 2.6, X4Sentez.LEGATO, -45.0, 35.0, 5)), 16000)
        kontrol("legato", listOf(Triple(0.14, 0.53, 50), Triple(0.53, 0.93, 50), Triple(0.93, 1.304, 50), Triple(1.34, 1.99, 53),
            Triple(1.99, 2.472, 53)), legato)
    }

    @Test
    fun bosKisaVeSessizSes() {
        assertEquals(emptyList(), SestenNotaCikarma.cikar(FloatArray(0), 16000))
        assertEquals(emptyList(), SestenNotaCikarma.cikar(FloatArray(800), 16000))
        assertEquals(emptyList(), SestenNotaCikarma.cikar(FloatArray(44100), 44100))
        // 50 ms ton: çökmez, nota çıkmaz (en kısa nota 60–90 ms)
        val kisa = X4Sentez.ses(X4Sentez.uret(16000, 0.05, listOf(X4Sentez.Nota(0.0, 0.05, 60)), -60.0, 0.0, 1))
        assertEquals(emptyList(), SestenNotaCikarma.cikar(kisa, 16000))
    }

    /** E4 için süre (M-X4.8 hesabına girdi): 60 sn ses, 16 kHz. İlk çağrı ağırlık çözme ve ısınma için ayrı. */
    @Test
    fun sure60sn() {
        val notalar = List(140) { i -> X4Sentez.Nota(0.1 + i * 0.42, 0.1 + i * 0.42 + 0.38, 45 + (i * 5) % 17) }
        val ses = X4Sentez.ses(X4Sentez.uret(16000, 60.0, notalar, -45.0, 30.0, 7))
        SestenNotaCikarma.cikar(ses.copyOf(32000), 16000)
        val bas = TimeSource.Monotonic.markNow()
        val r = SestenNotaCikarma.cikar(ses, 16000)
        val ms = bas.elapsedNow().inWholeMilliseconds
        val bas2 = TimeSource.Monotonic.markNow()
        SwiftF0.detect(ses, 16000)
        val msPerde = bas2.elapsedNow().inWholeMilliseconds
        println("SestenNotaCikarma süre: 60 sn ses, ${r.size} nota, $ms ms (SwiftF0 tek başına $msPerde ms), " +
            "gerçek zaman katsayısı ${ms / 60000.0}")
        assertTrue(r.size >= 120, "60 sn sentezde 140 notanın çoğu bulunmalı: ${r.size}")
    }
}
