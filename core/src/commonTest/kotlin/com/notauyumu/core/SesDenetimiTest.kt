package com.notauyumu.core

import com.notauyumu.core.kontrol.SesDenetimi
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SesDenetimiTest {
    private val sr = 16000
    private fun gurultu(sn: Double, db: Double, tohum: Int = 1): FloatArray {
        val g = 10.0.pow(db / 20) * 1.732 // tekdüze gürültünün RMS'i genlik/√3
        val r = Random(tohum)
        return FloatArray((sn * sr).toInt()) { ((r.nextDouble() * 2 - 1) * g).toFloat() }
    }

    @Test
    fun sifirVeOdaGurultusuSessiz() {
        assertTrue(SesDenetimi.sessiz(FloatArray(sr * 5), sr))
        assertTrue(SesDenetimi.sessiz(gurultu(5.0, -60.0), sr), "−60 dBFS oda gürültüsü")
        assertTrue(SesDenetimi.sessiz(FloatArray(10), sr), "pencereden kısa")
    }

    @Test
    fun tekTikKaydiSesliYapmaz() {
        val x = gurultu(5.0, -60.0)
        for (i in 8000 until 8800) x[i] = 0.8f // 50 ms tık, pencerelerin %1'i
        assertTrue(SesDenetimi.sessiz(x, sr))
    }

    @Test
    fun usuyenSesBileSesli() {
        // −40 dBFS (sessiz eşiğin 10 dB üstü) ve kaydın yalnız %20'sinde söylenen ses
        val x = gurultu(5.0, -60.0)
        val g = 10.0.pow(-40.0 / 20) * 1.414
        for (i in 0 until sr) x[i] += (g * sin(2 * PI * 220 * i / sr)).toFloat()
        assertFalse(SesDenetimi.sessiz(x, sr))
    }

    @Test
    fun soylenmisKayitSesli() {
        val x = gurultu(4.0, -60.0)
        for (i in x.indices) x[i] += (0.2 * sin(2 * PI * 196 * i / sr)).toFloat()
        assertFalse(SesDenetimi.sessiz(x, sr))
    }

    @Test
    fun uzunKayittaKisaSoylenmisBolumSesli() {
        // 3 dakikalık kayıt, yalnız ilk 10 saniyede söylenmiş (KontrolHikayeTest.hikaye8'in kaydı gibi)
        val x = gurultu(180.0, -60.0)
        for (i in 0 until 10 * sr) x[i] += (0.2 * sin(2 * PI * 196 * i / sr)).toFloat()
        assertFalse(SesDenetimi.sessiz(x, sr))
    }

    @Test
    fun yarimSaniyedenKisaSesSessiz() {
        val x = gurultu(5.0, -60.0)
        for (i in 0 until (0.3 * sr).toInt()) x[i] += (0.2 * sin(2 * PI * 196 * i / sr)).toFloat()
        assertTrue(SesDenetimi.sessiz(x, sr), "0,3 sn ses (öksürük, dokunma) kaydı sesli yapmaz")
    }
}
