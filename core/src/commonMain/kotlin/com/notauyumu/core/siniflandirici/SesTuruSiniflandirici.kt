package com.notauyumu.core.siniflandirici

import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.dsp.YenidenOrnekleyici
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * EK3 X2 (K-043, K-045): ses türü sınıflandırıcısı. EfficientAT mn04_as (MIT) ile kaydın 1 sn'lik pencerelerinde 527
 * AudioSet logiti, üstünde lojistik kapı puanı ([LojistikKapi]). Saf Kotlin, ağ çağrısı yok (R-1); Android ve web aynı kod.
 * Ölçüm prototipinin (jvmTest `SiniflandiriciKapi`, ONNX Runtime) ürün aktarımı; sayılar aynı (altın test ≤ 1e-3).
 *
 * Akış: kayıt 32 kHz'e yeniden örneklenir ([YenidenOrnekleyici]); EfficientAT log-mel (preemphasis 0,97; STFT 1024, Hann
 * 800 ortalı, adım 320 = 10 ms, yansıtmalı dolgu; kaldi mel 128 bant 0–15 kHz; log(x + 1e-5); (x + 4,5) / 5); pencere j
 * mel kareleri [25j, 25j + 100) (1 sn, 0,25 sn adım; kayıt 1 sn'den kısaysa tek, kısa pencere). Pencere sayısı
 * max(1, 1 + ⌊(T − 100) / 25⌋), T = 1 + (n32 − 1) / 320 kare.
 *
 * Karar kuralı (kare/nota düzeyinde puanın nasıl kullanılacağı) bu sınıfta değildir; burada yalnız pencere puanları ve
 * pencere merkez zamanları verilir ([pencerePuanlari]).
 *
 * @param agirlik `scripts/mn04_disa_aktar.py` çıktısı (`mn04.bin`, ≈3,9 MB) baytları. Kurucu ayrıştırır (bir kez kurulup
 *   saklanmalı); nesne durumsuzdur ve iş parçacıkları arasında paylaşılabilir.
 */
class SesTuruSiniflandirici(agirlik: ByteArray) {
    private val ag = Mn04Ag(agirlik)

    /** Pencere başına [SINIF] logit. [ses] tek kanal, [sr] Hz; 32 kHz değilse yeniden örneklenir. */
    fun logitler(ses: FloatArray, sr: Int): Array<FloatArray> = logitlerMelden(logMel(ornekle32(ses, sr)))

    /**
     * Kayıt için pencere puanları ve merkez zamanları; puan < [LojistikKapi.esik] ise pencere yabancı sayılır.
     * Kayıt log-mel için çok kısaysa (32 kHz'de ≤ 513 örnek, ≈16 ms) boş sonuç.
     */
    fun pencerePuanlari(ses: FloatArray, sr: Int, kapi: LojistikKapi = LojistikKapi.VARSAYILAN): PencerePuanlari {
        val a = ornekle32(ses, sr)
        if (a.size <= 513) return PencerePuanlari(DoubleArray(0), DoubleArray(0), kapi.esik)
        val lm = logMel(a)
        val g = min(PENCERE, lm[0].size)
        val l = logitlerMelden(lm)
        return PencerePuanlari(DoubleArray(l.size) { pencereMerkeziSn(it, g) }, DoubleArray(l.size) { kapi.puan(l[it]) }, kapi.esik)
    }

    private fun ornekle32(ses: FloatArray, sr: Int) = if (sr == SR) ses else YenidenOrnekleyici.donustur(ses, sr, SR)

    /** log-mel [128][T] → pencere başına [SINIF] logit. */
    fun logitlerMelden(lm: Array<FloatArray>): Array<FloatArray> {
        val t = lm[0].size
        val n = pencereSayisi(t)
        val g = min(PENCERE, t)
        val buf = FloatArray(MEL * g)
        return Array(n) { j ->
            val bas = j * ADIM
            for (m in 0 until MEL) lm[m].copyInto(buf, m * g, bas, bas + g)
            ag.ileri(buf, g)
        }
    }

    /** Tek giriş: [mel] kanal-önce [128][t] düz dizi → [SINIF] logit (altın test için). */
    fun logitPencere(mel: FloatArray, t: Int): FloatArray = ag.ileri(mel, t)

    companion object {
        const val SR = 32000
        const val MEL = 128
        const val SINIF = 527
        /** Pencere boyu ve adımı (mel karesi; kare 10 ms). */
        const val PENCERE = 100
        const val ADIM = 25
        const val PENCERE_SN = PENCERE * 0.01
        const val ADIM_SN = ADIM * 0.01

        /** T mel karesi için pencere sayısı. */
        fun pencereSayisi(t: Int): Int = if (t <= PENCERE) 1 else 1 + (t - PENCERE) / ADIM

        /**
         * Pencere j'nin merkezi (kayıt saniyesi): j·0,25 + 0,5 (ölçüm prototipiyle aynı eşleme; mel karesi f'nin
         * merkezi f·10 ms). Kayıt 1 sn'den kısaysa tek
         * pencerenin merkezi [kare]·0,005 sn.
         */
        fun pencereMerkeziSn(j: Int, kare: Int = PENCERE): Double = j * ADIM_SN + kare * 0.01 / 2

        private val hann: DoubleArray = DoubleArray(1024).also { for (i in 0 until 800) it[112 + i] = 0.5 - 0.5 * cos(2 * PI * i / 799) }

        /** kaldi get_mel_banks (vtln yok) + sağa bir sıfır sütun: [128][513]; her bandın sıfır olmayan aralığı ayrıca. */
        private val melBant: Array<DoubleArray> by lazy {
            fun mel(f: Double) = 1127.0 * ln(1 + f / 700.0)
            val nb = 512; val gen = SR / 1024.0
            val mlo = mel(0.0); val mhi = mel(15000.0); val d = (mhi - mlo) / (MEL + 1)
            Array(MEL) { i ->
                val sol = mlo + i * d; val mer = mlo + (i + 1) * d; val sag = mlo + (i + 2) * d
                DoubleArray(nb + 1) { k ->
                    if (k == nb) 0.0 else { val m = mel(gen * k); max(0.0, min((m - sol) / (mer - sol), (sag - m) / (sag - mer))) }
                }
            }
        }
        private val melAralik: Array<IntArray> by lazy {
            Array(MEL) { m -> val r = melBant[m]; val a = r.indexOfFirst { it != 0.0 }; val b = r.indexOfLast { it != 0.0 }; intArrayOf(max(a, 0), b) }
        }

        /** 32 kHz ses → log-mel [128][T] (T = 1 + (n − 1) / 320). */
        fun logMel(a: FloatArray): Array<FloatArray> {
            val l = a.size - 1
            require(l > 512) { "log-mel için ses çok kısa: ${a.size}" }
            val x = DoubleArray(l) { a[it + 1].toDouble() - 0.97 * a[it].toDouble() }
            fun yansit(i: Int): Double { // np.pad(mode='reflect'), 512 örnek
                var j = i - 512
                if (j < 0) j = -j
                if (j >= l) j = 2 * (l - 1) - j
                return x[j]
            }
            val nf = 1 + l / 320
            val out = Array(MEL) { FloatArray(nf) }
            val fft = Fft(1024)
            val re = DoubleArray(1024); val im = DoubleArray(1024); val p = DoubleArray(513)
            val mb = melBant; val ar = melAralik
            for (f in 0 until nf) {
                val bas = f * 320
                for (i in 0 until 1024) { re[i] = if (hann[i] == 0.0) 0.0 else yansit(bas + i) * hann[i]; im[i] = 0.0 }
                fft.transform(re, im)
                for (k in 0..512) p[k] = re[k] * re[k] + im[k] * im[k]
                for (m in 0 until MEL) {
                    val r = mb[m]; var s = 0.0
                    for (k in ar[m][0]..ar[m][1]) s += r[k] * p[k]
                    out[m][f] = ((ln(s + 1e-5) + 4.5) / 5.0).toFloat()
                }
            }
            return out
        }
    }
}

/** Kayıt boyunca pencere puanları: [merkezSn] (kayıt saniyesi) ile [puan] aynı sırada; puan < [esik] ise yabancı. */
class PencerePuanlari(val merkezSn: DoubleArray, val puan: DoubleArray, val esik: Double) {
    val sayi: Int get() = puan.size
    fun yabanci(j: Int): Boolean = puan[j] < esik
}

/**
 * Lojistik kapı: puan = sabit + Σ ağırlık·logit (527 AudioSet logiti); puan < [esik] ise pencere yabancı (konuşma, TV,
 * bağırma; K-045). Ürün ağırlıkları [VARSAYILAN] (`KapiLojistikAgirlik`, `scripts/mn04_disa_aktar.py` kapi-lojistik.json'dan
 * üretir; eğitimi `scripts/x2_kapi_egit.py`, yalnız dev kümesi).
 */
class LojistikKapi(val agirlik: DoubleArray, val sabit: Double, val esik: Double) {
    init { require(agirlik.size == SesTuruSiniflandirici.SINIF) { "lojistik kapı: ${SesTuruSiniflandirici.SINIF} ağırlık bekleniyor, ${agirlik.size}" } }

    fun puan(logit: FloatArray): Double { var s = sabit; for (k in agirlik.indices) s += agirlik[k] * logit[k]; return s }

    companion object {
        val VARSAYILAN: LojistikKapi by lazy { LojistikKapi(KapiLojistikAgirlik.AGIRLIK, KapiLojistikAgirlik.SABIT, KapiLojistikAgirlik.ESIK) }
    }
}
