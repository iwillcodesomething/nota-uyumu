package com.notauyumu.studio

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.Library
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** V12: aralık geçmişi eser ve parti başına cihazda saklanır (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AralikGecmisiTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun eserVePartiBasinaSaklanir() {
        val lib = Library(app)
        val h = lib.aralikGecmisi("eser-a", "bas")
        h.ekle(43, 55, false); h.ekle(43, 55, true)
        lib.aralikGecmisiYaz("eser-a", "bas", h)
        val geri = Library(app).aralikGecmisi("eser-a", "bas")
        assertEquals(2, geri.deneme(43, 55)); assertEquals(1, geri.bulunan(43, 55))
        assertEquals(0, Library(app).aralikGecmisi("eser-a", "tenor").deneme(43, 55))
        assertEquals(0, Library(app).aralikGecmisi("eser-b", "bas").deneme(43, 55))
    }
}
