package com.notauyumu.studio

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.Library
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** V8: ses ısınması kitaplıkta yerleşik eser olarak görünür, dört partiyle açılır, silinmez ve düzeltilmez. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SesIsinmasiTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun kitaplikta_gorunur_ve_acilir() {
        val lib = Library(app)
        val e = lib.entries().single { it.id == Library.ISINMA_ID }
        assertTrue(e.isDemo)
        assertEquals(listOf("Soprano", "Alto", "Tenor", "Bas"), e.lineNames)
        val s = lib.load(Library.ISINMA_ID)
        assertEquals(e.title, s.title)
        assertEquals(4, s.lines.size)
        assertTrue(s.lines.all { it.notes.isNotEmpty() })
    }

    @Test
    fun silinmez_duzeltilmez() {
        val lib = Library(app)
        assertNull(lib.eseriCopeTasi(Library.ISINMA_ID))
        lib.saveDraft(Library.ISINMA_ID, lib.load(Library.ISINMA_ID))
        assertNull(lib.loadDraft(Library.ISINMA_ID))
        assertTrue(lib.entries().any { it.id == Library.ISINMA_ID })
    }
}
