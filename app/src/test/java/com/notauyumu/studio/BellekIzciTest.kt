package com.notauyumu.studio

import android.app.Application
import android.content.ComponentCallbacks2
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.BellekIzci
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** G7 §4.4: nota okuma sırasında sistemin düşük bellek uyarısı işi durdurur (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@Suppress("DEPRECATION")
class BellekIzciTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun onTrimMemoryUyarisiIsiDurdurur() {
        BellekIzci(app).baslat().use { izci ->
            assertFalse(izci.durmali())
            app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) // yalnız ekran değişti
            assertFalse(izci.durmali())
            app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            assertTrue(izci.durmali())
        }
    }

    @Test
    fun onLowMemoryDeDurdurur() {
        BellekIzci(app).baslat().use { izci ->
            app.onLowMemory()
            assertTrue(izci.durmali())
        }
    }

    @Test
    fun kapatilincaDinlemez() {
        val izci = BellekIzci(app).baslat()
        izci.close()
        app.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        assertFalse(izci.uyarildi)
    }

    @Test
    fun duzeyKurali() {
        assertTrue(BellekIzci.dusukBellek(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW))
        assertTrue(BellekIzci.dusukBellek(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
        assertTrue(BellekIzci.dusukBellek(ComponentCallbacks2.TRIM_MEMORY_COMPLETE))
        assertFalse(BellekIzci.dusukBellek(ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE))
        assertFalse(BellekIzci.dusukBellek(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
        assertFalse(BellekIzci.dusukBellek(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND))
    }
}
