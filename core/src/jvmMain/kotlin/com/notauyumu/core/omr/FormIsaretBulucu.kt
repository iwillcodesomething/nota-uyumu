package com.notauyumu.core.omr

import kotlin.math.max
import kotlin.math.min

/**
 * Görev 3 A.2: homr'un vermediği form işaretleri (segno 𝄋, Coda ⊕, "D.S.", "D.C.", "Fine", "To Coda") sistemin üst
 * portesinin üstündeki bantta aranır.
 *
 * - Simgeler: bağlı bileşen analizi; Coda bir halka ve artıdır (≥ 3 kapalı boşluk, kareye yakın), segno eğik çizgili
 *   bir S ve yanında noktalardır (1–2 kapalı boşluk, yakında küçük yuvarlak bileşen).
 * - Metinler: isteğe bağlı OCR ([MetinOkuyucu], ör. Tesseract tur+ita); konum sözcük kutusundan.
 * Konum ölçüye, portenin ölçü çizgilerinden çevrilir (sayı OMR'nin sistemdeki ölçü sayısıyla tutmazsa orantıyla).
 */
object FormIsaretBulucu {
    data class Kelime(val metin: String, val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    fun interface MetinOkuyucu { fun oku(img: GrayImage): List<Kelime> }

    enum class Tur { SEGNO, CODA_SIMGE, DS, DC, FINE, CODAYA_GIT, CODA_METIN, DOLAP }

    /**
     * [olcu]: sistem içindeki ölçü sırası (0 tabanlı); [sonda]: işaret ölçünün sonuna yakın (ölçü çizgisinin hemen önü).
     * DOLAP için [olcu]–[olcuSon] parantezin kapsadığı ölçüler.
     */
    data class Isaret(val tur: Tur, val olcu: Int, val sonda: Boolean, val x: Int, val olcuSon: Int = olcu)

    private const val KOYU = 128

    fun sistemde(page: GrayImage, ust: Staff, olcuSayisi: Int, metin: MetinOkuyucu? = null): List<Isaret> {
        if (olcuSayisi <= 0) return emptyList()
        val u = ust.unit
        val x0 = max(0, ust.x0); val x1 = min(page.width - 1, ust.x1)
        // Bant: üst portenin 7 aralık üstünden üst çizgiye kadar
        val y1 = (listOf(ust.top(x0.toDouble()), ust.top(x1.toDouble())).min() - 0.3 * u).toInt()
        val y0 = max(0, (y1 - 7 * u).toInt())
        if (y1 - y0 < 3 * u) return emptyList()
        val sinirlar = olcuSinirlari(page, ust, olcuSayisi)
        fun olcuOf(x: Int): Pair<Int, Boolean> {
            var k = sinirlar.indexOfLast { it <= x }.coerceIn(0, olcuSayisi - 1)
            val bas = sinirlar[k]; val son = sinirlar.getOrElse(k + 1) { x1 }
            // Ölçü çizgisinin hemen sağındaki işaret o ölçünün başıdır; hemen solundaki önceki ölçünün sonu
            val sonda = x > bas + 0.6 * (son - bas)
            if (x - bas < 1.2 * u && k > 0 && x < bas) k--
            return k to sonda
        }
        val out = ArrayList<Isaret>()
        // Dolap parantezleri: uzun ince yatay çizgi (≥ 3 aralık) ve solunda aşağı inen kanca
        for (b in bilesenler(page, x0, y0, x1, y1)) {
            val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
            if (w < 3 * u || h > 3.5 * u || h < 0.8 * u) continue
            if (!yatayCizgi(page, b, u) || !solKanca(page, b, u)) continue
            val (k0, _) = olcuOf(b[0] + (u).toInt())
            val (k1, _) = olcuOf(b[2] - (u).toInt())
            out += Isaret(Tur.DOLAP, k0, false, b[0], maxOf(k0, k1))
        }
        // Simgeler
        for (b in bilesenler(page, x0, y0, x1, y1)) {
            val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
            if (h < 1.6 * u || h > 5.5 * u || w < 1.2 * u || w > 5.5 * u) continue
            val oran = w.toDouble() / h
            val delik = delikSayisi(page, b)
            val cx = (b[0] + b[2]) / 2
            val tur = when {
                delik >= 3 && oran in 0.7..1.45 -> Tur.CODA_SIMGE
                delik in 1..2 && oran in 0.45..1.1 && noktaYakinda(page, b, u) -> Tur.SEGNO
                else -> null
            } ?: continue
            val (k, sonda) = olcuOf(cx)
            out += Isaret(tur, k, sonda, cx)
        }
        // Metinler
        if (metin != null) {
            val bant = kirp(page, x0, y0, x1, y1)
            val kel = metin.oku(bant).map { it.copy(x0 = it.x0 + x0, x1 = it.x1 + x0) }
            val satir = kel.sortedBy { it.x0 }
            for ((i, kw) in satir.withIndex()) {
                val t = kw.metin.trim().lowercase()
                val sonraki = satir.getOrNull(i + 1)?.metin?.trim()?.lowercase() ?: ""
                val tur = when {
                    Regex("^d\\.?\\s?s\\.?").containsMatchIn(t) || (t == "dal" && sonraki.startsWith("segno")) -> Tur.DS
                    Regex("^d\\.?\\s?c\\.?").containsMatchIn(t) || (t == "da" && sonraki.startsWith("capo")) -> Tur.DC
                    t.startsWith("fine") -> Tur.FINE
                    t == "to" && sonraki.startsWith("coda") -> Tur.CODAYA_GIT
                    t.startsWith("coda") && satir.getOrNull(i - 1)?.metin?.trim()?.lowercase() !in setOf("to", "al") -> Tur.CODA_METIN
                    else -> null
                } ?: continue
                val x = if (tur == Tur.CODA_METIN) kw.x0 else kw.x1
                val (k, sonda) = olcuOf(x)
                out += Isaret(tur, k, sonda, x)
            }
        }
        return out
    }

    /** Kutunun üst kısmında kutu genişliğinin en az %80'i boyunca süren koyu yatay çizgi. */
    private fun yatayCizgi(img: GrayImage, b: IntArray, u: Double): Boolean {
        val w = b[2] - b[0] + 1
        for (y in b[1]..minOf(b[3], b[1] + (0.6 * u).toInt())) {
            var koyu = 0
            for (x in b[0]..b[2]) if (img[x, y] < KOYU) koyu++
            if (koyu >= 0.8 * w) return true
        }
        return false
    }

    /** Sol kenarda yukarıdan en az 0,8 aralık aşağı inen dikey çizgi (dolap parantezinin kancası). */
    private fun solKanca(img: GrayImage, b: IntArray, u: Double): Boolean {
        for (x in b[0]..minOf(b[2], b[0] + (0.6 * u).toInt())) {
            var y = b[1]; var n = 0
            while (y <= b[3] && img[x, y] < KOYU) { n++; y++ }
            if (n >= 0.8 * u) return true
        }
        return false
    }

    /** Ölçü başları (x): portenin başı + iç ölçü çizgileri; sayı tutmazsa eşit aralık. */
    private fun olcuSinirlari(page: GrayImage, s: Staff, n: Int): List<Int> {
        val u = s.unit
        val bars = StaffFinder.barlines(page, s).filter { it < s.x1 - 2 * u }
        return if (bars.size == n - 1) listOf(s.x0) + bars
        else List(n) { s.x0 + ((s.x1 - s.x0).toDouble() * it / n).toInt() }
    }

    /** Banttaki koyu bağlı bileşenlerin kutuları [x0, y0, x1, y1]. */
    private fun bilesenler(img: GrayImage, x0: Int, y0: Int, x1: Int, y1: Int): List<IntArray> {
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        val gor = BooleanArray(w * h)
        val out = ArrayList<IntArray>()
        val yigin = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (gor[i] || img[x0 + x, y0 + y] >= KOYU) continue
            var bx0 = x; var by0 = y; var bx1 = x; var by1 = y; var sp = 0; var alan = 0
            yigin[sp++] = i; gor[i] = true
            while (sp > 0) {
                val j = yigin[--sp]; val jx = j % w; val jy = j / w; alan++
                bx0 = min(bx0, jx); bx1 = max(bx1, jx); by0 = min(by0, jy); by1 = max(by1, jy)
                for ((dx, dy) in KOMSU) {
                    val nx = jx + dx; val ny = jy + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val k = ny * w + nx
                    if (!gor[k] && img[x0 + nx, y0 + ny] < KOYU) { gor[k] = true; yigin[sp++] = k }
                }
            }
            if (alan >= 12) out += intArrayOf(x0 + bx0, y0 + by0, x0 + bx1, y0 + by1)
        }
        return out
    }

    private val KOMSU = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, -1 to -1, 1 to -1, -1 to 1)

    /** Kutudaki kapalı açık bölgeler (kutu kenarına değmeyen, en az 4 piksel). */
    private fun delikSayisi(img: GrayImage, b: IntArray): Int {
        val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
        val acik = BooleanArray(w * h) { i -> img[b[0] + i % w, b[1] + i / w] >= KOYU }
        val gor = BooleanArray(w * h)
        val yigin = IntArray(w * h)
        var delik = 0
        for (i in 0 until w * h) {
            if (!acik[i] || gor[i]) continue
            var sp = 0; var alan = 0; var kenar = false
            yigin[sp++] = i; gor[i] = true
            while (sp > 0) {
                val j = yigin[--sp]; val jx = j % w; val jy = j / w; alan++
                if (jx == 0 || jy == 0 || jx == w - 1 || jy == h - 1) kenar = true
                for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                    val nx = jx + dx; val ny = jy + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val k = ny * w + nx
                    if (acik[k] && !gor[k]) { gor[k] = true; yigin[sp++] = k }
                }
            }
            if (!kenar && alan >= 4) delik++
        }
        return delik
    }

    /** Segno'nun iki noktası: kutunun yanında (1,5 aralık içinde) küçük, kareye yakın koyu bileşen. */
    private fun noktaYakinda(img: GrayImage, b: IntArray, u: Double): Boolean {
        val px0 = max(0, (b[0] - 1.5 * u).toInt()); val px1 = min(img.width - 1, (b[2] + 1.5 * u).toInt())
        val py0 = max(0, b[1]); val py1 = min(img.height - 1, b[3])
        return bilesenler(img, px0, py0, px1, py1).any { c ->
            val w = c[2] - c[0] + 1; val h = c[3] - c[1] + 1
            (c[2] < b[0] || c[0] > b[2]) && w in 2..(0.9 * u).toInt().coerceAtLeast(3) && h in 2..(0.9 * u).toInt().coerceAtLeast(3)
        }
    }

    private fun kirp(img: GrayImage, x0: Int, y0: Int, x1: Int, y1: Int): GrayImage {
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        val p = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) p[y * w + x] = img.pixels[(y0 + y) * img.width + x0 + x]
        return GrayImage(w, h, p)
    }
}
