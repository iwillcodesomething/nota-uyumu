package com.notauyumu.core.kontrol

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * K-076 (a) birim testleri için telifsiz sentetik referans üstüne kayıt: korist (sentez ses) + referans (hoca sesi, aynı ya da
 * başka parti, + piyano) → hoparlör (bant geçiren + tanh doyma) → oda (rt60) → mikrofon (gürültü). Bileşenler ayrı döner.
 */
object SizintiSentez {
    class Nota(val bas: Double, val son: Double, val midi: Int, val korist: Boolean)

    class Ornek(
        val sr: Int,
        /** Mikrofon karışımı (sızıntı + korist + gürültü). */
        val mik: FloatArray,
        /** Hizalanmış referans (çalınan dosya, kayıt zaman çizgisinde; [kayma] uygulanmadan önceki saat). */
        val referans: FloatArray,
        /** Mikrofondaki sızıntı bileşeni (hoparlör → oda). */
        val sizinti: FloatArray,
        /** Mikrofondaki korist bileşeni (oda dahil): SDR hedefi. */
        val korist: FloatArray,
        val notalar: List<Nota>,
    )

    class Kosul(
        val sr: Int = 16000, val sureSn: Double = 10.0, val rt60: Double = 0.4, val tohum: Int = 1,
        /** Korist / sızıntı düzeyi (dB, mikrofonda, sesli kısımların gücü). */
        val duzeyDb: Double = 0.0,
        /** Referansta koristin partisi (hoca sesi) var mı. */
        val ayniParti: Boolean = true,
        /** Korist hiç söylemez. */
        val koristSusar: Boolean = false,
        /** Her bu kadar notada bir korist susar (0: hep söyler). */
        val susmaAraligi: Int = 0,
        /** Hoparlör: yüksek geçiren / alçak geçiren (Hz) ve doyma (tanh katsayısı; 0 doğrusal). */
        val hp: Double = 200.0, val lp: Double = 7000.0, val doyma: Double = 1.5,
        /** Çalarla kaydedicinin saat kayması (oran; referans bu hızda çalınır, referans dosyası düzeltilmeden verilir). */
        val kayma: Double = 0.0,
        val snrDb: Double = 35.0,
    )

    fun uret(k: Kosul): Ornek {
        val sr = k.sr; val N = (k.sureSn * sr).toInt()
        val r = Random(k.tohum)
        // melodi (koristin partisi) + piyano eşlik notaları
        val notalar = ArrayList<Nota>()
        var t = 0.5; var i = 0
        while (t < k.sureSn - 0.8) {
            val d = 0.4 + 0.6 * r.nextDouble()
            val sus = k.koristSusar || (k.susmaAraligi > 0 && i % k.susmaAraligi == k.susmaAraligi - 1)
            notalar += Nota(t, min(t + d, k.sureSn - 0.3), 57 + r.nextInt(13), !sus)
            t += d + 0.06; i++
        }
        val korist = FloatArray(N)
        for (n in notalar) if (n.korist) ses(korist, sr, n.bas, n.son, n.midi, r, vibHz = 5.5, vibCent = 40.0, egim = 0.8, formant = doubleArrayOf(650.0, 1100.0, 2700.0))
        val ref = FloatArray(N)
        val digerMidi = IntArray(notalar.size) { 57 + r.nextInt(13) }
        for ((j, n) in notalar.withIndex()) {
            val jit = (r.nextDouble() - 0.5) * 0.08
            ses(ref, sr, n.bas + jit, n.son + jit, if (k.ayniParti) n.midi else digerMidi[j], r, vibHz = 5.0, vibCent = 60.0, egim = 1.1, formant = doubleArrayOf(550.0, 1600.0, 2400.0))
            piyano(ref, sr, n.bas, n.midi - 12, 0.5); piyano(ref, sr, n.bas, n.midi - 5, 0.35)
        }
        normalize(ref, 0.5f)
        // çalınan: saat kayması (referans konumu hiz ile ilerler)
        val calinan = if (k.kayma == 0.0) ref.copyOf() else FloatArray(N) { n ->
            val p = n * (1 + k.kayma); val a = p.toInt(); val f = p - a
            if (a + 1 < N) ((1 - f) * ref[a] + f * ref[a + 1]).toFloat() else 0f
        }
        val hop = hoparlor(calinan, sr, k.hp, k.lp, k.doyma)
        val sizinti = evris(hop, oda(sr, k.rt60, r, 0.010, 2.0), N)
        val kor = evris(korist, oda(sr, k.rt60, r, 0.004, 6.0), N)
        // düzey: korist sesli gücü / sızıntı sesli gücü
        val ps = aktifGuc(sizinti); val pk = aktifGuc(kor)
        if (pk > 0) { val g = sqrt(ps / pk * 10.0.pow(k.duzeyDb / 10)).toFloat(); for (j in kor.indices) kor[j] *= g }
        val gur = sqrt(max(ps, pk) * 10.0.pow(-k.snrDb / 10))
        val mik = FloatArray(N) { sizinti[it] + kor[it] + (gur * gauss(r)).toFloat() }
        val tepe = mik.maxOf { abs(it) }
        if (tepe > 0.95f) { val g = 0.95f / tepe; for (a in arrayOf(mik, sizinti, kor)) for (j in a.indices) a[j] = a[j] * g }
        return Ornek(sr, mik, ref, sizinti, kor, notalar)
    }

    private fun gauss(r: Random): Double { var s = 0.0; repeat(6) { s += r.nextDouble() }; return (s - 3.0) * sqrt(2.0) }

    private fun ses(out: FloatArray, sr: Int, bas: Double, son: Double, midi: Int, r: Random, vibHz: Double, vibCent: Double, egim: Double, formant: DoubleArray) {
        val f0 = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val a = max(0, (bas * sr).toInt()); val b = min(out.size, (son * sr).toInt())
        var faz = 0.0; val vf = r.nextDouble() * 2 * PI
        val H = (4000 / f0).toInt().coerceAtLeast(1)
        val genlik = DoubleArray(H) { h ->
            val fr = f0 * (h + 1)
            var g = 1.0 / (h + 1.0).pow(egim)
            for (fm in formant) g *= 1 + 2.0 * exp(-((fr - fm) / 200).pow(2))
            g
        }
        for (n in a until b) {
            val tt = (n - a).toDouble() / sr
            val zarf = min(1.0, tt / 0.05) * min(1.0, (b - n).toDouble() / sr / 0.05)
            val f = f0 * 2.0.pow(vibCent * min(1.0, tt / 0.3) * sin(2 * PI * vibHz * tt + vf) / 1200)
            faz += 2 * PI * f / sr
            var s = 0.0
            for (h in 0 until H) s += genlik[h] * sin((h + 1) * faz)
            out[n] += (0.1 * zarf * s).toFloat()
        }
    }

    private fun piyano(out: FloatArray, sr: Int, bas: Double, midi: Int, g: Double) {
        val f0 = 440.0 * 2.0.pow((midi - 69) / 12.0)
        val a = (bas * sr).toInt(); val b = min(out.size, a + (1.5 * sr).toInt())
        for (n in a until b) {
            val tt = (n - a).toDouble() / sr
            var s = 0.0
            for (h in 1..8) s += exp(-tt * (2.0 + h)) / h * sin(2 * PI * f0 * h * tt)
            out[n] += (0.08 * g * s).toFloat()
        }
    }

    private fun normalize(x: FloatArray, tepe: Float) { val m = x.maxOf { abs(it) }; if (m > 0) for (i in x.indices) x[i] *= tepe / m }

    /** Bant (2. derece yüksek geçiren + 4. derece alçak geçiren, frekans alanında) + tanh doyma. */
    fun hoparlor(x: FloatArray, sr: Int, hp: Double, lp: Double, doyma: Double): FloatArray {
        val n = Fft.kuvvet2(x.size); val f = Fft(n)
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (i in x.indices) re[i] = x[i].toDouble()
        f.transform(re, im)
        for (k in 0 until n) {
            val fr = (if (k <= n / 2) k else n - k).toDouble() * sr / n + 1e-3
            val h = (fr / hp).pow(2) / sqrt(1 + (fr / hp).pow(4)) / sqrt(1 + (fr / lp).pow(8))
            re[k] *= h; im[k] *= h
        }
        f.transform(re, im, ters = true)
        val y = FloatArray(x.size) { re[it].toFloat() }
        val m = y.maxOf { abs(it) }.takeIf { it > 0 } ?: 1f
        return if (doyma <= 0) FloatArray(y.size) { y[it] / m } else FloatArray(y.size) { (tanh(doyma * y[it] / m) / tanh(doyma)).toFloat() }
    }

    /** Oda tepkisi: [gecikme] sn doğrudan yol + üstel sönümlü gürültü kuyruğu (rt60), doğrudan/yankı oranı [drrDb]. */
    fun oda(sr: Int, rt60: Double, r: Random, gecikme: Double, drrDb: Double): FloatArray {
        val L = (min(1.5 * rt60, 1.5) * sr).toInt() + (gecikme * sr).toInt()
        val h = DoubleArray(L)
        val d0 = (gecikme * sr).toInt()
        var ek = 0.0
        for (n in d0 + (0.002 * sr).toInt() until L) { val tt = (n - d0).toDouble() / sr; h[n] = gauss(r) * exp(-6.9 * tt / rt60); ek += h[n] * h[n] }
        val dog = sqrt(ek * 10.0.pow(drrDb / 10))
        h[d0] += dog
        val top = sqrt(h.sumOf { it * it })
        return FloatArray(L) { (h[it] / top).toFloat() }
    }

    /** Örtüşerek topla FFT evrişimi, ilk [N] örnek. */
    fun evris(x: FloatArray, h: FloatArray, N: Int): FloatArray {
        val blok = Fft.kuvvet2(h.size); val n = 2 * blok; val f = Fft(n)
        val hr = DoubleArray(n); val hi = DoubleArray(n)
        for (i in h.indices) hr[i] = h[i].toDouble()
        f.transform(hr, hi)
        val y = DoubleArray(N + n)
        val re = DoubleArray(n); val im = DoubleArray(n)
        var s = 0
        while (s < min(x.size, N)) {
            for (i in 0 until n) { re[i] = if (i < blok && s + i < x.size) x[s + i].toDouble() else 0.0; im[i] = 0.0 }
            f.transform(re, im)
            for (k in 0 until n) { val a = re[k] * hr[k] - im[k] * hi[k]; val b = re[k] * hi[k] + im[k] * hr[k]; re[k] = a; im[k] = b }
            f.transform(re, im, ters = true)
            for (i in 0 until n) y[s + i] += re[i]
            s += blok
        }
        return FloatArray(N) { y[it].toFloat() }
    }

    /** Sesli (tepe −40 dB üstü 20 ms pencereler) ortalama güç. */
    fun aktifGuc(x: FloatArray): Double {
        val w = 320; var top = 0.0; var c = 0
        val g = DoubleArray(x.size / w) { i -> var s = 0.0; for (j in i * w until (i + 1) * w) s += x[j].toDouble() * x[j]; s / w }
        val m = g.maxOrNull() ?: return 0.0
        for (v in g) if (v > m * 1e-4) { top += v; c++ }
        return if (c == 0) 0.0 else top / c
    }

    fun guc(x: FloatArray, a: Int = 0, b: Int = x.size): Double { var s = 0.0; for (i in a until b) s += x[i].toDouble() * x[i]; return s / max(1, b - a) }

    /** ERLE (dB): sızıntı gücü / çıktı gücü ([a, b) örnek aralığı; korist susarken). */
    fun erle(sizinti: FloatArray, cikti: FloatArray, a: Int = 0, b: Int = sizinti.size): Double = 10 * log10(guc(sizinti, a, b) / max(1e-20, guc(cikti, a, b)))

    /** Ölçek değişmez SDR (dB): [tahmin] ↔ [hedef]. */
    fun sdr(hedef: FloatArray, tahmin: FloatArray): Double {
        var st = 0.0; var ss = 0.0
        for (i in hedef.indices) { st += hedef[i].toDouble() * tahmin[i]; ss += hedef[i].toDouble() * hedef[i] }
        val a = st / max(ss, 1e-20)
        var sig = 0.0; var hata = 0.0
        for (i in hedef.indices) { val p = a * hedef[i]; sig += p * p; val e = tahmin[i] - p; hata += e * e }
        return 10 * log10(sig / max(hata, 1e-20))
    }
}
