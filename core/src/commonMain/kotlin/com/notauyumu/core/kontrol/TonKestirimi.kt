package com.notauyumu.core.kontrol

import kotlin.math.abs

/**
 * v5 F2 genel ton ve yavaş kayma (F0 §3; ön-kayıt docs/olcumler/v5-f2-onkayit.md §1.5). Gözlem d_i = ölçülen − yazılı (cent)
 * nota başına, t_i kayıt saniyesi. Model o(t) = a + b·t, Huber kaybı (δ = [DELTA]), IRLS. Korumalar (F0 §3.2):
 * - kaba hata dışlama: |d − ortanca| > [KABA_CENT] kestirime girmez (yanlış nota, oktav);
 * - bir-dışarıda: i. notaya uygulanan ton i. nota çıkarılarak kestirilir ([loo]); tek notanın hatası kendi düzeltmesini çekemez;
 * - eğim yalnız kayıt ≥ [EGIM_EN_AZ_SN] ve ≥ [EGIM_EN_AZ_NOTA] notayken (kısa kayıtta eğim gürültüdür; sabit model).
 * Hedef bilgisi yalnız iki serbestlikli, bütün notalara aynı uygulanan bir parametre için kullanılır (F0 §3.3).
 */
class TonKestirimi private constructor(
    private val t: DoubleArray,
    private val d: DoubleArray,
    private val icerde: BooleanArray,
    private val egimli: Boolean,
) {
    /** Bütün notalarla kestirim: (a, b) — a kayıt başındaki (t = 0) ton cent, b cent/sn. */
    val tam: DoubleArray = coz(-1)

    fun deger(ts: Double): Double = tam[0] + tam[1] * ts

    /** i. gözleme uygulanacak ton: i. gözlem dışarıda bırakılarak (kestirime hiç girmediyse tam kestirim). */
    fun loo(i: Int): Double {
        if (!icerde[i]) return deger(t[i])
        val p = coz(i)
        return p[0] + p[1] * t[i]
    }

    private fun coz(haric: Int): DoubleArray {
        val idx = (t.indices).filter { icerde[it] && it != haric }
        if (idx.isEmpty()) return doubleArrayOf(0.0, 0.0)
        var a = ortanca(idx.map { d[it] }); var b = 0.0
        repeat(YINELEME) {
            var sw = 0.0; var st = 0.0; var sd = 0.0; var stt = 0.0; var std = 0.0
            for (i in idx) {
                val r = d[i] - (a + b * t[i])
                val w = if (abs(r) <= DELTA) 1.0 else DELTA / abs(r)
                sw += w; st += w * t[i]; sd += w * d[i]; stt += w * t[i] * t[i]; std += w * t[i] * d[i]
            }
            if (!egimli) { a = sd / sw; b = 0.0; return@repeat }
            val det = sw * stt - st * st
            if (abs(det) < 1e-9) { a = sd / sw; b = 0.0 } else {
                b = (sw * std - st * sd) / det
                a = (sd - b * st) / sw
            }
        }
        return doubleArrayOf(a, b)
    }

    companion object {
        var DELTA = 25.0
        var KABA_CENT = 150.0
        var EGIM_EN_AZ_SN = 20.0
        var EGIM_EN_AZ_NOTA = 8
        var YINELEME = 15

        fun ortanca(x: List<Double>): Double {
            if (x.isEmpty()) return 0.0
            val s = x.sorted(); val n = s.size
            return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2
        }

        /** [t] kayıt saniyesi, [d] cent sapma (aynı uzunlukta). */
        fun kestir(t: DoubleArray, d: DoubleArray): TonKestirimi {
            require(t.size == d.size)
            val m = ortanca(d.toList())
            val icerde = BooleanArray(d.size) { abs(d[it] - m) <= KABA_CENT }
            val ts = t.indices.filter { icerde[it] }.map { t[it] }
            val egimli = ts.size >= EGIM_EN_AZ_NOTA && (ts.maxOrNull() ?: 0.0) - (ts.minOrNull() ?: 0.0) >= EGIM_EN_AZ_SN
            return TonKestirimi(t, d, icerde, egimli)
        }
    }
}
