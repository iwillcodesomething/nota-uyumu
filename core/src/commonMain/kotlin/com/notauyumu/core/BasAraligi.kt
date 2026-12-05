package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * K-065 / bas üç yöntem (ön-kayıt `docs/olcumler/bas-uc-yontem-onkayit.md`): bas aralığına özgü üç ölçüm yöntemi, her biri
 * ayrı ve varsayılan kapalı. Hiçbiri yazılı perdeyi KARAR için kullanmaz; yazılı nota yalnız kapsam (bas aralığı) ve zaman
 * sınırı (pencere nota dışına taşmasın) için okunur.
 *
 * - [temelOran] (yöntem 1, `BAS_TEMEL`): kör kestirimin (YIN ya da SwiftF0) temel mi, 2. harmonik mi, alt harmonik mi
 *   olduğu tek spektrumun harmonik yapısından ([temelDogrula]).
 * - [uzunPencere] (yöntem 2, `BAS_UZUN`): bas karesinde kör kestirim daha uzun pencereden ([uzunYin], [uzunSwift]).
 * - [korSinif] (yöntem 3, `BAS_SINIF`): kör oktav kararının ([OktavKarari]) bas aralığında ±1 yarım ses / ±1902 c adayları.
 */
data class BasAyar(
    val temelOran: Double? = null,
    /** Yöntem 2 pencere süresi (ms). */
    val uzunPencere: Double? = null,
    val korSinif: KorSinif = KorSinif.KAPALI,
) {
    enum class KorSinif { KAPALI, BESLI, HEPSI }

    val olcumAcik: Boolean get() = temelOran != null || uzunPencere != null

    /** Önbellek / çıktı adı eki ("" kapalıyken: eski adlar ve anahtarlar bit bit aynı). */
    val ek: String get() = (temelOran?.let { "-bt${(it * 100).toInt()}" } ?: "") + (uzunPencere?.let { "-bu${it.toInt()}" } ?: "") +
        (if (korSinif == KorSinif.KAPALI) "" else "-bs" + korSinif.name.lowercase())

    companion object {
        val KAPALI = BasAyar()

        /** `BAS_TEMEL=<oran>`, `BAS_UZUN=<ms>`, `BAS_SINIF=besli|hepsi` (boş: kapalı). */
        fun ortamdan(env: (String) -> String? = { null }): BasAyar = BasAyar(
            temelOran = env("BAS_TEMEL")?.toDoubleOrNull(),
            uzunPencere = env("BAS_UZUN")?.toDoubleOrNull(),
            korSinif = when (env("BAS_SINIF")?.lowercase()) { null, "", "0" -> KorSinif.KAPALI; "besli" -> KorSinif.BESLI; "hepsi" -> KorSinif.HEPSI
                else -> error("BAS_SINIF: besli | hepsi") },
        )
    }
}

object BasAraligi {
    /** Bas aralığının üst sınırı (MIDI): Sol3 ([HedefliOlcer.BAS_UST_MIDI] ile aynı). */
    const val UST_MIDI = 55.0

    /**
     * Bas partisi: adı Bas/Bass/Basso/B ile başlıyor ya da yazılı notalarının ortancası Mi3'ün (52) altında. Parti düzeyinde
     * bir özellik; notanın yazılı perdesi karara girmez.
     */
    fun basPartisi(parti: VoiceLine): Boolean {
        val ad = parti.name.trim().lowercase()
        if (Regex("^(bas|bass|basso|basses|b)([ .0-9]|$)").containsMatchIn(ad)) return true
        val m = parti.notes.map { it.midi }.sorted()
        return m.isNotEmpty() && m[m.size / 2] < 52
    }

    /** Kapsam: kör ölçülen perde < Sol3, ya da o anki yazılı nota < Sol3, ya da parti bas partisi. */
    fun kapsamda(korMidi: Double?, yazili: Note?, partiBas: Boolean): Boolean =
        partiBas || (korMidi != null && korMidi < UST_MIDI) || (yazili != null && yazili.midi < UST_MIDI)

    /** Pencerelenmiş [w] dizisinin DFT'sinin [f] Hz'deki gücü (genlik², uzunluğa göre ölçekli). */
    private fun guc(w: DoubleArray, sr: Int, f: Double): Double {
        val n = w.size
        var re = 0.0; var im = 0.0
        val w0 = 2 * PI * f / sr
        // Özyinelemeli dönüşüm (her örnekte cos/sin çağırmadan)
        val cw = cos(w0); val sw = sin(w0)
        var c = 1.0; var s = 0.0
        for (i in 0 until n) {
            re += w[i] * c; im -= w[i] * s
            val c2 = c * cw - s * sw; s = s * cw + c * sw; c = c2
        }
        return (re * re + im * im) / (n.toDouble() * n)
    }

    /** [f] çevresinde (±25 c, üç nokta) en güçlü değer: hafif vibrato ve kestirim hatası için. */
    private fun tepe(w: DoubleArray, sr: Int, f: Double): Double {
        if (f <= 0 || f >= sr / 2.0) return 0.0
        val k = 2.0.pow(25.0 / 1200)
        return maxOf(guc(w, sr, f / k), guc(w, sr, f), guc(w, sr, f * k))
    }

    /**
     * Yöntem 1: kör kestirim [f0Midi]'nin temel olup olmadığı, [a, b) örneklerinin tek spektrumundan (hedefsiz).
     * - Alt oktav (f0 aslında 2. harmonik): f0/2'nin tek katlarının (f0/2, 3f0/2, 5f0/2, 7f0/2) enerjisi f0'ın katlarının
     *   (f0, 2f0, 3f0, 4f0) enerjisinin en az [oran] katıysa temel f0/2 → −12.
     * - Üst oktav (f0 alt harmonik): f0'ın tek katları (f0, 3f0, 5f0, 7f0) çift katlarının (2f0, 4f0, 6f0, 8f0) [oran]/4
     *   katından azsa temel 2f0 → +12.
     * Aksi hâlde (ya da pencere çok kısaysa) [f0Midi] olduğu gibi.
     */
    fun temelDogrula(x: FloatArray, a: Int, b: Int, sr: Int, f0Midi: Double, oran: Double): Double {
        val f0 = Pitch.midiToFreq(f0Midi)
        // f0/2 ile f0'ı Hann ana lobunda ayırmak için pencere en az f0/2'nin 4 periyodu (8 / f0 sn)
        if (b - a < 8.0 * sr / f0) return f0Midi
        val n = b - a
        val w = DoubleArray(n) { i -> x[a + i] * (0.5 - 0.5 * cos(2 * PI * i / (n - 1))) }
        var tekY = 0.0; var ciftY = 0.0
        for (h in 1..8) { val e = tepe(w, sr, h * f0 / 2); if (h % 2 == 1) tekY += e else ciftY += e }
        if (ciftY > 0 && tekY >= oran * ciftY) return f0Midi - 12
        var tek = 0.0; var cift = 0.0
        for (h in 1..8) { val e = tepe(w, sr, h * f0); if (h % 2 == 1) tek += e else cift += e }
        if (cift > 0 && tek < oran / 4 * cift) return f0Midi + 12
        return f0Midi
    }

    /**
     * Yöntem 2 (YIN): [merkez] örneğine ortalanmış [uzunlukMs] süreli pencere, [notaA, notaB) nota sınırlarına (örnek) kırpılır;
     * kırpılmış pencere [enAz] analiz örneğinden (kısa pencere: 1024) kısaysa null (kısa pencerenin değeri kalır). ≥ 32 kHz girişte PitchTracker gibi
     * ikiye seyreltilir. Güven ≤ [guven] ya da ses yoksa null.
     */
    fun uzunYin(x: FloatArray, sr: Int, merkez: Double, uzunlukMs: Double, notaA: Double, notaB: Double, enAz: Int = 1024, guven: Double = 0.75): Double? {
        val dec = if (sr >= 32000) 2 else 1
        val yarim = uzunlukMs / 1000 * sr / 2.0
        val a = maxOf(0.0, merkez - yarim, notaA).toInt(); val b = minOf(x.size.toDouble(), merkez + yarim, notaB).toInt()
        val n = (b - a) / dec
        if (n < enAz) return null
        val buf = FloatArray(n) { i -> if (dec == 2) (x[a + 2 * i] + x[minOf(x.size - 1, a + 2 * i + 1)]) * 0.5f else x[a + i] }
        val r = YinDetector(sr / dec, n).detect(buf)
        return if (r.freq > 0 && r.confidence > guven) Pitch.freqToMidi(r.freq) else null
    }

    /**
     * Yöntem 2 (SwiftF0): modelin pencereleri sabit (STFT 512–2048 örnek, 16 kHz); uzun pencere, [merkezSn] çevresinde
     * [uzunlukSn] süreli, nota sınırına ([notaA], [notaB], sn) kırpılmış aralıktaki sesli karelerin ortancası. Sesli kare
     * < 3 ise null.
     */
    fun uzunSwift(r: SwiftF0Sonuc, merkezSn: Double, uzunlukSn: Double, notaA: Double, notaB: Double): Double? {
        val a = maxOf(merkezSn - uzunlukSn / 2, notaA); val b = minOf(merkezSn + uzunlukSn / 2, notaB)
        if (b <= a || r.size == 0) return null
        val i0 = kotlin.math.ceil(a / SwiftF0.KARE_SN).toInt().coerceAtLeast(0)
        val i1 = kotlin.math.floor(b / SwiftF0.KARE_SN).toInt().coerceAtMost(r.size - 1)
        val v = ArrayList<Double>()
        for (i in i0..i1) if (r.sesli(i) && r.hz[i] > 0) v += Pitch.freqToMidi(r.hz[i])
        if (v.size < 3) return null
        v.sort()
        return v[v.size / 2]
    }
}
