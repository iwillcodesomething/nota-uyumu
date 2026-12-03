package com.notauyumu.core.cikarma

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

/**
 * Perde izinden nota bölütleyici, "yalın" kol (EK3 X4 (A)): `scripts/x4_ortak.perdeden_notalar`'ın Basic Pitch'siz
 * (onset = None), varsayılan ayarlı aktarımı. Adımlar: sesli kareler (güven ≥ 0,5, 36–84 midi) → 80 ms hareketli
 * ortalama (vibrato) → Viterbi {sessiz, 36..84} → aynı perdeli koşular arasındaki < 150 ms boşluk köprülenir → zarf
 * çukuru tepesinde (≥ 1,5 · 10 dB) tekrarlanan nota bölünür → bütün sınırlar 40 ms öne alınır → < 90 ms parçalar atılır.
 * Ayarlar duman kümesinde seçildi (bkz. docs/arastirma/ses-cikarma.md).
 */
object PerdeBolutleyici {
    const val MIN_MIDI = 36
    const val MAX_MIDI = 84
    private const val ESIK = 0.5
    private const val YUMUSAT_SN = 0.08
    private const val SIGMA = 0.35
    private const val LAM = 12.0
    private const val SESSIZ_CEZA = 4.0
    private const val MIN_SN = 0.09
    private const val BOSLUK_SN = 0.15
    private const val BOL_ESIK = 1.5
    private const val BOL_KENAR_SN = 0.1
    private const val CUKUR_DB = 10.0
    private const val BAS_KAYMA = -0.04

    /** Geniş bant RMS zarfı (`x4_ortak.zarf_db`): 10 ms aralık, 20 ms pencere. Dönüş (zamanlar, dB). */
    fun zarfDb(x: FloatArray, sr: Int, hopSn: Double = 0.01, pencereSn: Double = 0.02): Pair<DoubleArray, DoubleArray> {
        val h = round(hopSn * sr).toInt()
        val w = round(pencereSn * sr).toInt()
        val n = max(1, floor((x.size - w).toDouble() / h).toInt() + 1)
        val son = x.size - 1
        val db = DoubleArray(n) { k ->
            var t = 0.0
            for (j in 0 until w) { val v = x[min(k * h + j, son)].toDouble(); t += v * v }
            20 * log10(sqrt(t / w) + 1e-9)
        }
        return DoubleArray(n) { it * hopSn + pencereSn / 2 } to db
    }

    /**
     * Perde izi (SwiftF0: kare zamanı, Hz, güven) ve zarf ([zarfDb]) → notalar (başa göre sıralı, örtüşmesiz).
     * [CikanNota.guven] notanın karelerindeki ortalama perde güvenidir.
     */
    fun notalar(zamanSn: DoubleArray, hz: DoubleArray, guven: DoubleArray, zarf: Pair<DoubleArray, DoubleArray>): List<CikanNota> {
        val T = zamanSn.size
        if (T == 0) return emptyList()
        val zaman = DoubleArray(T) { zamanSn[it] + BAS_KAYMA }
        val dt = if (T > 1) Diziler.ortanca(DoubleArray(T - 1) { zaman[it + 1] - zaman[it] }) else 0.01
        val m = DoubleArray(T) { if (hz[it] > 0) 69 + 12 * log2(max(hz[it], 1e-9) / 440.0) else Double.NaN }
        val sesli = BooleanArray(T) {
            guven[it] >= ESIK && m[it].isFinite() && m[it] >= MIN_MIDI - 0.5 && m[it] <= MAX_MIDI + 0.5
        }
        val w = max(1, round(YUMUSAT_SN / dt).toInt())
        val ms = hareketliOrt(DoubleArray(T) { if (m[it].isNaN()) 0.0 else m[it] }, sesli, w)
        // Viterbi: durum 0 sessiz, s ≥ 1 midi MIN_MIDI + s − 1
        val S = MAX_MIDI - MIN_MIDI + 2
        val gecis = Array(S) { i -> DoubleArray(S) { j -> if (i == j) 0.0 else if (i == 0 || j == 0) LAM * 0.5 else LAM } }
        fun yayim(t: Int, s: Int): Double {
            if (s == 0) return if (sesli[t]) SESSIZ_CEZA * 3 else 0.0
            if (!sesli[t]) return SESSIZ_CEZA * 3
            val v = if (ms[t].isNaN()) 0.0 else ms[t]
            val d = (v - (MIN_MIDI + s - 1)) / SIGMA
            return min(d * d, 50.0)
        }
        var D = DoubleArray(S) { yayim(0, it) }
        val geri = Array(T) { IntArray(S) }
        for (t in 1 until T) {
            val yeni = DoubleArray(S)
            for (j in 0 until S) {
                var enI = 0; var en = D[0] + gecis[0][j]
                for (i in 1 until S) { val c = D[i] + gecis[i][j]; if (c < en) { en = c; enI = i } }
                geri[t][j] = enI
                yeni[j] = en + yayim(t, j)
            }
            D = yeni
        }
        val yol = IntArray(T)
        var enS = 0
        for (s in 1 until S) if (D[s] < D[enS]) enS = s
        yol[T - 1] = enS
        for (t in T - 1 downTo 1) yol[t - 1] = geri[t][yol[t]]
        // koşular ve köprüleme: [bas, son, midi]
        val birlesik = ArrayList<DoubleArray>()
        var s0 = 0
        for (t in 1..T) {
            if (t == T || yol[t] != yol[s0]) {
                if (yol[s0] != 0) {
                    val k = doubleArrayOf(zaman[s0], zaman[t - 1] + dt, (MIN_MIDI + yol[s0] - 1).toDouble())
                    val o = birlesik.lastOrNull()
                    if (o != null && o[2] == k[2] && k[0] - o[1] < BOSLUK_SN) o[1] = k[1] else birlesik += k
                }
                s0 = t
            }
        }
        // başlangıç kanıtı: zarf çukuru, ortak 10 ms ızgarada
        val izg = Diziler.aralik(zaman[T - 1] + dt + 0.2, 0.01)
        val (zt, zdb) = zarf
        val cz = Diziler.cukur(zdb, 2, 12)
        val sk = DoubleArray(izg.size) { Diziler.interp(izg[it], zt, cz) / CUKUR_DB }
        val out = ArrayList<CikanNota>()
        for (k in birlesik) {
            val bas = k[0]; val son = k[1]; val p = k[2].toInt()
            val kesimler = arrayListOf(bas)
            val i0 = Diziler.ara(izg, bas + BOL_KENAR_SN)
            val i1 = Diziler.ara(izg, son - BOL_KENAR_SN)
            if (i1 - i0 > 2) {
                var sonKesim = kesimler[0]
                for (q in 1 until i1 - i0 - 1) {
                    val v = sk[i0 + q]
                    if (v >= BOL_ESIK && v >= sk[i0 + q - 1] && v > sk[i0 + q + 1]) {
                        val t = izg[i0 + q]
                        if (t - sonKesim >= BOL_KENAR_SN) { kesimler += t; sonKesim = t }
                    }
                }
            }
            kesimler += son
            for (u in 0 until kesimler.size - 1) {
                val b = kesimler[u]; val e = kesimler[u + 1]
                if (e - b >= MIN_SN) {
                    val j0 = Diziler.ara(zaman, b); val j1 = Diziler.ara(zaman, e)
                    var g = 0.0
                    if (j1 > j0) { for (j in j0 until j1) g += guven[j]; g /= (j1 - j0) }
                    out += CikanNota(b, e, p, g)
                }
            }
        }
        return sirala(out, MIN_SN)
    }

    /** Başa göre (kararlı) sıralar, önceki notanın sonunu sonrakinin başına kırpar, [minSn]'den kısaları atar. */
    internal fun sirala(notalar: List<CikanNota>, minSn: Double): List<CikanNota> {
        val s = notalar.sortedBy { it.basSn }.toMutableList()
        for (i in 0 until s.size - 1) if (s[i].sonSn > s[i + 1].basSn) s[i] = s[i].copy(sonSn = s[i + 1].basSn)
        return s.filter { it.sonSn - it.basSn >= minSn }
    }

    /** `x4_ortak._hareketli_ort` (`np.convolve(..., "same")` ile aynı pencere: [i − w/2, i − w/2 + w − 1]). */
    private fun hareketliOrt(x: DoubleArray, gecerli: BooleanArray, w: Int): DoubleArray {
        if (w <= 1) return x.copyOf()
        val n = x.size
        return DoubleArray(n) { i ->
            val lo = i + (w - 1) / 2 - (w - 1)
            var xs = 0.0; var ns = 0.0
            for (k in max(0, lo)..min(n - 1, lo + w - 1)) if (gecerli[k]) { xs += x[k]; ns += 1.0 }
            if (ns > 0) xs / max(ns, 1e-9) else Double.NaN
        }
    }
}
