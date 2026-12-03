package com.notauyumu.studio

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.studio.audio.SesKesintisi
import com.notauyumu.studio.data.Depolama
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.SorunRaporu
import com.notauyumu.studio.ui.App
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.Screen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

/**
 * GOREV-6 D5: yedi hata senaryosu. Her birinde kullanıcı anlaşılır bir Türkçe ileti görür ve uygulama ayakta kalır
 * (ardından aynı görünüm modeliyle normal bir iş yapılabilir). Bütün içerik testin kendi ürettiği telifsiz veridir.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DayaniklilikTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun s(id: Int) = app.getString(id)

    @Before fun temizle() {
        app.getSharedPreferences("library", Context.MODE_PRIVATE).edit().clear().commit()
        File(app.filesDir, "scores").deleteRecursively()
        SorunRaporu.cokmeSoruldu(app)
        File(app.filesDir, "son_cokme.txt").delete()
        SorunRaporu.gunluk(app).delete()
    }

    @After fun geriAl() { Depolama.bosAlan = { it.usableSpace } }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** Örnek eserden (telifsiz) tek eserli geçerli Koro Paketi. */
    private fun paket(): ByteArray {
        val score = Library(app).load(Library.DEMO_ID).copy(title = "Deneme Eseri")
        val e = PaketEser("deneme", "Deneme Eseri", null, score.tempoBpm, score.lines.map { it.name }, "eserler/1/nota.json")
        return PaketZip.toBytes(PaketManifest("Deneme Paketi", listOf(e)), mapOf("eserler/1/nota.json" to ScoreCodec.encode(score).encodeToByteArray()))
    }

    /** EK2 E1: "Dosya aç"ta yanlış türdeki dosyanın iletisi (ne seçildi, ne bekleniyor, ne yapmalı). */
    private fun ret(t: com.notauyumu.core.ice.DosyaTuru) = com.notauyumu.studio.data.IceMesajlari.metin(app,
        com.notauyumu.core.ice.IceHata(com.notauyumu.core.ice.IceHataKodu.YANLIS_TUR, t), com.notauyumu.core.ice.Amac.NOTA)

    private fun dosya(ad: String, b: ByteArray): Uri = Uri.fromFile(File(app.cacheDir, ad).apply { writeBytes(b) })

    /** İçe aktarma sonucu: ileti gelir, ekran kitaplıkta kalır, kitaplık değişmez. */
    private fun reddedilir(vm: AppViewModel, uri: Uri, beklenen: String) {
        val once = vm.entries.size
        vm.message = null
        vm.import(uri)
        bekle("ileti") { vm.message != null && !vm.busy }
        assertEquals(beklenen, vm.message)
        assertEquals(Screen.Library, vm.screen)
        assertEquals(once, vm.entries.size)
    }

    /** Uygulama ayakta: aynı görünüm modeliyle geçerli paket açılır. */
    private fun ayakta(vm: AppViewModel) {
        vm.message = null
        vm.import(dosya("gecerli.notauyumu", paket()))
        bekle("geçerli paket açılır") { vm.screen == Screen.Piece && vm.piece?.score?.title == "Deneme Eseri" }
    }

    // 1. Hata yakalayıcı
    @Test fun s1_cokmeGunlugeYazilirVeSonrakiAcilistaSorulur() {
        val sistem = Thread.UncaughtExceptionHandler { _, _ -> }
        Thread.setDefaultUncaughtExceptionHandler(sistem)
        SorunRaporu.kur(app)
        SorunRaporu.kur(app) // ikinci kurulum zinciri uzatmaz
        val h = Thread.getDefaultUncaughtExceptionHandler()!!
        assertTrue(h !== sistem)
        h.uncaughtException(Thread.currentThread(), IllegalStateException("deneme çökmesi"))
        assertTrue(SorunRaporu.gunluk(app).readText().contains("deneme çökmesi"))
        assertNotNull(SorunRaporu.bekleyenCokme(app))

        // Bir sonraki açılış: soru görünür, paylaşınca rapor yığın iziyle paylaşım sayfasına gider
        val vm = AppViewModel(app)
        rule.setContent { NotaUyumuTheme { App(vm) } }
        rule.onNodeWithText(s(R.string.cokme_soru)).assertIsDisplayed()
        rule.onNodeWithText(s(R.string.cokme_paylas)).performClick()
        rule.waitForIdle()
        val secici = shadowOf(rule.activity).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, secici.action)
        @Suppress("DEPRECATION") val gonder = secici.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertTrue(gonder.getStringExtra(Intent.EXTRA_TEXT)!!.contains("deneme çökmesi"))
        // Bir kez sorulur
        assertNull(SorunRaporu.bekleyenCokme(app))
        Thread.setDefaultUncaughtExceptionHandler(null)
    }

    @Test fun s1b_cokmeSorusuReddedilinceBirDahaSorulmaz() {
        SorunRaporu.cokmeyiYaz(app, Thread.currentThread(), RuntimeException("ikinci deneme"))
        val vm = AppViewModel(app)
        rule.setContent { NotaUyumuTheme { App(vm) } }
        rule.onNodeWithText(s(R.string.cokme_simdi_degil)).performClick()
        rule.waitForIdle()
        assertNull(SorunRaporu.bekleyenCokme(app))
        rule.onNodeWithText(s(R.string.cokme_soru)).assertDoesNotExist()
        // Rapor yine çökmeyi içerir (Sorun bildir)
        assertTrue(SorunRaporu.olustur(app, emptyList(), 1, "Library").contains("ikinci deneme"))
    }

    // 2. Bozuk ya da yarım paket
    @Test fun s2_yarimVeBozukPaket() {
        val vm = AppViewModel(app)
        val tam = paket()
        reddedilir(vm, dosya("yarim.notauyumu", tam.copyOf(tam.size * 6 / 10)), s(R.string.paket_eksik_inmis))
        // Sonu sağlam ama içi bozuk (paket.json okunamaz)
        val bozuk = tam.copyOf().also { b -> for (i in 40 until 120) b[i] = 0x7f }
        vm.message = null
        vm.import(dosya("bozuk.notauyumu", bozuk))
        bekle("ileti") { vm.message != null && !vm.busy }
        assertEquals(Screen.Library, vm.screen)
        assertTrue(vm.message!!.startsWith("Paket"))
        ayakta(vm)
    }

    // 3. Desteklenmeyen dosya
    @Test fun s3_desteklenmeyenDosya() {
        val vm = AppViewModel(app)
        reddedilir(vm, dosya("sarki.mp3", byteArrayOf(0x49, 0x44, 0x33, 3, 0, 0, 0, 0, 0, 0) + ByteArray(4000) { (it * 7).toByte() }), ret(com.notauyumu.core.ice.DosyaTuru.MP3))
        // Belge (zip, ama ne Koro Paketi ne .mxl)
        val belge = java.io.ByteArrayOutputStream().also { o ->
            java.util.zip.ZipOutputStream(o).use { z -> z.putNextEntry(java.util.zip.ZipEntry("word/document.xml")); z.write("<w/>".toByteArray()); z.closeEntry() }
        }.toByteArray()
        reddedilir(vm, dosya("belge.docx", belge), ret(com.notauyumu.core.ice.DosyaTuru.BELGE))
        ayakta(vm)
    }

    // 4. Dolu depolama
    @Test fun s4_doluDepolama() {
        val vm = AppViewModel(app)
        Depolama.bosAlan = { 1024L }
        reddedilir(vm, dosya("paket.notauyumu", paket()), s(R.string.depolama_dolu))
        assertFalse("hiçbir şey yazılmaz", File(app.filesDir, "scores/nuk-deneme.json").exists())
        // Yazma sırasında yer biterse (ENOSPC) aynı ileti
        assertEquals(s(R.string.depolama_dolu), Depolama.ileti(app, RuntimeException(IOException("write failed: ENOSPC (No space left on device)"))))
        assertNull(Depolama.ileti(app, IOException("başka bir hata")))
        Depolama.bosAlan = { it.usableSpace }
        ayakta(vm)
    }

    private fun ornekAcik(): AppViewModel {
        val vm = AppViewModel(app)
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("örnek eser açılır") { vm.screen == Screen.Piece && vm.piece != null }
        return vm
    }

    // 5. Mikrofon izni reddi
    @Test fun s5_mikrofonIzniReddi() {
        shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        val vm = ornekAcik()
        vm.startSession(Mode.SING)
        assertEquals(s(R.string.mikrofon_izni_ayarlar), vm.message)
        assertEquals(Screen.Piece, vm.screen)
        assertNull(vm.session)
        // Dinle izinsiz çalışır
        vm.startSession(Mode.LISTEN)
        bekle("dinleme başlar") { vm.screen == Screen.Practice }
        vm.stopSession(abandon = true)
        assertEquals(Screen.Piece, vm.screen)
    }

    // 6. Kulaklık çıkarılması
    @Test fun s6_kulaklikCikarilinca() {
        val vm = ornekAcik()
        vm.startSession(Mode.LISTEN)
        bekle("dinleme başlar") { vm.screen == Screen.Practice }
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        // EK2 E4: Dinle kulaklık çıkınca hoparlöre geçmeden DURAKLAR (bitmez); bildirimden/kilit ekranından sürdürülür
        bekle("çalma duraklar") { vm.motor?.duraklatildi == true }
        assertEquals(Screen.Practice, vm.screen)
        assertNull(vm.message)
        vm.stopSession(abandon = true)
        // Yeniden başlatılabilir
        vm.startSession(Mode.LISTEN)
        bekle("yeniden başlar") { vm.screen == Screen.Practice && vm.motor?.duraklatildi == false }
        vm.stopSession(abandon = true)
    }

    // 7. Telefon araması
    @Test fun s7_aramaGelince() {
        val vm = ornekAcik()
        vm.startSession(Mode.LISTEN)
        bekle("dinleme başlar") { vm.screen == Screen.Practice }
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.mode = AudioManager.MODE_RINGTONE
        val istek = shadowOf(am).lastAudioFocusRequest
        assertNotNull("oturum ses odağı ister", istek)
        istek.listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        // EK2 E4: arama gelince Dinle DURAKLAR (bitmez); Söyle eskisi gibi puansız biter (kesintiAyrintilari, web 7. test)
        bekle("çalma duraklar") { vm.motor?.duraklatildi == true }
        assertEquals(Screen.Practice, vm.screen)
        assertNull(vm.message)
        vm.stopSession(abandon = true)
        am.mode = AudioManager.MODE_NORMAL
    }

    @Test fun kesintiAyrintilari() {
        val gelen = ArrayList<SesKesintisi.Neden>()
        val k = SesKesintisi(app) { gelen += it }
        k.baslat()
        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val dinleyici = shadowOf(am).lastAudioFocusRequest.listener
        dinleyici.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK) // bildirim sesi: yok sayılır
        dinleyici.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS) // başka uygulama
        k.kulaklikIzlensin = false
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)) // eşliksiz: yok sayılır
        shadowOf(Looper.getMainLooper()).idle()
        k.bitir()
        dinleyici.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS) // bittikten sonra: yok sayılır
        assertEquals(listOf(SesKesintisi.Neden.BASKA_UYGULAMA), gelen)
    }
}
