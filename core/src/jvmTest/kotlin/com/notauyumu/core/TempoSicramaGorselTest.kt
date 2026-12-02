package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * G6 T7 hakem incelemesi (yerel; GERCEK_SES=1 ve SICRAMA_GORSEL=1): her tempo sıçramasının çevresinde (±3 ölçü) perde–zaman
 * spektrogramı (yarım ses satırları, MIDI 36–84), üstünde uygulamanın kayıt zamanındaki notaları (kayıtta söylenen partiler;
 * renkli çizgi), TempoGercekTest dökümündeki doğru başlangıçlar (beyaz kısa çizgi), ölçü sınırları (sarı) ve notada olmayan
 * bölümler (gri bant). Yalnız testdata-ozel/'e yazılır (git dışı).
 */
class TempoSicramaGorselTest {
    private val sr = BasicPitch.SAMPLE_RATE

    @Test
    fun sicramalariCiz() {
        if (System.getenv("GERCEK_SES") != "1" || System.getenv("SICRAMA_GORSEL") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val cikti = GercekSesTest.cikti(ozel)
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(cikti, "ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val dokum = File(System.getenv("TEMPO_DOKUM") ?: File(cikti, "dokum").path)
        val dizin = File(cikti, "sicrama").apply { mkdirs() }
        val yalniz = System.getenv("GERCEK_KAYIT")?.split(',')?.map { it.trim() }?.toSet()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (yalniz != null && ad !in yalniz) continue
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/${k["eser"]}.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            if (o.sicramalar.isEmpty() && System.getenv("SICRAMA_HEPSI") != "1") continue
            @Suppress("UNCHECKED_CAST")
            val dogru = File(dokum, "$ad.json").takeIf { it.exists() }?.let { (Json.parse(it.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> }
                ?.map { (it["dogru"] as Number).toDouble() to (it["midi"] as Number).toInt() } ?: emptyList()
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val m = o.eser.measures
            val duyulan = if (o.tur == KayitAnalizi.Tur.TUTTI_VURGULU) score.lines.filter { (o.uyum[it.id] ?: 0.0) >= KayitAnalizi.VAR }.map { it.id }.toSet() else o.partiler.toSet()
            val renk = listOf(Color.RED, Color.GREEN, Color.CYAN, Color.MAGENTA, Color.ORANGE, Color.PINK)
            for (s in o.sicramalar) {
                val i = (1 until m.size).firstOrNull { m[it - 1].label == s.olcuBas && m[it].label == s.olcuBit &&
                    kotlin.math.abs(tempo(m[it]) / tempo(m[it - 1]) - s.oran) < 0.02 } ?: continue
                val t0 = m[maxOf(0, i - 3)].startSec - 0.3; val t1 = m[minOf(m.size - 1, i + 2)].endSec + 0.3
                val gen = 1800; val satir = 49; val sy = 10; val yuk = satir * sy + 40
                val img = BufferedImage(gen, yuk, BufferedImage.TYPE_INT_RGB)
                val g = img.createGraphics()
                g.color = Color.BLACK; g.fillRect(0, 0, gen, yuk)
                val n = 8192; val fft = Fft(n); val re = DoubleArray(n); val im = DoubleArray(n)
                val w = DoubleArray(n) { 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / n) }
                fun px(t: Double) = ((t - t0) / (t1 - t0) * gen).toInt()
                val kolon = 3
                var c = 0
                while (c < gen) {
                    val orta = ((t0 + (t1 - t0) * c / gen) * sr).toInt()
                    val bas = orta - 1024
                    if (bas >= 0 && bas + n <= ses.size) {
                        // Zaman çözünürlüğü için 2048 örneklik pencere, frekans çözünürlüğü için 8192'ye sıfırla doldurulur
                        for (q in 0 until n) { re[q] = if (q < 2048) ses[bas + q] * (0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * q / 2048)) else 0.0; im[q] = 0.0 }
                        fft.transform(re, im)
                        for (r in 0 until satir) {
                            val midi = 36 + r
                            val f = Pitch.midiToFreq(midi.toDouble())
                            val lo = (f * Math.pow(2.0, -0.5 / 12) * n / sr).toInt(); val hi = (f * Math.pow(2.0, 0.5 / 12) * n / sr).toInt() + 1
                            var mx = 0.0
                            for (b in lo..hi) mx = maxOf(mx, sqrt(re[b] * re[b] + im[b] * im[b]))
                            val v = (ln(1 + 20 * mx) / 6).coerceIn(0.0, 1.0)
                            g.color = Color((v * 255).toInt(), (v * 255).toInt(), (v * 255).toInt())
                            g.fillRect(c, (satir - 1 - r) * sy, kolon, sy)
                        }
                    }
                    c += kolon
                }
                for (r in o.notadaYok) { g.color = Color(80, 80, 80); g.fillRect(px(r.start), satir * sy, maxOf(1, px(r.endInclusive) - px(r.start)), 8) }
                for ((li, l) in o.eser.lines.withIndex()) {
                    if (l.id !in duyulan) continue
                    g.color = renk[li % renk.size]
                    for (nt in l.notes) {
                        if (nt.endSec < t0 || nt.startSec > t1) continue
                        val y = (satir - 1 - (nt.midi - 36)) * sy + sy / 2
                        g.fillRect(px(nt.startSec), y - 1, maxOf(2, px(nt.endSec) - px(nt.startSec) - 2), 3)
                        g.drawLine(px(nt.startSec), y - 4, px(nt.startSec), y + 4)
                    }
                }
                g.color = Color.WHITE
                for ((t, midi) in dogru) if (t in t0..t1) { val y = (satir - 1 - (midi - 36)) * sy + sy / 2; g.fillRect(px(t) - 1, y - 6, 3, 12) }
                g.color = Color.YELLOW
                for (q in maxOf(0, i - 3)..minOf(m.size - 1, i + 2)) {
                    g.drawLine(px(m[q].startSec), 0, px(m[q].startSec), satir * sy)
                    g.drawString("${m[q].label} (${"%.0f".format(tempo(m[q]))})", px(m[q].startSec) + 3, satir * sy + 25)
                }
                g.drawLine(px(m[minOf(m.size - 1, i + 2)].endSec), 0, px(m[minOf(m.size - 1, i + 2)].endSec), satir * sy)
                g.drawString("%.1f–%.1f sn".format(t0, t1), 5, satir * sy + 38)
                g.dispose()
                ImageIO.write(img, "png", File(dizin, "${ad.substringBeforeLast('.')}-${s.olcuBas}-${s.olcuBit}.png"))
                println("SICRAMA-GORSEL $ad ${s.olcuBas}→${s.olcuBit} sıra $i")
            }
        }
    }

    private fun tempo(o: Measure) = o.quarters * 60 / (o.endSec - o.startSec)
}
