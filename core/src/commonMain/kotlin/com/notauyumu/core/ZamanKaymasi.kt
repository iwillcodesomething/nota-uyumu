package com.notauyumu.core

import kotlin.math.abs

/**
 * K-089: kaydın genel zaman kayması (gecikme). Telefonda Söyle'de ölçümler eşliğin çalma konumundan sabit bir gecikme
 * telafisi (varsayılan 120 ms) düşülerek eser zamanına konur. Kulaklığın (özellikle Bluetooth) gerçek gecikmesi bundan
 * farklıysa ya da korist eşliğin biraz arkasından geliyorsa bütün kayıt eser zamanına göre 80–300 ms kayar. Bu kayma
 * hızlı notalarda her notanın penceresine komşu notanın perdesini koyar: doğru söylenen notalar kırmızı olur ve birlikte
 * puanlanan zincirde (kısa notalar) kırmızı komşu notalara taşır.
 *
 * Bu nesne kaymayı söylenen perde izinden kestirir ve ölçümleri eser zamanına geri taşır; puanlama sonra değişmeden koşar.
 *
 * Güvenceler (K-082 B / Y-180'den fark):
 *  - Nota nota sınır aranmaz. Bütün kayıt için TEK bir kayma bulunur; uzun kayıtta yalnız 8 sn'lik pencerelerde (çok
 *    nota) ve pencereden pencereye en çok ±[Ayar.yerelAralikSn] yavaşça değişebilir (eşliksizde tempo kayması). Tek bir yanlış nota zamanı kaydırarak
 *    "düzeltilemez": kaydırma bütün pencereyi birlikte taşır.
 *  - Eşleşme akorttan bağımsızdır: her aday kayma için sapmaların ortancası düşülür. Bütün pasajı yarım ses pes söyleyen
 *    için doğru kayma da kaydırılmış kayma da aynı puanı alır; kazanç eşiği aşılmadığı için kayma seçilmez, pes söyleyiş
 *    kırmızı kalır.
 *  - Kazanç eşiği: yeni kayma, sıfır (ya da genel) kaymadan belirgin biçimde daha çok kareyi açıklamıyorsa kullanılmaz.
 *  - Kare dışlanmaz, perdesi değişmez, gri üretilmez (R-3); yalnız zamanı taşınır.
 */
object ZamanKaymasi {
    data class Ayar(
        /** Aranan genel kayma aralığı (sn; + = kayıt eser zamanından geç). */
        val enErkenSn: Double = -0.25,
        val enGecSn: Double = 0.45,
        val adimSn: Double = 0.01,
        /** Eşleşme sayılan sapma (cent, akort ortancası düşülmüş, oktav katlanmış). */
        val eslesmeCent: Double = 50.0,
        /** Genel kaymanın kabulü: kazanç ≥ max(bu kadar kare, sesli karelerin bu oranı). */
        val esikKare: Int = 8,
        val esikOran: Double = 0.02,
        /** Yerel (yavaş değişen) kayma: pencere yarı genişliği, pencere adımı, genel kaymadan en çok sapma, kabul oranı. */
        val yerelYariSn: Double = 4.0,
        val yerelAdimSn: Double = 2.0,
        val yerelAralikSn: Double = 0.12,
        val yerelEsikOran: Double = 0.04,
        val yerelEsikKare: Int = 6,
        /** Yerel kaymanın mutlak sınırı (sn): eşliksizde biriken tempo kayması en çok bu kadar izlenir. */
        val yerelEnCokSn: Double = 1.5,
    )

    val URUN = Ayar()

    /** Kestirim: genel kayma ve (varsa) pencere merkezlerindeki yerel kaymalar. */
    class Kestirim(val genelSn: Double, val merkezler: DoubleArray, val kaymalar: DoubleArray) {
        /** Kayıt zamanı [t]'deki kayma (sn): merkezler arasında doğrusal, uçlarda sabit. */
        fun kayma(t: Double): Double {
            val n = merkezler.size
            if (n == 0) return genelSn
            if (t <= merkezler[0]) return kaymalar[0]
            if (t >= merkezler[n - 1]) return kaymalar[n - 1]
            var i = 0
            while (merkezler[i + 1] < t) i++
            val w = (t - merkezler[i]) / (merkezler[i + 1] - merkezler[i])
            return kaymalar[i] + (kaymalar[i + 1] - kaymalar[i]) * w
        }
    }

    /** Ölçümleri eser zamanına taşır (kayma yoksa aynı liste). */
    fun uygula(line: VoiceLine, samples: List<PitchSample>, ayar: Ayar = URUN): List<PitchSample> {
        val k = kestir(line.notes, samples, ayar)
        if (k.genelSn == 0.0 && k.kaymalar.all { it == 0.0 }) return samples
        return samples.map { it.copy(timeSec = it.timeSec - k.kayma(it.timeSec)) }.sortedBy { it.timeSec }
    }

    fun kestir(notes: List<Note>, samples: List<PitchSample>, ayar: Ayar = URUN): Kestirim {
        val sirali = notes.sortedBy { it.startSec }
        val basl = DoubleArray(sirali.size) { sirali[it].startSec }
        val kare = samples.filter { it.midi != null && it.guvenilir }
        if (kare.size < 20 || sirali.isEmpty()) return Kestirim(0.0, DoubleArray(0), DoubleArray(0))
        val t = DoubleArray(kare.size) { kare[it].timeSec }
        val m = DoubleArray(kare.size) { kare[it].midi!! }
        val adaylar = generateSequence(ayar.enErkenSn) { it + ayar.adimSn }.takeWhile { it <= ayar.enGecSn + 1e-9 }
            .map { (it / ayar.adimSn).let { k -> kotlin.math.round(k) * ayar.adimSn } }.toList()

        fun puan(a: Int, b: Int, L: Double): Int {
            // [a, b) aralığındaki karelerin L kaymasıyla eşleşme puanı: eşleşen +1, notaya düşüp eşleşmeyen −1, susa düşen 0
            val sap = DoubleArray(b - a); var n = 0
            for (i in a until b) {
                val c = sapma(sirali, basl, t[i] - L, m[i]) ?: continue
                sap[n++] = c
            }
            if (n == 0) return 0
            val orta = sap.copyOf(n).also { it.sort() }[n / 2]
            var p = 0
            for (i in 0 until n) p += if (abs(katla(sap[i] - orta)) <= ayar.eslesmeCent) 1 else -1
            return p
        }

        // 1. Genel kayma: bütün kayıt. Komşu adımların ortalamasıyla yumuşatılır (tek adımlık gürültü seçilmesin).
        val ham = IntArray(adaylar.size) { puan(0, kare.size, adaylar[it]) }
        fun yumusak(p: IntArray, i: Int) = (p[maxOf(0, i - 1)] + 2 * p[i] + p[minOf(p.size - 1, i + 1)]) / 4.0
        val sifir = adaylar.indexOfFirst { abs(it) < 1e-9 }
        val en = ham.indices.maxBy { yumusak(ham, it) }
        val esik = maxOf(ayar.esikKare.toDouble(), ayar.esikOran * kare.size)
        val genel = if (sifir >= 0 && yumusak(ham, en) - yumusak(ham, sifir) < esik) 0.0 else adaylar[en]

        // 2. Yerel (yavaş) kayma: pencereler baştan sona izlenir; her pencere bir öncekinin kaymasının
        //    ±yerelAralik çevresinde aranır (eşliksizde tempo yavaşça kayabilir, K-024). İlk pencere genel aralıkta
        //    aranır. Yeni kayma ancak öncekinden kazanç eşiği kadar çok kareyi açıklıyorsa alınır.
        val bas = t.first(); val son = t.last()
        if (son - bas < 2 * ayar.yerelYariSn) return Kestirim(genel, DoubleArray(0), DoubleArray(0))
        val merkez = ArrayList<Double>(); val kay = ArrayList<Double>()
        var c = bas + ayar.yerelYariSn
        var onceki = genel
        var ilk = true
        while (c <= son - ayar.yerelYariSn + 1e-9) {
            val a = lowerBound(t, c - ayar.yerelYariSn); val b = lowerBound(t, c + ayar.yerelYariSn)
            val yer = if (ilk) adaylar else {
                val n = kotlin.math.round(ayar.yerelAralikSn / ayar.adimSn).toInt()
                (-n..n).map { kotlin.math.round((onceki / ayar.adimSn)) * ayar.adimSn + it * ayar.adimSn }
                    .filter { abs(it) <= ayar.yerelEnCokSn + 1e-9 }
            }
            val p = IntArray(yer.size) { puan(a, b, yer[it]) }
            val oi = yer.indices.minBy { abs(yer[it] - onceki) }
            val ei = p.indices.maxBy { yumusak(p, it) }
            val yesik = maxOf(ayar.yerelEsikKare.toDouble(), ayar.yerelEsikOran * (b - a))
            val secilen = if (yumusak(p, ei) - yumusak(p, oi) >= yesik) yer[ei] else onceki
            merkez += c; kay += secilen
            onceki = secilen; ilk = false
            c += ayar.yerelAdimSn
        }
        // Tek pencerelik sıçramalar ortanca-3 ile bastırılır
        val d = DoubleArray(kay.size) { i ->
            val w = listOf(kay[maxOf(0, i - 1)], kay[i], kay[minOf(kay.size - 1, i + 1)]).sorted(); w[1]
        }
        return Kestirim(genel, merkez.toDoubleArray(), d)
    }

    /** Eser zamanı [te]'de çalan notalara en yakın sapma (cent, oktav katlanmış); notaya düşmüyorsa null. */
    private fun sapma(notes: List<Note>, basl: DoubleArray, te: Double, midi: Double): Double? {
        var i = lowerBound(basl, te + 1e-9) - 1
        var en: Double? = null
        while (i >= 0 && basl[i] >= te - 8.0) {
            val n = notes[i]
            if (te < n.endSec) {
                val c = katla((midi - n.midi) * 100.0)
                if (en == null || abs(c) < abs(en)) en = c
            }
            i--
        }
        return en
    }

    private fun katla(c: Double): Double { var x = ((c % 1200.0) + 1200.0) % 1200.0; if (x > 600.0) x -= 1200.0; return x }

    private fun lowerBound(a: DoubleArray, key: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (a[mid] < key) lo = mid + 1 else hi = mid }
        return lo
    }
}
