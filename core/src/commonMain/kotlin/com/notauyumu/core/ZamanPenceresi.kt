package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * K-082 yöntem B: müzikal zaman penceresi (GOREV-INSAN-DOGRUSU §3, §6 B; ön-kayıt docs/olcumler/k082-B-onkayit.md).
 *
 * Korist notaya biraz erken ya da geç girer, biraz erken ya da geç bırakır; eser (eşlik) zamanıyla bakılınca notanın
 * penceresine komşu notanın kareleri düşer ve doğru söylenen nota kırmızı görünür. Bu nesne ölçümlerin zamanını, her nota
 * sınırını yazılı yerinin ±Δ çevresinde yerel hizalayarak eser zamanına taşır; puanlama ([Scorer.evaluate]) sonra
 * değişmeden koşar. Böylece zamanlama sapması perde kırmızısı üretmez.
 *
 * Güvenceler:
 *  - Sınır yalnız ±Δ içinde kayar; her nota hizalı hâlde en az [Ayar.enAzPay] × yazılı süre kadar yer tutar: hiçbir
 *    notanın karelerinin tamamı komşuya verilemez, yanlış söylenen nota kendi karelerinin çoğuyla kırmızı kalır.
 *  - Kare dışlanmaz, gri üretilmez; sessiz ya da güvenilmeyen kare maliyetsizdir ve düştüğü notada ürün kuralıyla sayılır
 *    (Y-1: hedefe bakarak "ses yoksa ölçme" yok).
 *  - Hedef perde yalnız sınırın ZAMANINI seçmek için kullanılır; perde kararı ürün puanlamasındadır.
 */
object ZamanPenceresi {
    /**
     * [deltaEnAzSn]: Δ'nın alt sınırı; [deltaVurusOrani]: Δ ≥ vuruş × bu oran; [deltaEnCokSn]: Δ'nın üst sınırı
     * (vuruş oranı bunu aşamaz; alt sınır her zaman geçerli). [enAzPay]: nota bölütünün hizalı en kısa uzunluğu (yazılı
     * sürenin oranı).
     */
    data class Ayar(
        val ad: String,
        val deltaEnAzSn: Double,
        val deltaVurusOrani: Double,
        val deltaEnCokSn: Double = Double.MAX_VALUE,
        val enAzPay: Double = 0.5,
    ) {
        fun delta(vurusSn: Double): Double = maxOf(deltaEnAzSn, minOf(vurusSn * deltaVurusOrani, deltaEnCokSn))
    }

    /** Ön-kayıttaki adaylar (k082-B-onkayit §2). */
    val B1 = Ayar("B1", 0.12, 1.0 / 8)
    val B2 = Ayar("B2", 0.22, 1.0 / 8)
    val B3 = Ayar("B3", 0.12, 1.0 / 2, deltaEnCokSn = 0.35)
    val B4 = Ayar("B4", 0.22, 1.0 / 8, enAzPay = 0.34)
    val ADAYLAR = listOf(B1, B2, B3, B4)

    const val ADIM_SN = 0.01
    const val BITISIK_SN = 0.03
    const val MALIYET_CENT = 150.0
    const val SUS_MALIYET = 0.5
    const val DUZENLEME = 1.0
    const val AKORT_PENCERE_SN = 6.0
    const val AKORT_KABUL_CENT = 50.0
    const val AKORT_EN_COK_CENT = 45.0
    const val SUS_EN_AZ_SN = 0.01

    /** Hizalama sonucu: [yazili] ve [hizali] aynı uzunlukta, ikisi de artan sınır zamanları (sn). */
    class Hizalama(val yazili: DoubleArray, val hizali: DoubleArray) {
        /** Kayıttaki (hizalı) zamanı eser (yazılı) zamanına taşır: parça parça doğrusal; uçlarda sabit öteleme. */
        fun yaziliZaman(t: Double): Double {
            val n = hizali.size
            if (n == 0) return t
            if (t <= hizali[0]) return t - (hizali[0] - yazili[0])
            if (t >= hizali[n - 1]) return t - (hizali[n - 1] - yazili[n - 1])
            var lo = 0; var hi = n - 1
            while (hi - lo > 1) { val m = (lo + hi) ushr 1; if (hizali[m] <= t) lo = m else hi = m }
            val d = hizali[hi] - hizali[lo]
            return if (d <= 1e-9) yazili[lo] else yazili[lo] + (t - hizali[lo]) * (yazili[hi] - yazili[lo]) / d
        }
    }

    /** Bölüt: iki ardışık sınır arası; [hedef] boşsa sus. */
    private class Bolut(val hedef: IntArray, val yaziliSure: Double)

    /** [samples] (zamana göre sıralı) zamanlarını hizalayıp eser zamanına taşır; sıra korunur. */
    fun uygula(line: VoiceLine, measures: List<Measure>, samples: List<PitchSample>, ayar: Ayar, forgiveOctave: Boolean = false): List<PitchSample> {
        if (samples.isEmpty() || line.notes.isEmpty()) return samples
        val h = hizala(line, measures, samples, ayar, forgiveOctave)
        return samples.map { p -> p.copy(timeSec = h.yaziliZaman(p.timeSec), notaBasiSn = p.notaBasiSn?.let(h::yaziliZaman)) }
    }

    fun hizala(line: VoiceLine, measures: List<Measure>, samples: List<PitchSample>, ayar: Ayar, forgiveOctave: Boolean = false): Hizalama {
        // 1. Sınırlar ve bölütler (akor grubu tek nota)
        val gruplar = line.notes.groupBy { it.chordGroup }.values.map { g -> g.sortedBy { it.midi } }.sortedBy { g -> g.minOf { it.startSec } }
        val w = ArrayList<Double>(); val bolut = ArrayList<Bolut>()
        for (g in gruplar) {
            val s = g.minOf { it.startSec }; val e = g.maxOf { it.endSec }
            if (e - s <= 1e-6) continue
            val hedef = g.map { it.midi }.distinct().toIntArray()
            if (w.isEmpty()) w += s
            else if (s - w.last() >= BITISIK_SN) { bolut += Bolut(IntArray(0), s - w.last()); w += s }
            else if (s < w.last()) { // üst üste binen grup: sınırı kaydırmadan bir öncekinin sonuna bitiştir
                if (e <= w.last() + 1e-6) continue
            }
            bolut += Bolut(hedef, e - maxOf(s, w.last())); w += e
        }
        val m = w.size
        if (m < 2) return Hizalama(w.toDoubleArray(), w.toDoubleArray())
        val ws = w.toDoubleArray()

        // 2. Kare maliyetleri için akort (±6 sn'de yazılı hedefe ±50 c yakın karelerin ortancası)
        val t = DoubleArray(samples.size) { samples[it].timeSec }
        val sesli = BooleanArray(samples.size) { samples[it].guvenilir && samples[it].midi != null }
        val yakin = ArrayList<Pair<Double, Double>>()
        for ((i, p) in samples.withIndex()) {
            if (!sesli[i]) continue
            val k = bolutAt(ws, p.timeSec) ?: continue
            val b = bolut[k]; if (b.hedef.isEmpty()) continue
            val c = enYakin(p.midi!!, b.hedef, forgiveOctave)
            if (abs(c) <= AKORT_KABUL_CENT) yakin += p.timeSec to c
        }
        val yt = DoubleArray(yakin.size) { yakin[it].first }
        val akortOnbellek = HashMap<Int, Double>()
        fun akort(x: Double): Double = akortOnbellek.getOrPut((x * 2).toInt()) {
            val lo = altSinir(yt, x - AKORT_PENCERE_SN); val hi = altSinir(yt, x + AKORT_PENCERE_SN)
            if (hi - lo < 15) 0.0 else {
                val v = DoubleArray(hi - lo) { yakin[lo + it].second }; v.sort(); v[v.size / 2].coerceIn(-AKORT_EN_COK_CENT, AKORT_EN_COK_CENT)
            }
        }
        fun maliyet(i: Int, b: Bolut): Double {
            if (!sesli[i]) return 0.0
            if (b.hedef.isEmpty()) return SUS_MALIYET
            val c = enYakin(samples[i].midi!!, b.hedef, forgiveOctave) - akort(t[i])
            return minOf(1.0, abs(c) / MALIYET_CENT)
        }

        // 3. Sınır adayları: yazılı yer ± Δ (10 ms adım); uçtaki iki sınır da aynı kuralla
        val delta = DoubleArray(m) { k -> ayar.delta(vurus(measures, ws[k])) }
        val aday = Array(m) { k ->
            val n = (delta[k] / ADIM_SN).roundToInt()
            DoubleArray(2 * n + 1) { j -> ws[k] + (j - n) * ADIM_SN }
        }
        // 4. Dinamik programlama: dp[k][j] = sınır k aday j'de iken en küçük toplam maliyet
        val sonsuz = Double.MAX_VALUE / 4
        var dp = DoubleArray(aday[0].size) { j -> DUZENLEME * abs(aday[0][j] - ws[0]) / delta[0] }
        val geri = arrayOfNulls<IntArray>(m)
        for (k in 0 until m - 1) {
            val b = bolut[k]
            val a0 = aday[k]; val a1 = aday[k + 1]
            // bölüt maliyeti önek toplamı: [a0.first, a1.last] aralığındaki kareler
            val lo = altSinir(t, a0.first()); val hi = altSinir(t, a1.last() + 1e-9)
            val onek = DoubleArray(hi - lo + 1)
            for (i in lo until hi) onek[i - lo + 1] = onek[i - lo] + maliyet(i, b)
            fun P(x: Double): Double = onek[altSinir(t, x).coerceIn(lo, hi) - lo]
            val p0 = DoubleArray(a0.size) { P(a0[it]) }
            val enAz = if (b.hedef.isEmpty()) SUS_EN_AZ_SN else ayar.enAzPay * b.yaziliSure
            val yeni = DoubleArray(a1.size) { sonsuz }
            val g = IntArray(a1.size) { -1 }
            for (j in a1.indices) {
                val pj = P(a1[j])
                val duz = DUZENLEME * abs(a1[j] - ws[k + 1]) / delta[k + 1]
                var en = sonsuz; var ei = -1
                for (i in a0.indices) {
                    if (dp[i] >= sonsuz || a1[j] - a0[i] < enAz - 1e-9) continue
                    val v = dp[i] + (pj - p0[i])
                    if (v < en) { en = v; ei = i }
                }
                if (ei >= 0) { yeni[j] = en + duz; g[j] = ei }
            }
            if (yeni.all { it >= sonsuz }) {
                // olurlu yol yok (ör. çok sıkışık sınırlar): hizalama yapılmaz
                return Hizalama(ws, ws.copyOf())
            }
            dp = yeni; geri[k + 1] = g
        }
        val hz = DoubleArray(m)
        var j = dp.indices.minBy { dp[it] }
        for (k in m - 1 downTo 0) {
            hz[k] = aday[k][j]
            if (k > 0) j = geri[k]!![j]
        }
        return Hizalama(ws, hz)
    }

    private fun enYakin(midi: Double, hedef: IntArray, forgiveOctave: Boolean): Double {
        var en = Double.MAX_VALUE
        for (h in hedef) { val c = Pitch.centsOff(midi, h, forgiveOctave); if (abs(c) < abs(en)) en = c }
        return en
    }

    /** Zamanın düştüğü bölüt (sınır dizisi [ws]); dışarıdaysa null. */
    private fun bolutAt(ws: DoubleArray, x: Double): Int? {
        if (x < ws.first() || x >= ws.last()) return null
        val i = altSinir(ws, x)
        return if (i < ws.size && ws[i] == x) i else i - 1
    }

    /** Sınır zamanındaki vuruş süresi (sn): ölçü süresi / vuruş sayısı; ölçü yoksa en yakın ölçü, hiç yoksa 0,5 sn. */
    private fun vurus(measures: List<Measure>, x: Double): Double {
        val m = measures.firstOrNull { x >= it.startSec && x < it.endSec } ?: measures.minByOrNull { minOf(abs(it.startSec - x), abs(it.endSec - x)) }
        ?: return 0.5
        val n = maxOf(1, m.beats.size)
        return ((m.endSec - m.startSec) / n).takeIf { it > 0 } ?: 0.5
    }

    private fun altSinir(a: DoubleArray, key: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (a[mid] < key) lo = mid + 1 else hi = mid }
        return lo
    }
}
