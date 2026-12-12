package com.notauyumu.core.kontrol

import kotlin.math.sqrt

/**
 * K-109 (Bitti tanımı C): Kontrol'e gelen kayıtta hiç ses var mı. Sessiz kayıt (mikrofon kapalı ya da tıkalı, yanlış
 * dosya) analizden önce yakalanır; kullanıcı "eserde yer bulunamadı" sorusu ya da bütünüyle gri sonuç yerine ne
 * yapacağını söyleyen ileti görür. Android (`KontrolTuru`) ve web (`kontrol.ts`) aynı işlevi çağırır.
 *
 * Ölçüt: RMS'i [SESSIZ_RMS] (≈ −50 dBFS) üstünde olan 50 ms'lik pencereler toplam [EN_AZ_SES_SN]'den kısaysa kayıt
 * sessizdir. Tek bir tık ya da dokunma sesi (bir iki pencere) kaydı "sesli" yapmaz; uzun kaydın yalnız bir bölümünde
 * söylenmiş ses (ör. 3 dakikanın 10 saniyesi) sessiz sayılmaz. (İlk sürümdeki "%95'lik dilim" ölçütü, kaydın %95'inden
 * fazlası sessizken söylenmiş kaydı da reddediyordu; KontrolHikayeTest.hikaye8 bunu yakaladı.) Yakından söylenen ses −30 dBFS civarında,
 * sessiz odanın telefon mikrofonu −60 dBFS civarındadır; eşik ikisinin arasında, sesli kaydı sessiz saymayacak kadar düşük.
 */
object SesDenetimi {
    const val PENCERE_SN = 0.05
    const val SESSIZ_RMS = 0.003
    const val EN_AZ_SES_SN = 0.5

    fun sessiz(ses: FloatArray, ornekleme: Int): Boolean {
        val n = (ornekleme * PENCERE_SN).toInt().coerceAtLeast(1)
        val pencere = ses.size / n
        if (pencere == 0) return true
        val gerekli = kotlin.math.ceil(EN_AZ_SES_SN / PENCERE_SN - 1e-9).toInt()
        var sesli = 0
        for (p in 0 until pencere) {
            var t = 0.0
            for (i in p * n until (p + 1) * n) { val v = ses[i].toDouble(); t += v * v }
            if (sqrt(t / n) >= SESSIZ_RMS && ++sesli >= gerekli) return false
        }
        return true
    }
}

/** Kontrol'e gelen kayıt sessiz ([SesDenetimi.sessiz]); ileti platformun metniyle gösterilir. */
class SessizKayitHatasi : IllegalArgumentException("kayıtta ses duyulmadı")
