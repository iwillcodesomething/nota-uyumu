package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** K-082 yöntem A: algısal perde (uyarlamalı sabitlenme, çekirdek, vibrato döngü ortalaması). Bayrak varsayılan kapalı. */
class AlgisalPerdeTest {
    private val kare = 0.016

    /** [bas, son) boyunca 16 ms karelerle [f](t) cent. */
    private fun egri(bas: Double, son: Double, f: (Double) -> Double): Pair<List<Double>, List<Double>> {
        val t = generateSequence(bas) { it + kare }.takeWhile { it < son }.toList()
        return t to t.map(f)
    }

    /** Alttan [derin] c, [kay] sn kayarak giriş; sonra [seviye] ± [vib] c, 5 Hz vibrato. */
    private fun soyleyis(sure: Double, seviye: Double, derin: Double = 100.0, kay: Double = 0.096, vib: Double = 15.0) =
        egri(0.0, sure) { t -> if (t < kay) seviye - derin * (1 - t / kay) else seviye + vib * sin(2 * PI * 5.0 * t) }

    @Test
    fun kayarakGirisVeVibratoSabitlenmedenSonraOrtalanir() {
        for (sure in listOf(0.2, 0.3, 0.6, 1.2)) {
            val (t, c) = soyleyis(sure, 5.0)
            val r = AlgisalPerde.kestir(t, c, 0.0, sure, AlgisalAyar.V1)
            assertEquals(AlgisalPerde.Durum.OLCULDU, r.durum, "süre $sure")
            // Kısa notada çekirdek yarım vibrato döngüsü kadar: yeşil bandında kalır; uzun notada döngü ortalaması merkezde
            assertTrue(abs(r.merkez!! - 5.0) <= (if (sure >= 0.6) 5.0 else 20.0), "süre $sure merkez ${r.merkez}")
            assertTrue(!r.kayarak && r.sabitlenmeSn in 0.03..0.15, "süre $sure sabitlenme ${r.sabitlenmeSn}")
        }
    }

    @Test
    fun yanlisPerdeKayarakGirseDeYakalanir() {
        // Yarım ses pes (−100 c) söylenen notada giriş daha da alttan: merkez yine −100 c civarı (kırmızı kalır)
        for (sapma in listOf(-100.0, 100.0, -200.0, -1200.0)) {
            val (t, c) = soyleyis(0.4, sapma)
            val r = AlgisalPerde.kestir(t, c, 0.0, 0.4, AlgisalAyar.V1)
            assertTrue(abs(r.merkez!! - sapma) <= 12.0, "$sapma → ${r.merkez}")
        }
    }

    @Test
    fun ustSiniriAsanKayisKayarakSoylendiOturduguPerdeylePuanlanir() {
        // Notanın %60'ı boyunca kayış, sonra 0 c'ye oturuyor: kayarak söylendi, merkez oturduğu perde
        val (t, c) = soyleyis(0.5, 0.0, derin = 150.0, kay = 0.3, vib = 0.0)
        val r = AlgisalPerde.kestir(t, c, 0.0, 0.5, AlgisalAyar.V1)
        assertTrue(r.kayarak, "kayarak işaretlenmedi")
        assertTrue(abs(r.merkez!!) < 25.0, "merkez ${r.merkez}")
        // Oturduğu perde de yanlışsa (−90 c) kırmızı eşiğini aşar
        val (t2, c2) = soyleyis(0.5, -90.0, derin = 150.0, kay = 0.3, vib = 0.0)
        assertTrue(AlgisalPerde.kestir(t2, c2, 0.0, 0.5, AlgisalAyar.V1).merkez!! < -57.0)
    }

    @Test
    fun hedeftenBagimsiz() {
        // Y-1: eğri sabit bir referans kaymasıyla (hedef değişimi) kaydırılırsa merkez de aynı kadar kayar, karar noktaları aynı
        val (t, c) = soyleyis(0.35, 12.0)
        val a = AlgisalPerde.kestir(t, c, 0.0, 0.35, AlgisalAyar.V1)
        val b = AlgisalPerde.kestir(t, c.map { it + 6000.0 }, 0.0, 0.35, AlgisalAyar.V1)
        assertEquals(a.merkez!! + 6000.0, b.merkez!!, 1e-6)
        assertEquals(a.sabitlenmeSn, b.sabitlenmeSn); assertEquals(a.birakmaSn, b.birakmaSn)
    }

    @Test
    fun cekirdekYetersizseGriYaDaEskiMerkez() {
        val t = listOf(0.0, 0.016); val c = listOf(0.0, 3.0)
        assertEquals(AlgisalPerde.Durum.GRI, AlgisalPerde.kestir(t, c, 0.0, 0.05, AlgisalAyar.V1).durum)
        val r = AlgisalPerde.kestir(t, c, 0.0, 0.05, AlgisalAyar.V2)
        assertEquals(AlgisalPerde.Durum.YETERSIZ, r.durum); assertNull(r.merkez)
    }

    @Test
    fun donguOrtalamasiTamDongulerUzerinden() {
        // 1,6 döngülük vibrato: kırpılmış ortalama bir tarafa kayar, tam döngü ortalaması merkezde kalır
        val (t, c) = egri(0.0, 0.32) { tt -> 40.0 * sin(2 * PI * 5.0 * tt + PI) }
        val kirpik = c.sorted().let { x -> x.subList(x.size / 10, x.size - x.size / 10).average() }
        assertTrue(abs(kirpik) > 8.0, "deney kurgusu: kırpılmış ortalama $kirpik")
        val m = AlgisalPerde.donguOrtalamasi(t.zip(c))
        assertTrue(abs(m) < 6.0, "döngü ortalaması $m")
    }

    @Test
    fun bayrakKapaliykenScorerDegismez_AcikkenKayarakGirisHaksizKirmiziOlmaz() {
        val olculer = (0 until 2).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }
        // 0,25 sn'lik notalar (kesik geçiş): her notaya alttan 120 c, 110 ms kayarak giriş, sonra +10 c
        val notalar = (0 until 12).map { Note(if (it % 2 == 0) 57 else 60, it * 0.3, 0.25, it / 7 + 1, null, it + 1) }
        val parti = VoiceLine("a", "Alto", "Alto", notalar)
        fun perde(sapma: Double) = (0 until 400).map { i -> val t = i * 0.01
            val n = notalar.firstOrNull { t >= it.startSec && t < it.endSec }
            PitchSample(t, n?.let { val g = t - it.startSec; it.midi + (if (g < 0.11) sapma / 100 - 1.2 * (1 - g / 0.11) else sapma / 100) }) }
        val eski = Scorer.evaluate(parti, olculer, perde(10.0), ScoringSettings())
        val ayni = Scorer.evaluate(parti, olculer, perde(10.0), ScoringSettings(algisalPerde = null))
        assertEquals(eski, ayni)
        val yeni = Scorer.evaluate(parti, olculer, perde(10.0), ScoringSettings(algisalPerde = AlgisalAyar.V1))
        assertTrue(yeni.notes.all { it.evaluated && it.accuracy >= 0.999 }, "algısal: ${yeni.notes.map { it.medyanSapma }}")
        // Yarım ses pes söylenen notalar algısal perdeyle de kırmızı
        val pes = Scorer.evaluate(parti, olculer, perde(-100.0), ScoringSettings(algisalPerde = AlgisalAyar.V1, adaptTuning = false))
        assertTrue(pes.notes.all { it.evaluated && it.accuracy < 0.5 }, "pes: ${pes.notes.map { it.medyanSapma }}")
    }

    @Test
    fun v4SeviyeButunPencereOlcerSicramasinaDayanikli() {
        // Notanın son %40'ında ölçer oktav kaymış (+1200 c): ikinci yarı seviyesi (V2) yanlış perdeye oturur, V4 oturmaz
        val (t, c) = egri(0.0, 0.5) { tt -> if (tt < 0.3) 4.0 else 1200.0 }
        assertTrue(AlgisalPerde.kestir(t, c, 0.0, 0.5, AlgisalAyar.V2).merkez!! > 600.0)
        assertTrue(abs(AlgisalPerde.kestir(t, c, 0.0, 0.5, AlgisalAyar.V4).merkez!! - 4.0) < 5.0)
    }
}
