package com.notauyumu.core.kontrol.sizinti

import com.notauyumu.core.cikarma.X4Sentez
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.SembolikKontrolMotoru
import com.notauyumu.core.Score
import kotlin.math.exp
import kotlin.math.log10
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * K-076 m.3(b) sızıntı çıkarma (SpeexDSP MDF portu, iki geçiş) birim testleri; SENTETİK ses (X4Sentez), JVM ve JS.
 * Ölçüm değil: portun çalıştığını ve bayraksız motorun aynı kaldığını sınar (ölçüm `scripts/sizinti_b_olc.py`).
 */
class SizintiCikarmaTest {
    private val SR = 16000
    private val SURE = 6.0

    /** Hoca/piyano yerine: başka perdelerde ardışık notalar (referans). */
    private fun referans(): FloatArray {
        val r = Random(5)
        val n = (0 until 20).map { i -> X4Sentez.Nota(0.1 + i * 0.29, 0.1 + i * 0.29 + 0.26, 48 + r.nextInt(0, 14)) }
        return X4Sentez.ses(X4Sentez.uret(SR, SURE, n, -70.0, 25.0, 3))
    }

    /** Korist: 2–5 sn arası, referanstan farklı perdeler. */
    private fun korist(): FloatArray {
        val n = (0 until 6).map { i -> X4Sentez.Nota(2.0 + i * 0.5, 2.0 + i * 0.5 + 0.45, 64 + (i * 3) % 7) }
        return X4Sentez.ses(X4Sentez.uret(SR, SURE, n, -70.0, 30.0, 9))
    }

    /** Hoparlör → oda: 30 örnek gecikme + 60 ms üstel sönen tepki (belirlenimci). */
    private fun yanki(x: FloatArray, kazanc: Double): FloatArray {
        val r = Random(17)
        val h = DoubleArray(960) { k -> if (k < 30) 0.0 else (r.nextDouble() * 2 - 1) * exp(-(k - 30) / 150.0) }
        h[30] = 1.0
        val y = FloatArray(x.size)
        for (i in x.indices) { var s = 0.0; for (k in h.indices) if (i - k >= 0) s += h[k] * x[i - k]; y[i] = (s * kazanc).toFloat() }
        return y
    }

    private fun guc(x: FloatArray, a: Int, b: Int): Double { var s = 0.0; for (i in a until b) s += x[i].toDouble() * x[i]; return s }

    /** Ölçek değişmez SDR; çıktı ±4 örnek gecikme içinde en iyi hizada (DC çentiği ≈ 2 örnek geciktirir). */
    private fun sdr(y: FloatArray, s: FloatArray, a: Int, b: Int): Double = (-4..4).maxOf { lag ->
        var ys = 0.0; var ss = 0.0
        for (i in a until b) { ys += y[i + lag].toDouble() * s[i]; ss += s[i].toDouble() * s[i] }
        val al = ys / ss
        var e = 0.0
        for (i in a until b) { val d = y[i + lag] - al * s[i]; e += d * d }
        10 * log10(al * al * ss / e)
    }

    @Test
    fun koristSusarkenSizintiBastirilir() {
        val ref = referans()
        val mik = yanki(ref, 0.5)
        val cik = SizintiCikarma.temizle(mik, SR, ref, SizintiCikarma.Ayar(suzgecSn = 0.08))
        val a = SR; val b = mik.size
        val erle = 10 * log10(guc(mik, a, b) / guc(cik, a, b))
        assertTrue(erle >= 20.0, "ERLE $erle dB")
    }

    @Test
    fun ikiGecisTekGecistenIyi() {
        val ref = referans()
        val mik = yanki(ref, 0.5)
        val bir = SizintiCikarma.temizle(mik, SR, ref, SizintiCikarma.Ayar(suzgecSn = 0.08, gecis = 1))
        val iki = SizintiCikarma.temizle(mik, SR, ref, SizintiCikarma.Ayar(suzgecSn = 0.08, gecis = 2))
        assertTrue(guc(iki, 0, SR) < guc(bir, 0, SR), "ısınmış süzgeç ilk saniyede daha az sızıntı bırakmalı")
    }

    @Test
    fun koristKorunur() {
        val ref = referans(); val k = korist()
        val sizinti = yanki(ref, 0.8)
        val mik = FloatArray(k.size) { k[it] + sizinti[it] }
        val cik = SizintiCikarma.temizle(mik, SR, ref, SizintiCikarma.Ayar(suzgecSn = 0.08))
        val a = 2 * SR; val b = 5 * SR
        val once = sdr(mik, k, a, b); val sonra = sdr(cik, k, a, b)
        assertTrue(sonra - once >= 10.0, "SDR $once → $sonra dB")
    }

    @Test
    fun referansSessizseKayitDegismez() {
        val k = korist()
        val cik = SizintiCikarma.temizle(k, SR, FloatArray(k.size))
        // Speex DC çentiği (yüksek geçiren, ≈ 46 Hz) düşük perdede faz/genlik kaydırır: SDR ≈ 13–14 dB (C ile aynı davranış)
        val d = sdr(cik, k, SR, k.size - 8)
        assertTrue(d >= 12.0, "yalnız DC çentiği kalmalı: $d dB")
    }

    @Test
    fun kareBoyu() {
        assertEquals(256, SizintiCikarma.kareBoyu(16000))
        assertEquals(512, SizintiCikarma.kareBoyu(22050))
    }

    @Test
    fun bayraksizMotorAyniSes() {
        val k = korist()
        val g = KontrolGirdisi(k, SR, Score("t", null, emptyList(), emptyList(), 120.0), "t", "s", calinanReferans = referans(), calinanReferansOrnekleme = SR)
        assertSame(k, SembolikKontrolMotoru().sizintisizSes(g), "bayrak kapalı: aynı dizi (bit bit aynı)")
        val acik = SembolikKontrolMotoru.Ayar(sizintiCikarma = SizintiCikarma.Ayar())
        assertSame(k, SembolikKontrolMotoru(acik).sizintisizSes(g), "hizalayıcı yok: aynı dizi")
        val m = SembolikKontrolMotoru(acik, referansHizalayici = { it.calinanReferans })
        assertNotSame(k, m.sizintisizSes(g))
    }
}
