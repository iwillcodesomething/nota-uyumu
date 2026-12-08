package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * K-076 3(c) motor entegrasyonu ([SembolikKontrolMotoru.Ayar.kalinti]): bayrak kapalıyken sonuç bit bit aynı (çalınan
 * referans ve hiza verilse de); açıkken referansta koristin kendi partisi varken susan koriste yeşil yok, yanlış söyleyen
 * koristin hatası yakalanır. Sentetik, telifsiz ([KalintiSentez]).
 */
class KalintiMotorTest {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)

    private fun girdi(o: KalintiSentez.Ornek, referansli: Boolean = true, kahin: Boolean = true) = KontrolGirdisi(o.kayit, sr, o.eser, "kalinti", "Soprano",
        calinanReferans = if (referansli) o.referans else null, calinanReferansOrnekleme = if (referansli) sr else 0,
        calinanHiza = if (referansli && kahin) o.hiza else null)

    private val acik = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar()))

    @Test fun bayrakKapaliykenBitBitAyni() {
        val o = KalintiSentez.ornek(sr, koristPartisi = false, susar = false, yanlis = yanlis, duzeyDb = 6.0, tohum = 21)
        val a = UrunKontrol.motor().kontrolEt(girdi(o, true)) { _, _ -> }
        val b = UrunKontrol.motor().kontrolEt(girdi(o, false)) { _, _ -> }
        assertEquals(b.json(), a.json())
    }

    /** Tur 3 (§7.1): kulaklıkta (sızıntı yok) bayrak açık motor bayraksız yolla bit bit aynı (M-RU.7). */
    @Test fun kulaklik_sizintiYok_bayraksizlaBitBitAyni() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, tohum = 34, sizintisiz = true)
        // sınama varsayılan kapalı (tur 4, Y-65): bayrak açıkça verilir, beklenti aynı
        val sinamali = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar(sizintiSinamaDb = 0.5)))
        val a = sinamali.kontrolEt(girdi(o)) { _, _ -> }
        val b = UrunKontrol.motor().kontrolEt(girdi(o)) { _, _ -> }
        assertEquals(b.json(), a.json())
    }

    @Test fun bayrakAcik_ayniPartiReferanstayken_susanKoristeYesilYok() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = true, tohum = 22)
        val s = acik.kontrolEt(girdi(o)) { _, _ -> }
        val puanlanan = s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
        println("KALINTI motor susar: yer ${s.yer} nota ${s.notalar.size} puanlanan $puanlanan gri ${s.notalar.groupingBy { it.griNeden }.eachCount()} güvenilmez ${s.eslikNedeniyleGuvenilmez}")
        assertEquals(0, s.notalar.count { it.durum == NotaDurumu.DOGRU }, "susan koriste yeşil: ${s.notalar}")
        assertEquals(0, puanlanan, "susan koriste puanlanan nota")
    }

    /**
     * Ürün yolu: hiza kâhinden değil [ReferansHizalama]'dan (calinanHiza null). Korist susarken yer yine referanstan bulunur
     * (puanlama yoluna girer, M-RU.2 ölçülebilir): yeşil 0, puanlanan 0 — kayıt düzeyi bayraktan önce de.
     */
    @Test fun urunHizasi_susanKorist_yerBulunur_puanlananYok() {
        for (partili in listOf(true, false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 24)
            val g = girdi(o, kahin = false)
            assertTrue(SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar())).referansOnHizala(g)?.kalintiHizasi != null, "ReferansHizalama sentetik kayıtta referansı bulmalı")
            val s = acik.kontrolEt(g) { _, _ -> }
            val puanlanan = s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
            println("KALINTI motor ürün hizası susar partili=$partili: yer ${s.yer} nota ${s.notalar.size} puanlanan $puanlanan " +
                "gri ${s.notalar.groupingBy { it.griNeden }.eachCount()} güvenilmez ${s.eslikNedeniyleGuvenilmez}")
            assertIs<YerSonucu.Bulundu>(s.yer, "susar kaydında yer referans hizasından bulunmalı")
            assertEquals(0, s.notalar.count { it.durum == NotaDurumu.DOGRU }, "susan koriste yeşil")
            assertEquals(0, puanlanan, "susan koriste puanlanan nota")
        }
    }

    @Test fun urunHizasi_yanlisKoristYakalanir() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 23)
        val s = acik.kontrolEt(girdi(o, kahin = false)) { _, _ -> }
        val gri = s.notalar.count { it.durum == NotaDurumu.DEGERLENDIRILEMEDI }
        println("KALINTI motor ürün hizası yanlış: yer ${s.yer} gri $gri/${s.notalar.size} hatalar ${s.hatalar.map { "${it.tur}${it.notaIndeksleri}" }} güvenilmez ${s.eslikNedeniyleGuvenilmez}")
        assertIs<YerSonucu.Bulundu>(s.yer)
        for (i in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && (it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV) }, "nota $i yakalanmadı: ${s.hatalar}")
        val temiz = s.notalar.filter { it.notaIndeksi !in yanlis.keys && it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
        assertTrue(temiz.none { it.durum == NotaDurumu.HATALI }, "haksız kırmızı: ${temiz.filter { it.durum == NotaDurumu.HATALI }}")
    }

    @Test fun bayrakAcik_ayniPartiReferanstayken_yanlisKoristYakalanir() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 23)
        val s = acik.kontrolEt(girdi(o)) { _, _ -> }
        val gri = s.notalar.count { it.durum == NotaDurumu.DEGERLENDIRILEMEDI }
        println("KALINTI motor yanlış: yer ${s.yer} gri $gri/${s.notalar.size} hatalar ${s.hatalar.map { "${it.tur}${it.notaIndeksleri}" }} güvenilmez ${s.eslikNedeniyleGuvenilmez}")
        assertIs<YerSonucu.Bulundu>(s.yer)
        for (i in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && (it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV) }, "nota $i yakalanmadı: ${s.hatalar}")
        val temiz = s.notalar.filter { it.notaIndeksi !in yanlis.keys && it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
        assertTrue(temiz.none { it.durum == NotaDurumu.HATALI }, "haksız kırmızı: ${temiz.filter { it.durum == NotaDurumu.HATALI }}")
        // bayraksız eski yol aynı kayıtta (bilgi): K-076 teşhisinde eşlik kapısında düşüyordu
        val eski = UrunKontrol.motor().kontrolEt(girdi(o)) { _, _ -> }
        println("KALINTI motor yanlış, bayraksız: güvenilmez ${eski.eslikNedeniyleGuvenilmez} hatalar ${eski.hatalar.size}")
    }
}
