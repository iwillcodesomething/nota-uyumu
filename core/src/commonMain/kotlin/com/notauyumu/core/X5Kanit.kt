package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * X5 aile 3 (K-061, bayrak [X5Yontem.r]): hızlı pasajda KANIT BİRLEŞİMİ. Ön-kayıt: `docs/olcumler/x5-aile-3-onkayit.md`.
 *
 * Hızlı pasaj = yazılı süresi < [Ayar.hizliSn] olan notalar ve ±[Ayar.komsu] komşuları. Pasajdaki her nota için üç
 * bağımsız, HEDEFSİZ kestirici notanın çekirdeğinden ([cekirdek]) nota düzeyi tek perde verir: SwiftF0 (ham iz, X2 sesli
 * eşiği, kapı kareleri dışarıda; medyan), YIN ([YinDetector], kör; medyan), Basic Pitch (çekirdekteki ortalama nota
 * olasılığının en büyük yarım sesi, sabit insan sesi aralığında). Karar [oy]: en az ikisi yazılı perdeye ±E içinde → doğru;
 * en az ikisi aynı yanlış perdede (birbirine ≤ E) → hatalı; değilse gri (değerlendirilemedi). Ölçülen perde hiçbir yerde
 * hedefe çekilmez (Y-1, Y-3/Y-4 farkı): yazılı perde yalnız son karşılaştırmada, puanlamanın zaten yaptığı gibi.
 *
 * Kullanım: ürün puanlamasından ([Scorer.evaluate]) sonra [kanitlar] + [uygula]; pasaj dışındaki notalar aynen kalır.
 */
object X5Kanit {
    data class Ayar(
        /** Oy eşiği E (cent). */
        val esikCent: Double = 50.0,
        /** Basic Pitch kanıt eşiği B (çekirdekteki ortalama nota olasılığı). */
        val bpEsik: Double = 0.2,
        val hizliSn: Double = 0.25,
        val komsu: Int = 1,
    )

    /** Çift yarıda seçilen ayar (ön-kayıt seçim kuralı: hiçbir ayar değ. yok ≤ %10 değildi, en düşük değ. yok E60 B0,20). */
    val VARSAYILAN = Ayar(esikCent = 60.0, bpEsik = 0.2)

    const val SWIFT_EN_AZ = 2
    const val YIN_EN_AZ = 4
    const val YIN_PENCERE = 1024
    const val YIN_ADIM = 128
    const val YIN_GUVEN = 0.75
    const val BP_MIDI_ALT = 33
    const val BP_MIDI_UST = 89

    /** Bir notanın kestirici perdeleri (MIDI, kesirli; null: kanıt yok). [bpGuc]: Basic Pitch seçilen yarım sesin ortalama olasılığı. */
    data class NotaKaniti(val swift: Double?, val yin: Double?, val bp: Double?, val bpGuc: Double = 0.0) {
        /** [bpEsik] uygulanmış üç perde (SwiftF0, YIN, Basic Pitch). */
        fun perdeler(bpEsik: Double): List<Double?> = listOf(swift, yin, bp?.takeIf { bpGuc >= bpEsik })
    }

    enum class Oy { DOGRU, HATALI, GRI }

    /** Oylama sonucu; [sapma]: kararın dayandığı ortak sapma (cent; gri için null). */
    data class Karar(val oy: Oy, val sapma: Double?)

    /** Pasaj notaları: < [Ayar.hizliSn] notalar ve ±[Ayar.komsu] komşuları (akor grupları tek nota sayılır). */
    fun pasaj(notalar: List<Note>, ayar: Ayar = VARSAYILAN): Set<Note> {
        val gr = notalar.groupBy { it.chordGroup }.values.sortedBy { g -> g.first().startSec }
        val sec = HashSet<Int>()
        for ((i, g) in gr.withIndex()) if (g.maxOf { it.durationSec } < ayar.hizliSn) for (k in i - ayar.komsu..i + ayar.komsu) if (k in gr.indices) sec += k
        return sec.flatMap { gr[it] }.toSet()
    }

    /** Notanın çekirdek bölgesi (eser zamanı): başından geçiş ([X5Yontem.gecis]) atılır. */
    fun cekirdek(n: Note): Pair<Double, Double> = (n.startSec + X5Yontem.gecis(n.durationSec)) to n.endSec

    /**
     * Oylama. [sapmalar]: kestiricilerin yazılı perdeye göre sapması (cent, akort düşülmüş; null: kanıt yok).
     */
    fun oy(sapmalar: List<Double?>, esik: Double): Karar {
        val d = sapmalar.filterNotNull()
        val ok = d.filter { abs(it) <= esik }
        if (ok.size >= 2) return Karar(Oy.DOGRU, ok.sorted()[ok.size / 2])
        val yanlis = d.filter { abs(it) > esik }
        for (i in yanlis.indices) for (j in i + 1 until yanlis.size)
            if (abs(yanlis[i] - yanlis[j]) <= esik) return Karar(Oy.HATALI, (yanlis[i] + yanlis[j]) / 2)
        return Karar(Oy.GRI, null)
    }

    /** Değerlerin medyanı; [enAz]'dan azsa null. */
    fun medyan(v: List<Double>, enAz: Int): Double? = if (v.size < enAz || v.isEmpty()) null else v.sorted()[v.size / 2]

    /** Basic Pitch nota olasılıklarından ([k]; eser zamanlı) [t0, t1) aralığının yarım sesi ve ortalama olasılığı. */
    fun bpPerde(k: OktavKarari.NotaKaniti, t0: Double, t1: Double): Pair<Double, Double>? {
        val kareler = k.zaman.indices.filter { k.zaman[it] >= t0 && k.zaman[it] < t1 }
        if (kareler.isEmpty()) return null
        var enIyi = -1; var enIyiP = -1.0
        for (m in BP_MIDI_ALT..BP_MIDI_UST) {
            val j = m - 21
            if (j < 0 || j >= (k.olasilik.firstOrNull()?.size ?: 0)) continue
            var s = 0.0
            for (f in kareler) s += k.olasilik[f][j]
            val p = s / kareler.size
            if (p > enIyiP) { enIyiP = p; enIyi = m }
        }
        return if (enIyi < 0) null else enIyi.toDouble() to enIyiP
    }

    /**
     * Pasaj notalarının kanıtları. [ses] [sr] Hz kayıt; [sw]: kaydın SwiftF0 izi (sesli eşiği ayarlanmış); [kapi]: X2 kare
     * kapısı (null: yok); [eserZamani]: örnek sırası → eser zamanı (ürün zinciriyle aynı eşleme, artan); [bp]: Basic Pitch
     * nota olasılıkları sağlayıcısı (eser zamanı aralığı; ürünün oktav kanıtıyla aynı; null: Basic Pitch yok).
     */
    fun kanitlar(
        ses: FloatArray, sr: Int, parti: VoiceLine, sw: SwiftF0Sonuc, kapi: KareKapisi?, eserZamani: (Double) -> Double,
        bp: ((Double, Double) -> OktavKarari.NotaKaniti?)?, ayar: Ayar = VARSAYILAN,
    ): Map<Note, NotaKaniti> {
        val pas = pasaj(parti.notes, ayar)
        if (pas.isEmpty() || ses.isEmpty()) return emptyMap()
        // SwiftF0 karelerinin eser zamanı
        val swE = DoubleArray(sw.size) { eserZamani(sw.zamanSn[it] * sr) }
        // Eser zamanı → kayıt örneği (eşleme artan; ikiye bölme)
        fun ornek(e: Double): Double {
            var lo = 0.0; var hi = ses.size.toDouble()
            if (eserZamani(lo) >= e) return lo
            if (eserZamani(hi) <= e) return hi
            repeat(40) { val m = (lo + hi) / 2; if (eserZamani(m) < e) lo = m else hi = m }
            return (lo + hi) / 2
        }
        // YIN analiz hızı (≥ 32 kHz ikiye seyreltilir, PitchTracker gibi)
        val seyrelt = if (sr >= 32000) 2 else 1
        val ar = sr / seyrelt
        val yin = YinDetector(ar, YIN_PENCERE)
        val cerceve = FloatArray(YIN_PENCERE)
        fun yinPerde(t0: Double, t1: Double): Double? {
            val o0 = ornek(t0); val o1 = ornek(t1)
            val v = ArrayList<Double>()
            var c = o0
            val adim = (YIN_ADIM * seyrelt).toDouble()
            while (c < o1) {
                val bas = c.toInt() - YIN_PENCERE * seyrelt / 2
                if (bas >= 0 && bas + YIN_PENCERE * seyrelt <= ses.size && (kapi == null || !kapi.yabanci(c / sr))) {
                    for (i in 0 until YIN_PENCERE) cerceve[i] = if (seyrelt == 1) ses[bas + i] else (ses[bas + 2 * i] + ses[bas + 2 * i + 1]) * 0.5f
                    val r = yin.detect(cerceve)
                    if (r.freq > 0 && r.confidence > YIN_GUVEN) v += Pitch.freqToMidi(r.freq)
                }
                c += adim
            }
            return medyan(v, YIN_EN_AZ)
        }
        // Basic Pitch: ardışık pasaj notalarının bölgesi başına bir çağrı
        val sirali = pas.sortedBy { it.startSec }
        val bolgeler = ArrayList<Pair<Double, Double>>()
        for (n in sirali) {
            val son = bolgeler.lastOrNull()
            if (son != null && n.startSec <= son.second + 0.05) bolgeler[bolgeler.size - 1] = son.first to max(son.second, n.endSec)
            else bolgeler += n.startSec to n.endSec
        }
        val bpBolge = if (bp == null) emptyList() else bolgeler.map { (a, b) -> Triple(a, b, bp(a, b)) }
        val out = HashMap<Note, NotaKaniti>()
        for (n in sirali) {
            val (t0, t1) = cekirdek(n)
            if (t1 <= t0) { out[n] = NotaKaniti(null, null, null); continue }
            val sv = ArrayList<Double>()
            for (i in 0 until sw.size) {
                val e = swE[i]
                if (e < t0 || e >= t1) continue
                if (!sw.sesli(i) || sw.hz[i] <= 0) continue
                if (kapi != null && kapi.yabanci(sw.zamanSn[i])) continue
                sv += Pitch.freqToMidi(sw.hz[i])
            }
            val b = bpBolge.firstOrNull { n.startSec >= it.first - 1e-9 && n.startSec <= it.second }?.third?.let { bpPerde(it, t0, t1) }
            out[n] = NotaKaniti(medyan(sv, SWIFT_EN_AZ), yinPerde(t0, t1), b?.first, b?.second ?: 0.0)
        }
        return out
    }

    /** Akort kayması (cent) [Scorer.evaluate] ile aynı kural: ±6 sn'de hedefe ≤ akortKabul ölçümlerin medyanı. */
    fun akort(parti: VoiceLine, ornekler: List<PitchSample>, s: ScoringSettings): (Double) -> Double {
        if (!s.adaptTuning) return { 0.0 }
        val devs = ArrayList<Pair<Double, Double>>()
        for (p in ornekler.sortedBy { it.timeSec }) {
            val m = p.midi ?: continue
            val tg = Scorer.targetsAt(parti, p.timeSec)
            if (tg.isEmpty()) continue
            val best = tg.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) }
            if (abs(best) <= s.akortKabulCent) devs += p.timeSec to best
        }
        val t = devs.map { it.first }.toDoubleArray()
        fun alt(k: Double): Int { var lo = 0; var hi = t.size; while (lo < hi) { val m = (lo + hi) ushr 1; if (t[m] < k) lo = m + 1 else hi = m }; return lo }
        val cache = HashMap<Long, Double>()
        return { x ->
            val key = (x * 2).toLong()
            cache.getOrPut(key) {
                val c = key / 2.0
                val lo = alt(c - 6.0); val hi = alt(c + 6.0)
                if (hi - lo < 15) 0.0 else {
                    val v = DoubleArray(hi - lo) { devs[lo + it].second }; v.sort()
                    v[v.size / 2].coerceIn(-s.maxTuningCents, s.maxTuningCents)
                }
            }
        }
    }

    /** Notanın (akor grubu: en yakın üye) kestirici sapmaları (cent, akort düşülmüş). */
    fun sapmalar(grup: List<Note>, k: NotaKaniti, akortCent: Double, s: ScoringSettings, bpEsik: Double): List<Double?> =
        k.perdeler(bpEsik).map { p -> p?.let { m -> grup.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) - akortCent }.minBy { abs(it) } } }

    /**
     * Ürün raporunda pasaj notalarının sonucunu oyla değiştirir; ölçü ve genel puan nota sonuçlarından yeniden toplanır.
     * [kanit]: [kanitlar]; [akortCent]: [akort].
     */
    fun uygula(rapor: PerformanceReport, olculer: List<Measure>, kanit: Map<Note, NotaKaniti>, akortCent: (Double) -> Double,
               s: ScoringSettings, ayar: Ayar = VARSAYILAN): PerformanceReport {
        if (kanit.isEmpty()) return rapor
        val gruplar = rapor.notes.map { it.note }.groupBy { it.chordGroup }
        val yeni = rapor.notes.map { r ->
            val k = kanit[r.note] ?: return@map r
            val g = gruplar[r.note.chordGroup] ?: listOf(r.note)
            val (t0, t1) = cekirdek(r.note)
            val karar = oy(sapmalar(g, k, akortCent((t0 + t1) / 2), s, ayar.bpEsik), ayar.esikCent)
            when (karar.oy) {
                Oy.DOGRU -> NoteResult(r.note, 1.0, karar.sapma, r.voicedRatio, medyanSapma = karar.sapma, neden = NedenKodu.DOGRU)
                Oy.HATALI -> NoteResult(r.note, 0.0, karar.sapma, r.voicedRatio, medyanSapma = karar.sapma,
                    neden = if (abs(karar.sapma!!) >= 1000) NedenKodu.HATA_OKTAV else NedenKodu.HATA_PERDE)
                Oy.GRI -> NoteResult(r.note, 0.0, null, r.voicedRatio, evaluated = false, neden = NedenKodu.DEG_YOK_BELIRSIZ)
            }
        }
        val degerli = yeni.filter { it.evaluated }.distinctBy { it.note.chordGroup }
        val olcu = degerli.groupBy { it.note.measureIndex }.entries.sortedBy { it.key }.map { (mi, rs) ->
            val w = rs.sumOf { it.note.durationSec }
            MeasureResult(mi, olculer.getOrNull(mi - 1)?.label ?: "$mi", if (w > 0) rs.sumOf { it.accuracy * it.note.durationSec } / w else 0.0)
        }
        val tumW = yeni.distinctBy { it.note.chordGroup }.sumOf { it.note.durationSec }
        val w = degerli.sumOf { it.note.durationSec }
        return rapor.copy(
            overall = if (w > 0) degerli.sumOf { it.accuracy * it.note.durationSec } / w else 0.0,
            notes = yeni, measures = olcu,
            evaluatedRatio = if (tumW > 0) min(1.0, w / tumW) else rapor.evaluatedRatio,
        )
    }
}
