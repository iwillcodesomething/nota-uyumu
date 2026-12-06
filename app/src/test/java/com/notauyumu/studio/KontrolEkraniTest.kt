package com.notauyumu.studio

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.Note
import com.notauyumu.core.kontrol.GenelTon
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.audio.KontrolDinleyici
import com.notauyumu.studio.audio.KontrolKaydedici
import com.notauyumu.studio.data.KontrolDeposu
import com.notauyumu.studio.ui.KONTROL_OZET
import com.notauyumu.studio.ui.KONTROL_PORTE
import com.notauyumu.studio.ui.KontrolDurumu
import com.notauyumu.studio.ui.KontrolMetni
import com.notauyumu.studio.ui.KontrolPorte
import com.notauyumu.studio.ui.NotaUyumuTheme
import com.notauyumu.studio.ui.OzetKarti
import com.notauyumu.studio.ui.baslangicOlcusu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** v5 F3: Kontrol sonuç ekranı bileşenleri (özet, porte, yer sorusu) ve A/B sesinin hazırlanışı. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class KontrolEkraniTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun sonuc(eslik: Boolean) = KontrolSonucu(
        "e1", "Alto", KaynakTuru.NOTA, YerSonucu.Bulundu(1, 2, 1.0),
        listOf(
            KontrolNotasi(0, 1, 60, 1.0, 1.5, NotaDurumu.DOGRU, 4.0, 5.0),
            KontrolNotasi(1, 1, 62, 1.5, 2.0, NotaDurumu.HATALI, -100.0),
            KontrolNotasi(2, 2, 64, null, null, NotaDurumu.DEGERLENDIRILEMEDI, griNeden = com.notauyumu.core.kontrol.GriNeden.ESLIK),
        ),
        emptyList(), GenelTon(-15.0, 0.0), eslikNedeniyleGuvenilmez = eslik,
    )

    private fun acik(s: KontrolSonucu): KontrolDurumu.Acik {
        val kayit = KontrolDeposu.Kayit("k1", "e1", File("x"), s, "Deneme", 0L)
        return KontrolDurumu.Acik(kayit, "Alto", null, KontrolMetni.satirlar(app, s, null), KontrolMetni.ozet(app, s))
    }

    @Test fun ozetDogruOraniniVeDegerlendirilemeyeniAyriGosterir() {
        rule.setContent { NotaUyumuTheme { OzetKarti(acik(sonuc(false))) } }
        rule.onNodeWithTag(KONTROL_OZET).assertIsDisplayed()
        rule.onNodeWithText("Notaların %50 doğru").assertIsDisplayed()
        rule.onNodeWithText("%33 değerlendirilemedi").assertIsDisplayed()
        rule.onNodeWithText("Genel olarak biraz pes söyledin. Notalar bu kayma düzeltilerek değerlendirildi.").assertIsDisplayed()
    }

    /** K-081: "güvenilir değil" damgası yerine ne olduğunu ve ne yapılacağını söyleyen ileti; puan yok. */
    @Test fun eslikNedeniyleGuvenilmezsePuanYerineUyariGorunur() {
        rule.setContent { NotaUyumuTheme { OzetKarti(acik(sonuc(true))) } }
        rule.onNodeWithText("Bu kayıtta eşlik ya da başka sesler duyuluyor; sonuç verilemez. Kontrol yalnız kendi sesinin olduğu kayıtlarda çalışır. Referansı kulaklıktan dinleyerek yeniden kaydet.").assertIsDisplayed()
        rule.onNodeWithText("Eşlik nedeniyle sonuç güvenilir değil").assertDoesNotExist()
        rule.onNodeWithText("Notaların %50 doğru").assertDoesNotExist()
        rule.onNodeWithText("%33 değerlendirilemedi").assertDoesNotExist()
    }

    @Test fun porteCizilirVeNotayaDokunulunca() {
        val dokunulan = ArrayList<Int>()
        rule.setContent {
            NotaUyumuTheme { KontrolPorte(sonuc(false), gri = false, secili = null, onNota = { dokunulan += it.notaIndeksi }, aciklama = "Notalar: 1 doğru, 1 hatalı, 1 değerlendirilemedi", modifier = androidx.compose.ui.Modifier.testTag(KONTROL_PORTE)) }
        }
        rule.onNodeWithTag(KONTROL_PORTE).assertIsDisplayed()
        rule.onNodeWithTag(KONTROL_PORTE).performTouchInput { click(Offset(29f * density, 86f * density)) }
        rule.waitForIdle()
        assertTrue("ilk notaya dokunuldu: $dokunulan", dokunulan.firstOrNull() == 0)
    }

    @Test fun baslangicOlcusuYalnizGecerliAralikta() {
        assertEquals(null, baslangicOlcusu("", 20)); assertEquals(null, baslangicOlcusu("0", 20))
        assertEquals(null, baslangicOlcusu("21", 20)); assertEquals(null, baslangicOlcusu("abc", 20))
        assertEquals(1, baslangicOlcusu("1", 20)); assertEquals(20, baslangicOlcusu(" 20 ", 20))
    }

    @Test fun abSesiOnceDogrusuAraSonraKayit() {
        val dogru = listOf(Note(69, 4.0, 0.5, 2, null, 0))
        val kayit = FloatArray(22050 * 4) { 0.3f }
        val p = KontrolDinleyici.hazirla(dogru, kayit, 22050, 1.0 to 1.5)
        val ara = KontrolDinleyici.HIZ * KontrolDinleyici.ARA_MS / 1000
        assertTrue("doğrusu çalınır", p.ornekler.take(p.dogruSonu).any { it != 0f })
        assertTrue("300 ms ara sessiz", p.ornekler.slice(p.dogruSonu until p.dogruSonu + ara).all { it == 0f })
        assertEquals(p.dogruSonu + ara, p.kayitBasi)
        assertTrue("kayıt dilimi var", p.ornekler.size > p.kayitBasi && p.ornekler[p.kayitBasi + 100] != 0f)
        // kayıt dilimi yoksa yalnız doğrusu
        val yalniz = KontrolDinleyici.hazirla(dogru, null, 22050, null)
        assertEquals(-1, yalniz.kayitBasi)
        assertEquals(yalniz.ornekler.size, yalniz.dogruSonu)
    }

    @Test fun wavBasligiDogruUzunluktadir() {
        val b = KontrolKaydedici.wavBasligi(8820)
        assertEquals(44, b.size)
        assertEquals("RIFF", b.decodeToString(0, 4)); assertEquals("WAVE", b.decodeToString(8, 12)); assertEquals("data", b.decodeToString(36, 40))
    }
}
