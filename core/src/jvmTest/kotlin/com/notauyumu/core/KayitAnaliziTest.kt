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

    private fun cal(s: Score): BasicPitch.Activations {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        val r = SynthRenderer(BasicPitch.SAMPLE_RATE, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { out += it }
        return OrtBasicPitchModel(file("app/src/main/assets/basic-pitch/nmp.onnx").readBytes()).use { BasicPitch.run(it, out.toFloatArray()) }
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
