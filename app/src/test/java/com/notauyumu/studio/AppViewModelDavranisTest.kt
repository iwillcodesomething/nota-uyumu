package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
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

/**
 * Görev 5 T13: AppViewModel'in dışarıdan görünen davranışını sabitleyen karakterizasyon testleri. Bölme (ekran başına
 * durum sınıfları) öncesinde yazıldı ve önce eski kodda geçti; bölmeden sonra da aynen geçmelidir.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppViewModelDavranisTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** İki partili, 4 ölçülük, tekrarı olmayan küçük bir MusicXML (telifsiz, testin kendi notası). */
    private fun musicXml(): File {
        fun olcu(n: Int, perde: String, oktav: Int) = """<measure number="$n">${if (n == 1) "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes><direction><sound tempo=\"100\"/></direction>" else ""}""" +
            (1..4).joinToString("") { "<note><pitch><step>$perde</step><octave>$oktav</octave></pitch><duration>1</duration><voice>1</voice><type>quarter</type></note>" } + "</measure>"
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Deneme Eseri</work-title></work>
            <part-list><score-part id="P1"><part-name>Soprano</part-name></score-part><score-part id="P2"><part-name>Bas</part-name></score-part></part-list>
            <part id="P1">${(1..4).joinToString("") { olcu(it, "C", 5) }}</part><part id="P2">${(1..4).joinToString("") { olcu(it, "C", 3) }}</part></score-partwise>"""
        return File(app.cacheDir, "deneme.musicxml").apply { writeText(xml) }
    }

    @Test
    fun kitaplikEserAyarlarVeOrnekEkranlar() {
        val vm = AppViewModel(app)
        assertEquals(Screen.Library, vm.screen)
        assertTrue(vm.entries.any { it.id == Library.DEMO_ID })
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("örnek eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
        val p = vm.piece!!
        assertNotNull(vm.lineId)
        assertEquals(1..p.score.measures.size, vm.range)
        // Parti ve aralık seçimi
        val oburParti = p.score.lines.first { it.id != vm.lineId && !it.accompaniment }.id
        vm.selectLine(oburParti)
        assertEquals(oburParti, vm.lineId)
        vm.selectRange(2..3)
        assertEquals(2..3, vm.range)
        // Ayarlar kalıcı
        vm.updatePrefs(vm.prefs.copy(toleranceCents = 40))
        assertEquals(40, AppViewModel(app).prefs.toleranceCents)
        vm.updatePrefs(vm.prefs.copy(toleranceCents = 25))
        // Örnek düzeltilemez ve formu değişmez: ileti verir, ekran değişmez
        vm.openEditor()
        bekle("ileti") { vm.message != null }
        assertEquals(Screen.Piece, vm.screen); assertNull(vm.editor)
        vm.message = null
        vm.formuAc()
        assertEquals(Screen.Piece, vm.screen); assertNull(vm.formDuzen); assertNotNull(vm.message)
        vm.message = null
        // Örnek sonuç ve çalışma ekranları (ekran görüntüsü yolları)
        OrnekVeri.sonucGoster(vm)
        bekle("sonuç") { vm.screen == Screen.Result }
        assertNotNull(vm.report)
        // G7 §4.1: gerçek zincirden gelen puan ara değerler içerir (yalnız 0 ve 100 değil)
        org.junit.Assert.assertTrue(vm.report!!.measures.any { it.accuracy in 0.05..0.95 })
        vm.back()
        assertEquals(Screen.Piece, vm.screen)
        OrnekVeri.calismaGoster(vm, Mode.SING)
        bekle("çalışma") { vm.screen == Screen.Practice }
        assertEquals(Mode.SING, vm.mode); assertNotNull(vm.session)
        vm.back()
        bekle("çalışmadan dönüş") { vm.screen != Screen.Practice }
        // Eser ekranından geri: kitaplık
        if (vm.screen == Screen.Result) vm.back()
        vm.back()
        assertEquals(Screen.Library, vm.screen)
    }

    @Test
    fun iceAktarmaDuzeltmeFormVeSilme() {
        val vm = AppViewModel(app)
        val once = vm.entries.size
        vm.import(Uri.fromFile(musicXml()))
        bekle("içe aktarılan eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        assertEquals(once + 1, vm.entries.size)
        val p = vm.piece!!
        assertEquals("Deneme Eseri", p.entry.title)
        assertEquals(listOf("Soprano", "Bas"), p.score.lines.map { it.name })
        // Form düzenleyici: açılır, değişiklikle kirlenir, geri alınır, kaydetmeden kapanır
        vm.formuAc()
        assertEquals(Screen.Form, vm.screen)
        val fd = vm.formDuzen!!
        assertEquals(listOf("1", "2", "3", "4"), fd.etiketler)
        vm.formDegistir { it.copy(tekrarSon = it.tekrarSon + 2) }
        assertTrue(fd.dirty)
        vm.formGeriAl()
        vm.back() // değişiklik kalmadıysa sormadan kapanır
        bekle("formdan çıkış") { vm.screen == Screen.Piece || fd.cikisSor }
        if (fd.cikisSor) vm.formuKapat(kaydet = false)
        assertEquals(Screen.Piece, vm.screen); assertNull(vm.formDuzen)
        // Düzeltme ekranı: açılır, bir düzenleme ve geri alma, kaydetmeden kapanır
        vm.openEditor()
        bekle("düzeltme açılır") { vm.screen == Screen.Edit && vm.editor != null }
        val ed = vm.editor!!
        val ilk = ed.score
        vm.edit { s -> s.copy(title = s.title + " x") }
        assertTrue(ed.dirty); assertFalse(ilk === ed.score)
        vm.undoEdit()
        assertEquals(ilk.title, ed.score.title)
        vm.closeEditor(save = false)
        bekle("düzeltmeden çıkış") { vm.screen == Screen.Piece }
        assertNull(vm.editor)
        // Silme
        vm.deletePiece(vm.piece!!.entry)
        bekle("silindi") { vm.entries.size == once }
        assertEquals(Screen.Library, vm.screen)
    }
}
