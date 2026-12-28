package com.notauyumu.core

import kotlin.math.abs

/**
 * K-124: Söyle sonrası kapının ([KareKapisi]) sözlü söyleyişte yanılmasını geri alma. Kapı yalnız ünlüyle söyleyen sentetik
 * koristle eğitildi; hece başında ünsüz olan hızlı sözlü söyleyişi konuşma sanıyor (sentetik ölçüm: kayıtların bir kısmında
 * puan verilmiyor, "arka planda konuşma vardı" deniyor).
 *
 * Kural: kapının kapattığı kare (1) yazılı bir notanın içindeyse (susta değil), (2) o nota söyleyişle eşleşiyorsa ve kare
 * hedefe ±[CENT] yakınsa, ya da nota eşleşmiyor ama iki komşusu eşleşiyorsa (yanlış söylenen nota: bütün kareleri) ve (3) çevresindeki ([PENCERE_SN]) yazılı notaların çoğu ([ORAN]) eşleşiyorsa
 * koristin sesi sayılır ve kapı öncesi ölçüm ([PitchSample.kapiOncesi]) geri gelir. Eşleşme: notanın ölçülmüş
 * karelerinin en az [NOTA_ORANI]'i hedefe oktav katlanmış ±[CENT] cent içinde. Partiyi o sırada izleyen ses koristtir; konuşmanın perdesi
 * yazılı ezgiyi notadan notaya izlemez. Geri gelen kare puanlanır: o pencerede yanlış söylenen nota da kırmızı olur (R-5:
 * koristin gerçek hatası gürültü bahanesiyle gizlenmez). Pencerede yeterli nota yoksa ya da eşleşme azsa kapı kararı kalır.
 */
object KapiPartiUyumu {
    const val CENT = 50.0
    const val PENCERE_SN = 2.0
    const val EN_AZ_NOTA = 4
    const val ORAN = 0.6
    const val NOTA_ORANI = 0.5
    /** K-132: pencere uzun notalı cümlede genişler mi (ürün açık; ölçüm karşılaştırması için değişken). */
    var PENCERE_GENIS = true
    /** K-132: genişleyen pencerenin bir yandaki en büyük yarıçapı (sn). */
    const val PENCERE_EN_COK_SN = 6.0
    /** Nota başından düşülen süre (geçiş). */
    const val BAS_PAY = 0.03

    private fun perde(p: PitchSample): Double? = p.midi ?: p.kapiOncesi?.midi

    private fun katli(a: Double, b: Double): Double {
        var d = ((a - b) * 100) % 1200.0
        if (d > 600) d -= 1200 else if (d < -600) d += 1200
        return abs(d)
    }

    fun uygula(kareler: List<PitchSample>, notalar: List<Note>): List<PitchSample> {
        if (kareler.none { it.kapandi && it.kapiOncesi?.midi != null } || notalar.isEmpty()) return kareler
        val sirali = notalar.sortedBy { it.startSec }
        val sira = kareler.indices.sortedBy { kareler[it].timeSec }
        val zaman = sira.map { kareler[it].timeSec }
        // Notanın durumu: 1 eşleşti, 0 eşleşmedi, -1 bilinmiyor (ölçülmüş kare < 2)
        val durum = IntArray(sirali.size) { i ->
            val n = sirali[i]
            var olculen = 0; var eslesen = 0
            var j = altSinir(zaman, n.startSec + BAS_PAY)
            while (j < sira.size && zaman[j] < n.endSec) {
                perde(kareler[sira[j]])?.let { m -> olculen++; if (katli(m, n.midi.toDouble()) <= CENT) eslesen++ }
                j++
            }
            if (olculen < 2) -1 else if (eslesen >= NOTA_ORANI * olculen) 1 else 0
        }
        val baslar = DoubleArray(sirali.size) { sirali[it].startSec }
        return kareler.map { k ->
            val once = k.kapiOncesi
            if (!k.kapandi || once?.midi == null) return@map k
            // Karenin notası: yazılı bir notanın içinde değilse (sus) kapı kararı kalır
            val i = altSinir(baslar, k.timeSec + 1e-9) - 1
            if (i < 0 || k.timeSec >= sirali[i].endSec) return@map k
            // Notanın kendisi eşleşmeli; eşleşmiyorsa (yanlış söylenen nota) iki komşusu eşleşmeli
            // Eşleşen notada yalnız hedefe yakın kare geri gelir (notanın içindeki yabancı perde kapıda kalır); eşleşmeyen
            // notanın (iki komşusu eşleşiyorsa: yanlış söylenen nota) bütün kareleri geri gelir, hata gizlenmez (R-5)
            val kendi = if (durum[i] == 1) katli(once.midi, sirali[i].midi.toDouble()) <= CENT
                else durum[i] == 0 && durum.getOrElse(i - 1) { 0 } != 0 && durum.getOrElse(i + 1) { 0 } != 0 &&
                    (durum.getOrElse(i - 1) { 0 } == 1 || durum.getOrElse(i + 1) { 0 } == 1)
            if (!kendi) return@map k
            // Pencere iki yanda ayrı sınanır: korist susup başka biri konuşmaya başladığında sınırdaki kare geri gelmez.
            // K-132: yavaş (uzun notalı) cümlede ±2 sn'de yeterli nota yoksa pencere [PENCERE_EN_COK_SN]'ye dek 1'er sn genişler.
            var w = PENCERE_SN
            var sayO: Int; var esO: Int; var sayS: Int; var esS: Int
            while (true) {
                sayO = 0; esO = 0; sayS = 0; esS = 0
                var a = altSinir(baslar, k.timeSec - w)
                while (a < baslar.size && baslar[a] <= k.timeSec + w) {
                    // Karenin kendi notası sayılmaz: yanlış söylenen nota kendi penceresini düşürmesin
                    if (a != i && durum[a] >= 0) { if (a < i) { sayO++; esO += durum[a] } else { sayS++; esS += durum[a] } }
                    a++
                }
                if (!PENCERE_GENIS || sayO + sayS >= EN_AZ_NOTA || w >= PENCERE_EN_COK_SN) break
                w += 1.0
            }
            val yan = { say: Int, es: Int -> say < 2 || es >= ORAN * say }
            if (sayO + sayS >= EN_AZ_NOTA && esO + esS >= ORAN * (sayO + sayS) && yan(sayO, esO) && yan(sayS, esS)) once else k
        }
    }

    private fun altSinir(a: List<Double>, x: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (a[m] < x) lo = m + 1 else hi = m }
        return lo
    }

    private fun altSinir(a: DoubleArray, x: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (a[m] < x) lo = m + 1 else hi = m }
        return lo
    }
}
