package com.notauyumu.core

/**
 * V11 "Akorda notanı duy": seçili ölçüde koristin en uzun notası ve o anda öbür partilerin söylediği notalar. Uygulama
 * sırayla çalar: akorun tamamı, kendi notası öne çıkmış akor, yalnız kendi notası. Koro entonasyonunun asıl işi
 * (kendi notasını akorun içinde duymak) için; mikrofon gerekmez, ölçüm yok.
 */
object AkordaNota {
    data class Akor(val kendi: Note, val digerleri: List<Int>) {
        val olcu: Int get() = kendi.measureIndex
    }

    /**
     * [olcu] ölçüsünde [lineId] partisinin en uzun notası (eşitse ilki) ve o notanın ortasında çalan öbür söylenen partilerin
     * notaları (eşlik ve aynı parti hariç, tekrarsız, pesten tize). Partide o ölçüde nota yoksa ya da başka parti yoksa null.
     */
    fun bul(score: Score, lineId: String, olcu: Int): Akor? {
        val parti = score.lines.firstOrNull { it.id == lineId } ?: return null
        val kendi = parti.notes.filter { it.measureIndex == olcu }.maxWithOrNull(compareBy<Note> { it.durationSec }.thenByDescending { it.startSec }) ?: return null
        val orta = kendi.startSec + kendi.durationSec / 2
        val digerleri = score.lines.filter { it.id != lineId && !it.accompaniment }
            .flatMap { l -> l.notes.filter { it.startSec <= orta && it.endSec > orta }.map { it.midi } }
            .distinct().sorted()
        if (digerleri.isEmpty()) return null
        return Akor(kendi, digerleri)
    }

    /** Partide notası olan ve akor bulunan ilk ölçü ([enAz]'dan başlayarak); yoksa null. */
    fun ilkAkorOlcusu(score: Score, lineId: String, enAz: Int = 1): Int? {
        val son = score.measures.size
        for (o in enAz.coerceAtLeast(1)..son) if (bul(score, lineId, o) != null) return o
        return null
    }

    /**
     * Çalınacak ses: akor [akorSn], kendi notası öne çıkmış akor [akorSn], yalnız kendi notası [tekSn]; aralarda kısa sus.
     * Tepe ≤ 0,8 (kırpılmaz).
     */
    fun ses(a: Akor, hiz: Int, akorSn: Double = 2.0, tekSn: Double = 1.5): FloatArray {
        require(hiz > 0)
        fun akor(kendiDuzey: Float, digerDuzey: Float, sn: Double): FloatArray {
            val k = IlkNotaBulucu.ton(a.kendi.midi, hiz, sn, kendiDuzey)
            val out = k.copyOf()
            for (m in a.digerleri) { val d = IlkNotaBulucu.ton(m, hiz, sn, digerDuzey); for (i in out.indices) out[i] += d[i] }
            return out
        }
        val sus = FloatArray((0.4 * hiz).toInt())
        val n = a.digerleri.size + 1
        val esit = 0.8f / n
        val parcalar = listOf(
            akor(esit, esit, akorSn), sus,
            akor(minOf(0.45f, 0.8f * 0.6f), 0.8f * 0.4f / (n - 1), akorSn), sus,
            IlkNotaBulucu.ton(a.kendi.midi, hiz, tekSn, 0.45f),
        )
        val out = FloatArray(parcalar.sumOf { it.size })
        var i = 0
        for (p in parcalar) { p.copyInto(out, i); i += p.size }
        var tepe = 0f
        for (v in out) tepe = maxOf(tepe, kotlin.math.abs(v))
        if (tepe > 0.8f) { val k = 0.8f / tepe; for (j in out.indices) out[j] *= k }
        return out
    }
}
