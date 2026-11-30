package com.notauyumu.core

import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.MusicXmlWriter
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketSes
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PaketTest {

    private fun demo(): Score {
        val f = listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }
        return MusicXmlParser.parse(f.readBytes())
    }

    private fun assertSameScore(a: Score, b: Score, eps: Double = 1e-6) {
        assertEquals(a.title, b.title)
        assertEquals(a.composer, b.composer)
        assertEquals(a.tempoBpm, b.tempoBpm, eps)
        assertEquals(a.fromRecording, b.fromRecording)
        assertEquals(a.measures.size, b.measures.size)
        a.measures.zip(b.measures).forEach { (x, y) ->
            assertEquals(x.index, y.index); assertEquals(x.label, y.label)
            assertEquals(x.startSec, y.startSec, eps); assertEquals(x.endSec, y.endSec, eps)
            assertEquals(x.beats.size, y.beats.size); assertEquals(x.quarters, y.quarters, eps)
        }
        assertEquals(a.lines.map { it.id }, b.lines.map { it.id })
        a.lines.zip(b.lines).forEach { (x, y) ->
            assertEquals(x.name, y.name); assertEquals(x.partName, y.partName)
            assertEquals(x.notes.size, y.notes.size)
            x.notes.zip(y.notes).forEach { (n, m) ->
                assertEquals(n.midi, m.midi); assertEquals(n.startSec, m.startSec, eps); assertEquals(n.durationSec, m.durationSec, eps)
                assertEquals(n.measureIndex, m.measureIndex); assertEquals(n.chordGroup, m.chordGroup); assertEquals(n.lyric, m.lyric)
            }
        }
    }

    @Test
    fun json_roundTripsTurkishTextEscapesAndNumbers() {
        val v = linkedMapOf("ad" to "Kızılcıklar \"oldu\" mu?\n\tşğüöçİ", "n" to listOf(1, -2.5, 0.000123, 1e-7, 3.0), "b" to true, "z" to null)
        val back = Json.parse(Json.write(v)) as Map<*, *>
        assertEquals(v["ad"], back["ad"])
        assertEquals(listOf(1.0, -2.5, 0.000123, 0.0, 3.0), (back["n"] as List<*>).map { (it as Number).toDouble() })
        assertEquals(true, back["b"]); assertTrue(back.containsKey("z"))
    }

    @Test
    fun scoreCodec_roundTripIsLossless() {
        val s = demo()
        val back = ScoreCodec.decode(ScoreCodec.encode(s))
        assertSameScore(s, back)
        // İkinci tur bayt bayt aynı çıktı verir (tekrarlanabilir paket)
        assertEquals(ScoreCodec.encode(s), ScoreCodec.encode(back))
    }

    @Test
    fun scoreCodec_rejectsNewerVersion() {
        val txt = ScoreCodec.encode(demo()).replace("\"surum\":1", "\"surum\":99")
        try { ScoreCodec.decode(txt); fail() } catch (e: PaketException) { assertTrue(e.message!!.contains("güncelle")) }
    }

    @Test
    fun package_exportImportGivesSameScoreAndFiles() {
        val s = demo()
        val audio = ByteArray(5000) { (it * 31).toByte() }
        val manifest = PaketManifest(
            title = "Bahar Konseri",
            createdAt = "2026-11-30T12:00:00Z",
            pieces = listOf(PaketEser(
                id = "isinma", title = s.title, composer = s.composer, tempoBpm = s.tempoBpm, voices = s.lines.map { it.name },
                scorePath = KoroPaketi.scorePathFor(0), musicXmlPath = KoroPaketi.musicXmlPathFor(0),
                audio = listOf(PaketSes(KoroPaketi.audioPathFor(0, 0, "m4a"), "audio/mp4", "Bas çalışma sesi", s.lines[3].id)),
            )),
        )
        val files = mapOf(
            KoroPaketi.scorePathFor(0) to ScoreCodec.encode(s).encodeToByteArray(),
            KoroPaketi.musicXmlPathFor(0) to MusicXmlWriter.write(s).encodeToByteArray(),
            KoroPaketi.audioPathFor(0, 0, "m4a") to audio,
        )
        val bytes = PaketZip.toBytes(manifest, files)
        val opened = PaketZip.read(bytes)
        assertEquals(manifest, opened.manifest)
        assertSameScore(s, opened.score(opened.manifest.pieces[0]))
        assertArrayEquals(audio, opened.files[KoroPaketi.audioPathFor(0, 0, "m4a")])
        // Tekrarlanabilir: aynı girdi aynı baytları üretir
        assertArrayEquals(bytes, PaketZip.toBytes(manifest, files))
    }

    @Test
    fun package_rejectsZipSlipAndForeignZip() {
        fun zip(vararg entries: Pair<String, String>): ByteArray {
            val bo = ByteArrayOutputStream()
            ZipOutputStream(bo).use { z -> for ((n, c) in entries) { z.putNextEntry(ZipEntry(n)); z.write(c.encodeToByteArray()); z.closeEntry() } }
            return bo.toByteArray()
        }
        try { PaketZip.read(zip("../kotu.txt" to "x")); fail() } catch (e: PaketException) { }
        try { PaketZip.read(zip("baska.txt" to "x")); fail() } catch (e: PaketException) { assertTrue(e.message!!.contains("Koro Paketi")) }
        try { PaketZip.read("bozuk".encodeToByteArray()); fail() } catch (e: PaketException) { }
    }

    @Test
    fun musicXmlExport_reimportsWithSamePitchesTimesAndLyrics() {
        val s = demo()
        val xml = MusicXmlWriter.write(s)
        val back = MusicXmlParser.parse(xml.encodeToByteArray())
        assertEquals(s.title, back.title)
        assertEquals(s.tempoBpm, back.tempoBpm, 1e-6)
        assertEquals(s.measures.size, back.measures.size)
        assertEquals(s.lines.map { it.name }, back.lines.map { it.name })
        s.lines.zip(back.lines).forEach { (a, b) ->
            assertEquals(a.notes.map { it.midi }, b.notes.map { it.midi })
            a.notes.zip(b.notes).forEach { (n, m) ->
                assertEquals(n.startSec, m.startSec, 1e-6)
                assertEquals(n.durationSec, m.durationSec, 1e-6)
                assertEquals(n.measureIndex, m.measureIndex)
            }
            assertEquals(a.notes.map { it.lyric }, b.notes.map { it.lyric })
        }
    }

    @Test
    fun musicXmlExport_handlesStretchedTimingTiesAndAnacrusis() {
        // Kayda göre esnetilmiş (tempo değişken) 3/4 eser, anakruz ve ölçü çizgisini aşan nota
        val ms = listOf(
            Measure(1, "0", 0.0, 0.5, listOf(0.0), 1.0),
            Measure(2, "1", 0.5, 2.0, listOf(0.5, 1.0, 1.5), 3.0),
            Measure(3, "2", 2.0, 3.8, listOf(2.0, 2.6, 3.2), 3.0), // biraz yavaşlamış
        )
        val notes = listOf(
            Note(67, 0.0, 0.5, 1, "Ey", 1),
            Note(72, 0.5, 2.1, 2, "uzun", 2), // 2. ölçüden 3. ölçünün ilk vuruşuna taşar (3 + 1 vuruş)
            Note(70, 2.6, 0.6, 3, null, 3),
            Note(69, 3.2, 0.6, 3, null, 4),
        )
        val s = Score("Esnek", null, listOf(VoiceLine("v", "Soprano", "Soprano", notes)), ms, 120.0, fromRecording = true)
        val back = MusicXmlParser.parse(MusicXmlWriter.write(s).encodeToByteArray())
        val bn = back.lines.single().notes
        assertEquals(listOf(67, 72, 70, 69), bn.map { it.midi })
        assertEquals(listOf(1, 2, 3, 3), bn.map { it.measureIndex })
        // 120 bpm sabit tempoda: çeyrek = 0.5 sn. Uzun nota 4 vuruş (bağlı) = 2.0 sn.
        assertEquals(2.0, bn[1].durationSec, 1e-6)
        assertEquals(listOf("Ey", "uzun", null, null), bn.map { it.lyric })
        assertEquals(3, back.measures.size)
    }
}
