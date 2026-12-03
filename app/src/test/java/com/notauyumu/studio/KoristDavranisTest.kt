package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KoristDurumu
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.PartiSorusu
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** Görev 6 D1–D3: korist modu, partiyi hatırlama, son çalışılan sırası, Ayarlar (Robolectric). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KoristDavranisTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    private fun demoAc(vm: AppViewModel) {
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("örnek eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
    }

    /** İki partili (Soprano, Bas) küçük MusicXML (testin kendi notası). */
    private fun musicXml(ad: String = "deneme"): File {
        fun olcu(n: Int, perde: String, oktav: Int) = """<measure number="$n">${if (n == 1) "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>" else ""}""" +
            (1..4).joinToString("") { "<note><pitch><step>$perde</step><octave>$oktav</octave></pitch><duration>1</duration><voice>1</voice><type>quarter</type></note>" } + "</measure>"
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Deneme $ad</work-title></work>
            <part-list><score-part id="P1"><part-name>Soprano</part-name></score-part><score-part id="P2"><part-name>Bas</part-name></score-part></part-list>
            <part id="P1">${(1..2).joinToString("") { olcu(it, "C", 5) }}</part><part id="P2">${(1..2).joinToString("") { olcu(it, "C", 3) }}</part></score-partwise>"""
        return File(app.cacheDir, "$ad.musicxml").apply { writeText(xml) }
    }

    @Test
    fun varsayilanKoristModuVePartiSorulmamis() {
        val vm = AppViewModel(app)
        assertFalse(vm.korist.hazirlayan)
        assertTrue(vm.korist.partiSorulmadi)
        // Yeni kurulumda Yenilikler penceresi açılmaz (ilk sese giden yola dokunuş eklemez)
        assertNull(vm.yenilikler)
        // Parti sorulmadan eser açılırsa eser ekranında "Partin ne?" sorulur; cevap partiyi kaydeder ve eşler
        demoAc(vm)
        assertEquals(PartiSorusu.GENEL, vm.partiSorusu)
        vm.partiSecildi("B1")
        assertNull(vm.partiSorusu)
        assertEquals("Bas", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
        assertEquals("B1", AppViewModel(app).korist.parti)
    }

    @Test
    fun herEserKayitliPartiyleAcilirEslesmeYoksaSorulur() {
        val vm = AppViewModel(app)
        vm.korist.partiKaydet("A2")
        demoAc(vm)
        assertNull(vm.partiSorusu)
        assertEquals("Alto", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
        vm.back()
        // Soprano + Bas eserinde Alto yok: sorulur, seçim bu eser için hatırlanır
        vm.import(Uri.fromFile(musicXml()))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        assertEquals(PartiSorusu.YOK, vm.partiSorusu)
        val bas = vm.piece!!.score.voices.first { it.name == "Bas" }.id
        vm.partiSorusunuKapat(bas)
        assertNull(vm.partiSorusu)
        assertEquals(bas, vm.lineId)
        val giris = vm.piece!!.entry
        vm.back()
        vm.openPiece(giris)
        bekle("yeniden açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.id == giris.id }
        assertNull(vm.partiSorusu)
        assertEquals(bas, vm.lineId)
        // "Bilmiyorum": sorulmaz, ilk parti
        vm.back()
        vm.korist.partiKaydet(KoristDurumu.BILMIYORUM)
        demoAc(vm)
        assertNull(vm.partiSorusu)
        assertEquals("Soprano", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
    }

    @Test
    fun sonCalisilanEnUstteVeAyarlar() {
        val vm = AppViewModel(app)
        vm.korist.partiKaydet("S1")
        vm.import(Uri.fromFile(musicXml("bir")))
        bekle("bir") { vm.piece?.entry?.title == "Deneme bir" }
        vm.back()
        vm.import(Uri.fromFile(musicXml("iki")))
        bekle("iki") { vm.piece?.entry?.title == "Deneme iki" }
        vm.back()
        assertEquals("Deneme iki", vm.korist.sirala(vm.entries).first().title)
        // Örnek eser hiç çalışılmadıysa en altta
        assertTrue(vm.korist.sirala(vm.entries).last().isDemo)
        val bir = vm.entries.first { it.title == "Deneme bir" }
        vm.openPiece(bir)
        bekle("bir açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.id == bir.id }
        vm.startSession(Mode.LISTEN)
        bekle("dinleme") { vm.screen == Screen.Practice }
        vm.back()
        bekle("dönüş") { vm.screen != Screen.Practice }
        vm.back()
        assertEquals("Deneme bir", vm.korist.sirala(vm.entries).first().title)
        // Ayarlar: açılır, geri kitaplığa döner; hazırlayan modu kalıcı
        vm.ayarlariAc()
        assertEquals(Screen.Ayarlar, vm.screen)
        vm.korist.hazirlayanAyarla(true)
        vm.back()
        assertEquals(Screen.Library, vm.screen)
        assertTrue(AppViewModel(app).korist.hazirlayan)
    }

    @Test
    fun koristModundaPdfOkunmazNeYapilacagiSoylenir() {
        val vm = AppViewModel(app)
        val pdf = File(app.cacheDir, "nota.pdf").apply { writeBytes("%PDF-1.4\n".toByteArray()) }
        vm.import(Uri.fromFile(pdf))
        // EK2 E1: dosya türü içerikten, arka planda okunur; ileti eşzamanlı değil, kısa süre sonra gelir
        val bas = System.currentTimeMillis()
        while ((vm.message == null || vm.busy) && System.currentTimeMillis() - bas < 10_000) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        assertNotNull(vm.message)
        assertTrue(vm.message!!.contains("Eser hazırlayan benim"))
        assertNull(vm.importProgress)
    }
}
