package com.notauyumu.core.omr

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K-095: şablonlardan kurulmuş yapay bantta "♩=NN" ve "rit." tanıma (çizim/okuma kablolaması; ölçüm değil). */
class TempoRakamTaniciTest {
    private fun bant(u: Double, parcalar: List<Pair<Int, List<TempoSablonlari.Sablon>>>, gurultu: Int = 0): GrayImage {
        val f = u / TempoSablonlari.U
        val w = (120 * u).toInt(); val h = (7 * u).toInt()
        val px = IntArray(w * h) { 235 }
        val taban = (4.5 * u).toInt()
        for ((x0, glifler) in parcalar) {
            var x = x0
            for (s in glifler) {
                val tw = (s.w * f).roundToInt().coerceAtLeast(1); val th = (s.h * f).roundToInt().coerceAtLeast(1)
                val src = GrayImage(s.w, s.h, ByteArray(s.w * s.h) { (255 - (s.m[it] * 255).roundToInt()).toByte() }).resized(tw, th)
                val yTop = taban + (s.altTaban * f).roundToInt() - th
                for (r in 0 until th) for (c in 0 until tw) {
                    val i = (yTop + r) * w + x + c
                    px[i] = minOf(px[i], src[c, r] * 235 / 255)
                }
                x += tw + (0.15 * u).roundToInt()
            }
        }
        val rnd = java.util.Random(7)
        return GrayImage(w, h, ByteArray(w * h) { (px[it] + if (gurultu > 0) (rnd.nextGaussian() * gurultu).roundToInt() else 0).coerceIn(0, 255).toByte() })
    }

    @Test
    fun sayiliVeYavaslama() {
        val S = TempoSablonlari
        for (u in listOf(12.0, 16.0, 20.0)) {
            val b = bant(u, listOf((10 * u).toInt() to listOf(S.NOTA, S.ESIT, S.R7, S.R2), (60 * u).toInt() to listOf(S.NOTA, S.ESIT, S.R1, S.R0, S.R8),
                                   (90 * u).toInt() to listOf(S.RIT)), gurultu = 8)
            val bul = TempoRakamTanici.oku(b, u, sozcuk = true)
            val sayili = bul.filter { it.tur == TempoIsaretOkuyucu.Tur.SAYILI }
            assertEquals(listOf(72.0, 108.0), sayili.map { it.bpm }, "u=$u: $bul")
            assertTrue(kotlin.math.abs(sayili[0].x - 10 * u) < 1.5 * u, "u=$u: baş ${sayili[0].x}")
            assertEquals(1, bul.count { it.tur == TempoIsaretOkuyucu.Tur.YAVASLAMA }, "u=$u: $bul")
        }
    }

    @Test
    fun olcuNumarasiSayiliDegil() {
        val S = TempoSablonlari
        // "=" olmadan rakamlar (ölçü numarası gibi) sayılı işaret değildir
        val b = bant(16.0, listOf(200 to listOf(S.R1, S.R2), 700 to listOf(S.R4, S.R5)))
        assertEquals(emptyList(), TempoRakamTanici.oku(b, 16.0).filter { it.tur == TempoIsaretOkuyucu.Tur.SAYILI })
    }
}
