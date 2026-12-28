package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** V4 şef özeti: sonuç dosyası gidiş-dönüş, bozuk dosya reddi, birleştirme. */
class KoroSonucuTest {
    private fun sonuc(parti: String, genel: Double, oranlar: List<Double>, tarih: String = "2026-12-20T21:00:00", eser: String = "bahar", giris: Int = 0) =
        KoroSonucu(eser, "Bahar Konseri", "p-$parti", parti, tarih, 100, genel,
            oranlar.mapIndexed { i, o -> KoroSonucu.Olcu(i + 1, "${i + 1}", o) }, giris)

    @Test
    fun gidisDonus() {
        val s = sonuc("Bas", 0.8234, listOf(1.0, 0.5, 0.75), giris = 2)
        val geri = KoroSonucu.oku(s.json())
        assertEquals("Bas", geri.partiAdi)
        assertEquals(0.823, geri.genel, 1e-9)
        assertEquals(listOf(1.0, 0.5, 0.75), geri.olculer.map { it.oran })
        assertEquals(2, geri.girisUyarisi)
        assertTrue(KoroSonucu.sonucDosyasiMi(s.json().encodeToByteArray()))
        assertTrue(KoroSonucu.sonucDosyasiMi(("\uFEFF  " + s.json()).encodeToByteArray()))
        // Ses ya da kişi adı alanı yok
        assertFalse(s.json().contains("ses") || s.json().contains("korist"))
    }

    @Test
    fun rapordanOlusur() {
        val r = PerformanceReport("Alto", 0.9, emptyList(), listOf(MeasureResult(3, "3", 0.8), MeasureResult(4, "4a", 1.0)), tendencyCents = null, voicedRatio = 1.0)
        val k = KoroSonucu.rapordan(r, "e", "Eser", "p2", "2026-12-20T10:00:00", 80, 1)
        assertEquals(listOf(3, 4), k.olculer.map { it.sira })
        assertEquals("4a", k.olculer[1].etiket)
        assertEquals(80, k.tempoYuzde)
    }

    @Test
    fun bozukVeYabanciDosyaReddedilir() {
        assertFalse(KoroSonucu.sonucDosyasiMi("{\"bicim\":\"nota-uyumu-hata\",\"surum\":1}".encodeToByteArray()))
        assertFalse(KoroSonucu.sonucDosyasiMi("PK\u0003\u0004".encodeToByteArray()))
        assertFailsWith<IllegalArgumentException> { KoroSonucu.oku("{\"bicim\":\"nota-uyumu-hata\",\"surum\":1}") }
        assertFailsWith<IllegalArgumentException> { KoroSonucu.oku("{\"bicim\":\"nota-uyumu-sonuc\",\"surum\":9}") }
        val iyi = sonuc("Bas", 0.5, listOf(0.5)).json()
        assertFailsWith<IllegalArgumentException> { KoroSonucu.oku(iyi.replace("\"genel\":0.5", "\"genel\":7")) }
        assertFailsWith<IllegalArgumentException> { KoroSonucu.oku(iyi.replace("[1,\"1\",0.5]", "[0,\"1\",0.5]")) }
        assertFailsWith<IllegalArgumentException> { KoroSonucu.oku(iyi.replace("\"Bas\"", "\"" + "x".repeat(500) + "\"")) }
        assertFailsWith<Exception> { KoroSonucu.oku("{bozuk") }
    }

    @Test
    fun birlestirmeParticeVeOlcuOrtalamasi() {
        val d = listOf(
            sonuc("Bas", 0.6, listOf(1.0, 0.2, 0.6, 0.9)),
            sonuc("Bas", 0.8, listOf(1.0, 0.4, 0.8, 0.9), tarih = "2026-12-20T22:00:00", giris = 1),
            sonuc("Bas", 0.8, listOf(1.0, 0.4, 0.8, 0.9), tarih = "2026-12-20T22:00:00", giris = 1), // aynı dosya iki kez
            sonuc("Soprano", 1.0, listOf(1.0, 1.0, 1.0, 1.0)),
            sonuc("Alto", 0.7, listOf(0.5, 0.9, 0.9, 0.5), eser = "baska"),
        )
        val ozet = SefOzeti.birlestir(d)
        assertEquals(2, ozet.size)
        val bahar = ozet.first { it.id == "bahar" }
        assertEquals(3, bahar.sonuc)
        assertEquals(listOf("Soprano", "Bas"), bahar.partiler.map { it.ad })
        val bas = bahar.partiler.first { it.ad == "Bas" }
        assertEquals(2, bas.sonuc)
        assertEquals(0.7, bas.ortalama, 1e-9)
        assertEquals(0.3, bas.olculer[1].third, 1e-9)
        assertEquals(listOf("2"), bas.zorOlculer) // 0,3; 0,7 sınırda zor değil
        assertEquals(1, bas.girisUyarili)
        assertTrue(bahar.partiler.first { it.ad == "Soprano" }.zorOlculer.isEmpty())
        val metin = SefOzeti.metin(bahar, object : SefOzeti.SefMetinleri {
            override fun baslik(eser: String, sonuc: Int) = "$eser: $sonuc sonuç"
            override fun parti(ad: String, sonuc: Int, yuzde: Int) = "$ad ($sonuc kişi) %$yuzde."
            override fun zor(olculer: String) = "Zor ölçüler: $olculer."
            override fun giris(sonuc: Int) = "Giriş uyarısı: $sonuc."
        })
        assertEquals("Bahar Konseri: 3 sonuç\nSoprano (1 kişi) %100.\nBas (2 kişi) %70. Zor ölçüler: 2. Giriş uyarısı: 1.", metin)
    }
}
