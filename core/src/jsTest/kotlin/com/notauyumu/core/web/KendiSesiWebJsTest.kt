package com.notauyumu.core.web

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V15: web'in "Söyleyişini dinle" köprüsü (Float32 kayıt → sessizliği atılmış, yükseltilmiş ses). */
class KendiSesiWebJsTest {
    private val hiz = 22050

    @Test
    fun sessizlikAtilirKisikSesYukseltilir() {
        // 1 sn sessizlik + 1 sn kısık 220 Hz (tepe 0,1) + 1 sn sessizlik
        val veri = FloatArray(hiz * 3) { i -> if (i in hiz until 2 * hiz) (0.1 * sin(2 * PI * 220 * i / hiz)).toFloat() else 0f }
        val s = kendiSesiHazirla(veri, hiz)
        assertTrue(s.size in (hiz * 1.3).toInt()..(hiz * 1.5).toInt(), "1 sn ses + iki yanda 0,2 sn pay: ${s.size}")
        val tepe = s.maxOf { abs(it) }
        assertTrue(tepe in 0.65f..0.72f, "tepe 0,7'ye yükseltilir: $tepe")
    }

    @Test
    fun sessizKayittaSesYok() {
        assertEquals(0, kendiSesiHazirla(FloatArray(hiz * 2), hiz).size)
        assertEquals(0, kendiSesiHazirla(FloatArray(100), hiz).size)
    }
}
