package com.notauyumu.studio

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.PitchSample
import com.notauyumu.core.Scorer
import com.notauyumu.core.ScoringSettings
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.arkaplan.IsKodlari
import com.notauyumu.studio.ui.PuanYokMetni
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File

/**
 * EK3 X2: Söyle sonrası kapı notaların çoğunu kapattığında Android "hoparlör" metni yerine kapının nedenini söyler; kapı
 * işareti ağır işin ara dosyasında ("x2" → "oktav" adımı) kaybolmaz. Robolectric gerekmez.
 */
class X2PuanYokTest {
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(72, 1.0, 1.0, 1, chordGroup = 1)))
    private val olculer = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0, 1.0)))

    private fun kareler(kapi: Boolean) = (0 until 200).map { i ->
        PitchSample(i * 0.01, null, guvenilir = false, kapandi = kapi)
    }

    @Test
    fun metinGercekNedeneGore() {
        val kapili = Scorer.evaluate(parti, olculer, kareler(true), ScoringSettings())
        assertEquals(R.string.kapi_puan_yok to false, PuanYokMetni.kaynak(kapili))
        val hoparlor = Scorer.evaluate(parti, olculer, kareler(false), ScoringSettings())
        assertEquals(R.string.hoparlor_puan_yok to true, PuanYokMetni.kaynak(hoparlor))
    }

    @Test
    fun karelerDosyasiKapiIsaretiniTasir() {
        val k = listOf(PitchSample(0.0, 69.0), PitchSample(0.01, null), PitchSample(0.02, 70.0, false), PitchSample(0.03, null, false, kapandi = true))
        val f = File.createTempFile("kareler", ".bin")
        try {
            DataOutputStream(f.outputStream()).use { IsKodlari.karelerYaz(it, k) }
            assertEquals(k, IsKodlari.karelerOku(f))
        } finally { f.delete() }
    }

    @Test
    fun kapisizKarelerEskiBicimleBaytBaytAyni() {
        val k = listOf(PitchSample(0.0, 69.0), PitchSample(0.01, null), PitchSample(0.02, 70.0, false))
        val yeni = ByteArrayOutputStream().also { b -> DataOutputStream(b).use { IsKodlari.karelerYaz(it, k) } }.toByteArray()
        // X2 öncesi biçim: guvenilir writeBoolean
        val eski = ByteArrayOutputStream().also { b ->
            DataOutputStream(b).use { o ->
                o.writeInt(k.size)
                for (p in k) { o.writeDouble(p.timeSec); o.writeBoolean(p.midi != null); o.writeDouble(p.midi ?: 0.0); o.writeBoolean(p.guvenilir) }
            }
        }.toByteArray()
        assertArrayEquals(eski, yeni)
    }

    @Test
    fun webIleAyniMetin() {
        val kok = listOf(File("."), File("..")).first { File(it, "web/src/metinler.ts").isFile }
        val android = Regex("""<string name="kapi_puan_yok">(.*?)</string>""").find(File(kok, "app/src/main/res/values/strings.xml").readText())!!.groupValues[1]
        val web = Regex("""puanVerilmediKapi: '(.*?)'""").find(File(kok, "web/src/metinler.ts").readText())!!.groupValues[1]
        assertEquals(android, web)
    }
}
