package com.notauyumu.core.align

import com.notauyumu.core.AltParti
import com.notauyumu.core.CikanNota
import com.notauyumu.core.KayittanAltParti
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.abs
import kotlin.math.max

/**
 * EK3 X3 (c), JVM tarafı: alt parti kaydından nota çıkarma ve portenin zamanına taşıma; ritim eşlemesi, ızgaraya
 * oturtma ve fark hesabı ortak koddadır ([KayittanAltParti]).
 *
 * 1. Kayıt partinin portesine eşlenir (EK2 E2'nin kroma eşlemesi, [KayitAnalizi.eslesme]; alt partiler birleşik
 *    görünümde, yalnız bu partiyle): kaydın notadan kaç yarım ses kayık olduğu ve ortalama hız.
 * 2. Çıkarıcı ([Cikarici]; bugün Basic Pitch notaları, X4 daha iyisini getirir) kayıttan notalar verir; tek sese indirgenir.
 * 3. Ritim eşlemesi ([KayittanAltParti.ritimEsle]): çıkan başlangıçlar portenin başlangıçlarıyla eşlenir; alt parti
 *    porteden ayrıldığı pasajlarda da ritmi izler (kroma eşlemesi orada bozulur). Ton ±[EN_COK_KAYMA] içinde denenir.
 *    Eşleşen başlangıçlar kayıt zamanı → eser zamanı parçalı doğrusal eğrisinin çapalarıdır. Çapa azsa (kayıt porteye
 *    hiç benzemiyor) kroma eşlemesinin ölçü sınırları kullanılır.
 * 4. [KayittanAltParti.hizala]: perde kayıttan, başlangıç portenin başlangıçlarına ya da sekizlik ızgaraya.
 *
 * Tekrarlı eserde bir ölçünün yalnız ilk söylenişi kullanılır (alt parti tekrarlarda aynı söyler varsayımı).
 */
object KayittanAltPartiCikarma {
    /** Basic Pitch notası için perde aralığı payı (porte aralığının dışında yarım ses). */
    var ARALIK_PAYI = 14
    /** Kaydın notadan en çok kaç yarım ses kayık olabileceği (varsayım: akort kayması ya da başlangıç notası hatası). */
    var EN_COK_KAYMA = 2
    /** Kayık ton için ritim puanından düşülen (yarım ses başına). */
    var KAYMA_CEZASI = 2.0
    /** Ritim eşlemesinin geçerli sayılması için en az çapa. */
    var EN_AZ_CAPA = 4
    /** Kaydın hızının notaya oranı için akla yatkın aralık (varsayım: hoca notanın temposunun yarısı ile iki katı arasında söyler). */
    var HIZ_ARALIGI = 0.5..2.0

    /** Geliştirme tanısı (testler). */
    var tani: ((String) -> Unit)? = null

    /** Çıkarıcı: kaydın etkinliğinden tek partinin notaları (kaydın zamanında, kaydın tonunda). */
    fun interface Cikarici {
        fun cikar(act: BasicPitch.Activations, time: (Int) -> Double, minMidi: Int, maxMidi: Int): List<CikanNota>
    }

    /** Varsayılan çıkarıcı: Basic Pitch notaları (özgün eşikler), partinin perde aralığıyla sınırlı. */
    val BASIC_PITCH = Cikarici { act, time, lo, hi ->
        val ev = BasicPitch.notes(act, minMidi = lo, maxMidi = hi)
        // BasicPitch.notes zamanı kendi işleviyle (frameToTime) verir; kareye dönülüp verilen zaman işleviyle kurulur
        val bp = DoubleArray(act.nFrames) { BasicPitch.frameToTime(it) }
        fun kare(t: Double): Int { var i = bp.binarySearch(t); if (i < 0) i = -i - 1; return i.coerceIn(0, act.nFrames - 1) }
        ev.map { CikanNota(it.midi, time(kare(it.startSec)), time(kare(it.endSec)), it.amplitude.toDouble()) }
    }

    /**
     * [oneri]: hazırlayana gösterilecek öneri; [yarimSes]: kayıt notadan kaç yarım ses kayık (öneride geri alındı);
     * [maliyet]: kroma eşleme maliyeti (0 iyi); [cikanSayisi]: çıkarıcının verdiği nota sayısı; [capa]: ritim
     * eşlemesinin çapa sayısı (0: kroma eşlemesine düşüldü); [yon]: kaydın porteye göre yönü ([KayittanAltParti.yon]).
     */
    data class Sonuc(val lineId: String, val oneri: KayittanAltParti.Oneri, val yarimSes: Int, val maliyet: Double, val cikanSayisi: Int, val capa: Int, val yon: Double)

    /**
     * [score]: eser (yazılı zaman); [lineId]: notaları kayıttan çıkarılacak hat (alt parti ya da bölünmemiş parti);
     * [porte]: karşılaştırılacak notalar (null: hattın kendi notaları; ortak yolda bu portedir). Eşleşmezse null.
     */
    fun cikar(
        score: Score, lineId: String, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime,
        cikarici: Cikarici = BASIC_PITCH, porte: List<Note>? = null,
    ): Sonuc? {
        val hat = score.lines.firstOrNull { it.id == lineId } ?: return null
        val p = (porte ?: hat.notes).sortedBy { it.startSec }
        if (p.isEmpty() || act.nFrames < 3) return null
        val anaId = hat.altParti?.grup ?: lineId
        // Birleşik görünümde partinin hattı porte olur (eşleme ve açılım bununla)
        val ana = AltParti.anaGorunum(score).let { a -> a.copy(lines = a.lines.map { if (it.id == anaId) it.copy(notes = p) else it }) }
        val e = KayitAnalizi.eslesme(ana, act, time, zorlaPartiler = listOf(anaId)) ?: return null
        val al = e.match.alignment
        val acik = ana.formaGoreAc(e.donusteTekrar)
        val f = ana.form
        val sira: List<Int> = if (f != null && !f.bos && acik.measures.size == f.ac(ana.measures.size, e.donusteTekrar).size)
            f.ac(ana.measures.size, e.donusteTekrar).map { it - 1 } else ana.measures.indices.toList()
        val acikPorte = acik.lines.first { it.id == anaId }.notes.sortedBy { it.startSec }
        if (acikPorte.isEmpty()) return null
        val pmin = p.minOf { it.midi }; val pmax = p.maxOf { it.midi }
        val k0 = e.match.semitones
        val olaylar = cikarici.cikar(act, time, pmin - EN_COK_KAYMA - ARALIK_PAYI, pmax + EN_COK_KAYMA + ARALIK_PAYI + 1)
        val zaman = DoubleArray(act.nFrames) { time(it) }
        // Vibrato ya da kayan ses çıkarıcının notasını komşu yarım sese bölebilir: perde notanın ortasındaki baskın perdeden
        val plo = (pmin - EN_COK_KAYMA - ARALIK_PAYI - BasicPitch.MIDI_OFFSET).coerceIn(0, BasicPitch.N_PITCH - 1)
        val phi = (pmax + EN_COK_KAYMA + ARALIK_PAYI - BasicPitch.MIDI_OFFSET).coerceIn(plo, BasicPitch.N_PITCH - 1)
        val tek = KayittanAltParti.tekSes(olaylar.map { o ->
            val m = baskinPerde(act, zaman, o.basSn, o.sonSn, plo, phi)?.takeIf { abs(it - o.midi) <= 1 } ?: o.midi
            o.copy(midi = temelPerde(act, zaman, o.basSn, o.sonSn, m, plo))
        })
        // Hız adayları: kroma eşlemesinin eğimi (alt parti porteden uzun süre ayrılınca yanılabilir) ve başlangıçların
        // yayılımı (ikisi de [HIZ_ARALIGI] içindeyse) ve 1; ritim puanı en yüksek olan seçilir
        val sp = acikPorte.last().startSec - acikPorte.first().startSec
        val sr = (tek.lastOrNull()?.basSn ?: 0.0) - (tek.firstOrNull()?.basSn ?: 0.0)
        val hizlar = listOfNotNull(
            ((al.recEnd - al.recStart) / (al.scoreEnd - al.scoreStart)).takeIf { it.isFinite() && it in HIZ_ARALIGI },
            (sr / sp).takeIf { sp > 0 && sr > 0 && it.isFinite() && it in HIZ_ARALIGI },
            1.0, // kayıt eserin zamanına gerilmişse (uygulamada saklı parti kaydı) hız 1
        ).distinct()
        // Ton adayları: −EN_COK_KAYMA..+EN_COK_KAYMA (kroma eşlemesinin bulduğu ton bunun dışındaysa alt parti uzun süre
        // porteden ayrı söylüyordur: ör. hep üçlü aşağıda; ton sayılmaz). Kaymasız ton küçük bir önsel üstünlük alır.
        var hiz0 = hizlar[0]
        val ritim = hizlar.flatMap { h -> (-EN_COK_KAYMA..EN_COK_KAYMA).map { k -> Triple(k, h, KayittanAltParti.ritimEsle(acikPorte, tek, k, h)) } }
            .maxByOrNull { (k, _, r) -> r.puan - KAYMA_CEZASI * abs(k) }!!
            .let { (k, h, r) -> hiz0 = h; k to r }
        val k = ritim.first
        val ritimli = ritim.second.capalar.size >= EN_AZ_CAPA
        tani?.invoke("ton=$k (kroma $k0) maliyet=%.3f hiz0=%.3f puan=%.1f capa=${ritim.second.capalar.size}/${acikPorte.size} cikan=${tek.size}".format(e.maliyet, hiz0, ritim.second.puan))
        tani?.invoke("CAPA " + ritim.second.capalar.joinToString { "%.2f>%.2f".format(it.first, it.second) })
        // Çapa azsa kroma eşlemesinin ölçü sınırları (açılmış eserin zamanı)
        val capalar = if (ritimli) ritim.second.capalar
        else acik.measures.flatMap { m -> listOf(al.recTimeOf(m.startSec) to m.startSec, al.recTimeOf(m.endSec) to m.endSec) }
        val es = monoton(capalar)
        if (es.size < 2) return null
        // Uçlarda: çapaların dışına en çok 1,5 sn taşan notalar (ilk ve son notanın kenarı) kabul
        val r0 = es.first().first - 1.5; val r1 = es.last().first + 1.5
        // Açılmış zaman → yazılı zaman: ölçünün ilk söylenişi
        val ilkGecis = HashMap<Int, Int>()
        sira.forEachIndexed { kk, mi -> if (mi !in ilkGecis) ilkGecis[mi] = kk }
        fun yaziliya(t: Double): Double? {
            val kk = acik.measures.indexOfLast { it.startSec <= t + 1e-6 }.coerceAtLeast(0)
            val am = acik.measures.getOrNull(kk) ?: return null
            val mi = sira.getOrNull(kk) ?: return null
            if (ilkGecis[mi] != kk) return null
            val wm = ana.measures[mi]
            return wm.startSec + (t - am.startSec) * (wm.endSec - wm.startSec) / (am.endSec - am.startSec).coerceAtLeast(1e-6)
        }
        fun aciga(t: Double): Double {
            val mi = ana.measures.indexOfLast { it.startSec <= t + 1e-6 }.coerceAtLeast(0)
            val kk = ilkGecis[mi] ?: return t
            val wm = ana.measures[mi]; val am = acik.measures[kk]
            return am.startSec + (t - wm.startSec) * (am.endSec - am.startSec) / (wm.endSec - wm.startSec).coerceAtLeast(1e-6)
        }
        val acikSon = acik.measures.lastOrNull()?.endSec ?: 0.0
        val eserde = tek.filter { it.basSn in r0..r1 }.mapNotNull { o ->
            val b = yaziliya(haritala(es, o.basSn)) ?: return@mapNotNull null
            val s = yaziliya(haritala(es, o.sonSn).coerceAtMost(acikSon - 1e-6)) ?: return@mapNotNull null
            CikanNota(o.midi - k, b, max(s, b), o.guc)
        }.filter { it.sonSn > it.basSn }
        // Kayıtta ses var mı (yazılı zaman aralığı → kayıt kareleri): partinin aralığındaki en güçlü etkinliğin ortalaması
        val ters = es.map { it.second to it.first }
        val lo = (pmin + k - ARALIK_PAYI - BasicPitch.MIDI_OFFSET).coerceIn(0, BasicPitch.N_PITCH - 1)
        val hi = (pmax + k + ARALIK_PAYI - BasicPitch.MIDI_OFFSET).coerceIn(lo, BasicPitch.N_PITCH - 1)
        val sesli = { a: Double, b: Double ->
            val ra = haritala(ters, aciga(a)); val rb = haritala(ters, aciga(b))
            var i0 = zaman.binarySearch(ra + 0.03).let { if (it < 0) -it - 1 else it }
            val i1 = zaman.binarySearch(rb - 0.03).let { if (it < 0) -it - 1 else it }.coerceAtMost(act.nFrames)
            var s = 0.0; var n = 0
            while (i0 < i1) { var mx = 0f; for (q in lo..hi) mx = max(mx, act.note[i0][q]); s += mx; n++; i0++ }
            if (n == 0) 0.0 else s / n
        }
        val perdeBul = { a: Double, b: Double -> baskinPerde(act, zaman, haritala(ters, aciga(a)), haritala(ters, aciga(b)), lo, hi)?.minus(k) }
        val oneri = KayittanAltParti.hizala(p, ana.measures, eserde, sesli, perdeBul)
        return Sonuc(lineId, oneri, k, e.maliyet, olaylar.size, if (ritimli) es.size else 0, KayittanAltParti.yon(p, oneri.yeniNotalar))
    }

    /**
     * Alt harmonik düzeltmesi: kalın seste çıkarıcı temel yerine üst harmoniği (oktav, oktav + beşli, iki oktav) en güçlü
     * verebilir; oktav katlaması bunu beşliye indirir. [m]'nin [ALT_HARMONIKLER] kadar altındaki perdede etkinlik [m]'ninkinin
     * en az [ALT_HARMONIK_ORAN] katıysa temel odur (en güçlüsü). [lo]: aralığın alt ucu (Basic Pitch dizini).
     */
    private fun temelPerde(act: BasicPitch.Activations, zaman: DoubleArray, ra: Double, rb: Double, m: Int, lo: Int): Int {
        if (ALT_HARMONIK_ORAN <= 0.0) return m
        val c0 = ra + (rb - ra) * 0.25; val c1 = rb - (rb - ra) * 0.25
        val i0 = zaman.binarySearch(c0).let { if (it < 0) -it - 1 else it }.coerceIn(0, act.nFrames - 1)
        val i1 = zaman.binarySearch(c1).let { if (it < 0) -it - 1 else it }.coerceIn(i0 + 1, act.nFrames)
        fun ort(midi: Int): Double {
            val q = midi - BasicPitch.MIDI_OFFSET
            if (q < lo || q >= BasicPitch.N_PITCH) return 0.0
            var t = 0.0; for (i in i0 until i1) t += act.note[i][q]; return t / (i1 - i0)
        }
        val am = ort(m)
        if (am <= 0.0) return m
        return ALT_HARMONIKLER.map { m - it }.map { it to ort(it) }.filter { it.second >= ALT_HARMONIK_ORAN * am }
            .maxByOrNull { it.second }?.first ?: m
    }

    /** Alt harmonik düzeltmesinin aralıkları (yarım ses) ve eşiği (0: kapalı). */
    var ALT_HARMONIKLER = listOf(12, 19, 24)
    var ALT_HARMONIK_ORAN = 0.5

    /** Kayıtta [ra]..[rb] aralığının ortadaki yarısında etkinlik toplamı en büyük perde (MIDI, kaydın tonunda). */
    private fun baskinPerde(act: BasicPitch.Activations, zaman: DoubleArray, ra: Double, rb: Double, lo: Int, hi: Int): Int? {
        val c0 = ra + (rb - ra) * 0.25; val c1 = rb - (rb - ra) * 0.25
        val i0 = zaman.binarySearch(c0).let { if (it < 0) -it - 1 else it }.coerceIn(0, act.nFrames - 1)
        val i1 = zaman.binarySearch(c1).let { if (it < 0) -it - 1 else it }.coerceIn(i0 + 1, act.nFrames)
        var en = -1; var enT = 0.0
        for (q in lo..hi) { var t = 0.0; for (i in i0 until i1) t += act.note[i][q]; if (t > enT) { enT = t; en = q } }
        return if (en < 0) null else en + BasicPitch.MIDI_OFFSET
    }

    /** İki eksende de artan çapalar. */
    private fun monoton(c: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
        val s = c.sortedWith(compareBy({ it.first }, { it.second }))
        val out = ArrayList<Pair<Double, Double>>()
        for (x in s) if (out.isEmpty() || (x.first > out.last().first + 1e-4 && x.second > out.last().second + 1e-4)) out += x
        return out
    }

    /** Parçalı doğrusal eşleme; uçlarda en yakın parçanın eğimiyle sürer. */
    private fun haritala(es: List<Pair<Double, Double>>, x: Double): Double {
        if (es.size == 1) return es[0].second + (x - es[0].first)
        val i = es.binarySearchBy(x) { it.first }.let { if (it >= 0) it else -it - 2 }.coerceIn(0, es.size - 2)
        val (a, b) = es[i]; val (c, d) = es[i + 1]
        return b + (x - a) * (d - b) / max(1e-9, c - a)
    }
}
