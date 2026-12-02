package com.notauyumu.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/**
 * GOREV-5 T3: ölçü puanlarının yalnız 0 ya da 100 çıkmadığını gerçek bir oturum zinciriyle doğrular. Isınma
 * Korali'nin soprano partisi sentezlenmiş bir sesle söylenir (bazı notalar doğru, bazıları sınırda, bazıları yanlış,
 * bazıları yarım), ses uygulamadaki perde ölçerden (PitchTracker) geçer ve puanlanır.
 */
class OlcuPuaniOturumTest {
    private val sr = 22050

    @Test
    fun karisikSoyleyisteOlcuPuanlariAraDegerAlir() {
        val src = listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }
        val eser = MusicXmlParser.parse(src.readBytes())
        val parti = eser.voices.first()
        // Notanın sırasına göre: 0 doğru (5 c), 1 sınırda (40 c, sarı), 2 yanlış (100 c), 3 yarım söylenmiş (doğru)
        fun sapma(i: Int) = when (i % 5) { 1 -> 40.0; 3 -> 100.0; else -> 5.0 }
        fun yarim(i: Int) = i % 7 == 4
        val notalar = parti.notes.sortedBy { it.startSec }
        val n = (eser.measures.last().endSec * sr).toInt()
        val ses = FloatArray(n)
        var faz = 0.0
        for (k in 0 until n) {
            val t = k.toDouble() / sr
            val i = notalar.indexOfFirst { t >= it.startSec && t < it.endSec }
            if (i < 0) { faz = 0.0; continue }
            val nota = notalar[i]
            if (yarim(i) && t > nota.startSec + nota.durationSec / 2) continue
            val f = Pitch.midiToFreq(nota.midi + sapma(i) / 100.0) * (1 + 0.004 * sin(2 * PI * 5.5 * t))
            faz += 2 * PI * f / sr
            ses[k] = (0.3 * sin(faz) + 0.12 * sin(2 * faz) + 0.06 * sin(3 * faz)).toFloat()
        }
        val tr = PitchTracker(sr)
        val ham = tr.push(ses)
        val ornekler = (0 until ham.size / 2).map { j ->
            val t = ham[2 * j] / sr - tr.windowSec / 2
            PitchSample(t, ham[2 * j + 1].takeIf { !it.isNaN() })
        }
        val r = Scorer.evaluate(parti, eser.measures, ornekler, ScoringSettings.toleransla(25.0))
        val puanlar = r.measures.map { Math.round(it.accuracy * 100).toInt() }
        println("T3 ölçü puanları (${parti.name}): $puanlar; nota puanları: ${r.notes.map { Math.round(it.accuracy * 100) }}")
        val ara = puanlar.count { it in 1..99 }
        assertTrue("ara değer alan ölçü yok: $puanlar", ara >= puanlar.size / 2)
    }
}
