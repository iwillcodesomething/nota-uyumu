package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GecikmeOlcumuTest {
    /** Telafi sıfırken mikrofonun göreceği örnekler: her bip [gecikme] kadar geç ve 23 ms adımlarla. */
    private fun ornekler(gecikme: (Int) -> Double, duyulmayan: Set<Int> = emptySet(), gurultu: Boolean = false): List<PitchSample> {
        val bas = GecikmeOlcumu.beklenen()
        val out = ArrayList<PitchSample>()
        var t = 0.0
        while (t < bas.last() + 1.5) {
            val i = bas.indexOfLast { it + gecikme(bas.indexOf(it)) <= t }
            val icinde = i >= 0 && i !in duyulmayan && t < bas[i] + gecikme(i) + GecikmeOlcumu.BIP_SN
            val midi = when {
                icinde -> GecikmeOlcumu.BIP_MIDI + 0.1
                gurultu && ((t * 1000).toInt() / 23) % 7 == 0 -> GecikmeOlcumu.BIP_MIDI.toDouble()
                else -> null
            }
            out += PitchSample(t, midi); t += 0.0232
        }
        return out
    }

    @Test fun sabitGecikmeBulunur() {
        val r = assertNotNull(GecikmeOlcumu.hesapla(ornekler({ 0.180 })))
        assertTrue(r.gecikmeMs in 175..205, "ölçülen ${r.gecikmeMs} ms")
        assertEquals(GecikmeOlcumu.BIP_SAYISI, r.duyulanBip)
    }

    @Test fun birkacBipDuyulmasaDaOlcer() {
        val r = assertNotNull(GecikmeOlcumu.hesapla(ornekler({ 0.25 }, duyulmayan = setOf(1, 5))))
        assertTrue(r.gecikmeMs in 245..275, "ölçülen ${r.gecikmeMs} ms")
    }

    @Test fun tutarsizOlcumdeSonucVermez() {
        // Bipler bir 50 ms bir 300 ms geç: oda gürültüsü ya da yankı; yanlış değer yazmaktansa sonuç yok
        assertNull(GecikmeOlcumu.hesapla(ornekler({ i -> if (i % 2 == 0) 0.05 else 0.30 })))
    }

    @Test fun sessizlikteSonucVermez() {
        assertNull(GecikmeOlcumu.hesapla(ornekler({ 0.2 }, duyulmayan = (0 until 8).toSet())))
    }

    @Test fun bipEseriSekizBipIcerir() {
        val s = GecikmeOlcumu.bipEseri()
        assertEquals(GecikmeOlcumu.BIP_SAYISI, s.lines.single().notes.size)
        assertTrue(s.durationSec > GecikmeOlcumu.beklenen().last() + GecikmeOlcumu.BIP_SN)
    }
}
