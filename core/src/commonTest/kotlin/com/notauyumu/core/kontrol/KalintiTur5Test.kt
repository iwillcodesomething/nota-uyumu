package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * K-076 tur 5 (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md §9): sentetik, telifsiz ([KalintiSentez]).
 * 9-A kayıt bayrağında puanlanan koşulu ([KalintiTemizleyici.Ayar.kayitPuanKosulu]); varsayılan kapalı, kapalıyken sonuç
 * bit bit aynı. (9-B oktav tutarlılığı birim testte tutmadı ve geri alındı: YASAKLI Y-81.)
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
        for ((partili, susar) in listOf(true to false, true to true, false to false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = susar, yanlis = if (susar) emptyMap() else yanlis, duzeyDb = 0.0, tohum = 51)
            val a = motor(KalintiTemizleyici.Ayar()).kontrolEt(girdi(o)) { _, _ -> }
            val b = motor(KalintiTemizleyici.Ayar(kayitPuanKosulu = false)).kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(a.json(), b.json())
        }
    }

    /** §9.2 9-A açıkken susan koriste (referansta kendi partisi var / yok) yeşil ve puanlanan yine 0 (M-RU.2 yönü). */
    @Test fun acikken_susanKoristtePuanlananYok() {
        val ikisi = motor(KalintiTemizleyici.Ayar(kayitPuanKosulu = true))
        for (partili in listOf(true, false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 52)
            val s = ikisi.kontrolEt(girdi(o)) { _, _ -> }
            assertEquals(0, s.notalar.count { it.durum == NotaDurumu.DOGRU }, "susan koriste yeşil (partili=$partili)")
            assertEquals(0, s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }, "susan koriste puanlanan (partili=$partili)")
        }
    }
}
