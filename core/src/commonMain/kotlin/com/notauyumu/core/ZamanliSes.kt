package com.notauyumu.core

/**
 * Görev 6 T1/T2: oturum boyunca mikrofon sesini eser zamanıyla birlikte saklar (yalnız cihazda, bellekte; oturum
 * bitince atılır). Sonuç hesabında [OktavKarari] şüpheli notaların sesini buradan alır. Çalma hızı %100 değilse eser
 * zamanı ile ses zamanı farklı akar; bu yüzden her bloğun sonunda bir çapa (örnek sırası, eser zamanı) tutulur ve
 * aradaki anlar doğrusal hesaplanır.
 *
 * Bellek: 16 bit; 22 050 Hz'de dakikada ~2,6 MB. [enCokSn]'den uzun oturumda en eski ses atılmaz, yeni ses eklenmez.
 */
class ZamanliSes(val sr: Int, private val enCokSn: Double = 900.0) {
    private var buf = ShortArray(sr * 30)
    var uzunluk = 0; private set
    private val capaI = ArrayList<Int>()
    private val capaT = ArrayList<Double>()

    /** [blok]: yeni örnekler; [tSon]: bloğun son örneğinin eser zamanı (sn). */
    fun ekle(blok: FloatArray, tSon: Double) {
        if (uzunluk + blok.size > enCokSn * sr) return
        if (uzunluk + blok.size > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, uzunluk + blok.size))
        for (x in blok) buf[uzunluk++] = (x.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        capaI += uzunluk - 1; capaT += tSon
    }

    /** Örnek sırası → eser zamanı (çapalar arasında doğrusal; dışında son eğimle). */
    fun zaman(i: Double): Double {
        val n = capaI.size
        if (n == 0) return i / sr
        if (n == 1) return capaT[0] + (i - capaI[0]) / sr
        var k = capaI.binarySearch(i.toInt()).let { if (it < 0) -it - 2 else it }.coerceIn(0, n - 2)
        val egim = (capaT[k + 1] - capaT[k]) / (capaI[k + 1] - capaI[k])
        return capaT[k] + (i - capaI[k]) * egim
    }

    /** Eser zamanı → örnek sırası. */
    fun sira(t: Double): Int {
        val n = capaT.size
        if (n == 0) return (t * sr).toInt()
        var lo = 0; var hi = uzunluk.toDouble()
        repeat(40) { val m = (lo + hi) / 2; if (zaman(m) < t) lo = m.toInt() else hi = m }
        return lo
    }

    /** EK2 E4 (ağır işin kontrol noktası): çapalar (örnek sırası, eser zamanı); [geriKur] ile aynı nesne kurulur. */
    fun capalar(): Pair<IntArray, DoubleArray> = capaI.toIntArray() to capaT.toDoubleArray()

    companion object {
        /** EK2 E4: diske yazılmış ses ve çapalardan aynı [ZamanliSes] (bayt bayt aynı örnekler, aynı zaman eşlemesi). */
        fun geriKur(sr: Int, ornekler: ShortArray, capaSira: IntArray, capaZaman: DoubleArray, enCokSn: Double = 900.0): ZamanliSes {
            require(capaSira.size == capaZaman.size)
            val z = ZamanliSes(sr, enCokSn)
            z.buf = ornekler.copyOf(maxOf(ornekler.size, 1))
            z.uzunluk = ornekler.size
            capaSira.forEach { z.capaI += it }
            capaZaman.forEach { z.capaT += it }
            return z
        }
    }

    /** EK3 X0 (hata paketi): bütün oturum sesi (16 bit) ve ilk örneğin eser zamanı. */
    fun tumu(): ShortArray = buf.copyOf(uzunluk)
    val baslangicSn: Double get() = zaman(0.0)

    /** [t0, t1) eser zamanı aralığının sesi ve ilk örneğin sırası. */
    fun dilim(t0: Double, t1: Double): Pair<FloatArray, Int>? {
        val a = sira(t0).coerceIn(0, uzunluk); val b = sira(t1).coerceIn(a, uzunluk)
        if (b - a < sr / 10) return null
        return FloatArray(b - a) { buf[a + it] / 32767f } to a
    }
}
