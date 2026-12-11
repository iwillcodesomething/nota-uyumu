package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** K-093 (v7 P3): zor yerin türü: aynı yöne sapma ya da duyulmayan ses. */
class ZorYerIpucuTest {
    private fun nota(i: Int, olcu: Int, sapma: Double?, ses: Double = 1.0, degerlendirildi: Boolean = true) =
        NoteResult(Note(60, i.toDouble(), 1.0, olcu, null, i), 0.3, sapma, ses, evaluated = degerlendirildi, medyanSapma = sapma)

    private fun rapor(vararg n: NoteResult) = PerformanceReport("Bas", 0.5, n.toList(), emptyList(), null, 1.0)

    @Test
    fun cogunluPesIseOrtancaIlePes() {
        val r = rapor(nota(1, 2, -40.0), nota(2, 2, -60.0), nota(3, 3, -35.0), nota(4, 3, 5.0), nota(5, 5, 80.0))
        assertEquals(ZorYerIpucu(IpucuTuru.PES, 38), Sonuc.zorYerIpucu(r, 2, 3, 25.0))
    }

    @Test
    fun tizYonu() {
        val r = rapor(nota(1, 1, 45.0), nota(2, 1, 50.0), nota(3, 1, 30.0))
        assertEquals(ZorYerIpucu(IpucuTuru.TIZ, 45), Sonuc.zorYerIpucu(r, 1, 1, 25.0))
    }

    @Test
    fun karisikHatadaIpucuYok() {
        val r = rapor(nota(1, 1, -45.0), nota(2, 1, 50.0), nota(3, 1, -30.0), nota(4, 1, 40.0))
        assertNull(Sonuc.zorYerIpucu(r, 1, 1, 25.0))
    }

    @Test
    fun sesDuyulmayanNotalardaSessiz() {
        val r = rapor(nota(1, 4, null, 0.1), nota(2, 4, null, 0.2), nota(3, 4, -40.0, 0.9))
        assertEquals(IpucuTuru.SESSIZ, Sonuc.zorYerIpucu(r, 4, 4, 25.0)?.tur)
    }

    @Test
    fun griNotalarSayilmazAzNotadaIpucuYok() {
        val r = rapor(nota(1, 1, -45.0), nota(2, 1, -50.0), nota(3, 1, -40.0, degerlendirildi = false))
        assertNull(Sonuc.zorYerIpucu(r, 1, 1, 25.0), "değerlendirilen 2 nota yetmez")
    }

    @Test
    fun toleransIcindeYonVarsaIpucuYok() {
        val r = rapor(nota(1, 1, -20.0), nota(2, 1, -18.0), nota(3, 1, -22.0))
        assertNull(Sonuc.zorYerIpucu(r, 1, 1, 25.0))
    }
}
