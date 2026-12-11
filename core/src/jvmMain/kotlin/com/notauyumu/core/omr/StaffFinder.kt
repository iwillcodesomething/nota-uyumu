package com.notauyumu.core.omr

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 8 bit gri tonlamalı görüntü (0 = siyah, 255 = beyaz), satır öncelikli. */
class GrayImage(val width: Int, val height: Int, val pixels: ByteArray) {
    init { require(pixels.size == width * height) }
    operator fun get(x: Int, y: Int): Int = pixels[y * width + x].toInt() and 0xFF

    /** Çift doğrusal örnekleme; dışarısı beyaz. */
    fun sample(x: Double, y: Double): Int {
        if (x < 0 || y < 0 || x > width - 1 || y > height - 1) return 255
        val x0 = x.toInt(); val y0 = y.toInt()
        val x1 = minOf(width - 1, x0 + 1); val y1 = minOf(height - 1, y0 + 1)
        val tx = x - x0; val ty = y - y0
        val v = (this[x0, y0] * (1 - tx) + this[x1, y0] * tx) * (1 - ty) + (this[x0, y1] * (1 - tx) + this[x1, y1] * tx) * ty
        return v.roundToInt()
    }

    /** Alan ortalamalı (küçültmede) / çift doğrusal (büyütmede) yeniden boyutlandırma. */
    fun resized(w: Int, h: Int): GrayImage {
        if (w == width && h == height) return this
        val out = ByteArray(w * h)
        val sx = width.toDouble() / w
        val sy = height.toDouble() / h
        if (sx >= 1.0 && sy >= 1.0) {
            // K-101: sütun aralıkları bir kez (aynı aritmetik)
            val xs0 = IntArray(w) { (it * sx).toInt() }
            val xs1 = IntArray(w) { minOf(width, maxOf(xs0[it] + 1, ((it + 1) * sx).toInt())) }
            for (y in 0 until h) {
                val y0 = (y * sy).toInt(); val y1 = minOf(height, maxOf(y0 + 1, ((y + 1) * sy).toInt()))
                for (x in 0 until w) {
                    val x0 = xs0[x]; val x1 = xs1[x]
                    var s = 0
                    for (yy in y0 until y1) { val row = yy * width; for (xx in x0 until x1) s += pixels[row + xx].toInt() and 0xFF }
                    out[y * w + x] = (s / ((y1 - y0) * (x1 - x0))).toByte()
                }
            }
        } else {
            // K-101: [sample] ile aynı aritmetik; sütunların örnek konumu ve ağırlığı bir kez, satırınki satır başına
            val xs0 = IntArray(w); val xs1 = IntArray(w); val txs = DoubleArray(w)
            for (x in 0 until w) {
                val fx = ((x + 0.5) * sx - 0.5).coerceIn(0.0, width - 1.0)
                val x0 = fx.toInt(); xs0[x] = x0; xs1[x] = minOf(width - 1, x0 + 1); txs[x] = fx - x0
            }
            for (y in 0 until h) {
                val fy = ((y + 0.5) * sy - 0.5).coerceIn(0.0, height - 1.0)
                val y0 = fy.toInt(); val y1 = minOf(height - 1, y0 + 1); val ty = fy - y0
                val r0 = y0 * width; val r1 = y1 * width; val o = y * w
                for (x in 0 until w) {
                    val x0 = xs0[x]; val x1 = xs1[x]; val tx = txs[x]
                    val v = ((pixels[r0 + x0].toInt() and 0xFF) * (1 - tx) + (pixels[r0 + x1].toInt() and 0xFF) * tx) * (1 - ty) +
                        ((pixels[r1 + x0].toInt() and 0xFF) * (1 - tx) + (pixels[r1 + x1].toInt() and 0xFF) * tx) * ty
                    out[o + x] = v.roundToInt().toByte()
                }
            }
        }
        return GrayImage(w, h, out)
    }

    fun toWidth(target: Int): GrayImage = resized(target, (height.toLong() * target / width).toInt().coerceAtLeast(1))
}

/**
 * Bulunan bir porte. Sayfa kıvrık ya da eğik olabileceği için üst/alt çizgi konumu
 * x'e göre değişir: [xs] noktalarında [tops]/[bottoms] ölçülmüştür, arası doğrusal.
 */
/** Bir portenin sistem içindeki düzeni; bkz. [StaffFinder.layout]. */
data class StaffLayout(val connectedBelow: Double, val startUnits: Double, val barlines: Int = 0)

class Staff(val xs: DoubleArray, val tops: DoubleArray, val bottoms: DoubleArray, val unit: Double, val x0: Int, val x1: Int) {
    private fun interp(arr: DoubleArray, x: Double): Double {
        if (xs.size == 1) return arr[0]
        // Uçlarda en yakın iki noktadan doğrusal uzatma (eğim sınırlı)
        if (x <= xs[0]) { val k = ((arr[1] - arr[0]) / (xs[1] - xs[0])).coerceIn(-0.15, 0.15); return arr[0] + k * (x - xs[0]) }
        if (x >= xs.last()) { val n = xs.size; val k = ((arr[n - 1] - arr[n - 2]) / (xs[n - 1] - xs[n - 2])).coerceIn(-0.15, 0.15); return arr[n - 1] + k * (x - xs[n - 1]) }
        var i = 1
        while (xs[i] < x) i++
        val t = (x - xs[i - 1]) / (xs[i] - xs[i - 1])
        return arr[i - 1] * (1 - t) + arr[i] * t
    }
    fun top(x: Double) = interp(tops, x)
    fun bottom(x: Double) = interp(bottoms, x)
    val midY: Double get() = (top((x0 + x1) / 2.0) + bottom((x0 + x1) / 2.0)) / 2
}

/**
 * Nota sayfalarında (dijital PDF ya da telefon fotoğrafı) porteleri bulur:
 * ışık dengeleme → eğiklik düzeltme → şeritler hâlinde çizgi arama → şeritleri birleştirme.
 */
object StaffFinder {
    const val PAGE_WIDTH = 1920

    /**
     * K-097 (DENEYSEL, varsayılan kapalı; `docs/olcumler/v6-porte-onkayit.md`): düşük çözünürlük / telefon fotoğrafında
     * porte bulma yedekleri. Hepsi kapalıyken [sayfaPorteleri] = preparePage sonucu + [find] + [systems] (bugünkü yol).
     * Açıkken yedek yol yalnız bugünkü yoldan kesin olarak daha çok porte bulursa seçilir (eşitlikte bugünkü yol).
     * [yedekKoyulastirma] (P1): soluk çizgiler için koyulaştırılmış sayfa ([koyulastir]) üstünde aynı arama.
     */
    @Volatile var yedekKoyulastirma = false
    /** P1 koyulaştırma üsleri (v' = 255·(v/255)^γ); her biri ayrı denenir, en çok porte bulan seçilir. */
    @Volatile var koyulastirmaUsleri = listOf(2.0, 3.0)
    /**
     * [yedekEgim] (P2, P1 üstüne): yedek aramada her şerit [egimler] eğimlerinde (piksel/piksel) kaydırılarak taranır,
     * en çok porte veren eğim alınır (telefonda perspektif ve kâğıt eğriliği yüzünden porte sayfa eğikliği
     * düzeltildikten sonra da yerel olarak eğik kalır; 80 px şeritte çizgi satırı kaplamıyor). Koyulaştırılmamış sayfa
     * da eğimli yedekle denenir.
     */
    @Volatile var yedekEgim = false
    @Volatile var egimler = listOf(-0.08, -0.06, -0.04, -0.02, 0.0, 0.02, 0.04, 0.06, 0.08)
    /**
     * [yedekSistemEgim] (P3, P2 üstüne): yedek yolda sistem çizgisi (portelerin sol başındaki dikey çizgi) portenin
     * kendi eğimine dik de aranır (eğim portenin üst çizgisinden ölçülür; bugünkü yol yalnız ±0,03 dener, onlar da kalır).
     */
    @Volatile var yedekSistemEgim = false
    /**
     * K-100 (DENEYSEL, varsayılan kapalı; `docs/olcumler/v6-sistem-onkayit.md`): sistem gruplaması. Yalnız bağlantıyla
     * bulunan sistemlerin boyları birbirinden farklıysa (tutarsız gruplama) gruplama yeniden yapılır; yeni gruplamanın
     * farklı boy sayısı kesin olarak azsa o alınır. Sistemler tutarlıyken çıktı değişmez.
     * [sistemSolBas] (S1): yeniden gruplamada her portenin sol başı [solBas] ile düzeltilir (iz, köşeli ayraç / sayfa
     * kenarı / kâğıt dışı dokuya taşmış olabilir); sistem çizgisi ve 4 birim kapısı bu başa göre.
     */
    @Volatile var sistemSolBas = false
    /** [sistemPerspektif] (S2, S1 üstüne): sistem çizgisi iki portenin düzeltilmiş sol başlarını birleştiren eğimde de aranır. */
    @Volatile var sistemPerspektif = false

    /** Bir sayfanın porte bulma sonucu; [page] sonraki her adımda (model girdisi, düzen, işaretler) kullanılacak görüntü. */
    class SayfaPorte(val page: GrayImage, val staves: List<Staff>, val systems: List<List<Staff>>)

    /** Hazırlanmış sayfada porteler ve sistemler; yedekler kapalıyken bugünkü yol. */
    fun sayfaPorteleri(page: GrayImage): SayfaPorte {
        // K-101: koyu piksel dizini görüntü başına bir kez; koyulaştırılmış sayfa üs başına bir kez (iki deneme paylaşır)
        val dizin = koyuDizin(page)
        val staves = find(page, 24, false, dizin)
        var best = SayfaPorte(page, staves, systems(page, staves))
        val denemeler = ArrayList<Pair<Double, Boolean>>() // (γ, eğimli); γ = 1: koyulaştırmasız
        if (yedekEgim) denemeler += 1.0 to true
        if (yedekKoyulastirma) for (g in koyulastirmaUsleri) { denemeler += g to false; if (yedekEgim) denemeler += g to true }
        var sonG = Double.NaN; var sonP = page; var sonDizin = dizin
        val kagit by lazy { kagitDuzeyi(page) }
        for ((g, egimli) in denemeler) {
            if (g != sonG) {
                sonG = g
                sonP = if (g == 1.0) page else koyulastir(page, g, kagit)
                sonDizin = if (g == 1.0) dizin else koyuDizin(sonP)
            }
            val p = sonP
            val st = find(p, 24, egimli, sonDizin)
            if (st.size > best.staves.size && makul(p, st)) runCatching { SayfaPorte(p, st, systems(p, st, egimli = yedekSistemEgim)) }.getOrNull()?.let { best = it }
        }
        return best
    }

    /**
     * Yedek yolun sonucu bir nota sayfası gibi mi: porte aralıkları birbirine yakın (en büyük / en küçük ≤ 1,3) ve hiçbir
     * iki porte üst üste binmiyor (alttakinin üstü, üsttekinin altından en az bir aralık aşağıda); porteler sayfanın
     * içinde. Kâğıt dokusu ya da gölge koyulaşınca çıkan sahte "porteler" bu şartları bozar.
     */
    fun makul(img: GrayImage, st: List<Staff>): Boolean {
        if (st.isEmpty()) return false
        val u = st.map { it.unit }
        if (u.max() > 1.3 * u.min()) return false
        for (s in st) for (x in listOf(s.x0, (s.x0 + s.x1) / 2, s.x1)) {
            if (s.top(x.toDouble()) < 0 || s.bottom(x.toDouble()) > img.height - 1) return false
        }
        for (k in 1 until st.size) {
            val a = st[k - 1]; val b = st[k]
            if (a.x1 < b.x0 || b.x1 < a.x0) continue
            val x = (maxOf(a.x0, b.x0) + minOf(a.x1, b.x1)) / 2.0
            if (b.top(x) - a.bottom(x) < b.unit) return false
        }
        return true
    }

    /**
     * Kâğıt beyaza çekilir (sayfanın %60'lık dilimi 255 sayılır), sonra v' = 255·(v/255)^γ (γ > 1 griyi koyulaştırır,
     * beyazı korur).
     */
    fun koyulastir(img: GrayImage, gamma: Double): GrayImage = koyulastir(img, gamma, kagitDuzeyi(img))

    /** [koyulastir]'ın kâğıt düzeyi: %60 dilimi, en az 128 (K-101: üsler arasında paylaşılır). */
    private fun kagitDuzeyi(img: GrayImage): Int {
        val hist = IntArray(256); for (b in img.pixels) hist[b.toInt() and 0xFF]++
        var acc = 0L; var kagit = 0
        while (kagit < 255 && acc + hist[kagit] < img.pixels.size * 0.6) { acc += hist[kagit]; kagit++ }
        return kagit.coerceAtLeast(128)
    }

    private fun koyulastir(img: GrayImage, gamma: Double, kagit: Int): GrayImage {
        val lut = ByteArray(256) { v -> (255.0 * Math.pow(minOf(1.0, v / kagit.toDouble()), gamma)).roundToInt().coerceIn(0, 255).toByte() }
        val out = ByteArray(img.pixels.size)
        for (i in out.indices) out[i] = lut[img.pixels[i].toInt() and 0xFF]
        return GrayImage(img.width, img.height, out)
    }
    /** İnce, döndürülmüş ya da bulanık çizgiler griye döner; çizgi aramada daha cömert eşik. */
    private const val LINE_DARK = 215

    /** Sayfayı modele hazırlar: genişlik 1920'ye, ışık dengelenir, eğiklik düzeltilir. */
    fun preparePage(input: GrayImage): GrayImage {
        val img = if (input.width != PAGE_WIDTH) input.toWidth(PAGE_WIDTH) else input
        val flat = flattenIllumination(img)
        val angle = estimateSkew(flat)
        return if (abs(angle) < 0.05) flat else rotate(flat, angle)
    }

    /** Arka planı (büyük kutu ortalaması) bölerek gölge ve ışık farkını giderir. */
    fun flattenIllumination(img: GrayImage, radius: Int = 25): GrayImage {
        val w = img.width; val h = img.height
        // Arka plan: kapanma benzeri — önce yerel en açık değer (max) ile mürekkebi sil, sonra ortala
        val bright = boxMax(img, radius / 3)
        val bg = boxMean(bright, radius)
        // G7 §4.4: ara değerler 0..255; bayt dizisi (Int dizisi 4 kat yer tutuyordu) ve sonuç aynı diziye yazılır
        val v0s = ByteArray(w * h)
        val hist = IntArray(256)
        // K-101: min(255, g·255 / b) tablodan (b = 1..255, g = 0..255; aynı tamsayı aritmetiği, değer çifti başına bir kez)
        val bol = ByteArray(256 * 256)
        for (b in 1..255) for (g in 0..255) bol[(b shl 8) or g] = minOf(255, g * 255 / b).toByte()
        val px = img.pixels; val bp = bg.pixels
        for (i in 0 until w * h) {
            val b = maxOf(1, bp[i].toInt() and 0xFF)
            val v0 = bol[(b shl 8) or (px[i].toInt() and 0xFF)].toInt() and 0xFF
            v0s[i] = v0.toByte(); hist[v0]++
        }
        // Kâğıt beyaz kalır, mürekkep koyulaşır (ince çizgiler kaybolmasın). Soluk fotoğraflarda (gri mürekkep,
        // bulanık çizgi) kazanç, en koyu %1'lik mürekkep siyaha yakın olacak kadar artırılır.
        var acc = 0L; var p1 = 0
        while (p1 < 255 && acc + hist[p1] < (w.toLong() * h) / 100) { acc += hist[p1]; p1++ }
        val gain = ((255.0 - 40) / maxOf(1, 255 - p1)).coerceIn(1.3, 3.0)
        // K-101: aynı ifade değer başına bir kez (tablo)
        val kaz = ByteArray(256) { v -> (255 - ((255 - v) * gain).toInt()).coerceIn(0, 255).toByte() }
        for (i in 0 until w * h) v0s[i] = kaz[v0s[i].toInt() and 0xFF]
        return GrayImage(w, h, v0s)
    }

    private fun boxMean(img: GrayImage, r: Int): GrayImage {
        val w = img.width; val h = img.height
        // G7 §4.4: toplamlar 255·w·h'yi aşmaz; Int'e sığıyorsa Long yerine Int (1920 px sayfada 42 MB → 21 MB)
        if (255L * w * h < Int.MAX_VALUE) return boxMeanInt(img, r)
        val integral = LongArray((w + 1) * (h + 1))
        for (y in 0 until h) { var row = 0L; for (x in 0 until w) { row += img[x, y]; integral[(y + 1) * (w + 1) + x + 1] = integral[y * (w + 1) + x + 1] + row } }
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val y0 = maxOf(0, y - r); val y1 = minOf(h, y + r + 1)
            for (x in 0 until w) {
                val x0 = maxOf(0, x - r); val x1 = minOf(w, x + r + 1)
                val s = integral[y1 * (w + 1) + x1] - integral[y0 * (w + 1) + x1] - integral[y1 * (w + 1) + x0] + integral[y0 * (w + 1) + x0]
                out[y * w + x] = (s / ((x1 - x0) * (y1 - y0))).toInt().toByte()
            }
        }
        return GrayImage(w, h, out)
    }

    private fun boxMeanInt(img: GrayImage, r: Int): GrayImage {
        val w = img.width; val h = img.height; val px = img.pixels
        val w1 = w + 1
        val integral = IntArray(w1 * (h + 1))
        for (y in 0 until h) {
            var row = 0; val src = y * w; val ust = y * w1 + 1; val alt = (y + 1) * w1 + 1
            for (x in 0 until w) { row += px[src + x].toInt() and 0xFF; integral[alt + x] = integral[ust + x] + row }
        }
        // K-101: sütun sınırları bir kez; aynı tamsayı aritmetiği
        val xa = IntArray(w) { maxOf(0, it - r) }; val xb = IntArray(w) { minOf(w, it + r + 1) }
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val y0 = maxOf(0, y - r); val y1 = minOf(h, y + r + 1)
            val o0 = y0 * w1; val o1 = y1 * w1; val dy = y1 - y0; val o = y * w
            for (x in 0 until w) {
                val x0 = xa[x]; val x1 = xb[x]
                val s = integral[o1 + x1] - integral[o0 + x1] - integral[o1 + x0] + integral[o0 + x0]
                out[o + x] = (s / ((x1 - x0) * dy)).toByte()
            }
        }
        return GrayImage(w, h, out)
    }

    /**
     * Yatayda sonra dikeyde ±[r] penceresinde en büyük (pencere görüntüyle kırpılır). K-101: kayan en büyük
     * (van Herk / Gil-Werman, piksel başına sabit iş); pencere dışı 0 sayılır, değerler ≥ 0 olduğundan sonuç kırpılmış
     * pencereninkiyle aynı.
     */
    private fun boxMax(img: GrayImage, r: Int): GrayImage {
        val w = img.width; val h = img.height; val px = img.pixels
        val tmp = ByteArray(w * h); val out = ByteArray(w * h)
        val pw = 2 * r + 1
        // Yatay: dolgulu satırda blok önek (g) ve blok sonek (s) en büyükleri; pencere [x, x + 2r] = max(s[x], g[x + 2r])
        val n = w + 2 * r
        val pad = IntArray(n); val g = IntArray(n); val s = IntArray(n)
        for (y in 0 until h) {
            val row = y * w
            for (j in 0 until n) { val x = j - r; pad[j] = if (x in 0 until w) px[row + x].toInt() and 0xFF else 0 }
            var b = 0
            while (b < n) {
                val e = minOf(n, b + pw) - 1
                g[b] = pad[b]; for (j in b + 1..e) g[j] = maxOf(g[j - 1], pad[j])
                s[e] = pad[e]; for (j in e - 1 downTo b) s[j] = maxOf(s[j + 1], pad[j])
                b += pw
            }
            for (x in 0 until w) tmp[row + x] = maxOf(s[x], g[x + pw - 1]).toByte()
        }
        // Dikey: aynısı satır blokları üstünde (dolgulu satır j = y + r); blok b'nin sonekleri ve b+1'in önekleri
        val sb = IntArray(pw * w); val gb = IntArray(pw * w)
        fun satir(j: Int, hedef: IntArray, o: Int, onceki: Int) {
            val y = j - r; val ho = o * w
            if (y in 0 until h) {
                val ro = y * w
                if (onceki < 0) for (x in 0 until w) hedef[ho + x] = tmp[ro + x].toInt() and 0xFF
                else { val po = onceki * w; for (x in 0 until w) hedef[ho + x] = maxOf(hedef[po + x], tmp[ro + x].toInt() and 0xFF) }
            } else {
                if (onceki < 0) java.util.Arrays.fill(hedef, ho, ho + w, 0)
                else System.arraycopy(hedef, onceki * w, hedef, ho, w)
            }
        }
        var bs = 0
        while (bs < h) {
            for (o in pw - 1 downTo 0) satir(bs + o, sb, o, if (o == pw - 1) -1 else o + 1)
            for (o in 0 until pw - 1) satir(bs + pw + o, gb, o, if (o == 0) -1 else o - 1)
            for (o in 0 until pw) {
                val y = bs + o; if (y >= h) break
                val yo = y * w; val so = o * w
                if (o == 0) for (x in 0 until w) out[yo + x] = sb[x].toByte()
                else { val go = (o - 1) * w; for (x in 0 until w) out[yo + x] = maxOf(sb[so + x], gb[go + x]).toByte() }
            }
            bs += pw
        }
        return GrayImage(w, h, out)
    }

    /** Yatay izdüşümün keskinliğini en büyüten açı (derece, ±8°). */
    fun estimateSkew(img: GrayImage): Double {
        // K-101: noktalar kutulanmadan (IntArray, x ve y ayrı); seçim ve aritmetik aynı
        val step = 2
        var sayi = 0
        for (y in 0 until img.height step step) for (x in 0 until img.width step step) if (img[x, y] < 150) sayi++
        if (sayi < 100) return 0.0
        val atla = if (sayi > 120_000) sayi / 120_000 + 1 else 1
        val m = (sayi + atla - 1) / atla
        val px = IntArray(m); val py = IntArray(m)
        var i = 0; var k = 0
        for (y in 0 until img.height step step) for (x in 0 until img.width step step) if (img[x, y] < 150) {
            if (i % atla == 0) { px[k] = x; py[k] = y; k++ }
            i++
        }
        fun score(deg: Double): Double {
            val a = deg * PI / 180; val s = sin(a); val c = cos(a)
            val hist = IntArray(img.height * 2 + 10)
            val off = img.height / 2
            for (j in 0 until m) { val x = px[j]; val y = py[j]; val yy = (-x * s + y * c).roundToInt() + off; if (yy in hist.indices) hist[yy]++ }
            var sq = 0.0; for (v in hist) sq += v.toDouble() * v; return sq
        }
        var best = 0.0; var bs = score(0.0)
        var d = -8.0
        while (d <= 8.0) { val sc = score(d); if (sc > bs) { bs = sc; best = d }; d += 0.5 }
        var fine = best - 0.5
        while (fine <= best + 0.5) { val sc = score(fine); if (sc > bs) { bs = sc; best = fine }; fine += 0.1 }
        return best
    }

    fun rotate(img: GrayImage, deg: Double): GrayImage {
        val a = deg * PI / 180; val s = sin(a); val c = cos(a)
        val cx = img.width / 2.0; val cy = img.height / 2.0
        val out = ByteArray(img.width * img.height)
        for (y in 0 until img.height) for (x in 0 until img.width) {
            val dx = x - cx; val dy = y - cy
            out[y * img.width + x] = img.sample(cx + dx * c - dy * s, cy + dx * s + dy * c).toByte()
        }
        return GrayImage(img.width, img.height, out)
    }

    private class StripStaff(val top: Double, val bottom: Double, val unit: Double) { val mid get() = (top + bottom) / 2 }

    /**
     * K-101: koyu (< [LINE_DARK]) piksellerin sütun dizini: x sütununun koyu satırları [ys]'de [bas]`[x]` ..< [bas]`[x+1]`
     * (artan). Şerit taraması her eğimde bütün pikseller yerine yalnız koyu pikselleri sayar.
     */
    private class KoyuDizin(val bas: IntArray, val ys: IntArray)

    private fun koyuDizin(img: GrayImage): KoyuDizin {
        val w = img.width; val h = img.height; val px = img.pixels
        val bas = IntArray(w + 1)
        // sayım dalsız: v < LINE_DARK iken (v − LINE_DARK) negatif, işaret biti 1
        for (y in 0 until h) { val row = y * w; for (x in 0 until w) bas[x + 1] += ((px[row + x].toInt() and 0xFF) - LINE_DARK) ushr 31 }
        for (x in 0 until w) bas[x + 1] += bas[x]
        val ys = IntArray(bas[w]); val yer = bas.copyOf(w)
        for (y in 0 until h) { val row = y * w; for (x in 0 until w) if ((px[row + x].toInt() and 0xFF) < LINE_DARK) ys[yer[x]++] = y }
        return KoyuDizin(bas, ys)
    }

    /** P2: şeridi [egimler]in her birinde tarar; en çok porte veren (eşitlikte en düz) eğimin sonucu. */
    private fun stavesInStripEgimli(img: GrayImage, d: KoyuDizin, sx0: Int, sx1: Int): List<StripStaff> {
        var best = stavesInStrip(img, d, sx0, sx1)
        for (k in egimler.sortedBy { abs(it) }) {
            if (k == 0.0) continue
            val r = stavesInStrip(img, d, sx0, sx1, k)
            if (r.size > best.size) best = r
        }
        return best
    }

    /**
     * [egim]: şeridin ortasına göre y kayması (piksel/piksel); 0 bugünkü yol. Bulunan çizgiler şerit ortasındaki y'dir.
     * Satır y'de x sütununa bakılan satır `(y + egim·(x − xc)).roundToInt()`. K-101: sütunun kayması a = egim·(x − xc)
     * yarım tamsayıya 1e-9'dan yakın değilse bu, y + a.roundToInt()'e eşittir (|y| < 2^20'de y + a'nın yuvarlama hatası
     * < 2^-32); a tam olarak bir yarım tamsayıysa da eşittir (y + a kesin, yarımlar yukarı yuvarlanır). O zaman koyu
     * pikseller ([d]) kaydırılarak sayılır; öbür (yarım tamsayının hemen altı/üstü) sütunlar eski yoldan satır satır.
     */
    private fun stavesInStrip(img: GrayImage, d: KoyuDizin, sx0: Int, sx1: Int, egim: Double = 0.0): List<StripStaff> {
        val w = sx1 - sx0
        val h = img.height
        val dark = IntArray(h)
        val xc = (sx0 + sx1) / 2.0
        for (x in sx0 until sx1) {
            val a = if (egim == 0.0) 0.0 else egim * (x - xc)
            val n = a.roundToInt()
            val f = a + 0.5 - n
            if (egim == 0.0 || (h < (1 shl 20) && (a == n - 0.5 || (f > 1e-9 && f < 1 - 1e-9)))) {
                for (i in d.bas[x] until d.bas[x + 1]) { val y = d.ys[i] - n; if (y in 0 until h) dark[y]++ }
            } else {
                for (y in 0 until h) {
                    val yy = (y + egim * (x - xc)).roundToInt()
                    if (yy in 0 until h && (img.pixels[yy * img.width + x].toInt() and 0xFF) < LINE_DARK) dark[y]++
                }
            }
        }
        val lineRows = BooleanArray(h)
        // Porte çizgisi şeridin tamamını kaplar; yardımcı (ledger) çizgiler kısadır
        for (y in 0 until h) lineRows[y] = dark[y] >= 0.75 * w
        val lines = ArrayList<Double>()
        var y = 0
        while (y < img.height) {
            if (lineRows[y]) { val y0 = y; while (y < img.height && lineRows[y]) y++; if (y - y0 <= 8) lines += (y0 + y - 1) / 2.0 } else y++
        }
        val out = ArrayList<StripStaff>()
        var i = 0
        val gaps = DoubleArray(4)
        while (i + 4 < lines.size) {
            for (k in 0 until 4) gaps[k] = lines[i + k + 1] - lines[i + k]
            sirala4(gaps) // K-101: dizi ve sıralama listesiz (aynı değerler)
            val u = (gaps[1] + gaps[2]) / 2
            if (u in 4.0..60.0 && gaps[3] <= u * 1.3 && gaps[0] >= u * 0.7) { out += StripStaff(lines[i], lines[i + 4], u); i += 5 } else i++
        }
        return out
    }

    /** Dört elemanı artan sıraya dizer (aralıklar pozitif ve sonlu; sonuç sıralı listeninkiyle aynı). */
    private fun sirala4(a: DoubleArray) {
        for (i in 1 until 4) { val v = a[i]; var j = i - 1; while (j >= 0 && a[j] > v) { a[j + 1] = a[j]; j-- }; a[j + 1] = v }
    }

    fun find(img: GrayImage, strips: Int = 24, egimli: Boolean = false): List<Staff> = find(img, strips, egimli, koyuDizin(img))

    private fun find(img: GrayImage, strips: Int, egimli: Boolean, d: KoyuDizin): List<Staff> {
        val sw = img.width / strips
        val perStrip = (0 until strips).map { k -> if (egimli) stavesInStripEgimli(img, d, k * sw, (k + 1) * sw) else stavesInStrip(img, d, k * sw, (k + 1) * sw) }
        val centers = DoubleArray(strips) { k -> k * sw + sw / 2.0 }
        // Her şerit tohum olabilir (kısa son sistemler ve bazı şeritlerde kaçan porteler için);
        // en çok porte bulunan ve ortaya yakın şeritlerden başlanır.
        val order = (0 until strips).sortedWith(compareByDescending<Int> { perStrip[it].size }.thenBy { abs(it - strips / 2) })
        val used = HashSet<Pair<Int, Int>>()
        val result = ArrayList<Staff>()
        for (ref in order) for ((si, seed) in perStrip[ref].withIndex()) {
            if ((ref to si) in used) continue
            val found = arrayOfNulls<StripStaff>(strips)
            val foundIdx = IntArray(strips) { -1 }
            found[ref] = seed; foundIdx[ref] = si
            for (dir in listOf(-1, 1)) {
                var last = seed
                var k = ref + dir
                var misses = 0
                while (k in 0 until strips && misses < 4) {
                    val ci = perStrip[k].indices.filter { (k to it) !in used }.minByOrNull { abs(perStrip[k][it].mid - last.mid) }
                    val cand = ci?.let { perStrip[k][it] }
                    if (cand != null && abs(cand.mid - last.mid) < 2.5 * seed.unit && abs(cand.unit - last.unit) < 0.3 * seed.unit) {
                        found[k] = cand; foundIdx[k] = ci; last = cand; misses = 0
                    } else misses++
                    k += dir
                }
            }
            val idx = (0 until strips).filter { found[it] != null }
            if (idx.size < 2) continue
            idx.forEach { used += it to foundIdx[it] }
            val xs = idx.map { centers[it] }.toDoubleArray()
            val tops = idx.map { found[it]!!.top }.toDoubleArray()
            val bottoms = idx.map { found[it]!!.bottom }.toDoubleArray()
            val unit = idx.map { found[it]!!.unit }.sorted()[idx.size / 2]
            val st = traced(img, Staff(xs, tops, bottoms, unit, 0, img.width - 1))
            // Aynı porteyi ikinci kez ekleme (farklı şeritlerden tohumlanmış olabilir)
            if (result.none { o -> abs(o.midY - st.midY) < 2 * unit && o.x0 < st.x1 && st.x0 < o.x1 }) result += st
        }
        return result.sortedBy { it.midY }
    }

    /**
     * Beş çizginin çoğunun koyu olduğu bölgeyi ölçülmüş en dış şeritlerden iki yana takip eder.
     * Kıvrık sayfada çizgiler kenara doğru eğilebilir: yürürken dikey kayma her adımda yeniden
     * ölçülür ve izlenen noktalar porteye eklenir (sonraki düzleştirme de bu noktaları kullanır).
     */
    private fun traced(img: GrayImage, s: Staff): Staff {
        fun hits(x: Int, off: Double): Int {
            val t = s.top(x.toDouble()) + off; val b = s.bottom(x.toDouble()) + off
            var h = 0
            for (k in 0..4) {
                val ly = t + (b - t) * k / 4
                var dark = false
                for (dy in -1..1) { val yy = (ly + dy).roundToInt(); if (yy in 0 until img.height && img[x, yy] < LINE_DARK) { dark = true; break } }
                if (dark) h++
            }
            return h
        }
        val maxGap = (2 * s.unit).toInt().coerceAtLeast(4)
        val step = 40
        val extra = ArrayList<Triple<Double, Double, Double>>()
        fun walk(dir: Int): Int {
            var x = (if (dir < 0) s.xs.first() else s.xs.last()).toInt().coerceIn(0, img.width - 1)
            var lastGood = x; var gap = 0; var off = 0.0; var sinceMark = 0
            while (x in 0 until img.width) {
                var best = -1; var bestOff = off
                for (d in -2..2) { val o = off + d * 0.5; val h = hits(x, o); if (h > best || (h == best && abs(o - off) < abs(bestOff - off))) { best = h; bestOff = o } }
                if (best >= 4) {
                    off = bestOff; lastGood = x; gap = 0
                    if (++sinceMark >= step && abs(off) >= 1.0) {
                        extra += Triple(x.toDouble(), s.top(x.toDouble()) + off, s.bottom(x.toDouble()) + off); sinceMark = 0
                    }
                } else if (++gap > maxGap) break
                x += dir
            }
            return lastGood
        }
        val x0 = walk(-1); val x1 = walk(1)
        if (extra.isEmpty()) return Staff(s.xs, s.tops, s.bottoms, s.unit, x0, x1)
        val pts = (s.xs.indices.map { Triple(s.xs[it], s.tops[it], s.bottoms[it]) } + extra).sortedBy { it.first }
        return Staff(pts.map { it.first }.toDoubleArray(), pts.map { it.second }.toDoubleArray(), pts.map { it.third }.toDoubleArray(), s.unit, x0, x1)
    }

    /** İki porte sol kenarlarında dikey çizgiyle bağlıysa aynı sistemdedir. */
    fun systems(img: GrayImage, staves: List<Staff>, egimli: Boolean = false): List<List<Staff>> {
        if (staves.isEmpty()) return emptyList()
        val out = ArrayList<MutableList<Staff>>()
        out += mutableListOf(staves[0])
        for (k in 1 until staves.size) {
            if (connected(img, staves[k - 1], staves[k], egimli)) out.last() += staves[k] else out += mutableListOf(staves[k])
        }
        if (staves.size >= 4) {
            // Sistem çizgisi her yerde görülemeyebilir (soluk fotoğraf): bağlantıyla bulunan gruplar
            // tutarsızsa boşluklara göre gruplama denenir
            val sizes = out.map { it.size }.toSet()
            if (out.all { it.size == 1 } || sizes.size > 1) {
                val g = byGaps(staves)
                if (g != null && (g.map { it.size }.toSet().size < sizes.size || out.all { it.size == 1 })) return g
            }
        }
        if (sistemSolBas && out.size > 1 && out.map { it.size }.toSet().size > 1) {
            val yeni = solBasGruplama(img, staves, egimli)
            if (yeni.map { it.size }.toSet().size < out.map { it.size }.toSet().size) return yeni
        }
        return out
    }

    /** K-100 S1/S2: portelerin düzeltilmiş sol başlarıyla bağlantı gruplaması (bkz. [sistemSolBas]). */
    private fun solBasGruplama(img: GrayImage, staves: List<Staff>, egimli: Boolean): List<List<Staff>> {
        val bas = staves.map { solBas(img, it) }
        val out = ArrayList<MutableList<Staff>>()
        out += mutableListOf(staves[0])
        for (k in 1 until staves.size) {
            if (connectedBas(img, staves[k - 1], staves[k], bas[k - 1], bas[k], egimli)) out.last() += staves[k] else out += mutableListOf(staves[k])
        }
        return out
    }

    /**
     * Portenin gerçek sol başı: izin bulduğu x0'dan sağa doğru ilk "yalnız çizgi" sütun dizisi (beş çizgiden en az dördü
     * koyu, dört aralık ortasından en az üçü açık; en az 3 ardışık sütun). Köşeli ayraç, sistem çizgisi, sayfa kenarı ve
     * kâğıt dışı doku aralıkları da koyulaştırdığı için atlanır. 15 birim içinde bulunmazsa x0.
     */
    fun solBas(img: GrayImage, s: Staff): Int {
        val son = minOf(s.x1, s.x0 + (15 * s.unit).toInt(), img.width - 1)
        var dizi = 0
        for (x in maxOf(0, s.x0)..son) {
            val t = s.top(x.toDouble()); val b = s.bottom(x.toDouble())
            var cizgi = 0; var acik = 0
            for (k in 0..8) {
                val ly = t + (b - t) * k / 8
                if (k % 2 == 0) {
                    var d = false
                    for (dy in -1..1) { val yy = (ly + dy).roundToInt(); if (yy in 0 until img.height && img[x, yy] < LINE_DARK) { d = true; break } }
                    if (d) cizgi++
                } else {
                    val yy = ly.roundToInt()
                    if (yy in 0 until img.height && img[x, yy] >= LINE_DARK) acik++
                }
            }
            if (cizgi >= 4 && acik >= 3) { if (++dizi >= 3) return x - 2 } else dizi = 0
        }
        return s.x0
    }

    private fun connectedBas(img: GrayImage, a: Staff, b: Staff, sa: Int, sb: Int, egimli: Boolean): Boolean {
        if (abs(sa - sb) > 4 * a.unit) return false
        val temel = doubleArrayOf(-0.03, -0.015, 0.0, 0.015, 0.03)
        var egimler = temel.toList()
        if (egimli) {
            val d = 10 * a.unit
            val k = (a.top(a.x0 + d) - a.top(a.x0.toDouble())) / d
            egimler = egimler + temel.map { it - k }
        }
        if (sistemPerspektif) {
            val dy = b.top(sb.toDouble()) - a.top(sa.toDouble())
            if (dy > 0) { val e = (sb - sa) / dy; egimler = egimler + listOf(e - 0.015, e, e + 0.015) }
        }
        val eg = egimler.fold(ArrayList<Double>()) { l, e -> if (l.none { abs(it - e) < 0.005 }) l += e; l }
        val xFrom = maxOf(0, minOf(sa, sb) - (2 * a.unit).toInt())
        val xTo = minOf(img.width - 1, maxOf(sa, sb) + (2 * a.unit).toInt())
        for (x in xFrom..xTo) {
            val y0 = a.bottom(x.toDouble()).toInt() + 2; val y1 = b.top(x.toDouble()).toInt() - 2
            if (y1 <= y0) return true
            for (slope in eg) {
                var dark = 0
                for (yy in y0..y1) {
                    val cx = x + slope * (yy - y0)
                    var d = false
                    for (dx in -1..1) { val xx = (cx + dx).roundToInt(); if (xx in 0 until img.width && img[xx, yy] < LINE_DARK) d = true }
                    if (d) dark++
                }
                if (dark >= 0.85 * (y1 - y0 + 1)) return true
            }
        }
        return false
    }

    /**
     * Yedek yöntem: sistem çizgisi görülemezse porteler arası boşluklara bakılır. Sistem
     * içindeki boşluklar sistemler arasındakilerden belirgin biçimde küçüktür.
     */
    private fun byGaps(staves: List<Staff>): List<List<Staff>>? {
        val gaps = (1 until staves.size).map { k ->
            val x = (staves[k].x0 + staves[k].x1) / 2.0
            (staves[k].top(x) - staves[k - 1].bottom(x)) / staves[k].unit
        }
        val small = gaps.min(); val large = gaps.max()
        if (large < small * 1.4 || large - small < 2.0) return null
        val threshold = (small + large) / 2
        val out = ArrayList<MutableList<Staff>>()
        out += mutableListOf(staves[0])
        for (k in 1 until staves.size) if (gaps[k - 1] < threshold) out.last() += staves[k] else out += mutableListOf(staves[k])
        // Tutarlılık: sistemlerin çoğu aynı sayıda porte içermeli
        val common = out.groupingBy { it.size }.eachCount().maxBy { it.value }
        return if (common.key >= 2 && common.value * 2 >= out.size) out else null
    }

    private fun connected(img: GrayImage, a: Staff, b: Staff, egimli: Boolean = false): Boolean {
        if (abs(a.x0 - b.x0) > 4 * a.unit) return false
        // P3: bugünkü eğimlere ek olarak portenin eğimine dik çizgi (y bir artınca x −k kayar) ve çevresi
        val temel = doubleArrayOf(-0.03, -0.015, 0.0, 0.015, 0.03)
        val egimler = if (!egimli) temel else {
            val d = 10 * a.unit
            val k = (a.top(a.x0 + d) - a.top(a.x0.toDouble())) / d
            temel + temel.map { it - k }.filter { e -> temel.none { abs(it - e) < 0.005 } }
        }
        val xFrom = maxOf(0, minOf(a.x0, b.x0) - (2 * a.unit).toInt())
        val xTo = minOf(img.width - 1, maxOf(a.x0, b.x0) + (2 * a.unit).toInt())
        for (x in xFrom..xTo) {
            val y0 = a.bottom(x.toDouble()).toInt() + 2; val y1 = b.top(x.toDouble()).toInt() - 2
            if (y1 <= y0) return true
            // Fotoğrafta çizgi hafif eğik olabilir: her eğim için ayrı dene
            for (slope in egimler) {
                var dark = 0
                for (yy in y0..y1) {
                    val cx = x + slope * (yy - y0)
                    var d = false
                    for (dx in -1..1) { val xx = (cx + dx).roundToInt(); if (xx in 0 until img.width && img[xx, yy] < LINE_DARK) d = true }
                    if (d) dark++
                }
                if (dark >= 0.85 * (y1 - y0 + 1)) return true
            }
        }
        return false
    }

    /**
     * Sistem düzeni (porte rolü için): her portenin ölçü çizgilerinin bir alttaki porteye ne kadarı uzandığı
     * (piyano ikilisinde ve bazı a cappella baskılarda çizgiler portelerin arasından geçer; şarkı sözü olan ses
     * portelerinin arasında genellikle geçmez) ve portenin sistemin sol başından ne kadar sonra başladığı
     * (sistemin ortasından eklenen solo/ossia porteler). Ayrıntı: docs/OMR-ARASTIRMA.md §8.
     */
    fun layout(img: GrayImage, system: List<Staff>): List<StaffLayout> {
        val left = system.minOf { it.x0 }
        return system.mapIndexed { k, s ->
            val u = s.unit
            val bars = barlines(img, s)
            val conn = if (k + 1 < system.size && bars.isNotEmpty()) {
                val n = system[k + 1]
                bars.count { x ->
                    val y0 = s.bottom(x.toDouble()).toInt() + 2; val y1 = n.top(x.toDouble()).toInt() - 2
                    if (y1 <= y0) return@count true
                    var dark = 0
                    for (y in y0..y1) if ((-1..1).any { dx -> val xx = x + dx; xx in 0 until img.width && img[xx, y] < LINE_DARK }) dark++
                    dark >= 0.9 * (y1 - y0 + 1)
                }.toDouble() / bars.size
            } else 0.0
            StaffLayout(connectedBelow = conn, startUnits = (s.x0 - left) / u, barlines = bars.size)
        }
    }

    /** Portenin ölçü çizgileri: üst çizgiden alt çizgiye kesintisiz koyu, en fazla ~0,6 birim kalın sütunlar. */
    fun barlines(img: GrayImage, s: Staff): List<Int> {
        val u = s.unit
        val runs = ArrayList<IntArray>()
        for (x in (s.x0 + (3 * u).toInt()) until (s.x1 - 1)) {
            if (x !in 0 until img.width) continue
            val t = s.top(x.toDouble()).roundToInt(); val b = s.bottom(x.toDouble()).roundToInt()
            if (t < 0 || b >= img.height || b <= t) continue
            var dark = 0
            for (y in t..b) if (img[x, y] < LINE_DARK) dark++
            if (dark >= 0.9 * (b - t + 1)) {
                if (runs.isNotEmpty() && x - runs.last()[1] <= 2) runs.last()[1] = x else runs += intArrayOf(x, x)
            }
        }
        val maxW = maxOf(3, (0.6 * u).toInt())
        return runs.filter { it[1] - it[0] + 1 <= maxW }.map { (it[0] + it[1]) / 2 }
    }

    /**
     * homr'un girişi: porte düzleştirilerek kırpılır (kıvrık sayfalarda her sütun ayrı
     * ölçeklenir) ve 256x1280 tuvale sığdırılır (sol hizalı, dikeyde ortalı).
     */
    fun modelInput(img: GrayImage, staves: List<Staff>, index: Int, maxH: Int = 256, maxW: Int = 1280): GrayImage {
        val s = staves[index]
        val u = s.unit
        val staffH = 4 * u
        // Komşu portelere taşmayacak kenar payları (homr: 4 birim)
        fun gapAbove(x: Double) = if (index > 0) s.top(x) - (staves[index - 1].bottom(x) + u) else Double.MAX_VALUE
        fun gapBelow(x: Double) = if (index + 1 < staves.size) (staves[index + 1].top(x) - u) - s.bottom(x) else Double.MAX_VALUE
        val xa = maxOf(0.0, s.x0 - 2 * u); val xb = minOf(img.width - 1.0, s.x1 + 2 * u)
        var mTop = 4 * u; var mBot = 4 * u
        var x = xa
        while (x <= xb) {
            val scale = (s.bottom(x) - s.top(x)) / staffH
            mTop = minOf(mTop, gapAbove(x) / scale); mBot = minOf(mBot, gapBelow(x) / scale); x += 8
        }
        mTop = mTop.coerceAtLeast(u); mBot = mBot.coerceAtLeast(u)
        val outW = (xb - xa).roundToInt().coerceAtLeast(1)
        val outH = (mTop + staffH + mBot).roundToInt().coerceAtLeast(1)
        val flat = ByteArray(outW * outH)
        for (cx in 0 until outW) {
            val sx = xa + cx
            val t = s.top(sx); val scale = (s.bottom(sx) - t) / staffH
            for (ry in 0 until outH) flat[ry * outW + cx] = img.sample(sx, t + (ry - mTop) * scale).toByte()
        }
        val crop = GrayImage(outW, outH, flat)
        val (nw, nh) = if (crop.height.toDouble() / crop.width > maxH.toDouble() / maxW)
            (crop.width.toDouble() / crop.height * maxH).toInt() to maxH
        else maxW to (crop.height.toDouble() / crop.width * maxW).toInt()
        val r = crop.resized(maxOf(1, nw), maxOf(1, nh))
        val canvas = ByteArray(maxH * maxW) { 255.toByte() }
        val yo = (maxH - r.height) / 2
        for (yy in 0 until r.height) System.arraycopy(r.pixels, yy * r.width, canvas, (yo + yy) * maxW, r.width)
        return GrayImage(maxW, maxH, canvas)
    }
}
