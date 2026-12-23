package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test

/**
 * V23 ölçüm (ILK_VIB=1; ILK_KUME=heldout ayrı küme): "İlk notanı bul" geniş vibratolu söyleyişte ne sıklıkla "Buldun" der.
 * Bilinen sınır (docs/olcumler/v23-ilk-nota-vibrato-onkayit.md, Y-252): ±80 c ve üstü vibratoda doğru söyleyen geç ya da
 * hiç bulamayabilir; ±100 c'ta 30 c pes ses ara sıra "Buldun" alır.
 */
class IlkNotaVibratoOlcumTest {
    private val hiz = 44100

    private fun ses(midi: Int, sapmaCent: Double, sn: Double, vibratoCent: Double, vibratoHz: Double, tohum: Int): FloatArray {
        val r = Random(tohum)
        val n = (sn * hiz).toInt()
        val out = FloatArray(n)
        var faz = 0.0; var yavas = 0.0
        val vfaz = r.nextDouble() * 2 * PI
        for (i in 0 until n) {
            val t = i.toDouble() / hiz
            if (i % 441 == 0) yavas = yavas * 0.9 + r.nextDouble(-1.0, 1.0) * 4.0 * 0.3
            val c = sapmaCent + vibratoCent * sin(2 * PI * vibratoHz * t + vfaz) + yavas
            faz += 2 * PI * Pitch.midiToFreq(midi + c / 100.0) / hiz
            var v = 0.0
            val gen = doubleArrayOf(1.0, 0.7, 0.45, 0.3, 0.2, 0.12, 0.08)
            for (h in gen.indices) v += gen[h] * sin(faz * (h + 1))
            out[i] = (v * 0.12 + r.nextDouble(-0.01, 0.01)).toFloat()
        }
        return out
    }

    private fun ilkBuldun(b: IlkNotaBulucu, s: FloatArray): Double? {
        val pt = PitchTracker(hiz)
        var i = 0
        while (i < s.size) {
            val blok = s.copyOfRange(i, minOf(s.size, i + 2048)); i += blok.size
            val o = pt.push(blok)
            var k = 0
            while (k < o.size) {
                val t = (o[k] - pt.windowSec * hiz / 2) / hiz
                if (b.ekle(t, o[k + 1].takeUnless { it.isNaN() }).buldun) return t
                k += 2
            }
        }
        return null
    }

    @Test
    fun olc() {
        if (System.getenv("ILK_VIB") == null) return
        val heldout = System.getenv("ILK_KUME") == "heldout"
        val hedefler = if (heldout) listOf(41, 46, 53, 58, 65, 70) else listOf(43, 48, 55, 60, 67)
        val hizlar = if (heldout) listOf(4.5, 5.5, 6.5) else listOf(5.0, 6.0, 7.0)
        val tohumlar = if (heldout) 11..16 else 1..4
        for (vib in listOf(25.0, 50.0, 70.0, 80.0, 100.0)) for (sap in listOf(0.0, 12.0, -12.0, 30.0, -30.0, -40.0)) {
            var bulunan = 0; var n = 0; val sureler = ArrayList<Double>()
            for (hedef in hedefler) for (vhz in hizlar) for (tohum in tohumlar) {
                n++
                ilkBuldun(IlkNotaBulucu(hedef), ses(hedef, sap, 6.0, vib, vhz, tohum + hedef * 100))?.let { bulunan++; sureler += it }
            }
            sureler.sort()
            println("ILKVIB ${if (heldout) "heldout" else "dev"} vibrato ±${vib.toInt()} c, sapma ${sap.toInt()} c: buldun $bulunan/$n, ortanca süre ${sureler.getOrNull(sureler.size / 2)?.let { "%.2f".format(it) }}")
        }
    }
}
