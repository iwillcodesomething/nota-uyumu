package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MusicXmlParserTest {

    private fun demoBytes(): ByteArray {
        val candidates = listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml")
        return candidates.map(::File).first { it.exists() }.readBytes()
    }

    @Test
    fun demoChorale_hasFourVoicesWithCorrectPitchesAndTiming() {
        val s = MusicXmlParser.parse(demoBytes())
        assertEquals("Isınma Korali", s.title)
        assertEquals("Nota Uyumu", s.composer)
        assertEquals(listOf("Soprano", "Alto", "Tenor", "Bas"), s.lines.map { it.name })
        assertEquals(72.0, s.tempoBpm, 1e-9)
        assertEquals(8, s.measures.size)
        assertEquals("süre 32 vuruş @72", 32 * 60.0 / 72, s.durationSec, 1e-6)
        val sop = s.lines[0]
        assertEquals(15, sop.notes.size)
        assertEquals(76, sop.notes[0].midi) // Mi5
        assertEquals("Hep", sop.notes[0].lyric)
        assertEquals("a-", sop.notes[2].lyric)
        // Tenor sekizlik anahtarda yazılı; transpoze uygulanınca ilk nota Sol4 (67) çalmalı
        assertEquals(67, s.lines[2].notes[0].midi)
        assertEquals(48, s.lines[3].notes[0].midi) // Do3
        assertEquals(4, s.measures[0].beats.size)
        assertEquals(8, s.lines[0].notes.last().measureIndex)
    }

    private fun closedScore(): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <score-partwise version="3.1">
          <movement-title>Kapalı Partisyon</movement-title>
          <part-list><score-part id="A"><part-name>Kadınlar</part-name></score-part></part-list>
          <part id="A">
            <measure number="0" implicit="yes">
              <attributes><divisions>4</divisions><time><beats>3</beats><beat-type>4</beat-type></time></attributes>
              <sound tempo="60"/>
              <note><pitch><step>G</step><octave>4</octave></pitch><duration>4</duration><voice>1</voice></note>
              <backup><duration>4</duration></backup>
              <note><pitch><step>E</step><octave>4</octave></pitch><duration>4</duration><voice>2</voice></note>
            </measure>
            <measure number="1">
              <note><pitch><step>C</step><octave>5</octave></pitch><duration>8</duration><tie type="start"/><voice>1</voice><lyric><text>uzun</text></lyric></note>
              <note><pitch><step>C</step><octave>5</octave></pitch><duration>4</duration><tie type="stop"/><voice>1</voice></note>
              <backup><duration>12</duration></backup>
              <note><pitch><step>F</step><alter>1</alter><octave>4</octave></pitch><duration>4</duration><voice>2</voice></note>
              <note><chord/><pitch><step>A</step><octave>4</octave></pitch><duration>4</duration><voice>2</voice></note>
              <note><rest/><duration>4</duration><voice>2</voice></note>
              <note><grace/><pitch><step>D</step><octave>4</octave></pitch><voice>2</voice></note>
              <note><pitch><step>E</step><octave>4</octave></pitch><duration>4</duration><voice>2</voice></note>
            </measure>
            <measure number="2">
              <direction><direction-type><metronome><beat-unit>half</beat-unit><per-minute>60</per-minute></metronome></direction-type></direction>
              <note><pitch><step>B</step><alter>-1</alter><octave>4</octave></pitch><duration>12</duration><voice>1</voice></note>
              <backup><duration>12</duration></backup>
              <note><pitch><step>D</step><octave>4</octave></pitch><duration>12</duration><voice>2</voice></note>
            </measure>
          </part>
        </score-partwise>
    """.trimIndent()

    @Test
    fun closedScore_splitsVoicesMergesTiesHandlesChordsPickupAndTempoChange() {
        val s = MusicXmlParser.parse(closedScore().toByteArray())
        assertEquals("Kapalı Partisyon", s.title)
        assertEquals(listOf("Kadınlar, üst ses", "Kadınlar, alt ses"), s.lines.map { it.name })
        val upper = s.lines[0].notes
        assertEquals(listOf(67, 72, 70), upper.map { it.midi })
        // Anakruz 1 vuruş (1 sn @60), bağlı Do5 3 vuruş = 3 sn
        assertEquals(1.0, upper[1].startSec, 1e-9)
        assertEquals(3.0, upper[1].durationSec, 1e-9)
        assertEquals("uzun", upper[1].lyric)
        // 2. ölçüde tempo yarım=60 -> çeyrek=120: 3 vuruş = 1.5 sn
        assertEquals(4.0, upper[2].startSec, 1e-9)
        assertEquals(1.5, upper[2].durationSec, 1e-9)
        val lower = s.lines[1].notes
        // Akor (Fa#4 + La4) aynı grupta; süs notası atlandı; sus atlandı
        assertEquals(listOf(64, 69, 66, 64, 62), lower.map { it.midi })
        assertEquals(lower[1].chordGroup, lower[2].chordGroup)
        assertEquals(3.0, lower[3].startSec, 1e-9)
        assertEquals(3, s.measures.size)
        assertEquals("0", s.measures[0].label)
        assertEquals(1, s.measures[0].beats.size)
        assertEquals(5.5, s.durationSec, 1e-9)
    }

    @Test
    fun compressedMxl_isOpenedThroughContainer() {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry("META-INF/container.xml"))
            z.write("""<?xml version="1.0"?><container><rootfiles><rootfile full-path="score/main.xml"/></rootfiles></container>""".toByteArray())
            z.closeEntry()
            z.putNextEntry(ZipEntry("score/main.xml")); z.write(demoBytes()); z.closeEntry()
        }
        val s = MusicXmlParser.parse(bos.toByteArray())
        assertEquals(4, s.lines.size)
    }

    @Test
    fun invalidInput_givesTurkishError() {
        var msg: String? = null
        try { MusicXmlParser.parse("bu bir nota değil".toByteArray()) } catch (e: ScoreFormatException) { msg = e.message }
        assertNotNull("hata beklenir", msg)
        assertTrue(msg!!.contains("MusicXML"))
    }

    @Test
    fun scaledScore_slowsEverythingDown() {
        val s = MusicXmlParser.parse(demoBytes())
        val slow = s.scaled(0.5)
        assertEquals(s.durationSec * 2, slow.durationSec, 1e-9)
        assertEquals(36.0, slow.tempoBpm, 1e-9)
        assertEquals(s.lines[0].notes[3].startSec * 2, slow.lines[0].notes[3].startSec, 1e-9)
    }

    @Test
    fun mxlBoyutSiniriniAsanDosyaAcilmaz() {
        // Güvenlik (audit-security): sıkıştırılmış hâli küçük, açılmış hâli sınırı aşan .mxl belleği doldurmamalı
        val bos = ByteArray(1024 * 1024)
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            repeat(MusicXmlParser.MXL_EN_FAZLA_MB + 1) { i -> z.putNextEntry(java.util.zip.ZipEntry("dolgu$i.bin")); z.write(bos); z.closeEntry() }
        }
        val e = kotlin.runCatching { MusicXmlParser.parse(out.toByteArray()) }.exceptionOrNull()
        org.junit.Assert.assertTrue("beklenen boyut hatası, gelen: $e", e is ScoreFormatException && e.message!!.contains("çok büyük"))
    }

    /** Tek partili, 4/4, her ölçüde dört çeyrek C5; [yon]: ölçü sırası → ilk notadan önce eklenecek direction XML'i. */
    private fun tekParti(olcu: Int, yon: Map<Int, String> = emptyMap(), fermataOlcu: Int? = null): ByteArray {
        val m = (1..olcu).joinToString("") { i ->
            val ilk = if (i == 1) "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>" else ""
            val notalar = (1..4).joinToString("") { k ->
                val f = if (i == fermataOlcu && k == 4) "<notations><fermata/></notations>" else ""
                "<note><pitch><step>C</step><octave>5</octave></pitch><duration>1</duration><voice>1</voice><type>quarter</type>$f</note>"
            }
            "<measure number=\"$i\">$ilk${yon[i] ?: ""}$notalar</measure>"
        }
        return """<?xml version="1.0"?><score-partwise version="3.1"><part-list><score-part id="P1"><part-name>Soprano</part-name></score-part></part-list><part id="P1">$m</part></score-partwise>""".toByteArray()
    }

    private fun soz(t: String) = "<direction><direction-type><words>$t</words></direction-type></direction>"

    @Test
    fun sozluTempoOkunurSayiliTempoOnceliklidir() {
        assertEquals(80.0, MusicXmlParser.parse(tekParti(2, mapOf(1 to soz("Andante")))).tempoBpm, 1e-9)
        assertEquals(132.0, MusicXmlParser.parse(tekParti(2, mapOf(1 to soz("Allegro moderato")))).tempoBpm, 1e-9)
        assertEquals(66.0, MusicXmlParser.parse(tekParti(2, mapOf(1 to soz("Ağır")))).tempoBpm, 1e-9)
        val ikisi = "<direction><direction-type><words>Andante</words></direction-type><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>72</per-minute></metronome></direction-type></direction>"
        assertEquals(72.0, MusicXmlParser.parse(tekParti(2, mapOf(1 to ikisi))).tempoBpm, 1e-9)
        // Tanınmayan söz tempoyu değiştirmez; işaretsiz eser önceki gibi 90
        assertEquals(90.0, MusicXmlParser.parse(tekParti(2, mapOf(1 to soz("dolce")))).tempoBpm, 1e-9)
        assertEquals(8 * 60.0 / 90, MusicXmlParser.parse(tekParti(2)).durationSec, 1e-9)
    }

    @Test
    fun ritYavaslatirATempoGeriDondurur() {
        val duz = MusicXmlParser.parse(tekParti(5, mapOf(1 to soz("Andante"))))
        val rit = MusicXmlParser.parse(tekParti(5, mapOf(1 to soz("Andante"), 2 to soz("rit."), 4 to soz("a tempo"))))
        assertEquals(80.0, rit.tempoBpm, 1e-9)
        // 1. ölçü aynı; 2–3. ölçü uzar; 4. ve 5. ölçü yine Andante hızında
        assertEquals(duz.measures[1].startSec, rit.measures[1].startSec, 1e-9)
        assertTrue(rit.measures[2].endSec - rit.measures[1].startSec > (duz.measures[2].endSec - duz.measures[1].startSec) * 1.1)
        assertEquals(duz.measures[4].endSec - duz.measures[4].startSec, rit.measures[4].endSec - rit.measures[4].startSec, 1e-9)
    }

    @Test
    fun fermataNotasiUzarSonrasiEskiTempoda() {
        val duz = MusicXmlParser.parse(tekParti(3))
        val f = MusicXmlParser.parse(tekParti(3, fermataOlcu = 2))
        assertEquals(90.0, f.tempoBpm, 1e-9)
        val n = { s: Score -> s.lines[0].notes[7] } // 2. ölçünün son notası
        assertEquals(n(duz).durationSec * 2, n(f).durationSec, 1e-9)
        assertEquals(duz.measures[2].endSec - duz.measures[2].startSec, f.measures[2].endSec - f.measures[2].startSec, 1e-9)
        assertEquals(duz.durationSec + n(duz).durationSec, f.durationSec, 1e-9)
    }
}
