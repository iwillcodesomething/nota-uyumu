package com.notauyumu.studio

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.studio.data.GelenDosya
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PieceEntry
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.junit.After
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
import java.time.Duration

/**
 * EK3 X1 madde 4 (açık): "Eseri sil" eserle birlikte koristin en iyi sonuçlarını da siliyordu (veri kaybı). Eser artık
 * çöpe taşınır, 10 sn geri alınabilir; en iyi sonuçlar hiç silinmez ve aynı nota yeniden içe alınınca yeni esere geçer.
 * Eser, uygulamanın kendi örnek korali (telifsiz) içe alınarak kurulur.
 *
 * Yeniden üretme: [yenidenUretme_eserSilinceEnIyiSonuclarKalir] düzeltmeden önce kırmızıydı
 * (`Library.delete` "best" kayıtlarından "<eser>|" ile başlayanları siliyordu).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class EserSilmeTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dir = File(app.filesDir, "scores")
    private val cop = File(dir, "cop")
    private val eklenen = ArrayList<String>()

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** Örnek koralin MusicXML'i yeni bir eser olarak içe alınır (her çağrıda aynı baytlar). */
    private fun iceAl(lib: Library = Library(app)): PieceEntry {
        val f = File(app.cacheDir, "deneme-${eklenen.size}.musicxml")
        app.assets.open("isinma-korali.musicxml").use { i -> f.outputStream().use { i.copyTo(it) } }
        return lib.importGelen(GelenDosya(f, DosyaTuru.MUSICXML, "Deneme.musicxml")).also { eklenen += it.id }
    }

    private fun eserDosyalari(id: String) = dir.listFiles()?.filter { it.isFile && (it.name == id || it.name.startsWith("$id.")) }.orEmpty()

    @After
    fun temizle() {
        val lib = Library(app)
        eklenen.forEach { id -> lib.delete(id); dir.listFiles()?.filter { it.name.startsWith(id) }?.forEach { it.delete() } }
        cop.deleteRecursively()
    }

    /** Eser, iki partide en iyi sonuç ve bir parti kaydıyla; görünüm modelinde açık. */
    private fun kur(): Triple<AppViewModel, PieceEntry, List<String>> {
        val lib = Library(app)
        val e = iceAl(lib)
        val lines = lib.load(e.id).lines.map { it.id }
        lib.recordScore(e.id, lines[0], 0.82)
        lib.recordScore(e.id, lines[3], 0.64)
        lib.setLastLine(e.id, lines[3])
        File(dir, "${e.id}.parti-${lines[3]}.pcm").writeBytes(ByteArray(3200) { 2 })
        val vm = AppViewModel(app)
        vm.openPiece(vm.entries.first { it.id == e.id })
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
        return Triple(vm, e, lines)
    }

    @Test
    fun yenidenUretme_eserSilinceEnIyiSonuclarKalir() {
        val (vm, e, lines) = kur()
        vm.deletePiece(vm.piece!!.entry)
        assertEquals(Screen.Library, vm.screen)
        assertTrue(vm.entries.none { it.id == e.id })
        // Süre dolar, silme kesinleşir: eserin dosyaları gider, ilerleme kalır
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        assertNull(vm.geriAlma)
        assertTrue(eserDosyalari(e.id).isEmpty())
        assertFalse(cop.walkTopDown().any { it.isFile })
        val sonra = Library(app, surec = "yeni0000")
        assertEquals(0.82, sonra.best(e.id, lines[0])!!, 1e-9)
        assertEquals(0.64, sonra.best(e.id, lines[3])!!, 1e-9)
        assertEquals(lines[3], sonra.lastLine(e.id))
    }

    @Test
    fun silmeGeriAlinirDosyalarVeIlerlemeYerinde() {
        val (vm, e, lines) = kur()
        val once = eserDosyalari(e.id).map { it.name }.sorted()
        assertTrue("nota, parti kaydı", once.size >= 2)
        vm.deletePiece(vm.piece!!.entry)
        assertNotNull(vm.geriAlma)
        assertTrue("dosya silinmedi, çöpte", eserDosyalari(e.id).isEmpty() && cop.walkTopDown().count { it.isFile } == once.size + 1)
        vm.silmeyiGeriAl()
        assertNull(vm.geriAlma)
        assertTrue(vm.entries.any { it.id == e.id })
        assertEquals(once, eserDosyalari(e.id).map { it.name }.sorted())
        assertTrue(File(dir, "${e.id}.parti-${lines[3]}.pcm").readBytes().all { it == 2.toByte() })
        assertFalse(cop.walkTopDown().any { it.isFile })
        // Zamanlayıcı iptal: süre dolunca bir şey silinmez
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        assertEquals(once, eserDosyalari(e.id).map { it.name }.sorted())
        vm.openPiece(vm.entries.first { it.id == e.id })
        bekle("geri alınan eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.id == e.id }
        assertEquals(0.82, vm.best(lines[0])!!, 1e-9)
        assertEquals(e.title, Library(app).entries().first { it.id == e.id }.title)
    }

    @Test
    fun ayniNotaYenidenEklenirseSonuclarGeriGelir() {
        val (vm, e, lines) = kur()
        vm.deletePiece(vm.piece!!.entry)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        val yeni = iceAl()
        assertFalse(yeni.id == e.id)
        val lib = Library(app)
        assertEquals(0.82, lib.best(yeni.id, lines[0])!!, 1e-9)
        assertEquals(0.64, lib.best(yeni.id, lines[3])!!, 1e-9)
        assertNull(lib.best(yeni.id, lines[1]))
        assertEquals(lines[3], lib.lastLine(yeni.id))
        // Üçüncü bir kopya devralmaz (eşleşme bir kez kullanılır), ama ilk yeni eserinkiler değişmez
        val ucuncu = iceAl()
        assertNull(lib.best(ucuncu.id, lines[0]))
        assertEquals(0.82, Library(app).best(yeni.id, lines[0])!!, 1e-9)
    }

    @Test
    fun surecOlumu_copteKalanEserAcilistaKesinlesirIlerlemeKalir() {
        val lib = Library(app)
        val e = iceAl(lib)
        val l0 = lib.load(e.id).lines.first().id
        lib.recordScore(e.id, l0, 0.7)
        Library(app, surec = "olu00000").eseriCopeTasi(e.id)
        val yeni = Library(app)
        assertTrue(yeni.entries().none { it.id == e.id })
        assertFalse(cop.walkTopDown().any { it.isFile })
        assertTrue(eserDosyalari(e.id).isEmpty())
        assertEquals(0.7, yeni.best(e.id, l0)!!, 1e-9)
    }

    @Test
    fun ornekEserSilinmez() {
        val lib = Library(app)
        assertNull(lib.eseriCopeTasi(Library.DEMO_ID))
        assertTrue(lib.entries().any { it.id == Library.DEMO_ID })
    }
}
