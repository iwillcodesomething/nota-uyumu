package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.OmrLogicTest.Companion.resource
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.concurrent.thread

/**
 * Sağlamlık (Görev 2 / C2): uzun girdilerde süre ve bellek, yarıda bırakma. Sonuçlar SAGLAMLIK etiketiyle yazılır
 * ve docs/PERFORMANS.md'ye taşınır. Bellek: test süresince en yüksek kullanılan yığın (MB).
 */
class SaglamlikTest {
    private fun file(rel: String) = listOf("../$rel", rel).map(::File).firstOrNull { it.exists() }

    /** [blok] çalışırken kullanılan yığının en yüksek değerini (MB) ölçer. */
    private fun <T> bellekle(blok: () -> T): Pair<T, Long> {
        val rt = Runtime.getRuntime(); System.gc()
        val taban = rt.totalMemory() - rt.freeMemory()
        var tepe = taban; var sur = true
        val izci = thread(isDaemon = true) { while (sur) { tepe = maxOf(tepe, rt.totalMemory() - rt.freeMemory()); Thread.sleep(20) } }
        try { return blok() to (tepe - taban) / 1_048_576 } finally { sur = false; izci.join() }
    }

    private fun ornekSes(dakika: Double): FloatArray {
        val s = MusicXmlParser.parse(file("app/src/main/assets/isinma-korali.musicxml")!!.readBytes())
        val mix = MixSettings(ownGain = 0.9f, othersGain = 0.9f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        val r = SynthRenderer(BasicPitch.SAMPLE_RATE, arr, mix)
        val bir = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { bir += it }
        val n = (dakika * 60 * BasicPitch.SAMPLE_RATE).toInt()
        return FloatArray(n) { bir[it % bir.size] }
    }

    @Test
    fun onBucukDakikalikKayitCozumlenir() {
        val model = file("app/src/main/assets/basic-pitch/nmp.onnx")!!
        val ses = ornekSes(10.5)
        val t0 = System.currentTimeMillis()
        val (act, mb) = bellekle { OrtBasicPitchModel(model.readBytes()).use { BasicPitch.run(it, ses) } }
        val sn = (System.currentTimeMillis() - t0) / 1000.0
        val beklenenKare = 10.5 * 60 * BasicPitch.SAMPLE_RATE / BasicPitch.HOP_SIZE
        println("SAGLAMLIK kayit_10.5dk cozumleme=%.1f sn tepe_bellek=%d MB kare=%d".format(sn, mb, act.nFrames))
        assertTrue("kare sayısı ${act.nFrames} / $beklenenKare", act.nFrames > beklenenKare * 0.95)
        assertTrue("bellek $mb MB", mb < 900)
    }

    @Test
    fun onBucukDakikalikKayitYavaslatilir() {
        val ses = ornekSes(10.5)
        val t0 = System.currentTimeMillis()
        val (out, mb) = bellekle { TimeStretch.stretch(ses, BasicPitch.SAMPLE_RATE, 0.5) }
        val sn = (System.currentTimeMillis() - t0) / 1000.0
        println("SAGLAMLIK yavaslatma_10.5dk_%%50 sure=%.1f sn tepe_bellek=%d MB".format(sn, mb))
        assertTrue(out.size in (ses.size * 1.95).toInt()..(ses.size * 2.05).toInt())
    }

    private fun homr(): HomrModel? {
        val e = file("app/src/main/assets/homr/encoder.onnx"); val d = file("app/src/main/assets/homr/decoder.onnx")
        return if (e != null && d != null) HomrModel(e.path, d.path) else null
    }

    @Test
    fun yirmiDortSayfaOkunurVeYaridaBirakilabilir() {
        val m = homr(); assumeTrue("homr modelleri yok", m != null)
        val sayfa = loadGray(resource("tabi.png"))
        val sayfalar = List(24) { sayfa }
        m!!.use { model ->
            // 1) Yarıda bırakma: ilerleme bildirimi 3. sayfada iptal fırlatır; iş orada durmalı, sonuç üretilmemeli
            class Iptal : RuntimeException()
            var sonSayfa = 0
            val iptalOldu = runCatching {
                OmrPipeline.read("iptal", sayfalar, OmrPipeline.Reader { model.read(it) }) { f, _ ->
                    sonSayfa = (f * 24).toInt(); if (f > 3.0 / 24) throw Iptal()
                }
            }.exceptionOrNull() is Iptal
            assertTrue("iptal yayılmadı", iptalOldu)
            assertTrue("iptalden sonra çalışmaya devam etti ($sonSayfa)", sonSayfa <= 5)
            // 2) 24 sayfanın tamamı
            val t0 = System.currentTimeMillis()
            val (s, mb) = bellekle { OmrPipeline.read("uzun", sayfalar, OmrPipeline.Reader { model.read(it) }) { _, _ -> } }
            val sn = (System.currentTimeMillis() - t0) / 1000.0
            val tek = OmrPipeline.read("tek", listOf(sayfa), OmrPipeline.Reader { model.read(it) }) { _, _ -> }
            println("SAGLAMLIK omr_24_sayfa sure=%.1f sn (sayfa basi %.1f sn) tepe_bellek=%d MB olcu=%d".format(sn, sn / 24, mb, s.measures.size))
            assertEquals(tek.measures.size * 24, s.measures.size)
            assertTrue("bellek $mb MB", mb < 1500)
        }
    }

    /** 2.8: hoparlör modu değerlendiricisinin işlemci yükü (gerçek zaman oranı: işlem süresi / ses süresi). */
    @Test
    fun hoparlorDegerlendiricisiGercekZamandanHizli() {
        val eser = HoparlorDeneyi.eser()
        val parti = eser.lines[0]
        val sr = HoparlorDeneyi.SR
        val ses = ornekSes(1.0).let { x -> FloatArray(60 * sr) { x[it % x.size] } }
        val rnd = java.util.Random(1)
        val kal = HoparlorDeneyi.kalibre(HoparlorDeneyi.KOSULLAR[1], HoparlorDeneyi.durtu(0.5, 0.12, rnd), 0.3, rnd)
        val mix = MixSettings(ownGain = 0f, othersGain = 0.2f, metronome = false, countIn = false, startingPitch = false, hoparlorTinisi = true)
        val arr = ArrangementBuilder.build(eser, parti.id, mix, 0.0, eser.durationSec)
        val d = com.notauyumu.core.hoparlor.HoparlorDegerlendirici(sr, kal, parti, arr.events, 0.0)
        val t0 = System.nanoTime()
        var i = 0
        while (i < ses.size) { val e = minOf(ses.size, i + 512); d.isle(ses.copyOfRange(i, e), ses.copyOfRange(i, e)); i = e }
        val sn = (System.nanoTime() - t0) / 1e9
        println("SAGLAMLIK hoparlor_degerlendirici 60 sn ses = %.2f sn islem (gercek zaman orani %.3f)".format(sn, sn / 60))
        assertTrue("gerçek zaman oranı ${sn / 60}", sn / 60 < 0.25)
    }
}
