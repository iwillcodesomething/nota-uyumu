package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-076 (a) [SizintiGiderici] ortak birim testleri (JVM + JS; kısa sentetik, telifsiz [SizintiSentez]). Kodek, saat kayması
 * ve süre: `SizintiGidericiJvmTest`.
 */
class SizintiGidericiTest {
    private fun ortanca(x: List<Double>) = x.sorted().let { if (it.isEmpty()) Double.NaN else it[it.size / 2] }

    @Test fun referansSessizkenKayitDegismez() {
        val o = SizintiSentez.uret(SizintiSentez.Kosul(sureSn = 4.0, tohum = 2))
        val s = SizintiGiderici().isle(o.mik, FloatArray(o.mik.size), o.sr)
        assertEquals(o.mik.size, s.temiz.size)
        assertTrue(SizintiSentez.sdr(o.mik, s.temiz) > 40.0, "yeniden kurma SDR ${SizintiSentez.sdr(o.mik, s.temiz)}")
        assertTrue(s.kalinti.oranDb.all { it >= 59f })
    }

    @Test fun koristSusarkenSizintiBastirilirVeKalintiBaskin() {
        val o = SizintiSentez.uret(SizintiSentez.Kosul(sureSn = 12.0, rt60 = 0.4, koristSusar = true, tohum = 3))
        val s = SizintiGiderici().isle(o.mik, o.referans, o.sr)
        val erle = SizintiSentez.erle(o.sizinti, s.temiz)
        assertTrue(erle >= ERLE_EN_AZ, "ERLE $erle")
        // korist susarken notaların ortanca kalıntı oranı eşiğin belirgin altında (puanlanmaz)
        val oran = o.notalar.map { s.kalinti.ortanca(it.bas + 0.1, it.son - 0.05) }
        assertTrue(ortanca(oran) < SizintiGiderici.Ayar().notaEsikDb - 6, "oranlar $oran")
    }

    @Test fun koristKorunurVeKalintiOraniAyirtEder() {
        // aynı parti hoca sesi referansta; korist her üç notadan birinde susar
        val o = SizintiSentez.uret(SizintiSentez.Kosul(sureSn = 12.0, rt60 = 0.4, duzeyDb = 3.0, ayniParti = true, susmaAraligi = 3, tohum = 4))
        val s = SizintiGiderici().isle(o.mik, o.referans, o.sr)
        val g = SizintiSentez.sdr(o.korist, o.mik); val c = SizintiSentez.sdr(o.korist, s.temiz)
        assertTrue(c - g >= 2.0, "ΔSDR ${c - g} ($g → $c)")
        val kor = o.notalar.filter { it.korist }.map { s.kalinti.ortanca(it.bas + 0.1, it.son - 0.05) }
        val yok = o.notalar.filter { !it.korist }.map { s.kalinti.ortanca(it.bas + 0.1, it.son - 0.05) }
        assertTrue(ortanca(kor) - ortanca(yok) >= 10.0, "söyleyen $kor susan $yok")
    }

    @Test fun kalintiOrtancasi() {
        val k = SizintiGiderici.Kalinti(0.0, 0.1, floatArrayOf(0f, 1f, 5f, 2f, 9f))
        assertEquals(3.5, k.ortanca(0.05, 0.45))   // kareler 1..4 → 1, 2, 5, 9 → (2 + 5) / 2
        assertEquals(1.0, k.ortanca(0.11, 0.12))   // aralıkta kare yok: en yakın
    }

    companion object { const val ERLE_EN_AZ = 15.0 }
}
