package com.notauyumu.core.omr

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * v6 K-095 (DENEYSEL): yazı okuyucusuz tempo işareti tanıma. Tempo bandında "♩ = NN" kalıbı (ve [sozcuk] açıksa
 * "rit." / "rall." / "a tempo") Verovio'nun çizdiği işaretlerden üretilmiş şablonlarla ([TempoSablonlari]) bulunur:
 * 1. bant u = [TempoSablonlari.U] piksele ölçeklenir, yerel kâğıt düzeyine göre mürekkep haritası çıkar,
 * 2. bağlı bileşenlerden yazı satırı adayları (rakam boyunda bileşenler, ortak taban),
 * 3. satırda "=" şablonu aranır; sağında 2–3 rakam (her konumda en iyi rakam şablonu, Pearson benzerliği),
 * 4. işaretin başı: "=" solundaki ♩ ve aynı tabanda bitişik sözcük ("Andante").
 * Saf Kotlin (yalnız kotlin.math), ağsız, ek bağımlılıksız; commonMain'e taşınabilir.
 */
object TempoRakamTanici {
    /** [x]: işaretin bant içindeki sol kenarı (bant pikseli). [puan]: en zayıf parçanın benzerliği. */
    data class Bulgu(val tur: TempoIsaretOkuyucu.Tur, val bpm: Double?, val x: Int, val metin: String, val puan: Double)

    /** Eşikler (ayar yalnız eğitim yarısında, K-095 ön-kayıt). */
    var esikEsit = 0.55
    var esikRakam = 0.55
    var esikUcuncu = 0.65
    var esikSozcuk = 0.6

    var ayrinti: ((String) -> Unit)? = null

    private class Harita(val w: Int, val h: Int, val v: FloatArray) {
        operator fun get(x: Int, y: Int): Float = if (x < 0 || y < 0 || x >= w || y >= h) 0f else v[y * w + x]
    }

    private class Bilesen(val x0: Int, val y0: Int, val x1: Int, val y1: Int, val n: Int) {
        val w get() = x1 - x0; val h get() = y1 - y0
    }

    /**
     * R3 (K-095): rakam, "=" ve ♩ şablonlarının bulanık kopyaları (Gauss σ, şablon pikseli; 0 = yalnız kendisi) ve bandın denenen ölçekleri
     * (yazı / u oranı beklenenin katı). Her konumda kopyaların en iyisi; ölçekler arası aynı yerdeki bulgulardan en
     * yüksek puanlı kalır.
     */
    var bulanikSigma: List<Double> = listOf(0.0)

    /**
     * D1 (K-096): işaretin başı ♩ benzerliğinden bağımsız: ♩'nun beklenen yerinden (`=` merkezinden [TempoSablonlari.NOTA_ADIM]
     * solda) başlar, sonra bitişik sözcük zinciri. K-095 R3'te ♩ eşiği rakam eşiğine (0,65) bağlıydı; ♩ bulunamayınca baş
     * "="de kalıyor ve önündeki terime ("Andante") uzamıyordu.
     */
    var notaBagimsizBas = false
    var olcekler: List<Double> = listOf(1.0)

    /** Sözcük şablonları bulanık kopyasız (R2 ile aynı). */
    private val SOZCUK_SIGMA = listOf(0.0)

    fun oku(bant: GrayImage, u: Double, sozcuk: Boolean = false): List<Bulgu> {
        if (u <= 0 || bant.width < 8 || bant.height < 8) return emptyList()
        val tum = olcekler.flatMap { k -> okuOlcek(bant, u * k, sozcuk) }.sortedByDescending { it.puan }
        val out = ArrayList<Bulgu>()
        for (b in tum) if (out.none { it.tur == b.tur && abs(it.x - b.x) < 2 * u }) out += b
        return out.sortedBy { it.x }
    }

    private fun okuOlcek(bant: GrayImage, u: Double, sozcuk: Boolean): List<Bulgu> {
        val f = TempoSablonlari.U / u
        val w = max(1, (bant.width * f).roundToInt()); val h = max(1, (bant.height * f).roundToInt())
        val g = bant.resized(w, h)
        val ink = murekkep(g)
        ayrinti?.invoke(" tanıyıcı bant ${bant.width}x${bant.height} u=${iki(u)}")
        val satirlar = satirlar(ink)
        val out = ArrayList<Bulgu>()
        for ((tab, bil) in satirlar) {
            val gx0 = bil.minOf { it.x0 }; val gx1 = bil.maxOf { it.x1 }
            ayrinti?.invoke("  satır taban=$tab x=$gx0..$gx1 h=${bil.map { it.h }}")
            out += sayili(ink, tab, gx0, gx1, bil).map { it.copy(x = (it.x / f).roundToInt()) }
            if (sozcuk) out += sozcukler(ink, tab, gx0, gx1).map { it.copy(x = (it.x / f).roundToInt()) }
        }
        return out.sortedBy { it.x }
    }

    /** Mürekkep: yerel kâğıt düzeyi (1,5u blokların %80 dilimi, komşu bloklarla en büyük) karşısında koyuluk. */
    private fun murekkep(g: GrayImage): Harita {
        val b = (1.5 * TempoSablonlari.U).roundToInt()
        val bw = (g.width + b - 1) / b; val bh = (g.height + b - 1) / b
        val kagit = IntArray(bw * bh)
        val hist = IntArray(256)
        for (by in 0 until bh) for (bx in 0 until bw) {
            hist.fill(0); var n = 0
            for (y in by * b until min(g.height, (by + 1) * b)) for (x in bx * b until min(g.width, (bx + 1) * b)) { hist[g[x, y]]++; n++ }
            var k = 0; var s = 0; val hedef = (0.2 * n).toInt()
            for (i in 255 downTo 0) { s += hist[i]; if (s > hedef) { k = i; break } }
            kagit[by * bw + bx] = k
        }
        val kg = IntArray(bw * bh) { i ->
            val bx = i % bw; val by = i / bw; var m = 0
            for (dy in -1..1) for (dx in -1..1) { val xx = bx + dx; val yy = by + dy; if (xx in 0 until bw && yy in 0 until bh) m = max(m, kagit[yy * bw + xx]) }
            m
        }
        val v = FloatArray(g.width * g.height)
        for (y in 0 until g.height) for (x in 0 until g.width) {
            val bg = kg[(y / b) * bw + x / b].toFloat()
            val d = (bg - g[x, y]) / max(bg * 0.5f, 40f)
            v[y * g.width + x] = ((d - 0.2f) / 0.6f).coerceIn(0f, 1f)
        }
        return Harita(g.width, g.height, v)
    }

    /** Yazı satırı adayları: rakam boyunda (≈ 1,2u–2,4u) bileşenler, tabanı yakın ve aralığı ≤ 3u olanlar bir satır. */
    private fun satirlar(ink: Harita): List<Pair<Int, List<Bilesen>>> {
        val U = TempoSablonlari.U
        val bil = bilesenler(ink).filter { it.h in (1.2 * U).toInt()..(2.45 * U).toInt() && it.w <= 10 * U && it.n >= U }
        val satir = ArrayList<MutableList<Bilesen>>()
        for (c in bil.sortedBy { it.x0 }) {
            val s = satir.firstOrNull { l -> abs(l.map { it.y1 }.sorted()[l.size / 2] - c.y1) <= 0.3 * U && c.x0 - l.maxOf { it.x1 } <= 3 * U }
            if (s != null) s += c else satir += mutableListOf(c)
        }
        return satir.map { l -> l.map { it.y1 }.sorted()[l.size / 2] to l }
    }

    private fun bilesenler(ink: Harita): List<Bilesen> {
        val w = ink.w; val h = ink.h
        val gor = BooleanArray(w * h)
        val out = ArrayList<Bilesen>()
        val yigin = IntArray(w * h)
        for (i in 0 until w * h) {
            if (gor[i] || ink.v[i] < 0.5f) continue
            var sp = 0; yigin[sp++] = i; gor[i] = true
            var x0 = w; var y0 = h; var x1 = 0; var y1 = 0; var n = 0
            while (sp > 0) {
                val p = yigin[--sp]; val px = p % w; val py = p / w; n++
                x0 = min(x0, px); x1 = max(x1, px); y0 = min(y0, py); y1 = max(y1, py)
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = px + dx; val yy = py + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val q = yy * w + xx
                    if (!gor[q] && ink.v[q] >= 0.5f) { gor[q] = true; yigin[sp++] = q }
                }
            }
            out += Bilesen(x0, y0, x1 + 1, y1 + 1, n)
        }
        return out
    }

    /**
     * Şablonun bir kopyası (σ = 0: kendisi); [pad] her yandaki ek kenar. K-101: [st] ve [stt] (şablon değerlerinin ve
     * karelerinin toplamı) [benzerlik]'teki toplama sırasıyla bir kez hesaplanır (aynı değer).
     */
    private class Kopya(val w: Int, val h: Int, val altTaban: Int, val pad: Int, val m: FloatArray) {
        val st: Double; val stt: Double
        init {
            var a = 0.0; var b = 0.0
            for (r in 0 until h) for (c in 0 until w) { val t = m[r * w + c].toDouble(); a += t; b += t * t }
            st = a; stt = b
        }
    }

    private val kopyalar = HashMap<Pair<String, Double>, Kopya>()

    private fun kopya(s: TempoSablonlari.Sablon, sigma: Double): Kopya = kopyalar.getOrPut(s.ad to sigma) {
        if (sigma <= 0.0) return@getOrPut Kopya(s.w, s.h, s.altTaban, 0, s.m)
        val p = kotlin.math.ceil(2 * sigma).toInt()
        val w = s.w + 2 * p; val h = s.h + 2 * p
        val r = kotlin.math.ceil(3 * sigma).toInt()
        val k = DoubleArray(2 * r + 1) { kotlin.math.exp(-((it - r) * (it - r)) / (2 * sigma * sigma)) }.let { a -> val t = a.sum(); DoubleArray(a.size) { a[it] / t } }
        val a = FloatArray(w * h); for (y in 0 until s.h) for (x in 0 until s.w) a[(y + p) * w + x + p] = s.m[y * s.w + x]
        val b = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var t = 0.0; for (i in -r..r) { val xx = x + i; if (xx in 0 until w) t += k[i + r] * a[y * w + xx] }; b[y * w + x] = t.toFloat() }
        val c = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) { var t = 0.0; for (i in -r..r) { val yy = y + i; if (yy in 0 until h) t += k[i + r] * b[yy * w + x] }; c[y * w + x] = t.toFloat() }
        Kopya(w, h, s.altTaban + p, p, c)
    }

    /** Şablonun ([s]) kopyaları ([kopya]) bir kez; K-101: her konumda yeniden aranmaz. */
    private fun kopyalari(s: TempoSablonlari.Sablon, sigmalar: List<Double>): Array<Kopya> = Array(sigmalar.size) { kopya(s, sigmalar[it]) }

    /** Şablonun alt kenarı `taban + altTaban` olacak biçimde x'e yerleşince Pearson benzerliği (kopyaların [ks] en iyisi). */
    private fun benzerlik(ink: Harita, ks: Array<Kopya>, x: Int, taban: Int): Double {
        var best = -1.0
        for (k in ks) best = max(best, benzerlik(ink, k, x, taban))
        return best
    }

    private fun benzerlik(ink: Harita, s: Kopya, x0: Int, taban: Int): Double {
        val x = x0 - s.pad
        val yTop = taban + s.altTaban - s.h
        var ss = 0.0; var sss = 0.0; var sts = 0.0
        val st = s.st; val stt = s.stt
        val n = s.w * s.h
        // K-101: yalnız haritanın içindeki pikseller, aynı sırayla. Dışarısı 0 sayılıyordu: 0 eklemek toplamları
        // değiştirmez (toplamlar +0,0'dan başlar), sonuç aynı.
        val iv = ink.v; val iw = ink.w
        val r0 = max(0, -yTop); val r1 = min(s.h, ink.h - yTop)
        val c0 = max(0, -x); val c1 = min(s.w, iw - x)
        for (r in r0 until r1) {
            val ro = (yTop + r) * iw + x; val so = r * s.w
            for (c in c0 until c1) {
                val t = s.m[so + c].toDouble(); val v = iv[ro + c].toDouble()
                ss += v; sss += v * v; sts += t * v
            }
        }
        val vt = stt - st * st / n; val vs = sss - ss * ss / n
        if (vt <= 1e-9 || vs <= 1e-9) return 0.0
        return (sts - st * ss / n) / sqrt(vt * vs)
    }

    private fun iki(d: Double): String = ((d * 100).roundToInt() / 100.0).toString()

    private data class Yer(val p: Double, val x: Int, val taban: Int)

    /** [x] aralığında, taban ±2 içinde en iyi yer. */
    private fun enIyi(ink: Harita, ks: Array<Kopya>, xa: Int, xb: Int, taban: Int): Yer {
        var best = Yer(-1.0, xa, taban)
        for (x in xa..xb) for (dy in -2..2) {
            val p = benzerlik(ink, ks, x, taban + dy)
            if (p > best.p) best = Yer(p, x, taban + dy)
        }
        return best
    }

    private fun sayili(ink: Harita, taban: Int, gx0: Int, gx1: Int, bil: List<Bilesen>): List<Bulgu> {
        val U = TempoSablonlari.U
        val es = TempoSablonlari.ESIT
        val xa = max(0, gx0 - 3 * U); val xb = min(ink.w - es.w, gx1)
        if (xb < xa) return emptyList()
        // "=" adayları: her x'te taban ±2 içinde en iyi; yerel en büyükler (±0,5u)
        val esK = kopyalari(es, bulanikSigma)
        val rakamK = TempoSablonlari.RAKAMLAR.map { kopyalari(it, bulanikSigma) }
        val notaK = kopyalari(TempoSablonlari.NOTA, bulanikSigma)
        val p = DoubleArray(xb - xa + 1); val ty = IntArray(p.size)
        for (i in p.indices) { val y = enIyi(ink, esK, xa + i, xa + i, taban); p[i] = y.p; ty[i] = y.taban }
        val out = ArrayList<Bulgu>()
        val r = U / 2
        if (ayrinti != null) { val im = p.indices.maxByOrNull { p[it] }; if (im != null) ayrinti?.invoke("   en iyi '=' x=${xa + im} p=${iki(p[im])}") }
        for (i in p.indices) {
            if (p[i] < esikEsit) continue
            if ((max(0, i - r)..min(p.size - 1, i + r)).any { p[it] > p[i] || (p[it] == p[i] && it < i) }) continue
            val xe = xa + i; val tb = ty[i]
            val rakamlar = ArrayList<Pair<Int, Yer>>()
            // Rakamlar eş genişlikli: beklenen merkez "=" merkezinden ESIT_ADIM, sonra her basamakta RAKAM_ADIM (±4 px)
            var c = xe + es.w / 2.0 + TempoSablonlari.ESIT_ADIM
            for (k in 0 until 3) {
                var best: Pair<Int, Yer>? = null
                for ((d, s) in TempoSablonlari.RAKAMLAR.withIndex()) {
                    val x = (c - s.w / 2.0).roundToInt()
                    val y = enIyi(ink, rakamK[d], x - 4, x + 4, tb)
                    if (best == null || y.p > best.second.p) best = d to y
                }
                val esik = if (k < 2) esikRakam else esikUcuncu
                if (best == null || best.second.p < esik) break
                rakamlar += best
                c = best.second.x + TempoSablonlari.RAKAMLAR[best.first].w / 2.0 + TempoSablonlari.RAKAM_ADIM
            }
            if (rakamlar.size < 2) continue
            var deger = rakamlar.take(2).fold(0) { a, d -> a * 10 + d.first }
            var kullan = 2
            if (rakamlar.size == 3) {
                val d3 = deger * 10 + rakamlar[2].first
                if (d3 in 30..250) { deger = d3; kullan = 3 }
            }
            if (deger !in 30..250) continue
            val puan = min(p[i], rakamlar.take(kullan).minOf { it.second.p })
            // İşaretin başı: ♩ (varsa) ve aynı tabanda bitişik sözcük
            val nota = TempoSablonlari.NOTA
            val nx = (xe + es.w / 2.0 - TempoSablonlari.NOTA_ADIM - nota.w / 2.0).roundToInt()
            val ny = enIyi(ink, notaK, max(0, nx - 4), max(0, nx + 4), tb)
            var bas = if (notaBagimsizBas) min(xe, max(0, nx)) else if (ny.p >= esikRakam) ny.x else xe
            var degisti = true
            while (degisti) {
                degisti = false
                for (c in bil) if (c.x0 < bas && c.x1 >= bas - U && c.x1 <= bas + U / 2) { bas = c.x0; degisti = true }
            }
            val metin = "=" + rakamlar.take(kullan).joinToString("") { it.first.toString() }
            ayrinti?.invoke("rakam: $metin x=$xe taban=$tb esit=${iki(p[i])} rakam=${rakamlar.joinToString { "${it.first}:${iki(it.second.p)}" }} nota=${iki(ny.p)}")
            out += Bulgu(TempoIsaretOkuyucu.Tur.SAYILI, deger.toDouble(), bas, metin, puan)
        }
        return out
    }

    private fun sozcukler(ink: Harita, taban: Int, gx0: Int, gx1: Int): List<Bulgu> {
        val U = TempoSablonlari.U
        val out = ArrayList<Bulgu>()
        for ((s, tur) in listOf(TempoSablonlari.RIT to TempoIsaretOkuyucu.Tur.YAVASLAMA, TempoSablonlari.RALL to TempoIsaretOkuyucu.Tur.YAVASLAMA,
                                TempoSablonlari.ATEMPO to TempoIsaretOkuyucu.Tur.DONUS)) {
            val xa = max(0, gx0 - U / 2); val xb = min(ink.w - s.w, gx1 - s.w / 2)
            if (xb < xa) continue
            val sK = kopyalari(s, SOZCUK_SIGMA)
            val p = DoubleArray(xb - xa + 1) { enIyi(ink, sK, xa + it, xa + it, taban).p }
            for (i in p.indices) {
                if (p[i] < esikSozcuk) continue
                if ((max(0, i - s.w / 2)..min(p.size - 1, i + s.w / 2)).any { p[it] > p[i] || (p[it] == p[i] && it < i) }) continue
                ayrinti?.invoke("sözcük: ${s.ad} x=${xa + i} p=${iki(p[i])}")
                out += Bulgu(tur, null, xa + i, s.ad, p[i])
            }
        }
        return out
    }
}
