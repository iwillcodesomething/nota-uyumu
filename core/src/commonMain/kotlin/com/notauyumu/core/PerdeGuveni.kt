package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.round

/**
 * K-082 yöntem P (ön-kayıt `docs/olcumler/k082-P-onkayit.md`): Söyle sonucunda perde KESTİRİM hatasının (oktav dışı)
 * doğru söylenen notayı kırmızı yapmasını azaltmak. Varsayılan KAPALI ([ScoringSettings.perdeGuveni] = null); kapalıyken
 * ürün bit bit aynıdır.
 *
 * Kare düzeyinde, YAZILI HEDEFE BAKMADAN (Y-1) şüpheli kareler işaretlenir: ölçülmüş kare [PitchSample.guvenilir] = false
 * olur ama perdesi (midi) korunur ([supheli]). [Scorer.evaluate] bayrak açıkken bu kareleri birim penceresinden yalnız
 * yeterince güvenilir kare kalırsa çıkarır; kalmazsa kareler eski hâliyle sayılır (bu yöntem gri üretmez, R-3 kaçış
 * kapısı olmaz).
 */
data class PerdeGuveniAyar(
    /** Aday adı (rapor). */
    val ad: String,
    /** SwiftF0 güveni bu değerin altındaki sesli kare şüpheli (null: kural kapalı). */
    val swGuvenEsik: Double? = null,
    /** Kör YIN (güveni ≥ [yinGuvenEsik]) ile ürün karesi, oktav katlandıktan sonra bu kadar centten çok ayrışırsa şüpheli (null: kapalı). */
    val celiskiCent: Double? = null,
    val yinGuvenEsik: Double = 0.75,
    /** Kare, ±[komsuKare] komşu karelerin ortancasından (oktav katlanmış) bu kadar centten uzaksa şüpheli (null: kapalı). */
    val sicramaCent: Double? = null,
    val komsuKare: Int = 3,
) {
    companion object {
        /** Ön-kayıtlı adaylar (k082-P-onkayit.md §3). */
        val ONKAYIT: Map<String, PerdeGuveniAyar> = linkedMapOf(
            "P1" to PerdeGuveniAyar("P1 guven", swGuvenEsik = 0.5),
            "P2" to PerdeGuveniAyar("P2 celiski", celiskiCent = 50.0, yinGuvenEsik = 0.75),
            "P3" to PerdeGuveniAyar("P3 sicrama", sicramaCent = 150.0, komsuKare = 3),
        )
    }
}

object PerdeGuveni {
    /** Oktav katlanmış fark (cent, −600…600]: oktav kararı bu yöntemin kapsamı dışında. */
    fun katli(c: Double): Double = c - 1200 * round(c / 1200)

    /** Şüpheli kare: ölçülmüş (midi var), güvenilmez işaretli, kapı kapatmamış. Bayrak kapalıyken ürün böyle kare üretmez. */
    fun supheli(p: PitchSample): Boolean = p.midi != null && !p.guvenilir && !p.kapandi

    /**
     * Ürün karelerinin özellikleri (kare sırasıyla). [t] eser zamanı; [tk] kayıt zamanı. [m] oktav kararından sonraki,
     * [m0] önceki ölçüm (midi); [swm]/[swg] en yakın SwiftF0 karesinin perdesi (güven eşiğinden bağımsız) ve güveni; [ym]/[yg]
     * kör YIN (1024 örnek, karenin kayıt anına ortalanmış) perdesi ve güveni.
     */
    class Kareler(
        val t: DoubleArray, val m: Array<Double?>, val g: BooleanArray, val kap: BooleanArray, val yol: Array<String>,
        val m0: Array<Double?>, val swm: Array<Double?>, val swg: Array<Double?>, val ym: Array<Double?>, val yg: Array<Double?>,
    ) {
        val kareler: List<PitchSample> get() = t.indices.map { PitchSample(t[it], m[it], g[it], kap[it]) }

        /** [a, b) aralığındaki karelerin indeksleri (t sıralı varsayılmaz). */
        fun indeksler(a: Double, b: Double): List<Int> = t.indices.filter { t[it] >= a && t[it] < b }.sortedBy { t[it] }

        fun yaz(): Map<String, Any?> = linkedMapOf(
            "t" to t.toList(), "m" to m.toList(), "g" to g.toList(), "kap" to kap.toList(), "yol" to yol.toList(),
            "m0" to m0.toList(), "swm" to swm.toList(), "swg" to swg.toList(), "ym" to ym.toList(), "yg" to yg.toList(),
        )

        companion object {
            @Suppress("UNCHECKED_CAST")
            fun coz(j: Map<String, Any?>): Kareler {
                fun d(k: String) = (j[k] as List<Any?>).map { (it as Number?)?.toDouble() }.toTypedArray()
                return Kareler(
                    (j["t"] as List<Any?>).map { (it as Number).toDouble() }.toDoubleArray(), d("m"),
                    (j["g"] as List<Any?>).map { it as Boolean }.toBooleanArray(), (j["kap"] as List<Any?>).map { it as Boolean }.toBooleanArray(),
                    (j["yol"] as List<Any?>).map { it as String }.toTypedArray(), d("m0"), d("swm"), d("swg"), d("ym"), d("yg"),
                )
            }

            /**
             * [kareler] (oktav sonrası), [olcum] (öncesi), [yollar] ([HedefliOlcer] dalları), kayıt sesi ve SwiftF0 sonucu.
             * [kayitZamani]: eser zamanı → kayıt zamanı (sn); varsayılan özdeş.
             */
            fun hesapla(kareler: List<PitchSample>, olcum: List<PitchSample>, yollar: List<HedefliYol>, ses: FloatArray, sr: Int,
                        sw: SwiftF0Sonuc, kayitZamani: (Double) -> Double = { it }): Kareler {
                val n = kareler.size
                // Kör YIN: 1024 örnek / 22 050 Hz (≈ 46 ms; canlı göstergenin penceresi), başka hızda aynı süre
                val pencere = maxOf(1024, (1024.0 * sr / 22050).toInt())
                val yin = YinDetector(sr, pencere)
                val buf = FloatArray(pencere)
                val swm = arrayOfNulls<Double>(n); val swg = arrayOfNulls<Double>(n); val ym = arrayOfNulls<Double>(n); val yg = arrayOfNulls<Double>(n)
                for (i in 0 until n) {
                    val tk = kayitZamani(kareler[i].timeSec)
                    if (sw.size > 0) {
                        val j = round(tk / SwiftF0.KARE_SN).toInt().coerceIn(0, sw.size - 1)
                        swg[i] = sw.guven[j]
                        swm[i] = if (sw.hz[j] > 0) Pitch.freqToMidi(sw.hz[j]) else null
                    }
                    val bas = (tk * sr).toInt() - pencere / 2
                    if (bas >= 0 && bas + pencere <= ses.size) {
                        ses.copyInto(buf, 0, bas, bas + pencere)
                        val r = yin.detect(buf)
                        yg[i] = r.confidence
                        ym[i] = if (r.freq > 0) Pitch.freqToMidi(r.freq) else null
                    }
                }
                return Kareler(
                    DoubleArray(n) { kareler[it].timeSec }, Array(n) { kareler[it].midi }, BooleanArray(n) { kareler[it].guvenilir },
                    BooleanArray(n) { kareler[it].kapandi }, Array(n) { yollar[it].name }, Array(n) { olcum[it].midi }, swm, swg, ym, yg,
                )
            }
        }
    }

    /** Ayarın kurallarıyla şüpheli kareleri işaretler (hedefe bakmadan). */
    fun uygula(k: Kareler, a: PerdeGuveniAyar): List<PitchSample> {
        val sirali = k.t.indices.sortedBy { k.t[it] }
        val out = k.kareler.toMutableList()
        for ((s, i) in sirali.withIndex()) {
            val m = k.m[i] ?: continue
            if (!k.g[i] || k.kap[i]) continue
            var sup = false
            a.swGuvenEsik?.let { e -> val g = k.swg[i]; if (g != null && g < e) sup = true }
            a.celiskiCent?.let { d ->
                val y = k.ym[i]; val yg = k.yg[i]
                if (y != null && yg != null && yg >= a.yinGuvenEsik && abs(katli((m - y) * 100)) > d) sup = true
            }
            a.sicramaCent?.let { d ->
                val kom = ((s - a.komsuKare)..(s + a.komsuKare)).filter { it != s && it in sirali.indices }.mapNotNull { j ->
                    val q = sirali[j]; if (k.g[q] && !k.kap[q]) k.m[q] else null }
                if (kom.size >= a.komsuKare) {
                    val fark = kom.map { katli((m - it) * 100) }.sorted()
                    if (abs(fark[fark.size / 2]) > d) sup = true
                }
            }
            if (sup) out[i] = out[i].copy(guvenilir = false)
        }
        return out
    }
}
