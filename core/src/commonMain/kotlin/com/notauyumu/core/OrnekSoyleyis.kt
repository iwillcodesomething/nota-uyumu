package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * G7 §4.1: belge ekran görüntüleri ve testler için bilinen sapmalı sentetik söyleyiş (telifsiz Isınma Korali ya da
 * herhangi bir parti). Ses uygulamanın gerçek zincirinden geçer ([HedefliOlcer]: PitchTracker + HedefliAkis, söyleme
 * ekranıyla aynı kod), sonra [Scorer] puanlar. Böylece ekran görüntüsündeki sonuç uydurma değil, ürünün o sese verdiği
 * sonuçtur.
 *
 * Sapma planı birim sırasına göredir ([sapma]; bağlı aynı perdeli notalar tek birim, puanlamadaki gibi): bazı notalar +40 cent (sınır, sarı), bazıları +90 cent (hata, kırmızı),
 * bazıları hiç söylenmez; geri kalanı doğrudur. Web ekran görüntüsü betiği (web/tests/ekranlar.mjs) aynı planı kullanır.
 */
object OrnekSoyleyis {
    const val SR = 22050

    /** [i]. birimin (parti içinde başlangıç sırasıyla, 0 tabanlı) sapması (cent); null: söylenmez. */
    fun sapma(i: Int): Double? = when {
        i % 13 == 10 -> null
        i % 9 == 4 -> 40.0
        i % 9 == 7 -> 90.0
        else -> 0.0
    }

    /** Notaların birimleri: aralıksız ardışık aynı perdeli notalar (bağ) tek birimdir. Başlangıç sırasıyla. */
    fun birimler(line: VoiceLine): List<List<Note>> {
        val out = ArrayList<MutableList<Note>>()
        for (n in line.notes.sortedBy { it.startSec }) {
            val son = out.lastOrNull()?.last()
            if (son != null && son.midi == n.midi && n.startSec - son.endSec < 0.05) out.last() += n else out += mutableListOf(n)
        }
        return out
    }

    /** Partinin sentetik söyleyişi (eser zamanı 0'dan, [sr] örnek hızında): harmonikli ses, hafif vibrato, ünlü geçişleri. */
    fun ses(line: VoiceLine, sureSn: Double, sr: Int = SR): FloatArray {
        val out = FloatArray((sureSn * sr).toInt() + 1)
        val harmonik = floatArrayOf(1f, 0.55f, 0.38f, 0.26f, 0.16f, 0.1f, 0.06f)
        var gurultu = 12345
        for ((i, b) in birimler(line).withIndex()) {
            val c = sapma(i) ?: continue
            val n = b.first().midi
            val bas = (b.first().startSec * sr).toInt()
            // Sonraki birimden önce kısa nefes/ünsüz boşluğu
            val son = min(out.size, ((b.last().endSec - 0.02) * sr).toInt())
            if (son <= bas) continue
            val f0 = 440.0 * 2.0.pow((n + c / 100.0 - 69) / 12)
            var faz = 0.0
            for (k in bas until son) {
                val t = (k - bas).toDouble() / sr
                val kalan = (son - k).toDouble() / sr
                // Vibrato (5,5 Hz, ±15 cent) atak sonrası yavaşça girer; ortalaması hedefte kalır
                val vib = 15.0 * min(1.0, maxOf(0.0, t - 0.15) / 0.3) * sin(2 * PI * 5.5 * t)
                val f = f0 * 2.0.pow(vib / 1200)
                faz += 2 * PI * f / sr
                val zarf = min(1.0, t / 0.03) * min(1.0, kalan / 0.03)
                var x = 0.0
                for (h in harmonik.indices) x += harmonik[h] * sin(faz * (h + 1))
                gurultu = gurultu * 1103515245 + 12345
                val g = ((gurultu ushr 16) and 0x7FFF) / 32768.0 - 0.5
                out[k] += (0.18 * zarf * x / 2.5 + 0.004 * g).toFloat()
            }
        }
        return out
    }

    /** Uygulamanın gerçek ölçüm zinciri ([HedefliOlcer]) ile perde ölçümleri; [score] içindeki öbür partiler maske için. */
    fun olcumler(score: Score, line: VoiceLine, sr: Int = SR, sureSn: Double = score.durationSec): List<PitchSample> {
        val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
        return HedefliOlcer(sr, line, obur).olc(ses(line, sureSn, sr))
    }
}
