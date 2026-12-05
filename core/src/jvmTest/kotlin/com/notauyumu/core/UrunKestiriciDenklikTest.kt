package com.notauyumu.core

import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/**
 * Ölçüm hızlandırma (OGRENILENLER 04.12): SwiftF0 ([PerdeKestirici]) ve oktav kanıtlayıcının Basic Pitch'i
 * ([com.notauyumu.core.transcribe.BasicPitchCalistirici]) enjeksiyon noktasına alındı; bu test arayüz değişikliğinin
 * ÜRÜN çıktısını değiştirmediğini gösterir (A2UrunDenklikTest benzeri).
 * 1) Altın özet: [SoyleSonrasiOlcum.olc]'un beş dalının (ürün, X5 a, a+p, p, YIN + bas çapraz) kare kare ham bit özeti,
 *    arayüzden ÖNCEKİ kodla (3c55bad) bu makinede (x86_64 HotSpot) üretildi. Saf Kotlin (SwiftF0 + mn04 + YIN), ONNX yok.
 * 2) Kestirici tek noktadır: sayan kestiricide zincir başına tam bir çağrı; bozuk kestirici çıktıyı değiştirir (gerçekten
 *    kullanılıyor), ürününki varsayılanla aynı.
 * 3) [OktavKanitlayici] varsayılanı, arayüz öncesi kodun (dilim → BasicPitch.run → zaman) satır satır kopyasıyla bit bit aynı.
 */
class UrunKestiriciDenklikTest {
    private val sr = 22050
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
        Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(57, 1.0, 1.0, 1, chordGroup = 1), Note(72, 2.0, 2.0, 2, chordGroup = 2)))
    private val obur = listOf(Note(57, 0.0, 2.0, 1, chordGroup = 10), Note(60, 2.0, 2.0, 2, chordGroup = 11))
    private val kapali = X2Ayarlari(PerdeKaynagi.YIN, false, X2Ayar.KAPI_KURALI, X2Ayar.KAPI_ESIK)
    private val x by lazy { SentetikSes.koristVeKonusma(sr, 2.0, 4.0) }
    private val bp by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    /** Dal adı → zincir (kestirici verilirse onunla, yoksa varsayılan parametreyle). */
    private fun dallar(k: PerdeKestirici?): Map<String, () -> List<PitchSample>> {
        val s = SiniflandiriciKapi.siniflandirici
        fun olc(x5: X5Yontem = X5Ayar.URUN, ayar: X2Ayarlari = X2Ayar.URUN, basCapraz: Double? = null, sinif: Boolean = true) =
            if (k == null) SoyleSonrasiOlcum.olc(x, sr, parti, obur, siniflandirici = if (sinif) s else null, ayar = ayar, x5 = x5, basCapraz = basCapraz)
            else SoyleSonrasiOlcum.olc(x, sr, parti, obur, siniflandirici = if (sinif) s else null, ayar = ayar, x5 = x5, basCapraz = basCapraz, swiftF0 = k)
        return linkedMapOf(
            "urun" to { olc() },
            "x5a" to { olc(X5Yontem.ayristir("a")) },
            "x5ap" to { olc(X5Yontem.ayristir("a,p")) },
            "x5p" to { olc(X5Yontem.ayristir("p")) },
            "yinbc" to { olc(ayar = kapali, basCapraz = 50.0, sinif = false) },
            "yin" to { olc(ayar = kapali, sinif = false) },
        )
    }

    /** Arayüzden önceki kodun (3c55bad) çıktı özetleri (scratch ProbOzetTest, aynı girdi ve [ozet]). */
    private val altin = mapOf(
        "urun" to "f70c0897f5127fcf1ba3ba17d5921dea",
        "x5a" to "98b38d2473ee64cc8aef626e7997fd6c",
        "x5ap" to "c8320e3f5be5107bcf9bb63d839c697b",
        "x5p" to "f12f8d74c579c7d00f955bf9427e764b",
        "yinbc" to "fa6b10e753852f0d462e1550925cf34a",
        "yin" to "fa6b10e753852f0d462e1550925cf34a",
    )

    @Test fun altinOzet_arayuzOncesiyleAyni() {
        val varsayilan = dallar(null).mapValues { ozet(it.value()) }
        val urunKestirici = dallar(PerdeKestirici.SWIFTF0).mapValues { ozet(it.value()) }
        assertEquals(varsayilan, urunKestirici)
        // Altın özet x86_64'te üretildi (JVM Math.* iç işlevleri mimariye göre son bitte ayrışabilir); öbür mimaride
        // yalnız yukarıdaki eşitlik denetlenir.
        if (System.getProperty("os.arch") in setOf("amd64", "x86_64")) assertEquals(altin, varsayilan)
        else println("UYARI: altın özet yalnız x86_64'te denetlenir (${System.getProperty("os.arch")})")
    }

    @Test fun kestirici_zincirdeTekNokta() {
        val varsayilan = dallar(null).mapValues { it.value() }
        var say = 0
        val sayan = PerdeKestirici { a, r -> say++; PerdeKestirici.SWIFTF0.kestir(a, r) }
        val beklenen = mapOf("urun" to 1, "x5a" to 1, "x5ap" to 1, "x5p" to 1, "yinbc" to 1, "yin" to 0)
        for ((ad, f) in dallar(sayan)) {
            say = 0
            assertEquals(varsayilan.getValue(ad), f(), ad)
            assertEquals(beklenen.getValue(ad), say, "$ad: kestirici çağrı sayısı")
        }
        // Bozuk kestirici (sessizlikten kestirim) çıktıyı değiştirir: zincir SwiftF0'ı yalnız buradan alır
        val bozuk = PerdeKestirici { a, r -> SwiftF0.detect(FloatArray(a.size), r) }
        assertNotEquals(varsayilan.getValue("urun"), dallar(bozuk).getValue("urun")())
    }

    private fun zses(): ZamanliSes {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return zs
    }

    /** Arayüzden önceki `OktavKanitlayici.kanit` gövdesi (3c55bad), süre ölçümü dışında aynen. */
    private fun eskiKanit(ses: ZamanliSes, t0: Double, t1: Double, pay: Double = 0.25): OktavKarari.NotaKaniti? {
        val (x, a) = ses.dilim(t0 - pay, t1 + pay) ?: return null
        val act = BasicPitch.run(bp, x)
        val zaman = DoubleArray(act.nFrames) { ses.zaman(a + BasicPitch.frameToTime(it) * ses.sr) }
        return OktavKarari.NotaKaniti(zaman, act.note)
    }

    @Test fun oktavKanitlayici_arayuzOncesiKodlaBitAyni() {
        val zs = zses()
        val kl = OktavKanitlayici(bp, zs)
        for ((t0, t1) in listOf(0.0 to 1.0, 1.0 to 2.0, 2.0 to 4.0, 0.4 to 0.7, 3.8 to 5.0)) {
            val a = assertNotNull(eskiKanit(zs, t0, t1)); val b = assertNotNull(kl.kanit(t0, t1))
            assertEquals(a.zaman.map { it.toRawBits() }, b.zaman.map { it.toRawBits() }, "zaman $t0–$t1")
            assertEquals(a.olasilik.size, b.olasilik.size)
            for (f in a.olasilik.indices) assertContentEquals(a.olasilik[f].map { it.toRawBits() }, b.olasilik[f].map { it.toRawBits() }, "olasılık $t0–$t1 kare $f")
        }
        assertEquals(null, kl.kanit(100.0, 101.0))
        // Bütün ürün zinciri (ölçüm + oktav kararı): eski kanıtla ve varsayılan kanıtlayıcıyla aynı kareler
        val s = SiniflandiriciKapi.siniflandirici
        val eski = SoyleSonrasiOlcum.zincir(x, sr, parti, obur, obur, siniflandirici = s, kanit = { t0, t1 -> eskiKanit(zs, t0, t1) })
        val yeni = SoyleSonrasiOlcum.zincir(x, sr, parti, obur, obur, siniflandirici = s, kanit = OktavKanitlayici(bp, zses())::kanit)
        assertEquals(ozet(eski.kareler), ozet(yeni.kareler))
        assertEquals(eski.oktavDuzeltilen to eski.oktavSupheli, yeni.oktavDuzeltilen to yeni.oktavSupheli)
    }

    companion object {
        /** Kare listesinin ham bit özeti (zaman, perde, nota başı, güvenilir, kapandı). */
        fun ozet(r: List<PitchSample>): String {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            val bb = java.nio.ByteBuffer.allocate(40)
            for (p in r) {
                bb.clear(); bb.putLong(p.timeSec.toRawBits()); bb.putLong(p.midi?.toRawBits() ?: -1L)
                bb.putLong(p.notaBasiSn?.toRawBits() ?: -1L); bb.put(if (p.guvenilir) 1 else 0); bb.put(if (p.kapandi) 1 else 0)
                md.update(bb.array(), 0, bb.position())
            }
            return md.digest().joinToString("") { "%02x".format(it) }.take(32)
        }
    }
}
