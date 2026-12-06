package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-076 tur 8b (ön-kayıt docs/olcumler/v5-refustu-tur8b-onkayit.md §3): sentetik, telifsiz ([KalintiSentez]).
 * Y-A kayıt bayrağında yeşil korunur ([KalintiTemizleyici.Ayar.bayrakYesilKorur]), Y-B bölüt başına bayrak
 * ([KalintiTemizleyici.Ayar.bolutOlcu]), Y-C ayrı nota eşiği ([KalintiTemizleyici.Ayar.notaEsikDb]). Üçü de varsayılan
 * kapalı; kapalıyken sonuç bit bit aynı.
 */
class KalintiTur8bTest {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)

    private fun girdi(o: KalintiSentez.Ornek) = KontrolGirdisi(o.kayit, sr, o.eser, "kalinti", "Soprano",
        calinanReferans = o.referans, calinanReferansOrnekleme = sr, calinanHiza = o.hiza)

    private fun motor(a: KalintiTemizleyici.Ayar) = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = a))

    private fun ornekler() = listOf(true to false, true to true, false to false).map { (partili, susar) ->
        KalintiSentez.ornek(sr, koristPartisi = partili, susar = susar, yanlis = if (susar) emptyMap() else yanlis, duzeyDb = 0.0, tohum = 81)
    }

    /** Varsayılan ayar üç bayrağın kapalı hâli; açıkça kapalı verildiğinde sonuç bit bit aynı. */
    @Test fun bayraklarKapaliykenBitBitAyni() {
        val v = KalintiTemizleyici.Ayar()
        assertEquals(false, v.bayrakYesilKorur); assertEquals(null, v.bolutOlcu); assertEquals(null, v.notaEsikDb)
        for (o in ornekler()) {
            val a = motor(KalintiTemizleyici.Ayar(oranEsikDb = 3.0)).kontrolEt(girdi(o)) { _, _ -> }
            val b = motor(KalintiTemizleyici.Ayar(oranEsikDb = 3.0, bayrakYesilKorur = false, bolutOlcu = null, notaEsikDb = null)).kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(a.json(), b.json())
        }
    }

    /** Y-C'nin ayrı sayım yolu: nota eşiği ürün eşiğine eşitken sonuç eski yolla bit bit aynı (bayrak sayımı da aynı). */
    @Test fun notaEsigiUrunEsiginEsitkenAyni() {
        for (o in ornekler()) for (e in listOf(3.0, 9.0)) {
            val a = motor(KalintiTemizleyici.Ayar(oranEsikDb = e)).kontrolEt(girdi(o)) { _, _ -> }
            val b = motor(KalintiTemizleyici.Ayar(oranEsikDb = e, notaEsikDb = e)).kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(a.json(), b.json(), "eşik $e")
        }
    }

    /** Üçü birden açıkken susan koriste (referansta kendi partisi var / yok) yeşil ve puanlanan yine 0 (M-RU.2 yönü). */
    @Test fun acikken_susanKoristtePuanlananYok() {
        for (a in listOf(KalintiTemizleyici.Ayar(oranEsikDb = 3.0, bayrakYesilKorur = true, notaEsikDb = 0.0),
            KalintiTemizleyici.Ayar(oranEsikDb = 3.0, bolutOlcu = 4, notaEsikDb = 0.0))) for (partili in listOf(true, false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 82)
            val s = motor(a).kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(0, s.notalar.count { it.durum == NotaDurumu.DOGRU }, "susan koriste yeşil (partili=$partili)")
            assertEquals(0, s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }, "susan koriste puanlanan (partili=$partili)")
        }
    }

    /**
     * Y-A anlamı: kayıt bayrağı kalıntı grisinden konduğunda (burada kayıt eşiği 0: tek kalıntı grisi notası bayrağı koyar) ve
     * korist açıkça ölçülüyorsa yeşiller bayrak öncesiyle aynı, kırmızı kalmaz, hata listesi boş, kayıt yine "güvenilir değil".
     */
    @Test fun yesilKorur_bayrakliKayittaKirmiziGriYesilKalir() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 81)
        val taban = KalintiTemizleyici.Ayar(oranEsikDb = 9.0, kayitGriEsik = 0.0)
        val once = motor(taban.copy(kayitGriEsik = 2.0)).kontrolEt(girdi(o)) { _, _ -> }
        val kGri = once.notalar.count { it.griNeden == GriNeden.ESLIK }
        val puan = once.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
        assertTrue(kGri > 0 && puan > kGri, "sentetik durum bayrak koşulunu sağlamalı (kalıntı grisi $kGri, puanlanan $puan)")
        val eski = motor(taban).kontrolEt(girdi(o)) { _, _ -> }
        assertTrue(eski.eslikNedeniyleGuvenilmez); assertEquals(0, eski.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI })
        val s = motor(taban.copy(bayrakYesilKorur = true)).kontrolEt(girdi(o)) { _, _ -> }
        assertTrue(s.eslikNedeniyleGuvenilmez)
        assertEquals(once.notalar.filter { it.durum == NotaDurumu.DOGRU }, s.notalar.filter { it.durum == NotaDurumu.DOGRU })
        assertTrue(once.notalar.count { it.durum == NotaDurumu.DOGRU } > 0)
        assertEquals(0, s.notalar.count { it.durum == NotaDurumu.HATALI }); assertEquals(0, s.hatalar.size)
    }

    /** Y-B anlamı: bölütlerin bir kısmı gri, kalanında karar bayrak öncesiyle aynı; gri bölütte puanlanan yok. */
    @Test fun bolut_yalnizKalintiliBolutGri() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 81)
        val taban = KalintiTemizleyici.Ayar(oranEsikDb = 9.0, kayitGriEsik = 0.0)
        val once = motor(taban.copy(kayitGriEsik = 2.0)).kontrolEt(girdi(o)) { _, _ -> }
        val s = motor(taban.copy(bolutOlcu = 1)).kontrolEt(girdi(o)) { _, _ -> }
        assertTrue(s.eslikNedeniyleGuvenilmez)
        assertEquals(once.notalar.size, s.notalar.size)
        val griOlcu = once.notalar.filter { it.griNeden == GriNeden.ESLIK }.map { it.olcu }.toSet()
        for ((a, b) in once.notalar.zip(s.notalar)) {
            if (a.olcu in griOlcu) assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, b.durum) else assertEquals(a, b)
        }
        assertTrue(s.notalar.any { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }, "en az bir bölüt açık kalmalı")
    }
}
