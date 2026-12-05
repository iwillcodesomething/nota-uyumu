package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** G7 §4.2: puan göstergesi ve ölçü kutularının rengi tek kuraldan (Android ve web aynı fonksiyon; PUANLAMA.md). */
class PuanRengiTest {
    @Test
    fun yuzdeYetmisBesSaridir() = assertEquals(PuanRengi.SARI, PuanRengi.of(0.75))

    @Test
    fun esiklerPuanlamaBelgesindekiGibi() {
        assertEquals(PuanRengi.YESIL, PuanRengi.of(1.0))
        assertEquals(PuanRengi.YESIL, PuanRengi.of(0.85))
        assertEquals(PuanRengi.SARI, PuanRengi.of(0.84))
        assertEquals(PuanRengi.SARI, PuanRengi.of(0.5))
        assertEquals(PuanRengi.KIRMIZI, PuanRengi.of(0.49))
        assertEquals(PuanRengi.KIRMIZI, PuanRengi.of(0.0))
    }

    /** Yeşil ölçü hiçbir zaman "zor yer" önerisine girmez; zor yer olan ölçü yeşil görünmez. */
    @Test
    fun yesilEsigiZorYerEsigiyleAyni() = assertEquals(Sonuc.ZOR_ESIK, PuanRengi.YESIL_ESIK)

    /** Ekranda yuvarlanmış sayı ile renk çelişmez: "%85" yazan kutu yeşil, "%84" yazan sarı. */
    @Test
    fun yuvarlanmisSayiylaCelismez() {
        assertEquals(PuanRengi.YESIL, PuanRengi.of(0.8496))
        assertEquals(PuanRengi.SARI, PuanRengi.of(0.8449))
        assertEquals(PuanRengi.SARI, PuanRengi.of(0.4951))
        assertEquals(PuanRengi.KIRMIZI, PuanRengi.of(0.4949))
    }
}
