package com.notauyumu.studio

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.SorunRaporu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Sürüm adı/kodu (Ekrem 06.12): yerelde 300 / "3.0.0"; CI -PsurumAdi / -PsurumKodu verir (önizleme 5.0.0-deneme.N, kod
 * 1000 + run_number). Sorun raporunun sürüm satırı derlenen sürümü (BuildConfig = PackageInfo) gösterir. Özellikle
 * koşulduğunda (`-PsurumAdi=5.0.0-deneme.999 -PsurumKodu=1999`, SURUM_BEKLENEN=5.0.0-deneme.999/1999) değerin özellikten
 * geldiği de denetlenir.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SurumTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test fun sorunRaporuDerlenenSurumuYazar() {
        val (ad, kod) = SorunRaporu.surum(app)
        assertEquals(BuildConfig.VERSION_NAME, ad)
        assertEquals(BuildConfig.VERSION_CODE.toLong(), kod)
        assertTrue("sürüm kodu kurulu 300'ün altına inmez: $kod", kod >= 300)
        val rapor = SorunRaporu.olustur(app, emptyList(), 0, "Library")
        assertTrue(rapor, rapor.contains(app.getString(R.string.rapor_surum, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong())))
        // debug yapısında ad sonekli ("-debug"); özellik verilmeden yerel yapı 3.0.0 / 300
        System.getenv("SURUM_BEKLENEN")?.takeIf { it.isNotBlank() }?.let { b ->
            val (bAd, bKod) = b.split("/")
            assertEquals("$bAd-debug", ad); assertEquals(bKod.toLong(), kod)
        }
    }
}
