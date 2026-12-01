package com.notauyumu.core

import kotlin.math.abs

/**
 * Mikrofondan gelen tek bir ölçüm. [midi] null ise o anda ses yok. Zaman eser zamanıdır.
 * [guvenilir] false: o an güvenle değerlendirilemedi (ör. hoparlörden aynı perde çalıyor); tahmin edilmez,
 * puana katılmaz.
 */
data class PitchSample(val timeSec: Double, val midi: Double?, val guvenilir: Boolean = true)

enum class Grade { HIT, NEAR, MISS, SILENT }

data class ScoringSettings(
    /** Doğru kabul edilen sapma (cent). Görev 4: varsayılan ±25 (koro hocalarının standardı); "Rahat" ±40. */
    val toleranceCents: Double = 25.0,
    /**
     * Oktav farkını affet. Varsayılan: hayır (K-018): koroda parti kendi oktavında söylenir; affetmek yanlış öğrenmeye
     * yol açar. Ayarlardan açılabilir (ör. erkek, kadın partisini çalışırken).
     */
    val forgiveOctave: Boolean = false,
    /** Bu sapmadan (cent) itibaren nota yanlış sayılır (kırmızı). Tolerans ile bu değer arası "sınır"dır (sarı). docs/PUANLAMA.md. */
    val hataCent: Double = 25.0 * 80.0 / 35.0,
    /**
     * Sert sınır eğrisi (hoparlör modu, K-022): tolerans ile iki katı arası doğrusal olarak 0'a iner. Hoparlörde hedefi
     * bilen ölçer büyük sapmaları hedefe doğru küçük ölçer; yumuşak sınır bandı yanlış notaları sarıya düşürür.
     */
    val sertSinir: Boolean = false,
    /** Deney (EK §3.3, varsayılan kapalı): vibrato için medyan yerine ortalama sapma. */
    val vibratoOrtalama: Boolean = false,
    /** Deney (EK §3.3): notanın başından ve sonundan bu oran puanlanmaz (portamento geçişi); 0 = kapalı. */
    val portamentoPay: Double = 0.0,
    /** Deney (EK §3.3): sesli kısmı bu süreden (sn) kısa nota değerlendirilmez (ünsüz, kısa nota); 0 = kapalı. */
    val enAzSesliSn: Double = 0.0,
    /**
     * Bir notanın bu kadarı sesliyse sessiz anlar (ünsüzler, nefes, perde ölçülemeyen kısa anlar) hata
     * sayılmaz; puan yalnızca sesli ölçümlerden hesaplanır. Daha azı sesliyse eksik kısım hata sayılır.
     */
    val minVoiced: Double = 0.6,
    /**
     * Akort kaymasını affet: koro (özellikle eşliksiz) genel tonu yavaşça yükseltip alçaltabilir; şarkıcı
     * kendi içinde doğru aralıklarla söylüyorsa bu, her notada hata sayılmaz. Son birkaç saniyedeki ortalama
     * sapma (en fazla [maxTuningCents]) referans alınır; genel eğilim ayrıca raporlanır.
     */
    val adaptTuning: Boolean = true,
    val maxTuningCents: Double = 45.0,
    /** Akort kayması yalnız hedefe bu kadar (cent) yakın ölçümlerden hesaplanır (Karar #3: tolerans içi; eskiden 60). */
    val akortKabulCent: Double = 25.0,
    /**
     * Rubato toleransı (sn): şarkıcı notaya biraz geç girer ya da bir sonrakine biraz erken geçerse, notanın
     * başındaki bu süre içinde bir önceki notanın, sonundaki bu süre içinde bir sonraki notanın perdesinde
     * kalan ölçümler hata sayılmaz (değerlendirme dışı).
     */
    val timingToleranceSec: Double = 0.15,
    /** Notanın en az bu kadarı güvenle değerlendirilebilmeli; yoksa nota "değerlendirilemedi" sayılır. */
    val minEvaluated: Double = 0.6,
    /** Nota düzeyinde karar (medyan sapma); false: eski kare oranı yöntemi. */
    val notaDuzeyinde: Boolean = true,
) {
    companion object {
        /**
         * Görev 4: tolerans seçimi (±25 varsayılan, ±40 "Rahat"). Kırmızı eşiği toleransla ölçeklenir (35 → 80 oranı),
         * ama hiçbir ayarda 80 centin üstüne çıkmaz: ≥ 80 c hiçbir ayarda yeşil değildir. Akort kayması tolerans içinden.
         */
        fun toleransla(tol: Double): ScoringSettings =
            ScoringSettings(toleranceCents = tol, hataCent = minOf(80.0, tol * 80.0 / 35.0), akortKabulCent = tol)
    }
}

/**
 * Şarkıcının o anki akort kaymasını izler: hedefe yakın (tolerans içi ±35 cent, Karar #3) sesli ölçümlerin son [windowSec]
 * saniyedeki medyanı, ±[maxCents] ile sınırlı.
 */
class TuningTracker(private val windowSec: Double = 6.0, private val maxCents: Double = 45.0, private val kabulCent: Double = 35.0) {
    private val buf = ArrayDeque<Pair<Double, Double>>()
    fun push(timeSec: Double, cents: Double) {
        if (kotlin.math.abs(cents) > kabulCent) return
        buf.addLast(timeSec to cents)
        while (buf.isNotEmpty() && buf.first().first < timeSec - windowSec) buf.removeFirst()
    }
    fun offset(): Double {
        if (buf.size < 15) return 0.0
        val s = buf.map { it.second }.sorted()
        return s[s.size / 2].coerceIn(-maxCents, maxCents)
    }
}

data class NoteResult(
    val note: Note,
    /** 0..1: notanın değerlendirilen süresinin ne kadarında doğru perdedeydin. */
    val accuracy: Double,
    /** Ses verilen ölçümlerde ortalama işaretli sapma (cent); + tiz, - pes. Ses yoksa null. */
    val meanCents: Double?,
    /** Notanın ne kadarında ses vardı. */
    val voicedRatio: Double,
    /** false: nota güvenle değerlendirilemedi (hoparlör); puana ve ölçü sonucuna katılmaz, arayüzde gri. */
    val evaluated: Boolean = true,
    /** Kararın dayandığı medyan sapma (cent, akort kayması düşülmüş, işaretli); ses yoksa null. docs/PUANLAMA.md. */
    val medyanSapma: Double? = null,
    /** true: notanın ölçüsü kayda tam oturmadı (hizalama güveni düşük, GOREV-3-EK §2.1); puana katılmaz, gri. */
    val hizalamaGuvensiz: Boolean = false,
    /** Birlikte puanlanan nota grubunun kimliği (bağ, legato zinciri, melizma; Görev 4 A); -1: nota kendi başına. */
    val grup: Int = -1,
)

data class MeasureResult(val measureIndex: Int, val label: String, val accuracy: Double)

data class PerformanceReport(
    val lineName: String,
    val overall: Double,
    val notes: List<NoteResult>,
    val measures: List<MeasureResult>,
    /** Bütün sesli ölçümlerin ortalama işaretli sapması: genel pes/tiz eğilimi. */
    val tendencyCents: Double?,
    val voicedRatio: Double,
    /** Güvenle değerlendirilen notaların oranı (süre ağırlıklı); kulaklıkla 1. */
    val evaluatedRatio: Double = 1.0,
    /** Notası olan ölçülerden hizalama güveni yeterli olup değerlendirilenlerin oranı (GOREV-3-EK §2.1); notadan gelen eserde 1. */
    val degerlendirilenOlcuOrani: Double = 1.0,
    /** Çalışılan aralıkta bir bölümün yarısından fazlası kayda oturmadı: kaydı ve formu kontrol etmesi önerilir. */
    val kayitKontrolOnerilir: Boolean = false,
) {
    /**
     * 2.9: puan gösterilebilir mi. Hoparlörde notaların yarısından azı güvenle değerlendirildiyse (ör. eserin çoğu
     * çalan partilerle unison) birkaç notadan çıkan puan güvenilmez; gösterilmez.
     */
    val puanGosterilir: Boolean get() = evaluatedRatio >= MIN_DEGERLENDIRILEN_ORAN

    companion object { const val MIN_DEGERLENDIRILEN_ORAN = 0.5 }

    fun weakestMeasures(count: Int = 3): List<MeasureResult> =
        measures.filter { it.accuracy < 0.85 }.sortedBy { it.accuracy }.take(count).sortedBy { it.measureIndex }
}

object Scorer {
    /** Birim kuralları (Görev 4): aralıksız sayılan boşluk, tek başına puanlanmayan kısa nota. */
    const val BITISIK_SN = 0.03
    const val KISA_NOTA_SN = 0.15
    /** Zamanlama (rubato) payı: birim süresinin bu oranı, en az [ZAMANLAMA_EN_AZ_SN], en çok ayardaki değer. */
    const val ZAMANLAMA_ORANI = 0.25
    const val ZAMANLAMA_EN_AZ_SN = 0.05
    /** Giriş/çıkış geçişi sayılan sapma: birimin ortancasından bu kadar uzak baştaki ve sondaki ölçümler. */
    const val GECIS_CENT = 50.0
    /** Merkez hesabında aykırı sayılan sapma (ortancadan, cent). */
    const val AYKIRI_CENT = 100.0
    /** Kırmızı eşiğinde kayan nokta payı (cent): 80,0 c'lik sapma 79,99999 hesaplansa da kırmızıdır. */
    const val ESIK_PAYI = 1e-6

    /**
     * Görev 4: puanlama birimleri. Bir birim, birlikte tek nota gibi puanlanan ardışık akor gruplarıdır:
     * aynı perdeli ve aralıksız ardışık notalar (bağ ve legato zinciri; OMR bağı kaybetse de), 150 ms'den kısa
     * notalar (tek başına güvenilir ölçülemez, komşusuyla birleşir) ve söz varsa aynı heceye düşen notalar (melizma).
     */
    fun birimler(groups: List<List<Note>>, sozVar: Boolean): List<List<List<Note>>> {
        val out = ArrayList<MutableList<List<Note>>>()
        for (g in groups) {
            val son = out.lastOrNull()?.last()
            val bitisik = son != null && g.first().startSec - son.first().endSec < BITISIK_SN
            val ayniPerde = son != null && son.map { it.midi }.sorted() == g.map { it.midi }.sorted()
            val kisa = son != null && (g.first().durationSec < KISA_NOTA_SN || son.first().durationSec < KISA_NOTA_SN)
            val melizma = sozVar && son != null && g.first().lyric == null
            if (bitisik && (ayniPerde || kisa || melizma)) out.last() += g else out += mutableListOf(g)
        }
        return out
    }

    /** Bir anlık ölçümü hedefe göre derecelendirir (canlı renklendirme için). */
    fun grade(sungMidi: Double?, targets: List<Int>, s: ScoringSettings, tuningCents: Double = 0.0): Grade {
        if (sungMidi == null) return Grade.SILENT
        if (targets.isEmpty()) return Grade.SILENT
        val err = targets.minOf { abs(Pitch.centsOff(sungMidi, it, s.forgiveOctave) - tuningCents) }
        return when {
            err <= s.toleranceCents -> Grade.HIT
            err < s.hataCent - ESIK_PAYI -> Grade.NEAR
            else -> Grade.MISS
        }
    }

    /** Verilen zamanda çalan hedef notalar (akor olabilir). */
    fun targetsAt(line: VoiceLine, timeSec: Double): List<Note> =
        line.notes.filter { timeSec >= it.startSec && timeSec < it.endSec }

    /**
     * Performansı puanlar. [samples] zamana göre sıralı olmalıdır.
     * [fromSec]/[untilSec] çalışılan aralığı belirler (ölçü döngüsü).
     */
    fun evaluate(
        line: VoiceLine,
        measures: List<Measure>,
        samples: List<PitchSample>,
        s: ScoringSettings,
        fromSec: Double = 0.0,
        untilSec: Double = Double.MAX_VALUE,
    ): PerformanceReport {
        val notes = line.notes.filter { it.startSec >= fromSec - 1e-6 && it.startSec < untilSec - 1e-6 }
        // Akorlarda: aynı grupta her an tek bir "en yakın" nota ile değerlendirilir; akor üyelerini tek nota sayıyoruz.
        val groups = notes.groupBy { it.chordGroup }.values.map { g -> g.sortedByDescending { it.midi } }
        // GOREV-3-EK §2.1: hizalama güveni düşük ölçülerin notaları puana katılmaz
        val guvensiz = measures.filter { !OlcuGuveni.guvenilir(it) }.map { it.index }.toSet()
        val notaliOlculer = notes.map { it.measureIndex }.toSet()

        val results = ArrayList<NoteResult>()
        var allWeight = 0.0
        var allSigned = 0.0; var allSignedN = 0
        var totalWeight = 0.0; var weighted = 0.0
        var totalWindow = 0; var totalVoiced = 0

        // Akort kayması: her ölçüm için çevresindeki ±6 sn'deki hedefe göre medyan sapma
        val offsetAt: (Double) -> Double = if (!s.adaptTuning) { _ -> 0.0 } else {
            val devs = ArrayList<Pair<Double, Double>>()
            for (p in samples) {
                val m = p.midi ?: continue
                val tg = targetsAt(line, p.timeSec)
                if (tg.isEmpty()) continue
                val best = tg.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) }
                if (abs(best) <= s.akortKabulCent) devs += p.timeSec to best
            }
            val times = devs.map { it.first }.toDoubleArray()
            val cache = HashMap<Long, Double>()
            fun off(t: Double): Double {
                val key = (t * 2).toLong() // yarım saniyelik çözünürlük
                return cache.getOrPut(key) {
                    val c = key / 2.0
                    val lo = lowerBound(times, c - 6.0)
                    val hi = lowerBound(times, c + 6.0)
                    if (hi - lo < 15) 0.0 else {
                        val v = DoubleArray(hi - lo) { devs[lo + it].second }; v.sort()
                        v[v.size / 2].coerceIn(-s.maxTuningCents, s.maxTuningCents)
                    }
                }
            }
            ::off
        }

        // Görev 4: puanlama birimleri (bağ, aynı perdeli legato, kısa nota, melizma); her birim tek bir merkez perdeyle
        val sozVar = notes.count { it.lyric != null } * 2 > notes.size
        val birimler = birimler(groups, sozVar)
        for ((bi, birim) in birimler.withIndex()) {
            val ilk = birim.first().first(); val sonG = birim.last(); val son = sonG.first()
            val tumNotalar = birim.flatten()
            val grupNo = if (birim.size > 1) bi else -1
            if (birim.any { it.first().measureIndex in guvensiz }) {
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, hizalamaGuvensiz = true, grup = grupNo) }
                continue
            }
            val sure = son.endSec - ilk.startSec
            // Komşu birimler (rubato payı): önceki birimin son, sonraki birimin ilk perdesi
            val prev = birimler.getOrNull(bi - 1)?.last()?.takeIf { ilk.startSec - it.first().endSec < 0.3 }
            val next = birimler.getOrNull(bi + 1)?.first()?.takeIf { it.first().startSec - son.endSec < 0.3 }
            // Zamanlama payı nota uzunluğuna oranlı; kısa notada da sıfıra inmez
            val pay = if (s.timingToleranceSec <= 0) 0.0 else (sure * ZAMANLAMA_ORANI).coerceIn(minOf(ZAMANLAMA_EN_AZ_SN, s.timingToleranceSec), s.timingToleranceSec)
            val grace = maxOf(minOf(0.12, sure * 0.2), sure * s.portamentoPay)
            val from = ilk.startSec + grace
            val to = son.endSec - maxOf(minOf(0.04, sure * 0.1), sure * s.portamentoPay)
            val window0 = samplesBetween(samples, from, to)
            if (window0.isEmpty()) continue // çok kısa birim: değerlendirme dışı
            val window = window0.filter { it.guvenilir }
            allWeight += sure
            if (window.size < s.minEvaluated * window0.size || window.isEmpty()) {
                tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo) }
                continue
            }
            var voiced = 0; var signed = 0.0; var atlanan = 0; var hits = 0
            val sapmalar = ArrayList<Pair<Double, Double>>() // (zaman, akort düşülmüş sapma)
            for (p in window) {
                val m = p.midi ?: continue
                // O anda çalması gereken üye (birim içinde); iç sınırlarda payı içindeki ölçüm komşu üyeye de sayılabilir
                val ui = birim.indexOfLast { it.first().startSec <= p.timeSec }.coerceAtLeast(0)
                val adaylar = buildList {
                    add(birim[ui])
                    if (ui > 0 && p.timeSec < birim[ui].first().startSec + pay) add(birim[ui - 1])
                    if (ui + 1 < birim.size && p.timeSec > birim[ui].first().endSec - pay) add(birim[ui + 1])
                }.flatten()
                if (s.timingToleranceSec > 0) {
                    fun near(g: List<Note>?) = g != null && g.any { abs(Pitch.centsOff(m, it.midi, s.forgiveOctave)) <= s.toleranceCents } &&
                        adaylar.none { abs(Pitch.centsOff(m, it.midi, s.forgiveOctave)) <= s.toleranceCents }
                    // Rubato payındaki ölçüm değerlendirme dışıdır: ne sesli ne sessiz sayılır (paydadan da çıkar)
                    if (p.timeSec < ilk.startSec + pay && near(prev)) { atlanan++; continue }
                    if (p.timeSec > son.endSec - pay && near(next)) { atlanan++; continue }
                }
                voiced++
                val c = adaylar.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) }
                signed += c
                val d = c - offsetAt(p.timeSec)
                sapmalar += p.timeSec to d
                if (abs(d) <= s.toleranceCents) hits++
            }
            if (s.enAzSesliSn > 0 && window.size >= 2) {
                val dt = (window.last().timeSec - window.first().timeSec) / (window.size - 1)
                if (sapmalar.size * dt < s.enAzSesliSn) { tumNotalar.forEach { results += NoteResult(it, 0.0, null, 0.0, evaluated = false, grup = grupNo) }; continue }
            }
            val merkez = merkezPerde(sapmalar.map { it.second }, s)
            val acc = if (s.notaDuzeyinde) notaPuani(merkez, sapmalar.size, window.size - atlanan, s)
                else hits.toDouble() / maxOf(voiced.toDouble(), s.minVoiced * window.size, 1.0)
            val mean = if (voiced > 0) signed / voiced else null
            allSigned += signed; allSignedN += voiced
            totalWindow += window.size; totalVoiced += voiced
            weighted += acc * sure; totalWeight += sure
            tumNotalar.forEach { results += NoteResult(it, acc, mean, voiced.toDouble() / window.size, medyanSapma = merkez, grup = grupNo) }
        }

        val measureResults = results.filter { it.evaluated }.groupBy { it.note.measureIndex }.entries.sortedBy { it.key }.map { (mi, rs) ->
            val byGroup = rs.distinctBy { it.note.chordGroup }
            val w = byGroup.sumOf { it.note.durationSec }
            val a = if (w > 0) byGroup.sumOf { it.accuracy * it.note.durationSec } / w else 0.0
            MeasureResult(mi, measures.getOrNull(mi - 1)?.label ?: "$mi", a)
        }

        return PerformanceReport(
            lineName = line.name,
            overall = if (totalWeight > 0) weighted / totalWeight else 0.0,
            notes = results,
            measures = measureResults,
            tendencyCents = if (allSignedN >= 10) allSigned / allSignedN else null,
            voicedRatio = if (totalWindow > 0) totalVoiced.toDouble() / totalWindow else 0.0,
            evaluatedRatio = if (allWeight > 0) totalWeight / allWeight else 1.0,
            degerlendirilenOlcuOrani = if (notaliOlculer.isEmpty()) 1.0 else notaliOlculer.count { it !in guvensiz }.toDouble() / notaliOlculer.size,
            kayitKontrolOnerilir = guvensiz.isNotEmpty() && OlcuGuveni.kontrolOnerilir(measures, fromSec, untilSec),
        )
    }

    /**
     * Görev 4: birimin merkez perdesi (cent, akort düşülmüş, işaretli). Giriş ve çıkış geçişleri (portamento) atılır:
     * baştan ve sondan, ortancadan [GECIS_CENT]'ten uzak ölçümler; aradaki aykırı ölçümler ([AYKIRI_CENT]) de atılır. Kalan tutulan kısmın uçlardan %10 kırpılmış
     * ortalaması alınır: vibrato ortalanır, tek tük yanlış ölçüm etkilemez. Ölçüm yoksa null.
     */
    fun merkezPerde(sapmalar: List<Double>, s: ScoringSettings): Double? {
        if (sapmalar.isEmpty()) return null
        if (!s.notaDuzeyinde) return sapmalar.sorted()[sapmalar.size / 2]
        val ortanca = sapmalar.sorted()[sapmalar.size / 2]
        var a = 0; var b = sapmalar.size
        while (a < b - 1 && abs(sapmalar[a] - ortanca) > GECIS_CENT) a++
        while (b - 1 > a && abs(sapmalar[b - 1] - ortanca) > GECIS_CENT) b--
        // Ölçerin kısa süreli oktav ya da harmonik sıçramaları merkezi çekmesin: ortancadan [AYKIRI_CENT] uzak ölçümler atılır.
        // Birimin tamamı oktav kaymışsa ortanca da oradadır; oktav hatası yine yakalanır (K-018).
        val tutulan = sapmalar.subList(a, b).filter { abs(it - ortanca) <= AYKIRI_CENT }.sorted().ifEmpty { listOf(ortanca) }
        val k = tutulan.size / 10
        val orta = tutulan.subList(k, tutulan.size - k)
        return orta.average()
    }

    /**
     * Nota (birim) puanı: merkez perde tolerans içindeyse 1; tolerans ile kırmızı eşiği arasında 1'den 0,5'e doğrusal
     * (sarı); kırmızı eşiği ve ötesi 0. Notanın söylenmeyen kısmı puanı orantılı düşürür.
     */
    private fun notaPuani(merkez: Double?, sesli: Int, pencere: Int, s: ScoringSettings): Double {
        if (merkez == null) return 0.0
        val m = abs(merkez)
        val perde = when {
            m <= s.toleranceCents -> 1.0
            s.sertSinir -> (1.0 - (m - s.toleranceCents) / s.toleranceCents).coerceAtLeast(0.0)
            m >= s.hataCent - ESIK_PAYI -> 0.0
            else -> 1.0 - 0.5 * (m - s.toleranceCents) / (s.hataCent - s.toleranceCents)
        }
        val ses = minOf(1.0, sesli / maxOf(1.0, s.minVoiced * pencere))
        return perde * ses
    }

    /** [key]'den büyük ya da eşit ilk elemanın sırası (sıralı dizi). */
    private fun lowerBound(a: DoubleArray, key: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (a[mid] < key) lo = mid + 1 else hi = mid }
        return lo
    }

    private fun samplesBetween(samples: List<PitchSample>, from: Double, to: Double): List<PitchSample> {
        if (to <= from) return emptyList()
        var lo = 0; var hi = samples.size
        while (lo < hi) { val mid = (lo + hi) ushr 1; if (samples[mid].timeSec < from) lo = mid + 1 else hi = mid }
        val out = ArrayList<PitchSample>()
        var i = lo
        while (i < samples.size && samples[i].timeSec < to) { out += samples[i]; i++ }
        return out
    }

    /** Kullanıcıya gösterilecek kısa yorum. */
    fun tendencyText(cents: Double?): String? = when {
        cents == null -> null
        cents <= -12 -> "Genelde ${(-cents).toInt()} cent pes kalıyorsun. Notaya biraz yukarıdan yaklaş."
        cents >= 12 -> "Genelde ${cents.toInt()} cent tiz kalıyorsun. Sesi biraz gevşet."
        else -> "Perden dengede; ne pes ne tiz."
    }
}
