package com.notauyumu.core.kulliyat

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.notauyumu.core.KareKapisi
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.dsp.YenidenOrnekleyici
import com.notauyumu.core.paket.Json
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * EK3 X2 (K-043 b–c) ÖLÇÜM PROTOTİPİ: EfficientAT mn04_as (MIT, `resources/siniflandirici/mn04.onnx`, ONNX Runtime) ses
 * türü sınıflandırıcısı + üstünde lojistik katman (`kapi-lojistik.json`, `scripts/x2_kapi_egit.py`, yalnız dev kümesiyle
 * eğitildi) ile hedefe bakmayan [KareKapisi]. Uygulamaya girmez; ölçüm iyileştirirse saf Kotlin'e aktarılır (K-041 gibi).
 *
 * Kaydın tamamı 32 kHz'e yeniden örneklenir ([YenidenOrnekleyici]), EfficientAT log-mel'i çıkarılır (preemphasis 0,97;
 * STFT 1024, Hann 800 ortalı, adım 320, yansıtmalı dolgu; kaldi mel 128 bant 0–15 kHz; log(x + 1e-5); (x + 4,5) / 5) ve
 * 1 sn'lik pencerelerde (0,25 sn adım; 100 mel karesi, 25 kare adım) 527 AudioSet logiti hesaplanır.
 * Pencere puanı = sabit + Σ ağırlık·logit; puan < eşik ise pencere yabancı. [SiniflandiriciKapi.yabanci] (t) merkezi t'ye en
 * yakın pencerenin kararını verir (adım 0,25 sn: merkez en çok 0,125 sn uzakta). Hedef notaya bakmaz (Y-1).
 * Aynı girdide aynı sonuç (ORT tek iş parçacıklı, toplu boyut sabit 32). Oturum iş parçacıkları arasında paylaşılır
 * (OrtSession.run eşzamanlı çağrılabilir); öbür durum her çağrıda yereldir.
 */
class SiniflandiriciKapi(
    /** Pencere başına doğrusal puan. */
    val puan: DoubleArray,
    val esik: Double,
) : KareKapisi {
    override fun yabanci(tKayitSn: Double): Boolean {
        if (puan.isEmpty()) return false
        val j = ((tKayitSn - PENCERE_SN / 2) / ADIM_SN).roundToInt().coerceIn(0, puan.size - 1)
        return puan[j] < esik
    }

    companion object {
        const val PENCERE = 100
        const val ADIM = 25
        const val PENCERE_SN = PENCERE * 0.01
        const val ADIM_SN = ADIM * 0.01
        const val SR = 32000
        private const val TOPLU = 32

        private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
        private val oturum: OrtSession by lazy {
            val b = SiniflandiriciKapi::class.java.getResourceAsStream("/siniflandirici/mn04.onnx")!!.readBytes()
            env.createSession(b, OrtSession.SessionOptions().apply { setIntraOpNumThreads(1); setInterOpNumThreads(1) })
        }

        /** Lojistik katman: (ağırlık [527], sabit, eşik). */
        val lojistik: Triple<DoubleArray, Double, Double> by lazy {
            // X2_KAPI_AGIRLIK: başka bir ağırlık dosyası (ör. dev'in yarısıyla eğitilmiş; dışarıda bırakma ölçümü)
            val t = System.getenv("X2_KAPI_AGIRLIK")?.let { java.io.File(it).readText() }
                ?: SiniflandiriciKapi::class.java.getResourceAsStream("/siniflandirici/kapi-lojistik.json")!!.readBytes().decodeToString()
            @Suppress("UNCHECKED_CAST") val j = Json.parse(t) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST") val w = (j["agirlik"] as List<Number>).map { it.toDouble() }.toDoubleArray()
            require(w.size == 527) { "kapi-lojistik.json: 527 ağırlık bekleniyor, ${w.size}" }
            Triple(w, (j["sabit"] as Number).toDouble(), (j["esik"] as Number).toDouble())
        }

        /** Kayıt ([ses], [sr] Hz) için kapı: bütün pencerelerin puanı önceden hesaplanır. */
        fun olustur(ses: FloatArray, sr: Int): SiniflandiriciKapi {
            val (w, b, e) = lojistik
            return SiniflandiriciKapi(puanlar(logitler(YenidenOrnekleyici.donustur(ses, sr, SR)), w, b), e)
        }

        fun puanlar(L: Array<FloatArray>, w: DoubleArray, b: Double): DoubleArray =
            DoubleArray(L.size) { i -> var s = b; for (k in w.indices) s += w[k] * L[i][k]; s }

        // ---------------------------------------------------------------- log-mel (EfficientAT preprocess.py, eval)

        private val hann: DoubleArray = DoubleArray(1024).also { for (i in 0 until 800) it[112 + i] = 0.5 - 0.5 * cos(2 * PI * i / 799) }

        /** kaldi get_mel_banks (vtln yok) + sağa bir sıfır sütun: [128][513]. */
        private val melBant: Array<DoubleArray> by lazy {
            fun mel(f: Double) = 1127.0 * ln(1 + f / 700.0)
            val nMel = 128; val nb = 512; val gen = SR / 1024.0
            val mlo = mel(0.0); val mhi = mel(15000.0); val d = (mhi - mlo) / (nMel + 1)
            Array(nMel) { i ->
                val sol = mlo + i * d; val mer = mlo + (i + 1) * d; val sag = mlo + (i + 2) * d
                DoubleArray(nb + 1) { k ->
                    if (k == nb) 0.0 else { val m = mel(gen * k); max(0.0, min((m - sol) / (mer - sol), (sag - m) / (sag - mer))) }
                }
            }
        }

        /** 32 kHz ses → log-mel [128][T] (T = 1 + (n − 1) / 320). */
        fun logMel(a: FloatArray): Array<FloatArray> {
            val L = a.size - 1
            require(L > 512) { "log-mel için ses çok kısa: ${a.size}" }
            val x = DoubleArray(L) { a[it + 1].toDouble() - 0.97 * a[it].toDouble() }
            fun yansit(i: Int): Double { // np.pad(mode='reflect'), 512 örnek
                var j = i - 512
                if (j < 0) j = -j
                if (j >= L) j = 2 * (L - 1) - j
                return x[j]
            }
            val nf = 1 + L / 320
            val out = Array(128) { FloatArray(nf) }
            val fft = Fft(1024)
            val re = DoubleArray(1024); val im = DoubleArray(1024); val p = DoubleArray(513)
            val mb = melBant
            for (f in 0 until nf) {
                val bas = f * 320
                for (i in 0 until 1024) { re[i] = if (hann[i] == 0.0) 0.0 else yansit(bas + i) * hann[i]; im[i] = 0.0 }
                fft.transform(re, im)
                for (k in 0..512) p[k] = re[k] * re[k] + im[k] * im[k]
                for (m in 0 until 128) {
                    val r = mb[m]; var s = 0.0
                    for (k in 0..512) s += r[k] * p[k]
                    out[m][f] = ((ln(s + 1e-5) + 4.5) / 5.0).toFloat()
                }
            }
            return out
        }

        /** 32 kHz ses → pencere başına 527 logit (pencere j: mel kareleri [25j, 25j + 100)). */
        fun logitler(a32: FloatArray): Array<FloatArray> {
            val lm = logMel(a32)
            val T = lm[0].size
            val n = max(1, 1 + Math.floorDiv(T - PENCERE, ADIM))
            val out = arrayOfNulls<FloatArray>(n)
            var i = 0
            while (i < n) {
                val k = min(TOPLU, n - i)
                val g = min(PENCERE, T) // kısa kayıtta tek, kısa pencere
                val buf = FloatArray(k * 128 * g)
                for (q in 0 until k) { val bas = (i + q) * ADIM; for (m in 0 until 128) System.arraycopy(lm[m], bas, buf, (q * 128 + m) * g, g) }
                calistir(buf, longArrayOf(k.toLong(), 1, 128, g.toLong())).forEachIndexed { q, v -> out[i + q] = v }
                i += k
            }
            @Suppress("UNCHECKED_CAST") return out as Array<FloatArray>
        }

        /** ORT: mel [N,1,128,T] → logit [N][527]. */
        fun calistir(mel: FloatArray, sekil: LongArray): Array<FloatArray> =
            OnnxTensor.createTensor(env, FloatBuffer.wrap(mel), sekil).use { t ->
                oturum.run(mapOf("mel" to t), setOf("logits")).use { r ->
                    // Çıkış şekli girişe göre [N,527] ya da [N,1,527] olabilir (dışa aktarılan grafik); düz okunur
                    val b = (r.get("logits").get() as OnnxTensor).floatBuffer
                    val n = sekil[0].toInt()
                    require(b.remaining() == n * 527) { "beklenmeyen logit boyu ${b.remaining()}" }
                    Array(n) { FloatArray(527).also { v -> b.get(v) } }
                }
            }

        /** scripts/x2_kapi_egit.py `sentetik` ile bit bit aynı sinyal (altın test ve uçtan uca örnek; telif yok). */
        fun sentetik(n: Int, sr: Int): FloatArray {
            var s = 12345UL
            return FloatArray(n) { i ->
                val t = i.toDouble() / sr
                var v = 0.3 * sin(2 * PI * 220.0 * t + 2.0 * sin(2 * PI * 5.0 * t)) + 0.15 * sin(2 * PI * 440.7 * t) +
                    0.08 * sin(2 * PI * 1323.0 * t) + 0.05 * sin(2 * PI * (300.0 + 2000.0 * t) * t)
                s = s * 6364136223846793005UL + 1442695040888963407UL
                v += 0.05 * ((s shr 40).toDouble() / 16777216.0 - 0.5)
                if (t >= 1.2 && t < 1.4) v = 0.0
                (Math.rint(v * 32767.0) / 32768.0).toFloat()
            }
        }
    }
}
