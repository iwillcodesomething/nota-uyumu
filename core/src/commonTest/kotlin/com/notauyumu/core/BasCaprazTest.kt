package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

/** K-065: bas aralığı çapraz doğrulaması (BAS_CAPRAZ, varsayılan kapalı). Yazılı hedef kullanılmaz. */
class BasCaprazTest {
    private val kare = PitchSample(1.0, 46.1)

    @Test fun basAraligindaIkiKestiriciCelisirseKareGri() {
        // YIN Si♭2'den 90 c yukarı, SwiftF0 Si♭2'de: fark 90 c > 80
        val k = HedefliOlcer.basCaprazKare(kare, 46.9, 46.0, 80.0)
        assertFalse(k.guvenilir)
        assertEquals(kare.midi, k.midi) // perde değişmez, yalnız güven
    }

    @Test fun uyusanKestiricilerdeDokunulmaz() {
        assertSame(kare, HedefliOlcer.basCaprazKare(kare, 46.3, 46.0, 80.0))
    }

    @Test fun basAraligiDisindaDokunulmaz() {
        // İki ölçüm de Sol3 ve üstünde (tenor/alto aralığı): çelişki olsa da kare aynı
        val ust = PitchSample(1.0, 60.0)
        assertSame(ust, HedefliOlcer.basCaprazKare(ust, 60.0, 61.5, 80.0))
    }

    @Test fun oktavFarkiCeliskiSayilmaz() {
        // Oktav kararı ayrı adımdır (OktavKarari): YIN alt harmonikte, SwiftF0 bir oktav yukarıda ve aynı perde sınıfında
        assertSame(kare, HedefliOlcer.basCaprazKare(kare, 46.1, 58.0, 80.0))
    }

    @Test fun kestiricilerdenBiriSessizseVeyaKareZatenGriyseDokunulmaz() {
        assertSame(kare, HedefliOlcer.basCaprazKare(kare, null, 47.5, 80.0))
        assertSame(kare, HedefliOlcer.basCaprazKare(kare, 46.1, null, 80.0))
        val gri = PitchSample(1.0, 46.1, guvenilir = false)
        assertSame(gri, HedefliOlcer.basCaprazKare(gri, 46.1, 48.0, 80.0))
        val sus = PitchSample(1.0, null)
        assertSame(sus, HedefliOlcer.basCaprazKare(sus, 46.1, 48.0, 80.0))
    }
}
