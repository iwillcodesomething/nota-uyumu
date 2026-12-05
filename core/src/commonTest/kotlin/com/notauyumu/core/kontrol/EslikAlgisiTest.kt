package com.notauyumu.core.kontrol

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * K-051 eşlik algısı (tur 3): tek sesli, vibratolu ve kendi yankılı kayıtta puan düşük; aynı anda başka harmonik dizileri
 * (başka parti / piyano) varken yüksek. Sentetik ses, hızlı (JVM + JS).
 */
class EslikAlgisiTest {
    private val sr = 16000
    private val sure = 4.0
    /** Söylenen perdeler (0,5 sn'lik notalar). */
    private val perdeler = intArrayOf(67, 69, 71, 72, 71, 69, 67, 64)

    private fun midiAt(t: Double) = perdeler[(t / 0.5).toInt().coerceAtMost(perdeler.size - 1)].toDouble()

    /** Vibratolu (5,5 Hz, ±40 c) harmonik ses; önceki notanın kuyruğu 0,25 sn sönerek sürer (τ 0,05 sn; rt60 ≈ 0,35 sn yankı benzeri;
     * algının kendi yankı penceresi 0,3 sn). */
    private fun ses(): FloatArray {
        val n = (sure * sr).toInt()
        val x = FloatArray(n)
        for (k in perdeler.indices) {
            val b = k * 0.5; val e = b + 0.5
            var faz = 0.0
            var i = (b * sr).toInt()
            while (i < n && i < ((e + 0.25) * sr).toInt()) {
                val t = i.toDouble() / sr
                val f0 = 440.0 * 2.0.pow((perdeler[k] + 0.4 * sin(2 * PI * 5.5 * t) - 69) / 12)
                faz += 2 * PI * f0 / sr
                val zarf = if (t < e) 1.0 else exp(-(t - e) / 0.05)
                var y = 0.0
                for (h in 1..8) y += sin(h * faz) / h
                x[i] += (0.2 * zarf * y).toFloat()
                i++
            }
        }
        return x
    }

    /** Piyano benzeri eşlik: söylenenden farklı perdelerde, sönümlü 5 harmonikli tonlar. */
    private fun eslik(): FloatArray {
        val n = (sure * sr).toInt()
        val x = FloatArray(n)
        val akor = arrayOf(intArrayOf(48, 55, 64), intArrayOf(53, 57, 60), intArrayOf(55, 59, 62), intArrayOf(48, 52, 55))
        for (k in 0 until 8) for (p in akor[k % akor.size]) {
            val f = 440.0 * 2.0.pow((p - 69) / 12.0)
            val b = (k * 0.5 * sr).toInt()
            for (i in b until minOf(n, b + sr / 2)) {
                val t = (i - b).toDouble() / sr
                var y = 0.0
                for (h in 1..5) y += 0.6.pow(h - 1) * sin(2 * PI * f * h * t)
                x[i] += (0.06 * exp(-2.5 * t) * y).toFloat()
            }
        }
        return x
    }

    private fun puan(x: FloatArray): Double {
        val kareSn = DoubleArray((sure / 0.016).toInt()) { it * 0.016 }
        val kareMidi = DoubleArray(kareSn.size) { midiAt(kareSn[it]) }
        return EslikAlgisi.puan(x, sr, kareSn, kareMidi)
    }

    @Test fun tekSesliKayittaPuanDusuk() {
        val p = puan(ses())
        assertTrue(p < 0.08, "tek sesli puan $p")
    }

    @Test fun eslikliKayittaPuanYuksek() {
        val a = ses(); val b = eslik()
        val p = puan(FloatArray(a.size) { a[it] + b[it] })
        assertTrue(p >= 0.3, "eşlikli puan $p")
    }
}
