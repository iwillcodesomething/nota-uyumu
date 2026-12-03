package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.AltPartiYolu
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/**
 * EK3 X3 (Android, Robolectric): hazırlayan "Tenor partisini ikiye böl" der, eser alt partilerle kaydedilir ve paket
 * sürüm 2 olur; korist kayıtlı partisi bölünmüş partiye düşünce bir kez seçime yönlendirilir; alt parti kaydı varken
 * bölme kaldırılamaz. Nota testin kendisinin (telifli eser yok). Web karşılığı: web/tests/alt-parti.spec.ts.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AltPartiAndroidTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun bekle(aciklama: String, kosul: () -> Boolean) {
        repeat(400) {
            shadowOf(Looper.getMainLooper()).idle()
            if (kosul()) return
            Thread.sleep(25)
        }
        error("beklenen durum gelmedi: $aciklama")
    }

    /** Soprano ve akorlu Tenor (üst E4/G4, alt C4/D4; 2. ölçüde ortak notalar). */
    private fun musicXml(): File {
        fun nota(adim: String, oktav: Int, akor: Boolean = false) =
            "<note>${if (akor) "<chord/>" else ""}<pitch><step>$adim</step><octave>$oktav</octave></pitch><duration>1</duration><voice>1</voice><type>quarter</type></note>"
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        val sop = "<measure number=\"1\">$bas${(1..4).joinToString("") { nota("C", 5) }}</measure><measure number=\"2\">${(1..4).joinToString("") { nota("D", 5) }}</measure>"
        val ten = "<measure number=\"1\">$bas${(1..2).joinToString("") { nota("E", 4) + nota("C", 4, true) } + (1..2).joinToString("") { nota("G", 4) + nota("D", 4, true) }}</measure>" +
            "<measure number=\"2\">${(1..4).joinToString("") { nota("F", 4) }}</measure>"
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Divisi denemesi</work-title></work>
            <part-list><score-part id="P1"><part-name>Soprano</part-name></score-part><score-part id="P2"><part-name>Tenor</part-name></score-part></part-list>
            <part id="P1">$sop</part><part id="P2">$ten</part></score-partwise>"""
        return File(app.cacheDir, "divisi.musicxml").apply { writeText(xml) }
    }

    private fun eserAc(vm: AppViewModel) {
        vm.import(Uri.fromFile(musicXml()))
        bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
    }

    @Test
    fun hazirlayanBolerPaketSurum2KoristBirKezSecer() {
        val vm = AppViewModel(app)
        vm.korist.hazirlayanAyarla(true)
        vm.korist.partiKaydet("T2")
        eserAc(vm)
        val id = vm.piece!!.entry.id
        // Bölünmeden önce: tek "Tenor" (akorlu); korist T2 → Tenor, yönlendirme yok
        assertEquals(listOf("Soprano", "Tenor"), vm.piece!!.score.voices.map { it.name })
        assertNull(vm.altPartiSecimi)
        vm.altPartiBol("Tenor", null)
        bekle("bölünür") { vm.piece!!.score.voices.any { it.name == "Tenor 2" } }
        val s = Library(app).load(id)
        assertEquals(listOf("Soprano", "Tenor 1", "Tenor 2"), s.lines.map { it.name })
        assertEquals(AltPartiYolu.AKOR, s.lines[1].altParti!!.yol)
        assertEquals(listOf(64, 64, 67, 67, 65, 65, 65, 65), s.lines[1].notes.map { it.midi })
        assertEquals(listOf(60, 60, 62, 62, 65, 65, 65, 65), s.lines[2].notes.map { it.midi })
        // Açık parti bölündü: 1. alt partiye geçilir
        assertEquals("Tenor 1", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
        // Paket sürüm 2, eser alt partileriyle gider
        val paket = Library(app).exportPackage(listOf(id), "Deneme", withAudio = false)
        val icerik = PaketZip.read(paket.readBytes())
        assertEquals(2, icerik.manifest.version)
        assertEquals(listOf("Soprano", "Tenor 1", "Tenor 2"), icerik.score(icerik.manifest.pieces[0]).lines.map { it.name })

        // Korist: kayıtlı parti T2 → Tenor 2'ye eşlenir, alt partiler farklı → bir kez sorulur
        vm.korist.hazirlayanAyarla(false)
        val giris = vm.piece!!.entry
        vm.back()
        Library(app).setLastLine(id, "")
        vm.openPiece(giris)
        bekle("yeniden açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.id == id }
        assertEquals("Tenor 2", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
        assertNotNull(vm.altPartiSecimi)
        val secim = vm.altPartiSecimi!!
        assertEquals(listOf("Tenor 1", "Tenor 2"), secim.map { it.name })
        vm.altPartiSecildi(secim[0])
        assertEquals("T1", vm.korist.parti)
        assertTrue(vm.korist.altPartiOnaylandi)
        assertEquals("Tenor 1", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
        vm.back()
        Library(app).setLastLine(id, "")
        vm.openPiece(giris)
        bekle("üçüncü açılış") { vm.screen == Screen.Piece && vm.piece?.entry?.id == id }
        assertNull("bir kez sorulur", vm.altPartiSecimi)
        assertEquals("Tenor 1", vm.piece!!.score.lines.first { it.id == vm.lineId }.name)
    }

    @Test
    fun altPartiKaydiVarkenBolmeKaldirilmaz() {
        val vm = AppViewModel(app)
        vm.korist.hazirlayanAyarla(true)
        eserAc(vm)
        val id = vm.piece!!.entry.id
        vm.altPartiBol("Tenor", AltPartiYolu.ORTAK)
        bekle("bölünür") { vm.piece!!.score.voices.any { it.name == "Tenor 2" } }
        val t1 = vm.piece!!.score.voices.first { it.name == "Tenor 1" }
        assertEquals(vm.piece!!.score.voices.first { it.name == "Tenor 2" }.notes, t1.notes)
        val kayit = File(File(app.filesDir, "scores"), "$id.parti-${t1.id}.pcm").apply { writeBytes(ByteArray(3200)) }
        val grup = com.notauyumu.core.AltParti.gruplar(vm.piece!!.yazili).single()
        assertFalse(grup.farkli)
        vm.message = null
        vm.altPartiBirlestir(grup)
        bekle("ileti") { vm.message != null }
        assertEquals(app.getString(R.string.alt_parti_kayit_var), vm.message)
        assertTrue(Library(app).load(id).lines.any { it.altParti != null })
        kayit.delete()
        vm.altPartiBirlestir(grup)
        bekle("birleşir") { vm.piece!!.score.voices.any { it.name == "Tenor" } }
        assertEquals(listOf("Soprano", "Tenor"), Library(app).load(id).lines.map { it.name })
    }
}
