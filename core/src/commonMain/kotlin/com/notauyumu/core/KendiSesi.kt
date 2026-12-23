package com.notauyumu.core

import kotlin.math.abs

/**
 * V10 "Söyleyişini dinle": Söyle'de mikrofonun aldığı ses (yalnız bellekte, [ZamanliSes]) sonuç ekranında koriste geri
 * çalınır. Baştaki ve sondaki sessizlik kırpılır (kenarda [KENAR_SN] pay kalır); kısık kayıt duyulsun diye tepe
 * [HEDEF_TEPE]'ye yükseltilir (en çok [EN_COK_KAZANC] kat, hiç kısılmaz). Ses dosyaya yazılmaz, hiçbir yere gönderilmez.
 */
object KendiSesi {
    const val HEDEF_TEPE = 0.7f
    const val EN_COK_KAZANC = 8f
    const val KENAR_SN = 0.2
    /** Bunun altındaki genlik sessizlik sayılır (≈ −50 dBFS). */
    const val SESSIZ = 0.003f

    /** Çalınacak ses; neredeyse hiç ses yoksa (en yüksek genlik [SESSIZ] altı ya da 0,3 sn'den kısa) null. */
    fun hazirla(ornekler: ShortArray, sr: Int): FloatArray? {
        require(sr > 0)
        if (ornekler.size < sr * 0.3) return null
        val x = FloatArray(ornekler.size) { ornekler[it] / 32768f }
        var ilk = -1; var son = -1; var tepe = 0f
        for (i in x.indices) { val a = abs(x[i]); if (a > tepe) tepe = a; if (a >= SESSIZ) { if (ilk < 0) ilk = i; son = i } }
        if (ilk < 0) return null
        val pay = (KENAR_SN * sr).toInt()
        val a = (ilk - pay).coerceAtLeast(0); val b = (son + pay + 1).coerceAtMost(x.size)
        val k = (HEDEF_TEPE / tepe).coerceIn(1f, EN_COK_KAZANC)
        return FloatArray(b - a) { (x[a + it] * k).coerceIn(-1f, 1f) }
    }
}
