package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * G7 A3 incelemesi (yerel; GERCEK_SES=1 ve SICRAMA_YEREL=1): hakemin "hizalama hatası" dediği her tempo sıçraması için üç
 * panel: (1) Basic Pitch başlangıç olasılıkları (MIDI 36–84) ve uygulamanın nota başlangıçları, aday çapalar (gri), seçilen
 * çapalar (yeşil), doğru başlangıçlar (beyaz); (2) kayıt zamanı – müzik zamanı (çeyrek) düzlemi: aday ve seçilen çapalar,
 * doğru başlangıçlar, ölçü sınırları; (3) kroma benzerlik matrisi (nota × kayıt) üstünde genel DTW yolu (kırmızı) ve son
 * eşleme (yeşil). Yalnız testdata-ozel/'e yazılır (git dışı). Dökümler TempoGercekTest'in TEMPO_DOKUM çıktısından.
 */
class SicramaYerelGorselTest {
    @Test
    fun ciz() {
        if (System.getenv("GERCEK_SES") != "1" || System.getenv("SICRAMA_YEREL") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val cikti = GercekSesTest.cikti(ozel)
        GercekSesTest.ortamAyarlari()
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(cikti, "ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val hakem = (Json.parse(File(ozel, "hakem/tempo-sicrama.json").readText()) as Map<String, Any?>)["kayitlar"] as Map<String, Map<String, Map<String, Any?>>>
        val dokum = File(System.getenv("TEMPO_DOKUM") ?: File(cikti, "dokum").path)
        val dizin = File(cikti, "a3").apply { mkdirs() }
        val hepsi = System.getenv("SICRAMA_HEPSI") == "1"
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/${k["eser"]}.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val es = KayitAnalizi.eslesme(score, act) ?: continue
            var cand: List<Pair<Double, Double>> = emptyList(); var anchors: List<Pair<Double, Double>> = emptyList()
            ScoreAligner.capaDinleyici = { c, a -> cand = c; anchors = a }
            ScoreAligner.yerelDinleyici = { s, oran, kabul, oyn -> println("A3-YEREL $ad $s bölge=%.1f çeyrek kabul=$kabul oynayan: $oyn".format(oran)) }
            val o = try { KayitAnalizi.analiz(score, act, es = es) } finally { ScoreAligner.capaDinleyici = null; ScoreAligner.yerelDinleyici = null } ?: continue
            val hedef = o.sicramalar.filter { s -> hepsi || (hakem[ad]?.get("${s.olcuBas}→${s.olcuBit}")?.get("sinif") ?: "hizalama") == "hizalama" }
            if (hedef.isEmpty()) continue
            val acik = score.formaGoreAc(es.donusteTekrar)
            val tr = ScoreAligner.transpose(acik, es.match.semitones)
            val ret = ScoreAligner.retime(tr, es.match.alignment)
            val q0 = DoubleArray(ret.measures.size + 1)
            for (i in ret.measures.indices) q0[i + 1] = q0[i] + ret.measures[i].quarters
            fun qOf(t: Double): Double {
                val ms = ret.measures
                val i = ms.indexOfLast { it.startSec <= t + 1e-9 }.coerceAtLeast(0)
                val m = ms[i]
                return q0[i] + (t - m.startSec) / (m.endSec - m.startSec).coerceAtLeast(1e-6) * m.quarters
            }
            @Suppress("UNCHECKED_CAST")
            val dogru = File(dokum, "$ad.json").takeIf { it.exists() }?.let { (Json.parse(it.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> }
                ?.map { Triple((it["q"] as Number).toDouble(), (it["dogru"] as Number).toDouble(), (it["midi"] as Number).toInt()) } ?: emptyList()
            val capaPartileri = es.altKume.toSet()
            val sc = ScoreAligner.scoreChroma(tr); val rc = ScoreAligner.recordingChroma(act)
            val al = es.match.alignment
            val m = o.eser.measures
            for (s in hedef) {
                val i = (1 until m.size).firstOrNull { m[it - 1].label == s.olcuBas && m[it].label == s.olcuBit && abs(tempo(m[it]) / tempo(m[it - 1]) - s.oran) < 0.02 } ?: continue
                val t0 = m[maxOf(0, i - 3)].startSec - 0.3; val t1 = m[minOf(m.size - 1, i + 2)].endSec + 0.3
                val gen = 1600; val satir = 49; val sy = 8
                val h1 = satir * sy; val h2 = 320; val h3 = 320
                val img = BufferedImage(gen, h1 + h2 + h3 + 60, BufferedImage.TYPE_INT_RGB)
                val g = img.createGraphics()
                g.color = Color.BLACK; g.fillRect(0, 0, img.width, img.height)
                fun px(t: Double) = ((t - t0) / (t1 - t0) * gen).toInt()
                // (1) başlangıç olasılıkları
                for (f in 0 until act.nFrames) {
                    val t = BasicPitch.frameToTime(f); if (t < t0 || t > t1) continue
                    for (r in 0 until satir) {
                        val p = 36 + r - BasicPitch.MIDI_OFFSET
                        if (p !in 0 until BasicPitch.N_PITCH) continue
                        val v = act.onset[f][p].coerceIn(0f, 1f); val w = (act.note[f][p].coerceIn(0f, 1f) * 90).toInt()
                        g.color = Color((v * 255).toInt(), w, (v * 120).toInt())
                        g.fillRect(px(t), (satir - 1 - r) * sy, 2, sy)
                    }
                }
                for (l in o.eser.lines) {
                    if (l.id !in capaPartileri) continue
                    g.color = Color.CYAN
                    for (nt in l.notes) {
                        if (nt.endSec < t0 || nt.startSec > t1) continue
                        val y = (satir - 1 - (nt.midi - 36)) * sy + sy / 2
                        g.drawLine(px(nt.startSec), y, px(nt.endSec) - 2, y); g.drawLine(px(nt.startSec), y - 3, px(nt.startSec), y + 3)
                    }
                }
                g.color = Color.WHITE
                for ((_, t, midi) in dogru) if (t in t0..t1) { val y = (satir - 1 - (midi - 36)) * sy + sy / 2; g.fillRect(px(t) - 1, y - 5, 3, 10) }
                g.color = Color.GRAY; for ((_, r) in cand) if (r in t0..t1) g.drawLine(px(r), h1 - 14, px(r), h1 - 8)
                g.color = Color.GREEN; for ((_, r) in anchors) if (r in t0..t1) g.drawLine(px(r), h1 - 8, px(r), h1)
                g.color = Color.YELLOW
                for (q in maxOf(0, i - 3)..minOf(m.size - 1, i + 2)) {
                    g.drawLine(px(m[q].startSec), 0, px(m[q].startSec), h1)
                    g.drawString("${m[q].label} (${"%.0f".format(tempo(m[q]))})", px(m[q].startSec) + 3, 12)
                }
                // (2) kayıt zamanı – müzik zamanı
                val qa = q0[maxOf(0, i - 3)] - 0.5
                val qb = q0[minOf(ret.measures.size, i + 3)] + 0.5
                fun py(q: Double) = h1 + h2 - ((q - qa) / (qb - qa) * h2).toInt()
                g.color = Color(60, 60, 0)
                for (q in maxOf(0, i - 3)..minOf(ret.measures.size, i + 3)) g.drawLine(0, py(q0[q]), gen, py(q0[q]))
                g.color = Color.GRAY; for ((st, r) in cand) if (r in t0..t1) g.fillOval(px(r) - 2, py(qOf(st)) - 2, 5, 5)
                g.color = Color.GREEN
                var onceki: Pair<Int, Int>? = null
                for ((st, r) in anchors) { if (r !in t0 - 3..t1 + 3) continue; val p = px(r) to py(qOf(st)); onceki?.let { g.drawLine(it.first, it.second, p.first, p.second) }; g.fillOval(p.first - 3, p.second - 3, 7, 7); onceki = p }
                g.color = Color.WHITE; for ((q, t, _) in dogru) if (t in t0..t1) g.drawRect(px(t) - 3, py(q) - 3, 6, 6)
                // (3) kroma benzerliği: x kayıt zamanı, y nota zamanı (genel hizalamanın bu kayıt aralığına düşen kısmı)
                val sA = al.scoreSec.indices.filter { al.recSec[it] in t0..t1 }.minOfOrNull { al.scoreSec[it] } ?: 0.0
                val sB = al.scoreSec.indices.filter { al.recSec[it] in t0..t1 }.maxOfOrNull { al.scoreSec[it] } ?: 1.0
                val y3 = h1 + h2 + 10
                fun py3(s: Double) = y3 + h3 - ((s - sA) / (sB - sA).coerceAtLeast(0.1) * h3).toInt()
                for (x in 0 until gen step 2) {
                    val rt = t0 + (t1 - t0) * x / gen
                    val ri = (rt / ScoreAligner.STEP).toInt(); if (ri !in rc.indices) continue
                    val rv = rc[ri]; val rn = sqrt(rv.sumOf { it * it })
                    for (yy in 0 until h3 step 2) {
                        val st = sA + (sB - sA) * (h3 - yy) / h3
                        val si = (st / ScoreAligner.STEP).toInt(); if (si !in sc.indices) continue
                        val d = if (rn < 1e-9) 0.0 else (0 until 12).sumOf { sc[si][it] * rv[it] } / rn
                        val v = (d * 255).toInt().coerceIn(0, 255)
                        g.color = Color(v, v, v); g.fillRect(x, y3 + yy, 2, 2)
                    }
                }
                g.color = Color.RED
                for (j in 1 until al.scoreSec.size) if (al.recSec[j] in t0..t1) g.drawLine(px(al.recSec[j - 1]), py3(al.scoreSec[j - 1]), px(al.recSec[j]), py3(al.scoreSec[j]))
                // Son eşleme: tr notaları (nota zamanı) → o.eser notaları (kayıt zamanı)
                g.color = Color.GREEN
                for ((li, l) in tr.lines.withIndex()) {
                    if (l.id !in capaPartileri) continue
                    val son = o.eser.lines.getOrNull(li)?.notes ?: continue
                    val bas = l.notes.filter { it.startSec >= (score.measures.firstOrNull()?.startSec ?: 0.0) }
                    if (bas.size != son.size) continue
                    for ((a, b) in bas.zip(son)) if (b.startSec in t0..t1) g.fillOval(px(b.startSec) - 2, py3(a.startSec) - 2, 5, 5)
                }
                g.color = Color.YELLOW
                g.drawString("$ad ${s.olcuBas}→${s.olcuBit} ×%.2f; panel 2: kayıt–çeyrek; panel 3: kroma (kırmızı DTW, yeşil son)".format(s.oran), 5, h1 + h2 + h3 + 40)
                g.dispose()
                ImageIO.write(img, "png", File(dizin, "${ad.substringBeforeLast('.')}-${s.olcuBas}-${s.olcuBit}.png"))
                // Sayısal döküm: bölgedeki aday ve seçilen çapalar (çeyrek, kayıt zamanı)
                println("A3 $ad ${s.olcuBas}→${s.olcuBit}: adaylar " + cand.filter { it.second in t0..t1 }.joinToString(" ") { "%.2f@%.2f".format(qOf(it.first), it.second) })
                println("A3 $ad ${s.olcuBas}→${s.olcuBit}: çapalar " + anchors.filter { it.second in t0..t1 }.joinToString(" ") { "%.2f@%.2f".format(qOf(it.first), it.second) })
                println("A3 $ad ${s.olcuBas}→${s.olcuBit}: doğru " + dogru.filter { it.second in t0..t1 }.joinToString(" ") { "%.2f@%.2f".format(it.first, it.second) })
                println("A3 $ad ${s.olcuBas}→${s.olcuBit}: ölçüler " + (maxOf(0, i - 3)..minOf(m.size - 1, i + 2)).joinToString(" ") { "${m[it].label}:q%.1f@%.2f".format(q0.getOrElse(it) { 0.0 }, m[it].startSec) })
            }
        }
    }

    private fun tempo(o: Measure) = o.quarters * 60 / (o.endSec - o.startSec)
}
