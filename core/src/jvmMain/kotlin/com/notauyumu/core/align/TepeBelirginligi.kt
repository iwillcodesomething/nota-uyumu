package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * EK3 X4 (C) tur 2: nota bilgili tepe belirginliği. Bir partinin notası söyleniyorsa, harmoniklerinin (h·f0) çevresinde
 * (vibrato payıyla ±[TEPE_C] cent) tayfta bir tepe vardır; söylenmiyorsa orada yalnız yankı ve gürültü kalır. Ölçü,
 * yalnız "temiz" harmoniklerde alınır: o anda başka partilerin hiçbir harmoniği tepe bandına [ESIK_C] centten yakın
 * değil (sızıntı yok). Tepe / halka oranı (dB): tepe = bandın en büyük genliği, halka = [HALKA_IC_C]..[HALKA_DIS_C]
 * centteki (başka partinin harmoniğine yakın kutular hariç) genliklerin ortancası. Basic Pitch'ten ve ayırmadan
 * bağımsızdır.
 *
 * Ayarlar dev kümesinin (scripts/e2_parti_uret.py --dev 72) çift yarısında seçildi (E2PartiTest, E2_YARI=cift):
 * ESIK_C 160 / 220 / 260, TEPE_C 80 / 100, ES_PAY_SN 0,1 / 0,3 / 0,5, notadan önce biten notalar için ayrı yankı
 * penceresi (0,8 / 1,2 sn; iyileştirmedi), çift sayıda notada ortanca (üst / ortalama / alt).
 */
object TepeBelirginligi {
    var PENCERE = 4096
    var HOP = 512
    var H_EN_FAZLA = 8
    var F_EN_AZ = 100.0
    var F_EN_FAZLA = 5000.0
    var TEPE_C = 100.0
    var ESIK_C = 220.0
    var HALKA_IC_C = 160.0
    var HALKA_DIS_C = 320.0
    var EN_KISA_SN = 0.2
    /** Eşzamanlı sayılan öbür notalar: notanın çevresinde bu kadar (sn; yankı kuyruğu payı). */
    var ES_PAY_SN = 0.3

    /** Ölçüm testleri için: "AD=değer,..." ile ayar (ör. E2_TEPE ortam değişkeni). */
    fun ayarla(s: String) {
        for (p in s.split(',').map { it.trim() }.filter { it.isNotEmpty() }) {
            val (a, d) = p.split('=')
            when (a) {
                "TEPE_C" -> TEPE_C = d.toDouble(); "ESIK_C" -> ESIK_C = d.toDouble(); "HALKA_IC_C" -> HALKA_IC_C = d.toDouble()
                "HALKA_DIS_C" -> HALKA_DIS_C = d.toDouble(); "ES_PAY_SN" -> ES_PAY_SN = d.toDouble(); "H_EN_FAZLA" -> H_EN_FAZLA = d.toInt()
                "PENCERE" -> PENCERE = d.toInt(); "EN_KISA_SN" -> EN_KISA_SN = d.toDouble()
                else -> error("bilinmeyen tepe ayarı $a")
            }
        }
    }

    /**
     * [db]: temiz harmonikli notaların nota başına ortalama tepe/halka oranının (dB) ortancası (çift sayıda notada iki
     * ortanın ortalaması; üst orta değer iki notada en büyüğü olur); [nota]: o nota sayısı.
     */
    data class Olcu(val db: Double, val nota: Int, val notalar: List<NotaTepe> = emptyList())

    /** Bir notanın ölçüsü (tanı ve ölçüm testleri için): başlangıç (sn), perde, tepe/halka (dB). */
    data class NotaTepe(val sn: Double, val midi: Int, val db: Double)

    private fun hz(m: Int) = 440.0 * 2.0.pow((m - 69) / 12.0)
    private fun cent(a: Double, b: Double) = 1200 * ln(a / b) / ln(2.0)

    /** Bir notanın temiz harmoniği: tepe bandının ve halkanın kutuları (kareden bağımsız). */
    private class Harmonik(val tepe: IntArray, val halka: IntArray)
    private class Is(val parti: String, val k0: Int, val k1: Int, val harm: List<Harmonik>, val sn: Double, val midi: Int) { var top = 0.0; var say = 0 }

    /**
     * Ses partileri başına ölçü ([eser] kayıt zamanında). Temiz harmoniği olmayan partinin ölçüsü yoktur. Tayf kareleri
     * zaman sırasıyla bir kez hesaplanır (uzun kayıtta da bellek bir kare kadar). [kaymaC] ≠ 0: denetim ölçüsü (tanı), notalar
     * bu kadar cent kaydırılmış; kimsenin söylemediği perdelerin taban değeri (gerçek kayıtlarda 0–3 dB).
     */
    fun olc(ses: FloatArray, sr: Int, eser: Score, kaymaC: Double = 0.0): Map<String, Olcu> {
        val n = PENCERE; val nk = n / 2 + 1; val df = sr.toDouble() / n
        fun kare(t: Double) = ((t * sr) / HOP).toInt()
        val nf = ses.size / HOP
        val isler = ArrayList<Is>()
        val sesler = eser.lines.filter { !it.accompaniment && it.notes.isNotEmpty() }
        for (l in sesler) {
            val digerleri = eser.lines.filter { it.id != l.id }.flatMap { it.notes }
            for (nt in l.notes) {
                if (nt.durationSec < EN_KISA_SN) continue
                val es = digerleri.filter { it.startSec < nt.endSec + ES_PAY_SN && nt.startSec < it.endSec + ES_PAY_SN }
                if (es.any { it.midi == nt.midi && it.startSec < nt.endSec + 0.1 && nt.startSec < it.endSec + 0.1 }) continue
                val f0 = hz(nt.midi) * 2.0.pow(kaymaC / 1200)
                val digerKism = ArrayList<Double>()
                // Denetim ölçüsü (kaymaC ≠ 0): kaydırılmış perde, partinin kendi (kaydırılmamış) notalarından da uzak olmalı
                val kendi = if (kaymaC == 0.0) emptyList() else l.notes.filter { it.startSec < nt.endSec + ES_PAY_SN && nt.startSec < it.endSec + ES_PAY_SN }
                for (m in es + kendi) { val fm = hz(m.midi); var j = 1; while (j * fm < F_EN_FAZLA * 1.3) { digerKism += j * fm; j++ } }
                val harm = ArrayList<Harmonik>()
                for (h in 1..H_EN_FAZLA) {
                    val fh = h * f0
                    if (fh < F_EN_AZ || fh > F_EN_FAZLA) continue
                    if (digerKism.any { abs(cent(it, fh)) < ESIK_C || abs(it - fh) < 3 * df }) continue
                    val tr = maxOf(fh * (2.0.pow(TEPE_C / 1200) - 1), 1.5 * df)
                    val hi = maxOf(fh * (2.0.pow(HALKA_IC_C / 1200) - 1), 3 * df)
                    val hd = maxOf(fh * (2.0.pow(HALKA_DIS_C / 1200) - 1), 6 * df)
                    val tepe = (((fh - tr) / df).toInt()..((fh + tr) / df).toInt() + 1).filter { k -> k in 0 until nk && abs(k * df - fh) <= tr }
                    val halka = (((fh - hd) / df).toInt()..((fh + hd) / df).toInt() + 1).filter { k ->
                        val d = abs(k * df - fh); val fk = k * df
                        k in 0 until nk && d >= hi && d <= hd && digerKism.none { abs(it - fk) < maxOf(2 * df, fk * (2.0.pow(TEPE_C / 1200) - 1)) }
                    }
                    if (halka.size >= 2 && tepe.isNotEmpty()) harm += Harmonik(tepe.toIntArray(), halka.toIntArray())
                }
                if (harm.isEmpty()) continue
                val k0 = maxOf(0, kare(nt.startSec + 0.08)); val k1 = minOf(nf - 1, kare(nt.endSec - 0.05))
                if (k1 >= k0) isler += Is(l.id, k0, k1, harm, nt.startSec, nt.midi)
            }
        }
        val notaDb = LinkedHashMap<String, ArrayList<NotaTepe>>()
        if (isler.isNotEmpty()) {
            val fft = Fft(n)
            val pen = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) }
            val re = DoubleArray(n); val im = DoubleArray(n)
            val sp = FloatArray(nk)
            val sirali = isler.sortedBy { it.k0 }
            val acik = ArrayList<Is>()
            var j = 0
            var halka = FloatArray(16)
            for (f in 0 until nf) {
                while (j < sirali.size && sirali[j].k0 <= f) acik += sirali[j++]
                acik.removeAll { it.k1 < f }
                if (acik.isEmpty()) { if (j >= sirali.size) break else continue }
                val o = f * HOP - n / 2
                for (i in 0 until n) { val q = o + i; re[i] = if (q in ses.indices) ses[q] * pen[i] else 0.0; im[i] = 0.0 }
                fft.transform(re, im)
                for (k in 0 until nk) sp[k] = sqrt(re[k] * re[k] + im[k] * im[k]).toFloat()
                for (a in acik) for (h in a.harm) {
                    var tepe = 0f
                    for (k in h.tepe) tepe = maxOf(tepe, sp[k])
                    if (halka.size < h.halka.size) halka = FloatArray(h.halka.size)
                    for (x in h.halka.indices) halka[x] = sp[h.halka[x]]
                    java.util.Arrays.sort(halka, 0, h.halka.size)
                    val ort = halka[h.halka.size / 2].toDouble()
                    a.top += 20 * log10((tepe + 1e-9) / (ort + 1e-9)); a.say++
                }
            }
            for (a in isler) if (a.say > 0) notaDb.getOrPut(a.parti) { ArrayList() } += NotaTepe(a.sn, a.midi, a.top / a.say)
        }
        val out = LinkedHashMap<String, Olcu>()
        for (l in sesler) {
            val nl = notaDb[l.id] ?: continue
            val s = nl.map { it.db }.sorted()
            val m = s.size / 2
            val db = if (s.size % 2 == 1) s[m] else (s[m - 1] + s[m]) / 2
            out[l.id] = Olcu(db, s.size, nl)
        }
        return out
    }
}
