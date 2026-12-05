package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Bas üç yöntem (ön-kayıt bas-uc-yontem-onkayit.md): yöntem 1–3'ün çekirdeği; hepsi varsayılan kapalı. */
class BasUcYontemBirimTest {
    private val sr = 22050

    /** [f0] Hz temelli, [h] harmonikli (genlik 1/k) ses; [tekSil]: tek harmonikler yok (2f0'ın harmonik dizisi gibi). */
    private fun ton(f0: Double, sn: Double, h: Int = 8, temelGuc: Double = 1.0) = FloatArray((sn * sr).toInt()) { i ->
        var v = 0.0
        for (k in 1..h) v += (if (k == 1) temelGuc else 1.0) / k * sin(2 * PI * k * f0 * i / sr)
        (0.2 * v).toFloat()
    }

    @Test fun ayarVarsayilaniKapali() {
        assertEquals(BasAyar.KAPALI, BasAyar.ortamdan { null })
        assertEquals("", BasAyar.KAPALI.ek)
        assertFalse(BasAyar.KAPALI.olcumAcik)
        val a = BasAyar.ortamdan(mapOf("BAS_TEMEL" to "0.5", "BAS_UZUN" to "90", "BAS_SINIF" to "hepsi")::get)
        assertEquals(BasAyar(0.5, 90.0, BasAyar.KorSinif.HEPSI), a)
        assertEquals("-bt50-bu90-bshepsi", a.ek)
    }

    @Test fun basPartisiAdVeAralikla() {
        fun p(ad: String, m: Int) = VoiceLine("x", ad, ad, listOf(Note(m, 0.0, 1.0, 1, chordGroup = 0)))
        assertTrue(BasAraligi.basPartisi(p("Bass", 60)))
        assertTrue(BasAraligi.basPartisi(p("Bas 2", 60)))
        assertTrue(BasAraligi.basPartisi(p("Tenor", 48)))
        assertFalse(BasAraligi.basPartisi(p("Soprano", 72)))
        assertFalse(BasAraligi.basPartisi(p("Tenor", 57)))
    }

    @Test fun temelDogruysaDokunulmaz() {
        val x = ton(98.0, 0.3)
        val m = Pitch.freqToMidi(98.0)
        assertEquals(m, BasAraligi.temelDogrula(x, 0, x.size, sr, m, 0.5), 1e-9)
    }

    @Test fun ikinciHarmonikOlculduyseOktavAsagi() {
        // Gerçek temel 98 Hz; kestirici 196 Hz (2. harmonik) dedi
        val x = ton(98.0, 0.3)
        val m = Pitch.freqToMidi(196.0)
        assertEquals(m - 12, BasAraligi.temelDogrula(x, 0, x.size, sr, m, 0.5), 1e-9)
    }

    @Test fun altHarmonikOlculduyseOktavYukari() {
        // Gerçek temel 196 Hz; kestirici 98 Hz (alt harmonik) dedi: 98'in tek katlarında enerji yok
        val x = ton(196.0, 0.3)
        val m = Pitch.freqToMidi(98.0)
        assertEquals(m + 12, BasAraligi.temelDogrula(x, 0, x.size, sr, m, 0.5), 1e-9)
    }

    @Test fun pencereKisaysaKararYok() {
        val x = ton(98.0, 0.3)
        val m = Pitch.freqToMidi(196.0)
        assertEquals(m, BasAraligi.temelDogrula(x, 0, sr / 40, sr, m, 0.5), 1e-9)
    }

    @Test fun uzunYinNotaSinirinaKirpilir() {
        // 0–0,3 sn 98 Hz, 0,3–0,6 sn 147 Hz: nota 0,3'te bitiyor; 0,28'deki karenin uzun penceresi ikinci notaya taşmaz
        val x = ton(98.0, 0.3) + ton(147.0, 0.3)
        val r = assertNotNull(BasAraligi.uzunYin(x, sr, 0.2 * sr, 140.0, 0.0, 0.3 * sr))
        assertTrue(abs(r - Pitch.freqToMidi(98.0)) < 0.2, "$r")
        // Kırpılınca 1024 örnekten kısa kalan pencere: karar yok (kısa pencerenin değeri kalır)
        assertEquals(null, BasAraligi.uzunYin(x, sr, 0.29 * sr, 140.0, 0.28 * sr, 0.3 * sr))
    }

    @Test fun uzunSwiftOrtanca() {
        val n = 40
        val r = SwiftF0Sonuc(DoubleArray(n) { it * SwiftF0.KARE_SN }, DoubleArray(n) { if (it == 10) 196.0 else 98.0 }, DoubleArray(n) { 0.9 }, DoubleArray(n))
        val m = assertNotNull(BasAraligi.uzunSwift(r, 10 * SwiftF0.KARE_SN, 0.09, 0.0, 1.0))
        assertEquals(Pitch.freqToMidi(98.0), m, 1e-9)
        assertEquals(null, BasAraligi.uzunSwift(r, 10 * SwiftF0.KARE_SN, 0.09, 0.15, 0.17))
    }

    @Test fun hedefliOlcerBasKapaliykenAyni() {
        val nota = Note(43, 0.0, 0.6, 1, chordGroup = 0)
        val parti = VoiceLine("b", "Bas", "Bas", listOf(nota))
        val x = ton(98.0, 0.6)
        assertEquals(HedefliOlcer(sr, parti, emptyList()).olc(x), HedefliOlcer(sr, parti, emptyList(), bas = BasAyar.KAPALI).olc(x))
    }

    // Yöntem 3: kör oktav adımının bas aralığında ±1902 c ve ±1 yarım ses adayları
    private val bas = Note(43, 1.0, 1.0, 1, chordGroup = 0)
    private val basParti = VoiceLine("b", "Bas", "Bas", listOf(bas))
    private fun kanit(guclu: Int) = { t0: Double, t1: Double ->
        val n = ((t1 - t0) / 0.0116).toInt()
        OktavKarari.NotaKaniti(DoubleArray(n) { t0 + it * 0.0116 }, Array(n) { FloatArray(88) { p -> if (p + 21 == guclu) 0.6f else 0.05f } })
    }
    private fun pencere(d: List<PitchSample>) = d.filter { it.timeSec >= 1.12 && it.timeSec < 1.96 }

    @Test fun besliKaymasiBasicPitchleDuzeltilir() {
        // Sol2 (43) söylenmiş, ölçer 3. harmoniği (Re4, 62) ölçmüş
        val o = (0 until 100).map { PitchSample(1.0 + it * 0.01, 62.1) }
        val kapali = OktavKarari(basParti, emptyList(), kanit(43))
        assertEquals(o, kapali.duzelt(o).let { d -> d })
        val k = OktavKarari(basParti, emptyList(), kanit(43), korSinif = BasAyar.KorSinif.BESLI)
        val d = k.duzelt(o)
        assertEquals(1, k.korSinifTasinan)
        assertTrue(pencere(d).all { abs(it.midi!! - 43.1) < 1e-9 })
    }

    @Test fun yarimSesYalnizHepsiAyarinda() {
        val o = (0 until 100).map { PitchSample(1.0 + it * 0.01, 43.0) }
        val besli = OktavKarari(basParti, emptyList(), kanit(44), korSinif = BasAyar.KorSinif.BESLI)
        assertEquals(o, besli.duzelt(o))
        val hepsi = OktavKarari(basParti, emptyList(), kanit(44), korSinif = BasAyar.KorSinif.HEPSI)
        val d = hepsi.duzelt(o)
        assertEquals(1, hepsi.korSinifTasinan)
        assertTrue(pencere(d).all { abs(it.midi!! - 44.0) < 1e-9 })
    }

    @Test fun basAraligiDisindaSinifAdayiSorulmaz() {
        val s = Note(69, 1.0, 1.0, 1, chordGroup = 0)
        val sp = VoiceLine("s", "Soprano", "Soprano", listOf(s))
        val o = (0 until 100).map { PitchSample(1.0 + it * 0.01, 69.0) }
        val k = OktavKarari(sp, emptyList(), kanit(70), korSinif = BasAyar.KorSinif.HEPSI)
        assertEquals(o, k.duzelt(o).let { d -> d })
        assertEquals(0, k.korSinifTasinan)
    }
}
