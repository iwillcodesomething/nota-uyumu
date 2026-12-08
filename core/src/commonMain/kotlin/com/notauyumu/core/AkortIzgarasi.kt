package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Görev 7 A1 (K-065; ön-kayıt `docs/olcumler/a1-bas-onkayit.md`): şarkıcının kendi akort ızgarası. Yazılı notaya
 * BAKMADAN, ölçülen perdelerin yarım ses içindeki konumundan (cent mod 100) şarkıcının o anki akort referansını
 * kestirir: ±[pencereSn] saniyedeki kararlı, güvenilir karelerin dairesel ortalaması. Akort yavaş kaydığı için kestirim
 * zamanda sürekli tutulur (±100 c belirsizliğinde bir önceki değere en yakın dal; başlangıç 0), en çok ±[enCok] cent.
 *
 * Neden: gerçek kayıtta (Kızılcık Bas) şarkıcı kayıt boyunca +25 → +50 c tize kayıyor; Karar #3'ün hedefe ±tolerans
 * yakın ölçümlerden hesaplanan kayması bu kuyruğun yalnız ucunu görüyor (+9…+13 c), haksız kırmızıların çoğu buradan.
 * Izgara tek bir notadaki hatadan etkilenmez: ±100/±200 c ve oktav hatası ızgarayı değiştirmez (mod 100 aynı).
 *
 * Varsayılan kapalı ([ScoringSettings.akortIzgaraSn] = 0); kapalıyken puanlama bit bit aynıdır.
 */
object AkortIzgarasi {
    /** Kararlı kare: önceki güvenilir kareyle arası ≤ [KARARLI_SN] ve perde farkı ≤ [KARARLI_CENT]. */
    const val KARARLI_SN = 0.05
    const val KARARLI_CENT = 15.0
    /** Penceredeki en az kararlı kare; azsa önceki değer korunur. */
    const val EN_AZ_KARE = 15
    /** Dairesel yoğunlaşma (0..1) bunun altındaysa ızgara belirsiz: önceki değer korunur. */
    const val EN_AZ_R = 0.15

    /**
     * Yarım saniyelik adımlarla akort referansı (cent; + tiz). Dönen işlev zamana göre en yakın adımın değerini verir.
     * [samples] zamana göre sıralı.
     */
    fun ofset(samples: List<PitchSample>, pencereSn: Double, enCok: Double, dalSurekli: Boolean = true): (Double) -> Double {
        val t = ArrayList<Double>(); val cs = ArrayList<Double>(); val sn = ArrayList<Double>()
        var onceki: PitchSample? = null
        for (p in samples) {
            val m = p.midi
            if (m == null || !p.guvenilir) continue
            val o = onceki
            onceki = p
            if (o == null || p.timeSec - o.timeSec > KARARLI_SN || abs((m - o.midi!!) * 100) > KARARLI_CENT) continue
            val a = 2 * PI * ((m * 100) - 100 * floor(m)) / 100.0
            t += p.timeSec; cs += cos(a); sn += sin(a)
        }
        if (t.isEmpty()) return { 0.0 }
        val bas = floor(samples.first().timeSec * 2) / 2; val son = samples.last().timeSec
        val adim = ((son - bas) * 2).toInt() + 2
        val deger = DoubleArray(adim)
        var lo = 0; var hi = 0
        var sc = 0.0; var ss = 0.0
        var sonDeger = 0.0
        for (k in 0 until adim) {
            val c = bas + k / 2.0
            while (hi < t.size && t[hi] < c + pencereSn) { sc += cs[hi]; ss += sn[hi]; hi++ }
            while (lo < hi && t[lo] < c - pencereSn) { sc -= cs[lo]; ss -= sn[lo]; lo++ }
            val n = hi - lo
            if (n >= EN_AZ_KARE && hypot(sc, ss) / n >= EN_AZ_R) {
                val g = atan2(ss, sc) / (2 * PI) * 100 // (−50, 50]
                // önceki değere en yakın dal; K-082 C2b ([dalSurekli] false): ana değer (±100 c toptan kaymaya değişmez)
                sonDeger = if (dalSurekli) g + 100.0 * ((sonDeger - g) / 100.0).roundToLong() else g
            }
            deger[k] = sonDeger
        }
        return { x -> deger[((x - bas) * 2).roundToLong().coerceIn(0, adim - 1L).toInt()].coerceIn(-enCok, enCok) }
    }
}
