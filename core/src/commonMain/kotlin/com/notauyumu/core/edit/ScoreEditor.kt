package com.notauyumu.core.edit

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import kotlin.math.max
import kotlin.math.min

/**
 * Nota düzeltme işlemleri. Hepsi saf işlevdir: yeni bir [Score] döner, girdiyi değiştirmez (geri alma kolay).
 *
 * Zamanlama kayda göre yapılmış olabileceği için hiçbir işlem sonraki notaları kaydırmaz; süre değişince
 * nota yalnızca uzar/kısalır ve bir sonraki notanın başında (ya da eser sonunda) kesilir.
 */
object ScoreEditor {
    const val MIN_MIDI = 28   // Mi1
    const val MAX_MIDI = 96   // Do7

    /** Notanın yeri: parti id'si + parti içindeki sıra. */
    data class Ref(val lineId: String, val index: Int)

    private fun Score.line(id: String): VoiceLine = lines.first { it.id == id }

    private fun Score.withLine(l: VoiceLine): Score = copy(lines = lines.map { if (it.id == l.id) l else it })

    fun note(s: Score, r: Ref): Note? = s.lines.firstOrNull { it.id == r.lineId }?.notes?.getOrNull(r.index)

    /** Perdeyi [semitones] kadar kaydırır (yarım ses ±1, oktav ±12). Akor üyeleri ayrı ayrı düzeltilir. */
    fun shift(s: Score, r: Ref, semitones: Int): Score {
        val l = s.line(r.lineId)
        val n = l.notes[r.index]
        val m = (n.midi + semitones).coerceIn(MIN_MIDI, MAX_MIDI)
        return s.withLine(l.copy(notes = l.notes.toMutableList().also { it[r.index] = n.copy(midi = m) }))
    }

    /** Notanın vuruş uzunluğu (sn): içinde bulunduğu ölçünün vuruş aralığı. */
    fun beatSec(s: Score, n: Note): Double {
        val m = s.measures.getOrNull(n.measureIndex - 1) ?: return 0.5
        val b = m.beats
        if (b.size >= 2) {
            val k = b.indexOfLast { it <= n.startSec + 1e-6 }.coerceAtLeast(0)
            return if (k + 1 < b.size) b[k + 1] - b[k] else m.endSec - b[k]
        }
        return if (m.quarters > 0) (m.endSec - m.startSec) / m.quarters else (m.endSec - m.startSec) / max(1, b.size)
    }

    /** Süreyi [factor] ile çarpar (×2, ×0,5, ×1,5). Bir sonraki notaya ya da eser sonuna taşmaz. */
    fun scaleDuration(s: Score, r: Ref, factor: Double): Score {
        val l = s.line(r.lineId)
        val n = l.notes[r.index]
        val want = n.durationSec * factor
        val limit = nextStart(l, n) ?: s.durationSec
        val d = max(0.05, min(want, limit - n.startSec))
        // Aynı akordaki diğer notalar da aynı süreyi alır
        return s.withLine(l.copy(notes = l.notes.map { if (it.chordGroup == n.chordGroup && it.startSec == n.startSec) it.copy(durationSec = d) else it }))
    }

    private fun nextStart(l: VoiceLine, n: Note): Double? =
        l.notes.filter { it.startSec > n.startSec + 1e-6 }.minOfOrNull { it.startSec }

    fun delete(s: Score, r: Ref): Score {
        val l = s.line(r.lineId)
        return s.withLine(l.copy(notes = l.notes.filterIndexed { i, _ -> i != r.index }))
    }

    /**
     * Seçili notadan sonra, onun bittiği yere aynı perde ve sürede yeni nota ekler; arada yer yoksa
     * notayı ikiye böler. Yeni notanın yeri döner.
     */
    fun insertAfter(s: Score, r: Ref): Pair<Score, Ref> {
        val l = s.line(r.lineId)
        val n = l.notes[r.index]
        val next = nextStart(l, n) ?: s.durationSec
        val gap = next - n.endSec
        val group = (s.lines.flatMap { it.notes }.maxOfOrNull { it.chordGroup } ?: 0) + 1
        val (first, added) = if (gap >= 0.1) {
            n to Note(n.midi, n.endSec, min(n.durationSec, gap), measureOf(s, n.endSec), null, group)
        } else {
            val half = n.durationSec / 2
            n.copy(durationSec = half) to Note(n.midi, n.startSec + half, half, measureOf(s, n.startSec + half), null, group)
        }
        val notes = l.notes.toMutableList()
        notes[r.index] = first
        notes += added
        val sorted = notes.sortedWith(compareBy({ it.startSec }, { -it.midi }))
        return s.withLine(l.copy(notes = sorted)) to Ref(l.id, sorted.indexOf(added))
    }

    /** Boş bir ölçünün ilk vuruşuna, bir vuruş uzunluğunda nota ekler. Perde, partinin ortalamasına yakın seçilir. */
    fun insertInMeasure(s: Score, lineId: String, measureIndex: Int): Pair<Score, Ref> {
        val l = s.line(lineId)
        val m: Measure = s.measures[measureIndex - 1]
        val beat = if (m.beats.size >= 2) m.beats[1] - m.beats[0] else (m.endSec - m.startSec) / max(1, m.beats.size)
        val start = l.notes.filter { it.measureIndex == measureIndex }.maxOfOrNull { it.endSec }?.takeIf { it < m.endSec - 0.05 } ?: m.startSec
        val next = l.notes.filter { it.startSec > start + 1e-6 }.minOfOrNull { it.startSec } ?: s.durationSec
        val dur = max(0.05, min(beat, min(m.endSec, next) - start))
        val midi = l.notes.map { it.midi }.sorted().let { if (it.isEmpty()) 60 else it[it.size / 2] }
        val group = (s.lines.flatMap { it.notes }.maxOfOrNull { it.chordGroup } ?: 0) + 1
        val added = Note(midi, start, dur, measureIndex, null, group)
        val sorted = (l.notes + added).sortedWith(compareBy({ it.startSec }, { -it.midi }))
        return s.withLine(l.copy(notes = sorted)) to Ref(l.id, sorted.indexOf(added))
    }

    private fun measureOf(s: Score, t: Double): Int =
        s.measures.indexOfLast { it.startSec <= t + 1e-6 }.coerceAtLeast(0) + 1

    /**
     * Partinin rolünü değiştirir: eşlik (piyano; söylenmez, puanlanmaz, isteğe bağlı çalınır) ya da ses partisi.
     * Ses partisine dönen eşliğe [newName] adı verilir.
     */
    fun setAccompaniment(s: Score, lineId: String, accompaniment: Boolean, newName: String? = null): Score {
        val l = s.line(lineId)
        if (l.accompaniment == accompaniment) return s
        val updated = if (accompaniment) l.copy(partName = VoiceLine.ACCOMPANIMENT, name = if (l.name.startsWith("Piyano")) l.name else "Piyano, ${l.name}")
        else l.copy(partName = newName ?: l.name.removePrefix("Piyano, ").removePrefix("Piyano · "), name = newName ?: l.name.removePrefix("Piyano, ").removePrefix("Piyano · "))
        return s.withLine(updated)
    }

    /** Bir partinin [measureIndex] ölçüsündeki notalarının sıraları. */
    fun notesInMeasure(s: Score, lineId: String, measureIndex: Int): List<Int> =
        s.line(lineId).notes.withIndex().filter { it.value.measureIndex == measureIndex }.map { it.index }
}
