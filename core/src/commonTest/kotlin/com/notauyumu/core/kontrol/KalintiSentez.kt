package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * K-076 3(c) birim testleri için telifsiz sentetik "referans üstüne kayıt": eser (Soprano = korist, Alto, Piyano), hocanın
 * referansı (aynı parti hoca sesiyle + Alto + piyano; farklı vibrato/tını), hoparlör (bant + doyma) → oda (üstel yankı) →
 * kayıt; korist ayrı tını/vibrato, ayrı oda; hiza bilinen (ofset + saat kayması).
 */
object KalintiSentez {
    class SesNota(val bas: Double, val son: Double, val midi: Double)

    /** Harmonik ses: 1/h^[egim], [vibHz]/[vibCent] vibrato, 30 ms giriş / 60 ms çıkış, 4,5 kHz altı harmonikler. */
    fun ses(sr: Int, n: Int, notalar: List<SesNota>, vibHz: Double, vibCent: Double, egim: Double, faz0: Double = 0.0): FloatArray {
        val y = FloatArray(n)
        for (nt in notalar) {
            val i0 = (nt.bas * sr).toInt().coerceAtLeast(0); val i1 = min(n, (nt.son * sr).toInt())
            var ph = faz0
            val f0 = 440.0 * 2.0.pow((nt.midi - 69) / 12.0)
            val hm = (4500.0 / f0).toInt().coerceAtLeast(1)
            for (i in i0 until i1) {
                val t = (i - i0).toDouble() / sr
                val r = min(1.0, t / 0.2)
                ph += 2 * PI * f0 * 2.0.pow(vibCent * r * sin(2 * PI * vibHz * t) / 1200) / sr
                val z = min(1.0, t / 0.03) * min(1.0, (nt.son - nt.bas - t) / 0.06).coerceAtLeast(0.0)
                var s = 0.0
                for (h in 1..hm) s += sin(h * ph) / h.toDouble().pow(egim)
                y[i] += (0.2 * z * s).toFloat()
            }
        }
        return y
    }

    fun piyano(sr: Int, n: Int, notalar: List<SesNota>): FloatArray {
        val y = FloatArray(n)
        for (nt in notalar) {
            val i0 = (nt.bas * sr).toInt().coerceAtLeast(0); val i1 = min(n, (nt.son * sr).toInt())
            val f = 440.0 * 2.0.pow((nt.midi - 69) / 12.0)
            for (i in i0 until i1) {
                val t = (i - i0).toDouble() / sr
                var s = 0.0
                for (k in 0 until 6) s += 0.6.pow(k) * sin(2 * PI * f * (k + 1) * t)
                y[i] += (0.15 * s * exp(-2.5 * t) * min(1.0, (nt.son - nt.bas - t) / 0.03).coerceAtLeast(0.0)).toFloat()
            }
        }
        return y
    }

    /** Oda: doğrudan yol + üstel gürültü kuyruğu (rt60), [drrDb] doğrudan/yankı. */
    fun oda(x: FloatArray, sr: Int, rt60: Double, drrDb: Double, tohum: Int): FloatArray {
        val r = Random(tohum)
        val L = (rt60 * sr).toInt()
        val h = FloatArray(L) { i -> if (i == 0) 0f else ((r.nextDouble() * 2 - 1) * exp(-6.9 * i / (rt60 * sr))).toFloat() }
        var e = 0.0; for (v in h) e += v.toDouble() * v
        val k = sqrt(10.0.pow(-drrDb / 10) / e)
        for (i in 1 until L) h[i] = (h[i] * k).toFloat()
        h[0] = 1f
        return Fft.evris(x, h).copyOf(x.size)
    }

    /** Hoparlör: 1 kutuplu yüksek geçiren + alçak geçiren, tanh doyma. */
    fun hoparlor(x: FloatArray, sr: Int, hp: Double, lp: Double, doyma: Double): FloatArray {
        val ah = exp(-2 * PI * hp / sr); val al = exp(-2 * PI * lp / sr)
        var yh = 0.0; var xp = 0.0; var yl = 0.0
        val ust = x.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9f)
        return FloatArray(x.size) { i ->
            yh = ah * (yh + x[i] - xp); xp = x[i].toDouble()
            yl = (1 - al) * yh + al * yl
            (tanh(doyma * yl / ust) / doyma * ust).toFloat()
        }
    }

    fun guc(x: FloatArray): Double { var s = 0.0; for (v in x) s += v.toDouble() * v; return s / x.size.coerceAtLeast(1) }

    fun sdrDb(hedef: FloatArray, tahmin: FloatArray): Double {
        var a = 0.0; var b = 0.0
        for (i in hedef.indices) { a += hedef[i].toDouble() * hedef[i]; val d = hedef[i] - tahmin[i]; b += d.toDouble() * d }
        return 10 * log10(a / b)
    }

    const val SURE = 0.75
    const val NOTA = 16

    /** Soprano (korist), Alto, Piyano (iki partinin perdeleri, bir oktav aşağı). */
    fun eser(): Score {
        val r = Random(5); var p = 69
        val sop = (0 until NOTA).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(62, 76) }
            Note(p, i * SURE, SURE, i / 4 + 1, null, i)
        }
        val alto = sop.map { it.copy(midi = it.midi - listOf(3, 4, 5, 7)[it.chordGroup % 4]) }
        val piy = (sop + alto).map { it.copy(midi = it.midi - 12) }
        val olculer = (0 until NOTA / 4).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        return Score("Kalıntı", null, listOf(VoiceLine("s", "Soprano", "Soprano", sop), VoiceLine("a", "Alto", "Alto", alto),
            VoiceLine("p", "Piyano", VoiceLine.ACCOMPANIMENT, piy)), olculer, 80.0)
    }

    class Ornek(
        val kayit: FloatArray, val korist: FloatArray, val referans: FloatArray, val hiza: KalintiTemizleyici.ReferansHizasi,
        /** Koristin gerçekten söylediği perde (yazılı nota sırasıyla), kayıt penceresi; susarsa boş. */
        val soylenen: List<Pair<Int, SesNota>>, val eser: Score,
    )

    /**
     * [koristPartisi]: referansta Soprano hoca sesiyle var mı. [susar]: korist söylemez. [yanlis]: nota sırası → yarım ses
     * kayması. [duzeyDb]: korist / sızıntı güç oranı (mikrofonda). [tekrar]: notalar kaç kez tekrarlanır (hız testi).
     * [sizintisiz]: kulaklık (kayıtta sızıntı yok; referans ve hiza yine verilir).
     */
    fun ornek(
        sr: Int, koristPartisi: Boolean, susar: Boolean, yanlis: Map<Int, Int> = emptyMap(), duzeyDb: Double = 0.0,
        tohum: Int = 1, tekrar: Int = 1, eser0: Score? = null, sizintisiz: Boolean = false,
    ): Ornek {
        val e = eser0 ?: eser()
        val bosluk = 0.5
        val eserSure = e.durationSec
        val refN = ((eserSure * tekrar + bosluk + 1.0) * sr).toInt()
        fun hat(id: String) = e.lines.single { it.id == id }.notes
        fun yay(ns: List<Note>, kay: Double = 0.0) = (0 until tekrar).flatMap { k -> ns.map { SesNota(k * eserSure + it.startSec + bosluk, k * eserSure + it.endSec + bosluk - 0.02, it.midi + kay) } }
        val ref = FloatArray(refN)
        fun ekle(x: FloatArray, db: Double) { val k = sqrt(10.0.pow(db / 10) / guc(x).coerceAtLeast(1e-12)) * 0.05; for (i in x.indices) ref[i] += (x[i] * k).toFloat() }
        if (koristPartisi) ekle(ses(sr, refN, yay(hat("s")), 5.1, 45.0, 0.7, 0.3), 0.0)
        ekle(ses(sr, refN, yay(hat("a")), 5.7, 35.0, 0.9, 1.1), -1.0)
        ekle(piyano(sr, refN, yay(hat("p"))), -5.0)
        // kayıt: kayitBas 1,2 sn, saat kayması
        val hiz = 1.0004; val kBas = 1.2
        val kayN = ((kBas + refN.toDouble() / sr / hiz + 0.5) * sr).toInt()
        val parca = KalintiTemizleyici.HizaParcasi(kBas, kBas + (refN.toDouble() / sr - 0.01) / hiz, 0.0, hiz)
        val hiza = KalintiTemizleyici.ReferansHizasi(listOf(parca), bosluk)
        val calan = FloatArray(kayN)
        for (i in calan.indices) {
            val rs = (i.toDouble() / sr - kBas) * hiz * sr
            val j = rs.toInt(); if (j < 0 || j + 1 >= refN) continue
            val a = rs - j; calan[i] = ((1 - a) * ref[j] + a * ref[j + 1]).toFloat()
        }
        var sizinti = oda(hoparlor(calan, sr, 220.0, 7000.0, 1.8), sr, 0.45, 1.0, tohum + 7)
        val r = Random(tohum)
        val soylenen = ArrayList<Pair<Int, SesNota>>()
        if (!susar) for (k in 0 until tekrar) for ((i, n) in hat("s").withIndex()) {
            val b = kBas + (k * eserSure + n.startSec + bosluk) / hiz + r.nextDouble(-0.03, 0.03)
            val s = kBas + (k * eserSure + n.endSec + bosluk) / hiz - 0.04
            soylenen += i to SesNota(b, s, n.midi + (yanlis[i] ?: 0) + r.nextDouble(-0.08, 0.08))
        }
        val koristKuru = ses(sr, kayN, soylenen.map { it.second }, 5.9, 55.0, 0.8, 2.0)
        val korist = if (susar) FloatArray(kayN) else oda(koristKuru, sr, 0.45, 6.0, tohum + 11)
        val gk = if (susar) 1e-4 else guc(korist)
        val ks = sqrt(gk / 10.0.pow(duzeyDb / 10) / guc(sizinti).coerceAtLeast(1e-12))
        sizinti = FloatArray(kayN) { if (sizintisiz) 0f else (sizinti[it] * ks).toFloat() }
        val rn = Random(tohum + 3)
        val gA = sqrt(gk) * 10.0.pow(-35.0 / 20) * sqrt(3.0)
        val kayit = FloatArray(kayN) { (korist[it] + sizinti[it] + gA * (rn.nextDouble() * 2 - 1)).toFloat() }
        return Ornek(kayit, korist, ref, hiza, soylenen, e)
    }

    /**
     * Tur 4 (§8.3): geri sarmalı referans üstü kayıt. [plan]: çalınan parçalar (referans başı, referans sonu) sırayla; parçalar
     * arasında [ara] sn sessizlik (oynatıcı geri sarılırken korist de susar). Korist her parçada referansla birlikte yazılı partiyi
     * söyler ([yanlis]: (geçiş, nota sırası) → yarım ses). Hiza parça parça bilinir. Sızıntı düzeyi [duzeyDb].
     */
    fun geriSarmali(
        sr: Int, plan: List<Pair<Double, Double>>, yanlis: Map<Pair<Int, Int>, Int> = emptyMap(), duzeyDb: Double = 0.0, tohum: Int = 1,
        ara: Double = 0.8, sizintisiz: Boolean = false,
    ): Ornek {
        val e = eser()
        val bosluk = 0.5
        val refN = ((e.durationSec + bosluk + 1.0) * sr).toInt()
        fun hat(id: String) = e.lines.single { it.id == id }.notes
        fun yay(ns: List<Note>) = ns.map { SesNota(it.startSec + bosluk, it.endSec + bosluk - 0.02, it.midi.toDouble()) }
        val ref = FloatArray(refN)
        fun ekle(x: FloatArray, db: Double) { val k = sqrt(10.0.pow(db / 10) / guc(x).coerceAtLeast(1e-12)) * 0.05; for (i in x.indices) ref[i] += (x[i] * k).toFloat() }
        ekle(ses(sr, refN, yay(hat("s")), 5.1, 45.0, 0.7, 0.3), 0.0)
        ekle(ses(sr, refN, yay(hat("a")), 5.7, 35.0, 0.9, 1.1), -1.0)
        ekle(piyano(sr, refN, yay(hat("p"))), -5.0)
        val kBas = 1.2
        val parcalar = ArrayList<KalintiTemizleyici.HizaParcasi>()
        var t = kBas
        for ((rb, rs) in plan) { parcalar += KalintiTemizleyici.HizaParcasi(t, t + (rs - rb), rb, 1.0); t += rs - rb + ara }
        val kayN = ((t + 0.5) * sr).toInt()
        val calan = FloatArray(kayN)
        for (p in parcalar) {
            val i0 = (p.kayitBas * sr).toInt(); val i1 = (p.kayitSon * sr).toInt()
            for (i in i0 until min(i1, kayN)) { val j = ((i.toDouble() / sr - p.kayitBas) + p.referansBas) * sr; val jj = j.toInt(); if (jj in 0 until refN) calan[i] = ref[jj] }
        }
        var sizinti = oda(hoparlor(calan, sr, 220.0, 7000.0, 1.8), sr, 0.45, 1.0, tohum + 7)
        val r = Random(tohum)
        val soylenen = ArrayList<Pair<Int, SesNota>>()
        for ((g, p) in parcalar.withIndex()) for ((i, n) in hat("s").withIndex()) {
            val rb = n.startSec + bosluk; val rs = n.endSec + bosluk
            if (rb < p.referansBas - 1e-6 || rs > p.referansBas + (p.kayitSon - p.kayitBas) + 1e-6) continue
            val b = p.kayitBas + rb - p.referansBas + r.nextDouble(-0.03, 0.03)
            val s = p.kayitBas + rs - p.referansBas - 0.04
            soylenen += i to SesNota(b, s, n.midi + (yanlis[g to i] ?: 0) + r.nextDouble(-0.08, 0.08))
        }
        val korist = oda(ses(sr, kayN, soylenen.map { it.second }, 5.9, 55.0, 0.8, 2.0), sr, 0.45, 6.0, tohum + 11)
        val gk = guc(korist)
        val ks = sqrt(gk / 10.0.pow(duzeyDb / 10) / guc(sizinti).coerceAtLeast(1e-12))
        sizinti = FloatArray(kayN) { if (sizintisiz) 0f else (sizinti[it] * ks).toFloat() }
        val rn = Random(tohum + 3)
        val gA = sqrt(gk) * 10.0.pow(-35.0 / 20) * sqrt(3.0)
        val kayit = FloatArray(kayN) { (korist[it] + sizinti[it] + gA * (rn.nextDouble() * 2 - 1)).toFloat() }
        return Ornek(kayit, korist, ref, KalintiTemizleyici.ReferansHizasi(parcalar, bosluk), soylenen, e)
    }

    /** ROC eğrisi altı alan: P(pozitif > negatif). */
    fun auc(poz: List<Double>, neg: List<Double>): Double {
        var s = 0.0
        for (a in poz) for (b in neg) s += if (a > b) 1.0 else if (a == b) 0.5 else 0.0
        return s / (poz.size * neg.size).coerceAtLeast(1)
    }

    @Suppress("unused") private fun ln2(x: Double) = ln(x) / ln(2.0)
}
