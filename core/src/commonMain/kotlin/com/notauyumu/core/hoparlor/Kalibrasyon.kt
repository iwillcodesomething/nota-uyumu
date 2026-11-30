package com.notauyumu.core.hoparlor

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Oturum başı kalibrasyonu (docs/GOREV-2-EK.md §2.2): hoparlörden bilinen bir log sweep çalınır, mikrofon kaydı
 * ondan önceki kısa sessizlikle birlikte alınır. Buradan yankı yolu (dürtü yanıtı), gecikme, yankı dönüş kaybı
 * (ERL), bant başına yankı güç kazancı, gürültü tabanı ve kulaklık takılı olup olmadığı çıkar. Ortak çekirdek:
 * Android ve web aynı hesabı yapar.
 */
object Kalibrasyon {
    const val SESSIZ_SN = 0.3
    const val SWEEP_SN = 1.5
    const val KUYRUK_SN = 0.5
    const val F0 = 100.0
    const val F1 = 8000.0
    const val DUZEY = 0.25f

    /** Çalınacak sinyal: [SESSIZ_SN] sessizlik + üstel sweep + [KUYRUK_SN] sessizlik (yankı kuyruğu için). */
    fun sinyal(sr: Int): FloatArray {
        val s0 = (SESSIZ_SN * sr).toInt(); val n = (SWEEP_SN * sr).toInt(); val k = (KUYRUK_SN * sr).toInt()
        val out = FloatArray(s0 + n + k)
        val l = SWEEP_SN / ln(F1 / F0)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val kenar = minOf(1.0, i / (0.01 * sr), (n - i) / (0.01 * sr))
            out[s0 + i] = (DUZEY * kenar * sin(2 * PI * F0 * l * (exp(t / l) - 1))).toFloat()
        }
        return out
    }

    data class Sonuc(
        /** Hoparlörden mikrofona gecikme (sn). */
        val gecikmeSn: Double,
        /** Dürtü yanıtı (gecikmeden başlar). */
        val durtu: FloatArray,
        /** Yankı dönüş kaybı (dB): çalınan sinyal ile mikrofona dönen yankı arasındaki düzey farkı. Büyük = az yankı. */
        val erlDb: Double,
        /** Bant başına yankı güç kazancı (|H(f)|², [bantSayisi] eşit genişlikte bant, 0..sr/2). */
        val bantKazanci: DoubleArray,
        /** Gürültü tabanı (dBFS, RMS). */
        val gurultuDb: Double,
        /** Sweep mikrofonda neredeyse hiç duyulmadı: kulaklık takılı. */
        val kulaklik: Boolean,
        /** Yankı süresi tahmini (sn, -30 dB'ye inişten). */
        val rt60: Double,
        /** Harmonik bozulma göstergesi (dB): sweep'in 2. harmonik bölgesindeki enerji / temel. */
        val bozulmaDb: Double,
    ) {
        /** Arayüzün göstereceği kısa durum. */
        val durum: String get() = when {
            kulaklik -> "Kulaklık takılı, puanlama tam."
            erlDb < 6 -> "Ses yüksek, biraz kıs."
            else -> "Hazır."
        }

        /**
         * 2.9: bu ortamda hoparlörle puan verilmez (deneyde hedeflerin tutmadığı koşullar: gürültülü oda; yüksek
         * sesle yankılı salon). Kulaklık takılıysa her zaman puan verilir.
         */
        val puanYok: Boolean get() = !kulaklik && (gurultuDb > -45 || (bozulmaDb > -42 && rt60 > 1.0))

        /** Uygulamada gösterilecek durum (puan verilmiyorsa nedeniyle). */
        val ekranDurumu: String get() = when {
            kulaklik -> "Kulaklık algılandı"
            puanYok && gurultuDb > -45 -> "Ortam gürültülü: puan için kulaklık tak"
            puanYok -> "Ses yüksek ve oda yankılı: puan için sesi kıs ya da kulaklık tak"
            else -> durum
        }
    }

    const val BANT = 64

    /**
     * [kayit]: [sinyal] çalınırken eşzamanlı alınan mikrofon kaydı (aynı başlangıç, en az aynı uzunluk).
     * Gecikme kaydın kendisinden bulunur; çalma ile kayıt başlangıcı arasındaki fark da gecikmeye dâhildir.
     */
    fun coz(kayit: FloatArray, sr: Int): Sonuc {
        val x = sinyal(sr)
        val s0 = (SESSIZ_SN * sr).toInt()
        // Gürültü tabanı: sweep başlamadan önceki sessizlik (çalma gecikmesi yüzünden yalnız ilk yarısı)
        val sessiz = kayit.copyOfRange(0, minOf(s0 / 2, kayit.size))
        val gurultuRms = sqrt(sessiz.sumOf { (it * it).toDouble() } / maxOf(sessiz.size, 1))
        val gurultuDb = 20 * log10(max(gurultuRms, 1e-9))
        // Dürtü yanıtı: düzenlileştirilmiş frekans bölmesi Y/X
        val n = Fft.kuvvet2(x.size + kayit.size)
        val f = Fft(n)
        val xr = DoubleArray(n); val xi = DoubleArray(n); val yr = DoubleArray(n); val yi = DoubleArray(n)
        for (i in x.indices) xr[i] = x[i].toDouble()
        for (i in kayit.indices) yr[i] = kayit[i].toDouble()
        f.transform(xr, xi); f.transform(yr, yi)
        var xmax = 0.0
        for (i in 0 until n) xmax = max(xmax, xr[i] * xr[i] + xi[i] * xi[i])
        val eps = xmax * 1e-4
        val hr = DoubleArray(n); val hi = DoubleArray(n)
        for (i in 0 until n) {
            val fr = (if (i <= n / 2) i else n - i).toDouble() * sr / n
            val bantta = fr in F0 * 1.1..F1 * 0.9
            val d = xr[i] * xr[i] + xi[i] * xi[i] + eps
            if (!bantta) continue
            hr[i] = (yr[i] * xr[i] + yi[i] * xi[i]) / d
            hi[i] = (yi[i] * xr[i] - yr[i] * xi[i]) / d
        }
        val hre = hr.copyOf(); val him = hi.copyOf()
        f.transform(hre, him, ters = true)
        // Gecikme: dürtü yanıtının en güçlü noktası (ilk 0,5 sn içinde)
        val ara = minOf(n, (0.5 * sr).toInt())
        var tepe = 0; var tv = 0.0
        for (i in 0 until ara) { val v = hre[i] * hre[i]; if (v > tv) { tv = v; tepe = i } }
        val bas = maxOf(0, tepe - (0.002 * sr).toInt())
        val uz = minOf((1.5 * sr).toInt(), n - bas)
        val h = FloatArray(uz) { hre[bas + it].toFloat() }
        // ERL: çalınan sweep enerjisi / mikrofondaki sweep enerjisi (gürültü çıkarılmış)
        val swS = s0 + (0.05 * sr).toInt(); val swE = s0 + (SWEEP_SN * sr).toInt()
        val px = (swS until swE).sumOf { (x[it] * x[it]).toDouble() } / (swE - swS)
        val yS = minOf(kayit.size - 1, swS + tepe); val yE = minOf(kayit.size, swE + tepe)
        val py = maxOf(((yS until yE).sumOf { (kayit[it] * kayit[it]).toDouble() } / maxOf(yE - yS, 1)) - gurultuRms * gurultuRms, 1e-14)
        val erl = 10 * log10(px / py)
        // Bant kazançları: |H(f)|²'nin bant içindeki en büyük değeri (komşu 8 frekans noktasıyla yumuşatılmış).
        // Ortalama alınırsa odanın tarak yanıtındaki tepeler 10 dB'yi aşar ve yankı koristin sesi sanılır.
        val bk = DoubleArray(BANT)
        val g = DoubleArray(n / 2 + 1) { hr[it] * hr[it] + hi[it] * hi[it] }
        val yar = maxOf(1, n / 2 / 2048)
        for (i in 0..n / 2) {
            var m = 0.0; var c = 0
            for (j in maxOf(0, i - yar)..minOf(n / 2, i + yar)) { m += g[j]; c++ }
            val b = minOf(BANT - 1, i * BANT / (n / 2 + 1))
            bk[b] = max(bk[b], m / c)
        }
        // RT60: dürtü enerjisinin geriye integrali (Schroeder), -5..-25 dB eğiminden
        val e = DoubleArray(h.size); var acc = 0.0
        for (i in h.indices.reversed()) { acc += (h[i] * h[i]).toDouble(); e[i] = acc }
        val e0 = max(e[0], 1e-30)
        val i5 = e.indexOfFirst { 10 * log10(max(it, 1e-30) / e0) < -5 }
        val i25 = e.indexOfFirst { 10 * log10(max(it, 1e-30) / e0) < -25 }
        val rt60 = if (i5 >= 0 && i25 > i5) 3.0 * (i25 - i5).toDouble() / sr else 0.3
        // Bozulma: kayıtta, sweep'in anlık frekansının iki katındaki enerji (kısa pencereli), temel enerjiye oran
        val bozulma = bozulmaOlc(kayit, sr, tepe)
        val kulaklik = erl > 45 || py < gurultuRms * gurultuRms * 2
        return Sonuc(tepe.toDouble() / sr, h, erl, bk, gurultuDb, kulaklik, rt60.coerceIn(0.1, 2.0), bozulma)
    }

    private fun bozulmaOlc(kayit: FloatArray, sr: Int, gecikme: Int): Double {
        val l = SWEEP_SN / ln(F1 / F0)
        val w = 1024; val fft = Fft(w)
        var temel = 0.0; var ikinci = 0.0
        var t = 0.2
        while (t < SWEEP_SN - 0.2) {
            val f0 = F0 * exp(t / l)
            if (f0 * 2 > sr / 2.0 * 0.9) break
            val bas = (SESSIZ_SN * sr).toInt() + gecikme + (t * sr).toInt() - w / 2
            if (bas < 0 || bas + w > kayit.size) { t += 0.1; continue }
            val re = DoubleArray(w) { kayit[bas + it] * (0.5 - 0.5 * kotlin.math.cos(2 * PI * it / w)) }; val im = DoubleArray(w)
            fft.transform(re, im)
            fun g(fr: Double): Double { val b = (fr * w / sr).toInt(); var m = 0.0; for (j in b - 2..b + 2) if (j in 1 until w / 2) m = max(m, re[j] * re[j] + im[j] * im[j]); return m }
            temel += g(f0); ikinci += g(2 * f0)
            t += 0.1
        }
        return 10 * log10(max(ikinci, 1e-20) / max(temel, 1e-20))
    }
}
