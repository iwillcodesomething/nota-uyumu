package com.notauyumu.core.kontrol

import com.notauyumu.core.kontrol.sizinti.SizintiCikarma
import com.notauyumu.core.kontrol.sizinti.SpeexMdf
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * K-076 m.3(b) ölçüm yardımcıları (jvmTest; ortam değişkeniyle açılır, varsayılan atlanır):
 * - `SPEEX_AEC_BIN`: SpeexDSP C sürücüsü (ön-kayıt §1 kaynağından yerelde derlenmiş) ile Kotlin portunun çıktı uyumu.
 * - `SIZINTI_HIZ=1`: 3 dk kayıt (16 ve 22,05 kHz) iki geçiş süresi (JVM; S25+ tahmini × 1,5).
 * - `SIZINTI_B_DIZIN`: `scripts/sizinti_b_olc.py --yalniz-uret` örneklerini Kotlin portuyla işler (`kotlin_<sr>.f32` yazar).
 */
class SizintiCikarmaOlcum {
    private fun yaz(f: File, x: FloatArray) {
        val b = ByteBuffer.allocate(4 * x.size).order(ByteOrder.LITTLE_ENDIAN); x.forEach { b.putFloat(it) }; f.writeBytes(b.array())
    }
    private fun oku(f: File): FloatArray {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN); return FloatArray(b.remaining() / 4) { b.getFloat() }
    }

    /** Belirlenimci sentetik: referans (harmonik + gürültü) ve yankısı + korist tonu. */
    private fun sinyal(sr: Int, sn: Double): Pair<FloatArray, FloatArray> {
        val n = (sr * sn).toInt(); val r = Random(3)
        val ref = FloatArray(n) { i -> (0.3 * sin(2 * PI * 196.0 * i / sr) * (1 + sin(2 * PI * 0.7 * i / sr)) + 0.05 * (r.nextDouble() * 2 - 1)).toFloat() }
        val mik = FloatArray(n)
        for (i in 0 until n) {
            var s = 0.0
            for (k in 0 until 400) if (i - 20 - k >= 0) s += ref[i - 20 - k] * 0.6 * kotlin.math.exp(-k / 60.0) * (if (k % 7 == 3) -1 else 1)
            mik[i] = (s + 0.2 * sin(2 * PI * 330.0 * i / sr) * (if ((i / sr) % 2 == 1) 1 else 0)).toFloat()
        }
        return ref to mik
    }

    @Test
    fun cIleUyum() {
        val bin = System.getenv("SPEEX_AEC_BIN")
        assumeTrue("SPEEX_AEC_BIN yok", bin != null)
        val sr = 16000; val kare = 256; val L = 4000
        val (ref, mik) = sinyal(sr, 8.0)
        val d = kotlin.io.path.createTempDirectory("sizinti").toFile()
        yaz(File(d, "r.f32"), ref); yaz(File(d, "m.f32"), mik)
        val p = ProcessBuilder(bin, "$d/r.f32", "$d/m.f32", "$d/c.f32", "$sr", "$kare", "$L", "0", "2", "0").redirectErrorStream(true).start()
        p.inputStream.readBytes(); check(p.waitFor() == 0)
        val c = oku(File(d, "c.f32"))
        // Kotlin: C sürücüsüyle aynı ölçekleme ve 16 bit nicemleme
        var mx = 1e-9; for (i in mik.indices) { mx = maxOf(mx, kotlin.math.abs(mik[i].toDouble()), kotlin.math.abs(ref[i].toDouble())) }
        val k = 30000.0 / mx
        val nf = mik.size / kare
        val M = DoubleArray(nf * kare) { (mik[it] * k).roundToInt().toDouble() }
        val R = DoubleArray(nf * kare) { (ref[it] * k).roundToInt().toDouble() }
        val O = DoubleArray(nf * kare)
        val mdf = SpeexMdf(kare, L, sr)
        repeat(2) { for (f in 0 until nf) mdf.isle(M, f * kare, R, f * kare, O, f * kare) }
        var e = 0.0; var s = 0.0
        for (i in 0 until nf * kare) { val kt = O[i] / k; val d2 = kt - c[i]; e += d2 * d2; s += c[i].toDouble() * c[i] }
        val snr = 10 * log10(s / e)
        println("SIZINTI C-Kotlin uyum SNR $snr dB")
        assertTrue(snr >= 40.0, "Kotlin portu C'den sapıyor: $snr dB")
    }

    @Test
    fun hiz() {
        assumeTrue("SIZINTI_HIZ yok", System.getenv("SIZINTI_HIZ") == "1")
        for (sr in intArrayOf(16000, 22050)) {
            val (ref, mik) = sinyal(sr, 10.0)
            val n = sr * 180
            val r3 = FloatArray(n) { ref[it % ref.size] }; val m3 = FloatArray(n) { mik[it % mik.size] }
            SizintiCikarma.temizle(m3.copyOf(sr * 5), sr, r3.copyOf(sr * 5))  // JIT ısınması
            for (Ls in doubleArrayOf(0.25, 0.5)) {
                val t0 = System.nanoTime()
                SizintiCikarma.temizle(m3, sr, r3, SizintiCikarma.Ayar(suzgecSn = Ls))
                val sn = (System.nanoTime() - t0) / 1e9
                println("SIZINTI hız sr $sr L $Ls: 3 dk → ${"%.2f".format(sn)} sn (JVM, iki geçiş; S25+ tahmini ${"%.1f".format(sn * 1.5)} sn)")
            }
        }
    }

    @Test
    fun dizinIsle() {
        val dz = System.getenv("SIZINTI_B_DIZIN")
        assumeTrue("SIZINTI_B_DIZIN yok", dz != null)
        val ayar = SizintiCikarma.Ayar(
            suzgecSn = System.getenv("SIZINTI_L")?.toDouble() ?: 0.25,
            gecis = System.getenv("SIZINTI_GECIS")?.toInt() ?: 2,
            ileriMs = System.getenv("SIZINTI_ILERI")?.toDouble() ?: 10.0,
        )
        File(dz).listFiles()!!.filter { File(it, "ust.json").exists() }.sorted().forEach { o ->
            for (sr in intArrayOf(16000, 22050)) {
                val ref = oku(File(o, "ref_$sr.f32"))
                for (ad in listOf("mik", "mik_s")) {
                    val c = SizintiCikarma.temizle(oku(File(o, "${ad}_$sr.f32")), sr, ref, ayar)
                    yaz(File(o, "kotlin_${ad}_$sr.f32"), c)
                }
            }
            println("SIZINTI işlendi ${o.name}")
        }
    }
}
