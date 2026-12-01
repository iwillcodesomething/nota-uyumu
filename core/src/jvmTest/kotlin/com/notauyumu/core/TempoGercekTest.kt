package com.notauyumu.core

import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Ek görev 3 §3 (DoD 4): tempo haritasının gerçek kayıtta nota başlangıç hatası. Yerel; GERCEK_SES=1 ve
 * GercekSesTest'in önbellekleri (skor, etkinlik, ses-analiz.json) gerekir.
 *
 * Doğru cevap (nota başlangıçları) iki bağımsız yöntemle bulunur ve yalnız ikisinin uyuştuğu anlar sayılır:
 *  A) spektral akı (STFT 1024 / 128 örnek adım, log büyüklüğün pozitif farkı, yerel medyan eşiği, tepe seçimi),
 *  B) perde izi (YIN, 5,8 ms adım): sesin başladığı ya da perdenin ≥ 60 cent değiştiği ve 40 ms sürdüğü an.
 * A'nın tepesi, B'nin bir başlangıcı 50 ms içindeyse doğru cevaptır (zamanı A'nınki: akı daha keskin). Uygulamanın
 * hiçbir parçası (Basic Pitch, hizalama) doğru cevapta kullanılmaz.
 *
 * Bölümler (her kayıtta): tempo haritasından düz tempolu 4 ölçü, yavaşlama/hızlanma içeren bölüm, fermata/duraklama ve
 * ardından 2 ölçü. Hata: doğru cevaptaki her başlangıca en yakın nota başlangıcı (kayıtta bulunan partiler).
 * Sonuç: testdata-ozel/cikti/tempo-gercek.json; görsel inceleme için bölüm başına spektrogram + işaretler (PNG).
 */
class TempoGercekTest {
    private val sr = BasicPitch.SAMPLE_RATE
    private val adim = 128

    @Test
    fun gercekKayittaTempoHaritasiHatasi() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val analiz = File(ozel, "cikti/ses-analiz.json").takeIf { it.exists() } ?: return
        val yalniz = System.getenv("GERCEK_KAYIT")?.split(',')?.map { it.trim() }?.toSet()
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(analiz.readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val gorsel = File(ozel, "cikti/tempo").apply { mkdirs() }
        System.getenv("PENCERE")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.refineWindow = it }
        System.getenv("TEPE")?.toFloatOrNull()?.let { com.notauyumu.core.align.ScoreAligner.refineMinPeak = it }
        val toplu = ArrayList<Double>(); val topluTek = ArrayList<Double>(); val topluCok = ArrayList<Double>()
        val sonuc = ArrayList<Map<String, Any?>>()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (yalniz != null && ad !in yalniz) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            val partiler = o.partiler.toSet().ifEmpty { score.lines.map { it.id }.toSet() }
            // Öne çıkarılmış partili çalışma kaydında bütün partiler duyulur
            val duyulan = if (o.tur == KayitAnalizi.Tur.TUTTI_VURGULU) score.lines.filter { (o.uyum[it.id] ?: 0.0) >= KayitAnalizi.VAR }.map { it.id }.toSet() else partiler
            val notaBas = o.eser.lines.filter { it.id in duyulan }.flatMap { l -> l.notes.map { it.startSec } }.sorted().distinctBy { (it * 200).toLong() }.toDoubleArray()
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val (aki, akiTepe) = spektralAki(ses, 0.06)
            val zayifTepe = spektralAki(ses, 0.015).second
            val perdeBas = perdeBaslangiclari(ses)
            // Güçlü akı tepesi + perde başlangıcı; ya da perde değişimi + (bağlı geçişlerde) zayıf akı tepesi. Zaman: akınınki.
            // Yalnız ikisinin de emin olduğu anlar: güçlü akı tepesi + kararlı perde değişimi/ses başlangıcı (50 ms içinde)
            val dogru = akiTepe.filter { a -> perdeBas.any { abs(it - a) <= 0.05 } }
            check(zayifTepe.size >= akiTepe.size)
            val bolumler = bolumSec(o.eser) + ("tum" to o.eser.measures.indices)
            val tekParti = o.tur == KayitAnalizi.Tur.TEK_PARTI || o.tur == KayitAnalizi.Tur.BIRKAC_PARTI
            val bs = ArrayList<Map<String, Any?>>()
            for ((tur, aralik) in bolumler) {
                val t0 = o.eser.measures[aralik.first].startSec; val t1 = o.eser.measures[aralik.last].endSec
                val d = dogru.filter { it in t0..t1 }
                val isaretli = d.mapNotNull { t -> enYakin(notaBas, t)?.let { (it - t) * 1000 } }.filter { abs(it) < 500 }
                val hatalar = d.map { t -> enYakin(notaBas, t)?.let { abs(it - t) } ?: 0.5 }.map { minOf(it, 0.5) * 1000 }
                val sonra = if (tur == "fermata") {
                    // Fermatadan sonraki 2 ölçü
                    val f = aralik.first + 1
                    val s0 = o.eser.measures.getOrNull(f + 1)?.startSec ?: t1
                    d.filter { it >= s0 }.map { t -> (enYakin(notaBas, t)?.let { abs(it - t) } ?: 0.5).coerceAtMost(0.5) * 1000 }
                } else null
                val etiket = "${o.eser.measures[aralik.first].label}–${o.eser.measures[aralik.last].label}"
                bs += linkedMapOf("tur" to tur, "olcu" to etiket, "bas" to t0, "bit" to t1, "n" to hatalar.size,
                    "hatalar" to hatalar, "isaretli" to isaretli, "sonra" to sonra)
                println("TEMPO $ad $tur ölçü $etiket (%.1f–%.1f sn): n=${hatalar.size} medyan=%.0f ms %%95=%.0f ms ≤50ms=%%%.0f işaretli medyan=%+.0f ms".format(t0, t1, yuzde(hatalar, 0.5), yuzde(hatalar, 0.95), 100.0 * hatalar.count { it <= 50 } / maxOf(1, hatalar.size), yuzde(isaretli, 0.5)) +
                    (sonra?.let { " fermata sonrası medyan=%.0f ms (n=${it.size})".format(yuzde(it, 0.5)) } ?: ""))
                if (tur == "tum") { toplu += hatalar; (if (tekParti) topluTek else topluCok) += hatalar }
                if (tur != "tum") resim(File(gorsel, "${ad.substringBeforeLast('.')}-$tur.png"), ses, t0, t1, aki, akiTepe, perdeBas, dogru, notaBas)
            }
            sonuc += linkedMapOf("kayit" to ad, "eser" to eserAd, "tur" to o.tur.ad, "tekParti" to tekParti,
                "akiTepe" to akiTepe.size, "perdeBas" to perdeBas.size, "dogru" to dogru.size, "bolumler" to bs)
        }
        for ((ad, h) in listOf("hepsi" to toplu, "tek/birkaç parti" to topluTek, "tutti/piyanolu" to topluCok))
            println("TEMPO TOPLU $ad: n=${h.size} medyan=%.0f ms %%95=%.0f ms ≤50ms=%%%.0f".format(yuzde(h, 0.5), yuzde(h, 0.95), 100.0 * h.count { it <= 50 } / maxOf(1, h.size)))
        File(ozel, "cikti/tempo-gercek.json").writeText(Json.write(mapOf("kayitlar" to sonuc)))
    }

    private fun yuzde(x: List<Double>, p: Double): Double = if (x.isEmpty()) Double.NaN else x.sorted()[((x.size - 1) * p).toInt()]

    private fun enYakin(a: DoubleArray, t: Double): Double? {
        if (a.isEmpty()) return null
        var i = a.binarySearch(t); if (i < 0) i = -i - 1
        return listOfNotNull(a.getOrNull(i - 1), a.getOrNull(i)).minBy { abs(it - t) }
    }

    /** A) Spektral akı ve tepeleri (sn). */
    private fun spektralAki(x: FloatArray, esik: Double): Pair<DoubleArray, List<Double>> {
        val n = 1024; val fft = Fft(n)
        val w = DoubleArray(n) { 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / n) }
        val kare = (x.size - n) / adim
        val onceki = DoubleArray(n / 2)
        val aki = DoubleArray(kare)
        val re = DoubleArray(n); val im = DoubleArray(n)
        // Yalnız 80 Hz – 5 kHz (ses ve piyano; nefes ve uğultu dışarıda)
        val b0 = 80 * n / sr; val b1 = 5000 * n / sr
        for (f in 0 until kare) {
            for (i in 0 until n) { re[i] = x[f * adim + i] * w[i]; im[i] = 0.0 }
            fft.transform(re, im)
            var s = 0.0
            for (b in b0 until b1) {
                val m = ln(1 + 100 * sqrt(re[b] * re[b] + im[b] * im[b]))
                s += maxOf(0.0, m - onceki[b]); onceki[b] = m
            }
            aki[f] = s
        }
        val enb = aki.maxOrNull() ?: 1.0
        for (i in aki.indices) aki[i] /= enb
        // Tepe: ±30 ms yerel en büyük, yerel medyan (±0,25 sn) + 0,06'nın üstünde, en az 70 ms arayla
        val r = (0.03 * sr / adim).toInt(); val m = (0.25 * sr / adim).toInt()
        val tepe = ArrayList<Double>()
        var son = -1e9
        for (i in aki.indices) {
            val a = maxOf(0, i - r); val b = minOf(aki.size - 1, i + r)
            if ((a..b).any { aki[it] > aki[i] }) continue
            val p = aki.copyOfRange(maxOf(0, i - m), minOf(aki.size, i + m)).sorted()
            if (aki[i] < p[p.size / 2] + esik) continue
            val t = (i * adim + n / 2).toDouble() / sr
            if (t - son < 0.07) continue
            tepe += t; son = t
        }
        return aki to tepe
    }

    /** B) Perde izinden başlangıçlar (sn): sesin başladığı ya da perdenin ≥ 60 cent değiştiği an (40 ms süren). */
    private fun perdeBaslangiclari(x: FloatArray): List<Double> {
        val pt = PitchTracker(sr, 1024, adim)
        val o = pt.push(x)
        val t = DoubleArray(o.size / 2) { (o[2 * it] - pt.windowSec * sr / 2) / sr }
        val m = DoubleArray(o.size / 2) { o[2 * it + 1] }
        val k = (0.08 * sr / adim).toInt().coerceAtLeast(2)
        // Pencere medyanı; pencere kararsızsa (vibrato ya da kayma: çeyrekler arası > 0,5 yarım ses) null
        fun med(a: Int, b: Int): Double? {
            val v = (a until b).mapNotNull { m.getOrNull(it)?.takeIf { x -> !x.isNaN() } }.sorted()
            if (v.size < (b - a) * 0.7) return null
            if (v[v.size * 3 / 4] - v[v.size / 4] > 0.5) return null
            return v[v.size / 2]
        }
        val out = ArrayList<Double>()
        var son = -1e9
        for (i in k until m.size - k) {
            val once = med(i - k, i); val sonra = med(i, i + k) ?: continue
            // Ses başlangıcı: önceki 60 ms tamamen sessiz (nefes, sus, ünsüz), sonrası 80 ms kararlı perde
            val bas = (i - (k * 3) / 4 until i).all { m[it].isNaN() } && !m[i].isNaN()
            // Bağlı perde geçişleri (kayarak giriş, portamento) başlangıç anını belirsiz kılar: doğru cevaba alınmaz
            val degisim = false && once != null && abs(sonra - (once ?: sonra)) >= 0.8
            if ((bas || degisim) && t[i] - son > 0.07) { out += t[i]; son = t[i] }
        }
        return out
    }

    /** Ölçü sıraları: düz (4 ölçü), değişim (yavaşlama/hızlanma ±1), fermata (önce 1, sonra 2 ölçü). */
    private fun bolumSec(e: Score): List<Pair<String, IntRange>> {
        val m = e.measures
        val t = m.map { o -> val q = if (o.quarters > 0) o.quarters else o.beats.size.toDouble().coerceAtLeast(1.0); q * 60 / (o.endSec - o.startSec).coerceAtLeast(0.05) }
        val med = t.sorted()[t.size / 2]
        val out = ArrayList<Pair<String, IntRange>>()
        // Düz: 8 ölçülük pencerede tempo sapmasının en küçük olduğu yer
        val dn = minOf(8, m.size)
        (0..m.size - dn).minByOrNull { i -> (i until i + dn).sumOf { abs(t[it] / med - 1) } }?.let { out += "duz" to (it until it + dn) }
        // Değişim: 3 ölçülük ortalamada %15'ten büyük ve en az 2 ölçü süren sapma
        val ts = t.indices.map { i -> val v = (maxOf(0, i - 1)..minOf(t.size - 1, i + 1)).map { t[it] }.sorted(); v[v.size / 2] / med }
        (1 until ts.size - 1).firstOrNull { i -> abs(ts[i] - 1) > 0.15 && abs(ts[i + 1] - 1) > 0.15 && (ts[i] < 1) == (ts[i + 1] < 1) }
            ?.let { out += "degisim" to (maxOf(0, it - 1)..minOf(m.size - 1, it + 2)) }
        // Fermata: tek ölçü medyanın %60'ından yavaş, komşuları olağan
        (1 until t.size - 2).firstOrNull { i -> t[i] / med < 0.6 && t[i - 1] / med > 0.8 && t[i + 1] / med > 0.8 }
            ?.let { out += "fermata" to (it - 1..minOf(m.size - 1, it + 2)) }
        return out
    }

    /** Görsel inceleme: spektrogram (üstte), akı eğrisi, işaretler: A tepeleri (mavi), B başlangıçları (yeşil), doğru (beyaz), nota (kırmızı). */
    private fun resim(f: File, x: FloatArray, t0: Double, t1: Double, aki: DoubleArray, tepe: List<Double>, perde: List<Double>, dogru: List<Double>, nota: DoubleArray) {
        val gen = 1600; val yuk = 520
        val img = BufferedImage(gen, yuk, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = Color.BLACK; g.fillRect(0, 0, gen, yuk)
        val n = 1024; val fft = Fft(n)
        val re = DoubleArray(n); val im = DoubleArray(n)
        fun px(t: Double) = ((t - t0) / (t1 - t0) * gen).toInt()
        for (c in 0 until gen) {
            val s = ((t0 + (t1 - t0) * c / gen) * sr).toInt()
            if (s < 0 || s + n > x.size) continue
            for (i in 0 until n) { re[i] = x[s + i].toDouble() * (0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * i / n)); im[i] = 0.0 }
            fft.transform(re, im)
            for (r in 0 until 380) {
                val b = 2 + r * 230 / 380 // ~0–5 kHz
                val v = (ln(1 + 50 * sqrt(re[b] * re[b] + im[b] * im[b])) / 6).coerceIn(0.0, 1.0)
                img.setRGB(c, 379 - r, Color((v * 255).toInt(), (v * 200).toInt(), (v * 80).toInt()).rgb)
            }
        }
        g.color = Color.GRAY
        for (c in 0 until gen) { val i = (((t0 + (t1 - t0) * c / gen) * sr - n / 2) / adim).toInt(); if (i in aki.indices) g.drawLine(c, 500, c, 500 - (aki[i] * 110).toInt()) }
        fun cizgi(ts: Iterable<Double>, c: Color, y0: Int, y1: Int) { g.color = c; for (t in ts) if (t in t0..t1) g.drawLine(px(t), y0, px(t), y1) }
        cizgi(nota.asIterable(), Color.RED, 0, 120)
        cizgi(tepe, Color.CYAN, 380, 440)
        cizgi(perde, Color.GREEN, 440, 500)
        cizgi(dogru, Color.WHITE, 120, 380)
        g.dispose()
        ImageIO.write(img, "png", f)
    }
}
