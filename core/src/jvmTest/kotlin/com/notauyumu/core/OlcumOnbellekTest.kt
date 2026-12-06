package com.notauyumu.core

import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.sin

/**
 * ANA-TALIMAT-v5 §5a bit-aynı kilidi: önbellekli ve önbelleksiz ara sonuçlar bit bit aynı olmalı (sentetik ses; gerçek kayıt
 * yok). Ürün zincirinin içi (PerdeKestirici, BasicPitchCalistirici) de: önbelleksiz == soğuk == ılık. Önbellek kapalıyken diske hiç dokunulmaz; disk sınırı ve yazma hatası ölçümü düşürmez.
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

    // ------------------------------------------------------------- ürün zincirinin içi (PerdeKestirici, BasicPitchCalistirici)
    // Önbelleksiz ürün çıktısı == soğuk önbellekli == ılık önbellekli, kare kare ve bit bit (gerçek SwiftF0, mn04, Basic Pitch).

    private val sr22 = 22050
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
        Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(57, 1.0, 1.0, 1, chordGroup = 1), Note(72, 2.0, 2.0, 2, chordGroup = 2)))
    private val obur = listOf(Note(57, 0.0, 2.0, 1, chordGroup = 10), Note(60, 2.0, 2.0, 2, chordGroup = 11))
    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun kareBitAyni(a: List<PitchSample>, b: List<PitchSample>, ne: String) {
        assertEquals(ne, a.size, b.size)
        for (i in a.indices) {
            val p = a[i]; val q = b[i]
            assertEquals("$ne kare $i zaman", p.timeSec.toRawBits(), q.timeSec.toRawBits())
            assertEquals("$ne kare $i perde", p.midi?.toRawBits(), q.midi?.toRawBits())
            assertEquals("$ne kare $i nota başı", p.notaBasiSn?.toRawBits(), q.notaBasiSn?.toRawBits())
            assertEquals("$ne kare $i güvenilir", p.guvenilir, q.guvenilir)
            assertEquals("$ne kare $i kapandı", p.kapandi, q.kapandi)
        }
    }

    private fun kanitBitAyni(a: OktavKarari.NotaKaniti?, b: OktavKarari.NotaKaniti?, ne: String) {
        assertEquals(ne, a == null, b == null)
        if (a == null || b == null) return
        assertEquals(ne, a.zaman.map { it.toRawBits() }, b.zaman.map { it.toRawBits() })
        assertEquals(ne, a.olasilik.size, b.olasilik.size)
        for (f in a.olasilik.indices) assertEquals("$ne kare $f", a.olasilik[f].map { it.toRawBits() }, b.olasilik[f].map { it.toRawBits() })
    }

    @Test
    fun urunZinciriSwiftF0_onbelleksizSogukIlik_bitAyni() {
        val x = SentetikSes.koristVeKonusma(sr22, 2.0, 4.0)
        val sinif = com.notauyumu.core.kulliyat.SiniflandiriciKapi.siniflandirici
        for (x5 in listOf(X5Ayar.URUN, X5Yontem.ayristir("a,p"))) {
            val ham = SoyleSonrasiOlcum.olc(x, sr22, parti, obur, siniflandirici = sinif, x5 = x5)
            val o = onb(true)
            val soguk = SoyleSonrasiOlcum.olc(x, sr22, parti, obur, siniflandirici = sinif, x5 = x5, swiftF0 = o.perdeKestirici)
            assertEquals(0, o.isabet); assertEquals(1, o.iska)
            val ilik = SoyleSonrasiOlcum.olc(x, sr22, parti, obur, siniflandirici = sinif, x5 = x5, swiftF0 = o.perdeKestirici)
            assertEquals("ılık koşu SwiftF0'ı önbellekten almalı", 1, o.isabet); assertEquals(1, o.iska)
            kareBitAyni(ham, soguk, "${x5.ad} soğuk"); kareBitAyni(ham, ilik, "${x5.ad} ılık")
            // "swiftf0" aşaması [OlcumOnbellek.swiftF0] ile aynı girdi: ölçüm testinin doğrudan SwiftF0'ı da isabet eder
            o.swiftF0(x, sr22) { error("aynı anahtar: hesaplanmamalı") }
        }
        // Kapalıyken ürünün kestiricisinin kendisi (diske dokunulmaz)
        assertSame(PerdeKestirici.SWIFTF0, onb(false).perdeKestirici)
    }

    @Test
    fun oktavKanitlayici_onbelleksizSogukIlik_bitAyni() {
        val x = SentetikSes.koristVeKonusma(sr22, 2.0, 4.0)
        fun zses(): ZamanliSes {
            val zs = ZamanliSes(sr22)
            var i = 0
            while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr22); i = b }
            return zs
        }
        val araliklar = listOf(0.0 to 1.0, 1.0 to 2.0, 2.0 to 4.0, 0.4 to 0.7)
        val ham = OktavKanitlayici(bpModel, zses())
        val o = onb(true)
        val soguk = OktavKanitlayici(bpModel, zses(), calistirici = o.basicPitchCalistirici(bpModel))
        for ((t0, t1) in araliklar) kanitBitAyni(ham.kanit(t0, t1), soguk.kanit(t0, t1), "soğuk $t0–$t1")
        assertEquals(0, o.isabet); assertEquals(araliklar.size, o.iska)
        val ilik = OktavKanitlayici(bpModel, zses(), calistirici = o.basicPitchCalistirici(bpModel))
        for ((t0, t1) in araliklar) kanitBitAyni(ham.kanit(t0, t1), ilik.kanit(t0, t1), "ılık $t0–$t1")
        assertEquals(araliklar.size, o.isabet); assertEquals(araliklar.size, o.iska)
        // Bütün ürün zinciri (SwiftF0 + kapı + ölçüm + oktav kararı): önbelleksiz == soğuk == ılık
        val sinif = com.notauyumu.core.kulliyat.SiniflandiriciKapi.siniflandirici
        val z0 = SoyleSonrasiOlcum.zincir(x, sr22, parti, obur, obur, siniflandirici = sinif, kanit = OktavKanitlayici(bpModel, zses())::kanit)
        val o2 = onb(true)
        fun onbellekli() = SoyleSonrasiOlcum.zincir(x, sr22, parti, obur, obur, siniflandirici = sinif,
            kanit = OktavKanitlayici(bpModel, zses(), calistirici = o2.basicPitchCalistirici(bpModel))::kanit, swiftF0 = o2.perdeKestirici)
        val z1 = onbellekli()
        val iska = o2.iska
        assertTrue("soğuk koşu Basic Pitch'e ve SwiftF0'a sormalı", iska >= 2)
        val z2 = onbellekli()
        assertEquals("ılık koşuda yeni hesap yok", iska, o2.iska)
        for ((ad, z) in listOf("soğuk" to z1, "ılık" to z2)) {
            kareBitAyni(z0.olcumler, z.olcumler, "zincir $ad ölçüm"); kareBitAyni(z0.kareler, z.kareler, "zincir $ad oktavlı")
            assertEquals(z0.oktavSupheli to z0.oktavDuzeltilen, z.oktavSupheli to z.oktavDuzeltilen)
        }
        // Kapalıyken ürünün yolu (BasicPitch.run) aynen
        kanitBitAyni(ham.kanit(1.0, 2.0), OktavKanitlayici(bpModel, zses(), calistirici = onb(false).basicPitchCalistirici(bpModel)).kanit(1.0, 2.0), "kapalı")
    }

    @Test
    fun oktavKanit_asamasiTanimli() {
        assertTrue(Onbellek.ASAMA_YOLLARI.getValue("oktavkanit").any { it.endsWith("transcribe/OktavKanitlayici.kt") })
        assertTrue(Onbellek.ASAMA_YOLLARI.getValue("oktavkanit").any { it.endsWith("nmp.onnx") })
    }
}
