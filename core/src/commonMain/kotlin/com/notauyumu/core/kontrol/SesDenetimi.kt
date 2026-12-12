package com.notauyumu.core.kontrol

import kotlin.math.sqrt

/**
 * K-109 (Bitti tanımı C): Kontrol'e gelen kayıtta hiç ses var mı. Sessiz kayıt (mikrofon kapalı ya da tıkalı, yanlış
 * dosya) analizden önce yakalanır; kullanıcı "eserde yer bulunamadı" sorusu ya da bütünüyle gri sonuç yerine ne
 * yapacağını söyleyen ileti görür. Android (`KontrolTuru`) ve web (`kontrol.ts`) aynı işlevi çağırır.
 *
 * Ölçüt: 50 ms'lik pencerelerin RMS'leri sıralanır, %95'lik dilimi [SESSIZ_RMS] (≈ −50 dBFS) altındaysa sessizdir. Tek
 * bir tık ya da dokunma sesi (pencerelerin %5'inden azı) kaydı "sesli" yapmaz. Yakından söylenen ses −30 dBFS civarında,
 * sessiz odanın telefon mikrofonu −60 dBFS civarındadır; eşik ikisinin arasında, sesli kaydı sessiz saymayacak kadar düşük.
 */
object SesDenetimi {
    const val PENCERE_SN = 0.05
    const val SESSIZ_RMS = 0.003
    private const val DILIM = 0.95

    fun sessiz(ses: FloatArray, ornekleme: Int): Boolean {
        val n = (ornekleme * PENCERE_SN).toInt().coerceAtLeast(1)
        val pencere = ses.size / n
        if (pencere == 0) return true
        val rms = DoubleArray(pencere) { p ->
            var t = 0.0
            for (i in p * n until (p + 1) * n) { val v = ses[i].toDouble(); t += v * v }
            sqrt(t / n)
        }
        rms.sort()
        return rms[minOf(pencere - 1, (pencere * DILIM).toInt())] < SESSIZ_RMS
    }
}

/** Kontrol'e gelen kayıt sessiz ([SesDenetimi.sessiz]); ileti platformun metniyle gösterilir. */
class SessizKayitHatasi : IllegalArgumentException("kayıtta ses duyulmadı")
