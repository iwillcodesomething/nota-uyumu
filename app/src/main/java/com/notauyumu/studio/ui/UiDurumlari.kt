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

// Görev 5 T13: AppViewModel.kt'den taşındı (davranış aynı): ekranların ortak durum tipleri.

/** Paylaşılacak dosya: arayüz bunu sistem paylaşım penceresiyle açar (WhatsApp vb.). */
data class ShareRequest(val file: java.io.File, val mime: String, val text: String)

/** Nota düzeltme ekranının durumu. Her işlem yeni bir Score üretir; geri alma yığını tutulur. */
class EditorState(val entry: PieceEntry, initial: Score, val act: com.notauyumu.core.transcribe.BasicPitch.Activations?) {
    var score by mutableStateOf(initial)
    var lineId by mutableStateOf(initial.lines.first().id)
    var selected by mutableStateOf<com.notauyumu.core.edit.ScoreEditor.Ref?>(null)
    var hints by mutableStateOf<Map<String, List<com.notauyumu.core.align.ScoreAligner.NoteHint>>>(emptyMap())
    var dirty by mutableStateOf(false)
    val undo = ArrayDeque<Score>()
    val line: VoiceLine get() = score.lines.first { it.id == lineId }
}

/** Form düzenleyicinin durumu (Görev 3 A.3). Her işlem yeni bir Form üretir; geri alma yığını tutulur. */
class FormDuzenState(val entry: PieceEntry, olcuEtiketleri: List<String>, ilk: com.notauyumu.core.Form) {
    val etiketler: List<String> = olcuEtiketleri
    var form by mutableStateOf(ilk)
    var secili by mutableStateOf<Int?>(null)
    var dirty by mutableStateOf(false)
    /** Değişiklik varken geri tuşuna basıldı: kaydet/kaydetme sorusu. */
    var cikisSor by mutableStateOf(false)
    val undo = ArrayDeque<com.notauyumu.core.Form>()
    val sorunlar: List<com.notauyumu.core.FormDuzenleyici.Sorun> get() = com.notauyumu.core.FormDuzenleyici.denetle(form, etiketler.size)
    val calmaSirasi: List<Int> get() = com.notauyumu.core.FormDuzenleyici.calmaSirasi(form, etiketler.size)
}

enum class Mode { LISTEN, SING }

/** Söyleme yolu (K-024): kulaklıkla tam eşlik, eşliksiz (başlangıç notasından sonra sessiz) ya da deneysel hoparlör. */
enum class SoyleYolu { KULAKLIK, ESLIKSIZ, HOPARLOR }

/**
 * Kulaklık takılı değilken (ya da anlaşılamadığında) "Söyle"nin sorusu. [bekliyor]: kullanıcı "Kulaklık tak"ı seçti,
 * kulaklık algılanınca (ya da "Başla"ya basınca) kulaklıklı oturum başlar.
 */
class SoyleSorusu(val belirsiz: Boolean) { var bekliyor by mutableStateOf(false) }

/**
 * Çizim için zenginleştirilmiş canlı ölçüm. [shownMidi] oktav katlaması uygulanmış ve gösterim için yumuşatılmış perdedir
 * (Görev 7 §5.2, [com.notauyumu.core.PerdeCizgisi]; puanlama ham ölçümle). [kopuk]: önceki noktaya çizgi çekilmez.
 */
data class LiveSample(val timeSec: Double, val shownMidi: Double?, val grade: Grade, val kopuk: Boolean = false)

/**
 * [score]: çalınacak hâli (form açılmış: tekrarlar, dolaplar, D.S./D.C. sırasıyla); [yazili]: notada yazıldığı sırayla
 * (form düzenleyici ve ölçü sayısı için).
 */
class LoadedPiece(val entry: PieceEntry, val score: Score, val yazili: Score = score) {
    var backing: BackingTrack? = null
    /** Perdesi korunarak esnetilmiş kayıtlar (tempo yüzdesi → kayıt). */
    val stretched = HashMap<Int, BackingTrack>()
    /** Ek görev 3 §4: ayrı parti kayıtları (%100) ve tempo yüzdesine göre esnetilmişleri. */
    var partiKayitlari: List<BackingTrack>? = null
    val partiEsnetilmis = HashMap<Int, List<BackingTrack>>()
}

/** Ekranın okuduğu canlı oturum verisi. Yalnızca ana iş parçacığında değiştirilir. */
class SessionView(
    val score: Score,
    val line: VoiceLine,
    val from: Double,
    val until: Double,
    val countIn: Double,
    val settings: ScoringSettings,
    /** Kulaklık yok: kendi partin çalınmıyor. */
    val speakerMode: Boolean = false,
    /** Eşliksiz söyle (K-024): başlangıç notasından sonra ses yok, tempo görsel vuruşla. */
    val esliksiz: Boolean = false,
    val vuruslar: List<com.notauyumu.core.Esliksiz.Vurus> = emptyList(),
) {
    /** Şu ana kadar gelmiş son vuruş ve üzerinden geçen süre (sn); vuruş yoksa null. */
    fun vurus(): Pair<com.notauyumu.core.Esliksiz.Vurus, Double>? =
        com.notauyumu.core.Esliksiz.simdikiVurus(vuruslar, now).takeIf { it >= 0 }?.let { vuruslar[it] to (now - vuruslar[it].t) }

    var now: Double = from - countIn
    /** Görev 4 B: çalışma ekranında gösterilecek tempo ve hız. */
    var tempoMetni: String = ""
    val raw = ArrayList<PitchSample>()
    val live = ArrayList<LiveSample>()
    /** Nota başına canlı isabet sayacı: (isabet, toplam). Anahtar: chordGroup. */
    val noteStats = HashMap<Int, IntArray>()
    var lastSungMidi: Double? = null; private set
    var lastCents: Double? = null; private set
    /** Son ölçümün eser zamanı (sn). Yeni canlı göstergede (K-082 D) ölçüm [now]'ın ~0,3–0,6 sn gerisindedir. */
    var lastSungT: Double? = null; private set
    /** Son ölçümün geldiği andaki [now]: ölçüm akışı sürüyor mu (gecikmeden bağımsız). */
    var sonKareGelisi: Double = Double.NEGATIVE_INFINITY; private set

    fun targetsAt(t: Double): List<Note> = Scorer.targetsAt(line, t)

    /** Görev 7 §5.2: yalnız çizim için perde çizgisi (50 ms ortanca + üstel yumuşatma, nota değişiminde kesilir). */
    private val cizgi = com.notauyumu.core.PerdeCizgisi()

    private val tuning = TuningTracker(maxCents = settings.maxTuningCents, kabulCent = settings.akortKabulCent)
    /** K-082 D: canlı derece (web ile aynı çekirdek sınıf; bayrak kapalıyken [Scorer.canliDerece], eski davranış). */
    private val gosterge = com.notauyumu.core.CanliGosterge(settings)

    /** K-090: canlı göstergede oturum içi gecikme kestirimi (yalnız yeni canlı göstergede; puan ham ölçümle hesaplanır). */
    private val canliKayma = if (settings.canliAlgisal != null) com.notauyumu.core.CanliKayma(line.notes) else null

    fun add(p0: PitchSample) {
        raw += p0
        // Gösterge, ölçümü kestirilen gecikmeyle eser zamanına taşır (raw değişmez)
        val p = canliKayma?.let { p0.copy(timeSec = it.ekle(p0)) } ?: p0
        val targets = targetsAt(p.timeSec)
        val m0 = p.midi
        if (settings.adaptTuning && m0 != null && targets.isNotEmpty()) {
            tuning.push(p.timeSec, targets.map { Pitch.centsOff(m0, it.midi, settings.forgiveOctave) }.minBy { abs(it) })
        }
        val grade = gosterge.derece(p.timeSec, p.midi, targets, if (settings.adaptTuning) tuning.offset() else 0.0)
        val m = p.midi
        var shown = m
        var cents: Double? = null
        var hedef: Int? = null
        if (m != null && targets.isNotEmpty()) {
            val nearest = targets.minBy { abs(Pitch.centsOff(m, it.midi, settings.forgiveOctave)) }
            hedef = nearest.chordGroup
            cents = Pitch.centsOff(m, nearest.midi, settings.forgiveOctave)
            if (settings.forgiveOctave) shown = nearest.midi + cents / 100.0
            val st = noteStats.getOrPut(nearest.chordGroup) { IntArray(2) }
            st[1]++
            if (grade == Grade.HIT) st[0]++
        } else if (targets.isNotEmpty()) {
            val st = noteStats.getOrPut(targets.first().chordGroup) { IntArray(2) }
            st[1]++
        }
        lastSungMidi = m
        lastCents = cents
        lastSungT = p.timeSec
        sonKareGelisi = now
        val nokta = cizgi.ekle(p.timeSec, shown, hedef)
        // K-090: kestirim değişince gösterge zamanı geri sıçrayabilir; oraya çizgi çekilmez
        live += LiveSample(p.timeSec, nokta.midi, grade, nokta.kopuk || (live.lastOrNull()?.let { p.timeSec < it.timeSec } ?: false))
        if (live.size > 6000) live.subList(0, 1000).clear()
    }

    fun noteAccuracy(n: Note): Double? = noteStats[n.chordGroup]?.let { if (it[1] >= 3) it[0].toDouble() / it[1] else null }

    fun measureLabelAt(t: Double): String = score.measureAt(t)?.label ?: ""

    fun progress(): Float = ((now - from) / (until - from)).toFloat().coerceIn(0f, 1f)

    fun countdown(): Int? = if (now < from) ((from - now) / (countIn / maxOf(1, beatsInCountIn())) ).toInt() + 1 else null

    private fun beatsInCountIn(): Int = score.measureAt(from)?.beats?.size?.coerceIn(2, 6) ?: 4

    fun liveCentsLabel(): String? = lastCents?.let { c -> (if (c >= 0) "+" else "−") + abs(c).roundToInt() }
}
