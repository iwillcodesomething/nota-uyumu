package com.notauyumu.studio

import android.content.Context
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.VeriTasima
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GOREV-6 D4: v2.6.246 kurulu cihaza v3 üstten kurulunca (`adb install -r`) eserler, en iyi sonuçlar, ayarlar ve son
 * parti korunur. Veriyi eski sürümün kendisi yazar; hazırlık ve kurulum `scripts/guncelleme_testi.sh` ile yapılır
 * (CI: cihaz-testi.yml). Betik bu testi beklenen değerlerle çağırır:
 *
 *   am instrument -w -e class com.notauyumu.studio.GuncellemeTest -e guncelleme 1 -e eser <id> -e parti <id> -e skor 0.83 ...
 *
 * Bu argümanlar olmadan (normal connectedAndroidTest koşusunda) atlanır.
 */
@RunWith(AndroidJUnit4::class)
class GuncellemeTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val arg = InstrumentationRegistry.getArguments()

    @Test fun eskiSurumunVerisiKorunur() {
        assumeTrue("yalnız scripts/guncelleme_testi.sh ile", arg.getString("guncelleme") == "1")
        val eser = arg.getString("eser")!!
        val parti = arg.getString("parti")!!
        val skor = arg.getString("skor")!!.toDouble()
        val prefs = ctx.getSharedPreferences("library", Context.MODE_PRIVATE)
        Log.i("NU_TEST", "D4 güncelleme: taşımadan önce veri sürümü ${VeriTasima.surum(prefs)}")

        // Uygulama açılır ve çökmez (taşıma açılışta çalışır)
        ActivityScenario.launch(MainActivity::class.java).use { s -> Thread.sleep(3000); s.onActivity { } }
        assertEquals(VeriTasima.SURUM, prefs.getInt(VeriTasima.ANAHTAR, -1))

        val lib = Library(ctx)
        val giris = lib.entries().firstOrNull { it.id == eser }
        assertNotNull("eser kayboldu: $eser (${lib.entries().map { it.id }})", giris)
        val score = lib.load(eser)
        assertTrue("eser notası okunamadı", score.lines.isNotEmpty())
        assertEquals("en iyi sonuç", skor, lib.best(eser, parti)!!, 1e-6)
        assertEquals("son parti", parti, lib.lastLine(eser))
        val p = lib.loadPrefs()
        assertEquals("tolerans ayarı", arg.getString("tolerans")?.toInt() ?: 40, p.toleranceCents)
        arg.getString("gecikme")?.let { assertEquals("gecikme ayarı", it.toInt(), p.latencyMs) }
        Log.i("NU_TEST", "D4 güncelleme: eser, en iyi sonuç (%.2f), son parti, ayarlar korundu".format(java.util.Locale.ROOT, skor))
    }
}
