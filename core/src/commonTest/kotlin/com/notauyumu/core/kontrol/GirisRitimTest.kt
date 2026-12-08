package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** K-075 (a) giriş uyarısı (ön-kayıt docs/olcumler/v5-ritim-iki-onkayit.md §2). */
class GirisRitimTest {
    /** 0,5 sn aralıklı 8 nota, 1 sn sus, 4 nota; girişten itibaren [kayma] sn (kalıcı); küçük belirlenimci gürültü. */
    private fun dizi(kayma: Double, serbest: Boolean = false): List<GirisRitim.Nokta> {
        val g = doubleArrayOf(0.01, -0.012, 0.004, 0.015, -0.008, 0.0, 0.006, -0.01, 0.009, -0.005, 0.012, -0.003)
        val w = (0 until 8).map { it * 0.5 } + (0 until 4).map { 5.0 + it * 0.5 }
        return w.mapIndexed { i, x -> GirisRitim.Nokta(x, x + g[i] + if (i >= 8) kayma else 0.0, i, giris = i == 8, serbestOnce = serbest && i == 8) }
    }

    @Test
    fun zamanindaGirisUyarisiz() {
        val o = GirisRitim.olc(dizi(0.0), 30.0, 1.0)
        assertEquals(1, o.size)
        assertFalse(o[0].uyari)
    }

    @Test
    fun gecGirisUyarir() {
        val o = GirisRitim.olc(dizi(0.45), 30.0, 1.0, GirisRitim.Ayar(z = 3.0)).single()
        assertTrue(o.uyari)
        assertEquals(1, o.yon)
        assertEquals(8, o.bas); assertEquals(10, o.son)
        assertTrue(o.ms in 400.0..500.0)
    }

    @Test
    fun erkenGirisUyarir() {
        val o = GirisRitim.olc(dizi(-0.45), 30.0, 1.0, GirisRitim.Ayar(z = 3.0)).single()
        assertTrue(o.uyari)
        assertEquals(-1, o.yon)
    }

    /** R-3: önceki nota serbest uzatıldıysa (fermata) giriş değerlendirilmez. */
    @Test
    fun fermataSonrasiDegerlendirilmez() {
        assertTrue(GirisRitim.olc(dizi(0.45, serbest = true), 30.0, 1.0).isEmpty())
    }

    /** Ritim ölçütü 100 ms: z büyük olsa da |kayma| < 100 ms uyarı değil. */
    @Test
    fun yuzMsAltiUyarisiz() {
        val o = GirisRitim.olc(dizi(0.07), 10.0, 1.0, GirisRitim.Ayar(z = 0.5, sigmaTabanMs = 5.0)).single()
        assertFalse(o.uyari)
    }
}
