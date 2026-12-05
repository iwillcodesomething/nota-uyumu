/* Copyright (C) 2003-2008 Jean-Marc Valin

   File: mdf.c (SpeexDSP 1.2) — Kotlin portu (Nota Uyumu, 2026): kayan nokta yolu, tek mikrofon/tek hoparlör, TWO_PATH.
   Echo canceller based on the MDF algorithm (see below)

   Redistribution and use in source and binary forms, with or without
   modification, are permitted provided that the following conditions are
   met:

   1. Redistributions of source code must retain the above copyright notice,
   this list of conditions and the following disclaimer.

   2. Redistributions in binary form must reproduce the above copyright
   notice, this list of conditions and the following disclaimer in the
   documentation and/or other materials provided with the distribution.

   3. The name of the author may not be used to endorse or promote products
   derived from this software without specific prior written permission.

   THIS SOFTWARE IS PROVIDED BY THE AUTHOR ``AS IS'' AND ANY EXPRESS OR
   IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES
   OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
   DISCLAIMED. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR ANY DIRECT,
   INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
   (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
   SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION)
   HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT,
   STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN
   ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
   POSSIBILITY OF SUCH DAMAGE.

   The echo canceller is based on the MDF algorithm described in:
   J. S. Soo, K. K. Pang Multidelay block frequency adaptive filter,
   IEEE Trans. Acoust. Speech Signal Process., Vol. ASSP-38, No. 2, February 1990.
   We use the Alternatively Updated MDF (AUMDF) variant. Robustness to double-talk is achieved using a variable
   learning rate as described in: Valin, J.-M., On Adjusting the Learning Rate in Frequency Domain Echo
   Cancellation With Double-Talk. IEEE Trans. ASLP, 2007.
*/
package com.notauyumu.core.kontrol.sizinti

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/**
 * SpeexDSP `mdf.c` yankı gidericisinin (AUMDF + iki yollu süzgeç + değişken öğrenme hızı) Kotlin portu (K-076 m.3(b);
 * `docs/olcumler/v5-sizinti-b-onkayit.md`). Örnekler 16 bit ölçeğinde (±32768) verilir; eşikler C ile aynı mutlak ölçektedir.
 * [kare] 2'nin kuvveti olmalı (ortak `Fft` radix-2). C kaynağındaki gibi tek iş parçacığı, durumlu.
 */
class SpeexMdf(val kare: Int, suzgecUzunlugu: Int, ornekleme: Int) {
    init { require(kare >= 8 && kare and (kare - 1) == 0) { "kare 2'nin kuvveti olmalı: $kare" } }
    private val N = 2 * kare
    private val M = (suzgecUzunlugu + kare - 1) / kare
    private val fft = PaketliFft(N)
    private val specAverage = kare.toDouble() / ornekleme
    private val beta0 = 2.0 * kare / ornekleme
    private val betaMax = 0.5 * kare / ornekleme
    private val notchRadius = if (ornekleme < 12000) 0.9 else if (ornekleme < 24000) 0.982 else 0.992
    private val preemph = 0.9

    private var cancelCount = 0
    private var adapted = false
    private var saturated = 0
    private var screwedUp = 0
    private var sumAdapt = 0.0
    private var leakEstimate = 0.0
    private val e = DoubleArray(N); private val x = DoubleArray(N); private val input = DoubleArray(kare)
    private val y = DoubleArray(N); private val lastY = DoubleArray(N)
    private val Yf = DoubleArray(kare + 1); private val Rf = DoubleArray(kare + 1); private val Xf = DoubleArray(kare + 1)
    private val Yh = DoubleArray(kare + 1); private val Eh = DoubleArray(kare + 1)
    private val X = DoubleArray((M + 1) * N); private val Y = DoubleArray(N); private val E = DoubleArray(N)
    private val W = DoubleArray(M * N); private val foreground = DoubleArray(M * N)
    private var Davg1 = 0.0; private var Davg2 = 0.0; private var Dvar1 = 0.0; private var Dvar2 = 0.0
    private val PHI = DoubleArray(N)
    private val power = DoubleArray(kare + 1); private val power1 = DoubleArray(kare + 1) { 1.0 }
    private val window = DoubleArray(N) { 0.5 - 0.5 * cos(2 * PI * it / N) }
    private val prop = DoubleArray(M)
    private val wtmp = DoubleArray(N)
    private var Pey = 1.0; private var Pyy = 1.0
    private var memX = 0.0; private var memD = 0.0; private var memE = 0.0
    private val notchMem = DoubleArray(2)

    init { baslangicProp() }

    private fun baslangicProp() {
        val decay = exp(-2.4 / M)
        prop[0] = 0.7
        var sum = prop[0]
        for (i in 1 until M) { prop[i] = prop[i - 1] * decay; sum += prop[i] }
        for (i in M - 1 downTo 0) prop[i] = 0.8 * prop[i] / sum
    }

    /** C `speex_echo_state_reset`. */
    fun sifirla() {
        cancelCount = 0; screwedUp = 0
        W.fill(0.0); foreground.fill(0.0); X.fill(0.0)
        power.fill(0.0); power1.fill(1.0); Eh.fill(0.0); Yh.fill(0.0)
        for (i in 0 until kare) lastY[i] = 0.0
        E.fill(0.0); x.fill(0.0); notchMem.fill(0.0)
        memD = 0.0; memE = 0.0; memX = 0.0
        saturated = 0; adapted = false; sumAdapt = 0.0; Pey = 1.0; Pyy = 1.0
        Davg1 = 0.0; Davg2 = 0.0; Dvar1 = 0.0; Dvar2 = 0.0
    }

    private fun ic(a: DoubleArray, ao: Int, b: DoubleArray, bo: Int, n: Int): Double {
        var s = 0.0
        for (i in 0 until n) s += a[ao + i] * b[bo + i]
        return s
    }

    private fun gucBirikim(Xs: DoubleArray, o: Int, ps: DoubleArray) {
        ps[0] += Xs[o] * Xs[o]
        var j = 1; var i = 1
        while (i < N - 1) { ps[j] += Xs[o + i] * Xs[o + i] + Xs[o + i + 1] * Xs[o + i + 1]; i += 2; j++ }
        ps[j] += Xs[o + i] * Xs[o + i]
    }

    /** acc = Σ_j X_j · Y_j (paketli karmaşık çarpım), j = 0..M−1. */
    private fun spektralCarpBirikim(Xs: DoubleArray, Ys: DoubleArray, acc: DoubleArray) {
        acc.fill(0.0)
        for (j in 0 until M) {
            val xo = j * N; val yo = j * N
            acc[0] += Xs[xo] * Ys[yo]
            var i = 1
            while (i < N - 1) {
                acc[i] += Xs[xo + i] * Ys[yo + i] - Xs[xo + i + 1] * Ys[yo + i + 1]
                acc[i + 1] += Xs[xo + i + 1] * Ys[yo + i] + Xs[xo + i] * Ys[yo + i + 1]
                i += 2
            }
            acc[i] += Xs[xo + i] * Ys[yo + i]
        }
    }

    private fun agirlikliEslenikCarp(p: Double, Xs: DoubleArray, xo: Int, Ys: DoubleArray, prod: DoubleArray) {
        prod[0] = p * power1[0] * Xs[xo] * Ys[0]
        var i = 1; var j = 1
        while (i < N - 1) {
            val w = p * power1[j]
            prod[i] = w * (Xs[xo + i] * Ys[i] + Xs[xo + i + 1] * Ys[i + 1])
            prod[i + 1] = w * (-Xs[xo + i + 1] * Ys[i] + Xs[xo + i] * Ys[i + 1])
            i += 2; j++
        }
        prod[i] = p * power1[j] * Xs[xo + i] * Ys[i]
    }

    private fun propAyarla() {
        var maxSum = 1.0; var propSum = 1.0
        for (i in 0 until M) {
            var t = 1.0
            for (j in 0 until N) { val w = W[i * N + j]; t += w * w }
            prop[i] = sqrt(t)
            if (prop[i] > maxSum) maxSum = prop[i]
        }
        for (i in 0 until M) { prop[i] += 0.1 * maxSum; propSum += prop[i] }
        for (i in 0 until M) prop[i] = 0.99 * prop[i] / propSum
    }

    /** Bir kare: [mik] (yakın uç, mikrofon) ve [ref] (uzak uç, hoparlöre giden) → [cik]. Hepsi 16 bit ölçeğinde. */
    fun isle(mik: DoubleArray, mo: Int, ref: DoubleArray, ro: Int, cik: DoubleArray, co: Int) {
        val fs = kare
        cancelCount++
        val ss = 0.35 / M
        val ss1 = 1 - ss
        // DC çentiği + ön vurgu
        val den2 = notchRadius * notchRadius + 0.7 * (1 - notchRadius) * (1 - notchRadius)
        for (i in 0 until fs) {
            val vin = mik[mo + i]
            val vout = notchMem[0] + vin
            notchMem[0] = notchMem[1] + 2 * (-vin + notchRadius * vout)
            notchMem[1] = vin - den2 * vout
            input[i] = notchRadius * vout
        }
        for (i in 0 until fs) {
            val t = input[i] - preemph * memD
            memD = input[i]
            input[i] = t
        }
        for (i in 0 until fs) {
            x[i] = x[i + fs]
            x[i + fs] = ref[ro + i] - preemph * memX
            memX = ref[ro + i]
        }
        for (j in M - 1 downTo 0) X.copyInto(X, (j + 1) * N, j * N, j * N + N)
        fft.ileri(x, 0, X, 0)
        var Sxx = ic(x, fs, x, fs, fs)
        gucBirikim(X, 0, Xf)

        // ön plan süzgeci
        spektralCarpBirikim(X, foreground, Y)
        fft.geri(Y, 0, e, 0)
        for (i in 0 until fs) e[i] = input[i] - e[i + fs]
        val Sff = ic(e, 0, e, 0, fs)

        if (adapted) propAyarla()
        if (saturated == 0) {
            for (j in M - 1 downTo 0) {
                agirlikliEslenikCarp(prop[j], X, (j + 1) * N, E, PHI)
                val o = j * N
                for (i in 0 until N) W[o + i] += PHI[i]
            }
        } else saturated--

        // AUMDF dairesel evrişim düzeltmesi
        for (j in 0 until M) {
            if (j == 0 || (M > 1 && cancelCount % (M - 1) == j - 1)) {
                fft.geri(W, j * N, wtmp, 0)
                for (i in fs until N) wtmp[i] = 0.0
                fft.ileri(wtmp, 0, W, j * N)
            }
        }

        for (i in 0..fs) { Rf[i] = 0.0; Yf[i] = 0.0; Xf[i] = 0.0 }
        // arka plan süzgeci
        spektralCarpBirikim(X, W, Y)
        fft.geri(Y, 0, y, 0)
        for (i in 0 until fs) e[i] = e[i + fs] - y[i + fs]
        val Dbf = 10 + ic(e, 0, e, 0, fs)
        for (i in 0 until fs) e[i] = input[i] - y[i + fs]
        var See = ic(e, 0, e, 0, fs)

        Davg1 = 0.6 * Davg1 + 0.4 * (Sff - See)
        Davg2 = 0.85 * Davg2 + 0.15 * (Sff - See)
        Dvar1 = 0.36 * Dvar1 + (0.4 * Sff) * (0.4 * Dbf)
        Dvar2 = 0.7225 * Dvar2 + (0.15 * Sff) * (0.15 * Dbf)
        var guncelle = false
        if ((Sff - See) * abs(Sff - See) > Sff * Dbf) guncelle = true
        else if (Davg1 * abs(Davg1) > 0.5 * Dvar1) guncelle = true
        else if (Davg2 * abs(Davg2) > 0.25 * Dvar2) guncelle = true
        if (guncelle) {
            Davg1 = 0.0; Davg2 = 0.0; Dvar1 = 0.0; Dvar2 = 0.0
            W.copyInto(foreground)
            for (i in 0 until fs) e[i + fs] = window[i + fs] * e[i + fs] + window[i] * y[i + fs]
        } else {
            var geriAl = false
            if (-(Sff - See) * abs(Sff - See) > 4.0 * (Sff * Dbf)) geriAl = true
            if (-Davg1 * abs(Davg1) > 4.0 * Dvar1) geriAl = true
            if (-Davg2 * abs(Davg2) > 4.0 * Dvar2) geriAl = true
            if (geriAl) {
                foreground.copyInto(W)
                for (i in 0 until fs) y[i + fs] = e[i + fs]
                for (i in 0 until fs) e[i] = input[i] - y[i + fs]
                See = Sff
                Davg1 = 0.0; Davg2 = 0.0; Dvar1 = 0.0; Dvar2 = 0.0
            }
        }

        for (i in 0 until fs) {
            var t = input[i] - e[i + fs]
            t += preemph * memE
            if (mik[mo + i] <= -32000 || mik[mo + i] >= 32000) { if (saturated == 0) saturated = 1 }
            cik[co + i] = t
            memE = t
        }
        for (i in 0 until fs) { e[i + fs] = e[i]; e[i] = 0.0 }
        val Sey = ic(e, fs, y, fs, fs)
        val Syy = ic(y, fs, y, fs, fs)
        val Sdd = ic(input, 0, input, 0, fs)
        fft.ileri(e, 0, E, 0)
        for (i in 0 until fs) y[i] = 0.0
        fft.ileri(y, 0, Y, 0)
        gucBirikim(E, 0, Rf)
        gucBirikim(Y, 0, Yf)

        if (!(Syy >= 0 && Sxx >= 0 && See >= 0) || !(Sff < N * 1e9 && Syy < N * 1e9 && Sxx < N * 1e9)) {
            screwedUp += 50
            for (i in 0 until fs) cik[co + i] = 0.0
        } else if (Sff > Sdd + N * 10000.0) {
            screwedUp++
        } else screwedUp = 0
        if (screwedUp >= 50) { sifirla(); return }

        See = max(See, N * 100.0)
        Sxx += ic(x, fs, x, fs, fs)
        gucBirikim(X, 0, Xf)
        for (j in 0..fs) power[j] = ss1 * power[j] + 1 + ss * Xf[j]

        var pey = 1.0; var pyy = 1.0
        for (j in fs downTo 0) {
            val eh = Rf[j] - Eh[j]
            val yh = Yf[j] - Yh[j]
            pey += eh * yh
            pyy += yh * yh
            Eh[j] = (1 - specAverage) * Eh[j] + specAverage * Rf[j]
            Yh[j] = (1 - specAverage) * Yh[j] + specAverage * Yf[j]
        }
        pyy = sqrt(pyy)
        pey /= pyy

        var t32 = beta0 * Syy
        if (t32 > betaMax * See) t32 = betaMax * See
        val alpha = t32 / See
        val alpha1 = 1 - alpha
        Pey = alpha1 * Pey + alpha * pey
        Pyy = alpha1 * Pyy + alpha * pyy
        if (Pyy < 1.0) Pyy = 1.0
        if (Pey < MIN_LEAK * Pyy) Pey = MIN_LEAK * Pyy
        if (Pey > Pyy) Pey = Pyy
        // C kayan nokta yolu: FLOAT_SHL/SHL16 etkisiz, "> 16383" denetimi tutmaz → sızıntı kestirimi Pey/Pyy
        leakEstimate = Pey / Pyy

        var RER = (0.0001 * Sxx + 3.0 * leakEstimate * Syy) / See
        if (RER < Sey * Sey / (1 + See * Syy)) RER = Sey * Sey / (1 + See * Syy)
        if (RER > 0.5) RER = 0.5

        if (!adapted && sumAdapt > M && leakEstimate * Syy > 0.03 * Syy) adapted = true

        if (adapted) {
            for (i in 0..fs) {
                var r = leakEstimate * Yf[i]
                val ee = Rf[i] + 1
                if (r > 0.5 * ee) r = 0.5 * ee
                r = 0.7 * r + 0.3 * (RER * ee)
                power1[i] = r / (ee * (power[i] + 10))
            }
        } else {
            var adaptRate = 0.0
            if (Sxx > N * 1000.0) {
                var t = 0.25 * Sxx
                if (t > 0.25 * See) t = 0.25 * See
                adaptRate = t / See
            }
            for (i in 0..fs) power1[i] = adaptRate / (power[i] + 10)
            sumAdapt += adaptRate
        }

        for (i in 0 until fs) lastY[i] = lastY[fs + i]
        if (adapted) for (i in 0 until fs) lastY[fs + i] = mik[mo + i] - cik[co + i]
    }

    /** Kalan yankı güç spektrumu (C `speex_echo_get_residual`; kalan yankı bastırıcı için), uzunluk kare+1. */
    fun kalanYanki(out: DoubleArray) {
        for (i in 0 until N) y[i] = window[i] * lastY[i]
        fft.ileri(y, 0, Y, 0)
        out[0] = Y[0] * Y[0]
        var i = 1; var j = 1
        while (i < N - 1) { out[j] = Y[i] * Y[i] + Y[i + 1] * Y[i + 1]; i += 2; j++ }
        out[j] = Y[i] * Y[i]
        val leak2 = if (leakEstimate > 0.5) 1.0 else 2 * leakEstimate
        for (k in 0..kare) out[k] *= leak2
    }

    private companion object {
        const val MIN_LEAK = 0.005
    }
}

/** smallft (FFTPACK) paketli gerçek FFT düzeni: [Re0, Re1, Im1, …, Re(n/2)]; ileri 1/n ölçekli, geri ölçeksiz (C ile aynı). */
internal class PaketliFft(val n: Int) {
    private val fft = Fft(n)
    private val re = DoubleArray(n); private val im = DoubleArray(n)

    fun ileri(giris: DoubleArray, go: Int, cikis: DoubleArray, co: Int) {
        for (i in 0 until n) { re[i] = giris[go + i]; im[i] = 0.0 }
        fft.transform(re, im)
        val s = 1.0 / n
        cikis[co] = re[0] * s
        for (k in 1 until n / 2) { cikis[co + 2 * k - 1] = re[k] * s; cikis[co + 2 * k] = im[k] * s }
        cikis[co + n - 1] = re[n / 2] * s
    }

    fun geri(giris: DoubleArray, go: Int, cikis: DoubleArray, co: Int) {
        re[0] = giris[go]; im[0] = 0.0
        for (k in 1 until n / 2) {
            re[k] = giris[go + 2 * k - 1]; im[k] = giris[go + 2 * k]
            re[n - k] = re[k]; im[n - k] = -im[k]
        }
        re[n / 2] = giris[go + n - 1]; im[n / 2] = 0.0
        fft.transform(re, im, ters = true)
        for (i in 0 until n) cikis[co + i] = re[i] * n
    }
}
