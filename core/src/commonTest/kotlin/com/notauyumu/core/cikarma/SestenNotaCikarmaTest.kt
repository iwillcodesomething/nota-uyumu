package com.notauyumu.core.cikarma

import com.notauyumu.core.SwiftF0
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * EK3 X4 (A) sesten nota çıkarma, JVM ve JS (Node) dumanı: Python zincirinin beklentisi (scripts/x4_cikarma_altin.py,
 * "tekrar" ve "legato" durumları) ve süre. Bire bir karşılaştırma jvmTest'te (`SestenNotaCikarmaAltinTest`). JS'de Float
 * işlemleri float32'ye yuvarlanmadığından SwiftF0 son basamaklarda farklıdır; tolerans bu yüzden 10 ms.
 */
class SestenNotaCikarmaTest {
    private fun kontrol(ad: String, beklenen: List<Triple<Double, Double, Int>>, bulunan: List<CikanNota>) {
        assertEquals(beklenen.size, bulunan.size, "$ad: nota sayısı, bulunan $bulunan")
        for ((i, b) in beklenen.withIndex()) {
            val k = bulunan[i]
            assertEquals(b.third, k.midi, "$ad nota $i midi")
            assertTrue(abs(b.first - k.basSn) <= 0.010 && abs(b.second - k.sonSn) <= 0.010, "$ad nota $i: beklenen $b, bulunan $k")
        }
    }

    @Test
    fun pythonBeklentisiyleAyni() {
        val tekrar = SestenNotaCikarma.cikar(X4Sentez.ses(X4Sentez.uret(16000, 3.0, X4Sentez.TEKRAR, -50.0, 30.0, 11)), 16000)
        kontrol("tekrar", listOf(Triple(0.19, 0.61, 57), Triple(0.62, 1.01, 57), Triple(1.03, 1.368, 57), Triple(1.44, 2.072, 60),
            Triple(2.14, 2.76, 55)), tekrar)
        val legato = SestenNotaCikarma.cikar(X4Sentez.ses(X4Sentez.uret(16000, 2.6, X4Sentez.LEGATO, -45.0, 35.0, 5)), 16000)
        kontrol("legato", listOf(Triple(0.14, 0.53, 50), Triple(0.53, 0.93, 50), Triple(0.93, 1.304, 50), Triple(1.34, 1.99, 53),
            Triple(1.99, 2.472, 53)), legato)
    }

    /** `test_x4_ortak.test_uygula_surum2_secenekleri` ile aynı durumlar (nb_uygula sürüm 2 seçenekleri). */
    @Test
    fun uygulaSurum2Secenekleri() {
        val n = 300
        fun pTepe(vararg t: Pair<Double, Double>) = DoubleArray(n).also { p -> for ((z, v) in t) p[kotlin.math.round(z / NotaBasi.HOP_SN).toInt()] = v }
        fun nota(b: Double, e: Double, m: Int) = CikanNota(b, e, m, 0.9)
        fun ozet(l: List<CikanNota>) = l.map { Triple(kotlin.math.round(it.basSn * 100) / 100, kotlin.math.round(it.sonSn * 100) / 100, it.midi) }
        val kapali = NotaBasi.UygulaAyar(bolEsik = 0.93, yaslaEsik = 0.7, yaslaOnceSn = 0.5, yaslaSonraSn = 0.08, yaslaSecim = 1,
            birlestirEsik = 0.0, kisaSn = 0.0, boslukYaslaSn = 0.0)
        val dar = kapali.copy(yaslaOnceSn = 0.06)
        val bolunmus = listOf(nota(0.5, 0.65, 60), nota(0.65, 0.8, 60), nota(0.8, 1.5, 60))
        var p = pTepe(0.5 to 1.0)
        assertEquals(3, NotaBasi.uygula(bolunmus, p, dar).size)
        assertEquals(listOf(Triple(0.5, 1.5, 60)), ozet(NotaBasi.uygula(bolunmus, p, dar.copy(birlestirEsik = 0.8))))
        assertEquals(2, NotaBasi.uygula(bolunmus.take(2), pTepe(0.5 to 1.0, 0.65 to 0.95), dar.copy(birlestirEsik = 0.8)).size)
        p = pTepe(1.0 to 1.0, 1.17 to 0.75)
        val tek = listOf(nota(1.2, 2.0, 62))
        assertEquals(1.17, NotaBasi.uygula(tek, p, kapali)[0].basSn, 1e-9)
        assertEquals(1.0, NotaBasi.uygula(tek, p, kapali.copy(yaslaSecim = 2, yaslaCeza = 0.75))[0].basSn, 1e-9)
        val gecis = listOf(nota(0.5, 1.0, 60), nota(1.0, 1.12, 61), nota(1.12, 2.0, 62))
        assertEquals(listOf(Triple(0.5, 1.12, 60), Triple(1.12, 2.0, 62)),
            ozet(NotaBasi.uygula(gecis, pTepe(0.5 to 1.0, 1.12 to 1.0), dar.copy(kisaSn = 0.2, kisaEsik = 0.7))))
        val atak = listOf(nota(1.0, 1.15, 55), nota(1.17, 2.0, 67))
        assertEquals(listOf(Triple(1.0, 2.0, 67)), ozet(NotaBasi.uygula(atak, pTepe(1.0 to 1.0, 1.17 to 0.75),
            kapali.copy(kisaSn = 0.2, kisaEsik = 0.7, kisaIleriEsik = 0.9, birlestirBoslukSn = 0.05))))
        val legato = listOf(nota(0.5, 1.0, 60), nota(1.09, 2.0, 62))
        p = pTepe(0.5 to 1.0)
        assertEquals(1.09, NotaBasi.uygula(legato, p, dar)[1].basSn, 1e-9)
        assertEquals(1.0, NotaBasi.uygula(legato, p, dar.copy(boslukYaslaSn = 0.25))[1].basSn, 1e-9)
        assertEquals(1.4, NotaBasi.uygula(listOf(nota(0.5, 1.0, 60), nota(1.4, 2.0, 62)), p, dar.copy(boslukYaslaSn = 0.25))[1].basSn, 1e-9)
        // modelin ayarı Python'daki uygula_ayar'la aynı (NotaBasiAgirlik, disa_aktar üretir)
        assertEquals(2, NotaBasi.UygulaAyar.MODEL.yaslaSecim)
    }

    @Test
    fun bosKisaVeSessizSes() {
        assertEquals(emptyList(), SestenNotaCikarma.cikar(FloatArray(0), 16000))
        assertEquals(emptyList(), SestenNotaCikarma.cikar(FloatArray(800), 16000))
        assertEquals(emptyList(), SestenNotaCikarma.cikar(FloatArray(44100), 44100))
        // 50 ms ton: çökmez, nota çıkmaz (en kısa nota 60–90 ms)
        val kisa = X4Sentez.ses(X4Sentez.uret(16000, 0.05, listOf(X4Sentez.Nota(0.0, 0.05, 60)), -60.0, 0.0, 1))
        assertEquals(emptyList(), SestenNotaCikarma.cikar(kisa, 16000))
    }

    /** E4 için süre (M-X4.8 hesabına girdi): 60 sn ses, 16 kHz. İlk çağrı ağırlık çözme ve ısınma için ayrı. */
    @Test
    fun sure60sn() {
        val notalar = List(140) { i -> X4Sentez.Nota(0.1 + i * 0.42, 0.1 + i * 0.42 + 0.38, 45 + (i * 5) % 17) }
        val ses = X4Sentez.ses(X4Sentez.uret(16000, 60.0, notalar, -45.0, 30.0, 7))
        SestenNotaCikarma.cikar(ses.copyOf(32000), 16000)
        val bas = TimeSource.Monotonic.markNow()
        val r = SestenNotaCikarma.cikar(ses, 16000)
        val ms = bas.elapsedNow().inWholeMilliseconds
        val bas2 = TimeSource.Monotonic.markNow()
        SwiftF0.detect(ses, 16000)
        val msPerde = bas2.elapsedNow().inWholeMilliseconds
        println("SestenNotaCikarma süre: 60 sn ses, ${r.size} nota, $ms ms (SwiftF0 tek başına $msPerde ms), " +
            "gerçek zaman katsayısı ${ms / 60000.0}")
        assertTrue(r.size >= 120, "60 sn sentezde 140 notanın çoğu bulunmalı: ${r.size}")
    }
}
