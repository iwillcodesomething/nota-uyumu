package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Otomatik gecikme ölçümü. Hoparlörden bilinen anlarda kısa, perdeli bipler çalınır; mikrofon, şarkı söylerken
 * kullanılan zincirin aynısıyla (perde algılayıcı + yumuşatma) dinler. Her bipin "duyulduğu an" ile çalındığı an
 * arasındaki fark, uygulamanın söyleyeni geç gördüğü süredir: çıkış + giriş gecikmesi + algılayıcı gecikmesi.
 * Sonuç bu farkların medyanıdır; bipler birbirini tutmazsa (gürültü, sessiz ortam yok, hoparlör kısık) sonuç verilmez.
 */
object GecikmeOlcumu {
    const val BIP_MIDI = 81 // La5, 880 Hz: konuşma ve oda gürültüsünün üstünde, telefon hoparlöründe net
    const val BIP_SAYISI = 8
    const val ARALIK_SN = 0.8
    const val BIP_SN = 0.3
    const val BASLANGIC_SN = 0.6

    /** Biplerin eser olarak tanımı; çalma motoru bunu bildiği her eser gibi çalar. */
    fun bipEseri(): Score {
        val notes = (0 until BIP_SAYISI).map { i ->
            Note(BIP_MIDI, BASLANGIC_SN + i * ARALIK_SN, BIP_SN, measureIndex = 1, chordGroup = i)
        }
        val son = BASLANGIC_SN + BIP_SAYISI * ARALIK_SN + 0.6
        return Score(
            title = "Gecikme ölçümü", composer = null,
            lines = listOf(VoiceLine("bip", "Bip", "Bip", notes)),
            measures = listOf(Measure(1, "1", 0.0, son, emptyList())),
            tempoBpm = 75.0,
        )
    }

    /** Biplerin beklenen başlangıçları. */
    fun beklenen(): List<Double> = (0 until BIP_SAYISI).map { BASLANGIC_SN + it * ARALIK_SN }

    data class Sonuc(val gecikmeMs: Int, val duyulanBip: Int, val yayilmaMs: Int)

    /**
     * [ornekler]: gecikme telafisi SIFIRken toplanan perde örnekleri. Her bip için, başladığı andan sonraki ilk
     * "bip perdesinde" örnek aranır. En az yarısı duyulmalı ve ortadaki yarının yayılması 60 ms'yi aşmamalı.
     */
    fun hesapla(ornekler: List<PitchSample>, beklenen: List<Double> = beklenen(), midi: Int = BIP_MIDI): Sonuc? {
        val sirali = ornekler.sortedBy { it.timeSec }
        val farklar = beklenen.mapNotNull { e ->
            sirali.firstOrNull { s -> s.timeSec >= e - 0.05 && s.timeSec <= e + 0.6 && s.midi != null && abs(s.midi - midi) <= 1.0 }
                ?.let { it.timeSec - e }
        }.sorted()
        if (farklar.size < beklenen.size / 2) return null
        val med = farklar[farklar.size / 2]
        val q1 = farklar[farklar.size / 4]; val q3 = farklar[(farklar.size * 3) / 4]
        val yayilma = q3 - q1
        if (yayilma > 0.06) return null
        return Sonuc((med * 1000).roundToInt().coerceIn(0, 600), farklar.size, (yayilma * 1000).roundToInt())
    }
}
