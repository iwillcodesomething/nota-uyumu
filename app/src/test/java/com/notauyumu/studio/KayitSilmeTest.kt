package com.notauyumu.studio

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.formaGoreAc
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration

/**
 * EK3 X1: "Parti kayıtlarını kaldır" bir partinin kaydını kaldırmak isteyince eserin bütün parti kayıtlarını siliyordu.
 * Parti kayıtları testin kendi ürettiği sessiz PCM dosyalarıdır (telifli kayıt yok); ilk kaydın kurduğu eksen elle
 * yazılır (çapalar ×1,5: eksenle çalınan eser notanın kendi zamanından açıkça ayrılır).
 *
 * Yeniden üretme: [yenidenUretme_basKaydiniKaldirmakSopranoyuSilmez] düzeltmeden önce eski tek düğmenin yoluyla
 * (`vm.partiKayitlariniSil()`, eserin bütün partilerini ve ekseni siliyordu) yazıldı.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KayitSilmeTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dir = File(app.filesDir, "scores")
    private val cop = File(dir, "cop")
    private val eksen = File(dir, "${Library.DEMO_ID}.eksen.json")
    private lateinit var s: String
    private lateinit var b: String

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    private fun partiDosyasi(lineId: String) = File(dir, "${Library.DEMO_ID}.parti-$lineId.pcm")

    /** Çöpte kalan dosya sayısı (klasörler sayılmaz). */
    private fun coptekiler() = cop.walkTopDown().count { it.isFile }

    /** Örnek esere iki parti kaydı (Soprano ve Bas, içerikleri ayırt edilebilir) ve ilk kaydın kurduğu eksen. */
    @Before
    fun ikiKayitKur() {
        val lines = Library(app).load(Library.DEMO_ID).lines
        s = lines.first { it.name == "Soprano" }.id
        b = lines.first { it.name == "Bas" }.id
        partiDosyasi(s).writeBytes(ByteArray(3200) { 1 })
        partiDosyasi(b).writeBytes(ByteArray(3200) { 2 })
        eksen.writeText("""{"form":null,"capalar":[[0,0],[100,150]]}""")
    }

    @After
    fun temizle() { dir.listFiles()?.filter { it.name.startsWith(Library.DEMO_ID) }?.forEach { it.delete() }; cop.deleteRecursively() }

    private fun acikVm(): AppViewModel {
        val vm = AppViewModel(app)
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
        return vm
    }

    /** Notanın kendi zamanında eserin süresi (eksensiz). */
    private fun notaSuresi(): Double {
        val l = Library(app)
        return l.loadTempolu(Library.DEMO_ID).formaGoreAc().measures.last().endSec
    }

    private fun sure(vm: AppViewModel) = vm.piece!!.score.measures.last().endSec

    @Test
    fun yenidenUretme_basKaydiniKaldirmakSopranoyuSilmez() {
        val vm = acikVm()
        val eksenli = sure(vm)
        assertEquals(notaSuresi() * 1.5, eksenli, 0.01)
        assertEquals(listOf("Soprano", "Bas"), vm.kayitliPartiler().map { it.second })
        // Hazırlayan Bas satırındaki kaldırma düğmesine basar
        vm.partiKaydiniSil(b)
        assertTrue("Soprano kaydı da silindi", partiDosyasi(s).exists())
        assertEquals(3200, partiDosyasi(s).length())
        assertFalse(partiDosyasi(b).exists())
        // Başka kayıt kaldığı için eksen kalır, eser yine kaydın zamanında çalınır
        assertTrue(eksen.exists())
        assertEquals(eksenli, sure(vm), 1e-9)
        assertEquals(listOf("Soprano"), vm.kayitliPartiler().map { it.second })
        assertNotNull(vm.geriAlma)
    }

    @Test
    fun tekSilmeGeriAlinir() {
        val vm = acikVm()
        vm.partiKaydiniSil(b)
        assertEquals("dosya silinmedi, çöpte", 1, coptekiler())
        vm.silmeyiGeriAl()
        assertNull(vm.geriAlma)
        assertTrue(partiDosyasi(b).exists() && partiDosyasi(s).exists() && eksen.exists())
        assertTrue(partiDosyasi(b).readBytes().all { it == 2.toByte() })
        assertEquals(0, coptekiler())
        assertEquals(listOf("Soprano", "Bas"), vm.kayitliPartiler().map { it.second })
        // Süre dolduktan sonra da bir şey silinmez (zamanlayıcı iptal)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        assertTrue(partiDosyasi(b).exists())
    }

    @Test
    fun topluSilmeEkseniDeKaldirirGeriAlmaEkseniGetirir() {
        val vm = acikVm()
        val eksenli = sure(vm)
        vm.butunPartiKayitlariniSil()
        assertFalse(partiDosyasi(s).exists() || partiDosyasi(b).exists() || eksen.exists())
        assertEquals("iki kayıt ve eksen çöpte", 3, coptekiler())
        assertEquals("eser notanın kendi zamanına döner", notaSuresi(), sure(vm), 1e-6)
        assertTrue(vm.kayitliPartiler().isEmpty())
        vm.silmeyiGeriAl()
        assertTrue(partiDosyasi(s).exists() && partiDosyasi(b).exists() && eksen.exists())
        assertEquals("geri alınınca eksen de döner", eksenli, sure(vm), 1e-9)
    }

    @Test
    fun sonKalanKayitSilininceEksenGider() {
        val vm = acikVm()
        vm.partiKaydiniSil(b)
        vm.partiKaydiniSil(s) // önceki silme kesinleşir; son kayıt gidince eksen de çöpe
        assertFalse(partiDosyasi(b).exists() || partiDosyasi(s).exists() || eksen.exists())
        assertEquals("ilk silme kalıcı, ikincisi (kayıt + eksen) çöpte", 2, coptekiler())
        vm.silmeyiGeriAl()
        assertTrue(partiDosyasi(s).exists() && eksen.exists())
        assertFalse(partiDosyasi(b).exists())
    }

    @Test
    fun sureDolunca10SaniyedeKaliciSilinir() {
        val vm = acikVm()
        vm.partiKaydiniSil(b)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(9))
        assertNotNull("10 saniye dolmadan geri alınabilir", vm.geriAlma)
        assertEquals(1, coptekiler())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertNull(vm.geriAlma)
        assertEquals(0, coptekiler())
        assertFalse(partiDosyasi(b).exists())
        assertTrue(partiDosyasi(s).exists() && eksen.exists())
    }

    @Test
    fun ayniSurecteIkinciLibraryBekleyenGeriAlmayiBozmaz() {
        val vm = acikVm()
        vm.partiKaydiniSil(b)
        Library(app) // ör. testlerde ya da başka bir ekranda ikinci örnek
        assertEquals(1, coptekiler())
        vm.silmeyiGeriAl()
        assertTrue(partiDosyasi(b).exists())
    }

    @Test
    fun surecOlumu_copteKalanlarAcilistaKesinlesirKitaplikTutarli() {
        // Ölen süreç: toplu silmeyi onayladı, dosyalar çöpte, geri alma süresi bitmeden süreç öldü
        val olu = Library(app, surec = "olu00000")
        assertNotNull(olu.kayitlariCopeTasi(Library.DEMO_ID, listOf(s, b)))
        assertEquals(3, coptekiler())
        // Yeni açılış
        val yeni = Library(app)
        assertEquals("çöpte kalanlar kalıcı silindi", 0, coptekiler())
        assertTrue(yeni.partiKayitlari(Library.DEMO_ID).isEmpty())
        assertFalse(eksen.exists())
        assertEquals(notaSuresi(), yeni.calinacak(Library.DEMO_ID).first.measures.last().endSec, 1e-6)
    }

    @Test
    fun surecOlumu_kayitlarTasindiEksenTasinmadan() {
        // Son kayıt çöpe taşındı, eksen taşınmadan süreç öldü: kayıtsız eksen açılışta kaldırılır
        val k = File(cop, "${Library.DEMO_ID}/olu00000-x").apply { mkdirs() }
        assertTrue(partiDosyasi(s).renameTo(File(k, partiDosyasi(s).name)))
        assertTrue(partiDosyasi(b).renameTo(File(k, partiDosyasi(b).name)))
        val yeni = Library(app)
        assertEquals(0, coptekiler())
        assertFalse("kayıtsız eksen kaldı", eksen.exists())
        assertFalse(yeni.hasPartRecordings(Library.DEMO_ID))
        assertEquals(notaSuresi(), yeni.calinacak(Library.DEMO_ID).first.measures.last().endSec, 1e-6)
    }

    @Test
    fun surecOlumu_tekKayitSilinirkenObuKayitVeEksenKalir() {
        Library(app, surec = "olu00000").kayitlariCopeTasi(Library.DEMO_ID, listOf(b))
        val yeni = Library(app)
        assertEquals(0, coptekiler())
        assertEquals(listOf(s), yeni.partiKayitlari(Library.DEMO_ID))
        assertTrue(eksen.exists())
        assertEquals(notaSuresi() * 1.5, yeni.calinacak(Library.DEMO_ID).first.measures.last().endSec, 0.01)
    }

    @Test
    fun koristinIlerlemesiKorunur() {
        val lib = Library(app)
        lib.recordScore(Library.DEMO_ID, s, 0.82)
        lib.recordScore(Library.DEMO_ID, b, 0.64)
        lib.setLastLine(Library.DEMO_ID, b)
        val vm = acikVm()
        vm.partiKaydiniSil(b)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        vm.butunPartiKayitlariniSil()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11))
        assertTrue(vm.kayitliPartiler().isEmpty())
        assertEquals(0.82, vm.best(s)!!, 1e-9)
        assertEquals(0.64, vm.best(b)!!, 1e-9)
        // Yeni açılışta da (süreç yeniden başlamış gibi)
        val sonra = Library(app, surec = "yeni0000")
        assertEquals(0.82, sonra.best(Library.DEMO_ID, s)!!, 1e-9)
        assertEquals(0.64, sonra.best(Library.DEMO_ID, b)!!, 1e-9)
        assertEquals(b, sonra.lastLine(Library.DEMO_ID))
    }
}
