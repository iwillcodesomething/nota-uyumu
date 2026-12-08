package com.notauyumu.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** K-082 M: SwiftF0 adayları ve çok adaylı ölçer (varsayılan kapalı; kapalıyken bit bit aynı). */
class CokAdayTest {
    private val sr = 22050

    private fun ton(f: Double, sn: Double, genlik: Double = 0.3) =
        FloatArray((sn * sr).toInt()) { i -> (0 until 5).sumOf { h -> genlik * Math.pow(0.6, h.toDouble()) * sin(2 * PI * f * (h + 1) * i / sr) }.toFloat() }

    @Test
    fun adayliAlgilamaAnaSonucuDegistirmez() {
        val a = ton(220.0, 1.2); val b = ton(330.0, 1.2, 0.15)
        val x = FloatArray(a.size) { a[it] + b[it] }
        val d = SwiftF0.detect(x, sr)
        val (s, ad) = SwiftF0.detectAdayli(x, sr, 3)
        assertArrayEquals(d.hz, s.hz, 0.0)
        assertArrayEquals(d.guven, s.guven, 0.0)
        assertArrayEquals(d.duzeyDb, s.duzeyDb, 0.0)
        assertEquals(d.size, ad.size)
        // Sesli karelerde birinci aday ana perdeyle aynı (aynı çözümleme)
        var ayni = 0; var sesli = 0
        for (i in 0 until d.size) if (d.sesli(i) && ad.hz[i].isNotEmpty()) { sesli++; if (abs(ad.hz[i][0] - d.hz[i]) < 1e-6) ayni++ }
        assertTrue("sesli $sesli, aynı $ayni", sesli > 20 && ayni >= sesli * 0.95)
    }

    private fun sahteSw(hz: DoubleArray) =
        SwiftF0Sonuc(DoubleArray(hz.size) { it * SwiftF0.KARE_SN }, hz, DoubleArray(hz.size) { if (hz[it] > 0) 0.9 else 0.0 }, DoubleArray(hz.size))

    @Test
    fun surekliAdaySecilirHedefeBakilmaz() {
        // Şarkıcı 60'ta; 30–34. karelerde kestirici eşliğe (53) kayıyor (kısa sapma), şarkıcı 2. aday (60)
        val f60 = Pitch.midiToFreq(60.0); val f48 = Pitch.midiToFreq(53.0)
        fun kay(i: Int) = i in 30..34
        val hz = DoubleArray(60) { if (!kay(it)) f60 else f48 }
        val ad = SwiftF0Adaylar(Array(60) { if (!kay(it)) doubleArrayOf(f60, f48) else doubleArrayOf(f48, f60) },
            Array(60) { if (!kay(it)) doubleArrayOf(0.7, 0.2) else doubleArrayOf(0.55, 0.35) })
        val iz = CokAday.sec(sahteSw(hz), ad, CokAdayAyar.ONKAYIT.getValue("M1"))
        assertEquals(60.0, iz.midi[32]!!, 1e-6)
        assertEquals(5, iz.degisti)
    }

    @Test
    fun tekAdaydaIzUrunleAyni() {
        val hz = DoubleArray(40) { if (it % 9 == 0) 0.0 else Pitch.midiToFreq(55.0 + it / 10) }
        val ad = SwiftF0Adaylar(Array(40) { doubleArrayOf(hz[it]) }, Array(40) { doubleArrayOf(0.8) })
        val iz = CokAday.sec(sahteSw(hz), ad, CokAdayAyar.ONKAYIT.getValue("M2"))
        for (i in 0 until 40) if (hz[i] > 0) assertEquals(Pitch.freqToMidi(hz[i]), iz.midi[i]!!, 1e-9) else assertNull(iz.midi[i])
        assertEquals(0, iz.degisti)
    }

    @Test
    fun kapaliykenOlcumBitBitAyniAcikkenYarimSesPesKalir() {
        val parti = VoiceLine("s", "Soprano", "Soprano", listOf(Note(60, 0.0, 0.6, 1, chordGroup = 0), Note(62, 0.6, 0.6, 1, chordGroup = 1)))
        // İkinci nota yarım ses pes (61) söyleniyor
        val x = ton(Pitch.midiToFreq(60.0), 0.6) + ton(Pitch.midiToFreq(61.0), 0.6)
        val o1 = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList())
        val o2 = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList(), cokAday = null)
        assertEquals(o1, o2)
        for (ad in CokAdayAyar.ONKAYIT.values) {
            val o3 = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList(), cokAday = ad.copy(basicPitch = false))
            val ikinci = o3.filter { it.timeSec in 0.8..1.1 && it.midi != null }.map { it.midi!! }.sorted()
            assertTrue(ikinci.isNotEmpty())
            assertEquals(ad.ad, 61.0, ikinci[ikinci.size / 2], 0.3)
        }
    }
}
