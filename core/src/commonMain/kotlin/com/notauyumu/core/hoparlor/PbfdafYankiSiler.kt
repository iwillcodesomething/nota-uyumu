package com.notauyumu.core.hoparlor

import com.notauyumu.core.Pitch
import com.notauyumu.core.dsp.Fft
import kotlin.math.abs
import kotlin.math.log2

/**
 * Doğrusal yankı silici (docs/GOREV-2-EK.md §2.4): bölümlenmiş blok frekans-alanı uyarlamalı filtre (PBFDAF,
 * örtüşmeli-kaydet, normalize LMS). Referans hoparlöre giden örneklerin kendisidir; kalibrasyondan bilinen gecikme
 * kadar ([onGecikme]) geciktirilerek filtrenin kapsadığı süre yankı kuyruğuna ayrılır.
 *
 * Çift konuşma (korist sürekli söyler): filtre önce kalibrasyon sweep'iyle eğitilir ([egit]). Söyleme sırasında
 * yalnız koristin o anki hedef harmoniklerinden uzak bantlarda ve yavaş uyarlanır ([hedefler]); çıktı enerjisi
 * mikrofonu aşarsa (ayrışma) son iyi katsayılara dönülür.
 */
class PbfdafYankiSiler(
    private val sr: Int,
    private val onGecikme: Int,
    kuyrukSn: Double = 0.3,
    private val blok: Int = 256,
    private val muEgitim: Double = 0.5,
    private val muSoyleme: Double = 0.05,
) : YankiSiler {
    private val n = 2 * blok
    private val nb = blok + 1
    private val parca = maxOf(1, ((kuyrukSn * sr) / blok).toInt())
    private val fft = Fft(n)
    // Katsayılar ve referans blok spektrumları (parça × bin)
    private val wRe = Array(parca) { DoubleArray(nb) }; private val wIm = Array(parca) { DoubleArray(nb) }
    private val iyiRe = Array(parca) { DoubleArray(nb) }; private val iyiIm = Array(parca) { DoubleArray(nb) }
    private val xRe = Array(parca) { DoubleArray(nb) }; private val xIm = Array(parca) { DoubleArray(nb) }
    private var xBas = 0
    private val guc = DoubleArray(nb) { 1e-6 }
    private val refGecmis = FloatArray(onGecikme + n + blok)
    private var refYaz = 0L
    private val oncekiRefBlok = DoubleArray(blok)
    private val mikTampon = FloatArray(blok); private val refTampon = FloatArray(blok); private var dolu = 0
    private val cikisKuyruk = ArrayDeque<Float>()
    private val re = DoubleArray(n); private val im = DoubleArray(n)
    private var mu = muSoyleme
    private val maske = DoubleArray(nb) { 1.0 }

    /** O anki hedef notalar (söylenen partinin): bu notaların harmonik bantlarında uyarlama yapılmaz. */
    var hedefler: IntArray = IntArray(0)
        set(v) { if (!v.contentEquals(field)) { field = v; maskeGuncelle() } }

    override fun hedefleriAyarla(hedefler: IntArray) { this.hedefler = hedefler }

    private fun maskeGuncelle() {
        for (k in 0 until nb) maske[k] = 1.0
        for (h in hedefler) {
            val f0 = Pitch.midiToFreq(h.toDouble())
            var m = 1
            while (m * f0 < sr / 2.0) {
                for (k in 1 until nb) {
                    val fr = k.toDouble() * sr / n
                    if (abs(1200 * log2(fr / (m * f0))) < 150) maske[k] = 0.0
                }
                m++
            }
        }
    }

    /** Kalibrasyon sweep'i ve onun mikrofon kaydıyla ön eğitim (hızlı uyarlama, korist susarken). */
    fun egit(ref: FloatArray, mik: FloatArray) {
        mu = muEgitim; val h = hedefler; hedefler = IntArray(0)
        var i = 0
        while (i + blok <= minOf(ref.size, mik.size)) { isle(mik.copyOfRange(i, i + blok), ref.copyOfRange(i, i + blok)); i += blok }
        mu = muSoyleme; hedefler = h
        cikisKuyruk.clear()
        kaydetIyi()
    }

    private fun kaydetIyi() { for (p in 0 until parca) { wRe[p].copyInto(iyiRe[p]); wIm[p].copyInto(iyiIm[p]) } }
    private fun donIyi() { for (p in 0 until parca) { iyiRe[p].copyInto(wRe[p]); iyiIm[p].copyInto(wIm[p]) } }

    /**
     * Akış: girdi blokları istenen uzunlukta olabilir; çıktı aynı uzunluktadır. İç blok [blok] örnektir; ilk
     * blok dolana kadar çıktı mikrofonun kendisidir (gecikme yaratmamak için tampon ilk blok kadar önden doldurulur).
     */
    override fun isle(mik: FloatArray, ref: FloatArray): FloatArray {
        val out = FloatArray(mik.size)
        for (i in mik.indices) {
            refGecmis[(refYaz % refGecmis.size).toInt()] = ref[i]; refYaz++
            val j = refYaz - 1 - onGecikme
            refTampon[dolu] = if (j >= 0) refGecmis[(j % refGecmis.size).toInt()] else 0f
            mikTampon[dolu] = mik[i]
            dolu++
            if (dolu == blok) { blokIsle(); dolu = 0 }
            out[i] = cikisKuyruk.removeFirstOrNull() ?: mik[i]
        }
        return out
    }

    private fun blokIsle() {
        // Yeni referans bloğu: [önceki blok | bu blok] → FFT, parça halkasına yaz
        xBas = (xBas - 1 + parca) % parca
        for (k in 0 until blok) { re[k] = oncekiRefBlok[k]; re[blok + k] = refTampon[k].toDouble(); im[k] = 0.0; im[blok + k] = 0.0 }
        for (k in 0 until blok) oncekiRefBlok[k] = refTampon[k].toDouble()
        fft.transform(re, im)
        for (k in 0 until nb) { xRe[xBas][k] = re[k]; xIm[xBas][k] = im[k] }
        // Tahmin: Y = Σ W_p X_{p}
        val yRe = DoubleArray(nb); val yIm = DoubleArray(nb)
        for (p in 0 until parca) {
            val q = (xBas + p) % parca
            val wr = wRe[p]; val wi = wIm[p]; val xr = xRe[q]; val xi = xIm[q]
            for (k in 0 until nb) { yRe[k] += wr[k] * xr[k] - wi[k] * xi[k]; yIm[k] += wr[k] * xi[k] + wi[k] * xr[k] }
        }
        tamSpektrum(yRe, yIm); fft.transform(re, im, ters = true)
        val e = DoubleArray(blok)
        var eM = 0.0; var eE = 0.0
        for (k in 0 until blok) { val m = mikTampon[k].toDouble(); e[k] = m - re[blok + k]; eM += m * m; eE += e[k] * e[k] }
        // Ayrışma koruması: çıktı mikrofondan belirgin güçlüyse son iyi katsayılara dön, mikrofonu olduğu gibi ver
        if (eE > 2.0 * eM + 1e-12) {
            donIyi()
            for (k in 0 until blok) cikisKuyruk.addLast(mikTampon[k])
            return
        }
        for (k in 0 until blok) cikisKuyruk.addLast(e[k].toFloat())
        if (eE < eM) kaydetIyi()
        // Uyarlama: E = FFT([0 | e]), normalize adım, hedef bantları maskeli
        for (k in 0 until blok) { re[k] = 0.0; im[k] = 0.0; re[blok + k] = e[k]; im[blok + k] = 0.0 }
        fft.transform(re, im)
        val eRe = DoubleArray(nb) { re[it] }; val eIm = DoubleArray(nb) { im[it] }
        for (k in 0 until nb) {
            var s = 0.0
            for (p in 0 until parca) { val q = (xBas + p) % parca; s += xRe[q][k] * xRe[q][k] + xIm[q][k] * xIm[q][k] }
            guc[k] = 0.9 * guc[k] + 0.1 * s / parca
        }
        for (p in 0 until parca) {
            val q = (xBas + p) % parca
            val gRe = DoubleArray(nb); val gIm = DoubleArray(nb)
            for (k in 0 until nb) {
                val a = mu * maske[k] / (guc[k] * parca + 1e-9)
                // conj(X) · E
                gRe[k] = a * (xRe[q][k] * eRe[k] + xIm[q][k] * eIm[k])
                gIm[k] = a * (xRe[q][k] * eIm[k] - xIm[q][k] * eRe[k])
            }
            // Gradyan kısıtı (doğrusal evrişim): zaman alanında son yarıyı sıfırla
            tamSpektrum(gRe, gIm); fft.transform(re, im, ters = true)
            for (k in blok until n) { re[k] = 0.0; im[k] = 0.0 }
            fft.transform(re, im)
            for (k in 0 until nb) { wRe[p][k] += re[k]; wIm[p][k] += im[k] }
        }
    }

    /** Yarım spektrumdan (0..n/2) eşlenik simetrik tam spektrumu [re], [im]'e yazar. */
    private fun tamSpektrum(hr: DoubleArray, hi: DoubleArray) {
        for (k in 0 until nb) { re[k] = hr[k]; im[k] = hi[k] }
        for (k in nb until n) { re[k] = hr[n - k]; im[k] = -hi[n - k] }
    }
}
