package com.notauyumu.core

import com.notauyumu.core.align.ParcaKaydi
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Görev 4 B (DoD 5), sentetik: notanın temposu kayıttan farklıyken (OMR'de tempo işareti yoksa varsayılan 90, gerçek
 * kayıt daha hızlı) ilk parti kaydı %100'de kendi hızında çalmalı ve şerit kaydı izlemeli: kayıt süresi ile uygulamanın
 * çalma süresi ±%1. Gerçek kayıtlarla aynı ölçüm: KayitHiziGercekTest (GERCEK_SES=1).
 */
class ParcaKaydiTempoTest {
    private fun file(rel: String) = listOf("../$rel", rel).map(::File).first { it.exists() }
    private val eser = MusicXmlParser.parse(file("app/src/main/assets/isinma-korali.musicxml").readBytes())
    private val sr = BasicPitch.SAMPLE_RATE

    private fun sesi(s: Score): FloatArray {
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        val r = SynthRenderer(sr, arr, mix)
        val out = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { out += it }
        return out.toFloatArray()
    }

    private fun etkinlik(x: FloatArray) = OrtBasicPitchModel(file("app/src/main/assets/basic-pitch/nmp.onnx").readBytes()).use { BasicPitch.run(it, x) }

    /** Kayıt notadan 1,6 kat hızlı (Kızılcıklar bas: nota 90, kayıt ~146). Önce kayıt ×0,62 hızda çalıyordu. */
    @Test
    fun ilkPartiKaydiKendiHizindaCalarSeritKaydiIzler() {
        val parti = eser.lines[3]
        val kayitEseri = eser.copy(lines = listOf(parti)).scaled(1.6)
        val ses = sesi(kayitEseri)
        val act = etkinlik(ses)
        // Önce: kayıt notanın temposundaki eksene geriliyordu
        val once = ParcaKaydi.esle(eser, eser, act, parti.id)!!
        val onceOran = KayitHizi.duyulanSure(ParcaKaydi.ger(ses, sr, once), sr) / KayitHizi.duyulanSure(ses, sr)
        // Sonra: eksen kaydın zamanı, kayıt olduğu gibi çalar
        val kayitSure = ses.size.toDouble() / sr
        val eksen = ParcaKaydi.eksenKur(eser, act, parti.id, kayitSure)!!
        val calinan = ParcaKaydi.zamanla(eser.formaGoreAc(), eksen.capalar)
        // Uygulama eseri ilk ölçünün başından son ölçünün sonuna çalar; kayıt dosyasının süresiyle karşılaştırılır
        val calma = calinan.measures.last().endSec - calinan.measures.first().startSec
        val notaFarki = calinan.lines.first { it.id == parti.id }.notes.zip(kayitEseri.lines[0].notes).map { (a, b) -> abs(a.startSec - b.startSec) * 1000 }.sorted()
        println("PARCA-TEMPO kayıt %.2f sn; önce oran %.3f; sonra çalma %.2f sn (oran %.4f), tempo %.1f → %.1f, nota başı farkı medyan %.0f ms, en büyük %.0f ms"
            .format(kayitSure, onceOran, calma, calma / kayitSure, eser.tempoBpm, calinan.tempoBpm, notaFarki[notaFarki.size / 2], notaFarki.last()))
        assertTrue("önce yavaştı: $onceOran", onceOran > 1.4)
        assertEquals(1.0, calma / kayitSure, 0.01)
        assertEquals(eser.tempoBpm * 1.6, calinan.tempoBpm, eser.tempoBpm * 1.6 * 0.02)
        assertTrue("medyan ${notaFarki[notaFarki.size / 2]}", notaFarki[notaFarki.size / 2] < 40)
    }

    /** Kayda göre zamanlanmış eserde eksen ana kayıttır; parti kaydı eksen kurmaz. */
    @Test
    fun kayittanEserdeEksenKurulmaz() {
        val parti = eser.lines[3]
        val act = etkinlik(sesi(eser.copy(lines = listOf(parti)).scaled(1.6)))
        assertNull(ParcaKaydi.eksenKur(eser.copy(fromRecording = true), act, parti.id, 20.0))
    }

    /**
     * Kızılcıklar: kayıt D.C./D.S. sonrası tekrarları da alıyor, notanın varsayılan yorumu almıyor. Kullanıcı seçmediyse
     * ilk parti kaydı kaydın yorumunu alır; yoksa kayıttaki tekrarlar düşer.
     */
    @Test
    fun ilkPartiKaydiDonusTekrariYorumunuKayittanAlir() {
        val formlu = eser.copy(form = Form(tekrarSon = setOf(4), dcOlcu = 8, fine = 6))
        val parti = eser.lines[3]
        val kayitSirasi = formlu.copy(lines = listOf(parti)).formaGoreAc(true)
        assertTrue(kayitSirasi.measures.size > formlu.formaGoreAc(false).measures.size)
        val ses = sesi(kayitSirasi.scaled(1.3))
        val eksen = ParcaKaydi.eksenKur(formlu, etkinlik(ses), parti.id, ses.size.toDouble() / sr)!!
        assertEquals(true, eksen.form?.donusteTekrar)
        val calinan = ParcaKaydi.zamanla(formlu.copy(form = eksen.form).formaGoreAc(), eksen.capalar)
        val oran = (calinan.measures.last().endSec - calinan.measures.first().startSec) / (ses.size.toDouble() / sr)
        println("PARCA-FORM ölçü ${calinan.measures.size}/${kayitSirasi.measures.size}, oran %.4f".format(oran))
        assertEquals(kayitSirasi.measures.map { it.label }, calinan.measures.map { it.label })
        assertEquals(1.0, oran, 0.01)
    }

    /** D.C. sonrası tekrar, tekrar başı işareti yoksa dönülen yerden alınır (eskiden önceki bölümde kalıyordu). */
    @Test
    fun dcSonrasiTekrarBastanAlinir() {
        val f = Form(tekrarSon = setOf(4), dcOlcu = 8, fine = 6)
        assertEquals(listOf(1, 2, 3, 4, 1, 2, 3, 4, 5, 6, 7, 8, 1, 2, 3, 4, 1, 2, 3, 4, 5, 6), f.ac(8, donusteTekrar = true))
        assertEquals(listOf(1, 2, 3, 4, 1, 2, 3, 4, 5, 6, 7, 8, 1, 2, 3, 4, 5, 6), f.ac(8, donusteTekrar = false))
    }
}
