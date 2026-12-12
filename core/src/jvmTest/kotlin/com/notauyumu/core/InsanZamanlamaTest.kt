package com.notauyumu.core

import kotlin.random.Random
import kotlin.test.Test

/** K-089 teşhis tablosu (ölçüt değil): insan korist kare izinde haksız kırmızı ve hata yakalama, gecikmeye göre. */
class InsanZamanlamaTest {
    private class Sonuc(var nota: Int = 0, var kirmizi: Int = 0, var gri: Int = 0, var hata: Int = 0, var yakalanan: Int = 0)

    private fun olc(ayar: ScoringSettings, gecikme: Double, tempolar: List<Double>, tohum: Int = 40, jitter: Double = 0.035, vibrato: Double = 55.0, tempoKayma: Double = 0.0): Sonuc {
        val s = Sonuc()
        for (seed in 0 until tohum) {
            val tempo = tempolar[seed % tempolar.size]
            val e = InsanSoyleyici.melodi(seed, tempo)
            val n = e.line.notes
            // Doğru söyleyiş
            val dogru = Scorer.evaluate(e.line, e.measures, InsanSoyleyici.soyle(e, seed, gecikme, jitter, vibratoCent = vibrato, tempoKayma = tempoKayma), ayar)
            for (r in dogru.notes) { s.nota++; if (!r.evaluated) s.gri++ else if (r.accuracy < 0.5) s.kirmizi++ }
            // Hatalı eş: rastgele 4 notaya ±100 c (yarım ses), komşusu hatasız
            val rr = Random(seed + 1000)
            val hatali = HashMap<Int, Double>()
            while (hatali.size < 4) { val k = rr.nextInt(1, n.size - 1); if (n[k].durationSec >= 0.2 && (k - 1) !in hatali && (k + 1) !in hatali && n[k - 1].midi != n[k].midi && n[k + 1].midi != n[k].midi) hatali[k] = if (rr.nextBoolean()) 100.0 else -100.0 }
            val yanlis = Scorer.evaluate(e.line, e.measures, InsanSoyleyici.soyle(e, seed, gecikme, jitter, hatali = hatali, vibratoCent = vibrato, tempoKayma = tempoKayma), ayar)
            for ((k, _) in hatali) { s.hata++; val r = yanlis.notes.first { it.note == n[k] }; if (r.evaluated && r.accuracy < 0.5) s.yakalanan++ }
        }
        return s
    }

    @Test
    fun teshisTablosu() {
        for ((ad, ayar) in listOf("eski" to ScoringSettings.toleransla(25.0).copy(zamanKaymasi = null, zincirSinirli = false),
            "kayma" to ScoringSettings.toleransla(25.0).copy(zincirSinirli = false), "yeni" to ScoringSettings.toleransla(25.0)))
        for (tl in listOf(listOf(72.0, 84.0), listOf(108.0, 126.0, 144.0))) for (g in listOf(0.0, 0.08, 0.15, 0.25, -0.08)) {
            val s = olc(ayar, g, tl)
            println("TESHIS $ad tempo=$tl gecikme=${(g * 1000).toInt()}ms haksiz=%.1f%% gri=%.1f%% yakalama=%.1f%% (n=${s.nota})".format(
                100.0 * s.kirmizi / s.nota, 100.0 * s.gri / s.nota, 100.0 * s.yakalanan / s.hata))
        }
    }

    @Test
    fun zorTeshis() {
        for ((ad, ayar) in listOf("eski" to ScoringSettings.toleransla(25.0).copy(zamanKaymasi = null, zincirSinirli = false), "yeni" to ScoringSettings.toleransla(25.0)))
        for (tl in listOf(listOf(72.0, 84.0), listOf(108.0, 126.0, 144.0))) for ((sen, p) in listOf(
            "jitter60+vib80" to Triple(0.06, 80.0, 0.0), "tempo_yavas3" to Triple(0.035, 55.0, 0.03), "tempo_hizli3_gec150" to Triple(0.035, 55.0, -0.03))) {
            val g = if (sen.contains("gec150")) 0.15 else 0.0
            val s = olc(ayar, g, tl, jitter = p.first, vibrato = p.second, tempoKayma = p.third)
            println("ZOR $ad tempo=$tl $sen haksiz=%.1f%% gri=%.1f%% yakalama=%.1f%% (n=${s.nota})".format(
                100.0 * s.kirmizi / s.nota, 100.0 * s.gri / s.nota, 100.0 * s.yakalanan / s.hata))
        }
    }
}
