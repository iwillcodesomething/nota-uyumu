package com.notauyumu.core.kontrol

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * K-051 eşlik algısı (v5 F2 tur 3; ön-kayıt docs/olcumler/v5-f2-tur3-onkayit.md). Tek sesli korist kaydında belirgin tonal
 * tepeler korist perdesinin harmoniklerindedir; başka partiler ya da piyano aynı anda başka harmonik dizileri getirir.
 *
 * Sesli karelerde (her [ADIM]. kare) belirgin tepelerden kaydın şimdiki f0'ının ya da son [GECMIS_SN] sn'deki KENDİ
 * perdelerinin (çeyrek ses ızgarası; önceki notanın yankı kuyruğu) bir harmoniğine ±[TOL_CENT] c yakın olmayanlar yabancıdır.
 * Yabancı tepe sayısı ≥ [EN_AZ_YABANCI] olan kare "çok perdeli"; puan = çok perdeli kare payı. Hedef notaya ve yazılı
 * partiye bakmaz (Y-1, Y-44 farkı): yalnız kaydın kendi spektrumu ve kendi f0'ı.
 *
 * Tur 1–2'nin harmonik dışı tepe ENERJİ payı ortalaması eşlikli/eşliksiz kayıtları ayırmadı (Y-47): ±%3 tolerans vibratoyu,
 * kendi yankı kuyruğunu yabancı sayıyordu.
 */
object EslikAlgisi {
    /** Belirgin tepe: komşu ±20 kutunun ortancasından en az bu kadar (dB) yüksek; karenin en yükseğinden en çok [ALT_DB] aşağı. */
    var BELIRGIN_DB = 12.0
    var ALT_DB = 40.0
    /** Harmoniğe yakınlık (cent; en az 1,5 kutu). */
    var TOL_CENT = 70.0
    /** Kendi yankısı: son bu kadar saniyedeki kendi perdelerinin harmonikleri de "kendi". */
    var GECMIS_SN = 0.3
    /** Çok perdeli kare: en az bu kadar yabancı belirgin tepe. */
    var EN_AZ_YABANCI = 2
    var ADIM = 2
    var ALT_HZ = 80.0
    var UST_HZ = 4000.0

    /** [ilerleme] (0..1) kare taramasında ara ara çağrılır; puanı değiştirmez, iptal noktasıdır. */
    fun puan(ses: FloatArray, sr: Int, kareSn: DoubleArray, kareMidi: DoubleArray, ilerleme: ((Double) -> Unit)? = null): Double {
        if (ses.isEmpty() || sr <= 0) return Double.NaN
        val n = Fft.kuvvet2((0.07 * sr).roundToInt()).coerceAtLeast(256)
        val fft = Fft(n)
        val pencere = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / (n - 1)) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        val kutu = sr.toDouble() / n
        val lo = max(1, (ALT_HZ / kutu).toInt()); val hi = min(n / 2 - 2, (UST_HZ / kutu).toInt())
        val db = DoubleArray(n / 2)
        val komsu = DoubleArray(41)
        val oran = 2.0.pow(TOL_CENT / 1200) - 1
        val refler = ArrayList<Double>()
        val goruldu = HashSet<Int>()
        var sayi = 0; var cok = 0
        var gecmisBas = 0
        var k = 0
        while (k < kareSn.size) {
            val m = kareMidi[k]
            val c = (kareSn[k] * sr).roundToInt()
            if (!m.isNaN() && c - n / 2 >= 0 && c + n / 2 <= ses.size) {
                for (i in 0 until n) { re[i] = ses[c - n / 2 + i] * pencere[i]; im[i] = 0.0 }
                fft.transform(re, im)
                var mx = -1e9
                for (i in 0 until n / 2) { db[i] = 10 * log10(re[i] * re[i] + im[i] * im[i] + 1e-24); if (i in lo..hi && db[i] > mx) mx = db[i] }
                // kendi perdeleri: şimdiki f0 + son GECMIS_SN sn'deki sesli kareler (çeyrek ses ızgarası, yinelenmez)
                while (gecmisBas < k && kareSn[gecmisBas] < kareSn[k] - GECMIS_SN) gecmisBas++
                refler.clear(); goruldu.clear(); refler += hz(m)
                for (q in gecmisBas..k) {
                    val mq = kareMidi[q]; if (mq.isNaN()) continue
                    val izgara = (mq * 2).roundToInt()
                    if (goruldu.add(izgara)) refler += hz(izgara / 2.0)
                }
                var yabanci = 0
                for (i in lo..hi) {
                    if (db[i] < db[i - 1] || db[i] < db[i + 1] || db[i] < mx - ALT_DB) continue
                    val a = max(0, i - 20); val b = min(n / 2 - 1, i + 20); val say = b - a + 1
                    for (j in a..b) komsu[j - a] = db[j]
                    komsu.sort(0, say)
                    if (db[i] - komsu[say / 2] < BELIRGIN_DB) continue
                    val f = i * kutu
                    val tol = max(f * oran, 1.5 * kutu)
                    val kendi = refler.any { f0 -> val h = (f / f0).roundToInt(); h >= 1 && abs(f - h * f0) <= tol }
                    if (!kendi) yabanci++
                }
                sayi++
                if (yabanci >= EN_AZ_YABANCI) cok++
            }
            k += ADIM
            if (ilerleme != null && k % 128 == 0) ilerleme(k.toDouble() / kareSn.size)
        }
        ilerleme?.invoke(1.0)
        return if (sayi == 0) Double.NaN else cok.toDouble() / sayi
    }

    private fun hz(midi: Double) = 440.0 * 2.0.pow((midi - 69) / 12)
}
