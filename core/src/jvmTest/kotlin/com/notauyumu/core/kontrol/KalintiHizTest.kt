package com.notauyumu.core.kontrol

import org.junit.Assume.assumeTrue
import org.junit.Test
import kotlin.test.assertTrue

/**
 * K-076 3(c) M-RU.8 girdisi: 3 dk sentetik referans üstü kaydın (22,05 kHz) [KalintiTemizleyici] JVM süresi ve aynı
 * kayıtta korist SDR kazancı. Ağır: yalnız KALINTI_HIZ=1 ile (agir_is.sh altında).
 */
class KalintiHizTest {
    @Test fun ucDakikaKayit() {
        assumeTrue("KALINTI_HIZ=1 değil", System.getenv("KALINTI_HIZ") == "1")
        val sr = 22050
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = mapOf(3 to 2, 11 to 12), duzeyDb = 0.0, tohum = 31, tekrar = 15)
        val sure = o.kayit.size.toDouble() / sr
        // ısınma (JIT) kısa parçada
        KalintiTemizleyici.temizle(o.kayit.copyOf(sr * 20), sr, o.referans, sr, o.hiza, o.eser, "Soprano")
        val t0 = System.nanoTime()
        val s = KalintiTemizleyici.temizle(o.kayit, sr, o.referans, sr, o.hiza, o.eser, "Soprano")
        val sn = (System.nanoTime() - t0) / 1e9
        val ham = KalintiSentez.sdrDb(o.korist, o.kayit); val tem = KalintiSentez.sdrDb(o.korist, s.ses)
        println("KALINTI_HIZ kayıt ${"%.1f".format(sure)} sn, temizleme ${"%.2f".format(sn)} sn (JVM, tek iş parçacığı); SDR ham ${"%.1f".format(ham)} → ${"%.1f".format(tem)} dB; ${s.notalar.size} nota oranı")
        assertTrue(sure >= 180.0)
    }
}
