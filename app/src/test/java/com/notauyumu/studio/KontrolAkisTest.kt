package com.notauyumu.studio

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.KontrolMotorlari
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.KontrolDurumu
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
import java.util.zip.ZipFile

/**
 * v5 F3: Kontrol akışı, sahte motorla ve ağır iş altyapısıyla uçtan uca (Robolectric): gelen ses → onay → eser →
 * parti → analiz → geçmiş + sonuç ekranı; yer bulunamazsa soru ve yeniden çalıştırma; silme ve Geri al; hata paketi.
 * Ses çözücü Robolectric'te yok: çözme kancası ([KontrolMotorlari.coz]) belirlenimci bir ses verir.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class KontrolAkisTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val eklenen = ArrayList<String>()

    @Before fun hazirla() {
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
        app.getSharedPreferences("kontrol", 0).edit().clear().apply()
        sureSn = 6
        KontrolMotorlari.coz = { _, _ -> FloatArray(22050 * sureSn) { 0.1f } to 22050 }
    }

    @After fun temizle() {
        KontrolMotorlari.coz = null; KontrolMotorlari.motor = null
        val lib = Library(app)
        eklenen.forEach { runCatching { lib.delete(it) } }
        AgirIsler.kok(app).deleteRecursively()
        File(app.filesDir, "kontrol").deleteRecursively(); File(app.filesDir, "kontrol-cop").deleteRecursively()
    }

    private var sureSn = 6

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(800) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** Yirmi ölçülük, tek partili eser (ölçü başına dört nota). */
    private fun eser(): File {
        fun nota(adim: String) = "<note><pitch><step>$adim</step><octave>4</octave></pitch><duration>1</duration><type>quarter</type></note>"
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        val olculer = (1..20).joinToString("") { i -> "<measure number=\"$i\">${if (i == 1) bas else ""}${listOf("C", "D", "E", "F").joinToString("") { nota(it) }}</measure>" }
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Kontrol denemesi</work-title></work>
            <part-list><score-part id="P1"><part-name>Alto</part-name></score-part></part-list><part id="P1">$olculer</part></score-partwise>"""
        return File(app.cacheDir, "kontrol-deneme.musicxml").apply { writeText(xml) }
    }

    private fun eserAc(vm: AppViewModel): String {
        vm.import(Uri.fromFile(eser()))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
        return vm.piece!!.entry.id.also { eklenen += it }
    }

    private fun sesDosyasi(vm: AppViewModel): File = vm.kontrol.depo.gelenDosya("wav").apply { writeBytes(ByteArray(2048) { (it % 7).toByte() }) }

    /** Gelen ses → onay → eser → parti: analiz başlar. */
    private fun akisBaslat(vm: AppViewModel, eserId: String) {
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals("ilk kez: önce onay", KontrolDurumu.Asama.ONAY, vm.kontrol.asama)
        vm.kontrol.onayla()
        assertEquals(KontrolDurumu.Asama.ESER, vm.kontrol.asama)
        vm.kontrol.eserSecildi(vm.entries.first { it.id == eserId })
        bekle("parti sorulur") { vm.kontrol.asama == KontrolDurumu.Asama.PARTI }
        assertEquals(listOf("Alto"), vm.kontrol.partiler.map { it.name })
        vm.kontrol.partiSecildi(vm.kontrol.partiler.first())
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
    }

    @Test fun gelenSesSonucEkraninaKadarGider() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç ekranı") { vm.screen == Screen.KontrolSonuc && vm.kontrol.acik != null }
        val a = vm.kontrol.acik!!
        assertTrue(a.kayit.sonuc.yer is YerSonucu.Bulundu)
        assertEquals("Kontrol denemesi", a.kayit.baslik)
        assertTrue("özet doğru oranı var", a.ozet.dogruYuzde != null)
        assertTrue("hata satırları Türkçe", a.satirlar.all { it.metin.startsWith("Ölçü ") })
        assertEquals(1, vm.kontrol.depo.liste().size)
        assertNotNull("ses geçmişe kopyalandı", a.kayit.ses)
        assertEquals("gelen klasörü boş", 0, vm.kontrol.depo.gelenKlasoru().listFiles()!!.size)
        assertNull("iş klasörü temizlendi", AgirIsler.isler(app).firstOrNull { it.first.startsWith("kontrol-") }?.first)
        // geri dönüşte geçmiş sekmesi
        vm.back()
        assertEquals(Screen.Kontrol, vm.screen)
    }

    @Test fun yerBulunamazsaBaslangicOlcusuSorulurVeYenidenCalisir() {
        sureSn = 2 // 4 saniyeden kısa kayıt: sahte motor eserde yer bulamaz
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("soru açılır") { vm.kontrol.soru != null }
        assertEquals(Screen.Kontrol, vm.screen)
        assertEquals(20, vm.kontrol.soru!!.olcuSayisi)
        assertEquals("henüz sonuç yok", 0, vm.kontrol.depo.liste().size)
        vm.kontrol.soruYanit(99) // geçersiz ölçü: yok sayılır
        assertNotNull(vm.kontrol.soru)
        // aynı kısa kayıt, bu kez başlangıç ölçüsüyle (motor sahte; ölçü verilince yer bulur)
        KontrolMotorlari.motor = com.notauyumu.core.kontrol.KontrolMotoru { g, ilerleme ->
            com.notauyumu.core.kontrol.OrnekKontrol(mod = com.notauyumu.core.kontrol.OrnekKontrol.Mod.BULUNAMADI).kontrolEt(g, ilerleme)
        }
        vm.kontrol.soruYanit(2)
        assertNull(vm.kontrol.soru)
        bekle("yeniden çalışıp sonuç") { vm.kontrol.acik != null }
        assertEquals(2, (vm.kontrol.acik!!.kayit.sonuc.yer as YerSonucu.Bulundu).olcuBas)
    }

    @Test fun silmeOnaySonrasiGeriAlinabilir() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç") { vm.kontrol.acik != null }
        val k = vm.kontrol.acik!!.kayit
        vm.kontrol.sil(k)
        assertEquals(Screen.Kontrol, vm.screen)
        assertTrue("silinen geçmişte yok", vm.kontrol.gecmis.none { it.id == k.id })
        assertEquals(0, vm.kontrol.depo.liste().size)
        assertNotNull("10 sn Geri al", vm.geriAlma)
        vm.silmeyiGeriAl()
        assertEquals("geri geldi", 1, vm.kontrol.depo.liste().size)
        assertNull(vm.geriAlma)
        // yeniden silip süre dolunca kalıcı silinir
        val geri = vm.kontrol.depo.liste().first()
        vm.kontrol.sil(geri)
        vm.silmeyiKesinlestir()
        assertEquals(0, vm.kontrol.depo.liste().size)
        assertFalse(File(app.filesDir, "kontrol-cop/${geri.id}").exists())
    }

    @Test fun hataPaketiSesiYalnizOnayliysaIcerir() {
        val vm = AppViewModel(app)
        val id = eserAc(vm)
        akisBaslat(vm, id)
        bekle("sonuç") { vm.kontrol.acik != null }
        val a = vm.kontrol.acik!!
        fun adlar(f: File) = ZipFile(f).use { z -> z.entries().asSequence().map { it.name }.toList() }
        val sessiz = vm.kontrol.hataPaketiKur(a, "yanlış görünüyor", kayitEkle = false)
        assertEquals(listOf("hata.json", "kontrol-sonuc.json"), adlar(sessiz))
        assertTrue(ZipFile(sessiz).use { z -> z.getInputStream(z.getEntry("hata.json")).readBytes().decodeToString().contains("yanlış görünüyor") })
        val sesli = vm.kontrol.hataPaketiKur(a, "", kayitEkle = true) // eski paket silinir (ses içerebilir), yenisi kurulur
        assertTrue(adlar(sesli).any { it.startsWith("kayit.") })
    }

    @Test fun paylasimSesTurundenTanir() {
        fun send(tur: String?) = Intent(Intent.ACTION_SEND).apply { type = tur }
        assertTrue(MainActivity.sesPaylasimi(send("audio/ogg")))
        assertTrue(MainActivity.sesPaylasimi(send("audio/mp4")))
        assertTrue(MainActivity.sesPaylasimi(send("application/ogg")))
        assertFalse(MainActivity.sesPaylasimi(send("application/pdf")))
        assertFalse(MainActivity.sesPaylasimi(send("application/octet-stream")))
        assertFalse(MainActivity.sesPaylasimi(send(null)))
        assertFalse(MainActivity.sesPaylasimi(Intent(Intent.ACTION_VIEW).apply { type = "audio/ogg" }))
        assertFalse(MainActivity.sesPaylasimi(null))
    }

    @Test fun onayBirKezSorulurVazgecinceSesAtilir() {
        val vm = AppViewModel(app)
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals(KontrolDurumu.Asama.ONAY, vm.kontrol.asama)
        val dosya = vm.kontrol.gelen!!
        vm.kontrol.akisiIptal()
        assertFalse("gelen ses silindi", dosya.exists())
        assertEquals(KontrolDurumu.Asama.YOK, vm.kontrol.asama)
        vm.kontrol.gelenHazir(sesDosyasi(vm)); vm.kontrol.onayla()
        vm.kontrol.akisiIptal()
        vm.kontrol.gelenHazir(sesDosyasi(vm))
        assertEquals("onay kalıcı: ikinci seferde sorulmaz", KontrolDurumu.Asama.ESER, vm.kontrol.asama)
    }
}
