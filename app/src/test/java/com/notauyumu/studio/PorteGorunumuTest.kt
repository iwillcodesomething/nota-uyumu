package com.notauyumu.studio

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.formaGoreAc
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.CalismaGorunumu
import com.notauyumu.studio.ui.PorteIstemcisi
import com.notauyumu.studio.ui.PorteKoprusu
import com.notauyumu.studio.ui.PorteOnYukleyici
import com.notauyumu.studio.ui.PorteVarliklari
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Görev 7 §5.1 (K-083): Android porte görünümünün yükleme köprüsü. Varlıklar APK'dan ağsız verilir, başka her adres
 * 403 alır; WebView ağ yüklemelerine kapalıdır (R-1); köprü ölçü dilimlerini çekirdekten üretir; görünüm tercihi kalır.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PorteGorunumuTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val kok = "https://${PorteVarliklari.ALAN}/assets/porte/"

    @Before fun temizle() { app.getSharedPreferences("calisma_gorunum", Context.MODE_PRIVATE).edit().clear().commit() }

    @Test
    fun varliklarApktanVerilirBaskaAdresYasak() {
        val istemci = PorteIstemcisi(PorteVarliklari.yukleyici(app))
        for ((dosya, tur) in listOf("porte.html" to "text/html", "opensheetmusicdisplay.min.js" to "javascript", "surucu.js" to "javascript")) {
            val r = istemci.yanit(Uri.parse(kok + dosya))
            assertTrue("$dosya türü ${r.mimeType}", r.mimeType.contains(tur))
            val bayt = r.data.use { it.readBytes() }
            assertTrue("$dosya boş değil", bayt.size > 1000)
            if (dosya == "porte.html") {
                val html = String(bayt)
                assertTrue("sayfa yalnız kendi dosyalarını yükler", Regex("""src="(https?:)?//""").find(html) == null)
                assertTrue(html.contains("Content-Security-Policy"))
            }
        }
        // OSMD dosyası lisans bildirimindeki dosyanın aynısı (3.0.0, değiştirilmemiş)
        val osmd = istemci.yanit(Uri.parse(kok + "opensheetmusicdisplay.min.js")).data.use { it.readBytes() }
        val sha = java.security.MessageDigest.getInstance("SHA-256").digest(osmd).joinToString("") { "%02x".format(it) }
        assertEquals("919b33bdc0e8142dec5f5d1c596535ed654a04447bc9c609f195c5907ddd5454", sha)
        // Ağ ve başka adresler: boş 403 (WebView ağa çıkmaz)
        for (u in listOf("https://example.com/osmd.js", "http://${PorteVarliklari.ALAN}/assets/porte/surucu.js", "https://${PorteVarliklari.ALAN}/res/raw/x", "file:///android_asset/porte/porte.html")) {
            val r = istemci.yanit(Uri.parse(u))
            assertEquals(u, 403, r.statusCode)
            assertEquals(u, 0, r.data.use { it.readBytes().size })
        }
    }

    @Test
    fun webViewAgsizKurulurVeSayfayiAcar() {
        val on = PorteOnYukleyici()
        val wv = on.hazirla(app)
        assertSame("ikinci çağrı aynı WebView'ı verir (önceden yükleme)", wv, on.hazirla(app))
        assertTrue(wv.settings.javaScriptEnabled)
        assertFalse(wv.settings.allowFileAccess)
        assertFalse(wv.settings.allowContentAccess)
        assertTrue(wv.settings.blockNetworkLoads)
        assertEquals(PorteVarliklari.SAYFA, shadowOf(wv).lastLoadedUrl)
        assertTrue(shadowOf(wv).getJavascriptInterface(PorteKoprusu.AD) is PorteKoprusu)
        assertTrue(shadowOf(wv).webViewClient is PorteIstemcisi)
        // Sayfa "hazır" deyince durum değişir; kütüphane yoksa arayüz ruloya döner
        on.kopru.hazir(true)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(on.hazir); assertFalse(on.basarisiz)
        on.kopru.hazir(false)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(on.basarisiz)
        on.birak()
    }

    @Test
    fun kopruDilimleriCekirdektenUretir() {
        val score = MusicXmlParser.parse(app.assets.open("isinma-korali.musicxml").use { it.readBytes() }).formaGoreAc()
        val kopru = PorteKoprusu(anaIs = { it.run() })
        assertEquals("kurulmadan boş", "", kopru.dilim(0))
        kopru.kur(score, 4)
        val ilk = kopru.dilim(0)
        assertTrue(ilk.contains("<score-partwise"))
        assertEquals(4 * 4, Regex("<measure ").findAll(ilk).count()) // 4 parti × 4 ölçü
        assertTrue("sözler dilimde", ilk.contains("<lyric"))
        assertSame("önbellekten", ilk, kopru.dilim(0))
        assertTrue(kopru.dilim(1).contains("<measure number=\"5\""))
        assertEquals("dilim yoksa boş", "", kopru.dilim(9))
        var bildirilen: Boolean? = null
        kopru.hazirDinleyici = { bildirilen = it }
        kopru.hazir(true)
        assertEquals(true, bildirilen)
        kopru.ilkCizim(412.0)
        assertEquals(412.0, kopru.sonIlkCizimMs!!, 0.0)
    }

    @Test
    fun gorunumTercihiHatirlanir() {
        val vm = AppViewModel(app)
        assertEquals("porte varsayılan", CalismaGorunumu.PORTE, vm.gorunum)
        assertFalse(vm.digerleriGizli)
        vm.gorunumSec(CalismaGorunumu.RULO)
        vm.digerleriGizle(true)
        val yeni = AppViewModel(app)
        assertEquals(CalismaGorunumu.RULO, yeni.gorunum)
        assertTrue(yeni.digerleriGizli)
        assertNotNull(yeni.porte)
    }
}
