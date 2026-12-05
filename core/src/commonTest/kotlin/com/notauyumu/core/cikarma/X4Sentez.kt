package com.notauyumu.core.cikarma

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin

/**
 * `scripts/x4_cikarma_altin.py` `sentez` ile aynı deterministik ses benzeri sentez (6 harmonik, gecikmeli vibrato,
 * 30 ms atak, 40 ms bırakma, LCG gürültüsü) → 16 bit tamsayı örnekler. İşlem sırası Python'daki skaler döngüyle aynı;
 * altın test örneklerin toplamını ve kareler toplamını Python'unkiyle karşılaştırır.
 */
object X4Sentez {
    class Nota(val bas: Double, val son: Double, val midi: Int)

    fun uret(sr: Int, sure: Double, notalar: List<Nota>, gurultuDb: Double, vibCent: Double, tohum: Long): ShortArray {
        val n = (sure * sr).toInt()
        val y = DoubleArray(n)
        for (nota in notalar) {
            val i0 = (nota.bas * sr).toInt()
            val i1 = min(n, (nota.son * sr).toInt())
            val uzun = nota.son - nota.bas
            var faz = 0.0
            for (i in i0 until i1) {
                val t = (i - i0).toDouble() / sr
                val r = min(1.0, max(0.0, (t - 0.15) / 0.15))
                val vib = vibCent * r * sin(2.0 * PI * 5.5 * t)
                val f = 440.0 * 2.0.pow((nota.midi - 69 + vib / 100.0) / 12.0)
                faz += 2.0 * PI * f / sr
                val z = min(1.0, t / 0.03) * min(1.0, max(0.0, (uzun - t) / 0.04))
                var s = 0.0
                for (h in 1..6) s += sin(h * faz) / h
                y[i] += 0.25 * z * s
            }
        }
        val genlik = 10.0.pow(gurultuDb / 20.0)
        var d = tohum and 0xFFFFFFFFL
        return ShortArray(n) { i ->
            d = (1664525L * d + 1013904223L) and 0xFFFFFFFFL
            val v = y[i] + genlik * (d.toDouble() / 4294967296.0 - 0.5)
            round(v * 32767.0).coerceIn(-32768.0, 32767.0).toInt().toShort()
        }
    }

    fun ses(q: ShortArray): FloatArray = FloatArray(q.size) { q[it] / 32768f }

    /** Python'daki DURUMLAR'ın ilk ikisi (commonTest dumanı da kullanır). */
    val TEKRAR = listOf(Nota(0.20, 0.60, 57), Nota(0.62, 1.00, 57), Nota(1.02, 1.40, 57), Nota(1.45, 2.10, 60), Nota(2.15, 2.80, 55))
    val LEGATO = listOf(Nota(0.15, 0.55, 50), Nota(0.55, 0.95, 50), Nota(0.95, 1.35, 50), Nota(1.35, 2.00, 53), Nota(2.00, 2.50, 53))
}
