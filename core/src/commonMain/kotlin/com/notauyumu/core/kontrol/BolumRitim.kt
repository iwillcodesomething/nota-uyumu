package com.notauyumu.core.kontrol

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * K-072 bölüm düzeyi ritim uyarısı (ön-kayıt docs/olcumler/v5-bolum-ritim-onkayit.md §2). Tek notanın zamanlaması nota
 * rengine girmez; ardışık notalarda biriken sistematik kayma (acele, sürükleme, erken/geç giriş) bölüm uyarısı olur.
 *
 * Model: ölçülen nota başı b = yerel tempo doğrusu + bağımsız gürültü (σ; gerçek kayıtlarda σ_MAD 40 ms, gecikme 1–3
 * özilintisi ≈ 0, VIF(6) 1,09) + doğal yerel tempo oynaması (dış kestirim ufku h'de κ·h, κ 0,016). Her pencere (k = 4 ve
 * 6 nota; bölüm sonunda ≥ 4) kendinden önceki aynı bölümdeki bağlamın (≤ 8 nota) Huber doğrusuna göre değerlendirilir:
 *   m = pencere artıklarının (ortancaya göre ±3σ kırpılmış) ortalaması,
 *   z = m / √(σ²·(VIF/k + 1/K + h²/Sxx) + (κ·h)²), h = pencere ortası − bağlam ortası (yazılı sn).
 * |z| ≥ [Ayar.z] → uyarı; aynı yönlü örtüşen pencereler birleşir. Bölüm sınırı: ardışık iki nota başı arası beklenenden
 * ≥ 0,35 sn uzun (fermata / nefes; R-3: serbest uzatma ritim hatası sayılmaz) ya da ≥ 4 sn ölçülmemiş aralık.
 * Python eşi: scripts/kontrol_bolum_ritim.py (gerçek kayıt denetimi).
 */
object BolumRitim {
    data class Ayar(
        /**
         * Uyarı eşiği (|z|); ön-kayıt ızgarası {3; 3,5; 4; 4,5}. Hiçbir c'de gerçek kayıt haksız blok ≤ %2 tutmadı → kural
         * gereği 4,5 (ön-kayıt §2.4). Motor varsayılanında bölüm uyarısı kapalı (Y-54).
         */
        val z: Double = 4.5,
        val sigmaTabanMs: Double = 40.0,
        val vif: Double = 1.1,
        val kappa: Double = 0.016,
        val baglamEnCok: Int = 8,
        val baglamEnAz: Int = 4,
        /** Pencere boyları (nota): kısa pencere ani kaymayı (giriş), uzun pencere birikimli kaymayı (acele) görür. */
        val pencereler: List<Int> = listOf(4, 6),
        val pencereEnAz: Int = 4,
        val serbestSn: Double = 0.35,
        val uzunBoslukSn: Double = 4.0,
        val kirpSigma: Double = 3.0,
        val huberSigma: Double = 1.5,
    )

    /** Ölçülmüş nota başı: [w] yazılı sn, [b] kayıt sn, [j] çağıranın nota sırası. */
    data class Nokta(val w: Double, val b: Double, val j: Int)

    /** Uyarı: [bas]..[son] (dahil) yazılı zamana göre SIRALANMIŞ noktalar listesindeki sıra (girdi zaten sıralıysa aynı); [yon] −1 önde (erken), +1 geride (geç); [ms] işaretli kayma. */
    data class Uyari(val bas: Int, val son: Int, val yon: Int, val ms: Double, val z: Double)

    /** Uyarının kullanıcıya gösterilen türü (sözleşmede tür alanı yok; [tur] mevcut alanlardan türetir). */
    enum class Tur { ACELE, SURUKLEME, ERKEN_GIRIS, GEC_GIRIS }

    fun uyarilar(noktalar: List<Nokta>, sigmaMs: Double, tempo: Double, a: Ayar = Ayar()): List<Uyari> {
        val p = noktalar.sortedBy { it.w }
        val n = p.size
        if (n < a.baglamEnAz + a.pencereEnAz) return emptyList()
        val s = max(a.sigmaTabanMs, sigmaMs) / 1000.0
        // bölümler
        val sinir = ArrayList<Int>().apply { add(0) }
        for (i in 1 until n) {
            val dw = p[i].w - p[i - 1].w
            val fazla = (p[i].b - p[i - 1].b) - dw * tempo
            if (fazla >= a.serbestSn || dw * tempo >= a.uzunBoslukSn) sinir += i
        }
        sinir += n
        val alarm = ArrayList<Uyari>()
        for (k in 0 until sinir.size - 1) {
            val s0 = sinir[k]; val s1 = sinir[k + 1]
            for (st in (s0 + a.baglamEnAz)..(s1 - a.pencereEnAz)) {
                val c0 = max(s0, st - a.baglamEnCok)
                val cw = DoubleArray(st - c0) { p[c0 + it].w }; val cb = DoubleArray(st - c0) { p[c0 + it].b }
                val (ka, kb) = huber(cw, cb, a.huberSigma * s)
                for (e in a.pencereler.map { min(s1, st + it) }.distinct()) {
                val d = DoubleArray(e - st) { p[st + it].b - (ka + kb * p[st + it].w) }
                val med = TonKestirimi.ortanca(d.toList())
                val m = d.map { it.coerceIn(med - a.kirpSigma * s, med + a.kirpSigma * s) }.average()
                val xm = cw.average(); var sxx = 0.0; for (x in cw) sxx += (x - xm) * (x - xm)
                val h = (st until e).sumOf { p[it].w } / (e - st) - xm
                val ext = if (sxx > 1e-9) h * h / sxx else 1e9
                val v = s * s * (a.vif / (e - st) + 1.0 / cw.size + ext) + (a.kappa * h) * (a.kappa * h)
                val z = m / sqrt(v)
                if (abs(z) >= a.z) alarm += Uyari(st, e - 1, if (m > 0) 1 else -1, m * 1000, z)
                }
            }
        }
        // aynı yönlü örtüşen / bitişik pencereler birleşir; miktar en güçlü pencereden
        val birlesik = ArrayList<Uyari>()
        for (yon in listOf(-1, 1)) {
            val out = ArrayList<Uyari>()
            for (u in alarm.filter { it.yon == yon }.sortedBy { it.bas }) {
                val o = out.lastOrNull()
                if (o != null && u.bas <= o.son + 1) {
                    val en = if (abs(o.z) >= abs(u.z)) o else u
                    out[out.size - 1] = Uyari(o.bas, max(o.son, u.son), o.yon, en.ms, en.z)
                } else out += u
            }
            birlesik += out
        }
        // kirli bağlam: önceki (ters yönlü) uyarının bölgesi bağlamına giren uyarı o kaymanın yankısıdır (acele bitince tempo
        // geri döner → "sürükleme" görünür); düşer. Aynı başlangıçlı iki ters uyarıdan güçlüsü kalır.
        val kalan = ArrayList<Uyari>()
        for (u in birlesik.sortedWith(compareBy<Uyari>({ it.bas }, { -abs(it.z) }))) {
            val kirli = kalan.any { k -> k.yon != u.yon && u.bas >= k.bas && u.bas <= k.son + a.baglamEnCok }
            if (!kirli) kalan += u
        }
        return kalan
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

    /**
     * Ekranda gösterilecek tür, sözleşmenin mevcut alanlarından: uyarının ilk notasından önce kayıtta ≥ [GIRIS_BOSLUK_SN]
     * sessizlik (nefes / sus) varsa giriş (erken / geç giriş), yoksa acele / sürükleme. Yalnız ERKEN/GEC hatası için.
     */
    fun tur(s: KontrolSonucu, h: KontrolHatasi): Tur {
        val ilk = h.notaIndeksleri.firstOrNull()
        val k = s.notalar.indexOfFirst { it.notaIndeksi == ilk && it.olcu >= h.olcuBas && it.olcu <= h.olcuSon && it.kayitBasSn != null }
        val onceki = if (k > 0) s.notalar.subList(0, k).lastOrNull { it.kayitSonSn != null } else null
        val bas = if (k >= 0) s.notalar[k].kayitBasSn else null
        val giris = onceki != null && bas != null && bas - onceki.kayitSonSn!! >= GIRIS_BOSLUK_SN
        return when {
            h.yon < 0 -> if (giris) Tur.ERKEN_GIRIS else Tur.ACELE
            else -> if (giris) Tur.GEC_GIRIS else Tur.SURUKLEME
        }
    }

    const val GIRIS_BOSLUK_SN = 0.25
}
