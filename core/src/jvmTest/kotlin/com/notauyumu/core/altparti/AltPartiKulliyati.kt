package com.notauyumu.core.altparti

import kotlin.random.Random

/**
 * EK3 X3 test külliyatı: sentetik dört partili (Soprano, Alto, Tenor, Bas) MusicXML; hedef partide divisi (iki alt parti)
 * var, öbür partiler tek ses. Gerçek eser yok; her parça tohumdan üretilir. Doğru cevap (1. ve 2. alt partinin notaları)
 * üretim sırasında tutulur. Tempo 60 (çeyrek = 1 sn), bölüm 2 (sekizlik = 1 birim = 0,5 sn), 4/4 (ölçü = 8 birim).
 *
 * Yazımlar:
 * - [Yazim.AKOR]: tek seste akorlar (MuseScore'un "div." yazımı). Ortak (unison) notalar, iki notanın da susması, bir alt
 *   parti bağla tutarken öbürünün yürümesi (üst ya da alt), ortak notadan ayrılma (bağlı ortak notadan biri yürür), ölçü
 *   çizgisini aşan bağlar, akor notalarının karışık sırada yazılması. Tenor sekizlik anahtarlı (yazılı perde bir oktav tiz).
 * - [Yazim.SES]: MusicXML ses (voice) ayrımı: 1. ses 1. alt parti, 2. ses 2. alt parti; ritimleri bağımsız, sesler arada
 *   kesişir (2. ses üste çıkar; parçaların %15'inde 2. ses çoğunlukla üstte), ortak notalar iki seste de yazılı, susuşlar açık.
 * - [Yazim.TEK]: notada tek ses (yol (b)): iki alt parti aynı notaları söyler.
 */
object AltPartiKulliyati {
    enum class Yazim { AKOR, SES, TEK }

    /** Doğru cevap notası: perde (çalınan), başlangıç ve süre (birim). */
    data class N(val midi: Int, val bas: Int, var sure: Int) {
        val basSn: Double get() = bas * BIRIM_SN
        val sureSn: Double get() = sure * BIRIM_SN
    }

    class Parca(val xml: String, val aile: Char, val yazim: Yazim, val t1: List<N>, val t2: List<N>, val tohum: Int) {
        val ad: String get() = AD.getValue(aile)
    }

    const val BIRIM_SN = 0.5
    private const val OLCU = 8
    val AILELER = listOf('S', 'A', 'T', 'B')
    val AD = mapOf('S' to "Soprano", 'A' to "Alto", 'T' to "Tenor", 'B' to "Bas")
    /** Çalınan perde aralıkları. */
    val ARALIK = mapOf('S' to 62..79, 'A' to 55..72, 'T' to 50..67, 'B' to 40..60)

    /** Bir yazım olayı: aynı anda başlayan notalar (boş: sus), süre (birim), bağ başlangıç/bitiş perdeleri. */
    private class Olay(val notalar: MutableList<Int>, val sure: Int, val bagBitis: MutableSet<Int> = HashSet(), val bagBas: MutableSet<Int> = HashSet())

    fun uret(aile: Char, yazim: Yazim, tohum: Int): Parca {
        val r = Random(tohum * 7919 + AILELER.indexOf(aile) * 131 + yazim.ordinal)
        val olcu = 8 + r.nextInt(5)
        val t1 = ArrayList<N>(); val t2 = ArrayList<N>()
        val sesler: List<List<Olay>> = when (yazim) {
            Yazim.AKOR -> listOf(akorlu(r, aile, olcu, t1, t2))
            Yazim.SES -> {
                val ar = ARALIK.getValue(aile)
                val orta = (ar.first + ar.last) / 2
                // Parçaların %15'inde 2. ses çoğunlukla üstte: ses numarası (MusicXML <voice>) perde sırasından önce gelir
                val ters = r.nextInt(100) < 15
                val ust = (orta - 3)..ar.last; val alt = ar.first..(orta + 3)
                listOf(melodi(r, if (ters) alt else ust, olcu, t1), melodi(r, if (ters) ust else alt, olcu, t2))
            }
            Yazim.TEK -> listOf(melodi(r, ARALIK.getValue(aile), olcu, t1)).also { t2 += t1.map { it.copy() } }
        }
        val partiler = AILELER.map { a ->
            if (a == aile) a to sesler else a to listOf(melodi(r, ARALIK.getValue(a), olcu, ArrayList()))
        }
        return Parca(yaz(partiler, olcu), aile, yazim, t1, t2, tohum)
    }

    /** Uzun eserlerin süre kümesi: sekizlik, çeyrek (sık), nokta çeyrek, ikilik. */
    private fun sure(r: Random, kalan: Int): Int {
        val s = listOf(1, 2, 2, 2, 3, 4).filter { it <= kalan }
        return s[r.nextInt(s.size)]
    }

    private fun akorlu(r: Random, aile: Char, olcu: Int, t1: MutableList<N>, t2: MutableList<N>): List<Olay> {
        val ar = ARALIK.getValue(aile)
        val out = ArrayList<Olay>()
        var u = 0
        // Son olay ve doğru cevaptaki son notaların sırası
        var tur = "sus"; var hi = 0; var lo = 0
        fun aralik(): Int = if (aile == 'B' && r.nextInt(100) < 15) 12 else 2 + r.nextInt(8)
        fun yeniAkor(): Pair<Int, Int> {
            val a = aralik()
            val h = ar.first + a + r.nextInt(ar.last - ar.first - a + 1)
            return h to h - a
        }
        repeat(olcu) {
            var kalan = OLCU
            while (kalan > 0) {
                val d = sure(r, kalan)
                val z = r.nextInt(100)
                val onceki = out.lastOrNull()
                when {
                    z < 7 -> { out += Olay(ArrayList(), d); tur = "sus" }
                    z < 25 && tur == "akor" -> { // üst ses bağla tutar, alt ses yürür
                        var y: Int; do { y = (hi - 1 - r.nextInt(9)).coerceAtLeast(ar.first) } while (y == lo && hi - 1 > ar.first)
                        if (y == lo || y >= hi) { out += Olay(mutableListOf(hi, lo), d); t1 += N(hi, u, d); t2 += N(lo, u, d) }
                        else {
                            onceki!!.bagBas += hi
                            out += Olay(karistir(r, hi, y), d, hashSetOf(hi)); t1.last().sure += d; t2 += N(y, u, d); lo = y
                        }
                    }
                    z < 40 && tur == "akor" -> { // alt ses bağla tutar, üst ses yürür
                        var y: Int; do { y = (lo + 1 + r.nextInt(9)).coerceAtMost(ar.last) } while (y == hi && lo + 1 < ar.last)
                        if (y == hi || y <= lo) { out += Olay(mutableListOf(hi, lo), d); t1 += N(hi, u, d); t2 += N(lo, u, d) }
                        else {
                            onceki!!.bagBas += lo
                            out += Olay(karistir(r, y, lo), d, hashSetOf(lo)); t2.last().sure += d; t1 += N(y, u, d); hi = y
                        }
                    }
                    z < 55 && tur == "ortak" -> { // ortak notadan ayrılma: biri bağla tutar, öbürü yürür
                        val m = hi
                        val x = (m + (if (r.nextBoolean()) 1 else -1) * (2 + r.nextInt(6))).coerceIn(ar)
                        if (x == m) { out += Olay(mutableListOf(m), d); t1 += N(m, u, d); t2 += N(m, u, d) }
                        else {
                            onceki!!.bagBas += m
                            out += Olay(karistir(r, m, x), d, hashSetOf(m))
                            if (x > m) { t1 += N(x, u, d); t2.last().sure += d; hi = x; lo = m } else { t2 += N(x, u, d); t1.last().sure += d; hi = m; lo = x }
                            tur = "akor"
                        }
                    }
                    z < 72 -> { // ortak nota
                        val m = ar.first + r.nextInt(ar.last - ar.first + 1)
                        out += Olay(mutableListOf(m), d); t1 += N(m, u, d); t2 += N(m, u, d); tur = "ortak"; hi = m; lo = m
                    }
                    else -> {
                        val (h, l) = yeniAkor()
                        out += Olay(karistir(r, h, l), d); t1 += N(h, u, d); t2 += N(l, u, d); tur = "akor"; hi = h; lo = l
                    }
                }
                u += d; kalan -= d
            }
        }
        return out
    }

    private fun karistir(r: Random, a: Int, b: Int): MutableList<Int> = if (r.nextBoolean()) mutableListOf(a, b) else mutableListOf(b, a)

    /** Tek sesli rastgele yürüyüş: susuşlar ve aynı perdeyi bağla uzatma; doğru cevap [t]'ye. */
    private fun melodi(r: Random, ar: IntRange, olcu: Int, t: MutableList<N>): List<Olay> {
        val out = ArrayList<Olay>()
        var m = ar.first + r.nextInt(ar.last - ar.first + 1)
        var u = 0
        var oncekiSus = true
        repeat(olcu) {
            var kalan = OLCU
            while (kalan > 0) {
                val d = sure(r, kalan)
                val z = r.nextInt(100)
                when {
                    z < 8 -> { out += Olay(ArrayList(), d); oncekiSus = true }
                    z < 18 && !oncekiSus -> { out.last().bagBas += m; out += Olay(mutableListOf(m), d, hashSetOf(m)); t.last().sure += d }
                    else -> {
                        var y: Int; do { y = (m + r.nextInt(9) - 4).coerceIn(ar) } while (y == m && ar.last > ar.first)
                        m = y
                        out += Olay(mutableListOf(m), d); t += N(m, u, d); oncekiSus = false
                    }
                }
                u += d; kalan -= d
            }
        }
        return out
    }

    private val ADIM = listOf("C", "C", "D", "D", "E", "F", "F", "G", "G", "A", "A", "B")
    private val DIYEZ = listOf(0, 1, 0, 1, 0, 0, 1, 0, 1, 0, 1, 0)

    private fun tur(d: Int): String = when (d) { 1 -> "<type>eighth</type>"; 2 -> "<type>quarter</type>"; 3 -> "<type>quarter</type><dot/>"; else -> "<type>half</type>" }

    private fun yaz(partiler: List<Pair<Char, List<List<Olay>>>>, olcu: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        sb.append("""<score-partwise version="4.0"><work><work-title>Sentetik divisi</work-title></work><part-list>""")
        partiler.forEachIndexed { i, (a, _) -> sb.append("""<score-part id="P${i + 1}"><part-name>${AD[a]}</part-name></score-part>""") }
        sb.append("</part-list>\n")
        partiler.forEachIndexed { i, (a, sesler) ->
            // Tenor sekizlik sol anahtarı: yazılı perde bir oktav tiz, <transpose> ile çalınan perdeye iner
            val kayma = if (a == 'T') 12 else 0
            sb.append("""<part id="P${i + 1}">""")
            // Olayları ölçülere böl (her ses ayrı)
            val olculer = sesler.map { olculereBol(it, olcu) }
            for (mi in 0 until olcu) {
                sb.append("""<measure number="${mi + 1}">""")
                if (mi == 0) {
                    sb.append("<attributes><divisions>2</divisions><time><beats>4</beats><beat-type>4</beat-type></time>")
                    if (kayma != 0) sb.append("<transpose><diatonic>0</diatonic><chromatic>0</chromatic><octave-change>-1</octave-change></transpose>")
                    sb.append("</attributes><direction><sound tempo=\"60\"/></direction>")
                }
                olculer.forEachIndexed { vi, o ->
                    if (vi > 0) sb.append("<backup><duration>$OLCU</duration></backup>")
                    for (e in o[mi]) {
                        if (e.notalar.isEmpty()) { sb.append("<note><rest/><duration>${e.sure}</duration><voice>${vi + 1}</voice>${tur(e.sure)}</note>"); continue }
                        e.notalar.forEachIndexed { k, m ->
                            val y = m + kayma
                            sb.append("<note>")
                            if (k > 0) sb.append("<chord/>")
                            sb.append("<pitch><step>${ADIM[y % 12]}</step>")
                            if (DIYEZ[y % 12] == 1) sb.append("<alter>1</alter>")
                            sb.append("<octave>${y / 12 - 1}</octave></pitch><duration>${e.sure}</duration>")
                            if (m in e.bagBitis) sb.append("<tie type=\"stop\"/>")
                            if (m in e.bagBas) sb.append("<tie type=\"start\"/>")
                            sb.append("<voice>${vi + 1}</voice>${tur(e.sure)}")
                            if (m in e.bagBitis || m in e.bagBas) {
                                sb.append("<notations>")
                                if (m in e.bagBitis) sb.append("<tied type=\"stop\"/>")
                                if (m in e.bagBas) sb.append("<tied type=\"start\"/>")
                                sb.append("</notations>")
                            }
                            if (k == 0 && e.bagBitis.isEmpty() && (mi + e.sure) % 3 == 0) sb.append("<lyric><syllabic>single</syllabic><text>la</text></lyric>")
                            sb.append("</note>")
                        }
                    }
                }
                sb.append("</measure>\n")
            }
            sb.append("</part>\n")
        }
        sb.append("</score-partwise>\n")
        return sb.toString()
    }

    /** Olaylar ölçü sınırını aşmaz (üretici ölçü ölçü doldurur); sırayla ölçülere dağıtılır. */
    private fun olculereBol(olaylar: List<Olay>, olcu: Int): List<List<Olay>> {
        val out = List(olcu) { ArrayList<Olay>() }
        var u = 0
        for (e in olaylar) { out[u / OLCU] += e; u += e.sure }
        return out
    }
}
