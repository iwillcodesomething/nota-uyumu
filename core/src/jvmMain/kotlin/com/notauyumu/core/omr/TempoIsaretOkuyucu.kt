package com.notauyumu.core.omr

import com.notauyumu.core.Score
import com.notauyumu.core.TempoIsaretleri
import com.notauyumu.core.TempoMap
import kotlin.math.max
import kotlin.math.min

/**
 * GOREV-7 §7.1 (v4.3, DENEYSEL): görüntüden tempo işareti. Her sistemin üst portesinin üstündeki bant (FormIsaretBulucu
 * ile aynı) isteğe bağlı bir yazı okuyucuyla ([FormIsaretBulucu.MetinOkuyucu]) okunur:
 * - sayılı: "= N" (N 30–250); önündeki nota simgesi yazı okuyucuda harfe döner (J, d, ♩), vuruş birimi çeyrek sayılır,
 * - sözlü: [TempoIsaretleri] sözlüğündeki terimler (Andante, Allegro, Ağır…),
 * - rit./rall./ritenuto ve a tempo.
 * Konum ölçüye [FormIsaretBulucu.olcuSinirlari] ile çevrilir. [rakam] verilirse (T2) "=" işaretinin sağındaki
 * rakamlar ayrıca yalnız rakam kipinde okunur. Okunan işaretler [uygula] ile eserin tempo haritasına işlenir.
 * Uygulamada yazı okuma yok (K-019); bu sınıf yalnız okuyucu verildiğinde çalışır.
 */
object TempoIsaretOkuyucu {
    enum class Tur { SAYILI, SOZLU, YAVASLAMA, DONUS }

    /** [olcu]: eserdeki ölçü sırası (1 tabanlı). [bpm]: çeyrek nota temposu (sayılı ve sözlü). */
    data class Isaret(val tur: Tur, val olcu: Int, val bpm: Double?, val metin: String)

    /** Yalnız rakam okuyan okuyucu (T2): kırpıntıdaki rakamlar ("86"); okunamazsa boş. */
    fun interface RakamOkuyucu { fun oku(img: GrayImage): String }

    var ayrinti: ((String) -> Unit)? = null

    /** v4.3 T3 (DENEYSEL): "=" okunamayıp nota simgesiyle birleşen ilk sözcük ("1374" → 74). */
    var bitisikSayi = false
    private val BITISIK = Regex("^[1Jjdl|4♩][=3:](\\d{2,3})$")

    private val YAVAS = Regex("^(rit|ritard|ritardando|rall|rallentando|riten|ritenuto|allarg|allargando)\\b")
    private val SAYI = Regex("(\\d{2,3})")

    /** Sistemdeki işaretler; [Isaret.olcu] burada sistem içi sıra (0 tabanlı). */
    fun sistemde(page: GrayImage, sistem: List<Staff>, olcuUzunluklari: List<Double>, metin: FormIsaretBulucu.MetinOkuyucu,
                 rakam: RakamOkuyucu? = null): List<Isaret> {
        val ust = sistem.first()
        if (olcuUzunluklari.isEmpty()) return emptyList()
        val u = ust.unit
        val x0 = max(0, ust.x0 - (2 * u).toInt()); val x1 = min(page.width - 1, ust.x1)
        val y1 = (listOf(ust.top(ust.x0.toDouble()), ust.top(ust.x1.toDouble())).min() - 0.3 * u).toInt()
        val y0 = max(0, (y1 - 7 * u).toInt())
        if (y1 - y0 < 3 * u) return emptyList()
        val sinirlar = FormIsaretBulucu.olcuSinirlari(page, sistem, olcuUzunluklari)
        fun olcuOf(x: Int): Int = sinirlar.indexOfLast { it <= x + u }.coerceIn(0, olcuUzunluklari.size - 1)
        val bant = kirp(page, x0, y0, x1, y1)
        val kel = metin.oku(bant)
        ayrinti?.invoke("tempo bant x=$x0..$x1 y=$y0..$y1 sözcük=${kel.map { it.metin }}")
        return ayristir(kel, u).map { (isr, x) ->
            var i = isr.copy(olcu = olcuOf(x + x0))
            if (rakam != null && i.tur == Tur.SAYILI) i = rakamla(bant, kel, i, u, rakam)
            i
        }.let { tekille(it) }
    }

    /**
     * Sözcüklerden işaretler: sözcükler satırlara (y örtüşmesi) toplanır; her satırda "=" ve ardından sayı (ya da "=86"
     * gibi birleşik) sayılı işarettir; terimler ve rit./a tempo ayrıca. Dönen x: işaretin satırdaki ilk sözcüğünün solu.
     */
    fun ayristir(kel: List<FormIsaretBulucu.Kelime>, u: Double): List<Pair<Isaret, Int>> {
        val satirlar = ArrayList<MutableList<FormIsaretBulucu.Kelime>>()
        for (k in kel.sortedBy { it.x0 }) {
            val s = satirlar.firstOrNull { l -> l.any { o -> min(o.y1, k.y1) - max(o.y0, k.y0) > 0.3 * min(o.y1 - o.y0, k.y1 - k.y0) && k.x0 - l.last().x1 < 6 * u } }
            if (s != null) s += k else satirlar += mutableListOf(k)
        }
        val out = ArrayList<Pair<Isaret, Int>>()
        for (s in satirlar) {
            val metinler = s.map { it.metin.trim() }
            val ortak = metinler.joinToString(" ")
            // Sayılı: "=" ve hemen ardından 2–3 basamak (aradaki boşluk olabilir)
            val m = Regex("=\\s*(\\d{2,3})(?!\\d)").find(ortak)
            if (m != null) {
                val n = m.groupValues[1].toInt()
                if (n in 30..250) {
                    out += Isaret(Tur.SAYILI, 0, n.toDouble(), ortak) to s.first().x0
                }
            } else if (bitisikSayi) {
                BITISIK.find(metinler.first())?.groupValues?.get(1)?.toInt()?.takeIf { it in 30..250 }?.let {
                    out += Isaret(Tur.SAYILI, 0, it.toDouble(), ortak) to s.first().x0
                }
            }
            for ((i, k) in s.withIndex()) {
                val t = k.metin.trim().lowercase().trim('.', ',', ':', ';', '(', ')')
                when {
                    YAVAS.containsMatchIn(t) -> out += Isaret(Tur.YAVASLAMA, 0, null, k.metin) to k.x0
                    t == "a" && s.getOrNull(i + 1)?.metin?.trim()?.lowercase()?.startsWith("tempo") == true -> out += Isaret(Tur.DONUS, 0, null, "a tempo") to k.x0
                    t.length >= 4 -> TempoIsaretleri.sozluTempo(t)?.let { b -> if (m == null) out += Isaret(Tur.SOZLU, 0, b, k.metin) to k.x0 }
                }
            }
        }
        return out
    }

    /** Aynı ölçüde aynı türden işaretler tekilleşir; sayılı varsa aynı ölçüdeki sözlü atılır. */
    private fun tekille(l: List<Isaret>): List<Isaret> {
        val sayiliOlcu = l.filter { it.tur == Tur.SAYILI }.map { it.olcu }.toSet()
        return l.filter { !(it.tur == Tur.SOZLU && it.olcu in sayiliOlcu) }.distinctBy { it.tur to it.olcu }
    }

    /** T2: "=" sözcüğünün sağındaki bölge yalnız rakam kipinde; okunan sayı 30–250 ise o geçerli. */
    private fun rakamla(bant: GrayImage, kel: List<FormIsaretBulucu.Kelime>, i: Isaret, u: Double, rakam: RakamOkuyucu): Isaret {
        val esit = kel.firstOrNull { it.metin.contains('=') } ?: return i
        val sag = kel.filter { it.x0 >= esit.x0 && it.x0 - esit.x1 < 2 * u && SAYI.containsMatchIn(it.metin) }
        val a = if (esit.metin.trim().endsWith("=")) esit.x1 + 1 else esit.x0 + (esit.x1 - esit.x0) / 2
        val b = (sag.maxOfOrNull { it.x1 } ?: (a + (3 * u).toInt())).coerceAtMost(bant.width - 1)
        val ya = max(0, min(esit.y0, sag.minOfOrNull { it.y0 } ?: esit.y0) - (0.3 * u).toInt())
        val yb = min(bant.height - 1, max(esit.y1, sag.maxOfOrNull { it.y1 } ?: esit.y1) + (0.3 * u).toInt())
        if (b <= a || yb <= ya) return i
        val r = rakam.oku(kirp(bant, a, ya, b, yb)).filter { it.isDigit() }
        val n = r.toIntOrNull() ?: return i
        ayrinti?.invoke("  rakam '$r' (önce ${i.bpm})")
        return if (n in 30..250) i.copy(bpm = n.toDouble()) else i
    }

    /**
     * İşaretleri eserin zamanlamasına işler: sayılı ve sözlü işaretler tempo noktası, rit. yavaşlama, a tempo dönüş
     * ([TempoIsaretleri] kuralları, MusicXML ile aynı). Eser tek tempoyla ([Score.tempoBpm]) kurulmuş olmalı.
     */
    fun uygula(score: Score, isaretler: List<Isaret>): Score {
        if (isaretler.isEmpty() || score.measures.isEmpty() || score.tempoBpm <= 0) return score
        val secPerQ = 60.0 / score.tempoBpm
        val olculer = ArrayList<Pair<Double, Double>>()
        for (m in score.measures) olculer += (m.startSec / secPerQ) to (m.endSec / secPerQ)
        fun bas(olcu: Int) = olculer.getOrNull(olcu - 1)?.first
        val sayili = LinkedHashMap<Double, Double>()
        val ti = TempoIsaretleri()
        for (i in isaretler.sortedBy { it.olcu }) {
            val q = bas(i.olcu) ?: continue
            when (i.tur) {
                Tur.SAYILI -> i.bpm?.let { sayili[q] = it }
                Tur.SOZLU -> ti.soz(q, i.metin, sayiliVar = false)
                Tur.YAVASLAMA -> ti.soz(q, "rit.", sayiliVar = true)
                Tur.DONUS -> ti.soz(q, "a tempo", sayiliVar = true)
            }
        }
        val harita = ti.uygula(sayili, olculer)
        if (harita.isEmpty()) return score
        val tm = TempoMap(harita)
        fun sn(t: Double) = tm.toSec(t / secPerQ)
        return score.copy(
            lines = score.lines.map { l -> l.copy(notes = l.notes.map { n -> val s = sn(n.startSec); n.copy(startSec = s, durationSec = sn(n.startSec + n.durationSec) - s) }) },
            measures = score.measures.map { m -> m.copy(startSec = sn(m.startSec), endSec = sn(m.endSec), beats = m.beats.map { sn(it) }) },
            tempoBpm = tm.initialBpm,
        )
    }

    private fun kirp(img: GrayImage, x0: Int, y0: Int, x1: Int, y1: Int): GrayImage {
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        val p = ByteArray(w * h)
        for (y in 0 until h) System.arraycopy(img.pixels, (y0 + y) * img.width + x0, p, y * w, w)
        return GrayImage(w, h, p)
    }
}
