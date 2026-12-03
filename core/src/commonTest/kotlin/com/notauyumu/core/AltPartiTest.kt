package com.notauyumu.core

import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.ScoreCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * EK3 X3: alt partiler (bölme yolları, birleşik görünüm, korist yönlendirmesi, nota.json sürüm 2 ve eski paketlerin
 * taşınması). commonTest: JVM (Android) ve JS (web) aynı sonucu verir.
 */
class AltPartiTest {
    private fun n(midi: Int, bas: Double, sure: Double, grup: Int = (bas * 10).toInt()) = Note(midi, bas, sure, 1 + (bas / 4).toInt(), chordGroup = grup)
    private val olculer = (0 until 3).map { Measure(it + 1, "${it + 1}", it * 4.0, it * 4.0 + 4, listOf(it * 4.0, it * 4.0 + 1, it * 4.0 + 2, it * 4.0 + 3), 4.0) }

    /** Tenor: akor (E4/C4), ortak D4, üst ses bağla E4'te kalır alt ses B3 → C4 yürür, ortak notadan ayrılma. */
    private val tenorAkorlu = listOf(
        n(64, 0.0, 1.0), n(60, 0.0, 1.0),
        n(62, 1.0, 1.0),
        n(67, 2.0, 2.0), n(59, 2.0, 1.0), n(60, 3.0, 1.0),
        n(62, 4.0, 2.0), n(65, 5.0, 1.0),
        n(57, 6.0, 1.0),
    )

    private fun satb(tenor: List<Note> = tenorAkorlu, vararg ek: VoiceLine) = Score("Deneme", null, listOf(
        VoiceLine("p0-v1", "Soprano", "Soprano", listOf(n(72, 0.0, 4.0))),
        VoiceLine("p1-v1", "Alto", "Alto", listOf(n(67, 0.0, 4.0))),
        VoiceLine("p2-v1", "Tenor", "Tenor", tenor),
        VoiceLine("p3-v1", "Bas", "Bas", listOf(n(48, 0.0, 4.0))),
    ) + ek, olculer, 60.0)

    @Test
    fun akorluTenorUstVeAltSese() {
        val s = AltParti.bol(satb(), "Tenor")
        assertEquals(listOf("Soprano", "Alto", "Tenor 1", "Tenor 2", "Bas"), s.lines.map { it.name })
        val t1 = s.lines[2]; val t2 = s.lines[3]
        assertEquals("p2-v1-a1", t1.id); assertEquals("Tenor", t1.partName)
        assertEquals(AltPartiBilgisi("p2-v1", 1, AltPartiYolu.AKOR, "p2-v1", "Tenor"), t1.altParti)
        // 1: E4, D4 (ortak), G4 (2 sn), D4 (ortak, 5. sn'de F4'e geçer: 1 sn), F4, A3 (ortak)
        assertEquals(listOf(64 to 1.0, 62 to 1.0, 67 to 2.0, 62 to 1.0, 65 to 1.0, 57 to 1.0), t1.notes.map { it.midi to it.durationSec })
        // 2: C4, D4, B3, C4 (üst ses tutarken yürür), D4 (2 sn, tutar), A3
        assertEquals(listOf(60 to 1.0, 62 to 1.0, 59 to 1.0, 60 to 1.0, 62 to 2.0, 57 to 1.0), t2.notes.map { it.midi to it.durationSec })
    }

    @Test
    fun dortPartiAyniKodla() {
        for ((ad, kayma) in listOf("Soprano" to 12, "Alto" to 5, "Tenor" to 0, "Bas" to -12)) {
            val akorlu = tenorAkorlu.map { it.copy(midi = it.midi + kayma) }
            val s = Score("d", null, listOf(VoiceLine("x", ad, ad, akorlu)), olculer, 60.0)
            val b = AltParti.bol(s, ad)
            assertEquals(listOf("$ad 1", "$ad 2"), b.lines.map { it.name })
            assertEquals(listOf("${ad[0]}1", "${ad[0]}2"), b.lines.map { AltParti.kod(it.name) })
            assertEquals(listOf(64, 62, 67, 62, 65, 57).map { it + kayma }, b.lines[0].notes.map { it.midi })
            // "Partin ne?" cevabı (S1…B2) alt partiye eşlenir
            assertEquals(1, PartiTercihi.esle("${ad[0]}2", b.lines.map { it.name }))
        }
    }

    @Test
    fun tekSesteIkiAltPartiAyniNotalar() {
        val melodi = listOf(n(60, 0.0, 1.0), n(62, 1.0, 1.0), n(64, 2.0, 2.0))
        val aday = AltParti.adaylar(satb(melodi)).first { it.partName == "Tenor" }
        assertEquals(listOf(AltPartiYolu.ORTAK), aday.yollar)
        val s = AltParti.bol(satb(melodi), "Tenor")
        assertEquals(melodi, s.lines[2].notes); assertEquals(melodi, s.lines[3].notes)
        assertEquals(false, AltParti.gruplar(s).single().farkli)
        // Ortak yolda korist yönlendirilmez (iki alt parti aynı)
        assertNull(AltParti.secimGerekli(s.voices, s.lines[2].id))
    }

    @Test
    fun hazirlayanYoluDegistirebilir() {
        val aday = AltParti.adaylar(satb()).first { it.partName == "Tenor" }
        assertEquals(AltPartiYolu.AKOR, aday.oneri)
        assertEquals(listOf(AltPartiYolu.AKOR, AltPartiYolu.ORTAK), aday.yollar)
        val ortak = AltParti.bol(satb(), "Tenor", AltPartiYolu.ORTAK)
        assertEquals(tenorAkorlu, ortak.lines[2].notes)
        // Uymayan yol istenirse önerilen kullanılır
        assertEquals(AltPartiYolu.AKOR, AltParti.bol(satb(), "Tenor", AltPartiYolu.SES).lines[2].altParti!!.yol)
    }

    @Test
    fun sesAyrimiKullanilir() {
        // MusicXML 1. ses (perdesi çoğunlukla daha pes olsa da) 1. alt parti
        val v1 = VoiceLine("p2-v1", "Tenor, alt ses", "Tenor", listOf(n(55, 0.0, 2.0), n(57, 2.0, 2.0)))
        val v2 = VoiceLine("p2-v2", "Tenor, üst ses", "Tenor", listOf(n(60, 0.0, 2.0), n(59, 2.0, 2.0)))
        val s0 = Score("d", null, listOf(v2, v1), olculer, 60.0)
        assertEquals(AltPartiYolu.SES, AltParti.adaylar(s0).single().oneri)
        val s = AltParti.bol(s0, "Tenor")
        assertEquals(listOf("p2-v1", "p2-v2"), s.lines.map { it.id })
        assertEquals(listOf("Tenor 1", "Tenor 2"), s.lines.map { it.name })
        assertEquals(v1.notes, s.lines[0].notes)
        // Bölme kaldırılınca eski adlar döner
        assertEquals(listOf("Tenor, alt ses", "Tenor, üst ses"), AltParti.birlestir(s, "p2-v1").lines.map { it.name })
    }

    @Test
    fun birlestirmeVeBirlesikGorunum() {
        val e = satb()
        val s = AltParti.bol(e, "Tenor")
        val geri = AltParti.birlestir(s, "p2-v1")
        assertEquals(e.lines.map { it.id to it.name }, geri.lines.map { it.id to it.name })
        assertEquals(e.lines[2].notes.map { Triple(it.midi, it.startSec, it.durationSec) }.sortedBy { it.second * 1000 - it.first },
            geri.lines[2].notes.map { Triple(it.midi, it.startSec, it.durationSec) }.sortedBy { it.second * 1000 - it.first })
        val ana = AltParti.anaGorunum(s)
        assertEquals(listOf("p0-v1", "p1-v1", "p2-v1", "p3-v1"), ana.lines.map { it.id })
        assertEquals("Tenor", ana.lines[2].name)
        // Zaten bölünmüş ya da numaralı parti aday değil
        assertTrue(AltParti.adaylar(s).none { it.partName == "Tenor" })
        val numarali = Score("d", null, listOf(VoiceLine("x", "Tenor 1", "Tenor 1", tenorAkorlu)), olculer, 60.0)
        assertTrue(AltParti.adaylar(numarali).isEmpty())
    }

    @Test
    fun koristBirKezYonlendirilir() {
        val s = AltParti.bol(satb(), "Tenor")
        val sec = assertNotNull(AltParti.secimGerekli(s.voices, "p2-v1-a1"))
        assertEquals(listOf("Tenor 1", "Tenor 2"), sec.map { it.name })
        assertNull(AltParti.secimGerekli(s.voices, "p0-v1"))
        // Arka plan: kardeşin ortak notaları (D4, A3) koristin kendi notasıdır
        val arka = AltParti.arkaPlanNotalari(s, s.lines[2])
        assertTrue(arka.none { it.midi == 62 && it.startSec == 1.0 })
        assertTrue(arka.any { it.midi == 60 && it.startSec == 0.0 })
    }

    @Test
    fun notaJsonSurum2VeEskiSurum() {
        val e = satb()
        // Alt partisiz eser sürüm 1 yazılır (eski uygulamalar açar)
        assertTrue(ScoreCodec.encode(e).contains("\"surum\":1"))
        val s = AltParti.bol(e, "Tenor")
        val metin = ScoreCodec.encode(s)
        assertTrue(metin.contains("\"surum\":2"))
        assertEquals(s, ScoreCodec.decode(metin))
        assertEquals(metin, ScoreCodec.encode(ScoreCodec.decode(metin)))
        // Daha yeni sürüm reddedilir
        assertFailsWith<PaketException> { ScoreCodec.decode(metin.replace("\"surum\":2", "\"surum\":3")) }
        // Tutarsız alt parti bilgisi (tek alt parti) yok sayılır: hat sıradan parti
        val bozuk = metin.replace("\"no\":2", "\"no\":1")
        assertTrue(ScoreCodec.decode(bozuk).lines.none { it.altParti != null })
    }

    /** Taşıma: sürüm 1 (EK3 X3 öncesi) nota.json ve paket.json bozulmadan açılır, yeniden yazılınca bayt bayt aynı. */
    @Test
    fun eskiPaketTasinir() {
        val eski = """{"bicim":"nota-uyumu-nota","surum":1,"baslik":"Eski","besteci":null,"tempo":60.0,"kayittan":false,"form":null,""" +
            """"olculer":[{"etiket":"1","bas":0.0,"son":4.0,"vuruslar":[0.0,1.0,2.0,3.0],"ceyrek":4.0}],""" +
            """"partiler":[{"id":"p0-v1","ad":"Tenor, üst ses","parti":"Tenor","notalar":[[64,0.0,1.0,1,1,"la"],[62,1.0,1.0,1,2]]},""" +
            """{"id":"p0-v2","ad":"Tenor, alt ses","parti":"Tenor","notalar":[[60,0.0,2.0,1,1]]}]}"""
        val s = ScoreCodec.decode(eski)
        assertEquals(listOf("Tenor, üst ses", "Tenor, alt ses"), s.lines.map { it.name })
        assertTrue(s.lines.none { it.altParti != null })
        assertEquals(1, ScoreCodec.surum(s))
        assertEquals(ScoreCodec.encode(s), ScoreCodec.encode(ScoreCodec.decode(ScoreCodec.encode(s))))
        // Eski paketteki iki sesli parti bölünebilir (ses ayrımı)
        assertEquals(AltPartiYolu.SES, AltParti.adaylar(s).single().oneri)
        val m = PaketManifest("Eski", listOf(PaketEser("e", "Eski", null, 60.0, s.lines.map { it.name }, KoroPaketi.scorePathFor(0))), "Nota Uyumu", "2026-11-30T00:00:00Z")
        val mt = KoroPaketi.encodeManifest(m)
        assertTrue(mt.contains("\"surum\":1"))
        assertEquals(m, KoroPaketi.decodeManifest(mt))
        // Paket sürümü: alt partili eser varsa 2
        assertEquals(1, KoroPaketi.surumFor(listOf(s)))
        assertEquals(2, KoroPaketi.surumFor(listOf(s, AltParti.bol(s, "Tenor"))))
        assertEquals(2, KoroPaketi.decodeManifest(KoroPaketi.encodeManifest(m.copy(version = 2))).version)
        assertFailsWith<PaketException> { KoroPaketi.decodeManifest(mt.replace("\"surum\":1", "\"surum\":3")) }
    }
}
