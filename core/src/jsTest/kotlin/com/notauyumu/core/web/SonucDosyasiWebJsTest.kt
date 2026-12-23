package com.notauyumu.core.web

import com.notauyumu.core.KoroSonucu
import com.notauyumu.core.paket.ScoreCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V18: web'in şef için sonuç dosyası (Android V4 ile aynı biçim; Android'in şef özeti okur). */
class SonucDosyasiWebJsTest {
    @Test
    fun dosyaAndroidOkuyucusuylaOkunur() {
        val nota = sesIsinmasiNotasi("Isinma")
        val score = ScoreCodec.decode(nota)
        val line = score.lines.first { it.id == "alto" }
        val c = Calisma(nota, "alto", 100, 1, score.measures.size, 25.0, false)
        var t = 0.0
        val son = line.notes.maxOf { it.startSec + it.durationSec }
        while (t < son) {
            val n = line.notes.firstOrNull { t >= it.startSec && t < it.startSec + it.durationSec - 0.03 }
            c.ornekEkle(t, n?.midi?.toDouble() ?: Double.NaN)
            t += 0.01
        }
        val json = c.sonucDosyasi(1e9, "yerlesik/ses-isinmasi", "Isinma", "2026-12-23T07:15:00", 80, 2)
        assertTrue(KoroSonucu.sonucDosyasiMi(json.encodeToByteArray()))
        val k = KoroSonucu.oku(json)
        assertEquals("yerlesik/ses-isinmasi", k.eserId)
        assertEquals("Isinma", k.eserBaslik)
        assertEquals("alto", k.partiId)
        assertEquals(80, k.tempoYuzde)
        assertEquals(2, k.girisUyarisi)
        // Rapordaki ölçüler (altonun notası olan ölçüler) dosyada aynen
        val rapor = JSON.parse<dynamic>(c.degerlendir(1e9))
        assertEquals((rapor.olculer as Array<*>).size, k.olculer.size)
        assertTrue(k.genel > 0.9, "zamanında ve doğru söyleyiş: ${k.genel}")
    }
}
