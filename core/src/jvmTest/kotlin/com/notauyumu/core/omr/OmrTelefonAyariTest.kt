package com.notauyumu.core.omr

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** K-099/K-102: telefon ayarı, ölçülen NOTA_PORTE=S2 (P3 + K-100) + NOTA_TEMPO=R3Y koşusuyla aynı olmalı. */
class OmrTelefonAyariTest {
    @AfterTest fun temizle() = OmrTelefonAyari.kapat()

    @Test
    fun telefonAyariOlculenKosuylaAyni() {
        OmrTelefonAyari.ac()
        assertTrue(StaffFinder.yedekKoyulastirma && StaffFinder.yedekEgim && StaffFinder.yedekSistemEgim)
        assertTrue(StaffFinder.sistemSolBas && StaffFinder.sistemPerspektif)
        assertTrue(TempoIsaretOkuyucu.egimBant && TempoIsaretOkuyucu.ikiBant && TempoIsaretOkuyucu.rakamTanici && TempoIsaretOkuyucu.sozcukSablon)
        assertFalse(TempoIsaretOkuyucu.bitisikSayi || TempoIsaretOkuyucu.genisBolge || TempoIsaretOkuyucu.genisSayfaBasi || TempoRakamTanici.notaBagimsizBas)
        assertNull(TempoIsaretOkuyucu.satirMetin)
        assertEquals(listOf(0.0, 1.0, 1.8), TempoRakamTanici.bulanikSigma)
        assertEquals(0.65, TempoRakamTanici.esikEsit)
        assertEquals(0.65, TempoRakamTanici.esikRakam)
        assertEquals(0.7, TempoRakamTanici.esikUcuncu)
        assertTrue(OmrTelefonAyari.BOS_METIN.oku(GrayImage(8, 8, ByteArray(64))).isEmpty())
    }

    @Test
    fun kapatVarsayilanlaraDoner() {
        OmrTelefonAyari.ac(); OmrTelefonAyari.kapat()
        assertFalse(StaffFinder.yedekKoyulastirma || StaffFinder.yedekEgim || StaffFinder.yedekSistemEgim)
        assertFalse(StaffFinder.sistemSolBas || StaffFinder.sistemPerspektif)
        assertFalse(TempoIsaretOkuyucu.egimBant || TempoIsaretOkuyucu.ikiBant || TempoIsaretOkuyucu.rakamTanici || TempoIsaretOkuyucu.sozcukSablon)
        assertEquals(listOf(0.0), TempoRakamTanici.bulanikSigma)
        assertEquals(0.55, TempoRakamTanici.esikRakam)
    }
}
