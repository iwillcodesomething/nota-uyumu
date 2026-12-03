package com.notauyumu.core

import kotlin.math.roundToInt

/**
 * G7 §4.2: sonuç ekranındaki puan göstergesinin ve ölçü kutularının rengi (docs/PUANLAMA.md "Renk kuralı").
 * Android ve web aynı fonksiyonu kullanır; renk değerleri tasarım belgesinde (tasarim/tokens.json: dogru, sari, uzak).
 *
 * Karar ekranda yazan yüzdeye göre verilir (yuvarlanmış sayı ile renk çelişmesin): %85 ve üstü yeşil, %50–84 sarı,
 * %50'nin altı kırmızı. Yeşil eşiği "zor yer" eşiğiyle ([Sonuc.ZOR_ESIK]) aynıdır; kırmızı eşiği bir notanın yanlış
 * sayıldığı nota puanıdır (< 0,5).
 */
enum class PuanRengi {
    YESIL, SARI, KIRMIZI;

    companion object {
        const val YESIL_ESIK = Sonuc.ZOR_ESIK
        const val SARI_ESIK = 0.50

        /** [oran]: 0..1 (genel puan ya da ölçü puanı). */
        fun of(oran: Double): PuanRengi {
            val yuzde = (oran * 100).roundToInt()
            return when {
                yuzde >= (YESIL_ESIK * 100).roundToInt() -> YESIL
                yuzde >= (SARI_ESIK * 100).roundToInt() -> SARI
                else -> KIRMIZI
            }
        }
    }
}
