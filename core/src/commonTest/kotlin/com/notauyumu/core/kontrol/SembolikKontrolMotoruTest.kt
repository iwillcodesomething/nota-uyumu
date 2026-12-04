package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.cikarma.CikanNota
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * v5 F2 [SembolikKontrolMotoru] birim testleri, sentetik çıkarımla ([Cikarim]: 16 ms kare + bölütler; ses yok, hızlı, JVM + JS):
 * bilinen hatalı kayıtta tür/yön/miktar, gürültüde gri (R-3), ton kaymasında topluca kırmızı yok, ilgisiz kayıtta bulamadım,
 * başlangıç ölçüsü, eşlik (K-051).
 */
class SembolikKontrolMotoruTest {
    private val SURE = 0.6

    /** 64 nota, ölçü başına 4, ardışık notalar farklı perdede (−4..+4, 0 yok). */
    private fun eser(tohum: Int = 3): Score {
        val r = Random(tohum); var p = 64
        val notalar = (0 until 64).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(55, 76) }
            Note(p, i * SURE, SURE, i / 4 + 1, null, i)
        }
        val olculer = (0 until 16).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        return Score("Deneme", null, listOf(VoiceLine("s", "Soprano", "Soprano", notalar)), olculer, 100.0)
    }

    /** Söylenen nota: kayıt saniyesi, kesirli MIDI; [sesli] = false → karelerde perde yok (gürültü/ölçülemedi). */
    private class Soylenen(val bas: Double, val son: Double, val midi: Double, val sesli: Boolean = true)

    /** Yazılı 16..47 (ölçü 5–12), tempo ×1,2 (≈ 23 sn), kayıt 1,0 sn'den; [degistir] notayı değiştirir (null: söylenmez). */
    private fun soyle(e: Score, ton: (Double) -> Double = { 0.0 }, degistir: (Int, Soylenen) -> Soylenen? = { _, s -> s }): List<Soylenen> {
        val n = e.lines[0].notes
        return (16..47).mapNotNull { i ->
            val b = 1.0 + (n[i].startSec - n[16].startSec) * 1.2
            val s = b + SURE * 1.2 - 0.05
            degistir(i, Soylenen(b, s, n[i].midi + ton((b + s) / 2) / 100.0))
        }
    }

    private fun cikarim(sn: List<Soylenen>, eslik: Double = Double.NaN): Cikarim {
        val L = (sn.maxOf { it.son }) + 1.0
        val t = DoubleArray((L / 0.016).toInt()) { it * 0.016 + 0.008 }
        val m = DoubleArray(t.size) { k ->
            val n = sn.firstOrNull { t[k] >= it.bas && t[k] < it.son }
            if (n == null || !n.sesli) Double.NaN else n.midi + 0.08 * sin(2 * PI * 5.0 * t[k]) // ±8 c vibrato
        }
        return Cikarim(t, m, sn.map { CikanNota(it.bas, it.son, it.midi.roundToInt(), 0.9) }, eslik)
    }

    private fun kontrol(e: Score, sn: List<Soylenen>, baslangic: Int? = null, eslik: Double = Double.NaN): KontrolSonucu {
        val L = sn.maxOf { it.son } + 1.0
        val g = KontrolGirdisi(FloatArray((L * 1000).toInt()), 1000, e, "e", "Soprano", baslangicOlcusu = baslangic)
        return SembolikKontrolMotoru().degerlendir(g, cikarim(sn, eslik))
    }

    @Test fun hatasizKayittaYerDogruVeKirmiziYok() {
        val e = eser()
        val s = kontrol(e, soyle(e))
        val y = assertIs<YerSonucu.Bulundu>(s.yer)
        assertEquals(5, y.olcuBas); assertEquals(12, y.olcuSon)
        assertEquals(32, s.notalar.size)
        assertTrue(s.notalar.all { it.durum == NotaDurumu.DOGRU }, s.notalar.filter { it.durum != NotaDurumu.DOGRU }.toString())
        assertTrue(s.hatalar.isEmpty(), s.hatalar.toString())
        assertEquals(0.0, s.ton!!.kaymaCent, 3.0)
    }

    @Test fun bilinenHatalarTurYonMiktar() {
        val e = eser()
        val sn = soyle(e) { i, s ->
            when (i) {
                22 -> Soylenen(s.bas, s.son, s.midi + 1.0)                 // yarım ses tiz
                28 -> Soylenen(s.bas, s.son, s.midi - 12.0)                // oktav aşağı
                34 -> Soylenen(s.bas + 0.2, s.son + 0.03, s.midi)          // 200 ms geç (sonraki notaya taşmaz)
                40 -> null                                                 // söylenmedi
                else -> s
            }
        }
        val s = kontrol(e, sn)
        fun hata(i: Int) = s.hatalar.single { i in it.notaIndeksleri }
        hata(22).let { assertEquals(HataTuru.PERDE, it.tur); assertEquals(1, it.yon); assertEquals(100.0, it.miktarCent!!, 15.0); assertEquals(6, it.olcuBas) }
        hata(28).let { assertEquals(HataTuru.OKTAV, it.tur); assertEquals(-1, it.yon) }
        hata(34).let { assertEquals(HataTuru.GEC, it.tur); assertEquals(1, it.yon); assertEquals(200.0, it.miktarMs!!, 40.0) }
        hata(40).let { assertEquals(HataTuru.EKSIK_NOTA, it.tur); assertEquals(11, it.olcuBas) }
        assertEquals(4, s.hatalar.size, s.hatalar.toString())
        val kirmizi = s.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }.toSet()
        assertEquals(setOf(22, 28, 34, 40), kirmizi)
    }

    @Test fun ardisikAyniHatalarBirlesir() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i in 24..26) Soylenen(s.bas, s.son, s.midi - 1.0) else s })
        val h = s.hatalar.single()
        assertEquals(HataTuru.PERDE, h.tur); assertEquals(-1, h.yon); assertEquals(listOf(24, 25, 26), h.notaIndeksleri)
        assertEquals(7, h.olcuBas); assertEquals(7, h.olcuSon)
    }

    @Test fun gurultuluNotalarGriAsalaKirmiziDegil() {
        val e = eser()
        // 20–23: bölüt var ama perdesi ölçülemiyor (gürültü)
        val sn = soyle(e) { i, s -> if (i in 20..23) Soylenen(s.bas, s.son, s.midi, sesli = false) else s }
        val s = kontrol(e, sn)
        for (i in 20..23) {
            val n = s.notalar.single { it.notaIndeksi == i }
            assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, n.durum, "nota $i: $n")
            assertTrue(n.griNeden != null)
        }
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI }, s.hatalar.toString())
        assertEquals(4.0 / 32, s.degerlendirilemeyenOrani, 1e-9)
    }

    @Test fun sabitTonKaymasindaTopluKirmiziYok() {
        val e = eser()
        val s = kontrol(e, soyle(e, ton = { -70.0 }))
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI }, s.hatalar.toString())
        assertEquals(-70.0, s.ton!!.kaymaCent, 5.0)
    }

    @Test fun yavasKaymadaTopluKirmiziYokVeEgimBildirilir() {
        val e = eser()
        // kayıt başında +10 c, dakikada −60 c (≈ 23 sn'lik kayıtta sonda ≈ −13 c); 38. nota ayrıca −60 c: kayma düzeltmesinden sonra yakalanır
        val sn = soyle(e, ton = { t -> 10.0 - 60.0 * t / 60 }) { i, s -> if (i == 38) Soylenen(s.bas, s.son, s.midi - 0.6) else s }
        val s = kontrol(e, sn)
        assertEquals(-60.0, s.ton!!.egimCentDk, 15.0)
        assertEquals(10.0, s.ton!!.kaymaCent, 6.0)
        val kirmizi = s.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }
        assertEquals(listOf(38), kirmizi, "yalnız eklenen −60 c'lik nota")
        assertEquals(-1, s.hatalar.single().yon)
    }

    @Test fun ilgisizKayittaBulamadim() {
        val e = eser(3)
        val baska = eser(11)
        val s = kontrol(e, soyle(baska))
        assertIs<YerSonucu.Bulunamadi>(s.yer)
        assertTrue(s.notalar.isEmpty() && s.hatalar.isEmpty())
    }

    @Test fun baslangicOlcusuVerilinceOradanHizalar() {
        val e = eser()
        val s = kontrol(e, soyle(e), baslangic = 5)
        val y = assertIs<YerSonucu.Bulundu>(s.yer)
        assertEquals(5, y.olcuBas)
        assertTrue(s.notalar.count { it.durum == NotaDurumu.DOGRU } >= 30)
    }

    @Test fun eslikAlgilanincaPuanYok() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i == 22) Soylenen(s.bas, s.son, s.midi + 1.0) else s }, eslik = 0.3)
        assertTrue(s.eslikNedeniyleGuvenilmez)
        assertTrue(s.notalar.all { it.durum == NotaDurumu.DEGERLENDIRILEMEDI && it.griNeden == GriNeden.ESLIK })
        assertTrue(s.hatalar.isEmpty())
        assertEquals(null, s.dogruOrani)
    }

    @Test fun tonBirDisaridaTekNotaKendiDuzeltmesiniCekmez() {
        val t = DoubleArray(30) { it.toDouble() }
        val d = DoubleArray(30) { if (it == 12) 60.0 else 0.0 }
        val k = TonKestirimi.kestir(t, d)
        assertTrue(abs(k.loo(12)) < 3.0, "loo=${k.loo(12)}")
        assertTrue(abs(d[12] - k.loo(12)) > 55.0)
    }

    @Test fun jsonGidipGelir() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i == 22) Soylenen(s.bas, s.son, s.midi + 1.0) else s })
        val g = KontrolSonucu.json(s.json()) // JSON 6 basamağa yuvarlar: ikinci tur birebir aynı, durumlar ve hatalar aynı
        assertEquals(g, KontrolSonucu.json(g.json()))
        assertEquals(s.notalar.map { it.durum }, g.notalar.map { it.durum })
        assertEquals(s.hatalar.map { it.tur to it.notaIndeksleri }, g.hatalar.map { it.tur to it.notaIndeksleri })
    }
}
