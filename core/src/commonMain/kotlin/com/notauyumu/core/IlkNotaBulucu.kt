package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * V2 "İlk notanı bul" (20.12.2026). Uygulama partinin ilk notasını çalar, sonra dinler; korist sesini o notaya
 * oturtana kadar ekranda kaç cent tiz ya da pes olduğu görünür.
 *
 * Karar penceresi: son [tutmaSn] saniye; sesin girişinden sonraki ilk [girisSn] saniye pencereye girmez (girişte ses
 * ve ölçer oturmaz). "Buldun" için hepsi gerekir:
 *  - pencerenin en az [sesliOran] kadarı sesli,
 *  - sesli karelerin merkezi (%10 kırpılmış ortalama: vibratonun ortası) ±[toleransCent] içinde,
 *  - pencerenin iki yarısının merkezi de ±[toleransCent] içinde (hedefin içinden kayarak geçen ses sayılmaz),
 *  - çeyrekler arası açıklık ≤ [enCokAciklikCent] (vibrato olur, kayma ve titrek arama olmaz).
 * Ortanca değil kırpılmış ortalama: yarım vibrato döngüsü pencereye fazla girince ortanca 4 cent'e kadar kayıyordu
 * (30 cent pes ses 26 cent görünüyordu); ortalama vibratonun ortasını tutar (ölçüm 20.12, IlkNotaBulucuTest).
 * Doğru söyleyeni kaçırmamak ve 30 cent pes sesi "buldun" saymamak ölçütün iki yüzü (IlkNotaBulucuTest).
 *
 * [oktavAffet] kapalıyken bir oktav aşağı ya da yukarı söyleyiş "buldun" sayılmaz, [Durum.oktav] ile söylenir.
 */
class IlkNotaBulucu(
    val hedefMidi: Int,
    val toleransCent: Double = 25.0,
    val oktavAffet: Boolean = false,
    val tutmaSn: Double = 1.0,
    val girisSn: Double = 0.25,
    val sesliOran: Double = 0.8,
    val enCokAciklikCent: Double = 80.0,
    /** Ekrandaki sayı: son bu kadar saniyenin sesli karelerinin ortancası. */
    val gosterimSn: Double = 0.6,
) {
    enum class Yon { SESSIZ, PES, TIZ, ICINDE }

    /**
     * @param cent ekranda gösterilecek sapma (sesli kare yoksa null); oktav affı yoksa oktav kaymasından arındırılmış
     *   (oktav ayrıca [oktav] ile bildirilir)
     * @param oktav −1: bir oktav pes, +1: bir oktav tiz, 0: aynı oktav (yalnız [oktavAffet] kapalıyken)
     * @param ilerleme 0..1, "buldun"a ne kadar yakın (karar penceresinin dolan kısmı; ekrandaki çubuk)
     */
    data class Durum(val cent: Double?, val yon: Yon, val oktav: Int, val ilerleme: Double, val buldun: Boolean)

    private val zaman = ArrayList<Double>()
    /** Süren sesli bölümün başladığı an (0,15 sn'den uzun sessizlikten sonra); sessizken null. */
    private var sesBasi: Double? = null
    private var sonSesli = -1.0
    private val sapma = ArrayList<Double?>()   // ham cent (oktav katlanmamış), sessizde null
    /** "Buldun" bir kez olunca kalır (korist sesini bıraktıktan sonra da ekran "Buldun" der). */
    var buldun: Boolean = false
        private set

    fun sifirla() { zaman.clear(); sapma.clear(); buldun = false; sesBasi = null; sonSesli = -1.0 }

    /** Bir perde karesi ekler: eser dışı zaman (sn, artan), MIDI (null: sessiz). */
    fun ekle(t: Double, midi: Double?): Durum {
        zaman += t; sapma += midi?.let { (it - hedefMidi) * 100.0 }
        if (midi != null) {
            if (sesBasi == null || t - sonSesli > 0.15) sesBasi = t
            sonSesli = t
        } else if (t - sonSesli > 0.15) sesBasi = null
        // Pencerenin biraz ötesini tut; eskisini at
        while (zaman.size > 2 && zaman[0] < t - tutmaSn - 0.5) { zaman.removeAt(0); sapma.removeAt(0) }
        return durum(t)
    }

    private fun katla(c: Double): Pair<Double, Int> {
        // En yakın oktava göre katla: (−600, 600] aralığı ve oktav sayısı
        var k = 0; var x = c
        while (x > 600.0) { x -= 1200.0; k++ }
        while (x <= -600.0) { x += 1200.0; k-- }
        return x to k
    }

    private fun durum(t: Double): Durum {
        val gosterim = ArrayList<Double>()
        for (i in zaman.indices) if (zaman[i] > t - gosterimSn) sapma[i]?.let { gosterim += it }
        val hamOrtanca = merkez(gosterim)
        val (gosterilen, oktav) = when {
            hamOrtanca == null -> null to 0
            else -> katla(hamOrtanca).let { (c, k) -> if (oktavAffet) c to 0 else c to k.coerceIn(-1, 1) }
        }
        val karar = kararVer(t)
        if (karar.first) buldun = true
        val yon = when {
            gosterilen == null -> Yon.SESSIZ
            abs(gosterilen) <= toleransCent && oktav == 0 -> Yon.ICINDE
            gosterilen < 0 || (abs(gosterilen) <= toleransCent && oktav < 0) -> Yon.PES
            else -> Yon.TIZ
        }
        return Durum(gosterilen, yon, oktav, if (buldun) 1.0 else karar.second, buldun)
    }

    /** (karar, ilerleme): ilerleme = pencerenin sondan geriye, ölçütü bozmadan dolan kısmı / [tutmaSn]. */
    private fun kararVer(t: Double): Pair<Boolean, Double> {
        val bas = t - tutmaSn
        val idx = zaman.indices.filter { zaman[it] > bas }
        if (idx.isEmpty()) return false to 0.0
        // Penceredeki kapsama: ilk kare pencerenin başına yakın olmalı (yeni başlayan dinlemede erken karar yok)
        val kapsam = (t - zaman[idx.first()]) / tutmaSn
        val sesli = idx.mapNotNull { sapma[it] }
        val girisBitti = sesBasi?.let { bas >= it + girisSn } ?: false
        val oran = sesli.size.toDouble() / idx.size
        // İlerleme: sondan geriye ardışık "içeride" karelerin süresi (gösterim için; karar ondan bağımsız)
        var icSure = 0.0
        for (i in zaman.indices.reversed()) {
            val c = sapma[i] ?: break
            val k = if (oktavAffet) katla(c).first else c
            if (abs(k) > toleransCent) break
            icSure = t - zaman[i]
        }
        val ilerleme = min(0.95, icSure / (tutmaSn + girisSn))
        if (!girisBitti || kapsam < 0.9 || oran < sesliOran || sesli.size < 8) return false to ilerleme
        val katli = sesli.map { if (oktavAffet) katla(it).first else it }
        val m = merkez(katli)!!
        if (abs(m) > toleransCent) return false to ilerleme
        val orta = bas + tutmaSn / 2
        val ilk = idx.filter { zaman[it] <= orta }.mapNotNull { sapma[it] }.map { if (oktavAffet) katla(it).first else it }
        val ikinci = idx.filter { zaman[it] > orta }.mapNotNull { sapma[it] }.map { if (oktavAffet) katla(it).first else it }
        val m1 = merkez(ilk) ?: return false to ilerleme
        val m2 = merkez(ikinci) ?: return false to ilerleme
        if (abs(m1) > toleransCent || abs(m2) > toleransCent) return false to ilerleme
        val s = katli.sorted()
        val aciklik = s[(s.size * 3) / 4] - s[s.size / 4]
        if (aciklik > enCokAciklikCent) return false to ilerleme
        return true to 1.0
    }

    companion object {
        /** %10 kırpılmış ortalama (her uçtan); boşsa null. */
        fun merkez(x: List<Double>): Double? {
            if (x.isEmpty()) return null
            val s = x.sorted(); val k = s.size / 10
            val orta = s.subList(k, s.size - k)
            return orta.sum() / orta.size
        }

        fun ortanca(x: List<Double>): Double? {
            if (x.isEmpty()) return null
            val s = x.sorted(); val n = s.size
            return if (n % 2 == 1) s[n / 2] else (s[n / 2 - 1] + s[n / 2]) / 2
        }

        /**
         * Partinin [ilkOlcu]'dan (1 tabanlı sıra) başlayan ilk notası; akorda ilk yazılan. Nota yoksa null.
         */
        fun hedefNota(line: VoiceLine, ilkOlcu: Int = 1): Note? =
            line.notes.filter { it.measureIndex >= ilkOlcu }.minByOrNull { it.startSec }

        /**
         * Çalınacak ton: yumuşak org benzeri (temel + azalan harmonikler), 40 ms yükselme ve 120 ms sönme. Kulaklıksız
         * çalarken mikrofon dinlemeye başlamadan önce biter (V2 çalma ve dinlemeyi sırayla yapar).
         */
        fun ton(midi: Int, hiz: Int, sn: Double, duzey: Float = 0.35f): FloatArray {
            val f = Pitch.midiToFreq(midi.toDouble())
            val n = (sn * hiz).toInt()
            val yuk = (0.04 * hiz).toInt().coerceAtLeast(1); val son = (0.12 * hiz).toInt().coerceAtLeast(1)
            val harm = doubleArrayOf(1.0, 0.5, 0.3, 0.18, 0.1)
            val top = harm.sum()
            return FloatArray(n) { i ->
                val t = i.toDouble() / hiz
                var v = 0.0
                for (h in harm.indices) {
                    val fh = f * (h + 1)
                    if (fh < hiz / 2.0 - 500) v += harm[h] * sin(2 * PI * fh * t)
                }
                val zarf = when {
                    i < yuk -> i.toDouble() / yuk
                    i > n - son -> (n - i).toDouble() / son
                    else -> 1.0
                } * (0.85 + 0.15 * exp(-t * 3))
                (v / top * zarf * duzey).toFloat()
            }
        }
    }
}
