package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Perdeyi değiştirmeden yavaşlatma (WSOLA: dalga biçimi benzerliğine dayalı örtüşmeli toplama).
 *
 * Çalışma sesini %50–100 tempoda çalmak için. Android ve web aynı kodu kullanır (docs/hafiza/KARARLAR.md K-012).
 * Analiz çerçeveleri girişten hız kadar ilerletilir, çıkışa sabit adımla eklenir; her çerçeve, bir öncekinin
 * doğal devamına en çok benzeyen konumdan (±[tolerance]) alınır, böylece dalga biçimi kırılmaz. Benzerlik
 * 4'e seyreltilmiş sinyalde aranıp tam çözünürlükte inceltilir (telefonda 4 dakikalık kayıt ~1 sn).
 */
object TimeStretch {
    /**
     * [speed] = tempo oranı (0.5 = yarı hız; 1.0 = değişmez). Çıkış uzunluğu ≈ giriş / speed.
     * [sampleRate] yalnızca çerçeve boyunu seçmek için kullanılır (~46 ms).
     */
    fun stretch(input: FloatArray, sampleRate: Int, speed: Double): FloatArray {
        require(speed > 0.0)
        if (kotlin.math.abs(speed - 1.0) < 1e-3 || input.isEmpty()) return input.copyOf()
        val n = if (sampleRate > 30000) 2048 else 1024           // çerçeve
        val hs = n / 2                                            // çıkış adımı
        val ha = hs * speed                                       // giriş adımı
        val tol = n / 4                                           // arama payı
        val outLen = (input.size / speed).roundToInt() + n
        val out = FloatArray(outLen)
        val norm = FloatArray(outLen)
        val win = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / n)).toFloat() }
        // 4'e seyreltilmiş kopya (benzerlik araması için)
        val dec = FloatArray(input.size / 4) { i -> (input[4 * i] + input[4 * i + 1] + input[4 * i + 2] + input[4 * i + 3]) * 0.25f }
        fun sample(i: Int) = if (i in input.indices) input[i] else 0f
        fun dsample(i: Int) = if (i in dec.indices) dec[i] else 0f

        var prevIn = 0
        var k = 0
        while (true) {
            val outPos = k * hs
            if (outPos >= outLen - n) break
            val nominal = (k * ha).roundToInt()
            if (nominal >= input.size) break
            val pos = if (k == 0) 0 else {
                // Doğal devam: önceki çerçevenin hs ötesi
                val natural = prevIn + hs
                // Kaba arama (4'e seyreltilmiş), sonra ±3 örnek inceltme
                var best = nominal; var bestScore = Double.NEGATIVE_INFINITY
                val m = n / 4
                var d = -tol
                while (d <= tol) {
                    val c = nominal + d
                    var s = 0.0
                    val a0 = c / 4; val b0 = natural / 4
                    for (j in 0 until m step 2) s += dsample(a0 + j) * dsample(b0 + j)
                    if (s > bestScore) { bestScore = s; best = c }
                    d += 4
                }
                var fine = best; var fineScore = Double.NEGATIVE_INFINITY
                for (dd in -3..3) {
                    val c = best + dd
                    var s = 0.0
                    for (j in 0 until n step 4) s += sample(c + j) * sample(natural + j)
                    if (s > fineScore) { fineScore = s; fine = c }
                }
                max(0, fine)
            }
            for (j in 0 until n) {
                val o = outPos + j
                if (o >= outLen) break
                out[o] += sample(pos + j) * win[j]
                norm[o] += win[j]
            }
            prevIn = pos
            k++
        }
        val len = min(outLen, (input.size / speed).roundToInt())
        return FloatArray(len) { i -> if (norm[i] > 1e-3f) out[i] / norm[i] else 0f }
    }
}
