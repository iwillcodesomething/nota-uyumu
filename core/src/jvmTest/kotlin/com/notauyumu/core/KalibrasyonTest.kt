package com.notauyumu.core

import com.notauyumu.core.hoparlor.Kalibrasyon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class KalibrasyonTest {
    private val sr = HoparlorDeneyi.SR

    @Test fun hoparlordeGecikmeVeYankiBulunur() {
        for (k in HoparlorDeneyi.KOSULLAR) {
            val rnd = Random(7)
            val h = HoparlorDeneyi.durtu(k.rt60, k.gecikme, rnd)
            val s = HoparlorDeneyi.kalibre(k, h, 0.3, rnd)
            println("KALIBRASYON ${k.ad}: gecikme=%.3f sn ERL=%.1f dB RT60=%.2f sn bozulma=%.1f dB gürültü=%.0f dBFS kulaklık=%s".format(s.gecikmeSn, s.erlDb, s.rt60, s.bozulmaDb, s.gurultuDb, s.kulaklik))
            assertEquals(k.gecikme, s.gecikmeSn, 0.005)
            assertFalse(s.kulaklik)
        }
    }

    @Test fun kulaklikTakiliysaSweepDuyulmaz() {
        val rnd = Random(3)
        val k = HoparlorDeneyi.KOSULLAR[1]
        val s = HoparlorDeneyi.kalibre(k, HoparlorDeneyi.durtu(0.3, 0.1, rnd), 0.0005, rnd) // kulaklıktan sızıntı
        assertTrue("ERL ${s.erlDb}", s.kulaklik)
    }

    @Test fun yuksekSesteBozulmaArtar() {
        val rnd = Random(5)
        val h = HoparlorDeneyi.durtu(0.4, 0.1, rnd)
        val az = HoparlorDeneyi.kalibre(HoparlorDeneyi.Kosul("az", surus = 1.0), h, 0.3, Random(1))
        val cok = HoparlorDeneyi.kalibre(HoparlorDeneyi.Kosul("çok", surus = 6.0), h, 0.3, Random(1))
        assertTrue("bozulma ${az.bozulmaDb} → ${cok.bozulmaDb}", cok.bozulmaDb > az.bozulmaDb + 3)
    }
}
