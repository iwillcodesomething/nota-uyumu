package com.notauyumu.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V11: akorda notanı duy, akorun seçimi ve çalınacak ses. */
class AkordaNotaTest {
    private var g = 0
    private fun n(midi: Int, bas: Double, sure: Double, olcu: Int = 1) = Note(midi, bas, sure, olcu, chordGroup = g++)
    private val olculer = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0, 0.5, 1.0, 1.5), 4.0), Measure(2, "2", 2.0, 4.0, listOf(2.0, 2.5, 3.0, 3.5), 4.0))
    private val eser = Score("x", null, listOf(
        VoiceLine("s", "Soprano", "Soprano", listOf(n(72, 0.0, 1.0), n(74, 1.0, 1.0), n(76, 2.0, 2.0, 2))),
        VoiceLine("a", "Alto", "Alto", listOf(n(67, 0.0, 0.5), n(65, 0.5, 1.5), n(67, 2.0, 2.0, 2))),
        VoiceLine("b", "Bas", "Bas", listOf(n(48, 0.0, 0.5), n(50, 0.5, 0.5), n(43, 1.0, 1.0), n(48, 2.0, 2.0, 2))),
        VoiceLine("p", "Piyano", VoiceLine.ACCOMPANIMENT, listOf(n(36, 0.0, 4.0))),
    ), olculer, 120.0)

    @Test fun enUzunNotaVeOAndakiAkor() {
        val a = assertNotNull(AkordaNota.bul(eser, "b", 1))
        assertEquals(43, a.kendi.midi) // 1,0 sn: en uzun
        assertEquals(listOf(65, 74), a.digerleri) // ortası 1,5 sn: Alto 65, Soprano 74; piyano yok
    }

    @Test fun esitSuredeIlki() {
        val a = assertNotNull(AkordaNota.bul(eser, "s", 1))
        assertEquals(72, a.kendi.midi)
    }

    @Test fun notaYoksaYaDaTekPartiysaNull() {
        assertNull(AkordaNota.bul(eser, "s", 3))
        val tek = eser.copy(lines = eser.lines.take(1))
        assertNull(AkordaNota.bul(tek, "s", 1))
        assertEquals(1, AkordaNota.ilkAkorOlcusu(eser, "a"))
        assertNull(AkordaNota.ilkAkorOlcusu(tek, "s"))
    }

    @Test fun sesSirasiVeSinir() {
        val a = assertNotNull(AkordaNota.bul(eser, "a", 2))
        val hiz = 22050
        val s = AkordaNota.ses(a, hiz)
        assertEquals((2.0 * hiz).toInt() * 2 + (0.4 * hiz).toInt() * 2 + (1.5 * hiz).toInt(), s.size)
        assertTrue(s.maxOf { abs(it) } <= 0.8f + 1e-6f)
        assertTrue(s.maxOf { abs(it) } > 0.2f)
        // sus aralığı sessiz
        val susBas = (2.0 * hiz).toInt()
        assertTrue((susBas + 100 until susBas + (0.4 * hiz).toInt() - 100).all { s[it] == 0f })
    }
}
