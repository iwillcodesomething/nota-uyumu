package com.notauyumu.core

import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.siniflandirici.LojistikKapi
import com.notauyumu.core.siniflandirici.SesTuruSiniflandirici
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * EK3 X2 (K-045): [SoyleSonrasiOlcum] JVM'de, ürünün gerçek parçalarıyla.
 * - Kapı kapalı + YIN: tam zincir (ölçüm → oktav kararı Basic Pitch'le → Scorer) külliyat ölçümünün zinciriyle
 *   (KulliyatX2Test.olc: HedefliOlcer → OktavKarari → Scorer) aynı rapor (regresyon).
 * - Kapı açık (gerçek mn04 + lojistik, X2Ayar kuralı ve eşiği): korist susarken konuşma benzeri sesin ölçülmüş kareleri
 *   değerlendirilemedi; sonuç ve sayılar yazılır.
 * - Süre: 60 sn ses için tam zincir (SwiftF0 + mn04 + ölçüm), parça parça.
 */
class SoyleSonrasiOlcumJvmTest {
    private val sr = 22050
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
        Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(57, 1.0, 1.0, 1, chordGroup = 1), Note(72, 2.0, 2.0, 2, chordGroup = 2)))
    private val obur = listOf(Note(57, 0.0, 2.0, 1, chordGroup = 10), Note(60, 2.0, 2.0, 2, chordGroup = 11))
    private val olculer = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0)), Measure(2, "2", 2.0, 4.0, listOf(2.0)))
    private val kapali = X2Ayarlari(PerdeKaynagi.YIN, false, X2Ayar.KAPI_KURALI, X2Ayar.KAPI_ESIK)
    private val acik = X2Ayarlari(PerdeKaynagi.YIN, true, X2Ayar.KAPI_KURALI, X2Ayar.KAPI_ESIK)

    private val bp by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }
    private val sinif by lazy { SesTuruSiniflandirici(SiniflandiriciKapi.agirlikDosyasi().readBytes()) }

    private fun zses(x: FloatArray): ZamanliSes {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return zs
    }

    @Test
    fun kapaliykenTamZincirKulliyatZinciriyleAyni() {
        // 0–2 sn korist (A4; ikinci notada hedef A3: oktav kararına giden şüpheli nota), 2–4 sn konuşma benzeri ses
        val x = SentetikSes.koristVeKonusma(sr, 2.0, 4.0)
        // Külliyat zinciri (KulliyatX2Test.olc ile aynı çağrılar)
        val eskiOlcum = HedefliOlcer(sr, parti, obur, calanHarmonik = 6, kaynak = PerdeKaynagi.YIN, kapi = null).olc(x)
        val klE = OktavKanitlayici(bp, zses(x))
        val eskiOktav = OktavKarari(parti, obur, klE::kanit).duzelt(eskiOlcum)
        val eski = Scorer.evaluate(parti, olculer, eskiOktav, ScoringSettings(), 0.0, 4.0)
        // Yeni ortak işlev
        val klY = OktavKanitlayici(bp, zses(x))
        val z = SoyleSonrasiOlcum.zincir(x, sr, parti, obur, obur, ayar = kapali, kanit = klY::kanit)
        assertEquals(eskiOlcum, z.olcumler)
        assertEquals(eskiOktav, z.kareler)
        assertEquals(eski, SoyleSonrasiOlcum.puanla(parti, olculer, z.kareler, ScoringSettings(), 0.0, 4.0))
        // Ürünün varsayılan ayarı bugün kapalıysa ürün de canlı ölçümleri aynen kullanır (yeniden ölçüm yok)
        if (!X2Ayar.KAPI_ACIK && X2Ayar.PERDE_KAYNAGI == PerdeKaynagi.YIN) assertEquals(false, X2Ayar.URUN.yenidenOlcer)
    }

    @Test
    fun kapiAcikkenGercekSiniflandiriciylaKonusmaDegerlendirilemez() {
        val x = SentetikSes.koristVeKonusma(sr, 2.0, 4.0)
        val a = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList(), ayar = kapali)
        val p = sinif.pencerePuanlari(x, sr, LojistikKapi.VARSAYILAN)
        println("X2-BAGLAMA pencere puanları (merkez:puan): " + (0 until p.sayi).joinToString(" ") { "%.2f:%.2f".format(p.merkezSn[it], p.puan[it]) } +
            " lojistik eşik %.3f, X2Ayar eşik %.3f".format(p.esik, X2Ayar.KAPI_ESIK))
        for ((ad, ayar) in listOf("X2Ayar" to acik, "lojistik-esik" to acik.copy(kapiEsik = p.esik))) {
            val b = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList(), siniflandirici = sinif, ayar = ayar)
            assertEquals(a.size, b.size)
            val konusma = a.indices.filter { a[it].timeSec in 2.3..3.7 && a[it].midi != null }
            val korist = a.indices.filter { a[it].timeSec in 0.3..1.7 && a[it].midi != null }
            val konusmaKalan = konusma.count { b[it].midi != null }
            val koristKalan = korist.count { b[it].midi != null }
            println("X2-BAGLAMA [$ad eşik %.3f] konuşma: ölçülen %d kareden kalan %d; korist: %d kareden kalan %d".format(ayar.kapiEsik, konusma.size, konusmaKalan, korist.size, koristKalan))
            if (ad == "X2Ayar") {
                assertTrue(konusma.size > 20)
                // Hedef: konuşmanın ölçülmüş karelerinin en çok %10'u kalır (M-X2.1 ölçütü külliyatta ≤ %1; burada tek sentetik örnek)
                assertTrue(konusmaKalan <= konusma.size / 10, "konuşmadan kalan $konusmaKalan / ${konusma.size}")
            }
        }
    }

    @Test
    fun sure60Sn() {
        val parca = SentetikSes.koristVeKonusma(sr, 2.0, 4.0)
        val x = FloatArray(60 * sr) { parca[it % parca.size] }
        val uzun = VoiceLine("s", "Soprano", "Soprano", (0 until 15).flatMap { k ->
            parti.notes.map { it.copy(startSec = it.startSec + 4.0 * k, measureIndex = 2 * k + it.measureIndex, chordGroup = 3 * k + it.chordGroup) } })
        sinif // ağırlık ayrıştırma süreye girmesin (ürün de bir kez yükler)
        SoyleSonrasiOlcum.olc(x.copyOf(4 * sr), sr, parti, obur, siniflandirici = sinif, ayar = acik) // ısınma (JIT)
        fun ms(f: () -> Unit): Long { val t = System.nanoTime(); f(); return (System.nanoTime() - t) / 1_000_000 }
        val yin = ms { SoyleSonrasiOlcum.olc(x, sr, uzun, emptyList(), ayar = kapali) }
        val sw = ms { SwiftF0.detect(x, sr) }
        val mn = ms { sinif.pencerePuanlari(x, sr, LojistikKapi.VARSAYILAN) }
        val tamYin = ms { SoyleSonrasiOlcum.olc(x, sr, uzun, emptyList(), siniflandirici = sinif, ayar = acik) }
        val tamSw = ms { SoyleSonrasiOlcum.olc(x, sr, uzun, emptyList(), siniflandirici = sinif, ayar = acik.copy(perdeKaynagi = PerdeKaynagi.SWIFTF0)) }
        val agirlik = ms { SesTuruSiniflandirici(SiniflandiriciKapi.agirlikDosyasi().readBytes()) }
        println("X2-BAGLAMA-SURE JVM 60 sn ses (22,05 kHz): ölçüm YIN kapısız %d ms; SwiftF0 %d ms; mn04+lojistik %d ms; tam zincir YIN+kapı %d ms; SwiftF0+kapı %d ms; ağırlık yükleme %d ms; işlemci %d".format(
            yin, sw, mn, tamYin, tamSw, agirlik, Runtime.getRuntime().availableProcessors()))
    }
}
