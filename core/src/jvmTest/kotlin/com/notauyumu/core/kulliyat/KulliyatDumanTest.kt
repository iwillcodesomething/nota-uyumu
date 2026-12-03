package com.notauyumu.core.kulliyat

import com.notauyumu.core.Form
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.formaGoreAc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Görev 7 Ek 1 §2.2 (5): commit edilen 5 parçalık duman alt kümesi (prosedürel, telifsiz) üreticinin uygulamayla
 * tutarlılığını her CI koşusunda denetler: nota JSON'u çözülür; formun Python açılımı Kotlin Form.ac ile aynıdır;
 * ses etiketlerindeki çalınma sırası formaGoreAc ile aynıdır; üreticinin MusicXML'i uygulamanın MusicXmlParser'ıyla
 * okunduğunda aynı notalar (perde, ölçü, bağ eğrisi) çıkar.
 */
class KulliyatDumanTest {
    private val parcalar = KulliyatVeri.duman()

    @Test
    fun dumanAltKumesiBesParca() {
        assertEquals(5, parcalar.size)
    }

    @Test
    fun formAcilimiKotlinIleAyni() {
        for (p in parcalar) {
            val bilgi = KulliyatVeri.json(File(p, "bilgi.json"))
            val s = KulliyatVeri.skor(p)
            @Suppress("UNCHECKED_CAST") val f = Form.fromMap(bilgi["form"] as Map<String, Any?>?)
            val beklenen = (bilgi["acilim"] as List<*>).map { (it as Number).toInt() }
            assertEquals(p.name, beklenen, f?.ac(s.measures.size) ?: (1..s.measures.size).toList())
            assertEquals(p.name, beklenen.size, s.formaGoreAc().measures.size)
        }
    }

    @Test
    fun etiketCalinmaSirasiFormaGoreAcIleAyni() {
        for (p in parcalar) {
            val et = KulliyatVeri.json(File(p, "etiket.json"))
            val acik = KulliyatVeri.skor(p).formaGoreAc()
            val hat = acik.lines.first { it.id == et["parti"] }
            @Suppress("UNCHECKED_CAST") val notalar = et["notalar"] as List<Map<String, Any?>>
            assertEquals(p.name, hat.notes.size, notalar.size)
            for ((n, e) in hat.notes.zip(notalar)) {
                assertEquals(p.name, n.midi, (e["midi"] as Number).toInt())
                assertEquals(p.name, n.measureIndex, (e["olcu"] as Number).toInt())
                assertTrue(p.name, abs(n.startSec - (e["yazili_bas"] as Number).toDouble()) < 1e-3)
            }
        }
    }

    @Test
    fun omrKarsilastirmaOlcutleri() {
        for (p in parcalar) {
            val s = KulliyatVeri.skor(p)
            val k = KulliyatOmrTest.karsilastir(s, s)
            assertEquals(p.name, 1.0, k.benzerlik, 1e-9)
            assertTrue(p.name, k.partiDogru)
            assertEquals(p.name, k.bagToplam, k.bagAyni)
            assertTrue(p.name, KulliyatOmrTest.formAyni(s.form, s.form))
            // bir partinin notaları kaybolursa parti eşleme ve benzerlik düşer
            val eksik = s.copy(lines = s.lines.filter { !it.accompaniment }.drop(1))
            val k2 = KulliyatOmrTest.karsilastir(s, eksik)
            assertTrue(p.name, !k2.partiDogru && k2.benzerlik < 1.0)
            if (s.form != null) assertTrue(p.name, !KulliyatOmrTest.formAyni(s.form, null))
        }
    }

    @Test
    fun musicXmlUygulamaOkuyucusuylaAyniNotalar() {
        for (p in parcalar) {
            val s = KulliyatVeri.skor(p)
            val x = MusicXmlParser.parse(File(p, "parca.musicxml").readBytes(), p.name)
            val bilgi = KulliyatVeri.json(File(p, "bilgi.json"))
            // Uygulama sayısız işaretleri (rit., fermata) zamana yansıtır; zaman yalnız ilk böyle ölçüye kadar karşılaştırılır
            val isaretli = ((bilgi["yorum"] as List<*>).map { ((it as Map<*, *>)["olcu"] as Number).toInt() } +
                (bilgi["fermatalar"] as List<*>).map { (it as Number).toInt() }).minOrNull() ?: Int.MAX_VALUE
            val a = s.lines.filter { !it.accompaniment }
            val b = x.lines.filter { !it.accompaniment }
            assertEquals(p.name, a.map { it.name }, b.map { it.name })
            assertEquals(p.name, s.hasAccompaniment, x.hasAccompaniment)
            for ((la, lb) in a.zip(b)) {
                assertEquals("${p.name} ${la.name}", la.notes.map { it.midi to it.measureIndex }, lb.notes.map { it.midi to it.measureIndex })
                assertEquals("${p.name} ${la.name} bağ eğrisi", la.notes.map { it.legato }, lb.notes.map { it.legato })
                for ((na, nb) in la.notes.zip(lb.notes)) if (na.measureIndex < isaretli)
                    assertTrue("${p.name} ${la.name} t=${na.startSec}/${nb.startSec}", abs(na.startSec - nb.startSec) < 1e-3)
            }
            assertTrue(p.name, abs(s.tempoBpm - x.tempoBpm) < 0.5)
        }
    }
}
