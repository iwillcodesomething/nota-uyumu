package com.notauyumu.studio

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.notauyumu.core.AltPartiYolu
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.studio.arkaplan.IsKancalari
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

    /** Soprano ve tek sesli Tenor, 4 ölçü (E4 E4 G4 G4, F4 ×4); bölünme notada yok. Çekirdek `KayittanAltPartiTest` ile aynı. */
    private fun tekSesliXml(): File {
        fun nota(adim: String, oktav: Int) = "<note><pitch><step>$adim</step><octave>$oktav</octave></pitch><duration>1</duration><voice>1</voice><type>quarter</type></note>"
        val bas = "<attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>"
        fun sop(n: Int) = "<measure number=\"$n\">${if (n == 1) bas else ""}${(1..4).joinToString("") { nota(if (n % 2 == 1) "C" else "D", 5) }}</measure>"
        fun ten(n: Int) = "<measure number=\"$n\">${if (n == 1) bas else ""}" + (if (n % 2 == 1)
            (1..2).joinToString("") { nota("E", 4) } + (1..2).joinToString("") { nota("G", 4) }
        else (1..4).joinToString("") { nota("F", 4) }) + "</measure>"
        val xml = """<?xml version="1.0"?><score-partwise version="3.1"><work><work-title>Divisi kayittan</work-title></work>
            <part-list><score-part id="P1"><part-name>Soprano</part-name></score-part><score-part id="P2"><part-name>Tenor</part-name></score-part></part-list>
            <part id="P1">${(1..4).joinToString("") { sop(it) }}</part><part id="P2">${(1..4).joinToString("") { ten(it) }}</part></score-partwise>"""
        return File(app.cacheDir, "divisi-kayit.musicxml").apply { writeText(xml) }
    }

    /** Alt partinin kaydı yerine: notalardan Basic Pitch etkinliği (0,5 sn gecikme, ×1,1 yavaş; nota 0,9, başta onset). */
    private fun etkinlik(notalar: List<com.notauyumu.core.Note>): BasicPitch.Activations {
        val son = notalar.maxOf { it.endSec } * 1.1 + 1.5
        val n = generateSequence(0) { it + 1 }.first { BasicPitch.frameToTime(it) > son }
        val note = Array(n) { FloatArray(BasicPitch.N_PITCH) }; val onset = Array(n) { FloatArray(BasicPitch.N_PITCH) }
        for (x in notalar) {
            val p = x.midi - BasicPitch.MIDI_OFFSET
            val a = 0.5 + x.startSec * 1.1; val b = 0.5 + x.endSec * 1.1 - 0.05
            var ilk = true
            for (f in 0 until n) { val t = BasicPitch.frameToTime(f); if (t >= a && t < b) { note[f][p] = 0.9f; if (ilk) { onset[f][p] = 0.9f; ilk = false } } }
        }
        return BasicPitch.Activations(n, note, onset)
    }

    /**
     * EK3 X3 (c): parti ortak notalarla bölünür ("Kayıttan çıkar"), Tenor 2'nin kaydı eklenmiş (1. ve 3. ölçüde üçlü aşağı
     * söylüyor). "Kayıttan notaları çıkar" ağır işi (Basic Pitch kancayla) öneri verir; onay ekranında Vazgeç eseri
     * değiştirmez, Kabul yalnız Tenor 2'yi değiştirir ve grup "kayıttan" yolunda olur.
     */
    @Test
    fun kayittanAltPartiOneriVazgecVeKabul() {
        val alt = listOf(60, 60, 62, 62, 65, 65, 65, 65, 60, 60, 62, 62, 65, 65, 65, 65)
        try {
            val vm = AppViewModel(app)
            vm.korist.hazirlayanAyarla(true)
            vm.import(Uri.fromFile(tekSesliXml()))
            bekle("eser açılır") { vm.screen == Screen.Piece && vm.piece?.entry?.isDemo == false }
            val id = vm.piece!!.entry.id
            vm.altPartiBol("Tenor", AltPartiYolu.ORTAK)
            bekle("bölünür") { vm.piece!!.score.voices.any { it.name == "Tenor 2" } }
            val once = Library(app).load(id)
            val t1 = once.lines.first { it.name == "Tenor 1" }; val t2 = once.lines.first { it.name == "Tenor 2" }
            File(File(app.filesDir, "scores"), "$id.parti-${t2.id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }}.pcm").writeBytes(ByteArray(3200))
            val act = etkinlik(t2.notes.mapIndexed { i, n -> n.copy(midi = alt[i]) })
            IsKancalari.coz = { _, _, ilerle -> ilerle(0.5f, "çözülüyor"); FloatArray(16) to act }

            // Öneri: eser değişmez; Vazgeç
            vm.altKayittanCikar(t2.id)
            bekle("öneri") { vm.altKayitOnerisi != null }
            val o = vm.altKayitOnerisi!!
            assertEquals(t2.id, o.lineId)
            assertEquals(alt, o.oneri.yeniNotalar.map { it.midi })
            assertEquals(8, o.oneri.farkSayisi)
            assertEquals(once.lines, Library(app).load(id).lines)
            vm.altKayitVazgec()
            assertNull(vm.altKayitOnerisi)
            assertEquals(once.lines, Library(app).load(id).lines)

            // Kabul: yalnız Tenor 2
            vm.altKayittanCikar(t2.id)
            bekle("ikinci öneri") { vm.altKayitOnerisi != null }
            vm.altKayitKabul()
            bekle("kabul edilir") { Library(app).load(id).lines.first { it.id == t2.id }.notes.map { it.midi } == alt }
            val sonra = Library(app).load(id)
            assertEquals(t1.notes, sonra.lines.first { it.id == t1.id }.notes)
            assertTrue(sonra.lines.filter { it.altParti != null }.all { it.altParti!!.yol == AltPartiYolu.KAYIT })
            bekle("eser yeniden yüklenir") { vm.piece!!.yazili.lines.first { it.id == t2.id }.notes.map { it.midi } == alt }
        } finally {
            IsKancalari.coz = null
        }
    }
}
