package com.notauyumu.core

import kotlin.math.roundToInt

/**
 * Birkaç denemedir zorlanılan yer (v7 pedagoji, K-091): [ilk]..[son] ölçü sırası (1 tabanlı, komşu ölçüler),
 * [ortalama] bu ölçülerin son denemelerdeki ortalama puanı, [zayifDeneme]/[denemeSayisi] kaç denemede eşiğin altında
 * kaldığı (ölçüler içinde en çok zorlanılanın sayısı). [onceDinle] (K-105): ortalama [CalismaPlani.COK_ZAYIF]'ın
 * altında; söylemeden önce partiyi bu ölçülerde bir kez dinlemek önerilir (çalışma kuralı, ölçülmüş iddia değil).
 */
data class KaliciZorYer(
    val ilk: Int, val son: Int, val ilkEtiket: String, val sonEtiket: String,
    val ortalama: Double, val zayifDeneme: Int, val denemeSayisi: Int,
    val onceDinle: Boolean = false,
)

/** Önceden zorlanılan, son denemelerde eşiği geçen ölçü ("artık oturdu"). */
data class OturanOlcu(val sira: Int, val etiket: String, val once: Double, val simdi: Double)

/**
 * Sonuç ekranının çalışma planı: [yerler] öncelik sırasıyla (en düşük ortalama önce), [tempoYuzde] ilk yer için
 * önerilen tempo (şimdiki tempodan farklıysa; yoksa null), [oturan] en çok gelişen oturmuş ölçü (yoksa null),
 * [hizlandir] tempo basamağı (K-092): son iki deneme aynı yavaş tempoda ve her ölçüsü eşiğin üstündeyse bir sonraki
 * tempo, [hizlandirAralik] o denemelerin ölçü aralığı.
 */
data class CalismaOnerisi(
    val yerler: List<KaliciZorYer>, val tempoYuzde: Int?, val oturan: OturanOlcu?,
    val hizlandir: Int? = null, val hizlandirAralik: IntRange? = null,
)

/**
 * v7 pedagoji (K-091): oturumlar arası çalışma planı. [Sonuc.zorYerler] yalnız son denemeye bakar; tek bir dikkatsizlik
 * de "zor yer" olur. Bu plan ilerleme geçmişindeki ([IlerlemeGecmisi]) son [PENCERE] denemeye bakar: bir ölçü
 * denemelerin en az [ISRAR_ORANI]'nda ve son denemede [Sonuc.ZOR_ESIK]'in altındaysa "kalıcı zor yer" olur. Komşu
 * kalıcı ölçüler en fazla [EN_UZUN] ölçülük döngülerde birleşir.
 *
 * Tempo önerisi bir çalışma kuralıdır, ölçülmüş bir iddia değildir: döngünün ortalaması [COK_ZAYIF]'ın altındaysa şimdiki
 * temponun %70'i, [ZAYIF]'ın altındaysa %85'i (5'e yuvarlanır, en az 40). Daha hızlı tempo önerilmez: geçmiş tempoyu
 * kaydetmez, hangi denemenin hangi tempoda olduğu bilinmez.
 *
 * Tempo basamağı (K-092): son iki deneme şimdiki tempoda (100'ün altında), aynı ölçü aralığında ve her ölçüsü
 * eşiğin üstündeyse tempo [BASAMAK] artırılması önerilir (en çok 100). Tempo yüzdesi geçmişte K-092'den beri saklanır;
 * tempo bilgisi olmayan denemeyle basamak önerilmez.
 *
 * Çekirdek metin üretmez; Android ve web aynı kararı kullanır.
 */
object CalismaPlani {
    const val PENCERE = 5
    const val EN_AZ_DENEME = 3
    const val ISRAR_ORANI = 0.6
    const val EN_UZUN = 4
    const val EN_FAZLA_YER = 2
    const val COK_ZAYIF = 0.6
    const val ZAYIF = 0.75
    const val EN_DUSUK_TEMPO = 40
    const val BASAMAK = 10

    /**
     * [gecmis] eser ve partinin denemeleri (eski önce; son deneme şimdi bitirilen), [tempoYuzde] şimdiki tempo.
     * [EN_AZ_DENEME]'den az deneme varsa null (tek oturumun zor yerlerini [Sonuc.zorYerler] verir).
     */
    fun oner(gecmis: List<Deneme>, tempoYuzde: Int, esik: Double = Sonuc.ZOR_ESIK): CalismaOnerisi? {
        val son = gecmis.sortedBy { it.zamanMs }.takeLast(PENCERE)
        if (son.size < EN_AZ_DENEME) return null
        val enSon = son.last().olculer.associateBy { it.sira }
        val etiket = son.flatMap { it.olculer }.associate { it.sira to it.etiket }
        val puanlar = son.flatMap { it.olculer }.groupBy { it.sira }.mapValues { (_, v) -> v.map { it.dogruluk } }
        // Kalıcı ölçü: en az EN_AZ_DENEME denemede puanı var, çoğunda ve son denemede eşiğin altında
        val kalici = puanlar.filter { (sira, p) ->
            p.size >= EN_AZ_DENEME && p.count { it < esik } >= kotlin.math.ceil(ISRAR_ORANI * p.size) &&
                (enSon[sira]?.dogruluk ?: 1.0) < esik
        }
        val siralar = kalici.keys.sorted()
        val gruplar = ArrayList<List<Int>>()
        for (s in siralar) {
            val g = gruplar.lastOrNull()
            if (g != null && s == g.last() + 1 && g.size < EN_UZUN) gruplar[gruplar.lastIndex] = g + s else gruplar += listOf(s)
        }
        val yerler = gruplar.map { g ->
            val hep = g.flatMap { kalici.getValue(it) }
            KaliciZorYer(
                g.first(), g.last(), etiket.getValue(g.first()), etiket.getValue(g.last()),
                hep.average(), g.maxOf { s -> kalici.getValue(s).count { it < esik } }, g.maxOf { kalici.getValue(it).size },
                onceDinle = hep.average() < COK_ZAYIF,
            )
        }.sortedWith(compareBy<KaliciZorYer> { it.ortalama }.thenBy { it.ilk }).take(EN_FAZLA_YER)

        val tempo = yerler.firstOrNull()?.let { y ->
            val oran = when { y.ortalama < COK_ZAYIF -> 0.70; y.ortalama < ZAYIF -> 0.85; else -> 1.0 }
            val t = ((tempoYuzde * oran / 5.0).roundToInt() * 5).coerceAtLeast(EN_DUSUK_TEMPO).coerceAtMost(tempoYuzde)
            t.takeIf { it != tempoYuzde }
        }

        // Oturan ölçü: son iki denemede eşiğin üstünde, ondan önceki denemelerin çoğunda altında
        val oturan = if (son.size < EN_AZ_DENEME + 1) null else {
            val once = son.dropLast(2); val sonIki = son.takeLast(2)
            fun puan(d: List<Deneme>, sira: Int) = d.mapNotNull { x -> x.olculer.firstOrNull { it.sira == sira }?.dogruluk }
            etiket.keys.mapNotNull { sira ->
                val o = puan(once, sira); val s = puan(sonIki, sira)
                if (o.size < 2 || s.size < 2 || s.any { it < esik } || o.count { it < esik } < kotlin.math.ceil(ISRAR_ORANI * o.size)) null
                else OturanOlcu(sira, etiket.getValue(sira), o.average(), s.average())
            }.maxWithOrNull(compareBy<OturanOlcu> { it.simdi - it.once }.thenByDescending { it.sira })
        }
        val sonIki = son.takeLast(2)
        val aralik = sonIki.map { d -> d.olculer.map { it.sira }.let { if (it.isEmpty()) null else it.min()..it.max() } }.distinct().singleOrNull()
        val hizlandir = if (aralik != null && sonIki.all { d -> d.tempo == tempoYuzde && d.olculer.isNotEmpty() && d.olculer.all { it.dogruluk >= esik } } &&
            tempoYuzde < 100) minOf(100, tempoYuzde + BASAMAK) else null
        if (yerler.isEmpty() && oturan == null && hizlandir == null) return null
        return CalismaOnerisi(yerler, tempo, oturan, hizlandir, if (hizlandir != null) aralik else null)
    }
}
