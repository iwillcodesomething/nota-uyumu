package com.notauyumu.core

import com.notauyumu.core.hoparlor.HedefliPerde

/**
 * Görev 5 T1: hedef bilgili, çok perdeli perde ölçer (kulaklıklı ve eşliksiz söyleme).
 *
 * Kör YIN tek bir "en baskın" perde bulur; kayıtta ya da odada başka sesler de varsa (alıştırma kayıtlarında öbür
 * partiler) ona kayabilir. Bu ölçer, o an söylenmesi gereken notayı bilir ve yalnız onun harmonik bantlarında
 * (±130 cent arama, ±12 oktav adayı) kanıt arar ([HedefliPerde]). Notadan bilinen öbür partilerin o anki perdelerinin
 * harmonikleriyle çakışan bantlar hesaba katılmaz. Hedef parti başka bir partiyle aynı perdede ya da oktavda olduğu
 * için yeterli serbest bant kalmazsa ölçüm "değerlendirilemedi" ([PitchSample.guvenilir] = false) olur ve puana
 * katılmaz.
 *
 * Birleşik karar: kör YIN temiz seste daha hassastır. YIN'in bulduğu perde hedefe (ya da bir oktav altına/üstüne)
 * [YIN_KABUL_CENT] yakınsa YIN kullanılır; değilse (ses yok, başka bir sese kaymış ya da gerçekten yanlış) hedefli
 * kanıt kullanılır. Böylece maskeleme yalnız YIN'in şüpheli olduğu karelerde devreye girer.
 *
 * [parti]: söylenen parti; [obur]: aynı eserin öbür partilerinin notaları (eser zamanında). Zaman ekseni: ses
 * örneği i, eser zamanı i / sr + [baslangicSn] anıdır.
 */
/** YIN'in hedefe bu kadar (cent) yakın ölçümü doğrudan kabul edilir. */
const val YIN_KABUL_CENT = 150.0

class HedefliOlcer(
    val sr: Int,
    private val parti: VoiceLine,
    obur: List<Note>,
    private val baslangicSn: Double = 0.0,
    val adim: Int = 512,
    /** Öbür partilerin kaç harmoniği "dolu" sayılır (insan sesi; hoparlör sentezinden az). */
    calanHarmonik: Int = 6,
) {
    private val bulucu = HedefliPerde(sr, null, calanHarmonik = calanHarmonik)
    val pencere = bulucu.pencere
    private val notalar = parti.notes.sortedBy { it.startSec }
    private val oburSirali = obur.sortedBy { it.startSec }

    private fun hedefler(t: Double): IntArray = notalar.filter { it.startSec <= t && it.endSec > t }.map { it.midi }.toIntArray()

    private fun oburAt(t: Double): IntArray {
        val yarim = pencere / 2.0 / sr
        val a = t - yarim; val b = t + yarim
        return oburSirali.filter { it.startSec < b && it.endSec > a }.map { it.midi }.distinct().toIntArray()
    }

    /** Bütün kaydı ölçer; her [adim] örnekte bir ölçüm (pencerenin ortasının zamanıyla). */
    fun olc(ses: FloatArray): List<PitchSample> {
        // Kör YIN (uygulamanın kulaklıklı yolu) ölçümleri, zamana göre
        val pt = PitchTracker(sr)
        val y = pt.push(ses)
        val yinT = DoubleArray(y.size / 2) { (y[2 * it] - pt.windowSec * sr / 2) / sr + baslangicSn }
        val yinM = DoubleArray(y.size / 2) { y[2 * it + 1].toDouble() }
        var yi = 0
        val out = ArrayList<PitchSample>()
        val buf = FloatArray(pencere)
        var bas = 0
        while (bas + pencere <= ses.size) {
            ses.copyInto(buf, 0, bas, bas + pencere)
            val t = baslangicSn + (bas + pencere / 2).toDouble() / sr
            val h = hedefler(t)
            while (yi + 1 < yinT.size && kotlin.math.abs(yinT[yi + 1] - t) <= kotlin.math.abs(yinT[yi] - t)) yi++
            val yin = if (yinT.isNotEmpty() && kotlin.math.abs(yinT[yi] - t) <= 0.03 && !yinM[yi].isNaN()) yinM[yi] else null
            if (h.isEmpty()) out += PitchSample(t, yin, true)
            // YIN hedefe ya da hedefin bir oktav altına/üstüne yakınsa YIN'e güvenilir: alttan oktav söyleyen sesin
            // harmonikleri hedefin bütün harmoniklerini kapsar, hedefli kanıt oktav hatasını göremez (K-018: oktav hata)
            else if (yin != null && h.any { m -> intArrayOf(0, -12, 12).any { o -> kotlin.math.abs((yin - m - o) * 100) <= YIN_KABUL_CENT } }) out += PitchSample(t, yin, true)
            else {
                val k = bulucu.kare(buf, null, h, oburAt(t), adim.toDouble() / sr)
                out += PitchSample(t, k.midi, k.guvenilir)
            }
            bas += adim
        }
        return out
    }
}
