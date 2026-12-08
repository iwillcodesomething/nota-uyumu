package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * K-082 yöntem C (deney, varsayılan kapalı; ön-kayıt `docs/olcumler/k082-C-onkayit.md`): akort kayması kestirimi adayları.
 * [ScoringSettings.akortKaymasi] null iken puanlama bit bit aynıdır (Karar #3 kestirimi).
 *
 * Hiçbir yöntem ölçümü (kareleri, sesli/sessiz kararını, değerlendirilebilirliği) değiştirmez; yalnız kare sapmasından
 * düşülen yavaş kaymayı değiştirir. ±25 c tolerans ve kırmızı eşiği aynen.
 */
data class AkortKaymaAyar(
    val yontem: Yontem,
    /** Kestirim penceresi (± sn). */
    val pencereSn: Double = 6.0,
    /** [Yontem.IZLE]: yarım saniyelik adım başına en çok değişim (cent). */
    val adimCent: Double = 2.0,
    /** Kestirimin mutlak üst sınırı (cent). Eşliksiz 45 (bugünkü `maxTuningCents`), eşlikli Söyle'de [ESLIKLI_EN_COK]. */
    val enCok: Double = 45.0,
    /**
     * [Yontem.IZGARA]: ızgara zamanda sürekli dal izler (A1, true) ya da her adımda ana değer (−50, 50] (C2b, false:
     * kestirim ±100 c toptan kaymaya değişmez; yarım ses pes/tiz söyleyiş "kayma" sayılamaz).
     */
    val dalSurekli: Boolean = true,
) {
    enum class Yontem {
        /** C1: Karar #3 kestirimi, ama ±tolerans kabul penceresi 0'a değil bir önceki kestirime ortalı (genişlik aynı). */
        IZLE,
        /** C2: hedefsiz [AkortIzgarasi] ikinci kestirim; birimde ürün kestirimi ve ızgaradan ortancası hedefe yakın olan. */
        IZGARA,
        /** C3: iki geçiş; ilk geçişte kırmızı olmayan birim merkezlerinin ±pencere ortancası kayma sayılır. */
        NOTA,
    }

    companion object {
        /** Eşlikli Söyle'de en çok kayma: eşliğe göre 50 c pes söyleyen yeşil olamaz (ön-kayıt §4). */
        const val ESLIKLI_EN_COK = 20.0

        /** Ölçüm adı → ayar: "C1-W6-H2", "C2-W12", "C2-W12-D0", "C3-W6" (W: pencere sn, H: adım cent, D0: ana dal). */
        fun adla(ad: String, enCok: Double = 45.0): AkortKaymaAyar {
            val p = ad.split('-')
            fun sayi(on: Char, v: Double) = p.firstOrNull { it.length > 1 && it[0] == on }?.substring(1)?.toDouble() ?: v
            val y = when (p[0]) { "C1" -> Yontem.IZLE; "C2" -> Yontem.IZGARA; "C3" -> Yontem.NOTA; else -> error("akort kayması adayı: $ad") }
            return AkortKaymaAyar(y, sayi('W', 6.0), sayi('H', 2.0), enCok, dalSurekli = "D0" !in p)
        }
    }
}

/** Rapora yazılan kayma özeti (cent; + tiz): kaydın ilk ve son [AkortKaymasi.OZET_SN] saniyesindeki ortanca, en büyük mutlak. */
data class AkortKaymaOzeti(val basCent: Double, val sonCent: Double, val enBuyukCent: Double)

object AkortKaymasi {
    const val ADIM_SN = 0.5
    /** [AkortKaymaAyar.Yontem.IZLE]: penceredeki en az kabul edilen kare (Karar #3 ile aynı). */
    const val EN_AZ_KARE = 15
    /** [AkortKaymaAyar.Yontem.NOTA]: penceredeki en az birim; azsa kayma 0. */
    const val EN_AZ_BIRIM = 5
    const val ILK_YINELEME = 10
    const val OZET_SN = 10.0

    private fun ortanca(v: DoubleArray, n: Int): Double { v.sort(0, n); return v[n / 2] }

    private fun adimli(bas: Double, deger: DoubleArray): (Double) -> Double =
        { x -> deger[((x - bas) / ADIM_SN).roundToLong().coerceIn(0, deger.size - 1L).toInt()] }

    /**
     * C1. [t]/[sapma]: hedefi olan her sesli karenin zamanı ve en yakın hedefe işaretli sapması (zamana göre sıralı; kabul
     * süzgeci UYGULANMAMIŞ). Her adımda ±pencere içinde, bir önceki kestirime ±[kabul] yakın karelerin ortancası; adım
     * başına en çok [AkortKaymaAyar.adimCent]. İlk geçerli adımda yakınsayana kadar yinelenir (başlangıç gecikmesi olmasın).
     */
    fun izle(t: DoubleArray, sapma: DoubleArray, a: AkortKaymaAyar, kabul: Double): (Double) -> Double {
        if (t.isEmpty()) return { 0.0 }
        val bas = floor(t.first() / ADIM_SN) * ADIM_SN
        val adim = ((t.last() - bas) / ADIM_SN).toInt() + 2
        val deger = DoubleArray(adim)
        val tmp = DoubleArray(t.size)
        var lo = 0; var hi = 0
        var k = 0.0
        var ilk = true
        fun pencereOrtancasi(merkez: Double): Double? {
            var n = 0
            for (i in lo until hi) if (abs(sapma[i] - merkez) <= kabul) tmp[n++] = sapma[i]
            return if (n < EN_AZ_KARE) null else ortanca(tmp, n)
        }
        for (j in 0 until adim) {
            val c = bas + j * ADIM_SN
            while (hi < t.size && t[hi] < c + a.pencereSn) hi++
            while (lo < hi && t[lo] < c - a.pencereSn) lo++
            if (ilk) {
                var m = pencereOrtancasi(k)
                if (m != null) {
                    ilk = false
                    var y = 0
                    while (m != null && y < ILK_YINELEME && abs(m - k) >= 0.5) { k = m.coerceIn(-a.enCok, a.enCok); m = pencereOrtancasi(k); y++ }
                    if (m != null) k = m.coerceIn(-a.enCok, a.enCok)
                }
            } else {
                val m = pencereOrtancasi(k)
                if (m != null) k = (k + (m - k).coerceIn(-a.adimCent, a.adimCent)).coerceIn(-a.enCok, a.enCok)
            }
            deger[j] = k
        }
        // İlk geçerli adımdan önceki adımlar da o adımın değerini alır (kayıt sessiz başlarsa)
        val ilkDolu = deger.indexOfFirst { it != 0.0 }
        if (ilkDolu > 0) for (j in 0 until ilkDolu) deger[j] = deger[ilkDolu]
        return adimli(bas, deger)
    }

    /**
     * C3. [merkezler]: ilk geçişteki (kayma düşülmemiş) birim merkezleri (zaman, işaretli cent), zamana göre sıralı ve
     * yalnız kırmızı olmayanlar. Kayma: ±pencere içindeki merkezlerin ortancası; [EN_AZ_BIRIM]'den azsa 0.
     */
    fun nota(merkezler: List<Pair<Double, Double>>, basSn: Double, sonSn: Double, a: AkortKaymaAyar): (Double) -> Double {
        if (merkezler.isEmpty() || sonSn <= basSn) return { 0.0 }
        val bas = floor(basSn / ADIM_SN) * ADIM_SN
        val adim = ((sonSn - bas) / ADIM_SN).toInt() + 2
        val deger = DoubleArray(adim)
        val tmp = DoubleArray(merkezler.size)
        var lo = 0; var hi = 0
        for (j in 0 until adim) {
            val c = bas + j * ADIM_SN
            while (hi < merkezler.size && merkezler[hi].first < c + a.pencereSn) hi++
            while (lo < hi && merkezler[lo].first < c - a.pencereSn) lo++
            val n = hi - lo
            if (n >= EN_AZ_BIRIM) {
                for (i in 0 until n) tmp[i] = merkezler[lo + i].second
                deger[j] = ortanca(tmp, n).coerceIn(-a.enCok, a.enCok)
            }
        }
        return adimli(bas, deger)
    }

    /** Kestirimin özeti ([basSn], [sonSn] arası yarım saniyelik örneklerle). */
    fun ozet(f: (Double) -> Double, basSn: Double, sonSn: Double): AkortKaymaOzeti? {
        if (sonSn <= basSn) return null
        val v = ArrayList<Double>()
        var x = basSn
        while (x <= sonSn) { v += f(x); x += ADIM_SN }
        fun ort(l: List<Double>) = l.sorted()[l.size / 2]
        val n = minOf(v.size, (OZET_SN / ADIM_SN).toInt())
        return AkortKaymaOzeti(ort(v.subList(0, n)), ort(v.subList(v.size - n, v.size)), v.maxBy { abs(it) })
    }
}
