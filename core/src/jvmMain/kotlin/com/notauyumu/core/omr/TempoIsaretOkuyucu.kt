package com.notauyumu.core.omr

import com.notauyumu.core.Score
import com.notauyumu.core.TempoIsaretleri
import com.notauyumu.core.TempoMap
import kotlin.math.abs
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
    /**
     * v6 T5 (DENEYSEL, K-094): bant her sütunda üst portenin o sütundaki üst çizgisine göre kurulur (eğik sayfada işaretin
     * altı kesilmesin) ve bölünmüş yavaşlama terimi ("ri" + "t.") birleştirilir.
     */
    var egimBant = false

    /**
     * v6 T6 (DENEYSEL, K-094): verilirse bant yatay izdüşümle metin satırlarına bölünür, her satır (0,8u–3u) bu
     * okuyucuyla (tek satır kipi) ikinci kez okunur; ana okumanın sayılı işaret bulmadığı ölçüye sayılı işaret eklenir.
     */
    var satirMetin: FormIsaretBulucu.MetinOkuyucu? = null

    /** v6 T7 (DENEYSEL, K-094): [egimBant] ile birlikte düz bant da okunur, iki okuma birleştirilir. */
    var ikiBant = false

    /**
     * v6 R1 (DENEYSEL, K-095): sayılı "♩ = NN" ayrıca yazı okuyucusuz [TempoRakamTanici] ile okunur (verilen bantların
     * hepsinde); tanıyıcının sayılı işareti önce gelir, yazı okuyucunun sayılısı yalnız ±1 ölçüde tanıyıcı bulmadıysa.
     * Yazı okuyucu boş dönerse (Tesseract'sız yol) yalnız tanıyıcı.
     */
    var rakamTanici = false

    /** v6 R2 (DENEYSEL, K-095): [rakamTanici] ile birlikte "rit." / "rall." / "a tempo" sözcük şablonları da aranır. */
    var sozcukSablon = false

    /**
     * v6 D2 (DENEYSEL, K-096): [rakamTanici] eğik/düz bantlarda sayılı işaret bulamazsa geniş arama bölgesi de okunur:
     * x sayfanın solundan sistemin sağına, y üst portenin üstünden ([sistemde]'ye verilen sayfa portelerinden) bu
     * sistemin üstündeki en yakın portenin altına (yoksa sayfa başına), en çok [GENIS_YUKSEKLIK]u. Düşük çözünürlük ve
     * telefon fotoğrafında porte bulucu sistemin üst portelerini (ya da sol kısmını) kaçırınca işaret bandın dışında
     * kalıyor (eğitim-bozulmuş tanısı); bu bölge onu kapsar. Bulunan işaretler ±1 ölçüde aynı tür yoksa eklenir.
     */
    var genisBolge = false
    const val GENIS_YUKSEKLIK = 40.0

    /**
     * v6 D3 (DENEYSEL, K-096): [genisBolge] ile; sistemin üstünde hiç sayfa portesi yoksa (sayfada bulunan ilk sistem)
     * bölge [GENIS_YUKSEKLIK] sınırı olmadan sayfa başına kadar uzar (telefon fotoğrafında porte bulucu üst sistemleri
     * tümden kaçırınca işaret 40u'dan yukarıda kalıyor; eğitim-bozulmuş tanısı).
     */
    var genisSayfaBasi = false

    private val BITISIK = Regex("^[1Jjdl|4♩][=3:](\\d{2,3})$")

    private val YAVAS = Regex("^(rit|ritard|ritardando|rall|rallentando|riten|ritenuto|allarg|allargando)\\b")
    private val SAYI = Regex("(\\d{2,3})")

    /** Sistemdeki işaretler; [Isaret.olcu] burada sistem içi sıra (0 tabanlı). */
    fun sistemde(page: GrayImage, sistem: List<Staff>, olcuUzunluklari: List<Double>, metin: FormIsaretBulucu.MetinOkuyucu,
                 rakam: RakamOkuyucu? = null, sayfaPorteleri: List<Staff> = emptyList()): List<Isaret> {
        val ust = sistem.first()
        if (olcuUzunluklari.isEmpty()) return emptyList()
        val u = ust.unit
        val x0 = max(0, ust.x0 - (2 * u).toInt()); val x1 = min(page.width - 1, ust.x1)
        val y1 = (listOf(ust.top(ust.x0.toDouble()), ust.top(ust.x1.toDouble())).min() - 0.3 * u).toInt()
        val y0 = max(0, (y1 - 7 * u).toInt())
        if (y1 - y0 < 3 * u) return emptyList()
        val sinirlar = FormIsaretBulucu.olcuSinirlari(page, sistem, olcuUzunluklari)
        fun olcuOf(x: Int): Int = sinirlar.indexOfLast { it <= x + u }.coerceIn(0, olcuUzunluklari.size - 1)
        val bant = if (egimBant) egikBant(page, ust, x0, x1, u) else kirp(page, x0, y0, x1, y1)
        val duz = if (egimBant && ikiBant) kirp(page, x0, y0, x1, y1) else null
        val (ana, satir) = bantOku(bant, "x=$x0..$x1 y=$y0..$y1", u, metin, rakam) { olcuOf(it + x0) }
        val yazi = if (duz == null) tekille(ana + satir) else {
            // T7: düz bant da okunur; sayılı işaret ölçü başına öncelikle (eğik ana → düz ana → eğik satır → düz satır)
            val (anaD, satirD) = bantOku(duz, "düz", u, metin, rakam) { olcuOf(it + x0) }
            val sayili = HashSet<Int>()
            val out = ArrayList<Isaret>()
            for (i in ana + anaD.filter { it.tur == Tur.SAYILI } + satir + satirD) {
                if (i.tur == Tur.SAYILI) { if (sayili.add(i.olcu)) out += i } else out += i
            }
            out += anaD.filter { it.tur != Tur.SAYILI }
            tekille(out)
        }
        if (!rakamTanici) return yazi
        // R1/R2 (K-095): kendi tanıyıcı; bantlar sırayla (eğik → düz), sayılı işaret ±1 ölçüde tekilleşir
        val oz = ArrayList<Isaret>()
        for ((ad, b) in listOfNotNull("eğik" to bant, duz?.let { "düz" to it })) {
            val bul = TempoRakamTanici.oku(b, u, sozcukSablon)
            ayrinti?.invoke("tanıyıcı $ad ${bul.map { "${it.metin}@${olcuOf(it.x + x0)}" }}")
            for (z in bul) {
                val i = Isaret(z.tur, olcuOf(z.x + x0), z.bpm, z.metin)
                if (oz.none { it.tur == i.tur && abs(it.olcu - i.olcu) <= 1 }) oz += i
            }
        }
        if (genisBolge && oz.none { it.tur == Tur.SAYILI }) {
            genis(page, sistem, sayfaPorteleri, x1, y1, u)?.let { (gx0, g) ->
                val bul = TempoRakamTanici.oku(g, u, sozcukSablon)
                ayrinti?.invoke("tanıyıcı geniş ${g.width}x${g.height} ${bul.map { "${it.metin}@${olcuOf(it.x + gx0)}" }}")
                for (z in bul) {
                    val i = Isaret(z.tur, olcuOf(z.x + gx0), z.bpm, z.metin)
                    if (oz.none { it.tur == i.tur && abs(it.olcu - i.olcu) <= 1 }) oz += i
                }
            }
        }
        // Yazı okuyucunun işaretleri: sayılı yalnız tanıyıcının ±1 ölçüde sayılı bulmadığı yerde; öbürleri aynen
        val ek = yazi.filter { y -> oz.none { it.tur == y.tur && abs(it.olcu - y.olcu) <= 1 } }
        return tekille(oz + ek)
    }

    /**
     * Bir bandın okuması: (ana psm okuması, [satirMetin] verilmişse ana okumanın sayılı bulmadığı ölçülere satır
     * okumasından gelen sayılı işaretler). [olcu] eserin sistem içi ölçüsü.
     */
    private fun bantOku(bant: GrayImage, ad: String, u: Double, metin: FormIsaretBulucu.MetinOkuyucu, rakam: RakamOkuyucu?,
                        olcuOf: (Int) -> Int): Pair<List<Isaret>, List<Isaret>> {
        val kel = metin.oku(bant)
        ayrinti?.invoke("tempo bant $ad sözcük=${kel.map { it.metin }}")
        val ana = ayristir(kel, u).map { (isr, x) ->
            var i = isr.copy(olcu = olcuOf(x))
            if (rakam != null && i.tur == Tur.SAYILI) i = rakamla(bant, kel, i, u, rakam)
            i
        }
        val sm = satirMetin ?: return ana to emptyList()
        val sayili = ana.filter { it.tur == Tur.SAYILI }.map { it.olcu }.toMutableSet()
        val ek = ArrayList<Isaret>()
        for ((a, b) in metinSatirlari(bant, u)) {
            val ya = max(0, (a - 0.2 * u).toInt()); val yb = min(bant.height - 1, (b + 0.2 * u).toInt())
            val sk = sm.oku(kirp(bant, 0, ya, bant.width - 1, yb)).map { it.copy(y0 = it.y0 + ya, y1 = it.y1 + ya) }
            ayrinti?.invoke("  satır y=$ya..$yb sözcük=${sk.map { it.metin }}")
            for ((isr, x) in ayristir(sk, u)) {
                if (isr.tur != Tur.SAYILI) continue
                val o = olcuOf(x)
                if (o !in sayili) { ek += isr.copy(olcu = o); sayili += o }
            }
        }
        return ana to ek
    }

    /** T6: koyu piksel satırlarından metin satırı adayları [başlangıç, bitiş) (yükseklik 0,8u–3u). */
    private fun metinSatirlari(img: GrayImage, u: Double): List<Pair<Int, Int>> {
        val esik = max(2, (0.003 * img.width).toInt())
        val dolu = BooleanArray(img.height) { y -> var n = 0; for (x in 0 until img.width) if (img[x, y] < 128) n++; n >= esik }
        val out = ArrayList<Pair<Int, Int>>()
        var y = 0
        while (y < img.height) {
            if (!dolu[y]) { y++; continue }
            val a = y
            while (y < img.height && dolu[y]) y++
            if (y - a >= 0.8 * u && y - a <= 3 * u) out += a to y
        }
        return out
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
            var atla = false
            for ((i, k) in s.withIndex()) {
                if (atla) { atla = false; continue }
                val t = k.metin.trim().lowercase().trim('.', ',', ':', ';', '(', ')')
                val sonraki = s.getOrNull(i + 1)
                val birlesik = if (egimBant && sonraki != null && sonraki.x0 - k.x1 < 1.5 * u)
                    (k.metin.trim() + sonraki.metin.trim()).lowercase().trim('.', ',', ':', ';', '(', ')') else null
                when {
                    YAVAS.containsMatchIn(t) -> out += Isaret(Tur.YAVASLAMA, 0, null, k.metin) to k.x0
                    birlesik != null && !YAVAS.containsMatchIn(t) && YAVAS.containsMatchIn(birlesik) -> {
                        out += Isaret(Tur.YAVASLAMA, 0, null, k.metin + sonraki!!.metin) to k.x0; atla = true
                    }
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

    /**
     * D2: geniş arama bölgesi (sol x, görüntü). Alt kenar normal bandınki ([y1]); üst kenar sistemin üstündeki en yakın
     * sayfa portesinin (sistemin dışında, ortası üst portenin üstünde) en alt noktası, yoksa sayfa başı; en çok
     * [GENIS_YUKSEKLIK]u. Sol kenar sayfa başı, sağ kenar normal bandınki.
     */
    private fun genis(page: GrayImage, sistem: List<Staff>, sayfaPorteleri: List<Staff>, x1: Int, y1: Int, u: Double): Pair<Int, GrayImage>? {
        val ust = sistem.first()
        val ustY = ust.top((ust.x0 + ust.x1) / 2.0)
        val ustteki = sayfaPorteleri.filter { s -> s !in sistem && s.midY < ustY }
        val sinir = ustteki.maxOfOrNull { s -> max(s.bottom(s.x0.toDouble()), s.bottom(s.x1.toDouble())) }?.toInt() ?: 0
        val y0 = if (genisSayfaBasi && ustteki.isEmpty()) 0 else max(max(0, sinir), (y1 - GENIS_YUKSEKLIK * u).toInt())
        if (y1 - y0 < 3 * u || x1 < 8) return null
        return 0 to kirp(page, 0, y0, x1, y1)
    }

    /** T5: sütun başına kaydırılmış bant; satır r, x sütununda `top(x) − 0,3u − H + r` (H = 7u). Dışarısı beyaz. */
    private fun egikBant(page: GrayImage, ust: Staff, x0: Int, x1: Int, u: Double): GrayImage {
        val w = x1 - x0 + 1; val h = (7 * u).toInt()
        val p = ByteArray(w * h) { -1 }
        for (x in x0..x1) {
            val alt = (ust.top(x.coerceIn(ust.x0, ust.x1).toDouble()) - 0.3 * u).toInt()
            for (r in 0 until h) {
                val y = alt - h + r
                if (y in 0 until page.height) p[r * w + (x - x0)] = page.pixels[y * page.width + x]
            }
        }
        return GrayImage(w, h, p)
    }

    private fun kirp(img: GrayImage, x0: Int, y0: Int, x1: Int, y1: Int): GrayImage {
        val w = x1 - x0 + 1; val h = y1 - y0 + 1
        val p = ByteArray(w * h)
        for (y in 0 until h) System.arraycopy(img.pixels, (y0 + y) * img.width + x0, p, y * w, w)
        return GrayImage(w, h, p)
    }
}
