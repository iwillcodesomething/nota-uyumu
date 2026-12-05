package com.notauyumu.core.siniflandirici

import com.notauyumu.core.SwiftF0Sonuc
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** K-045 karar kuralı: dizi tek karar alır; sessiz karede en yakın pencere; hedef notaya bakılmaz (girdi yok). */
class DiziKapisiTest {
    // Pencere merkezleri 0,5; 0,75; …; 3,25 sn. 0,5–1,5 sn arası puan düşük (yabancı), sonrası yüksek.
    private val merkez = DoubleArray(12) { 0.5 + 0.25 * it }
    private val pencere = PencerePuanlari(merkez, DoubleArray(12) { if (merkez[it] <= 1.5) -2.0 else 2.0 }, 0.0)

    /** 16 ms kareler 0–3,5 sn; 1,2–3,0 sn arası tek sürekli ses (440 Hz), öbürü sessiz. */
    private val sw: SwiftF0Sonuc = run {
        val n = 219
        val t = DoubleArray(n) { it * 0.016 }
        SwiftF0Sonuc(t, DoubleArray(n) { if (t[it] in 1.2..3.0) 440.0 else 0.0 }, DoubleArray(n) { if (t[it] in 1.2..3.0) 0.95 else 0.1 }, DoubleArray(n))
    }

    @Test
    fun pencereKuraliEnYakinPencere() {
        val k = DiziKapisi.olustur(pencere, sw, KapiKurali.PENCERE)
        assertTrue(k.yabanci(1.3)); assertFalse(k.yabanci(2.5))
    }

    @Test
    fun diziTekKararAlir() {
        // Dizi 1,2–3,0 sn: [0,95; 3,25] aralığındaki pencerelerin ortalaması pozitif → dizinin her karesi geçer
        val k = DiziKapisi.olustur(pencere, sw, KapiKurali.DIZI)
        assertFalse(k.yabanci(1.25), "dizinin başı, pencere kuralında yabancı olurdu")
        assertFalse(k.yabanci(2.9))
        // Sessiz karede en yakın pencere
        assertTrue(k.yabanci(0.6)); assertFalse(k.yabanci(3.3))
    }

    @Test
    fun guvenPayiYalnizYuksekGuvenliDiziye() {
        val dusuk = PencerePuanlari(merkez, DoubleArray(12) { -0.5 }, 0.0)
        assertTrue(DiziKapisi.olustur(dusuk, sw, KapiKurali.DIZI).yabanci(2.0))
        assertFalse(DiziKapisi.olustur(dusuk, sw, KapiKurali.DIZI_GUVEN, guvenPay = 1.0).yabanci(2.0))
        assertTrue(DiziKapisi.olustur(dusuk, sw, KapiKurali.DIZI_GUVEN, guvenPay = 1.0).yabanci(0.6), "sessiz kare paydan yararlanmaz")
    }

    @Test
    fun esikVerilebilir() {
        val k = DiziKapisi.olustur(pencere, sw, KapiKurali.PENCERE, esik = 3.0)
        assertTrue(k.yabanci(2.5)); assertEquals(3.0, k.esik)
    }
}
