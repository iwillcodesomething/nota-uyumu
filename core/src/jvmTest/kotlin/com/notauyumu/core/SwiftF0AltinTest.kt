package com.notauyumu.core

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.FloatBuffer
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * EK3 X2.3 altın test: saf Kotlin [SwiftF0] ile özgün ONNX modelinin (swift-f0 0.3.0 `model.onnx`, ONNX Runtime)
 * çıktısı aynı sentetik girişlerde karşılaştırılır. ONNX tarafında swift-f0 `core.py`'nin `detect` ve `_run` ön/son
 * işlemi (1875 karelik pencereler, sessizlik kapısı) aynen uygulanır. Ölçüt: ONNX'in sesli bulduğu karelerde perde
 * ±1 cent ve güven ±0,01. Girişler kodla üretilir (telif yok).
 */
class SwiftF0AltinTest {
    companion object {
        private val env = OrtEnvironment.getEnvironment()
        private val modelBaytlari = SwiftF0AltinTest::class.java.getResourceAsStream("/swiftf0/model.onnx")!!.readBytes()
        private val oturum: OrtSession = env.createSession(modelBaytlari, OrtSession.SessionOptions())

        @AfterClass @JvmStatic fun kapat() = oturum.close()
    }

    private val sr = 16000

    /** ONNX Runtime ile swift-f0 `_run`: (perde, güven) — güvene sessizlik kapısı uygulanmış. */
    private fun ortCalistir(x: FloatArray, fmin: Float, fmax: Float): Pair<DoubleArray, DoubleArray> {
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1, x.size.toLong())).use { a ->
            OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(fmin)), longArrayOf()).use { lo ->
                OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(fmax)), longArrayOf()).use { hi ->
                    oturum.run(mapOf("audio" to a, "fmin" to lo, "fmax" to hi)).use { r ->
                        @Suppress("UNCHECKED_CAST")
                        val perde = (r.get("pitch").get().value as Array<DoubleArray>)[0]
                        @Suppress("UNCHECKED_CAST")
                        val guven = (r.get("confidence").get().value as Array<FloatArray>)[0].map { it.toDouble() }.toDoubleArray()
                        val n = guven.size
                        for (k in 0 until n) {
                            val bas = k * 256; val son = if (x.size >= 256) bas + 256 else x.size
                            var tepe = 0f
                            for (i in bas until son) tepe = max(tepe, abs(x[i]))
                            if (tepe < 1e-3f) guven[k] = 0.0
                        }
                        return perde to guven
                    }
                }
            }
        }
    }

    /** swift-f0 `detect` (16 kHz girişte): 1875 karelik pencereler, 11 kare sol, 10 kare sağ bağlam. */
    private fun ortDetect(x: FloatArray, fmin: Double, fmax: Double): Pair<DoubleArray, DoubleArray> {
        val n = max(1, x.size / 256)
        val perde = ArrayList<Double>(); val guven = ArrayList<Double>()
        var bas = 0
        while (bas < n) {
            val son = min(bas + 1875, n)
            val sol = max(0, bas - 11)
            val bitis = if (son < n) min(x.size, (son + 10) * 256) else x.size
            val (p, g) = ortCalistir(x.copyOfRange(sol * 256, bitis), fmin.toFloat(), fmax.toFloat())
            for (k in bas - sol until son - sol) { perde += p[k]; guven += g[k] }
            bas = son
        }
        return perde.toDoubleArray() to guven.toDoubleArray()
    }

    private fun sinus(hz: Double, sn: Double, genlik: Double = 0.3) =
        FloatArray((sn * sr).toInt()) { (genlik * sin(2 * PI * hz * it / sr)).toFloat() }

    private fun testere(hz: Double, sn: Double): FloatArray {
        val n = (sn * sr).toInt()
        val hmax = (7000 / hz).toInt()
        return FloatArray(n) { i -> (0.2 * (1..hmax).sumOf { k -> sin(2 * PI * k * hz * i / sr) / k }).toFloat() }
    }

    private fun gurultulu(hz: Double, sn: Double, snrDb: Double, tohum: Int): FloatArray {
        val temiz = testere(hz, sn)
        val rnd = Random(tohum)
        val pTemiz = temiz.sumOf { it.toDouble() * it } / temiz.size
        val sigma = sqrt(pTemiz / Math.pow(10.0, snrDb / 10))
        return FloatArray(temiz.size) { (temiz[it] + sigma * rnd.nextDouble(-1.0, 1.0) * sqrt(3.0)).toFloat() }
    }

    private fun kayma(hz0: Double, hz1: Double, sn: Double): FloatArray {
        val n = (sn * sr).toInt()
        var faz = 0.0
        return FloatArray(n) {
            val hz = hz0 * exp(ln(hz1 / hz0) * it / n)
            faz += 2 * PI * hz / sr
            (0.25 * sin(faz) + 0.1 * sin(2 * faz) + 0.05 * sin(3 * faz)).toFloat()
        }
    }

    /** Konuşma benzeri: perde atlamaları, sessiz aralar ve düşük düzeyli gürültü. */
    private fun parcali(tohum: Int): FloatArray {
        val rnd = Random(tohum)
        val out = FloatArray(4 * sr)
        var i = 0; var faz = 0.0
        while (i < out.size) {
            val uzun = (0.1 + rnd.nextDouble() * 0.4) * sr
            val hz = 80.0 * Math.pow(2.0, rnd.nextDouble() * 4)
            val sesli = rnd.nextDouble() < 0.7
            for (j in 0 until uzun.toInt()) {
                if (i >= out.size) break
                faz += 2 * PI * hz / sr
                val s = if (sesli) 0.2 * sin(faz) + 0.1 * sin(2 * faz) + 0.05 * sin(3 * faz) else 0.0
                out[i++] = (s + 0.003 * rnd.nextDouble(-1.0, 1.0)).toFloat()
            }
        }
        return out
    }

    private class Fark(val ad: String, var sesli: Int = 0, var kare: Int = 0, var cent: Double = 0.0, var guven: Double = 0.0,
                       var guvenHepsi: Double = 0.0, var karar: Int = 0)

    private val farklar = ArrayList<Fark>()

    private fun karsilastir(ad: String, x: FloatArray, fmin: Double = SwiftF0.FMIN, fmax: Double = SwiftF0.FMAX): Fark {
        val (p0, g0) = ortDetect(x, fmin, fmax)
        val r = SwiftF0.detect(x, sr, fmin, fmax)
        assertEquals("$ad kare sayısı", p0.size, r.size)
        val f = Fark(ad, kare = r.size)
        for (k in 0 until r.size) {
            f.guvenHepsi = max(f.guvenHepsi, abs(g0[k] - r.guven[k]))
            if ((g0[k] >= 0.5) != r.sesli(k)) f.karar++
            if (g0[k] < 0.5) continue
            f.sesli++
            f.cent = max(f.cent, abs(1200 * ln(r.hz[k] / p0[k]) / ln(2.0)))
            f.guven = max(f.guven, abs(g0[k] - r.guven[k]))
        }
        println("SwiftF0 altın: %-28s kare %5d sesli %5d  en büyük |Δcent| %.6f  |Δgüven| sesli %.2e, hepsi %.2e  sesli kararı farklı %d"
            .format(ad, f.kare, f.sesli, f.cent, f.guven, f.guvenHepsi, f.karar))
        farklar += f
        return f
    }

    @Test
    fun modelDosyasiAgirliklarlaAyni() {
        val sha = MessageDigest.getInstance("SHA-256").digest(modelBaytlari).joinToString("") { "%02x".format(it) }
        assertEquals("Kotlin ağırlıkları bu modelden üretildi (scripts/swiftf0_disa_aktar.py)", SwiftF0Agirliklar.MODEL_SHA256, sha)
    }

    @Test
    fun onnxIleAyni() {
        val girisler = listOf(
            "sinüs 220 Hz" to sinus(220.0, 3.0),
            "sinüs 880 Hz, düşük düzey" to sinus(880.0, 2.0, 0.01),
            "testere 110 Hz (harmonikli)" to testere(110.0, 3.0),
            "testere 330 Hz" to testere(330.0, 2.0),
            "gürültülü testere 196 Hz, 5 dB" to gurultulu(196.0, 3.0, 5.0, 7),
            "gürültülü testere 440 Hz, 0 dB" to gurultulu(440.0, 3.0, 0.0, 11),
            "sessizlik" to FloatArray(2 * sr),
            "çok kısık gürültü" to FloatArray(2 * sr) { ((it * 7919 % 1000) / 1000.0 * 1e-4).toFloat() },
            "perde kayması 100→800 Hz" to kayma(100.0, 800.0, 4.0),
            "perde kayması 700→60 Hz" to kayma(700.0, 60.0, 3.0),
            "parçalı (konuşma benzeri)" to parcali(3),
            "kısa (200 örnek)" to sinus(300.0, 200.0 / sr),
            "kısa (1000 örnek)" to sinus(300.0, 1000.0 / sr),
        )
        for ((ad, x) in girisler) karsilastir(ad, x)
        karsilastir("bant 100–400 Hz, kayma", kayma(80.0, 600.0, 3.0), 100.0, 400.0)
        // 1875 kareden uzun: pencereleme (11 sol / 10 sağ bağlam) iki yanda da aynı
        karsilastir("uzun 35 sn kayma + gürültü", FloatArray(35 * sr).also { a ->
            val k = kayma(120.0, 500.0, 35.0); val g = gurultulu(250.0, 35.0, 10.0, 5)
            for (i in a.indices) a[i] = 0.7f * k[i] + 0.3f * g[i]
        })
        val enCent = farklar.maxOf { it.cent }
        val enGuven = farklar.maxOf { it.guven }
        println("SwiftF0 altın ÖZET: ${farklar.sumOf { it.kare }} kare, ${farklar.sumOf { it.sesli }} sesli; en büyük |Δcent| = $enCent, " +
            "en büyük |Δgüven| (sesli) = $enGuven, (hepsi) = ${farklar.maxOf { it.guvenHepsi }}, sesli kararı farklı ${farklar.sumOf { it.karar }} kare")
        for (f in farklar) {
            assertTrue("${f.ad}: |Δcent| ${f.cent} > 1", f.cent <= 1.0)
            assertTrue("${f.ad}: |Δgüven| ${f.guven} > 0,01", f.guven <= 0.01)
        }
        assertTrue("sesli kare yok", farklar.sumOf { it.sesli } > 1000)
    }

    /** JVM süresi (M-X2.8): 10 sn ses, saf Kotlin ve ONNX Runtime; ısınmadan sonra 3 ölçümün en kısası. */
    @Test
    fun sure() {
        val x = gurultulu(196.0, 10.0, 10.0, 1)
        fun olc(f: () -> Unit): Long { f(); return (0 until 3).minOf { val t = System.nanoTime(); f(); (System.nanoTime() - t) / 1_000_000 } }
        val kt = olc { SwiftF0.detect(x, sr) }
        val ort = olc { ortDetect(x, SwiftF0.FMIN, SwiftF0.FMAX) }
        val x44 = FloatArray(441000) { (0.3 * sin(2 * PI * 196.0 * it / 44100)).toFloat() }
        val kt44 = olc { SwiftF0.detect(x44, 44100) }
        // Akış: 4096 örneklik (256 ms) bloklar
        val akis = olc {
            val a = SwiftF0.akis(); var i = 0
            while (i < x.size) { a.besle(x.copyOfRange(i, min(x.size, i + 4096)), sr); i += 4096 }
            a.bitir()
        }
        println("SwiftF0 JVM süre (10 sn ses): saf Kotlin $kt ms (RTF ${kt / 10000.0}), 44,1 kHz giriş $kt44 ms, " +
            "akış 256 ms blok $akis ms, ONNX Runtime $ort ms")
    }
}
