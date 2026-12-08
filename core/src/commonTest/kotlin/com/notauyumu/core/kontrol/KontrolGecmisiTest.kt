package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KontrolGecmisiTest {
    private fun nota(i: Int, olcu: Int, d: NotaDurumu) = KontrolNotasi(i, olcu, 60, 0.0, 0.5, d, griNeden = if (d == NotaDurumu.DEGERLENDIRILEMEDI) GriNeden.GURULTU else null)
    private fun hata(bas: Int, son: Int = bas) = KontrolHatasi(HataTuru.PERDE, bas, son, listOf(0), -1, 100.0, null, 0.0, 1.0)

    private fun sonuc(eser: String = "e", parti: String = "A", notalar: List<KontrolNotasi>, hatalar: List<KontrolHatasi> = emptyList(), yer: YerSonucu = YerSonucu.Bulundu(1, 8, 0.0), eslik: Boolean = false) =
        KontrolSonucu(eser, parti, KaynakTuru.NOTA, yer, notalar, hatalar, null, eslik)

    private val ornek = sonuc(
        notalar = listOf(nota(0, 1, NotaDurumu.DOGRU), nota(1, 2, NotaDurumu.DOGRU), nota(2, 3, NotaDurumu.HATALI), nota(3, 4, NotaDurumu.HATALI),
            nota(4, 5, NotaDurumu.DEGERLENDIRILEMEDI), nota(5, 7, NotaDurumu.HATALI), nota(6, 8, NotaDurumu.DOGRU)),
        hatalar = listOf(hata(3, 4), hata(7)),
    )

    @Test fun bolumGriyiHataSaymazVeAyriVerir() {
        val o = KontrolGecmisi.bolum(ornek, 1..8)!!
        assertEquals(3, o.dogru); assertEquals(3, o.hatali); assertEquals(1, o.gri)
        assertEquals(0.5, o.dogruOrani!!, 1e-9)
        assertEquals(1.0 / 7, o.degerlendirilemeyenOrani, 1e-9)
        val yalnizGri = KontrolGecmisi.bolum(ornek, 5..6)!!
        assertNull(yalnizGri.dogruOrani, "yalnız gri: puan yok")
        assertEquals(1.0, yalnizGri.degerlendirilemeyenOrani, 1e-9)
    }

    @Test fun kapsamayanBolumNull() {
        assertNull(KontrolGecmisi.bolum(ornek, 20..25))
    }

    @Test fun eslikNedeniyleGuvenilmezsePuanYok() {
        val o = KontrolGecmisi.bolum(sonuc(notalar = ornek.notalar, eslik = true), 1..8)!!
        assertNull(o.dogruOrani)
        assertEquals(1.0, o.degerlendirilemeyenOrani, 1e-9)
        assertTrue(KontrolGecmisi.hataliAraliklar(sonuc(notalar = ornek.notalar, hatalar = ornek.hatalar, eslik = true)).isEmpty())
    }

    @Test fun hataliAraliklarBitisikOlculeriBirlestirir() {
        assertEquals(listOf(3..4, 7..7), KontrolGecmisi.hataliAraliklar(ornek))
        assertEquals(3..4, KontrolGecmisi.enHataliAralik(ornek))
        assertNull(KontrolGecmisi.enHataliAralik(sonuc(notalar = listOf(nota(0, 1, NotaDurumu.DOGRU)))))
    }

    @Test fun secimAraligi() {
        assertEquals(3..9, KontrolGecmisi.secimAraligi(listOf(9, 3, 4)))
        assertNull(KontrolGecmisi.secimAraligi(emptyList()))
    }

    @Test fun noktalarVeBolumIlerlemesiEserVePartiyeGore() {
        val a = GecmisKaydi("a", 100, ornek)
        val b = GecmisKaydi("b", 300, sonuc(notalar = listOf(nota(0, 3, NotaDurumu.DOGRU), nota(1, 4, NotaDurumu.DOGRU), nota(2, 5, NotaDurumu.HATALI)), yer = YerSonucu.Bulundu(3, 5, 0.0)))
        val baska = GecmisKaydi("c", 200, sonuc(parti = "B", notalar = ornek.notalar))
        val bulunamadi = GecmisKaydi("d", 400, sonuc(notalar = emptyList(), yer = YerSonucu.Bulunamadi("x")))
        val tum = listOf(b, baska, a, bulunamadi)
        assertEquals(listOf("a", "c", "b"), KontrolGecmisi.noktalar(tum, "e").map { it.id })
        assertEquals(listOf("a", "b"), KontrolGecmisi.noktalar(tum, "e", "A").map { it.id })
        val ilerleme = KontrolGecmisi.bolumIlerlemesi(tum, "e", "A", 3..4)
        assertEquals(listOf("a", "b"), ilerleme.map { it.id })
        assertEquals(0.0, ilerleme[0].olcu.dogruOrani!!, 1e-9)
        assertEquals(1.0, ilerleme[1].olcu.dogruOrani!!, 1e-9)
    }
}
