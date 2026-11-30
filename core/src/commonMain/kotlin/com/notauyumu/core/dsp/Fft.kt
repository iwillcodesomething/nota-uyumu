package com.notauyumu.core.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Yerinde, radix-2 karmaşık FFT. [n] 2'nin kuvveti olmalı. Tablolar bir kez hesaplanır; tek iş parçacığı içindir. */
class Fft(val n: Int) {
    init { require(n >= 2 && n and (n - 1) == 0) { "n 2'nin kuvveti olmalı: $n" } }
    private val cosT = DoubleArray(n / 2) { cos(2 * PI * it / n) }
    private val sinT = DoubleArray(n / 2) { sin(2 * PI * it / n) }
    private val rev = IntArray(n).also { r ->
        val bits = Integer_numberOfTrailingZeros(n)
        for (i in 0 until n) { var x = i; var y = 0; repeat(bits) { y = (y shl 1) or (x and 1); x = x shr 1 }; r[i] = y }
    }

    /** İleri dönüşüm (ters = true: ters dönüşüm, 1/n ölçekli). */
    fun transform(re: DoubleArray, im: DoubleArray, ters: Boolean = false) {
        for (i in 0 until n) { val j = rev[i]; if (j > i) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t } }
        var size = 2
        while (size <= n) {
            val half = size / 2; val step = n / size
            var i = 0
            while (i < n) {
                var k = 0
                for (j in i until i + half) {
                    val wr = cosT[k]; val wi = if (ters) sinT[k] else -sinT[k]
                    val xr = re[j + half] * wr - im[j + half] * wi
                    val xi = re[j + half] * wi + im[j + half] * wr
                    re[j + half] = re[j] - xr; im[j + half] = im[j] - xi
                    re[j] += xr; im[j] += xi
                    k += step
                }
                i += size
            }
            size *= 2
        }
        if (ters) for (i in 0 until n) { re[i] /= n; im[i] /= n }
    }

    companion object {
        fun kuvvet2(enAz: Int): Int { var n = 1; while (n < enAz) n *= 2; return n }
        private fun Integer_numberOfTrailingZeros(x: Int): Int { var c = 0; var v = x; while (v and 1 == 0) { v = v shr 1; c++ }; return c }

        /** Doğrusal evrişim (FFT ile, örtüşmesiz tek blok; testler ve kalibrasyon için). */
        fun evris(x: FloatArray, h: FloatArray): FloatArray {
            val n = kuvvet2(x.size + h.size)
            val f = Fft(n)
            val ar = DoubleArray(n); val ai = DoubleArray(n); val br = DoubleArray(n); val bi = DoubleArray(n)
            for (i in x.indices) ar[i] = x[i].toDouble()
            for (i in h.indices) br[i] = h[i].toDouble()
            f.transform(ar, ai); f.transform(br, bi)
            for (i in 0 until n) { val r = ar[i] * br[i] - ai[i] * bi[i]; val m = ar[i] * bi[i] + ai[i] * br[i]; ar[i] = r; ai[i] = m }
            f.transform(ar, ai, ters = true)
            return FloatArray(x.size + h.size - 1) { ar[it].toFloat() }
        }
    }
}
