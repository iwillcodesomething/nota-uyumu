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
        val k = OktavKarari(parti, emptyList(), { _, _ -> cagri++; null })
        k.duzelt(ornekler.map { it.copy(midi = 69.1) })
        assertEquals(0, cagri)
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
