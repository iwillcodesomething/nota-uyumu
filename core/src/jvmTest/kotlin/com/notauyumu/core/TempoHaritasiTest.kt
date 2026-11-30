package com.notauyumu.core

import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Tempo haritası doğruluğu (DoD 4, sentetik): nota bilinen bir zaman eğrisiyle (hızlanma, dalgalı rubato,
 * ritardando, fermata) çalınmış gibi sentezlenir, uygulamanın hizalaması (Basic Pitch + ScoreAligner) kayda göre
 * zamanlamayı geri çıkarır; nota başlangıçlarındaki hata ölçülür. Gerçek çalışma sesi verilince aynı ölçüm
 * gerçek kayıtla yapılmalıdır (docs/GERCEK-TEST-SONUCLARI.md).
 */
class TempoHaritasiTest {
    private val sr = BasicPitch.SAMPLE_RATE
    private fun file(rel: String) = listOf("../$rel", rel).map(::File).first { it.exists() }

    /** Örnek koralin iki kez arka arkaya çalınması (16 ölçü). */
    private fun piece(): Score {
        val s = MusicXmlParser.parse(file("app/src/main/assets/isinma-korali.musicxml").readBytes())
        val d = s.durationSec; val nM = s.measures.size
        val maxGroup = s.lines.flatMap { it.notes }.maxOf { it.chordGroup }
        return s.copy(
            measures = s.measures + s.measures.map { m -> m.copy(index = m.index + nM, label = "${m.index + nM}", startSec = m.startSec + d, endSec = m.endSec + d, beats = m.beats.map { it + d }) },
            lines = s.lines.map { l -> l.copy(notes = l.notes + l.notes.map { n -> n.copy(startSec = n.startSec + d, measureIndex = n.measureIndex + nM, chordGroup = n.chordGroup + maxGroup) }) },
        )
    }

    /** Eser zamanı → kayıt zamanı. Tempo eğrisi + 8. ölçü sonunda fermata (son nota uzar, sonra devam). */
    private class Warp(val score: Score, val fermataAt: Double, val fermataSec: Double) {
        private val dt = 0.005
        private val table: DoubleArray
        init {
            val n = (score.durationSec / dt).toInt() + 2
            table = DoubleArray(n)
            var acc = 0.0
            for (i in 1 until n) {
                val t = i * dt
                acc += dt / tempo(t)
                table[i] = acc
            }
        }
        fun tempo(t: Double): Double {
            val d = score.durationSec
            val base = if (t < d * 0.25) 1.0 else if (t < d * 0.5) 1.15 else 0.95
            val rubato = 1.0 + 0.08 * sin(2 * PI * t / 3.7)
            val rit = if (t > d * 0.8) 1.0 - 0.45 * ((t - d * 0.8) / (d * 0.2)) else 1.0
            return base * rubato * rit
        }
        operator fun invoke(t: Double): Double {
            val x = (t / dt).coerceIn(0.0, table.size - 1.001)
            val i = x.toInt(); val f = x - i
            // Fermata duraklaması eğriye gömülmez, ayrı eklenir: sıçramanın üzerinden ara değerleme yapılırsa
            // fermata akoru fazladan uzayıp sonraki akoru örter (önceki sürümdeki ölçüm hatası).
            return table[i] * (1 - f) + table[i + 1] * f + if (t > fermataAt) fermataSec else 0.0
        }
    }

    private fun render(score: Score): FloatArray {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(score, score.lines[0].id, mix, 0.0, score.durationSec)
        val r = SynthRenderer(sr, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { out += it }
        return out.toFloatArray()
    }

    @Test
    fun tempoHaritasiNotaBaslangicHatasi() {
        val model = file("app/src/main/assets/basic-pitch/nmp.onnx")
        val s = piece()
        val fermataAt = s.measures[7].endSec - 1e-3
        val w = Warp(s, fermataAt, 2.0)
        // Kayıt: notalar eğriye göre yeniden zamanlanır; fermatadaki notalar duraklama boyunca uzar
        val recorded = s.copy(lines = s.lines.map { l ->
            l.copy(notes = l.notes.map { n ->
                // Fermatadaki notalar (bitişi fermata anında) duraklama boyunca uzar: w(bitiş) duraklamayı içerir
                val a = w(n.startSec); val b = w(n.endSec)
                n.copy(startSec = a, durationSec = b - a)
            })
        }, measures = s.measures.map { m -> m.copy(startSec = w(m.startSec), endSec = w(m.endSec), beats = m.beats.map(w::invoke)) })
        val audio = render(recorded)
        val act = OrtBasicPitchModel(model.readBytes()).use { BasicPitch.run(it, audio) }
        val match = ScoreAligner.alignAnyKey(s, act) ?: error("hizalanamadı")
        val kaba = ScoreAligner.retime(ScoreAligner.transpose(s, match.semitones), match.alignment)
        // Tepe eşiği farklı işlemcilerdeki küçük model çıktısı farklarını taklit edecek biçimde oynatılır;
        // sonuç her eşikte hedefi tutmalıdır (CI'de bir kez p95 = 229 ms görülen kararsızlığın koruması).
        // Ayrıca etkinleşmelere ±%10 tohumlu gürültü eklenir (farklı işlemci/iş parçacığı sayısında model çıktısı).
        val esikler = if (System.getenv("TEMPO_INCELTME") == "0") listOf(-1f) else listOf(0.3f, 0.25f, 0.35f, 0.4f, 1.1f, 2.1f, 3.1f)
        for (esik in esikler) {
        val gurultulu = if (esik > 1f) {
            val rnd = java.util.Random(esik.toLong())
            fun g(a: Array<FloatArray>) = Array(a.size) { i -> FloatArray(a[i].size) { j -> (a[i][j] * (1f + 0.1f * (rnd.nextFloat() * 2 - 1))).coerceIn(0f, 1f) } }
            BasicPitch.Activations(act.nFrames, g(act.note), g(act.onset))
        } else act
        val retimed = if (esik < 0) kaba else ScoreAligner.refineOnsets(kaba, gurultulu, minPeak = if (esik > 1f) 0.3f else esik)
        val errs = ArrayList<Double>(); val afterFermata = ArrayList<Double>()
        val kotu = ArrayList<String>()
        for ((li, l) in retimed.lines.withIndex()) {
            val truth = recorded.lines[li].notes
            // retime notaları ölçü sırası korunarak eşleşir: aynı ölçü + aynı sıra
            val byMeasure = truth.groupBy { it.measureIndex }
            val gotBy = l.notes.groupBy { it.measureIndex }
            for ((mi, ts) in byMeasure) {
                val gs = gotBy[mi] ?: continue
                ts.zip(gs).forEach { (t, g) ->
                    val e = abs(g.startSec - t.startSec) * 1000
                    errs += e
                    if (e > 100) {
                        val k = kaba.lines[li].notes.firstOrNull { it.measureIndex == g.measureIndex && it.midi - g.midi == 0 && abs(it.startSec - g.startSec) < 1.0 }
                        kotu += "parti=$li olcu=$mi midi=${t.midi} gercek=%.3f bulunan=%.3f kaba=%.3f".format(t.startSec, g.startSec, k?.startSec ?: Double.NaN)
                    }
                    if (t.startSec > w(fermataAt) + 1.5 && t.startSec < w(fermataAt) + 6) afterFermata += e
                }
            }
        }
        errs.sort(); afterFermata.sort()
        kotu.take(12).forEach { println("TEMPO_KOTU $it") }
        val med = errs[errs.size / 2]; val p95 = errs[(errs.size * 0.95).toInt().coerceAtMost(errs.size - 1)]
        val medF = if (afterFermata.isEmpty()) Double.NaN else afterFermata[afterFermata.size / 2]
        println("TEMPO_HARITASI esik=$esik notalar=${errs.size} medyan=%.0f ms p95=%.0f ms fermata_sonrasi_medyan=%.0f ms maliyet=%.3f".format(med, p95, medF, match.alignment.cost))
        if (esik == esikler[0]) File("build/tempo-haritasi.txt").writeText("medyan=%.0f p95=%.0f fermata_sonrasi=%.0f notalar=%d\n".format(med, p95, medF, errs.size))
        // Gerileme koruması (hedef: medyan ≤ 60 ms, %95 ≤ 150 ms)
        assertTrue("eşik $esik medyan $med ms", med <= 60.0)
        assertTrue("eşik $esik p95 $p95 ms", p95 <= 150.0)
        assertTrue("fermata sonrası $medF ms", medF <= 80.0)
        }
    }
}
