package com.notauyumu.core.kontrol.sizinti

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Referans üstüne kayıtta hoparlörden sızan BİLİNEN referansı kayıttan çıkarma (K-076 m.3(b); ön-kayıt
 * `docs/olcumler/v5-sizinti-b-onkayit.md`). Çevrimdışı, iki geçişli: 1. geçiş süzgeci dosyanın tamamında ısıtır (çıktı
 * atılır), 2. geçiş ısınmış durumla çıktıyı üretir. [Ayar.ileriMs] kadar mikrofon geciktirilir (hizalama hatasına nedensel
 * olmayan pay). Çekirdek: SpeexDSP `mdf.c` portu ([SpeexMdf], BSD-3).
 *
 * Girdi: [hizaliReferans] kaydın zaman çizgisine hizalanmış (ofset + saat kayması düzeltilmiş) çalınan sinyal, aynı
 * örnekleme ve kayıtla aynı uzunlukta olmalı (kısa ise sıfırla uzatılır). Hizalama başka modülün işi (`ReferansHizalama`).
 */
object SizintiCikarma {
    data class Ayar(
        /** Yankı süzgecinin kapsadığı süre (sn); oda kuyruğu. */
        val suzgecSn: Double = 0.5,
        /** Geçiş sayısı (1 = nedensel tek geçiş; 2 = ısınma + çıktı). */
        val gecis: Int = 2,
        /** Mikrofon gecikmesi (ms): süzgecin nedensel olmayan payı. */
        val ileriMs: Double = 10.0,
    )

    /** 20 ms'ye en yakın 2'nin kuvveti (16 kHz → 256, 22,05 kHz → 512). */
    fun kareBoyu(sr: Int): Int {
        val hedef = 0.02 * sr
        var k = 8
        while (k * 2 <= hedef * 1.5) k *= 2
        return k
    }

    fun temizle(ses: FloatArray, sr: Int, hizaliReferans: FloatArray, ayar: Ayar = Ayar()): FloatArray {
        val n = ses.size
        if (n == 0) return FloatArray(0)
        val kare = kareBoyu(sr)
        val ileri = (ayar.ileriMs * sr / 1000.0).roundToInt().coerceAtLeast(0)
        val N = n + ileri
        val kareSay = (N + kare - 1) / kare
        val L = kareSay * kare
        var mx = 1e-9
        for (v in ses) mx = max(mx, abs(v.toDouble()))
        for (i in 0 until minOf(n, hizaliReferans.size)) mx = max(mx, abs(hizaliReferans[i].toDouble()))
        val k = 30000.0 / mx
        val mik = DoubleArray(L); val ref = DoubleArray(L); val cik = DoubleArray(L)
        for (i in 0 until n) mik[i + ileri] = ses[i] * k
        for (i in 0 until minOf(n, hizaliReferans.size)) ref[i] = hizaliReferans[i] * k
        val mdf = SpeexMdf(kare, (ayar.suzgecSn * sr).roundToInt(), sr)
        repeat(max(1, ayar.gecis)) {
            for (f in 0 until kareSay) mdf.isle(mik, f * kare, ref, f * kare, cik, f * kare)
        }
        return FloatArray(n) { (cik[it + ileri] / k).toFloat() }
    }
}
