package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** V3 giriş zamanlaması: kural birim testleri (kareler elle; ses zinciriyle ölçüm GirisZamanlamasiOlcumTest'te). */
class GirisZamanlamasiTest {
    private val hop = 0.016

    /** [bas, bit) arasında [midi] perdesinde güvenilir kareler. */
    private fun kareler(bas: Double, bit: Double, midi: Double): List<PitchSample> =
        generateSequence(bas) { it + hop }.takeWhile { it < bit }.map { PitchSample(it, midi) }.toList()

    /** Kapının kapattığı kareler (perde yok), kapı öncesi ölçüm [midi]. */
    private fun kapali(bas: Double, bit: Double, midi: Double): List<PitchSample> =
        generateSequence(bas) { it + hop }.takeWhile { it < bit }.map { PitchSample(it, null, guvenilir = false, kapandi = true, kapiOncesi = PitchSample(it, midi)) }.toList()

    private fun sessiz(bas: Double, bit: Double): List<PitchSample> =
        generateSequence(bas) { it + hop }.takeWhile { it < bit }.map { PitchSample(it, null) }.toList()

    private fun nota(midi: Int, bas: Double, sure: Double, g: Int = 0) = Note(midi, bas, sure, 1, null, g)

    @Test
    fun girisNotalariSustanSonraVeIlk() {
        val n = listOf(
            nota(60, 0.0, 0.5, 0), nota(62, 0.5, 0.5, 1),          // ilk nota giriş; ikinci değil
            nota(64, 1.8, 0.5, 2),                                  // 0,8 sn sus: giriş
            nota(65, 2.6, 0.5, 3),                                  // 0,3 sn sus: değil
            nota(67, 4.0, 0.2, 4),                                  // giriş ama çok kısa: ölçülmez
            nota(60, 5.0, 1.0, 5), nota(64, 5.0, 1.0, 5),           // akor: tek giriş
        )
        assertEquals(listOf(0.0, 1.8, 5.0), GirisZamanlamasi.girisNotalari(n, 0.0, 10.0).map { it.startSec })
        // Aralık ortadan başlarsa aralığın ilk notası giriştir
        assertEquals(listOf(2.6, 5.0), GirisZamanlamasi.girisNotalari(n, 2.5, 10.0).map { it.startSec })
    }

    private fun tekGiris(k: List<PitchSample>, obur: List<Note> = emptyList()): GirisZamanlamasi.Giris {
        val n = listOf(nota(60, 0.0, 0.5, 0), nota(62, 2.0, 1.0, 1))
        val oz = GirisZamanlamasi.analiz(n, k, 0.0, 4.0, false, obur = obur)
        return oz.girisler.first { it.nota.startSec == 2.0 }
    }

    @Test
    fun zamanindaGecVeErken() {
        val once = kareler(0.0, 0.45, 60.0) + sessiz(0.45, 1.5)
        val zamaninda = tekGiris(once + sessiz(1.5, 2.05) + kareler(2.05, 3.0, 62.1))
        assertEquals(GirisZamanlamasi.Karar.ZAMANINDA, zamaninda.karar)
        val gec = tekGiris(once + sessiz(1.5, 2.3) + kareler(2.3, 3.0, 61.9))
        assertEquals(GirisZamanlamasi.Karar.GEC, gec.karar)
        assertEquals(0.3, gec.sapmaSn!!, 0.02)
        val erken = tekGiris(once + sessiz(1.5, 1.72) + kareler(1.72, 3.0, 62.0))
        assertEquals(GirisZamanlamasi.Karar.ERKEN, erken.karar)
        assertEquals(-0.28, erken.sapmaSn!!, 0.02)
    }

    @Test
    fun kapininKapattigiErkenGirisGeriAlinir() {
        // Susta kapı sesi kapattı; kapı öncesi ölçüm hedefte ve güvenilir girişe bitişik: erken giriş
        val k = kareler(0.0, 0.45, 60.0) + sessiz(0.45, 1.7) + kapali(1.7, 2.0, 62.0) + kareler(2.0, 3.0, 62.0)
        val g = tekGiris(k)
        assertEquals(GirisZamanlamasi.Karar.ERKEN, g.karar)
        assertEquals(-0.3, g.sapmaSn!!, 0.02)
        // Aynı perdede piyano (öbür nota) çalıyorsa o karelere uzanılmaz: erken sayılmaz
        val piyano = listOf(nota(62, 1.6, 0.35, 9))
        val p = tekGiris(k, piyano)
        assertEquals(GirisZamanlamasi.Karar.ZAMANINDA, p.karar)
    }

    @Test
    fun yanlisPerdeVeSessizlikOlculemez() {
        val once = kareler(0.0, 0.45, 60.0) + sessiz(0.45, 2.0)
        assertEquals(GirisZamanlamasi.Karar.OLCULEMEDI, tekGiris(once + sessiz(2.0, 3.0)).karar)
        // Hedeften 3 yarım ses uzak: giriş anı ölçülmez (perde hatası sonuç ekranının işi)
        assertEquals(GirisZamanlamasi.Karar.OLCULEMEDI, tekGiris(once + kareler(2.0, 3.0, 65.0)).karar)
        assertNull(tekGiris(once + kareler(2.0, 3.0, 65.0)).sapmaSn)
    }

    @Test
    fun pencereBasindaZatenHedeftekiSesBelirsiz() {
        // Önceki nota aynı perdede ve sus boyunca sürüyor: giriş anı belirsiz, bir şey denmez
        val n = listOf(nota(62, 0.0, 1.0, 0), nota(62, 2.0, 1.0, 1))
        val k = kareler(0.0, 3.0, 62.0)
        val g = GirisZamanlamasi.analiz(n, k, 0.0, 4.0, false).girisler.first { it.nota.startSec == 2.0 }
        assertEquals(GirisZamanlamasi.Karar.OLCULEMEDI, g.karar)
    }

    @Test
    fun hepAyniKaymaGenelOlarakSoylenir() {
        // Beş cümle; hepsi 0,3 sn geç (ör. gecikme ayarı yanlış): genel kayma; tek tek giriş uyarısı yok
        val notalar = (0 until 5).map { nota(60 + it, it * 3.0, 1.0, it) }
        val k = (0 until 5).flatMap { i -> sessiz(i * 3.0 - 0.6, i * 3.0 + 0.3) + kareler(i * 3.0 + 0.3, i * 3.0 + 1.0, 60.0 + i) }.filter { it.timeSec >= 0 }
        val oz = GirisZamanlamasi.analiz(notalar, k, 0.0, 16.0, false)
        assertNotNull(oz.genelKaymaSn)
        assertEquals(0.3, oz.genelKaymaSn!!, 0.03)
        // İlk giriş kaydın başında: pencere başı sessiz değil (ölçülür); hepsi zamanında sayılır (genel kaymaya göre)
        assertEquals(0, oz.uyarilar.size)
        // Biri ayrıca 0,3 sn daha geç: yalnız o uyarı
        val k2 = k.filter { it.timeSec < 6.0 || it.timeSec >= 7.0 } + sessiz(6.0, 6.6) + kareler(6.6, 7.0, 62.0)
        val oz2 = GirisZamanlamasi.analiz(notalar, k2, 0.0, 16.0, false)
        assertEquals(listOf(6.0), oz2.uyarilar.map { it.nota.startSec })
        assertEquals(GirisZamanlamasi.Karar.GEC, oz2.uyarilar.single().karar)
    }

    @Test
    fun azGiristeGenelKaymaYok() {
        val notalar = (0 until 2).map { nota(60 + it, it * 3.0 + 1.0, 1.0, it) }
        val k = (0 until 2).flatMap { i -> sessiz(i * 3.0 + 0.2, i * 3.0 + 1.3) + kareler(i * 3.0 + 1.3, i * 3.0 + 2.0, 60.0 + i) }
        val oz = GirisZamanlamasi.analiz(notalar, k, 0.0, 8.0, false)
        assertNull(oz.genelKaymaSn)
        assertEquals(2, oz.uyarilar.size)
    }
}
