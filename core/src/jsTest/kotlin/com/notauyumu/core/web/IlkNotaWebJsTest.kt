package com.notauyumu.core.web

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V16: web'in "İlk notanı bul" ve "Zor aralıkları çalış" köprüleri (karar Android ile aynı çekirdekte). */
class IlkNotaWebJsTest {
    private val nota = sesIsinmasiNotasi("Isinma")

    @Test
    fun hedefIlkNotaVeOlmayanParti() {
        assertEquals(43, ilkNotaHedefi(nota, "bas", 1))
        assertEquals(-1, ilkNotaHedefi(nota, "yok", 1))
    }

    @Test
    fun dogruSesBulunurOtuzCentPesBulunmaz() {
        val d = IlkNotaDinleyici(57, 25.0, false)
        var son = DoubleArray(0)
        for (i in 0 until 250) { son = d.ekle(i * 0.01, 57.05); if (son[4] == 1.0) break }
        assertEquals(1.0, son[4], "hedefte 2,5 sn tutan ses bulunur")
        assertTrue(d.buldun)

        val p = IlkNotaDinleyici(57, 25.0, false)
        for (i in 0 until 300) son = p.ekle(i * 0.01, 56.7)
        assertEquals(0.0, son[4], "30 cent pes bulunmaz")
        assertEquals(1.0, son[1], "yön: pes")
    }

    @Test
    fun sessizKareYonSifir() {
        val d = IlkNotaDinleyici(57, 25.0, false)
        val s = d.ekle(0.0, Double.NaN)
        assertTrue(s[0].isNaN()); assertEquals(0.0, s[1])
    }

    @Test
    fun zorAraliklarGecmiseGoreSiralanir() {
        val ilk = JSON.parse<Array<Array<Int>>>(zorAraliklarJson(nota, "bas", ""))
        assertTrue(ilk.size >= 2, "ısınmada en az iki büyük sıçrama: ${ilk.size}")
        // İkinci aralık üç kez kaçırılınca başa geçer
        var g = ""
        repeat(3) { g = aralikGecmisiEkle(g, ilk[1][0], ilk[1][1], false) }
        val sonra = JSON.parse<Array<Array<Int>>>(zorAraliklarJson(nota, "bas", g))
        assertEquals(ilk[1].toList(), sonra[0].toList())
        assertEquals(0, JSON.parse<Array<Any>>(zorAraliklarJson(nota, "yok", "")).size)
    }

    @Test
    fun tonUzunlugu() {
        assertEquals(44100 * 2, notaTonu(57, 44100, 2.0).size)
    }
}
