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
    data class Isaret(val tur: Tur, val olcu: Int, val sonda: Boolean, val x: Int, val olcuSon: Int = olcu, val ozellik: String = "")

    private const val KOYU = 128

    /** Hata ayıklama: verilirse her aday bileşen ve kararı yazılır. */
    var ayrinti: ((String) -> Unit)? = null

    /** [olcuUzunluklari]: sistemdeki ölçülerin OMR'deki uzunlukları (çeyrek); ölçü çizgilerini adaylar arasından seçmek için. */
    fun sistemde(page: GrayImage, sistem: List<Staff>, olcuUzunluklari: List<Double>, metin: MetinOkuyucu? = null): List<Isaret> {
        val ust = sistem.first()
        val olcuSayisi = olcuUzunluklari.size
        if (olcuSayisi <= 0) return emptyList()
        val u = ust.unit
        val x0 = max(0, ust.x0); val x1 = min(page.width - 1, ust.x1)
        // Bant: üst portenin 7 aralık üstünden üst çizgiye kadar
        val y1 = (listOf(ust.top(x0.toDouble()), ust.top(x1.toDouble())).min() - 0.3 * u).toInt()
        val y0 = max(0, (y1 - 7 * u).toInt())
        if (y1 - y0 < 3 * u) return emptyList()
        val sinirlar = olcuSinirlari(page, sistem, olcuUzunluklari)
        fun olcuOf(x: Int): Pair<Int, Boolean> {
            var k = sinirlar.indexOfLast { it <= x }.coerceIn(0, olcuSayisi - 1)
            val bas = sinirlar[k]; val son = sinirlar.getOrElse(k + 1) { x1 }
            // Ölçü çizgisinin hemen sağındaki işaret o ölçünün başıdır; hemen solundaki önceki ölçünün sonu
            val sonda = x > bas + 0.6 * (son - bas)
            if (x - bas < 1.2 * u && k > 0 && x < bas) k--
            return k to sonda
        }
        val out = ArrayList<Isaret>()
        ayrinti?.invoke("bant x=$x0..$x1 y=$y0..$y1 u=${"%.1f".format(u)} sınırlar=$sinirlar")
        // Dolap parantezleri: uzun ince yatay çizgi (≥ 3 aralık) ve solunda aşağı inen kanca
        for (b in bilesenler(page, x0, y0, x1, y1)) {
            val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
            ayrinti?.invoke("bileşen ${b.toList()} w=${"%.1f".format(w / u)}u h=${"%.1f".format(h / u)}u yatay=${yatayCizgi(page, b, u)} kanca=${solKanca(page, b, u)} delik=${delikSayisi(page, b)}")
            if (w < 3 * u || h > 3.5 * u || h < 0.8 * u) continue
            if (!yatayCizgi(page, b, u) || !solKanca(page, b, u)) continue
            val (k0, _) = olcuOf(b[0] + (u).toInt())
            val (k1, _) = olcuOf(b[2] - (u).toInt())
            out += Isaret(Tur.DOLAP, k0, false, b[0], maxOf(k0, k1))
        }
        // Simgeler
        for (b in bilesenler(page, x0, y0, x1, y1)) {
            val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
            if (h < 1.6 * u || h > 7.0 * u || w < 1.2 * u || w > 5.5 * u) continue
            val oran = w.toDouble() / h
            val delik = delikSayisi(page, b)
            val cx = (b[0] + b[2]) / 2
            val tur = when {
                delik >= 4 && oran in 0.6..1.45 && w >= 2.5 * u -> Tur.CODA_SIMGE
                delik in 0..2 && oran in 0.6..0.9 && h >= 2.7 * u && w >= 2.0 * u && capraz(page, b) -> Tur.SEGNO
                else -> null
            } ?: continue
            // Simge en yakın ölçü çizgisine oturur: [olcu] o çizgiden başlayan ölçü (sistem sonundaki çizgi için n)
            val cizgiler = sinirlar + x1
            val j = cizgiler.indices.minBy { kotlin.math.abs(cizgiler[it] - cx) }
            out += Isaret(tur, j, false, cx, ozellik = "w=${"%.1f".format(w / u)}u h=${"%.1f".format(h / u)}u delik=$delik oran=${"%.2f".format(oran)} y=${b[1]}")
        }
        // Metinler
        if (metin != null) {
            // Metin hem üst portenin üstünde hem alt portenin altında olabilir ("Dal Segno al Coda" çoğu zaman altta)
            val alt = sistem.last()
            val ay0 = (listOf(alt.bottom(x0.toDouble()), alt.bottom(x1.toDouble())).max() + 0.3 * u).toInt().coerceAtMost(page.height - 1)
            val ay1 = (ay0 + 6 * u).toInt().coerceAtMost(page.height - 1)
            val kel = metin.oku(kirp(page, x0, y0, x1, y1)).map { it.copy(x0 = it.x0 + x0, x1 = it.x1 + x0) } +
                (if (ay1 - ay0 > 2 * u) metin.oku(kirp(page, x0, ay0, x1, ay1)).map { it.copy(x0 = it.x0 + x0, x1 = it.x1 + x0) } else emptyList())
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

    /**
     * Kutunun üst kısmında (ilk 0,8 aralık) sütunların en az %85'inde koyu piksel var (taranmış sayfada hafif eğik
     * çizgi) ve çizgi ince: bu bandın altındaki satırlar çoğunlukla açık (kiriş değil).
     */
    private fun yatayCizgi(img: GrayImage, b: IntArray, u: Double): Boolean {
        val w = b[2] - b[0] + 1
        val ust = minOf(b[3], b[1] + (0.8 * u).toInt())
        var dolu = 0
        for (x in b[0]..b[2]) if ((b[1]..ust).any { img[x, it] < KOYU }) dolu++
        if (dolu < 0.85 * w) return false
        // İnce çizgi: sütun başına koyu piksel sayısının medyanı ≤ 0,4 aralık
        val kalin = (b[0]..b[2]).map { x -> (b[1]..ust).count { img[x, it] < KOYU } }.sorted()
        return kalin[kalin.size / 2] <= maxOf(2.0, 0.4 * u)
    }

    /** Sol kenarda (ilk 0,8 aralık) en az 0,8 aralık süren dikey koyu koşu: dolap parantezinin kancası. */
    private fun solKanca(img: GrayImage, b: IntArray, u: Double): Boolean {
        for (x in b[0]..minOf(b[2], b[0] + (0.8 * u).toInt())) {
            var n = 0; var en = 0
            for (y in b[1]..b[3]) { if (img[x, y] < KOYU) { n++; en = maxOf(en, n) } else n = 0 }
            if (en >= 0.8 * u) return true
        }
        return false
    }

    /**
     * Ölçü çizgisi adayları: porte yüksekliği boyunca koyu sütunlar; kalın ve çift çizgiler (tekrar, bölüm sonu)
     * dâhil (0,8 aralıktan yakın koşular birleşir). StaffFinder.barlines kalınları eler; burada gerekir.
     */
    private fun cizgiAdaylari(img: GrayImage, s: Staff): List<Int> {
        val u = s.unit
        val runs = ArrayList<IntArray>()
        for (x in (s.x0 + (3 * u).toInt()) until (s.x1 - 1)) {
            if (x !in 0 until img.width) continue
            val t = Math.round(s.top(x.toDouble())).toInt(); val b = Math.round(s.bottom(x.toDouble())).toInt()
            if (t < 0 || b >= img.height || b <= t) continue
            var dark = 0
            for (y in t..b) if (img[x, y] < KOYU) dark++
            if (dark >= 0.9 * (b - t + 1)) {
                if (runs.isNotEmpty() && x - runs.last()[1] <= 0.8 * u) runs.last()[1] = x else runs += intArrayOf(x, x)
            }
        }
        return runs.filter { it[1] - it[0] + 1 <= 1.8 * u }.map { (it[0] + it[1]) / 2 }
    }

    /**
     * Ölçü başları (x). Aday çizgiler (saplar dâhil olabilir) arasından, ölçü uzunluklarıyla orantılı beklenen
     * konuma en yakın olan seçilir; aday yoksa beklenen konum kullanılır.
     */
    internal fun olcuSinirlari(page: GrayImage, sistem: List<Staff>, uz: List<Double>): List<Int> {
        val s = sistem.first()
        val u = s.unit; val n = uz.size
        // Gerçek ölçü çizgisi sistemin portelerinin çoğunda aynı yerdedir; saplar tek portededir
        val herPorte = sistem.map { cizgiAdaylari(page, it) }
        val gerekli = maxOf(1, (sistem.size * 3 + 3) / 4)
        val aday = herPorte.first().filter { x -> x < s.x1 - 2 * u && herPorte.count { l -> l.any { kotlin.math.abs(it - x) <= 0.6 * u } } >= gerekli }
        ayrinti?.invoke("adaylar=$aday")
        if (aday.size == n - 1) return listOf(s.x0) + aday
        val bas = s.x0 + 5 * u // anahtar ve donanım
        val top = uz.sumOf { maxOf(it, 0.5) }
        var acc = 0.0
        val out = arrayListOf(s.x0)
        for (k in 0 until n - 1) {
            acc += maxOf(uz[k], 0.5)
            val beklenen = bas + (s.x1 - bas) * acc / top
            val enYakin = aday.filter { it > out.last() + u }.minByOrNull { kotlin.math.abs(it - beklenen) }
            val gen = (s.x1 - bas) / n
            out += if (enYakin != null && kotlin.math.abs(enYakin - beklenen) < 0.35 * gen) enYakin else beklenen.toInt()
        }
        return out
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

    /**
     * Segno: S eğrisi ve onu kesen eğik çizgi; sol alt ve sağ üst çeyreklerde koyu piksel çok, köşegen boyunca süreklilik.
     * Kaba ama ucuz bir denetim; yanlış pozitifleri form öncülü (D.S. yoksa segno anlamsız) ayrıca keser.
     */
    private fun capraz(img: GrayImage, b: IntArray): Boolean {
        val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
        var dolu = 0; val n = 20
        for (k in 0 until n) {
            val x = b[0] + (w - 1) * k / (n - 1); val y = b[3] - (h - 1) * k / (n - 1)
            if ((-2..2).any { d -> val xx = (x + d).coerceIn(b[0], b[2]); img[xx, y] < KOYU }) dolu++
        }
        return dolu >= 0.45 * n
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
