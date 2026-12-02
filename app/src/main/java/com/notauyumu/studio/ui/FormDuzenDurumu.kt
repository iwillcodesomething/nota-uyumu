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

/** Görev 5 T13: form düzenleyicinin durumu ve işlemleri (AppViewModel'den taşındı; davranış aynı). */
class FormDuzenDurumu internal constructor(private val b: VmBaglam) {

    var formDuzen by mutableStateOf<FormDuzenState?>(null); private set

    /** Açık eserin formunu düzenlemeye açar. Kayda göre zamanlanmış eserde ölçüler zaten kayıttaki sırada olduğu için açılmaz. */
    fun formuAc() {
        val p = b.piece ?: return
        if (p.entry.isDemo) { b.message = b.m(R.string.form_ornek_degismez); return }
        if (p.yazili.fromRecording) return
        formDuzen = FormDuzenState(p.entry, p.yazili.measures.map { it.label }, p.yazili.form ?: com.notauyumu.core.Form())
        b.ekranAc(Screen.Form)
    }

    fun formDegistir(op: (com.notauyumu.core.Form) -> com.notauyumu.core.Form) {
        val d = formDuzen ?: return
        val yeni = op(d.form)
        if (yeni == d.form) return
        d.undo.addLast(d.form); if (d.undo.size > 200) d.undo.removeFirst()
        d.form = yeni; d.dirty = true
    }

    fun formGeriAl() {
        val d = formDuzen ?: return
        d.form = d.undo.removeLastOrNull() ?: return
        d.dirty = d.undo.isNotEmpty()
    }

    /**
     * Formu kaydeder (kaynak "kullanici"; Koro Paketi'ne de bu form gider) ve eseri yeni sırayla yeniden açar. Parti
     * kayıtları eski çalınma sırasına göre yerleştirildiği için kaldırılır.
     */
    fun formuKapat(kaydet: Boolean) {
        val d = formDuzen ?: return
        d.cikisSor = false
        if (!kaydet || !d.dirty || d.sorunlar.isNotEmpty()) {
            if (kaydet && d.sorunlar.isNotEmpty()) return
            formDuzen = null; b.ekranAc(Screen.Piece); return
        }
        b.kapsam.launch {
            b.mesgul(true)
            try {
                val partiVardi = withContext(Dispatchers.IO) {
                    val raw = b.library.load(d.entry.id)
                    val f = d.form.copy(kaynak = com.notauyumu.core.Form.KAYNAK_KULLANICI)
                    b.library.saveEdited(d.entry.id, raw.copy(form = f))
                    b.library.hasPartRecordings(d.entry.id).also { if (it) b.library.deletePartRecordings(d.entry.id) }
                }
                if (partiVardi) b.partiKayitlariDegisti()
                formDuzen = null
                b.girisleriYenile()
                b.openPiece(b.entries.firstOrNull { it.id == d.entry.id } ?: d.entry)
                b.message = b.m(if (partiVardi) R.string.form_parti_kayitlari_kalkti else R.string.form_kaydedildi)
            } catch (x: Exception) {
                b.message = b.m(R.string.kaydedilemedi, x.message ?: x.javaClass.simpleName)
            } finally { b.mesgul(false) }
        }
    }
}
