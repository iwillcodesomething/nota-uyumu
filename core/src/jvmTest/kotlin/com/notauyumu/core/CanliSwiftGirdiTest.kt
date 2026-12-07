package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-082 D (ön-kayıt EK 1): [CanliSwiftGirdi] akışı, ölçümde kullanılan `HedefliOlcer(kaynak = SWIFTF0)` ile aynı kareleri
 * vermeli (canlıda ölçülen "SW" girdisinin ürün karşılığı). Ses kodla üretilir (telif yok).
 */
class CanliSwiftGirdiTest {
    private val sr = 22050

    /** Harmonikli, hafif vibratolu üç nota + arada sessizlik. */
    private fun ses(): FloatArray {
        val x = FloatArray((3.6 * sr).toInt())
        val notalar = listOf(Triple(0.2, 1.1, 60.0), Triple(1.3, 2.3, 64.0), Triple(2.5, 3.4, 55.0))
        var faz = 0.0
        for (i in x.indices) {
            val t = i.toDouble() / sr
            val n = notalar.firstOrNull { t >= it.first && t < it.second } ?: continue
            val f = Pitch.midiToFreq(n.third + 0.12 * sin(2 * PI * 5.0 * t))
            faz += 2 * PI * f / sr
            val zarf = minOf(1.0, (t - n.first) / 0.03, (n.second - t) / 0.03)
            x[i] = (zarf * (0.5 * sin(faz) + 0.25 * sin(2 * faz) + 0.12 * sin(3 * faz))).toFloat()
        }
        return x
    }

    private val line = VoiceLine("s", "S", "S", listOf(Note(60, 0.2, 0.9, 1, chordGroup = 0), Note(64, 1.3, 1.0, 1, chordGroup = 1), Note(55, 2.5, 0.9, 2, chordGroup = 2)))

    @Test
    fun akisOlcumleAyniKareleriVerir() {
        val x = ses()
        val sw = SwiftF0.detect(x, sr).sesliEsikle(X2Ayar.SESLI_ESIK)
        val beklenen = HedefliOlcer(sr, line, emptyList(), 0.0, SoyleSonrasiOlcum.CALAN_HARMONIK, PerdeKaynagi.SWIFTF0, null, null, sw).olc(x)
        for (topla in listOf(1, 4)) {
            val g = CanliSwiftGirdi(sr, HedefliAkis(sr, line, emptyList()), toplaBlok = topla)
            val out = ArrayList<PitchSample>()
            var i = 0; var k = 0
            while (i + 512 <= x.size) {
                k++
                out += g.ekle(x.copyOfRange(i, i + 512), (k * 512 - 512).toDouble() / sr)
                i += 512
            }
            out += g.bitir()
            assertEquals(beklenen.size, out.size, "kare sayısı (topla $topla)")
            var fark = 0; var sesli = 0
            for (j in beklenen.indices) {
                val a = beklenen[j]; val b = out[j]
                assertEquals(a.timeSec, b.timeSec, 1e-9)
                if (a.midi != null) sesli++
                val ayni = (a.midi == null && b.midi == null) || (a.midi != null && b.midi != null && abs(a.midi!! - b.midi!!) < 0.02)
                if (!ayni) fark++
            }
            assertTrue(sesli > beklenen.size / 2, "sesli kare az: $sesli / ${beklenen.size}")
            // Toplu ve akış SwiftF0 aynı ağ; yalnız akışın ilk/son birkaç karesi kenar bağlamı yüzünden ayrışabilir
            assertTrue(fark <= 4, "akış ≠ ölçüm: $fark kare (topla $topla)")
        }
    }

    @Test
    fun gecikmeSabiti() {
        val g = CanliSwiftGirdi(sr, null, toplaBlok = 4)
        assertEquals(0.176 + 4 * 512.0 / sr, g.gecikmeSn, 1e-9)
    }
}
