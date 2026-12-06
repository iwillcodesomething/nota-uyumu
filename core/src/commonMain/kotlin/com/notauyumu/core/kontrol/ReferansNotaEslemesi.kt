package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.dsp.YenidenOrnekleyici
import com.notauyumu.core.formaGoreAc
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * K-076 aşama 1 (d): çalınan referansın zamanı → notanın (çalınma sırasına açılmış, [formaGoreAc]) zamanı. Eserin kendi
 * kayıtlı sesi (kitaplıkta nota o kayda göre zamanlıdır) için özdeş eşleme; başka dosya (WhatsApp, dosyadan) için kroma
 * DTW (referans kroması ↔ notanın bütün hatlarından kroma; adımlar (1,1), (1,2), (2,1): tempo oranı 0,5–2; nota ekseninde
 * serbest baş/son). [benzerlik]: yol boyunca ortalama kosinüs; yanlış eser seçildiyse düşük kalır, eşleme kullanılmaz.
 */
class ReferansNotaEslemesi(private val ref: DoubleArray, private val nota: DoubleArray, val benzerlik: Double, val ozdes: Boolean = false) {
    private val egim: Double = if (ref.size >= 2) ((nota.last() - nota.first()) / (ref.last() - ref.first())).takeIf { it.isFinite() && it > 0 } ?: 1.0 else 1.0

    fun notaSn(r: Double): Double {
        if (ozdes || ref.isEmpty()) return r
        if (r <= ref[0]) return nota[0] + (r - ref[0]) * egim
        if (r >= ref[ref.size - 1]) return nota[nota.size - 1] + (r - ref[ref.size - 1]) * egim
        var lo = 0; var hi = ref.size - 1
        while (hi - lo > 1) { val m = (lo + hi) / 2; if (ref[m] <= r) lo = m else hi = m }
        val f = (r - ref[lo]) / (ref[hi] - ref[lo])
        return nota[lo] + f * (nota[hi] - nota[lo])
    }

    /** [notaSn]'in tersi (nota saniyesi → referans saniyesi); eşleme tekdüze, düz kesimde ilk referans anı. */
    fun refSn(n: Double): Double {
        if (ozdes || nota.isEmpty()) return n
        if (n <= nota[0]) return ref[0] + (n - nota[0]) / egim
        if (n >= nota[nota.size - 1]) return ref[ref.size - 1] + (n - nota[nota.size - 1]) / egim
        var lo = 0; var hi = nota.size - 1
        while (hi - lo > 1) { val m = (lo + hi) / 2; if (nota[m] < n) lo = m else hi = m }
        val d = nota[hi] - nota[lo]
        return if (d <= 1e-12) ref[lo] else ref[lo] + (n - nota[lo]) / d * (ref[hi] - ref[lo])
    }

    companion object {
        const val HOP = 0.1
        /** Kabul: yol benzerliği ve rastgele hizalamaya göre üstünlük. */
        var BENZERLIK_ESIK = 0.55
        var USTUNLUK_ESIK = 0.25
        /** [dtw] durgun tutuş: ardışık referans kroması kosinüs uzaklığı bu değerde (ve üstünde) tam ceza. */
        const val DURGUN_OLCEK = 0.1

        fun ozdes() = ReferansNotaEslemesi(DoubleArray(0), DoubleArray(0), 1.0, ozdes = true)

        /**
         * [notaZamaninda]: referans eserin kitaplıktaki kendi kaydı (nota onun zamanında). Yine de doğrulanır: özdeş yolun
         * kroma benzerliği DTW'ninkinden belirgin düşükse (tempo ayarı vb.) DTW kullanılır. Kabul edilmezse null.
         */
        fun kur(ses: FloatArray, sr: Int, eser: Score, notaZamaninda: Boolean, tutusCezasi: Double? = null, sessizTutus: Boolean = false,
                durgunTutus: Boolean = false): ReferansNotaEslemesi? {
            val acik = eser.formaGoreAc()
            val x = YenidenOrnekleyici.donustur(ses, sr, ReferansHizalama.FS)
            val kr = Kroma.sesten(x, ReferansHizalama.FS, HOP)
            val sonNota = acik.lines.flatMap { it.notes }.maxOfOrNull { it.startSec + it.durationSec } ?: return null
            val kn = Kroma.notadan(acik, HOP, sonNota)
            val dtw = dtw(kr, kn, tutusCezasi, sessizTutus, durgunTutus)
            if (notaZamaninda) {
                var s = 0.0; var say = 0
                for (i in kr.indices) { val a = kr[i] ?: continue; val b = kn.getOrNull(i) ?: continue; s += Kroma.kos(a, b); say++ }
                val sid = if (say > 0) s / say else 0.0
                if (dtw == null || sid >= dtw.benzerlik - 0.05) return ozdes()
            }
            return dtw
        }

        /**
         * [tutusCezasi]: null → adımlar (1,1), (1,2), (2,1) (eski, bit bit aynı). Doluyken ayrıca (1,0) "tutuş" adımı (referans
         * ilerler, nota durur; fermata tutuşu, nefes/duraklama boşluğu) çerçeve maliyetine bu ceza eklenerek.
         * [sessizTutus] (yer7 ön-kayıt; varsayılan kapalı): referans çerçevesi sessizken (nefes boşluğu) tutuş adımı cezasız.
         * [durgunTutus] (yer7 ön-kayıt; varsayılan kapalı): tutuş cezası referansın değişimiyle ölçeklenir, ceza ·
         * min(1, (1 − kos(R[i], R[i−1])) / [DURGUN_OLCEK]); sessiz çerçevede 0. Fermata tutuşu ve sönüm durgundur (ucuz tutuş);
         * referans değişirken tutuş tam cezalı. Geri alındı (YASAKLI Y-96).
         */
        internal fun dtw(kr: Array<FloatArray?>, kn: Array<FloatArray?>, tutusCezasi: Double? = null, sessizTutus: Boolean = false,
                         durgunTutus: Boolean = false): ReferansNotaEslemesi? {
            val i0 = kr.indexOfFirst { it != null }; val i1 = kr.indexOfLast { it != null }
            if (i0 < 0 || i1 - i0 < 20 || kn.size < 10) return null
            val n = i1 - i0 + 1
            // çok uzun eserde çerçeve seyreltilir (bellek n·m)
            val seyrek = max(1, sqrt(n.toDouble() * kn.size / 9e6).let { kotlin.math.ceil(it).toInt() })
            val R = Array(n / seyrek) { kr[i0 + it * seyrek] }
            val N = Array(kn.size / seyrek) { kn[it * seyrek] }
            val a = R.size; val b = N.size
            if (a < 10 || b < 10) return null
            fun c(i: Int, j: Int): Float {
                val x = R[i]; val y = N[j]
                return when {
                    x == null && y == null -> 0f
                    x == null -> 0.5f
                    y == null -> 1f
                    else -> (1.0 - Kroma.kos(x, y)).toFloat()
                }
            }
            val inf = Float.POSITIVE_INFINITY
            val D = FloatArray(a * b) { inf }
            val iz = ByteArray(a * b)
            for (j in 0 until b) D[j] = c(0, j)
            for (i in 1 until a) for (j in 1 until b) {
                val cc = c(i, j)
                var en = D[(i - 1) * b + j - 1] + cc; var k: Byte = 1
                if (j >= 2) { val v = D[(i - 1) * b + j - 2] + cc; if (v < en) { en = v; k = 2 } }
                if (i >= 2) { val v = D[(i - 2) * b + j - 1] + c(i - 1, j) + cc; if (v < en) { en = v; k = 3 } }
                if (tutusCezasi != null) {
                    val x = R[i]; val xo = R[i - 1]
                    val ceza = when {
                        (sessizTutus || durgunTutus) && x == null -> 0f
                        durgunTutus && xo != null -> (tutusCezasi * min(1.0, (1.0 - Kroma.kos(x!!, xo)) / DURGUN_OLCEK)).toFloat()
                        else -> tutusCezasi.toFloat()
                    }
                    val v = D[(i - 1) * b + j] + cc + ceza; if (v < en) { en = v; k = 4 }
                }
                D[i * b + j] = en; iz[i * b + j] = k
            }
            var jSon = 0
            for (j in 1 until b) if (D[(a - 1) * b + j] < D[(a - 1) * b + jSon]) jSon = j
            if (!D[(a - 1) * b + jSon].isFinite()) return null
            val yol = IntArray(a)
            var i = a - 1; var j = jSon
            yol[i] = j
            while (i > 0) {
                when (iz[i * b + j].toInt()) {
                    1 -> { i--; j-- }
                    2 -> { i--; j -= 2 }
                    3 -> { yol[i - 1] = j; i -= 2; j -= 1 }
                    4 -> { i-- }
                    else -> break
                }
                if (i >= 0) yol[i] = j
            }
            // benzerlik: yol boyunca; taban: her referans çerçevesinin bütün nota çerçeveleriyle ortalaması
            var s = 0.0; var say = 0; var t = 0.0; var tSay = 0
            for (q in 0 until a) {
                val x = R[q] ?: continue
                val y = N[yol[q]]; if (y != null) { s += Kroma.kos(x, y); say++ }
                if (q % 4 == 0) for (p in 0 until b step 3) { val z = N[p] ?: continue; t += Kroma.kos(x, z); tSay++ }
            }
            if (say == 0) return null
            val benz = s / say; val taban = if (tSay > 0) t / tSay else 0.0
            val ustunluk = (benz - taban) / max(1e-6, 1 - taban)
            if (benz < BENZERLIK_ESIK || ustunluk < USTUNLUK_ESIK) return null
            // yumuşatma: ±4 çerçeve ortanca, sonra tekdüze
            val js = DoubleArray(a) { q ->
                val l = (max(0, q - 4)..min(a - 1, q + 4)).map { yol[it].toDouble() }.sorted()
                l[l.size / 2]
            }
            for (q in 1 until a) if (js[q] < js[q - 1]) js[q] = js[q - 1]
            val h = HOP * seyrek
            val adim = max(1, (0.5 / h).roundToInt())
            val ri = ArrayList<Double>(); val ni = ArrayList<Double>()
            var q = 0
            while (q < a) { ri += (i0 + q * seyrek) * HOP; ni += js[q] * h; q += adim }
            if (ri.last() < (i0 + (a - 1) * seyrek) * HOP) { ri += (i0 + (a - 1) * seyrek) * HOP; ni += js[a - 1] * h }
            return ReferansNotaEslemesi(ri.toDoubleArray(), ni.toDoubleArray(), benz)
        }
    }
}

/** 12 boyutlu kroma (L2 birim); sessiz çerçeve null. */
object Kroma {
    private const val PENCERE = 2048

    fun kos(a: FloatArray, b: FloatArray): Double { var s = 0.0; for (i in 0 until 12) s += a[i] * b[i]; return s }

    /** Ses ([fs] Hz) → çerçeve i (merkez i·[hop] sn) kroması; 100–2000 Hz, güç kökü. */
    fun sesten(x: FloatArray, fs: Int, hop: Double): Array<FloatArray?> {
        val n = PENCERE
        val fft = Fft(n)
        val han = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) }
        val sinif = IntArray(n / 2) { k ->
            val f = k.toDouble() * fs / n
            if (f < 100 || f > 2000) -1 else ((12 * ln(f / 440.0) / ln(2.0) + 69).roundToInt() % 12 + 12) % 12
        }
        val say = (x.size / (hop * fs)).toInt() + 1
        val enerji = DoubleArray(say)
        val ham = arrayOfNulls<FloatArray>(say)
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (i in 0 until say) {
            val m = (i * hop * fs).toInt() - n / 2
            var e = 0.0
            for (k in 0 until n) { val p = m + k; val v = if (p in x.indices) x[p].toDouble() else 0.0; re[k] = v * han[k]; im[k] = 0.0; e += v * v }
            enerji[i] = e
            if (e <= 0.0) continue
            fft.transform(re, im)
            val c = DoubleArray(12)
            for (k in 1 until n / 2) { val s = sinif[k]; if (s >= 0) c[s] += re[k] * re[k] + im[k] * im[k] }
            ham[i] = FloatArray(12) { sqrt(c[it]).toFloat() }
        }
        val tepe = enerji.maxOrNull() ?: 0.0
        return Array(say) { i -> if (enerji[i] < tepe * 1e-4) null else ham[i]?.let(::birim) }
    }

    /** Nota (açılmış) → çerçeve kroması: çalan her nota temel (+ 2., 4. harmonik aynı sınıf) 1, 3. harmonik 0,35, 5. 0,15. */
    fun notadan(eser: Score, hop: Double, son: Double): Array<FloatArray?> {
        val say = (son / hop).toInt() + 1
        val c = Array(say) { DoubleArray(12) }
        val dolu = BooleanArray(say)
        for (l in eser.lines) for (nt in l.notes) {
            val a = max(0, kotlin.math.ceil(nt.startSec / hop).toInt()); val b = min(say - 1, ((nt.startSec + nt.durationSec) / hop).toInt())
            for (i in a..b) {
                c[i][((nt.midi % 12) + 12) % 12] += 1.0
                c[i][((nt.midi + 7) % 12 + 12) % 12] += 0.35
                c[i][((nt.midi + 4) % 12 + 12) % 12] += 0.15
                dolu[i] = true
            }
        }
        return Array(say) { i -> if (!dolu[i]) null else birim(FloatArray(12) { c[i][it].toFloat() }) }
    }

    private fun birim(v: FloatArray): FloatArray? {
        var s = 0.0; for (x in v) s += x * x
        if (s <= 1e-24) return null
        val k = (1 / sqrt(s)).toFloat()
        return FloatArray(12) { v[it] * k }
    }
}
