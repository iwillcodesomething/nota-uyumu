package com.notauyumu.studio.ui

import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.PuanYokNedeni
import com.notauyumu.studio.R

/**
 * EK3 X2: puan verilmeyen Söyle sonucunun metni, sonuçtaki gerçek nedene göre ([PerformanceReport.puanYokNedeni]).
 * Söyle sonrası kapı notaların çoğunu kapattıysa "arka planda başka ses" metni; değilse X2 öncesi hoparlör metni
 * (kapı kapalıyken her zaman bu). Web karşılığı: `web/src/metinler.ts` `M.sonuc.puanVerilmedi` / `puanVerilmediKapi`.
 */
object PuanYokMetni {
    /** Metin kaynağı ve metnin değerlendirilen yüzdeyi (%1$d) alıp almadığı. */
    fun kaynak(r: PerformanceReport): Pair<Int, Boolean> = when (r.puanYokNedeni) {
        PuanYokNedeni.KAPI -> R.string.kapi_puan_yok to false
        else -> R.string.hoparlor_puan_yok to true
    }
}
