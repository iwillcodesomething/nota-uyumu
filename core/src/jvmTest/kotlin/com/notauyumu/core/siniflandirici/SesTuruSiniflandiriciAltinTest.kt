package com.notauyumu.core.siniflandirici

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.paket.Json
import org.junit.AfterClass
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * EK3 X2 (K-043) altın test: saf Kotlin [SesTuruSiniflandirici] (commonMain; ağırlık `app/src/main/assets/siniflandirici/
 * mn04.bin`, `scripts/mn04_disa_aktar.py`)
 *  (a) özgün EfficientAT torch ön işlemesi ve torch modeliyle (`resources/siniflandirici/altin.json`, `scripts/x2_kapi_altin.py`),
 *  (b) aynı log-mel girişinde ONNX Runtime'daki `mn04.onnx` ile (altın sinyal + farklı hız ve boydaki rastgele sentetik
 *      sinyaller; pencere pencere bütün 527 logit ve lojistik puan)
 * karşılaştırılır. Ölçüt: log-mel, logit ve puan en büyük |Δ| ≤ 1e-3; ORT'ye karşı logit daha sıkı, ≤ 1e-4 (ölçülen
 * ≈2e-5; puan 527 terimli toplam olduğundan ≈2e-4, ölçütü 1e-3).
 * Girişler kodla üretilir (telif yok). ORT yalnız bu testte; külliyat ölçümü ürün koduyla koşar ([SiniflandiriciKapi]).
 */
class SesTuruSiniflandiriciAltinTest {
    companion object {
        private val env = OrtEnvironment.getEnvironment()
        private val oturum: OrtSession = env.createSession(
            SesTuruSiniflandiriciAltinTest::class.java.getResourceAsStream("/siniflandirici/mn04.onnx")!!.readBytes(),
            OrtSession.SessionOptions().apply { setIntraOpNumThreads(1); setInterOpNumThreads(1) },
        )
        private val agirlik: ByteArray by lazy { SiniflandiriciKapi.agirlikDosyasi().readBytes() }
        private val s: SesTuruSiniflandirici by lazy { SesTuruSiniflandirici(agirlik) }

        @AfterClass @JvmStatic fun kapat() = oturum.close()

        /** ORT: mel [1,1,128,t] → 527 logit. */
        fun ort(mel: FloatArray, t: Int): FloatArray =
            OnnxTensor.createTensor(env, FloatBuffer.wrap(mel), longArrayOf(1, 1, 128, t.toLong())).use { x ->
                oturum.run(mapOf("mel" to x), setOf("logits")).use { r ->
                    val b = (r.get("logits").get() as OnnxTensor).floatBuffer
                    require(b.remaining() == 527)
                    FloatArray(527).also { b.get(it) }
                }
            }
    }

    @Suppress("UNCHECKED_CAST")
    private fun kaynak(ad: String): Map<String, Any?> =
        Json.parse(javaClass.getResourceAsStream("/siniflandirici/$ad")!!.readBytes().decodeToString()) as Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun sayilar(v: Any?): List<Double> = (v as List<Number>).map { it.toDouble() }

    private fun duz(lm: Array<FloatArray>, b: Int, g: Int) = FloatArray(128 * g).also { for (m in 0 until 128) lm[m].copyInto(it, m * g, b, b + g) }

    @Test
    fun logMelVeLogitOzgunTorchIleAyni() {
        val a = kaynak("altin.json")
        val ses = SiniflandiriciKapi.sentetik((a["n"] as Number).toInt(), (a["sr"] as Number).toInt())
        val lm = SesTuruSiniflandirici.logMel(ses)
        assertEquals((a["T"] as Number).toInt(), lm[0].size)
        val kareler = sayilar(a["mel_kareler"]).map { it.toInt() }
        @Suppress("UNCHECKED_CAST") val mel = (a["mel"] as List<Any?>).map(::sayilar)
        var dMel = 0.0
        kareler.forEachIndexed { q, f -> for (m in 0 until 128) dMel = max(dMel, abs(lm[m][f] - mel[q][m])) }
        @Suppress("UNCHECKED_CAST") val araliklar = (a["logit_araliklar"] as List<Any?>).map(::sayilar)
        @Suppress("UNCHECKED_CAST") val logit = (a["logit"] as List<Any?>).map(::sayilar)
        var dLogit = 0.0
        araliklar.forEachIndexed { q, ar ->
            val b = ar[0].toInt(); val g = ar[1].toInt() - b
            val o = s.logitPencere(duz(lm, b, g), g)
            for (k in 0 until 527) dLogit = max(dLogit, abs(o[k] - logit[q][k]))
        }
        println("SINIFLANDIRICI-ALTIN-TORCH log-mel en büyük |Δ| %.2e (%d kare × 128), logit en büyük |Δ| %.2e (%d giriş × 527)".format(dMel, kareler.size, dLogit, araliklar.size))
        assertTrue("log-mel |Δ| $dMel", dMel <= 1e-3)
        assertTrue("logit |Δ| $dLogit", dLogit <= 1e-3)
    }

    /** Rastgele sentetik sinyal: birkaç kısa ton parçası (vibratolu), gürültü, sessizlik ve tıklama. */
    private fun rastgeleSinyal(r: Random, n: Int, sr: Int): FloatArray {
        val x = FloatArray(n)
        var i = 0
        while (i < n) {
            val boy = min(n - i, (sr * (0.1 + 0.6 * r.nextDouble())).toInt())
            when (r.nextInt(4)) {
                0 -> { val f = 80.0 + 900.0 * r.nextDouble(); val g = 0.05 + 0.5 * r.nextDouble()
                    for (k in 0 until boy) { val t = k.toDouble() / sr; x[i + k] = (g * (sin(2 * PI * f * t + 0.8 * sin(2 * PI * 5.5 * t)) + 0.4 * sin(4 * PI * f * t))).toFloat() } }
                1 -> { val g = 0.3 * r.nextDouble(); for (k in 0 until boy) x[i + k] = (g * (2 * r.nextDouble() - 1)).toFloat() }
                2 -> {}
                else -> { for (k in 0 until boy) x[i + k] = if (k % (sr / 7) == 0) 0.9f else 0f }
            }
            i += boy
        }
        return x
    }

    @Test
    fun logitVePuanOrtIleAyni() {
        val k = LojistikKapi.VARSAYILAN
        val r = Random(20261203)
        val sinyaller = listOf(
            Triple("altin", SiniflandiriciKapi.sentetik(80000, 32000), 32000),
            Triple("altin-22k", SiniflandiriciKapi.sentetik(3 * 22050, 22050), 22050),
            Triple("r48k", rastgeleSinyal(r, 48000 * 3 + 1234, 48000), 48000),
            Triple("r44k", rastgeleSinyal(r, 44100 * 2, 44100), 44100),
            Triple("r16k", rastgeleSinyal(r, 16000 * 4 + 77, 16000), 16000),
            Triple("kisa-0,6sn", rastgeleSinyal(r, 9600, 16000), 16000),
            Triple("sessiz", FloatArray(32000 * 2), 32000),
        )
        var dLogit = 0.0; var dPuan = 0.0; var pencere = 0
        for ((ad, ses, sr) in sinyaller) {
            val l = s.logitler(ses, sr)
            val p = s.pencerePuanlari(ses, sr)
            val a32 = if (sr == 32000) ses else com.notauyumu.core.dsp.YenidenOrnekleyici.donustur(ses, sr, 32000)
            val lm = SesTuruSiniflandirici.logMel(a32)
            val t = lm[0].size
            val g = min(100, t)
            assertEquals(ad, SesTuruSiniflandirici.pencereSayisi(t), l.size)
            assertEquals(ad, l.size, p.sayi)
            var dl = 0.0; var dp = 0.0
            for (j in l.indices) {
                val o = ort(duz(lm, j * 25, g), g)
                for (c in 0 until 527) dl = max(dl, abs(l[j][c] - o[c]).toDouble())
                dp = max(dp, abs(p.puan[j] - k.puan(o)))
                assertEquals(SesTuruSiniflandirici.pencereMerkeziSn(j, g), p.merkezSn[j], 0.0)
            }
            println("SINIFLANDIRICI-ALTIN-ORT %-11s %d pencere: logit en büyük |Δ| %.2e, puan |Δ| %.2e".format(ad, l.size, dl, dp))
            dLogit = max(dLogit, dl); dPuan = max(dPuan, dp); pencere += l.size
        }
        println("SINIFLANDIRICI-ALTIN-ORT toplam %d pencere: logit en büyük |Δ| %.2e, puan en büyük |Δ| %.2e".format(pencere, dLogit, dPuan))
        assertTrue("logit |Δ| $dLogit", dLogit <= 1e-4)
        assertTrue("puan |Δ| $dPuan", dPuan <= 1e-3)
    }

    @Test
    fun lojistikSabitiEgitimDosyasiylaAyni() {
        val j = kaynak("kapi-lojistik.json")
        val k = LojistikKapi.VARSAYILAN
        assertArrayEquals(sayilar(j["agirlik"]).toDoubleArray(), k.agirlik, 0.0)
        assertEquals((j["sabit"] as Number).toDouble(), k.sabit, 0.0)
        assertEquals((j["esik"] as Number).toDouble(), k.esik, 0.0)
    }

    @Test
    fun bozukAgirlikReddedilir() {
        for ((ad, b) in listOf(
            "sihir" to agirlik.copyOf().also { it[0] = 'X'.code.toByte() },
            "sürüm" to agirlik.copyOf().also { it[4] = 9 },
            "kesik" to agirlik.copyOf(agirlik.size - 100),
            "fazla" to agirlik.copyOf(agirlik.size + 4),
        )) {
            try { SesTuruSiniflandirici(b); fail("$ad kabul edildi") } catch (_: IllegalArgumentException) {}
        }
    }

    @Test
    fun kisaVeBelirlenimci() {
        assertEquals(0, s.pencerePuanlari(FloatArray(500), 32000).sayi)
        val ses = SiniflandiriciKapi.sentetik(22050 * 2, 22050)
        val a = s.pencerePuanlari(ses, 22050); val b = s.pencerePuanlari(ses, 22050)
        assertTrue(a.puan.contentEquals(b.puan))
        assertEquals(5, a.sayi) // T = 201 kare → 1 + (201 − 100) / 25
        assertEquals(0.5, a.merkezSn[0], 1e-12); assertEquals(1.5, a.merkezSn[4], 1e-12)
    }

    /** Süre (tek iş parçacığı): 60 sn 44,1 kHz ses. Ölçüt değil, rapor içindir (ısınmadan sonra 2 koşunun en iyisi). */
    @Test
    fun sure60sn() {
        val r = Random(5)
        val ses = rastgeleSinyal(r, 44100 * 60, 44100)
        s.pencerePuanlari(ses.copyOf(44100 * 5), 44100) // ısınma
        var enIyi = Long.MAX_VALUE
        repeat(2) {
            val t0 = System.nanoTime()
            s.pencerePuanlari(ses, 44100)
            enIyi = min(enIyi, System.nanoTime() - t0)
        }
        // parçalar: yeniden örnekleme + log-mel ayrı
        val t1 = System.nanoTime()
        val lm = SesTuruSiniflandirici.logMel(com.notauyumu.core.dsp.YenidenOrnekleyici.donustur(ses, 44100, 32000))
        val onIslem = System.nanoTime() - t1
        println("SINIFLANDIRICI-SURE JVM 60 sn ses: toplam %.0f ms (%.1f ms / ses sn), bunun ön işlemi (32 kHz + log-mel) %.0f ms; %d pencere".format(
            enIyi / 1e6, enIyi / 1e6 / 60, onIslem / 1e6, SesTuruSiniflandirici.pencereSayisi(lm[0].size)))
    }
}
