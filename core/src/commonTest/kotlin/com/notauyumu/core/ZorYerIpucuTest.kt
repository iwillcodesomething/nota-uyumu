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

    // K-104 (v7 P4): atlama ipucu
    private fun notaM(i: Int, olcu: Int, midi: Int, sapma: Double?, bas: Double = i.toDouble(), sure: Double = 1.0) =
        NoteResult(Note(midi, bas, sure, olcu, null, i), 0.3, sapma, 1.0, evaluated = true, medyanSapma = sapma)

    @Test
    fun genisAtlamaninVardigiNotalardaKarisikHataAtlama() {
        // 60 -> 67 (beşli, tiz kaçırma), 67 -> 60 (pes kaçırma), 60 -> 72 (oktav, pes kaçırma); yön karışık
        val r = rapor(notaM(1, 1, 60, 5.0), notaM(2, 1, 67, 60.0), notaM(3, 1, 60, -55.0), notaM(4, 2, 72, -70.0), notaM(5, 2, 72, 3.0))
        assertEquals(ZorYerIpucu(IpucuTuru.ATLAMA, 0, 12), Sonuc.zorYerIpucu(r, 1, 2, 25.0))
    }

    @Test
    fun zorYerinIlkNotasinaAtlamaOncekiOlcudenSayilir() {
        val r = rapor(notaM(1, 1, 55, 0.0), notaM(2, 2, 62, 50.0), notaM(3, 2, 62, 2.0), notaM(4, 2, 55, -60.0))
        assertEquals(IpucuTuru.ATLAMA, Sonuc.zorYerIpucu(r, 2, 2, 25.0)?.tur)
    }

    @Test
    fun adimHareketindeAtlamaYok() {
        val r = rapor(notaM(1, 1, 60, 50.0), notaM(2, 1, 62, -50.0), notaM(3, 1, 64, 45.0), notaM(4, 1, 62, -40.0))
        assertNull(Sonuc.zorYerIpucu(r, 1, 1, 25.0))
    }

    @Test
    fun uzunSusmadanSonrakiGirisAtlamaSayilmaz() {
        // ikinci ve üçüncü nota uzun susmadan sonra geliyor: giriş, atlama değil
        val r = rapor(notaM(1, 1, 60, 0.0, 0.0), notaM(2, 1, 67, 50.0, 2.0), notaM(3, 1, 60, -50.0, 4.0), notaM(4, 1, 60, 0.0, 5.0))
        assertNull(Sonuc.zorYerIpucu(r, 1, 1, 25.0))
    }

    @Test
    fun yonVarsaAtlamaYerineYonIpucu() {
        val r = rapor(notaM(1, 1, 60, -40.0), notaM(2, 1, 67, -50.0), notaM(3, 1, 60, -45.0))
        assertEquals(IpucuTuru.PES, Sonuc.zorYerIpucu(r, 1, 1, 25.0)?.tur)
    }

    @Test
    fun tekAtlamaHatasiYetmez() {
        val r = rapor(notaM(1, 1, 60, 0.0), notaM(2, 1, 67, 50.0), notaM(3, 1, 67, 2.0), notaM(4, 1, 65, -3.0))
        assertNull(Sonuc.zorYerIpucu(r, 1, 1, 25.0))
    }
}
