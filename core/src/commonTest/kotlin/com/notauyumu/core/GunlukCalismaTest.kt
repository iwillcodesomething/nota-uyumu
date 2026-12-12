package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class GunlukCalismaTest {
    private val gun = 24L * 3600 * 1000
    private val simdi = 100 * gun

    /** 8 ölçülük eser; yazılmayan ölçüler 0.95. [t] gün cinsinden zaman. */
    private fun deneme(t: Long, tempo: Int? = null, vararg zayif: Pair<Int, Double>): Deneme {
        val m = zayif.toMap()
        return Deneme(t, 0.8, (1..8).map { OlcuPuani(it, "$it", m[it] ?: 0.95) }, tempo)
    }

    private fun zayifUc(son: Long, olcu: Int, puan: Double, tempo: Int? = null) =
        listOf(deneme(son - 2 * gun, tempo, olcu to puan), deneme(son - gun, tempo, olcu to puan), deneme(son, tempo, olcu to puan))

    @Test
    fun enZayifDonguSecilir() {
        val g = mapOf(
            "a|S" to zayifUc(simdi - gun, 3, 0.7),
            "b|A" to zayifUc(simdi - 2 * gun, 5, 0.5),
        )
        val o = assertNotNull(GunlukCalisma.sec(g, setOf("a", "b"), simdi))
        assertEquals("b", o.eserId); assertEquals("A", o.parti)
        assertEquals(5, o.yer.ilk); assertEquals(5, o.yer.son)
        assertEquals(70, o.tempoYuzde, "ortalama 0,5: %100'ün %70'i")
    }

    @Test
    fun silinenEserAtlanir() {
        val g = mapOf("a|S" to zayifUc(simdi, 3, 0.7), "b|A" to zayifUc(simdi, 5, 0.5))
        assertEquals("a", GunlukCalisma.sec(g, setOf("a"), simdi)?.eserId)
    }

    @Test
    fun eskiGecmisAdayDegil() {
        val g = mapOf("a|S" to zayifUc(simdi - (GunlukCalisma.TAZE_GUN + 1) * gun, 3, 0.5))
        assertNull(GunlukCalisma.sec(g, setOf("a"), simdi))
    }

    @Test
    fun sonDenemeninTemposuSimdikiTempoSayilir() {
        val g = mapOf("a|S" to zayifUc(simdi, 3, 0.7, tempo = 80))
        val o = assertNotNull(GunlukCalisma.sec(g, setOf("a"), simdi))
        assertEquals(70, o.tempoYuzde, "80 × 0,85 = 68 → 70")
    }

    @Test
    fun zorYerYoksaOneriYok() {
        val g = mapOf("a|S" to listOf(deneme(simdi - 2 * gun), deneme(simdi - gun), deneme(simdi)))
        assertNull(GunlukCalisma.sec(g, setOf("a"), simdi))
    }

    @Test
    fun esitlikteSonDenenenOnce() {
        val g = mapOf("a|S" to zayifUc(simdi - 3 * gun, 3, 0.6), "b|S" to zayifUc(simdi - gun, 4, 0.6))
        assertEquals("b", GunlukCalisma.sec(g, setOf("a", "b"), simdi)?.eserId)
    }

    @Test
    fun bozukAnahtarAtlanir() {
        val g = mapOf("a" to zayifUc(simdi, 3, 0.5), "|S" to zayifUc(simdi, 3, 0.5), "a|" to zayifUc(simdi, 3, 0.5))
        assertNull(GunlukCalisma.sec(g, setOf("a", ""), simdi))
    }
}
