package com.notauyumu.core

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node as DomNode
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class ScoreFormatException(message: String) : Exception(message)

/**
 * MusicXML (score-partwise) okuyucu. Sıkıştırılmış .mxl dosyalarını da açar.
 *
 * Desteklenenler: çoklu parti, parti içi çoklu ses (ör. tek portede S+A),
 * akorlar, bağlar (tie), şarkı sözü, tempo değişimleri, transpoze eden
 * partiler (ör. sekizlik tenor anahtarı), anakruz.
 * Bilerek yok sayılanlar: tekrar işaretleri (eser düz çalınır), süs notaları, cue notaları.
 */
object MusicXmlParser {

    private const val DEFAULT_BPM = 90.0

    /** .mxl açılmış hâlinin üst sınırı (MB); gerçek MusicXML birkaç MB olur. */
    const val MXL_EN_FAZLA_MB = 64

    /** Bozuk girdide yalnız [ScoreFormatException] fırlatır (EK2 E1: kesik .mxl, yığın taşması, sayı biçimi sızmaz). */
    fun parse(bytes: ByteArray, fallbackTitle: String = "Adsız eser"): Score = try {
        val xml = if (isZip(bytes)) extractFromMxl(bytes) else bytes
        // MusicXML varlık (ENTITY) tanımlamaz; tanımlayan dosya "milyar gülüş" türü genişleme saldırısı olabilir. Bütün
        // dosyaya bakılır (önsöz uzun yorumla doldurulabilir); UTF-16 dosyada sıfır baytlar atlanarak.
        if (varlikTanimiVar(xml)) throw ScoreFormatException("Dosya okunamadı: geçerli bir MusicXML değil.")
        parseXml(xml, fallbackTitle)
    } catch (e: ScoreFormatException) {
        throw e
    } catch (e: java.io.IOException) {
        throw ScoreFormatException(".mxl arşivi okunamadı; dosya bozuk ya da yarım inmiş olabilir.")
    } catch (e: Exception) {
        throw ScoreFormatException("Dosya okunamadı: geçerli bir MusicXML değil (${e.javaClass.simpleName}).")
    } catch (e: StackOverflowError) {
        throw ScoreFormatException("Dosya okunamadı: geçerli bir MusicXML değil (çok derin yapı).")
    }

    fun parse(stream: InputStream, fallbackTitle: String = "Adsız eser"): Score =
        parse(stream.readBytes(), fallbackTitle)

    /** "<!ENTITY" dizisi dosyanın herhangi bir yerinde var mı (sıfır baytlar yok sayılır: UTF-16 da yakalanır). */
    internal fun varlikTanimiVar(b: ByteArray): Boolean {
        val aranan = "<!ENTITY".encodeToByteArray()
        var k = 0
        for (x in b) {
            if (x == 0.toByte()) continue
            k = if (x == aranan[k]) k + 1 else if (x == aranan[0]) 1 else 0
            if (k == aranan.size) return true
        }
        return false
    }

    private fun isZip(b: ByteArray) = b.size > 4 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()

    private fun extractFromMxl(bytes: ByteArray): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var toplam = 0L
            val sinir = MXL_EN_FAZLA_MB * 1024L * 1024L
            val parca = ByteArray(64 * 1024)
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.isDirectory) continue
                if (entries.size >= 1000) throw ScoreFormatException(".mxl dosyası çok büyük: içinde çok fazla dosya var.")
                val buf = java.io.ByteArrayOutputStream()
                while (true) {
                    val n = zip.read(parca)
                    if (n < 0) break
                    toplam += n
                    if (toplam > sinir) throw ScoreFormatException(".mxl dosyası çok büyük (açılmış hâli $MXL_EN_FAZLA_MB MB üstü).")
                    buf.write(parca, 0, n)
                }
                entries[e.name] = buf.toByteArray()
            }
        }
        val container = entries["META-INF/container.xml"]
        if (container != null) {
            val doc = buildDocument(container)
            val path = doc.getElementsByTagName("rootfile").let { if (it.length > 0) (it.item(0) as Element).getAttribute("full-path") else "" }
            entries[path]?.let { return it }
        }
        return entries.entries.firstOrNull { (name, _) ->
            !name.startsWith("META-INF") && (name.endsWith(".xml") || name.endsWith(".musicxml"))
        }?.value ?: throw ScoreFormatException(".mxl arşivinin içinde nota dosyası bulunamadı.")
    }

    private fun buildDocument(bytes: ByteArray): Document {
        val f = DocumentBuilderFactory.newInstance()
        f.isNamespaceAware = false
        f.isValidating = false
        // Dış DTD indirmeyi kapat (internet gerektirmesin, güvenli olsun). Android bazı özellikleri desteklemez.
        for ((feature, value) in listOf(
            "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
        )) runCatching { f.setFeature(feature, value) }
        val builder = f.newDocumentBuilder()
        builder.setEntityResolver { _, _ -> InputSource(StringReader("")) }
        builder.setErrorHandler(object : org.xml.sax.ErrorHandler {
            override fun warning(e: org.xml.sax.SAXParseException) {}
            override fun error(e: org.xml.sax.SAXParseException) { throw e }
            override fun fatalError(e: org.xml.sax.SAXParseException) { throw e }
        })
        return try {
            builder.parse(ByteArrayInputStream(bytes))
        } catch (e: Exception) {
            throw ScoreFormatException("Dosya okunamadı: geçerli bir MusicXML değil.")
        }
    }

    // ---------------------------------------------------------------------

    private data class RawNote(
        val partIndex: Int,
        val voice: String,
        val midi: Int,
        val startQ: Double,
        var durQ: Double,
        val measureIndex: Int,
        var lyric: String?,
        /** Bu notada başlayan / biten bağ eğrisi (`<slur>`) sayısı (G5 T10). */
        var slurBas: Int = 0,
        var slurSon: Int = 0,
    )

    private data class RawMeasure(val label: String, val startQ: Double, val lengthQ: Double, val beats: Int, val beatType: Int)

    private fun parseXml(bytes: ByteArray, fallbackTitle: String): Score {
        val doc = buildDocument(bytes)
        val root = doc.documentElement
        if (root.tagName == "score-timewise") throw ScoreFormatException("score-timewise biçimi desteklenmiyor; MuseScore'dan yeniden MusicXML olarak dışa aktarın.")
        if (root.tagName != "score-partwise") throw ScoreFormatException("Bu bir MusicXML nota dosyası değil.")

        val title = listOf(
            root.child("work")?.child("work-title")?.text(),
            root.child("movement-title")?.text(),
            root.children("credit").flatMap { it.children("credit-words") }.firstOrNull()?.text(),
        ).firstOrNull { !it.isNullOrBlank() }?.trim() ?: fallbackTitle

        val composer = root.child("identification")?.children("creator")
            ?.firstOrNull { it.getAttribute("type") == "composer" }?.text()?.trim()?.takeIf { it.isNotEmpty() }

        val partNames = LinkedHashMap<String, String>()
        root.child("part-list")?.children("score-part")?.forEachIndexed { i, sp ->
            val name = sp.child("part-name")?.text()?.trim().orEmpty()
            val abbr = sp.child("part-abbreviation")?.text()?.trim().orEmpty()
            partNames[sp.getAttribute("id")] = when {
                name.isNotEmpty() && !name.equals("MusicXML Part", true) -> name
                abbr.isNotEmpty() -> abbr
                else -> "Parti ${i + 1}"
            }
        }

        val parts = root.children("part")
        if (parts.isEmpty()) throw ScoreFormatException("Notada hiç parti yok.")

        val raw = ArrayList<RawNote>()
        val tempos = sortedMapOf<Double, Double>()
        val isaretler = TempoIsaretleri()
        var canonicalMeasures: List<RawMeasure> = emptyList()

        parts.forEachIndexed { partIndex, part ->
            val measures = parsePart(part, partIndex, raw, tempos, isaretler)
            if (partIndex == 0) canonicalMeasures = measures
        }
        if (canonicalMeasures.isEmpty()) throw ScoreFormatException("Notada ölçü bulunamadı.")

        val tempoMap = TempoMap(isaretler.uygula(tempos, canonicalMeasures.map { it.startQ to it.startQ + it.lengthQ }))

        val measures = canonicalMeasures.mapIndexed { i, m ->
            val beatQ = if (m.beatType == 8 && m.beats % 3 == 0 && m.beats > 3) 1.5 else 4.0 / m.beatType
            val beats = ArrayList<Double>()
            var q = m.startQ
            while (q < m.startQ + m.lengthQ - 1e-6) { beats += tempoMap.toSec(q); q += beatQ }
            Measure(i + 1, m.label, tempoMap.toSec(m.startQ), tempoMap.toSec(m.startQ + m.lengthQ), beats, m.lengthQ)
        }

        val lines = buildLines(raw, parts.map { partNames[it.getAttribute("id")] ?: "Parti" }, tempoMap)
        if (lines.isEmpty()) throw ScoreFormatException("Notada söylenebilecek perdeli nota bulunamadı.")

        return Score(title, composer, lines, measures, tempoMap.initialBpm)
    }

    private fun parsePart(part: Element, partIndex: Int, out: MutableList<RawNote>, tempos: MutableMap<Double, Double>, isaretler: TempoIsaretleri): List<RawMeasure> {
        var divisions = 1.0
        var beats = 4
        var beatType = 4
        var transpose = 0
        var cursor = 0.0
        val measures = ArrayList<RawMeasure>()
        // Bağ (tie) devam eden notalar: anahtar = ses + perde
        val openTies = HashMap<String, RawNote>()

        for ((mi, measure) in part.children("measure").withIndex()) {
            val measureStart = cursor
            var maxPos = cursor
            var lastNoteStart = cursor

            for (el in measure.elementChildren()) {
                when (el.tagName) {
                    "attributes" -> {
                        el.child("divisions")?.text()?.toDoubleOrNull()?.let { if (it > 0) divisions = it }
                        el.child("time")?.let { t ->
                            t.child("beats")?.text()?.trim()?.split('+')?.sumOf { it.toIntOrNull() ?: 0 }?.takeIf { it > 0 }?.let { beats = it }
                            t.child("beat-type")?.text()?.trim()?.toIntOrNull()?.takeIf { it > 0 }?.let { beatType = it }
                        }
                        el.child("transpose")?.let { tr ->
                            transpose = (tr.child("chromatic")?.text()?.trim()?.toIntOrNull() ?: 0) +
                                12 * (tr.child("octave-change")?.text()?.trim()?.toIntOrNull() ?: 0)
                        }
                    }
                    "direction" -> {
                        val offsetQ = (el.child("offset")?.text()?.toDoubleOrNull() ?: 0.0) / divisions
                        val soundTempo = el.child("sound")?.getAttribute("tempo")?.toDoubleOrNull()
                        val metronome = el.children("direction-type").firstNotNullOfOrNull { it.child("metronome") }?.let(::metronomeToQuarterBpm)
                        val acik = (soundTempo ?: metronome)?.takeIf { it in 10.0..400.0 }
                        acik?.let { tempos.putIfAbsent(cursor + offsetQ, it) }
                        // Sözlü işaretler (UYUM #186): Andante, rit., a tempo… Sayılı tempo varsa sözcük yalnız yavaşlama/dönüş için okunur.
                        val sozler = el.children("direction-type").flatMap { it.children("words") }.joinToString(" ") { it.text() }
                        if (sozler.isNotBlank()) isaretler.soz(cursor + offsetQ, sozler, acik != null)
                    }
                    "sound" -> el.getAttribute("tempo").toDoubleOrNull()?.takeIf { it in 10.0..400.0 }?.let { tempos.putIfAbsent(cursor, it) }
                    "backup" -> cursor -= (el.child("duration")?.text()?.toDoubleOrNull() ?: 0.0) / divisions
                    "forward" -> { cursor += (el.child("duration")?.text()?.toDoubleOrNull() ?: 0.0) / divisions; maxPos = maxOf(maxPos, cursor) }
                    "note" -> {
                        if (el.child("grace") != null) continue
                        val durQ = (el.child("duration")?.text()?.toDoubleOrNull() ?: 0.0) / divisions
                        val isChord = el.child("chord") != null
                        val start = if (isChord) lastNoteStart else cursor
                        if (el.child("notations")?.child("fermata") != null && durQ > 0) isaretler.fermata(start, durQ)
                        if (!isChord) { lastNoteStart = cursor; cursor += durQ }
                        maxPos = maxOf(maxPos, cursor)
                        if (el.child("cue") != null) continue
                        val pitch = el.child("pitch") ?: continue // sus veya perdesiz vurmalı
                        val midi = Pitch.fromStep(
                            pitch.child("step")?.text() ?: continue,
                            pitch.child("alter")?.text()?.trim()?.toDoubleOrNull()?.toInt() ?: 0,
                            pitch.child("octave")?.text()?.trim()?.toIntOrNull() ?: continue,
                        ) + transpose
                        val voice = el.child("voice")?.text()?.trim()?.ifEmpty { null } ?: "1"
                        val ties = el.children("tie").map { it.getAttribute("type") } +
                            (el.child("notations")?.children("tied")?.map { it.getAttribute("type") } ?: emptyList())
                        val lyric = el.children("lyric").firstOrNull { it.getAttribute("number").let { n -> n.isEmpty() || n == "1" } }
                            ?.let(::lyricText)
                        val slurs = el.children("notations").flatMap { it.children("slur") }.map { it.getAttribute("type") }
                        val sBas = slurs.count { it == "start" }; val sSon = slurs.count { it == "stop" }
                        val key = "$voice/$midi"
                        val pending = openTies[key]
                        if ("stop" in ties && pending != null && kotlin.math.abs(pending.startQ + pending.durQ - start) < 1e-3) {
                            pending.durQ += durQ
                            pending.slurBas += sBas; pending.slurSon += sSon
                            if ("start" !in ties) openTies.remove(key)
                        } else {
                            val n = RawNote(partIndex, voice, midi, start, durQ, mi + 1, lyric, sBas, sSon)
                            if (durQ > 0) out += n
                            if ("start" in ties) openTies[key] = n else openTies.remove(key)
                        }
                    }
                }
            }
            val nominal = beats * 4.0 / beatType
            var length = maxPos - measureStart
            if (length < 1e-6) length = nominal
            val implicit = measure.getAttribute("implicit") == "yes"
            if (!implicit && mi > 0 && length < nominal - 1e-6) length = nominal // eksik doldurulmuş ölçü
            measures += RawMeasure(measure.getAttribute("number").ifEmpty { "${mi + 1}" }, measureStart, length, beats, beatType)
            cursor = measureStart + length
        }
        return measures
    }

    private fun metronomeToQuarterBpm(m: Element): Double? {
        val perMinute = m.child("per-minute")?.text()?.trim()?.toDoubleOrNull() ?: return null
        val unitQ = when (m.child("beat-unit")?.text()?.trim()) {
            "whole" -> 4.0; "half" -> 2.0; "quarter" -> 1.0; "eighth" -> 0.5; "16th" -> 0.25
            else -> 1.0
        } * (if (m.child("beat-unit-dot") != null) 1.5 else 1.0)
        return perMinute * unitQ
    }

    private fun lyricText(l: Element): String? {
        val text = l.children("text").joinToString("") { it.text() }.trim()
        if (text.isEmpty()) return null
        return when (l.child("syllabic")?.text()?.trim()) {
            "begin" -> "$text-"
            "middle" -> "-$text-"
            "end" -> "-$text"
            else -> text
        }
    }

    /**
     * Sıralı notaların (başlayan, biten bağ eğrisi sayısı) çiftlerinden legato bayrakları (G5 T10): bir nota, kendisinden
     * sonra kapanan bir eğrinin içindeyse sonraki notaya bağlıdır. Bitiş en yakın açık başlangıçla eşlenir (eğri
     * numaraları kullanılmaz; homr da numara vermez). Aynı notada biten ve yeni başlayan eğri zinciri sürdürür.
     * Kapanmayan başlangıç, eşleşmeyen bitiş ve [enUzun] notadan uzun eğri yok sayılır (OMR'nin kaçırdığı bitiş eserin
     * geri kalanını legato yapmasın).
     */
    fun legatoBayraklari(egriler: List<Pair<Int, Int>>, enUzun: Int = Int.MAX_VALUE): List<Boolean> {
        val out = BooleanArray(egriler.size)
        val acik = ArrayList<Int>()
        for ((i, e) in egriler.withIndex()) {
            repeat(e.second) {
                val b = acik.removeLastOrNull() ?: return@repeat
                if (i - b <= enUzun) for (k in b until i) out[k] = true
            }
            repeat(e.first) { acik += i }
        }
        return out.toList()
    }

    private fun buildLines(raw: List<RawNote>, partNames: List<String>, tempo: TempoMap): List<VoiceLine> {
        val result = ArrayList<VoiceLine>()
        var chordCounter = 0
        raw.groupBy { it.partIndex }.toSortedMap().forEach { (pi, notes) ->
            val byVoice = notes.groupBy { it.voice }
                .entries.sortedByDescending { e -> e.value.map { it.midi }.average() }
            byVoice.forEachIndexed { vi, (voice, vNotes) ->
                val partName = partNames.getOrElse(pi) { "Parti ${pi + 1}" }
                val name = when {
                    byVoice.size == 1 -> partName
                    byVoice.size == 2 -> "$partName, ${if (vi == 0) "üst" else "alt"} ses"
                    else -> "$partName, ${vi + 1}. ses"
                }
                val sorted = vNotes.sortedWith(compareBy({ it.startQ }, { -it.midi }))
                val mapped = ArrayList<Note>(sorted.size)
                var lastStart = Double.NaN
                val legato = legatoBayraklari(sorted.map { it.slurBas to it.slurSon })
                for ((i, n) in sorted.withIndex()) {
                    if (n.startQ != lastStart) { chordCounter++; lastStart = n.startQ }
                    val s = tempo.toSec(n.startQ)
                    mapped += Note(n.midi, s, tempo.toSec(n.startQ + n.durQ) - s, n.measureIndex, n.lyric, chordCounter, legato[i])
                }
                result += VoiceLine("p$pi-v$voice", name, partName, mapped)
            }
        }
        return result
    }
}

/**
 * Sayısız tempo işaretleri (UYUM #186): sözlü tempo (Andante…), rit./rall. ve a tempo, fermata. Sayılı tempo
 * (♩ = N, `sound tempo`) her zaman önceliklidir; sözlü tempo yalnız o noktada sayılı tempo yoksa kullanılır.
 */
class TempoIsaretleri {
    private val sozlu = sortedMapOf<Double, Double>()
    private val yavaslama = sortedSetOf<Double>()
    private val donus = sortedSetOf<Double>()
    private val fermatalar = sortedMapOf<Double, Double>()

    internal fun soz(q: Double, metin: String, sayiliVar: Boolean) {
        val m = metin.lowercase().replace(Regex("\\s+"), " ").trim()
        when {
            Regex("\\b(rit|ritard|ritardando|rall|rallentando|allarg|allargando|riten|ritenuto)\\b").containsMatchIn(m) -> yavaslama += q
            Regex("\\b(a tempo|tempo i|tempo primo)\\b").containsMatchIn(m) -> donus += q
            !sayiliVar -> sozluTempo(m)?.let { sozlu.putIfAbsent(q, it) }
        }
    }

    internal fun fermata(q: Double, sureQ: Double) { fermatalar[q] = maxOf(fermatalar[q] ?: 0.0, sureQ) }

    /** [sayili]: sayılı tempo noktaları; [olculer]: (başlangıç, bitiş) çeyrek. Sonuç: tempo noktaları (çeyrek → bpm). */
    internal fun uygula(sayili: Map<Double, Double>, olculer: List<Pair<Double, Double>>): Map<Double, Double> {
        val t = java.util.TreeMap<Double, Double>(sayili)
        for ((q, bpm) in sozlu) if (t.keys.none { kotlin.math.abs(it - q) < 1e-6 }) t[q] = bpm
        if (yavaslama.isEmpty() && donus.isEmpty() && fermatalar.isEmpty()) return t
        // Başlangıç temposu sabitlenir (ilk işaret yavaşlama ya da fermata olsa bile eserin temposu o olmaz)
        if (t.isEmpty() || t.firstKey() > 1e-9) t[0.0] = t.firstEntry()?.value ?: 90.0
        val temel = java.util.TreeMap<Double, Double>(t) // a tempo için yavaşlamadan önceki tempo
        fun anda(m: java.util.TreeMap<Double, Double>, q: Double) = m.floorEntry(q + 1e-9)?.value ?: m.firstEntry()?.value ?: 90.0
        val sonQ = olculer.lastOrNull()?.second ?: 0.0
        for (q0 in yavaslama) {
            val b = anda(t, q0)
            // Yavaşlama işaretli ölçünün ve bir sonrakinin sonuna kadar; daha önce gelen tempo değişimi ya da a tempo keser
            val oi = olculer.indexOfFirst { q0 >= it.first - 1e-9 && q0 < it.second - 1e-9 }
            val tavan = if (oi >= 0) olculer[minOf(olculer.size - 1, oi + 1)].second else minOf(sonQ, q0 + 8)
            val kesen = (t.keys.filter { it > q0 + 1e-6 } + donus.filter { it > q0 + 1e-6 }).minOrNull()
            val q1 = minOf(tavan, kesen ?: tavan)
            if (q1 - q0 < 0.5) continue
            val adimSay = maxOf(1, ((q1 - q0) / 0.5).toInt())
            for (i in 0 until adimSay) {
                val q = q0 + (q1 - q0) * i / adimSay
                t[q] = b * (1 - YAVASLAMA * (i + 1).toDouble() / adimSay)
            }
            // Kesen sayılı tempo yoksa ve sonra a tempo gelirse eski tempoya dönülür (aşağıda)
        }
        for (q in donus) if (t.keys.none { kotlin.math.abs(it - q) < 1e-6 && sayili.containsKey(it) }) t[q] = anda(temel, q)
        for ((q, d) in fermatalar) {
            val b = anda(t, q)
            val son = anda(t, q + d - 1e-6)
            // Tutuş: notanın süresi iki katına çıkar (yarı tempo), bitince eski tempo
            if (t.keys.none { it > q + 1e-6 && it < q + d - 1e-6 }) {
                t[q] = b / 2
                if (!t.containsKey(q + d)) t[q + d] = son
            }
        }
        return t
    }

    companion object {
        /** rit. sonunda tempo bu oranda düşer. */
        const val YAVASLAMA = 0.25

        private val TERIMLER = listOf(
            "larghetto" to 63.0, "largo" to 50.0, "grave" to 40.0, "lento" to 52.0, "adagietto" to 72.0, "adagio" to 66.0,
            "andantino" to 92.0, "andante" to 80.0, "moderato" to 108.0, "allegretto" to 112.0, "allegro" to 132.0,
            "vivace" to 160.0, "presto" to 180.0, "prestissimo" to 200.0,
            "çok ağır" to 50.0, "ağır" to 66.0, "orta" to 100.0, "çabuk" to 132.0, "hızlı" to 132.0,
        )

        /** Sözlü tempo (ilk tanınan terim; "Allegro moderato" → allegro). Tanınmazsa null. */
        fun sozluTempo(m: String): Double? = TERIMLER
            .mapNotNull { (ad, bpm) -> Regex("(^|[^\\p{L}])${Regex.escape(ad)}([^\\p{L}]|$)").find(m)?.let { it.range.first to bpm } }
            .minByOrNull { it.first }?.second
    }
}

/** Çeyrek nota konumunu saniyeye çevirir; tempo değişimlerini hesaba katar. */
internal class TempoMap(changes: Map<Double, Double>) {
    private val points: List<Pair<Double, Double>>
    val initialBpm: Double

    init {
        val list = changes.entries.sortedBy { it.key }.map { it.key to it.value }.toMutableList()
        initialBpm = list.firstOrNull()?.second ?: 90.0
        if (list.isEmpty() || list[0].first > 1e-9) list.add(0, 0.0 to initialBpm)
        points = list
    }

    fun toSec(q: Double): Double {
        var sec = 0.0
        for (i in points.indices) {
            val (startQ, bpm) = points[i]
            val endQ = points.getOrNull(i + 1)?.first ?: Double.MAX_VALUE
            if (q <= startQ) break
            sec += (minOf(q, endQ) - startQ) * 60.0 / bpm
            if (q <= endQ) break
        }
        if (q < 0) sec = q * 60.0 / points[0].second
        return sec
    }
}

// --- küçük DOM yardımcıları ---
internal fun Element.elementChildren(): List<Element> {
    val out = ArrayList<Element>()
    val nl = childNodes
    for (i in 0 until nl.length) { val n = nl.item(i); if (n.nodeType == DomNode.ELEMENT_NODE) out += n as Element }
    return out
}
internal fun Element.children(tag: String): List<Element> = elementChildren().filter { it.tagName == tag }
internal fun Element.child(tag: String): Element? = elementChildren().firstOrNull { it.tagName == tag }
internal fun Element.text(): String = textContent ?: ""
