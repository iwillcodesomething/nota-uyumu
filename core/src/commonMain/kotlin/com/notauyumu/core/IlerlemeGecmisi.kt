package com.notauyumu.core

import com.notauyumu.core.paket.Json

/** Görev 7 §6.1: bir ölçünün bir denemedeki puanı (0..1). [sira] 1 tabanlı ölçü sırası, [etiket] görünen numara. */
data class OlcuPuani(val sira: Int, val etiket: String, val dogruluk: Double)

/**
 * Görev 7 §6.1: bir Söyle denemesi. [zamanMs] bitiş anı (epoch ms), [genel] 0..1. [tempo] denemenin tempo yüzdesi
 * (K-092; eski kayıtlarda yok, null).
 */
data class Deneme(val zamanMs: Long, val genel: Double, val olculer: List<OlcuPuani>, val tempo: Int? = null)

/** "Geçen haftaya göre en çok gelişen ölçü": ölçünün geçen haftaki ve bu haftaki ortalama puanı (0..1). */
data class Gelisme(val sira: Int, val etiket: String, val once: Double, val sonra: Double) {
    val fark: Double get() = sonra - once
}

/**
 * Görev 7 §6.1: her eser ve parti için son [EN_FAZLA] denemenin genel puanı ve ölçü puanları. Cihazda saklanır
 * (Android `SharedPreferences("library")` `gecmis`, web kv `gecmis`; veri biçimi sürümü 4). Biçim (JSON):
 * `{"eser|parti": [{"t": ms, "g": 0.82, "o": [[sira, "etiket", 0.9], ...], "p": 80}, ...]}`. "p" (tempo yüzdesi, K-092)
 * isteğe bağlıdır: eski kayıtta yoktur, eski sürüm onu yok sayar. Android ve web aynı kodu kullanır.
 */
object IlerlemeGecmisi {
    const val EN_FAZLA = 10
    const val HAFTA_MS = 7L * 24 * 3600 * 1000
    /** "En çok gelişen ölçü" yalnız bu kadar (puan, 0..1) ilerlemede gösterilir; küçük oynamalar gürültüdür. */
    const val ESIK = 0.05

    fun anahtar(eserId: String, parti: String) = "$eserId|$parti"

    /** Yeni denemeyi ekler; zamana göre sıralı, en eski düşer, en fazla [EN_FAZLA]. */
    fun ekle(liste: List<Deneme>, yeni: Deneme): List<Deneme> = (liste + yeni).sortedBy { it.zamanMs }.takeLast(EN_FAZLA)

    fun denemeOf(r: PerformanceReport, zamanMs: Long, tempo: Int? = null): Deneme =
        Deneme(zamanMs, if (r.overall.isFinite()) r.overall else 0.0, r.measures.filter { it.accuracy.isFinite() }.map { OlcuPuani(it.measureIndex, it.label, it.accuracy) }, tempo)

    /**
     * Geçen haftaya göre en çok gelişen ölçü: son 7 gündeki denemelerle ([simdiMs]'ye göre) 7–14 gün önceki denemeler
     * arasında ölçü ortalamasının en çok arttığı ölçü. İki dönemde de puanı olan ölçüler karşılaştırılır; artış
     * [ESIK]'ten küçükse ya da bir dönem boşsa null.
     */
    fun enCokGelisen(liste: List<Deneme>, simdiMs: Long): Gelisme? {
        val buHafta = liste.filter { it.zamanMs > simdiMs - HAFTA_MS && it.zamanMs <= simdiMs }
        val gecen = liste.filter { it.zamanMs > simdiMs - 2 * HAFTA_MS && it.zamanMs <= simdiMs - HAFTA_MS }
        if (buHafta.isEmpty() || gecen.isEmpty()) return null
        fun ortalama(d: List<Deneme>) = d.flatMap { it.olculer }.groupBy { it.sira }.mapValues { (_, v) -> v.sumOf { it.dogruluk } / v.size }
        val once = ortalama(gecen); val sonra = ortalama(buHafta)
        val etiket = (gecen + buHafta).flatMap { it.olculer }.associate { it.sira to it.etiket }
        return sonra.keys.intersect(once.keys)
            .map { Gelisme(it, etiket[it] ?: "$it", once.getValue(it), sonra.getValue(it)) }
            .filter { it.fark >= ESIK }
            .maxWithOrNull(compareBy<Gelisme> { it.fark }.thenBy { -it.sira })
    }

    /** Tüm geçmişi (anahtar → denemeler) JSON'a yazar. */
    fun yaz(hepsi: Map<String, List<Deneme>>): String = Json.write(
        hepsi.mapValues { (_, l) ->
            l.map { d ->
                linkedMapOf<String, Any?>("t" to d.zamanMs.toDouble(), "g" to yuvarla(d.genel), "o" to d.olculer.map { listOf(it.sira.toDouble(), it.etiket, yuvarla(it.dogruluk)) })
                    .apply { d.tempo?.let { put("p", it.toDouble()) } }
            }
        },
    )

    /** JSON'dan okur; bozuk metinde ya da bozuk kayıtta çökmez, okunabilenleri döner (bozuk deneme atlanır). */
    fun oku(metin: String?): Map<String, List<Deneme>> {
        if (metin.isNullOrBlank()) return emptyMap()
        val kok = runCatching { Json.parse(metin) }.getOrNull() as? Map<*, *> ?: return emptyMap()
        val out = LinkedHashMap<String, List<Deneme>>()
        for ((k, v) in kok) {
            if (k !is String || v !is List<*>) continue
            val l = v.mapNotNull { denemeOku(it) }.sortedBy { it.zamanMs }.takeLast(EN_FAZLA)
            if (l.isNotEmpty()) out[k] = l
        }
        return out
    }

    /** Metin sağlam bir geçmiş mi (taşıma onarımı için). */
    fun gecerli(metin: String?): Boolean {
        if (metin == null) return false
        val kok = runCatching { Json.parse(metin) }.getOrNull() as? Map<*, *> ?: return false
        return kok.values.all { v -> v is List<*> && v.all { denemeOku(it) != null } }
    }

    private fun denemeOku(o: Any?): Deneme? {
        val m = o as? Map<*, *> ?: return null
        val t = (m["t"] as? Number)?.toLong() ?: return null
        val g = (m["g"] as? Number)?.toDouble() ?: return null
        val ol = (m["o"] as? List<*>)?.map { e ->
            val a = e as? List<*> ?: return null
            OlcuPuani((a.getOrNull(0) as? Number)?.toInt() ?: return null, a.getOrNull(1) as? String ?: return null, (a.getOrNull(2) as? Number)?.toDouble() ?: return null)
        } ?: return null
        val p = (m["p"] as? Number)?.toInt()?.takeIf { it in 10..400 }
        return Deneme(t, g, ol, p)
    }

    private fun yuvarla(x: Double) = kotlin.math.round(x * 1000) / 1000
}
