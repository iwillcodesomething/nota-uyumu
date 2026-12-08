package com.notauyumu.core

import com.notauyumu.core.omr.FormIsaretBulucu.Kelime
import com.notauyumu.core.omr.SozOkuyucu
import com.notauyumu.core.omr.TempoIsaretOkuyucu
import com.notauyumu.core.omr.TempoIsaretOkuyucu.Tur
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v4.3 §7.1: görüntüden okunan sözcüklerden tempo işareti ve tempo haritası (yazı okuyucu yok; sözcükler elle). */
class TempoIsaretOkuyucuTest {
    private fun k(t: String, x0: Int, y0: Int = 10, w: Int = 20, h: Int = 12) = Kelime(t, x0, y0, x0 + w, y0 + h)

    @Test
    fun sayiliVeSozlu() {
        val r = TempoIsaretOkuyucu.ayristir(listOf(k("Andantino!", 79, w = 120), k("=", 206, w = 10), k("86", 226)), 10.0)
        assertEquals(1, r.size)
        assertEquals(Tur.SAYILI, r[0].first.tur)
        assertEquals(86.0, r[0].first.bpm!!, 1e-9)
        assertEquals(79, r[0].second)
        // Bitişik okuma ("J=72") ve sayı dışı sözcük
        assertEquals(72.0, TempoIsaretOkuyucu.ayristir(listOf(k("J=72", 50, w = 40)), 10.0).single().first.bpm!!, 1e-9)
        // Sayısız terim
        val s = TempoIsaretOkuyucu.ayristir(listOf(k("Largo", 30, w = 50)), 10.0).single().first
        assertEquals(Tur.SOZLU, s.tur); assertEquals(50.0, s.bpm!!, 1e-9)
        // Ölçü numarası ve söz hecesi işaret değildir
        assertTrue(TempoIsaretOkuyucu.ayristir(listOf(k("12", 5), k("la", 100), k("2033", 300)), 10.0).isEmpty())
        // Aralık dışı sayı
        assertTrue(TempoIsaretOkuyucu.ayristir(listOf(k("=", 5, w = 8), k("400", 20)), 10.0).isEmpty())
    }

    @Test
    fun bitisikSayiYalnizBayrakla() {
        val l = listOf(k("1374", 40, w = 40), k("oN", 300))
        assertTrue(TempoIsaretOkuyucu.ayristir(l, 10.0).isEmpty())
        try {
            TempoIsaretOkuyucu.bitisikSayi = true
            assertEquals(74.0, TempoIsaretOkuyucu.ayristir(l, 10.0).single().first.bpm!!, 1e-9)
            // Ölçü numarası (önek yok) sayılı işaret değildir
            assertTrue(TempoIsaretOkuyucu.ayristir(listOf(k("45", 40)), 10.0).isEmpty())
        } finally { TempoIsaretOkuyucu.bitisikSayi = false }
    }

    @Test
    fun ritVeATempo() {
        val r = TempoIsaretOkuyucu.ayristir(listOf(k("rit.", 40, w = 30), k("a", 400, w = 8), k("tempo", 412, w = 50)), 10.0).map { it.first.tur }
        assertEquals(listOf(Tur.YAVASLAMA, Tur.DONUS), r)
    }

    @Test
    fun uygulaTempoHaritasi() {
        // 4 ölçü 4/4, 90 bpm; 3. ölçüde ♩ = 60
        val spq = 60.0 / 90
        val olculer = (0 until 4).map { Measure(it + 1, "${it + 1}", it * 4 * spq, (it + 1) * 4 * spq, List(4) { b -> (it * 4 + b) * spq }, 4.0) }
        val notalar = (0 until 16).map { Note(60, it * spq, spq, it / 4 + 1, chordGroup = it) }
        val s = Score("t", null, listOf(VoiceLine("v", "S", "Soprano", notalar)), olculer, 90.0)
        val u = TempoIsaretOkuyucu.uygula(s, listOf(TempoIsaretOkuyucu.Isaret(Tur.SAYILI, 1, 120.0, "♩ = 120"), TempoIsaretOkuyucu.Isaret(Tur.SAYILI, 3, 60.0, "♩ = 60")))
        assertEquals(120.0, u.tempoBpm, 1e-9)
        assertEquals(2.0, u.measures[1].endSec - u.measures[1].startSec, 1e-9)
        assertEquals(4.0, u.measures[2].endSec - u.measures[2].startSec, 1e-9)
        assertEquals(u.measures[2].startSec, u.lines[0].notes[8].startSec, 1e-9)
        // Notaların sırası ve perdesi değişmez (yalnız zamanlama)
        assertEquals(s.lines[0].notes.map { it.midi to it.measureIndex }, u.lines[0].notes.map { it.midi to it.measureIndex })
        // İşaret yoksa eser aynı
        assertEquals(s, TempoIsaretOkuyucu.uygula(s, emptyList()))
    }

    @Test
    fun turkceHeceKalibi() {
        for (h in listOf("a", "la", "ar", "kır", "türk", "ört", "gön")) assertTrue(h, SozOkuyucu.turkceKalip(h))
        for (h in listOf("schön", "freu", "ll", "", "str")) assertFalse(h, SozOkuyucu.turkceKalip(h))
    }
}
