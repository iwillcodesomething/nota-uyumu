package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * docs/PUANLAMA.md sözleşmesinin testleri. Her test, sözleşmenin bir maddesi değişirse kırmızıya döner
 * (UYUM denetimi, test-driven-development: değişiklik geri alınarak kırmızı görüldü, docs/SKILLS.md).
 */
class PuanlamaSozlesmesiTest {
    private val ms = (0 until 4).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }
    private val notalar = (0 until 8).map { Note(if (it % 2 == 0) 57 else 60, it * 1.0, 1.0, it / 2 + 1, null, it + 1) }
    private val parti = VoiceLine("a", "Alto", "Alto", notalar)

    /** Her notayı yazılı perdeden [sapma] cent uzakta, kesintisiz söyler (10 ms adım). */
    private fun soyle(sapma: (Note) -> Double) = (0 until 800).map { i ->
        val t = i * 0.01
        val n = notalar.first { t >= it.startSec && t < it.endSec }
        PitchSample(t, n.midi + sapma(n) / 100)
    }

    private fun puan(o: List<PitchSample>, ayar: ScoringSettings = ScoringSettings(adaptTuning = false)) = Scorer.evaluate(parti, ms, o, ayar)

    @Test
    fun toleransIcindeTamPuan() {
        // Görev 4: varsayılan tolerans ±25
        val r = puan(soyle { 20.0 })
        assertTrue(r.notes.all { it.accuracy == 1.0 }, "20 cent: ${r.notes.map { it.accuracy }}")
    }

    @Test
    fun sinirdakiNotaYanlisSayilmazAmaTamPuanAlmaz() {
        // 40 cent: ±25'te 25–57 sınır bandı, nota puanı 0,5 ile 1 arasında (sarı)
        val r = puan(soyle { 40.0 })
        assertTrue(r.notes.all { it.accuracy >= 0.5 && it.accuracy < 1.0 }, "40 cent: ${r.notes.map { it.accuracy }}")
        assertEquals(Grade.NEAR, Scorer.grade(60.4, listOf(60), ScoringSettings()))
    }

    @Test
    fun sekseniAsanSapmaYanlis() {
        val r = puan(soyle { 85.0 })
        assertTrue(r.notes.all { it.accuracy < 0.5 }, "85 cent: ${r.notes.map { it.accuracy }}")
        assertEquals(Grade.MISS, Scorer.grade(60.85, listOf(60), ScoringSettings()))
    }

    @Test
    fun oktavFarkiVarsayilandaHataAyardanAffedilir() {
        val o = soyle { -1200.0 }
        assertTrue(puan(o).notes.all { it.accuracy == 0.0 }, "oktav varsayılan: hata")
        assertTrue(puan(o, ScoringSettings(adaptTuning = false, forgiveOctave = true)).notes.all { it.accuracy == 1.0 }, "oktav affı açık")
    }

    @Test
    fun akortKaymasiYalnizToleransIcindekiOlcumlerdenHesaplanir() {
        // Notaların yarısı 50 cent tiz (tolerans dışı), yarısı doğru. Karar #3: 50 centlik ölçümler kaymaya katılmaz;
        // kayma 0 kalır ve tiz notalar sınırda (tam puan değil) değerlendirilir. Eski kural (±60) kaymayı yukarı çekip
        // tiz notaları "doğru" sayardı.
        val r = puan(soyle { if (it.midi == 60) 50.0 else 0.0 }, ScoringSettings(adaptTuning = true))
        val tiz = r.notes.filter { it.note.midi == 60 }
        assertTrue(tiz.all { it.accuracy < 1.0 }, "tiz notalar: ${tiz.map { it.accuracy }}")
    }

    @Test
    fun rubatoPayindakiOlcumlerSesliOranaKatilmaz() {
        // Kısa notalar (0,25 sn): her notaya 140 ms geç geçen ve notanın kalanını doğru söyleyen şarkıcı tam puan alır.
        // Payda kalan ölçümler ne doğru ne sessiz sayılır; sayılsaydı sesli oran %60'ın altına düşer, puan azalırdı.
        val kisa = (0 until 16).map { Note(if (it % 2 == 0) 57 else 60, it * 0.25, 0.25, it / 4 + 1, null, it + 1) }
        val p = VoiceLine("k", "Alto", "Alto", kisa)
        val o = (0 until 400).map { i ->
            val t = i * 0.01
            val n = kisa.firstOrNull { t - 0.14 >= it.startSec && t - 0.14 < it.endSec } ?: kisa.first()
            PitchSample(t, n.midi.toDouble())
        }
        val r = Scorer.evaluate(p, ms, o, ScoringSettings(adaptTuning = false))
        assertTrue(r.notes.drop(1).all { it.accuracy == 1.0 }, "geç giriş: ${r.notes.map { it.accuracy }}")
    }
}
