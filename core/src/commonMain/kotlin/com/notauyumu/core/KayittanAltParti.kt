package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Kayıttan çıkan bir nota (çıkarıcının çıktısı, tek ses). [basSn]/[sonSn]: zaman (çağıran hangi eksende verdiğini bilir;
 * [KayittanAltParti.hizala] notanın zamanını bekler); [guc]: 0..1 (Basic Pitch'te notanın ortalama etkinliği).
 */
data class CikanNota(val midi: Int, val basSn: Double, val sonSn: Double, val guc: Double)

/**
 * EK3 X3 (c): notada olmayan bölünme. Alt partinin (S1/S2, A1/A2, T1/T2, B1/B2) notaları kaydından çıkarılır ve partinin
 * portesinin ritmine hizalanır: perde kayıttan, başlangıç portenin nota başlangıçlarına ya da ölçünün alt bölümlerine
 * (sekizlik ızgara) çekilir. Sonuç nota başına güven ve "notadan farklı" işaretiyle bir öneridir ([Oneri]); hazırlayan
 * farkları porte görünümünde görür, kabul etmeden eser değişmez ([kabulEt]).
 *
 * Bu nesne saf hesaptır (Android ve web aynı kod). Kaydın eserin zamanına taşınması ve çıkarıcı (bugün Basic Pitch; X4
 * daha iyisini getirecek) JVM tarafındadır (`align/KayittanAltPartiCikarma`): çıkarıcı bir işlev parametresidir.
 */
object KayittanAltParti {
    /** Porte başlangıcına çekme tercihi (sn): ızgaranın bu kadar daha uzak bir porte başlangıcı alt bölüme yeğlenir. */
    var PORTE_ODULU_SN = 0.06
    /** Çekme sınırı (sn): kayıttaki başlangıç en yakın ızgara noktasından bundan uzaksa güveni düşer. */
    var CEKME_SN = 0.20
    /** Ölçü başına alt bölüm (vuruş başına; 2: sekizlik). */
    var ALT_BOLUM = 2
    /** Bundan kısa çıkan notalar atılır (sn, eser zamanı). */
    var EN_KISA_SN = 0.09
    /** Aynı perdeli iki çıkan nota arasındaki bu kadar boşluk (sn) birleştirilir (porte orada yeni nota başlatmıyorsa). */
    var BIRLESTIR_SN = 0.12
    /** Portenin başlangıcı olmayan yerde aynı perdeden yeniden başlayan nota bu kadar boşlukla (sn) öncekine katılır (nefes, ünsüz). */
    var BIRLESTIR_UZAK_SN = 0.4
    /** Portenin başlangıcı olmayan yerde başlayan nota en az bu güvende ve bu sürede (sn) olmalı (dev seçim altkümesinde seçildi). */
    var PORTE_DISI_GUVEN = 0.65
    var PORTE_DISI_SURE_SN = 0.35
    /** Bitişi sonraki notanın başına bu kadar yakınsa (sn) bağlı (legato) sayılır, araya sus konmaz. */
    var BITIS_SN = 0.20
    /**
     * Oktav katlama: çıkan nota portenin o anki notasından bu kadar (yarım ses) ya da daha tizse bir oktav indirilir
     * (çıkarıcının üst harmonik hatası; alt parti porteden altılıdan çok yukarı çıkmaz). Aşağıda yalnız oktavı aşan
     * katlanır (basta oktav aşağı bölünme olağandır).
     */
    var OKTAV_UST = 10
    /** "Kayıtta ses var" eşiği ([hizala]'daki `sesli`): porte notasının süresince ortalama etkinlik. */
    var SESLI = 0.18

    enum class Durum {
        /** Portedeki notayla aynı (perde ve başlangıç). */
        AYNI,
        /** Notadan farklı: perde ya da başlangıç portede yok. */
        FARKLI,
        /** Kayıtta ses var ama nota çıkarılamadı: portedeki nota konur, değerlendirilemedi sayılır (R-3). */
        CIKARILAMADI,
    }

    /** Önerilen alt parti notası; [guven] 0..1. */
    data class OneriNota(val nota: Note, val guven: Double, val durum: Durum) {
        val farkli: Boolean get() = durum == Durum.FARKLI
    }

    /** Hazırlayana gösterilen öneri: [notalar] alt partinin yeni notaları, [porte] karşılaştırılan notalar. */
    data class Oneri(val notalar: List<OneriNota>, val porte: List<Note>) {
        val farkSayisi: Int get() = notalar.count { it.farkli } + kaldirilan.size
        val cikarilamayan: Int get() = notalar.count { it.durum == Durum.CIKARILAMADI }
        /** Portede olup öneride karşılığı olmayan (aynı başlangıçta nota yok) notalar: alt parti orada susuyor. */
        val kaldirilan: List<Note> get() = porte.filter { p -> notalar.none { abs(it.nota.startSec - p.startSec) < EPS } }
        val yeniNotalar: List<Note> get() = notalar.map { it.nota }
    }

    private const val EPS = 1e-6

    /** Izgara noktası: zaman (eser) ve portede bir notanın başlangıcı mı. */
    data class Izgara(val t: Double, val porte: Boolean)

    /**
     * Ritim ızgarası: ölçülerin vuruşları [ALT_BOLUM]'e bölünür; portenin nota başlangıçları ve bitişleri eklenir.
     * Ölçüde vuruş bilgisi yoksa ölçü, çeyrek sayısına (yoksa 4) göre bölünür.
     */
    fun izgara(porte: List<Note>, measures: List<Measure>): List<Izgara> {
        val noktalar = HashMap<Long, Izgara>()
        fun ekle(t: Double, p: Boolean) {
            val k = kotlin.math.round(t * 1000).toLong()
            val o = noktalar[k]
            if (o == null || (p && !o.porte)) noktalar[k] = Izgara(t, p)
        }
        for (m in measures) {
            val v = if (m.beats.size >= 1) m.beats.sorted() else {
                val n = (if (m.quarters > 0) m.quarters else 4.0).let { kotlin.math.round(it).toInt().coerceAtLeast(1) }
                List(n) { m.startSec + it * (m.endSec - m.startSec) / n }
            }
            val sinirlar = (v + m.endSec).filter { it >= m.startSec - EPS && it <= m.endSec + EPS }.distinct()
            ekle(m.startSec, false)
            for (i in 0 until sinirlar.size - 1) {
                val a = sinirlar[i]; val b = sinirlar[i + 1]
                for (k in 0 until ALT_BOLUM) ekle(a + (b - a) * k / ALT_BOLUM, false)
            }
            ekle(m.endSec, false)
        }
        for (n in porte) { ekle(n.startSec, true); ekle(n.endSec, false) }
        return noktalar.values.sortedBy { it.t }
    }

    /**
     * Kayıttan çıkan notaları ([olaylar], eserin zamanında, perde notanın tonunda) portenin ritmine hizalar.
     * [sesli] (a, b): kayıtta o aralıkta ses var mı (0..1; null: bilinmiyor). Porte notasının süresince ses var ama
     * çıkan nota yoksa nota çıkarılamadı sayılır ([Durum.CIKARILAMADI]): portedeki nota konur, değerlendirilemez.
     * [perdeBul] (a, b): kayıtta o aralığın ortasındaki baskın perde (null: bilinmiyor); çıkarıcının notası vibratoyla
     * komşu yarım sese bölündüğünde perde buradan yeniden kestirilir ve bölünen parçalar birleşir.
     */
    fun hizala(
        porte: List<Note>, measures: List<Measure>, olaylar: List<CikanNota>, sesli: ((Double, Double) -> Double)? = null,
        perdeBul: ((Double, Double) -> Int?)? = null,
    ): Oneri {
        val p = porte.sortedBy { it.startSec }
        val iz = izgara(p, measures)
        if (iz.isEmpty()) return Oneri(emptyList(), p)
        val ts = DoubleArray(iz.size) { iz[it].t }
        fun yakin(t: Double): Int { var a = 0; var b = ts.size; while (a < b) { val m = (a + b) ushr 1; if (ts[m] < t) a = m + 1 else b = m }; return a.coerceIn(0, ts.size - 1) }
        fun cek(t: Double): Pair<Izgara, Double> {
            val i = yakin(t)
            var en: Izgara? = null; var enMaliyet = Double.MAX_VALUE
            var j = i
            while (j >= 0 && t - ts[j] <= CEKME_SN + PORTE_ODULU_SN) { val m = abs(t - ts[j]) - (if (iz[j].porte) PORTE_ODULU_SN else 0.0); if (m < enMaliyet) { enMaliyet = m; en = iz[j] }; j-- }
            j = i + 1
            while (j < ts.size && ts[j] - t <= CEKME_SN + PORTE_ODULU_SN) { val m = abs(t - ts[j]) - (if (iz[j].porte) PORTE_ODULU_SN else 0.0); if (m < enMaliyet) { enMaliyet = m; en = iz[j] }; j++ }
            if (en == null) { val k = if (i > 0 && abs(ts[i - 1] - t) < abs(ts[i] - t)) i - 1 else i; en = iz[k] }
            return en to abs(t - en.t)
        }
        fun porteAn(t: Double): Note? = p.lastOrNull { it.startSec <= t + EPS && it.endSec > t + EPS }

        val tek = tekSes(olaylar)
        // 2. Perde: portenin o anki notasına göre oktav katlama (çıkarıcının oktav hatası; alt parti porteden oktavdan uzak değil)
        val perdeli = tek.map { e ->
            val r = porteAn(e.basSn) ?: porteAn((e.basSn + e.sonSn) / 2)
            var m = perdeBul?.invoke(e.basSn, e.sonSn)?.takeIf { abs(it - e.midi) <= 2 } ?: e.midi
            if (r != null) { while (m - r.midi >= OKTAV_UST) m -= 12; while (r.midi - m > 12) m += 12 }
            e.copy(midi = m)
        }
        // 2b. Aynı perdede aralıksız süren parçalar (çıkarıcı uzun notayı böler) birleşir; ikinci parça portenin bir
        // başlangıcına yakınsa yeniden söylenen notadır, ayrı kalır
        val surekli = ArrayList<CikanNota>()
        for (e in perdeli) {
            val o = surekli.lastOrNull()
            if (o != null && o.midi == e.midi && e.basSn - o.sonSn < BIRLESTIR_UZAK_SN && p.none { abs(it.startSec - e.basSn) < CEKME_SN }) {
                surekli[surekli.size - 1] = o.copy(sonSn = max(o.sonSn, e.sonSn), guc = max(o.guc, e.guc))
            } else surekli += e
        }
        // 3. Başlangıçları ızgaraya çek; aynı noktaya düşenlerden ağır olan kalır
        class Aday(val e: CikanNota, val g: Izgara, val uzak: Double)
        val adaylar = LinkedHashMap<Long, Aday>()
        for (e in surekli) {
            val (g, d) = cek(e.basSn)
            val k = kotlin.math.round(g.t * 1000).toLong()
            val o = adaylar[k]
            if (o == null || e.guc * (e.sonSn - e.basSn) > o.e.guc * (o.e.sonSn - o.e.basSn)) adaylar[k] = Aday(e, g, d)
        }
        var sira = adaylar.values.sortedBy { it.g.t }
        // 4. Aynı perdeli ardışık notalar: arada portede yeni başlangıç yoksa ve boşluk kısaysa tek nota (vibratoyla bölünen ses)
        val birlesik = ArrayList<Aday>()
        for (a in sira) {
            val o = birlesik.lastOrNull()
            if (o != null && o.e.midi == a.e.midi && !a.g.porte && a.e.basSn - o.e.sonSn < BIRLESTIR_SN) {
                birlesik[birlesik.size - 1] = Aday(o.e.copy(sonSn = max(o.e.sonSn, a.e.sonSn), guc = max(o.e.guc, a.e.guc)), o.g, o.uzak)
                continue
            }
            birlesik += a
        }
        // 4b. Portenin içine düşen başlangıçlarında böl: alt parti hecede porteyi izler; aynı perdede yeniden söylenen
        // notalar çıkarıcıda tek nota olabilir (bağ portede zaten tek nota olarak durur)
        val bolunmus = ArrayList<Aday>()
        for (a in birlesik) {
            var e = a.e; var g = a.g; var u = a.uzak
            for (n in p) {
                if (n.startSec <= g.t + EN_KISA_SN || n.startSec >= e.sonSn - EN_KISA_SN) continue
                bolunmus += Aday(e.copy(sonSn = n.startSec), g, u)
                e = e.copy(basSn = n.startSec); g = Izgara(n.startSec, true); u = 0.0
            }
            bolunmus += Aday(e, g, u)
        }
        sira = bolunmus
        // 5. Bitişler: sonraki notanın başına yakınsa oraya, değilse ızgaraya
        val out = ArrayList<OneriNota>()
        val sonOlcu = measures.lastOrNull()?.endSec ?: Double.MAX_VALUE
        for ((i, a) in sira.withIndex()) {
            val bas = a.g.t
            val sonraki = sira.getOrNull(i + 1)?.g?.t
            var son = cek(a.e.sonSn).first.t
            if (sonraki != null && (son > sonraki || sonraki - a.e.sonSn < BITIS_SN)) son = sonraki
            son = min(son, sonOlcu)
            if (son - bas < EN_KISA_SN) {
                // Ritmi ızgarada kaybolan çok kısa nota: bir sonraki ızgara noktasına uzat (sonraki notayı aşmadan)
                val j = yakin(bas + EPS).let { if (ts[it] <= bas + EPS) it + 1 else it }
                son = min(ts.getOrElse(j) { bas }, sonraki ?: Double.MAX_VALUE)
                if (son - bas < EN_KISA_SN / 2) continue
            }
            val ayni = p.any { it.midi == a.e.midi && abs(it.startSec - bas) < EPS }
            val guven = (a.e.guc / 0.6).coerceIn(0.0, 1.0) * (1.0 - (a.uzak / (2 * CEKME_SN)).coerceIn(0.0, 0.5))
            // Portenin başlangıcı olmayan yerde başlayan zayıf ya da kısa nota çıkarıcının hatasıdır (alt parti hecede porteyi izler)
            if (!a.g.porte && (guven < PORTE_DISI_GUVEN || son - bas < PORTE_DISI_SURE_SN)) continue
            out += OneriNota(nota(p, measures, a.e.midi, bas, son), guven, if (ayni) Durum.AYNI else Durum.FARKLI)
        }
        // 6. Kayıtta ses olduğu hâlde karşılığı çıkmayan porte notaları: çıkarılamadı (portedeki nota, değerlendirilemez)
        if (sesli != null) for (n in p) {
            val kapli = out.sumOf { o -> max(0.0, min(o.nota.endSec, n.endSec) - max(o.nota.startSec, n.startSec)) }
            if (kapli > 0.5 * n.durationSec) continue
            if (sesli(n.startSec, n.endSec) < SESLI) continue
            if (out.any { it.nota.startSec < n.endSec - EPS && it.nota.endSec > n.startSec + EPS && abs(it.nota.startSec - n.startSec) < EPS }) continue
            // Çakışan önerilen notaları porte notasının başında kes
            for (k in out.indices) { val o = out[k].nota; if (o.startSec < n.startSec - EPS && o.endSec > n.startSec + EPS) out[k] = out[k].copy(nota = o.copy(durationSec = n.startSec - o.startSec)) }
            val son = out.filter { it.nota.startSec > n.startSec + EPS }.minOfOrNull { it.nota.startSec }?.let { min(it, n.endSec) } ?: n.endSec
            if (son - n.startSec < EN_KISA_SN / 2) continue
            out += OneriNota(n.copy(durationSec = son - n.startSec), 0.0, Durum.CIKARILAMADI)
        }
        out.sortBy { it.nota.startSec }
        return Oneri(out.mapIndexed { i, o -> o.copy(nota = o.nota.copy(chordGroup = i + 1)) }, p)
    }

    /** Tek ses: üst üste binen çıkan notalardan ağır olan (güç × süre) kalır, öbürünün örtüşen kısmı kesilir. */
    fun tekSes(olaylar: List<CikanNota>): List<CikanNota> {
        val tek = ArrayList<CikanNota>()
        for (e in olaylar.filter { it.sonSn > it.basSn }.sortedBy { it.basSn }) {
            val o = tek.lastOrNull()
            if (o != null && e.basSn < o.sonSn - 0.03) {
                val eAgir = e.guc * (e.sonSn - e.basSn); val oAgir = o.guc * (o.sonSn - o.basSn)
                if (e.sonSn <= o.sonSn && eAgir < oAgir) continue // gölge (üst harmonik, kısa sıçrama)
                if (e.basSn - o.basSn < 0.05 && eAgir < oAgir) continue // aynı anda başlayan zayıf ses (oktav, harmonik)
                tek[tek.size - 1] = o.copy(sonSn = e.basSn)
            }
            tek += e
        }
        return tek.filter { it.sonSn - it.basSn > 0.03 }
    }

    /** Ritim eşlemesinin ayarları: porte notası atlama cezası, çıkan nota atlama cezası, hız değişimi cezaları. */
    var RITIM_ATLA_PORTE = 0.6
    var RITIM_ATLA_CIKAN = 0.25
    var RITIM_YEREL = 4.0
    var RITIM_GENEL = 1.0
    var RITIM_PERDE = 1.5
    var RITIM_BITISIK_SN = 0.04
    /**
     * İki eşleşme arasında en çok kaç porte başlangıcı ([RITIM_PENCERE_PORTE] − 1) ve çıkan nota ([RITIM_PENCERE_CIKAN] − 1)
     * atlanabilir. Aynı perdede yeniden söylenen notalar çıkarıcıda tek uzun nota olunca birkaç porte başlangıcı birden
     * atlanır; pencere dar kalırsa eşleme bir nota kayar.
     */
    var RITIM_PENCERE_PORTE = 8
    var RITIM_PENCERE_CIKAN = 12

    /** Ritim eşlemesi: [puan] ve eşleşen başlangıçlar (kayıt zamanı → porte zamanı), artan. */
    data class RitimEsleme(val puan: Double, val capalar: List<Pair<Double, Double>>)

    /**
     * Alt parti portenin ritmini izler: kayıttan çıkan başlangıçlar ([cikan], kayıt zamanı ve tonu) portenin
     * başlangıçlarıyla ([porte]) eşlenir (dinamik programlama). Her eşleşme 1 puan, perde de aynıysa (kayıt [yarimSes]
     * kayık) +[RITIM_PERDE]; atlanan porte ve çıkan notalar cezalı; iki eşleşme arasındaki hız (kayıt sn / porte sn)
     * öncekinden ([RITIM_YEREL]) ve [hiz0]'dan ([RITIM_GENEL]) saptıkça log oranıyla cezalı. Kaydın başında ve sonunda
     * çıkan notalar cezasız atlanır (sessizlik, gürültü). Alt partinin ayrıldığı pasajlarda perde tutmaz ama ritim tutar.
     */
    fun ritimEsle(porte: List<Note>, cikan: List<CikanNota>, yarimSes: Int, hiz0: Double): RitimEsleme {
        val pS = porte.map { it.startSec }.distinct().sorted()
        val pM = pS.map { t -> porte.filter { abs(it.startSec - t) < EPS }.map { it.midi }.toSet() }
        // Aynı perdede aralıksız süren parçalar (çıkarıcı uzun notayı vibrato ya da nefesle böler) ritimde tek başlangıçtır;
        // aynı perdede yeniden söylenen nota porte atlaması olarak ödenir
        val e = ArrayList<CikanNota>()
        for (x in cikan.sortedBy { it.basSn }) {
            val o = e.lastOrNull()
            if (o != null && o.midi == x.midi && x.basSn - o.sonSn < RITIM_BITISIK_SN) e[e.size - 1] = o.copy(sonSn = max(o.sonSn, x.sonSn)) else e += x
        }
        val n = pS.size; val m = e.size
        if (n == 0 || m == 0 || hiz0 <= 0) return RitimEsleme(Double.NEGATIVE_INFINITY, emptyList())
        val GI = RITIM_PENCERE_PORTE; val GJ = RITIM_PENCERE_CIKAN
        val skor = Array(n) { DoubleArray(m) { Double.NEGATIVE_INFINITY } }
        val oran = Array(n) { DoubleArray(m) }
        val geri = Array(n) { IntArray(m) { -1 } }
        fun taban(i: Int, j: Int) = 1.0 + if ((e[j].midi - yarimSes) in pM[i]) RITIM_PERDE else 0.0
        val lh0 = kotlin.math.ln(hiz0)
        for (i in 0 until n) for (j in 0 until m) {
            var en = taban(i, j) - RITIM_ATLA_PORTE * i
            var enOran = hiz0; var enGeri = -1
            for (a in maxOf(0, i - GI) until i) for (b in maxOf(0, j - GJ) until j) {
                val s0 = skor[a][b]; if (s0 == Double.NEGATIVE_INFINITY) continue
                val ds = pS[i] - pS[a]; val dr = e[j].basSn - e[b].basSn
                if (ds <= 0 || dr <= 0.02) continue
                val h = dr / ds; val lh = kotlin.math.ln(h)
                val ceza = RITIM_YEREL * abs(lh - kotlin.math.ln(oran[a][b])) + RITIM_GENEL * abs(lh - lh0) +
                    RITIM_ATLA_PORTE * (i - a - 1) + RITIM_ATLA_CIKAN * (j - b - 1)
                val v = s0 + taban(i, j) - ceza
                if (v > en) { en = v; enOran = h; enGeri = a * m + b }
            }
            skor[i][j] = en; oran[i][j] = enOran; geri[i][j] = enGeri
        }
        var bi = -1; var bj = -1; var best = Double.NEGATIVE_INFINITY
        for (i in 0 until n) for (j in 0 until m) { val v = skor[i][j] - RITIM_ATLA_PORTE * (n - 1 - i); if (v > best) { best = v; bi = i; bj = j } }
        val cap = ArrayList<Pair<Double, Double>>()
        var i = bi; var j = bj
        while (i >= 0 && j >= 0) {
            cap += e[j].basSn to pS[i]
            val g = geri[i][j]; if (g < 0) break
            i = g / m; j = g % m
        }
        cap.reverse()
        return RitimEsleme(best, cap)
    }

    private fun nota(porte: List<Note>, measures: List<Measure>, midi: Int, bas: Double, son: Double): Note {
        val m = measures.lastOrNull { it.startSec <= bas + EPS }?.index ?: 1
        val soz = porte.firstOrNull { abs(it.startSec - bas) < EPS }?.lyric
        return Note(midi, bas, son - bas, m, soz, 0)
    }

    /** Yönde sayılan en küçük perde farkı (yarım ses): ±1 söyleme hatasıdır, bölünme değil. */
    var YON_EN_AZ = 2
    /** Yön için en az bu kadar farklı nota gerekir (sayı ve çıkan notalara oranı; altı söyleme ya da çıkarma hatasıdır). */
    var YON_NOTA = 2
    var YON_PAY = 0.06

    /**
     * Kaydın referansa göre yönü (yarım ses): çıkan her notanın başladığı anda referansta süren notayla farkı; yalnız
     * |fark| ≥ [YON_EN_AZ] olan notalar, süreyle ağırlıklı ortalama. Pozitif: kayıt tiz (1. alt parti, üst ses); negatif:
     * pes (2. alt parti). Farklı nota [YON_NOTA]'dan azsa 0 (ayırt edilemiyor). [referans]: porte ya da öbür alt partinin
     * notaları; [cikan]: kaydın hizalanmış notaları.
     */
    fun yon(referans: List<Note>, cikan: List<Note>): Double {
        var top = 0.0; var w = 0.0; var n = 0
        for (c in cikan) {
            val t = c.startSec + 0.02
            val r = referans.lastOrNull { it.startSec <= t && it.endSec > t } ?: continue
            val d = (c.midi - r.midi).coerceIn(-12, 12)
            if (abs(d) < YON_EN_AZ) continue
            top += d * c.durationSec; w += c.durationSec; n++
        }
        return if (n < maxOf(YON_NOTA, kotlin.math.ceil(YON_PAY * cikan.size).toInt()) || w <= 0) 0.0 else top / w
    }

    /** [yon]'dan öneri: 1 (üst), 2 (alt) ya da null (ayırt edilemiyor). */
    fun oneriNo(yon: Double): Int? = when { yon > 0.0 -> 1; yon < 0.0 -> 2; else -> null }

    /** Çıkan notaların [hat] ile aynı olan payı (perde aynı, başlangıç ±50 ms). */
    fun benzerlik(hat: List<Note>, cikan: List<Note>): Double {
        if (cikan.isEmpty()) return 0.0
        return cikan.count { c -> hat.any { it.midi == c.midi && abs(it.startSec - c.startSec) <= 0.05 } }.toDouble() / cikan.size
    }

    /** Benzerlik farkı bundan küçükse iki alt parti bu kayıtta ayırt edilemez sayılır, yöne bakılır. */
    var BENZERLIK_FARKI = 0.05

    /**
     * Kayıttan (ya da ortak notalı) alt partili grupta kaydın hangi alt partiye ait olduğu: kaydın çıkan notaları bir alt
     * partiye belirgin daha çok benziyorsa o; benzerlik dengedeyse (iki alt parti henüz aynı, ya da kayıt ikisinden de
     * ayrılıyor) yön: 1. alt partiden tizse 1, pesse 2. Dönen: (1/2 ya da null, yön).
     */
    fun oneriNo(hat1: List<Note>, hat2: List<Note>, cikan: List<Note>): Pair<Int?, Double> {
        val b1 = benzerlik(hat1, cikan); val b2 = benzerlik(hat2, cikan)
        if (abs(b1 - b2) >= BENZERLIK_FARKI) return (if (b1 > b2) 1 else 2) to (b1 - b2)
        val y1 = yon(hat1, cikan); val y2 = yon(hat2, cikan)
        // İki hat aynıysa y1 = y2; değilse kayıt üst hattan da tizse 1, alt hattan da pesse 2
        val y = when { y1 > 0 && y2 >= 0 -> y1; y2 < 0 && y1 <= 0 -> y2; else -> 0.0 }
        return oneriNo(y) to y
    }

    /**
     * Hazırlayan kabul etti: [lineId] alt partisinin notaları [notalar] olur; grubun iki alt partisinin yolu
     * [AltPartiYolu.KAYIT] olur (grup tutarlı kalsın, [AltParti.dogrula]). Alt parti değilse eser değişmeden döner.
     */
    fun kabulEt(score: Score, lineId: String, notalar: List<Note>): Score {
        val l = score.lines.firstOrNull { it.id == lineId } ?: return score
        val g = l.altParti?.grup ?: return score
        return score.copy(lines = score.lines.map {
            when {
                it.id == lineId -> it.copy(notes = notalar.sortedBy { n -> n.startSec }, altParti = it.altParti!!.copy(yol = AltPartiYolu.KAYIT))
                it.altParti?.grup == g -> it.copy(altParti = it.altParti.copy(yol = AltPartiYolu.KAYIT))
                else -> it
            }
        })
    }

    /** Porte görünümü için fark türü. */
    enum class FarkTuru { AYNI, DEGISEN, EKLENEN, KALDIRILAN, CIKARILAMADI }

    /** Bir porte farkı: [eski] portedeki nota (yoksa null), [yeni] önerilen nota (yoksa null). */
    data class Fark(val tur: FarkTuru, val eski: Note?, val yeni: Note?, val guven: Double)

    /**
     * Önerinin porte farkları, zaman sırasıyla: aynı başlangıçlı porte notası varsa AYNI ya da DEGISEN (perde ya da süre),
     * yoksa EKLENEN; önerinin susan yerleri KALDIRILAN; çıkarılamayanlar CIKARILAMADI.
     */
    fun farklar(o: Oneri): List<Fark> {
        val out = ArrayList<Fark>()
        for (n in o.notalar) {
            val eski = o.porte.firstOrNull { abs(it.startSec - n.nota.startSec) < EPS }
            val tur = when {
                n.durum == Durum.CIKARILAMADI -> FarkTuru.CIKARILAMADI
                eski == null -> FarkTuru.EKLENEN
                eski.midi == n.nota.midi && abs(eski.durationSec - n.nota.durationSec) < 0.02 -> FarkTuru.AYNI
                else -> FarkTuru.DEGISEN
            }
            out += Fark(tur, eski, n.nota, n.guven)
        }
        for (k in o.kaldirilan) out += Fark(FarkTuru.KALDIRILAN, k, null, 1.0)
        return out.sortedBy { (it.yeni ?: it.eski)!!.startSec }
    }
}
