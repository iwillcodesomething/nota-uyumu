package com.notauyumu.core

import com.notauyumu.core.dsp.YenidenOrnekleyici
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * SwiftF0 (saf Kotlin) duman testi, ONNX Runtime'sız: JVM ve JS'de koşar. ONNX ile bire bir karşılaştırma jvmTest'te
 * (`SwiftF0AltinTest`). Bütün girişler kodla üretilir.
 */
class SwiftF0Test {
    private fun sinus(hz: Double, sn: Double, sr: Int, genlik: Double = 0.3) =
        FloatArray((sn * sr).toInt()) { (genlik * sin(2 * PI * hz * it / sr)).toFloat() }

    /** Harmonikli ton (ses benzeri): yalın sinüste özgün model de güveni ~0,5'te tutuyor (altın testte görüldü). */
    private fun ton(hz: Double, sn: Double, sr: Int) = FloatArray((sn * sr).toInt()) {
        (0.2 * sin(2 * PI * hz * it / sr) + 0.1 * sin(4 * PI * hz * it / sr) + 0.05 * sin(6 * PI * hz * it / sr)).toFloat()
    }

    private fun cent(a: Double, b: Double) = 1200 * ln(a / b) / ln(2.0)

    private fun ortaKareler(r: SwiftF0Sonuc) = (r.size / 4) until (3 * r.size / 4)

    @Test
    fun tonPerdesi16kVe44k() {
        for (sr in listOf(16000, 44100)) {
            val r = SwiftF0.detect(ton(220.0, 1.5, sr), sr)
            assertEquals(1500 / 16, r.size, "kare sayısı, sr=$sr")
            for (i in ortaKareler(r)) {
                assertTrue(r.guven[i] >= 0.9, "sr=$sr kare $i güven ${r.guven[i]}")
                assertTrue(abs(cent(r.hz[i], 220.0)) < 10, "sr=$sr kare $i ${r.hz[i]} Hz")
            }
            assertEquals(5 * SwiftF0.KARE_SN, r.zamanSn[5], 1e-12)
        }
    }

    @Test
    fun sessizlikSesliDegil() {
        val r = SwiftF0.detect(FloatArray(16000), 16000)
        assertTrue(r.guven.all { it == 0.0 }, "sessizlikte güven 0")
        assertTrue(r.duzeyDb.all { it == -140.0 }, "sessizlikte düzey -140 dB")
    }

    @Test
    fun bantDisiPerdeSesliDegil() {
        // 220 Hz, bant 300–600 Hz: ArgMax bant dışında → güven 0 ya da perde bantta
        val r = SwiftF0.detect(sinus(220.0, 1.0, 16000), 16000, fmin = 300.0, fmax = 600.0)
        for (k in ortaKareler(r)) assertTrue(r.guven[k] == 0.0 || r.hz[k] in 290.0..620.0, "kare $k: ${r.hz[k]} Hz ${r.guven[k]}")
    }

    @Test
    fun kisaSesTekKare() {
        val r = SwiftF0.detect(sinus(300.0, 0.01, 16000), 16000)
        assertEquals(1, r.size)
    }

    @Test
    fun akisTopluIleAyni() {
        // Perde kayması + iki farklı blok boyu; 16 kHz ve 44,1 kHz (yeniden örnekleyici de akışlı)
        for (sr in listOf(16000, 44100)) {
            val n = (1.3 * sr).toInt()
            var faz = 0.0
            val ses = FloatArray(n) {
                val hz = 150.0 * kotlin.math.exp(ln(3.0) * it / n)
                faz += 2 * PI * hz / sr
                (0.25 * sin(faz) + 0.08 * sin(2 * faz)).toFloat()
            }
            val toplu = SwiftF0.detect(ses, sr)
            for (blok in listOf(sr / 25, 3001)) {
                val akis = SwiftF0.akis()
                val parcalar = ArrayList<SwiftF0Sonuc>()
                var i = 0
                while (i < n) { val j = minOf(n, i + blok); parcalar += akis.besle(ses.copyOfRange(i, j), sr); i = j }
                parcalar += akis.bitir()
                val a = SwiftF0Sonuc.birlestir(parcalar)
                assertEquals(toplu.size, a.size, "sr=$sr blok=$blok kare sayısı")
                for (k in 0 until a.size) {
                    assertEquals(toplu.zamanSn[k], a.zamanSn[k], 1e-9)
                    assertEquals(toplu.hz[k], a.hz[k], 1e-9 * toplu.hz[k], "sr=$sr blok=$blok kare $k perde")
                    assertEquals(toplu.guven[k], a.guven[k], 1e-9, "sr=$sr blok=$blok kare $k güven")
                    assertEquals(toplu.duzeyDb[k], a.duzeyDb[k], 1e-9)
                }
            }
        }
    }

    @Test
    fun yenidenOrnekleyiciAkisTopluIleAyni() {
        val x = sinus(440.0, 0.5, 48000)
        val toplu = YenidenOrnekleyici.donustur(x, 48000, 16000)
        assertEquals(8000, toplu.size)
        val r = YenidenOrnekleyici(48000, 16000)
        val parca = ArrayList<FloatArray>()
        var i = 0
        while (i < x.size) { val j = minOf(x.size, i + 777); parca += r.isle(x.copyOfRange(i, j)); i = j }
        parca += r.bitir()
        val akis = parca.fold(FloatArray(0)) { a, b -> a + b }
        assertEquals(toplu.toList(), akis.toList())
        // Gecikme dengelenmiş: çıkış örneği j girişte 3j'ye denk
        for (j in 1000 until 7000 step 97) assertEquals(x[3 * j].toDouble(), toplu[j].toDouble(), 2e-3)
    }

    /** M-X2.8 için kaba süre: 10 sn ses (ilk çağrı ağırlık çözme ve ısınma için ayrı). */
    @Test
    fun sure10sn() {
        val ses = ton(196.0, 10.0, 16000)
        SwiftF0.detect(ses.copyOf(16000), 16000)
        val bas = TimeSource.Monotonic.markNow()
        val r = SwiftF0.detect(ses, 16000)
        val ms = bas.elapsedNow().inWholeMilliseconds
        println("SwiftF0 süre: 10 sn ses ${r.size} kare, $ms ms, gerçek zaman katsayısı ${ms / 10000.0}")
        assertEquals(625, r.size)
    }
}
