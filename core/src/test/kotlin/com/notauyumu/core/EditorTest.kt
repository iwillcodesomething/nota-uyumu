package com.notauyumu.core

import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.edit.ScoreEditor
import com.notauyumu.core.edit.ScoreEditor.Ref
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorTest {
    private fun score(): Score {
        val ms = (0 until 3).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }
        val bass = listOf(Note(48, 0.0, 1.0, 1, null, 1), Note(50, 1.0, 1.0, 1, null, 2), Note(52, 2.0, 2.0, 2, null, 3))
        val sop = listOf(Note(72, 0.0, 2.0, 1, null, 4), Note(74, 2.0, 2.0, 2, null, 5), Note(76, 4.0, 2.0, 3, null, 6))
        return Score("Deneme", null, listOf(VoiceLine("s", "Soprano", "Soprano", sop), VoiceLine("b", "Bas", "Bas", bass)), ms, 120.0)
    }

    @Test
    fun shift_changesOnlyThatNoteAndClamps() {
        val s = score()
        val e = ScoreEditor.shift(s, Ref("b", 1), +1)
        assertEquals(listOf(48, 51, 52), e.lines[1].notes.map { it.midi })
        assertEquals(s.lines[0], e.lines[0])
        assertEquals(ScoreEditor.MIN_MIDI, ScoreEditor.shift(s, Ref("b", 0), -40).lines[1].notes[0].midi)
        assertEquals(36, ScoreEditor.shift(s, Ref("b", 0), -12).lines[1].notes[0].midi)
    }

    @Test
    fun scaleDuration_neverOverlapsNextNote() {
        val s = score()
        val longer = ScoreEditor.scaleDuration(s, Ref("b", 0), 2.0)
        assertEquals(1.0, longer.lines[1].notes[0].durationSec, 1e-9) // sonraki nota 1.0'da başlıyor
        val shorter = ScoreEditor.scaleDuration(s, Ref("b", 0), 0.5)
        assertEquals(0.5, shorter.lines[1].notes[0].durationSec, 1e-9)
        val last = ScoreEditor.scaleDuration(s, Ref("b", 2), 2.0)
        assertEquals(4.0, last.lines[1].notes[2].durationSec, 1e-9) // eser sonuna (6 sn) kadar
    }

    @Test
    fun deleteAndInsert() {
        val s = score()
        val d = ScoreEditor.delete(s, Ref("b", 1))
        assertEquals(listOf(48, 52), d.lines[1].notes.map { it.midi })
        // Boşluk var: nota boşluğa eklenir
        val (ins, r) = ScoreEditor.insertAfter(d, Ref("b", 0))
        val n = ScoreEditor.note(ins, r)!!
        assertEquals(1.0, n.startSec, 1e-9); assertEquals(1.0, n.durationSec, 1e-9); assertEquals(48, n.midi)
        assertEquals(listOf(0.0, 1.0, 2.0), ins.lines[1].notes.map { it.startSec })
        // Boşluk yok: nota ikiye bölünür
        val (split, r2) = ScoreEditor.insertAfter(s, Ref("s", 0))
        assertEquals(listOf(0.0, 1.0, 2.0, 4.0), split.lines[0].notes.map { it.startSec })
        assertEquals(1, r2.index)
        // Yeni akor grubu tekil
        assertEquals(split.lines.flatMap { it.notes }.size, split.lines.flatMap { it.notes }.map { it.chordGroup }.distinct().size)
        // Boş ölçüye ekleme
        val (m3, r3) = ScoreEditor.insertInMeasure(s, "b", 3)
        val n3 = ScoreEditor.note(m3, r3)!!
        assertEquals(4.0, n3.startSec, 1e-9); assertEquals(0.5, n3.durationSec, 1e-9); assertEquals(3, n3.measureIndex)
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
