package com.notauyumu.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * K-130 (docs/olcumler/k130-kisik-kapi-onkayit.md): ses türü kapısı ([SoyleSonrasiOlcum.kapi]) mutlak düzeye duyarlı;
 * baştan sona kısık söylenen kayıtta doğru notaları "değerlendirilemedi" (gri) yapıyordu. Kapıya giden ses, bütün kayda
 * tek kazançla yükseltilir: en gür 0,1 sn penceresinin RMS'i [HEDEF_DBFS]'e çekilir, kazanç 0 ile [EN_COK_DB] arası
 * (yalnız yükseltir; yeterince gür kayıt hiç değişmez). Perde ölçümüne dokunmaz. Yerel tepe zarfı (K-117, Y-242) değil:
 * o, gür kayıtta da cümle kenarlarını yükseltip geç girişte ve nefeste doğru notaları griye çeviriyordu.
 */
object DuzeyDengeleme {
    const val PENCERE_SN = 0.1
    const val ADIM_SN = 0.05
    const val HEDEF_DBFS = -20.0
    const val EN_COK_DB = 24.0

    /** Bütün kayda uygulanacak kazanç (1 = değişmez). */
    fun kazanc(ses: FloatArray, sr: Int): Double {
        if (ses.isEmpty()) return 1.0
        val pen = max(1, (PENCERE_SN * sr).toInt()); val adim = max(1, (ADIM_SN * sr).toInt())
        var enGur = 0.0
        var bas = 0
        while (bas < ses.size) {
            var t = 0.0; var c = 0
            for (i in bas until min(ses.size, bas + pen)) { t += ses[i].toDouble() * ses[i]; c++ }
            if (c > 0) enGur = max(enGur, sqrt(t / c))
            bas += adim
        }
        if (enGur <= 0.0) return 1.0
        return (10.0.pow(HEDEF_DBFS / 20.0) / enGur).coerceIn(1.0, 10.0.pow(EN_COK_DB / 20.0))
    }

    fun uygula(ses: FloatArray, sr: Int): FloatArray {
        val k = kazanc(ses, sr)
        if (k == 1.0) return ses
        return FloatArray(ses.size) { i -> (ses[i] * k).toFloat().coerceIn(-1f, 1f) }
    }
}
