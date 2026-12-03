package com.notauyumu.core

import com.notauyumu.core.align.PartiVarligi
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EK2 E2: harmonik farkındalıklı parti varlığı, elle kurulmuş Basic Pitch etkinlikleriyle (model gerekmez; 100 kare/sn).
 * Bas her notayı onset'le söyler; üst harmonikleri (×2, ×3, ×4) onset'siz ve basın zarfıyla duyulur.
 */
class PartiVarligiTest {
    private val kps = 100
    private val zaman: (Int) -> Double = { it / kps.toDouble() }

    private fun nota(midi: Int, bas: Double, sure: Double, i: Int) = Note(midi, bas, sure, i + 1, chordGroup = i)

    /** Bas: G2 C3 D3 E3 ... (her biri 1 sn); tenor: aynı anlarda, kimi bas harmoniğinde (oktav), kimi özgü. */
    private val basNotalar = listOf(43, 48, 50, 52, 45, 47, 43, 48).mapIndexed { i, m -> nota(m, i * 1.0, 0.9, i) }
    private val tenorNotalar = listOf(55, 55, 57, 59, 57, 59, 55, 60).mapIndexed { i, m -> nota(m, i * 1.0, 0.9, i) }
    private val eser = Score("t", null, listOf(VoiceLine("t", "Tenor", "Tenor", tenorNotalar), VoiceLine("b", "Bas", "Bas", basNotalar)),
        (0 until 8).map { Measure(it + 1, "${it + 1}", it * 1.0, it + 1.0, listOf(it * 1.0)) }, 60.0)

    private class Yapici(n: Int) {
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        /** [midi] notası [bas]–[son] arası; zarf: yükselen ve sönen; [onsetVar] ise başta onset. */
        fun ses(midi: Int, bas: Double, son: Double, g: Float, onsetVar: Boolean, kps: Int = 100) {
            val p = midi - BasicPitch.MIDI_OFFSET
            val f0 = (bas * kps).toInt(); val f1 = (son * kps).toInt()
            for (f in f0 until minOf(f1, note.size)) {
                val t = (f - f0).toFloat() / (f1 - f0)
                note[f][p] = maxOf(note[f][p], g * minOf(1f, t * 8f) * (1f - 0.6f * t))
            }
            if (onsetVar) for (f in f0 until minOf(f0 + 3, note.size)) onset[f][p] = 0.9f
        }
        fun act() = BasicPitch.Activations(note.size, note, onset)
    }

    private fun basSesi(y: Yapici, harmonik: Boolean) {
        for (n in basNotalar) {
            y.ses(n.midi, n.startSec, n.endSec, 0.95f, true)
            if (harmonik) for ((h, g) in listOf(12 to 0.8f, 19 to 0.6f, 24 to 0.5f)) y.ses(n.midi + h, n.startSec, n.endSec, g, false)
        }
    }

    @Test
    fun yalnizBasHarmonikleriylaTekParti() {
        val y = Yapici(900); basSesi(y, harmonik = true)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        assertEquals(PartiVarligi.Karar.TEK_PARTI, s.karar)
        assertEquals(listOf("b"), s.partiler)
        assertTrue(s.baskinPay >= 0.9)
        assertEquals(0, s.kanitlar.getValue("t").bulunan)
    }

    /** Kayıtta alçak bir ses (notada yok) var; tenorun özgü notası onun ×3'ünde, onset'siz ve zarfını izliyor: harmonik. */
    @Test
    fun kayittakiAlcakSesinHarmonigiVarlikSayilmaz() {
        val y = Yapici(900); basSesi(y, harmonik = false)
        // 2. ölçüde tenor A3 (57) yazılı: kayıtta D2 (38) ve ×3'ü A3 onset'siz
        y.ses(38, 2.0, 2.9, 0.9f, true); y.ses(57, 2.0, 2.9, 0.6f, false)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        val t = s.kanitlar.getValue("t")
        assertEquals(1, t.harmonik)
        assertEquals(0, t.bulunan)
        assertEquals(PartiVarligi.Karar.TEK_PARTI, s.karar)
    }

    @Test
    fun ikiPartiBagimsizSoyleyinceCokPartili() {
        val y = Yapici(900); basSesi(y, harmonik = true)
        for (n in tenorNotalar) y.ses(n.midi, n.startSec + 0.02, n.endSec, 0.9f, true)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        assertEquals(PartiVarligi.Karar.COK_PARTILI, s.karar)
        assertEquals(setOf("t", "b"), s.partiler.toSet())
    }

    /** Baskın partinin kendi kanıtı zayıf (kayıt notaya oturmamış gibi): tek parti kesinleşmez, sorulur (reddedilmez). */
    @Test
    fun baskinKanitZayifsaSorulur() {
        val y = Yapici(900)
        val n = basNotalar[3]; y.ses(n.midi, n.startSec, n.endSec, 0.95f, true)
        val s = PartiVarligi.olc(eser, y.act(), zaman)
        assertEquals(PartiVarligi.Karar.SOR, s.karar)
        assertEquals(listOf("b"), s.partiler)
    }
}
