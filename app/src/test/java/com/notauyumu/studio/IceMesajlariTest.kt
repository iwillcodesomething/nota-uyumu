package com.notauyumu.studio

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.IceHata
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.studio.data.IceMesajlari
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * EK2 E1, M-E1.4: her ret kodunun (her tür ve amaçla) Türkçe, eylem öneren bir iletisi var; teknik ayrıntı iletide yok,
 * yalnız "Ayrıntılar"da. Web tarafındaki karşılığı web/tests/ice.spec.ts.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class IceMesajlariTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    /** İletinin son cümlesi kullanıcıya ne yapacağını söyler (emir kipi ya da "-ebilirsin"). */
    private val eylem = Regex("""(seç|dene|iste|kullan|güncelle|ver|aktar|sil|bak|ekle|aç|gönderebilirsin|kaydet)\.$""")

    @Test fun herKodunHerBicimiTurkceVeEylemOnerir() {
        val sorunlu = ArrayList<String>()
        var sayi = 0
        for (kod in IceHataKodu.entries) for (amac in Amac.entries) for (t in DosyaTuru.entries + listOf(null)) {
            val m = IceMesajlari.metin(app, IceHata(kod, t, "java.io.EOFException: teknik ayrıntı"), amac)
            sayi++
            val neden = when {
                m.isBlank() -> "boş"
                "%" in m -> "doldurulmamış yer tutucu"
                "Exception" in m || "teknik ayrıntı" in m -> "teknik ayrıntı iletide"
                "!" in m -> "ünlem"
                !eylem.containsMatchIn(m.trim()) -> "eylem önerisi yok"
                !Regex("[çğıöşüÇĞİÖŞÜ]").containsMatchIn(m) -> "Türkçe değil"
                else -> null
            }
            if (neden != null) sorunlu += "$kod/$amac/$t: $neden: $m"
        }
        assertTrue(sorunlu.joinToString("\n"), sorunlu.isEmpty())
        assertEquals(IceHataKodu.entries.size * Amac.entries.size * (DosyaTuru.entries.size + 1), sayi)
    }

    @Test fun gorevBelgesindekiOrnek() {
        // "Bu bir Koro Paketi değil, bir PDF dosyası. Notayı eklemek için 'Eser hazırla'yı kullan."
        assertEquals("Bu bir Koro Paketi değil, bir PDF dosyası. Notayı eklemek için Eser hazırla'yı kullan.",
            IceMesajlari.metin(app, IceHata(IceHataKodu.YANLIS_TUR, DosyaTuru.PDF), Amac.KORO_PAKETI))
        assertEquals("Bu bir ses kaydı değil, bir PDF dosyası. Notayı eklemek için Eser hazırla'yı kullan.",
            IceMesajlari.metin(app, IceHata(IceHataKodu.YANLIS_TUR, DosyaTuru.PDF), Amac.SES_KAYDI))
    }

    @Test fun ayrintiTeknikBilgiyiTasir() {
        val a = IceMesajlari.ayrinti(app, IceHata(IceHataKodu.ZIP_BOMBASI, DosyaTuru.ZIP, "eserler/1/nota.json: sıkıştırma oranı 1000:1"))
        assertTrue(a, "ZIP_BOMBASI" in a && "1000:1" in a && "ZIP" in a)
    }

    @Test fun kodlarAyriMetinlereGider() {
        // Aynı amaç ve türde farklı kodlar aynı metne düşmez
        val metinler = IceHataKodu.entries.map { IceMesajlari.metin(app, IceHata(it, DosyaTuru.PDF), Amac.KORO_PAKETI) }
        assertEquals(metinler.size, metinler.toSet().size)
    }
}
