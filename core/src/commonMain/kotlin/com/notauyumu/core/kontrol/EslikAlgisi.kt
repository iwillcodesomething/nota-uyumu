package com.notauyumu.core.kontrol

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * K-051 eşlik algısı (v5 F2, ön-kayıt ek 1): tek sesli korist kaydında belirgin tonal tepeler korist perdesinin (SwiftF0 f0)
 * harmoniklerindedir; piyano ya da başka partiler harmonik dışı tonal tepe getirir. Puan = sesli karelerde (her 4. kare)
 * harmonik dışı belirgin tepelerin enerjisinin bütün belirgin tepelere oranı, kayıt boyunca ortalama. Geniş bantlı ev gürültüsü
 * tonal tepe üretmediği için puanı az etkiler. Hedef notaya bakmaz (Y-1, K-045): yalnız kaydın kendi f0'ı kullanılır.
 */
object EslikAlgisi {
    /** Belirgin tepe: komşu ±20 kutunun ortancasından en az bu kadar (dB) yüksek; karenin en yükseğinden en çok [ALT_DB] aşağı. */
    var BELIRGIN_DB = 12.0
    var ALT_DB = 40.0
    /** Harmonik payı (frekansın oranı). */
    var PAY = 0.03

    fun puan(ses: FloatArray, sr: Int, kareSn: DoubleArray, kareMidi: DoubleArray): Double {
        if (ses.isEmpty() || sr <= 0) return Double.NaN
        val n = Fft.kuvvet2((0.07 * sr).roundToInt()).coerceAtLeast(256)
        val fft = Fft(n)
        val pencere = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / (n - 1)) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        val kutu = sr.toDouble() / n
        val lo = max(1, (150 / kutu).toInt()); val hi = min(n / 2 - 2, (4000 / kutu).toInt())
        val db = DoubleArray(n / 2); val guc = DoubleArray(n / 2)
        var toplam = 0.0; var sayi = 0
        var k = 0
        while (k < kareSn.size) {
            val m = kareMidi[k]
            val c = (kareSn[k] * sr).roundToInt()
            if (!m.isNaN() && c - n / 2 >= 0 && c + n / 2 <= ses.size) {
                for (i in 0 until n) { re[i] = ses[c - n / 2 + i] * pencere[i]; im[i] = 0.0 }
                fft.transform(re, im)
                var mx = -1e9
                for (i in 0 until n / 2) { guc[i] = re[i] * re[i] + im[i] * im[i]; db[i] = 10 * log10(guc[i] + 1e-24); if (i in lo..hi && db[i] > mx) mx = db[i] }
                val f0 = 440.0 * 2.0.pow((m - 69) / 12)
                var tepe = 0.0; var yabanci = 0.0
                val komsu = DoubleArray(41)
                for (i in lo..hi) {
                    if (db[i] < db[i - 1] || db[i] < db[i + 1] || db[i] < mx - ALT_DB) continue
                    val a = max(0, i - 20); val b = min(n / 2 - 1, i + 20); val say = b - a + 1
                    for (j in a..b) komsu[j - a] = db[j]
                    komsu.sort(0, say)
                    if (db[i] - komsu[say / 2] < BELIRGIN_DB) continue
                    tepe += guc[i]
                    val f = i * kutu; val h = f / f0
                    if (h.roundToInt() < 1 || abs(h - h.roundToInt()) * f0 > max(PAY * f, 1.5 * kutu)) yabanci += guc[i]
                }
                if (tepe > 0) { toplam += yabanci / tepe; sayi++ }
            }
            k += 4
        }
        return if (sayi == 0) Double.NaN else toplam / sayi
    }
}
