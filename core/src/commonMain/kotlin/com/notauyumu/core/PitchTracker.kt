package com.notauyumu.core

/**
 * Mikrofon akışından perde ölçümleri üretir: 2'ye seyreltme (≥32 kHz girişte), kayan pencere, YIN, güven eşiği
 * ve medyan süzgeci. Android ses motoru ile aynı ayarlar (≈46 ms pencere, ≈23 ms adım); web oynatıcı bu sınıfı
 * Kotlin/JS üzerinden kullanır.
 */
class PitchTracker(val inputRate: Int, private val window: Int = 1024, private val hop: Int = 512, suzgec: Int = 5, private val guven: Double = 0.75) {
    private val decim = if (inputRate >= 32000) 2 else 1
    val analysisRate: Int = inputRate / decim
    /** Pencerenin süresi (sn): ölçüm zamanı pencerenin ortasına (bitiş − yarım pencere) yazılmalıdır. */
    val windowSec: Double = window.toDouble() / analysisRate
    private val yin = YinDetector(analysisRate, window)
    private val smoother = MedianSmoother(suzgec)
    private val buf = FloatArray(window)
    private var filled = 0          // analiz örneklerinde, son ölçümden beri
    private var pendingHalf = Float.NaN // seyreltmede eşi beklenen örnek
    private var consumed = 0L       // şimdiye kadar okunan giriş örneği


    /**
     * Yeni giriş bloğunu işler. Her ölçüm için [giriş örnek sırası (pencere sonu), midi ya da NaN] çifti döner
     * (düz dizi: çiftler art arda).
     */
    fun push(input: FloatArray): DoubleArray {
        val out = ArrayList<Double>()
        for (x in input) {
            consumed++
            val v: Float
            if (decim == 2) {
                if (pendingHalf.isNaN()) { pendingHalf = x; continue }
                v = (pendingHalf + x) * 0.5f; pendingHalf = Float.NaN
            } else v = x
            // Pencerenin son [hop] örneğini doldur; dolunca ölç ve pencereyi bir adım kaydır.
            buf[window - hop + filled] = v
            filled++
            if (filled >= hop) {
                filled = 0
                val r = yin.detect(buf)
                val midi = if (r.freq > 0 && r.confidence > guven) Pitch.freqToMidi(r.freq) else null
                val sm = smoother.push(midi)
                out += consumed.toDouble(); out += sm ?: Double.NaN
                buf.copyInto(buf, 0, hop, window)
            }
        }
        return out.toDoubleArray()
    }

    fun reset() { buf.fill(0f); filled = 0; pendingHalf = Float.NaN; consumed = 0; smoother.push(null) }
}
