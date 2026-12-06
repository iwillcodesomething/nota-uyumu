package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Hikâye 5 "Mutlak değerlendirme": ürün ayarı motor ayarına yalnız mutlak bayrağını ekler; kapalıyken motor ayarı aynı. */
class KontrolAyariTest {
    @Test
    fun mutlakKapaliykenMotorAyariOncekiyleAyni() {
        assertEquals(SembolikKontrolMotoru.Ayar(referansHizalama = false, kalinti = null), KontrolAyari().motorAyari())
        assertEquals(KontrolAyari(deneyselRefustu = true).motorAyari().copy(mutlak = false), KontrolAyari(deneyselRefustu = true).motorAyari())
        assertFalse(KontrolAyari().motorAyari().mutlak)
    }

    @Test
    fun mutlakAcikkenYalnizMutlakDegisir() {
        val m = KontrolAyari(mutlak = true).motorAyari()
        assertTrue(m.mutlak)
        assertEquals(KontrolAyari().motorAyari(), m.copy(mutlak = false))
        assertTrue(KontrolAyari(deneyselRefustu = true, mutlak = true).motorAyari().referansHizalama)
    }
}
