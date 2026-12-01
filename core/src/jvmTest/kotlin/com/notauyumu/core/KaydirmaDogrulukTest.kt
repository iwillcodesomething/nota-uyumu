package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Hata ekleme testinin aracı (GercekPuanTest.kaydir ile aynı yöntem): bölgesel perde kaydırma istenen cent kadar
 * kaydırıyor mu? Kaydırma eksik olursa "ölçer hatayı küçük gördü" sanılır (systematic-debugging, UYUM DoD 4).
 */
class KaydirmaDogrulukTest {
    private val sr = 22050

    private fun kaydir(x: FloatArray, t0: Double, t1: Double, cent: Double) {
        val s0 = (t0 * sr).toInt(); val s1 = (t1 * sr).toInt()
        val pay = (0.05 * sr).toInt()
        val a = maxOf(0, s0 - pay); val b = minOf(x.size, s1 + pay)
        val r = 2.0.pow(cent / 1200)
        val uzun = TimeStretch.stretch(x.copyOfRange(a, b), sr, 1 / r)
        val gecis = (0.015 * sr).toInt()
        for (i in s0 until s1) {
            val j = (i - a) * r; val j0 = j.toInt(); val f = j - j0
            val v = if (j0 + 1 < uzun.size) uzun[j0].toDouble() * (1 - f) + uzun[j0 + 1].toDouble() * f else 0.0
            val w = minOf(1.0, (i - s0).toDouble() / gecis, (s1 - 1 - i).toDouble() / gecis)
            x[i] = (x[i] * (1 - w) + v * w).toFloat()
        }
    }

    private fun olc(x: FloatArray, t0: Double, t1: Double): Double {
        val pt = PitchTracker(sr)
        val o = pt.push(x)
        val m = (0 until o.size / 2).mapNotNull { i ->
            val t = (o[2 * i] - pt.windowSec * sr / 2) / sr
            o[2 * i + 1].takeIf { !it.isNaN() && t > t0 + 0.06 && t < t1 - 0.06 }
        }.sorted()
        return m[m.size / 2]
    }

    @Test
    fun kaydirmaIstenenCentKadardir() {
        for (sure in listOf(0.3, 0.5, 1.0)) for (cent in listOf(-100.0, 100.0, -60.0, 300.0)) {
            // Sesli bir ton: 220 Hz temel + harmonikler, 2 sn; ortadaki [sure] sn kaydırılır
            val x = FloatArray(2 * sr) { i -> val t = i.toDouble() / sr; ((1..5).sumOf { h -> sin(2 * PI * 220 * h * t) / h } * 0.2).toFloat() }
            val t0 = 1.0 - sure / 2; val t1 = 1.0 + sure / 2
            val once = olc(x, t0, t1)
            kaydir(x, t0, t1, cent)
            val sonra = olc(x, t0, t1)
            val olculen = (sonra - once) * 100
            println("KAYDIRMA süre=$sure istenen=$cent ölçülen=%.1f".format(olculen))
            assertEquals("süre $sure, $cent cent", cent, olculen, 10.0)
        }
    }
}
