package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** K-082 yöntem P (k082-P-onkayit.md): şüpheli kare işaretleme ve puanlamadaki tek dal. Yazılı hedef kullanılmaz. */
class PerdeGuveniTest {
    private fun kareler(m: List<Double?>, swg: Double = 0.9, ym: List<Double?> = m, yg: Double = 0.9): PerdeGuveni.Kareler {
        val n = m.size
        return PerdeGuveni.Kareler(DoubleArray(n) { it * 0.02 }, m.toTypedArray(), BooleanArray(n) { true }, BooleanArray(n),
            Array(n) { "YIN_KABUL" }, m.toTypedArray(), m.toTypedArray(), Array(n) { swg }, ym.toTypedArray(), Array(n) { yg })
    }

    @Test fun katlama() {
        assertEquals(30.0, PerdeGuveni.katli(1230.0), 1e-9)
        assertEquals(-30.0, PerdeGuveni.katli(-1230.0), 1e-9)
        assertEquals(-498.0, PerdeGuveni.katli(702.0), 1e-9)
    }

    @Test fun sicramaOktaviKatlarBesliyiYakalar() {
        val a = PerdeGuveniAyar("t", sicramaCent = 150.0)
        val oktav = PerdeGuveni.uygula(kareler(listOf(60.0, 60.0, 60.0, 72.0, 60.0, 60.0, 60.0)), a)
        assertTrue(oktav.all { it.guvenilir }) // oktav kararı bu yöntemin kapsamı dışında
        val besli = PerdeGuveni.uygula(kareler(listOf(60.0, 60.0, 60.0, 67.02, 60.0, 60.0, 60.0)), a)
        assertFalse(besli[3].guvenilir); assertEquals(67.02, besli[3].midi) // perde korunur
        assertTrue(PerdeGuveni.supheli(besli[3]))
        // Notanın tamamı yanlış perdede: komşular da orada, şüpheli yok (R-2)
        assertTrue(PerdeGuveni.uygula(kareler(List(7) { 61.0 }), a).all { it.guvenilir })
    }

    @Test fun dusukGuvenVeCeliski() {
        assertTrue(PerdeGuveni.uygula(kareler(List(5) { 60.0 }, swg = 0.3), PerdeGuveniAyar("t", swGuvenEsik = 0.5)).none { it.guvenilir })
        val c = PerdeGuveniAyar("t", celiskiCent = 50.0)
        assertTrue(PerdeGuveni.uygula(kareler(List(5) { 60.0 }, ym = List(5) { 60.8 }), c).none { it.guvenilir })
        assertTrue(PerdeGuveni.uygula(kareler(List(5) { 60.0 }, ym = List(5) { 48.2 }), c).all { it.guvenilir }) // YIN oktav altında
        assertTrue(PerdeGuveni.uygula(kareler(List(5) { 60.0 }, ym = List(5) { 60.8 }, yg = 0.5), c).all { it.guvenilir }) // YIN güvensiz
    }

    private val nota = Note(60, 0.0, 1.0, 1, chordGroup = 0)
    private val line = VoiceLine("b", "B", "B", listOf(nota))
    private val olcu = listOf(Measure(1, "1", 0.0, 1.0, listOf(0.0)))

    /** 1 sn'lik notada 50 kare: [sup] kadarı şüpheli ve 300 c tiz, kalanı doğru. */
    private fun puanla(sup: Int, bayrak: Boolean): NoteResult {
        val k = (0 until 50).map { i ->
            if (i in 20 until 20 + sup) PitchSample(i * 0.02, 63.0, guvenilir = !bayrak) else PitchSample(i * 0.02, 60.0)
        }
        val a = if (bayrak) PerdeGuveniAyar("t", swGuvenEsik = 0.5) else null
        return Scorer.evaluate(line, olcu, k, ScoringSettings(perdeGuveni = a, adaptTuning = false)).notes.single()
    }

    @Test fun supheliKareYalnizBirimDegerlendirilebiliyorsaCikar() {
        // 10/50 şüpheli: çıkarılır, nota tam doğru
        val r = puanla(10, true)
        assertTrue(r.evaluated); assertEquals(0.0, r.medyanSapma!!, 1e-9)
        // 30/50 şüpheli: çıkarılsa birim gri olurdu; eski hâliyle sayılır (taban ile aynı sonuç, gri üretmez)
        val geri = puanla(30, true); val taban = puanla(30, false)
        assertTrue(geri.evaluated)
        assertEquals(taban.evaluated, geri.evaluated); assertEquals(taban.accuracy, geri.accuracy, 1e-12); assertEquals(taban.medyanSapma, geri.medyanSapma)
    }

    @Test fun bayrakKapaliykenGuvenilmezKareEskisiGibiDisarida() {
        // Bayrak kapalı: guvenilir = false + midi'li kare (ürün böyle üretmez) eski kural ile çıkar ve gri olabilir
        val k = (0 until 50).map { i -> PitchSample(i * 0.02, 60.0, guvenilir = i < 20) }
        val r = Scorer.evaluate(line, olcu, k, ScoringSettings(adaptTuning = false)).notes.single()
        assertFalse(r.evaluated)
    }
}
