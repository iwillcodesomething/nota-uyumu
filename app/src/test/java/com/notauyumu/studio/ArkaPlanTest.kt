package com.notauyumu.studio

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.NetworkType
import com.notauyumu.core.OrnekSoyleyis
import com.notauyumu.core.omr.GrayImage
import com.notauyumu.core.omr.OmrSymbol
import com.notauyumu.studio.arkaplan.AgirIsler
import com.notauyumu.studio.arkaplan.CalmaKoprusu
import com.notauyumu.studio.arkaplan.KayitServisi
import com.notauyumu.studio.arkaplan.KayitYenidenOlcer
import com.notauyumu.studio.arkaplan.OnPlan
import com.notauyumu.studio.arkaplan.ParcaliKayit
import com.notauyumu.studio.arkaplan.PorteOnbellegi
import com.notauyumu.studio.arkaplan.YarimOturum
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Mode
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
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * EK2 E4: arka planda ve kapalıyken çalışma. Servislerin başlama koşulları, mikrofonun yalnız kullanıcı eylemiyle
 * açılması (R-4, M-E4.7), parça parça yazılan kaydın süreç ölümünden sonra okunması (M-E4.2), ağır iş tanımında ağ
 * kısıtı olmaması (M-E4.5) ve kontrol noktasının yeniden okumayı önlemesi (M-E4.4).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class ArkaPlanTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val sr = PracticeEngine.ANALYSIS_RATE
    private val hop = PracticeEngine.HOP

    @Before fun hazirla() { OnPlan.onde = false; ParcaliKayit.kok(app.filesDir).deleteRecursively(); AgirIsler.kok(app).deleteRecursively() }
    @After fun temizle() { OnPlan.onde = false; CalmaKoprusu.durum.value = null; CalmaKoprusu.denetim = null }

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(600) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    private fun oturum(eserId: String = "deneme", lineId: String = "S", until: Double = 30.0) =
        YarimOturum(eserId, "Deneme", lineId, "Soprano", 100, 1, 4, 0.0, until, 25, false, false, 1L)

    private fun sinus(n: Int, hz: Double, bas: Int = 0) = FloatArray(n) { (0.3 * sin(2 * PI * hz * (bas + it) / sr)).toFloat() }

    private fun kayitServisiBaslatildi(): Boolean {
        val sa = shadowOf(app)
        var bulundu = false
        while (true) { val i = sa.nextStartedService ?: break; if (i.component?.className == KayitServisi::class.java.name) bulundu = true }
        return bulundu
    }

    // ------------------------------------------------------------------ parça parça kayıt (M-E4.2)

    @Test fun parcaliKayitSurecOlumundenSonraOkunur() {
        val k = File(ParcaliKayit.kok(app.filesDir), "k-1")
        val kayit = ParcaliKayit(k, oturum(), sr, hop)
        val blokSayisi = (12.0 * sr / hop).toInt() // 12 sn: iki tam 5 sn parça + yarım parça
        val bloklar = List(blokSayisi) { b -> sinus(hop, 440.0, b * hop) }
        bloklar.forEachIndexed { b, x -> kayit.ekle(x, (b + 1).toDouble() * hop / sr) }
        // Süreç ölümü: kapat() çağrılmaz. Yazıcı iş parçacığının iki parçayı bitirmesi beklenir.
        bekle("iki parça diske") { k.listFiles { f -> f.name.endsWith(".pcm") }!!.size == 2 }
        // Ölüm anında yazılmakta olan parça (geçici dosya) ve bozuk bir dosya okumayı bozmaz
        File(k, "parca-00002.pcm.gecici").writeBytes(ByteArray(100))
        File(k, "parca-00009.pcm").writeBytes(ByteArray(7))
        val o = ParcaliKayit.oku(k)!!
        assertEquals("Deneme", o.oturum.eserAdi)
        val parcaBlok = Math.round(ParcaliKayit.PARCA_SN * sr / hop).toInt()
        assertEquals(2 * parcaBlok, o.bloklar.size)
        // Kaybolan yalnız son, tamamlanmamış parça (≤ 1 blok toleransı: parça)
        assertTrue(blokSayisi - o.bloklar.size <= parcaBlok)
        o.bloklar.forEachIndexed { b, (x, t) ->
            assertEquals((b + 1).toDouble() * hop / sr, t, 1e-12)
            for (i in x.indices) assertEquals(bloklar[b][i], x[i], 1.5f / 32767f)
        }
    }

    @Test fun kapatSonYarimParcayiDaYazar() {
        val k = File(ParcaliKayit.kok(app.filesDir), "k-2")
        val kayit = ParcaliKayit(k, oturum(), sr, hop)
        repeat(300) { b -> kayit.ekle(sinus(hop, 330.0, b * hop), (b + 1).toDouble() * hop / sr) }
        kayit.kapat()
        assertEquals(300, ParcaliKayit.oku(k)!!.bloklar.size)
        kayit.ekle(sinus(hop, 330.0), 99.0) // kapandıktan sonra yazılmaz
        assertEquals(300, ParcaliKayit.oku(k)!!.bloklar.size)
    }

    @Test fun yenidenOlcumPerdeyiBulur() {
        val k = File(ParcaliKayit.kok(app.filesDir), "k-3")
        val kayit = ParcaliKayit(k, oturum(), sr, hop)
        repeat(200) { b -> kayit.ekle(sinus(hop, 440.0, b * hop), (b + 1).toDouble() * hop / sr) }
        kayit.kapat()
        val olc = KayitYenidenOlcer.olc(ParcaliKayit.oku(k)!!, null)
        assertEquals(200, olc.olcumler.size)
        val sonlar = olc.olcumler.drop(20).mapNotNull { it.midi }
        assertTrue(sonlar.size > 150)
        assertTrue(sonlar.all { abs(it - 69.0) < 0.2 })
        assertEquals(200 * hop, olc.ses.uzunluk)
    }

    /** Süreç ölümünden kalan kayıt açılışta sorulur; "gör" denince canlıdaki zincirle puanlanır, kayıt silinir. */
    @Test fun yarimKalanCalismaPuanlanir() {
        val vm0 = AppViewModel(app)
        vm0.openPiece(vm0.entries.first { it.id == Library.DEMO_ID })
        bekle("eser") { vm0.piece != null }
        val score = vm0.piece!!.score
        val line = score.voices.first { it.id == vm0.lineId }
        val sure = minOf(score.durationSec, 12.0)
        val ses = OrnekSoyleyis.ses(line, sure, sr)
        val k = File(ParcaliKayit.kok(app.filesDir), "k-4")
        val kayit = ParcaliKayit(k, YarimOturum(Library.DEMO_ID, score.title, line.id, line.name, 100, 1, score.measures.size,
            0.0, score.measures.last().endSec, 25, false, false, 1L), sr, hop)
        for (b in 0 until ses.size / hop) kayit.ekle(ses.copyOfRange(b * hop, (b + 1) * hop), (b + 1).toDouble() * hop / sr)
        kayit.kapat()
        // Uygulama yeniden açılır (yeni görünüm modeli): mikrofon açılmaz, yalnız sorulur
        val vm = AppViewModel(app)
        assertNotNull(vm.yarimKalan)
        assertFalse(kayitServisiBaslatildi())
        vm.yarimKalaniGor()
        bekle("sonuç") { vm.screen == Screen.Result || (vm.message != null && !vm.busy) }
        assertEquals(vm.message, Screen.Result, vm.screen)
        assertTrue(vm.report!!.notes.isNotEmpty())
        assertFalse("kayıt silindi", k.exists())
        assertNull(vm.yarimKalan)
    }

    // ------------------------------------------------------------------ mikrofon servisi (R-4, M-E4.7)

    @Test fun kayitServisiYalnizUygulamaOndeykenBaslar() {
        OnPlan.onde = false
        assertFalse(KayitServisi.baslat(app, "Deneme"))
        assertFalse(kayitServisiBaslatildi())
        OnPlan.onde = true
        assertTrue(KayitServisi.baslat(app, "Deneme"))
        val i = shadowOf(app).nextStartedService
        assertEquals(KayitServisi::class.java.name, i.component?.className)
        assertEquals(KayitServisi.EYLEM_BASLAT, i.action)
    }

    @Test fun sistemYenidenBaslatirsaMikrofonServisiAcilmadanKapanir() {
        listOf(null, Intent(), Intent("baska.bir.eylem")).forEach { niyet ->
            val c = Robolectric.buildService(KayitServisi::class.java, niyet).create()
            val s = c.get()
            assertEquals(android.app.Service.START_NOT_STICKY, s.onStartCommand(niyet, 0, 1))
            assertFalse(KayitServisi.calisiyor)
            assertTrue(shadowOf(s).isStoppedBySelf)
            assertNull(shadowOf(s).lastForegroundNotification)
            c.destroy()
        }
    }

    @Test fun kayitBildirimiSurekliVeKaydiDurdurHepVar() {
        val baslat = Intent(app, KayitServisi::class.java).setAction(KayitServisi.EYLEM_BASLAT).putExtra(KayitServisi.EK_BASLIK, "Deneme, Soprano")
        val c = Robolectric.buildService(KayitServisi::class.java, baslat).create().startCommand(0, 1)
        val s = c.get()
        assertTrue(KayitServisi.calisiyor)
        val n = shadowOf(s).lastForegroundNotification!!
        assertTrue(n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(app.getString(R.string.kayit_yapiliyor), n.extras.getString(android.app.Notification.EXTRA_TITLE))
        assertTrue(n.actions.any { it.title.toString() == app.getString(R.string.kaydi_durdur) })
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE, s.foregroundServiceType)
        // "Kaydı durdur": görünüm modeline bildirilir, servis kapanır
        var durduruldu = false
        KayitServisi.durdurIstegi = { durduruldu = true }
        s.onStartCommand(Intent(app, KayitServisi::class.java).setAction(KayitServisi.EYLEM_DURDUR), 0, 2)
        assertTrue(durduruldu)
        assertFalse(KayitServisi.calisiyor)
        assertTrue(shadowOf(s).isStoppedBySelf)
        KayitServisi.durdurIstegi = null
    }

    /** M-E4.7: kullanıcı Söyle'ye basmadıkça (eser açma, Dinle, arka plana geçme, yeniden açılış) mikrofon servisi başlamaz. */
    @Test fun mikrofonKendiligindenAcilmaz() {
        OnPlan.onde = true
        val vm = AppViewModel(app)
        vm.openPiece(vm.entries.first { it.id == Library.DEMO_ID })
        bekle("eser") { vm.screen == Screen.Piece }
        vm.startSession(Mode.LISTEN)
        bekle("dinle") { vm.screen == Screen.Practice }
        assertEquals(Mode.LISTEN, vm.mode)
        assertNotNull(CalmaKoprusu.durum.value)
        OnPlan.onde = false
        vm.onAppHidden()
        // Bildirimden duraklat, ölçü atla, oynat
        vm.calmaDenetimi.duraklat(); vm.calmaDenetimi.olcuAtla(+1); vm.calmaDenetimi.oynat()
        shadowOf(Looper.getMainLooper()).idle()
        vm.back()
        bekle("dinle bitti") { vm.screen == Screen.Piece }
        assertNull("Dinle bitince bildirim kalkar", CalmaKoprusu.durum.value)
        AppViewModel(app) // yeniden açılış
        assertFalse(kayitServisiBaslatildi())
        assertFalse(ParcaliKayit.kok(app.filesDir).exists() && ParcaliKayit.yarimKalanlar(app.filesDir).isNotEmpty())
        assertFalse(KayitServisi.calisiyor)
    }

    // ------------------------------------------------------------------ ağır işler (M-E4.4, M-E4.5)

    @Test fun agirIsTanimindaAgYok() {
        val istek = AgirIsler.istek("omr-deneme")
        assertEquals(NetworkType.NOT_REQUIRED, istek.workSpec.constraints.requiredNetworkType)
        assertEquals(NetworkType.NOT_REQUIRED, AgirIsler.kisitlar().requiredNetworkType)
        assertTrue(istek.tags.contains(AgirIsler.ETIKET_OMR))
        // Uygulama İnternet izni istemez (Media3 ya da WorkManager eklemesin)
        val izinler = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertFalse(izinler.toList().toString(), "android.permission.INTERNET" in izinler)
    }

    @Test fun onPlanTuruSurumeGore() {
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING, AgirIsler.onPlanTuru(35))
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, AgirIsler.onPlanTuru(34))
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, AgirIsler.onPlanTuru(29))
    }

    @Test fun porteKontrolNoktasiYenidenOkumayiOnler() {
        val d = File(AgirIsler.klasor(app, "omr-kn"), "porte")
        val g1 = GrayImage(4, 2, byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        val g2 = GrayImage(4, 2, byteArrayOf(1, 2, 3, 4, 5, 6, 7, 9))
        var model = 0
        val sembol = listOf(OmrSymbol("note_4", "C4", "_", "upper", ".", "slurStart"), OmrSymbol("barline", ".", ".", "."))
        val hesapla: (GrayImage) -> List<OmrSymbol> = { model++; sembol }
        val c1 = PorteOnbellegi(d, 1)
        assertEquals(sembol, c1.oku(g1, hesapla))
        // Süreç ölümü: yeni çalışma, yeni önbellek nesnesi; okunmuş porte modelden geçmez
        val c2 = PorteOnbellegi(d, 2)
        assertEquals(sembol, c2.oku(g1, hesapla))
        assertEquals(1, model)
        c2.oku(g2, hesapla)
        assertEquals(2, model)
        assertEquals(listOf("1", "2"), File(d.parentFile, "okumalar.log").readLines().map { it.substringBefore(' ') })
    }

    @Test fun bitmisIsYenidenKosmaz() {
        val id = "omr-bitti"
        val d = AgirIsler.klasor(app, id).apply { mkdirs() }
        File(d, "is.json").writeText("""{"tur":"omr","baslik":"X","pdf":true,"girdi":1}""")
        File(d, "sonuc.json").writeText("""{"eser":"$id","okunan":4,"toplam":4}""")
        val son = AgirIsler.calistir(app, id) { _, _ -> error("bitmiş iş yeniden koştu") }
        assertEquals(AgirIsler.Son.Tamam(id, 4, 4, null), son)
        assertEquals(listOf(id to son), AgirIsler.isler(app))
        AgirIsler.temizle(app, id)
        assertFalse(d.exists())
    }
}
