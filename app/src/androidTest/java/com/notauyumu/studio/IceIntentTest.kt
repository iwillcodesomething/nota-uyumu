package com.notauyumu.studio

import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.BozukKulliyat
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.IceHata
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.studio.data.IceMesajlari
import com.notauyumu.studio.data.SorunRaporu
import com.notauyumu.studio.ui.AppViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * EK2 E1 (M-E1.1, M-E1.3, M-E1.4) gerçek cihazda: bozuk girdi külliyatının her dosyası başka bir uygulamadan gelmiş
 * gibi "Birlikte aç" (VIEW) ve "Paylaş" (SEND) Intent'iyle FileProvider adresi olarak verilir. Beklenen: etkinlik
 * ayakta kalır, çökme günlüğü yazılmaz, ileti katalogdaki Türkçe metinlerden biridir, eser klasöründe yarım veri
 * kalmaz. Yalnız CI emülatöründe koşar (yerelde koşulmaz).
 */
@RunWith(AndroidJUnit4::class)
class IceIntentTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    private fun log(msg: String) { Log.i("NU_TEST", msg); println("NU_TEST $msg") }

    private val katalog: Set<String> by lazy {
        val k = HashSet<String>()
        for (kod in IceHataKodu.entries) for (amac in Amac.entries) for (t in DosyaTuru.entries + listOf(null))
            k += IceMesajlari.metin(ctx, IceHata(kod, t), amac)
        k += ctx.getString(R.string.korist_pdf_uyari)
        k
    }

    private fun klasorOzeti(): List<String> =
        File(ctx.filesDir, "scores").walkTopDown().filter { it.isFile }.map { it.relativeTo(ctx.filesDir).path + ":" + it.length() }.sorted().toList()

    private fun intentle(eylem: String, ad: String, veri: ByteArray): String {
        val dizin = File(ctx.cacheDir, "paylas").apply { mkdirs() }
        val f = File(dizin, ad).apply { writeBytes(veri) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val intent = Intent(eylem).setClass(ctx, MainActivity::class.java).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (eylem == Intent.ACTION_VIEW) intent.setDataAndType(uri, "application/octet-stream")
        else intent.setType("application/octet-stream").putExtra(Intent.EXTRA_STREAM, uri)
        val once = klasorOzeti()
        ActivityScenario.launch<MainActivity>(intent).use { s ->
            var vm: AppViewModel? = null
            s.onActivity { vm = ViewModelProvider(it)[AppViewModel::class.java] }
            val bas = System.currentTimeMillis()
            var ileti: String? = null
            while (System.currentTimeMillis() - bas < 60_000) {
                var bitti = false
                s.onActivity { val v = vm!!; if (v.message != null && !v.busy && v.importProgress == null) { ileti = v.message; bitti = true } }
                if (bitti) break
                Thread.sleep(100)
            }
            val ayakta = s.state.isAtLeast(Lifecycle.State.CREATED)
            val cokme = SorunRaporu.bekleyenCokme(ctx)
            val yarim = klasorOzeti() != once || (File(ctx.filesDir, "ice-gecici").listFiles()?.any { it.isFile && !it.name.startsWith("gelen-") } ?: false)
            f.delete()
            return when {
                cokme != null -> "ÇÖKME: ${cokme.lineSequence().firstOrNull()}"
                !ayakta -> "KAPANDI"
                ileti == null -> "İLETİ YOK"
                ileti !in katalog -> "KATALOG DIŞI: $ileti"
                yarim -> "YARIM VERİ"
                else -> "tamam"
            }
        }
    }

    /** Adressiz, yanlış türde ekli ya da okunamayan adresli Intent etkinliği düşürmez. */
    @Test fun tuhafIntentlerEtkinligiDusurmez() {
        SorunRaporu.cokmeSoruldu(ctx)
        val intentler = listOf(
            Intent(Intent.ACTION_SEND),
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, "metin, adres değil"),
            Intent(Intent.ACTION_VIEW),
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://yok.saglayici/dosya.notauyumu")),
            Intent(Intent.ACTION_SEND_MULTIPLE),
        )
        for (i in intentler) {
            ActivityScenario.launch<MainActivity>(i.setClass(ctx, MainActivity::class.java)).use { s ->
                Thread.sleep(1500)
                assertEquals("$i", true, s.state.isAtLeast(Lifecycle.State.CREATED))
            }
            assertEquals("$i", null, SorunRaporu.bekleyenCokme(ctx))
        }
    }

    @Test fun kulliyatIntentleGelir() {
        SorunRaporu.cokmeSoruldu(ctx)
        val satirlar = ArrayList<String>()
        var kotu = 0
        for (g in BozukKulliyat.girdiler()) for (eylem in listOf(Intent.ACTION_VIEW, Intent.ACTION_SEND)) {
            val s = try { intentle(eylem, "girdi.${g.uzanti}", g.uret()) } catch (e: Throwable) { "İSTİSNA: ${e.javaClass.simpleName}: ${e.message}" }
            if (s != "tamam") kotu++
            satirlar += "| ${g.ad} | ${eylem.substringAfterLast('.')} | $s |"
        }
        log("ICE-INTENT\n| Girdi | Intent | Sonuç |\n|---|---|---|\n" + satirlar.joinToString("\n"))
        assertEquals("kötü sonuç: " + satirlar.filter { !it.endsWith("tamam |") }, 0, kotu)
    }
}
