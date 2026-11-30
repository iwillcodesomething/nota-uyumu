package com.notauyumu.core

import com.notauyumu.core.hoparlor.HoparlorDegerlendirici
import org.junit.Test

class GeciciHataAyiklamaTest {
    @Test fun yanlisDogru() {
        com.notauyumu.core.hoparlor.AYRINTI = true
        val eser = HoparlorDeneyi.eser()
        val k = HoparlorDeneyi.KOSULLAR[0]
        var son: HoparlorDegerlendirici? = null
        val z = HoparlorDeneyi.Zincir { mik, g ->
            val d = HoparlorDegerlendirici(HoparlorDeneyi.SR, g.kal, g.parti, g.calan.events, g.calan.scoreOffsetSec, hoparlorTinisi = g.tini)
            son = d
            val out = ArrayList<PitchSample>(); var i = 0
            while (i < mik.size) { val e = minOf(mik.size, i + 1024); out += d.isle(mik.copyOfRange(i, e), g.referans.copyOfRange(i, e)); i = e }
            out
        }
        var basildi = 0
        for (p in eser.lines) for (t in 0 until 6) {
            val (s, _) = HoparlorDeneyi.calistir(k, z, p, eser, 1000L * t + p.id.hashCode())
            val notalar = p.notes
            for ((idx, ns) in s.withIndex()) {
                if (ns.hata == HoparlorDeneyi.Hata.YANLIS_NOTA && ns.karar == true && basildi < 3) {
                    basildi++
                    val n = ns.nota!!
                    println("AYIKLA parti=${p.name} tohum=$t midi=${n.midi} %.2f-%.2f unison=${ns.unison}".format(n.startSec, n.endSec))
                    son!!.ayrinti.filter { it.first in n.startSec..n.endSec }.forEach { (tt, kr, b) ->
                        println("AYIKLA   t=%.2f midi=%s güv=%s %s | %s".format(tt, kr.midi?.let { "%.2f".format(it) }, kr.guvenilir, kr.ayrinti, b))
                    }
                }
            }
            if (basildi >= 3) break
        }
    }
}
