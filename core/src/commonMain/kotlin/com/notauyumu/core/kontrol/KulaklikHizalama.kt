package com.notauyumu.core.kontrol

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/**
 * v5 DoD yakalama (ön-kayıt docs/olcumler/v5-dod-yakalama-onkayit.md, yöntem H): kulaklıklı kayıtta kayıt ↔ çalınan referans
 * hizası KORİSTİN SESİNDEN. Kulaklıkta referans kayda sızmaz ([ReferansHizalama] dalga biçimi kanıtı bulamaz); ama korist
 * referansla birlikte söyler: kayıt zamanı t ile referans zamanı arasındaki ilişki parça parça sabit ötelemedir (duraklatmada
 * ve geri sarmada öteleme sıçrar, aradaki saat kayması küçük). Referansın notadaki yeri [ReferansNotaEslemesi] ile bilinince
 * her referans anında partinin beklenen perdesi bellidir; kayıttaki perde izi bu beklenen perdeye Viterbi ile öteleme
 * durumlarında hizalanır.
 *
 * Durumlar: d = (referans − kayıt) / [ADIM] ötelemesi ve "referans çalmıyor" (dış). Geçiş: aynı d 0, d ± 1 (saat kayması,
 * ritim oynaması) [KAYMA_CEZA], başka herhangi bir duruma (duraklatma, geri sarma, başlangıç) [ATLAMA_CEZA]. Çerçeve maliyeti
 * perde SINIFI uzaklığından (oktav hatası hizayı bozmasın; tavan 2 yarım ses), sesli/sessiz uyumsuzluğundan. Çıktı
 * [ReferansHizalama.Sonuc] biçiminde parçalar (kayıt aralığı, referans başı, hız 1): motorun referans yolu
 * ([SembolikKontrolMotoru] `referansYolu`) bunu GCC hizası gibi kullanır (son geçiş kazanır, K-079).
 *
 * Hedefe bakmaz: yalnız kayıttan çıkan perde izi ve yazılı partinin beklenen perdesi (Y-1 ile uyumlu; ölçülen perde
 * değişmez, yalnız hangi yazılı notanın kayıtta nerede olduğu).
 */
object KulaklikHizalama {
    /** Izgara adımı (sn). */
    const val ADIM = 0.05
    const val KAYMA_CEZA = 1.0
    const val ATLAMA_CEZA = 8.0
    /** H3 (ek ön-kayıt §2.1): ötelemeyi artıran sıçramanın cezası. */
    const val YUKARI_CEZA_H3 = 24.0
    /** Çerçeve maliyetleri. */
    const val SESSIZ_BEKLENEN = 0.4
    const val SESLI_SUS = 0.6
    const val DIS_SESLI = 0.8
    const val DIS_SESSIZ = 0.1
    /** H5: referans çalarken korist sessiz (çok partili referansta partisi susuyor olabilir). */
    const val KROMA_SESSIZ_CALAN = 0.15
    /** Parça en az bu kadar sürmeli (sn). */
    const val EN_AZ_PARCA_SN = 1.5
    /** Parça şartı: en az bu kadar sesli, beklenen perdesi olan çerçeve (sn) ve bunların en az [PARCA_UYUM]'ı perde sınıfında uyumlu. */
    const val PARCA_EN_AZ_SESLI_SN = 1.0
    const val PARCA_UYUM = 0.6
    /** Kabul: parçalardaki sesli çerçevelerin en az bu oranı beklenen perde sınıfına 1 yarım sesten yakın. */
    const val ESIK_UYUM = 0.5
    /** Kabul: parçalardaki sesli çerçeve sayısı (× [ADIM] sn) en az bu kadar. */
    const val EN_AZ_SESLI_SN = 3.0
    /** Tanıda [ReferansHizalama.Sonuc.enIyiZ] yerine yazılan işaret. */
    const val SES_Z = -2.0

    class Sonuc(val hizalama: ReferansHizalama.Sonuc, val uyum: Double, val sesliSn: Double)

    /**
     * [kareSn]/[kareMidi]: kaydın perde izi (sessizde NaN). [refSure]: referans süresi (sn). [eslem]: referans sn → nota sn.
     * [yazili]: partinin yazılı notaları (çalınma sırasına açılmış nota zamanında). Kabul edilmezse null.
     */
    fun hizala(
        kareSn: DoubleArray, kareMidi: DoubleArray, kayitSure: Double, refSure: Double,
        eslem: ReferansNotaEslemesi, yazili: List<SembolikKontrolMotoru.YNota>,
        /** Ötelemeyi artıran sıçramanın cezası; [ATLAMA_CEZA] (H1/H2) simetrik, büyüğü (H3: [YUKARI_CEZA_H3]) yönlü. */
        yukariCeza: Double = ATLAMA_CEZA,
    ): Sonuc? {
        if (yazili.isEmpty() || kayitSure <= 0 || refSure <= 0 || kareSn.isEmpty()) return null
        val K = ceil(kayitSure / ADIM).toInt()
        val G = ceil(refSure / ADIM).toInt()
        if (K < 20 || G < 20) return null
        if (K.toLong() * (K + G) > EN_COK_HUCRE) return null
        val p = izgaraPerde(kareSn, kareMidi, K)
        // referans ızgarasında beklenen perde (yazılı notanın perdesi; susta NaN)
        val ys = yazili.sortedBy { it.basSn }
        val bas = DoubleArray(ys.size) { ys[it].basSn }
        val e = DoubleArray(G) { g ->
            val w = eslem.notaSn(g * ADIM + ADIM / 2)
            var lo = 0; var hi = bas.size - 1; var idx = -1
            while (lo <= hi) { val m = (lo + hi) / 2; if (bas[m] <= w) { idx = m; lo = m + 1 } else hi = m - 1 }
            // aynı başlangıçlı (akor) ya da örtüşen notalardan w'yi kapsayan ilki
            var sonuc = Double.NaN
            var k = idx
            while (k >= 0 && k >= idx - 4) { val y = ys[k]; if (w >= y.basSn && w < y.basSn + y.sureSn) { sonuc = y.midi.toDouble(); break }; k-- }
            sonuc
        }
        fun em(k: Int, g: Int): Double {
            val pk = p[k]
            if (g < 0 || g >= G) return if (pk.isNaN()) DIS_SESSIZ else DIS_SESLI
            val eg = e[g]
            return when {
                pk.isNaN() && eg.isNaN() -> 0.0
                pk.isNaN() -> SESSIZ_BEKLENEN
                eg.isNaN() -> SESLI_SUS
                else -> min(sinifFark(pk - eg), 2.0) / 2.0
            }
        }
        fun uy(k: Int, g: Int): Int = if (p[k].isNaN() || g < 0 || g >= G || e[g].isNaN()) -1 else if (sinifFark(p[k] - e[g]) < 1.0) 1 else 0
        return viterbi(K, G, p, ::em, ::uy, kayitSure, refSure, yukariCeza)
    }

    /**
     * H5 (ek ön-kayıt §2.2): referans → nota eşlemesi KULLANMADAN, koristin perde sınıfı doğrudan referans sesinin kromasıyla
     * ([refKroma], [ADIM] adımlı, L2 birim; susta null). Çerçeve maliyeti 1 − kroma[sınıf] / en büyük kroma (sınıf kesirli perdeden
     * iki komşu arası doğrusal). Referans çalarken korist susabilir (çok partili referans): sessiz-çalan maliyeti düşük.
     */
    fun hizalaKroma(
        kareSn: DoubleArray, kareMidi: DoubleArray, kayitSure: Double, refKroma: Array<FloatArray?>, refSure: Double,
        yukariCeza: Double = YUKARI_CEZA_H3,
    ): Sonuc? {
        if (kayitSure <= 0 || refSure <= 0 || kareSn.isEmpty()) return null
        val K = ceil(kayitSure / ADIM).toInt()
        val G = min(refKroma.size, ceil(refSure / ADIM).toInt())
        if (K < 20 || G < 20) return null
        if (K.toLong() * (K + G) > EN_COK_HUCRE) return null
        val p = izgaraPerde(kareSn, kareMidi, K)
        fun guc(k: Int, g: Int): Double {
            val c = refKroma[g]!!
            var mx = 0f; for (x in c) if (x > mx) mx = x
            if (mx <= 0f) return 0.0
            val m = p[k] - 12.0 * floor(p[k] / 12.0)
            val a = floor(m).toInt() % 12; val f = m - floor(m)
            return ((1 - f) * c[a] + f * c[(a + 1) % 12]) / mx
        }
        fun em(k: Int, g: Int): Double {
            val pk = p[k]
            if (g < 0 || g >= G) return if (pk.isNaN()) DIS_SESSIZ else DIS_SESLI
            val c = refKroma[g]
            return when {
                pk.isNaN() && c == null -> 0.0
                pk.isNaN() -> KROMA_SESSIZ_CALAN
                c == null -> SESLI_SUS
                else -> (1.0 - guc(k, g)).coerceIn(0.0, 1.0)
            }
        }
        fun uy(k: Int, g: Int): Int = if (p[k].isNaN() || g < 0 || g >= G || refKroma[g] == null) -1 else if (guc(k, g) >= 0.5) 1 else 0
        return viterbi(K, G, p, ::em, ::uy, kayitSure, refSure, yukariCeza)
    }

    /** Kaydın [ADIM] ızgarasında perde: çerçevedeki sesli karelerin ortancası (yarıdan azı sesliyse NaN). */
    private fun izgaraPerde(kareSn: DoubleArray, kareMidi: DoubleArray, K: Int): DoubleArray {
        val p = DoubleArray(K) { Double.NaN }
        // kaydın ızgara perdesi: çerçevedeki sesli karelerin ortancası (yarıdan azı sesliyse NaN)
        run {
            var i = 0
            val tmp = ArrayList<Double>()
            for (k in 0 until K) {
                val a = k * ADIM; val b = a + ADIM
                while (i < kareSn.size && kareSn[i] < a) i++
                var j = i; var top = 0
                tmp.clear()
                while (j < kareSn.size && kareSn[j] < b) { top++; if (!kareMidi[j].isNaN()) tmp += kareMidi[j]; j++ }
                if (top > 0 && tmp.size * 2 >= top) { tmp.sort(); p[k] = tmp[tmp.size / 2] }
            }
        }
        return p
    }

    private fun viterbi(
        K: Int, G: Int, p: DoubleArray, em: (Int, Int) -> Double, uy: (Int, Int) -> Int,
        kayitSure: Double, refSure: Double, yukariCeza: Double,
    ): Sonuc? {
        // durum s ∈ [0, S): d = s − (K − 1) (g = k + d); s = S: dış
        val S = K + G - 1
        val dis = S
        var onc = DoubleArray(S + 1)
        var yeni = DoubleArray(S + 1)
        val iz = ByteArray(K.toLong().times(S + 1).toInt())   // 0 aynı, 1 d−1'den, 2 d+1'den, 3 atlama (en iyiden), 4 dıştan
        val enIyiS = IntArray(K)
        for (s in 0 until S) onc[s] = em(0, s - (K - 1))
        onc[dis] = em(0, -1)
        var eniyi = 0; for (s in 0..S) if (onc[s] < onc[eniyi]) eniyi = s
        enIyiS[0] = eniyi
        // H3: ötelemeyi AZALTAN sıçrama (duraklatma, geri sarma) [ATLAMA_CEZA]; artıran (ileri sarma; tekrarlı müzikte sahte
        // sıçrama) [yukariCeza]. Azaltan sıçramanın kaynağı s' > s'nin en iyisi: sağdan rekor konumları (çerçeve başına) saklanır.
        val asimetrik = yukariCeza > ATLAMA_CEZA
        val rekorlar = if (asimetrik) arrayOfNulls<IntArray>(K) else null
        val sufDeger = if (asimetrik) DoubleArray(S + 1) else null
        val sufKonum = if (asimetrik) IntArray(S + 1) else null
        val rek = ArrayList<Int>()
        for (k in 1 until K) {
            val eb = onc[eniyi]
            val satir = k.toLong() * (S + 1)
            if (asimetrik) {
                sufDeger!![S - 1] = Double.POSITIVE_INFINITY; sufKonum!![S - 1] = -1
                rek.clear()
                var enD = Double.POSITIVE_INFINITY; var enK = -1
                for (s in S - 1 downTo 1) {
                    if (onc[s] < enD) { enD = onc[s]; enK = s; rek += s }
                    sufDeger[s - 1] = enD; sufKonum[s - 1] = enK
                }
                rekorlar!![k] = rek.toIntArray()
            }
            var yeniEn = 0
            for (s in 0 until S) {
                var v = onc[s]; var b = 0
                if (s > 0 && onc[s - 1] + KAYMA_CEZA < v) { v = onc[s - 1] + KAYMA_CEZA; b = 1 }
                if (s + 1 < S && onc[s + 1] + KAYMA_CEZA < v) { v = onc[s + 1] + KAYMA_CEZA; b = 2 }
                if (eb + yukariCeza < v) { v = eb + yukariCeza; b = 3 }
                if (asimetrik && sufDeger!![s] + ATLAMA_CEZA < v) { v = sufDeger[s] + ATLAMA_CEZA; b = 5 }
                if (onc[dis] + ATLAMA_CEZA < v) { v = onc[dis] + ATLAMA_CEZA; b = 4 }
                yeni[s] = v + em(k, k + s - (K - 1))
                iz[(satir + s).toInt()] = b.toByte()
                if (yeni[s] < yeni[yeniEn]) yeniEn = s
            }
            run {
                var v = onc[dis]; var b = 0
                if (eb + ATLAMA_CEZA < v) { v = eb + ATLAMA_CEZA; b = 3 }
                yeni[dis] = v + em(k, -1)
                iz[(satir + dis).toInt()] = b.toByte()
                if (yeni[dis] < yeni[yeniEn]) yeniEn = dis
            }
            enIyiS[k] = eniyi
            val t = onc; onc = yeni; yeni = t
            eniyi = yeniEn
        }
        // geri izleme
        val yol = IntArray(K)
        var s = eniyi
        for (k in K - 1 downTo 0) {
            yol[k] = s
            if (k == 0) break
            s = when (iz[(k.toLong() * (S + 1) + s).toInt()].toInt()) {
                0 -> s
                1 -> s - 1
                2 -> s + 1
                3 -> enIyiS[k]
                5 -> rekorlar!![k]!!.let { r -> r.last { it > s } }   // s'den büyük en küçük rekor konumu = (s, S) aralığının en iyisi
                else -> dis
            }
        }
        // parçalar: dış olmayan, atlamasız ardışık çerçeveler
        val parcalar = ArrayList<ReferansHizalama.Parca>()
        var sesli = 0; var uyumlu = 0
        var k0 = 0
        fun kapat(a0: Int, b0: Int) {   // [a0, b0] çerçeveleri
            if (yol[a0] == dis) return
            // parça yalnız koristin sesli olduğu çerçevelerde kanıtlı: baştaki/sondaki sessizlik kırpılır (sessizlik referansın
            // susuna da düşer, öteleme kanıtı taşımaz)
            var a = a0; var b = b0
            while (a <= b && p[a].isNaN()) a++
            while (b >= a && p[b].isNaN()) b--
            if (a > b || (b - a + 1) * ADIM < EN_AZ_PARCA_SN) return
            var ps = 0; var pu = 0
            for (k in a..b) {
                val u = uy(k, k + yol[k] - (K - 1))
                if (u < 0) continue
                ps++; pu += u
            }
            if (ps * ADIM < PARCA_EN_AZ_SESLI_SN || pu < PARCA_UYUM * ps) return
            // öteleme: ortanca (hız 1; saat kayması ızgaranın altında)
            val dl = (a..b).map { (yol[it] - (K - 1)) * ADIM }.sorted()
            val d = dl[dl.size / 2]
            val kb = a * ADIM; val ks = min(kayitSure, (b + 1) * ADIM)
            val rb = kb + d
            if (rb + (ks - kb) <= 0 || rb >= refSure) return
            sesli += ps; uyumlu += pu
            parcalar += ReferansHizalama.Parca(kb, ks, rb, 1.0, 1.0)
        }
        for (k in 1..K) {
            val kir = k == K || yol[k] == dis || yol[k - 1] == dis && yol[k] != dis || iz[(k.toLong() * (S + 1) + yol[k]).toInt()].toInt() >= 3
            if (kir) { kapat(k0, k - 1); k0 = k }
        }
        val sesliSn = sesli * ADIM
        val uyum = if (sesli == 0) 0.0 else uyumlu.toDouble() / sesli
        if (parcalar.isEmpty() || sesliSn < EN_AZ_SESLI_SN || uyum < ESIK_UYUM) return null
        return Sonuc(ReferansHizalama.Sonuc(parcalar, 1.0, SES_Z), uyum, sesliSn)
    }

    /** Perde sınıfı farkı (yarım ses, 0..6): oktav katları yok sayılır. */
    fun sinifFark(x: Double): Double {
        val m = x - 12.0 * floor(x / 12.0 + 0.5)
        return abs(m)
    }

    /** Viterbi iz tablosunun üst sınırı (bayt; ~10 dk kayıt × 10 dk referans altı). Aşılırsa null (eski yol). */
    const val EN_COK_HUCRE = 60_000_000L
}
