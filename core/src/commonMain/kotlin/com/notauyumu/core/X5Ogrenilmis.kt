package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.tanh

/**
 * X5 aile 2 (bayrak [X5Yontem.q]; ön-kayıt `docs/olcumler/x5-aile-2-onkayit.md`): hızlı notanın (< [HIZLI_SN]) kararı
 * öğrenilmiş küçük bir sınıflandırıcıdan: doğru / hatalı / değerlendirilemez. Yavaş notalar [Scorer]'da kaldığı gibi.
 *
 * Girdi Scorer'a verilen ölçümlerdir; yalnız güvenilir (kapıdan geçmiş, R-5) kareler kullanılır, hiçbir kare hedefe göre
 * seçilmez, atılmaz ya da taşınmaz (Y-1); ölçüm katmanı değişmez. Notanın penceresi yazılı (çalınan) başından sonuna.
 * Tek hedefli özellik d = ölçülen merkez (sesli karelerin ortancası) − yazılı perde (cent); modele d'nin genel ton kaymasına
 * (komşuların d ortancası) göre farkı ve komşuların aynı farkı girer. Öbür özellikler hedefsiz: notanın kendi kare
 * dağılımı (yayılım, kararlı kare oranı, baş/son − orta), sesli/güvenilir oran, komşuların ÖLÇÜLEN perdeleri ve ölçülen
 * aralıklar, yazılı aralığın yönü ve büyüklüğü (yazılı mutlak perde girmez), süre.
 *
 * Ağırlıklar [X5OgrenilmisAgirlik] (üreten: `scripts/x5q_ogren.py`; kaynak `scripts/x5q_model.json`). Özellik dökümü
 * (eğitim) aynı [ozellikler] fonksiyonuyla (`X5QOzellikTest`).
 */
object X5Ogrenilmis {
    /** Bu süreden (sn, yazılı/çalınan) kısa nota hızlı sayılır (X5 ölçütleriyle aynı). */
    const val HIZLI_SN = 0.25
    /** Genel ton kayması için iki yanda bakılan nota sayısı. */
    const val TON_KOMSU = 4
    const val KIRP = 1500.0
    const val KARARLI_CENT = 30.0
    const val KALINTI_CENT = 50.0

    val OZELLIK_ADLARI: List<String> = listOf(
        "d_rel", "abs_rel", "abs_rel_300", "oktav_uzak", "ton",
        "onceki1", "onceki1_var", "sonraki1", "sonraki1_var", "onceki2", "sonraki2",
        "yazili_aralik_once", "yazili_aralik_sonra", "olculen_aralik_once", "olculen_aralik_sonra",
        "aralik_hata_once", "aralik_hata_sonra", "yon_once", "yon_sonra",
        "log_sesli", "sesli_oran", "guvenilir_oran", "iqr", "mad", "kararli_oran", "bas_orta", "son_orta",
        "kalinti_once", "erken_sonra", "sure_100ms", "orta_d",
    )
    val N_OZ: Int get() = OZELLIK_ADLARI.size

    enum class Karar { DOGRU, HATALI, DEG_YOK }

    /** Bir notanın penceresindeki ölçüm özeti. [c]: güvenilir sesli karelerin yazılıya göre sapması (cent), zaman sırasıyla. */
    class NotaOlcumu(val tum: Int, val guvenilir: Int, val kapandi: Int, val t: DoubleArray, val c: DoubleArray) {
        val d: Double? = if (c.isEmpty()) null else ortanca(c).coerceIn(-KIRP, KIRP)
    }

    private fun ortanca(x: DoubleArray): Double { val s = x.sortedArray(); return s[s.size / 2] }
    private fun ortancaVeya(x: List<Double>): Double? = if (x.isEmpty()) null else x.sorted()[x.size / 2]

    private fun altSinir(z: DoubleArray, t: Double): Int {
        var lo = 0; var hi = z.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (z[m] < t) lo = m + 1 else hi = m }
        return lo
    }

    /** Notaların (zaman sırası) ölçüm özetleri; [samples] zamana göre sıralı. */
    fun olcumler(notes: List<Note>, samples: List<PitchSample>): List<NotaOlcumu> {
        val z = DoubleArray(samples.size) { samples[it].timeSec }
        return notes.map { n ->
            val a = altSinir(z, n.startSec); val b = altSinir(z, n.endSec)
            var g = 0; var k = 0
            val tt = ArrayList<Double>(); val cc = ArrayList<Double>()
            for (j in a until b) {
                val p = samples[j]
                if (p.kapandi) k++
                if (!p.guvenilir) continue
                g++
                val m = p.midi ?: continue
                tt += p.timeSec; cc += (m - n.midi) * 100.0
            }
            NotaOlcumu(b - a, g, k, tt.toDoubleArray(), cc.toDoubleArray())
        }
    }

    /** Hızlı mı (q'nun karar verdiği nota): kısa ve akor grubunda tek. */
    fun hizliMi(notes: List<Note>, i: Int): Boolean =
        notes[i].durationSec < HIZLI_SN && notes.count { it.chordGroup == notes[i].chordGroup } == 1

    /**
     * Her nota için özellik vektörü ([OZELLIK_ADLARI] sırasıyla); hızlı olmayan ya da penceresinde güvenilir sesli kare
     * olmayan notada null. [notes] zaman sırasıyla, [samples] zamana göre sıralı.
     */
    fun ozellikler(notes: List<Note>, samples: List<PitchSample>, olc: List<NotaOlcumu> = olcumler(notes, samples)): List<DoubleArray?> =
        notes.indices.map { i -> if (!hizliMi(notes, i)) null else ozellik(notes, olc, i) }

    private fun ozellik(notes: List<Note>, olc: List<NotaOlcumu>, i: Int): DoubleArray? {
        val o = olc[i]
        val d = o.d ?: return null
        fun dj(j: Int): Double? = if (j in notes.indices) olc[j].d else null
        val ton = ortancaVeya((i - TON_KOMSU..i + TON_KOMSU).filter { it != i }.mapNotNull { dj(it) }) ?: 0.0
        val rel = (d - ton).coerceIn(-KIRP, KIRP)
        fun komsuRel(j: Int) = dj(j)?.let { (it - ton).coerceIn(-KIRP, KIRP) }
        fun yazili(j: Int): Double? = if (j in notes.indices) ((notes[i].midi - notes[j].midi) * 100.0).let { if (j > i) -it else it }.coerceIn(-1200.0, 1200.0) else null
        // önce: w_i − w_{i−1}; sonra: w_{i+1} − w_i
        val yOnce = yazili(i - 1); val ySonra = yazili(i + 1)
        val dOnce = dj(i - 1); val dSonra = dj(i + 1)
        val hOnce = dOnce?.let { (d - it).coerceIn(-KIRP, KIRP) }
        val hSonra = dSonra?.let { (it - d).coerceIn(-KIRP, KIRP) }
        val mOnce = if (yOnce != null && hOnce != null) yOnce + hOnce else null
        val mSonra = if (ySonra != null && hSonra != null) ySonra + hSonra else null
        fun yon(w: Double?, m: Double?): Double = when {
            w == null || m == null -> 0.0
            w == 0.0 -> if (abs(m) < 50.0) 1.0 else -1.0
            m * w > 0 && abs(m) >= 50.0 -> 1.0
            else -> -1.0
        }
        val c = o.c
        val sirali = c.sortedArray()
        val q1 = sirali[(sirali.size - 1) / 4]; val q3 = sirali[(3 * (sirali.size - 1)) / 4]
        val mad = ortanca(DoubleArray(c.size) { abs(c[it] - d) })
        val kararli = c.count { abs(it - d) <= KARARLI_CENT }.toDouble() / c.size
        val n = notes[i]
        val dur = n.durationSec
        fun bolge(a: Double, b: Double): Double? {
            val v = c.indices.filter { o.t[it] >= n.startSec + a * dur && o.t[it] < n.startSec + b * dur }.map { c[it] }
            return ortancaVeya(v)
        }
        val orta = bolge(0.25, 0.75) ?: d
        val bas = bolge(0.0, 0.25)?.let { (it - orta).coerceIn(-KIRP, KIRP) } ?: 0.0
        val son = bolge(0.75, 1.0)?.let { (it - orta).coerceIn(-KIRP, KIRP) } ?: 0.0
        // önceki / sonraki notanın ölçülen merkezi, bu notanın yazılısına göre (cent): (w_j − w_i)·100 + d_j
        val oncekiMerkez = if (yOnce != null && dOnce != null) dOnce - yOnce else null
        val sonrakiMerkez = if (ySonra != null && dSonra != null) dSonra + ySonra else null
        val kalinti = oncekiMerkez?.let { m -> c.count { abs(it - m) <= KALINTI_CENT }.toDouble() / c.size } ?: 0.0
        val erken = sonrakiMerkez?.let { m -> c.count { abs(it - m) <= KALINTI_CENT }.toDouble() / c.size } ?: 0.0
        return doubleArrayOf(
            rel, abs(rel), min(abs(rel), 300.0), min(abs(abs(rel) - 1200.0), 600.0), ton.coerceIn(-200.0, 200.0),
            komsuRel(i - 1) ?: 0.0, if (dOnce != null) 1.0 else 0.0, komsuRel(i + 1) ?: 0.0, if (dSonra != null) 1.0 else 0.0,
            komsuRel(i - 2) ?: 0.0, komsuRel(i + 2) ?: 0.0,
            yOnce ?: 0.0, ySonra ?: 0.0, mOnce ?: 0.0, mSonra ?: 0.0, hOnce ?: 0.0, hSonra ?: 0.0, yon(yOnce, mOnce), yon(ySonra, mSonra),
            ln(1.0 + c.size), c.size.toDouble() / o.guvenilir, if (o.tum > 0) o.guvenilir.toDouble() / o.tum else 0.0,
            (q3 - q1).coerceAtMost(KIRP), mad.coerceAtMost(KIRP), kararli, bas, son,
            kalinti, erken, dur * 10.0, (orta - d).coerceIn(-KIRP, KIRP),
        )
    }

    /** P(hatalı) ([X5OgrenilmisAgirlik]: standartlaştırma + tek gizli katman tanh, ya da gizli yoksa lojistik). */
    fun olasilik(x: DoubleArray, w: X5OgrenilmisAgirlik.Model = X5OgrenilmisAgirlik.MODEL): Double {
        require(x.size == w.ort.size) { "X5 q: özellik sayısı ${x.size}, model ${w.ort.size}" }
        val z = DoubleArray(x.size) { (x[it] - w.ort[it]) / w.olcek[it] }
        val s = if (w.gizli == 0) {
            var a = w.b2; for (k in z.indices) a += w.w2[k] * z[k]; a
        } else {
            var a = w.b2
            for (h in 0 until w.gizli) {
                var u = w.b1[h]
                for (k in z.indices) u += w.w1[h * z.size + k] * z[k]
                a += w.w2[h] * tanh(u)
            }
            a
        }
        return 1.0 / (1.0 + exp(-s))
    }

    fun karar(p: Double, w: X5OgrenilmisAgirlik.Model = X5OgrenilmisAgirlik.MODEL): Karar = when {
        p >= w.tHi -> Karar.HATALI
        p <= w.tLo -> Karar.DOGRU
        else -> Karar.DEG_YOK
    }

    /**
     * [Scorer.evaluate] sonuçlarında hızlı notaların kararını değiştirir ([X5Yontem.q]). [notes] puanlanan notalar (zaman
     * sırası), [samples] sıralı ölçümler. Dönen liste: yavaş notaların sonucu aynen, hızlı notalarınki sınıflandırıcıdan.
     */
    fun uygula(notes: List<Note>, samples: List<PitchSample>, results: List<NoteResult>, w: X5OgrenilmisAgirlik.Model = X5OgrenilmisAgirlik.MODEL): List<NoteResult> {
        val sirali = notes.sortedBy { it.startSec }
        val olc = olcumler(sirali, samples)
        val oz = ozellikler(sirali, samples, olc)
        val yeni = HashMap<Note, NoteResult>()
        val eski = results.associateBy { it.note }
        for (i in sirali.indices) {
            if (!hizliMi(sirali, i)) continue
            val n = sirali[i]; val o = olc[i]; val x = oz[i]
            // Özelliksiz (penceresinde güvenilir sesli kare yok): Scorer'ın sonucu kalır (ön-kayıt sapması 1); o da yoksa gri
            if (x == null && n in eski) continue
            yeni[n] = if (x == null) {
                val neden = if (o.kapandi > 0 && o.kapandi * 2 >= o.tum) NedenKodu.DEG_YOK_ARKAPLAN else NedenKodu.DEG_YOK_KISA
                NoteResult(n, 0.0, null, 0.0, evaluated = false, kisaBirim = true, neden = neden)
            } else {
                val sesli = o.c.size.toDouble() / maxOf(1, o.guvenilir)
                val ort = o.c.average()
                when (karar(olasilik(x, w), w)) {
                    Karar.DOGRU -> NoteResult(n, 1.0, ort, sesli, medyanSapma = x[0], kisaBirim = true, neden = NedenKodu.DOGRU)
                    Karar.HATALI -> NoteResult(n, 0.0, ort, sesli, medyanSapma = x[0], kisaBirim = true,
                        neden = if (abs(x[0]) > 600.0) NedenKodu.HATA_OKTAV else NedenKodu.HATA_PERDE)
                    Karar.DEG_YOK -> NoteResult(n, 0.0, ort, sesli, evaluated = false, medyanSapma = x[0], kisaBirim = true, neden = NedenKodu.DEG_YOK_BELIRSIZ)
                }
            }
        }
        val out = ArrayList<NoteResult>(results.size + yeni.size)
        val goruldu = HashSet<Note>()
        for (r in results) { out += yeni[r.note] ?: r; goruldu += r.note }
        for ((n, r) in yeni) if (n !in goruldu) out += r
        return out.sortedBy { it.note.startSec }
    }
}
