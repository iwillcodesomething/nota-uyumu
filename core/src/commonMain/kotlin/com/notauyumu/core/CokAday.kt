package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * K-082 yöntem M (ön-kayıt `docs/olcumler/k082-M-onkayit.md`): ölçerin kör perde girdisi ([HedefliAkis.karar]'a giden
 * "yin") tek SwiftF0 perdesi yerine kare başına birkaç ADAY perdeden seçilir. Seçim YAZILI HEDEFE BAKMAZ (Y-1):
 * yalnız adayın kendi kanıtı (puan), şarkıcının zamandaki sürekliliği (komşu karelerle perde farkı) ve isteğe bağlı olarak
 * kaydın kendi ses aralığı (bütün kaydın SwiftF0 birinci adaylarından; yazılı parti aralığı değil).
 *
 * Varsayılan KAPALI: [SoyleSonrasiOlcum.olc] `cokAday = null` iken ölçer bit bit eskisidir. Seslilik değişmez (Y-26): yalnız
 * SwiftF0'ın sesli dediği karelerde perde seçilir; sessiz kare sessiz kalır.
 */
data class CokAdayAyar(
    val ad: String,
    /** Aday puanı (0–1) bunun altındaysa (birinci aday hariç) aday sayılmaz. */
    val enAzPuan: Double = 0.05,
    /** Komşu karelerin perde farkı maliyeti (yarım ses başına; [sicramaTavan] yarım seste doyar). */
    val gecisAgirlik: Double = 0.5,
    val sicramaTavan: Double = 12.0,
    /** Kaydın kendi ses aralığı önseli (0: kapalı): aralığın [aralikPay] yarım ses dışındaki her yarım ses için maliyet. */
    val aralikAgirlik: Double = 0.0,
    val aralikPay: Double = 3.0,
    /** Basic Pitch tepeleri (≥ [bpEsik]) aday olarak eklenir mi (ince perdesi [CokAday.incelt] ile; inceltilemeyen aday atılır). */
    val basicPitch: Boolean = false,
    val bpEsik: Double = 0.3,
    /** Basic Pitch adayına verilen puan (olasılık × bu katsayı). */
    val bpPuanKatsayi: Double = 0.5,
) {
    companion object {
        /** Ön-kayıtlı adaylar (k082-M-onkayit.md §3); başka varyant denenmez. */
        val ONKAYIT: Map<String, CokAdayAyar> = linkedMapOf(
            "M1" to CokAdayAyar("M1 sureklilik"),
            "M2" to CokAdayAyar("M2 sureklilik+aralik", aralikAgirlik = 1.0),
            "M3" to CokAdayAyar("M3 sureklilik+aralik+BasicPitch", aralikAgirlik = 1.0, basicPitch = true),
        )
    }
}

object CokAday {
    /** Kare başına SwiftF0 aday sayısı. */
    const val K = 3

    /** Basic Pitch adayının inceltme penceresi (örnek, 22 050 Hz'de ≈ 93 ms) ve en çok normalize fark. */
    const val INCELT_PENCERE_SN = 0.093
    const val INCELT_ESIK = 0.8

    /**
     * Basic Pitch adayı (yarım ses çözünürlüğünde [midi]) için ince perde: kaydın [merkezSn] anına ortalı pencerede YIN
     * normalize fark işlevi yalnız [midi] ±0,6 yarım ses gecikme aralığında aranır, en küçük nokta parabolle inceltilir.
     * Periyodiklik yoksa (en küçük değer > [INCELT_ESIK]) null. Hedefe bakmaz: aralık adayın kendisinden.
     */
    fun incelt(ses: FloatArray, sr: Int, merkezSn: Double, midi: Double): Double? {
        val w = (INCELT_PENCERE_SN * sr).toInt()
        val tauEnAz = max(2, (sr / Pitch.midiToFreq(midi + 0.6)).toInt())
        val tauEnCok = (sr / Pitch.midiToFreq(midi - 0.6)).toInt() + 1
        val bas = (merkezSn * sr).toInt() - (w + tauEnCok) / 2
        if (bas < 0 || bas + w + tauEnCok + 1 >= ses.size || tauEnCok >= w) return null
        // Normalize fark: c(τ) = Σ(x_j − x_{j+τ})² / Σ(x_j² + x_{j+τ}²) ∈ [0, 2]; 0 tam periyodik (yalnız aday aralığı)
        val c = DoubleArray(tauEnCok + 2) { 2.0 }
        for (tau in tauEnAz - 1..tauEnCok + 1) {
            var s = 0.0; var e = 0.0
            for (j in 0 until w) { val x = ses[bas + j]; val y = ses[bas + j + tau]; s += (x - y).toDouble() * (x - y); e += x.toDouble() * x + y.toDouble() * y }
            c[tau] = if (e > 0) s / e else 2.0
        }
        var en = tauEnAz
        for (tau in tauEnAz..tauEnCok) if (c[tau] < c[en]) en = tau
        if (c[en] > INCELT_ESIK) return null
        val a0 = c[en - 1]; val a1 = c[en]; val a2 = c[en + 1]
        val pay = a0 - 2 * a1 + a2
        val kay = if (pay != 0.0) (0.5 * (a0 - a2) / pay).coerceIn(-1.0, 1.0) else 0.0
        val m = Pitch.freqToMidi(sr / (en + kay))
        return if (abs(m - midi) <= 0.7) m else null
    }

    /** Seçilen iz: SwiftF0 kare indisine göre MIDI (null: sessiz/aday yok). */
    class Iz(val midi: Array<Double?>, val degisti: Int)

    /**
     * Kare başına adaylar ([sw] sesli kareleri; [ad] SwiftF0 adayları; [ek]: kare indisi → ek adaylar (MIDI, puan), ör. Basic Pitch)
     * arasından Viterbi ile en düşük maliyetli yol. Sessiz kare yolu böler (iki yanı bağımsız).
     */
    fun sec(sw: SwiftF0Sonuc, ad: SwiftF0Adaylar, a: CokAdayAyar, ek: ((Int) -> List<Pair<Double, Double>>)? = null): Iz {
        val n = sw.size
        val adaylar = Array(n) { i ->
            if (!sw.sesli(i) || sw.hz[i] <= 0) emptyList()
            else {
                val l = ArrayList<Pair<Double, Double>>()
                // Birinci aday her zaman ürünün perdesi (ürünle aynı çözümleme)
                l += Pitch.freqToMidi(sw.hz[i]) to (ad.puan.getOrNull(i)?.firstOrNull() ?: 1.0)
                val m0 = l[0].first
                // Oktav kararı bu yöntemin işi değil (K-069, OktavKarari): birinci adayın oktav eşdeğerleri aday sayılmaz
                fun oktavi(m: Double) = abs(m - m0) > 6 && abs(PerdeGuveni.katli((m - m0) * 100)) <= 60
                val h = ad.hz.getOrNull(i) ?: DoubleArray(0)
                for (j in h.indices) {
                    val m = Pitch.freqToMidi(h[j]); val p = ad.puan[i][j]
                    if (p >= a.enAzPuan && l.none { abs(it.first - m) < 0.5 } && !oktavi(m)) l += m to p
                }
                ek?.invoke(i)?.forEach { (m, p) -> if (l.none { abs(it.first - m) < 0.6 } && !oktavi(m)) l += m to p }
                l
            }
        }
        // Kaydın kendi aralığı: sesli karelerin birinci adayının %10–%90 dilimi (hedefe bakmaz)
        val birinci = (0 until n).filter { sw.sesli(it) && sw.hz[it] > 0 && sw.guven[it] >= 0.5 }.map { Pitch.freqToMidi(sw.hz[it]) }.sorted()
        val alt = if (birinci.isEmpty()) 0.0 else birinci[(birinci.size * 0.1).toInt()] - a.aralikPay
        val ust = if (birinci.isEmpty()) 200.0 else birinci[min(birinci.size - 1, (birinci.size * 0.9).toInt())] + a.aralikPay
        fun yayin(i: Int, k: Int): Double {
            val (m, p) = adaylar[i][k]
            var c = -ln(max(p, 1e-3))
            if (a.aralikAgirlik > 0) c += a.aralikAgirlik * (max(0.0, alt - m) + max(0.0, m - ust))
            return c
        }
        val out = arrayOfNulls<Double>(n)
        var degisti = 0
        var i = 0
        while (i < n) {
            if (adaylar[i].isEmpty()) { i++; continue }
            var j = i
            while (j < n && adaylar[j].isNotEmpty()) j++
            // [i, j) sesli bölüt: Viterbi
            val maliyet = ArrayList<DoubleArray>(); val geri = ArrayList<IntArray>()
            maliyet += DoubleArray(adaylar[i].size) { yayin(i, it) }; geri += IntArray(adaylar[i].size) { -1 }
            for (q in i + 1 until j) {
                val onceki = maliyet.last(); val oa = adaylar[q - 1]
                val c = DoubleArray(adaylar[q].size); val g = IntArray(adaylar[q].size)
                for (k in adaylar[q].indices) {
                    var en = Double.MAX_VALUE; var ek0 = 0
                    for (o in oa.indices) {
                        val v = onceki[o] + a.gecisAgirlik * min(abs(adaylar[q][k].first - oa[o].first), a.sicramaTavan)
                        if (v < en) { en = v; ek0 = o }
                    }
                    c[k] = en + yayin(q, k); g[k] = ek0
                }
                maliyet += c; geri += g
            }
            var k = maliyet.last().indices.minByOrNull { maliyet.last()[it] }!!
            for (q in j - 1 downTo i) {
                out[q] = adaylar[q][k].first
                if (k != 0) degisti++
                k = geri[q - i][k]
            }
            i = j
        }
        return Iz(out, degisti)
    }
}
