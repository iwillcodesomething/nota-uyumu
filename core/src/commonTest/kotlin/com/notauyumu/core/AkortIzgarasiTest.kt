package com.notauyumu.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Görev 7 A1: hedefsiz akort ızgarası ([AkortIzgarasi], [ScoringSettings.akortIzgaraSn]); varsayılan kapalı. */
class AkortIzgarasiTest {
    private fun olculer(n: Int) = (0 until n).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }

    /** Diyatonik gezinen [n] nota, her biri 1 sn. */
    private fun notalar(n: Int) = (0 until n).map { Note(listOf(48, 50, 52, 53, 55, 53, 52, 50)[it % 8], it * 1.0, 1.0, it / 2 + 1, null, it + 1) }

    /** Notaları [sapma](t, nota) cent sapmayla söyler (10 ms adım). */
    private fun soyle(ns: List<Note>, sapma: (Double, Note) -> Double) = (0 until (ns.last().endSec * 100).toInt()).map { i ->
        val t = i * 0.01; val n = ns.first { t >= it.startSec && t < it.endSec }; PitchSample(t, n.midi + sapma(t, n) / 100)
    }

    private val izgara = ScoringSettings().copy(akortIzgaraSn = 6.0)

    @Test
    fun varsayilanKapali() {
        assertEquals(0.0, ScoringSettings().akortIzgaraSn)
    }

    @Test
    fun sabitKaymayiAffederToleransDisindaKalsaBile() {
        // Şarkıcı baştan sona +40 c tiz: Karar #3 kestirimi (±25 içi ölçüm yok) affetmez, ızgara affeder (en çok 45 c)
        val ns = notalar(24)
        val o = soyle(ns) { _, _ -> 40.0 }
        val once = Scorer.evaluate(VoiceLine("b", "Bas", "Bas", ns), olculer(12), o, ScoringSettings())
        val sonra = Scorer.evaluate(VoiceLine("b", "Bas", "Bas", ns), olculer(12), o, izgara)
        assertTrue(once.notes.all { it.accuracy < 0.999 }, "kapalıyken +40 c yeşil olmamalı")
        assertTrue(sonra.notes.all { it.accuracy >= 0.999 }, "ızgarayla +40 c akort kayması affedilmeli: ${sonra.notes.map { it.medyanSapma }}")
    }

    @Test
    fun tekNotadakiHataIzgarayiOynatmaz() {
        // +35 c kayma, ortadaki notada +100 c (yarım ses) hata: hata kırmızı kalır, öbürleri yeşil
        val ns = notalar(24)
        val hatali = ns[12]
        val o = soyle(ns) { _, n -> 35.0 + if (n == hatali) 100.0 else 0.0 }
        val r = Scorer.evaluate(VoiceLine("b", "Bas", "Bas", ns), olculer(12), o, izgara)
        assertTrue(r.notes.first { it.note == hatali }.accuracy < 0.5, "yarım ses hatası kırmızı olmalı")
        assertTrue(r.notes.filter { it.note != hatali }.all { it.accuracy >= 0.999 })
    }

    @Test
    fun yavasKaymaYarimSesSinirindaDalDegistirmez() {
        // +30 → +60 c yavaş kayma: ±50 c belirsizliğinde önceki değere en yakın dal (−40 değil); en çok 45 c
        val ns = notalar(40)
        val o = soyle(ns) { t, _ -> 30.0 + 30.0 * t / 40.0 }
        val f = AkortIzgarasi.ofset(o, 6.0, 45.0)
        assertTrue(abs(f(2.0) - 31.0) < 5, "başta ${f(2.0)}")
        assertEquals(45.0, f(38.0), 1e-9)
    }

    @Test
    fun seksenCentVeUstuIzgarayla(){
        // PUANLAMA.md: ≥ 80 c hiçbir ayarda yeşil değil; sabit sapmada ızgara bunu bozmaz
        val ns = notalar(16)
        for (sapma in listOf(80.0, 85.0, 100.0, -80.0, -120.0, 300.0)) {
            val r = Scorer.evaluate(VoiceLine("b", "Bas", "Bas", ns), olculer(8), soyle(ns) { _, _ -> sapma }, izgara)
            assertTrue(r.notes.all { it.accuracy < 0.5 }, "$sapma c yanlış sayılmadı (ızgara)")
        }
    }
}
