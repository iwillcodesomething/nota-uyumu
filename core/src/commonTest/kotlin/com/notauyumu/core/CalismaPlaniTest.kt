package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalismaPlaniTest {
    /** Her deneme: ölçü sırası -> puan; yazılmayan ölçüler 0.95. 8 ölçülük eser. */
    private fun deneme(t: Long, vararg zayif: Pair<Int, Double>): Deneme {
        val m = zayif.toMap()
        return Deneme(t, 0.8, (1..8).map { OlcuPuani(it, "$it", m[it] ?: 0.95) })
    }

    @Test
    fun ikiDenemeYetmez() {
        assertNull(CalismaPlani.oner(listOf(deneme(1, 3 to 0.4), deneme(2, 3 to 0.4)), 100))
    }

    @Test
    fun tekSeferlikHataKaliciSayilmaz() {
        // 3. ölçü yalnız son denemede düştü: tek oturum zor yeri, kalıcı değil
        val g = listOf(deneme(1), deneme(2), deneme(3), deneme(4, 3 to 0.5))
        assertNull(CalismaPlani.oner(g, 100))
    }

    @Test
    fun israrliZayifOlculerDonguyeToplanir() {
        val g = listOf(
            deneme(1, 5 to 0.5, 6 to 0.6),
            deneme(2, 5 to 0.55, 6 to 0.7),
            deneme(3, 5 to 0.6),
            deneme(4, 5 to 0.5, 6 to 0.65),
        )
        val p = assertNotNull(CalismaPlani.oner(g, 100))
        assertEquals(1, p.yerler.size)
        val y = p.yerler.single()
        assertEquals(5, y.ilk); assertEquals(6, y.son)
        assertEquals(4, y.zayifDeneme); assertEquals(4, y.denemeSayisi)
        assertEquals(85, p.tempoYuzde, "ortalama 0,63 (6. ölçünün iyi denemesi de sayılır): %85")
    }

    @Test
    fun sonDenemedeGecenOlcuKaliciDegil() {
        // 2. ölçü üç denemede zayıftı ama son denemede geçti: plan onu çalıştırmaz
        val g = listOf(deneme(1, 2 to 0.5), deneme(2, 2 to 0.5), deneme(3, 2 to 0.5), deneme(4))
        val p = CalismaPlani.oner(g, 100)
        assertTrue(p == null || p.yerler.none { 2 in it.ilk..it.son })
    }

    @Test
    fun ortaZayiflikta85Tempo() {
        val g = listOf(deneme(1, 7 to 0.7), deneme(2, 7 to 0.72), deneme(3, 7 to 0.7))
        val p = assertNotNull(CalismaPlani.oner(g, 80))
        assertEquals(7, p.yerler.single().ilk)
        assertEquals(70, p.tempoYuzde, "80 × 0,85 = 68 → 70")
    }

    @Test
    fun tempoEnAz40VeHizlandirmaz() {
        val g = listOf(deneme(1, 1 to 0.3), deneme(2, 1 to 0.3), deneme(3, 1 to 0.3))
        assertEquals(40, CalismaPlani.oner(g, 45)!!.tempoYuzde)
        val g2 = listOf(deneme(1, 1 to 0.8), deneme(2, 1 to 0.8), deneme(3, 1 to 0.8))
        assertNull(CalismaPlani.oner(g2, 100)!!.tempoYuzde, "0,75 üstü zayıflıkta tempo değişmez")
    }

    @Test
    fun donguEnFazlaDortOlcuVeIkiYer() {
        val z = arrayOf(1 to 0.5, 2 to 0.5, 3 to 0.5, 4 to 0.5, 5 to 0.5, 7 to 0.8)
        val g = listOf(deneme(1, *z), deneme(2, *z), deneme(3, *z))
        val p = assertNotNull(CalismaPlani.oner(g, 100))
        assertEquals(2, p.yerler.size)
        assertEquals(1..4, p.yerler[0].ilk..p.yerler[0].son)
        assertEquals(5..5, p.yerler[1].ilk..p.yerler[1].son)
        assertTrue(p.yerler.none { it.ilk == 7 }, "en fazla iki yer, en düşük ortalama önce")
    }

    @Test
    fun oturanOlcuBulunur() {
        val g = listOf(deneme(1, 4 to 0.5), deneme(2, 4 to 0.6), deneme(3, 4 to 0.9), deneme(4, 4 to 0.92))
        val p = assertNotNull(CalismaPlani.oner(g, 100))
        assertTrue(p.yerler.isEmpty())
        val o = assertNotNull(p.oturan)
        assertEquals(4, o.sira)
        assertEquals(0.55, o.once, 1e-9); assertEquals(0.91, o.simdi, 1e-9)
    }

    @Test
    fun pencereSonBesDeneme() {
        // Eski denemelerdeki zayıflık pencereden çıkınca sayılmaz
        val g = listOf(deneme(1, 3 to 0.4), deneme(2, 3 to 0.4), deneme(3, 3 to 0.4)) + (4L..8L).map { deneme(it) }
        assertNull(CalismaPlani.oner(g, 100))
    }

    private fun temiz(t: Long, tempo: Int?, ilk: Int = 1, son: Int = 8) = Deneme(t, 0.95, (ilk..son).map { OlcuPuani(it, "$it", 0.92) }, tempo)

    @Test
    fun yavasTempodaIkiTemizDenemeBasamakOnerir() {
        val g = listOf(deneme(1, 3 to 0.5), temiz(2, 70, 3, 4), temiz(3, 70, 3, 4))
        val p = assertNotNull(CalismaPlani.oner(g, 70))
        assertEquals(80, p.hizlandir)
        assertEquals(3..4, p.hizlandirAralik)
    }

    @Test
    fun basamakIcinTempoBilgisiVeAyniTempoGerekir() {
        assertNull(CalismaPlani.oner(listOf(temiz(1, null), temiz(2, null), temiz(3, null)), 70), "tempo bilinmiyor")
        assertNull(CalismaPlani.oner(listOf(temiz(1, 70), temiz(2, 60), temiz(3, 70)), 70)?.hizlandir, "son iki deneme farklı tempoda")
        assertNull(CalismaPlani.oner(listOf(temiz(1, 70), temiz(2, 70), temiz(3, 70)), 80)?.hizlandir, "şimdiki tempo değişmiş")
        assertNull(CalismaPlani.oner(listOf(temiz(1, 100), temiz(2, 100), temiz(3, 100)), 100), "zaten %100")
        assertEquals(100, CalismaPlani.oner(listOf(temiz(1, 95), temiz(2, 95), temiz(3, 95)), 95)!!.hizlandir)
        assertNull(CalismaPlani.oner(listOf(temiz(1, 70), temiz(2, 70, 1, 4), temiz(3, 70, 5, 8)), 70)?.hizlandir, "farklı aralık")
    }

    @Test
    fun zayifOlcuVarkenBasamakYok() {
        val g = listOf(deneme(1), Deneme(2, 0.8, (1..8).map { OlcuPuani(it, "$it", if (it == 2) 0.8 else 0.95) }, 70), temiz(3, 70))
        assertNull(CalismaPlani.oner(g, 70)?.hizlandir)
    }

    @Test
    fun cokZayifDongudeOnceDinleOnerilir() {
        // K-105: ortalama 0,6'nın altı -> önce dinle; 0,7 civarı -> yalnız tempo önerisi
        val g = listOf(deneme(1, 1 to 0.3, 7 to 0.7), deneme(2, 1 to 0.4, 7 to 0.72), deneme(3, 1 to 0.35, 7 to 0.7))
        val p = assertNotNull(CalismaPlani.oner(g, 100))
        val bir = p.yerler.first { it.ilk == 1 }; val yedi = p.yerler.first { it.ilk == 7 }
        assertTrue(bir.onceDinle, "ortalama 0,35")
        assertTrue(!yedi.onceDinle, "ortalama 0,71")
    }
}
