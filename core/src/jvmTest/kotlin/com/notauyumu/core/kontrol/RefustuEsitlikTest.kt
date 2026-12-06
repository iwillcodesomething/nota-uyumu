package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertNotNull

/**
 * K-076 ürün kapısı eşitlik testi: altın dosyalar (`resources/refustu-esitlik/`) referans üstüne kayıt motoru birleşmeden
 * ÖNCEKİ iş dalı motoruyla (0720c60; commit b65ad7a) üretildi. Sentetik, telifsiz girdiler: referans üstü kayıt (sızıntılı),
 * eşliksiz, kulaklık benzeri (sızıntısız), susar benzeri (yalnız sızıntı). Sonuç JSON'u bit bit altınla aynı olmalı.
 */
class RefustuEsitlikTest {
    private val sr = 16000

    private class Durum(val ad: String, val kayit: FloatArray, val referans: FloatArray?, val eser: Score)

    private fun durumlar(): List<Durum> {
        val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12)
        val a = EsitlikSentez.ornek(sr, susar = false, yanlis = yanlis, sizintisiz = false, tohum = 3)
        val b = EsitlikSentez.ornek(sr, susar = false, yanlis = yanlis, sizintisiz = true, tohum = 4)
        val c = EsitlikSentez.ornek(sr, susar = true, sizintisiz = false, tohum = 5)
        return listOf(
            Durum("referansli", a.kayit, a.referans, a.eser),
            Durum("esliksiz", b.kayit, null, b.eser),
            Durum("kulaklik", b.kayit, b.referans, b.eser),
            Durum("susar", c.kayit, c.referans, c.eser),
        )
    }

    /** Ürün motoru, anahtar KAPALI (varsayılan); çalınan referans girdide VERİLİR (Android'deki seçim) ama yok sayılmalı. */
    private fun kos(d: Durum, ayar: KontrolAyari = KontrolAyari()): String = UrunKontrol.urun(ayar).kontrolEt(girdi(d)) { _, _ -> }.json()

    private fun girdi(d: Durum) = KontrolGirdisi(d.kayit, sr, d.eser, "esitlik", "Soprano",
        calinanReferans = d.referans, calinanReferansOrnekleme = if (d.referans != null) sr else 0)

    /**
     * Altınlar b65ad7a'da (merge öncesi iş dalı 0720c60 + yalnız bu test) `ALTIN_YAZ=1` ile o kodun motorundan yazıldı; o
     * sürümde [KontrolGirdisi]'nde çalınan referans alanı yoktu (motor referansı hiç görmezdi). Burada aynı ses + referans
     * verilir, anahtar kapalı: sonuç bit bit aynı olmalı. Altın yeniden ÜRETİLMEZ (yeni kodla üretmek kanıtı boşa çıkarır).
     */
    @Test fun kapaliyken_mergeOncesiMotorlaBitBitAyni() {
        for (d in durumlar()) {
            val altin = javaClass.getResource("/refustu-esitlik/${d.ad}.json")?.readText()
            assertNotNull(altin, "altın yok: ${d.ad}")
            assertEquals(altin, kos(d), "${d.ad}: anahtar kapalıyken sonuç merge öncesinden farklı")
        }
    }

    /** Anahtar açıkken referans üstü sentetik kayıtta yeni yol (ürün hizası + kalıntı temizleme) devrede; kapalıyken değil. */
    @Test fun acikken_referansUstuKayittaYeniYol() {
        val d = durumlar().first { it.ad == "referansli" }
        val acik = KontrolAyari(deneyselRefustu = true)
        assertEquals(KontrolAyari.DENEYSEL_KALINTI, acik.motorAyari().kalinti)
        assertEquals(3.0, acik.motorAyari().kalinti!!.oranEsikDb)
        assertEquals(0.5, acik.motorAyari().kalinti!!.sizintiSinamaDb)
        assertTrue(acik.motorAyari().kalinti!!.sinamaEslikKosulu)
        assertNull(SembolikKontrolMotoru(KontrolAyari().motorAyari()).referansOnHizala(girdi(d)), "kapalıyken hizalama yapılmamalı")
        val on = SembolikKontrolMotoru(acik.motorAyari()).referansOnHizala(girdi(d))
        assertNotNull(on?.kalintiHizasi, "açıkken ürün hizası referansı kayıtta bulmalı")
        val a = kos(d, acik)
        assertNotEquals(javaClass.getResource("/refustu-esitlik/referansli.json")!!.readText(), a, "açıkken sonuç eski yolla aynı kaldı")
        assertIs<YerSonucu.Bulundu>(KontrolSonucu.json(a).yer)
    }
}

/** Telifsiz sentetik referans üstü kayıt (KalintiSentez düzeni; hiza nesnesi olmadan, merge öncesi kodda da derlenir). */
internal object EsitlikSentez {
    class SesNota(val bas: Double, val son: Double, val midi: Double)
    class Ornek(val kayit: FloatArray, val referans: FloatArray, val eser: Score)

    private fun ses(sr: Int, n: Int, notalar: List<SesNota>, vibHz: Double, vibCent: Double, egim: Double, faz0: Double): FloatArray {
        val y = FloatArray(n)
        for (nt in notalar) {
            val i0 = (nt.bas * sr).toInt().coerceAtLeast(0); val i1 = min(n, (nt.son * sr).toInt())
            var ph = faz0
            val f0 = 440.0 * 2.0.pow((nt.midi - 69) / 12.0)
            val hm = (4500.0 / f0).toInt().coerceAtLeast(1)
            for (i in i0 until i1) {
                val t = (i - i0).toDouble() / sr
                val r = min(1.0, t / 0.2)
                ph += 2 * PI * f0 * 2.0.pow(vibCent * r * sin(2 * PI * vibHz * t) / 1200) / sr
                val z = min(1.0, t / 0.03) * min(1.0, (nt.son - nt.bas - t) / 0.06).coerceAtLeast(0.0)
                var s = 0.0
                for (h in 1..hm) s += sin(h * ph) / h.toDouble().pow(egim)
                y[i] += (0.2 * z * s).toFloat()
            }
        }
        return y
    }

    private fun piyano(sr: Int, n: Int, notalar: List<SesNota>): FloatArray {
        val y = FloatArray(n)
        for (nt in notalar) {
            val i0 = (nt.bas * sr).toInt().coerceAtLeast(0); val i1 = min(n, (nt.son * sr).toInt())
            val f = 440.0 * 2.0.pow((nt.midi - 69) / 12.0)
            for (i in i0 until i1) {
                val t = (i - i0).toDouble() / sr
                var s = 0.0
                for (k in 0 until 6) s += 0.6.pow(k) * sin(2 * PI * f * (k + 1) * t)
                y[i] += (0.15 * s * exp(-2.5 * t) * min(1.0, (nt.son - nt.bas - t) / 0.03).coerceAtLeast(0.0)).toFloat()
            }
        }
        return y
    }

    private fun oda(x: FloatArray, sr: Int, rt60: Double, drrDb: Double, tohum: Int): FloatArray {
        val r = Random(tohum)
        val L = (rt60 * sr).toInt()
        val h = FloatArray(L) { i -> if (i == 0) 0f else ((r.nextDouble() * 2 - 1) * exp(-6.9 * i / (rt60 * sr))).toFloat() }
        var e = 0.0; for (v in h) e += v.toDouble() * v
        val k = sqrt(10.0.pow(-drrDb / 10) / e)
        for (i in 1 until L) h[i] = (h[i] * k).toFloat()
        h[0] = 1f
        return Fft.evris(x, h).copyOf(x.size)
    }

    private fun hoparlor(x: FloatArray, sr: Int, hp: Double, lp: Double, doyma: Double): FloatArray {
        val ah = exp(-2 * PI * hp / sr); val al = exp(-2 * PI * lp / sr)
        var yh = 0.0; var xp = 0.0; var yl = 0.0
        val ust = x.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1e-9f)
        return FloatArray(x.size) { i ->
            yh = ah * (yh + x[i] - xp); xp = x[i].toDouble()
            yl = (1 - al) * yh + al * yl
            (tanh(doyma * yl / ust) / doyma * ust).toFloat()
        }
    }

    private fun guc(x: FloatArray): Double { var s = 0.0; for (v in x) s += v.toDouble() * v; return s / x.size.coerceAtLeast(1) }

    private const val SURE = 0.75
    private const val NOTA = 16

    fun eser(): Score {
        val r = Random(5); var p = 69
        val sop = (0 until NOTA).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(62, 76) }
            Note(p, i * SURE, SURE, i / 4 + 1, null, i)
        }
        val alto = sop.map { it.copy(midi = it.midi - listOf(3, 4, 5, 7)[it.chordGroup % 4]) }
        val piy = (sop + alto).map { it.copy(midi = it.midi - 12) }
        val olculer = (0 until NOTA / 4).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        return Score("Eşitlik", null, listOf(VoiceLine("s", "Soprano", "Soprano", sop), VoiceLine("a", "Alto", "Alto", alto),
            VoiceLine("p", "Piyano", VoiceLine.ACCOMPANIMENT, piy)), olculer, 80.0)
    }

    fun ornek(sr: Int, susar: Boolean, yanlis: Map<Int, Int> = emptyMap(), sizintisiz: Boolean, tohum: Int, duzeyDb: Double = 0.0): Ornek {
        val e = eser()
        val bosluk = 0.5
        val refN = ((e.durationSec + bosluk + 1.0) * sr).toInt()
        fun hat(id: String) = e.lines.single { it.id == id }.notes
        fun yay(ns: List<Note>) = ns.map { SesNota(it.startSec + bosluk, it.endSec + bosluk - 0.02, it.midi.toDouble()) }
        val ref = FloatArray(refN)
        fun ekle(x: FloatArray, db: Double) { val k = sqrt(10.0.pow(db / 10) / guc(x).coerceAtLeast(1e-12)) * 0.05; for (i in x.indices) ref[i] += (x[i] * k).toFloat() }
        ekle(ses(sr, refN, yay(hat("s")), 5.1, 45.0, 0.7, 0.3), 0.0)
        ekle(ses(sr, refN, yay(hat("a")), 5.7, 35.0, 0.9, 1.1), -1.0)
        ekle(piyano(sr, refN, yay(hat("p"))), -5.0)
        val hiz = 1.0004; val kBas = 1.2
        val kayN = ((kBas + refN.toDouble() / sr / hiz + 0.5) * sr).toInt()
        val calan = FloatArray(kayN)
        for (i in calan.indices) {
            val rs = (i.toDouble() / sr - kBas) * hiz * sr
            val j = rs.toInt(); if (j < 0 || j + 1 >= refN) continue
            val a = rs - j; calan[i] = ((1 - a) * ref[j] + a * ref[j + 1]).toFloat()
        }
        var sizinti = oda(hoparlor(calan, sr, 220.0, 7000.0, 1.8), sr, 0.45, 1.0, tohum + 7)
        val r = Random(tohum)
        val soylenen = ArrayList<SesNota>()
        if (!susar) for ((i, n) in hat("s").withIndex()) {
            val b = kBas + (n.startSec + bosluk) / hiz + r.nextDouble(-0.03, 0.03)
            val s = kBas + (n.endSec + bosluk) / hiz - 0.04
            soylenen += SesNota(b, s, n.midi + (yanlis[i] ?: 0) + r.nextDouble(-0.08, 0.08))
        }
        val korist = if (susar) FloatArray(kayN) else oda(ses(sr, kayN, soylenen, 5.9, 55.0, 0.8, 2.0), sr, 0.45, 6.0, tohum + 11)
        val gk = if (susar) 1e-4 else guc(korist)
        val ks = sqrt(gk / 10.0.pow(duzeyDb / 10) / guc(sizinti).coerceAtLeast(1e-12))
        sizinti = FloatArray(kayN) { if (sizintisiz) 0f else (sizinti[it] * ks).toFloat() }
        val rn = Random(tohum + 3)
        val gA = sqrt(gk) * 10.0.pow(-35.0 / 20) * sqrt(3.0)
        val kayit = FloatArray(kayN) { (korist[it] + sizinti[it] + gA * (rn.nextDouble() * 2 - 1)).toFloat() }
        return Ornek(kayit, ref, e)
    }
}
