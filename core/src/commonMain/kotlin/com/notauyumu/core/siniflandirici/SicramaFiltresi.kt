package com.notauyumu.core.siniflandirici

import com.notauyumu.core.KareKapisi
import com.notauyumu.core.Pitch
import com.notauyumu.core.SwiftF0Sonuc
import kotlin.math.abs
import kotlin.math.round

/**
 * EK3 X2 yöntem 5 (ölçüm; varsayılan kapalı, [com.notauyumu.core.X2Ayarlari.sicramaFiltresi]): kısa ani perde sıçraması
 * bölütlerini aykırı sayar. Hedef notaya bakmaz (Y-1): yalnız SwiftF0 perdesi, sesliliği ve düzeyi.
 *
 * Bölge: SwiftF0'ın kesintisiz sesli dizileri (komşu |Δ| < [SICRAMA_CENT], [DiziKapisi] ile aynı); ortancaları
 * [SICRAMA_CENT]'ten yakın ve aralarında en çok [BOSLUK_SN] olan komşu diziler birleşir. Bir bölge şu üçü birden
 * tutarsa atılır ("yabancı": ölçüm değerlendirilemedi olur, R-3):
 *  1. süresi ≤ [enUzunSn];
 *  2. önündeki ve arkasındaki [baglamSn] içindeki sesli karelerin (en az 5 kare olan taraflar) ortanca perdesinden
 *     ≥ [sicramaCent] uzak (oktav ya da yüzlerce cent);
 *  3. ([duzeyDb] > 0 ise) ortalama düzeyi bağlam karelerinin ortanca düzeyinden ≥ [duzeyDb] yüksek (ani bağırma).
 * `y45/sicrama.py` (keşif) ile aynı kural.
 */
class SicramaFiltresi private constructor(private val kareSn: DoubleArray, private val atilan: BooleanArray) : KareKapisi {
    override fun yabanci(tKayitSn: Double): Boolean {
        if (kareSn.isEmpty()) return false
        val adim = if (kareSn.size > 1) kareSn[1] - kareSn[0] else 0.016
        val i = round((tKayitSn - kareSn[0]) / adim).toInt()
        return i in atilan.indices && atilan[i]
    }

    /** Atılan kare sayısı (tanı). */
    val atilanSayi: Int get() = atilan.count { it }

    companion object {
        const val SICRAMA_CENT = 80.0
        const val BOSLUK_SN = 0.1
        const val EN_AZ_BAGLAM_KARE = 5

        fun olustur(
            sw: SwiftF0Sonuc,
            enUzunSn: Double = 1.0,
            baglamSn: Double = 0.5,
            sicramaCent: Double = 300.0,
            duzeyDb: Double = 5.0,
        ): SicramaFiltresi {
            val n = sw.size
            val t = sw.zamanSn
            val atilan = BooleanArray(n)
            val m = DoubleArray(n) { i -> if (sw.sesli(i) && sw.hz[i] > 0) Pitch.freqToMidi(sw.hz[i]) else Double.NaN }
            // Diziler ve birleşik bölgeler: (baş, son hariç, ortanca)
            val bolge = ArrayList<Triple<Int, Int, Double>>()
            var i = 0
            while (i < n) {
                if (m[i].isNaN()) { i++; continue }
                var k = i + 1
                while (k < n && !m[k].isNaN() && abs(m[k] - m[k - 1]) * 100 < SICRAMA_CENT) k++
                val med = ortanca(m, i, k)
                val son = bolge.lastOrNull()
                if (son != null && abs(med - son.third) * 100 < SICRAMA_CENT && t[i] - t[son.second - 1] <= BOSLUK_SN) {
                    bolge[bolge.size - 1] = Triple(son.first, k, ortanca(m, son.first, k))
                } else bolge += Triple(i, k, med)
                i = k
            }
            for ((a, b, med) in bolge) {
                if (t[b - 1] - t[a] + SwiftF0KareSn > enUzunSn) continue
                val once = sesliAralik(m, t, enAz(t, t[a] - baglamSn), a)
                val sonra = sesliAralik(m, t, b, enCok(t, t[b - 1] + baglamSn))
                val taraflar = listOf(once, sonra).filter { it.size >= EN_AZ_BAGLAM_KARE }
                if (taraflar.isEmpty()) continue
                if (!taraflar.all { tr -> abs(med - ortanca(tr.map { m[it] })) * 100 >= sicramaCent }) continue
                if (duzeyDb > 0) {
                    val bag = taraflar.flatten().map { sw.duzeyDb[it] }
                    var s = 0.0; var c = 0
                    for (q in a until b) if (!m[q].isNaN()) { s += sw.duzeyDb[q]; c++ }
                    if (c == 0 || s / c - ortanca(bag) < duzeyDb) continue
                }
                for (q in a until b) atilan[q] = true
            }
            return SicramaFiltresi(t, atilan)
        }

        private const val SwiftF0KareSn = 0.016

        private fun sesliAralik(m: DoubleArray, t: DoubleArray, a: Int, b: Int): List<Int> = (a until b).filter { !m[it].isNaN() }

        /** t[i] ≥ x olan ilk i. */
        private fun enAz(t: DoubleArray, x: Double): Int { var i = 0; while (i < t.size && t[i] < x) i++; return i }

        /** t[i] ≤ x olan son i + 1. */
        private fun enCok(t: DoubleArray, x: Double): Int { var i = t.size; while (i > 0 && t[i - 1] > x) i--; return i }

        private fun ortanca(m: DoubleArray, a: Int, b: Int): Double = ortanca((a until b).map { m[it] }.filter { !it.isNaN() })

        private fun ortanca(l: List<Double>): Double {
            val s = l.sorted(); val k = s.size
            return if (k % 2 == 1) s[k / 2] else (s[k / 2 - 1] + s[k / 2]) / 2
        }
    }
}

/** İki kapının birleşimi: biri yabancı derse yabancı. */
fun KareKapisi?.ve(obur: KareKapisi?): KareKapisi? = when {
    this == null -> obur
    obur == null -> this
    else -> KareKapisi { t -> this.yabanci(t) || obur.yabanci(t) }
}
