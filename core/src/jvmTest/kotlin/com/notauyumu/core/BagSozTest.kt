package com.notauyumu.core

import com.notauyumu.core.omr.HomrVocab
import com.notauyumu.core.omr.OmrScoreBuilder
import com.notauyumu.core.omr.OmrSymbol
import com.notauyumu.core.omr.SozOkuyucu
import com.notauyumu.core.paket.MusicXmlWriter
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** G5 T10 (bağ ve legato) ve T11 (söz eşleme) mantığı. */
class BagSozTest {
    private fun n(r: String, p: String, slur: String = "_") = OmrSymbol(r, p, "_", "upper", "_", slur)
    private fun s(r: String) = OmrSymbol(r, ".", ".", ".")

    @Test
    fun sozlukteBagSiniflariVar() {
        val v = HomrVocab.bundled()
        assertTrue("slurStart" in v.slur && "slurStop" in v.slur && "beamStart_slurStart_slurStop" in v.slur)
        assertTrue(v.articulation.size > 10)
        val x = OmrSymbol("note_4", "C4", "_", "upper", "_", "beamStop_slurStart_slurStop")
        assertTrue(x.slurStart && x.slurStop)
    }

    @Test
    fun ayniPerdeliBagOlcuCizgisiniAsanTekNotaOlur() {
        // 2/4: C4 (çeyrek) – D4 (çeyrek, bağ başı) | D4 (yarım, bağ sonu) ; E4–F4 legato
        val st = listOf(s("clef_G2"), n("note_4", "C4"), n("note_4", "D4", "slurStart"), s("barline"),
            n("note_2", "D4", "slurStop"), s("barline"), n("note_4", "E4", "slurStart"), n("note_4", "F4", "slurStop"), s("barline"))
        val sc = OmrScoreBuilder.build("T", listOf(listOf(st)), bpm = 60.0)
        val notes = sc.lines.single().notes
        assertEquals(listOf(60, 62, 64, 65), notes.map { it.midi })
        assertEquals(3.0, notes[1].durationSec, 1e-9) // 1 + 2 çeyrek
        assertEquals(1, notes[1].measureIndex)
        assertEquals(listOf(false, false, true, false), notes.map { it.legato })
        // Ölçüm kipi: bağlar ayrı kalır, bağlı çift "sonrakine bağlı" görünür
        val ayri = OmrScoreBuilder.build("T", listOf(listOf(st)), bpm = 60.0, baglariBirlestir = false).lines.single().notes
        assertEquals(listOf(60, 62, 62, 64, 65), ayri.map { it.midi })
        assertEquals(listOf(false, true, false, true, false), ayri.map { it.legato })
    }

    @Test
    fun bagZinciriVeSistemlerArasiBag() {
        val s1 = listOf(s("clef_G2"), n("note_4", "A4", "slurStart"), n("note_4", "A4", "slurStart_slurStop"), s("barline"))
        val s2 = listOf(s("clef_G2"), n("note_4", "A4", "slurStop"), n("note_4", "B4"), s("barline"))
        val notes = OmrScoreBuilder.build("T", listOf(listOf(s1), listOf(s2)), bpm = 60.0).lines.single().notes
        assertEquals(listOf(69, 71), notes.map { it.midi })
        assertEquals(3.0, notes[0].durationSec, 1e-9)
        assertFalse(notes[0].legato)
    }

    @Test
    fun kapanmayanEgriLegatoSayilmaz() {
        assertEquals(listOf(true, true, false, false), MusicXmlParser.legatoBayraklari(listOf(1 to 0, 0 to 0, 0 to 1, 0 to 0)))
        assertEquals(listOf(false, false, false), MusicXmlParser.legatoBayraklari(listOf(1 to 0, 0 to 0, 0 to 0)))
        assertEquals(listOf(false, false, false), MusicXmlParser.legatoBayraklari(listOf(1 to 0, 0 to 0, 0 to 1), enUzun = 1))
        // Aynı notada biten ve başlayan eğri zinciri sürdürür
        assertEquals(listOf(true, true, false), MusicXmlParser.legatoBayraklari(listOf(1 to 0, 1 to 1, 0 to 1)))
    }

    private fun xml(notalar: String) = """<?xml version="1.0"?><score-partwise version="4.0"><part-list><score-part id="P1"><part-name>S</part-name></score-part></part-list>
        <part id="P1"><measure number="1"><attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>$notalar</measure></part></score-partwise>""".toByteArray()

    private fun nota(adim: String, ek: String = "") = "<note><pitch><step>$adim</step><octave>4</octave></pitch><duration>1</duration><voice>1</voice>$ek</note>"

    @Test
    fun musicXmlLegatoOkunurBagBirlesir() {
        val sc = MusicXmlParser.parse(xml(
            nota("C", "<notations><slur type=\"start\" number=\"1\"/></notations>") + nota("D") +
                nota("E", "<tie type=\"start\"/><notations><slur type=\"stop\" number=\"1\"/><tied type=\"start\"/></notations>") +
                nota("E", "<tie type=\"stop\"/><notations><tied type=\"stop\"/></notations>")))
        val ns = sc.lines.single().notes
        assertEquals(listOf(60, 62, 64), ns.map { it.midi })
        assertEquals(listOf(true, true, false), ns.map { it.legato })
    }

    @Test
    fun codecLegatoyuTasirEskiBicimdeVarsayilanYanlis() {
        val sc = MusicXmlParser.parse(xml(nota("C", "<notations><slur type=\"start\"/></notations>") + nota("D", "<notations><slur type=\"stop\"/></notations>") + nota("E") + nota("F")))
        val geri = ScoreCodec.decode(ScoreCodec.encode(sc))
        assertEquals(listOf(true, false, false, false), geri.lines.single().notes.map { it.legato })
        assertEquals(sc.lines.single().notes.map { it.lyric }, geri.lines.single().notes.map { it.lyric })
        // Sürüm 1 eski kayıt (6 alanlı) aynen okunur
        val eski = ScoreCodec.encode(sc).replace(",null,1]", "]")
        assertTrue(ScoreCodec.decode(eski).lines.single().notes.none { it.legato })
    }

    @Test
    fun disaAktarimdaLegatoEgrisiVeOlcuAsanBag() {
        // 3/4'lük ölçüye sığmayan uzun nota bağla bölünür; legato zinciri eğriyle yazılır
        val m = listOf(Measure(1, "1", 0.0, 3.0, listOf(0.0, 1.0, 2.0), 3.0), Measure(2, "2", 3.0, 6.0, listOf(3.0, 4.0, 5.0), 3.0))
        val notes = listOf(Note(60, 0.0, 1.0, 1, null, 1, legato = true), Note(62, 1.0, 1.0, 1, null, 2), Note(64, 2.0, 2.0, 1, null, 3), Note(65, 4.0, 2.0, 2, null, 4))
        val x = MusicXmlWriter.write(Score("T", null, listOf(VoiceLine("v", "S", "S", notes)), m, 60.0))
        assertEquals(1, Regex("<slur number=\"1\" type=\"start\"/>").findAll(x).count())
        assertEquals(1, Regex("<slur number=\"1\" type=\"stop\"/>").findAll(x).count())
        assertTrue("<tie type=\"start\"/>" in x && "<tie type=\"stop\"/>" in x)
        // Geri okununca aynı model: bağ tek nota, legato korunur
        val geri = MusicXmlParser.parse(x.toByteArray()).lines.single().notes
        assertEquals(listOf(60, 62, 64, 65), geri.map { it.midi })
        assertEquals(listOf(true, false, false, false), geri.map { it.legato })
        assertEquals(2.0, geri[2].durationSec, 1e-6)
    }

    @Test
    fun sozEslemeOlcuVeBagaGore() {
        // İki ölçü: 1. ölçüde 4 sekizlik + çeyrek (3. ve 4. nota bağlı), 2. ölçüde 2 yarım
        val st = listOf(s("clef_G2"), n("note_8", "C4"), n("note_8", "D4"), n("note_8", "E4", "slurStart"), n("note_8", "F4", "slurStop"), n("note_2", "G4"), s("barline"),
            n("note_2", "A4"), n("note_2", "B4"), s("barline"))
        val b = SozOkuyucu.baslangiclar(st)
        assertEquals(listOf(false, false, false, true, false, false, false), b.map { it.devam })
        val heceler = listOf("Se" to 120, "rin" to 180, "e" to 240, "sen" to 400, "rüz" to 560, "gar" to 760)
            .mapIndexed { i, (t, x) -> SozOkuyucu.Hece(t, x - 10, x + 10, tireSonra = i == 0 || i == 2 || i == 4) }
        val e = SozOkuyucu.esle(b, heceler, listOf(50, 500), 900, 12.0)
        assertEquals("Se-", e[0 to 0]); assertEquals("-rin", e[0 to 1]); assertEquals("e-", e[0 to 2]); assertNull(e[0 to 3]); assertEquals("-sen", e[0 to 4])
        assertEquals("rüz-", e[1 to 0]); assertEquals("-gar", e[1 to 1])
        // Eşleme notalara geçer; melizma notası hecesiz kalır
        val sc = OmrScoreBuilder.build("T", listOf(listOf(st)), bpm = 60.0, sozler = listOf(listOf(e)))
        assertEquals(listOf("Se-", "-rin", "e-", null, "-sen", "rüz-", "-gar"), sc.lines.single().notes.map { it.lyric })
        // Hece eksikse sıralı hizalama konuma bakar: son hece okunamadıysa son nota boş kalır, kayma olmaz
        val eksik = SozOkuyucu.esle(b, heceler.dropLast(1), listOf(50, 500), 900, 12.0)
        assertEquals("Se-", eksik[0 to 0]); assertEquals("rüz-", eksik[1 to 0]); assertNull(eksik[1 to 1])
    }

    @Test
    fun turkceHeceleme() {
        assertEquals(listOf("gön", "der"), SozOkuyucu.turkceHecele("gönder"))
        assertEquals(listOf("a", "ya", "ğı", "na", "ol"), SozOkuyucu.turkceHecele("ayağınaol"))
        assertEquals(listOf("di", "ğim", "ço"), SozOkuyucu.turkceHecele("diğimço"))
        assertEquals(listOf("nom"), SozOkuyucu.turkceHecele("nom"))
    }
}
