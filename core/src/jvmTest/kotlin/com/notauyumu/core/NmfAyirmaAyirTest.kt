package com.notauyumu.core

import com.notauyumu.core.align.NmfAyirma
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.sin

/**
 * EK3 X4 (B): nota bilgili ayırma + Wiener maske + ISTFT. Sentetik iki parti (Bas/Soprano benzeri, 12 harmonik,
 * 5,5 Hz ±40 c vibrato); notadaki zamanlar gerçekten 0,06 sn kaymış. Her partinin ayrılmış sesi kendi temiz sesine
 * karışımdan belirgin yakın olmalı; tek parti verilince ses neredeyse bozulmadan geri gelmeli.
 */
class NmfAyirmaAyirTest {
    private val sr = 22050

    private fun sentez(notalar: List<Triple<Int, Double, Double>>, sure: Double, faz: Double): FloatArray {
        val x = FloatArray((sure * sr).toInt())
        for ((midi, bas, bit) in notalar) {
            val f0 = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
            val a = (bas * sr).toInt(); val b = minOf(x.size, (bit * sr).toInt())
            var ph = 0.0
            for (i in a until b) {
                val t = (i - a).toDouble() / sr
                val f = f0 * Math.pow(2.0, 40.0 / 1200 * sin(2 * PI * 5.5 * t + faz))
                ph += 2 * PI * f / sr
                val zarf = minOf(1.0, t / 0.03) * minOf(1.0, (b - i).toDouble() / sr / 0.05)
                var s = 0.0
                for (h in 1..12) if (f * h < sr / 2.2) s += sin(h * ph) / h
                x[i] += (0.1 * zarf * s).toFloat()
            }
        }
        return x
    }

    private fun sdr(x: FloatArray, r: FloatArray): Double {
        var p = 0.0; var e = 0.0
        for (i in r.indices) { p += r[i].toDouble() * r[i]; val d = r[i] - x[i]; e += d.toDouble() * d }
        return 10 * log10(p / maxOf(e, 1e-20))
    }

    private fun hat(id: String, ns: List<Triple<Int, Double, Double>>, kayma: Double) =
        VoiceLine(id, id, id, ns.mapIndexed { i, (m, b, s) -> Note(m, b + kayma, s - b, 1, chordGroup = i) })

    private val bas = listOf(Triple(48, 0.3, 1.2), Triple(43, 1.25, 2.1), Triple(45, 2.15, 3.0), Triple(41, 3.05, 3.9))
    private val sop = listOf(Triple(67, 0.3, 0.75), Triple(72, 0.8, 1.2), Triple(71, 1.25, 2.1), Triple(69, 2.15, 3.0), Triple(65, 3.05, 3.9))
    private val olcu = listOf(Measure(1, "1", 0.0, 4.4, listOf(0.0), 4.0))

    @Test
    fun ikiPartiAyrilir() {
        val b = sentez(bas, 4.4, 0.0); val s = sentez(sop, 4.4, 1.0)
        val karisim = FloatArray(b.size) { b[it] + s[it] }
        val eser = Score("t", null, listOf(hat("b", bas, 0.06), hat("s", sop, -0.06)), olcu, 120.0, fromRecording = true)
        val ay = NmfAyirma.ayir(karisim, sr, eser)
        for ((id, ref) in listOf("b" to b, "s" to s)) {
            val p = ay.getValue(id)
            val artis = sdr(p.ses, ref) - sdr(karisim, ref)
            assertTrue("$id SDR artışı $artis", artis > 8.0)
            // Python karşılığıyla aynı sonuç (scripts/x4_ayirma.py yeni_ayir, aynı sentez ve varsayılan ayarlar)
            assertEquals("$id Python ile aynı", if (id == "b") 14.13 else 14.27, artis, 0.1)
            assertEquals("$id değerlendirilemeyen", 0, p.bosNota)
            assertEquals(if (id == "b") 4 else 5, p.nota)
        }
    }

    /** Akortlu eşlik: 5 harmonik (0,6^k), üstel sönüm, vibrato yok (Python test_x4_ayirma.piyano). */
    private fun piyano(notalar: List<Triple<Int, Double, Double>>, sure: Double): FloatArray {
        val x = FloatArray((sure * sr).toInt())
        for ((midi, bas, bit) in notalar) {
            val f = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)
            val a = (bas * sr).toInt(); val b = minOf(x.size, (bit * sr).toInt())
            for (i in a until b) {
                val t = (i - a).toDouble() / sr
                var s = 0.0
                for (k in 0 until 5) s += Math.pow(0.6, k.toDouble()) * sin(2 * PI * f * (k + 1) * t)
                x[i] += (0.1 * s * Math.exp(-2.5 * t)).toFloat()
            }
        }
        return x
    }

    @Test
    fun eslikliUcParti() {
        // Piyano sopranoyu aynı perdede katlıyor; eşliğe yalnız yazılı perdenin şablonu (eslikTek). Python
        // test_eslik_tek_sablon ile aynı sayılar.
        val b = sentez(bas, 4.4, 0.0); val s = sentez(sop, 4.4, 1.0); val e = piyano(sop, 4.4)
        val karisim = FloatArray(b.size) { b[it] + s[it] + e[it] }
        val piyanoHat = VoiceLine("e", "Piyano", VoiceLine.ACCOMPANIMENT, sop.mapIndexed { i, (m, bs, bt) -> Note(m, bs, bt - bs, 1, chordGroup = i) })
        val eser = Score("t", null, listOf(hat("b", bas, 0.06), hat("s", sop, -0.06), piyanoHat), olcu, 120.0, fromRecording = true)
        val ay = NmfAyirma.ayir(karisim, sr, eser)
        val beklenen = mapOf("b" to 10.976, "s" to 7.915, "e" to 9.094)
        for ((id, ref) in listOf("b" to b, "s" to s, "e" to e)) {
            val artis = sdr(ay.getValue(id).ses, ref) - sdr(karisim, ref)
            assertEquals("$id Python ile aynı", beklenen.getValue(id), artis, 0.1)
        }
        val eski = NmfAyirma.ayir(karisim, sr, eser, NmfAyirma.AyirmaAyar(eslikTek = false)).getValue("s").ses
        assertTrue("eşlik tek şablon sopranoyu iyileştirir", sdr(ay.getValue("s").ses, s) > sdr(eski, s) + 1.0)
    }

    @Test
    fun tekPartiBozulmadanGeriGelir() {
        val s = sentez(sop, 4.4, 1.0)
        val eser = Score("t", null, listOf(hat("s", sop, 0.0)), olcu, 120.0, fromRecording = true)
        val y = NmfAyirma.ayir(s, sr, eser).getValue("s").ses
        assertEquals(s.size, y.size)
        assertTrue("SDR ${sdr(y, s)}", sdr(y, s) > 20.0)
    }
}
