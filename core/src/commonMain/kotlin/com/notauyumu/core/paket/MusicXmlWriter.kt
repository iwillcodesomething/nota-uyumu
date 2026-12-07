package com.notauyumu.core.paket

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * [Score]'u MusicXML 4.0 (score-partwise) olarak yazar; MuseScore ve diğer nota programları açabilir.
 *
 * Her ses hattı ayrı bir parti olur. Zamanlar ölçü içindeki vuruş saatlerine göre çeyrek notaya çevrilir
 * (kayda göre esnetilmiş tempo da doğru ölçüye düşer) ve 1/12 çeyrek ızgarasına yuvarlanır (on altılıklar
 * ve triyoleler). Ölçü çizgisini aşan ya da standart olmayan süreler bağ (tie) ile bölünür.
 */
object MusicXmlWriter {
    internal const val DIV = 12 // çeyrek nota başına bölüm

    /**
     * [anahtarKaynagi]: anahtar (sol/fa) seçimi bu eserdeki aynı kimlikli hattın notalarından yapılır (porte dilimi
     * bütün eserin anahtarını korusun diye, [com.notauyumu.core.porte.PorteDilimi]); varsayılan eserin kendisi.
     * [tempoYaz]: ilk ölçüye metronom işareti yazılsın mı.
     */
    fun write(score: Score, anahtarKaynagi: Score = score, tempoYaz: Boolean = true): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<!DOCTYPE score-partwise PUBLIC "-//Recordare//DTD MusicXML 4.0 Partwise//EN" "http://www.musicxml.org/dtds/partwise.dtd">""").append('\n')
        sb.append("""<score-partwise version="4.0">""").append('\n')
        sb.append("  <work><work-title>").append(esc(score.title)).append("</work-title></work>\n")
        sb.append("  <identification>")
        score.composer?.takeIf { it.isNotBlank() }?.let { sb.append("<creator type=\"composer\">").append(esc(it)).append("</creator>") }
        sb.append("<encoding><software>Nota Uyumu</software></encoding></identification>\n")
        sb.append("  <part-list>\n")
        score.lines.forEachIndexed { i, l ->
            sb.append("    <score-part id=\"P${i + 1}\"><part-name>").append(esc(l.name)).append("</part-name></score-part>\n")
        }
        sb.append("  </part-list>\n")
        val grid = MeasureGrid(score)
        score.lines.forEachIndexed { i, l ->
            val anahtarHatti = anahtarKaynagi.lines.firstOrNull { it.id == l.id } ?: l
            writePart(sb, "P${i + 1}", l, score, grid, anahtarHatti, tempoYaz)
        }
        sb.append("</score-partwise>\n")
        return sb.toString()
    }

    /** Ölçülerin çeyrek nota uzunlukları ve saniye → çeyrek eşlemesi. */
    internal class MeasureGrid(score: Score) {
        val measures: List<Measure> = score.measures
        val lengthQ: IntArray // bölüm cinsinden
        init {
            val secPerQ = if (score.tempoBpm > 0) 60.0 / score.tempoBpm else 0.5
            lengthQ = IntArray(measures.size) { i ->
                val m = measures[i]
                val q = when {
                    m.quarters > 0 -> m.quarters
                    m.beats.size >= 1 -> m.beats.size.toDouble()
                    else -> ((m.endSec - m.startSec) / secPerQ).coerceAtLeast(1.0)
                }
                max(1, (q * DIV).roundToInt())
            }
        }

        /** Saniyeyi (ölçü sırası 0 tabanlı, ölçü içindeki bölüm) konumuna çevirir. */
        fun locate(t: Double): Pair<Int, Int> {
            var mi = measures.indexOfLast { it.startSec <= t + 1e-6 }
            if (mi < 0) mi = 0
            val m = measures[mi]
            val len = lengthQ[mi]
            // Vuruş saatleri biliniyorsa parça parça doğrusal eşle (değişken tempo); yoksa ölçü boyunca doğrusal.
            val pts = ArrayList<Double>()
            if (m.beats.size >= 2 && abs(m.beats.first() - m.startSec) < 1e-3) pts.addAll(m.beats) else pts.add(m.startSec)
            pts.add(m.endSec)
            val segs = pts.size - 1
            var k = pts.indexOfLast { it <= t + 1e-9 }.coerceIn(0, segs - 1)
            val a = pts[k]; val b = pts[k + 1]
            val f = if (b > a) ((t - a) / (b - a)).coerceIn(0.0, 1.0) else 0.0
            val pos = ((k + f) / segs * len).roundToInt().coerceIn(0, len)
            return if (pos >= len && mi + 1 < measures.size) mi + 1 to 0 else mi to pos
        }

        fun absolute(mi: Int, pos: Int): Int { var s = 0; for (i in 0 until mi) s += lengthQ[i]; return s + pos }
        val starts: IntArray = IntArray(measures.size + 1).also { for (i in measures.indices) it[i + 1] = it[i] + lengthQ[i] }
    }

    /** [legato]: sonraki olaya bağ eğrisiyle bağlı (G5 T10); [egriBas]/[egriSon] yazım sırasında doldurulur. */
    private class Ev(val start: Int, var end: Int, val midis: List<Int>, val lyric: String?, val legato: Boolean = false) {
        var egriBas = false; var egriSon = false
    }

    private fun writePart(sb: StringBuilder, id: String, line: VoiceLine, score: Score, g: MeasureGrid, anahtarHatti: VoiceLine, tempoYaz: Boolean) {
        // Notaları (akorlar birlikte) mutlak bölüm konumlarına çevir
        val evs = line.notes.groupBy { it.chordGroup to it.startSec }.values
            .map { grp ->
                val n0 = grp.first()
                val (ms, ps) = g.locate(n0.startSec)
                val (me, pe) = g.locate(n0.endSec)
                val s = g.starts[ms] + ps
                val e = max(s + 1, g.starts[me] + pe)
                Ev(s, e, grp.map(Note::midi).distinct().sorted(), grp.firstNotNullOfOrNull { it.lyric }, grp.any { it.legato })
            }
            .sortedBy { it.start }
            .toMutableList()
        // Aynı başlangıçlı ayrı gruplar birleşsin; çakışan notalar bir sonrakinin başında kesilsin.
        val merged = ArrayList<Ev>()
        for (e in evs) {
            val last = merged.lastOrNull()
            if (last != null && last.start == e.start) {
                merged[merged.size - 1] = Ev(last.start, max(last.end, e.end), (last.midis + e.midis).distinct().sorted(), last.lyric ?: e.lyric, last.legato || e.legato)
            } else {
                if (last != null && last.end > e.start) last.end = e.start
                merged += e
            }
        }
        // Legato zinciri: ilk olayda eğri başlar, zincirin son olayında biter
        for (i in merged.indices) {
            val onceki = i > 0 && merged[i - 1].legato
            if (merged[i].legato && !onceki && i + 1 < merged.size) merged[i].egriBas = true
            if (onceki && !merged[i].legato) merged[i].egriSon = true
            if (onceki && merged[i].legato && i + 1 == merged.size) merged[i].egriSon = true
        }
        val median = anahtarHatti.notes.map { it.midi }.sorted().let { if (it.isEmpty()) 60 else it[it.size / 2] }
        val clef = when {
            median < 52 -> """<clef><sign>F</sign><line>4</line></clef>"""
            median < 62 && anahtarHatti.notes.minOfOrNull { it.midi }?.let { it < 55 } == true ->
                """<clef><sign>G</sign><line>2</line><clef-octave-change>-1</clef-octave-change></clef>"""
            else -> """<clef><sign>G</sign><line>2</line></clef>"""
        }

        sb.append("  <part id=\"").append(id).append("\">\n")
        var ei = 0
        var prevLen = -1
        for (mi in g.measures.indices) {
            val m = g.measures[mi]
            val mStart = g.starts[mi]; val mEnd = g.starts[mi + 1]
            val len = mEnd - mStart
            sb.append("    <measure number=\"").append(esc(m.label)).append("\"")
            if (mi == 0 && score.measures.size > 1 && len < g.lengthQ[1]) sb.append(" implicit=\"yes\"")
            sb.append(">\n")
            if (mi == 0 || len != prevLen) {
                sb.append("      <attributes>")
                if (mi == 0) sb.append("<divisions>").append(DIV).append("</divisions><key><fifths>0</fifths></key>")
                val (num, den) = timeSig(len, m)
                if (!(mi == 0 && score.measures.size > 1 && len < g.lengthQ[1])) {
                    sb.append("<time><beats>").append(num).append("</beats><beat-type>").append(den).append("</beat-type></time>")
                } else {
                    val (n1, d1) = timeSig(g.lengthQ[1], g.measures[1])
                    sb.append("<time><beats>").append(n1).append("</beats><beat-type>").append(d1).append("</beat-type></time>")
                }
                if (mi == 0) sb.append(clef)
                sb.append("</attributes>\n")
                prevLen = len
            }
            if (mi == 0 && tempoYaz && score.tempoBpm > 0) {
                val bpm = score.tempoBpm.roundToInt()
                sb.append("      <direction placement=\"above\"><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>")
                    .append(bpm).append("</per-minute></metronome></direction-type><sound tempo=\"").append(bpm).append("\"/></direction>\n")
            }
            var cursor = mStart
            // Önceki ölçüden taşan nota
            while (ei < merged.size && merged[ei].end <= mStart) ei++
            var k = ei
            while (cursor < mEnd) {
                val e = merged.getOrNull(k)
                if (e == null || e.start >= mEnd) { rest(sb, mEnd - cursor, cursor - mStart); cursor = mEnd; break }
                if (e.end <= cursor) { k++; continue }
                if (e.start > cursor) { rest(sb, e.start - cursor, cursor - mStart); cursor = e.start; continue }
                val segEnd = minOf(e.end, mEnd)
                val tieIn = cursor > e.start
                val tieOut = e.end > mEnd
                notes(sb, e, segEnd - cursor, cursor - mStart, tieIn, tieOut, lyric = if (!tieIn) e.lyric else null)
                cursor = segEnd
                if (e.end <= mEnd) k++
            }
            sb.append("    </measure>\n")
        }
        sb.append("  </part>\n")
    }

    private fun timeSig(len: Int, m: Measure): Pair<Int, Int> {
        val q = len.toDouble() / DIV
        val compound = m.beats.size >= 2 && abs(q / m.beats.size - 1.5) < 1e-6
        return when {
            compound -> (q * 2).roundToInt() to 8
            abs(q - q.roundToInt()) < 1e-6 -> q.roundToInt() to 4
            abs(q * 2 - (q * 2).roundToInt()) < 1e-6 -> (q * 2).roundToInt() to 8
            else -> (q * 4).roundToInt().coerceAtLeast(1) to 16
        }
    }

    /** Standart süreler (bölüm), tür, nokta, triyole. Büyükten küçüğe. */
    private data class Dur(val div: Int, val type: String, val dot: Boolean = false, val triplet: Boolean = false)
    private val DURS = listOf(
        Dur(48, "whole"), Dur(36, "half", dot = true), Dur(24, "half"), Dur(18, "quarter", dot = true), Dur(12, "quarter"),
        Dur(9, "eighth", dot = true), Dur(8, "quarter", triplet = true), Dur(6, "eighth"), Dur(4, "eighth", triplet = true),
        Dur(3, "16th"), Dur(2, "16th", triplet = true), Dur(1, "32nd", triplet = true),
    )

    /** Süreyi ölçü içindeki konuma göre standart parçalara böler. */
    private fun split(total: Int): List<Dur> {
        val out = ArrayList<Dur>()
        var left = total
        while (left > 0) {
            val d = DURS.first { it.div <= left }
            out += d; left -= d.div
        }
        return out
    }

    private fun rest(sb: StringBuilder, dur: Int, @Suppress("UNUSED_PARAMETER") pos: Int) {
        if (dur <= 0) return
        for (d in split(dur)) {
            sb.append("      <note><rest/><duration>").append(d.div).append("</duration><voice>1</voice>")
            typeTags(sb, d)
            sb.append("</note>\n")
        }
    }

    private fun notes(sb: StringBuilder, e: Ev, dur: Int, @Suppress("UNUSED_PARAMETER") pos: Int, tieIn: Boolean, tieOut: Boolean, lyric: String?) {
        val parts = split(dur)
        parts.forEachIndexed { pi, d ->
            val tStop = tieIn || pi > 0
            val tStart = tieOut || pi < parts.size - 1
            e.midis.forEachIndexed { ci, midi ->
                sb.append("      <note>")
                if (ci > 0) sb.append("<chord/>")
                pitch(sb, midi)
                sb.append("<duration>").append(d.div).append("</duration>")
                if (tStop) sb.append("<tie type=\"stop\"/>")
                if (tStart) sb.append("<tie type=\"start\"/>")
                sb.append("<voice>1</voice>")
                typeTags(sb, d, accidental(midi).takeIf { !tStop })
                val egriBas = ci == 0 && pi == 0 && !tieIn && e.egriBas
                val egriSon = ci == 0 && pi == 0 && !tieIn && e.egriSon
                if (tStop || tStart || egriBas || egriSon) {
                    sb.append("<notations>")
                    if (tStop) sb.append("<tied type=\"stop\"/>")
                    if (tStart) sb.append("<tied type=\"start\"/>")
                    if (egriSon) sb.append("<slur number=\"1\" type=\"stop\"/>")
                    if (egriBas) sb.append("<slur number=\"1\" type=\"start\"/>")
                    sb.append("</notations>")
                }
                if (ci == 0 && pi == 0 && lyric != null) {
                    val begin = lyric.length > 1 && lyric.endsWith("-")
                    val end = lyric.length > 1 && lyric.startsWith("-")
                    val syl = when { begin && end -> "middle"; begin -> "begin"; end -> "end"; else -> "single" }
                    val text = lyric.removePrefix(if (end) "-" else "").removeSuffix(if (begin) "-" else "")
                    sb.append("<lyric number=\"1\"><syllabic>").append(syl).append("</syllabic><text>").append(esc(text)).append("</text></lyric>")
                }
                sb.append("</note>\n")
            }
        }
    }

    private fun typeTags(sb: StringBuilder, d: Dur, accidental: String? = null) {
        sb.append("<type>").append(d.type).append("</type>")
        if (d.dot) sb.append("<dot/>")
        if (accidental != null) sb.append("<accidental>").append(accidental).append("</accidental>")
        if (d.triplet) sb.append("<time-modification><actual-notes>3</actual-notes><normal-notes>2</normal-notes></time-modification>")
    }

    private val STEPS = arrayOf("C" to 0, "C" to 1, "D" to 0, "E" to -1, "E" to 0, "F" to 0, "F" to 1, "G" to 0, "G" to 1, "A" to 0, "B" to -1, "B" to 0)

    private fun pitch(sb: StringBuilder, midi: Int) {
        val pc = ((midi % 12) + 12) % 12
        val (step, alter) = STEPS[pc]
        val octave = (midi - pc) / 12 - 1
        sb.append("<pitch><step>").append(step).append("</step>")
        if (alter != 0) sb.append("<alter>").append(alter).append("</alter>")
        sb.append("<octave>").append(octave).append("</octave></pitch>")
    }

    private fun accidental(midi: Int): String? = when (STEPS[((midi % 12) + 12) % 12].second) {
        1 -> "sharp"; -1 -> "flat"; else -> null
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
