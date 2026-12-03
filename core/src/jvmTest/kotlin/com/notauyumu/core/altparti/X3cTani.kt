package com.notauyumu.core.altparti

import com.notauyumu.core.align.KayittanAltPartiCikarma
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test

/** Geliştirme tanısı (X3C_TANI=aile,tohum,no): temiz kayıtla bir parçanın olay, porte, doğru ve öneri dizileri. */
class X3cTani {
    @Test fun tani() {
        val e = System.getenv("X3C_TANI") ?: return
        val (a, t, k) = e.split(",")
        val p = KayittanAltPartiTest.uret(a[0], t.toInt())
        val no = k.toInt()
        val h = p.eser.lines.filter { it.altParti != null }.sortedBy { it.altParti!!.no }
        val d = if (no == 1) p.u else p.l
        val n = ((p.eser.durationSec + 2) * 100).toInt()
        val note = Array(n) { FloatArray(88) }; val on = Array(n) { FloatArray(88) }
        for (x in d) {
            val q = x.midi - 21; val f0 = ((0.5 + x.bas) * 100).toInt(); val f1 = ((0.5 + x.bas + x.sure) * 100).toInt() - 3
            for (f in f0 until f1) note[f][q] = 0.8f
            for (f in f0 until f0 + 3) on[f][q] = 0.9f
        }
        val act = if (System.getenv("X3C_GURULTU") == "1") { val r = kotlin.random.Random((t.toInt() - 3000) * 13 + a[0].code); val k1 = KayittanAltPartiTest.kayit(r, p.u, p.eser.durationSec); val k2 = KayittanAltPartiTest.kayit(r, p.l, p.eser.durationSec); if (no == 1) k1 else k2 } else BasicPitch.Activations(n, note, on)
        val ev = KayittanAltPartiCikarma.BASIC_PITCH.cikar(act, { it / 100.0 }, 30, 90)
        println("OLAY " + ev.joinToString { "%d@%.2f-%.2f".format(it.midi, it.basSn, it.sonSn) })
        KayittanAltPartiCikarma.tani = { println("TANI $it") }
        val s = KayittanAltPartiCikarma.cikar(p.eser, h[no - 1].id, act, { it / 100.0 })!!
        println("PORTE " + p.porte.joinToString { "%d@%.2f".format(it.midi, it.bas) })
        println("DOGRU " + d.joinToString { "%d@%.2f".format(it.midi, it.bas) })
        println("ONERI " + s.oneri.notalar.joinToString { "%d@%.2f%s".format(it.nota.midi, it.nota.startSec, it.durum.name.take(1)) })
        println("SONUC dogru=${KayittanAltPartiTest.dogru(d, s.oneri.yeniNotalar)}/${d.size} kayma=${s.yarimSes}")
    }
}
