package com.notauyumu.studio.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import com.notauyumu.studio.R
import androidx.lifecycle.viewModelScope
import com.notauyumu.core.ArrangementBuilder
import com.notauyumu.core.BackingTrack
import com.notauyumu.core.Grade
import com.notauyumu.core.MixSettings
import com.notauyumu.core.Note
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Pitch
import com.notauyumu.core.PitchSample
import com.notauyumu.core.Score
import com.notauyumu.core.ScoreFormatException
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.Scorer
import com.notauyumu.core.ScoringSettings
import com.notauyumu.core.TuningTracker
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PageLoader
import com.notauyumu.studio.data.PieceEntry
import com.notauyumu.studio.data.PracticePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Görev 5 T13: nota düzeltme ekranının durumu ve işlemleri (AppViewModel'den taşındı; davranış aynı). AppViewModel'e
 * [VmBaglam] ile bağlıdır; ekranlar AppViewModel'in aynı adlı üyelerini kullanmaya devam eder.
 */
class DuzeltmeDurumu internal constructor(private val b: VmBaglam) {
    var editor by mutableStateOf<EditorState?>(null); private set


    fun openEditor(entry: PieceEntry?) {
        val e = entry ?: return
        if (e.isDemo) { b.message = b.m(R.string.ornek_duzeltilemez); return }
        b.kapsam.launch {
            b.mesgul(true)
            try {
                val (raw, act) = withContext(Dispatchers.IO) { b.library.load(e.id) to b.library.activations(e.id) }
                val taslak = withContext(Dispatchers.IO) { b.library.loadDraft(e.id) }
                if (raw.lines.isEmpty()) { b.message = b.m(R.string.duzeltilecek_nota_yok); return@launch }
                editor = EditorState(e, taslak ?: raw, act).also {
                    if (taslak != null) { it.dirty = true; it.undo.addLast(raw); b.message = b.m(R.string.taslak_geri_geldi) }
                    refreshHints(it)
                }
                b.ekranAc(Screen.Edit)
            } catch (x: Exception) {
                b.message = (x as? ScoreFormatException)?.message ?: b.m(R.string.eser_acilamadi)
            } finally { b.mesgul(false) }
        }
    }

    private fun refreshHints(ed: EditorState) {
        val act = ed.act ?: return
        val s = ed.score
        b.kapsam.launch {
            val h = withContext(Dispatchers.Default) { com.notauyumu.core.align.ScoreAligner.noteHints(s, act) }
            if (ed.score === s) ed.hints = h
        }
    }

    /** Seçili nota üzerinde düzeltme uygular. */
    fun edit(op: (Score) -> Score) {
        val ed = editor ?: return
        val before = ed.score
        val after = runCatching { op(before) }.getOrNull() ?: return
        if (after == before) return
        ed.undo.addLast(before); if (ed.undo.size > 200) ed.undo.removeFirst()
        ed.score = after; ed.dirty = true
        refreshHints(ed); taslakKaydet(ed)
    }

    /** Yeni nota ekleyen işlemler: eklenen nota seçilir. */
    fun editInsert(op: (Score) -> Pair<Score, com.notauyumu.core.edit.ScoreEditor.Ref>) {
        val ed = editor ?: return
        val (after, ref) = runCatching { op(ed.score) }.getOrNull() ?: return
        ed.undo.addLast(ed.score)
        ed.score = after; ed.selected = ref; ed.dirty = true
        refreshHints(ed); taslakKaydet(ed)
    }

    /** Seçili partinin rolünü değiştirir: eşlik (piyano) ya da ses partisi. */
    fun toggleAccompaniment() {
        val ed = editor ?: return
        val l = ed.line
        edit { s -> com.notauyumu.core.edit.ScoreEditor.setAccompaniment(s, l.id, !l.accompaniment) }
    }

    fun undoEdit() {
        val ed = editor ?: return
        val prev = ed.undo.removeLastOrNull() ?: return
        ed.score = prev; ed.dirty = ed.undo.isNotEmpty()
        taslakKaydet(ed)
        val sel = ed.selected
        if (sel != null && com.notauyumu.core.edit.ScoreEditor.note(prev, sel) == null) ed.selected = null
        refreshHints(ed)
    }

    private var taslakIsi: kotlinx.coroutines.Job? = null

    /** Düzeltmeler her değişiklikten kısa süre sonra taslak olarak yazılır; uygulama kapansa da kaybolmaz. */
    private fun taslakKaydet(ed: EditorState) {
        taslakIsi?.cancel()
        val s = ed.score; val id = ed.entry.id; val kirli = ed.dirty
        taslakIsi = b.kapsam.launch {
            kotlinx.coroutines.delay(600)
            withContext(Dispatchers.IO) { if (kirli) b.library.saveDraft(id, s) else b.library.deleteDraft(id) }
        }
    }

    fun closeEditor(save: Boolean) {
        val ed = editor ?: return
        taslakIsi?.cancel()
        b.kapsam.launch(Dispatchers.IO) { b.library.deleteDraft(ed.entry.id) }
        if (save && ed.dirty) {
            b.kapsam.launch {
                b.mesgul(true)
                try {
                    withContext(Dispatchers.IO) { b.library.saveEdited(ed.entry.id, ed.score) }
                    b.girisleriYenile()
                    editor = null
                    if (b.prepareStep != null) b.prepareStep = 4
                    b.openPiece(b.entries.firstOrNull { it.id == ed.entry.id } ?: ed.entry)
                    b.message = b.m(R.string.duzeltmeler_kaydedildi)
                } catch (x: Exception) {
                    b.message = b.m(R.string.kaydedilemedi, x.message ?: x.javaClass.simpleName)
                } finally { b.mesgul(false) }
            }
        } else {
            editor = null
            if (save && b.prepareStep != null) b.prepareStep = 4
            b.ekranAc(Screen.Piece)
            if (b.piece?.entry?.id != ed.entry.id) b.openPiece(ed.entry)
        }
    }
}
