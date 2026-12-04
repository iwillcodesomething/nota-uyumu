package com.notauyumu.core.siniflandirici

import com.notauyumu.core.KareKapisi
import com.notauyumu.core.Pitch
import com.notauyumu.core.SwiftF0Sonuc
import kotlin.math.abs
import kotlin.math.round

/**
 * EK3 X2 (K-045) kapı karar kuralı: mn04 lojistik pencere puanlarından ([PencerePuanlari]) ve SwiftF0 çıktısından
 * ([SwiftF0Sonuc]) kare kararı. Hedef notaya bakmaz (Y-1): yalnız pencere puanı, SwiftF0 güveni ve perdenin sürekliliği.
 * Yabancı denen kare "değerlendirilemedi" olur (R-3; HedefliOlcer). `scripts/x2_kapi_kural.py` ile aynı kurallar; kural
 * ve eşik yalnız eğitim yarısında seçilir, ölçüt dışarıda tutulan yarıda alınır.
 *
 * - [KapiKurali.PENCERE]: kareye en yakın pencere (1 sn pencere, 0,25 sn adım).
 * - [KapiKurali.YARIM_SANIYE]: merkezi kareye ±0,25 sn uzaklıktaki pencerelerin ortalaması.
 * - [KapiKurali.DIZI]: SwiftF0'ın kesintisiz sesli dizisi (komşu kareler |Δ| < 80 c) tek karar alır: dizinin
 *   [baş − 0,25, son + 0,25] aralığına merkezi düşen pencerelerin ortalaması (nota düzeyinin notaya bakmayan karşılığı).
 * - [KapiKurali.DIZI_GUVEN]: DIZI + dizinin ortalama SwiftF0 güveni ≥ 0,9 ise puana [guvenPay] eklenir.
 * SwiftF0'ın sessiz dediği karede (YIN yolu ses bulabilir) en yakın pencere kararı geçerlidir.
 * X5.2 (f) `ifade` (varsayılan kapalı): DIZI kurallarında dizi yalnız sessiz karede ya da ≥ [IFADE_SICRAMA_CENT] sıçramada
 * kesilir; hızlı pasajın (kesintisiz sesli, < 700 c adımlı) tamamı tek karar alır (kısa notalar ayrı ayrı, kendi çevresindeki
 * 0,5 sn'lik pencere ortalamasıyla yargılanmaz). Hedefe bakmaz: yalnız SwiftF0 sesliliği ve perde adımı.
 */
enum class KapiKurali { PENCERE, YARIM_SANIYE, DIZI, DIZI_GUVEN }

class DiziKapisi private constructor(
    private val kareSn: DoubleArray,
    private val karePuan: DoubleArray,
    private val pencere: PencerePuanlari,
    val esik: Double,
) : KareKapisi {
    override fun yabanci(tKayitSn: Double): Boolean {
        if (pencere.sayi == 0) return false
        if (kareSn.isNotEmpty()) {
            val adim = if (kareSn.size > 1) kareSn[1] - kareSn[0] else 0.016
            val i = round((tKayitSn - kareSn[0]) / adim).toInt()
            if (i in kareSn.indices && !karePuan[i].isNaN()) return karePuan[i] < esik
        }
        return pencere.puan[enYakin(pencere, tKayitSn)] < esik
    }

    companion object {
        const val SICRAMA_CENT = 80.0
        /** X5.2 (f): ifade düzeyinde dizide kesme sıçraması (oktav ve harmonik sıçraması yine keser). */
        const val IFADE_SICRAMA_CENT = 700.0
        const val YARIM = 0.25

        private fun enYakin(p: PencerePuanlari, t: Double): Int =
            round((t - SesTuruSiniflandirici.PENCERE_SN / 2) / SesTuruSiniflandirici.ADIM_SN).toInt().coerceIn(0, p.sayi - 1)

        private fun ortalama(p: PencerePuanlari, a: Double, b: Double, yedek: Int): Double {
            var s = 0.0; var n = 0
            for (j in 0 until p.sayi) if (p.merkezSn[j] >= a && p.merkezSn[j] <= b) { s += p.puan[j]; n++ }
            return if (n > 0) s / n else p.puan[yedek]
        }

        /**
         * [sw] kare zamanları kayıt başından saniye. [esik] verilmezse lojistik kapının eşiği ([PencerePuanlari.esik]).
         * Sessiz karelerin puanı NaN tutulur (yabanci(t) orada en yakın pencereye düşer).
         */
        fun olustur(p: PencerePuanlari, sw: SwiftF0Sonuc, kural: KapiKurali, esik: Double = p.esik, guvenPay: Double = 1.0, ifade: Boolean = false): DiziKapisi {
            val sicrama = if (ifade) IFADE_SICRAMA_CENT else SICRAMA_CENT
            val n = sw.size
            val t = sw.zamanSn
            val puan = DoubleArray(n) { Double.NaN }
            if (p.sayi == 0) return DiziKapisi(t, puan, p, esik)
            val midi = DoubleArray(n) { i -> if (sw.sesli(i) && sw.hz[i] > 0) Pitch.freqToMidi(sw.hz[i]) else Double.NaN }
            when (kural) {
                KapiKurali.PENCERE -> for (i in 0 until n) if (!midi[i].isNaN()) puan[i] = p.puan[enYakin(p, t[i])]
                KapiKurali.YARIM_SANIYE -> for (i in 0 until n) if (!midi[i].isNaN()) puan[i] = ortalama(p, t[i] - YARIM, t[i] + YARIM, enYakin(p, t[i]))
                KapiKurali.DIZI, KapiKurali.DIZI_GUVEN -> {
                    var i = 0
                    while (i < n) {
                        if (midi[i].isNaN()) { i++; continue }
                        var k = i + 1
                        while (k < n && !midi[k].isNaN() && abs(midi[k] - midi[k - 1]) * 100 < sicrama) k++
                        var v = ortalama(p, t[i] - YARIM, t[k - 1] + YARIM, enYakin(p, t[i]))
                        if (kural == KapiKurali.DIZI_GUVEN) {
                            var g = 0.0; for (q in i until k) g += sw.guven[q]
                            if (g / (k - i) >= 0.9) v += guvenPay
                        }
                        for (q in i until k) puan[q] = v
                        i = k
                    }
                }
            }
            return DiziKapisi(t, puan, p, esik)
        }
    }
}
