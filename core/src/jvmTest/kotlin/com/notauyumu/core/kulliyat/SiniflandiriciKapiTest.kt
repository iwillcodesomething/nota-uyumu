package com.notauyumu.core.kulliyat

import com.notauyumu.core.dsp.YenidenOrnekleyici
import com.notauyumu.core.paket.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

/**
 * EK3 X2 (K-043 b) altın test: [SiniflandiriciKapi]'nın Kotlin log-mel'i ve ONNX Runtime logitleri, özgün EfficientAT
 * torch ön işlemesi ve torch modeliyle aynı sentetik sinyalde karşılaştırılır (`resources/siniflandirici/altin.json`,
 * `scripts/x2_kapi_altin.py`). Ölçüt: log-mel ve logit en büyük |Δ| ≤ 1e-3. Ayrıca lojistik katmanın eğitildiği numpy
 * zinciriyle (`scripts/x2_kapi_egit.py`: YenidenOrnekleyici aktarımı → log-mel → ORT → puan) uçtan uca aynılık.
 */
class SiniflandiriciKapiTest {
    @Suppress("UNCHECKED_CAST")
    private fun kaynak(ad: String): Map<String, Any?> =
        Json.parse(javaClass.getResourceAsStream("/siniflandirici/$ad")!!.readBytes().decodeToString()) as Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private fun sayilar(v: Any?): List<Double> = (v as List<Number>).map { it.toDouble() }

    @Test
    fun logMelVeLogitOzgunTorchIleAyni() {
        val a = kaynak("altin.json")
        val ses = SiniflandiriciKapi.sentetik((a["n"] as Number).toInt(), (a["sr"] as Number).toInt())
        val lm = SiniflandiriciKapi.logMel(ses)
        assertEquals((a["T"] as Number).toInt(), lm[0].size)
        @Suppress("UNCHECKED_CAST") val kareler = sayilar(a["mel_kareler"]).map { it.toInt() }
        @Suppress("UNCHECKED_CAST") val mel = (a["mel"] as List<Any?>).map(::sayilar)
        var dMel = 0.0
        kareler.forEachIndexed { q, f -> for (m in 0 until 128) dMel = max(dMel, abs(lm[m][f] - mel[q][m])) }
        @Suppress("UNCHECKED_CAST") val araliklar = (a["logit_araliklar"] as List<Any?>).map(::sayilar)
        @Suppress("UNCHECKED_CAST") val logit = (a["logit"] as List<Any?>).map(::sayilar)
        var dLogit = 0.0
        araliklar.forEachIndexed { q, ar ->
            val b = ar[0].toInt(); val e = ar[1].toInt(); val g = e - b
            val buf = FloatArray(128 * g)
            for (m in 0 until 128) System.arraycopy(lm[m], b, buf, m * g, g)
            val o = SiniflandiriciKapi.calistir(buf, longArrayOf(1, 1, 128, g.toLong()))[0]
            for (k in 0 until 527) dLogit = max(dLogit, abs(o[k] - logit[q][k]))
        }
        println("SINIFLANDIRICI-ALTIN log-mel en büyük |Δ| %.2e (%d kare × 128), logit en büyük |Δ| %.2e (%d giriş × 527)".format(dMel, kareler.size, dLogit, araliklar.size))
        assertTrue("log-mel |Δ| $dMel", dMel <= 1e-3)
        assertTrue("logit |Δ| $dLogit", dLogit <= 1e-3)
    }

    @Test
    fun yenidenOrneklemeEgitimdekiAktarimlaAyni() {
        @Suppress("UNCHECKED_CAST") val y = kaynak("altin.json")["yeniden_ornekleme"] as Map<String, Any?>
        val out = YenidenOrnekleyici.donustur(SiniflandiriciKapi.sentetik(22050, 22050), 22050, 32000)
        assertEquals((y["n_cikis"] as Number).toInt(), out.size)
        val idx = sayilar(y["indis"]).map { it.toInt() }; val d = sayilar(y["deger"])
        val fark = idx.indices.maxOf { abs(out[idx[it]] - d[it]) }
        assertTrue("yeniden örnekleme |Δ| $fark", fark <= 1e-6)
    }

    @Test
    fun uctanUcaPuanEgitimZinciriyleAyniVeBelirlenimci() {
        val j = kaynak("kapi-lojistik.json")
        @Suppress("UNCHECKED_CAST") val ornek = sayilar((j["ornek"] as Map<String, Any?>)["puan"])
        val ses = SiniflandiriciKapi.sentetik(3 * 22050, 22050)
        val k1 = SiniflandiriciKapi.olustur(ses, 22050)
        val k2 = SiniflandiriciKapi.olustur(ses, 22050)
        assertEquals(ornek.size, k1.puan.size)
        val fark = ornek.indices.maxOf { abs(k1.puan[it] - ornek[it]) }
        println("SINIFLANDIRICI-UCTAN-UCA puan en büyük |Δ| %.2e (%d pencere)".format(fark, ornek.size))
        assertTrue("uçtan uca puan |Δ| $fark", fark <= 1e-3)
        assertTrue(k1.puan.contentEquals(k2.puan))
        // yabanci(t): merkezi en yakın pencere; kayıt dışı zaman uçtaki pencereye kenetlenir
        for (t in listOf(-1.0, 0.0, 0.6, 1.37, 2.9, 10.0)) assertEquals(k1.yabanci(t), k2.yabanci(t))
        val e = k1.esik
        assertEquals(k1.puan[0] < e, k1.yabanci(-5.0))
        assertEquals(k1.puan.last() < e, k1.yabanci(99.0))
        assertEquals(k1.puan[2] < e, k1.yabanci(0.5 + 2 * 0.25 + 0.1))
    }
}
