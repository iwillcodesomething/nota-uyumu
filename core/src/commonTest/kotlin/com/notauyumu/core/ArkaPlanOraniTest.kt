package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Görev 7 §6.2: arka plan oranı; tek sesli kayıtta küçük, öbür parti duyulunca eşiğin üstünde. */
class ArkaPlanOraniTest {
    private val sr = 22050

    private fun ton(midi: Int, t: Int, gen: Double): Double {
        val f = Pitch.midiToFreq(midi.toDouble())
        var s = 0.0
        // 3 harmonik: 5 harmonikte Mi4'ün 4.'sü Do4'ün 5.'sine, La4'ün 4.'sü Fa4'ün 5.'sine 13–14 cent yakın düşüp
        // ölçücünün ±30 cent penceresine giriyordu (sentetik çakışma). 3 harmonikte en yakın çift 98 cent uzakta (Mi4 3.'sü / Do4 4.'sü).
        for (h in 1..3) s += gen * 0.6.pow(h - 1) * sin(2 * PI * f * h * t / sr)
        return s
    }
    private fun Double.pow(n: Int): Double { var r = 1.0; repeat(n) { r *= this }; return r }

    /** Soprano Mi4-Sol4-La4 (birer sn), alto Do4-Mi4-Fa4; kayıt sopranonun, alto [altoGen] düzeyinde arkada. */
    private fun durum(altoGen: Double): Pair<FloatArray, Score> {
        val s = listOf(64, 67, 69); val a = listOf(60, 64, 65)
        val sop = VoiceLine("s", "Soprano", "Soprano", s.mapIndexed { i, m -> Note(m, i * 1.0, 1.0, i + 1, chordGroup = i) })
        val alt = VoiceLine("a", "Alto", "Alto", a.mapIndexed { i, m -> Note(m, i * 1.0, 1.0, i + 1, chordGroup = i) })
        val olculer = (0 until 3).map { Measure(it + 1, "${it + 1}", it * 1.0, it + 1.0, emptyList()) }
        val ses = FloatArray(sr * 3 + 4096) { t ->
            val i = (t / sr).coerceAtMost(2)
            (ton(s[i], t, 0.3) + ton(a[i], t, 0.3 * altoGen)).toFloat()
        }
        return ses to Score("Deneme", null, listOf(sop, alt), olculer, 60.0)
    }

    @Test
    fun tekSesliKayittaOranKucuk() {
        val (ses, score) = durum(0.0)
        val o = ArkaPlanOrani.hesapla(ses, sr, score, "s")!!
        assertTrue(o < 0.05, "oran $o")
        assertFalse(ArkaPlanOrani.asildiMi(o))
    }

    @Test
    fun oburPartiDuyulununcaEsikAsilir() {
        val (ses, score) = durum(0.6)
        val o = ArkaPlanOrani.hesapla(ses, sr, score, "s")!!
        assertTrue(o > ArkaPlanOrani.ESIK, "oran $o")
        assertTrue(ArkaPlanOrani.asildiMi(o))
    }

    @Test
    fun oburPartiYoksaDegerYok() {
        val (ses, score) = durum(0.0)
        assertNull(ArkaPlanOrani.hesapla(ses, sr, score.copy(lines = score.lines.take(1)), "s"))
        assertFalse(ArkaPlanOrani.asildiMi(null))
    }
}
