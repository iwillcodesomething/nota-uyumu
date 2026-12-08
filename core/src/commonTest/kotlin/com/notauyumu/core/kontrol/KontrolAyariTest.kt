package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Hikâye 5 "Mutlak değerlendirme": ürün ayarı motor ayarına yalnız mutlak bayrağını ekler; kapalıyken motor ayarı aynı. */
class KontrolAyariTest {
    @Test
    fun mutlakKapaliykenMotorAyariOncekiyleAyni() {
        // K-087: A1E + A2E ürün varsayılanı (eksik komşu 0,3 sn, oktav yalnız bir, yalnız eşliksiz kayıtta)
        assertEquals(SembolikKontrolMotoru.Ayar(referansHizalama = false, kalinti = null, eksikKomsuKisaSn = 0.3, oktavYalnizBir = true, ayrimYalnizEsliksiz = true), KontrolAyari().motorAyari())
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
