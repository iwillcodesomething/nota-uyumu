package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-076 tur 5 (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md §9): sentetik, telifsiz ([KalintiSentez]).
 * §9.1 kayıt bayrağında puanlanan koşulu ([KalintiTemizleyici.Ayar.kayitPuanKosulu]), §9.2 oktav tutarlılığı grisi
 * ([KalintiTemizleyici.Ayar.oktavTutarlilik]). İkisi de varsayılan kapalı; kapalıyken sonuç bit bit aynı.
 */
class KalintiTur5Test {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)

    private fun girdi(o: KalintiSentez.Ornek) = KontrolGirdisi(o.kayit, sr, o.eser, "kalinti", "Soprano",
        calinanReferans = o.referans, calinanReferansOrnekleme = sr, calinanHiza = o.hiza)

    private fun motor(a: KalintiTemizleyici.Ayar) = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = a))

    /** Varsayılan ayar yeni bayrakların kapalı hâliyle aynı ve bayraklar açıkça false verildiğinde sonuç bit bit aynı. */
    @Test fun bayraklarKapaliykenBitBitAyni() {
        assertEquals(false, KalintiTemizleyici.Ayar().kayitPuanKosulu)
        assertEquals(false, KalintiTemizleyici.Ayar().oktavTutarlilik)
        for ((partili, susar) in listOf(true to false, true to true, false to false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = susar, yanlis = if (susar) emptyMap() else yanlis, duzeyDb = 0.0, tohum = 51)
            val a = motor(KalintiTemizleyici.Ayar()).kontrolEt(girdi(o)) { _, _ -> }
            val b = motor(KalintiTemizleyici.Ayar(kayitPuanKosulu = false, oktavTutarlilik = false)).kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(a.json(), b.json())
        }
    }

    /** §9.1 / §9.2 açıkken susan koriste (referansta kendi partisi var / yok) yeşil ve puanlanan yine 0 (M-RU.2 yönü). */
    @Test fun acikken_susanKoristtePuanlananYok() {
        val ikisi = motor(KalintiTemizleyici.Ayar(kayitPuanKosulu = true, oktavTutarlilik = true))
        for (partili in listOf(true, false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 52)
            val s = ikisi.kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(0, s.notalar.count { it.durum == NotaDurumu.DOGRU }, "susan koriste yeşil (partili=$partili)")
            assertEquals(0, s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }, "susan koriste puanlanan (partili=$partili)")
        }
    }

    /** §9.2: gerçek oktav hatası (korist oktav üstü söylüyor: bölüt de kayar) gri olmaz, yakalanır; öbür yanlışlar da. */
    @Test fun oktavTutarliligi_gercekOktavHatasiniKorur() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 23)
        val s = motor(KalintiTemizleyici.Ayar(oktavTutarlilik = true, kayitPuanKosulu = true)).kontrolEt(girdi(o)) { _, _ -> }
        println("KALINTI tur5: hatalar ${s.hatalar.map { "${it.tur}${it.notaIndeksleri}" }} güvenilmez ${s.eslikNedeniyleGuvenilmez}")
        for (i in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && (it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV) }, "nota $i yakalanmadı: ${s.hatalar}")
        assertTrue(s.hatalar.any { 11 in it.notaIndeksleri && it.tur == HataTuru.OKTAV }, "oktav hatası OKTAV olarak yakalanmalı: ${s.hatalar}")
    }
}
