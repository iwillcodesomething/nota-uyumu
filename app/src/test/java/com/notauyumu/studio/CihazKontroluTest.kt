package com.notauyumu.studio

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.notauyumu.core.GecikmeOlcumu
import com.notauyumu.core.paket.Json
import com.notauyumu.studio.ui.CIHAZ_ATLA
import com.notauyumu.studio.ui.CIHAZ_BASLAT
import com.notauyumu.studio.ui.CIHAZ_RAPOR
import com.notauyumu.studio.ui.CIHAZ_SONRAKI
import com.notauyumu.studio.ui.CIHAZ_SONUC
import com.notauyumu.studio.ui.CihazAdim
import com.notauyumu.studio.ui.CihazKontroluDurumu
import com.notauyumu.studio.ui.CihazKontroluIcerik
import com.notauyumu.studio.ui.CihazOlcer
import com.notauyumu.studio.ui.NotaUyumuTheme
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.sin

/** Görev 7 §6.3: cihaz kontrolü sihirbazının akışı (sahte ölçümlerle; gerçek mikrofon ve ses yok). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class CihazKontroluTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private class Sahte(private val omrVar: Boolean) : CihazOlcer {
        override val cihaz = "Deneme Telefon"
        override val sistem = "Android 14 (API 34)"
        override val uygulama = "5.0.0-deneme.1"
        override val ornekleme = 16000
        var kayit = 0
        override suspend fun kaydet(sn: Double): FloatArray =
            if (kayit++ == 0) FloatArray(32000) { ((it % 7 - 3) * 0.0003f) } else FloatArray(32000) { (0.25 * sin(2 * PI * 220 * it / 16000)).toFloat() }
        override suspend fun gecikme() = GecikmeOlcumu.Sonuc(150, 7, 12)
        override fun cikislar() = listOf("hoparlör", "kablolu kulaklık") to true
        override suspend fun dinleGecikmesi(): Double? = null
        override suspend fun omr(): Triple<Double, Double?, Int>? = if (omrVar) Triple(9.5, 380.0, 96) else null
        override fun ekranHz() = 60.0
    }

    private fun kur(hazirlayan: Boolean): CihazKontroluDurumu {
        // Mikrofonlu adımlar izin yoksa izin penceresi açar; burada izin verilmiş sayılır
        org.robolectric.Shadows.shadowOf(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>())
            .grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        val d = CihazKontroluDurumu(Sahte(hazirlayan), hazirlayan, CoroutineScope(Dispatchers.Main), { "07.12.2026 02:00" },
            androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()::getString)
        rule.setContent { NotaUyumuTheme { CihazKontroluIcerik(d, {}, {}, {}) } }
        return d
    }

    private fun tikla(tag: String) { rule.onNodeWithTag(tag).performClick(); rule.waitForIdle() }

    @Test
    fun koristAkisiRaporaKadar() {
        val d = kur(hazirlayan = false)
        assertEquals(listOf(CihazAdim.GIRIS, CihazAdim.SESSIZ, CihazAdim.SESLI, CihazAdim.GECIKME, CihazAdim.CIKIS, CihazAdim.DINLE, CihazAdim.EKRAN, CihazAdim.RAPOR), d.adimlar)
        rule.onNodeWithText("Adım 1 / 8").performScrollTo().assertIsDisplayed()
        tikla(CIHAZ_SONRAKI) // giriş
        tikla(CIHAZ_BASLAT); rule.onNodeWithText("Kayıt alındı.").performScrollTo().assertIsDisplayed()
        tikla(CIHAZ_SONRAKI)
        tikla(CIHAZ_BASLAT)
        rule.onNodeWithTag(CIHAZ_SONUC).performScrollTo().assertIsDisplayed()
        assertTrue(d.rapor.mikrofon!!.farkDb > 30)
        tikla(CIHAZ_SONRAKI)
        tikla(CIHAZ_ATLA) // gecikme atlandı
        assertEquals(CihazAdim.CIKIS, d.adim)
        tikla(CIHAZ_BASLAT)
        rule.onNodeWithText("Kulaklık: takılı (çıkışlar: hoparlör, kablolu kulaklık)").performScrollTo().assertIsDisplayed()
        tikla(CIHAZ_SONRAKI)
        tikla(CIHAZ_BASLAT) // dinle: platform zaman damgası yok → yapılamadı, sonraki adıma geçer
        assertEquals(CihazAdim.EKRAN, d.adim)
        rule.onNodeWithText("Önceki adım yapılamadı: çalma zamanı alınamadı").performScrollTo().assertIsDisplayed()
        rule.mainClock.advanceTimeBy(3500); rule.waitForIdle()
        rule.onNodeWithText("Ekran yenileme: 60 Hz", substring = true).performScrollTo().assertIsDisplayed()
        assertTrue("kare toplandı", (d.rapor.akicilik?.kareSayisi ?: 0) >= 10)
        tikla(CIHAZ_SONRAKI)
        assertEquals(CihazAdim.RAPOR, d.adim)
        val rapor = d.ozet()
        assertTrue(rapor, "Yapılamadı: gecikme: kullanıcı atladı" in rapor)
        assertTrue(rapor, "Yapılamadı: dinle: çalma zamanı alınamadı" in rapor)
        rule.onNodeWithTag(CIHAZ_RAPOR).performScrollTo().assertIsDisplayed()
        val o = Json.parse(d.json()) as Map<*, *>
        assertEquals("android", o["platform"])
        assertEquals(null, o["omr"])
        assertEquals(true, o["kulaklikVar"])
    }

    @Test
    fun hazirlayandaNotaOkumaAdimiVar() {
        val d = kur(hazirlayan = true)
        assertTrue(CihazAdim.OMR in d.adimlar)
        tikla(CIHAZ_SONRAKI)
        repeat(4) { tikla(CIHAZ_ATLA) } // sessiz, sesli, gecikme, çıkış
        tikla(CIHAZ_ATLA) // dinle
        assertEquals(CihazAdim.OMR, d.adim)
        tikla(CIHAZ_BASLAT)
        rule.onNodeWithText("Isınma Korali nota okuma: 9,5 sn, tepe bellek 380 MB, 96 nota").performScrollTo().assertIsDisplayed()
        assertEquals(9.5, d.rapor.omrSn!!, 1e-9)
    }
}
