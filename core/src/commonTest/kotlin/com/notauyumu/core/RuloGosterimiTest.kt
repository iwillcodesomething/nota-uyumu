package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Görev 7 §5.2: rulo ölçeği ve gösterim perde çizgisi (puanlamaya dokunmaz). */
class RuloGosterimiTest {
    @Test
    fun aralikPartininIkiYarimSesFazlasi() {
        assertEquals(53..69, RuloGosterimi.aralik(55, 67))
        assertEquals(55..67, RuloGosterimi.aralik(null, null))
        val line = VoiceLine("b", "Bas", "Bas", listOf(Note(48, 0.0, 1.0, 1, chordGroup = 0), Note(60, 1.0, 1.0, 1, chordGroup = 1)))
        assertEquals(46..62, RuloGosterimi.aralik(line))
    }

    @Test
    fun tekAykiriOrnekOrtancaylaSilinir() {
        val c = PerdeCizgisi()
        var son: CizgiNoktasi? = null
        for (i in 0 until 20) {
            val t = i * 0.01
            val m = if (i == 10) 72.0 else 60.0 // tek karelik oktav sıçraması
            son = c.ekle(t, m, 1)
            assertTrue(abs(son.midi!! - 60.0) < 0.01, "t=$t: ${son.midi}")
        }
        assertFalse(son!!.kopuk)
    }

    @Test
    fun vibratoYumusatilirAmaOrtalamaKorunur() {
        val c = PerdeCizgisi()
        var ham = 0.0; var cizgi = 0.0; var toplam = 0.0; var n = 0
        var onceki: Double? = null
        for (i in 0 until 300) {
            val t = i * 0.01
            val m = 60.0 + 0.5 * sin(2 * kotlin.math.PI * 6 * t) + (if (i % 2 == 0) 0.15 else -0.15)
            val p = c.ekle(t, m, 1)
            if (onceki != null && i > 20) { ham += abs(m - 60.0); cizgi += abs(p.midi!! - 60.0); toplam += p.midi!!; n++ }
            onceki = p.midi
        }
        assertTrue(cizgi < ham, "yumuşatılmış sapma $cizgi < ham $ham")
        assertTrue(abs(toplam / n - 60.0) < 0.05)
    }

    @Test
    fun sesYokkenCizgiKesilir() {
        val c = PerdeCizgisi()
        c.ekle(0.00, 60.0, 1); c.ekle(0.01, 60.0, 1)
        val bos = c.ekle(0.02, null, 1)
        assertNull(bos.midi); assertTrue(bos.kopuk)
        val sonra = c.ekle(0.03, 60.2, 1)
        assertTrue(sonra.kopuk, "sessizlikten sonraki ilk nokta öncekine bağlanmaz")
        assertEquals(60.2, sonra.midi!!, 1e-9)
        assertFalse(c.ekle(0.04, 60.2, 1).kopuk)
        // Uzun ölçüm boşluğu da keser
        assertTrue(c.ekle(0.20, 60.2, 1).kopuk)
    }

    @Test
    fun notaDegisinceDikeyBaglantiYok() {
        val c = PerdeCizgisi()
        for (i in 0 until 10) c.ekle(i * 0.01, 60.0, 1)
        val gecis = c.ekle(0.10, 64.0, 2)
        assertTrue(gecis.kopuk)
        assertEquals(64.0, gecis.midi!!, 1e-9, "yeni notada eski perdeden yumuşatma taşınmaz")
    }
}
