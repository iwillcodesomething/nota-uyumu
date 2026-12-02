package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** GOREV-5 T3–T6: ölçü puanı, canlı gösterge referansı, zor yerler ve eğilim kararı. */
class SonucTest {
    // ---------------------------------------------------------------- T3

    @Test
    fun olcuPuaniBirimlerinSureAgirlikliOrtalamasi() {
        // Tek ölçü: 1 kırmızı (1 sn) + 3 yeşil (0,5 + 0,5 + 1 sn), perdeler farklı: dört ayrı birim
        val notalar = listOf(
            Note(60, 0.0, 1.0, 1, null, 1),
            Note(62, 1.0, 0.5, 1, null, 2),
            Note(64, 1.5, 0.5, 1, null, 3),
            Note(65, 2.0, 1.0, 1, null, 4),
        )
        val parti = VoiceLine("s", "Soprano", "Soprano", notalar)
        val olcu = listOf(Measure(1, "1", 0.0, 3.0, listOf(0.0, 1.0, 2.0), 3.0))
        val ornekler = (0 until 300).map { i ->
            val t = i * 0.01
            val n = notalar.first { t >= it.startSec && t < it.endSec }
            PitchSample(t, n.midi + (if (n.midi == 60) 1.0 else 0.03))
        }
        val r = Scorer.evaluate(parti, olcu, ornekler, ScoringSettings.toleransla(25.0).copy(adaptTuning = false))
        assertEquals(listOf(0.0, 1.0, 1.0, 1.0), r.notes.sortedBy { it.note.startSec }.map { it.accuracy })
        val p = r.measures.single().accuracy
        assertTrue(p > 0.0 && p < 1.0, "ölçü puanı ara değer olmalı: $p")
        assertEquals(2.0 / 3.0, p, 1e-9, "süre ağırlıklı: (0·1 + 1·0,5 + 1·0,5 + 1·1) / 3")
    }

    @Test
    fun sariNotaOlcuyeAraDegerVerir() {
        val notalar = listOf(Note(60, 0.0, 1.0, 1, null, 1), Note(62, 1.0, 1.0, 1, null, 2))
        val parti = VoiceLine("s", "Soprano", "Soprano", notalar)
        val olcu = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0, 1.0), 2.0))
        val ornekler = (0 until 200).map { i ->
            val t = i * 0.01
            val n = notalar.first { t >= it.startSec && t < it.endSec }
            PitchSample(t, n.midi + (if (n.midi == 60) 0.40 else 0.0))
        }
        val r = Scorer.evaluate(parti, olcu, ornekler, ScoringSettings.toleransla(25.0).copy(adaptTuning = false))
        val p = r.measures.single().accuracy
        assertTrue(p > 0.75 && p < 1.0, "40 centlik sarı nota + yeşil nota: $p")
    }

    // ---------------------------------------------------------------- T4

    @Test
    fun gostergeHedefeGoreSapmaVeEnYakinNota() {
        // Görev 5 görüntüsü: hedef Mi5 (76), söylenen Mi5 + 60 cent
        val s = Gosterge.sapma(76.6, listOf(76), oktavAffet = false)!!
        assertEquals(76, s.hedefMidi)
        assertEquals(60, s.gosterilenCent)
        assertEquals(EgilimYonu.TIZ, s.yon)
        assertEquals("Mi5'ten", s.hedefden)
        assertEquals(77, s.yakinMidi)
        assertEquals("Fa5'e", s.yakina)
    }

    @Test
    fun gostergeEnYakinNotaHedefseAyricaYazilmaz() {
        val s = Gosterge.sapma(75.7, listOf(76), oktavAffet = false)!!
        assertEquals(30, s.gosterilenCent)
        assertEquals(EgilimYonu.PES, s.yon)
        assertNull(s.yakinMidi)
        assertNull(s.yakina)
        assertEquals(EgilimYonu.DENGEDE, Gosterge.sapma(76.002, listOf(76), false)!!.yon)
    }

    @Test
    fun gostergeAkordaEnYakinHedefVeOktavAffi() {
        // Akor: söylenen perdeye en yakın hedef referans
        assertEquals(64, Gosterge.sapma(64.2, listOf(60, 64, 67), false)!!.hedefMidi)
        // Oktav affı: bir oktav pes + 20 cent, sapma katlanır, en yakın nota hedefin kendisi
        val a = Gosterge.sapma(60.2 - 12, listOf(60), oktavAffet = true)!!
        assertEquals(20, a.gosterilenCent); assertNull(a.yakinMidi)
        // Oktav affı kapalı: aynı ölçüm 1180 cent pes, en yakın nota Do3
        val b = Gosterge.sapma(60.2 - 12, listOf(60), oktavAffet = false)!!
        assertEquals(1180, b.gosterilenCent); assertEquals("Do3'e", b.yakina)
        assertNull(Gosterge.sapma(null, listOf(60), false))
        assertNull(Gosterge.sapma(60.0, emptyList(), false))
    }

    @Test
    fun turkceEkler() {
        assertEquals(listOf("Do0'dan", "Re1'den", "Mi2'den", "Fa3'ten", "Sol4'ten", "La5'ten", "Si6'dan", "Do7'den", "Re8'den"),
            listOf("Do0", "Re1", "Mi2", "Fa3", "Sol4", "La5", "Si6", "Do7", "Re8").map(Gosterge::ayrilma))
        assertEquals(listOf("Do0'a", "Re1'e", "Mi2'ye", "Fa3'e", "Sol4'e", "La5'e", "Si6'ya", "Do7'ye", "Re8'e"),
            listOf("Do0", "Re1", "Mi2", "Fa3", "Sol4", "La5", "Si6", "Do7", "Re8").map(Gosterge::yonelme))
    }

    // ---------------------------------------------------------------- T5

    private fun olculer(vararg puan: Int) = puan.mapIndexed { i, p -> MeasureResult(i + 1, "${i + 1}", p / 100.0) }

    @Test
    fun zorYerlerYuzAlanOlculeriKapsamaz() {
        // Görev 5 görüntüsü: 3 ve 6 sıfır, 4 ve 5 yüz. Eski öneri 3–6 aralığıydı.
        val z = Sonuc.zorYerler(olculer(100, 100, 0, 100, 100, 0, 100, 100))
        assertEquals(listOf(3 to 3, 6 to 6), z.map { it.ilk to it.son })
        assertTrue(z.none { y -> (y.ilk..y.son).any { it in 4..5 } })
    }

    @Test
    fun zorYerlerIkiOlculukDongulerEnDusuktenBaslar() {
        // 2-3-4 ardışık zayıf: en düşük 3, düşük komşusu 4 ile döngü; 2 tek başına. 7 en çok üç öneriye sığmaz.
        val z = Sonuc.zorYerler(olculer(90, 60, 20, 40, 100, 70, 80, 100))
        assertEquals(listOf(3 to 4, 2 to 2, 6 to 7), z.map { it.ilk to it.son })
        assertEquals(listOf("3", "2", "6"), z.map { it.ilkEtiket })
        assertTrue(z.all { it.son - it.ilk <= 1 })
        val cok = Sonuc.zorYerler(olculer(10, 90, 20, 90, 30, 90, 40, 90, 50))
        assertEquals(listOf(1 to 1, 3 to 3, 5 to 5), cok.map { it.ilk to it.son })
    }

    @Test
    fun zorYerYokkenBos() {
        assertTrue(Sonuc.zorYerler(olculer(100, 95, 86)).isEmpty())
        assertEquals(listOf(2), Sonuc.enZayifOlculer(olculer(100, 50, 90)).map { it.measureIndex })
    }

    // ---------------------------------------------------------------- T6

    private fun rapor(egilim: Double?, sapmalar: List<Double>) = PerformanceReport(
        "Soprano", 0.9,
        sapmalar.mapIndexed { i, d -> NoteResult(Note(60, i.toDouble(), 1.0, 1, null, i), 1.0, d, 1.0, medyanSapma = d) },
        emptyList(), egilim, 1.0,
    )

    @Test
    fun toleransIcindeEgilimeTavsiyeYok() {
        // ±25 içinde 15 centlik eğilim, bütün notalar yeşil: tavsiye yok
        assertNull(Sonuc.egilim(rapor(15.0, List(10) { 15.0 }), 25.0))
        // %20 sarı: yine yok
        assertNull(Sonuc.egilim(rapor(18.0, List(8) { 15.0 } + List(2) { 40.0 }), 25.0))
    }

    @Test
    fun egilimVeSapanNotaYeterliyseTavsiye() {
        val tiz = Sonuc.egilim(rapor(18.0, List(7) { 15.0 } + List(3) { 40.0 }), 25.0)
        assertEquals(EgilimKarari(EgilimYonu.TIZ, 18), tiz)
        assertTrue(tiz!!.biraz)
        // Yarım ses ve üstü: "biraz" denmez
        assertEquals(false, Sonuc.egilim(rapor(300.0, List(10) { 300.0 }), 25.0)!!.biraz)
        assertEquals(EgilimKarari(EgilimYonu.PES, 22), Sonuc.egilim(rapor(-22.0, List(5) { -30.0 } + List(5) { -10.0 }), 25.0))
        // ±40'ta aynı notalar tolerans içinde: tavsiye yok
        assertNull(Sonuc.egilim(rapor(-22.0, List(5) { -30.0 } + List(5) { -10.0 }), 40.0))
    }

    @Test
    fun kucukEgilimDengede() {
        assertEquals(EgilimYonu.DENGEDE, Sonuc.egilim(rapor(14.0, List(10) { 40.0 }), 25.0)!!.yon)
        assertEquals(EgilimYonu.DENGEDE, Sonuc.egilim(rapor(-3.0, List(10) { 0.0 }), 25.0)!!.yon)
        assertNull(Sonuc.egilim(rapor(null, emptyList()), 25.0))
    }
}
