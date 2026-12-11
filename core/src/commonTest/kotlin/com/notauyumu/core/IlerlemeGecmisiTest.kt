package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Görev 7 §6.1: son 10 deneme, JSON gidiş-dönüş, geçen haftaya göre en çok gelişen ölçü. */
class IlerlemeGecmisiTest {
    private val gun = 24L * 3600 * 1000
    private fun d(t: Long, g: Double, vararg o: Pair<Int, Double>) = Deneme(t, g, o.map { OlcuPuani(it.first, "${it.first}", it.second) })

    @Test
    fun enFazlaOnDenemeTutulurEnEskiDuser() {
        var l = emptyList<Deneme>()
        for (i in 1..13) l = IlerlemeGecmisi.ekle(l, d(i * 1000L, i / 20.0))
        assertEquals(10, l.size)
        assertEquals(4000L, l.first().zamanMs)
        assertEquals(13000L, l.last().zamanMs)
    }

    @Test
    fun jsonGidisDonus() {
        val hepsi = mapOf(
            IlerlemeGecmisi.anahtar("eser/1", "S") to listOf(d(1_733_000_000_000L, 0.813, 1 to 0.9, 2 to 0.5)),
            "e|B" to listOf(Deneme(5L, 0.5, listOf(OlcuPuani(3, "3a", 0.25)))),
        )
        val geri = IlerlemeGecmisi.oku(IlerlemeGecmisi.yaz(hepsi))
        assertEquals(hepsi, geri)
        assertTrue(IlerlemeGecmisi.gecerli(IlerlemeGecmisi.yaz(hepsi)))
    }

    @Test
    fun bozukMetinCokmezOkunabileniDoner() {
        assertEquals(emptyMap(), IlerlemeGecmisi.oku("{bozuk"))
        assertEquals(emptyMap(), IlerlemeGecmisi.oku(null))
        val yarim = """{"a|S":[{"t":1,"g":0.5,"o":[[1,"1",0.5]]},{"t":"x"}],"b|A":3}"""
        assertEquals(1, IlerlemeGecmisi.oku(yarim)["a|S"]!!.size)
        assertFalse(IlerlemeGecmisi.gecerli(yarim))
        assertFalse(IlerlemeGecmisi.gecerli("{bozuk"))
    }

    @Test
    fun gecenHaftayaGoreEnCokGelisenOlcu() {
        val simdi = 100 * gun
        val l = listOf(
            d(simdi - 10 * gun, 0.6, 1 to 0.9, 2 to 0.4, 3 to 0.5),
            d(simdi - 9 * gun, 0.6, 1 to 0.9, 2 to 0.5, 3 to 0.5),
            d(simdi - 2 * gun, 0.8, 1 to 0.9, 2 to 0.85, 3 to 0.6),
            d(simdi - 1 * gun, 0.8, 1 to 0.92, 2 to 0.95, 3 to 0.6),
        )
        val g = IlerlemeGecmisi.enCokGelisen(l, simdi)!!
        assertEquals(2, g.sira)
        assertEquals(0.45, g.once, 1e-9)
        assertEquals(0.9, g.sonra, 1e-9)
        // Yalnız bu haftaki denemeler varsa karşılaştırma yok
        assertNull(IlerlemeGecmisi.enCokGelisen(l.takeLast(2), simdi))
        // 14 günden eski deneme "geçen hafta" sayılmaz
        assertNull(IlerlemeGecmisi.enCokGelisen(listOf(d(simdi - 20 * gun, 0.1, 1 to 0.1), l.last()), simdi))
        // Eşik altı ilerleme gösterilmez
        assertNull(IlerlemeGecmisi.enCokGelisen(listOf(d(simdi - 8 * gun, 0.5, 1 to 0.50), d(simdi - gun, 0.5, 1 to 0.53)), simdi))
    }

    @Test
    fun rapordanDeneme() {
        val r = PerformanceReport("Bas", 0.75, emptyList(), listOf(MeasureResult(1, "1", 0.5), MeasureResult(2, "2", Double.NaN)), null, 1.0)
        val dn = IlerlemeGecmisi.denemeOf(r, 42L)
        assertEquals(1, dn.olculer.size)
        assertEquals(0.75, dn.genel)
    }

    @Test
    fun tempoYuzdesiSaklanirEskiKayitNullOkunur() {
        val yeni = Deneme(5, 0.8, listOf(OlcuPuani(1, "1", 0.9)), tempo = 75)
        val metin = IlerlemeGecmisi.yaz(mapOf("e|S" to listOf(d(1, 0.5, 1 to 0.5), yeni)))
        val l = IlerlemeGecmisi.oku(metin).getValue("e|S")
        assertEquals(listOf(null, 75), l.map { it.tempo })
        assertTrue("\"p\"" in metin && metin.indexOf("\"p\"") == metin.lastIndexOf("\"p\""), "tempo yalnız bilinen denemeye yazılır")
        assertEquals(null, IlerlemeGecmisi.oku("""{"e|S":[{"t":1,"g":0.5,"o":[[1,"1",0.5]]}]}""").getValue("e|S").single().tempo)
    }
}
