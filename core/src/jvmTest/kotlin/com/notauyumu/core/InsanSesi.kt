package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Puanlama kabul ölçümü (test yardımcısı): [InsanSoyleyici]'nin kare düzeyindeki insan modelini SES düzeyine taşır.
 * Üretilen dalga biçimi ürünün Söyle sonrası zincirinden (SwiftF0, kapı, oktav kararı, Scorer) geçer; böylece ölçer de
 * ölçüme girer. Gerçek kayıt yok; her şey tohumdan belirlenimci üretilir.
 *
 * İnsan özellikleri ([Ayar]): nota başı zamanlama sapması, bütün kayıtta sabit kayma (geç/erken giriş), cümle girişinde
 * ek sapma, önceki notadan kayarak geçiş (legato), vibrato, yavaş akort kayması, kare gürültüsü, ünsüz boşluğu, nefes
 * (nota sonunu kesip nefes sesi), uzun notada perde düşüşü ve ses azalması. Ses kaynağı külliyat sentezindeki ünlü formantları (partiye göre ölçekli), hafif genlik titremesi ve oda gürültüsü.
 */
object InsanSesi {
    const val SR = 22050

    data class Ayar(
        /** Nota başı sapması (σ, sn; ±2,5σ ile sınırlı). */
        val jitterSn: Double = 0.035,
        /** Bütün kayıtta sabit kayma: her söyleyişte [-gecikmeSn, +gecikmeSn] aralığından çekilir. */
        val gecikmeSn: Double = 0.0,
        /** Susmadan sonra gelen notada (cümle girişi) ek sapma: [-girisSn, +girisSn]. */
        val girisSn: Double = 0.0,
        /** Vibrato genliği (cent, tepe); notadan notaya %60–100'ü. */
        val vibratoCent: Double = 55.0,
        /** Yavaş akort kayması sınırı (±cent). */
        val kaymaCent: Double = 15.0,
        /** Bir vuruş ve üstü notanın sonunda nefes alma olasılığı (son 120–240 ms kesilir, nefes sesi). */
        val nefes: Double = 0.0,
        /** 0,8 sn ve üstü notada sona doğru perde düşüşü (cent) ve ses azalması. */
        val dususCent: Double = 0.0,
        /** Tını ölçeği (formant konumları): bas 0,92, tenor 1,0, alto 1,13, soprano 1,22 (külliyat sentezi ile aynı). */
        val tini: Double = 1.0,
        /** Dinamik aralığı (dB): cümleden cümleye yavaş değişen ses düzeyi [-dinamikDb, 0] dB, uzun notada ±6 dB crescendo/decrescendo. */
        val dinamikDb: Double = 0.0,
        /** Bütün kaydın sabit düzeyi (dB; mikrofon duyarlılığı ya da baştan sona kısık söyleyiş). */
        val sabitDb: Double = 0.0,
        /**
         * K-124: sözlü söyleyiş. Her notanın (hecenin) başında bu olasılıkla ünsüz: yarısı sürtünmeli (50–110 ms tiz gürültü,
         * ünlüden ≈ 10 dB kısık), yarısı patlamalı (15–30 ms kapanma sessizliği + 8 ms'de sönen geniş bant vuruş). Ünsüz
         * yazılı nota başından ÖNCE söylenir (ünlü vuruşta başlar), önceki notanın sonundan yer. 0: ünsüz yok (eski ses bit bit aynı).
         */
        val soz: Double = 0.0,
    )

    /** Ünlü formantları (Hz, bant genişliği) — scripts/kulliyat_ses.py FORMANT ile aynı; her nota bir ünlü. */
    private val FORMANT = arrayOf(
        doubleArrayOf(730.0, 90.0, 1090.0, 110.0, 2440.0, 160.0), doubleArrayOf(530.0, 70.0, 1840.0, 100.0, 2480.0, 160.0),
        doubleArrayOf(290.0, 50.0, 2250.0, 100.0, 2900.0, 170.0), doubleArrayOf(360.0, 60.0, 1520.0, 90.0, 2500.0, 160.0),
        doubleArrayOf(500.0, 70.0, 850.0, 90.0, 2400.0, 160.0), doubleArrayOf(420.0, 60.0, 1400.0, 90.0, 2300.0, 160.0),
        doubleArrayOf(330.0, 50.0, 870.0, 80.0, 2250.0, 150.0), doubleArrayOf(300.0, 50.0, 1650.0, 90.0, 2200.0, 150.0),
    )

    /** [hatali]: nota sırası → notanın bütününe eklenen perde hatası (cent). */
    fun soyle(e: InsanSoyleyici.Eser, tohum: Int, ayar: Ayar, hatali: Map<Int, Double> = emptyMap()): FloatArray {
        val r = Random(tohum * 7919 + 101)
        val n = e.line.notes
        val sabit = if (ayar.gecikmeSn > 0) (r.nextDouble() * 2 - 1) * ayar.gecikmeSn else 0.0
        val bas = DoubleArray(n.size) { i ->
            val oncekiSon = if (i == 0) -1.0 else n[i - 1].startSec + n[i - 1].durationSec
            val giris = if (i == 0 || n[i].startSec - oncekiSon > 0.1) (r.nextDouble() * 2 - 1) * ayar.girisSn else 0.0
            n[i].startSec + sabit + giris + (gauss(r) * ayar.jitterSn).coerceIn(-2.5 * ayar.jitterSn, 2.5 * ayar.jitterSn)
        }
        for (i in 1 until n.size) bas[i] = maxOf(bas[i], bas[i - 1] + 0.04)
        val legato = BooleanArray(n.size) { i -> i + 1 < n.size && n[i + 1].startSec - (n[i].startSec + n[i].durationSec) < 0.03 }
        val nefesSn = DoubleArray(n.size) { i -> if (n[i].durationSec >= 0.5 && r.nextDouble() < ayar.nefes) 0.12 + 0.12 * r.nextDouble() else 0.0 }
        val bit = DoubleArray(n.size) { i ->
            val son = if (legato[i]) bas[i + 1] else n[i].startSec + n[i].durationSec + sabit - 0.05
            maxOf(bas[i] + 0.05, son - nefesSn[i])
        }
        val vibHz = DoubleArray(n.size) { 5.0 + r.nextDouble() * 1.5 }
        val vibA = DoubleArray(n.size) { ayar.vibratoCent * (0.6 + 0.4 * r.nextDouble()) }
        val faz = DoubleArray(n.size) { r.nextDouble() * 2 * PI }
        val gecis = DoubleArray(n.size) { 0.04 + r.nextDouble() * 0.05 }
        val sesli = IntArray(n.size) { r.nextInt(FORMANT.size) }
        val dinamik = DoubleArray(n.size)
        val krescendo = DoubleArray(n.size)
        if (ayar.dinamikDb > 0) {
            val rd = Random(tohum * 977 + 13)
            var d = -rd.nextDouble() * ayar.dinamikDb
            for (j in n.indices) {
                val cumle = j == 0 || n[j].startSec - (n[j - 1].startSec + n[j - 1].durationSec) > 0.1
                d = if (cumle) -rd.nextDouble() * ayar.dinamikDb else (d + gauss(rd) * 2.0).coerceIn(-ayar.dinamikDb, 0.0)
                dinamik[j] = d
                krescendo[j] = if (n[j].durationSec >= 0.8) (rd.nextDouble() * 2 - 1) * 6.0 else 0.0
            }
        }
        val unsuz = DoubleArray(n.size) { if (!legato.getOrElse(it - 1) { false } && r.nextDouble() < 0.25) 0.03 + r.nextDouble() * 0.04 else 0.0 }
        // K-124: ayrı rastgele sayı üreteci; soz = 0 iken hiç çekilmez, eski ses bit bit aynı kalır
        val rs = Random(tohum * 131 + 29)
        val sozSn = DoubleArray(n.size); val sozTur = IntArray(n.size)
        if (ayar.soz > 0) for (j in n.indices) if (rs.nextDouble() < ayar.soz) {
            sozTur[j] = rs.nextInt(2)
            sozSn[j] = if (sozTur[j] == 0) 0.05 + 0.06 * rs.nextDouble() else 0.015 + 0.015 * rs.nextDouble()
        }
        var sozOnceki = 0.0
        val sonSn = e.measures.last().endSec + maxOf(0.0, sabit) + 0.5
        val x = FloatArray((sonSn * SR).toInt())
        // 16 ms'de bir güncellenen yavaş bileşenler (akort kayması, kare gürültüsü), aralarında doğrusal geçiş
        val adim = (0.016 * SR).toInt()
        val kontrol = DoubleArray(x.size / adim + 2)
        var kayma = 0.0
        for (k in kontrol.indices) { kayma = (kayma + gauss(r) * 0.6).coerceIn(-ayar.kaymaCent, ayar.kaymaCent); kontrol[k] = kayma + gauss(r) * 8.0 }
        var faz0 = 0.0
        var i = 0
        val rg = Random(tohum * 31 + 7)
        var genlikTitreme = 1.0
        val kazanc = DoubleArray(KMAX)
        var kazancNota = -1
        for (s in x.indices) {
            val t = s.toDouble() / SR
            while (i + 1 < n.size && t >= bas[i + 1]) i++
            var deger = 0.0
            // K-124: ünsüz bölgesi (sıradaki hecenin başından hemen önce); ünlü susar
            val sj = if (ayar.soz <= 0) -1 else if (t < bas[i]) i else i + 1
            if (sj in n.indices && sozSn[sj] > 0 && t >= bas[sj] - sozSn[sj] && t < bas[sj]) {
                val g = 0.28 * (if (ayar.sabitDb == 0.0) 1.0 else 10.0.pow(ayar.sabitDb / 20.0))
                val w = rs.nextDouble() * 2 - 1
                deger = if (sozTur[sj] == 0) 0.12 * g * (w - sozOnceki) // sürtünmeli: birinci fark (tiz)
                else {
                    val vurus = bas[sj] - 0.008
                    if (t < vurus) 0.0 else 0.6 * g * w * exp(-(t - vurus) / 0.003)
                }
                sozOnceki = w
                x[s] = (deger + 0.0015 * gauss(rg)).toFloat()
                continue
            }
            if (t >= bas[i] && t < bit[i] && t - bas[i] >= unsuz[i]) {
                val dt = t - bas[i]
                val hedef = n[i].midi + (hatali[i] ?: 0.0) / 100.0
                val onceki = if (i > 0 && legato[i - 1]) n[i - 1].midi + (hatali[i - 1] ?: 0.0) / 100.0 else hedef - 0.8
                val w = 1.0 / (1.0 + exp(-(dt - gecis[i] / 2) / (gecis[i] / 8)))
                val gl = onceki + (hedef - onceki) * w
                val vib = vibA[i] * ((dt - 0.15).coerceIn(0.0, 0.2) / 0.2) * sin(2 * PI * vibHz[i] * dt + faz[i])
                val u = s.toDouble() / adim
                val k0 = u.toInt().coerceAtMost(kontrol.size - 2)
                val yavas = kontrol[k0] + (kontrol[k0 + 1] - kontrol[k0]) * (u - k0)
                val sure = bit[i] - bas[i]
                val dusus = if (sure >= 0.8 && ayar.dususCent > 0) ayar.dususCent * ((dt - 0.3) / (sure - 0.3)).coerceIn(0.0, 1.0) else 0.0
                val midi = gl + (vib + yavas - dusus) / 100.0
                val f = 440.0 * 2.0.pow((midi - 69) / 12.0)
                faz0 += 2 * PI * f / SR
                if (faz0 > 2 * PI * 1000) faz0 -= 2 * PI * 1000
                // Genlik: 25 ms açılış (legato girişte yok), 40 ms kapanış; uzun notada düşüşle birlikte %40'a kadar azalma
                val acilis = if (i > 0 && legato[i - 1]) 1.0 else (dt / 0.025).coerceAtMost(1.0)
                val kapanis = if (legato[i]) 1.0 else ((bit[i] - t) / 0.04).coerceAtMost(1.0)
                val azalma = if (sure >= 0.8 && ayar.dususCent > 0) 1.0 - 0.4 * ((dt - 0.3) / (sure - 0.3)).coerceIn(0.0, 1.0) else 1.0
                if (s % adim == 0) genlikTitreme = 1.0 + 0.04 * gauss(rg)
                // Harmonik kazançları 16 ms'de bir (ya da nota değişince) yeniden hesaplanır
                if (kazancNota != i || s % adim == 0) { zarf(kazanc, f, sesli[i], ayar.tini); kazancNota = i }
                val db = if (ayar.dinamikDb > 0) dinamik[i] + krescendo[i] * (dt / sure).coerceIn(0.0, 1.0) else 0.0
                val duzey = if (db + ayar.sabitDb == 0.0) 1.0 else 10.0.pow((db + ayar.sabitDb) / 20.0)
                deger = 0.28 * duzey * acilis * kapanis * azalma * genlikTitreme * kaynak(faz0, kazanc)
            } else if (nefesteMi(t, i, bas, bit, nefesSn)) {
                deger = 0.012 * gauss(rg)
            }
            x[s] = (deger + 0.0015 * gauss(rg)).toFloat()
        }
        return x
    }

    private fun nefesteMi(t: Double, i: Int, bas: DoubleArray, bit: DoubleArray, nefesSn: DoubleArray): Boolean {
        if (t < bas[i]) return i > 0 && nefesSn[i - 1] > 0 && t >= bit[i - 1] && t < bit[i - 1] + nefesSn[i - 1] * 0.8
        return nefesSn[i] > 0 && t >= bit[i] && t < bit[i] + nefesSn[i] * 0.8
    }

    private const val KMAX = 60

    /** Harmonik genlikleri: ünlü formantları (Lorentz) + şarkıcı formantı, kaynak eğimi k^-0,8, 0,45·SR altı (külliyat modeli). */
    private fun zarf(g: DoubleArray, f: Double, sesli: Int, tini: Double) {
        val fm = FORMANT[sesli]
        for (k in 0 until KMAX) {
            val fk = (k + 1) * f
            if (fk >= 0.45 * SR) { g[k] = 0.0; continue }
            var h = 0.02
            for (j in 0 until 3) {
                val F = fm[2 * j] * tini; val B = fm[2 * j + 1] * tini
                val d = (fk - F) / (B / 2)
                h += (1.0 / (j + 1)) / (1 + d * d)
            }
            val d = (fk - 2900.0 * minOf(tini, 1.05)) / 250.0
            h += 0.25 / (1 + d * d)
            g[k] = h * (k + 1.0).pow(-0.8)
        }
    }

    private fun kaynak(faz: Double, g: DoubleArray): Double {
        var v = 0.0
        for (k in 0 until KMAX) if (g[k] > 0) v += g[k] * sin((k + 1) * faz)
        return v * 1.5
    }

    private fun gauss(r: Random): Double {
        val u = r.nextDouble().coerceAtLeast(1e-12); val v = r.nextDouble()
        return sqrt(-2 * ln(u)) * cos(2 * PI * v)
    }
}
