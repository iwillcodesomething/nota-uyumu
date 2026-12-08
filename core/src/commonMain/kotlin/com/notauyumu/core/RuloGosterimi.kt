package com.notauyumu.core

import kotlin.math.exp

/**
 * Görev 7 §5.2: piyano rulosunun gösterim kuralları. Yalnız çizimi etkiler; puanlama ham ölçümlerle yapılır.
 * Android (`PracticeScreen`) ve web (`ui.ts`) aynı kodu kullanır.
 */
object RuloGosterimi {
    /** Dikey ölçek: partinin en pes ve en tiz notasına bu kadar yarım ses pay. */
    const val PAY = 2

    /** Rulonun dikey aralığı (MIDI, iki uç dâhil): partinin aralığı ±[PAY]. Notasız partide Sol3–Sol4. */
    fun aralik(enPes: Int?, enTiz: Int?): IntRange =
        if (enPes == null || enTiz == null || enTiz < enPes) 55..67 else (enPes - PAY)..(enTiz + PAY)

    fun aralik(line: VoiceLine): IntRange =
        if (line.notes.isEmpty()) aralik(null, null) else aralik(line.lowestMidi, line.highestMidi)
}

/** Çizilecek bir perde noktası. [midi] null: ses yok (çizgi kesilir). [kopuk]: önceki noktaya çizgi çekilmez. */
data class CizgiNoktasi(val t: Double, val midi: Double?, val kopuk: Boolean)

/**
 * Görev 7 §5.2 perde çizgisi: son [pencereSn] (50 ms) içindeki ölçümlerin ortancası, ardından zaman sabiti [tauSn]
 * olan üstel yumuşatma. Ses yoksa nokta boştur; sesten sonra, [kesmeSn]'den uzun boşlukta ya da hedef nota
 * değişince yeni parça başlar (ortanca penceresi ve yumuşatma sıfırlanır, önceki noktaya çizgi çekilmez).
 * Böylece nota geçişlerinde dikey bağlantı çizilmez.
 */
class PerdeCizgisi(
    private val pencereSn: Double = 0.05,
    private val tauSn: Double = 0.04,
    private val kesmeSn: Double = 0.08,
) {
    private val pencere = ArrayDeque<Pair<Double, Double>>()
    private var y = Double.NaN
    private var sonT = Double.NaN
    private var sonHedef: Int? = null
    private var sesVardi = false

    fun sifirla() { pencere.clear(); y = Double.NaN; sonT = Double.NaN; sonHedef = null; sesVardi = false }

    /** [hedef]: o anki hedef notanın kimliği (ör. `chordGroup`); hedef yoksa null. */
    fun ekle(t: Double, midi: Double?, hedef: Int?): CizgiNoktasi {
        if (midi == null || midi.isNaN()) {
            sesVardi = false; pencere.clear(); y = Double.NaN; sonT = t
            return CizgiNoktasi(t, null, true)
        }
        val yeni = !sesVardi || sonT.isNaN() || t - sonT > kesmeSn || hedef != sonHedef
        if (yeni) { pencere.clear(); y = Double.NaN }
        pencere.addLast(t to midi)
        while (pencere.isNotEmpty() && pencere.first().first < t - pencereSn) pencere.removeFirst()
        val sirali = pencere.map { it.second }.sorted()
        val orta = if (sirali.size % 2 == 1) sirali[sirali.size / 2] else (sirali[sirali.size / 2 - 1] + sirali[sirali.size / 2]) / 2
        y = if (y.isNaN()) orta else y + (1 - exp(-(t - sonT).coerceAtLeast(0.0) / tauSn)) * (orta - y)
        sonT = t; sonHedef = hedef; sesVardi = true
        return CizgiNoktasi(t, y, yeni)
    }
}
