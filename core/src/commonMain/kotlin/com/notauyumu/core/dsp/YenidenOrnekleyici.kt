package com.notauyumu.core.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Akışlı, gecikmesi dengelenmiş yeniden örnekleyici (Kaiser pencereli sinc, çok fazlı tablo). JVM ve JS aynı kod.
 *
 * Çıkış örneği j, girişte j·girisSr/cikisSr konumuna denk gelir (gecikme yok sayılır: sonuçtaki zaman ekseni girişle
 * aynı). Bu yüzden bir çıkış örneği, girişte [yaricap] örnek sonrası gelince üretilir: akış gecikmesi
 * yaricap / girisSr saniyedir (48 kHz → 16 kHz: 1 ms). [isle] blok blok beslenir, [bitir] kalan örnekleri sıfır
 * dolguyla verir; blokların bölünüşü sonucu değiştirmez ve [donustur] (toplu) ile bit bit aynıdır.
 * Toplam çıkış uzunluğu ⌈n·cikisSr/girisSr⌉. Kesim frekansı iki hızdan küçüğünün Nyquist'inin %92'si, durdurma bandı
 * bastırması yaklaşık 80 dB (β = 8). Tek iş parçacığından kullanılmalı.
 */
class YenidenOrnekleyici(val girisSr: Int, val cikisSr: Int) {
    init { require(girisSr > 0 && cikisSr > 0) { "örnekleme hızı pozitif olmalı" } }

    private val ebob = ebob(girisSr, cikisSr)
    private val adimGiris = (girisSr / ebob).toLong() // her cikisPay çıkışta girişte ilerlenen örnek
    private val adimCikis = (cikisSr / ebob).toLong()
    private val esit = girisSr == cikisSr
    private val fazSayisi = min(adimCikis, MAKS_FAZ.toLong()).toInt()
    private val fc = 0.5 * min(1.0, cikisSr.toDouble() / girisSr) * BANT // giriş örneği başına devir
    /** Girişte bir yandaki dokunuş sayısı. */
    val yaricap: Int = if (esit) 0 else ceil(SIFIR_GECIS / (2 * fc)).toInt()
    private val uzunluk = 2 * yaricap
    // tablo[faz][k]: kesirli konum f = faz/fazSayisi için x[taban - yaricap + 1 + k] katsayısı
    private val tablo: Array<FloatArray> = if (esit) emptyArray() else Array(fazSayisi + 1) { faz ->
        val f = faz.toDouble() / fazSayisi
        val h = DoubleArray(uzunluk) { k ->
            val d = (k - yaricap + 1) - f // giriş örneğinin istenen konuma uzaklığı
            val x = 2 * fc * d
            val sinc = if (abs(x) < 1e-12) 1.0 else sin(PI * x) / (PI * x)
            val r = d / yaricap
            2 * fc * sinc * (if (abs(r) >= 1.0) 0.0 else besselI0(BETA * sqrt(1 - r * r)) / besselI0(BETA))
        }
        val s = h.sum()
        FloatArray(uzunluk) { (h[it] / s).toFloat() }
    }

    // Giriş geçmişi: tampon[0] girişin [tamponBasi] numaralı örneği
    private var tampon = FloatArray(0)
    private var tamponUzunluk = 0
    private var tamponBasi = 0L
    private var girisSayisi = 0L
    private var cikisSayisi = 0L
    private var bitti = false

    /** Yeni giriş örnekleri; hazır olan çıkış örneklerini döndürür. */
    fun isle(x: FloatArray): FloatArray {
        check(!bitti) { "akış bitti" }
        if (esit) { girisSayisi += x.size; return x.copyOf() }
        ekle(x)
        // j hazır: taban(j) + yaricap ≤ girisSayisi - 1, yani ⌊j·a/c⌋ ≤ L ⇔ j·a < (L+1)·c ⇔ j ≤ ((L+1)·c − 1) / a
        val l1 = girisSayisi - yaricap // L + 1
        return uret(if (l1 <= 0) 0L else (l1 * adimCikis - 1) / adimGiris + 1)
    }

    /** Kalan çıkış örnekleri (girişin sonu sıfır sayılır). Sonra akış kapanır. */
    fun bitir(): FloatArray {
        check(!bitti) { "akış bitti" }
        bitti = true
        if (esit) return FloatArray(0)
        val toplam = (girisSayisi * adimCikis + adimGiris - 1) / adimGiris
        return uret(toplam)
    }

    private fun tabanOf(j: Long): Long = j * adimGiris / adimCikis

    /**
     * Çıkış örnekleri [cikisSayisi], …, [son] − 1. Taban ve kalan (j·a = taban·c + kalan) tamsayı adımlarla ilerler; döngü
     * Long'suzdur (Kotlin/JS'de Long yavaş). Sonuç doğrudan j·a / c hesabıyla bit bit aynı.
     */
    private fun uret(son: Long): FloatArray {
        val n = maxOf(0L, son - cikisSayisi).toInt()
        val out = FloatArray(n)
        val pay0 = cikisSayisi * adimGiris
        val taban0 = pay0 / adimCikis
        // Tampona göre taban ve kalan Int'e sığar (tampon yalnız gereken örnekleri tutar; adımlar < 2^31)
        var tb = (taban0 - tamponBasi).toInt()
        var kalan = (pay0 - taban0 * adimCikis).toInt()
        val a = adimGiris.toInt(); val c = adimCikis.toInt()
        val tamFaz = fazSayisi == c
        val tabanAdim = a / c; val kalanAdim = a % c
        for (i in 0 until n) {
            val faz = if (tamFaz) kalan else (kalan.toDouble() * fazSayisi / c).roundToInt()
            val h = tablo[faz]
            // Tampon dışındaki dokunuşlar atlanır, toplama sırası aynı
            val bas = tb - yaricap + 1
            val k0 = maxOf(0, -bas)
            val k1 = minOf(uzunluk, tamponUzunluk - bas)
            var s = 0.0
            for (k in k0 until k1) s += h[k] * tampon[bas + k]
            out[i] = s.toFloat()
            tb += tabanAdim; kalan += kalanAdim
            if (kalan >= c) { kalan -= c; tb++ }
        }
        cikisSayisi += n
        // Bir sonraki çıkışın gerekmeyeceği örnekleri at
        val gereken = tabanOf(cikisSayisi) - yaricap + 1
        val at = (gereken - tamponBasi).coerceIn(0L, tamponUzunluk.toLong()).toInt()
        if (at > 0) {
            tampon.copyInto(tampon, 0, at, tamponUzunluk)
            tamponUzunluk -= at
            tamponBasi += at
        }
        return out
    }

    private fun ekle(x: FloatArray) {
        if (tamponUzunluk + x.size > tampon.size) tampon = tampon.copyOf(maxOf(tampon.size * 2, tamponUzunluk + x.size, 1024))
        x.copyInto(tampon, tamponUzunluk)
        tamponUzunluk += x.size
        girisSayisi += x.size
    }

    companion object {
        private const val BANT = 0.92
        private const val SIFIR_GECIS = 16.0
        private const val BETA = 8.0
        private const val MAKS_FAZ = 2048

        /** Toplu dönüşüm; aynı hızlarla akış ([isle] + [bitir]) ile bit bit aynı. */
        fun donustur(x: FloatArray, girisSr: Int, cikisSr: Int): FloatArray {
            if (girisSr == cikisSr) return x.copyOf()
            val r = YenidenOrnekleyici(girisSr, cikisSr)
            val a = r.isle(x)
            val b = r.bitir()
            return a + b
        }

        private fun ebob(a: Int, b: Int): Int { var x = a; var y = b; while (y != 0) { val t = x % y; x = y; y = t }; return x }

        private fun besselI0(x: Double): Double {
            var toplam = 1.0; var terim = 1.0; var k = 1
            val y = x * x / 4
            while (terim > 1e-12 * toplam) { terim *= y / (k.toDouble() * k); toplam += terim; k++ }
            return toplam
        }
    }
}
