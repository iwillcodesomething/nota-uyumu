package com.notauyumu.core

import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** EK2 E4: ağır işin kontrol noktası için ZamanliSes diske yazılıp geri kurulunca aynı örnekleri ve zamanları verir. */
class ZamanliSesTest {
    @Test fun geriKurulanAyniSesVeZaman() {
        val z = ZamanliSes(22050)
        repeat(300) { b -> z.ekle(FloatArray(512) { (0.3 * sin((b * 512 + it) * 0.05)).toFloat() }, 0.5 + (b + 1) * 512.0 / 22050 * 1.01) }
        val (ci, ct) = z.capalar()
        val g = ZamanliSes.geriKur(z.sr, z.tumu(), ci, ct)
        assertEquals(z.uzunluk, g.uzunluk)
        assertContentEquals(z.tumu(), g.tumu())
        for (t in listOf(0.6, 1.3, 4.2, 7.0)) {
            assertEquals(z.sira(t), g.sira(t))
            assertEquals(z.zaman(z.sira(t).toDouble()), g.zaman(g.sira(t).toDouble()))
            assertContentEquals(z.dilim(t, t + 0.5)!!.first, g.dilim(t, t + 0.5)!!.first)
        }
        // Geri kurulan nesne eklemeye devam edebilir
        g.ekle(FloatArray(512), 99.0); z.ekle(FloatArray(512), 99.0)
        assertContentEquals(z.tumu(), g.tumu())
    }
}
