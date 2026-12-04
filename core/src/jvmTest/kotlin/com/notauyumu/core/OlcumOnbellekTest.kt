package com.notauyumu.core

import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.sin

/**
 * ANA-TALIMAT-v5 §5a bit-aynı kilidi: önbellekli ve önbelleksiz ara sonuçlar bit bit aynı olmalı (sentetik ses; gerçek kayıt
 * yok). Önbellek kapalıyken diske hiç dokunulmaz; disk sınırı ve yazma hatası ölçümü düşürmez.
 */
class OlcumOnbellekTest {
    private val sr = 16000
    private fun ses(): FloatArray {
        val r = java.util.Random(7)
        return FloatArray(sr * 2) { i -> (0.4 * sin(2 * PI * 220.0 * i / sr) + 0.2 * sin(2 * PI * 330.0 * i / sr) * (if (i > sr) 1 else 0) + 0.01 * r.nextGaussian()).toFloat() }
    }
    private fun onb(acik: Boolean, kok: File = Files.createTempDirectory("olcum-onbellek").toFile(), limit: Long = 1L shl 30) =
        OlcumOnbellek(acik, kok, { a -> "s-$a" }, limit, enAzBosBayt = 0)

    private fun esit(a: SwiftF0Sonuc, b: SwiftF0Sonuc) {
        for ((x, y) in listOf(a.zamanSn to b.zamanSn, a.hz to b.hz, a.guven to b.guven, a.duzeyDb to b.duzeyDb)) {
            assertEquals(x.size, y.size)
            for (i in x.indices) assertEquals(java.lang.Double.doubleToRawLongBits(x[i]), java.lang.Double.doubleToRawLongBits(y[i]))
        }
        assertEquals(a.sesliEsik, b.sesliEsik, 0.0)
    }

    @Test
    fun swiftF0_onbellekliVeOnbelleksiz_bitAyni() {
        val x = ses()
        val ham = SwiftF0.detect(x, sr)
        assertTrue(ham.size > 0)
        val o = onb(true)
        var hesap = 0
        val ilk = o.swiftF0(x, sr) { hesap++; SwiftF0.detect(x, sr) }
        val ikinci = o.swiftF0(x, sr) { hesap++; SwiftF0.detect(x, sr) }
        assertEquals(1, hesap); assertEquals(1, o.isabet); assertEquals(1, o.iska)
        esit(ham, ilk); esit(ham, ikinci)
        esit(ham.sesliEsikle(0.5), ikinci.sesliEsikle(0.5))
    }

    @Test
    fun basicPitch_sahteModelle_bitAyni_ve_girdiDegisinceYenidenHesaplar() {
        val x = FloatArray(BasicPitch.AUDIO_N_SAMPLES * 2) { i -> sin(2 * PI * 261.6 * i / 22050).toFloat() * 0.3f }
        val model = BasicPitch.Model { w ->
            val n = BasicPitch.ANNOT_N_FRAMES * BasicPitch.N_PITCH
            BasicPitch.WindowOutput(FloatArray(n) { k -> (w[k % w.size] * 0.37f + (k % 13) * 0.011f) }, FloatArray(n) { k -> (w[(k * 7) % w.size] * 0.21f) })
        }
        val ham = BasicPitch.run(model, x)
        val o = onb(true)
        val a = o.basicPitch(x) { BasicPitch.run(model, x) }
        val b = o.basicPitch(x) { error("ikinci çağrıda hesaplanmamalı") }
        for (r in listOf(a, b)) {
            assertEquals(ham.nFrames, r.nFrames)
            for (f in 0 until ham.nFrames) for (p in 0 until BasicPitch.N_PITCH) {
                assertEquals(java.lang.Float.floatToRawIntBits(ham.note[f][p]), java.lang.Float.floatToRawIntBits(r.note[f][p]))
                assertEquals(java.lang.Float.floatToRawIntBits(ham.onset[f][p]), java.lang.Float.floatToRawIntBits(r.onset[f][p]))
            }
        }
        val y = x.copyOf().also { it[5] += 0.001f }
        var yeni = 0
        o.basicPitch(y) { yeni++; BasicPitch.run(model, y) }
        assertEquals(1, yeni)
    }

    @Test
    fun perdeIzi_bitAyni_ve_ayarAnahtarda() {
        val x = ses()
        val iz = List(50) { i -> PitchSample(i * 0.01, if (i % 7 == 0) null else 60.0 + i * 0.013, i % 3 != 0, i % 5 == 0) }
        val o = onb(true)
        assertEquals(iz, o.perdeIzi(x, sr, "a=1") { iz })
        assertEquals(iz, o.perdeIzi(x, sr, "a=1") { error("hesaplanmamalı") })
        var s = 0
        o.perdeIzi(x, sr, "a=2") { s++; iz }
        assertEquals(1, s)
    }

    @Test
    fun kapaliyken_diskeDokunmaz_ve_hesaplar() {
        val kok = File(Files.createTempDirectory("olcum-kapali").toFile(), "yok")
        val o = onb(false, kok)
        var s = 0
        o.perdeIzi(ses(), sr, "a") { s++; emptyList() }; o.perdeIzi(ses(), sr, "a") { s++; emptyList() }
        assertEquals(2, s); assertFalse(kok.exists())
    }

    @Test
    fun yazmaHatasiVeDiskSiniri_olcumuDusurmez() {
        val x = ses()
        val ham = SwiftF0.detect(x, sr)
        // kök bir dosya: mkdirs/yazma başarısız olur, yine doğru sonuç döner
        val dosya = Files.createTempFile("olcum", ".dosya").toFile()
        esit(ham, onb(true, File(dosya, "alt")).swiftF0(x, sr) { SwiftF0.detect(x, sr) })
        // sınır: 10 bayt: yazılmaz, sonuç doğru, ikinci çağrı yeniden hesaplar
        val kok = Files.createTempDirectory("olcum-sinir").toFile()
        val o = onb(true, kok, limit = 10)
        var s = 0
        esit(ham, o.swiftF0(x, sr) { s++; SwiftF0.detect(x, sr) }); esit(ham, o.swiftF0(x, sr) { s++; SwiftF0.detect(x, sr) })
        assertEquals(2, s); assertEquals(0, kok.walkTopDown().count { it.isFile })
    }

    @Test
    fun sesSha_ornekVeSrayaBagli() {
        val x = ses()
        assertEquals(OlcumOnbellek.sesSha(x, sr), OlcumOnbellek.sesSha(x.copyOf(), sr))
        assertTrue(OlcumOnbellek.sesSha(x, sr) != OlcumOnbellek.sesSha(x, 22050))
        assertTrue(OlcumOnbellek.sesSha(x, sr) != OlcumOnbellek.sesSha(x.copyOf().also { it[100] = 0.5f }, sr))
    }
}
