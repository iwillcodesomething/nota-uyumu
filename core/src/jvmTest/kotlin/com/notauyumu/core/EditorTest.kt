package com.notauyumu.core

import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kayıt desteği (JVM: Basic Pitch verisi). Düzeltme işlemlerinin kendisi commonTest/EditorCommonTest'te. */
class EditorTest {
    private fun score(): Score {
        val ms = (0 until 3).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }
        val bass = listOf(Note(48, 0.0, 1.0, 1, null, 1), Note(50, 1.0, 1.0, 1, null, 2), Note(52, 2.0, 2.0, 2, null, 3))
        val sop = listOf(Note(72, 0.0, 2.0, 1, null, 4), Note(74, 2.0, 2.0, 2, null, 5), Note(76, 4.0, 2.0, 3, null, 6))
        return Score("Deneme", null, listOf(VoiceLine("s", "Soprano", "Soprano", sop), VoiceLine("b", "Bas", "Bas", bass)), ms, 120.0)
    }

    @Test
    fun activationStoreRoundTripAndNoteHints() {
        // Kayıt: bas 1. notayı 48 yerine 49 söylüyor (OMR'nin kaçırdığı diyez gibi), diğerleri doğru
        val fps = 86.0
        val n = (6 * fps).toInt()
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        fun sing(midi: Int, from: Double, to: Double) { for (f in (from * fps).toInt() until (to * fps).toInt()) note[f][midi - BasicPitch.MIDI_OFFSET] = 0.9f }
        sing(49, 0.0, 1.0); sing(50, 1.0, 2.0); sing(52, 2.0, 4.0)
        sing(72, 0.0, 2.0); sing(74, 2.0, 4.0); sing(76, 4.0, 6.0)
        val act = ActivationStore.decode(ActivationStore.encode(BasicPitch.Activations(n, note, Array(n) { FloatArray(0) })))
        assertEquals(n, act.nFrames)
        assertEquals(0.9f, act.note[10][49 - BasicPitch.MIDI_OFFSET], 0.01f)
        val hints = ScoreAligner.noteHints(score(), act) { it / fps }
        val b = hints.getValue("b")
        assertTrue(b[0].support < ScoreAligner.SUPPORT_OK)
        assertEquals(49, b[0].suggestion)
        assertTrue(b[1].support > 0.8); assertNull(b[1].suggestion)
        assertTrue(hints.getValue("s").all { it.support > 0.8 })
    }
}
