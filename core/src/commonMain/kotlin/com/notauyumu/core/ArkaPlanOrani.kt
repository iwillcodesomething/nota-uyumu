package com.notauyumu.core

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Görev 7 §6.2 (tanım Görev 3, `GercekPuanTest` / `Hakem.belirginlik` ile aynı hesap): bir parti kaydında öbür
 * partilerin ne kadar duyulduğu. Her nota (≥ 0,25 sn, akor başına bir) için ortasında [t0 = baş + 0,08, t1 = son − 0,04)
 * aralığında, o anda çalan öbür parti notalarından (yazılı notayla aynı perde sınıfında olmayanlar) en belirgininin
 * yazılı notaya oranı; kaydın oranı bu değerlerin ortancası. Tek sesli kayıtta ~0; öbür partiler duyuluyorsa yüksek.
 * Belirginlik: ilk 5 harmoniğin (±30 cent içindeki tepe, 0,8^h ağırlık) karelere göre ortalaması (Hann, 4096, adım 256).
 *
 * Ölçülen değerler (`docs/olcumler/arka-plan.json`): temiz Bisiklet Bas 0,16; arka planlı Kızılcık Alto 0,28,
 * Bas 0,43, Soprano 0,48. Eşik [ESIK] ikisinin arasında.
 */
object ArkaPlanOrani {
    /** Bu oranın üstünde hazırlayan uyarılır, pakete yazılır, korist sonuç ekranında not görür. */
    const val ESIK = 0.25

    private const val N = 4096
    private const val ADIM = 256

    fun asildiMi(oran: Double?): Boolean = oran != null && oran.isFinite() && oran > ESIK

    /**
     * [ses] kaydı [score] ile aynı zaman ekseninde olmalı (parti kaydı eksene gerildikten sonra). [lineId] kaydın
     * partisi. Değerlendirilecek nota yoksa (öbür partiler hiç eşlik etmiyor) null.
     */
    fun hesapla(ses: FloatArray, sr: Int, score: Score, lineId: String): Double? {
        val line = score.lines.firstOrNull { it.id == lineId } ?: return null
        val obur = score.lines.filter { it.id != lineId }
        val hesap = Belirginlik(ses, sr)
        val oranlar = line.notes.distinctBy { it.chordGroup }.filter { it.durationSec >= 0.25 }.mapNotNull { n ->
            val t0 = n.startSec + 0.08; val t1 = n.endSec - 0.04
            val calan = obur.flatMap { l -> l.notes.filter { it.startSec < t1 && it.endSec > t0 } }
                .map { it.midi }.filter { (it - n.midi).mod(12) != 0 }.distinct()
            if (calan.isEmpty()) null else {
                val b = hesap.pencere(t0, t1, listOf(n.midi) + calan) ?: return@mapNotNull null
                val y = b[0]
                if (y <= 0) null else (1 until b.size).maxOf { b[it] } / y
            }
        }.sorted()
        return if (oranlar.isEmpty()) null else oranlar[oranlar.size / 2]
    }

    /** Kare kare spektrumu yalnız istenen aralıkta hesaplar (bütün kaydın spektrumu bellekte tutulmaz). */
    private class Belirginlik(private val ses: FloatArray, private val sr: Int) {
        private val fft = Fft(N)
        private val re = DoubleArray(N); private val im = DoubleArray(N)
        private val w = DoubleArray(N) { 0.5 - 0.5 * cos(2 * PI * it / N) }
        private val kare = maxOf(0, (ses.size - N) / ADIM)
        private val binSay = 4200 * N / sr
        private val genlik = FloatArray(binSay)

        /** [t0, t1) aralığında her perdenin belirginliği ([midiler] sırasıyla); aralıkta kare yoksa null. */
        fun pencere(t0: Double, t1: Double, midiler: List<Int>): DoubleArray? {
            val a = ((t0 * sr - N / 2) / ADIM).toInt().coerceIn(0, kare); val b = ((t1 * sr - N / 2) / ADIM).toInt().coerceIn(a, kare)
            if (b <= a) return null
            val top = DoubleArray(midiler.size)
            for (f in a until b) {
                for (i in 0 until N) { re[i] = ses[f * ADIM + i] * w[i]; im[i] = 0.0 }
                fft.transform(re, im)
                for (k in 0 until binSay) genlik[k] = sqrt(re[k] * re[k] + im[k] * im[k]).toFloat()
                for ((j, m) in midiler.withIndex()) top[j] += harmonik(m)
            }
            for (j in top.indices) top[j] /= (b - a)
            return top
        }

        private fun harmonik(midi: Int): Double {
            val f0 = Pitch.midiToFreq(midi.toDouble())
            var s = 0.0
            for (h in 1..5) {
                val lo = (h * f0 * 2.0.pow(-0.3 / 12) * N / sr).toInt(); val hi = (h * f0 * 2.0.pow(0.3 / 12) * N / sr).toInt() + 1
                if (hi >= binSay) break
                var m = 0f; for (k in lo..hi) if (genlik[k] > m) m = genlik[k]
                s += m * 0.8.pow(h - 1)
            }
            return s
        }
    }
}
