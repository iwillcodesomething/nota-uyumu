package com.notauyumu.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Görev 3 A: eser formu (tekrar, dolap, D.S./D.C., Coda, Fine) ve açılmış ölçü yolu. */
class FormTest {
    @Test
    fun formsuzEserDuzAcilir() {
        assertEquals((1..5).toList(), Form().ac(5))
    }

    @Test
    fun basitTekrar() {
        // 1–2 ‖: 3–4 :‖ 5
        val f = Form(tekrarBas = setOf(3), tekrarSon = setOf(4))
        assertEquals(listOf(1, 2, 3, 4, 3, 4, 5), f.ac(5))
    }

    @Test
    fun bastanTekrarVeDolaplar() {
        // 1–2, 3: 1. dolap :‖, 4: 2. dolap
        val f = Form(tekrarSon = setOf(3), dolaplar = mapOf(3 to 1, 4 to 2))
        assertEquals(listOf(1, 2, 3, 1, 2, 4, 5), f.ac(5))
    }

    @Test
    fun kizilciklarFormu() {
        // Sayfadan okunan form (docs/GOREV-3 §A.1): 4 = 1. dolap :‖, 5 = 2. dolap; 6 segno ‖:, 13 :‖, 14 ‖:,
        // 16'dan sonra "Coda'ya git", 18 = 1. dolap :‖, 19 = 2. dolap + D.S. al Coda, 20 Coda
        val f = Form(
            tekrarBas = setOf(6, 14), tekrarSon = setOf(4, 13, 18), dolaplar = mapOf(4 to 1, 5 to 2, 18 to 1, 19 to 2),
            segno = 6, codayaGit = 16, coda = 20, dsOlcu = 19,
        )
        val beklenen = listOf(1, 2, 3, 4, 1, 2, 3) + (5..13) + (6..18) + (14..17) + listOf(19) + (6..16) + (20..26)
        assertEquals(beklenen, f.ac(26))
    }

    @Test
    fun donusteTekrarliYorum() {
        // Korolarda yaygın yorum: D.S.'den sonra tekrarlar alınır; "Coda'ya git" bölümün son geçişinde uygulanır
        val f = Form(
            tekrarBas = setOf(6, 14), tekrarSon = setOf(4, 13, 18), dolaplar = mapOf(4 to 1, 5 to 2, 18 to 1, 19 to 2),
            segno = 6, codayaGit = 16, coda = 20, dsOlcu = 19,
        )
        val beklenen = listOf(1, 2, 3, 4, 1, 2, 3) + (5..13) + (6..18) + (14..17) + listOf(19) +
            (6..13) + (6..18) + (14..16) + (20..26)
        assertEquals(beklenen, f.ac(26, donusteTekrar = true))
    }

    @Test
    fun dcAlFine() {
        // 1–4, 2'de Fine, 4'te D.C. al Fine → 1–4, 1–2
        val f = Form(fine = 2, dcOlcu = 4)
        assertEquals(listOf(1, 2, 3, 4, 1, 2), f.ac(5))
    }

    @Test
    fun okunurMetin() {
        val f = Form(tekrarBas = setOf(6), tekrarSon = setOf(4, 13), dolaplar = mapOf(4 to 1, 5 to 2), segno = 6, codayaGit = 16, coda = 20, dsOlcu = 19)
        val et = (1..26).map { "$it" }
        assertEquals("1–4 → 2 kez, dolap 1: 4, dolap 2: 5; 6–13 → 2 kez; D.S. (19) al Coda (16 → 20)", f.metin(et))
        assertEquals("Tekrar yok", Form().metin(et))
    }

    @Test
    fun notaDosyasindaFormSaklanir() {
        val f = Form(tekrarSon = setOf(2), kaynak = Form.KAYNAK_KULLANICI)
        val m = (1..3).map { Measure(it, "$it", it - 1.0, it.toDouble(), listOf(it - 1.0)) }
        val s = Score("Deneme", null, emptyList(), m, 60.0, form = f)
        val geri = com.notauyumu.core.paket.ScoreCodec.decode(com.notauyumu.core.paket.ScoreCodec.encode(s))
        assertEquals(f, geri.form)
        // Formsuz eski dosya
        assertNull(com.notauyumu.core.paket.ScoreCodec.decode(com.notauyumu.core.paket.ScoreCodec.encode(s.copy(form = null))).form)
    }

    @Test
    fun kodlayiciGidisDonus() {
        val f = Form(tekrarBas = setOf(6), tekrarSon = setOf(13), dolaplar = mapOf(4 to 1), segno = 6, coda = 20, codayaGit = 16, dsOlcu = 19, kaynak = Form.KAYNAK_KULLANICI)
        assertEquals(f, Form.fromMap(f.toMap()))
        assertNull(Form.fromMap(null))
    }
}
