package com.notauyumu.core.web

import com.notauyumu.core.GirisZamanlamasi
import com.notauyumu.core.Note
import com.notauyumu.core.paket.ScoreCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V17: web'in giriş zamanlaması köprüsü (Android V3 ile aynı çekirdek: [GirisZamanlamasi]). */
class GirisOzetiWebJsTest {
    private val nota = sesIsinmasiNotasi("Isinma")
    private val line = ScoreCodec.decode(nota).lines.first { it.id == "soprano" }
    private val sonOlcu = ScoreCodec.decode(nota).measures.size

    /** Notaları zamanında söyleyen kareler (10 ms); [gec] notası [kayma] sn geç başlar. Notalar arası sessiz. */
    private fun soyle(gec: Note?, kayma: Double): Calisma {
        val c = Calisma(nota, "soprano", 100, 1, sonOlcu, 25.0, false)
        val son = line.notes.maxOf { it.startSec + it.durationSec } + 0.5
        var t = 0.0
        while (t < son) {
            val n = line.notes.firstOrNull { t >= it.startSec + (if (it === gec) kayma else 0.0) && t < it.startSec + it.durationSec - 0.03 }
            c.ornekEkle(t, n?.midi?.toDouble() ?: Double.NaN)
            t += 0.01
        }
        return c
    }

    @Test
    fun zamanindaSoyleyeneUyariYok() {
        val o = JSON.parse<dynamic>(soyle(null, 0.0).girisOzeti(1e9))
        assertEquals(0, o.toplam as Int)
        assertEquals(null, o.genelKaymaSn)
    }

    @Test
    fun gecGirisBulunur() {
        val girisler = GirisZamanlamasi.girisNotalari(line.notes, 0.0, 1e9)
        assertTrue(girisler.size >= 2, "ısınmada en az iki giriş: ${girisler.size}")
        val o = JSON.parse<dynamic>(soyle(girisler[1], 0.3).girisOzeti(1e9))
        assertEquals(1, o.toplam as Int)
        assertEquals(true, o.uyarilar[0].gec as Boolean)
        val fark = o.uyarilar[0].farkSn as Double
        assertTrue(fark in 0.2..0.4, "yaklaşık 0,3 sn: $fark")
        assertEquals(false, o.bolum as Boolean)
    }
}
