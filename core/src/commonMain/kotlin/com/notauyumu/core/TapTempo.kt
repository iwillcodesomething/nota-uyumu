package com.notauyumu.core

/**
 * Dokunarak tempo verme: şef ya da korist vuruşlara dokunur, son dokunuşlar arasındaki aralıkların medyanından
 * ♩/dk hesaplanır. 2 saniyeden uzun ara yeni bir saymaya başlar. Kayıt ve notada tempo işareti yoksa kullanılır.
 */
class TapTempo(private val keep: Int = 8) {
    private val taps = ArrayList<Double>()

    /** [timeSec]: dokunuş anı. Dönen: en az 3 dokunuştan sonra ♩/dk (30–240), öncesinde null. */
    fun tap(timeSec: Double): Double? {
        if (taps.isNotEmpty() && timeSec - taps.last() > 2.0) taps.clear()
        taps += timeSec
        while (taps.size > keep) taps.removeAt(0)
        if (taps.size < 3) return null
        val gaps = taps.zipWithNext { a, b -> b - a }.sorted()
        val g = gaps[gaps.size / 2]
        return (60.0 / g).coerceIn(30.0, 240.0)
    }

    val count: Int get() = taps.size
    fun reset() = taps.clear()
}
