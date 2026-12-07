package com.notauyumu.studio

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.VeriTasima
import com.notauyumu.studio.ui.AppViewModel
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * GOREV-6 D4/D5: v2.x'in yazdığı kayıtlı veri v3 okuyucusuyla okunur ve v3 biçimine taşınır. Veri, v2.6.246'nın
 * `Library` kodunun yazdığı biçimle birebir kurulur (anahtar adları ve JSON yapısı o sürümden).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class VeriTasimaTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val prefs get() = app.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val dir get() = File(app.filesDir, "scores")

    @Before fun temizle() {
        prefs.edit().clear().commit()
        dir.deleteRecursively(); dir.mkdirs()
    }

    /** v2.6.246'nın paket açınca, sonuç kaydedince ve ayar değişince yazdıkları. */
    private fun v26Verisi() {
        val score = Library(app).load(Library.DEMO_ID).copy(title = "Deneme Eseri")
        prefs.edit().clear().commit() // Library kurulurken yazılan sürüm anahtarı da gitsin: saf v2.6 verisi
        File(dir, "nuk-deneme.json").writeText(ScoreCodec.encode(score))
        val eser = JSONObject().put("id", "nuk-deneme").put("title", "Deneme Eseri").put("composer", "Deneme · Bahar Konseri")
            .put("lines", JSONArray(score.lines.map { it.name })).put("addedAt", 1_764_000_000_000L).put("rec", false).put("pkg", true)
        prefs.edit()
            .putString("pieces", JSONArray().put(eser).toString())
            .putString("best", JSONObject().put("nuk-deneme|${score.lines[1].id}", 0.83).toString())
            .putInt("tempo", 80).putInt("tolerans4", 40).putBoolean("octave2", true).putInt("latency", 140)
            .putFloat("own", 0.8f).putFloat("others", 0.4f).putBoolean("metronome", false)
            .putString("lastLine|nuk-deneme", score.lines[1].id).putFloat("bpm|nuk-deneme", 92f)
            .putInt("tolerance", 35).putBoolean("octave", true) // Görev 4 öncesinden kalan, okunmayan anahtarlar
            .commit()
        app.getSharedPreferences("surum", Context.MODE_PRIVATE).edit().putString("gorulen", "2.6.0").commit()
    }

    @Test fun v26VerisiV3teOkunurVeTasinir() {
        v26Verisi()
        assertEquals(2, VeriTasima.surum(prefs))
        val lib = Library(app)
        // Eser, sonuç, ayarlar ve son parti korunur
        val e = lib.entries().first { it.id == "nuk-deneme" }
        assertEquals("Deneme Eseri", e.title)
        assertEquals("Deneme, Bahar Konseri", e.composer)
        val score = lib.load("nuk-deneme")
        assertEquals(0.83, lib.best("nuk-deneme", score.lines[1].id)!!, 1e-9)
        val p = lib.loadPrefs()
        assertEquals(80, p.tempoPercent); assertEquals(40, p.toleranceCents); assertTrue(p.forgiveOctave)
        assertEquals(140, p.latencyMs); assertFalse(p.metronome)
        assertEquals(score.lines[1].id, lib.lastLine("nuk-deneme"))
        assertEquals(92.0, lib.baseTempo("nuk-deneme")!!, 1e-6)
        // Biçim sürümü güncel (4); okunmayan eski anahtarlar silinir
        assertEquals(VeriTasima.SURUM, prefs.getInt(VeriTasima.ANAHTAR, -1))
        assertFalse(prefs.contains("tolerance")); assertFalse(prefs.contains("octave"))
        // Görünüm modeli de aynı veriyi görür (son parti seçili açılır)
        val vm = AppViewModel(app)
        assertTrue(vm.entries.any { it.id == "nuk-deneme" })
        assertEquals(40, vm.prefs.toleranceCents)
    }

    @Test fun tasimaTekrarlanabilir() {
        v26Verisi()
        Library(app); val ilk = prefs.all.toMap()
        Library(app)
        assertEquals(ilk, prefs.all.toMap())
        assertEquals(VeriTasima.Sonuc(4, 4, emptyList()), VeriTasima.tasi(prefs))
    }

    @Test fun yeniKurulumSurum4() {
        assertEquals(0, VeriTasima.surum(prefs))
        Library(app)
        assertEquals(4, prefs.getInt(VeriTasima.ANAHTAR, -1))
        assertEquals("{}", prefs.getString(VeriTasima.GECMIS, null))
    }

    /** Görev 7 §6.1: v3 verisi sürüm 4'e taşınır; eser, en iyi sonuç ve ayarlar korunur, geçmiş boş başlar ve yazılabilir. */
    @Test fun v3VerisiV4eTasinirGecmisBosBaslar() {
        v26Verisi()
        prefs.edit().putInt(VeriTasima.ANAHTAR, 3).commit()
        val once = prefs.all.toMap()
        assertEquals(VeriTasima.Sonuc(3, 4, emptyList()), VeriTasima.tasi(prefs))
        val sonra = prefs.all.toMap()
        for ((k, v) in once) if (k != VeriTasima.ANAHTAR) assertEquals(k, v, sonra[k])
        assertEquals("{}", sonra[VeriTasima.GECMIS])
        val lib = Library(app)
        val satir = lib.load("nuk-deneme").lines[1].id
        assertEquals(0.83, lib.best("nuk-deneme", satir)!!, 1e-9)
        assertTrue(lib.gecmis("nuk-deneme", satir).isEmpty())
        val d = com.notauyumu.core.Deneme(1_765_000_000_000L, 0.7, listOf(com.notauyumu.core.OlcuPuani(1, "1", 0.7)))
        assertEquals(listOf(d), lib.gecmiseEkle("nuk-deneme", satir, d))
        assertEquals(listOf(d), Library(app).gecmis("nuk-deneme", satir))
    }

    @Test fun okunamayanGecmisBosaltilirYedegiKalir() {
        v26Verisi()
        prefs.edit().putInt(VeriTasima.ANAHTAR, 3).putString(VeriTasima.GECMIS, "{\"a|b\":[{\"t\":").commit()
        assertEquals(listOf(VeriTasima.GECMIS), VeriTasima.tasi(prefs).onarilan)
        assertEquals("{}", prefs.getString(VeriTasima.GECMIS, null))
        assertTrue(prefs.getString("gecmis_bozuk_yedek", "")!!.startsWith("{"))
        AppViewModel(app) // açılış çökmez
    }

    @Test fun okunamayanListeAcilisiCokertmezOkunabilenEserlerKalir() {
        v26Verisi()
        val saglam = JSONArray(prefs.getString("pieces", null)).getJSONObject(0).toString()
        // Yarım yazılmış liste: ikinci kayıt kesik
        prefs.edit().putString("pieces", "[$saglam,{\"id\":\"yarim\",\"title\":\"Ya").putString("best", "{bozuk").commit()
        val s = VeriTasima.tasi(prefs)
        assertEquals(listOf("pieces", "best"), s.onarilan)
        val lib = Library(app)
        assertEquals(listOf("nuk-deneme"), lib.entries().filter { !it.isDemo }.map { it.id })
        assertTrue(prefs.getString("pieces_bozuk_yedek", "")!!.contains("yarim"))
        AppViewModel(app) // açılış çökmez
    }

    @Test fun dahaYeniSurumunVerisineDokunulmaz() {
        v26Verisi()
        prefs.edit().putInt(VeriTasima.ANAHTAR, 5).putString("pieces", "[gelecek-biçim]").commit()
        val once = prefs.all.toMap()
        assertEquals(VeriTasima.Sonuc(5, 5, emptyList()), VeriTasima.tasi(prefs))
        assertEquals(once, prefs.all.toMap())
    }
}
