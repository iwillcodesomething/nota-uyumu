package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V9: partideki zor aralıkların seçimi. */
class ZorAraliklarTest {
    private var g = 0
    private fun n(midi: Int, bas: Double, sure: Double = 0.5) = Note(midi, bas, sure, 1, chordGroup = g++)
    private fun parti(vararg x: Note) = VoiceLine("p", "Bas", "Bas", x.toList())

    @Test fun buyukSicramalarBuyuktenKucugeSiralanir() {
        val p = parti(n(48, 0.0), n(50, 0.5), n(57, 1.0), n(52, 1.5), n(64, 2.0), n(60, 2.5))
        val a = ZorAraliklar.bul(p)
        assertEquals(listOf(12, 7, -5), a.map { it.yarimSes })
        assertEquals(52, a.first().ilk.midi)
    }

    @Test fun kucukAralikVeUzunSusSayilmaz() {
        val p = parti(n(48, 0.0), n(52, 0.5), n(60, 2.0)) // 4 yarım ses; 52 → 60 arasında 1 sn sus
        assertTrue(ZorAraliklar.bul(p).isEmpty())
    }

    @Test fun ayniCiftBirKezSayilir() {
        val p = parti(n(48, 0.0), n(55, 0.5), n(48, 1.0), n(55, 1.5))
        val a = ZorAraliklar.bul(p)
        assertEquals(listOf(7, -7), a.map { it.yarimSes })
    }

    @Test fun enFazlaSiniri() {
        val notes = (0 until 20).map { n(if (it % 2 == 0) 48 + it else 60 + it, it * 0.5) }.toTypedArray()
        assertEquals(3, ZorAraliklar.bul(parti(*notes), enFazla = 3).size)
    }

    @Test fun akordaEnTizNota() {
        val a = Note(48, 0.0, 0.5, 1, chordGroup = 100); val b = Note(55, 0.0, 0.5, 1, chordGroup = 100)
        val c = Note(43, 0.5, 0.5, 1, chordGroup = 101)
        val r = ZorAraliklar.bul(parti(a, b, c))
        assertEquals(listOf(-12), r.map { it.yarimSes })
    }

    @Test fun sesIsinmasindaArpejAraliklari() {
        val l = SesIsinmasi.eser("x").lines.first { it.partName == "Bas" }
        val r = ZorAraliklar.bul(l)
        assertTrue(r.isNotEmpty())
        assertTrue(r.all { kotlin.math.abs(it.yarimSes) >= 5 })
    }
}
