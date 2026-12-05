package com.notauyumu.core.kontrol

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * K-075 yöntem (a) GİRİŞ: yalnız sus / nefes sonrası girişte erken / geç uyarısı (ön-kayıt docs/olcumler/v5-ritim-iki-onkayit.md
 * §2). Y-54'ten (her yerde kayan pencere) farkı: test yalnız girişte yapılır; referans girişten ÖNCEKİ cümlenin yerel temposu.
 *
 * Giriş: önünde ≥ [Ayar.susEnAzDortluk] yazılı sus olan nota başı ya da kayıtta önceki notanın bitişinden ≥ [Ayar.nefesSn]
 * sessizlikle başlayan nota (nefes). Önceki nota serbest uzatılmışsa (tutulma ≥ [Ayar.serbestSn] fazla: fermata; R-3) giriş
 * değerlendirilmez. Bağlam = aynı bölümde önceki ≤ 8 (≥ 4) ölçülmüş nota, Huber doğrusu (bölüm sınırı: girişler dışındaki
 * serbest uzama ≥ 0,35 sn, ≥ 4 sn ölçülmemiş aralık, yazılı tempo değişimi). Giriş grubu = giriş + aynı cümlede sonraki ≤ 2
 * nota (araya yeni giriş ya da sınır girmeden); grup ≥ 2 nota değilse değerlendirilmez (kayma doğrulanamaz).
 *   m = grup artıklarının ortalaması, z = m / √(σ²·(VIF/k + 1/K + h²/Sxx) + (κ·h·tempo)²), h = grup ortası − bağlam ortası.
 * Uyarı: |z| ≥ [Ayar.z] ve |m| ≥ [Ayar.enAzMs] (ritim ölçütü 100 ms). Python eşi: scripts/kontrol_ritim_iki.py.
 */
object GirisRitim {
    data class Ayar(
        /** Uyarı eşiği |z|; ön-kayıt ızgarası {3; 3,5; 4; 4,5; 5}. Dev'de hiçbir c üç temiz kümede ≤ %2 tutmadı → kural gereği 5 (Y-55). */
        val z: Double = 5.0,
        val enAzMs: Double = 100.0,
        val sigmaTabanMs: Double = 40.0,
        val vif: Double = 1.1,
        val kappa: Double = 0.016,
        val baglamEnCok: Int = 8,
        val baglamEnAz: Int = 4,
        val grup: Int = 3,
        val grupEnAz: Int = 2,
        val susEnAzDortluk: Double = 0.5,
        val nefesSn: Double = 0.25,
        val serbestSn: Double = 0.35,
        val uzunBoslukSn: Double = 4.0,
        val huberSigma: Double = 1.5,
    )

    /**
     * Ölçülmüş nota: [w] yazılı sn, [b] kayıt nota başı sn, [j] çağıranın nota sırası, [giris] girişi mi (yazılı sus ya da
     * nefes), [serbestOnce] önceki nota serbest uzatıldı (fermata; giriş değerlendirilmez), [sinir] bu notadan önce yazılı
     * tempo değişimi.
     */
    data class Nokta(val w: Double, val b: Double, val j: Int, val giris: Boolean, val serbestOnce: Boolean = false, val sinir: Boolean = false)

    /** Değerlendirilen giriş: [bas]..[son] noktalar listesinde (dahil), [ms] işaretli kayma, [z], [uyari]. */
    data class Olcum(val bas: Int, val son: Int, val ms: Double, val z: Double, val uyari: Boolean) {
        val yon: Int get() = if (ms > 0) 1 else -1
    }

    /** [p] yazılı zamana göre sıralı. Dönüş: değerlendirilen her giriş (uyarılı ya da değil). */
    fun olc(p: List<Nokta>, sigmaMs: Double, tempo: Double, a: Ayar = Ayar()): List<Olcum> {
        val n = p.size
        val s = max(a.sigmaTabanMs, sigmaMs) / 1000.0
        val kes = BooleanArray(n)
        for (i in 1 until n) {
            val dw = p[i].w - p[i - 1].w
            val fazla = (p[i].b - p[i - 1].b) - dw * tempo
            if ((!p[i].giris && fazla >= a.serbestSn) || dw * tempo >= a.uzunBoslukSn || p[i].sinir) kes[i] = true
        }
        val out = ArrayList<Olcum>()
        for (j in 1 until n) {
            if (!p[j].giris || p[j].serbestOnce || kes[j]) continue
            var c0 = j - 1
            while (c0 > 0 && j - c0 < a.baglamEnCok && !kes[c0]) c0--
            val k = j - c0
            if (k < a.baglamEnAz) continue
            val cw = DoubleArray(k) { p[c0 + it].w }; val cb = DoubleArray(k) { p[c0 + it].b }
            val (ka, kb) = huber(cw, cb, a.huberSigma * s)
            var e = j + 1
            while (e < n && e - j < a.grup && !kes[e] && !p[e].giris && (p[e].b - p[e - 1].b) - (p[e].w - p[e - 1].w) * kb < a.serbestSn) e++
            if (e - j < a.grupEnAz) continue
            var m = 0.0; var hw = 0.0
            for (i in j until e) { m += p[i].b - (ka + kb * p[i].w); hw += p[i].w }
            m /= (e - j); hw /= (e - j)
            val xm = cw.average(); var sxx = 0.0; for (x in cw) sxx += (x - xm) * (x - xm)
            val h = hw - xm
            val ext = if (sxx > 1e-9) h * h / sxx else 1e9
            val kh = a.kappa * h * kb
            val v = s * s * (a.vif / (e - j) + 1.0 / k + ext) + kh * kh
            val z = m / sqrt(v)
            out += Olcum(j, e - 1, m * 1000, z, abs(z) >= a.z && abs(m * 1000) >= a.enAzMs)
        }
        return out
    }

    private fun huber(x: DoubleArray, y: DoubleArray, delta: Double, tur: Int = 8): Pair<Double, Double> {
        val w = DoubleArray(x.size) { 1.0 }
        var a = 0.0; var b = 0.0
        repeat(tur) {
            var sw = 0.0; var sx = 0.0; var sy = 0.0; var sxx = 0.0; var sxy = 0.0
            for (i in x.indices) { sw += w[i]; sx += w[i] * x[i]; sy += w[i] * y[i]; sxx += w[i] * x[i] * x[i]; sxy += w[i] * x[i] * y[i] }
            val det = sw * sxx - sx * sx
            if (abs(det) < 1e-12) { b = 0.0; a = sy / sw } else { b = (sw * sxy - sx * sy) / det; a = (sy - b * sx) / sw }
            for (i in x.indices) { val r = abs(y[i] - (a + b * x[i])); w[i] = if (r <= delta) 1.0 else delta / max(r, 1e-9) }
        }
        return a to b
    }

    /** Ekranda giriş uyarısı en çok bu kadar notalıdır (BolumRitim / Y-54 uyarısı ≥ 4 nota); [BolumRitim.tur] buna bakar. */
    const val GRUP_EN_COK = 3
}
