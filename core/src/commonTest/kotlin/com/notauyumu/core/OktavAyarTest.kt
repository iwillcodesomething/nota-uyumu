package com.notauyumu.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-082 O ([OktavAyar]; ön-kayıt docs/olcumler/k082-O-onkayit.md): bayraklar kapalıyken oktav adımı değişmez; O1 bölünmemiş
 * ölçümü taşımaz, O3 gri yapar, O2 düşük güvenli azınlığı siler. Hiçbiri bütün notası oktav kaymış ölçüme dokunmaz (R-2).
 */
class OktavAyarTest {
    // Dört nota (1 sn): 0 doğru ölçüm ama Basic Pitch üst oktavı güçlü görüyor (Kızılcık Soprano 106,47 gibi); 1 ölçüm iki
    // oktava bölünmüş, Basic Pitch öbürünü görüyor; 2 doğru başlayıp düşük güvenle uzak perdeye giden kuyruk; 3 bütünüyle
    // bir oktav aşağıda, yüksek güvenle (gerçek oktav hatası).
    private val notalar = listOf(64, 65, 67, 69).mapIndexed { i, m -> Note(m, 1.0 + i, 1.0, 1, chordGroup = i) }
    private val parti = VoiceLine("s", "Soprano", "Soprano", notalar)
    private val bp = mapOf(0 to 76, 1 to 77, 2 to 67, 3 to 57)
    private val ornekler = (0 until 400).map { j ->
        val t = 1.0 + j * 0.01; val i = j / 100; val k = j % 100
        PitchSample(t, when (i) {
            0 -> 64.1
            1 -> if (k % 5 < 3) 65.1 else 77.1
            2 -> if (k < 45) 67.1 else 52.3
            else -> 57.1
        })
    }

    private fun guven(t: Double): Double { val j = ((t - 1.0) * 100 + 0.5).toInt(); return if (j / 100 == 2 && j % 100 >= 45) 0.3 else 0.95 }

    private fun kanit(t0: Double, t1: Double): OktavKarari.NotaKaniti {
        val n = ((t1 - t0) / 0.0116).toInt()
        val zaman = DoubleArray(n) { t0 + it * 0.0116 }
        return OktavKarari.NotaKaniti(zaman, Array(n) { f ->
            val p = bp[((zaman[f] - 1.0).toInt()).coerceIn(0, 3)]!!
            FloatArray(88) { if (it + 21 == p) 0.6f else 0.05f }
        })
    }

    private fun kos(ad: String?, g: ((Double) -> Double?)? = ::guven) =
        SoyleSonrasiOlcum.oktavla(ornekler, parti, emptyList(), ::kanit, oktavAyar = OktavAyar.ayristir(ad), guven = g).kareler

    private fun nota(k: List<PitchSample>, i: Int) = k.filter { it.timeSec >= 1.0 + i + 0.15 && it.timeSec < 2.0 + i - 0.05 }

    @Test fun kapaliykenUrunleAyni() {
        // K-087: ürün varsayılanı O1 k3; kapalı (eski ürün) davranışı bayrak adıyla aynen korunur
        val urun = SoyleSonrasiOlcum.oktavla(ornekler, parti, emptyList(), ::kanit).kareler
        assertEquals(OktavAyar.ayristir("k3"), OktavAyar.URUN, "ürün = k3")
        assertEquals(urun, kos("k3"))
        val kapali = kos("kapali")
        assertEquals(kapali, kos(null))
        // eski ürün (kör adım, kare eşiği 0) nota 0'ı üst oktava taşır; k3 bölünmemiş ölçümü yerinde bırakır
        assertTrue(nota(kapali, 0).all { abs(it.midi!! - 76.1) < 0.01 })
        assertTrue(nota(urun, 0).all { it.midi == 64.1 })
    }

    @Test fun adlarGidisDonus() {
        for (ad in listOf("k2", "k3", "g2", "c50", "c100g70", "korkapali", "k2+c50g70", "g2+c100")) assertEquals(ad, OktavAyar.ayristir(ad).ad)
    }

    @Test fun o1BolunmemisOlcumuTasimazBolunmusuTasir() {
        val k = kos("k2")
        assertTrue(nota(k, 0).all { it.midi == 64.1 }, "bölünmemiş ölçüm yerinde kalmalı")
        assertTrue(nota(k, 1).all { abs(it.midi!! - 77.1) < 0.01 }, "bölünmüş ölçüm Basic Pitch'in gösterdiği oktava taşınmalı")
        assertTrue(nota(k, 3).all { it.midi == 57.1 }, "gerçek oktav hatası olduğu gibi kalmalı (R-2)")
    }

    @Test fun o3BolunmemisCeliskideGri() {
        val k = kos("g2")
        assertTrue(nota(k, 0).all { it.midi == 64.1 && !it.guvenilir }, "çelişkide kareler taşınmaz, güvenilmez olur")
        assertTrue(nota(k, 1).all { abs(it.midi!! - 77.1) < 0.01 && it.guvenilir })
        assertTrue(nota(k, 3).all { it.midi == 57.1 && it.guvenilir })
    }

    @Test fun o2DusukGuvenliAzinligiSilerTamOktavHatasinaDokunmaz() {
        val k = kos("korkapali+c100")
        val n2 = k.filter { it.timeSec >= 3.0 && it.timeSec < 4.0 }
        assertEquals(45, n2.count { it.midi == 67.1 })
        assertEquals(55, n2.count { it.midi == null }, "düşük güvenli uzak kuyruk 'ses yok' olmalı")
        assertTrue(k.filter { it.timeSec >= 4.0 && it.timeSec < 5.0 }.all { it.midi == 57.1 }, "bütün nota oktav aşağıda: tek küme, dokunulmaz (R-2)")
        // yüksek güvenli bölünme (nota 1): azınlığın güveni çoğunluğun 0,5 katını aşıyor → c50 dokunmaz
        assertTrue(kos("korkapali+c50").filter { it.timeSec >= 2.0 && it.timeSec < 3.0 }.none { it.midi == null })
        // güven şartı: azınlığın ortalama güveni 0,95 > 0,7 → c100g70 nota 1'e dokunmaz, nota 2'yi siler
        val g = kos("korkapali+c100g70")
        assertTrue(g.filter { it.timeSec >= 2.0 && it.timeSec < 3.0 }.none { it.midi == null })
        assertEquals(55, g.count { it.timeSec >= 3.0 && it.timeSec < 4.0 && it.midi == null })
        // güven kaynağı yoksa O2 hiçbir şey yapmaz
        assertEquals(kos("korkapali", null), kos("korkapali+c100", null))
    }
}
