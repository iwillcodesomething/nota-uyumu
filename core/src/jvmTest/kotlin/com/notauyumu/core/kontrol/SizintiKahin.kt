package com.notauyumu.core.kontrol

import com.notauyumu.core.kontrol.sizinti.SizintiCikarma
import kotlin.math.floor

/**
 * K-076 m.3(b) ölçümü için KÂHİN hizalama: `dogruluk.refustu.referans_yeri.parcalar` (ofset, saat kayması, duraklatma,
 * geri sarma) ile çalınan referansı kaydın zaman çizgisine koyar (üreticinin `calinan_sinyal`'i; uç yumuşatması yok).
 * Ürün yolu değil: `ReferansHizalama` gelince onun çıktısı kullanılır.
 */
object SizintiKahin {
    fun ayarOrtamdan() = SizintiCikarma.Ayar(
        suzgecSn = System.getenv("SIZINTI_L")?.toDouble() ?: 0.25,
        gecis = System.getenv("SIZINTI_GECIS")?.toInt() ?: 2,
        ileriMs = System.getenv("SIZINTI_ILERI")?.toDouble() ?: 10.0,
    )

    fun hizala(d: Map<String, Any?>, ref: FloatArray, n: Int, sr: Int): FloatArray? {
        val ry = ((d["refustu"] as Map<*, *>?)?.get("referans_yeri") as Map<*, *>?) ?: return null
        val parcalar = ry["parcalar"] as List<*>
        val y = FloatArray(n)
        for (p0 in parcalar) {
            val p = p0 as Map<*, *>
            fun v(k: String) = (p[k] as Number).toDouble()
            val n0 = Math.round(v("kayit_bas") * sr).toInt()
            val n1 = minOf(n, Math.round(v("kayit_son") * sr).toInt())
            val r0 = v("referans_bas") * sr
            val hiz = v("hiz")
            for (i in n0 until n1) {
                val t = r0 + (i - n0) * hiz
                val k = floor(t).toInt()
                val f = (t - k).toFloat()
                if (k >= 0 && k + 1 < ref.size) y[i] += ref[k] * (1 - f) + ref[k + 1] * f
            }
        }
        return y
    }
}
