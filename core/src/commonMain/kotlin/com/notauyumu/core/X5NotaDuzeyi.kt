package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.min

/**
 * X5 aile 1, bayrak [X5Yontem.p] (NOTA DÜZEYİ; ön-kayıt `docs/olcumler/x5-aile-1-onkayit.md`). Varsayılan KAPALI.
 *
 * Hızlı nota (yazılı süresi < [X5Yontem.pSure]) komşusuyla birime katılmaz; kayıttaki kendi nota başından (X4 (A) modeli,
 * [X5Sinir.tepeler]) sonraki notanın nota başına kadar olan parçanın kararlı kısmının TAMAMINDAN tek perde kararı (bir
 * merkez, bir güven) verilir. Nota başı bulunamaz, kararlı kısım az kareli ya da tutarsızsa karar yok: eski davranış
 * (birim kuralları; kısa nota komşuya katılır). Yöntem kendisi hiçbir notayı griye çevirmez.
 *
 * Hedef (yazılı) perde yalnız puanlamada sapma hesabında kullanılır; sınır sesten (nota başı) ve yazılı zamandan, güven
 * kararlı kısmın öz tutarlılığından (medyana uyum) gelir; hiçbir kare perdesine göre seçilmez ya da atılmaz (Y-1, Y-36).
 */
object X5NotaDuzeyi {
    /** Nota başının arandığı en büyük uzaklık (sn; X4 (A) yaslama sonrası penceresi, [X5Sinir.EN_COK_SN]). */
    val ARAMA_SN = X5Sinir.EN_COK_SN
    /** Geçiş bölgesi en çok parçanın bu oranı. */
    const val GECIS_ORANI = 0.25
    /** Öz tutarlılık: kararlı karelerin yarısından fazlası medyanın bu kadar (cent) içinde. */
    const val UYUM_CENT = 50.0

    /**
     * Bir notanın nota düzeyi kararı. [merkez]: akort düşülmüş medyan sapma (cent); [kare]: kararlı kısımdaki güvenilir
     * sesli kare; [guven]: medyana ±[UYUM_CENT] uyumlu kare oranı; [bas]–[bit]: kararlı kısım (eser zamanı).
     */
    class Karar(val merkez: Double, val kare: Int, val guven: Double, val bas: Double, val bit: Double, val kareler: List<KareTani>)

    /**
     * Teşhis (puanı değiştirmez; [Scorer.platoNedenleri] gibi): hızlı grupların karar sonucu sayıları
     * [karar, nota başı yok, parça boş, güvenilir az, kare az, tutarsız]. Ölçüm testi sıfırlar ve basar.
     */
    val sayac = IntArray(6)

    /**
     * Ölçümlere nota başlarını işler: her nota başı ([tepeEser], eser zamanı, artan) en yakın ölçümün
     * [PitchSample.notaBasiSn]'ine yazılır. Perde, güvenilirlik ve kapı değişmez. [olcumler] zamana göre sıralı.
     */
    fun isaretle(olcumler: List<PitchSample>, tepeEser: DoubleArray): List<PitchSample> {
        if (olcumler.isEmpty() || tepeEser.isEmpty()) return olcumler
        val out = olcumler.toMutableList()
        for (t in tepeEser) {
            val i = enYakinOrnek(out, t)
            if (out[i].notaBasiSn == null) out[i] = out[i].copy(notaBasiSn = t)
        }
        return out
    }

    /**
     * Hızlı grupların nota düzeyi kararları (grubun ilk notası → karar). [gruplar] zaman sırasında akor grupları,
     * [samples] zamana göre sıralı; [offsetAt] akort kayması. Nota başı işlenmemişse boş.
     */
    fun kararlar(gruplar: List<List<Note>>, samples: List<PitchSample>, s: ScoringSettings, offsetAt: (Double) -> Double): Map<Note, Karar> {
        val x5 = s.x5
        val tepe = samples.mapNotNull { it.notaBasiSn }.sorted().toDoubleArray()
        if (tepe.isEmpty()) return emptyMap()
        val out = HashMap<Note, Karar>()
        for ((k, g) in gruplar.withIndex()) {
            val ilk = g.first()
            val d = g.maxOf { it.durationSec }
            if (d >= x5.pSure) continue
            val onceki = gruplar.getOrNull(k - 1)
            val b0 = enYakinTepe(tepe, ilk.startSec, min(ARAMA_SN, 0.5 * (onceki?.maxOf { it.durationSec } ?: d)), min(ARAMA_SN, 0.5 * d), Double.NEGATIVE_INFINITY)
                ?: run { sayac[1]++; null } ?: continue
            val kayma = b0 - ilk.startSec
            val yaziliSon = ilk.startSec + d
            val sonraki = gruplar.getOrNull(k + 1)
            // Sonraki nota bitişikse sonu onun nota başı; araya sus giriyorsa (ya da nota başı yoksa) yazılı son + kayma
            val b1 = sonraki?.takeIf { it.first().startSec - yaziliSon < Scorer.BITISIK_SN }?.let { sg ->
                enYakinTepe(tepe, sg.first().startSec, min(ARAMA_SN, 0.5 * d), min(ARAMA_SN, 0.5 * sg.maxOf { it.durationSec }), b0)
            } ?: (yaziliSon + kayma)
            if (b1 <= b0) continue
            val bas = b0 + min(x5.pGecis, GECIS_ORANI * (b1 - b0))
            val ham = arasi(samples, bas, b1)
            if (ham.isEmpty()) { sayac[2]++; continue }
            val gv = ham.filter { it.guvenilir }
            if (gv.size < s.minEvaluated * ham.size) { sayac[3]++; continue }
            val sesli = gv.filter { it.midi != null }
            if (sesli.size < x5.pKare) { sayac[4]++; continue }
            val sap = sesli.map { p ->
                val m = p.midi!!
                g.map { Pitch.centsOff(m, it.midi, s.forgiveOctave) }.minBy { abs(it) } - offsetAt(p.timeSec)
            }
            val sirali = sap.sorted()
            val n = sirali.size
            val med = if (n % 2 == 1) sirali[n / 2] else 0.5 * (sirali[n / 2 - 1] + sirali[n / 2])
            val uyum = sap.count { abs(it - med) <= UYUM_CENT }
            if (uyum * 2 <= n) { sayac[5]++; continue }
            var j = 0
            val kt = ham.map { p ->
                if (!p.guvenilir || p.midi == null) KareTani(p.timeSec, p.midi, p.guvenilir, p.kapandi, null, null, false)
                else KareTani(p.timeSec, p.midi, true, false, g.minBy { abs(Pitch.centsOff(p.midi, it.midi, s.forgiveOctave)) }, sap[j++], false)
            }
            out[ilk] = Karar(med, n, uyum.toDouble() / n, bas, b1, kt); sayac[0]++
        }
        return out
    }

    /** [t]'ye en yakın tepe, [t] − [once] … [t] + [sonra] içinde ve [alt]'tan büyük; yoksa null. */
    private fun enYakinTepe(tepe: DoubleArray, t: Double, once: Double, sonra: Double, alt: Double): Double? {
        var en: Double? = null
        for (x in tepe) {
            if (x < t - once || x <= alt) continue
            if (x > t + sonra) break
            if (en == null || abs(x - t) < abs(en - t)) en = x
        }
        return en
    }

    private fun enYakinOrnek(o: List<PitchSample>, t: Double): Int {
        var lo = 0; var hi = o.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (o[m].timeSec < t) lo = m + 1 else hi = m }
        if (lo >= o.size) return o.size - 1
        if (lo > 0 && t - o[lo - 1].timeSec <= o[lo].timeSec - t) return lo - 1
        return lo
    }

    private fun arasi(o: List<PitchSample>, from: Double, to: Double): List<PitchSample> {
        var lo = 0; var hi = o.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (o[m].timeSec < from) lo = m + 1 else hi = m }
        val out = ArrayList<PitchSample>()
        var i = lo
        while (i < o.size && o[i].timeSec < to) { out += o[i]; i++ }
        return out
    }
}
