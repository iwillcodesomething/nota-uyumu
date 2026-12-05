package com.notauyumu.core.siniflandirici

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * EfficientAT mn04_as (MIT, Florian Schmid; MobileNetV3 tabanlı AudioSet etiketleyici) ileri geçişinin saf Kotlin
 * aktarımı (K-043; K-041'deki SwiftF0 aktarımı gibi: ONNX Runtime yok, Android ve web aynı kod).
 *
 * Ağırlıklar `scripts/mn04_disa_aktar.py`'nin ürettiği ikili dosyadan okunur (biçim o betiğin başında; Android'de
 * `assets/siniflandirici/mn04.bin`, web'de aynı dosya paketle gelir). BatchNorm dışa aktarımda Conv'a katlanmıştır;
 * katman dizisi ONNX grafiğinden yürünerek çıkarılır: Conv (+ReLU/HardSwish), SE, artık bağlantı (KAYDET/EKLE),
 * küresel ortalama havuz, Gemm (+HardSwish).
 *
 * Giriş log-mel [128][T] (T ≥ 1; ürün 100 kare, kısa kayıtta daha az), çıkış 527 AudioSet logiti. Hesap float32
 * dizilerde; ORT'ye karşı altın test `SesTuruSiniflandiriciAltinTest` (jvmTest). Durumsuzdur: [ileri] her çağrıda kendi
 * ara dizilerini ayırır, iş parçacıkları arasında paylaşılabilir.
 */
internal class Mn04Ag(agirlik: ByteArray) {
    private sealed class Katman
    private class Conv(
        val cin: Int, val cout: Int, val k: Int, val adim: Int, val dolgu: Int, val grup: Int, val akt: Int,
        val w: FloatArray, val b: FloatArray,
    ) : Katman()
    private class Se(val c: Int, val s: Int, val w1: FloatArray, val b1: FloatArray, val w2: FloatArray, val b2: FloatArray) : Katman()
    private object Kaydet : Katman()
    private object Ekle : Katman()
    private object Gap : Katman()
    private class Gemm(val giris: Int, val cikis: Int, val akt: Int, val w: FloatArray, val b: FloatArray) : Katman()

    private val katmanlar: List<Katman>
    val sinifSayisi: Int

    init {
        val o = Okuyucu(agirlik)
        require(o.dizgi4() == "NUSC") { "mn04 ağırlığı: sihirli sözcük yok" }
        val surum = o.int()
        require(surum == SURUM) { "mn04 ağırlığı: sürüm $surum, beklenen $SURUM" }
        val k = o.int(); val nf = o.int()
        var okunan = 0
        fun f(n: Int): FloatArray { okunan += n; return o.floatlar(n) }
        katmanlar = List(k) {
            val tur = o.int(); val p = IntArray(o.int()) { o.int() }
            when (tur) {
                1 -> { val (cin, cout, kk, adim, dolgu) = p; val grup = p[5]
                    require(cin % grup == 0 && cout % grup == 0) { "mn04: grup $grup" }
                    Conv(cin, cout, kk, adim, dolgu, grup, p[6], f(cout * (cin / grup) * kk * kk), f(cout)) }
                2 -> Se(p[0], p[1], f(p[1] * p[0]), f(p[1]), f(p[0] * p[1]), f(p[0]))
                3 -> Kaydet
                4 -> Ekle
                5 -> Gap
                6 -> Gemm(p[0], p[1], p[2], f(p[1] * p[0]), f(p[1]))
                else -> error("mn04 ağırlığı: bilinmeyen katman türü $tur")
            }
        }
        require(okunan == nf) { "mn04 ağırlığı: $okunan float okundu, başlık $nf diyor" }
        require(o.dizgi4() == "SON." && o.kalan == 0) { "mn04 ağırlığı: dosya sonu bozuk" }
        sinifSayisi = (katmanlar.last() as Gemm).cikis
    }

    /** [mel]: kanal-önce [128][t] düz dizi (m·t + zaman). Dönüş: [sinifSayisi] logit. */
    fun ileri(mel: FloatArray, t: Int): FloatArray {
        require(mel.size == MEL * t && t > 0) { "mel boyu ${mel.size}, beklenen $MEL × $t" }
        var x = mel; var c = 1; var h = MEL; var w = t
        val yigin = ArrayList<FloatArray>()
        for (kt in katmanlar) when (kt) {
            is Conv -> {
                require(kt.cin == c)
                val ho = (h + 2 * kt.dolgu - kt.k) / kt.adim + 1
                val wo = (w + 2 * kt.dolgu - kt.k) / kt.adim + 1
                x = if (kt.k == 1 && kt.grup == 1 && kt.adim == 1 && kt.dolgu == 0) noktasal(kt, x, h * w) else conv(kt, x, h, w, ho, wo)
                etkinlestir(x, kt.akt)
                c = kt.cout; h = ho; w = wo
            }
            is Se -> se(kt, x, h * w)
            Kaydet -> yigin.add(x.copyOf())
            Ekle -> { val r = yigin.removeAt(yigin.size - 1); require(r.size == x.size); for (i in x.indices) x[i] += r[i] }
            Gap -> {
                val n = h * w; val y = FloatArray(c)
                for (ci in 0 until c) { var s = 0.0; val b = ci * n; for (i in 0 until n) s += x[b + i]; y[ci] = (s / n).toFloat() }
                x = y; h = 1; w = 1
            }
            is Gemm -> {
                require(kt.giris == x.size)
                val y = FloatArray(kt.cikis)
                for (o in 0 until kt.cikis) {
                    var s = kt.b[o]; val b = o * kt.giris
                    for (i in 0 until kt.giris) s += kt.w[b + i] * x[i]
                    y[o] = s
                }
                etkinlestir(y, kt.akt)
                x = y; c = kt.cikis
            }
        }
        return x
    }

    /** 1×1 Conv: y[co][p] = b[co] + Σ w[co][ci]·x[ci][p] (iç döngü bitişik p). */
    private fun noktasal(kt: Conv, x: FloatArray, n: Int): FloatArray {
        val y = FloatArray(kt.cout * n)
        for (co in 0 until kt.cout) {
            val yb = co * n
            val b = kt.b[co]
            for (p in 0 until n) y[yb + p] = b
            val wb = co * kt.cin
            for (ci in 0 until kt.cin) {
                val a = kt.w[wb + ci]
                if (a == 0f) continue
                val xb = ci * n
                for (p in 0 until n) y[yb + p] += a * x[xb + p]
            }
        }
        return y
    }

    /** Gruplu kare çekirdekli Conv (derinlemesine dahil); dolgu sıfır. Geçerli çıkış aralığı önceden hesaplanır. */
    private fun conv(kt: Conv, x: FloatArray, h: Int, w: Int, ho: Int, wo: Int): FloatArray {
        val y = FloatArray(kt.cout * ho * wo)
        val cg = kt.cin / kt.grup; val og = kt.cout / kt.grup
        val k = kt.k; val s = kt.adim; val d = kt.dolgu
        for (co in 0 until kt.cout) {
            val yb = co * ho * wo
            val b = kt.b[co]
            for (i in 0 until ho * wo) y[yb + i] = b
            val g = co / og
            for (cl in 0 until cg) {
                val ci = g * cg + cl
                val xb = ci * h * w
                val wb = ((co * cg) + cl) * k * k
                for (dy in 0 until k) {
                    // iy = oy·s − d + dy ∈ [0, h)
                    val oy0 = max(0, ust(d - dy, s)); val oy1 = min(ho - 1, alt(h - 1 + d - dy, s))
                    for (dx in 0 until k) {
                        val a = kt.w[wb + dy * k + dx]
                        val ox0 = max(0, ust(d - dx, s)); val ox1 = min(wo - 1, alt(w - 1 + d - dx, s))
                        if (ox0 > ox1) continue
                        for (oy in oy0..oy1) {
                            val xr = xb + (oy * s - d + dy) * w - d + dx
                            val yr = yb + oy * wo
                            var ix = xr + ox0 * s
                            for (ox in ox0..ox1) { y[yr + ox] += a * x[ix]; ix += s }
                        }
                    }
                }
            }
        }
        return y
    }

    private fun se(kt: Se, x: FloatArray, n: Int) {
        val o = FloatArray(kt.c)
        for (ci in 0 until kt.c) { var s = 0.0; val b = ci * n; for (i in 0 until n) s += x[b + i]; o[ci] = (s / n).toFloat() }
        val z = FloatArray(kt.s)
        for (j in 0 until kt.s) { var s = kt.b1[j]; for (ci in 0 until kt.c) s += kt.w1[j * kt.c + ci] * o[ci]; z[j] = max(0f, s) }
        for (ci in 0 until kt.c) {
            var s = kt.b2[ci]; for (j in 0 until kt.s) s += kt.w2[ci * kt.s + j] * z[j]
            val olcek = (1.0 / (1.0 + exp(-s.toDouble()))).toFloat()
            val b = ci * n
            for (i in 0 until n) x[b + i] *= olcek
        }
    }

    private fun etkinlestir(x: FloatArray, akt: Int) {
        when (akt) {
            RELU -> for (i in x.indices) if (x[i] < 0f) x[i] = 0f
            HSWISH -> for (i in x.indices) { val v = x[i]; x[i] = v * min(1f, max(0f, v / 6f + 0.5f)) }
        }
    }

    /** Küçük sonlu ikili okuyucu. */
    private class Okuyucu(val b: ByteArray) {
        var i = 0
        val kalan: Int get() = b.size - i
        fun int(): Int {
            require(i + 4 <= b.size) { "mn04 ağırlığı: dosya erken bitti" }
            val v = (b[i].toInt() and 0xff) or ((b[i + 1].toInt() and 0xff) shl 8) or ((b[i + 2].toInt() and 0xff) shl 16) or (b[i + 3].toInt() shl 24)
            i += 4; return v
        }
        fun dizgi4(): String { require(i + 4 <= b.size); val s = CharArray(4) { (b[i + it].toInt() and 0xff).toChar() }.concatToString(); i += 4; return s }
        fun floatlar(n: Int): FloatArray = FloatArray(n) { Float.fromBits(int()) }
    }

    companion object {
        const val SURUM = 1
        const val MEL = 128
        private const val RELU = 1
        private const val HSWISH = 2
        private fun ust(a: Int, s: Int): Int = if (a <= 0) -((-a) / s) else (a + s - 1) / s // ⌈a/s⌉
        private fun alt(a: Int, s: Int): Int = if (a >= 0) a / s else -((-a + s - 1) / s) // ⌊a/s⌋
    }
}
