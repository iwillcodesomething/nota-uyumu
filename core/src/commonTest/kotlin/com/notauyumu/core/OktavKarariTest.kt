package com.notauyumu.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Görev 6 T1/T2: oktav kararı (Basic Pitch kanıtı) ve eser zamanlı ses saklama. */
class OktavKarariTest {
    private val nota = Note(69, 1.0, 1.0, 1, chordGroup = 0)
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(nota))

    /** 1,0–2,0 sn arası her 10 ms bir ölçüm; ilk yarısı hedefte, ikinci yarısı bir oktav altta (YIN alt harmoniğe kaydı). */
    private val ornekler = (0 until 100).map { i -> PitchSample(1.0 + i * 0.01, if (i < 50) 69.2 else 57.1) }

    /** Basic Pitch kanıtı: [guclu] perdede 0,6, öbürlerinde 0,05. */
    private fun kanit(guclu: Int) = { t0: Double, t1: Double ->
        val n = ((t1 - t0) / 0.0116).toInt()
        OktavKarari.NotaKaniti(DoubleArray(n) { t0 + it * 0.0116 }, Array(n) { FloatArray(88) { p -> if (p + 21 == guclu) 0.6f else 0.05f } })
    }

    @Test fun basicPitchHedefiGorurseOktavKaymasiDuzeltilir() {
        val k = OktavKarari(parti, emptyList(), kanit(69))
        val d = k.duzelt(ornekler)
        assertEquals(1, k.duzeltilen)
        assertTrue(d.filter { it.timeSec >= 1.12 && it.timeSec < 1.96 }.all { abs(it.midi!! - 69) < 0.5 })
    }

    @Test fun ikisiDeAltOktavdaysaOktavHatasiKalir() {
        val k = OktavKarari(parti, emptyList(), kanit(57))
        val d = k.duzelt(ornekler)
        assertEquals(0, k.duzeltilen)
        assertEquals(ornekler, d)
    }

    @Test fun oburPartiHedefPerdedeyseKanitSayilmaz() {
        // Alto aynı anda La4 söylüyor: hedef perdenin kanıtı maskelenir, düzeltme yapılmaz
        val alto = Note(69, 0.5, 2.0, 1, chordGroup = 0)
        val k = OktavKarari(parti, listOf(alto), kanit(69))
        k.duzelt(ornekler)
        assertEquals(0, k.duzeltilen)
    }

    @Test fun suphesizNotadaBasicPitchCagrilmaz() {
        var cagri = 0
        // Hedefli adımın kuralı: kör adım (K-069 ürün varsayılanı, her notada sorar) burada kapalı tutulur
        val k = OktavKarari(parti, emptyList(), { _, _ -> cagri++; null }, korOktav = false)
        k.duzelt(ornekler.map { it.copy(midi = 69.1) })
        assertEquals(0, cagri)
    }

    // Görev 7 A2 tur 2: kör oktav kararı. Bas Si♭2 (46) bir oktav yukarıda (58) söylenmiş; ölçer karelerin %60'ını alt
    // harmonikte (hedef perdede), %40'ını gerçek perdede ölçmüş (Kızılcık Bas ölçü 17'deki kaçan oktav hatası gibi).
    private val bas = Note(46, 1.0, 1.0, 1, chordGroup = 0)
    private val basParti = VoiceLine("b", "Bas", "Bas", listOf(bas))
    private val bolunmus = (0 until 100).map { i -> PitchSample(1.0 + i * 0.01, if (i % 5 < 3) 46.2 else 58.1) }
    private fun pencere(d: List<PitchSample>) = d.filter { it.timeSec >= 1.12 && it.timeSec < 1.96 }

    @Test fun korOktavKapaliykenEskiDavranis() {
        val k = OktavKarari(basParti, emptyList(), kanit(58), korOktav = false)
        assertEquals(bolunmus, k.duzelt(bolunmus))
        assertEquals(0, k.korBakilan)
    }

    @Test fun korOktavBolunmusOlcumuBasicPitchinOktavinaTasir() {
        val k = OktavKarari(basParti, emptyList(), kanit(58), korOktav = true)
        val d = k.duzelt(bolunmus)
        assertEquals(1, k.korDuzeltilen)
        assertTrue(pencere(d).all { abs(it.midi!! - 58) < 0.5 }, "bütün kareler gerçek oktavda olmalı")
        // Puanlama artık oktav hatası görür (önceden ortanca hedefteydi: doğru)
        val once = Scorer.evaluate(basParti, emptyList(), bolunmus, ScoringSettings()).notes.single()
        val sonra = Scorer.evaluate(basParti, emptyList(), d, ScoringSettings()).notes.single()
        assertTrue(once.accuracy >= 0.5)
        assertEquals(NedenKodu.HATA_OKTAV, sonra.neden)
    }

    @Test fun korOktavYaziliPerdeyeBakmaz() {
        // Aynı ölçüm ve aynı Basic Pitch kanıtı; yazılı perde 46 ya da 58 olsun, kör adımın çıktısı aynı
        val yazili58 = VoiceLine("b", "Bas", "Bas", listOf(bas.copy(midi = 58)))
        val a = OktavKarari(basParti, emptyList(), kanit(58), korOktav = true).korDuzelt(bolunmus)
        val b = OktavKarari(yazili58, emptyList(), kanit(58), korOktav = true).korDuzelt(bolunmus)
        assertEquals(a, b)
    }

    @Test fun basicPitchOrtancaKumesiniDogrularsaHicbirSeyDegismez() {
        // Doğru söylenmiş nota: ölçerin oktav sıçramaları var ama Basic Pitch ortanca kümesini (46) görüyor
        val k = OktavKarari(basParti, emptyList(), kanit(46), korOktav = true)
        assertEquals(bolunmus, k.korDuzelt(bolunmus))
        assertEquals(1, k.korBakilan)
        assertEquals(0, k.korDuzeltilen)
    }

    @Test fun tekOktavdaOlcumdeYalnizKareSiniriSifirsaSorulur() {
        // Ölçer bütün kareleri alt harmonikte (46) ölçmüş; bölünme yok. Kare eşiği 2 (KOR_EN_AZ_KARE) Basic Pitch'e sormaz,
        // korEnAzKare = 0 (K-069'dan beri ürün varsayılanı) sorar ve gerçek oktava taşır.
        val tek = (0 until 100).map { i -> PitchSample(1.0 + i * 0.01, 46.3) }
        val varsayilan = OktavKarari(basParti, emptyList(), kanit(58), korOktav = true, korEnAzKare = OktavKarari.KOR_EN_AZ_KARE)
        assertEquals(tek, varsayilan.korDuzelt(tek))
        assertEquals(0, varsayilan.korBakilan)
        val her = OktavKarari(basParti, emptyList(), kanit(58), korOktav = true, korEnAzKare = 0)
        assertTrue(pencere(her.korDuzelt(tek)).all { abs(it.midi!! - 58.3) < 0.01 })
        // Basic Pitch kararsızsa (iki perde de zayıf) değişmez
        val zayif = OktavKarari(basParti, emptyList(), { t0, t1 -> kanit(58)(t0, t1).let { kk -> OktavKarari.NotaKaniti(kk.zaman, Array(kk.olasilik.size) { FloatArray(88) { 0.05f } }) } },
            korOktav = true, korEnAzKare = 0)
        assertEquals(tek, zayif.korDuzelt(tek))
    }

    @Test fun urunVarsayilaniKorOktavKareSifir() {
        // K-069: kurucunun varsayılanı #65'te ölçülen yapılandırma (kör adım açık, kare eşiği 0)
        val k = OktavKarari(basParti, emptyList(), kanit(58))
        assertTrue(k.korOktav)
        assertEquals(0, k.korEnAzKare)
        val tek = (0 until 100).map { i -> PitchSample(1.0 + i * 0.01, 46.3) }
        assertEquals(OktavKarari(basParti, emptyList(), kanit(58), korOktav = true, korEnAzKare = 0).duzelt(tek), k.duzelt(tek))
        assertEquals(1, k.korDuzeltilen)
    }

    @Test fun zamanliSesYavasCalmadaEserZamaniniIzler() {
        val sr = 1000
        val zs = ZamanliSes(sr)
        // %50 hızda çalma: 100 örnek (0,1 sn ses) eser zamanında 0,05 sn ilerler
        for (b in 0 until 20) zs.ekle(FloatArray(100) { 0.1f }, 10.0 + (b + 1) * 0.05 - 0.05 / 100)
        assertEquals(2000, zs.uzunluk)
        val (x, a) = zs.dilim(10.2, 10.4)!!
        assertTrue(abs(a - 400) <= 2, "başlangıç sırası $a")
        assertTrue(abs(x.size - 400) <= 3, "uzunluk ${x.size}")
        assertTrue(abs(zs.zaman(1000.0) - 10.5) < 0.01)
    }
}
