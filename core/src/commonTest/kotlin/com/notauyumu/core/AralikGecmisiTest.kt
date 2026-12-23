package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** V12: aralık geçmişi, sıralama ve saklama. */
class AralikGecmisiTest {
    private var g = 0
    private fun ar(a: Int, b: Int) = ZorAraliklar.Aralik(Note(a, 0.0, 0.5, 1, chordGroup = g++), Note(b, 0.5, 0.5, 1, chordGroup = g++))

    @Test fun zorlanilanOnceDenenmemisOrtadaKolaySonda() {
        val liste = listOf(ar(48, 60), ar(50, 57), ar(52, 45))
        val h = AralikGecmisi()
        repeat(3) { h.ekle(48, 60, true) }          // kolay: 1/5
        h.ekle(52, 45, false); h.ekle(52, 45, false) // zor: 3/4
        assertEquals(listOf(52 to 45, 50 to 57, 48 to 60), h.sirala(liste).map { it.ilk.midi to it.ikinci.midi })
    }

    @Test fun esitZorluktaSiraKorunur() {
        val liste = listOf(ar(48, 60), ar(50, 57), ar(52, 45))
        assertEquals(liste, AralikGecmisi().sirala(liste))
    }

    @Test fun yazOkuGidisDonus() {
        val h = AralikGecmisi()
        h.ekle(48, 60, true); h.ekle(48, 60, false); h.ekle(43, 55, false)
        val geri = AralikGecmisi.oku(h.yaz())
        assertEquals(2, geri.deneme(48, 60)); assertEquals(1, geri.bulunan(48, 60))
        assertEquals(1, geri.deneme(43, 55)); assertEquals(0, geri.bulunan(43, 55))
        assertEquals(h.yaz(), geri.yaz())
    }

    @Test fun bozukMetinGuvenli() {
        val h = AralikGecmisi.oku("x;48>60:2:9;1>2>3:1:1;200>1:1:1;50>57:-1:0;;43>55:999:5")
        assertEquals(2, h.deneme(48, 60)); assertEquals(2, h.bulunan(48, 60)) // bulunan denemeyi aşmaz
        assertEquals(0, h.deneme(50, 57))
        assertEquals(AralikGecmisi.EN_COK, h.deneme(43, 55))
        assertEquals("", AralikGecmisi.oku(null).yaz())
    }

    @Test fun sayacSinirli() {
        val h = AralikGecmisi()
        repeat(80) { h.ekle(48, 60, it % 2 == 0) }
        assertEquals(AralikGecmisi.EN_COK, h.deneme(48, 60))
    }
}
