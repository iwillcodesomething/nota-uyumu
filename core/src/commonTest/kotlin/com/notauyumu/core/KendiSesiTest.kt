package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V10: söyleyişini dinle, çalınacak sesin hazırlanması. */
class KendiSesiTest {
    private val sr = 22050
    private fun ton(sn: Double, genlik: Double) = ShortArray((sn * sr).toInt()) { (genlik * sin(2 * PI * 220.0 * it / sr) * 32767).toInt().toShort() }
    private fun sus(sn: Double) = ShortArray((sn * sr).toInt())

    @Test fun sessizlikKirpilirPayKalir() {
        val x = sus(2.0) + ton(1.0, 0.5) + sus(3.0)
        val y = assertNotNull(KendiSesi.hazirla(x, sr))
        assertEquals(1.0 + 2 * KendiSesi.KENAR_SN, y.size.toDouble() / sr, 0.01)
    }

    @Test fun kisikKayitYukseltilirSinirli() {
        val y = assertNotNull(KendiSesi.hazirla(ton(1.0, 0.02), sr))
        val tepe = y.maxOf { abs(it) }
        assertEquals(0.02f * KendiSesi.EN_COK_KAZANC, tepe, 0.01f)
        val z = assertNotNull(KendiSesi.hazirla(ton(1.0, 0.2), sr))
        assertEquals(KendiSesi.HEDEF_TEPE, z.maxOf { abs(it) }, 0.01f)
    }

    @Test fun gurKayitKisilmaz() {
        val y = assertNotNull(KendiSesi.hazirla(ton(1.0, 0.9), sr))
        assertTrue(y.maxOf { abs(it) } >= 0.89f)
    }

    @Test fun sesYoksaNull() {
        assertNull(KendiSesi.hazirla(sus(2.0), sr))
        assertNull(KendiSesi.hazirla(ton(0.1, 0.5), sr))
    }
}
