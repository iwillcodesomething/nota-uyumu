package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Ek görev 3 §1.3: kayıt özeti (tür, partiler, ton farkı) ve kullanıcı düzeltmesi, sentetik kayıtlarla. */
class KayitAnaliziTest {
    private fun file(rel: String) = listOf("../$rel", rel).map(::File).first { it.exists() }
    private val eser = MusicXmlParser.parse(file("app/src/main/assets/isinma-korali.musicxml").readBytes())

    private fun sesi(s: Score): FloatArray {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        val r = SynthRenderer(BasicPitch.SAMPLE_RATE, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { out += it }
        return out.toFloatArray()
    }

    private fun etkinlik(x: FloatArray) = OrtBasicPitchModel(file("app/src/main/assets/basic-pitch/nmp.onnx").readBytes()).use { BasicPitch.run(it, x) }

    /** §4: %20 hızlı çalınmış parti kaydı ana eksene gerilir; yeniden eşlendiğinde ölçü başları ana eksenle çakışır. */
    @Test
    fun partiKaydiOrtakEkseneGerilir() {
        val parti = eser.lines[2]
        val hizli = eser.copy(lines = listOf(parti)).scaled(1.2)
        val ses = sesi(hizli)
        val e = com.notauyumu.core.align.ParcaKaydi.esle(eser, eser, etkinlik(ses), parti.id)!!
        val gerilmis = com.notauyumu.core.align.ParcaKaydi.ger(ses, BasicPitch.SAMPLE_RATE, e)
        val o = KayitAnalizi.analiz(eser, etkinlik(gerilmis), zorlaPartiler = listOf(parti.id))!!
        val fark = o.eser.measures.mapNotNull { m -> eser.measures.firstOrNull { it.label == m.label }?.let { kotlin.math.abs(it.startSec - m.startSec) * 1000 } }.sorted()
        println("PARCA gerilmiş kayıt ölçü başı farkı: medyan=%.0f ms en büyük=%.0f ms (${fark.size} ölçü)".format(fark[fark.size / 2], fark.last()))
        assertTrue("medyan ${fark[fark.size / 2]}", fark[fark.size / 2] < 40)
        assertTrue(kotlin.math.abs(gerilmis.size.toDouble() / BasicPitch.SAMPLE_RATE - eser.durationSec) < 1.5)
    }

    /** Görev 3 A: form biliniyorsa tekrarlı kayıt doğru ölçü yoluyla eşlenir. */
    @Test
    fun tekrarliKayitFormaGoreEslenir() {
        val form = Form(tekrarSon = setOf(4))
        val formlu = eser.copy(form = form)
        val dogruYol = form.ac(eser.measures.size).map { "$it" }
        val act = cal(formlu.formaGoreAc())
        val o = KayitAnalizi.analiz(formlu, act)!!
        val yol = o.eser.measures.map { it.label }
        println("FORMYOL doğru=$dogruYol okunan=$yol")
        assertEquals(dogruYol, yol)
    }

    private fun cal(s: Score): BasicPitch.Activations {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        val r = SynthRenderer(BasicPitch.SAMPLE_RATE, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { out += it }
        return OrtBasicPitchModel(file("app/src/main/assets/basic-pitch/nmp.onnx").readBytes()).use { BasicPitch.run(it, out.toFloatArray()) }
    }

    /** EK §2.3: soprano partisini tenorlar bir oktav aşağıda da söylüyor; kroma bunu göremez, oktavı koruyan etkinlik görür. */
    @Test
    fun oktavAralikliIkiPartiTaninir() {
        val s = eser.lines[0]
        val ikiz = s.copy(id = "tenor-ikiz", notes = s.notes.map { it.copy(midi = it.midi - 12) })
        val o = KayitAnalizi.analiz(eser, cal(eser.copy(lines = listOf(s, ikiz))))!!
        val metin = o.metin(eser.lines.associate { it.id to it.name })
        println("IKIZ çift: $metin ${o.ikizler}")
        assertEquals(listOf(s.id), o.partiler)
        assertEquals(listOf(-12), o.ikizler.map { it.kayma })
        assertTrue(metin, metin.startsWith("Bu kayıtta Soprano ve Tenor birlikte (oktav aralıklı) söylüyor."))
        // İkizin kendi partisi kendi oktavında puanlanır
        assertEquals(s.notes.map { it.midi - 12 }, o.ikizler.single().hat(o.eser)!!.notes.map { it.midi })
        // Tek başına soprano: 2. harmoniği bir oktav yukarıda görünür ama ikiz sayılmaz
        val tek = KayitAnalizi.analiz(eser, cal(eser.copy(lines = listOf(s))))!!
        println("IKIZ tek: ${tek.ikizler}")
        assertTrue(tek.ikizler.toString(), tek.ikizler.isEmpty())
    }

    @Test
    fun tekPartiVeTonFarkiBulunurDuzeltmeUygulanir() {
        val parti = eser.lines[1]
        val act = cal(ScoreAligner.transpose(eser.copy(lines = listOf(parti)), 2))
        val o = KayitAnalizi.analiz(eser, act)!!
        println("KAYIT tek parti: ${o.metin(eser.lines.associate { it.id to it.name })} uyum=${o.uyum}")
        assertEquals(KayitAnalizi.Tur.TEK_PARTI, o.tur)
        assertEquals(listOf(parti.id), o.partiler)
        assertEquals(2, o.yarimSes)
        assertTrue(o.tamami)
        val d = KayitAnalizi.analiz(eser, act, zorlaPartiler = eser.lines.map { it.id }, zorlaYarimSes = 0)!!
        assertEquals(0, d.yarimSes)
        assertEquals(eser.lines.map { it.id }, d.partiler)
    }

    @Test
    fun tuttiBulunur() {
        val o = KayitAnalizi.analiz(eser, cal(eser))!!
        println("KAYIT tutti: ${o.metin(eser.lines.associate { it.id to it.name })} uyum=${o.uyum} guc=${o.guc}")
        assertEquals(KayitAnalizi.Tur.TUTTI, o.tur)
        assertEquals(0, o.yarimSes)
    }
}
