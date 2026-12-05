package com.notauyumu.studio

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.Note
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.GriNeden
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolHatasi
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.ui.KontrolMetni
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** v5 F3: sonuç ekranının durum modeli ve hata listesi metinleri (teknik terimsiz, Türkçe). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KontrolMetniTest {
    private val ctx = ApplicationProvider.getApplicationContext<Application>()

    /** Parti notaları: önce 10. ve 11. ölçüler (indeks 0..19), 12. ölçüde dört nota (20..23), 14. ölçüde iki nota (24..25). */
    private val notalar = (0 until 20).map { Note(60, it * 0.5, 0.5, 10 + it / 10, null, it) } +
        (20..23).map { Note(60 + it % 5, (it - 20) * 0.5, 0.5, 12, null, it) } + (24..25).map { Note(62, (it - 20) * 0.5, 0.5, 14, null, it) }

    private fun sonuc(eslik: Boolean = false) = KontrolSonucu(
        eserId = "e1", parti = "alto", kaynak = KaynakTuru.NOTA, yer = YerSonucu.Bulundu(12, 14, 1.0),
        notalar = listOf(
            KontrolNotasi(20, 12, 60, 1.0, 1.5, NotaDurumu.DOGRU, 5.0, 10.0),
            KontrolNotasi(21, 12, 61, 1.5, 2.0, NotaDurumu.DOGRU, -5.0, 0.0),
            KontrolNotasi(22, 12, 62, 2.0, 2.5, NotaDurumu.HATALI, -100.0, null),
            KontrolNotasi(23, 12, 63, null, null, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.GURULTU),
            KontrolNotasi(24, 14, 62, 3.0, 3.5, NotaDurumu.HATALI, null, -200.0),
            KontrolNotasi(25, 14, 62, 3.5, 4.0, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = GriNeden.KISA_NOTA),
        ),
        hatalar = listOf(
            KontrolHatasi(HataTuru.PERDE, 12, 12, listOf(22), -1, miktarCent = 100.0, kayitBasSn = 2.0, kayitSonSn = 2.5),
            KontrolHatasi(HataTuru.ERKEN, 14, 14, listOf(24), -1, miktarMs = 200.0, kayitBasSn = 3.0, kayitSonSn = 3.5),
        ),
        ton = GenelTon(-15.0, 0.0), eslikNedeniyleGuvenilmez = eslik,
    )

    @Test fun hataMetinleriTurkceVeTeknikTerimsiz() {
        val satirlar = KontrolMetni.satirlar(ctx, sonuc(), notalar)
        assertEquals(
            listOf(
                "Ölçü 12: 3. nota yarım ses pes",
                "Ölçü 12: 4. nota değerlendirilemedi (ortam sesi)",
                "Ölçü 14: bu girişe erken başladın (bölümde ortalama 0,2 sn önde)",
                "Ölçü 14: 2. nota değerlendirilemedi (çok kısa nota)",
            ),
            satirlar.map { it.metin },
        )
        assertEquals(listOf(false, true, false, true), satirlar.map { it.gri })
        // K-072: ERKEN/GEC bölüm ritim uyarısıdır (turuncu satır), kırmızı hata değil
        assertEquals(listOf(false, false, true, false), satirlar.map { it.uyari })
        assertTrue(satirlar.none { s -> listOf("cent", "Hz", "sapma").any { s.metin.contains(it, ignoreCase = true) } })
    }

    @Test fun miktarSozcukleri() {
        fun m(c: Double) = KontrolMetni.miktar(ctx, c)
        assertEquals("biraz", m(-15.0))
        assertEquals("yarım ses", m(100.0))
        assertEquals("1 ses", m(210.0))
        assertEquals("1 buçuk ses", m(-300.0))
        assertEquals("2 ses", m(400.0))
    }

    @Test fun oktavEksikVeFazlaMetinleri() {
        fun h(t: HataTuru, yon: Int) = KontrolHatasi(t, 9, 9, listOf(0), yon, kayitBasSn = 0.0, kayitSonSn = 1.0)
        assertEquals("Ölçü 9: 1. nota bir oktav tiz", KontrolMetni.hataMetni(ctx, h(HataTuru.OKTAV, 1), 1))
        assertEquals("Ölçü 9: 2. nota söylenmemiş", KontrolMetni.hataMetni(ctx, h(HataTuru.EKSIK_NOTA, 0), 2))
        assertEquals("Ölçü 9: fazladan bir nota söylenmiş", KontrolMetni.hataMetni(ctx, h(HataTuru.FAZLA_NOTA, 0), 1))
        // K-072 bölüm ritim uyarısı: tür verilmezse yönden (geç → sürükleme); aralık "9–11"
        assertEquals("Ölçü 9: sürüklüyorsun, tempo yavaşlıyor (bölümde ortalama 0,3 sn geride)", KontrolMetni.hataMetni(ctx, h(HataTuru.GEC, 1).copy(miktarMs = 250.0), 1))
        assertEquals("Ölçü 9–11: acele ediyorsun, tempo hızlanıyor (bölümde ortalama 0,4 sn önde)",
            KontrolMetni.hataMetni(ctx, h(HataTuru.ERKEN, -1).copy(olcuSon = 11, miktarMs = -400.0), 1))
        assertEquals("Ölçü 9: bu girişe geç başladın (bölümde ortalama 0,3 sn geride)",
            KontrolMetni.hataMetni(ctx, h(HataTuru.GEC, 1).copy(miktarMs = 300.0), 1, com.notauyumu.core.kontrol.BolumRitim.Tur.GEC_GIRIS))
    }

    @Test fun ozetDegerlendirilemeyeniAyriGosterir() {
        val o = KontrolMetni.ozet(ctx, sonuc())
        // 2 doğru, 2 hatalı, 2 gri: oran değerlendirilenler içinde; gri ayrı
        assertEquals(50, o.dogruYuzde)
        assertEquals(33, o.degerlendirilemeyenYuzde)
        assertEquals("Genel olarak biraz pes söyledin. Notalar bu kayma düzeltilerek değerlendirildi.", o.tonCumlesi)
        assertEquals(12, o.olcuBas); assertEquals(14, o.olcuSon)
        assertEquals(2, o.hataSayisi)
    }

    @Test fun eslikNedeniyleGuvenilmezsePuanVeListeYok() {
        val s = sonuc(eslik = true)
        val o = KontrolMetni.ozet(ctx, s)
        assertNull(o.dogruYuzde)
        assertNull(o.tonCumlesi)
        assertTrue(o.eslikGuvenilmez)
        assertTrue(KontrolMetni.satirlar(ctx, s, notalar).isEmpty())
        assertEquals("Eşlik nedeniyle sonuç güvenilir değil", ctx.getString(R.string.kontrol_eslik_guvenilmez))
    }

    @Test fun notaSirasiOlcuIcindeHesaplanir() {
        assertEquals(1, KontrolMetni.siraOlcude(notalar, 20, 12))
        assertEquals(4, KontrolMetni.siraOlcude(notalar, 23, 12))
        assertEquals(2, KontrolMetni.siraOlcude(notalar, 25, 14))
        assertEquals(1, KontrolMetni.siraOlcude(null, 25, 14))
    }

    @Test fun bulunamayanYerOzetiBosDegildir() {
        val s = KontrolSonucu("e1", "alto", KaynakTuru.NOTA, YerSonucu.Bulunamadi("x"), emptyList(), emptyList(), null)
        val o = KontrolMetni.ozet(ctx, s)
        assertNull(o.dogruYuzde); assertNull(o.olcuBas)
    }
}
