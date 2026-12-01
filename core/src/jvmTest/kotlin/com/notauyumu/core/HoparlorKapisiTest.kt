package com.notauyumu.core

import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.hoparlor.HoparlorDegerlendirici
import com.notauyumu.core.hoparlor.ORAN_ESIK_DB
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * K-023 (UYUM #196): koristin sesi telefonun yankısından güçlü değilse oturum puanı "güvenilmez" sayılır.
 * Aynı söyleyiş, aynı oda; yalnız koristin yankıya göre düzeyi değişir. Ölçülen oran gerçek düzeyin 6–10 dB altında
 * çıkar (beklenen yankı tepe tutucuyla, yani fazla tahmin edilir); eşik bu ölçülen birimde seçildi (K-023).
 */
class HoparlorKapisiTest {
    private val sr = HoparlorDeneyi.SR

    private fun ton(midi: Int, sn: Double, genlik: Double): FloatArray {
        val f = Pitch.midiToFreq(midi.toDouble())
        return FloatArray((sn * sr).toInt()) { i -> (genlik * (1..4).sumOf { h -> 0.7.pow(h - 1) * sin(2 * PI * h * f * i / sr) }).toFloat() }
    }

    private fun oturum(koristYankiDb: Double): HoparlorDegerlendirici {
        val rnd = Random(3)
        val sn = 6.0
        val parti = VoiceLine("a", "Alto", "Alto", listOf(Note(64, 0.0, sn, 1, null, 1)))
        val calan = listOf(SynthEvent(0.0, sn, 55, SoundKind.OTHER))
        val k = HoparlorDeneyi.KOSULLAR[1]
        val h = HoparlorDeneyi.durtu(k.rt60, k.gecikme, rnd)
        val ref = ton(55, sn, 0.2)
        val yanki = Fft.evris(HoparlorDeneyi.hoparlor(ref, k.surus), h).copyOf(ref.size)
        val korist0 = ton(64, sn, 0.2)
        val rms = { x: FloatArray -> kotlin.math.sqrt(x.sumOf { (it * it).toDouble() } / x.size) }
        val ky = rms(korist0) / rms(yanki) / 10.0.pow(koristYankiDb / 20)
        val d = (k.gecikme * sr).toInt()
        val mik = FloatArray(ref.size) { ((if (it >= d) korist0[it - d] else 0f) + yanki[it] * ky + rnd.nextGaussian() * 1e-4).toFloat() }
        val kal = HoparlorDeneyi.kalibre(k, h, ky, rnd)
        val deg = HoparlorDegerlendirici(sr, kal, parti, calan, hoparlorTinisi = false)
        var i = 0
        while (i < mik.size) { val e = minOf(mik.size, i + 1024); deg.isle(mik.copyOfRange(i, e), ref.copyOfRange(i, e)); i = e }
        return deg
    }

    @Test
    fun koristYankidanGucluyseKapiAcikZayifsaKapali() {
        val guclu = oturum(16.0)
        val zayif = oturum(-6.0)
        assertNotNull(guclu.koristYankiDb); assertNotNull(zayif.koristYankiDb)
        println("KAPI güçlü=${guclu.koristYankiDb} zayıf=${zayif.koristYankiDb} eşik=$ORAN_ESIK_DB")
        assertTrue("güçlü korist: ${guclu.koristYankiDb}", guclu.puanGuvenilir)
        assertFalse("zayıf korist: ${zayif.koristYankiDb}", zayif.puanGuvenilir)
        assertTrue(guclu.koristYankiDb!! > zayif.koristYankiDb!! + 6)
    }
}
