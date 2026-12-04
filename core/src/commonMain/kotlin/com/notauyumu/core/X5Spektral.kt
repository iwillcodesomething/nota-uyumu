package com.notauyumu.core

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * X5 aile 4 (bayrak [X5Yontem.s]; ön-kayıt `docs/olcumler/x5-aile-4-onkayit.md`): hızlı notada perde ÖLÇÜM katmanında,
 * kare kare değil notanın kararlı penceresindeki bütün sesten TEK spektral kestirimle bulunur.
 *
 * Hızlı nota: yazılı süresi < [HIZLI_SN] ve akor grubunda tek ([X5Ogrenilmis.hizliMi] ile aynı). Pencere: notanın eser
 * zamanındaki yazılı penceresi, başından [Ayar.gecisOrani]·süre dışlanır (geçiş); kalan < [EN_AZ_SN] ise nota değişmez.
 * Kestirici hedefsizdir (yazılı perde aday aralığında da seçimde de yok; Y-1, Y-3): [Kestirici.SHS] alt harmonik toplamı
 * (Hermes) ya da [Kestirici.ACF] bütün parçanın tek normalize fark fonksiyonu. Kestirim notanın penceresindeki güvenilir
 * sesli karelerin perdesinin yerine geçer; sessiz, güvenilmez ve kapının kapattığı kareler aynen kalır (R-5; ölçülebilen
 * nota kümesi değişmez). Kare medyanı (Y-39), kestirici oylaması (Y-38), kare uyumu ya da katlama (Y-37) değildir.
 */
object X5Spektral {
    const val HIZLI_SN = 0.25
    const val EN_AZ_SN = 0.03
    const val F_MIN = 55.0
    const val F_MAX = 1100.0
    /** SHS: harmonik sayısı, ağırlık (0,84^(h−1)), aday adımı (cent), harmonik üst sınırı (Hz). */
    const val SHS_H = 10
    const val SHS_W = 0.84
    const val SHS_ADIM_CENT = 10.0
    const val SHS_UST_HZ = 5000.0
    /** ACF: ilk çukur eşiği, kabul edilen en büyük normalize fark. */
    const val ACF_ESIK = 0.15
    const val ACF_RED = 0.5

    enum class Kestirici { SHS, ACF }

    data class Ayar(val kestirici: Kestirici = Kestirici.SHS, val gecisOrani: Double = 0.25) {
        val ad: String get() = "${kestirici.name}-G${(gecisOrani * 100).toInt()}"
    }

    /** Ürün ayarı (dev çift yarıda seçilen; ön-kayıt aşama 1). */
    val VARSAYILAN = Ayar()

    fun hizliMi(notes: List<Note>, i: Int): Boolean =
        notes[i].durationSec < HIZLI_SN && notes.count { it.chordGroup == notes[i].chordGroup } == 1

    /**
     * [kareler] (zamana göre sıralı, eser zamanı) içinde her hızlı notanın penceresindeki güvenilir sesli karelerin
     * perdesi tek kestirimle değişir. [ez]: örnek sırası → eser zamanı (ölçümle aynı eşleme; artan).
     */
    fun uygula(kareler: List<PitchSample>, ses: FloatArray, sr: Int, notes: List<Note>, ez: (Double) -> Double, ayar: Ayar = VARSAYILAN): List<PitchSample> {
        if (kareler.isEmpty() || ses.isEmpty()) return kareler
        val out = kareler.toMutableList()
        val z = DoubleArray(kareler.size) { kareler[it].timeSec }
        for (i in notes.indices) {
            if (!hizliMi(notes, i)) continue
            val n = notes[i]
            val a = altSinir(z, n.startSec); val b = altSinir(z, n.endSec)
            if ((a until b).none { kareler[it].guvenilir && kareler[it].midi != null }) continue
            val s0 = ornek(ez, ses.size, n.startSec + ayar.gecisOrani * n.durationSec)
            val s1 = ornek(ez, ses.size, n.endSec)
            if (s1 - s0 < EN_AZ_SN * sr) continue
            val m = kestir(ses, sr, s0, s1, ayar.kestirici) ?: continue
            for (j in a until b) { val k = kareler[j]; if (k.guvenilir && k.midi != null) out[j] = k.copy(midi = m) }
        }
        return out
    }

    /** [ses][a, b) parçasının tek perde kestirimi (MIDI); kestirim yoksa null. */
    fun kestir(ses: FloatArray, sr: Int, a: Int, b: Int, k: Kestirici): Double? {
        val x = DoubleArray(b - a) { ses[a + it].toDouble() }
        val ort = x.average()
        for (i in x.indices) x[i] -= ort
        val rms = sqrt(x.sumOf { it * it } / x.size)
        if (rms < 1e-4) return null
        val f = when (k) { Kestirici.SHS -> shs(x, sr); Kestirici.ACF -> acf(x, sr) } ?: return null
        return Pitch.freqToMidi(f)
    }

    private fun shs(x: DoubleArray, sr: Int): Double? {
        val n = Fft.kuvvet2(max(2 * x.size, sr / 2))
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (i in x.indices) re[i] = x[i] * (0.5 - 0.5 * cos(2 * PI * i / (x.size - 1)))
        Fft(n).transform(re, im)
        val yari = n / 2
        val a = DoubleArray(yari + 1) { sqrt(re[it] * re[it] + im[it] * im[it]) }
        val df = sr.toDouble() / n
        fun genlik(f: Double): Double { val p = f / df; val i = p.toInt(); if (i >= yari) return 0.0; val r = p - i; return a[i] * (1 - r) + a[i + 1] * r }
        val ust = min(SHS_UST_HZ, sr / 2.0 - df)
        val adim = 2.0.pow(SHS_ADIM_CENT / 1200.0)
        val adaylar = ArrayList<Double>(); var f0 = F_MIN
        while (f0 <= F_MAX) { adaylar += f0; f0 *= adim }
        val s = DoubleArray(adaylar.size) { c ->
            var t = 0.0; var w = 1.0
            for (h in 1..SHS_H) { val fh = h * adaylar[c]; if (fh > ust) break; t += w * genlik(fh); w *= SHS_W }
            t
        }
        var en = 0
        for (c in s.indices) if (s[c] > s[en]) en = c
        if (s[en] <= 0.0) return null
        // parabolik inceltme (log frekans ekseninde)
        val sap = if (en in 1 until s.size - 1) { val d = s[en - 1] - 2 * s[en] + s[en + 1]; if (d < 0) 0.5 * (s[en - 1] - s[en + 1]) / d else 0.0 } else 0.0
        return adaylar[en] * adim.pow(sap)
    }

    private fun acf(x: DoubleArray, sr: Int): Double? {
        val tMin = (sr / F_MAX).toInt().coerceAtLeast(2)
        val tMax = min((sr / F_MIN).toInt(), x.size / 2)
        if (tMax <= tMin + 2) return null
        val w = x.size - tMax
        val d = DoubleArray(tMax + 2)
        for (tau in 1..tMax) {
            var t = 0.0
            for (i in 0 until w) { val e = x[i] - x[i + tau]; t += e * e }
            d[tau] = t
        }
        val c = DoubleArray(tMax + 2) { 1.0 }
        var top = 0.0
        for (tau in 1..tMax) { top += d[tau]; c[tau] = if (top > 0) d[tau] * tau / top else 1.0 }
        var sec = -1
        var tau = tMin
        while (tau <= tMax) {
            if (c[tau] < ACF_ESIK) { while (tau + 1 <= tMax && c[tau + 1] < c[tau]) tau++; sec = tau; break }
            tau++
        }
        if (sec < 0) { sec = tMin; for (t in tMin..tMax) if (c[t] < c[sec]) sec = t }
        if (c[sec] > ACF_RED) return null
        val p = if (sec in 2 until tMax) { val a = c[sec - 1]; val b = c[sec]; val e = c[sec + 1]; val dd = a - 2 * b + e; if (dd > 0) 0.5 * (a - e) / dd else 0.0 } else 0.0
        return sr / (sec + p)
    }

    private fun altSinir(z: DoubleArray, t: Double): Int {
        var lo = 0; var hi = z.size
        while (lo < hi) { val m = (lo + hi) ushr 1; if (z[m] < t) lo = m + 1 else hi = m }
        return lo
    }

    /** Eser zamanı [t]'ye karşılık gelen ilk örnek sırası ([ez] artan; ikili arama). */
    fun ornek(ez: (Double) -> Double, boy: Int, t: Double): Int {
        var lo = 0; var hi = boy
        while (lo < hi) { val m = (lo + hi) ushr 1; if (ez(m.toDouble()) < t) lo = m + 1 else hi = m }
        return lo
    }
}
