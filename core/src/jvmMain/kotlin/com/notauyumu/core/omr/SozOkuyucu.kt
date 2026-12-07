package com.notauyumu.core.omr

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * G5 T11 (DENEYSEL): PDF/fotoğraftan şarkı sözü. Uygulamada yazı okuma yok (K-019); bu sınıf yalnız isteğe bağlı bir
 * [HeceOkuyucu] (yerelde Tesseract) verildiğinde çalışır.
 *
 * 1. Portenin altındaki şerit düzleştirilerek kırpılır (bir sonraki porteye ya da en çok 10 aralığa kadar).
 * 2. Şeritteki koyu bileşenlerden harf boyundakiler satırlara toplanır; en üstteki dolu satır ilk kıtadır.
 * 3. Satırdaki bileşenler yatay boşluklarla hecelere ayrılır (heceler notaların altına aralıklı dizilir); kısa yatay çizgi
 *    tire, uzun alt çizgi uzatma (melizma) çizgisidir. Her hece ayrı okunur.
 * 4. Heceler notalara x konumuyla eşlenir. Ölçü çizgileri bilinir; ölçüdeki nota konumları süreye göre tahmin edilir
 *. Bağ eğrisinin içindeki (ilki dışındaki) notalar hece almaz.
 *    Portedeki hece sayısı hece alabilecek nota sayısına eşitse sırayla, değilse konum maliyetli sıralı hizalamayla eşlenir.
 */
object SozOkuyucu {
    /** Bir hece kırpıntısının metni (boş: okunamadı). */
    fun interface HeceOkuyucu {
        fun oku(img: GrayImage): String
        /**
         * Birleşik okunan bir grubu hecelere böler (sıkışık yerde hece arası boşluk harf arası kadar daralır). Varsayılan:
         * bölmez. Türkçe için [turkceHecele].
         */
        fun hecele(metin: String): List<String> = listOf(metin)
        /**
         * v4.3 S1: söz satırını bir kerede okur (satır kipi); sözcük kutuları satır kırpıntısının koordinatında. null: bu
         * okuyucu satır kipini desteklemiyor (her hece ayrı okunur).
         */
        fun satir(img: GrayImage): List<FormIsaretBulucu.Kelime>? = null
    }

    /** v4.3 S2 (DENEYSEL): Türkçe satırda hece kalıbı denetimi (ünlüsüz hece atılır, çok ünlülü bölünür; yalnız Türkçe satırda). */
    var heceDenetimi = false

    /** v4.3 S3 (DENEYSEL): eşlemede uzatma çizgisinden sonraki notalar melizma (atlama bedelsiz), tireden sonra ölçü kuralı. */
    var uzatmaMelizma = false

    /** v4.3 S5 (DENEYSEL): kıta satırı adayında bileşen eni ortancası ≥ 0,25 aralık (sap uçlarından oluşan satır elenir). */
    var kitaEnSecimi = false

    /** v4.3 S4 (DENEYSEL): iki sese ayrılan portede başlangıcın hecesi üst ve alt sese birlikte ([OmrScoreBuilder]). */
    var kapaliIkiSes = false

    private val TR_HECE = Regex("^[^aeıioöuüâîû]?[aeıioöuüâîû][^aeıioöuüâîû]{0,2}$")
    private val TR_DISI = Regex("[qwxäßëœæ]")

    /** Hece Türkçe hece kalıbına (V, VC, CV, CVC, VCC, CVCC) uyuyor mu (küçük harf, yalnız harfler). */
    fun turkceKalip(h: String): Boolean {
        val t = h.lowercase().filter { it.isLetter() }
        return t.isNotEmpty() && TR_HECE.matches(t)
    }

    /** Nüans işareti (p, mf, ff, sfz…) ya da çizgi parçası: hece değil. */
    private val HECE_DEGIL = Regex("^(?:[pP]{1,4}|[fF]{1,4}|[mM][pPfF]|[sS][fF][zZ]?|[fF][pP]|[rR][fF][zZ]?|[Il1|!/\\.,'`’”“]+)$")

    private const val TR_UNLU = "aeıioöuüâîûAEIİOÖUÜÂÎÛ"

    /**
     * Türkçe heceleme: her hecede bir ünlü; iki ünlü arasındaki tek ünsüz sonraki heceye, birden çok ünsüzün yalnız
     * sonuncusu sonraki heceye geçer ("gönder" → gön, der; "ayağınaol" → a, ya, ğı, na, ol).
     */
    fun turkceHecele(s: String): List<String> {
        val unlu = s.indices.filter { s[it] in TR_UNLU }
        if (unlu.size <= 1) return listOf(s)
        val kes = ArrayList<Int>()
        for (k in 0 until unlu.size - 1) {
            val a = unlu[k]; val b = unlu[k + 1]
            kes += if (b - a <= 1) b else b - 1
        }
        val out = ArrayList<String>()
        var bas = 0
        for (c in kes) { out += s.substring(bas, c); bas = c }
        out += s.substring(bas)
        return out.filter { it.isNotEmpty() }
    }

    /** [tireSonra]: hecenin ardından tire var (sözcük sürüyor); [uzatmaSonra]: ardından uzatma çizgisi (melizma). */
    data class Hece(val metin: String, val x0: Int, val x1: Int, val tireSonra: Boolean = false, val uzatmaSonra: Boolean = false) {
        val x: Double get() = (x0 + x1) / 2.0
    }

    private const val KOYU = 140

    /** Hata ayıklama: verilirse satır, harf boyu ve heceler yazılır. */
    var ayrinti: ((String) -> Unit)? = null

    /** Portenin altındaki ilk kıtanın heceleri (sayfa x koordinatında, soldan sağa). */
    fun heceler(page: GrayImage, staff: Staff, sonraki: Staff?, okuyucu: HeceOkuyucu): List<Hece> {
        val u = staff.unit
        val xa = max(0, staff.x0 - (2 * u).toInt()); val xb = min(page.width - 1, staff.x1 + (u).toInt())
        // Şerit yüksekliği: bir sonraki portenin 1 aralık üstüne kadar, en çok 10 aralık
        var h = 10 * u
        if (sonraki != null) { var x = xa.toDouble(); while (x <= xb) { h = min(h, sonraki.top(x) - u - staff.bottom(x)); x += 16 } }
        val bas = 0.6 * u
        val H = (h - bas).toInt()
        if (H < 2 * u) return emptyList()
        val W = xb - xa + 1
        val serit = ByteArray(W * H)
        // Şerit portenin alt çizgisini düz bir doğru olarak izler (uçlarda kıvrım tahmini sözü kaydırmasın)
        val pa = staff.x0 + 2 * u; val pb = staff.x1 - 2 * u
        val ba = staff.bottom(pa); val bb = staff.bottom(pb)
        for (cx in 0 until W) {
            val yb = ba + (bb - ba) * ((xa + cx) - pa) / (pb - pa).coerceAtLeast(1.0) + bas
            for (ry in 0 until H) serit[ry * W + cx] = page.sample((xa + cx).toDouble(), yb + ry).toByte()
        }
        val img = GrayImage(W, H, serit)
        val bil = bilesenler(img)
        // Harf boyu: 0,5–3 aralık yüksek, 4 aralıktan dar bileşenler (noktalar ayrıca birleştirilir)
        val harf = bil.filter { val bh = it[3] - it[1] + 1; val bw = it[2] - it[0] + 1; bh >= 0.45 * u && bh <= 3.0 * u && bw <= 4 * u }
        if (harf.size < 3) return emptyList()
        // Satırlar: harflerin alt kenarına göre kümeler (taban çizgisi), yukarıdan aşağı
        val alt = harf.map { it[3] }.sorted()
        val satirlar = ArrayList<MutableList<Int>>()
        for (y in alt) if (satirlar.isEmpty() || y - satirlar.last().last() > 0.5 * u) satirlar += mutableListOf(y) else satirlar.last() += y
        // Kıta satırı: en kalabalık satırın en az %40'ı kadar harf (porte altındaki nota başları, nüans işaretleri elenir)
        val enAz = max(3, (0.4 * satirlar.maxOf { it.size }).toInt())
        val ilk = satirlar.firstOrNull { s -> s.size >= enAz && run {
            val lo = s.first() - 0.25 * u; val hi = s.last() + 0.25 * u
            val xs = harf.filter { it[3] in lo.toInt()..hi.toInt() }
            (xs.maxOf { it[2] } - xs.minOf { it[0] }) >= 0.25 * W &&
                (!kitaEnSecimi || xs.map { it[2] - it[0] + 1 }.sorted()[xs.size / 2] >= 0.25 * u)
        } } ?: return emptyList()
        // Taban çizgisi: satırın harflerinin alt kenarlarına doğru (sayfa ya da baskı hafif eğik olabilir), aykırılar atılarak
        val lo = ilk.first() - 0.25 * u; val hi = ilk.last() + 0.25 * u
        var hs = harf.filter { it[3] >= lo && it[3] <= hi }
        var e0 = ilk[ilk.size / 2].toDouble(); var e1 = 0.0
        repeat(2) {
            val xs = hs.map { (it[0] + it[2]) / 2.0 }; val ys = hs.map { it[3].toDouble() }
            val mx = xs.average(); val my = ys.average()
            val sxx = xs.sumOf { (it - mx) * (it - mx) }
            e1 = (if (sxx > 0) xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / sxx else 0.0).coerceIn(-0.03, 0.03)
            e0 = my - e1 * mx
            hs = hs.filter { abs(it[3] - (e0 + e1 * (it[0] + it[2]) / 2.0)) <= 0.35 * u }.ifEmpty { hs }
        }
        fun tb(x: Double) = e0 + e1 * x
        val boy = hs.map { it[3] - it[1] + 1 }.sorted().let { it[it.size / 2] }
        ayrinti?.invoke("porte y=${staff.midY.toInt()} u=${"%.1f".format(u)} şerit=${W}x$H satırlar=${satirlar.map { it.size }} taban=${e0.toInt()}+${"%.4f".format(e1)}x boy=$boy")
        // Satırdaki bütün bileşenler (tire ve uzatma çizgileri dâhil; i noktası, şapka)
        val satir = bil.filter {
            val t = tb((it[0] + it[2]) / 2.0)
            it[1] >= t - 1.8 * boy && it[3] <= t + 0.65 * boy && it[3] >= t - 1.3 * boy && (it[3] - it[1]) <= 2.2 * boy
        }.sortedBy { it[0] }
        // Yatay olarak üst üste binenleri (nokta, şapka) birleştir
        val parca = ArrayList<IntArray>()
        for (b in satir) {
            val son = parca.lastOrNull()
            if (son != null && b[0] <= son[2] - 0.1 * boy && !cizgi(son, boy) && !cizgi(b, boy)) { son[0] = min(son[0], b[0]); son[1] = min(son[1], b[1]); son[2] = max(son[2], b[2]); son[3] = max(son[3], b[3]) }
            else parca += b.copyOf()
        }
        // Heceler: harf arası boşluk küçük, hece arası boşluk büyük. Eşik: çizgi olmayan ardışık parçalar arasındaki
        // boşlukların iki kümeye en iyi ayrıldığı yer (Otsu), harf boyunun 0,45–1,2 katıyla sınırlı.
        // Ayıraç (tire, uzatma): ince yatay çizgi ve iki yanında boşluk (z, t gibi harflerin kopan yatay çizgisi ayıraç değildir)
        val bos = 0.15 * boy
        val ayr = BooleanArray(parca.size) { i ->
            val p = parca[i]
            cizgi(p, boy) && (i == 0 || p[0] - parca[i - 1][2] >= bos) && (i == parca.size - 1 || parca[i + 1][0] - p[2] >= bos)
        }
        val bosluklar = (1 until parca.size).filter { !ayr[it] && !ayr[it - 1] }.map { (parca[it][0] - parca[it - 1][2]).toDouble() }.sorted()
        val esik = sicrama(bosluklar, 0.45 * boy) ?: otsu(bosluklar).coerceIn(0.45 * boy, 1.2 * boy)
        ayrinti?.invoke("  boşluklar=${bosluklar.map { it.toInt() }} eşik=${"%.1f".format(esik)}")
        // S1: satır kipi okuyucusu varsa söz satırı bir kez okunur (sözcük kutuları şerit koordinatında)
        val sy0 = satir.minOfOrNull { it[1] } ?: 0; val sy1 = satir.maxOfOrNull { it[3] } ?: (H - 1)
        val spad = (0.3 * boy).toInt()
        val satirKelime = if (satir.isEmpty()) null else okuyucu.satir(kirp(img, 0, max(0, sy0 - spad), W - 1, min(H - 1, sy1 + spad)))
        ayrinti?.invoke("  satır kipi: ${satirKelime?.map { "${it.metin}@${it.x0}" }}")
        class Ham(val metin: String, val x0: Int, val x1: Int, val tire: Boolean, val uzatma: Boolean)
        val hamlar = ArrayList<Ham>()
        var grup = ArrayList<IntArray>()
        fun bitir(tire: Boolean, uzatma: Boolean) {
            if (grup.isEmpty()) return
            val x0 = grup.minOf { it[0] }; val x1 = grup.maxOf { it[2] }
            val y0 = grup.minOf { it[1] }; val y1 = grup.maxOf { it[3] }
            val pad = (0.3 * boy).toInt()
            val ham = satirKelime?.filter { w -> min(w.x1, x1 + pad) - max(w.x0, x0 - pad) > 0.5 * (w.x1 - w.x0) }?.takeIf { it.isNotEmpty() }
                ?.joinToString("") { it.metin.trim() }
                ?: okuyucu.oku(kirp(img, max(0, x0 - pad), max(0, y0 - pad), min(W - 1, x1 + pad), min(H - 1, y1 + pad)))
            val metin = ham.trim().trim('-', '_', '—', '–', '.', ',', ';', ':', '!', '?', '"', '\'')
            ayrinti?.invoke("  grup x=${xa + x0}..${xa + x1} parça=${grup.size} '$metin' tire=$tire uzatma=$uzatma")
            if (metin.isNotEmpty() && !HECE_DEGIL.matches(metin)) hamlar += Ham(metin, x0, x1, tire, uzatma)
            grup = ArrayList()
        }
        for ((i, p) in parca.withIndex()) {
            if (ayr[i]) {
                val uzun = p[2] - p[0] > 1.6 * boy
                val tabanda = p[3] >= tb((p[0] + p[2]) / 2.0) - 0.2 * boy
                bitir(tire = !uzun || !tabanda, uzatma = uzun && tabanda)
                continue
            }
            if (grup.isNotEmpty() && p[0] - grup.maxOf { it[2] } > esik) bitir(false, false)
            grup += p
        }
        bitir(false, false)
        // S2: Türkçe satır (hecelerin ≥ %60'ı Türkçe kalıpta, Türkçe dışı harf yok) ise ünlüsüz hece atılır; bölme
        // ([HeceOkuyucu.hecele]) yalnız Türkçe satırda. Kapalıyken bugünkü davranış: her grup bölünür, hiçbiri atılmaz.
        val turkce = heceDenetimi && hamlar.isNotEmpty() && hamlar.none { TR_DISI.containsMatchIn(it.metin.lowercase()) } &&
            hamlar.count { h -> okuyucu.hecele(h.metin).all { turkceKalip(it) } } >= 0.6 * hamlar.size
        val heceler = ArrayList<Hece>()
        for (h in hamlar) {
            if (turkce && h.metin.lowercase().none { it in TR_UNLU.lowercase() }) continue
            // Birleşik grup: heceler grubun enine harf sayısıyla orantılı dağıtılır
            val parcalar = if (!heceDenetimi || turkce) okuyucu.hecele(h.metin) else listOf(h.metin)
            var acc = 0
            parcalar.forEachIndexed { i, p ->
                val a = xa + h.x0 + (h.x1 - h.x0) * acc / h.metin.length; acc += p.length
                val b = xa + h.x0 + (h.x1 - h.x0) * acc / h.metin.length
                val son = i == parcalar.size - 1
                heceler += Hece(p, a, b, if (son) h.tire else false, if (son) h.uzatma else false)
            }
        }
        return heceler
    }

    /**
     * Sıralı boşluklarda ilk büyük sıçrama (bir sonraki öncekinin en az 2,5 katı ve [enAz]'dan büyük): harf arası ile hece
     * arası boşluk ayrımı. Hece ve sözcük arası boşluklar da ayrı kümeler oluşturduğu için Otsu'dan güvenilir.
     */
    private fun sicrama(v: List<Double>, enAz: Double): Double? {
        for (k in 1 until v.size) if (v[k] >= enAz && v[k] >= 2.5 * maxOf(v[k - 1], 1.0)) return (v[k - 1] + v[k]) / 2
        return null
    }

    /** Değerleri iki kümeye ayıran eşik (sınıflar arası varyansı en büyük); az veri varsa sonsuz. */
    private fun otsu(v: List<Double>): Double {
        if (v.size < 4) return Double.MAX_VALUE
        var best = Double.MAX_VALUE; var bv = -1.0
        for (k in 1 until v.size) {
            val ma = v.subList(0, k).average(); val mb = v.subList(k, v.size).average()
            val s = k.toDouble() * (v.size - k) * (ma - mb) * (ma - mb)
            if (s > bv) { bv = s; best = (v[k - 1] + v[k]) / 2 }
        }
        return best
    }

    /** Yatay ince çizgi (tire ya da uzatma): yüksekliği harf boyunun %35'inden az, eni yüksekliğinin 2 katından çok. */
    private fun cizgi(b: IntArray, boy: Int): Boolean {
        val w = b[2] - b[0] + 1; val h = b[3] - b[1] + 1
        return h <= 0.35 * boy && w >= 2 * h
    }

    /** Ölçü içindeki bir nota başlangıcı: [ceyrek] başlangıç, [sure] süre (çeyrek), [devam] bağ eğrisinin içinde (hece almaz). */
    data class Baslangic(val olcu: Int, val sira: Int, val ceyrek: Double, val sure: Double, val devam: Boolean)

    /**
     * Portenin sembollerinden ölçü ve başlangıç listesi; [OmrScoreBuilder]'ın porte ayrıştırmasıyla aynı ölçü ve başlangıç
     * sırası (alt konumlu semboller atlanır, ölçü çizgisinde içi dolu ölçü kapanır).
     */
    fun baslangiclar(symbols: List<OmrSymbol>): List<Baslangic> {
        data class Ham(val olcu: Int, val sira: Int, val q: Double, val d: Double, val bas: Boolean, val son: Boolean)
        val ham = ArrayList<Ham>()
        var olcu = 0; var sira = 0; var cursor = 0.0; var bos = 0; var chordNext = false
        fun kapat() {
            if (sira > 0 || cursor > 0 || bos > 0) { olcu++ }
            sira = 0; cursor = 0.0; bos = 0; chordNext = false
        }
        for (s in symbols) {
            if (s.position == "lower" || s.position == "lower2") continue
            val r = s.rhythm
            when {
                r == "chord" -> chordNext = true
                r == "repeatStart" -> kapat()
                r == "repeatEnd" || r == "repeatEndStart" -> kapat()
                r == "barline" || r == "doublebarline" || r == "bolddoublebarline" || r.startsWith("repeat") -> kapat()
                r.startsWith("rest_") && r.endsWith("m") -> bos++
                r.startsWith("rest_") -> { OmrScoreBuilder.durationQ(r.removePrefix("rest_"))?.let { cursor += it }; chordNext = false }
                r.startsWith("note_") -> {
                    val q = OmrScoreBuilder.durationQ(r.removePrefix("note_"))
                    if (q == null || OmrScoreBuilder.midi(s.pitch, s.lift) == null) { chordNext = false; continue }
                    if (!chordNext) { ham += Ham(olcu, sira, cursor, q, s.slurStart, s.slurStop); sira++; cursor += q }
                    else if (ham.isNotEmpty()) { val l = ham.last(); ham[ham.size - 1] = l.copy(bas = l.bas || s.slurStart, son = l.son || s.slurStop) }
                    chordNext = false
                }
            }
        }
        val leg = com.notauyumu.core.MusicXmlParser.legatoBayraklari(ham.map { (if (it.bas) 1 else 0) to (if (it.son) 1 else 0) }, OmrScoreBuilder.LEGATO_EN_UZUN)
        return ham.mapIndexed { i, h -> Baslangic(h.olcu, h.sira, h.q, h.d, i > 0 && leg[i - 1]) }
    }

    /**
     * Heceleri başlangıçlara eşler. [sinirlar]: sistemdeki ölçülerin sol x'leri (ilk ölçü portenin başı), [x1]: portenin sağ
     * ucu. Dönen: (porte ölçü sırası, ölçüdeki başlangıç sırası) → hece ("a-": sözcük sürüyor, "-ma": sözcüğün devamı).
     */
    fun esle(baslangiclar: List<Baslangic>, heceler: List<Hece>, sinirlar: List<Int>, x1: Int, u: Double): Map<Pair<Int, Int>, String> {
        if (heceler.isEmpty() || baslangiclar.isEmpty() || sinirlar.isEmpty()) return emptyMap()
        // Hece metinleri: tireyle bağlı heceler "a-", "-ma"
        val metin = heceler.mapIndexed { i, h ->
            val once = i > 0 && heceler[i - 1].tireSonra
            (if (once) "-" else "") + h.metin + (if (h.tireSonra) "-" else "")
        }
        val out = HashMap<Pair<Int, Int>, String>()
        val adaylar = baslangiclar.filter { !it.devam }
        ayrinti?.invoke("eşle sınırlar=$sinirlar x1=$x1 hece=${heceler.size} aday=${adaylar.size} başlangıç=${baslangiclar.size}")
        // 1) Portedeki hece sayısı hece alabilecek nota sayısına eşitse sırayla (en sık durum: hece başına bir nota)
        if (heceler.size == adaylar.size) {
            adaylar.forEachIndexed { i, n -> out[n.olcu to n.sira] = metin[i] }
            return out
        }
        // 2) Değilse sıralı hizalama. Nota konumu tahmini: ölçü başı + pay, ölçü içinde başlangıç zamanıyla orantılı (suslar
        //    dâhil). Konum farkı sınırlı ve hafif ağırlıklı (ölçü çizgisi yanlış bulunduysa tahmin kayabilir); sırayı sayılar belirler.
        val nx = DoubleArray(baslangiclar.size)
        for ((j, idx) in baslangiclar.indices.groupBy { baslangiclar[it].olcu }) {
            val sol = sinirlar.getOrElse(j) { sinirlar.last() } + (if (j == 0) 5 * u else 1.0 * u)
            val sag = (sinirlar.getOrNull(j + 1) ?: x1) - 0.8 * u
            val uz = idx.maxOf { baslangiclar[it].ceyrek + baslangiclar[it].sure }.coerceAtLeast(1e-6)
            for (i in idx) nx[i] = sol + (sag - sol) * baslangiclar[i].ceyrek / uz
        }
        ayrinti?.invoke("  nx=${nx.map { it.toInt() }} devam=${baslangiclar.map { if (it.devam) 1 else 0 }} hx=${heceler.map { it.x.toInt() }}")
        val a = heceler.size; val b = baslangiclar.size
        // Hecenin x'ine göre ölçü sırası (S3 tire kuralı)
        val hOlcu = IntArray(a) { i -> sinirlar.indexOfLast { it <= heceler[i].x }.coerceAtLeast(0) }
        val inf = 1e18
        val d = Array(a + 1) { DoubleArray(b + 1) { inf } }
        val geri = Array(a + 1) { IntArray(b + 1) }
        d[0][0] = 0.0
        for (p in 0..a) for (q in 0..b) {
            if (p == 0 && q == 0) continue
            var best = inf; var how = 0
            if (p > 0 && q > 0 && d[p - 1][q - 1] < inf) {
                val tireCeza = if (uzatmaMelizma && p >= 2 && heceler[p - 2].tireSonra && baslangiclar[q - 1].olcu > hOlcu[p - 2] + 1) 1.0 else 0.0
                val c = d[p - 1][q - 1] + 0.25 * minOf(abs(heceler[p - 1].x - nx[q - 1]) / u, 10.0) + (if (baslangiclar[q - 1].devam) 2.5 else 0.0) + tireCeza
                if (c < best) { best = c; how = 1 }
            }
            if (p > 0 && d[p - 1][q] < inf) { val c = d[p - 1][q] + 3.0; if (c < best) { best = c; how = 2 } }
            if (q > 0 && d[p][q - 1] < inf) {
                val melizma = uzatmaMelizma && p > 0 && heceler[p - 1].uzatmaSonra
                val c = d[p][q - 1] + (if (baslangiclar[q - 1].devam || melizma) 0.0 else 1.5); if (c < best) { best = c; how = 3 }
            }
            d[p][q] = best; geri[p][q] = how
        }
        var p = a; var q = b
        while (p > 0 || q > 0) when (geri[p][q]) {
            1 -> { out[baslangiclar[q - 1].olcu to baslangiclar[q - 1].sira] = metin[p - 1]; p--; q-- }
            2 -> p--
            else -> q--
        }
        return out
    }

    /** Koyu bağlı bileşenlerin kutuları [x0, y0, x1, y1]. */
    private fun bilesenler(img: GrayImage): List<IntArray> {
        val w = img.width; val h = img.height
        val gor = BooleanArray(w * h)
        val out = ArrayList<IntArray>()
        val yigin = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (gor[i] || img[x, y] >= KOYU) continue
            var bx0 = x; var by0 = y; var bx1 = x; var by1 = y; var sp = 0
            yigin[sp++] = i; gor[i] = true
            while (sp > 0) {
                val j = yigin[--sp]; val jx = j % w; val jy = j / w
                bx0 = min(bx0, jx); bx1 = max(bx1, jx); by0 = min(by0, jy); by1 = max(by1, jy)
                for (dy in -1..1) for (dx in -1..1) {
                    val nx = jx + dx; val ny = jy + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val k = ny * w + nx
                    if (!gor[k] && img[nx, ny] < KOYU) { gor[k] = true; yigin[sp++] = k }
                }
            }
            out += intArrayOf(bx0, by0, bx1, by1)
        }
        return out
    }

    private fun kirp(img: GrayImage, x0: Int, y0: Int, x1: Int, y1: Int): GrayImage {
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        val p = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) p[y * w + x] = img.pixels[(y0 + y) * img.width + x0 + x]
        return GrayImage(w, h, p)
    }
}
