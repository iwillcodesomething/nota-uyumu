package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TempoOlcumTest {
    private fun eser(etiketler: List<String>, sureler: List<Double> = etiketler.map { 2.0 }): Score {
        var t = 0.0
        val m = etiketler.mapIndexed { i, l -> val s = t; t += sureler[i]; Measure(i + 1, l, s, t, emptyList(), 4.0) }
        return Score("deneme", null, emptyList(), m, 120.0)
    }

    @Test
    fun bolumlerFormSicramasiniAsmaz() {
        // Açılmış form: 1..10, sonra D.S. ile 3..12 (etiket 10'dan 3'e geri döner)
        val et = (1..10).map { "$it" } + (3..12).map { "$it" }
        val sure = et.indices.map { if (it == 15) 5.0 else 2.0 } // 15. sırada fermata (etiket 8)
        val e = eser(et, sure)
        val b = TempoOlcum.bolumSec(e)
        assertTrue(b.isNotEmpty())
        for ((_, r) in b) {
            val ilk = e.measures[r.first].label.toInt(); val son = e.measures[r.last].label.toInt()
            assertTrue("ters ya da sıçramalı aralık: ${TempoOlcum.etiket(e, r)}", son - ilk == r.last - r.first)
        }
    }

    @Test
    fun komsuBaskaPartideVeOktavPesteDeAranir() {
        val n = Note(64, 10.0, 0.5, 1, null, 1)
        val ayniAn = Note(64, 10.0, 0.5, 1, null, 2) // başka partide unison: aynı giriş, komşu sayılmaz
        val baska = Note(64, 10.6, 0.5, 1, null, 3)
        val oktavPes = Note(52, 9.8, 0.5, 1, null, 4)
        val ilgisiz = Note(67, 10.1, 0.5, 1, null, 5)
        assertEquals(0.2, TempoOlcum.komsuUzaklik(n, listOf(n, ayniAn, baska, oktavPes, ilgisiz)), 1e-9)
        assertEquals(0.6, TempoOlcum.komsuUzaklik(n, listOf(n, ayniAn, baska, ilgisiz)), 1e-9)
        assertEquals(99.0, TempoOlcum.komsuUzaklik(n, listOf(n, ayniAn)), 1e-9)
    }

    @Test
    fun eslestirmeSiraliVeBelirsizNullOlur() {
        val a = TempoOlcum.eslestir(listOf(
            listOf(TempoOlcum.Aday(1.0, 1.0), TempoOlcum.Aday(2.1, 0.5)),
            listOf(TempoOlcum.Aday(0.9, 3.0)), // ilk notadan önce: sıra bozulur, ya bu ya ilki
            listOf(),
            listOf(TempoOlcum.Aday(3.0, 1.0)),
        ))
        assertEquals(4, a.size)
        assertNull(a[2])
        val secilen = a.filterNotNull()
        assertEquals(secilen.sorted(), secilen)
        assertEquals(3.0, a[3]!!, 1e-9)
    }

    /** G5 T9, yöntem C: perde farkı eksiden artıya geçip artıda kalınca aday; kısa sıçrama (titreşim) aday değil. */
    @Test
    fun perdeGecisiLegatoBaslangiciVerir() {
        // 100 kare/sn; 0,50 sn'de kalıcı geçiş, 0,20 sn'de 2 karelik kısa artı
        val fark = DoubleArray(100) { f -> if (f in 20..21) 0.5 else if (f >= 50) 1.0 + (f - 50) * 0.01 else -1.0 }
        val c = TempoOlcum.perdeGecisleri(fark, 100.0, 0.0, sure = 0.06)
        assertEquals(1, c.size)
        assertEquals(0.495, c[0].t, 0.006)
        assertTrue(c[0].guc > 1.5)
    }

    /** G5 T9: iki yöntemin 30 ms içinde uyuştuğu an kabul; yalnız bir yöntemin gördüğü an kabul değil. */
    @Test
    fun ucYontemdenIkisiUyusmali() {
        val a = listOf(1.00, 2.00)
        val b = listOf(TempoOlcum.Aday(1.02, 1.0), TempoOlcum.Aday(3.00, 1.0))
        val c = listOf(TempoOlcum.Aday(2.01, 2.0), TempoOlcum.Aday(3.02, 1.0), TempoOlcum.Aday(4.0, 3.0))
        val u = TempoOlcum.uzlas(a, b, c)
        assertEquals(listOf(1.00, 2.00, 3.02), u.map { it.t })
        assertEquals(2.0, u[1].guc, 1e-9) // A+C: C'nin gücü
    }

    @Test
    fun istatistikKirpmadanVeKacirmaylaHesaplanir() {
        val h = List(95) { 20.0 } + List(5) { 900.0 }
        val s = TempoOlcum.istatistik(h)
        assertEquals(100, s["n"])
        assertEquals(0.05, s["kacirma"] as Double, 1e-9)
        assertEquals(900.0, TempoOlcum.yuzde(h, 0.99), 1e-9) // 500 ile kırpılmaz
        assertEquals("tuttu", TempoOlcum.karar(s["medyanGA"] as List<Double>, 60.0))
        assertFalse(TempoOlcum.karar(listOf(40.0, 80.0), 60.0) == "tuttu")
        assertEquals("tutmadı", TempoOlcum.karar(listOf(70.0, 80.0), 60.0))
    }
}
