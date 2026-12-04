package com.notauyumu.core.siniflandirici

import com.notauyumu.core.SwiftF0Sonuc
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** EK3 X2 yöntem 5: kısa ani sıçrama bölütü atılır; düzeyi aynı kalan sıçrama (gerçek oktav hatası) kalır. */
class SicramaFiltresiTest {
    private fun hz(midi: Double) = 440.0 * 2.0.pow((midi - 69) / 12)

    /** 0–3 sn tek ses; [a, b) aralığında perde [sicrama] yarım ses kayık ve düzey [db] dB yüksek. */
    private fun sw(a: Double, b: Double, sicrama: Double, db: Double): SwiftF0Sonuc {
        val n = 188
        val t = DoubleArray(n) { it * 0.016 }
        return SwiftF0Sonuc(t, DoubleArray(n) { hz(if (t[it] >= a && t[it] < b) 60.0 + sicrama else 60.0) }, DoubleArray(n) { 0.9 },
            DoubleArray(n) { if (t[it] >= a && t[it] < b) -20.0 + db else -20.0 })
    }

    @Test
    fun kisaAniYuksekSicramaAtilir() {
        val f = SicramaFiltresi.olustur(sw(1.2, 1.7, 7.0, 8.0))
        assertTrue(f.yabanci(1.4)); assertFalse(f.yabanci(0.8)); assertFalse(f.yabanci(2.2))
    }

    @Test
    fun duzeyiAyniOktavKalir() {
        assertEquals(0, SicramaFiltresi.olustur(sw(1.2, 1.7, 12.0, 0.0)).atilanSayi)
    }

    @Test
    fun uzunBolgeVeKucukSicramaKalir() {
        assertEquals(0, SicramaFiltresi.olustur(sw(0.8, 2.2, 7.0, 8.0)).atilanSayi, "1 sn'den uzun")
        assertEquals(0, SicramaFiltresi.olustur(sw(1.2, 1.7, 2.0, 8.0)).atilanSayi, "300 c'den küçük")
    }

    @Test
    fun birlesim() {
        val a = com.notauyumu.core.KareKapisi { it < 1.0 }
        val b = com.notauyumu.core.KareKapisi { it > 2.0 }
        val k = a.ve(b)!!
        assertTrue(k.yabanci(0.5)); assertTrue(k.yabanci(2.5)); assertFalse(k.yabanci(1.5))
        assertEquals(a, a.ve(null)); assertEquals(null, (null as com.notauyumu.core.KareKapisi?).ve(null))
    }
}
