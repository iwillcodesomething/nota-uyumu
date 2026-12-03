package com.notauyumu.core.align

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.ln

/**
 * Nota ile referans kaydı eşleştirir.
 *
 * Kayıt, notanın herhangi bir yerinden başlayıp herhangi bir yerinde bitebilir (ör. girişi atlayıp
 * doğrudan ana melodiden başlayan kayıt). Eşleştirme kroma (12 ses sınıfı) özellikleri üzerinde,
 * kaydın tamamını notanın bir alt dizisine oturtan DTW ile yapılır; tempo farkı ±2 kata kadar ve
 * yer yer değişebilir.
 *
 * Sonuçta:
 *  - nota kaydın zamanına taşınır ([retime]) — böylece kayıt eşlik olarak senkron çalınır,
 *  - her partinin kayıtla uyumu ölçülür ([agreement]),
 *  - istenirse kaydın açıkça farklı duyduğu notalar (oktav / yarım ses) düzeltilir ([correct]).
 */
object ScoreAligner {
    /** Özellik adımı (sn). */
    const val STEP = 0.1

    /** Eşleşme: [scoreSec] ↔ [recSec] çiftleri, ikisi de artan. */
    /** Notadaki bir ölçünün kayıtta söylendiği bir geçiş (tekrarlarda aynı ölçü birden çok kez geçer). */
    class Visit(val measure: Int, val recStart: Double, val recEnd: Double)

    /** [notadaYok]: kaydın notada karşılığı olmayan bölümleri (sn; G5 T7): hiçbir ölçüye bağlanmaz, güvensizdir. */
    class Alignment(val scoreSec: DoubleArray, val recSec: DoubleArray, val cost: Double, val visits: List<Visit>? = null, val pathJumped: Boolean = false,
                    val notadaYok: List<ClosedFloatingPointRange<Double>> = emptyList()) {
        /** Kayıt notada geri ya da ileri atladı mı (tekrar, D.S., 1./2. bitiş)? */
        val hasJumps: Boolean get() = visits != null && visits.zipWithNext().any { (a, b) -> b.measure != a.measure + 1 }

        val scoreStart get() = scoreSec.first()
        val scoreEnd get() = scoreSec.last()
        val recStart get() = recSec.first()
        val recEnd get() = recSec.last()

        /** Nota zamanının kayıttaki karşılığı (doğrusal ara değer; uçlarda dış değer). */
        fun recTimeOf(t: Double): Double {
            val n = scoreSec.size
            if (n == 1) return recSec[0] + (t - scoreSec[0])
            var i = scoreSec.binarySearch(t).let { if (it >= 0) it else -it - 2 }.coerceIn(0, n - 2)
            while (i < n - 2 && scoreSec[i + 1] <= scoreSec[i]) i++
            val s0 = scoreSec[i]; val s1 = scoreSec[i + 1]
            if (s1 - s0 < 1e-9) return recSec[i]
            return recSec[i] + (t - s0) * (recSec[i + 1] - recSec[i]) / (s1 - s0)
        }
    }

    // ---------- Özellikler ----------

    /** Notanın kroma dizisi: her [STEP] dilimde çalan seslerin süre ağırlıklı ses sınıfı enerjisi. */
    fun scoreChroma(score: Score): Array<DoubleArray> {
        val end = score.lines.maxOfOrNull { l -> l.notes.maxOfOrNull { it.startSec + it.durationSec } ?: 0.0 } ?: 0.0
        val n = max(1, (end / STEP).roundToInt() + 1)
        val c = Array(n) { DoubleArray(12) }
        for (l in score.lines) for (note in l.notes) {
            val a = note.startSec; val b = note.startSec + note.durationSec
            var k = (a / STEP).toInt()
            while (k < n && k * STEP < b) {
                val ov = min(b, (k + 1) * STEP) - max(a, k * STEP)
                if (ov > 0) c[k][Math.floorMod(note.midi, 12)] += ov / STEP
                k++
            }
        }
        return c.map(::normalize).toTypedArray()
    }

    /** Kaydın kroma dizisi: Basic Pitch nota olasılıkları [STEP] dilimlere toplanır. */
    fun recordingChroma(act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Array<DoubleArray> {
        if (act.nFrames == 0) return emptyArray()
        val end = time(act.nFrames - 1)
        val n = (end / STEP).toInt() + 1
        val c = Array(n) { DoubleArray(12) }
        val lo = 36 - BasicPitch.MIDI_OFFSET; val hi = 88 - BasicPitch.MIDI_OFFSET
        for (f in 0 until act.nFrames) {
            val k = (time(f) / STEP).toInt().coerceIn(0, n - 1)
            val row = act.note[f]
            for (p in lo until hi) {
                val v = row[p]
                if (v > 0.15f) c[k][(p + BasicPitch.MIDI_OFFSET) % 12] += (v - 0.15f).toDouble()
            }
        }
        return c
    }

    private fun normalize(v: DoubleArray): DoubleArray {
        val s = sqrt(v.sumOf { it * it })
        return if (s < 1e-9) v else DoubleArray(12) { v[it] / s }
    }

    private fun energy(v: DoubleArray) = v.sum()

    // ---------- Eşleştirme ----------

    /**
     * Kaydı notaya oturtur. Kaydın başındaki/sonundaki sessiz kısım (enerjisi düşük dilimler) atlanır;
     * kalanın tamamı notanın bitişik bir bölümüne eşlenir. Eşleşme yoksa null.
     */
    fun align(score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Alignment? =
        align(scoreChroma(score), recordingChroma(act, time), MeasureFrames.of(score, 1), duzgun = true)

    /** Ölçü başlangıç/bitiş dilimleri (tekrar sıçramaları yalnızca ölçü sınırlarında yapılır). */
    /**
     * [kaynak]/[hedef]: sıçramanın çıkabileceği ölçü sonları / varabileceği ölçü başları (null: hepsi). [ceza]: bu
     * sıçramaların cezası (null: [jumpPenalty]). Görev 3 A: formuna göre açılmış eserde yalnız bölüm sınırları.
     */
    /** [serbest]: tempo düzgünlüğü cezasının gevşediği ölçüler (EK §2.2: bölüm başı; notadaki tempo işaretleri [tempoSerbest]). */
    class MeasureFrames(val starts: IntArray, val ends: IntArray, val kaynak: BooleanArray? = null, val hedef: BooleanArray? = null, val ceza: Float? = null,
                        val serbest: BooleanArray? = null) {
        companion object {
            fun of(score: Score, pool: Int, formaGore: Boolean = false): MeasureFrames? {
                if (score.measures.size < 2) return null
                val st = score.measures.map { (it.startSec / STEP / pool).roundToInt() }
                val en = score.measures.map { maxOf((it.endSec / STEP / pool).roundToInt() - 1, 0) }
                val isaretli = tempoSerbest(score)
                if (!formaGore) return MeasureFrames(st.toIntArray(), en.zip(st).map { (e, b) -> maxOf(e, b) }.toIntArray(), serbest = isaretli)
                // Açılmış eserde bölüm sınırı: ardışık iki ölçünün özgün sırası art arda değil (tekrar, dolap, D.S. sıçraması)
                val asil = score.measures.map { it.label.toIntOrNull() ?: Int.MIN_VALUE }
                val n = asil.size
                val bolumSonu = BooleanArray(n) { i -> i == n - 1 || asil[i + 1] != asil[i] + 1 }
                val bolumBasi = BooleanArray(n) { i -> i == 0 || asil[i] != asil[i - 1] + 1 }
                return MeasureFrames(st.toIntArray(), en.zip(st).map { (e, b) -> maxOf(e, b) }.toIntArray(), bolumSonu, bolumBasi, formSicramaCezasi,
                    BooleanArray(n) { isaretli[it] || bolumBasi[it] })
            }
        }
    }

    /**
     * Tempo düzgünlüğünün gevşediği ölçüler: notada tempo işareti (rit., accel., fermata, a tempo) olan ölçü ve
     * sonrası. İşaretler henüz okunmuyor (Score modelinde alan yok, OCR'a eklenmedi): ölçü süresi sıçrayan ölçü (notada
     * tempo/ölçü birimi değişikliği) ve eserin son iki ölçüsü (yaygın son yavaşlama) işaretli sayılır.
     */
    fun tempoSerbest(score: Score): BooleanArray {
        val m = score.measures
        val sn = m.map { if (it.quarters > 0) (it.endSec - it.startSec) / it.quarters else 0.0 }
        return BooleanArray(m.size) { i -> i >= m.size - 2 || (i > 0 && sn[i] > 0 && sn[i - 1] > 0 && kotlin.math.abs(ln(sn[i] / sn[i - 1])) > 0.05) }
    }

    /** Formuna göre açılmış eserde bölüm sınırında yeniden başlama/atlama cezası (Görev 3 A; ölçümle ayarlanır). */
    @JvmStatic var formSicramaCezasi = 25.0f

    /**
     * G5 T7: kaydın notada olmayan bir dilimine (giriş, kuyruk, notadan sapma) bağlanmanın dilim başına maliyeti (0: kapalı).
     * Kroma uyumsuzluğuyla aynı birim (0 tam uyum, 1 hiç uyum yok); ölçümle seçilir.
     */
    @JvmStatic var notadaYokMaliyet = 0.45f

    /**
     * Kayda göre "notada yok" maliyeti: ilk geçişin yolundaki (sesli dilimlerde) ortalama uyumsuzluğun bu katı, en az
     * [notadaYokMaliyet], en çok [notadaYokUst] (0: hep [notadaYokMaliyet]). Gürültülü kayıtta (Kızılcıklar Bas, ortalama
     * 0,24) sabit 0,45 gerçekten söylenen son ölçüleri "notada yok"a atıyordu (yol örtüşmesi %98,5 → %95,4).
     */
    @JvmStatic var notadaYokKat = 2.8f
    @JvmStatic var notadaYokUst = 0.7f

    /** G5 T7: bölüm sınırında "kayıt notadan sapıyor" durumuna giriş ve oradan dönüş cezası (her biri). */
    @JvmStatic var sapmaCezasi = 8.0f

    /**
     * Tekrar sıçraması cezası (ortalama uyumsuzluk birimiyle, ≈ birkaç saniyelik kötü eşleşme). G5 T7: 8 → 20; notada
     * olmayan giriş/kuyruk artık "notada yok" durumuna düşüyor, ucuz sıçrama onları rastgele ölçülere bağlıyordu
     * (J'entends soprano-tenor kuyruğu 96 → 55–57).
     */
    @JvmStatic var jumpPenalty = 20.0f

    /** Nota başlangıcını kayıttaki başlangıca oturtma: arama penceresi (sn) ve en küçük başlangıç olasılığı. */
    @JvmStatic var refineWindow = 0.15
    @JvmStatic var refineMinPeak = 0.5f

    /** Eşleşme ve kaydın notaya göre aktarımı (yarım ses; kayıt notadan [semitones] yüksek). */
    class Match(val alignment: Alignment, val semitones: Int)

    /**
     * Kayıt notadan farklı tonda söylenmiş olabilir (koroların sık yaptığı gibi): 12 aktarım kaba
     * çözünürlükte denenir, en iyisi tam çözünürlükte eşlenir.
     */
    fun alignAnyKey(score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, formaGore: Boolean = false): Match? {
        val sc = scoreChroma(score)
        val rec = recordingChroma(act, time)
        fun pool(a: Array<DoubleArray>, k: Int) = Array((a.size + k - 1) / k) { i ->
            DoubleArray(12) { c -> (i * k until minOf(a.size, i * k + k)).sumOf { a[it][c] } }
        }
        val scC = pool(sc, 4).map(::normalize).toTypedArray()
        val recC = pool(rec, 4)
        var bestK = 0; var bestCost = Double.MAX_VALUE
        for (k in -6..5) {
            val c = align(scC, rotate(recC, -k), MeasureFrames.of(score, 4, formaGore))?.cost ?: continue
            if (c < bestCost) { bestCost = c; bestK = k }
        }
        val al = align(sc, rotate(rec, -bestK), MeasureFrames.of(score, 1, formaGore), duzgun = true) ?: return null
        return Match(al, bestK)
    }

    /** Ton farkı bilinen (ör. kullanıcının düzelttiği) kayıt için eşleme: kayıt notadan [semitones] yüksek. */
    fun alignKey(score: Score, act: BasicPitch.Activations, semitones: Int, time: (Int) -> Double = BasicPitch::frameToTime, formaGore: Boolean = false): Match? {
        val al = align(scoreChroma(score), rotate(recordingChroma(act, time), -semitones), MeasureFrames.of(score, 1, formaGore), duzgun = true) ?: return null
        return Match(al, semitones)
    }

    /** Kroma vektörlerini [k] yarım ses kaydırır (ses sınıfı c → c+k). */
    private fun rotate(a: Array<DoubleArray>, k: Int) = Array(a.size) { i -> DoubleArray(12) { c -> a[i][Math.floorMod(c - k, 12)] } }

    /** Notayı [semitones] yarım ses aktarır. */
    fun transpose(score: Score, semitones: Int): Score =
        if (semitones == 0) score else score.copy(lines = score.lines.map { l -> l.copy(notes = l.notes.map { it.copy(midi = it.midi + semitones) }) })

    /**
     * EK §2.2: ölçü düzeyinde tempo düzgünlüğü cezası (maliyet birimi; 0: kapalı). Ardışık iki ölçünün yerel tempo
     * oranları arasındaki log farkının karesiyle çarpılır. Ölçümle seçilir (docs/GERCEK-TEST-SONUCLARI.md).
     */
    @JvmStatic var tempoDuzgunluk = 20.0

    /** Notada tempo işareti (rit., accel., fermata, a tempo), bölüm sınırı ya da son ölçülerde ceza bu kata iner. */
    @JvmStatic var tempoSerbestKat = 0.1

    /** Ölçü sınırının DTW'nin bulduğu yerden en çok kaç dilim ([STEP]) oynayabileceği. */
    @JvmStatic var sinirPenceresi = 8

    /**
     * DTW ölçü geçişlerinin sınırlarını yeniden kurar (Viterbi). Notada ardışık giden her zincirde (sıçrama zinciri böler)
     * ölçü sınırları DTW'nin yerinden ±[sinirPenceresi] dilim içinde aranır; amaç:
     *  - her ölçü kendi içinde sabit tempoyla eşlenir ve kayıt dilimlerinin kroma uyumsuzluğu toplanır (DTW ile aynı birim),
     *  - eğim kısıtı: ölçünün yerel tempo oranı zincirin ortanca oranının 0,5–2,0 katı dışında olamaz,
     *  - düzgünlük: ardışık ölçülerin oranları arasındaki log farkının karesi × [tempoDuzgunluk]; tempo işaretli/serbest
     *    ölçülerde × [tempoSerbestKat].
     * Kök neden notu: J'entends'teki ×1,5–1,8 sıçramaların asıl kaynağı OMR ölçü uzunluğu hatasıydı (OmrScoreBuilder);
     * bu ceza, tekrarlayan ostinato gibi kromanın belirsiz kaldığı yerlerde DTW'nin tempoyu kaydırmasını önler.
     */
    private fun duzgunSinirlar(v: List<Visit>, mf: MeasureFrames, first: Int, n: Int, m: Int, cost: (Int, Int) -> Float): List<Visit> {
        val out = ArrayList<Visit>()
        var degisti = false
        var a = 0
        while (a < v.size) {
            var b = a
            while (b + 1 < v.size && v[b + 1].measure == v[b].measure + 1 && kotlin.math.abs(v[b + 1].recStart - v[b].recEnd) < 1e-6) b++
            val parca = v.subList(a, b + 1)
            val z = zincir(parca, mf, first, n, m, cost)
            if (z !== parca) degisti = true
            out += z
            a = b + 1
        }
        return if (degisti) out else v
    }

    private fun zincir(v: List<Visit>, mf: MeasureFrames, first: Int, n: Int, m: Int, cost: (Int, Int) -> Float): List<Visit> {
        val k = v.size
        if (k < 3) return v
        val w = sinirPenceresi; val c = 2 * w + 1
        // Sınırlar kayıt dilimi cinsinden (kırpılmış kaydın başına göre)
        val b0 = IntArray(k + 1) { i -> (((if (i < k) v[i].recStart else v[k - 1].recEnd) - STEP / 2) / STEP - first).roundToInt() }
        fun aday(i: Int, d: Int) = b0[i] + d - w
        val uz = IntArray(k) { mf.ends[v[it].measure] - mf.starts[v[it].measure] + 1 }
        val oranlar = (0 until k).map { (b0[it + 1] - b0[it]).toDouble() / uz[it] }.filter { it > 0 }.sorted()
        if (oranlar.isEmpty()) return v
        val g = oranlar[oranlar.size / 2]
        val serbest = BooleanArray(k) { i -> mf.serbest?.getOrNull(v[i].measure) == true || i >= k - 2 }
        val inf = Double.MAX_VALUE / 4
        // M[i][x][y]: ölçü i, sınırları aday(i, y) .. aday(i+1, x)
        val oran = Array(k) { Array(c) { DoubleArray(c) } }
        val mal = Array(k) { i -> Array(c) { x -> DoubleArray(c) { y ->
            val s = aday(i, y); val e = aday(i + 1, x)
            val r = (e - s).toDouble() / uz[i]
            oran[i][x][y] = r
            if (e - s < 1 || s < 0 || e > n || r / g < 0.5 || r / g > 2.0) inf
            else {
                val j0 = mf.starts[v[i].measure]
                var t = 0.0
                for (q in s until e) t += cost(q, (j0 + ((q - s + 0.5) * uz[i] / (e - s)).toInt().coerceAtMost(uz[i] - 1)).coerceAtMost(m - 1))
                t
            }
        } } }
        // D[x][y]: son ölçünün bitiş adayı x, başlangıç adayı y
        var d = Array(c) { x -> DoubleArray(c) { y -> mal[0][x][y] } }
        val geri = Array(k) { Array(c) { IntArray(c) { -1 } } }
        for (i in 1 until k) {
            val lam = tempoDuzgunluk * (if (serbest[i] || serbest[i - 1]) tempoSerbestKat else 1.0)
            val yeni = Array(c) { DoubleArray(c) { inf } }
            for (x in 0 until c) for (y in 0 until c) {
                val m = mal[i][x][y]; if (m >= inf) continue
                val lr = ln(oran[i][x][y])
                var en = inf; var ez = -1
                for (z in 0 until c) {
                    val p = d[y][z]; if (p >= inf) continue
                    val f = lr - ln(oran[i - 1][y][z])
                    val t = p + lam * f * f
                    if (t < en) { en = t; ez = z }
                }
                if (ez >= 0) { yeni[x][y] = en + m; geri[i][x][y] = ez }
            }
            d = yeni
        }
        var bx = -1; var by = -1; var en = inf
        for (x in 0 until c) for (y in 0 until c) if (d[x][y] < en) { en = d[x][y]; bx = x; by = y }
        if (bx < 0) return v
        val sec = IntArray(k + 1)
        sec[k] = bx; sec[k - 1] = by
        for (i in k - 1 downTo 1) { val z = geri[i][sec[i + 1]][sec[i]]; sec[i - 1] = z }
        // Yalnız akla yatkın olmayan yerlerde düzelt: DTW'nin ardışık ölçü tempoları > ×1,4 değişen (serbest olmayan)
        // ölçü çiftlerinin çevresindeki (±2) sınırlar Viterbi'den, öbürleri DTW'den. Böylece DTW'nin tuttuğu yerlerde
        // (Bisiklet) eşleme değişmez; ostinato gibi belirsiz yerler düzelir.
        val degis = BooleanArray(k + 1)
        for (i in 1 until k) {
            if (serbest[i] || serbest[i - 1]) continue
            val r0 = (b0[i] - b0[i - 1]).toDouble() / uz[i - 1]; val r1 = (b0[i + 1] - b0[i]).toDouble() / uz[i]
            if (r0 <= 0 || r1 <= 0 || kotlin.math.abs(ln(r1 / r0)) > ln(SICRAMA_ESIK)) for (j in maxOf(0, i - 2)..minOf(k, i + 3)) degis[j] = true
        }
        if (degis.none { it }) return v
        val yeni = DoubleArray(k + 1) { i ->
            if (degis[i]) (first + aday(i, sec[i])) * STEP + STEP / 2 else if (i < k) v[i].recStart else v[k - 1].recEnd
        }
        // Karışık sınırlar artan olmalı; değilse o sınır da Viterbi'den alınır
        for (i in 1..k) if (yeni[i] < yeni[i - 1] + STEP) {
            yeni[i - 1] = (first + aday(i - 1, sec[i - 1])) * STEP + STEP / 2; yeni[i] = (first + aday(i, sec[i])) * STEP + STEP / 2
        }
        return v.indices.map { i -> Visit(v[i].measure, yeni[i], maxOf(yeni[i + 1], yeni[i] + 0.05)) }
    }

    /** Ardışık iki ölçünün yerel tempo oranı bu kattan fazla değişirse akla yatkın sayılmaz (EK §2.1). */
    const val SICRAMA_ESIK = 1.4

    fun align(sc: Array<DoubleArray>, rawRec: Array<DoubleArray>, mf: MeasureFrames? = null, duzgun: Boolean = false): Alignment? =
        align(sc, rawRec, mf, duzgun, null)

    private fun align(sc: Array<DoubleArray>, rawRec: Array<DoubleArray>, mf: MeasureFrames?, duzgun: Boolean, cXZorla: Float?): Alignment? {
        if (sc.isEmpty() || rawRec.isEmpty()) return null
        val en = rawRec.map(::energy)
        val loud = en.sorted()[(en.size * 0.9).toInt().coerceAtMost(en.size - 1)]
        val gate = loud * 0.08
        val first = en.indexOfFirst { it > gate }
        val last = en.indexOfLast { it > gate }
        if (first < 0 || last - first < 20) return null
        val rec = Array(last - first + 1) { normalize(rawRec[first + it]) }
        val silentRec = BooleanArray(rec.size) { en[first + it] <= gate }
        val silentScore = BooleanArray(sc.size) { energy(sc[it]) < 1e-9 }

        val n = rec.size; val m = sc.size
        fun benzemezlik(i: Int, j: Int): Float {
            var d = 0.0
            for (k in 0 until 12) d += rec[i][k] * sc[j][k]
            return (1.0 - d).toFloat()
        }
        // G5 T7: "notada yok" maliyeti kaydın kendi eşleşme kalitesine göre ([notadaYokKat]; ilk geçişin yolundaki uyumsuzluk
        // medyanının katı, [notadaYokMaliyet]..[notadaYokUst] aralığında). Kötü kayıtta (gürültü, arka plan) gerçek eşleşmeler de
        // pahalıdır; sabit bir değer onları "notada yok"a atardı.
        val cX: Float = cXZorla ?: notadaYokMaliyet.coerceAtLeast(0f)
        // Notanın sustuğu yerde kayıtta ses: notada olmayan sestir; "notada yok" durumundan pahalı olmamalı (yoksa yol,
        // susulan ölçüleri atlayıp sesi rastgele bir ölçüye bağlar).
        val susmaMaliyeti = if (cX > 0f) minOf(0.6f, cX) else 0.6f
        fun cost(i: Int, j: Int): Float {
            if (silentRec[i] && silentScore[j]) return 0f
            if (silentRec[i]) return 0.6f
            if (silentScore[j]) return susmaMaliyeti
            return benzemezlik(i, j)
        }
        // D[i][j]: kaydın 0..i'si notanın j'de biten bir bölümüne eşlendiğinde en düşük maliyet.
        // Adımlar (kayıt, nota): (1,1), (1,2), (2,1) → yerel tempo oranı 1/2..2.
        // G5 T7: üç "notada yok" durumu (dilim başına [notadaYokMaliyet]): Xb kaydın başı (notaya girmeden önce), Xs kaydın
        // sonu (notadan çıktıktan sonra), Xo bölüm sınırında notadan sapma (ölçü sonundan girilir, ölçü başına dönülür; giriş
        // ve dönüş [sapmaCezasi]). Bu durumlardaki kayıt dilimleri hiçbir ölçüye bağlanmaz.
        val inf = Float.MAX_VALUE / 4
        var prev2 = FloatArray(m) { inf }
        var prev = FloatArray(m) { cost(0, it) } // serbest başlangıç
        val back = Array(n) { ByteArray(m) }
        val jumpFrom = IntArray(n) { -1 }
        val isStart = BooleanArray(m).also { a -> mf?.starts?.forEachIndexed { k, it -> if (it in 0 until m && (mf.hedef == null || mf.hedef[k])) a[it] = true } }
        val xb = FloatArray(n) { inf }; val xs = FloatArray(n) { inf }; val xo = FloatArray(n) { inf }
        val xsFrom = IntArray(n) { -1 }; val xoFrom = IntArray(n) { -1 }
        val xVar = cX > 0f
        if (xVar) xb[0] = cX
        for (i in 1 until n) {
            val cur = FloatArray(m) { inf }
            // Tekrar: önceki dilimde herhangi bir ölçünün sonundaysa herhangi bir ölçünün başına sıçrayabilir
            var jumpBase = inf
            var sapmaGiris = inf; var sapmaKaynak = -1
            if (mf != null) {
                val ceza = mf.ceza ?: jumpPenalty
                for ((k, e) in mf.ends.withIndex()) {
                    if (mf.kaynak != null && !mf.kaynak[k]) continue
                    if (e in 0 until m && prev[e] + ceza < jumpBase) { jumpBase = prev[e] + ceza; jumpFrom[i] = e }
                    if (xVar && e in 0 until m && prev[e] + sapmaCezasi < sapmaGiris) { sapmaGiris = prev[e] + sapmaCezasi; sapmaKaynak = e }
                }
            }
            if (xVar) {
                xb[i] = xb[i - 1] + cX
                var sj = -1; var sv = xs[i - 1]
                for (j in 0 until m) if (prev[j] < sv) { sv = prev[j]; sj = j }
                xs[i] = sv + cX; xsFrom[i] = sj
                if (xo[i - 1] <= sapmaGiris) { xo[i] = xo[i - 1] + cX; xoFrom[i] = -1 } else { xo[i] = sapmaGiris + cX; xoFrom[i] = sapmaKaynak }
            }
            for (j in 0 until m) {
                // Her kayıt dilimi tam bir kez ücretlendirilir → toplam/n = ortalama uyumsuzluk
                val c = cost(i, j)
                var best = inf; var dir: Byte = 0
                if (j >= 1 && prev[j - 1] + c < best) { best = prev[j - 1] + c; dir = 1 }
                if (j >= 2) { val v = prev[j - 2] + (c + cost(i, j - 1)) / 2; if (v < best) { best = v; dir = 2 } }
                if (i >= 2 && j >= 1) { val v = prev2[j - 1] + c + cost(i - 1, j); if (v < best) { best = v; dir = 3 } }
                if (isStart[j] && jumpBase + c < best && jumpFrom[i] != j - 1) { best = jumpBase + c; dir = 4 }
                if (xVar && xb[i - 1] + c < best) { best = xb[i - 1] + c; dir = 5 }
                if (xVar && isStart[j] && xo[i - 1] + sapmaCezasi + c < best) { best = xo[i - 1] + sapmaCezasi + c; dir = 6 }
                cur[j] = best; back[i][j] = dir
            }
            prev2 = prev; prev = cur
        }
        // Serbest bitiş: son satırda en düşük maliyet (ya da kaydın sonu notada yok)
        var jEnd = 0
        for (j in 1 until m) if (prev[j] < prev[jEnd]) jEnd = j
        val sonX = xVar && xs[n - 1] < prev[jEnd]
        if (!sonX && prev[jEnd] >= inf) return null
        val total = (if (sonX) xs[n - 1] else prev[jEnd]).toDouble()
        val ps = ArrayList<Int>(); val pr = ArrayList<Int>()
        val xSatir = BooleanArray(n)
        var i = n - 1; var j = jEnd
        // Durum: 0 nota, 1 Xs, 2 Xo, 3 Xb
        var durum = if (sonX) 1 else 0
        while (true) {
            if (durum == 1 || durum == 2) {
                xSatir[i] = true
                if (i == 0) break
                val f = if (durum == 1) xsFrom[i] else xoFrom[i]
                i -= 1
                if (f >= 0) { j = f; durum = 0 }
                continue
            }
            if (durum == 3) { xSatir[i] = true; if (i == 0) break; i -= 1; continue }
            ps += j; pr += i
            if (i == 0) break
            when (back[i][j].toInt()) {
                1 -> { i -= 1; j -= 1 }
                2 -> { i -= 1; j -= 2 }
                3 -> { pr += i - 1; ps += j; i -= 2; j -= 1 }
                4 -> { j = jumpFrom[i]; i -= 1 }
                5 -> { i -= 1; durum = 3 }
                6 -> { i -= 1; durum = 2 }
                else -> break
            }
        }
        ps.reverse(); pr.reverse()
        if (ps.isEmpty()) return null
        if (cXZorla == null && cX > 0f && notadaYokKat > 0f) {
            val yc = ps.indices.filter { !silentRec[pr[it]] && !silentScore[ps[it]] }.map { cost(pr[it], ps[it]) }.sorted()
            if (yc.isNotEmpty()) {
                val yeni = (yc.average().toFloat() * notadaYokKat).coerceIn(cX, maxOf(cX, notadaYokUst))
                if (yeni > cX + 1e-3f) return align(sc, rawRec, mf, duzgun, yeni)
            }
        }
        // Notada olmayan kayıt bölümleri (sn)
        val notadaYok = ArrayList<ClosedFloatingPointRange<Double>>()
        run {
            var a = -1
            for (r in 0..n) {
                val x = r < n && xSatir[r]
                if (x && a < 0) a = r
                if (!x && a >= 0) { notadaYok += ((first + a) * STEP)..((first + r) * STEP); a = -1 }
            }
        }
        val visits0 = if (mf != null) visits(ps, pr, first, mf, xSatir) else null
        // EK §2.2: tempo akla yatkınlığı. Kare kare DTW'nin ölçü sınırları, ölçü düzeyinde eğim kısıtı ve tempo
        // düzgünlüğü cezasıyla yeniden kurulur ([duzgunSinirlar]).
        val visits = if (visits0 != null && duzgun && tempoDuzgunluk > 0) duzgunSinirlar(visits0, mf!!, first, n, m, ::cost) else visits0
        val sicradi = (1 until ps.size).any { ps[it] < ps[it - 1] || ps[it] - ps[it - 1] > 2 || pr[it] - pr[it - 1] > 2 }
        if (visits != null && sicradi) {
            // Sıçramalı yol (tekrar ya da notada olmayan giriş): zaman eşlemesi ölçü geçişlerinden kurulur
            return Alignment(doubleArrayOf(0.0), doubleArrayOf(0.0), total / n, visits, pathJumped = true, notadaYok = notadaYok)
        }
        // Aynı nota diliminin birden çok kayıt dilimine eşlendiği yerlerde ortalama al → kesin artan dizi
        val sOut = ArrayList<Double>(); val rOut = ArrayList<Double>()
        var k = 0
        while (k < ps.size) {
            var e = k; var sum = 0.0
            while (e < ps.size && ps[e] == ps[k]) { sum += pr[e]; e++ }
            sOut += ps[k] * STEP
            rOut += (first + sum / (e - k)) * STEP + STEP / 2
            k = e
        }
        smooth(rOut)
        if (visits != null && visits0 != null && visits !== visits0 && visits.size == visits0.size && visits.size >= 2) {
            // Düz yol: eşleme düzgünleştirilmiş ölçü sınırlarından (ölçü içinde sabit tempo; nota başlangıçlarını
            // refineOnsets oturtur). Yarım kalan ilk/son ölçülerde (kayıt ölçünün ortasından başlıyor) DTW yolu kalır.
            val s0 = mf!!.starts[visits.first().measure] * STEP; val s1 = (mf.ends[visits.last().measure] + 1) * STEP
            val r0 = visits.first().recStart; val r1 = visits.last().recEnd
            // Ölçü içindeki DTW ayrıntısı korunur: yol noktaları eski ölçü sınırlarından yenilerine doğrusal taşınır
            val s = ArrayList<Double>(); val r = ArrayList<Double>()
            for (i in sOut.indices) if (sOut[i] < s0 - 1e-9 && rOut[i] < r0 - 1e-6) { s += sOut[i]; r += rOut[i] }
            for ((vi, v) in visits.withIndex()) {
                val eski = visits0[vi]
                val ms = mf.starts[v.measure] * STEP; val me = (mf.ends[v.measure] + 1) * STEP
                s += ms; r += v.recStart
                for (i in sOut.indices) if (sOut[i] > ms + 1e-9 && sOut[i] < me - 1e-9) {
                    val u = ((rOut[i] - eski.recStart) / (eski.recEnd - eski.recStart).coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
                    s += sOut[i]; r += v.recStart + u * (v.recEnd - v.recStart)
                }
            }
            s += s1; r += r1
            for (i in sOut.indices) if (sOut[i] > s1 + 1e-9 && rOut[i] > r1 + 1e-6) { s += sOut[i]; r += rOut[i] }
            for (i in 1 until r.size) if (r[i] < r[i - 1]) r[i] = r[i - 1]
            return Alignment(s.toDoubleArray(), r.toDoubleArray(), total / n, visits, notadaYok = notadaYok)
        }
        return Alignment(sOut.toDoubleArray(), rOut.toDoubleArray(), total / n, visits, notadaYok = notadaYok)
    }

    /**
     * DTW yolunu ölçü geçişlerine çevirir. Her geçişte ölçünün başı ve sonu, yolun o ölçüdeki
     * noktalarından (yerel tempo ile) dışa doğru kestirilir; kaydın ortasından başladığı/bittiği
     * yarım ölçüler atılır.
     */
    private fun visits(ps: List<Int>, pr: List<Int>, first: Int, mf: MeasureFrames, xSatir: BooleanArray? = null): List<Visit> {
        fun measureOf(j: Int): Int { val k = mf.starts.binarySearch(j); return if (k >= 0) k else (-k - 2).coerceAtLeast(0) }
        class G(val m: Int, val s: ArrayList<Double> = ArrayList(), val r: ArrayList<Double> = ArrayList())
        val groups = ArrayList<G>()
        for (k in ps.indices) {
            val mi = measureOf(ps[k])
            val back = k > 0 && (ps[k] < ps[k - 1] || pr[k] - pr[k - 1] > 2)
            if (groups.isEmpty() || groups.last().m != mi || back) groups += G(mi)
            groups.last().s += ps[k] * STEP; groups.last().r += (first + pr[k]) * STEP + STEP / 2
        }
        // Genel oran (kayıt sn / nota sn), kısa geçişler için
        val spans = groups.filter { it.s.last() > it.s.first() }
        val globalRate = (spans.sumOf { it.r.last() - it.r.first() } / spans.sumOf { it.s.last() - it.s.first() }.coerceAtLeast(1e-6)).takeIf { it.isFinite() && it > 0 } ?: 1.0
        val raw = groups.map { g ->
            val ms = mf.starts[g.m] * STEP; val me = (mf.ends[g.m] + 1) * STEP
            val ds = g.s.last() - g.s.first()
            val rate = if (ds > 2 * STEP) ((g.r.last() - g.r.first()) / ds).coerceIn(0.4, 2.5) else globalRate
            val cover = (ds + STEP) / (me - ms).coerceAtLeast(STEP)
            Triple(g.m, g.r.first() - (g.s.first() - ms) * rate, g.r.last() + (me - g.s.last() - STEP) * rate) to cover
        }.toMutableList()
        if (raw.size > 1 && raw.first().second < 0.5) raw.removeAt(0)
        if (raw.size > 1 && raw.last().second < 0.5) raw.removeAt(raw.size - 1)
        // Kaydın notada olmayan bir girişle (çalgı girişi vb.) başladığı durumda yol, girişi notanın
        // rastgele 1–2 ölçüsüne bağlayıp oradan asıl başlangıca sıçrar: bu kısa öncü bölüm atılır.
        val firstJump = (0 until raw.size - 1).firstOrNull { raw[it + 1].first.first != raw[it].first.first + 1 }
        if (firstJump != null && firstJump <= 1 && raw.size > 4) repeat(firstJump + 1) { raw.removeAt(0) }
        val out = raw.map { it.first }.map { Triple(it.first, it.second, it.third) }.toMutableList()
        // Komşu geçişlerin sınırlarını birleştir (aralarında notada olmayan bölüm yoksa; varsa o bölüme taşmasınlar)
        fun xArasi(a: Double, b: Double): ClosedFloatingPointRange<Double>? {
            if (xSatir == null) return null
            var lo = -1; var hi = -1
            for (r in xSatir.indices) if (xSatir[r]) { val t = (first + r) * STEP + STEP / 2; if (t > a - STEP && t < b + STEP) { if (lo < 0) lo = r; hi = r } }
            return if (lo < 0) null else ((first + lo) * STEP)..((first + hi + 1) * STEP)
        }
        for (k in 0 until out.size - 1) {
            val x = xArasi(minOf(out[k].third, out[k + 1].second), maxOf(out[k].third, out[k + 1].second))
            if (x != null) {
                out[k] = Triple(out[k].first, out[k].second, minOf(out[k].third, x.start)); out[k + 1] = Triple(out[k + 1].first, maxOf(out[k + 1].second, x.endInclusive), out[k + 1].third)
                continue
            }
            val mid = (out[k].third + out[k + 1].second) / 2
            out[k] = Triple(out[k].first, out[k].second, mid); out[k + 1] = Triple(out[k + 1].first, mid, out[k + 1].third)
        }
        return out.map { Visit(it.first, maxOf(0.0, it.second), maxOf(it.second + 0.05, it.third)) }.filter { it.recEnd > it.recStart }
    }

    /** DTW yolundaki basamakları yumuşatır (5 noktalı kayan ortalama, artanlık korunur). */
    private fun smooth(r: MutableList<Double>) {
        if (r.size < 5) return
        val src = r.toList()
        for (i in 2 until src.size - 2) r[i] = (src[i - 2] + src[i - 1] + src[i] + src[i + 1] + src[i + 2]) / 5
        for (i in 1 until r.size) if (r[i] < r[i - 1]) r[i] = r[i - 1]
    }

    // ---------- Notayı kayda taşıma ----------

    /**
     * Notayı kaydın zamanına taşır. Yalnızca kayıtta karşılığı olan ölçüler kalır; ölçü sınırları
     * eşleşmeden okunur, ölçü içindeki notalar doğrusal yerleştirilir (ritim notadan gelir).
     */
    fun retime(score: Score, al: Alignment): Score {
        if (al.pathJumped) return retimeVisits(score, al.visits!!)
        val margin = 0.25
        val keep = score.measures.filter { it.endSec > al.scoreStart + margin && it.startSec < al.scoreEnd - margin }
        if (keep.isEmpty()) return score.copy(lines = score.lines.map { it.copy(notes = emptyList()) }, measures = emptyList(), fromRecording = true)
        val bounds = DoubleArray(keep.size + 1) { i -> al.recTimeOf(if (i < keep.size) keep[i].startSec else keep.last().endSec) }
        for (i in 1 until bounds.size) if (bounds[i] < bounds[i - 1] + 0.05) bounds[i] = bounds[i - 1] + 0.05
        val first = keep.first().index
        fun map(t: Double): Double {
            val mi = keep.indexOfLast { it.startSec <= t + 1e-9 }.coerceAtLeast(0)
            val m = keep[mi]
            val f = if (m.endSec > m.startSec) (t - m.startSec) / (m.endSec - m.startSec) else 0.0
            return bounds[mi] + f * (bounds[mi + 1] - bounds[mi])
        }
        val measures = keep.mapIndexed { i, m ->
            Measure(i + 1, m.label, bounds[i], bounds[i + 1], m.beats.map { map(it) }, m.quarters)
        }
        val t0 = keep.first().startSec; val t1 = keep.last().endSec
        val lines = score.lines.map { l ->
            l.copy(notes = l.notes.filter { it.startSec >= t0 - 1e-6 && it.startSec < t1 - 1e-6 }.map { n ->
                val s = map(n.startSec); val e = map(min(n.startSec + n.durationSec, t1))
                n.copy(startSec = s, durationSec = max(0.05, e - s), measureIndex = n.measureIndex - first + 1)
            })
        }
        return score.copy(lines = lines, measures = measures, fromRecording = true)
    }

    /** Tekrarlı kayıt: ölçüler kayıttaki sırasıyla (tekrarlar açılmış olarak) dizilir. */
    private fun retimeVisits(score: Score, visits: List<Visit>): Score {
        val ms = score.measures
        val measures = visits.mapIndexed { k, v ->
            val m = ms[v.measure]
            val f = { t: Double -> v.recStart + (t - m.startSec) / (m.endSec - m.startSec).coerceAtLeast(1e-6) * (v.recEnd - v.recStart) }
            Measure(k + 1, m.label, v.recStart, v.recEnd, m.beats.map(f), m.quarters)
        }
        val lines = score.lines.map { l ->
            val notes = ArrayList<Note>()
            visits.forEachIndexed { k, v ->
                val m = ms[v.measure]
                val scale = (v.recEnd - v.recStart) / (m.endSec - m.startSec).coerceAtLeast(1e-6)
                for (n in l.notes) {
                    if (n.startSec < m.startSec - 1e-6 || n.startSec >= m.endSec - 1e-6) continue
                    val s = v.recStart + (n.startSec - m.startSec) * scale
                    val e = v.recStart + (min(n.startSec + n.durationSec, m.endSec) - m.startSec) * scale
                    notes += n.copy(startSec = s, durationSec = max(0.05, e - s), measureIndex = k + 1)
                }
            }
            l.copy(notes = notes)
        }
        return score.copy(lines = lines, measures = measures, fromRecording = true)
    }

    // ---------- Tempo haritası inceltme ----------

    /**
     * Hizalamadan sonra nota başlangıçlarını kayıttaki gerçek başlangıçlara oturtur (DoD 4: medyan ≤ 60 ms).
     * Her nota için Basic Pitch'in o perdedeki başlangıç olasılığının ±[window] sn içindeki tepesi aranır;
     * aynı anda başlayan notaların düzeltmelerinin medyanı bir "çapa" olur. Çapalar zamanda sıralı (monoton)
     * tutulur ve bütün zamanlama (notalar, ölçüler, vuruşlar) çapalardan geçen parçalı doğrusal eğriyle yeniden
     * haritalanır. Böylece rubato, ritardando ve fermata sonrası kayma giderilir; tempo haritası ölçü/vuruş
     * zamanlarında saklanır (docs/PAKET-BICIMI.md).
     */
    fun refineOnsets(
        retimed: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, window: Double = refineWindow, minPeak: Float = refineMinPeak,
        /** G5 T7: çapalar yalnız bu partilerin notalarından (kaydın eşlendiği partiler); null: hepsi. Kayıtta olmayan partinin
         *  perdesindeki rastgele başlangıç tepeleri ölçü sınırlarını kaydırıyordu (Bisiklet Bas, tenor notaları). */
        capaPartileri: Set<String>? = null,
        /** G7 A3: notada tempo işareti olan ölçülerin etiketleri ([tempoSerbest]); oradaki sıçramaya yerel hizalama yapılmaz. */
        serbestEtiket: Set<String> = emptySet(),
    ): Score {
        if (act.onset.isEmpty() || act.onset[0].isEmpty()) return retimed
        val fi = frameIndex(act, time)
        val fps = (act.nFrames - 1).coerceAtLeast(1) / time(act.nFrames - 1).coerceAtLeast(1e-6)
        // G6 T7: tepenin sahibi. Aynı perdeli ya da bir oktav pes (2. harmoniği bu perdeye düşen) başka bir notanın beklenen
        // başlangıcı tepeye daha yakınsa tepe o notanındır. Kök neden (J'entends piyanolu kayıt, 3→4 ×0,60): 4. ölçü başındaki
        // B3'ün çapası yarım vuruş önceki B2'nin başlangıcına oturuyor, ölçü sınırı 0,33 sn erkene kayıyordu.
        val sahipler = HashMap<Int, DoubleArray>()
        if (tepeSahibi) {
            val g = HashMap<Int, ArrayList<Double>>()
            for (l in retimed.lines) for (n in l.notes) g.getOrPut(n.midi) { ArrayList() } += n.startSec
            for ((k, v) in g) sahipler[k] = v.distinct().sorted().toDoubleArray()
        }
        fun baskasinin(n: Note, t: Double): Boolean {
            val kendi = abs(t - n.startSec)
            for (d in intArrayOf(0, -12)) {
                val a = sahipler[n.midi + d] ?: continue
                var i = a.binarySearch(t); if (i < 0) i = -i - 1
                for (j in intArrayOf(i - 1, i)) {
                    val s = a.getOrNull(j) ?: continue
                    if (abs(s - n.startSec) > 0.02 && abs(t - s) < kendi) return true
                }
            }
            return false
        }
        // Başlangıç zamanı → düzeltmeler
        val groups = java.util.TreeMap<Long, MutableList<Double>>()
        for (l in retimed.lines.filter { capaPartileri == null || it.id in capaPartileri }) for ((ni, n) in l.notes.withIndex()) {
            val p = n.midi - BasicPitch.MIDI_OFFSET
            if (p !in 0 until BasicPitch.N_PITCH) continue
            // G5 T7: aynı perdeli bitişik notanın devamı (bağ, aynı perdeden yeniden hece): tutulan seste Basic Pitch zayıf
            // başlangıç tepeleri verir (Bisiklet Bas 49,2 sn: 0,64, kayıtta yeniden atak yok); daha güçlü tepe istenir.
            val onceki = l.notes.getOrNull(ni - 1)
            val devam = onceki != null && onceki.midi == n.midi && abs(onceki.startSec + onceki.durationSec - n.startSec) < 0.06
            val esik = if (devam) maxOf(minPeak, ayniPerdeTepe) else minPeak
            val a = fi(n.startSec - window).coerceAtLeast(0); val b = fi(n.startSec + window).coerceAtMost(act.nFrames - 1)
            var best = -1; var bv = 0f
            for (f in a..b) { val v = act.onset[f][p]; if (v > bv) { bv = v; best = f } }
            if (best < 0 || bv < esik) continue
            // Tepenin alt-kare konumu (parabolik)
            var tf = best.toDouble()
            if (best in 1 until act.nFrames - 1) {
                val y0 = act.onset[best - 1][p]; val y1 = act.onset[best][p]; val y2 = act.onset[best + 1][p]
                val den = (y0 - 2 * y1 + y2).toDouble()
                if (abs(den) > 1e-9) tf += (0.5 * (y0 - y2) / den).coerceIn(-0.5, 0.5)
            }
            if (tepeSahibi && baskasinin(n, tf / fps)) continue
            // Oktav sızıntısı: bir oktav pesteki perdede de aynı karede başlangıç tepesi var ve notada o perdede yakında başka
            // bir nota başlıyor: tepe onun 2. harmoniğidir.
            if (tepeSahibi && p >= 12 && act.onset[best][p - 12] >= 0.5f * bv) {
                val alt = sahipler[n.midi - 12]
                if (alt != null && alt.any { abs(it - n.startSec) in 0.02..(window + 0.25) }) continue
            }
            groups.getOrPut((n.startSec * 1000).roundToLong()) { ArrayList() } += tf / fps - n.startSec
        }
        // Aday çapalar: grup medyanı
        val cand = groups.map { (ms, cs) -> cs.sort(); ms / 1000.0 to ms / 1000.0 + cs[cs.size / 2] }
        // Çapalar: hem eser hem kayıt zamanında artan en uzun zincir (DP). Açgözlü seçimde yanlış tepeye oturmuş
        // tek bir çapa sonraki doğru çapaları da düşürebiliyordu; zincir onu atlar, fermata gibi gerçek sıçramaları korur.
        // Eşitlikte toplam düzeltmesi küçük olan zincir seçilir.
        var anchors = enUzunZincir(cand)
        if (capaCeza > 0) anchors = yumusakZincir(cand)
        if (yerelHizalama && muzikalAraDeger && retimed.measures.size >= 3 && anchors.size >= 2) {
            val akor = groups.filter { (_, cs) -> cs.size >= 2 && cs.last() - cs.first() <= 0.05 }.keys
            anchors = yerelYenidenHizala(retimed, act, fi, time, fps, anchors, akor, capaPartileri, serbestEtiket)
        }
        capaDinleyici?.invoke(cand, anchors)
        if (anchors.size < 2) return retimed
        if (muzikalAraDeger && retimed.measures.size >= 2) return muzikalHaritala(retimed, anchors)
        fun map(t: Double): Double {
            if (t <= anchors.first().first) return t + (anchors.first().second - anchors.first().first)
            if (t >= anchors.last().first) return t + (anchors.last().second - anchors.last().first)
            var lo = 0; var hi = anchors.size - 1
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (anchors[mid].first <= t) lo = mid else hi = mid }
            val (a0, b0) = anchors[lo]; val (a1, b1) = anchors[hi]
            return b0 + (t - a0) / (a1 - a0) * (b1 - b0)
        }
        return retimed.copy(
            lines = retimed.lines.map { l -> l.copy(notes = l.notes.map { n -> val s0 = map(n.startSec); n.copy(startSec = s0, durationSec = max(0.05, map(n.endSec) - s0)) }) },
            measures = retimed.measures.map { m -> m.copy(startSec = map(m.startSec), endSec = map(m.endSec), beats = m.beats.map { map(it) }) },
        )
    }

    /**
     * G5 T7: çapalar arasındaki her şey (ölçü sınırları, çapası olmayan notalar) müzik zamanında (çeyrek) doğrusal yerleşir,
     * yani iki gözlenen başlangıç arasında tempo sabittir. Kök neden (Bisiklet Bas görseli): bağlı/uzun ya da aynı perdeli
     * notaların içine düşen ölçü sınırı kayıtta gözlenemez; DTW onu rastgele yere koyar (kroma iki yanda aynı) ve ölçü
     * temposu ×2 / ×0,5 sıçrar. Çapanın olmadığı yerde DTW'nin ayrıntısı bilgi taşımadığı için atılır.
     */
    @JvmStatic var muzikalAraDeger = true

    /**
     * G6 T7: yumuşak tempo modeliyle çapa zinciri. Zincirin her çapası 1 puan; her çapa, önceki iki çapanın belirlediği tempo
     * doğrusundan [capaPay] sn + aralığın [capaOran] payı kadar sapabilir (kademeli rit./accel. ve başlangıç titremesi cezasız),
     * fazlası her 0,05 sn için [capaCeza] puan cezadır. Tek başına sapan (komşu notanın başlangıcına oturmuş) çapa iki ceza
     * doğurur ve düşer; kalıcı tempo değişimi (fermata, yeni tempo) tek ceza doğurur, çapalar korunur. Kök neden (J'entends
     * Alto-Bas 27→28, ×0,61): 28. ölçünün ilk iki çapası bir önceki sekizliğin başlangıcına oturmuş, ölçü sınırı 0,3 sn erken.
     * Önceki çapa en çok [CAPA_KOMSU] aday geride aranır. 0: eski en uzun artan zincir.
     * Varsayılan kapalı (G6 ölçümü, docs/olcumler/g6-a.json): 27→28'i düzeltiyor ama amatör söyleyişte doğru çapaları da
     * düşürüyor; Kızılcık Bas haksız ceza %9,9 → %12,8, puan 79,6 → 77,2.
     */
    @JvmStatic var capaCeza = 0.0
    @JvmStatic var capaPay = 0.05
    @JvmStatic var capaOran = 0.25
    private const val CAPA_KOMSU = 16

    private fun yumusakZincir(cand: List<Pair<Double, Double>>): ArrayList<Pair<Double, Double>> {
        val n = cand.size; val kk = CAPA_KOMSU
        val ninf = -1e18
        // S[j][d]: son çapa j, ondan önceki j-d (d=0: zincir j'de başlıyor)
        val s = Array(n) { DoubleArray(kk + 1) { ninf } }
        val geri = Array(n) { IntArray(kk + 1) { -1 } }
        fun artan(i: Int, j: Int) = cand[j].first > cand[i].first + 0.03 && cand[j].second > cand[i].second + 0.03
        for (j in 0 until n) {
            val kendi = 1.0 - 1e-3 * abs(cand[j].second - cand[j].first)
            s[j][0] = kendi
            for (d in 1..minOf(kk, j)) {
                val i = j - d
                if (!artan(i, j)) continue
                var en = ninf; var ed = -1
                for (d2 in 0..kk) {
                    val p = s[i][d2]; if (p <= ninf) continue
                    var ceza = 0.0
                    if (d2 > 0) {
                        val h = i - d2
                        val r = ((cand[i].second - cand[h].second) / (cand[i].first - cand[h].first)).coerceIn(0.25, 4.0)
                        val beklenen = r * (cand[j].first - cand[i].first)
                        val sapma = abs(cand[j].second - cand[i].second - beklenen)
                        ceza = capaCeza * maxOf(0.0, sapma - capaPay - capaOran * beklenen) / 0.05
                    }
                    if (p - ceza > en) { en = p - ceza; ed = d2 }
                }
                if (ed >= 0) { s[j][d] = en + kendi; geri[j][d] = ed }
            }
        }
        var bj = -1; var bd = -1; var b = ninf
        for (j in 0 until n) for (d in 0..kk) if (s[j][d] > b) { b = s[j][d]; bj = j; bd = d }
        val out = ArrayList<Pair<Double, Double>>()
        while (bj >= 0) {
            out += cand[bj]
            if (bd == 0) break
            val i = bj - bd; val d2 = geri[bj][bd]
            bj = i; bd = d2
        }
        out.reverse()
        return out
    }

    /** İnceleme kancası (yalnız testler): aday çapalar ve seçilen zincir, (nota zamanı, kayıt zamanı). */
    @JvmStatic var capaDinleyici: ((List<Pair<Double, Double>>, List<Pair<Double, Double>>) -> Unit)? = null

    /** G6 T7: başka bir notanın (aynı perde ya da oktav pes) beklenen başlangıcına daha yakın tepe çapa olmaz ([refineOnsets]). */
    @JvmStatic var tepeSahibi = false // G6: varsayılan kapalı — hata yakalama %98,8 → %98,6, payla %99,1 → %98,8 geriletiyordu (TEPE_SAHIBI=1 açar)

    /** G7 A3: tempo sıçramasında güçlü çapalar arasında kısıtlı yerel yeniden hizalama ([yerelYenidenHizala]). */
    @JvmStatic var yerelHizalama = true

    /** Aynı perdeli bitişik notanın devamında çapa için en küçük başlangıç olasılığı (G5 T7; ölçümle seçilir). */
    @JvmStatic var ayniPerdeTepe = 0.75f

    /** G7 A3: yerel hizalamada ardışık iki başlangıç arasındaki tempo, iki güçlü çapanın ortalamasının bu aralığında kalır. */
    @JvmStatic var yerelEgimAlt = 0.7
    @JvmStatic var yerelEgimUst = 1.4
    /** Güçlü çapa sıçrayan ölçülerin en çok bu kadar ölçü ötesinde aranır; bir grubun yeni yeri şimdikinden en çok bu kadar sn uzakta. */
    private const val YEREL_OLCU = 2
    private const val YEREL_ARAMA = 0.5
    private const val YEREL_KORU = 3.0
    private const val YEREL_GUCLU = 0.75f
    private const val YEREL_TITREME = 0.06
    /** İnceleme kancası (yalnız testler): sıçrama, bölgenin uzunluğu (çeyrek), kabul edildi mi, oynayan çapalar. */
    @JvmStatic var yerelDinleyici: ((String, Double, Boolean, String) -> Unit)? = null
    /** Yerel hizalamada bir başlangıcın yeni çapa olması için en küçük başlangıç olasılığı. */
    @JvmStatic var yerelTepe = 0.3f

    /**
     * G7 A3: çapalardan çıkan ölçü temposu ardışık iki ölçüde [KayitAnalizi.SICRAMA] katından fazla değişiyorsa (notada tempo
     * işareti yoksa), sıçramanın iki yanındaki güçlü çapalar (akor başlangıcı: aynı anda başlayan notaların düzeltmeleri
     * 50 ms içinde uyuşuyor; ya da ölçü başı) arasında çapalar yeniden seçilir. Arada kalan her başlangıç grubuna, kendi
     * perdelerindeki Basic Pitch başlangıç olasılığının en büyük toplamını veren kayıt karesi dinamik programlamayla
     * atanır; ardışık iki grup arasındaki tempo, iki güçlü çapanın ortalama temposunun [yerelEgimAlt]–[yerelEgimUst] katı
     * içinde kalır (kısıtlı DTW). Olasılığı [yerelTepe] altındaki atamalar çapa olmaz. Sıçrama kalkmazsa eski çapalar
     * kalır. Genel hizalama ve bölgenin dışı değişmez. Kök neden (G7 A3 görselleri, J'entends piyanolu 3→4): oktav
     * sızıntısının güçlü tepesi ölçü başının çapasını yarım vuruş önceki notanın başlangıcına oturtuyor; o çapanın
     * komşusuna eğimi ortalamanın 0,2 katı.
     */
    private fun yerelYenidenHizala(
        retimed: Score, act: BasicPitch.Activations, fi: (Double) -> Int, time: (Int) -> Double, fps: Double, anchors0: List<Pair<Double, Double>>,
        akor: Set<Long>, capaPartileri: Set<String>?, serbestEtiket: Set<String>,
    ): ArrayList<Pair<Double, Double>> {
        val ms = retimed.measures
        val q0 = DoubleArray(ms.size + 1)
        for (i in ms.indices) q0[i + 1] = q0[i] + (if (ms[i].quarters > 0) ms[i].quarters else (ms[i].endSec - ms[i].startSec).coerceAtLeast(1e-3))
        fun q(t: Double): Double {
            val i = ms.indexOfLast { it.startSec <= t + 1e-9 }.coerceAtLeast(0)
            val m = ms[i]; val d = (m.endSec - m.startSec).coerceAtLeast(1e-6)
            return q0[i] + (t - m.startSec) / d * (q0[i + 1] - q0[i])
        }
        val olcuBasi = q0.toHashSet()
        // Başlangıç grupları (çapa partileri): nota zamanı → perdeler
        val gruplar = java.util.TreeMap<Long, MutableSet<Int>>()
        for (l in retimed.lines.filter { capaPartileri == null || it.id in capaPartileri }) for (n in l.notes) {
            val p = n.midi - BasicPitch.MIDI_OFFSET
            if (p in 0 until BasicPitch.N_PITCH) gruplar.getOrPut((n.startSec * 1000).roundToLong()) { HashSet() } += p
        }
        fun rec(anchors: List<Pair<Double, Double>>, x: Double): Double {
            val aq = anchors.map { q(it.first) }
            if (x <= aq.first()) return anchors.first().second + (x - aq.first()) * (anchors.getOrNull(1)?.let { (it.second - anchors[0].second) / (aq[1] - aq[0]).coerceAtLeast(1e-6) } ?: 0.5)
            if (x >= aq.last()) { val k = aq.size - 1; return anchors[k].second + (x - aq[k]) * ((anchors[k].second - anchors[k - 1].second) / (aq[k] - aq[k - 1]).coerceAtLeast(1e-6)) }
            var lo = 0; var hi = aq.size - 1
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (aq[mid] <= x) lo = mid else hi = mid }
            return anchors[lo].second + (x - aq[lo]) / (aq[hi] - aq[lo]).coerceAtLeast(1e-9) * (anchors[hi].second - anchors[lo].second)
        }
        fun sicramalar(anchors: List<Pair<Double, Double>>): List<Int> {
            val b = DoubleArray(ms.size + 1) { rec(anchors, q0[it]) }
            val out = ArrayList<Int>()
            for (i in 1 until ms.size - 1) {
                val a = ms[i - 1].label.toIntOrNull(); val c = ms[i].label.toIntOrNull()
                if (a == null || c == null || c != a + 1 || ms[i].label in serbestEtiket || ms[i - 1].label in serbestEtiket) continue
                val d0 = b[i] - b[i - 1]; val d1 = b[i + 1] - b[i]
                if (d0 < 0.05 || d1 < 0.05) continue
                val r = ((q0[i + 1] - q0[i]) / d1) / ((q0[i] - q0[i - 1]) / d0)
                if (r > KayitAnalizi.SICRAMA || r < 1 / KayitAnalizi.SICRAMA) out += i
            }
            return out
        }
        var anchors = ArrayList(anchors0)
        val denenen = HashSet<Int>()
        while (true) {
            val i = sicramalar(anchors).firstOrNull { it !in denenen } ?: break
            denenen += i
            val qa = q0[i - 1]; val qb = q0[i + 1]
            // Güçlü çapa: akor başlangıcı ya da ölçü başı; en çok [YEREL_OLCU] ölçü öteye bakılır, yoksa en yakın çapa
            fun guclu(a: Pair<Double, Double>): Boolean { val k = (a.first * 1000).roundToLong(); return k in akor || q(a.first) in olcuBasi }
            val solSinir = q0[maxOf(0, i - 1 - YEREL_OLCU)]; val sagSinir = q0[minOf(ms.size, i + 1 + YEREL_OLCU)]
            var li = anchors.indexOfLast { q(it.first) < qa - 1e-6 && q(it.first) >= solSinir - 1e-6 && guclu(it) }
            if (li < 0) li = anchors.indexOfLast { q(it.first) < qa - 1e-6 }
            var ri = anchors.indexOfFirst { q(it.first) > qb + 1e-6 && q(it.first) <= sagSinir + 1e-6 && guclu(it) }
            if (ri < 0) ri = anchors.indexOfFirst { q(it.first) > qb + 1e-6 }
            if (li < 0 || ri < 0) continue
            val (sL, rL) = anchors[li]; val (sR, rR) = anchors[ri]
            val qL = q(sL); val qR = q(sR)
            val spq = (rR - rL) / (qR - qL)
            if (spq <= 0) continue
            val ara = gruplar.subMap((sL * 1000).roundToLong(), false, (sR * 1000).roundToLong(), false).entries.toList()
            if (ara.isEmpty()) continue
            val fL = fi(rL); val fR = fi(rR)
            fun kanit(g: Int, f: Int): Float = ara[g].value.maxOf { p -> act.onset[f][p] }
            // Her grubun adayları: şimdiki yerinin ±[YEREL_ARAMA] sn içindeki yerel başlangıç tepeleri (≥ [yerelTepe]) ve eski çapası
            val eski = anchors.subList(li + 1, ri).associate { (it.first * 1000).roundToLong() to fi(it.second) }
            // Korunan çapa: tepesi güçlü (≥ [YEREL_GUCLU]) ve oktav sızıntısı değil (bir oktav pesteki perdede aynı karede onun
            // yarısından güçlü başlangıç yok). Bunlar yerinde kalır; yalnız zayıf ya da sızıntı çapaları düşebilir. Gerçek
            // tempo değişimini (fermata, rit.) güçlü çapalar taşır; ilk iki denemede onlar da düşünce gerçek değişimler siliniyordu.
            fun korunan(g: Int, f: Int): Boolean {
                val v = kanit(g, f); if (v < YEREL_GUCLU) return false
                return ara[g].value.none { p -> act.onset[f][p] >= 0.9f * v && p >= 12 && act.onset[f][p - 12] >= 0.5f * act.onset[f][p] }
            }
            val zorunlu = BooleanArray(ara.size) { g -> eski[ara[g].key]?.let { korunan(g, it) } ?: false }
            val aday = ara.mapIndexed { g, (k, _) ->
                if (zorunlu[g]) return@mapIndexed intArrayOf(eski.getValue(k))
                val f0 = fi(rec(anchors, q(k / 1000.0)))
                val a = maxOf(fL + 1, f0 - (YEREL_ARAMA * fps).toInt()); val b = minOf(fR - 1, f0 + (YEREL_ARAMA * fps).toInt())
                val s = sortedSetOf<Int>()
                for (f in a..b) { val v = kanit(g, f); if (v >= yerelTepe && v >= kanit(g, f - 1) && v >= kanit(g, f + 1)) s += f }
                eski[k]?.let { s += it }
                s.toIntArray()
            }
            val gq = ara.map { q(it.key / 1000.0) }
            // Başlangıç titremesi payı: kısa aralıkta (sekizlik, onaltılık) birkaç on ms sapma eğimi aralığın dışına taşır
            fun uygun(dq: Double, df: Int): Boolean { val e = dq * spq; val d = df / fps; return d >= yerelEgimAlt * e - YEREL_TITREME && d <= yerelEgimUst * e + YEREL_TITREME }
            // Düğümler: L, (grup, aday)…, R. En çok kanıt toplayan, eğim kısıtına uyan zincir; grup atlanabilir (çapasız kalır).
            // Eski çapa yerinde kalırsa [YEREL_KORU] puan alır: kısıtı sağlamak için en az sayıda eski çapa düşer, yenisi boşluğa girer.
            class D(val g: Int, val f: Int, val q: Double, val v: Double)
            val dug = ArrayList<D>()
            dug += D(-1, fL, qL, 0.0)
            for (g in ara.indices) for (f in aday[g]) dug += D(g, f, gq[g], kanit(g, f) + if (eski[ara[g].key] == f) YEREL_KORU else 0.0)
            dug += D(ara.size, fR, qR, 0.0)
            val en = DoubleArray(dug.size) { Double.NEGATIVE_INFINITY }; val geri = IntArray(dug.size) { -1 }
            en[0] = 0.0
            for (j in 1 until dug.size) for (k in 0 until j) {
                if (en[k] == Double.NEGATIVE_INFINITY || dug[k].g >= dug[j].g || dug[j].f <= dug[k].f) continue
                if ((dug[k].g + 1 until dug[j].g).any { zorunlu[it] }) continue
                if (!uygun(dug[j].q - dug[k].q, dug[j].f - dug[k].f)) continue
                val v = en[k] + dug[j].v
                if (v > en[j]) { en[j] = v; geri[j] = k }
            }
            if (en.last() == Double.NEGATIVE_INFINITY) { yerelDinleyici?.invoke(ms[i - 1].label + "→" + ms[i].label, 0.0, false, "yol yok"); continue }
            val secilen = ArrayList<D>(); var j = geri[dug.size - 1]
            while (j > 0) { secilen += dug[j]; j = geri[j] }
            secilen.reverse()
            val yeni = ArrayList<Pair<Double, Double>>()
            yeni.addAll(anchors.subList(0, li + 1))
            val eskiCapa = anchors.subList(li + 1, ri).associateBy { (it.first * 1000).roundToLong() }
            for (d in secilen) { val k = ara[d.g].key; yeni += if (eski[k] == d.f) eskiCapa.getValue(k) else k / 1000.0 to time(d.f) }
            yeni.addAll(anchors.subList(ri, anchors.size))
            val kabul = i !in sicramalar(yeni)
            yerelDinleyici?.let { dl ->
                // İnceleme: yerinden oynayan (30 ms) ya da düşen eski çapalar: müzik zamanı, kayma, tepe değeri
                val oynayan = anchors.subList(li + 1, ri).filter { a -> yeni.none { abs(it.first - a.first) < 1e-6 && abs(it.second - a.second) < 0.03 } }.joinToString(" ") { a ->
                    val ps = gruplar[(a.first * 1000).roundToLong()] ?: emptySet<Int>()
                    val tp = ps.maxOfOrNull { act.onset[fi(a.second).coerceIn(0, act.nFrames - 1)][it] } ?: 0f
                    val y = yeni.firstOrNull { abs(it.first - a.first) < 1e-6 }
                    "q%.2f:%s/%.2f".format(q(a.first), if (y != null) "%+.0fms".format((y.second - a.second) * 1000) else "düştü", tp)
                }
                dl(ms[i - 1].label + "→" + ms[i].label, (qR - qL), kabul, oynayan)
            }
            if (kabul) anchors = yeni
        }
        return anchors
    }

    /**
     * Çapalar: hem eser hem kayıt zamanında artan en uzun zincir (DP). Açgözlü seçimde yanlış tepeye oturmuş tek bir çapa
     * sonraki doğru çapaları da düşürebiliyordu; zincir onu atlar, fermata gibi gerçek sıçramaları korur. Eşitlikte toplam
     * düzeltmesi küçük olan zincir seçilir.
     */
    private fun enUzunZincir(cand: List<Pair<Double, Double>>): ArrayList<Pair<Double, Double>> {
        val n = cand.size
        val len = IntArray(n) { 1 }; val prev = IntArray(n) { -1 }; val cost = DoubleArray(n) { abs(cand[it].second - cand[it].first) }
        for (j in 0 until n) for (i in 0 until j) {
            if (cand[j].first > cand[i].first + 0.03 && cand[j].second > cand[i].second + 0.03) {
                val c = cost[i] + abs(cand[j].second - cand[j].first)
                if (len[i] + 1 > len[j] || (len[i] + 1 == len[j] && c < cost[j])) { len[j] = len[i] + 1; prev[j] = i; cost[j] = c }
            }
        }
        val anchors = ArrayList<Pair<Double, Double>>()
        var k = (0 until n).maxWithOrNull(compareBy<Int>({ len[it] }, { -cost[it] })) ?: -1
        while (k >= 0) { anchors += cand[k]; k = prev[k] }
        anchors.reverse()
        return anchors
    }

    /** G7 A4: NMF başlangıcının çapaya katılması için en küçük güç ([NmfAyirma.Baslangic.guc]). */
    @JvmStatic var nmfEsik = 0.3
    /** Aynı anda başlayan partilerin NMF düzeltmeleri bu kadar sn içindeyse aynı kümede sayılır. */
    private const val NMF_UZLASMA = 0.08

    /**
     * G7 A4: tutti kayıtta NMF ile ayrılmış partilerin başlangıçlarıyla ikinci inceltme ([eser]: [refineOnsets] çıktısı).
     * Her başlangıç grubunda (aynı anda başlayan notalar) gücü [nmfEsik] ve üstündeki düzeltmeler toplanır. Birden çok parti
     * varsa uzlaşma: düzeltmeler [NMF_UZLASMA] içinde kümelenir, güçleri toplamı en büyük kümenin ortancası çapa olur (grup
     * düşmez; G6'da denenen "uzlaşmasız çapa yok" kuralı değil). Tek parti başlıyorsa o partinin kanıtı. Çapalar en uzun
     * artan zincirle seçilir ve zamanlama müzik zamanında yeniden dağıtılır ([muzikalHaritala]).
     */
    fun nmfIncelt(eser: Score, bas: Map<String, Map<Int, NmfAyirma.Baslangic>>, esik: Double = nmfEsik): Score {
        val gruplar = java.util.TreeMap<Long, MutableList<Triple<Double, Double, String>>>()
        for (l in eser.lines) {
            val m = bas[l.id] ?: continue
            for ((i, n) in l.notes.withIndex()) {
                val b = m[i] ?: continue
                if (b.guc < esik) continue
                gruplar.getOrPut((n.startSec * 1000).roundToLong()) { ArrayList() } += Triple(b.t - n.startSec, b.guc, l.id)
            }
        }
        val cand = ArrayList<Pair<Double, Double>>()
        for ((ms, cs) in gruplar) {
            val sirali = cs.sortedBy { it.first }
            var enKume: List<Triple<Double, Double, String>> = emptyList(); var enGuc = -1.0
            for (a in sirali) {
                val kume = sirali.filter { it.first >= a.first - 1e-9 && it.first <= a.first + NMF_UZLASMA }
                val g = kume.sumOf { it.second }
                if (g > enGuc) { enGuc = g; enKume = kume }
            }
            val d = enKume.map { it.first }
            cand += ms / 1000.0 to ms / 1000.0 + d[d.size / 2]
        }
        val anchors = enUzunZincir(cand)
        if (anchors.size < 2 || eser.measures.size < 2) return eser
        return muzikalHaritala(eser, anchors)
    }

    private fun muzikalHaritala(retimed: Score, anchors: List<Pair<Double, Double>>): Score {
        val ms = retimed.measures
        val q0 = DoubleArray(ms.size + 1)
        for (i in ms.indices) q0[i + 1] = q0[i] + (if (ms[i].quarters > 0) ms[i].quarters else (ms[i].endSec - ms[i].startSec).coerceAtLeast(1e-3))
        // Kayıt zamanı → müzik zamanı (ölçü içinde doğrusal; ölçülerin dışında ilk/son ölçünün hızıyla)
        fun q(t: Double): Double {
            var i = ms.indexOfLast { it.startSec <= t + 1e-9 }
            if (i < 0) i = 0
            val m = ms[i]; val d = (m.endSec - m.startSec).coerceAtLeast(1e-6)
            return q0[i] + (t - m.startSec) / d * (q0[i + 1] - q0[i])
        }
        // Çapalar müzik zamanında; aynı q'ya düşenlerden ilki
        val aq = ArrayList<Double>(); val ar = ArrayList<Double>()
        for ((t, r) in anchors) { val x = q(t); if (aq.isEmpty() || x > aq.last() + 1e-6) { aq += x; ar += r } }
        if (aq.size < 2) return retimed
        fun map(t: Double): Double {
            val x = q(t)
            if (x <= aq.first()) return t + (ar.first() - anchors.first().first)
            if (x >= aq.last()) return t + (ar.last() - anchors.last().first)
            var lo = 0; var hi = aq.size - 1
            while (hi - lo > 1) { val mid = (lo + hi) / 2; if (aq[mid] <= x) lo = mid else hi = mid }
            return ar[lo] + (x - aq[lo]) / (aq[hi] - aq[lo]) * (ar[hi] - ar[lo])
        }
        return retimed.copy(
            lines = retimed.lines.map { l -> l.copy(notes = l.notes.map { n -> val s0 = map(n.startSec); n.copy(startSec = s0, durationSec = max(0.05, map(n.endSec) - s0)) }) },
            measures = ms.map { m -> m.copy(startSec = map(m.startSec), endSec = map(m.endSec), beats = m.beats.map { map(it) }) },
        )
    }

    // ---------- Uyum ve düzeltme ----------

    /** Bir notanın kayıttaki ortalama olasılığı (aralığın ortası; geçişlerin bulanıklığı dışarıda). */
    private fun support(act: BasicPitch.Activations, frameOf: (Double) -> Int, n: Note, midi: Int): Double {
        val p = midi - BasicPitch.MIDI_OFFSET
        if (p !in 0 until BasicPitch.N_PITCH) return 0.0
        val a = frameOf(n.startSec + n.durationSec * 0.2)
        val b = frameOf(n.startSec + n.durationSec * 0.8)
        if (b < a) return 0.0
        var s = 0.0; var c = 0
        for (f in a..b) if (f in 0 until act.nFrames) { s += act.note[f][p]; c++ }
        return if (c == 0) 0.0 else s / c
    }

    private fun frameIndex(act: BasicPitch.Activations, time: (Int) -> Double): (Double) -> Int {
        val fps = (act.nFrames - 1).coerceAtLeast(1) / time(act.nFrames - 1).coerceAtLeast(1e-6)
        return { t -> (t * fps).roundToInt() }
    }

    /** Partiler için kayıtla uyum (0..1): notanın kayıtta duyulan payı (süre ağırlıklı). */
    fun agreement(retimed: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Map<String, Double> {
        val fi = frameIndex(act, time)
        return retimed.lines.associate { l ->
            var ok = 0.0; var tot = 0.0
            for (n in l.notes) {
                tot += n.durationSec
                if (support(act, fi, n, n.midi) >= SUPPORT_OK) ok += n.durationSec
            }
            l.id to if (tot > 0) ok / tot else 0.0
        }
    }

    /** Partilerin kayıttaki ortalama duyulma gücü (0..1, süre ağırlıklı): öne çıkarılmış partiyi bulmak için. */
    fun meanSupport(retimed: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Map<String, Double> {
        val fi = frameIndex(act, time)
        return retimed.lines.associate { l ->
            var s = 0.0; var tot = 0.0
            for (n in l.notes) { s += support(act, fi, n, n.midi) * n.durationSec; tot += n.durationSec }
            l.id to if (tot > 0) s / tot else 0.0
        }
    }

    /**
     * Nota başına kayıt desteği (düzeltme ekranı için): notanın kayıtta duyulma olasılığı (0..1) ve kayıtta
     * belirgin biçimde başka bir ses duyuluyorsa önerilen MIDI (±1, ±2 yarım ses ya da ±12). Öneri, o anda başka
     * bir partinin söylediği sesi kapsamaz.
     */
    class NoteHint(val support: Double, val suggestion: Int?)

    fun noteHints(score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Map<String, List<NoteHint>> {
        val fi = frameIndex(act, time)
        return score.lines.associate { l ->
            val others = score.lines.filter { it.id != l.id }
            l.id to l.notes.map { n ->
                val own = support(act, fi, n, n.midi)
                var sug: Int? = null
                if (own < SUPPORT_OK) {
                    val busy = others.flatMap { o -> o.notes.filter { it.startSec < n.endSec && it.endSec > n.startSec }.map { it.midi } }.toSet()
                    val cand = listOf(1, -1, 2, -2, 12, -12).map { n.midi + it }.filter { it !in busy }
                        .map { it to support(act, fi, n, it) }.maxByOrNull { it.second }
                    if (cand != null && cand.second >= 0.5 && cand.second > own + 0.3) sug = cand.first
                }
                NoteHint(own, sug)
            }
        }
    }

    /** Bu değerin altındaki notalar düzeltme ekranında "kayıtta duyulmuyor" diye işaretlenir. */
    const val SUPPORT_OK = 0.3

    class Correction(val lineId: String, val noteIndex: Int, val from: Int, val to: Int)

    /**
     * Kaydın açıkça başka bir ses duyduğu notaları düzeltir (temkinli):
     *  1) Bütün parti: notaların çoğu bir oktav aşağıda/yukarıda duyuluyorsa (ör. okunamayan 8vb anahtarı)
     *     parti kaydırılır.
     *  2) [singleNotes] açıksa tek nota: yazılan ses kayıtta neredeyse yoksa, ±1 yarım ses ya da ±12 güçlü
     *     duyuluyorsa ve o sesi o anda başka bir parti söylemiyorsa düzeltilir. Bisiklet denemesinde kazancı
     *     ölçülemeyecek kadar küçük, yanlış düzeltme riski ise gerçek olduğu için varsayılan kapalı.
     */
    fun correct(
        retimed: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, singleNotes: Boolean = false,
    ): Pair<Score, List<Correction>> {
        val fi = frameIndex(act, time)
        val fixes = ArrayList<Correction>()
        // 1) Parti oktavı
        var lines = retimed.lines.map { l ->
            if (l.notes.size < 8) return@map l
            val votes = intArrayOf(-12, 0, 12).associateWith { d -> l.notes.count { support(act, fi, it, it.midi + d) >= 0.3 } }
            val best = votes.maxBy { it.value }
            if (best.key != 0 && best.value >= 0.4 * l.notes.size && best.value >= 2 * (votes[0] ?: 0)) {
                l.notes.forEachIndexed { i, n -> fixes += Correction(l.id, i, n.midi, n.midi + best.key) }
                l.copy(notes = l.notes.map { it.copy(midi = it.midi + best.key) })
            } else l
        }
        // 2) Tek notalar
        if (singleNotes) lines = lines.map { l ->
            val others = lines.filter { it.id != l.id }
            l.copy(notes = l.notes.mapIndexed { i, n ->
                val own = support(act, fi, n, n.midi)
                if (own >= 0.15 || n.durationSec < 0.2) return@mapIndexed n
                val cand = intArrayOf(-1, 1, -12, 12).map { d -> d to support(act, fi, n, n.midi + d) }.maxBy { it.second }
                if (cand.second < 0.5 || cand.second < 4 * own) return@mapIndexed n
                val target = n.midi + cand.first
                val taken = others.any { o -> o.notes.any { it.midi == target && it.startSec < n.startSec + n.durationSec && it.startSec + it.durationSec > n.startSec } }
                if (taken) n else { fixes += Correction(l.id, i, n.midi, target); n.copy(midi = target) }
            })
        }
        return retimed.copy(lines = lines) to fixes
    }

    /** Ölçü aralığı etiketi, ör. "ölçü 8–77". */
    fun rangeLabel(retimed: Score): String {
        if (retimed.measures.isEmpty()) return ""
        val labels = retimed.measures.map { it.label.toIntOrNull() }
        val repeats = labels.zipWithNext().count { (a, b) -> a != null && b != null && b <= a }
        val base = "ölçü ${retimed.measures.first().label}–${retimed.measures.last().label}"
        return if (repeats > 0) "${retimed.measures.size} ölçü, $repeats tekrar/dönüşle" else base
    }
}
