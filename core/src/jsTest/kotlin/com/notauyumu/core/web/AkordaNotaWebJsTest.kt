package com.notauyumu.core.web

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V14: web'in "Akorda notanı duy" köprüsü (ses ısınmasında dört parti birlikte söylüyor, ilk ölçü akorlu). */
class AkordaNotaWebJsTest {
    private val nota = sesIsinmasiNotasi("Isinma")

    @Test
    fun ilkAkorluOlcuBulunurVeSesUretilir() {
        val olcu = ilkAkorOlcusu(nota, "bas", 1)
        assertEquals(1, olcu)
        val ses = akordaNotaSesi(nota, "bas", olcu, 22050)
        assertTrue(ses.size > 22050 * 4, "akor + vurgulu akor + tek nota en az 4 sn")
        assertTrue(ses.all { it in -0.81f..0.81f }, "tepe ≤ 0,8")
    }

    @Test
    fun olmayanPartideAkorYok() {
        assertEquals(0, ilkAkorOlcusu(nota, "yok", 1))
        assertEquals(0, akordaNotaSesi(nota, "yok", 1, 22050).size)
    }
}
