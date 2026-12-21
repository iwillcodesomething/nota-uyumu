package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V2 "İlk notanı bul": sentetik sesle karar ölçütü. Ses → PitchTracker (YIN, uygulamadaki canlı ayarlar) → bulucu.
 * İki yüz: doğru söyleyen (vibratolu, titrek, gürültülü) sesin girişinden en geç 1,6 sn sonra "buldun"; 30 cent pes ya da tiz, oktav kayık,
 * kayarak geçen ve sessizlik asla "buldun" değil.
 */
class IlkNotaBulucuTest {
    private val hiz = 44100

    /** Harmonikli, vibratolu, perde titremeli sentetik insan sesi; [kaymaCentSn] perdenin saniyede kayması. */
    private fun ses(
        midi: Int, sapmaCent: Double, sn: Double, vibratoCent: Double = 25.0, vibratoHz: Double = 5.5,
        titreme: Double = 4.0, gurultu: Double = 0.01, kaymaCentSn: Double = 0.0, tohum: Int = 1,
    ): FloatArray {
        val r = Random(tohum)
        val n = (sn * hiz).toInt()
        val out = FloatArray(n)
        var faz = 0.0
        var yavas = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / hiz
            if (i % 441 == 0) yavas = yavas * 0.9 + r.nextDouble(-1.0, 1.0) * titreme * 0.3
            val c = sapmaCent + kaymaCentSn * t + vibratoCent * sin(2 * PI * vibratoHz * t) + yavas
            val f = Pitch.midiToFreq(midi + c / 100.0)
            faz += 2 * PI * f / hiz
            var v = 0.0
            val gen = doubleArrayOf(1.0, 0.7, 0.45, 0.3, 0.2, 0.12, 0.08)
            for (h in gen.indices) v += gen[h] * sin(faz * (h + 1))
            out[i] = (v * 0.12 + r.nextDouble(-gurultu, gurultu)).toFloat()
        }
        return out
    }

    /** Sesi uygulamadaki gibi 2048 örneklik bloklarla işler; her karede bulucunun durumunu döndürür (zaman, durum). */
    private fun calistir(b: IlkNotaBulucu, sinyal: FloatArray): List<Pair<Double, IlkNotaBulucu.Durum>> {
        val pt = PitchTracker(hiz)
        val sonuc = ArrayList<Pair<Double, IlkNotaBulucu.Durum>>()
        var i = 0
        while (i < sinyal.size) {
            val blok = sinyal.copyOfRange(i, minOf(sinyal.size, i + 2048))
            i += blok.size
            val o = pt.push(blok)
            var k = 0
            while (k < o.size) {
                val t = (o[k] - pt.windowSec * hiz / 2) / hiz
                val m = o[k + 1].takeUnless { it.isNaN() }
                sonuc += t to b.ekle(t, m)
                k += 2
            }
        }
        return sonuc
    }

    private fun ilkBuldun(d: List<Pair<Double, IlkNotaBulucu.Durum>>): Double? = d.firstOrNull { it.second.buldun }?.first

    @Test
    fun dogruSoyleyenGiristenEnGecBirAltiSaniyedeBulur() {
        // Bas, Tenor, Alto, Soprano ilk notaları; vibrato 0–40 c; yavaş titreme; 5 tohum
        for (hedef in listOf(43, 48, 55, 60, 67, 72)) for (vib in listOf(0.0, 25.0, 40.0)) for (tohum in 1..5) for (sap in listOf(-12.0, 0.0, 12.0)) {
            val d = calistir(IlkNotaBulucu(hedef), ses(hedef, sap, 4.0, vibratoCent = vib, tohum = tohum))
            val t = ilkBuldun(d)
            assertNotNull(t, "hedef $hedef, sapma $sap, vibrato $vib, tohum $tohum: bulamadı")
            assertTrue(t <= 1.6, "hedef $hedef, sapma $sap, vibrato $vib, tohum $tohum: geç buldu ($t sn)")
        }
    }

    @Test
    fun otuzCentPesYaDaTizAsiBulunmaz() {
        for (hedef in listOf(43, 55, 67)) for (sap in listOf(-30.0, 30.0, -40.0, 45.0, -60.0)) for (vib in listOf(0.0, 10.0, 25.0)) for (tohum in 1..4) {
            val d = calistir(IlkNotaBulucu(hedef), ses(hedef, sap, 5.0, vibratoCent = vib, tohum = tohum))
            assertNull(ilkBuldun(d), "hedef $hedef, sapma $sap, vibrato $vib, tohum $tohum: haksız 'buldun'")
            // Ekrandaki yön doğru: sesli karelerin çoğunda PES/TIZ
            val yonler = d.map { it.second.yon }.filter { it != IlkNotaBulucu.Yon.SESSIZ }
            val beklenen = if (sap < 0) IlkNotaBulucu.Yon.PES else IlkNotaBulucu.Yon.TIZ
            assertTrue(yonler.count { it == beklenen } > yonler.size * 0.7, "hedef $hedef, sapma $sap: yön $yonler")
        }
    }

    @Test
    fun ekrandakiSayiSapmayiGosterir() {
        val d = calistir(IlkNotaBulucu(55), ses(55, -30.0, 3.0, vibratoCent = 0.0))
        val son = d.last().second
        assertNotNull(son.cent)
        assertEquals(-30.0, son.cent!!, 6.0)
        assertEquals(0, son.oktav)
    }

    @Test
    fun oktavKayikSoyleyisAffedilmezseBulunmazSoylenir() {
        val d = calistir(IlkNotaBulucu(60), ses(48, 0.0, 4.0))
        assertNull(ilkBuldun(d))
        assertEquals(-1, d.last().second.oktav)
        assertEquals(IlkNotaBulucu.Yon.PES, d.last().second.yon)
        // Oktav affı açıkken aynı söyleyiş bulunur
        val affet = calistir(IlkNotaBulucu(60, oktavAffet = true), ses(48, 0.0, 4.0))
        assertNotNull(ilkBuldun(affet))
        assertEquals(0, affet.last().second.oktav)
    }

    @Test
    fun hedefinIcindenKayarakGecenSesBulunmaz() {
        // −300 c'tan +300 c'a 2 sn'de (saniyede 300 c) ve tersi: hedeften geçer ama orada durmaz
        for (tohum in 1..3) {
            assertNull(ilkBuldun(calistir(IlkNotaBulucu(55), ses(55, -300.0, 2.0, vibratoCent = 0.0, kaymaCentSn = 300.0, tohum = tohum))))
            assertNull(ilkBuldun(calistir(IlkNotaBulucu(55), ses(55, 300.0, 2.0, vibratoCent = 0.0, kaymaCentSn = -300.0, tohum = tohum))))
        }
    }

    @Test
    fun sessizlikVeGurultuBulunmaz() {
        val sessiz = FloatArray(hiz * 4)
        val d = calistir(IlkNotaBulucu(55), sessiz)
        assertNull(ilkBuldun(d))
        assertTrue(d.all { it.second.yon == IlkNotaBulucu.Yon.SESSIZ && it.second.cent == null })
        val r = Random(9)
        val gurultu = FloatArray(hiz * 4) { r.nextDouble(-0.05, 0.05).toFloat() }
        assertNull(ilkBuldun(calistir(IlkNotaBulucu(55), gurultu)))
    }

    @Test
    fun kisaDokunusBulunmaz() {
        // 0,6 sn doğru ses, sonra sessizlik: pencere dolmadan "buldun" yok
        val s = ses(55, 0.0, 0.6) + FloatArray(hiz * 2)
        assertNull(ilkBuldun(calistir(IlkNotaBulucu(55), s)))
    }

    @Test
    fun buldunSesBirakilincaKalir() {
        val s = ses(55, 0.0, 2.5) + FloatArray(hiz)
        val d = calistir(IlkNotaBulucu(55), s)
        assertTrue(d.last().second.buldun)
        assertEquals(1.0, d.last().second.ilerleme)
    }

    @Test
    fun hedefNotaOlcudenBaslar() {
        val notalar = listOf(
            Note(50, 2.0, 1.0, 2, chordGroup = 2), Note(43, 0.0, 1.0, 1, chordGroup = 1), Note(47, 4.0, 1.0, 3, chordGroup = 3),
        )
        val line = VoiceLine("p1", "Bas", "Bas", notalar)
        assertEquals(43, IlkNotaBulucu.hedefNota(line)!!.midi)
        assertEquals(50, IlkNotaBulucu.hedefNota(line, 2)!!.midi)
        assertNull(IlkNotaBulucu.hedefNota(line, 9))
    }

    @Test
    fun tonDogruPerdedeVeSessizBiter() {
        val t = IlkNotaBulucu.ton(57, 22050, 2.0)
        assertEquals(44100, t.size)
        assertTrue(kotlin.math.abs(t.last()) < 0.01f && kotlin.math.abs(t.first()) < 0.01f)
        assertTrue(t.maxOf { kotlin.math.abs(it) } <= 0.36f)
        val pt = PitchTracker(22050)
        val o = pt.push(t)
        val midiler = (1 until o.size step 2).map { o[it] }.filter { !it.isNaN() }
        assertTrue(midiler.size > 20)
        assertEquals(57.0, IlkNotaBulucu.ortanca(midiler)!!, 0.1)
    }
}
