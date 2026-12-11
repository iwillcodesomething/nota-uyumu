package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.ln
import kotlin.math.cos
import kotlin.random.Random

/**
 * K-089 (test yardımcısı): telefonda Söyle'deki gibi "insan" korist kare izi. Perde kareleri doğrudan üretilir (ölçer yok;
 * ölçerden bağımsız olarak puanlamanın zamanlama ve perde ifadesine dayanıklılığını sınar).
 *
 * İnsan özellikleri (GOREV-INSAN-DOGRUSU §2 ve §4.2'deki aralıklar): kayarak giriş (önceki notadan 40–90 ms), vibrato (uzun
 * notada 5–6,5 Hz, ±35–70 c, 150 ms sonra), kare gürültüsü (σ 8 c), yavaş akort kayması (±15 c), nota başı zamanlama
 * sapması (σ [jitterSn]), ünsüzde kısa sessizlik ve bütün kayıtta sabit [gecikmeSn] (kulaklık/Bluetooth gecikmesinin
 * telafiden farkı ya da şarkıcının eşliğin biraz arkasından gelmesi; + geç).
 */
object InsanSoyleyici {
    const val HOP = 0.016

    class Eser(val line: VoiceLine, val measures: List<Measure>, val tempo: Double)

    /** Basamaklı (çoğu ±1–2 yarım ses) rastgele melodi; [tempo] vuruş/dk, [kisaOran] sekizlik/onaltılık sıklığı. */
    fun melodi(seed: Int, tempo: Double, olcuSayisi: Int = 12, kisaOran: Double = 0.5, enAlt: Int = 53, enUst: Int = 69): Eser {
        val r = Random(seed)
        val vurus = 60.0 / tempo
        val notes = ArrayList<Note>()
        val measures = ArrayList<Measure>()
        var midi = (enAlt + enUst) / 2
        var g = 0
        for (m in 0 until olcuSayisi) {
            val bas = m * 4 * vurus
            measures += Measure(m + 1, "${m + 1}", bas, bas + 4 * vurus, (0 until 4).map { bas + it * vurus }, 4.0)
            var b = 0.0
            while (b < 4.0 - 1e-9) {
                val secenek = if (r.nextDouble() < kisaOran) listOf(0.5, 0.5, 0.25, 0.25) else listOf(1.0, 1.0, 2.0, 1.5)
                var d = secenek[r.nextInt(secenek.size)]
                if (d == 0.25) d = if (b % 0.5 == 0.0) 0.25 else 0.25
                if (b + d > 4.0) d = 4.0 - b
                val adim = when (r.nextInt(10)) { in 0..3 -> 1; in 4..6 -> 2; 7 -> 0; 8 -> 3; else -> 5 }
                val yon = if (r.nextBoolean()) 1 else -1
                midi = (midi + yon * adim).coerceIn(enAlt, enUst)
                // Arada kısa sus (nefes)
                if (r.nextDouble() < 0.05 && d >= 1.0) { b += d; continue }
                notes += Note(midi, bas + b * vurus, d * vurus, m + 1, null, g++)
                b += d
            }
        }
        return Eser(VoiceLine("p", "Parti", "Parti", notes), measures, tempo)
    }

    private fun gauss(r: Random): Double {
        val u = r.nextDouble().coerceAtLeast(1e-12); val v = r.nextDouble()
        return sqrt(-2 * ln(u)) * cos(2 * PI * v)
    }

    /**
     * [hatali]: nota sırası → bu notanın bütününe eklenen perde hatası (cent). Dönen: (kareler, söylenen nota başları).
     */
    fun soyle(e: Eser, seed: Int, gecikmeSn: Double, jitterSn: Double = 0.035, hatali: Map<Int, Double> = emptyMap(),
              vibratoCent: Double = 55.0, kaymaCent: Double = 15.0,
              /** Eşliksiz söyleyişte tempo kayması: söylenen zaman = yazılı × (1 + bu oran). */
              tempoKayma: Double = 0.0): List<PitchSample> {
        val r = Random(seed * 7919 + 13)
        val n = e.line.notes
        // Söylenen başlangıç/bitiş: yazılı + sabit gecikme + nota başı sapması; komşu notalar legato (bir sonrakinin başına kadar)
        val bas = DoubleArray(n.size) { i -> n[i].startSec * (1 + tempoKayma) + gecikmeSn + (gauss(r) * jitterSn).coerceIn(-2.5 * jitterSn, 2.5 * jitterSn) }
        for (i in 1 until n.size) bas[i] = maxOf(bas[i], bas[i - 1] + 0.04)
        val bit = DoubleArray(n.size) { i ->
            val yaziliSon = (n[i].startSec + n[i].durationSec) * (1 + tempoKayma) + gecikmeSn
            if (i + 1 < n.size && n[i + 1].startSec - (n[i].startSec + n[i].durationSec) < 0.03) bas[i + 1] else yaziliSon - 0.05
        }
        val vibHz = DoubleArray(n.size) { 5.0 + r.nextDouble() * 1.5 }
        val vibA = DoubleArray(n.size) { vibratoCent * (0.6 + 0.4 * r.nextDouble()) }
        val faz = DoubleArray(n.size) { r.nextDouble() * 2 * PI }
        val gecis = DoubleArray(n.size) { 0.04 + r.nextDouble() * 0.05 }
        val unsuz = DoubleArray(n.size) { if (r.nextDouble() < 0.25) 0.03 + r.nextDouble() * 0.04 else 0.0 }
        val son = (e.measures.last().endSec * (1 + tempoKayma) + gecikmeSn + 0.3)
        val out = ArrayList<PitchSample>()
        var kayma = 0.0
        var t = 0.0; var i = 0
        while (t < son) {
            kayma = (kayma + gauss(r) * 0.6).coerceIn(-kaymaCent, kaymaCent)
            while (i + 1 < n.size && t >= bas[i + 1]) i++
            val midi: Double? = if (t < bas[i] || t >= bit[i]) null else {
                val dt = t - bas[i]
                if (dt < unsuz[i]) null else {
                    val hedef = n[i].midi + (hatali[i] ?: 0.0) / 100.0
                    val onceki = if (i > 0 && bas[i] - bit[i - 1] < 0.03) n[i - 1].midi + (hatali[i - 1] ?: 0.0) / 100.0 else hedef - 0.8
                    val w = 1.0 / (1.0 + exp(-(dt - gecis[i] / 2) / (gecis[i] / 8)))
                    val gl = onceki + (hedef - onceki) * w
                    val vibAcik = (dt - 0.15).coerceIn(0.0, 0.2) / 0.2
                    val vib = vibA[i] * vibAcik * sin(2 * PI * vibHz[i] * dt + faz[i])
                    gl + (vib + kayma + gauss(r) * 8.0) / 100.0
                }
            }
            out += PitchSample(t, midi)
            t += HOP
        }
        return out
    }
}
