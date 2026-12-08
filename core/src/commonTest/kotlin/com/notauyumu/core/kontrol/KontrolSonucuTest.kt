package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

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

    // ---------------------------------------------------------------- K-079 tekilleştirme

    private fun h(tur: HataTuru, olcu: Int, notalar: List<Int>, bas: Double, son: Double = bas + 0.25, yon: Int = 0, cent: Double? = null, ms: Double? = null) =
        KontrolHatasi(tur, olcu, olcu, notalar, yon, cent, ms, bas, son)

    @Test fun tekillestir_yinelenmeYokkenAyniNesne() {
        val s = ornek()
        assertSame(s, s.tekillestir())
        assertEquals(s.json(), s.tekillestir().json())
        assertTrue("ekler" !in s.json(), "boş ekler JSON'a yazılmamalı")
    }

    @Test fun tekillestir_perdeVeFazlaTekKayit() {
        val perde = h(HataTuru.PERDE, 12, listOf(7), 3.0, 3.25, yon = 1, cent = 120.0)
        val fazla1 = h(HataTuru.FAZLA_NOTA, 12, listOf(7), 3.2, 3.5)
        val fazla2 = h(HataTuru.FAZLA_NOTA, 12, listOf(7), 3.4, 3.7)
        val oteki = h(HataTuru.PERDE, 12, listOf(8), 3.5, 3.75, yon = -1, cent = -90.0)
        val s = ornek().copy(hatalar = listOf(perde, fazla1, fazla2, oteki))
        val t = s.tekillestir()
        assertEquals(2, t.hatalar.size, t.hatalar.toString())
        assertEquals(HataTuru.PERDE, t.hatalar[0].tur)
        assertEquals(listOf(HataTuru.FAZLA_NOTA, HataTuru.FAZLA_NOTA), t.hatalar[0].ekTurler)
        assertEquals(oteki, t.hatalar[1])
        // geri açınca dört hata, alanlarıyla
        assertEquals(listOf(perde, fazla1, fazla2, oteki), t.hatalarAcik())
        // JSON gidiş-dönüş, ikinci tekilleştirme değiştirmez
        assertEquals(t, KontrolSonucu.json(t.json()))
        assertEquals(t, t.tekillestir())
    }

    @Test fun tekillestir_birincilOncelikSiradanBagimsiz() {
        // FAZLA önce gelse de birincil nota hatası; ritim uyarısı FAZLA'dan önce
        val fazla = h(HataTuru.FAZLA_NOTA, 5, listOf(3), 1.0)
        val gec = h(HataTuru.GEC, 5, listOf(3, 4, 5), 1.0, yon = 1, ms = 200.0)
        val eksik = h(HataTuru.EKSIK_NOTA, 5, listOf(3), 1.0)
        val t = ornek().copy(hatalar = listOf(fazla, gec, eksik)).tekillestir()
        assertEquals(1, t.hatalar.size)
        assertEquals(HataTuru.EKSIK_NOTA, t.hatalar[0].tur)
        assertEquals(listOf(HataTuru.FAZLA_NOTA, HataTuru.GEC), t.hatalar[0].ekTurler)
        val r = ornek().copy(hatalar = listOf(fazla, gec)).tekillestir()
        assertEquals(HataTuru.GEC, r.hatalar.single().tur)
    }

    /** Tekrar işaretli (forma göre açılmış) eserde aynı yazılı nota iki geçişte farklı ölçüdür: birleşmez. */
    @Test fun tekillestir_formTekrarindakiAyniNotaBirlesmez() {
        val a = h(HataTuru.PERDE, 3, listOf(7), 1.0, yon = 1, cent = 100.0)
        val b = h(HataTuru.PERDE, 11, listOf(7), 9.0, yon = 1, cent = 100.0)
        val s = ornek().copy(hatalar = listOf(a, b))
        assertSame(s, s.tekillestir())
    }

    /** Eski biçim (K-079 öncesi) kayıt: aynı konuma iki hata satırı; yüklemede birleşir, kaybolmaz. */
    @Test fun eskiBicimYinelenenKayitYuklenir() {
        val eski = ornek().copy(hatalar = listOf(h(HataTuru.PERDE, 12, listOf(7), 3.0, yon = 1, cent = 120.0), h(HataTuru.FAZLA_NOTA, 12, listOf(7), 3.2)))
        val metin = eski.json() // ekler alanı yok: eski biçim
        assertTrue("ekler" !in metin)
        val y = KontrolSonucu.json(metin)
        assertEquals(1, y.hatalar.size)
        assertEquals(listOf(HataTuru.FAZLA_NOTA), y.hatalar[0].ekTurler)
        assertEquals(eski.hatalar, y.hatalarAcik())
        assertEquals(eski.notalar, y.notalar)
    }
}
