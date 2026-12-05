package com.notauyumu.core.kontrol

import kotlin.math.ln
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K-075 (b) eğilim uyarısı (ön-kayıt docs/olcumler/v5-ritim-egilim-onkayit.md §2). */
class RitimEgilimTest {
    /** 4/4, ♩ = 0,5 sn, her vuruşta bir nota (ölçü 2 sn); [f] yazılı sn → kayıt sn; σ 40 ms gürültü. */
    private fun noktalar(olcu: Int, rnd: Random, sigma: Double = 0.04, f: (Double) -> Double = { it }): List<RitimEgilim.Nokta> =
        (0 until olcu * 4).map { i ->
            val w = i * 0.5
            RitimEgilim.Nokta(w, f(w) + sigma * (rnd.nextDouble() * 2 - 1) * 1.73, i, (i / 4) / 4)
        }

    @Test
    fun temizKayittaUyariYok() {
        var uyari = 0; var sinanan = 0
        repeat(40) { t ->
            val s = RitimEgilim.uyarilar(noktalar(16, Random(t)), 40.0, 1.0)
            uyari += s.uyarilar.size; sinanan += s.sinanan
        }
        assertTrue(sinanan >= 40 * 3, "sınanan $sinanan")  // 4 bloktan ilki bağlamsız
        assertTrue(uyari <= 1, "temiz kayıtta uyarı $uyari")
    }

    @Test
    fun blokBoyuncaAceleYakalanir() {
        // ölçü 9–12 (16 nota, 8 sn) boyunca hız 1 → 1,25 doğrusal, sonra eski tempo; kayma kalıcı
        val T = 16.0; val D = 8.0; val a = 0.25
        val f = { w: Double -> if (w <= T) w else T + D / a * ln(1 + a * (minOf(w - T, D)) / D) + maxOf(0.0, w - T - D) }
        val s = RitimEgilim.uyarilar(noktalar(16, Random(3), f = f), 40.0, 1.0)
        val u = s.uyarilar.single()
        assertEquals(-1, u.yon)
        assertTrue(u.d < -0.05, "d ${u.d}")
        // yankı yok: tempo dönünce sonraki blok "sürükleme" sayılmaz (bağlam uyarılı parçayı atlar)
        assertTrue(s.uyarilar.none { it.yon > 0 })
    }

    @Test
    fun surukleme() {
        val T = 8.0
        val f = { w: Double -> if (w <= T) w else T + (w - T) * 1.15 }
        val s = RitimEgilim.uyarilar(noktalar(12, Random(5), f = f), 40.0, 1.0)
        assertTrue(s.uyarilar.any { it.yon > 0 }, "uyarı ${s.uyarilar}")
        // ilk blok bağlamsız (yalnız önceki bağlam): ters yönlü "acele" yok
        assertTrue(s.uyarilar.none { it.yon < 0 }, "uyarı ${s.uyarilar}")
    }

    @Test
    fun isaretliOlcuSinirdirVeDisarida() {
        // ölçü 9–12'de rit. (yavaşlama) ama ölçüler işaretli: o noktalar listeye girmez, araya sınır girer → uyarı yok
        val T = 16.0
        val f = { w: Double -> if (w <= T) w else T + (w - T) + 0.2 * (w - T) * (w - T) / 8 }
        val tum = noktalar(12, Random(7), f = f)
        val disarida = tum.filter { it.w < T }
        val s = RitimEgilim.uyarilar(disarida, 40.0, 1.0)
        assertTrue(s.uyarilar.isEmpty())
        val s2 = RitimEgilim.uyarilar(tum, 40.0, 1.0)
        assertTrue(s2.uyarilar.any { it.yon > 0 }, "işaretsiz rit. sürükleme görünür")
    }

    @Test
    fun theilSenAykiriyaDayanikli() {
        val x = (0 until 10).map { it.toDouble() }
        val y = x.map { 2 * it }.toMutableList(); y[4] = 100.0
        assertEquals(2.0, RitimEgilim.theilSen(x, y), 1e-9)
    }
}
