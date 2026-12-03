package com.notauyumu.core.cikarma

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * numpy/scipy işlevlerinin, `scripts/x4_ortak.py`'deki kullanımıyla aynı sonucu veren küçük karşılıkları (altın test
 * Python'la sayı sayı karşılaştırır). Yalnız bu pakette kullanılır.
 */
internal object Diziler {
    /** `np.percentile(a, q)` (doğrusal; numpy `_lerp` ile aynı formül). */
    fun yuzdelik(a: DoubleArray, q: Double): Double {
        val s = a.sortedArray()
        val n = s.size
        val sanal = (n - 1) * (q / 100.0)
        val alt = floor(sanal).toInt().coerceIn(0, n - 1)
        val ust = min(alt + 1, n - 1)
        val t = sanal - alt
        val fark = s[ust] - s[alt]
        return if (t >= 0.5) s[ust] - fark * (1 - t) else s[alt] + fark * t
    }

    /** `np.median`. */
    fun ortanca(a: DoubleArray): Double {
        val s = a.sortedArray()
        val n = s.size
        return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2.0
    }

    /** `np.searchsorted(a, v)` (side="left"): a[i] ≥ v olan ilk i. */
    fun ara(a: DoubleArray, v: Double): Int {
        var lo = 0; var hi = a.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (a[m] < v) lo = m + 1 else hi = m }
        return lo
    }

    /** `np.interp(x, xp, fp, left, right)` (numpy C çekirdeğiyle aynı formül). */
    fun interp(x: Double, xp: DoubleArray, fp: DoubleArray, sol: Double = fp[0], sag: Double = fp[fp.size - 1]): Double {
        val n = xp.size
        if (n == 1) return if (x < xp[0]) sol else if (x > xp[0]) sag else fp[0]
        if (x > xp[n - 1]) return sag
        if (x < xp[0]) return sol
        if (x == xp[n - 1]) return fp[n - 1]
        // xp[j] ≤ x < xp[j + 1]
        var lo = 0; var hi = n - 1
        while (hi - lo > 1) { val m = (lo + hi) ushr 1; if (xp[m] <= x) lo = m else hi = m }
        val j = lo
        if (xp[j] == x) return fp[j]
        val egim = (fp[j + 1] - fp[j]) / (xp[j + 1] - xp[j])
        return egim * (x - xp[j]) + fp[j]
    }

    /** `scipy.ndimage.maximum_filter1d(a, size = 2·yaricap + 1, mode = "nearest")`. */
    fun enBuyukSuzgec(a: DoubleArray, yaricap: Int): DoubleArray {
        val n = a.size
        return DoubleArray(n) { i ->
            var m = Double.NEGATIVE_INFINITY
            for (k in i - yaricap..i + yaricap) { val v = a[k.coerceIn(0, n - 1)]; if (v > m) m = v }
            m
        }
    }

    /**
     * `x4_ortak._cukur(db, w0, w1)`: her karede min(önceki [w0, w1] karedeki en büyük, sonraki [w0, w1] karedeki en büyük)
     * − kendisi (dB), en az 0. w1 − w0 çift olmalı (pencere tek uzunlukta).
     */
    fun cukur(db: DoubleArray, w0: Int, w1: Int): DoubleArray {
        val n = db.size
        if (n == 0) return DoubleArray(0)
        val mx = enBuyukSuzgec(db, (w1 - w0) / 2)
        val kay = (w0 + w1) / 2
        return DoubleArray(n) { i ->
            val once = if (i < kay) db[0] else mx[i - kay]
            val sonra = if (i + kay < n) mx[i + kay] else db[n - 1]
            max(0.0, min(once, sonra) - db[i])
        }
    }

    /** `np.arange(0.0, son, adim)`: uzunluk ⌈son / adim⌉, değerler i · adim. */
    fun aralik(son: Double, adim: Double): DoubleArray {
        val n = kotlin.math.ceil(son / adim).toInt().coerceAtLeast(0)
        return DoubleArray(n) { it * adim }
    }
}
