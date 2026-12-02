package com.notauyumu.core.transcribe

import com.notauyumu.core.OktavKarari
import com.notauyumu.core.ZamanliSes

/**
 * Görev 6 T1/T2: [ZamanliSes]'ten bir aralığın Basic Pitch nota olasılıklarını çıkarır ([OktavKarari]'nın kanıtı).
 * Ses 22 050 Hz olmalı (Basic Pitch'in giriş hızı). Kare zamanları eser zamanına çevrilir. [sure]: toplam model süresi.
 */
class OktavKanitlayici(private val model: BasicPitch.Model, private val ses: ZamanliSes, private val pay: Double = 0.25) {
    init { require(ses.sr == BasicPitch.SAMPLE_RATE) { "Basic Pitch 22 050 Hz ister" } }

    var sureNs = 0L; private set

    fun kanit(t0: Double, t1: Double): OktavKarari.NotaKaniti? {
        val bas = System.nanoTime()
        val (x, a) = ses.dilim(t0 - pay, t1 + pay) ?: return null
        val act = BasicPitch.run(model, x)
        val zaman = DoubleArray(act.nFrames) { ses.zaman(a + BasicPitch.frameToTime(it) * ses.sr) }
        sureNs += System.nanoTime() - bas
        return OktavKarari.NotaKaniti(zaman, act.note)
    }
}
