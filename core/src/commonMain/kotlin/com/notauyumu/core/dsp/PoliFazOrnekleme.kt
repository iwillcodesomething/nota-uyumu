package com.notauyumu.core.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Toplu, çok fazlı yeniden örnekleme: `scipy.signal.resample_poly(x, up, down)` (varsayılanlar: Kaiser β = 5 pencereli
 * 2 · 10 · max(up, down) + 1 dokunuşlu alçak geçiren FIR, kesim 1 / max(up, down), sıfır dolgu) ile aynı hesap.
 * Sesten nota çıkarma (EK3 X4 (A)) ölçümü Python'da bununla yapıldığı için ürün de aynısını kullanır; Kotlin ve Python
 * zincirleri aynı 16 kHz girişi görür (float32'ye yuvarlamada son bitte nadir fark kalabilir). Akışlı iş için
 * [YenidenOrnekleyici].
 */
object PoliFazOrnekleme {
    fun donustur(x: FloatArray, girisSr: Int, cikisSr: Int): FloatArray {
        require(girisSr > 0 && cikisSr > 0) { "örnekleme hızı pozitif olmalı" }
        val g = ebob(girisSr, cikisSr)
        val up = cikisSr / g
        val down = girisSr / g
        if (up == 1 && down == 1) return x.copyOf()
        val nIn = x.size
        val toplam = nIn.toLong() * up
        val nOut = (toplam / down + if (toplam % down != 0L) 1 else 0).toInt()
        val h = suzgec(up, down)
        val yariUzunluk = 10 * max(up, down)
        val onDolgu = down - yariUzunluk % down
        val onAtla = (yariUzunluk + onDolgu) / down
        val out = FloatArray(nOut)
        for (i in 0 until nOut) {
            // y[i] = Σ_j hp[j] · xu[t − j], hp = [0 × onDolgu, h], xu = x'in up katına sıfır eklenmiş hâli
            val t = (i + onAtla).toLong() * down - onDolgu
            var k = (t % up).toInt()
            var xi = (t - k) / up
            if (xi >= nIn) { val fazla = xi - (nIn - 1); k += (fazla * up).toInt(); xi = nIn - 1L }
            var acc = 0.0
            while (k < h.size && xi >= 0) { acc += h[k] * x[xi.toInt()]; k += up; xi-- }
            out[i] = acc.toFloat()
        }
        return out
    }

    /** `firwin(2·L + 1, 1 / max(up, down), window = ("kaiser", 5.0))` · up, L = 10 · max(up, down). */
    private fun suzgec(up: Int, down: Int): DoubleArray {
        val enBuyuk = max(up, down)
        val fc = 1.0 / enBuyuk
        val n = 2 * 10 * enBuyuk + 1
        val alpha = 0.5 * (n - 1)
        val h = DoubleArray(n) { i ->
            val m = i - alpha
            val y = PI * (if (fc * m == 0.0) EPS else fc * m)
            fc * (sin(y) / y)
        }
        val a = (n - 1) / 2.0
        val i0b = besselI0(5.0)
        for (i in 0 until n) { val r = (i - a) / a; h[i] *= besselI0(5.0 * sqrt(1 - r * r)) / i0b }
        var s = 0.0
        for (v in h) s += v
        for (i in 0 until n) h[i] = h[i] / s * up
        return h
    }

    private const val EPS = 2.220446049250313e-16

    private fun besselI0(x: Double): Double {
        var t = 1.0; var s = 1.0; var k = 1
        val q = x * x / 4
        while (true) { t *= q / (k.toDouble() * k); s += t; if (abs(t) < 1e-17 * s) return s; k++ }
    }

    private fun ebob(a: Int, b: Int): Int { var x = a; var y = b; while (y != 0) { val t = x % y; x = y; y = t }; return x }
}
