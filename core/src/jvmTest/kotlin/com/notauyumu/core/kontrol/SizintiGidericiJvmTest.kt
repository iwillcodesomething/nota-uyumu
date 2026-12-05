package com.notauyumu.core.kontrol

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.assertTrue

/**
 * K-076 (a) [SizintiGiderici] JVM testleri: kayıt sıkıştırması (aac / opus, yerel ffmpeg; yalnız test, ürün yolu değil),
 * saat kayması kalıntısı ve 3 dk kaydın süresi. Sentez telifsiz ([SizintiSentez]).
 */
class SizintiGidericiJvmTest {
    private fun ffmpegVar() = runCatching { ProcessBuilder("ffmpeg", "-version").start().waitFor() == 0 }.getOrDefault(false)

    /** [x] → kodek → [sr] Hz float (ffmpeg, geçici dosya). */
    private fun kodekten(x: FloatArray, sr: Int, kodek: List<String>, uzanti: String): FloatArray {
        val d = File.createTempFile("sizinti", "").also { it.delete(); it.mkdirs() }
        try {
            val ham = File(d, "g.f32")
            ham.writeBytes(ByteBuffer.allocate(4 * x.size).order(ByteOrder.LITTLE_ENDIAN).also { b -> x.forEach { b.putFloat(it) } }.array())
            val k = File(d, "k.$uzanti")
            val p1 = ProcessBuilder(listOf("ffmpeg", "-v", "error", "-nostdin", "-y", "-f", "f32le", "-ar", "$sr", "-ac", "1", "-i", ham.path) + kodek + k.path)
                .redirectErrorStream(true).start()
            p1.inputStream.readBytes(); check(p1.waitFor() == 0)
            val p2 = ProcessBuilder("ffmpeg", "-v", "error", "-nostdin", "-i", k.path, "-ac", "1", "-ar", "$sr", "-f", "f32le", "-").start()
            val b = p2.inputStream.readBytes(); check(p2.waitFor() == 0)
            val fb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val y = FloatArray(fb.remaining()).also { fb.get(it) }
            // kodek başlangıç gecikmesi: sızıntı ile çapraz ilintiden tamsayı kaydırma (≤ 50 ms)
            val enIyi = (0..(0.05 * sr).toInt()).maxBy { g -> var s = 0.0; var i = 0; while (i + g < y.size && i < x.size) { s += x[i] * y[i + g]; i += 7 }; s }
            return FloatArray(x.size) { if (it + enIyi < y.size) y[it + enIyi] else 0f }
        } finally { d.deleteRecursively() }
    }

    @Test fun kodekSonrasiErleVeSdr() {
        assumeTrue("ffmpeg yok", ffmpegVar())
        val kodekler = listOf(
            Triple("aac64", listOf("-c:a", "aac", "-b:a", "64k"), "m4a"),
            Triple("opus24", listOf("-c:a", "libopus", "-b:a", "24k"), "ogg"),
        )
        for ((ad, k, uz) in kodekler) {
            val sus = SizintiSentez.uret(SizintiSentez.Kosul(sr = 16000, sureSn = 20.0, rt60 = 0.5, koristSusar = true, tohum = 5))
            val ms = kodekten(sus.mik, sus.sr, k, uz)
            val es = SizintiGiderici().isle(ms, sus.referans, sus.sr)
            val erle = SizintiSentez.erle(sus.sizinti, es.temiz)
            val o = SizintiSentez.uret(SizintiSentez.Kosul(sr = 16000, sureSn = 20.0, rt60 = 0.5, duzeyDb = 0.0, tohum = 5))
            val mo = kodekten(o.mik, o.sr, k, uz)
            val so = SizintiGiderici().isle(mo, o.referans, o.sr)
            val g = SizintiSentez.sdr(o.korist, mo); val c = SizintiSentez.sdr(o.korist, so.temiz)
            println("SIZINTI kodek %-7s ERLE %5.1f dB  SDR %5.1f → %5.1f dB".format(ad, erle, g, c))
            assertTrue(erle >= ERLE_KODEK_EN_AZ, "$ad ERLE $erle")
            assertTrue(c - g >= 2.0, "$ad ΔSDR ${c - g}")
        }
    }

    /** Hizalama saat kaymasını doğrusal düzeltir; kalan ±%0,001 kaymayı süzgeç uyarlaması izler. Düzeltilmemiş kayma yalnız raporlanır. */
    @Test fun saatKaymasiKalintisi() {
        for (kay in listOf(1e-5, -1e-5, 1e-4, 1e-3)) {
            val sus = SizintiSentez.uret(SizintiSentez.Kosul(sr = 16000, sureSn = 30.0, rt60 = 0.5, koristSusar = true, kayma = kay, tohum = 6))
            val erle = SizintiSentez.erle(sus.sizinti, SizintiGiderici().isle(sus.mik, sus.referans, sus.sr).temiz)
            println("SIZINTI kayma %+.0e ERLE %5.1f dB".format(kay, erle))
            if (kotlin.math.abs(kay) <= 1e-5) assertTrue(erle >= 15.0, "kayma $kay ERLE $erle")
        }
    }

    /** 3 dk, 22,05 kHz: JVM süresi (S25+ tahmini ≈ × 1,5; ölçüm değil). */
    @Test fun ucDakikaSuresi() {
        val sr = 22050; val n = 180 * sr
        val r = kotlin.random.Random(9)
        val ref = FloatArray(n) { (0.3 * kotlin.math.sin(it * 0.05) + 0.05 * (r.nextFloat() - 0.5)).toFloat() }
        val mik = FloatArray(n) { (if (it >= 100) 0.5f * ref[it - 100] else 0f) + 0.01f * (r.nextFloat() - 0.5f) }
        SizintiGiderici().isle(mik.copyOf(sr * 5), ref.copyOf(sr * 5), sr) // ısınma (JIT)
        val t0 = System.nanoTime()
        val s = SizintiGiderici().isle(mik, ref, sr)
        val sn = (System.nanoTime() - t0) / 1e9
        println("SIZINTI 3 dk 22,05 kHz JVM %.1f sn (S25+ tahmini ≈ %.1f sn)".format(sn, sn * 1.5))
        assertTrue(s.temiz.size == n)
    }

    companion object { const val ERLE_KODEK_EN_AZ = 10.0 }
}
