package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals

/** K-114 ([ScoringSettings.uzunAyri]): birimde ikinci uzun nota, birim saf aynı perdeli zincir değilse yeni birim başlatır. */
class UzunAyriBirimTest {
    private fun dizi(vararg n: Pair<Int, Double>): List<List<Note>> {
        var t = 0.0
        return n.mapIndexed { i, (m, d) -> listOf(Note(m, t, d, 1, chordGroup = i)).also { t += d } }
    }

    private fun boylar(g: List<List<Note>>, uzunAyri: Boolean) =
        Scorer.birimler(g, sozVar = false, zincirSinirli = true, uzunAyri = uzunAyri).map { it.size }

    @Test fun ayniPerdeliKisaNotaIkinciUzunuKatamaz() {
        // Teşhis örneği (Tenor): 67 (500 ms) 66 (125) 66 (500): eskiden 66'lar "aynı perde" kuralıyla 67'nin birimine katılıyordu
        val g = dizi(67 to 0.5, 66 to 0.125, 66 to 0.5)
        assertEquals(listOf(3), boylar(g, uzunAyri = false))
        assertEquals(listOf(2, 1), boylar(g, uzunAyri = true))
    }

    @Test fun ayniPerdeliIkiUzunArasindaFarkliKisaNotaVarsaAyrilir() {
        // Teşhis örneği (Alto): 62 (250) 63 (125) 62 (1000)
        val g = dizi(62 to 0.25, 63 to 0.125, 62 to 1.0)
        assertEquals(listOf(3), boylar(g, uzunAyri = false))
        assertEquals(listOf(2, 1), boylar(g, uzunAyri = true))
    }

    @Test fun safAyniPerdeliZincirBirlesirKalir() {
        // Bağ / legato tekrar: arada farklı perde yok, iki uzun nota tek birim
        val g = dizi(60 to 0.5, 60 to 0.25, 60 to 0.5)
        assertEquals(listOf(3), boylar(g, uzunAyri = true))
    }

    @Test fun kisaNotalarUzunNotayaKatilmayaDevamEder() {
        // Kısa notalar uzun notanın birimine katılır; sonraki uzun nota kendi birimini başlatır, ardından gelen kısa ona katılır
        val g = dizi(64 to 0.208, 60 to 0.104, 61 to 0.104, 61 to 0.208, 60 to 0.104, 60 to 0.104)
        assertEquals(listOf(6), boylar(g, uzunAyri = false))
        assertEquals(listOf(3, 3), boylar(g, uzunAyri = true))
    }
}
