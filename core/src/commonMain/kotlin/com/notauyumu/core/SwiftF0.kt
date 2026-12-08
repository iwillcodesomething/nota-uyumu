package com.notauyumu.core

import com.notauyumu.core.dsp.YenidenOrnekleyici
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * SwiftF0 sonucu: kare başına zaman (sn, karenin merkezi), perde (Hz), güven (0–1; ≥ 0,5 sesli) ve düzey (dB, karenin
 * çevresindeki 32 ms). Diziler eşit uzunlukta.
 */
class SwiftF0Sonuc(
    val zamanSn: DoubleArray, val hz: DoubleArray, val guven: DoubleArray, val duzeyDb: DoubleArray,
    /** Sesli sayılma güveni; varsayılan [SwiftF0.SESLI_ESIK]. X2 zinciri kendi eşiğini verir ([X2Ayarlari.sesliEsik]). */
    val sesliEsik: Double = SwiftF0.SESLI_ESIK,
) {
    val size: Int get() = zamanSn.size
    fun sesli(i: Int): Boolean = guven[i] >= sesliEsik
    /** Aynı sonuç, başka sesli eşiğiyle (diziler paylaşılır, kopyalanmaz). */
    fun sesliEsikle(e: Double): SwiftF0Sonuc = if (e == sesliEsik) this else SwiftF0Sonuc(zamanSn, hz, guven, duzeyDb, e)

    companion object {
        val BOS = SwiftF0Sonuc(DoubleArray(0), DoubleArray(0), DoubleArray(0), DoubleArray(0))
        fun birlestir(parcalar: List<SwiftF0Sonuc>): SwiftF0Sonuc {
            fun topla(f: (SwiftF0Sonuc) -> DoubleArray): DoubleArray {
                val out = DoubleArray(parcalar.sumOf { it.size }); var i = 0
                for (p in parcalar) { f(p).copyInto(out, i); i += p.size }
                return out
            }
            return SwiftF0Sonuc(topla { it.zamanSn }, topla { it.hz }, topla { it.guven }, topla { it.duzeyDb })
        }
    }
}

/** K-082 M: kare başına SwiftF0 perde adayları ([SwiftF0.detectAdayli]); [hz] ve [puan] aynı sırada, puanı büyükten küçüğe. */
class SwiftF0Adaylar(val hz: Array<DoubleArray>, val puan: Array<DoubleArray>) {
    val size: Int get() = hz.size
}

/**
 * SwiftF0 perde çıkarıcısı (Lars Nieradzik, MIT; swift-f0 0.3.0), saf Kotlin. ONNX modeli
 * (`core/src/jvmTest/resources/swiftf0/model.onnx`) [SwiftF0Agirliklar]'a çıkarıldı (`scripts/swiftf0_disa_aktar.py`);
 * burada grafiğin aynısı hesaplanır, ONNX Runtime gerekmez. Ön ve son işlem swift-f0'ın `core.py`'sindeki gibidir.
 * Altın test: `SwiftF0AltinTest` (jvmTest, ONNX Runtime ile karşılaştırma).
 *
 * Giriş 16 kHz'e yeniden örneklenir ([YenidenOrnekleyici]); kare 256 örnek (16 ms). Modelin görüş alanı her yönde
 * 11 kare; bu yüzden toplu çıkarma 512 karelik pencerelerle (11 kare sol, 10 kare sağ bağlamla) yapılır ve tek geçişle
 * aynı sonucu verir. swift-f0 1875 kare kullanır; burada bellek için küçültüldü (bir pencerenin ara belleği ~20 MB).
 * Uzun girişte (35 sn) ONNX'in 1875 karelik pencereleriyle aynı çıktı altın testte doğrulanır.
 *
 * İş parçacığı güvenli: ağırlıklar değişmez, her çağrı kendi ara belleğini ayırır. [SwiftF0Akis] tek iş parçacığından.
 */
object SwiftF0 {
    const val ORNEKLEME = 16000
    const val HOP = 256
    const val KARE_SN = HOP.toDouble() / ORNEKLEME
    const val FMIN = 46.875
    const val FMAX = 2093.75
    /**
     * Varsayılan sesli sayılma güveni: 0,5 (SwiftF0'ın kendi önerisi; X3 c, X4 ve öbür kullanımlar). X2 Söyle zinciri
     * kendi eşiğini [X2Ayarlari.sesliEsik] ile verir (K-047 yöntem 4: 0,2). Külliyat testleri X2_SESLI_ESIK ile değiştirir.
     */
    var SESLI_ESIK = 0.5
    /** Akışta bir kare, ardından bu kadar kare gelince kesinleşir. */
    const val ILERI_BAKIS_KARE = 10
    /** Toplu sonucu yeniden üretmek için gereken sol bağlam (kare). */
    const val SOL_KARE = 11
    const val PENCERE_KARE = 512
    /** Tepe genliği bunun altındaki kareler sessiz (güven 0): sayısal sessizlikte model rastgele sesli kare verir. */
    const val SESSIZLIK_TEPE = 1e-3

    /**
     * Akış gecikmesi: kare t (merkezi t·16 ms), arabellekte (t + 11)·256 örnek olunca kesinleşir. Karenin zaman
     * damgasından 176 ms sonra (karenin kendi 16 ms'lik atlamasının bitişinden 160 ms sonra) çıkar. Buna besleme bloğunun
     * bekleme süresi ve 16 kHz dışı girişte yeniden örnekleyicinin [YenidenOrnekleyici.yaricap] gecikmesi (≈ 1 ms) eklenir.
     */
    const val GECIKME_MS = (ILERI_BAKIS_KARE + 1) * HOP * 1000.0 / ORNEKLEME

    private val BIN_ORANI = (FMAX / FMIN).pow(1.0 / 94)

    /**
     * Toplu çıkarma: [ses] mono, [sr] Hz. Kare sayısı max(1, ⌊n16k / 256⌋). [ilerleme] her pencereden sonra işlenen kare
     * payıyla (0..1] çağrılır; çıktıyı değiştirmez. İptal noktasıdır: geri çağrı fırlatırsa çıkarma orada durur.
     */
    fun detect(ses: FloatArray, sr: Int, fmin: Double = FMIN, fmax: Double = FMAX, ilerleme: ((Double) -> Unit)? = null): SwiftF0Sonuc {
        val (alt, ust) = aralik(fmin, fmax)
        require(sr > 0) { "örnekleme hızı pozitif olmalı" }
        require(ses.isNotEmpty()) { "ses boş" }
        val x = if (sr == ORNEKLEME) ses else YenidenOrnekleyici.donustur(ses, sr, ORNEKLEME)
        require(x.isNotEmpty()) { "ses 16 kHz'e örneklenemeyecek kadar kısa" }
        val n = max(1, x.size / HOP)
        val parcalar = ArrayList<SwiftF0Sonuc>()
        var bas = 0
        while (bas < n) {
            val son = min(bas + PENCERE_KARE, n)
            val sol = max(0, bas - SOL_KARE)
            val bitis = if (son < n) min(x.size, (son + ILERI_BAKIS_KARE) * HOP) else x.size
            val r = calistir(x, sol * HOP, bitis, alt, ust)
            parcalar += kes(r, bas - sol, son - sol, bas)
            bas = son
            ilerleme?.invoke(son.toDouble() / n)
        }
        return SwiftF0Sonuc.birlestir(parcalar)
    }

    /**
     * K-082 M (ön-kayıt `docs/olcumler/k082-M-onkayit.md`): [detect] ile aynı sonuç (bit bit) ve ek olarak kare başına en çok
     * [k] perde ADAYI: modelin perde logit'lerindeki yerel tepeler (bant içi), logit'e göre büyükten küçüğe; her tepe [detect]'in
     * çözümlemesiyle (üç komşuda softmax, log-perde ortalaması) alt-kutu çözünürlüğünde. Puan: tepenin üç kutusunun bütün
     * bant içi kutulara göre softmax kütlesi (0–1). Hedef notaya bakmaz.
     */
    fun detectAdayli(ses: FloatArray, sr: Int, k: Int, fmin: Double = FMIN, fmax: Double = FMAX): Pair<SwiftF0Sonuc, SwiftF0Adaylar> {
        require(k >= 1)
        val (alt, ust) = aralik(fmin, fmax)
        require(sr > 0) { "örnekleme hızı pozitif olmalı" }
        require(ses.isNotEmpty()) { "ses boş" }
        val x = if (sr == ORNEKLEME) ses else YenidenOrnekleyici.donustur(ses, sr, ORNEKLEME)
        require(x.isNotEmpty()) { "ses 16 kHz'e örneklenemeyecek kadar kısa" }
        val n = max(1, x.size / HOP)
        val parcalar = ArrayList<SwiftF0Sonuc>()
        val ahz = arrayOfNulls<DoubleArray>(n); val apu = arrayOfNulls<DoubleArray>(n)
        var bas = 0
        while (bas < n) {
            val son = min(bas + PENCERE_KARE, n)
            val sol = max(0, bas - SOL_KARE)
            val bitis = if (son < n) min(x.size, (son + ILERI_BAKIS_KARE) * HOP) else x.size
            val b0 = bas; val s0 = sol; val son0 = son
            val r = calistir(x, sol * HOP, bitis, alt, ust) { kk, logit, maske ->
                val g = s0 + kk
                if (g in b0 until son0) { val (h, p) = Model.tepeler(logit, maske, k); ahz[g] = h; apu[g] = p }
            }
            parcalar += kes(r, bas - sol, son - sol, bas)
            bas = son
        }
        val sonuc = SwiftF0Sonuc.birlestir(parcalar)
        // Sessizlik kapısı (güven 0) adayları da siler: tepe genliği eşiğin altındaysa aday yok
        for (i in 0 until n) if (sonuc.guven[i] == 0.0) { ahz[i] = DoubleArray(0); apu[i] = DoubleArray(0) }
        return sonuc to SwiftF0Adaylar(Array(n) { ahz[it] ?: DoubleArray(0) }, Array(n) { apu[it] ?: DoubleArray(0) })
    }

    /** Blok blok besleme. [SwiftF0Akis.besle] ve [SwiftF0Akis.bitir] sonuçlarının birleşimi [detect] ile aynıdır. */
    fun akis(fmin: Double = FMIN, fmax: Double = FMAX): SwiftF0Akis = SwiftF0Akis(fmin, fmax)

    internal fun aralik(fmin: Double, fmax: Double): Pair<Double, Double> {
        require(!fmin.isNaN() && !fmax.isNaN()) { "fmin/fmax sayı olmalı" }
        val alt = max(FMIN, fmin)
        val ust = min(FMAX, fmax)
        require(alt < ust) { "fmin < fmax olmalı ($FMIN–$FMAX Hz içinde): $fmin, $fmax" }
        require(ust >= alt * BIN_ORANI) { "fmax en az fmin × ${BIN_ORANI} olmalı (bantta bir perde adayı)" }
        return alt to ust
    }

    internal fun kes(r: SwiftF0Sonuc, a: Int, b: Int, ilkKare: Int): SwiftF0Sonuc = SwiftF0Sonuc(
        DoubleArray(b - a) { (ilkKare + it) * KARE_SN },
        r.hz.copyOfRange(a, b), r.guven.copyOfRange(a, b), r.duzeyDb.copyOfRange(a, b),
    )

    /**
     * swift-f0 `_run`: x[bas, bitis) üzerinde model + sessizlik kapısı + düzey. Zaman dizisi kare indisidir (sn değil).
     */
    internal fun calistir(x: FloatArray, bas: Int, bitis: Int, fmin: Double, fmax: Double,
                          aday: ((Int, FloatArray, BooleanArray) -> Unit)? = null): SwiftF0Sonuc {
        val len = bitis - bas
        val t = max(1, len / HOP)
        val (perde, guvenHam) = Model.calistir(x, bas, len, t, fmin.toFloat(), fmax.toFloat(), aday)
        val guven = DoubleArray(t) { guvenHam[it].toDouble() }
        val guc = DoubleArray(t)
        for (k in 0 until t) {
            val a = bas + k * HOP
            val b = if (len >= HOP) a + HOP else bitis
            var tepe = 0f; var g = 0.0
            for (i in a until b) { val v = x[i]; val m = abs(v); if (m > tepe) tepe = m; g += v.toDouble() * v }
            if (tepe < SESSIZLIK_TEPE) guven[k] = 0.0
            guc[k] = g
        }
        val duzey = DoubleArray(t) { k ->
            val onceki = if (k > 0) guc[k - 1] else 0.0
            20 * log10(max(sqrt((onceki + guc[k]) / 512), 1e-7))
        }
        return SwiftF0Sonuc(DoubleArray(t) { it.toDouble() }, perde, guven, duzey)
    }

    /** Ağırlıklar ve ağın kendisi. */
    private object Model {
        private val blob: ByteArray = base64Coz(SwiftF0Agirliklar.PARCALAR, SwiftF0Agirliklar.BAYT)

        private fun bilgi(ad: String) = SwiftF0Agirliklar.TENSORLER.getValue(ad)
        private fun i32At(o: Int): Int = (blob[o].toInt() and 0xff) or ((blob[o + 1].toInt() and 0xff) shl 8) or
            ((blob[o + 2].toInt() and 0xff) shl 16) or ((blob[o + 3].toInt() and 0xff) shl 24)
        fun f32(ad: String): FloatArray { val (o, n, _) = bilgi(ad); return FloatArray(n) { Float.fromBits(i32At(o + 4 * it)) } }
        fun i32(ad: String): IntArray { val (o, n, _) = bilgi(ad); return IntArray(n) { i32At(o + 4 * it) } }
        fun f64(ad: String): DoubleArray {
            val (o, n, _) = bilgi(ad)
            return DoubleArray(n) { Double.fromBits((i32At(o + 8 * it).toLong() and 0xffffffffL) or (i32At(o + 8 * it + 4).toLong() shl 32)) }
        }

        /**
         * Modeldeki DFT: n = A·B, iki aşamalı (A noktalı DFT → bükme çarpanı → B noktalı DFT), float32 matris
         * çarpımlarıyla; tablolar grafikteki gibi float32 açıdan float32 cos/sin. Float64 FFT matematikçe aynı ama
         * yalın tonlarda modelin gördüğü float32 yuvarlama tabanını (log(|X| + 1e-8)) değiştirir ve perdeyi 2 cent'e,
         * güveni 0,05'e kadar kaydırır; bu yüzden ONNX'in hesap yolu izlenir (altın test).
         */
        class Stft(val n: Int, val a: Int, val pencere: FloatArray, indis: IntArray, deger: FloatArray) {
            val b = n / a
            val bins = n / 2 + 1
            private fun aci(k: Int, m: Int) = (k % m).toFloat() * (2 * PI / m).toFloat()
            val c1 = FloatArray(a * a) { cos(aci((it / a) * (it % a), a).toDouble()).toFloat() }
            val s1 = FloatArray(a * a) { -sin(aci((it / a) * (it % a), a).toDouble()).toFloat() }
            val wc = FloatArray(a * b) { cos(aci((it / b) * (it % b), n).toDouble()).toFloat() }
            val ws = FloatArray(a * b) { -sin(aci((it / b) * (it % b), n).toDouble()).toFloat() }
            val c2 = FloatArray(b * b) { cos(aci((it / b) * (it % b), b).toDouble()).toFloat() }
            val s2 = FloatArray(b * b) { -sin(aci((it / b) * (it % b), b).toDouble()).toFloat() }
            // Seyrek süzgeç (frekans kutusu, süzgeç sütunu, değer)
            val satir = IntArray(indis.size) { indis[it] / MEL }
            val sutun = IntArray(indis.size) { indis[it] % MEL }
            val deger = deger
        }

        val stftler = listOf(
            Stft(1024, 32, f32("pencere1024"), i32("suzgec1024Indis"), f32("suzgec1024Deger")),
            Stft(2048, 64, f32("pencere2048"), i32("suzgec2048Indis"), f32("suzgec2048Deger")),
            Stft(512, 32, f32("pencere512"), i32("suzgec512Indis"), f32("suzgec512Deger")),
        )

        class Katman(ad: String, val o: Int, val c: Int, val kh: Int, val kw: Int, val ustDolgu: Int, val altDolgu: Int, val genisleme: Int) {
            val w = SwiftF0.Model.f32("$ad.w")
            val b = SwiftF0.Model.f32("$ad.b")
        }

        val giris = Katman("giris", 12, 3, 3, 3, 1, 1, 1)
        val bloklar = listOf(
            Katman("blok1a", 12, 12, 7, 3, 3, 3, 1) to Katman("blok1b", 12, 12, 7, 3, 3, 3, 1),
            Katman("blok2a", 12, 12, 7, 1, 51, 51, 17) to Katman("blok2b", 12, 12, 7, 1, 51, 51, 17),
            Katman("blok3a", 12, 12, 5, 1, 54, 54, 27) to Katman("blok3b", 12, 12, 5, 1, 54, 54, 27),
            Katman("blok4a", 12, 12, 3, 1, 40, 40, 40) to Katman("blok4b", 12, 12, 3, 1, 40, 40, 40),
            Katman("blok5a", 12, 12, 3, 1, 48, 48, 48) to Katman("blok5b", 12, 12, 3, 1, 48, 48, 48),
            Katman("blok6a", 12, 12, 7, 3, 6, 6, 2) to Katman("blok6b", 12, 12, 7, 3, 6, 6, 2),
        )
        val bas = Katman("bas", 4, 12, 3, 3, 1, 0, 1)
        val guvenA = Katman("guvenA", 4, 4, 5, 1, 2, 2, 1)
        // 1B evrişimler 2B'nin H = 1 özel hâli
        val guvenB = Katman("guvenB", 16, 5, 1, 3, 0, 0, 1)
        val guvenC = Katman("guvenC", 1, 16, 1, 1, 0, 0, 1)
        /** K-082 M: bant içi logit tepeleri (en çok [k]); (Hz, softmax kütlesi), logit'e göre azalan. */
        fun tepeler(logit: FloatArray, maske: BooleanArray, k: Int): Pair<DoubleArray, DoubleArray> {
            var tepe = Double.NEGATIVE_INFINITY
            for (f in 0 until PERDE) if (maske[f] && logit[f] > tepe) tepe = logit[f].toDouble()
            var z = 0.0
            for (f in 0 until PERDE) if (maske[f]) z += exp(logit[f] - tepe)
            fun l(f: Int) = if (f in 0 until PERDE && maske[f]) logit[f].toDouble() else Double.NEGATIVE_INFINITY
            val adaylar = (0 until PERDE).filter { f -> maske[f] && l(f) >= l(f - 1) && l(f) > l(f + 1) }.sortedByDescending { l(it) }.take(k)
            val hz = DoubleArray(adaylar.size); val pu = DoubleArray(adaylar.size)
            for ((i, f) in adaylar.withIndex()) {
                var zz = 0.0; var ort = 0.0
                for (d in -1..1) { val v = l(f + d); if (v == Double.NEGATIVE_INFINITY) continue; val e = exp(v - tepe); zz += e; ort += e * perdeLog[f + d] }
                hz[i] = exp(ort / zz); pu[i] = zz / z
            }
            return hz to pu
        }

        val perdeW = f32("perde.w")
        val perdeB = f32("perde.b")[0]
        val perdeHz = f32("perdeHz")
        val perdeLog = f64("perdeLog")

        /** Perde (Hz) ve güven (sigmoid, banttaki olmayan ArgMax'ta 0); [t] kare. */
        fun calistir(x: FloatArray, bas0: Int, len: Int, t: Int, fmin: Float, fmax: Float,
                     aday: ((Int, FloatArray, BooleanArray) -> Unit)? = null): Pair<DoubleArray, FloatArray> {
            // Etkinlikler [kanal][P + H + P][t + 2]: frekansta P sıfır satır, zamanda iki yanda sıfır sütun (dolgular)
            val wp = t + 2
            // 1) 3 × [128 × t] log süzgeç bankası tayfı
            val girdi = FloatArray(3 * (MEL + 2 * P) * wp)
            for ((kanal, s) in stftler.withIndex()) tayf(x, bas0, len, t, s, girdi, (kanal * (MEL + 2 * P) + P) * wp, wp)
            // 2) Evrişim gövdesi
            val a = evris(girdi, MEL, P, wp, giris).also { relu(it) }
            for ((ka, kb) in bloklar) {
                val h = evris(a, MEL, P, wp, ka).also { relu(it) }
                val h2 = evris(h, MEL, P, wp, kb)
                for (i in a.indices) { val v = a[i] + h2[i]; a[i] = if (v > 0f) v else 0f }
            }
            // 3) İlk 96 frekans → baş (dolgu üst 1, alt 0: 95 perde basamağı)
            val kesik = FloatArray(12 * (96 + 2 * P2) * wp)
            for (c in 0 until 12) {
                val k = (c * (MEL + 2 * P) + P) * wp
                a.copyInto(kesik, (c * (96 + 2 * P2) + P2) * wp, k, k + 96 * wp)
            }
            val h1 = evris(kesik, 96, P2, wp, bas).also { relu(it) } // [4][P2 + 95 + P2][wp]
            // 4) Güven: Conv 5×1 → frekansta en büyük; girdinin ortalaması; Conv1d 3 → ReLU → Conv1d 1 → Sigmoid
            val ga = evris(h1, PERDE, P2, wp, guvenA)
            val g5 = FloatArray(5 * wp)
            for (c in 0 until 4) for (k in 1..t) {
                var m = Float.NEGATIVE_INFINITY
                for (f in 0 until PERDE) { val v = ga[(c * (PERDE + 2 * P2) + P2 + f) * wp + k]; if (v > m) m = v }
                g5[c * wp + k] = m
            }
            for (k in 1..t) {
                var s = 0.0
                for (c in 0 until 3) for (f in 0 until MEL) s += girdi[(c * (MEL + 2 * P) + P + f) * wp + k]
                g5[4 * wp + k] = (s / (3 * MEL)).toFloat()
            }
            val gb = evris(g5, 1, 0, wp, guvenB).also { relu(it) }
            val gc = evris(gb, 1, 0, wp, guvenC)
            // 5) Perde logit'leri (1×1, 4 → 1) ve çözümleme
            val maske = BooleanArray(PERDE) { perdeHz[it] >= fmin && perdeHz[it] <= fmax }
            val perde = DoubleArray(t)
            val guven = FloatArray(t)
            val logit = FloatArray(PERDE)
            for (k in 0 until t) {
                for (f in 0 until PERDE) {
                    var s = perdeB
                    for (c in 0 until 4) s += perdeW[c] * h1[(c * (PERDE + 2 * P2) + P2 + f) * wp + k + 1]
                    logit[f] = s
                }
                var enIyi = -1; var enIyiM = -1
                var m = Float.NEGATIVE_INFINITY; var mm = Float.NEGATIVE_INFINITY
                for (f in 0 until PERDE) {
                    if (enIyi < 0 || logit[f] > m) { m = logit[f]; enIyi = f }
                    if (maske[f] && (enIyiM < 0 || logit[f] > mm)) { mm = logit[f]; enIyiM = f }
                }
                // Softmax (float64) üç komşu üzerinde; bant dışı ve kenar -∞
                var tepe = Double.NEGATIVE_INFINITY
                val v = DoubleArray(3) { d ->
                    val f = enIyiM - 1 + d
                    if (f in 0 until PERDE && maske[f]) logit[f].toDouble() else Double.NEGATIVE_INFINITY
                }
                for (d in 0..2) if (v[d] > tepe) tepe = v[d]
                var z = 0.0; var ort = 0.0
                for (d in 0..2) { val e = exp(v[d] - tepe); z += e; ort += e * perdeLog[(enIyiM - 1 + d).coerceIn(0, PERDE - 1)] }
                perde[k] = exp(ort / z)
                guven[k] = if (maske[enIyi]) (1.0 / (1.0 + exp(-gc[k + 1].toDouble()))).toFloat() else 0f
                aday?.invoke(k, logit, maske)
            }
            return perde to guven
        }

        /** Merkezlenmiş (sıfır dolgulu) STFT genliği → seyrek süzgeç → log(x + 1e-8); çıkış [128][wp] (çıkış dizisinde [ofset]'ten, sütun 1..t). */
        private fun tayf(x: FloatArray, bas0: Int, len: Int, t: Int, s: Stft, out: FloatArray, ofset: Int, wp: Int) {
            val n = s.n; val yarim = n / 2; val a = s.a; val b = s.b
            val kare = FloatArray(n)
            val yr = FloatArray(a * b); val yi = FloatArray(a * b)
            val zr = FloatArray(a * b); val zi = FloatArray(a * b)
            val genlik = FloatArray(s.bins)
            val mel = FloatArray(MEL)
            val k2Son = b / 2 // k = k1 + a·k2 ≤ n/2
            val rc = FloatArray(k2Son + 1); val is2 = FloatArray(k2Son + 1)
            val rs = FloatArray(k2Son + 1); val ic = FloatArray(k2Son + 1)
            for (k in 0 until t) {
                val bas = k * HOP - yarim
                for (i in 0 until n) {
                    val j = bas + i
                    kare[i] = if (j in 0 until len) x[bas0 + j] * s.pencere[i] else 0f
                }
                // 1. aşama: Y[k1][q] = Σ_p C1[k1][p] · x[p][q]  (x[p][q] = kare[p·b + q])
                yr.fill(0f); yi.fill(0f)
                for (k1 in 0 until a) {
                    val ro = k1 * b
                    for (p in 0 until a) {
                        val c = s.c1[k1 * a + p]; val sn = s.s1[k1 * a + p]; val xo = p * b
                        for (q in 0 until b) { val v = kare[xo + q]; yr[ro + q] += c * v; yi[ro + q] += sn * v }
                    }
                }
                // bükme çarpanı
                for (i in 0 until a * b) {
                    zr[i] = yr[i] * s.wc[i] - yi[i] * s.ws[i]
                    zi[i] = yr[i] * s.ws[i] + yi[i] * s.wc[i]
                }
                // 2. aşama: X[k1][k2] = Σ_q Z[k1][q] · W2[q][k2]; kutu k1 + a·k2
                // (q dışta, k2 içte: her k2 için toplama sırası yine q; iç döngü vektörleşebilir)
                for (k1 in 0 until a) {
                    val ro = k1 * b
                    rc.fill(0f); is2.fill(0f); rs.fill(0f); ic.fill(0f)
                    for (q in 0 until b) {
                        val r = zr[ro + q]; val m = zi[ro + q]; val so = q * b
                        for (k2 in 0..k2Son) {
                            val c = s.c2[so + k2]; val sn = s.s2[so + k2]
                            rc[k2] += r * c; is2[k2] += m * sn; rs[k2] += r * sn; ic[k2] += m * c
                        }
                    }
                    for (k2 in 0..k2Son) {
                        val kutu = k1 + a * k2
                        if (kutu >= s.bins) break
                        val xr = rc[k2] - is2[k2]; val xi = rs[k2] + ic[k2]
                        genlik[kutu] = sqrt(xr * xr + xi * xi)
                    }
                }
                mel.fill(0f)
                for (e in s.satir.indices) mel[s.sutun[e]] += genlik[s.satir[e]] * s.deger[e]
                for (m in 0 until MEL) out[ofset + m * wp + k + 1] = ln(mel[m] + 1e-8f)
            }
        }

        private fun relu(a: FloatArray) { for (i in a.indices) if (a[i] < 0f) a[i] = 0f }

        /**
         * 2B evrişim. Düzen [kanal][p + H + p][wp]: frekansta [p] sıfır satır, zamanda iki yanda sıfır sütun
         * (wp = t + 2); bu dolgular ONNX'teki evrişim dolgusunun yerini tutar, böylece her dokunuş bütün düzlemde geçerli
         * ve bir çıkış kanalının bütün (giriş kanalı, çekirdek satırı, çekirdek sütunu) dokunuşları 4'lü öbeklerle tek
         * uzun döngüde toplanır (vektörleşebilir; çıkışı 4 dokunuşta bir okuyup yazar). Çıkışın dolgu sütunları sonunda
         * sıfırlanır. Toplama sırası ONNX Runtime'ınkinden farklı (float32 yuvarlaması; altın test sınırı içinde).
         */
        private fun evris(inp: FloatArray, h: Int, p: Int, wp: Int, k: Katman): FloatArray {
            val ho = h + k.ustDolgu + k.altDolgu - k.genisleme * (k.kh - 1)
            require(p >= k.ustDolgu && p >= k.altDolgu) { "dolgu yetersiz" }
            val hp = h + 2 * p; val hop = ho + 2 * p
            val out = FloatArray(k.o * hop * wp)
            val solDolgu = (k.kw - 1) / 2
            val kc = k.c; val kh = k.kh; val kw = k.kw; val w = k.w
            val agirlik = FloatArray(kc * kh * kw + 3)
            val kayma = IntArray(kc * kh * kw + 3)
            for (o in 0 until k.o) {
                val ob = o * hop * wp
                val bas = ob + p * wp + 1
                val son = ob + (p + ho - 1) * wp + wp - 1
                out.fill(k.b[o], bas, son)
                // Dokunuşlar: çıkış indisi q için giriş indisi q + kayma
                var n = 0
                for (c in 0 until kc) for (i in 0 until kh) for (j in 0 until kw) {
                    val wv = w[((o * kc + c) * kh + i) * kw + j]
                    if (wv == 0f) continue
                    agirlik[n] = wv
                    kayma[n] = c * hp * wp + (i * k.genisleme - k.ustDolgu) * wp + (j - solDolgu) - ob
                    n++
                }
                var d = 0
                while (d + 4 <= n) {
                    val w0 = agirlik[d]; val w1 = agirlik[d + 1]; val w2 = agirlik[d + 2]; val w3 = agirlik[d + 3]
                    val k0 = kayma[d]; val k1 = kayma[d + 1]; val k2 = kayma[d + 2]; val k3 = kayma[d + 3]
                    for (q in bas until son) out[q] += w0 * inp[q + k0] + w1 * inp[q + k1] + w2 * inp[q + k2] + w3 * inp[q + k3]
                    d += 4
                }
                while (d < n) {
                    val w0 = agirlik[d]; val k0 = kayma[d]
                    for (q in bas until son) out[q] += w0 * inp[q + k0]
                    d++
                }
                for (r in p until p + ho) { out[ob + r * wp] = 0f; out[ob + r * wp + wp - 1] = 0f }
            }
            return out
        }

        /** Frekans dolgusu: gövde (en büyük genişlemeli dolgu 54) ve baş. */
        private const val P = 54
        private const val P2 = 2
        private const val MEL = 128
        private const val PERDE = 95
    }

    private fun base64Coz(parcalar: Array<String>, bayt: Int): ByteArray {
        val tablo = IntArray(128) { -1 }
        val abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        for (i in abc.indices) tablo[abc[i].code] = i
        val out = ByteArray(bayt)
        var n = 0; var tampon = 0; var bit = 0
        for (p in parcalar) for (ch in p) {
            if (ch == '=') continue
            tampon = (tampon shl 6) or tablo[ch.code]
            bit += 6
            if (bit >= 8) { bit -= 8; out[n++] = (tampon shr bit).toByte(); tampon = tampon and ((1 shl bit) - 1) }
        }
        check(n == bayt) { "SwiftF0 ağırlıkları bozuk: $n / $bayt bayt" }
        return out
    }
}

/**
 * SwiftF0 akışı (swift-f0 `PitchStream`): [besle] ile blok blok beslenir, kesinleşen kareleri döndürür; [bitir] kalanları
 * verir. Her [besle], son [SwiftF0.SOL_KARE] kare + yeni kareler + [SwiftF0.ILERI_BAKIS_KARE] kare üzerinde ağı yeniden
 * çalıştırır: küçük bloklarda hesap payı büyür (16 ms blokta ~22 kare / 1 yeni kare; 256 ms blokta ~37 / 16).
 * Gecikme [SwiftF0.GECIKME_MS]. Tek iş parçacığından kullanılmalı.
 */
class SwiftF0Akis internal constructor(fmin: Double, fmax: Double) {
    private val alt: Double
    private val ust: Double
    init { val (a, u) = SwiftF0.aralik(fmin, fmax); alt = a; ust = u }

    private var tampon = FloatArray(0)
    private var uzunluk = 0
    private var taban = 0 // tampon[0]'ın akıştaki kare indisi
    private var verilen = 0
    private var sr = 0
    private var ornekleyici: YenidenOrnekleyici? = null
    private var kapandi = false

    /** Yeni ses bloğu (mono, [sr] Hz; akış boyunca aynı kalmalı). */
    fun besle(ses: FloatArray, sr: Int): SwiftF0Sonuc {
        check(!kapandi) { "akış bitti" }
        require(sr > 0) { "örnekleme hızı pozitif olmalı" }
        if (this.sr == 0) {
            this.sr = sr
            if (sr != SwiftF0.ORNEKLEME) ornekleyici = YenidenOrnekleyici(sr, SwiftF0.ORNEKLEME)
        } else require(sr == this.sr) { "örnekleme hızı akış içinde değişemez" }
        ekle(ornekleyici?.isle(ses) ?: ses)
        return cikar(son = false)
    }

    /** Kalan kareler; sonra akış kapanır. */
    fun bitir(): SwiftF0Sonuc {
        check(!kapandi) { "akış bitti" }
        ornekleyici?.let { ekle(it.bitir()) }
        val r = cikar(son = true)
        kapandi = true
        return r
    }

    private fun ekle(x: FloatArray) {
        if (uzunluk + x.size > tampon.size) tampon = tampon.copyOf(maxOf(tampon.size * 2, uzunluk + x.size, 4096))
        x.copyInto(tampon, uzunluk)
        uzunluk += x.size
    }

    private fun cikar(son: Boolean): SwiftF0Sonuc {
        val ilk = verilen - taban
        var mevcut = uzunluk / SwiftF0.HOP
        if (son && taban == 0 && mevcut == 0 && uzunluk > 0) mevcut = 1
        val sonKare = if (son) mevcut else mevcut - SwiftF0.ILERI_BAKIS_KARE
        val sonuc = if (sonKare > ilk) {
            val r = SwiftF0.calistir(tampon, 0, uzunluk, alt, ust)
            SwiftF0.kes(r, ilk, sonKare, verilen)
        } else SwiftF0Sonuc.BOS
        verilen += sonuc.size
        if (son) {
            uzunluk = 0
        } else {
            val at = max(0, verilen - SwiftF0.SOL_KARE) - taban
            if (at > 0) {
                tampon.copyInto(tampon, 0, at * SwiftF0.HOP, uzunluk)
                uzunluk -= at * SwiftF0.HOP
                taban += at
            }
        }
        return sonuc
    }
}
