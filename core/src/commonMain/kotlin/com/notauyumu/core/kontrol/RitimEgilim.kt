package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * K-075 (b) EĞİLİM: bölüm boyunca tempo eğilimi (acele / sürükleme). Ön-kayıt docs/olcumler/v5-ritim-egilim-onkayit.md §2.
 *
 * Yeri bilinen kayıtta her bölüm parçasının (4 çalınma ölçülük blok ∩ bölüm) tempo eğimi β (Theil–Sen, kayıt sn ~ yazılı sn)
 * komşu bağlamın eğimiyle karşılaştırılır: d = β_parça / β_bağlam − 1 (d < 0 acele, d > 0 sürükleme),
 *   Var(d) = E·VIF·σ²·(1/Sxx_parça + 1/Sxx_bağlam) / β_bağlam² + κ²,  z = d / √Var(d),  |z| ≥ [Ayar.z] → uyarı.
 * σ = max(40 ms, σ̂) (gerçek σ_MAD 40), VIF 1,1 (ρ ≈ 0), E 1,1 (Theil–Sen verimi ≈ 0,91), κ 0,016 (doğal yerel tempo oynaması).
 * Y-54'ten farkı: konum dış kestirimi yok (ufuk terimi yok); fermata/rit./tempo işaretli ölçüler yazılı bilgiden dışarıda ve
 * bölüm sınırı; sus sonrası ilk nota eğime girmez. Python eşi: scripts/kontrol_ritim_egilim.py.
 */
object RitimEgilim {
    data class Ayar(
        /** Uyarı eşiği |z|; ön-kayıt ızgarası {2,5; 3; 3,5; 4}; dev seçimi 3,5 (r2 temiz ve gerçek haksız ≤ %2 olan en küçük). Y-57: yakalama tutmadı. */
        val z: Double = 3.5,
        val sigmaTabanMs: Double = 40.0,
        val vif: Double = 1.1,
        val verimCarpani: Double = 1.1,
        val kappa: Double = 0.016,
        /** Birim: bu kadar çalınma ölçüsü (1–4, 5–8, …) ∩ bölüm. */
        val blokOlcu: Int = 4,
        val parcaEnAz: Int = 6,
        val baglamEnAz: Int = 5,
        val baglamEnCok: Int = 12,
        /** Parça ve bağlam yazılı açıklığı × τ en az (sn). */
        val enAzAciklikSn: Double = 3.0,
        val serbestSn: Double = 0.35,
        val uzunBoslukSn: Double = 4.0,
        /** Yazılı başı önceki yazılı notanın bitişinden bu kadar sonra olan nota sus sonrası ilk notadır (eğime girmez). */
        val susSn: Double = 0.05,
        /** Dörtlük başına süre farkı ya da ölçü içi vuruş eşitsizliği bundan büyükse ölçü tempo işaretli. */
        val tempoFarki: Double = 0.02,
        /** Dışarıdan bilinen işaretli YAZILI ölçüler (rit./fermata; külliyatta üreteçten). Eserin tempo haritasındakilere eklenir. */
        val isaretliOlculer: Set<Int> = emptySet(),
    )

    /**
     * Ölçülmüş nota başı: [w] yazılı sn, [b] kayıt sn, [j] çağıranın nota sırası, [blok] birim anahtarı, [sus] sus sonrası ilk
     * nota, [sinirOnce] bu nota ile önceki nokta arasında işaretli ölçü var (bölüm sınırı).
     */
    data class Nokta(val w: Double, val b: Double, val j: Int, val blok: Int, val sus: Boolean = false, val sinirOnce: Boolean = false)

    /** [bas]..[son]: noktalar listesindeki (w'ye göre sıralı) parça aralığı; [yon] −1 acele, +1 sürükleme; [ms] parçada ortalama birikim. */
    data class Uyari(val bas: Int, val son: Int, val yon: Int, val ms: Double, val z: Double, val d: Double)

    /** [parca] aday parça sayısı, [sinanan] sınanabilen (bağlamı ve yeterli notası olan) parça sayısı (kural 3: değ. yok). */
    data class Sonuc(val uyarilar: List<Uyari>, val parca: Int, val sinanan: Int)

    /** Eserin tempo haritasından işaretli yazılı ölçüler (1 tabanlı): dörtlük başına süre komşudan farklı ya da vuruşlar eşitsiz. */
    fun isaretliOlculer(eser: Score, fark: Double = 0.02): Set<Int> {
        val m = eser.measures
        val spq = m.map { o -> if (o.quarters > 0) (o.endSec - o.startSec) / o.quarters else Double.NaN }
        val out = HashSet<Int>()
        fun farkli(a: Double, b: Double) = !a.isNaN() && !b.isNaN() && b > 0 && abs(a / b - 1) > fark
        for (i in m.indices) {
            if ((i > 0 && farkli(spq[i], spq[i - 1])) || (i + 1 < m.size && farkli(spq[i], spq[i + 1]))) out += m[i].index
            // ölçü içi: yalnız vuruş başları arası (son vuruş → ölçü sonu anakruzda eksik olabilir; o durum (i)'de)
            val v = m[i].beats
            val ara = (1 until v.size).map { v[it] - v[it - 1] }.filter { it > 1e-6 }
            if (ara.size >= 2 && ara.max() / ara.min() > 1 + fark) out += m[i].index
        }
        return out
    }

    fun uyarilar(noktalar: List<Nokta>, sigmaMs: Double, tempo: Double, a: Ayar = Ayar()): Sonuc {
        val p = noktalar.sortedBy { it.w }
        val n = p.size
        if (n < a.parcaEnAz + a.baglamEnAz) return Sonuc(emptyList(), 0, 0)
        val s = max(a.sigmaTabanMs, sigmaMs) / 1000.0
        val tau = if (tempo > 0) tempo else 1.0
        // bölümler
        val bolumler = ArrayList<IntRange>()
        var b0 = 0
        for (i in 1 until n) {
            val dw = p[i].w - p[i - 1].w
            val fazla = (p[i].b - p[i - 1].b) - dw * tau
            if (p[i].sinirOnce || fazla >= a.serbestSn || dw * tau >= a.uzunBoslukSn) { bolumler += b0 until i; b0 = i }
        }
        bolumler += b0 until n
        val uyarili = HashSet<Int>()
        val out = ArrayList<Uyari>()
        var parca = 0; var sinanan = 0
        for (bl in bolumler) {
            // parçalar: aynı blok anahtarlı ardışık noktalar
            var i = bl.first
            while (i <= bl.last) {
                var e = i
                while (e + 1 <= bl.last && p[e + 1].blok == p[i].blok) e++
                val ix = (i..e).filter { !p[it].sus }
                parca++
                val yeter = { l: List<Int> -> l.size >= 2 && (p[l.last()].w - p[l.first()].w) * tau >= a.enAzAciklikSn }
                if (ix.size >= a.parcaEnAz && yeter(ix)) {
                    // yalnız ÖNCEKİ bağlam (ön-kayıt Ek 1: sonraki bağlamla ilk parça ters yönlü uyarı alıyordu)
                    val once = (bl.first until i).filter { !p[it].sus && it !in uyarili }.takeLast(a.baglamEnCok)
                    val bag = once.takeIf { it.size >= a.baglamEnAz && yeter(it) }
                    if (bag != null) {
                        sinanan++
                        val bp = theilSen(ix.map { p[it].w }, ix.map { p[it].b })
                        val bc = theilSen(bag.map { p[it].w }, bag.map { p[it].b })
                        if (bc > 1e-6) {
                            val d = bp / bc - 1
                            val v = a.verimCarpani * a.vif * s * s * (1 / sxx(ix.map { p[it].w }) + 1 / sxx(bag.map { p[it].w })) / (bc * bc) + a.kappa * a.kappa
                            val z = d / sqrt(v)
                            if (abs(z) >= a.z) {
                                val acik = (p[ix.last()].b - p[ix.first()].b)
                                out += Uyari(i, e, if (d < 0) -1 else 1, d * acik / 2 * 1000, z, d)
                                uyarili.addAll(i..e)
                            }
                        }
                    }
                }
                i = e + 1
            }
        }
        return Sonuc(out, parca, sinanan)
    }

    private fun sxx(x: List<Double>): Double {
        val m = x.average(); var t = 0.0
        for (v in x) t += (v - m) * (v - m)
        return max(t, 1e-9)
    }

    /** Theil–Sen eğimi: bütün çiftlerin eğimlerinin ortancası. */
    fun theilSen(x: List<Double>, y: List<Double>): Double {
        val e = ArrayList<Double>()
        for (i in x.indices) for (k in i + 1 until x.size) {
            val dx = x[k] - x[i]
            if (abs(dx) > 1e-6) e += (y[k] - y[i]) / dx
        }
        return if (e.isEmpty()) 1.0 else TonKestirimi.ortanca(e)
    }
}
