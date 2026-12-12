package com.notauyumu.core.omr

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/**
 * K-101 (v6 hız): hızlandırılan StaffFinder/GrayImage adımlarının K-099'daki (değişiklikten önceki) hâlleriyle birebir
 * aynı sonucu verdiği. Eski hâller aşağıda başvuru olarak; rastgele ve kenar durumlu görüntülerde karşılaştırılır.
 */
class StaffFinderHizDenklikTest {
    private fun rastgele(r: Random, w: Int, h: Int, beyazOrani: Double = 0.7): GrayImage =
        GrayImage(w, h, ByteArray(w * h) { (if (r.nextDouble() < beyazOrani) 200 + r.nextInt(56) else r.nextInt(256)).toByte() })

    @Test
    fun yenidenBoyutAyni() {
        val r = Random(101)
        for ((w, h) in listOf(1 to 1, 3 to 7, 37 to 23, 540 to 700, 700 to 300, 2480 to 350)) {
            val img = rastgele(r, w, h)
            for ((nw, nh) in listOf(1920 to (h.toLong() * 1920 / w).toInt().coerceAtLeast(1), w * 2 + 1 to h, w to h * 3, maxOf(1, w / 2) to h * 2,
                    maxOf(1, w * 2 / 3) to maxOf(1, h / 3), maxOf(1, w / 5) to maxOf(1, h * 4 / 7))) {
                assertContentEquals(eskiResized(img, nw, nh).pixels, img.resized(nw, nh).pixels, "${w}x$h → ${nw}x$nh")
            }
        }
    }

    @Test
    fun isikDengelemeAyni() {
        val r = Random(7)
        for ((w, h) in listOf(1 to 1, 5 to 3, 17 to 40, 200 to 150, 613 to 211)) {
            val img = rastgele(r, w, h)
            for (rad in listOf(0, 3, 25, 60)) {
                assertContentEquals(eskiFlatten(img, rad).pixels, StaffFinder.flattenIllumination(img, rad).pixels, "${w}x$h r=$rad")
            }
        }
    }

    @Test
    fun egiklikAyni() {
        val r = Random(3)
        // seyrek (az nokta), orta ve 120 000 noktayı aşan (seyreltilen) sayfalar
        for ((w, h, beyaz) in listOf(Triple(50, 40, 0.99), Triple(300, 200, 0.5), Triple(1400, 1400, 0.3), Triple(900, 700, 0.95))) {
            val img = rastgele(r, w, h, beyaz)
            assertEquals(eskiEgiklik(img), StaffFinder.estimateSkew(img), "${w}x$h")
        }
    }

    // ---- K-099 hâlleri (başvuru) ----

    private fun eskiResized(img: GrayImage, w: Int, h: Int): GrayImage {
        if (w == img.width && h == img.height) return img
        val sx = img.width.toDouble() / w; val sy = img.height.toDouble() / h
        val out = ByteArray(w * h)
        if (sx >= 1.0 && sy >= 1.0) {
            for (y in 0 until h) {
                val y0 = (y * sy).toInt(); val y1 = minOf(img.height, maxOf(y0 + 1, ((y + 1) * sy).toInt()))
                for (x in 0 until w) {
                    val x0 = (x * sx).toInt(); val x1 = minOf(img.width, maxOf(x0 + 1, ((x + 1) * sx).toInt()))
                    var s = 0; var n = 0
                    for (yy in y0 until y1) { val row = yy * img.width; for (xx in x0 until x1) { s += img.pixels[row + xx].toInt() and 0xFF; n++ } }
                    out[y * w + x] = (s / n).toByte()
                }
            }
            return GrayImage(w, h, out)
        }
        for (y in 0 until h) for (x in 0 until w) {
            out[y * w + x] = img.sample(((x + 0.5) * sx - 0.5).coerceIn(0.0, img.width - 1.0), ((y + 0.5) * sy - 0.5).coerceIn(0.0, img.height - 1.0)).toByte()
        }
        return GrayImage(w, h, out)
    }

    private fun eskiFlatten(img: GrayImage, radius: Int): GrayImage {
        val w = img.width; val h = img.height
        val bright = eskiBoxMax(img, radius / 3)
        val bg = eskiBoxMean(bright, radius)
        val v0s = ByteArray(w * h); val hist = IntArray(256)
        for (i in 0 until w * h) {
            val g = img.pixels[i].toInt() and 0xFF
            val b = maxOf(1, bg.pixels[i].toInt() and 0xFF)
            val v0 = minOf(255, g * 255 / b)
            v0s[i] = v0.toByte(); hist[v0]++
        }
        var acc = 0L; var p1 = 0
        while (p1 < 255 && acc + hist[p1] < (w.toLong() * h) / 100) { acc += hist[p1]; p1++ }
        val gain = ((255.0 - 40) / maxOf(1, 255 - p1)).coerceIn(1.3, 3.0)
        for (i in 0 until w * h) v0s[i] = (255 - ((255 - (v0s[i].toInt() and 0xFF)) * gain).toInt()).coerceIn(0, 255).toByte()
        return GrayImage(w, h, v0s)
    }

    private fun eskiBoxMean(img: GrayImage, r: Int): GrayImage {
        val w = img.width; val h = img.height
        val integral = IntArray((w + 1) * (h + 1))
        for (y in 0 until h) { var row = 0; for (x in 0 until w) { row += img[x, y]; integral[(y + 1) * (w + 1) + x + 1] = integral[y * (w + 1) + x + 1] + row } }
        val out = ByteArray(w * h)
        for (y in 0 until h) {
            val y0 = maxOf(0, y - r); val y1 = minOf(h, y + r + 1)
            for (x in 0 until w) {
                val x0 = maxOf(0, x - r); val x1 = minOf(w, x + r + 1)
                val s = integral[y1 * (w + 1) + x1] - integral[y0 * (w + 1) + x1] - integral[y1 * (w + 1) + x0] + integral[y0 * (w + 1) + x0]
                out[y * w + x] = (s / ((x1 - x0) * (y1 - y0))).toByte()
            }
        }
        return GrayImage(w, h, out)
    }

    private fun eskiBoxMax(img: GrayImage, r: Int): GrayImage {
        val w = img.width; val h = img.height
        val tmp = ByteArray(w * h); val out = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var m = 0; for (k in maxOf(0, x - r)..minOf(w - 1, x + r)) m = maxOf(m, img[k, y]); tmp[y * w + x] = m.toByte() }
        for (y in 0 until h) for (x in 0 until w) { var m = 0; for (k in maxOf(0, y - r)..minOf(h - 1, y + r)) m = maxOf(m, tmp[k * w + x].toInt() and 0xFF); out[y * w + x] = m.toByte() }
        return GrayImage(w, h, out)
    }

    private fun eskiEgiklik(img: GrayImage): Double {
        val pts = ArrayList<Int>()
        for (y in 0 until img.height step 2) for (x in 0 until img.width step 2) if (img[x, y] < 150) pts += y * img.width + x
        if (pts.size < 100) return 0.0
        val sample = if (pts.size > 120_000) pts.filterIndexed { i, _ -> i % (pts.size / 120_000 + 1) == 0 } else pts
        fun score(deg: Double): Double {
            val a = deg * PI / 180; val s = sin(a); val c = cos(a)
            val hist = IntArray(img.height * 2 + 10)
            val off = img.height / 2
            for (p in sample) { val x = p % img.width; val y = p / img.width; val yy = (-x * s + y * c).roundToInt() + off; if (yy in hist.indices) hist[yy]++ }
            var sq = 0.0; for (v in hist) sq += v.toDouble() * v; return sq
        }
        var best = 0.0; var bs = score(0.0)
        var d = -8.0
        while (d <= 8.0) { val sc = score(d); if (sc > bs) { bs = sc; best = d }; d += 0.5 }
        var fine = best - 0.5
        while (fine <= best + 0.5) { val sc = score(fine); if (sc > bs) { bs = sc; best = fine }; fine += 0.1 }
        return best
    }
}
