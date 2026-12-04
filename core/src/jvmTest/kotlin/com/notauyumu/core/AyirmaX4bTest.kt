package com.notauyumu.core

import com.notauyumu.core.align.NmfAyirma
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * K-066 ([AyirmaX4b], TempoGercekTest bayrağı AYIRMA_X4B): sentetik iki partili karışımda ([NmfAyirma.sentezSes]) her
 * partinin ayrılmış sesinden Basic Pitch başlangıçları çıkar ve o partinin notaları kendi başlangıçlarına oturur.
 * Notadaki zamanlar partiye göre zıt yönde kaymış (Bas +0,08 sn, Soprano −0,08 sn): tek bir ortak kaydırma ikisini
 * birden düzeltemez; parti başına inceltme düzeltir.
 */
class AyirmaX4bTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private fun hat(id: String, ns: List<Triple<Int, Double, Double>>, kayma: Double) =
        VoiceLine(id, id, id, ns.mapIndexed { i, (m, b, s) -> Note(m, b + kayma, s - b, 1, chordGroup = i) })

    private val bas = listOf(Triple(48, 0.5, 1.4), Triple(43, 1.5, 2.4), Triple(45, 2.5, 3.4), Triple(41, 3.5, 4.4), Triple(43, 4.5, 5.4))
    private val sop = listOf(Triple(67, 0.5, 0.95), Triple(72, 1.0, 1.9), Triple(71, 2.0, 2.9), Triple(69, 3.0, 3.9), Triple(65, 4.0, 4.9), Triple(67, 5.0, 5.4))

    @Test
    fun partiBasinaBaslangicUretir() {
        val n = (6.0 * sr).toInt()
        val dogru = Score("t", null, listOf(hat("b", bas, 0.0), hat("s", sop, 0.0)), listOf(Measure(1, "1", 0.0, 6.0, listOf(0.0), 4.0)), 120.0, fromRecording = true)
        val xb = NmfAyirma.sentezSes(dogru.lines[0].notes, n, sr); val xs = NmfAyirma.sentezSes(dogru.lines[1].notes, n, sr)
        val karisim = FloatArray(n) { (0.05 * (xb[it] + xs[it])).toFloat() }
        val kayik = dogru.copy(lines = listOf(hat("b", bas, 0.08), hat("s", sop, -0.08)))
        val model = listOf("../app/src/main/assets/basic-pitch/nmp.onnx", "app/src/main/assets/basic-pitch/nmp.onnx").map(::File).first { it.exists() }
        val sonuc = OrtBasicPitchModel(model.readBytes()).use { m -> AyirmaX4b.incelt(karisim, sr, kayik, setOf("b", "s"), emptySet(), { x -> BasicPitch.run(m, x) }) }
        assertEquals(setOf("b", "s"), sonuc.ayrilmis.keys)
        for ((i, id) in listOf("b", "s").withIndex()) {
            val once = kayik.lines[i].notes; val sonra = sonuc.eser.lines[i].notes; val ref = dogru.lines[i].notes
            assertEquals(ref.size, sonra.size)
            val hataOnce = once.indices.map { abs(once[it].startSec - ref[it].startSec) }.average()
            val hataSonra = sonra.indices.map { abs(sonra[it].startSec - ref[it].startSec) }.average()
            println("AyirmaX4b $id: ortalama başlangıç hatası %.0f → %.0f ms".format(hataOnce * 1000, hataSonra * 1000))
            assertTrue("$id: inceltme partinin kendi başlangıçlarına oturmalı (%.3f sn)".format(hataSonra), hataSonra < 0.03)
        }
    }
}
