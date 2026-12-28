package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.KoroSonucu
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** V4 şef özeti: korist sonuç dosyasını paylaşır, şef aynı dosyayı açınca özete eklenir (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SefOzetiTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    @Test
    fun sonucDosyasiPaylasilirVeOzeteEklenir() {
        val vm = AppViewModel(app)
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("örnek eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
        OrnekVeri.sonucGoster(vm)
        bekle("sonuç") { vm.screen == Screen.Result }
        val r = vm.report!!

        vm.sonucDosyasiPaylas()
        bekle("paylaşım") { vm.share != null }
        val f = vm.share!!.file
        assertEquals("application/octet-stream", vm.share!!.mime)
        assertTrue(f.name.endsWith("." + KoroSonucu.UZANTI))
        val k = KoroSonucu.oku(f.readText())
        assertEquals(r.lineName, k.partiAdi)
        assertEquals(vm.piece!!.entry.id, k.eserId)
        assertEquals(r.measures.size, k.olculer.size)
        assertTrue("dosyada ses yok", !f.readText().contains("wav"))
        vm.share = null

        // Şefin telefonu: aynı dosya "Birlikte aç" ile gelir; eser açılmaz, özete eklenir
        val sef = AppViewModel(app)
        sef.import(Uri.fromFile(f))
        bekle("özete eklendi") { sef.sefSonuclari.size == 1 }
        assertTrue(sef.sefOzetiAcik)
        // Aynı dosya ikinci kez: yine bir sonuç
        sef.sefOzetiAcik = false
        sef.import(Uri.fromFile(f))
        bekle("ikinci açılış işlendi") { sef.sefOzetiAcik }
        assertEquals(1, sef.sefSonuclari.size)
        sef.sefSonuclariniSil()
        bekle("silindi") { sef.sefSonuclari.isEmpty() }
    }
}
