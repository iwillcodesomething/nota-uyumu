package com.notauyumu.core

import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * K-069: ürünün oktav adımı ([SoyleSonrasiOlcum.oktavla]; Android `SoyleAnalizi.oktavKarari`, web `soyleSonrasiZinciri`
 * aynı işlevi çağırır) kuyruk #65'te ölçülen yapılandırmayla (GercekPuanTest `A2_KOR_OKTAV=1 A2_KOR_KARE=0`) BİT BİT aynı
 * çıktıyı verir. Karşılaştırma [PitchSample] veri sınıfı eşitliğiyle (Double.equals: bit düzeyinde). `A2_KOR_OKTAV=0`
 * (eski davranış) aynı girdide farklıdır: test ayırt edicidir.
 */
class A2UrunDenklikTest {
    private val olcum65 = mapOf("A2_KOR_OKTAV" to "1", "A2_KOR_KARE" to "0")
    private val eski = mapOf("A2_KOR_OKTAV" to "0")

    @Test fun ortamAnahtarlari() {
        val urun = A2Olcum.Ayar(OktavKarari.URUN_KOR_OKTAV, OktavKarari.URUN_KOR_EN_AZ_KARE)
        assertEquals(A2Olcum.Ayar(true, 0), urun)
        assertEquals(urun, A2Olcum.ayar(emptyMap<String, String>()::get))
        assertEquals(urun, A2Olcum.ayar(olcum65::get))
        assertEquals(urun, A2Olcum.ayar(mapOf("A2_KOR_OKTAV" to "1")::get))
        assertEquals(false, A2Olcum.ayar(eski::get).korOktav)
        assertEquals(2, A2Olcum.ayar(mapOf("A2_KOR_KARE" to "2")::get).korEnAzKare)
    }

    // Bas partisi, dört nota (1 sn): bölünmüş oktav (Kızılcık Bas ölçü 17 gibi), tamamen alt harmonikte ölçülmüş oktav
    // hatası (yalnız kare eşiği 0 yakalar), doğru nota, hedefli adımın düzelttiği oktav kayması.
    private val notalar = listOf(46, 47, 50, 52).mapIndexed { i, m -> Note(m, 1.0 + i, 1.0, 1, chordGroup = i) }
    private val bas = VoiceLine("b", "Bas", "Bas", notalar)
    private val obur = listOf(Note(62, 3.0, 1.0, 1, chordGroup = 10))
    private val guclu = mapOf(0 to 58, 1 to 59, 2 to 50, 3 to 52)
    private val ornekler = (0 until 400).map { j ->
        val t = 1.0 + j * 0.01; val i = j / 100; val k = j % 100
        PitchSample(t, when (i) {
            0 -> if (k % 5 < 3) 46.2 else 58.1
            1 -> 47.3
            2 -> if (k % 17 == 0) 62.1 else 50.1
            else -> if (k < 50) 52.2 else 40.1
        })
    }

    private fun kanit(t0: Double, t1: Double): OktavKarari.NotaKaniti {
        val n = ((t1 - t0) / 0.0116).toInt()
        val zaman = DoubleArray(n) { t0 + it * 0.0116 }
        return OktavKarari.NotaKaniti(zaman, Array(n) { f ->
            val p = guclu[((zaman[f] - 1.0).toInt()).coerceIn(0, 3)]!!
            FloatArray(88) { if (it + 21 == p) 0.6f else 0.05f }
        })
    }

    @Test fun urunOktavAdimiOlcum65IleBitBitAyni() {
        val urun = SoyleSonrasiOlcum.oktavla(ornekler, bas, obur, ::kanit).kareler
        val k65 = A2Olcum.gercekPuanOktavKarari(bas, obur, ::kanit, olcum65::get)
        assertEquals(k65.duzelt(ornekler), urun)
        assertEquals(2, k65.korDuzeltilen, "iki oktav hatası (bölünmüş ve tamamen alt harmonik) taşınmalı")
        val once = A2Olcum.gercekPuanOktavKarari(bas, obur, ::kanit, eski::get).duzelt(ornekler)
        assertNotEquals(once, urun)
        // Puan da aynı (zincirin son adımı)
        val ol = listOf(Measure(1, "1", 1.0, 5.0, listOf(1.0)))
        assertEquals(SoyleSonrasiOlcum.puanla(bas, ol, k65.duzelt(ornekler), ScoringSettings(), 1.0, 5.0),
            SoyleSonrasiOlcum.puanla(bas, ol, urun, ScoringSettings(), 1.0, 5.0))
    }

    @Test fun gercekBasicPitchleUrunZinciriOlcum65IleBitBitAyni() {
        // SoyleSonrasiOlcumJvmTest'in girdisi; gerçek Basic Pitch modeli ve YIN hedefli ölçüm (kapı kapalı)
        val sr = 22050
        val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
            Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(57, 1.0, 1.0, 1, chordGroup = 1), Note(72, 2.0, 2.0, 2, chordGroup = 2)))
        val obur = listOf(Note(57, 0.0, 2.0, 1, chordGroup = 10), Note(60, 2.0, 2.0, 2, chordGroup = 11))
        val kapali = X2Ayarlari(PerdeKaynagi.YIN, false, X2Ayar.KAPI_KURALI, X2Ayar.KAPI_ESIK)
        val bp = OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
        val x = SentetikSes.koristVeKonusma(sr, 2.0, 4.0)
        fun kl(): OktavKanitlayici {
            val zs = ZamanliSes(sr)
            var i = 0
            while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
            return OktavKanitlayici(bp, zs)
        }
        val z = SoyleSonrasiOlcum.zincir(x, sr, parti, obur, obur, ayar = kapali, kanit = kl()::kanit)
        val k65 = A2Olcum.gercekPuanOktavKarari(parti, obur, kl()::kanit, olcum65::get)
        assertEquals(k65.duzelt(z.olcumler), z.kareler)
        assertTrue(k65.korBakilan > 0, "kör adım Basic Pitch'e sormalı")
        // Süre bilgisi (ölçüt değil): kör adım her notada Basic Pitch'e sorar
        val klE = kl(); A2Olcum.gercekPuanOktavKarari(parti, obur, klE::kanit, eski::get).duzelt(z.olcumler)
        val klU = kl(); SoyleSonrasiOlcum.oktavla(z.olcumler, parti, obur, klU::kanit)
        println("A2-SURE ${parti.notes.size} nota: Basic Pitch eski %d ms, ürün (kör adım) %d ms".format(klE.sureNs / 1_000_000, klU.sureNs / 1_000_000))
    }
}
