package com.notauyumu.core

import com.notauyumu.core.paket.ScoreCodec
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * EK3 X3 (c): kayıttan alt partinin ortak (saf) kuralları: ızgara, ızgaraya oturtma, ritim eşlemesi, farklar, kabul ve
 * "kayit" yolunun nota.json'da korunması. commonTest: JVM (Android) ve JS (web) aynı sonucu verir. Çıkarma (Basic Pitch)
 * JVM testlerinde: `altparti/KayittanAltPartiTest`.
 */
class KayittanAltPartiOrtakTest {
    private fun n(midi: Int, bas: Double, sure: Double) = Note(midi, bas, sure, 1 + (bas / 4).toInt(), chordGroup = (bas * 10).toInt())
    private val olculer = (0 until 2).map { Measure(it + 1, "${it + 1}", it * 4.0, it * 4.0 + 4, listOf(it * 4.0, it * 4.0 + 1, it * 4.0 + 2, it * 4.0 + 3), 4.0) }
    /** Porte: dört çeyrek, iki ölçü (sn = çeyrek). */
    private val porte = listOf(n(64, 0.0, 1.0), n(64, 1.0, 1.0), n(67, 2.0, 2.0), n(65, 4.0, 2.0), n(64, 6.0, 2.0))

    @Test
    fun izgaraSekizlikVePorteBaslangiclari() {
        val iz = KayittanAltParti.izgara(porte, olculer)
        assertEquals((0..16).map { it * 0.5 }, iz.map { it.t })
        assertEquals(setOf(0.0, 1.0, 2.0, 4.0, 6.0), iz.filter { it.porte }.map { it.t }.toSet())
    }

    @Test
    fun hizalaPerdeKayittanBaslangicIzgaradan() {
        // Kayıt (eser zamanında): ilk iki nota portedeki gibi, 3. nota üçlü aşağı ve ritim bölünmüş, 4. nota yok (susuyor)
        val olaylar = listOf(
            CikanNota(64, 0.03, 0.95, 0.7), CikanNota(64, 1.04, 1.96, 0.7),
            CikanNota(64, 1.98, 2.97, 0.7), CikanNota(62, 3.02, 3.95, 0.7),
            CikanNota(64, 6.04, 7.9, 0.7),
        )
        val o = KayittanAltParti.hizala(porte, olculer, olaylar)
        assertEquals(listOf(64, 64, 64, 62, 64), o.yeniNotalar.map { it.midi })
        assertEquals(listOf(0.0, 1.0, 2.0, 3.0, 6.0), o.yeniNotalar.map { it.startSec })
        assertEquals(listOf(KayittanAltParti.Durum.AYNI, KayittanAltParti.Durum.AYNI, KayittanAltParti.Durum.FARKLI, KayittanAltParti.Durum.FARKLI, KayittanAltParti.Durum.AYNI), o.notalar.map { it.durum })
        assertEquals(listOf(4.0), o.kaldirilan.map { it.startSec })
        assertEquals(3, o.farkSayisi)
        assertTrue(o.notalar.all { it.guven in 0.0..1.0 })
        val f = KayittanAltParti.farklar(o)
        assertEquals(
            listOf(KayittanAltParti.FarkTuru.AYNI, KayittanAltParti.FarkTuru.AYNI, KayittanAltParti.FarkTuru.DEGISEN, KayittanAltParti.FarkTuru.EKLENEN, KayittanAltParti.FarkTuru.KALDIRILAN, KayittanAltParti.FarkTuru.AYNI),
            f.map { it.tur },
        )
    }

    @Test
    fun sesVarNotaYoksaCikarilamadi() {
        val olaylar = listOf(CikanNota(64, 0.0, 0.95, 0.7), CikanNota(64, 1.0, 1.95, 0.7), CikanNota(65, 4.0, 5.9, 0.7), CikanNota(64, 6.0, 7.9, 0.7))
        val o = KayittanAltParti.hizala(porte, olculer, olaylar, sesli = { a, _ -> if (abs(a - 2.0) < 1e-6) 0.5 else 0.0 })
        val c = o.notalar.single { it.durum == KayittanAltParti.Durum.CIKARILAMADI }
        assertEquals(67, c.nota.midi); assertEquals(2.0, c.nota.startSec); assertEquals(0.0, c.guven)
        assertEquals(1, o.cikarilamayan)
    }

    @Test
    fun ritimEslemesiHizVeKaymayiBulur() {
        // Kayıt ×1,2 yavaş, 1 sn gecikmeli, bir yarım ses tiz
        val cikan = porte.map { CikanNota(it.midi + 1, 1.0 + it.startSec * 1.2, 1.0 + it.endSec * 1.2 - 0.05, 0.7) }
        val r = KayittanAltParti.ritimEsle(porte, cikan, 1, 1.2)
        assertEquals(porte.size, r.capalar.size)
        r.capalar.forEachIndexed { i, (k, e) -> assertEquals(porte[i].startSec, e, 1e-9); assertEquals(1.0 + porte[i].startSec * 1.2, k, 1e-9) }
        assertTrue(r.puan > KayittanAltParti.ritimEsle(porte, cikan, 0, 1.2).puan)
    }

    @Test
    fun yonVeOneriNo() {
        val asagi = porte.map { it.copy(midi = it.midi - 4) }
        assertTrue(KayittanAltParti.yon(porte, asagi) < 0)
        assertEquals(2, KayittanAltParti.oneriNo(KayittanAltParti.yon(porte, asagi)))
        assertEquals(null, KayittanAltParti.oneriNo(KayittanAltParti.yon(porte, porte)))
    }

    @Test
    fun kabulGrubuKayitYolunaGecirirVeNotaJsondaKalir() {
        val eser = AltParti.bol(Score("Deneme", null, listOf(VoiceLine("p2-v1", "Tenor", "Tenor", porte)), olculer, 60.0), "Tenor", AltPartiYolu.ORTAK)
        val h = eser.lines.sortedBy { it.altParti!!.no }
        val yeni = listOf(n(60, 0.0, 2.0), n(62, 2.0, 2.0))
        val k = KayittanAltParti.kabulEt(eser, h[1].id, yeni)
        assertEquals(yeni, k.lines.first { it.id == h[1].id }.notes)
        assertEquals(h[0].notes, k.lines.first { it.id == h[0].id }.notes)
        assertTrue(k.lines.all { it.altParti!!.yol == AltPartiYolu.KAYIT })
        val geri = ScoreCodec.decode(ScoreCodec.encode(k))
        assertEquals(k.lines, geri.lines)
        // Alt parti olmayan hat: eser değişmez
        val tek = Score("Deneme", null, listOf(VoiceLine("p2-v1", "Tenor", "Tenor", porte)), olculer, 60.0)
        assertEquals(tek, KayittanAltParti.kabulEt(tek, "p2-v1", yeni))
    }
}
