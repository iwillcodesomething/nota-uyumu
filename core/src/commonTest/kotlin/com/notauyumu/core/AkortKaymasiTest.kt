package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K-082 C: akort kayması adayları ([AkortKaymasi], `ScoringSettings.akortKaymasi`); varsayılan kapalı, bit bit aynı. */
class AkortKaymasiTest {
    private fun olculer(n: Int) = (0 until n).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, (i + 1) * 2.0, (0 until 4).map { i * 2.0 + it * 0.5 }, 4.0) }

    /** Diyatonik gezinen [n] nota, her biri [sure] sn. */
    private fun notalar(n: Int, sure: Double = 0.5) = (0 until n).map { Note(listOf(48, 50, 52, 53, 55, 53, 52, 50)[it % 8], it * sure, sure, (it * sure / 2).toInt() + 1, null, it + 1) }

    /** Notaları [sapma](t, nota sırası) cent sapmayla söyler (10 ms adım); null: sessiz. */
    private fun soyle(ns: List<Note>, guvenilir: (Int) -> Boolean = { true }, sapma: (Double, Int) -> Double?) = (0 until (ns.last().endSec * 100).toInt()).map { i ->
        val t = i * 0.01; val k = ns.indexOfFirst { t >= it.startSec && t < it.endSec }
        PitchSample(t, sapma(t, k)?.let { ns[k].midi + it / 100 }, guvenilir(i))
    }

    private fun satir(ns: List<Note>) = VoiceLine("b", "Bas", "Bas", ns)

    /** Trigonometrisiz (JVM ve JS'te bit bit aynı) karışık söyleyiş: kayma, üçgen vibrato, hatalar, sessizlik, güvenilmeyen kareler. */
    private fun karisik(): Pair<List<Note>, List<PitchSample>> {
        val ns = notalar(80)
        val o = soyle(ns, guvenilir = { it % 37 != 5 && it !in 1210..1240 }) { t, k ->
            val ucgen = (((t * 5.0) % 1.0).let { if (it < 0.5) it else 1.0 - it } - 0.25) * 60.0
            when {
                k == 30 -> null
                k % 17 == 9 -> 100.0 + ucgen
                k % 23 == 11 -> -45.0
                k == 60 -> 1200.0
                else -> 10.0 + t + ucgen + (if (k % 5 == 0) 12.0 else -6.0)
            }
        }
        return ns to o
    }

    /** Raporun bit düzeyi özeti (nota puanı, merkez, değerlendirildi, genel puan, eğilim). */
    private fun ozet(r: PerformanceReport): Long {
        var h = 17L
        fun kat(x: Double?) { h = h * 31 + (x?.toRawBits() ?: 7L) }
        for (n in r.notes) { kat(n.accuracy); kat(n.medyanSapma); kat(n.meanCents); h = h * 31 + (if (n.evaluated) 1 else 0) }
        kat(r.overall); kat(r.tendencyCents); kat(r.voicedRatio); kat(r.evaluatedRatio)
        return h
    }

    @Test
    fun bayrakKapaliykenBitBitAyni() {
        // Altın değer K-082 C değişikliğinden ÖNCEKİ kodla (bbf9d82) üretildi: varsayılan ayarın sonucu bit bit korunur.
        val (ns, o) = karisik()
        val r = Scorer.evaluate(satir(ns), olculer(20), o, ScoringSettings())
        assertEquals(null, ScoringSettings().akortKaymasi)
        assertEquals(80, r.notes.size)
        assertEquals(78, r.notes.count { it.evaluated })
        assertEquals(7, r.notes.count { it.evaluated && it.accuracy < 0.5 })
        assertEquals(61, r.notes.count { it.accuracy >= 0.999 })
        assertEquals(6988352987202794064L, ozet(r), "varsayılan ayarın sonucu değişti (bit düzeyi özet)")
        assertEquals(null, r.akortKaymasi)
        // Bayrak açıkken sonuç gerçekten başka bir yoldan gelir (denetimin boş olmadığını gösterir)
        assertTrue(adaylar.any { ozet(Scorer.evaluate(satir(ns), olculer(20), o, it)) != ozet(r) })
    }

    private val c1 = ScoringSettings(akortKaymasi = AkortKaymaAyar.adla("C1-W6-H2"))
    private val c2 = ScoringSettings(akortKaymasi = AkortKaymaAyar.adla("C2-W12"))
    private val c3 = ScoringSettings(akortKaymasi = AkortKaymaAyar.adla("C3-W6"))
    private val adaylar = listOf(c1, c2, c3)

    private fun yesil(r: PerformanceReport) = r.notes.count { it.evaluated && it.accuracy >= 0.999 }
    private fun kirmizi(r: PerformanceReport) = r.notes.count { it.evaluated && it.accuracy < 0.5 }

    @Test
    fun adlaAyarlariOkur() {
        assertEquals(AkortKaymaAyar(AkortKaymaAyar.Yontem.IZLE, 12.0, 5.0, 45.0), AkortKaymaAyar.adla("C1-W12-H5"))
        assertEquals(AkortKaymaAyar(AkortKaymaAyar.Yontem.NOTA, 6.0, 2.0, 20.0), AkortKaymaAyar.adla("C3-W6", AkortKaymaAyar.ESLIKLI_EN_COK))
    }

    @Test
    fun yavasKaymayiUcAdayDaAffeder() {
        // +10 → +50 c yavaş kayma (40 sn): Karar #3 kestirimi sonlara doğru yetişemez; adaylar kaymayı izler
        val ns = notalar(80)
        val o = soyle(ns) { t, _ -> 10.0 + t }
        val once = Scorer.evaluate(satir(ns), olculer(20), o, ScoringSettings())
        assertTrue(yesil(once) < 80, "taban hepsini yeşil saymamalı: ${yesil(once)}")
        for (a in adaylar) {
            val r = Scorer.evaluate(satir(ns), olculer(20), o, a)
            assertTrue(yesil(r) >= 78, "${a.akortKaymasi}: ${yesil(r)} yeşil; ${r.notes.map { it.medyanSapma?.toInt() }}")
            assertTrue(r.akortKaymasi!!.sonCent > r.akortKaymasi!!.basCent + 15, "kayma özeti: ${r.akortKaymasi}")
        }
    }

    @Test
    fun butunParcadaYarimSesPesKirmiziKalir() {
        // Bütün parça yarım ses pes (−100 c) ya da tiz: hiçbir aday "akort kayması" sayıp affetmez
        val ns = notalar(80)
        for (k in listOf(-100.0, 100.0)) {
            val o = soyle(ns) { _, _ -> k }
            for (a in adaylar) assertEquals(80, kirmizi(Scorer.evaluate(satir(ns), olculer(20), o, a)), "${a.akortKaymasi} $k c")
        }
    }

    @Test
    fun kaymaIcindeTekNotaHatasiKirmiziKalir() {
        // +30 c kayma, bir notada ayrıca yarım ses hata: hata kırmızı, öbürleri yeşil
        val ns = notalar(80)
        val o = soyle(ns) { _, k -> 30.0 + if (k == 40) 100.0 else 0.0 }
        for (a in listOf(c2, c3)) {
            val r = Scorer.evaluate(satir(ns), olculer(20), o, a)
            assertTrue(r.notes[40].accuracy < 0.5, "${a.akortKaymasi}: hata notası ${r.notes[40].medyanSapma}")
            assertEquals(79, yesil(r), "${a.akortKaymasi}")
        }
    }

    @Test
    fun esliklideKaymaSiniriElliCentPesiYesilSaymaz() {
        // Eşlikli Söyle: en çok 20 c; eşliğe göre 50 c pes söyleyen hiçbir adayda yeşil olamaz
        val ns = notalar(80)
        val o = soyle(ns) { _, _ -> -50.0 }
        for (ad in listOf("C1-W6-H2", "C2-W12", "C3-W6")) {
            val r = Scorer.evaluate(satir(ns), olculer(20), o, ScoringSettings(akortKaymasi = AkortKaymaAyar.adla(ad, AkortKaymaAyar.ESLIKLI_EN_COK)))
            assertEquals(0, yesil(r), ad)
            assertTrue(kotlin.math.abs(r.akortKaymasi!!.enBuyukCent) <= 20.0, "$ad: ${r.akortKaymasi}")
        }
    }

    @Test
    fun anaDalIzgarasiToptanYarimSesKaymayaDegismez() {
        // C2b: karışık söyleyiş toptan −100 / +100 c kaydırılınca aday = taban (ızgara mod 100 aynı; lehte kuralı ürünü seçer)
        val c2b = ScoringSettings(akortKaymasi = AkortKaymaAyar.adla("C2-W12-D0"))
        assertEquals(false, c2b.akortKaymasi!!.dalSurekli)
        val ns = notalar(80)
        // +30 → +48 c kayma (ana dalda kalır) + tek nota hatası: kaydırılmamışta aday tabandan fazla yeşil verir
        fun soyleyis(k: Double, hata: Boolean) = soyle(ns) { t, i -> k + 30.0 + 0.45 * t + if (hata && i == 40) 100.0 else 0.0 }
        val duz = Scorer.evaluate(satir(ns), olculer(20), soyleyis(0.0, true), c2b)
        assertEquals(79, yesil(duz)); assertTrue(duz.notes[40].accuracy < 0.5)
        // −100 c: ürün kestirimi daha yakın, aday = taban. +100 c: ızgara ancak ±100 c'lik sapma bırakır, hepsi kırmızı.
        val pes = soyleyis(-100.0, false)
        val aday = Scorer.evaluate(satir(ns), olculer(20), pes, c2b)
        assertEquals(Scorer.evaluate(satir(ns), olculer(20), pes, ScoringSettings()).notes.map { it.accuracy }, aday.notes.map { it.accuracy })
        assertEquals(0, yesil(aday))
        assertEquals(80, kirmizi(Scorer.evaluate(satir(ns), olculer(20), soyleyis(100.0, false), c2b)))
        // A1 dal sürekliliği (C2) aynı ayarda değişmedi
        assertEquals(true, AkortKaymaAyar.adla("C2-W12").dalSurekli)
    }

    @Test
    fun izleyenPencereSifirdanUzakSabitKaymayaAtlamaz() {
        // C1 0'dan başlar ve ±25 c pencereyle izler: baştan sona +40 c (pencerede kare yok) kayma sayılmaz (taban gibi)
        val ns = notalar(80)
        val o = soyle(ns) { _, _ -> 40.0 }
        val r = Scorer.evaluate(satir(ns), olculer(20), o, c1)
        assertEquals(0, yesil(r))
        assertEquals(0.0, r.akortKaymasi!!.enBuyukCent)
    }
}
