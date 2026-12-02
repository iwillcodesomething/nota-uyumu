package com.notauyumu.core

/**
 * Ölçü başına hizalama güveni (GOREV-3-EK §2.1, DoD 8): kayda göre zamanlanmış eserde bir ölçünün kayda doğru
 * oturduğunun olasılığı [Measure.guven]'de durur (hesaplayan: jvm `align.HizalamaGuveni`). Güvensiz ölçüler puana
 * katılmaz, nota şeridinde gri görünür.
 */
object OlcuGuveni {
    /**
     * Güvenilir sayılma eşiği. Ölçümle seçildi: yanlış hizalanmış ölçülerin en çok %1'i bu eşiği geçer ve bu koşulda
     * doğru hizalanmış ölçülerin en çoğu güvenilir kalır (docs/olcumler/guven.json, `HizalamaGuveniGercekTest`). G5 T8: eşiğin
     * hedefi (eğitimdeki yanlışların %0,8'i) iç çapraz doğrulamayla seçildi; 0,88 → 0,815.
     */
    const val ESIK = 0.815

    /** Ölçü güvenilir mi. Güveni bilinmeyen ölçü (notadan gelen eser, eski paket) güvenilir sayılır. */
    fun guvenilir(m: Measure): Boolean = m.guven.let { it == null || it >= ESIK }

    /**
     * Eserin bölümleri: ölçü sırası etikete göre art arda gittiği sürece tek bölüm; tekrar, dolap ya da D.S. sıçraması
     * yeni bölüm başlatır. Dönen: [measures] içindeki sıra aralıkları (0 tabanlı).
     */
    fun bolumler(measures: List<Measure>): List<IntRange> {
        if (measures.isEmpty()) return emptyList()
        val out = ArrayList<IntRange>()
        var bas = 0
        for (i in 1..measures.size) {
            val kopuk = i == measures.size || measures[i].label.toIntOrNull().let { b -> b == null || b != measures[i - 1].label.toIntOrNull()?.plus(1) }
            if (kopuk) { out += bas until i; bas = i }
        }
        return out
    }

    /**
     * Kaydı ve formu kontrol etme önerisi: [fromSec]–[untilSec] aralığına giren bir bölümün (aralıktaki ölçülerinin)
     * yarısından fazlası güvensiz.
     */
    fun kontrolOnerilir(measures: List<Measure>, fromSec: Double = 0.0, untilSec: Double = Double.MAX_VALUE): Boolean =
        bolumler(measures).any { r ->
            val icinde = r.map { measures[it] }.filter { it.startSec < untilSec - 1e-6 && it.endSec > fromSec + 1e-6 }
            icinde.isNotEmpty() && icinde.count { !guvenilir(it) } * 2 > icinde.size
        }
}
