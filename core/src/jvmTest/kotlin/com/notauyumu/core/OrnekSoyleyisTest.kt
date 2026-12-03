package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * G7 §4.1: belge ekran görüntülerinin verisi. Isınma Korali'nin bilinen sapmalı sentetik söyleyişi, uygulamanın gerçek
 * zinciriyle (PitchTracker + HedefliAkis → Scorer) puanlanır; sonuçta ara değerler çıkar, sapmalar doğru renge düşer.
 */
class OrnekSoyleyisTest {
    private fun eser(): Score {
        val f = listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }
        return MusicXmlParser.parse(f.readBytes())
    }

    private fun rapor(s: Score, line: VoiceLine) =
        Scorer.evaluate(line, s.measures, OrnekSoyleyis.olcumler(s, line), ScoringSettings.toleransla(25.0))

    @Test
    fun planBilinenSapmalariIcerir() {
        val plan = (0 until 15).map { OrnekSoyleyis.sapma(it) }
        assertTrue(40.0 in plan); assertTrue(90.0 in plan); assertTrue(null in plan)
    }

    @Test
    fun herPartideSapmalarDogruRengeDuserVeAraDegerlerCikar() {
        val s = eser()
        for (line in s.voices) {
            val r = rapor(s, line)
            val birimSirasi = OrnekSoyleyis.birimler(line).withIndex().flatMap { (i, b) -> b.map { it to i } }.toMap()
            for (n in line.notes) {
                val i = birimSirasi.getValue(n)
                val nr = r.notes.first { it.note == n }
                if (!nr.evaluated) continue // öbür partiyle aynı perde: değerlendirilemedi (puana katılmaz)
                when (OrnekSoyleyis.sapma(i)) {
                    90.0 -> assertTrue("${line.name} nota $i +90 c: ${nr.accuracy}", nr.accuracy < 0.5)
                    40.0 -> assertTrue("${line.name} nota $i +40 c: ${nr.accuracy}", nr.accuracy in 0.5..0.999)
                    0.0 -> assertEquals("${line.name} nota $i doğru", 1.0, nr.accuracy, 0.001)
                }
            }
            val ara = r.measures.count { it.accuracy in 0.05..0.95 }
            println("ORNEK ${line.name}: genel %.2f, ölçüler %s".format(r.overall, r.measures.joinToString(" ") { "%.0f".format(it.accuracy * 100) }))
            assertTrue("${line.name}: ara değerli ölçü yok", ara >= 1)
            assertTrue("${line.name}: genel ${r.overall}", r.overall in 0.3..0.95)
            assertTrue(abs(r.voicedRatio) > 0.5)
        }
    }
}
