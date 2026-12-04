package com.notauyumu.core

import com.notauyumu.core.align.NmfAyirma
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * K-047 (b): hedef parti kayıtta zaten baskınsa ayırma atlanır. Baskınlık, ayırmanın kayıttaki hedef payının aynı
 * partisyonun eşit düzeyli sentetik karışımındaki payla karşılaştırması (dB). Düzen NmfAyirmaAyirTest ile aynı (iki
 * parti, 12 harmonik, ±40 c vibrato, notalar ±0,06 sn kaymış); sayılar Python test_x4_ayirma.test_baskinlik_atlama ile
 * aynı.
 */
class NmfAyirmaAtlamaTest {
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

    private fun hat(id: String, ns: List<Triple<Int, Double, Double>>, kayma: Double) =
        VoiceLine(id, id, id, ns.mapIndexed { i, (m, b, s) -> Note(m, b + kayma, s - b, 1, chordGroup = i) })

    private val bas = listOf(Triple(48, 0.3, 1.2), Triple(43, 1.25, 2.1), Triple(45, 2.15, 3.0), Triple(41, 3.05, 3.9))
    private val sop = listOf(Triple(67, 0.3, 0.75), Triple(72, 0.8, 1.2), Triple(71, 1.25, 2.1), Triple(69, 2.15, 3.0), Triple(65, 3.05, 3.9))
    private val olcu = listOf(Measure(1, "1", 0.0, 4.4, listOf(0.0), 4.0))
    private val eser = Score("t", null, listOf(hat("b", bas, 0.06), hat("s", sop, -0.06)), olcu, 120.0, fromRecording = true)

    @Test
    fun esitDuzeydeAyrilirBaskindaAtlanir() {
        val b = sentez(bas, 4.4, 0.0); val s = sentez(sop, 4.4, 1.0)
        val beklenen = mapOf("esit_s" to -0.508, "esit_b" to 0.169, "baskin_s" to 18.837, "baskin_b" to 19.525)
        val durumlar = listOf(
            Triple("esit_s", FloatArray(b.size) { b[it] + s[it] }, "s"),
            Triple("esit_b", FloatArray(b.size) { b[it] + s[it] }, "b"),
            Triple("baskin_s", FloatArray(b.size) { s[it] + 0.1f * b[it] }, "s"),
            Triple("baskin_b", FloatArray(b.size) { b[it] + 0.1f * s[it] }, "b"),
        )
        for ((ad, karisim, hedef) in durumlar) {
            val h = NmfAyirma.ayirHedef(karisim, sr, eser, hedef)
            val d = h.baskinlikDb
            assertNotNull(ad, d)
            assertEquals("$ad Python ile aynı", beklenen.getValue(ad), d!!, 0.1)
            val baskin = ad.startsWith("baskin")
            assertEquals(ad, baskin, h.atlandi)
            val y = NmfAyirma.ayir(karisim, sr, eser).getValue(hedef).ses
            if (baskin) {
                // Tur 4: baskın yol α·kayıt + (1 − α)·ayrılmış, α = BASKIN_KARISIM; α = 1 kaydın kendisi (tur 3)
                val a = NmfAyirma.BASKIN_KARISIM
                assertArrayEquals("$ad baskın yol karışımı", FloatArray(karisim.size) { (a * karisim[it] + (1 - a) * y[it]).toFloat() }, h.ses, 1e-6f)
                val tam = NmfAyirma.ayirHedef(karisim, sr, eser, hedef, baskinKarisim = 1.0)
                assertArrayEquals("$ad α = 1: kayıt olduğu gibi", karisim, tam.ses, 0f)
                val ref = if (hedef == "s") s else b
                assertEquals("$ad baskın yol SDR Python ile aynı", baskinSdr.getValue(ad), sdr(h.ses, ref), 0.05)
            } else assertArrayEquals("$ad baskın değilse ayrılmış ses", y, h.ses, 0f)
            assertEquals(ad, if (hedef == "b") 4 else 5, h.nota)
        }
    }

    private val baskinSdr = mapOf("baskin_s" to 23.148, "baskin_b" to 21.097)

    private fun sdr(x: FloatArray, r: FloatArray): Double {
        var er = 0.0; var ee = 0.0
        for (i in r.indices) { er += r[i].toDouble() * r[i]; val d = r[i].toDouble() - x[i]; ee += d * d }
        return 10 * Math.log10(er / ee)
    }

    @Test
    fun esikKapatilincaHicAtlanmaz() {
        val b = sentez(bas, 4.4, 0.0); val s = sentez(sop, 4.4, 1.0)
        val karisim = FloatArray(b.size) { s[it] + 0.1f * b[it] }
        val h = NmfAyirma.ayirHedef(karisim, sr, eser, "s", atlaEsikDb = Double.POSITIVE_INFINITY)
        assertFalse(h.atlandi)
        // Ayırma payı yolu (X4 C) ayir'ı doğrudan kullanır: atlama onu etkilemez
        assertArrayEquals(NmfAyirma.ayir(karisim, sr, eser).getValue("s").ses, h.ses, 0f)
    }

    @Test
    fun oburPartiYoksaHesaplanamaz() {
        val s = sentez(sop, 4.4, 1.0)
        val tek = Score("t", null, listOf(hat("s", sop, 0.0)), olcu, 120.0, fromRecording = true)
        val h = NmfAyirma.ayirHedef(s, sr, tek, "s")
        assertEquals(null, h.baskinlikDb)
        assertFalse(h.atlandi)
    }
}
