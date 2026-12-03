package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * G7 A4: nota bilgili kaynak ayırma (NMF). Kayıt, notadaki her (parti, perde) için bir bileşene ayrılır: şablon (W)
 * perdenin harmonik tarağıyla başlatılır ve yalnız harmoniklerin çevresindeki kutularda yaşar; etkinlik (H) yalnız o
 * partinin o perdedeki notalarının beklenen zamanlarının ±[tolerans] sn çevresinde sıfırdan farklıdır (çarpımsal
 * güncellemede sıfır sıfır kalır: kısıt). Böylece aynı perdeyi söyleyen iki parti, notadaki zamanlarıyla ayrılır.
 * Ayrıca bir düz (gürültü/ünsüz) bileşeni serbesttir. Güncelleme: KL ıraksaması, çarpımsal kurallar. Yalnız hazırlık
 * aşamasında, cihazda; dış API yok.
 *
 * Her notanın başlangıcı: kendi bileşeninin etkinliğinin, beklenen başlangıcın ±[tolerans] sn içindeki en büyük artışı;
 * güç = artış / notanın en büyük etkinliği.
 */
object NmfAyirma {
    const val HOP = 256
    const val PENCERE = 2048
    private const val ALT = 33
    private const val UST = 108
    private const val BOLME = 2
    private const val HARMONIK = 8
    @JvmStatic var tolerans = 0.4
    @JvmStatic var yineleme = 30

    class Baslangic(val t: Double, val guc: Double)

    /** Log-frekans büyüklük spektrogramı: [kare][kutu], kutu = (midi − ALT) × BOLME. */
    fun spektrogram(ses: FloatArray, sr: Int): Array<FloatArray> {
        val nb = (UST - ALT) * BOLME
        val nf = if (ses.size < PENCERE) 0 else (ses.size - PENCERE) / HOP + 1
        val fft = Fft(PENCERE)
        val w = DoubleArray(PENCERE) { 0.5 - 0.5 * cos(2 * PI * it / PENCERE) }
        val kutu = IntArray(PENCERE / 2) { k ->
            if (k == 0) -1 else {
                val m = 69 + 12 * ln(k.toDouble() * sr / PENCERE / 440.0) / ln(2.0)
                val b = ((m - ALT) * BOLME).roundToInt()
                if (b in 0 until nb) b else -1
            }
        }
        val re = DoubleArray(PENCERE); val im = DoubleArray(PENCERE)
        return Array(nf) { f ->
            val o = f * HOP
            for (i in 0 until PENCERE) { re[i] = ses[o + i] * w[i]; im[i] = 0.0 }
            fft.transform(re, im)
            val v = FloatArray(nb)
            for (k in 1 until PENCERE / 2) { val b = kutu[k]; if (b >= 0) v[b] += sqrt(re[k] * re[k] + im[k] * im[k]).toFloat() }
            v
        }
    }

    /** [eser]: kayıt zamanında nota (KayitAnalizi çıktısı). Dönüş: parti id → (nota sırası → başlangıç). */
    fun baslangiclar(ses: FloatArray, sr: Int, eser: Score, v: Array<FloatArray> = spektrogram(ses, sr)): Map<String, Map<Int, Baslangic>> {
        val nf = v.size; if (nf == 0) return emptyMap()
        val nb = v[0].size
        fun kare(t: Double) = ((t * sr - PENCERE / 2) / HOP).roundToInt().coerceIn(0, nf - 1)
        fun zaman(f: Int) = (f * HOP + PENCERE / 2).toDouble() / sr
        // Bileşenler: (parti, perde)
        val bilesen = LinkedHashMap<Pair<String, Int>, Int>()
        for (l in eser.lines) for (n in l.notes) if (n.midi - ALT in 0 until UST - ALT) bilesen.getOrPut(l.id to n.midi) { bilesen.size }
        val nc = bilesen.size + 1 // son: düz bileşen
        val gurultu = nc - 1
        // Şablonlar: harmonik tarak, seyrek (kutu listesi)
        val wKutu = Array(nc) { IntArray(0) }; val wDeger = Array(nc) { FloatArray(0) }
        for ((k, c) in bilesen) {
            val kutular = ArrayList<Int>(); val degerler = ArrayList<Float>()
            for (h in 1..HARMONIK) {
                val m = k.second + 12 * ln(h.toDouble()) / ln(2.0)
                val merkez = (m - ALT) * BOLME
                for (b in (merkez - 1.5).roundToInt()..(merkez + 1.5).roundToInt()) {
                    if (b !in 0 until nb || b in kutular) continue
                    kutular += b; degerler += (exp(-(b - merkez) * (b - merkez) / 2.0) / h).toFloat()
                }
            }
            wKutu[c] = kutular.toIntArray(); wDeger[c] = degerler.toFloatArray()
        }
        wKutu[gurultu] = IntArray(nb) { it }; wDeger[gurultu] = FloatArray(nb) { 1f }
        for (c in 0 until nc) { val s = wDeger[c].sum(); for (i in wDeger[c].indices) wDeger[c][i] /= s }
        // Etkinlik maskesi ve başlangıç değeri
        val ort = (v.sumOf { r -> r.sum().toDouble() } / nf).toFloat()
        val h = Array(nc) { FloatArray(nf) }
        val etkin = Array(nf) { ArrayList<Int>(4) }
        for (l in eser.lines) for (n in l.notes) {
            val c = bilesen[l.id to n.midi] ?: continue
            for (f in kare(n.startSec - tolerans)..kare(n.endSec + tolerans / 2)) if (h[c][f] == 0f) { h[c][f] = ort / 4; etkin[f] += c }
        }
        for (f in 0 until nf) { h[gurultu][f] = ort / 4; etkin[f] += gurultu }
        val yaklasik = Array(nf) { FloatArray(nb) }
        val eps = 1e-9f
        fun carp() {
            for (f in 0 until nf) {
                val r = yaklasik[f]; java.util.Arrays.fill(r, eps)
                for (c in etkin[f]) { val a = h[c][f]; if (a == 0f) continue; val kb = wKutu[c]; val wd = wDeger[c]; for (i in kb.indices) r[kb[i]] += wd[i] * a }
            }
        }
        repeat(yineleme) {
            carp()
            // H ← H ⊙ (Wᵀ(V/WH)) / (Wᵀ1); Wᵀ1 = 1 (sütunlar normalize)
            for (f in 0 until nf) {
                val r = yaklasik[f]; val vv = v[f]
                for (c in etkin[f]) {
                    val a = h[c][f]; if (a == 0f) continue
                    val kb = wKutu[c]; val wd = wDeger[c]; var s = 0f
                    for (i in kb.indices) s += wd[i] * vv[kb[i]] / r[kb[i]]
                    h[c][f] = a * s
                }
            }
            carp()
            // W ← W ⊙ ((V/WH)Hᵀ) / (1Hᵀ), yalnız taraktaki kutularda; sonra sütun toplamı 1, ölçek H'ye
            for (c in 0 until nc) {
                val kb = wKutu[c]; val wd = wDeger[c]; val pay = FloatArray(kb.size); var hs = 0f
                for (f in 0 until nf) {
                    val a = h[c][f]; if (a == 0f) continue
                    hs += a; val r = yaklasik[f]; val vv = v[f]
                    for (i in kb.indices) pay[i] += vv[kb[i]] / r[kb[i]] * a
                }
                if (hs <= 0f) continue
                var top = 0f
                for (i in kb.indices) { wd[i] *= pay[i] / hs; top += wd[i] }
                if (top > 0f) { for (i in kb.indices) wd[i] /= top; for (f in 0 until nf) h[c][f] *= top }
            }
        }
        // Başlangıçlar
        val out = LinkedHashMap<String, MutableMap<Int, Baslangic>>()
        val d = 3
        for (l in eser.lines) {
            val m = HashMap<Int, Baslangic>()
            for ((i, n) in l.notes.withIndex()) {
                val c = bilesen[l.id to n.midi] ?: continue
                val e = h[c]
                fun sm(f: Int): Float { var s = 0f; var k = 0; for (x in maxOf(0, f - 1)..minOf(nf - 1, f + 1)) { s += e[x]; k++ }; return s / k }
                // Aynı bileşenin bir önceki notasının başlangıcından önceye bakılmaz
                val once = l.notes.subList(0, i).lastOrNull { it.midi == n.midi }?.startSec
                val a = kare(maxOf(n.startSec - tolerans, (once ?: -1e9) + 0.08)); val b = kare(n.startSec + tolerans)
                var en = 0f; var ef = -1
                for (f in maxOf(a, d)..b) { val x = sm(f) - sm(f - d); if (x > en) { en = x; ef = f } }
                if (ef < 0) continue
                var tepe = 0f
                for (f in kare(n.startSec)..kare(n.endSec)) tepe = maxOf(tepe, sm(f))
                if (tepe <= 0f) continue
                m[i] = Baslangic(zaman(ef - d / 2), (en / tepe).toDouble())
            }
            out[l.id] = m
        }
        return out
    }
}
