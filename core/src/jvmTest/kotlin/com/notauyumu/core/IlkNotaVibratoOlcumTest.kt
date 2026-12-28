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

    private fun ses(midi: Int, sapmaCent: Double, sn: Double, vibratoCent: Double, vibratoHz: Double, tohum: Int,
                    kaymaCent: Double = 0.0, kaymaSn: Double = 0.0, temel: Double = 1.0): FloatArray {
        val r = Random(tohum)
        val n = (sn * hiz).toInt()
        val out = FloatArray(n)
        var faz = 0.0; var yavas = 0.0
        val vfaz = r.nextDouble() * 2 * PI
        for (i in 0 until n) {
            val t = i.toDouble() / hiz
            if (i % 441 == 0) yavas = yavas * 0.9 + r.nextDouble(-1.0, 1.0) * 4.0 * 0.3
            // V24: kayarak giriş (scoop): ilk [kaymaSn] saniyede [kaymaCent]'ten notaya doğrusal
            val giris = if (t < kaymaSn) kaymaCent * (1 - t / kaymaSn) else 0.0
            val c = sapmaCent + giris + vibratoCent * sin(2 * PI * vibratoHz * t + vfaz) + yavas
            faz += 2 * PI * Pitch.midiToFreq(midi + c / 100.0) / hiz
            var v = 0.0
            // V25: [temel] temel frekansın genliği (Bas sesinde temel zayıf olabilir; telefon mikrofonu da alçakları keser)
            val gen = doubleArrayOf(temel, 0.7, 0.45, 0.3, 0.2, 0.12, 0.08)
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

    /** V24 ölçüm (ILK_KAYMA=1): aralık söylerken notaya alttan ya da üstten kayarak girmek "Buldun"u ne kadar geciktirir. */
    @Test
    fun kayarakGiris() {
        if (System.getenv("ILK_KAYMA") == null) return
        for (kayma in listOf(0.0, -200.0, -100.0, 100.0, 300.0, -500.0)) for (sure in listOf(0.15, 0.3, 0.5)) {
            if (kayma == 0.0 && sure > 0.15) continue
            var bulunan = 0; var n = 0; val sureler = ArrayList<Double>()
            for (hedef in listOf(43, 48, 55, 60, 67)) for (vhz in listOf(5.0, 6.0)) for (tohum in 1..4) {
                n++
                ilkBuldun(IlkNotaBulucu(hedef), ses(hedef, 0.0, 6.0, 40.0, vhz, tohum + hedef * 100, kayma, sure))?.let { bulunan++; sureler += it }
            }
            sureler.sort()
            println("ILKKAYMA kayma ${kayma.toInt()} c, ${sure} sn: buldun $bulunan/$n, ortanca ${sureler.getOrNull(sureler.size / 2)?.let { "%.2f".format(it) }}, en geç ${sureler.lastOrNull()?.let { "%.2f".format(it) }}")
        }
    }

    /** V25 ölçüm (ILK_TEMEL=1): Bas aralığında temeli zayıf (ya da hiç olmayan) doğru sesi "İlk notanı bul" nasıl görüyor. */
    @Test
    fun zayifTemel() {
        if (System.getenv("ILK_TEMEL") == null) return
        for (temel in listOf(1.0, 0.3, 0.1, 0.0)) for (hedef in listOf(40, 43, 48, 52, 55)) {
            var bulunan = 0; var oktavTiz = 0; var n = 0
            for (vhz in listOf(5.0, 6.0)) for (tohum in 1..5) {
                n++
                val b = IlkNotaBulucu(hedef)
                val s = ses(hedef, 0.0, 5.0, 30.0, vhz, tohum + hedef * 100, temel = temel)
                if (ilkBuldun(b, s) != null) bulunan++
                val son = IlkNotaBulucu(hedef).let { bb ->
                    val pt = PitchTracker(hiz); var d: IlkNotaBulucu.Durum? = null; var i = 0
                    while (i < s.size) { val blok = s.copyOfRange(i, minOf(s.size, i + 2048)); i += blok.size
                        val o = pt.push(blok); var k = 0
                        while (k < o.size) { d = bb.ekle((o[k] - pt.windowSec * hiz / 2) / hiz, o[k + 1].takeUnless { it.isNaN() }); k += 2 } }
                    d
                }
                if (son?.oktav == 1) oktavTiz++
            }
            println("ILKTEMEL temel $temel, hedef $hedef: buldun $bulunan/$n, sonda 'oktav tiz' $oktavTiz/$n")
        }
    }

    /** V27 teşhis (ILK_TESHIS=1): ±100 c vibratoda 30 c yanlış sesin "Buldun" aldığı penceredeki ham ölçümler. */
    @Test
    fun yanlisBuldunTeshisi() {
        if (System.getenv("ILK_TESHIS") == null) return
        for (sap in listOf(-30.0, 30.0)) for (hedef in listOf(43, 48, 55, 60, 67)) for (vhz in listOf(5.0, 6.0, 7.0)) for (tohum in 1..4) {
            val s = ses(hedef, sap, 6.0, 100.0, vhz, tohum + hedef * 100)
            val b = IlkNotaBulucu(hedef)
            val pt = PitchTracker(hiz)
            val kareler = ArrayList<Pair<Double, Double?>>()
            var i = 0; var bulT: Double? = null
            while (i < s.size && bulT == null) {
                val blok = s.copyOfRange(i, minOf(s.size, i + 2048)); i += blok.size
                val o = pt.push(blok); var k = 0
                while (k < o.size) {
                    val t = (o[k] - pt.windowSec * hiz / 2) / hiz; val m = o[k + 1].takeUnless { it.isNaN() }
                    kareler += t to m
                    if (b.ekle(t, m).buldun && bulT == null) bulT = t
                    k += 2
                }
            }
            val t = bulT ?: continue
            val pencere = kareler.filter { it.first > t - 1.0 && it.first <= t }
            val c = pencere.mapNotNull { it.second }.map { (it - hedef) * 100 }
            val sorted = c.sorted()
            val ham = (s.size / hiz.toDouble())
            println("ILKTESHIS sap $sap hedef $hedef vhz $vhz tohum $tohum t=${"%.2f".format(t)} kare ${pencere.size} sesli ${c.size} ort ${"%.1f".format(c.average())} " +
                "min ${"%.0f".format(sorted.first())} p25 ${"%.0f".format(sorted[sorted.size / 4])} p75 ${"%.0f".format(sorted[sorted.size * 3 / 4])} max ${"%.0f".format(sorted.last())} adim ${"%.4f".format(pencere.zipWithNext { a, bb -> bb.first - a.first }.average())} sure $ham")
        }
    }
}
