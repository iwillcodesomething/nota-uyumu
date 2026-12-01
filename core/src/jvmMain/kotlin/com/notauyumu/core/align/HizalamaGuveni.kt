package com.notauyumu.core.align

import com.notauyumu.core.OlcuGuveni
import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Ölçü başına hizalama güveni (GOREV-3-EK §2.1, DoD 8). Kayda göre zamanlanmış eserin ([KayitAnalizi.Ozet.eser]) her
 * ölçüsü için dokuz özellik hesaplanır (GOREV-3-EK'teki beşi: yerel maliyet, kroma, başlangıç uyumu, tempo, form
 * sıçramasına yakınlık; ölçümde kapsamayı artıran dördü: perde desteği, kayma ve alternatif ölçü kazancı, formda olmayan
 * sıçrama); basit bir lojistik model bunları "bu ölçü kayda doğru oturdu" olasılığına çevirir. Olasılık [Measure.guven]'e yazılır; [OlcuGuveni.ESIK] altındaki ölçüler puana katılmaz.
 *
 * Model ağırlıkları ve eşik gerçek kayıtlarla ölçülerek seçildi (`HizalamaGuveniGercekTest`): doğru ölçü yolları
 * (testdata-ozel/dogru/yol) doğru/yanlış hizalanmış ölçü etiketlerini verir; yanlış hizalanmış ölçü az olduğu için kayıtlar
 * ayrıca bilerek kaydırılır. Sonuç: docs/olcumler/guven.json. Özellik ya da etiket değişirse ağırlıklar o testin yazdığı
 * "uydurulan" değerlerle yenilenir ve eşik yeniden seçilir.
 */
object HizalamaGuveni {
    /**
     * Bir ölçünün özellikleri.
     * - [maliyetOrani]: ölçüdeki yerel eşleme maliyetinin (1 − kroma benzerliği) eserin ortalamasına oranı; 1 olağan.
     * - [kroma]: notanın (kayıttaki partiler) ve kaydın kroma vektörlerinin ölçüdeki ortalama benzerliği (0..1).
     * - [onset]: ölçüdeki nota başlangıçlarından kayıtta başlangıcı bulunanların payı (0..1).
     * - [tempo]: yerel tempo akla yatkın değilse ≥ 1: eserin ortanca temposuna oranı 0,5–2,0 dışında ya da bir önceki
     *   ölçüye göre ×1,4'ten büyük sıçrama (ikisinin büyüğü; log ölçekte, 3'te kırpılır).
     * - [sicrama]: form sıçramasına (tekrar, dolap, D.S.) yakınlık: 1 / (1 + ölçü uzaklığı); sıçrama yoksa 0.
     * - [destek]: notaların kendi perdesinde (oktav farkı affedilerek) kayıttaki ortalama etkinlik (0..1, süre ağırlıklı).
     *   Kroma bütün partileri tek vektörde topladığı için komşu ölçülerin benzer armonisini ayıramaz; bu ayırır.
     * - [kaymaKazanci]: ölçünün notaları zamanda kaydırılınca (±¼, ±½, ±1, ±2, ±4 ölçü) [destek] en çok ne kadar artıyor
     *   (≥ 0). Doğru oturan ölçü yerel olarak en iyi yerdedir (kazanç ≈ 0); yanlış oturan ölçünün notaları kayıtta başka
     *   bir yerde daha iyi duyulur.
     * - [alternatifKazanci]: kaydın bu ölçüsüne notadaki başka bir ölçünün içeriği konunca [destek] en çok ne kadar artıyor
     *   (≥ 0). Benzer ezgili ikinci kıtaya oturan ölçüyü yakalar (kayıtta gerçekte söylenen ölçü daha iyi uyar).
     * - [beklenmeyenSicrama]: [sicrama] gibi, ama yalnız eserin formunda olmayan sıçramalar (formuna göre açılmış eserde
     *   art arda gelmeyen iki ölçü). Formdaki tekrar doğaldır; formda olmayan sıçrama hizalama hatası belirtisidir.
     */
    data class Ozellik(
        val maliyetOrani: Double, val kroma: Double, val onset: Double, val tempo: Double, val sicrama: Double, val destek: Double,
        val kaymaKazanci: Double, val alternatifKazanci: Double, val beklenmeyenSicrama: Double,
    ) {
        fun vektor() = doubleArrayOf(maliyetOrani, kroma, onset, tempo, sicrama, destek, kaymaKazanci, alternatifKazanci, beklenmeyenSicrama)

        companion object {
            fun vektorden(v: DoubleArray) = Ozellik(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8])
        }
    }

    val OZELLIK_ADLARI = listOf("maliyetOrani", "kroma", "onset", "tempo", "sicrama", "destek", "kaymaKazanci", "alternatifKazanci", "beklenmeyenSicrama")

    /** Lojistik model: P(doğru) = σ(SABIT + Σ AGIRLIK·özellik). Ölçümle bulundu (docs/olcumler/guven.json). */
    @JvmStatic var AGIRLIK = doubleArrayOf(-0.868, 1.964, 1.297, -0.512, -0.905, 0.870, -1.641, -2.315, -2.991)
    @JvmStatic var SABIT = 0.587

    fun olasilik(o: Ozellik, w: DoubleArray = AGIRLIK, b: Double = SABIT): Double {
        val v = o.vektor()
        var z = b
        for (i in v.indices) z += w[i] * v[i]
        return 1.0 / (1.0 + exp(-z))
    }

    /**
     * Ölçülere güveni yazar. [partiler]: kayıtta söylenen/çalınan partiler (null: hepsi). [asil]: kayda göre zamanlanmadan
     * önceki, formuna göre açılmış ve kayıtla aynı tona aktarılmış eser (aynı parti kimlikleri): [Ozellik.alternatifKazanci]
     * için aday ölçüler ve [Ozellik.beklenmeyenSicrama] için formdaki ölçü geçişleri. null: [eser]'in kendisi.
     * Notası olmayan ölçünün güveni bilinmez (null kalır; puanlanacak notası da yoktur).
     */
    fun isaretle(
        eser: Score, act: BasicPitch.Activations, partiler: Set<String>? = null, asil: Score? = null, time: (Int) -> Double = BasicPitch::frameToTime,
    ): Score {
        val oz = ozellikler(eser, act, partiler, asil, time)
        return eser.copy(measures = eser.measures.mapIndexed { i, m -> m.copy(guven = oz[i]?.let { (olasilik(it) * 1000).roundToInt() / 1000.0 }) })
    }

    /**
     * Uygulamanın kullandığı giriş: kayıt analizinin ([KayitAnalizi.analiz]) sonucunda eserin ([eser], varsayılan
     * [KayitAnalizi.Ozet.eser]; ör. oktav düzeltmesinden sonraki hâli) ölçülerine güveni yazar. [score]: analize verilen eser.
     */
    fun kayitIcin(score: Score, ozet: KayitAnalizi.Ozet, act: BasicPitch.Activations, eser: Score = ozet.eser, time: (Int) -> Double = BasicPitch::frameToTime): Score =
        isaretle(eser, act, duyulanPartiler(score, ozet), asilEser(score, ozet, eser), time)

    /** Kayıtta duyulan partiler (uyumu [KayitAnalizi.VAR] ve üstü; öne çıkarılmış partili çalışma kaydında hepsi). */
    fun duyulanPartiler(score: Score, ozet: KayitAnalizi.Ozet): Set<String>? =
        score.lines.filter { (ozet.uyum[it.id] ?: 0.0) >= KayitAnalizi.VAR }.map { it.id }.toSet().ifEmpty { null }

    /**
     * Formuna göre açılmış, kayıtla aynı tona aktarılmış eser. D.S./D.C.'li eserde iki yorumdan (dönüşte tekrarlı ya da
     * tekrarsız) eşlemenin ölçü geçişlerini daha çok içereni seçilir.
     */
    fun asilEser(score: Score, ozet: KayitAnalizi.Ozet, eser: Score = ozet.eser): Score {
        val gecisler = eser.measures.zipWithNext().map { (a, b) -> a.label to b.label }
        val acik = listOf(score.formaGoreAc(false), score.formaGoreAc(true)).maxBy { a ->
            val izinli = a.measures.zipWithNext().map { (x, y) -> x.label to y.label }.toSet()
            gecisler.count { it in izinli }
        }
        return ScoreAligner.transpose(acik, ozet.yarimSes)
    }

    /** Ölçü başına özellikler (ölçü sırasıyla); kayıttaki partilerin notası olmayan ölçüde null. */
    fun ozellikler(
        eser: Score, act: BasicPitch.Activations, partiler: Set<String>? = null, asil: Score? = null, time: (Int) -> Double = BasicPitch::frameToTime,
    ): List<Ozellik?> {
        val ms = eser.measures
        if (ms.isEmpty() || act.nFrames < 2) return ms.map { null }
        val satirlar = eser.lines.filter { (partiler == null || it.id in partiler) && it.notes.isNotEmpty() }
        val alt = eser.copy(lines = satirlar)
        val notalar = satirlar.flatMap { it.notes }
        val step = ScoreAligner.STEP
        // Kroma: nota (kayıt zamanında) ve kayıt, aynı 0,1 sn dilimlerde
        val sc = kroma(alt)
        val rec = ScoreAligner.recordingChroma(act, time)
        val en = rec.map { it.sum() }
        val gate = if (en.isEmpty()) 0.0 else en.sorted()[(en.size * 0.9).toInt().coerceAtMost(en.size - 1)] * 0.08
        fun benzerlik(k: Int): Double? {
            val s = sc.getOrNull(k) ?: return null
            if (s.all { it == 0.0 }) return null
            val r = rec.getOrNull(k) ?: return 0.0
            if (en[k] <= gate) return 0.0
            val nr = sqrt(r.sumOf { it * it }).coerceAtLeast(1e-9)
            var d = 0.0
            for (c in 0 until 12) d += s[c] * r[c] / nr
            return d.coerceIn(0.0, 1.0)
        }
        val yerel = ms.map { m ->
            val a = (m.startSec / step).roundToInt(); val b = (m.endSec / step).roundToInt()
            (a until b).mapNotNull(::benzerlik)
        }
        val tumMaliyet = yerel.flatten().map { 1 - it }
        val ortMaliyet = if (tumMaliyet.isEmpty()) 1.0 else tumMaliyet.average().coerceAtLeast(0.02)
        // Başlangıçlar
        val fps = (act.nFrames - 1) / time(act.nFrames - 1).coerceAtLeast(1e-6)
        fun baslangicVar(midi: Int, t: Double): Boolean {
            val a = ((t - 0.1) * fps).roundToInt().coerceAtLeast(0); val b = ((t + 0.1) * fps).roundToInt().coerceAtMost(act.nFrames - 1)
            for (d in intArrayOf(0, -12, 12)) {
                val p = midi + d - BasicPitch.MIDI_OFFSET
                if (p !in 0 until BasicPitch.N_PITCH) continue
                for (f in a..b) if (act.onset[f][p] >= 0.3f) return true
            }
            return false
        }
        // Notanın kendi perdesindeki etkinlik (ortadaki %60'ı; geçişlerin bulanıklığı dışarıda). Perde başına önek toplamı.
        val onek = Array(BasicPitch.N_PITCH) { p -> DoubleArray(act.nFrames + 1).also { a -> for (f in 0 until act.nFrames) a[f + 1] = a[f] + act.note[f][p] } }
        fun destek(midi: Int, a0: Double, b0: Double): Double {
            val a = (a0 * fps).roundToInt().coerceAtLeast(0); val b = (b0 * fps).roundToInt().coerceAtMost(act.nFrames - 1)
            if (b < a) return 0.0
            var en = 0.0
            for (d in intArrayOf(0, -12, 12)) {
                val p = midi + d - BasicPitch.MIDI_OFFSET
                if (p in 0 until BasicPitch.N_PITCH) en = maxOf(en, (onek[p][b + 1] - onek[p][a]) / (b - a + 1))
            }
            return en
        }
        // Aday ölçü içerikleri (alternatifKazanci): etikete göre tekil; notalar ölçü içinde göreli (0..1) konumda
        class Goreli(val midi: Int, val bas: Double, val son: Double)
        val kaynak = asil ?: eser
        val kaynakSatir = kaynak.lines.filter { partiler == null || it.id in partiler }
        val adaylar = kaynak.measures.distinctBy { it.label }.map { m ->
            val d = (m.endSec - m.startSec).coerceAtLeast(1e-6)
            m.label to kaynakSatir.flatMap { l -> l.notes.filter { it.startSec >= m.startSec - 1e-6 && it.startSec < m.endSec - 1e-6 } }
                .map { Goreli(it.midi, (it.startSec - m.startSec) / d, (it.endSec - m.startSec) / d) }
        }.filter { it.second.isNotEmpty() }
        // Tempo (çeyrek/dk) ve ortancası
        val tempo = ms.map { m ->
            val q = if (m.quarters > 0) m.quarters else m.beats.size.toDouble().coerceAtLeast(1.0)
            val d = m.endSec - m.startSec
            if (d > 0.02) q * 60 / d else Double.NaN
        }
        val gecerli = tempo.filter { !it.isNaN() }.sorted()
        val ortanca = if (gecerli.isEmpty()) 1.0 else gecerli[gecerli.size / 2]
        // Form sıçramaları: i-1 ile i arasında etiket art arda gitmiyor
        val sinir = (1 until ms.size).filter { i -> ms[i].label.toIntOrNull().let { it == null || it != ms[i - 1].label.toIntOrNull()?.plus(1) } }
        val izinli = (asil ?: eser).measures.zipWithNext().map { (a, b) -> a.label to b.label }.toSet()
        val beklenmeyen = sinir.filter { i -> (ms[i - 1].label to ms[i].label) !in izinli }
        fun yakinlik(s: List<Int>, i: Int) = s.minOfOrNull { b -> if (i >= b) i - b else b - 1 - i }?.let { 1.0 / (1 + it) } ?: 0.0
        return ms.mapIndexed { i, m ->
            val icindeki = notalar.filter { it.startSec >= m.startSec - 1e-6 && it.startSec < m.endSec - 1e-6 }
            val y = yerel[i]
            if (icindeki.isEmpty() || y.isEmpty()) return@mapIndexed null
            val kroma = y.average()
            val maliyetOrani = (y.map { 1 - it }.average() / ortMaliyet).coerceAtMost(5.0)
            val bas = icindeki.distinctBy { (it.startSec * 100).roundToInt() to it.midi }
            val onset = bas.count { baslangicVar(it.midi, it.startSec) }.toDouble() / bas.size
            val t = tempo[i]
            val tSapma = if (t.isNaN()) 3.0 else {
                val oran = abs(ln(t / ortanca)) / ln(2.0)
                val onceki = tempo.getOrNull(i - 1)?.takeIf { !it.isNaN() }
                val sicra = if (onceki == null) 0.0 else abs(ln(t / onceki)) / ln(1.4)
                maxOf(oran, sicra).coerceAtMost(3.0)
            }
            val sicrama = yakinlik(sinir, i)
            val agirlik = icindeki.sumOf { it.durationSec }.coerceAtLeast(1e-6)
            fun dst(kayma: Double) = icindeki.sumOf { destek(it.midi, it.startSec + kayma + 0.2 * it.durationSec, it.startSec + kayma + 0.8 * it.durationSec) * it.durationSec } / agirlik
            val d0 = dst(0.0)
            val sure = m.endSec - m.startSec
            val kazanc = KAYMALAR.maxOf { k -> dst(k * sure) - d0 }.coerceAtLeast(0.0)
            val alternatif = adaylar.filter { it.first != m.label }.maxOfOrNull { (_, ns) ->
                var w = 0.0; var t = 0.0
                for (g in ns) {
                    val a = m.startSec + g.bas * sure; val dd = (g.son - g.bas) * sure
                    t += destek(g.midi, a + 0.2 * dd, a + 0.8 * dd) * dd; w += dd
                }
                if (w > 0) t / w - d0 else 0.0
            }?.coerceAtLeast(0.0) ?: 0.0
            Ozellik(maliyetOrani, kroma, onset, tSapma, sicrama, d0, kazanc, alternatif, yakinlik(beklenmeyen, i))
        }
    }

    /** [Ozellik.kaymaKazanci] için denenen kaymalar (ölçü süresi cinsinden). */
    private val KAYMALAR = doubleArrayOf(-4.0, -2.0, -1.0, -0.5, -0.25, 0.25, 0.5, 1.0, 2.0, 4.0)

    /** Notanın kroma dizisi (kayıt zamanında; [ScoreAligner.scoreChroma] gibi, ama kaydın başından önce taşan notalar kırpılır). */
    private fun kroma(s: Score): Array<DoubleArray> {
        val step = ScoreAligner.STEP
        val end = s.lines.maxOfOrNull { l -> l.notes.maxOfOrNull { it.endSec } ?: 0.0 } ?: 0.0
        val n = maxOf(1, (end / step).roundToInt() + 1)
        val c = Array(n) { DoubleArray(12) }
        for (note in s.lines.flatMap { it.notes }) {
            val a = maxOf(0.0, note.startSec); val b = note.endSec
            var k = (a / step).toInt()
            while (k < n && k * step < b) {
                val ov = minOf(b, (k + 1) * step) - maxOf(a, k * step)
                if (ov > 0) c[k][Math.floorMod(note.midi, 12)] += ov / step
                k++
            }
        }
        return Array(n) { i -> val v = c[i]; val q = sqrt(v.sumOf { it * it }); if (q < 1e-9) v else DoubleArray(12) { v[it] / q } }
    }

    /** Güvenilir ölçü payı (notası olan ölçüler arasında). */
    fun guvenilirPay(eser: Score): Double {
        val bilinen = eser.measures.filter { it.guven != null }
        return if (bilinen.isEmpty()) 1.0 else bilinen.count { OlcuGuveni.guvenilir(it) }.toDouble() / bilinen.size
    }
}
