package com.notauyumu.core.omr

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Pitch
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine

/**
 * homr sembollerinden eser oluşturur. Sistemler alt alta dizilir; bir sistemdeki
 * j. porte j. partiye aittir. Ölçüler barlardan çıkarılır ve aynı sistemdeki
 * porteler ölçü ölçü hizalanır.
 */
object OmrScoreBuilder {
    const val DEFAULT_BPM = 90.0
    const val SOURCE_LABEL = "PDF / fotoğraftan okundu"

    /** [bas]/[son]: homr bu notada bağ eğrisi başlatıyor / bitiriyor (G5 T10). */
    private data class Ev(val startQ: Double, val durQ: Double, val midi: Int, val bas: Boolean = false, val son: Boolean = false, val soz: String? = null)
    /** [tekrarBas]/[tekrarSon]: ölçü ‖: ile başlar / :‖ ile biter; [dolap]: dolap numarası (0: dolap değil). Görev 3 A. */
    private class StaffMeasure(val events: MutableList<Ev> = ArrayList(), var lengthQ: Double = 0.0, var empty: Int = 0,
                               var tekrarBas: Boolean = false, var tekrarSon: Boolean = false, var dolap: Int = 0)
    private class ParsedStaff(val measures: List<StaffMeasure>, val compound: Boolean)

    private val durRe = Regex("^(\\d+)(G?)(\\.{0,2})$")

    /** "4." -> 1.5 çeyrek; "0" -> brevis; "G" (süs notası) -> null. */
    fun durationQ(token: String): Double? {
        val m = durRe.find(token) ?: return null
        if (m.groupValues[2] == "G") return null
        val d = m.groupValues[1].toInt()
        var q = if (d == 0) 8.0 else 4.0 / d
        q *= when (m.groupValues[3]) { "." -> 1.5; ".." -> 1.75; else -> 1.0 }
        return q
    }

    /** "C#4" değil: homr perdeyi "C4", değişikliği ayrı ("#", "b", "##", "bb", "N", "_") verir. */
    fun midi(pitch: String, lift: String): Int? {
        if (pitch.length < 2 || pitch[0] !in "ABCDEFG") return null
        val octave = pitch.substring(1).toIntOrNull() ?: return null
        val alter = when (lift) { "#" -> 1; "##" -> 2; "b" -> -1; "bb" -> -2; else -> 0 }
        return Pitch.fromStep(pitch[0].toString(), alter, octave)
    }

    /** [soz]: (porte ölçü sırası, ölçüdeki başlangıç sırası) → hece (G5 T11, [SozOkuyucu.esle]). */
    private fun parseStaff(symbols: List<OmrSymbol>, soz: Map<Pair<Int, Int>, String>? = null): ParsedStaff {
        val measures = ArrayList<StaffMeasure>()
        var sira = 0
        var cur = StaffMeasure()
        var cursor = 0.0
        var lastStart = 0.0
        var chordNext = false
        var clefOct = 0
        var shiftOct = 0
        var compound = false
        // Dolaplar: homr numara vermez; ardışık dolaplar 1, 2, … sayılır, dolapsız bir ölçüden sonra sayaç sıfırlanır
        var dolapNo = 0; var dolapta = false; var dolapBitiyor = false
        fun close() {
            if (cur.events.isNotEmpty() || cursor > 0 || cur.empty > 0) {
                cur.lengthQ = cursor
                if (dolapta) cur.dolap = dolapNo else if (cur.dolap == 0) dolapNo = 0
                measures += cur
                if (dolapBitiyor) { dolapta = false; dolapBitiyor = false }
            } else if (cur.tekrarBas) {
                // Boş "ölçü" yalnız işaret taşıyorsa bir sonrakine aktar
                cur = StaffMeasure(tekrarBas = true); cursor = 0.0; chordNext = false; sira = 0; return
            }
            cur = StaffMeasure(); cursor = 0.0; chordNext = false; sira = 0
        }
        for (s in symbols) {
            // Tek porte okunurken homr'un yalnızca üst/konumsuz sembolleri kullanılır (homr ile aynı)
            if (s.position == "lower" || s.position == "lower2") continue
            val r = s.rhythm
            when {
                r == "chord" -> chordNext = true
                r == "repeatStart" -> { close(); cur.tekrarBas = true }
                r == "repeatEnd" -> { cur.tekrarSon = true; close() }
                r == "repeatEndStart" -> { cur.tekrarSon = true; close(); cur.tekrarBas = true }
                r == "voltaStart" -> { dolapNo++; dolapta = true; dolapBitiyor = false }
                r == "voltaStop" || r == "voltaDiscontinue" -> dolapBitiyor = true
                r == "barline" || r == "doublebarline" || r == "bolddoublebarline" || r.startsWith("repeat") -> close()
                r.startsWith("clef_") -> clefOct = when { r.endsWith("_8vb") -> -1; r.endsWith("_8va") -> 1; else -> 0 }
                r == "octaveShift_8va" -> shiftOct = 1
                r == "octaveShift_8vb" -> shiftOct = -1
                r == "octaveShiftStop" -> shiftOct = 0
                r.startsWith("timeSignature/") -> compound = r.substringAfter("/") == "8"
                r.startsWith("rest_") && r.endsWith("m") -> { cur.empty += r.removePrefix("rest_").removeSuffix("m").toIntOrNull() ?: 1 }
                r.startsWith("rest_") -> { durationQ(r.removePrefix("rest_"))?.let { cursor += it }; chordNext = false }
                r.startsWith("note_") -> {
                    val q = durationQ(r.removePrefix("note_"))
                    val m = midi(s.pitch, s.lift)
                    if (q == null || m == null) { chordNext = false; continue }
                    val start = if (chordNext) lastStart else cursor
                    if (!chordNext) { lastStart = cursor; cursor += q } else cursor = maxOf(cursor, start + q)
                    val hece = if (!chordNext) soz?.get(measures.size to sira++) else null
                    cur.events += Ev(start, q, m + 12 * (clefOct + shiftOct), s.slurStart, s.slurStop, hece)
                    chordNext = false
                }
            }
        }
        close()
        return ParsedStaff(measures, compound)
    }

    /**
     * [systems]: her sistem için yukarıdan aşağı porte sembolleri.
     * Bir parti çoğunlukla iki sesli akorlardan oluşuyorsa (ör. tek portede S+A) üst/alt
     * ses olarak ikiye ayrılır.
     */
    // ------------------------------------------------------------ anahtar ve parti eşleme

    private const val STEPS = "CDEFGAB"

    /** Anahtarın alt çizgisindeki notanın diyatonik sırası (oktav·7 + basamak). */
    private fun bottomLine(clef: String): Int? = when (clef.removeSuffix("_8vb").removeSuffix("_8va")) {
        "clef_G2" -> 4 * 7 + 2   // Mi4
        "clef_F4" -> 2 * 7 + 4   // Sol2
        "clef_C3" -> 3 * 7 + 3   // Fa3
        "clef_C4" -> 2 * 7 + 1 + 7 // Re3
        "clef_C1" -> 3 * 7 + 0 + 7 // Do4
        else -> null
    }

    private fun clefOf(staff: List<OmrSymbol>): String? = staff.firstOrNull { it.rhythm.startsWith("clef_") }?.rhythm

    private fun medianPitch(staff: List<OmrSymbol>): Double? {
        val clefOct = clefOf(staff)?.let { if (it.endsWith("_8vb")) -12 else if (it.endsWith("_8va")) 12 else 0 } ?: 0
        val ps = staff.filter { it.rhythm.startsWith("note_") && it.position != "lower" && it.position != "lower2" }.mapNotNull { midi(it.pitch, it.lift) }.sorted()
        return if (ps.isEmpty()) null else ps[ps.size / 2].toDouble() + clefOct
    }

    /**
     * Fotoğraflarda model anahtarı ara sıra yanlış okur (ör. sol anahtarını fa anahtarı sanır); o porte
     * perdeleri bütünüyle kayar ve parti başka bir sesin notalarına benzer. Partinin diğer sistemlerdeki
     * çoğunluk anahtarı esas alınır, notalar porte üzerindeki yerleri korunarak yeniden adlandırılır;
     * değişiklik işaretleri partinin doğru okunmuş portelerindeki donanımdan tahmin edilir.
     */
    private fun withClef(staff: List<OmrSymbol>, expected: String, key: Map<Char, String>): List<OmrSymbol> {
        val read = clefOf(staff) ?: return staff
        if (read == expected) return staff
        val from = bottomLine(read) ?: return staff
        val to = bottomLine(expected) ?: return staff
        val shift = to - from
        return staff.map { s ->
            when {
                s.rhythm.startsWith("clef_") -> s.copy(rhythm = expected)
                s.rhythm.startsWith("note_") && s.pitch.length >= 2 && s.pitch[0] in STEPS -> {
                    val oct = s.pitch.substring(1).toIntOrNull() ?: return@map s
                    val dia = oct * 7 + STEPS.indexOf(s.pitch[0]) + shift
                    val step = STEPS[Math.floorMod(dia, 7)]
                    val lift = if (s.lift == "N") "N" else key[step] ?: "_"
                    s.copy(pitch = "$step${Math.floorDiv(dia, 7)}", lift = lift)
                }
                else -> s
            }
        }
    }

    /** Partinin (doğru anahtarla okunmuş portelerinden) basamak başına en sık değişiklik işareti. */
    private fun keyOf(staves: List<List<OmrSymbol>>): Map<Char, String> {
        val counts = HashMap<Char, HashMap<String, Int>>()
        for (st in staves) for (s in st) if (s.rhythm.startsWith("note_") && s.pitch.isNotEmpty() && s.pitch[0] in STEPS) {
            val l = if (s.lift == "#" || s.lift == "b") s.lift else "_"
            counts.getOrPut(s.pitch[0]) { HashMap() }.merge(l, 1, Int::plus)
        }
        return counts.mapValues { (_, m) -> m.maxBy { it.value }.key }
    }

    private fun splitMerged(f: List<StaffMeasure>, ref: List<StaffMeasure>): List<StaffMeasure> {
        val out = ArrayList<StaffMeasure>()
        var j = 0
        for (m in f) {
            val a = ref.getOrNull(j)?.lengthQ ?: 0.0
            val b = ref.getOrNull(j + 1)?.lengthQ ?: 0.0
            if (a > 0 && b > 0 && kotlin.math.abs(m.lengthQ - a) > 0.25 && kotlin.math.abs(m.lengthQ - (a + b)) <= 0.25) {
                val first = StaffMeasure(m.events.filter { it.startQ < a - 1e-6 }.map { it.copy(durQ = minOf(it.durQ, a - it.startQ)) }.toMutableList(), a)
                val second = StaffMeasure(m.events.filter { it.startQ >= a - 1e-6 }.map { it.copy(startQ = it.startQ - a) }.toMutableList(), m.lengthQ - a)
                out += first; out += second; j += 2
            } else { out += m; j += 1 }
        }
        return out
    }

    /** Porteyi rol kararı için özetleyen bilgiler. */
    private class StaffInfo(val symbols: List<OmrSymbol>, val layout: StaffLayout?) {
        val clef: String? = clefOf(symbols)
        val median: Double? = medianPitch(symbols)
        val notes: Int = symbols.count { it.rhythm.startsWith("note_") && it.position != "lower" && it.position != "lower2" }
        /** Nota başlangıçlarının akorlu olanlarının payı. */
        val chordShare: Double = run {
            var onsets = 0; var chords = 0; var prevChord = false
            for (x in symbols) {
                if (x.rhythm == "chord") { if (!prevChord) chords++; prevChord = true }
                else if (x.rhythm.startsWith("note_")) { onsets++; prevChord = false }
            }
            if (onsets == 0) 0.0 else (chords.toDouble() / onsets).coerceAtMost(1.0)
        }
        val treble get() = clef?.startsWith("clef_G2") == true
        val bass get() = clef?.startsWith("clef_F4") == true
    }

    private const val CONN = 0.15

    /**
     * Sistemin altındaki piyano portelerinin sayısı (0, 2 ya da 4). Piyano ikilisi: sistemin altında, kendi
     * içinde ölçü çizgileriyle bağlı ama üstündeki porteye bağlı olmayan iki porte; ya da düzen bilgisi yoksa
     * sol + fa anahtarlı, akorlu alt ikili. Bütün sistem ölçü çizgileriyle tek parça bağlıysa a cappella koro baskısıdır.
     */
    private fun pianoStaves(sys: List<StaffInfo>): Int {
        val n = sys.size
        if (n < 3) return 0
        fun conn(i: Int) = sys[i].layout?.connectedBelow ?: 0.0
        fun pairAt(i: Int): Boolean {
            if (i < 1) return false
            val a = sys[i]; val b = sys[i + 1]
            val joined = conn(i) >= CONN && conn(i - 1) < CONN
            val looks = (a.treble || a.bass) && b.bass && maxOf(a.chordShare, b.chordShare) >= 0.3
            // Tek parça bağlı sistemde (a cappella) alt ikili yalnız çok akorluysa piyanodur
            val wholeJoined = (0 until n - 1).all { conn(it) >= CONN }
            return if (wholeJoined) looks && maxOf(a.chordShare, b.chordShare) >= 0.5 && a.layout != null && b.layout != null && minOf(a.chordShare, b.chordShare) >= 0.2
            else joined || looks
        }
        if (!pairAt(n - 2)) return 0
        // Dört elle piyano: üstünde ikinci, kendi başına bağlı bir ikili
        if (n >= 6 && conn(n - 4) >= CONN && conn(n - 5) < CONN && conn(n - 3) < CONN) return 4
        return 2
    }

    /**
     * Ses portelerini sistemler boyunca partilere eşler. En sık görülen ses portesi sayısındaki sistemler ana
     * partileri tanımlar (perde aralığı, anahtar, akor yoğunluğu). Diğer sistemlerde porteler sıraları korunarak
     * en çok benzeyen ana partilere verilir (dinamik programlama): daha az porteli sistemlerde (boş porteleri
     * gizlenmiş) bazı partiler yoktur; daha çok porteli sistemlerde artan porteler (sonradan eklenen solo, küçük
     * grup) "ek parti" olur ve ana partilerin arasındaki yerlerine göre adlandırılır.
     * Dönen: (toplam parti sayısı, sistem başına porte → parti, ek parti mi).
     */
    private fun mapVoices(vocal: List<List<StaffInfo>>): Triple<Int, List<List<Int>>, List<Boolean>> {
        val counts = vocal.map { it.size }.filter { it > 0 }
        if (counts.isEmpty()) return Triple(0, vocal.map { emptyList() }, emptyList())
        // En sık sayı; eşitlikte büyük olan (ör. eşit sayıda 2'li ve 3'lü sistem varsa 3)
        val m = counts.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key }).first().key
        val full = vocal.filter { it.size == m }
        fun med(xs: List<Double>) = xs.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
        fun base(c: String?) = c?.removeSuffix("_8vb")?.removeSuffix("_8va")
        val pClef = List(m) { p -> full.mapNotNull { base(it[p].clef) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key }
        val pMed = List(m) { p -> med(full.mapNotNull { it[p].median }) }
        val pChord = List(m) { p -> full.map { it[p].chordShare }.average() }
        fun cost(p: Int, st: StaffInfo): Double {
            var c = 0.0
            val cl = base(st.clef)
            if (pClef[p] != null && cl != null && pClef[p] != cl) c += 10.0
            val a = st.median; val b = pMed[p]
            if (a != null && b != null) c += kotlin.math.abs(a - b) / 6.0
            if (st.notes > 0) c += 1.5 * kotlin.math.abs(st.chordShare - pChord[p])
            return c
        }
        /**
         * Porte i → ana parti (ya da ek porte; -1-j: j. ana partiden önce). Sıra korunur. Ek porte pahalıdır;
         * ancak önceki sistemde aynı aralıkta ek porte varsa (solo porte sürüyor) ucuzdur: süreklilik.
         */
        fun align(sys: List<StaffInfo>, prevGaps: Set<Int>): IntArray {
            val n = sys.size
            val inf = Double.MAX_VALUE / 4
            fun extraCost(gap: Int) = if (gap in prevGaps) 1.0 else 4.0
            val skipCost = 0.5
            val d = Array(n + 1) { DoubleArray(m + 1) { inf } }
            val back = Array(n + 1) { IntArray(m + 1) }
            d[0][0] = 0.0
            for (i in 0..n) for (j in 0..m) {
                if (i == 0 && j == 0) continue
                var best = inf; var how = -1
                if (i > 0 && j > 0 && d[i - 1][j - 1] < inf) { val c = d[i - 1][j - 1] + cost(j - 1, sys[i - 1]); if (c < best) { best = c; how = 1 } }
                if (j > 0 && d[i][j - 1] < inf) { val c = d[i][j - 1] + skipCost; if (c < best) { best = c; how = 2 } }  // parti bu sistemde yok
                if (i > 0 && d[i - 1][j] < inf) { val c = d[i - 1][j] + extraCost(j); if (c < best) { best = c; how = 3 } } // ek porte
                d[i][j] = best; back[i][j] = how
            }
            val out = IntArray(n) { -1 }
            var i = n; var j = m
            while (i > 0 || j > 0) when (back[i][j]) {
                1 -> { out[i - 1] = j - 1; i--; j-- }
                2 -> j--
                else -> { out[i - 1] = -1 - j; i-- } // ek porte: j ana partiden sonra gelir (-1-j ile kodlanır)
            }
            return out
        }
        val raw = ArrayList<IntArray>()
        var prevGaps = emptySet<Int>()
        for (sys in vocal) {
            val r = if (sys.size == m) IntArray(m) { k -> k } else if (sys.isEmpty()) IntArray(0) else align(sys, prevGaps)
            raw += r
            if (sys.isNotEmpty()) prevGaps = r.filter { it < 0 }.map { -1 - it }.toSet()
        }
        if (System.getenv("OMR_DEBUG") != null) {
            println("mapVoices m=$m pClef=$pClef pMed=$pMed pChord=${pChord.map { "%.2f".format(it) }}")
            vocal.forEachIndexed { si, sys -> println("  s$si ${sys.map { "${it.clef}/${it.median}/${"%.2f".format(it.chordShare)}/${it.notes}" }} -> ${raw[si].toList()}") }
        }
        // Ek porteler: aynı aralıktaki (j) ve aynı sıradaki ek porteler aynı ek partidir
        val extraSlots = sortedSetOf<Pair<Int, Int>>(compareBy({ it.first }, { it.second }))
        val keyed = raw.map { arr ->
            var lastGap = Int.MIN_VALUE; var nth = 0
            arr.map { v -> if (v >= 0) { lastGap = Int.MIN_VALUE; v to -1 } else { val gap = -1 - v; nth = if (gap == lastGap) nth + 1 else 0; lastGap = gap; extraSlots += gap to nth; -1 to (gap * 100 + nth) } }
        }
        // Son sıra: her j aralığındaki ek partiler, j. ana partiden önce
        val order = ArrayList<Pair<Boolean, Int>>() // (ek mi, ana parti no ya da aralık kodu)
        for (j in 0..m) {
            extraSlots.filter { it.first == j }.forEach { order += true to (it.first * 100 + it.second) }
            if (j < m) order += false to j
        }
        val index = order.withIndex().associate { (i, v) -> v to i }
        val maps = keyed.map { list -> list.map { (core, code) -> if (core >= 0) index.getValue(false to core) else index.getValue(true to code) } }
        return Triple(order.size, maps, order.map { it.first })
    }

    /** [sistemOlculeri]: verilirse her sistemin ölçü sayısı (sırayla) eklenir; form işaretlerini ölçüye çevirmek için.
     * [sozler]: sistem ve porte başına hece eşlemesi (G5 T11, deneysel; [SozOkuyucu]).
     * [baglariBirlestir]: false ise bağlı notalar ayrı kalır (yalnız nota başı sayan OMR doğruluk ölçümü için, G5 T10). */
    fun build(title: String, systems: List<List<List<OmrSymbol>>>, bpm: Double = DEFAULT_BPM, layouts: List<List<StaffLayout>>? = null, sistemOlculeri: MutableList<Int>? = null, baglariBirlestir: Boolean = true,
              sozler: List<List<Map<Pair<Int, Int>, String>>>? = null): Score {
        val secPerQ = 60.0 / bpm
        val infos = systems.mapIndexed { si, sys -> sys.mapIndexed { k, st -> StaffInfo(st, layouts?.getOrNull(si)?.getOrNull(k)) } }
        // 1) Piyano porteleri. Yalnız iki porteli sistemler (giriş, ara bölüm) başka sistemlerde piyano
        //    bulunduysa ve anahtarlar/akorlar piyanoya benziyorsa piyanodur.
        val pianoCounts = infos.map { pianoStaves(it) }.toMutableList()
        val pianoPiece = pianoCounts.any { it > 0 }
        infos.forEachIndexed { si, sys ->
            if (pianoCounts[si] == 0 && pianoPiece && sys.size in 1..2 && infos.any { it.size >= 3 }) {
                val pianoLike = sys.size == 2 && (sys[0].treble || sys[0].bass) && sys[1].bass &&
                    (maxOf(sys[0].chordShare, sys[1].chordShare) >= 0.2 || (sys[0].layout?.connectedBelow ?: 0.0) >= CONN)
                if (pianoLike) pianoCounts[si] = 2
            }
        }
        val pianoParts = pianoCounts.maxOrNull() ?: 0
        // 2) Ses porteleri → partiler
        val vocal = infos.mapIndexed { si, sys -> sys.subList(0, sys.size - pianoCounts[si]) }
        val (vocalCount, vocalMaps, extraParts) = mapVoices(vocal)
        // Kayıp anahtar düzeltmesi: partinin çoğunluk anahtarına göre (yalnız tam sistemlerde)
        // Partinin bütün sistemlerdeki portelerinden çoğunluk anahtarı ve donanım
        val staffOf = List(vocalCount) { p -> vocal.indices.flatMap { si -> vocal[si].indices.filter { vocalMaps[si][it] == p }.map { vocal[si][it] } } }
        val clefs = List(vocalCount) { p ->
            val c = staffOf[p].mapNotNull { it.clef }.groupingBy { it }.eachCount()
            c.maxByOrNull { it.value }?.takeIf { it.value >= 0.6 * c.values.sum() }?.key
        }
        val keys = List(vocalCount) { p -> keyOf(staffOf[p].map { it.symbols }.filter { clefOf(it) == clefs[p] }) }
        val partCount = vocalCount + pianoParts
        val assigned: List<List<Pair<Int, List<OmrSymbol>>>> = infos.mapIndexed { si, sys ->
            val v = vocal[si]
            val vm = vocalMaps[si]
            val pianoHere = pianoCounts[si]
            sys.indices.map { k ->
                if (k < v.size) {
                    val p = vm[k]
                    val exp = clefs.getOrNull(p)
                    p to (if (exp != null && staffOf[p].size >= 3) withClef(sys[k].symbols, exp, keys[p]) else sys[k].symbols)
                } else {
                    // Piyano alttan sayılır: en alttaki sol el. Dört elle eserde yalnız bir ikili varsa II sayılır.
                    val fromBottom = sys.size - 1 - k
                    (vocalCount + pianoParts - 1 - fromBottom) to sys[k].symbols
                }
            }
        }
        val partEvents = List(partCount) { ArrayList<Pair<Double, Ev>>() } // (mutlak çeyrek başlangıç, olay)
        val measures = ArrayList<Measure>()
        val formBas = HashSet<Int>(); val formSon = HashSet<Int>(); val formDolap = HashMap<Int, Int>()
        var globalQ = 0.0
        var compoundAny = false
        for ((si, system) in assigned.withIndex()) {
            val parsed = system.mapIndexed { k, st -> parseStaff(st.second, sozler?.getOrNull(si)?.getOrNull(k)) }
            compoundAny = compoundAny || parsed.any { it.compound }
            val count = parsed.maxOfOrNull { p -> p.measures.sumOf { maxOf(1, it.empty) } } ?: 0
            // Çok ölçülü susları açarak her portenin ölçü listesini düzleştir
            val flat0 = parsed.map { p -> p.measures.flatMap { m -> if (m.empty > 0 && m.events.isEmpty()) List(m.empty) { StaffMeasure() } else listOf(m) } }
            // Bir portede ölçü çizgisi kaçırıldıysa (fotoğraf/tarama) iki ölçü tek ölçü gibi okunur ve o
            // portenin sonraki bütün ölçüleri kayar: en çok ölçülü porteye göre birleşik ölçüler bölünür.
            val ref = flat0.maxBy { it.size }
            val flat1 = flat0.map { f -> if (f.size >= ref.size) f else splitMerged(f, ref) }
            // Sistemin ortasından başlayan porte (sonradan eklenen solo/ossia): ölçüleri sağdan hizalanır
            val flat = flat1.mapIndexed { k, f ->
                val late = (infos[si][k].layout?.startUnits ?: 0.0) >= 4.0
                if (late && f.size < count) List(count - f.size) { StaffMeasure() } + f else f
            }
            sistemOlculeri?.add(count)
            val lengths = olcuUzunluklari(flat, count)
            val fallback = lengths.filter { it > 0 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 4.0
            for (j in 0 until count) {
                val len = if (lengths[j] > 0) lengths[j] else fallback
                val beatQ = if (compoundAny && (len / 1.5) % 1.0 == 0.0) 1.5 else 1.0
                val beats = generateSequence(0.0) { it + beatQ }.takeWhile { it < len - 1e-6 }.map { (globalQ + it) * secPerQ }.toList()
                measures += Measure(measures.size + 1, "${measures.size + 1}", globalQ * secPerQ, (globalQ + len) * secPerQ, beats, len)
                // Form işaretleri: portelerin en az üçte biri (en az biri) görmüşse kabul
                val olcu = flat.mapNotNull { it.getOrNull(j) }
                val esik = maxOf(1, (olcu.size + 2) / 3)
                if (olcu.count { it.tekrarBas } >= esik) formBas += measures.size
                if (olcu.count { it.tekrarSon } >= esik) formSon += measures.size
                olcu.filter { it.dolap > 0 }.takeIf { it.size >= esik }?.let { d -> formDolap[measures.size] = d.groupingBy { it.dolap }.eachCount().maxBy { it.value }.key }
                flat.forEachIndexed { staffIdx, f ->
                    val pi = system[staffIdx].first
                    if (pi !in 0 until partCount) return@forEachIndexed
                    val sm = f.getOrNull(j) ?: return@forEachIndexed
                    // Ölçüden taşan porte (ritim yanlış okunmuş): olaylar ölçüye orantılı sığdırılır, sonraki ölçüye taşmaz
                    val k = if (sm.lengthQ > len + 1e-6) len / sm.lengthQ else 1.0
                    sm.events.forEach { e -> partEvents[pi] += (globalQ + e.startQ * k) to (if (k == 1.0) e else e.copy(startQ = e.startQ * k, durQ = e.durQ * k)) }
                }
                globalQ += len
            }
        }

        // Sekizlik sol anahtarı (tenor) modelce her zaman tanınmaz: koro düzeninde alttaki parti
        // üsttekinden belirgin biçimde yüksek çıkıyorsa yazılı perdesi bir oktav yukarıdadır.
        for (pi in 1 until vocalCount) {
            val above = partEvents[pi - 1].map { it.second.midi }.sorted()
            val here = partEvents[pi].map { it.second.midi }.sorted()
            if (above.isEmpty() || here.isEmpty()) continue
            val ma = above[above.size / 2]; val mh = here[here.size / 2]
            if (mh > ma + 2 && mh - 12 <= ma) {
                partEvents[pi].replaceAll { (q, e) -> q to e.copy(midi = e.midi - 12) }
            }
        }

        val piano = pianoParts > 0
        val extra = extraParts
        var group = 0
        val lines = ArrayList<VoiceLine>()
        val pianoLines = ArrayList<VoiceLine>()
        fun measureOf(q: Double) = measures.indexOfLast { it.startSec <= q * secPerQ + 1e-6 }.coerceAtLeast(0) + 1
        partEvents.forEachIndexed { pi, evs ->
            if (evs.isEmpty()) return@forEachIndexed
            val groups = evs.groupBy { it.first }.toSortedMap()
            val chordShare = groups.values.count { it.size >= 2 }.toDouble() / groups.size
            val partName = if (extra.getOrElse(pi) { false }) "Solo, ${pi + 1}. porte" else "${pi + 1}. porte"
            fun not(q: Double, e: Ev, grp: Int) = Note(e.midi, q * secPerQ, e.durQ * secPerQ, measureOf(q), e.soz, grp) to e
            if (pi >= vocalCount) {
                val notes = ArrayList<Pair<Note, Ev>>()
                for ((q, g) in groups) { group++; g.forEach { (_, e) -> notes += not(q, e, group) } }
                val k = pi - vocalCount
                val hand = if ((pianoParts - 1 - k) % 2 == 1) "sağ el" else "sol el"
                val name = if (pianoParts > 2) "Piyano ${if (k < 2) "I" else "II"}, $hand" else "Piyano, $hand"
                pianoLines += VoiceLine("omr-piano-$pi", name, "Piyano", bagla(notes, baglariBirlestir))
                return@forEachIndexed
            }
            if (chordShare >= 0.3) {
                val upper = ArrayList<Pair<Note, Ev>>(); val lower = ArrayList<Pair<Note, Ev>>()
                for ((q, g) in groups) {
                    var hi = g.maxBy { it.second.midi }.second; var lo = g.minBy { it.second.midi }.second
                    // v4.3 S4 (DENEYSEL): başlangıcın hecesi iki sese de (homr hece alan notayı akorda rastgele sırada verir)
                    if (SozOkuyucu.kapaliIkiSes) g.firstNotNullOfOrNull { it.second.soz }?.let { h -> hi = hi.copy(soz = h); lo = lo.copy(soz = h) }
                    upper += not(q, hi, ++group)
                    lower += not(q, lo, ++group)
                }
                lines += VoiceLine("omr-$pi-u", "$partName, üst ses", partName, bagla(upper, baglariBirlestir))
                lines += VoiceLine("omr-$pi-l", "$partName, alt ses", partName, bagla(lower, baglariBirlestir))
            } else {
                val notes = ArrayList<Pair<Note, Ev>>()
                for ((q, g) in groups) { group++; g.forEach { (_, e) -> notes += not(q, e, group) } }
                lines += VoiceLine("omr-$pi", partName, partName, bagla(notes, baglariBirlestir))
            }
        }
        val core = lines.filter { !it.partName.startsWith("Solo") }
        val named = choirNames(core).iterator()
        val form = com.notauyumu.core.Form(formBas, formSon, formDolap).takeIf { !it.bos }
        return Score(title, SOURCE_LABEL, lines.map { if (it.partName.startsWith("Solo")) it else named.next() } + pianoLines, measures, bpm, form = form)
    }

    /** Legato eğrisi en çok bu kadar nota sürer; daha uzunu OMR'nin bitişi kaçırması sayılır (G5 T10). */
    const val LEGATO_EN_UZUN = 16

    private class Kayit(val note: Note, var dur: Double, var bas: Boolean, var son: Boolean, var kok: Kayit? = null) {
        val end get() = note.startSec + dur
        fun kok(): Kayit = kok?.kok() ?: this
    }

    /**
     * Hattın notalarına homr'un bağ eğrilerini uygular (G5 T10). homr bağı (tie) ve legato bağını tek sınıf olarak verir;
     * homr'un kendi MusicXML üreticisi gibi (0.7.1 `convert_ties`): eğri bir notadan hattaki bir sonraki olaydaki aynı
     * perdeli notaya gidiyorsa ve ikisi bitişikse bağdır. [birlestir] açıkken bağlı notalar MusicXML okuyucusundaki gibi
     * tek uzun notaya birleşir (ölçü çizgisini ve sistem sonunu aşan bağlar dâhil). Kalan eğriler başlangıç/bitiş
     * eşlenerek legato bayrağına çevrilir ([Note.legato]).
     */
    private fun bagla(notes: List<Pair<Note, Ev>>, birlestir: Boolean): List<Note> {
        val olaylar = ArrayList<MutableList<Kayit>>()
        var sonGrup = Int.MIN_VALUE
        for ((n, e) in notes) {
            if (n.chordGroup != sonGrup) { olaylar += ArrayList<Kayit>(); sonGrup = n.chordGroup }
            olaylar.last() += Kayit(n, n.durationSec, e.bas, e.son)
        }
        for (gi in 0 until olaylar.size - 1) {
            for (a in olaylar[gi]) {
                if (!a.bas) continue
                val kok = a.kok()
                val b = olaylar[gi + 1].firstOrNull { it.son && it.kok == null && it.note.midi == a.note.midi && kotlin.math.abs(it.note.startSec - kok.end) < 1e-6 } ?: continue
                // Birleştirilmeyince (ölçüm kipi) bağ, sonrakine bağlı nota olarak kalır
                if (birlestir) { a.bas = false; b.son = false; kok.dur += b.dur; b.kok = kok }
            }
        }
        // Birleşen notanın sonunda başlayan legato eğrisi birleşik notanındır
        for (k in olaylar.flatten()) if (k.kok != null && k.bas) k.kok().bas = true
        val kalan = olaylar.flatten().filter { it.kok == null }
        val legato = com.notauyumu.core.MusicXmlParser.legatoBayraklari(kalan.map { (if (it.bas) 1 else 0) to (if (it.son) 1 else 0) }, LEGATO_EN_UZUN)
        return kalan.mapIndexed { i, k -> k.note.copy(durationSec = k.dur, legato = legato[i]) }
    }

    /**
     * Sistemdeki ölçü uzunlukları (çeyrek). Eskiden portelerin en uzunuydu; bu, tek bir portenin okuma hatasını bütün
     * ölçüye yayıyordu (EK §2.2 kök neden, J'entends: 2/4 eserde 97 ölçüden 37'si 2,5–5,5 çeyrek okunmuş, kayıt bu
     * ölçüleri olağan sürede çaldığı için tempo ×1,5–1,8 "sıçrıyor" görünüyordu). İki hata kaynağı:
     *  - yalnız sus içeren porte ölçüsü: tam sus her ölçü biriminde "bütün ölçü" demektir, ama süresi 4 çeyrek okunur;
     *    bu ölçüler uzunluğa katılmaz;
     *  - nota içeren bir portenin ritmi yanlış okunmuş (16'lık → 8'lik, sus atlanmış): ölçünün notalı portelerinin en az
     *    yarısı sistemin olağan uzunluğuna (notalı porte ölçülerinde en sık uzunluk) sığıyorsa ölçü o uzunluktadır.
     * Bütün porteler olağandan uzunsa (gerçek ölçü birimi değişikliği) en uzun porte geçerlidir, eskisi gibi.
     */
    private fun olcuUzunluklari(flat: List<List<StaffMeasure>>, count: Int): DoubleArray {
        val notali = flat.map { f -> f.map { if (it.events.isEmpty()) 0.0 else it.lengthQ } }
        val tipik = notali.flatten().filter { it > 0 }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        return DoubleArray(count) { j ->
            val ls = notali.mapNotNull { it.getOrNull(j)?.takeIf { x -> x > 0 } }
            val mx = ls.maxOrNull()
            when {
                mx == null -> tipik ?: flat.maxOf { f -> f.getOrNull(j)?.lengthQ ?: 0.0 }
                tipik != null && mx > tipik + 1e-6 && ls.count { it <= tipik + 1e-6 } * 2 >= ls.size -> tipik
                else -> mx
            }
        }
    }

    /**
     * 4 ya da 5 ses hattı varsa koro düzenine göre ad verir (porte numarası korunur), ör.
     * "Soprano · 1. porte". Diğer sayılarda porte adları kalır.
     */
    fun choirNames(lines: List<VoiceLine>): List<VoiceLine> {
        val names = when (lines.size) {
            4 -> listOf("Soprano", "Alto", "Tenor", "Bas")
            5 -> listOf("Soprano", "Mezzosoprano", "Alto", "Tenor", "Bas")
            else -> return lines
        }
        return lines.mapIndexed { i, l -> l.copy(name = "${names[i]}, ${l.name}") }
    }
}
