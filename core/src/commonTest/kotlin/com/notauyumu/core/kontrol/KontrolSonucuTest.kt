package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KontrolSonucuTest {
    private fun ornek() = KontrolSonucu(
        eserId = "e1", parti = "Alto", kaynak = KaynakTuru.NOTA,
        yer = YerSonucu.Bulundu(9, 24, 1.5),
        notalar = listOf(
            KontrolNotasi(0, 9, 67, 1.5, 2.0, NotaDurumu.DOGRU, sapmaCent = 8.0),
            KontrolNotasi(1, 9, 69, 2.0, 2.4, NotaDurumu.HATALI, sapmaCent = -110.0),
            KontrolNotasi(2, 10, 71, null, null, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.GURULTU),
        ),
        hatalar = listOf(KontrolHatasi(HataTuru.PERDE, 9, 9, listOf(1), -1, miktarCent = -110.0, kayitBasSn = 2.0, kayitSonSn = 2.4)),
        ton = GenelTon(-15.0, 2.0),
    )

    @Test fun jsonGidisDonus() {
        val s = ornek()
        assertEquals(s, KontrolSonucu.json(s.json()))
        val b = s.copy(yer = YerSonucu.Bulunamadi("kayıt kısa"), ton = null, eslikNedeniyleGuvenilmez = true)
        assertEquals(b, KontrolSonucu.json(b.json()))
    }

    @Test fun oranlarDegerlendirilemeyeniAyriSayar() {
        val s = ornek()
        assertEquals(0.5, s.dogruOrani)
        assertEquals(1.0 / 3, s.degerlendirilemeyenOrani, 1e-9)
        assertNull(s.copy(notalar = s.notalar.takeLast(1)).dogruOrani)
    }
}
