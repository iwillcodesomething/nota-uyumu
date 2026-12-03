package com.notauyumu.core

import com.notauyumu.core.align.NmfAyirma
import com.notauyumu.core.align.ScoreAligner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * G7 A4: nota bilgili NMF. Sentetik: iki parti, harmonik sesler (8 harmonik, 1/h). Notadaki (hizalamadan gelen) zamanlar
 * gerçekten 0,15–0,25 sn kaymış; her notanın başlangıcı kendi (parti, perde) bileşeninden bulunur. Aynı perdeyi iki parti
 * farklı zamanlarda söylüyor: bileşenler notadaki zamanlarıyla ayrılır.
 */
class NmfAyirmaTest {
    private val sr = 22050

    private fun sentez(notalar: List<Triple<Int, Double, Double>>, sure: Double): FloatArray {
        val x = FloatArray((sure * sr).toInt())
        for ((midi, bas, bit) in notalar) {
            val f0 = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
            val a = (bas * sr).toInt(); val b = minOf(x.size, (bit * sr).toInt())
            for (i in a until b) {
                val t = (i - a).toDouble() / sr
                val zarf = minOf(1.0, t / 0.01) * minOf(1.0, (b - i).toDouble() / sr / 0.02)
                var s = 0.0
                for (h in 1..8) s += sin(2 * PI * f0 * h * t) / h
                x[i] += (0.1 * zarf * s).toFloat()
            }
        }
        return x
    }

    private fun not(midi: Int, bas: Double, sure: Double, olcu: Int, grup: Int) = Note(midi, bas, sure, olcu, chordGroup = grup)

    @Test
    fun ayniPerdeIkiPartiAyriBulunur() {
        // Gerçek: S: A4 0,50–1,00, E5 1,20–1,70; A: A4 1,60–2,10 (aynı perde, S'ninkinden sonra; ±0,4 sn pencereler örtüşmüyor), C#5 2,20–2,70
        val ses = sentez(listOf(Triple(69, 0.50, 1.00), Triple(76, 1.20, 1.70), Triple(69, 1.60, 2.10), Triple(73, 2.20, 2.70)), 3.2)
        // Notadaki zamanlar 0,2 sn geç
        val s = VoiceLine("s", "S", "S", listOf(not(69, 0.70, 0.5, 1, 0), not(76, 1.40, 0.5, 1, 2)))
        val a = VoiceLine("a", "A", "A", listOf(not(69, 1.80, 0.5, 1, 1), not(73, 2.40, 0.5, 1, 3)))
        val eser = Score("t", null, listOf(s, a), listOf(Measure(1, "1", 0.0, 3.2, listOf(0.0), 4.0)), 120.0, fromRecording = true)
        val b = NmfAyirma.baslangiclar(ses, sr, eser)
        val beklenen = mapOf(("s" to 0) to 0.50, ("s" to 1) to 1.20, ("a" to 0) to 1.60, ("a" to 1) to 2.20)
        for ((k, t) in beklenen) {
            val x = b[k.first]?.get(k.second)
            assertNotNull("$k bulunamadı", x)
            assertEquals("$k", t, x!!.t, 0.03)
            assertTrue("$k güç ${x.guc}", x.guc > 0.3)
        }
    }

    @Test
    fun nmfInceltmeNotalariBaslangiclaraOturtur() {
        val ses = sentez(listOf(Triple(57, 0.50, 1.00), Triple(64, 0.50, 1.00), Triple(59, 1.30, 1.80), Triple(62, 1.30, 1.80),
            Triple(57, 2.10, 2.60), Triple(64, 2.10, 2.60)), 3.2)
        fun hat(id: String, m: List<Int>) = VoiceLine(id, id, id, listOf(not(m[0], 0.6, 0.5, 1, 0), not(m[1], 1.5, 0.5, 2, 1), not(m[2], 2.2, 0.5, 2, 2)))
        val eser = Score("t", null, listOf(hat("b", listOf(57, 59, 57)), hat("t", listOf(64, 62, 64))),
            listOf(Measure(1, "1", 0.0, 1.2, listOf(0.0), 2.0), Measure(2, "2", 1.2, 3.2, listOf(1.2), 2.0)), 120.0, fromRecording = true)
        val yeni = ScoreAligner.nmfIncelt(eser, NmfAyirma.baslangiclar(ses, sr, eser))
        val ger = listOf(0.50, 1.30, 2.10)
        for (l in yeni.lines) for ((i, n) in l.notes.withIndex()) assertTrue("${l.id}#$i ${n.startSec}", abs(n.startSec - ger[i]) < 0.04)
    }
}
