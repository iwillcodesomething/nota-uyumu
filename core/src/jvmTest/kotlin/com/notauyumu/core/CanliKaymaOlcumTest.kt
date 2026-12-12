package com.notauyumu.core

import kotlin.random.Random
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * K-090 teşhis tablosu (ölçüt değil; sentetik insan korist izi, [InsanSoyleyici]): canlı göstergede (K-082 D ürün adayı)
 * doğru söyleyişte kırmızıya geçiş sayısı (dakikada) ve haksız kırmızı kare oranı; bilerek yarım ses yanlış söylenen
 * notalarda kırmızı gösterme oranı. "eski": ölçüm zamanı olduğu gibi; "kayma": [CanliKayma] ile.
 */
class CanliKaymaOlcumTest {
    private class Sonuc(var dakika: Double = 0.0, var gecis: Int = 0, var sesli: Int = 0, var kirmizi: Int = 0, var hata: Int = 0, var yakalanan: Int = 0)

    private fun gezdir(line: VoiceLine, kareler: List<PitchSample>, kaymali: Boolean, ayar: ScoringSettings): List<Pair<Double, Grade>> {
        val g = CanliGosterge(ayar)
        val k = CanliKayma(line.notes)
        return kareler.map { p ->
            val te = if (kaymali) k.ekle(p) else p.timeSec
            te to g.derece(te, p.midi, Scorer.targetsAt(line, te), 0.0)
        }
    }

    private fun olc(gecikme: Double, tempolar: List<Double>, kaymali: Boolean, tempoKayma: Double = 0.0, tohum: Int = 30): Sonuc {
        val ayar = ScoringSettings.toleransla(25.0).copy(canliAlgisal = CanliAlgisalAyar.URUN_ADAYI)
        val s = Sonuc()
        for (seed in 0 until tohum) {
            val e = InsanSoyleyici.melodi(seed, tempolar[seed % tempolar.size])
            val n = e.line.notes
            val dogru = InsanSoyleyici.soyle(e, seed, gecikme, tempoKayma = tempoKayma)
            val d = gezdir(e.line, dogru, kaymali, ayar)
            s.dakika += (dogru.last().timeSec - dogru.first().timeSec) / 60.0
            var onceki = Grade.SILENT
            for ((i, p) in dogru.withIndex()) {
                val gr = d[i].second
                if (p.midi != null && gr != Grade.SILENT) { s.sesli++; if (gr == Grade.MISS) s.kirmizi++ }
                if (gr == Grade.MISS && onceki != Grade.MISS) s.gecis++
                onceki = gr
            }
            // Hatalı eş: 4 notaya ±100 c; kırmızı gösterilen (notanın yazılı penceresinde en az bir kırmızı kare) sayılır
            val rr = Random(seed + 1000)
            val hatali = HashMap<Int, Double>()
            while (hatali.size < 4) { val k = rr.nextInt(1, n.size - 1); if (n[k].durationSec >= 0.2 && (k - 1) !in hatali && (k + 1) !in hatali && n[k - 1].midi != n[k].midi && n[k + 1].midi != n[k].midi) hatali[k] = if (rr.nextBoolean()) 100.0 else -100.0 }
            val yanlis = InsanSoyleyici.soyle(e, seed, gecikme, hatali = hatali, tempoKayma = tempoKayma)
            val y = gezdir(e.line, yanlis, kaymali, ayar)
            // Yanlış söylenen notanın kendi kareleri (perdesi yazılı + hata ±50 c, yazılı penceresinin ±0,5 sn'si) kırmızıysa
            // yakalanmış sayılır: komşu doğru notanın kırmızısı (gecikme yüzünden) yakalama sayılmaz.
            for ((k, c) in hatali) {
                s.hata++
                val nota = n[k]; val yanlisMidi = nota.midi + c / 100.0
                if (yanlis.indices.any { i -> val m = yanlis[i].midi; m != null && kotlin.math.abs(m - yanlisMidi) <= 0.5 && y[i].second == Grade.MISS &&
                        yanlis[i].timeSec >= nota.startSec - 0.5 && yanlis[i].timeSec < nota.startSec + nota.durationSec + 0.5 }) s.yakalanan++
            }
        }
        return s
    }

    @Test
    fun teshisTablosu() {
        for (tl in listOf(listOf(72.0, 84.0), listOf(108.0, 126.0, 144.0))) for (g in listOf(0.0, 0.08, 0.15, 0.25, -0.08)) for (kaymali in listOf(false, true)) {
            val s = olc(g, tl, kaymali)
            println("CANLI ${if (kaymali) "kayma" else "eski "} tempo=$tl gecikme=${(g * 1000).toInt()}ms kirmiziya_gecis=%.1f/dk haksiz_kare=%.1f%% yakalama=%.1f%%".format(
                s.gecis / s.dakika, 100.0 * s.kirmizi / s.sesli, 100.0 * s.yakalanan / s.hata))
        }
        for (kaymali in listOf(false, true)) {
            val s = olc(0.15, listOf(84.0), kaymali, tempoKayma = 0.03)
            println("CANLI ${if (kaymali) "kayma" else "eski "} tempo_kaymasi=3%% gecikme=150ms kirmiziya_gecis=%.1f/dk haksiz_kare=%.1f%% yakalama=%.1f%%".format(
                s.gecis / s.dakika, 100.0 * s.kirmizi / s.sesli, 100.0 * s.yakalanan / s.hata))
        }
    }

    /**
     * Gecikme oturumda kestirilir (sentetik izde nota başı geçişi ~0,03 sn'lik artı yanlılık getirir); bütün pasajı yarım
     * ses pes söyleyende kayma doğru söyleyiştekinden farklı uydurulmaz (eşleşme akorttan bağımsız).
     */
    @Test
    fun gecikmeKestirilir() {
        for (seed in 0 until 6) {
            val e = InsanSoyleyici.melodi(seed, 84.0)
            val bulunan = HashMap<Double, Double>()
            for (g in listOf(0.0, 0.25)) {
                val k = CanliKayma(e.line.notes)
                InsanSoyleyici.soyle(e, seed, g).forEach { k.ekle(it) }
                bulunan[g] = k.kayma
                assertTrue(k.kayma - g in -0.02..0.07, "tohum $seed gecikme $g: kayma ${k.kayma}")
            }
            val pes = InsanSoyleyici.soyle(e, seed, 0.0, hatali = e.line.notes.indices.associateWith { -100.0 })
            val k = CanliKayma(e.line.notes)
            pes.forEach { k.ekle(it) }
            assertTrue(abs(k.kayma - bulunan.getValue(0.0)) <= 0.02, "tohum $seed pes pasaj: kayma ${k.kayma}")
        }
    }
}
