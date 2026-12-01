package com.notauyumu.core

import com.notauyumu.core.FormDuzenleyici.Isaret
import com.notauyumu.core.FormDuzenleyici.Sorun
import com.notauyumu.core.FormDuzenleyici.SorunTuru
import com.notauyumu.core.paket.ScoreCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Görev 3 A.3: form düzenleyici. Her işlem yeni bir form döner; kaynak "kullanici" olur. */
class FormDuzenleyiciTest {
    private val et = (1..26).map { "$it" }

    @Test
    fun tekrarIsaretiEklenirVeKaldirilir() {
        val f = FormDuzenleyici.ayarla(Form(), Isaret.TEKRAR_SON, 4, true)
        assertEquals(setOf(4), f.tekrarSon)
        assertEquals(Form.KAYNAK_KULLANICI, f.kaynak)
        assertTrue(FormDuzenleyici.var_(f, Isaret.TEKRAR_SON, 4))
        val g = FormDuzenleyici.ayarla(FormDuzenleyici.ayarla(f, Isaret.TEKRAR_BAS, 2, true), Isaret.TEKRAR_SON, 4, false)
        assertEquals(setOf(2), g.tekrarBas)
        assertEquals(emptySet(), g.tekrarSon)
    }

    @Test
    fun tekilIsaretTasinir() {
        // Segno, Coda, D.S. gibi işaretler eserde bir kez bulunur: başka ölçüye konunca eskisi kalkar
        val f = FormDuzenleyici.ayarla(Form(segno = 3), Isaret.SEGNO, 6, true)
        assertEquals(6, f.segno)
        assertEquals(null, FormDuzenleyici.ayarla(f, Isaret.SEGNO, 6, false).segno)
        // Başka ölçüdeki işareti kaldırmak var olanı silmez
        assertEquals(6, FormDuzenleyici.ayarla(f, Isaret.SEGNO, 2, false).segno)
        val g = FormDuzenleyici.ayarla(Form(), Isaret.CODA, 20, true)
        assertEquals(20, FormDuzenleyici.ayarla(g, Isaret.CODAYA_GIT, 16, true).let { it.coda })
        assertEquals(16, FormDuzenleyici.ayarla(g, Isaret.CODAYA_GIT, 16, true).codayaGit)
        assertEquals(19, FormDuzenleyici.ayarla(Form(), Isaret.DS, 19, true).dsOlcu)
        assertEquals(19, FormDuzenleyici.ayarla(Form(), Isaret.DC, 19, true).dcOlcu)
        assertEquals(2, FormDuzenleyici.ayarla(Form(), Isaret.FINE, 2, true).fine)
    }

    @Test
    fun dolapNumarasi() {
        val f = FormDuzenleyici.dolap(FormDuzenleyici.dolap(Form(tekrarSon = setOf(4)), 4, 1), 5, 2)
        assertEquals(mapOf(4 to 1, 5 to 2), f.dolaplar)
        assertEquals(Form.KAYNAK_KULLANICI, f.kaynak)
        assertEquals(mapOf(5 to 2), FormDuzenleyici.dolap(f, 4, null).dolaplar)
    }

    @Test
    fun donusteTekrarSecimiSaklanirVeAcilisaYansir() {
        val f = Form(tekrarSon = setOf(2), dsOlcu = 4, segno = 1)
        assertEquals(null, f.donusteTekrar)
        val g = FormDuzenleyici.donusteTekrar(f, true)
        assertEquals(true, g.donusteTekrar)
        assertEquals(Form.KAYNAK_KULLANICI, g.kaynak)
        assertEquals(f.ac(5, donusteTekrar = true), FormDuzenleyici.calmaSirasi(g, 5))
        assertEquals(f.ac(5, donusteTekrar = false), FormDuzenleyici.calmaSirasi(f, 5))
        // Pakette saklanır; seçim yoksa alan yazılmaz (eski paketlerle bayt bayt aynı)
        assertEquals(g, Form.fromMap(g.toMap()))
        assertFalse(f.toMap().containsKey("donusteTekrar"))
    }

    @Test
    fun gecerliFormdaSorunYok() {
        val kiz = Form(
            tekrarBas = setOf(6, 14), tekrarSon = setOf(4, 13, 18), dolaplar = mapOf(4 to 1, 5 to 2, 18 to 1, 19 to 2),
            segno = 6, codayaGit = 16, coda = 20, dsOlcu = 19,
        )
        assertEquals(emptyList(), FormDuzenleyici.denetle(kiz, 26))
        assertEquals(emptyList(), FormDuzenleyici.denetle(Form(), 26))
        assertEquals(emptyList(), FormDuzenleyici.denetle(Form(fine = 2, dcOlcu = 4), 5))
    }

    @Test
    fun sonBastanOnceOlamaz() {
        // Tekrar başı 5'te, tekrar sonu 3'te: 5'teki başın sonu yok
        assertEquals(listOf(Sorun(SorunTuru.TEKRAR_SONU_YOK, 5)), FormDuzenleyici.denetle(Form(tekrarBas = setOf(5), tekrarSon = setOf(3)), 8))
        // Art arda iki baş, arada son yok
        assertEquals(listOf(Sorun(SorunTuru.TEKRAR_SONU_YOK, 2)), FormDuzenleyici.denetle(Form(tekrarBas = setOf(2, 4), tekrarSon = setOf(6)), 8))
    }

    @Test
    fun dolapTekrarsizOlamaz() {
        assertEquals(listOf(Sorun(SorunTuru.DOLAP_TEKRARSIZ, 4)), FormDuzenleyici.denetle(Form(dolaplar = mapOf(4 to 1, 5 to 2)), 8))
        // Tekrar sonu dolabın hemen önündeyse de geçerli
        assertEquals(emptyList(), FormDuzenleyici.denetle(Form(tekrarSon = setOf(3), dolaplar = mapOf(4 to 1)), 8))
    }

    @Test
    fun dsSegnosuzOlamaz() {
        assertEquals(listOf(Sorun(SorunTuru.DS_SEGNOSUZ, 6)), FormDuzenleyici.denetle(Form(dsOlcu = 6), 8))
    }

    @Test
    fun digerTutarsizliklar() {
        assertEquals(listOf(Sorun(SorunTuru.DS_VE_DC, 7)), FormDuzenleyici.denetle(Form(segno = 1, dsOlcu = 6, dcOlcu = 7), 8))
        assertEquals(listOf(Sorun(SorunTuru.CODAYA_GIT_CODASIZ, 3)), FormDuzenleyici.denetle(Form(codayaGit = 3, dcOlcu = 6), 8))
        assertEquals(listOf(Sorun(SorunTuru.CODA_ONCE, 2)), FormDuzenleyici.denetle(Form(codayaGit = 3, coda = 2, dcOlcu = 6), 8))
        assertEquals(listOf(Sorun(SorunTuru.DONUS_YOK, 2)), FormDuzenleyici.denetle(Form(fine = 2), 8))
        assertEquals(listOf(Sorun(SorunTuru.SEGNO_SONRA, 7)), FormDuzenleyici.denetle(Form(segno = 7, dsOlcu = 6), 8))
        assertEquals(listOf(Sorun(SorunTuru.OLCU_DISI, 9)), FormDuzenleyici.denetle(Form(tekrarSon = setOf(9)), 8))
    }

    @Test
    fun calmaSirasiMetni() {
        val f = Form(tekrarSon = setOf(3), dolaplar = mapOf(3 to 1, 4 to 2))
        assertEquals("1–3, 1–2, 4–5", FormDuzenleyici.yolMetni(FormDuzenleyici.calmaSirasi(f, 5), et))
        assertEquals("7", FormDuzenleyici.yolMetni(listOf(7), et))
        assertEquals("", FormDuzenleyici.yolMetni(emptyList(), et))
        // Anakruz etiketi "0"
        assertEquals("0–2", FormDuzenleyici.yolMetni(listOf(1, 2, 3), listOf("0", "1", "2")))
    }

    @Test
    fun metinSablonlarlaKurulur() {
        val f = Form(tekrarSon = setOf(4), dolaplar = mapOf(4 to 1, 5 to 2), segno = 6, codayaGit = 16, coda = 20, dsOlcu = 19, donusteTekrar = true)
        val s = FormMetinleri(
            tekrarYok = "yok", kez = "%1\$s, %2\$s kere", dolap = "volta %1\$s = %2\$s", ds = "DS %1\$s", dc = "DC %1\$s",
            alCoda = " coda %1\$s>%2\$s", alFine = " fine %1\$s", donusteTekrarli = "tekrarlı dönüş", ayirici = " / ",
        )
        assertEquals("1–4, 2 kere, volta 1 = 4, volta 2 = 5 / DS 19 coda 16>20 / tekrarlı dönüş", f.metin(et, s))
        assertEquals("yok", Form().metin(et, s))
        // Varsayılan metin değişmedi
        assertEquals("1–4 → 2 kez, dolap 1: 4, dolap 2: 5; D.S. (19) al Coda (16 → 20)", f.copy(donusteTekrar = null).metin(et))
    }

    @Test
    fun kullanicininBosFormuPaketteKalir() {
        // Kullanıcı "tekrar yok" dediyse bu bilgi kaybolmaz; OMR'nin boş formu ise yazılmaz gibi okunur
        val m = (1..3).map { Measure(it, "$it", it - 1.0, it.toDouble(), listOf(it - 1.0)) }
        val s = Score("Deneme", null, emptyList(), m, 60.0, form = Form(kaynak = Form.KAYNAK_KULLANICI))
        assertEquals(Form(kaynak = Form.KAYNAK_KULLANICI), ScoreCodec.decode(ScoreCodec.encode(s)).form)
        assertEquals(null, ScoreCodec.decode(ScoreCodec.encode(s.copy(form = Form()))).form)
    }

    @Test
    fun calmaIcinAcilisKullanicininSeciminiKullanir() {
        val m = (1..5).map { Measure(it, "$it", it - 1.0, it.toDouble(), listOf(it - 1.0)) }
        val f = Form(tekrarSon = setOf(2), segno = 1, dsOlcu = 4, donusteTekrar = true, kaynak = Form.KAYNAK_KULLANICI)
        val s = Score("Deneme", null, emptyList(), m, 60.0, form = f)
        assertEquals(f.ac(5, true).map { "$it" }, s.formaGoreAc().measures.map { it.label })
    }
}
