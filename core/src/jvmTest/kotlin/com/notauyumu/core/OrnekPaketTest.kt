package com.notauyumu.core

import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.MusicXmlWriter
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Web oynatıcının "Örnek paketi dene" düğmesi için örnek Koro Paketi üretir (build/ornek/ornek.nuk) ve
 * Kotlin'in yazdığı paketin yine Kotlin ile aynı notaya açıldığını doğrular. CI bu dosyayı web/public'e kopyalar.
 */
class OrnekPaketTest {
    @Test
    fun ornekPaketUret() {
        val src = listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }
        val s = MusicXmlParser.parse(src.readBytes())
        val m = PaketManifest("Örnek: Isınma Korali", listOf(
            PaketEser("isinma-korali", s.title, s.composer, s.tempoBpm, s.lines.map { it.name }, KoroPaketi.scorePathFor(0), KoroPaketi.musicXmlPathFor(0)),
        ), "Nota Uyumu", "2026-11-30T00:00:00Z")
        val bytes = PaketZip.toBytes(m, mapOf(
            KoroPaketi.scorePathFor(0) to ScoreCodec.encode(s).encodeToByteArray(),
            KoroPaketi.musicXmlPathFor(0) to MusicXmlWriter.write(s).encodeToByteArray(),
        ))
        val out = File("build/ornek").apply { mkdirs() }
        File(out, "ornek.nuk").writeBytes(bytes)
        val back = PaketZip.read(bytes)
        assertEquals(ScoreCodec.encode(s), ScoreCodec.encode(back.score(back.manifest.pieces[0])))
    }
}
