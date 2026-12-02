package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Görev 6 D2: kayıtlı parti ile eserdeki parti adlarının eşlemesi (Android ve web aynı kural). */
class PartiTercihiTest {
    private fun esle(kod: String, vararg adlar: String) = PartiTercihi.esle(kod, adlar.toList())

    @Test
    fun ayniAdBirebirEslesir() {
        val satb = arrayOf("Soprano 1", "Soprano 2", "Alto 1", "Alto 2", "Tenor 1", "Tenor 2", "Bas 1", "Bas 2")
        PartiTercihi.SECENEKLER.forEachIndexed { i, kod -> assertEquals(i, esle(kod, *satb), kod) }
    }

    @Test
    fun numaraYoksaAileyeDuser() {
        // Örnek: "Bas 1" yoksa "Bas"
        assertEquals(3, esle("B1", "Soprano", "Alto", "Tenor", "Bas"))
        assertEquals(0, esle("S2", "Soprano", "Alto", "Tenor", "Bas"))
        assertEquals(2, esle("T1", "Soprano", "Alto", "Tenor", "Bas"))
    }

    @Test
    fun farkliYazimlar() {
        assertEquals(1, esle("B2", "Bass I", "Bass II"))
        assertEquals(0, esle("B1", "Bass I", "Bass II"))
        assertEquals(1, esle("S1", "A1", "S1", "T1"))
        assertEquals(2, esle("T2", "SOPRANO", "ALTO", "TENOR II", "TENOR I"))
        assertEquals(0, esle("A1", "Alto", "ALTI"))
        assertEquals(1, esle("S1", "Piyano", "Sopran"))
        assertEquals(1, esle("A2", "Soprano", "Alto 2", "Alto 1"))
        assertEquals(0, esle("T1", "T. 1", "T. 2"))
    }

    @Test
    fun tekPortedeIkiSes() {
        // MusicXML okuyucu tek portedeki iki sesi "üst ses" ve "alt ses" diye adlandırır
        assertEquals(0, esle("T1", "Tenor, üst ses", "Tenor, alt ses"))
        assertEquals(1, esle("T2", "Tenor, üst ses", "Tenor, alt ses"))
        assertEquals(1, esle("S2", "Soprano, 1. ses", "Soprano, 2. ses"))
        // İki aile bir portede: üst ses yukarıdaki aile, alt ses aşağıdaki
        assertEquals(0, esle("S1", "Soprano Alto, üst ses", "Soprano Alto, alt ses", "Tenor Bas, üst ses", "Tenor Bas, alt ses"))
        assertEquals(1, esle("A2", "Soprano Alto, üst ses", "Soprano Alto, alt ses", "Tenor Bas, üst ses", "Tenor Bas, alt ses"))
        assertEquals(3, esle("B1", "Soprano Alto, üst ses", "Soprano Alto, alt ses", "Tenor Bas, üst ses", "Tenor Bas, alt ses"))
        // Ses belirtilmemiş ortak porte en zayıf eşleşme
        assertEquals(1, esle("T1", "Tenor Bas", "Tenor"))
        assertEquals(0, esle("T1", "Tenor Bas", "Soprano"))
    }

    @Test
    fun ayniAileOburNumara() {
        assertEquals(0, esle("B1", "Bas 2", "Tenor 1"))
        // Numarasız aile, öbür numaradan önce gelir
        assertEquals(1, esle("B1", "Bas 2", "Bas"))
    }

    @Test
    fun yanAileler() {
        assertEquals(1, esle("B1", "Tenor", "Bariton"))
        assertEquals(2, esle("B1", "Bariton", "Tenor", "Bas"))
        assertEquals(1, esle("A1", "Soprano", "Mezzosoprano"))
        assertEquals(2, esle("A1", "Soprano", "Mezzosoprano", "Alto"))
    }

    @Test
    fun eslesmeYoksaSorulur() {
        assertNull(esle("T1", "Soprano", "Alto"))
        assertNull(esle("B1", "Üst ses", "Alt ses"))
        assertNull(esle("S1", "Kayıttaki parti"))
        assertNull(esle("S1"))
        // "alt ses" alto değildir
        assertNull(esle("A1", "Kadınlar, alt ses"))
        assertNull(esle("?", "Soprano"))
    }

    @Test
    fun gecerliKodlar() {
        assertTrue(PartiTercihi.gecerli("S1"))
        assertFalse(PartiTercihi.gecerli("?"))
        assertFalse(PartiTercihi.gecerli(null))
        assertFalse(PartiTercihi.gecerli("X1"))
    }
}
