package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Görev 7 Ek 1 §1.2 ve §1.4: kısa birimlerde kontur denetimi ve neden kodları. */
class KonturNedenTest {
    // Uzun–kısa–uzun: Do4 (0,6 sn), Re4 (0,2 sn; yalnız 2 sesli ölçüm: ünsüz ya da maske), Mi4 (0,6 sn). 150 ms'den
    // kısa nota birim kuralıyla komşusuna katıldığı için gerçek verideki kısa birimler az ölçümlü birimlerdir.
    private val notalar = listOf(Note(60, 0.0, 0.6, 1, chordGroup = 1), Note(62, 0.6, 0.2, 1, chordGroup = 2), Note(64, 0.8, 0.6, 1, chordGroup = 3))
    private val parti = VoiceLine("s", "Soprano", "Soprano", notalar)
    private val olculer = listOf(Measure(1, "1", 0.0, 1.4, listOf(0.0), 4.0))
    private val ayar = ScoringSettings(adaptTuning = false, timingToleranceSec = 0.0, faktorKontur = true)

    /** Her 10 ms bir ölçüm; [kisaSapma] kısa notaya eklenen sapma (cent), [genel] hepsine. */
    private fun soyle(kisaSapma: Double, genel: Double = 0.0) = (0 until 140).map { i ->
        val t = i * 0.01
        val n = notalar.last { t >= it.startSec }
        // Kısa notada yalnız 0,70 ve 0,71 sn sesli
        if (n.midi == 62 && i != 70 && i != 71) PitchSample(t, null)
        else PitchSample(t, n.midi + (genel + if (n.midi == 62) kisaSapma else 0.0) / 100)
    }

    private fun kisa(o: List<PitchSample>) = Scorer.evaluate(parti, olculer, o, ayar).notes.first { it.note.midi == 62 }

    @Test fun dogruKonturKisaBirimiDogruSayar() {
        val r = kisa(soyle(0.0))
        assertTrue(r.kisaBirim)
        assertEquals(NedenKodu.KONTUR_DOGRU, r.neden)
        assertEquals(1.0, r.accuracy)
    }

    @Test fun genelAkortKaymasiKonturuBozmaz() {
        // Bütün eser 30 c tiz: aralıklar doğru, kısa nota doğru
        assertEquals(NedenKodu.KONTUR_DOGRU, kisa(soyle(0.0, genel = 30.0)).neden)
    }

    @Test fun yarimSesHatasiKonturdaYakalanir() {
        val r = kisa(soyle(100.0))
        assertEquals(NedenKodu.KONTUR_HATA, r.neden)
        assertTrue(r.accuracy < 0.5)
    }

    @Test fun sinirdakiSapmaSari() {
        val r = kisa(soyle(65.0))
        assertEquals(NedenKodu.KONTUR_SINIR, r.neden)
        assertTrue(r.accuracy in 0.5..0.999)
    }

    @Test fun uzunBirimlerDogruKodunuTasir() {
        val rap = Scorer.evaluate(parti, olculer, soyle(0.0), ayar)
        assertTrue(rap.notes.filter { it.note.midi != 62 }.all { it.neden == NedenKodu.DOGRU }, "${rap.notes.map { it.neden }}")
    }

    @Test fun konturKapaliysaEskiYol() {
        val r = Scorer.evaluate(parti, olculer, soyle(0.0), ayar.copy(faktorKontur = false)).notes.first { it.note.midi == 62 }
        // F-c kapalı: kontur kodu yok, birim eski yolla (ses oranı düşük olduğu için puanı düşer)
        assertTrue(r.neden?.name?.startsWith("KONTUR") != true, "${r.neden}")
    }

    @Test fun degerlendirilemeyenOzetiAnahtarlariSayar() {
        val n = notalar[0]
        val r = listOf(
            NoteResult(n, 0.0, null, 0.0, evaluated = false, neden = NedenKodu.DEG_YOK_KISA),
            NoteResult(notalar[1], 0.0, null, 0.0, evaluated = false, neden = NedenKodu.DEG_YOK_PLATO),
            NoteResult(notalar[2], 0.0, null, 0.0, evaluated = false, neden = NedenKodu.DEG_YOK_AYRISMA),
        )
        assertEquals(listOf("belirsiz" to 2, "kisa" to 1), NedenKodu.degerlendirilemeyenOzeti(r))
        assertEquals(null, NedenKodu.DOGRU.aciklamaAnahtari)
    }
}
