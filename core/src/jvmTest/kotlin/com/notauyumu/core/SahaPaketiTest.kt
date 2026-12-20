package com.notauyumu.core

import com.notauyumu.core.hata.HataAnalizi
import com.notauyumu.core.hata.HataBilgisi
import com.notauyumu.core.hata.HataPaketi
import com.notauyumu.core.hata.KayitSesi
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * EK3 X0: sahadan gelen hata paketlerinin gerileme tabanı. `scripts/hata_paketi_ac.sh` paketleri
 * `testdata-ozel/saha/<paket>/` altına açar (git dışı; klasör yoksa ya da boşsa test atlanır). Her paket için:
 *  - `analiz.json` okunur; nota listesinden parti ve ölçüler kurulur, paketteki karelerle puan yeniden hesaplanır;
 *  - `kayit.wav` varsa çekirdek perde zinciriyle (PitchTracker, uygulamayla aynı ayarlar) kareler yeniden çıkarılır ve
 *    aynı notalarla puanlanır.
 * Sonuç `build/saha/saha-tablosu.tsv`'ye yazılır. Şimdilik yalnız çökmeme ve okunabilirlik denetlenir; düzeltmeler
 * geldikçe beklenen sonuçlar bu tabloya bağlanır.
 */
class SahaPaketiTest {
    /** SAHA_KLASORU ortam değişkeni (betikle aynı) ya da depodaki testdata-ozel/saha. */
    private fun sahaKlasoru(): File? =
        listOfNotNull(System.getenv("SAHA_KLASORU")?.let(::File), File("../testdata-ozel/saha"), File("testdata-ozel/saha")).firstOrNull { it.isDirectory }

    @Test
    fun sahaPaketleriOkunurVeYenidenPuanlanir() {
        val saha = sahaKlasoru()
        val paketler = saha?.listFiles { f -> f.isDirectory && File(f, HataPaketi.HATA).isFile }?.sortedBy { it.name }.orEmpty()
        assumeTrue("testdata-ozel/saha yok ya da boş: atlandı", paketler.isNotEmpty())
        val satirlar = mutableListOf(listOf("paket", "platform", "eser", "parti", "sorun", "not", "kare", "genel_paket", "genel_yeniden",
            "degerlendirilen", "kirmizi_nota", "gri_nota", "nota", "ses_sn", "kare_wav", "genel_wav", "sesli_oran_wav").joinToString("\t"))
        for (p in paketler) {
            val bilgi = HataBilgisi.oku(File(p, HataPaketi.HATA).readText())
            val analiz = HataAnalizi.oku(File(p, HataPaketi.ANALIZ).readText())
            val (parti, olculer) = partiVeOlculer(analiz)
            val ayar = ScoringSettings.toleransla(sayi(bilgi.ayarlar["toleransCent"]) ?: 25.0)
                .copy(forgiveOctave = bilgi.ayarlar["oktavAffet"] == true)
            val bas = sayi(analiz.ek["baslangicSn"]) ?: olculer.firstOrNull()?.startSec ?: 0.0
            val son = sayi(analiz.ek["bitisSn"]) ?: sayi(analiz.ek["bitisAni"]) ?: olculer.lastOrNull()?.endSec ?: 0.0
            val kareler = analiz.kareler.map { PitchSample(it.t, it.midi, it.guvenilir) }
            val yeniden = if (parti.notes.isEmpty()) null else Scorer.evaluate(parti, olculer, kareler, ayar, bas, son)

            val wav = File(p, HataPaketi.KAYIT)
            var sesSn = ""; var kareWav = ""; var genelWav = ""; var sesliWav = ""
            if (wav.isFile) {
                val (pcm, hiz) = HataPaketi.wavOku(wav.readBytes())
                val baslangic = bilgi.kayit?.baslangicSn ?: 0.0
                // kayit.baslangicSn ilk örneğin eser zamanıdır (gecikme telafisi uygulanmış)
                val wavKare = perdeKareleri(pcm, hiz, baslangic)
                sesSn = f(pcm.size.toDouble() / hiz)
                kareWav = wavKare.size.toString()
                sesliWav = f(wavKare.count { it.midi != null }.toDouble() / wavKare.size.coerceAtLeast(1))
                if (parti.notes.isNotEmpty()) genelWav = f(Scorer.evaluate(parti, olculer, wavKare, ayar, bas, son).overall)
            }
            satirlar += listOf(p.name, bilgi.platform, bilgi.eserBaslik, bilgi.partiAdi, bilgi.sorun ?: "", (bilgi.not ?: "").replace(Regex("\\s+"), " "),
                analiz.kareler.size.toString(), f(analiz.genel), yeniden?.let { f(it.overall) } ?: "", f(analiz.degerlendirilenOran),
                // V1/V5: "doğru söyledim, kırmızı çıktı" paketlerinde haksız kırmızının sayısı (yeniden puanlamadan)
                yeniden?.notes?.count { it.evaluated && it.accuracy < 0.5 }?.toString() ?: "", yeniden?.notes?.count { !it.evaluated }?.toString() ?: "",
                yeniden?.notes?.size?.toString() ?: "",
                sesSn, kareWav, genelWav, sesliWav).joinToString("\t")
        }
        val cikti = File("build/saha").apply { mkdirs() }
        File(cikti, "saha-tablosu.tsv").writeText(satirlar.joinToString("\n") + "\n")
        println(satirlar.joinToString("\n"))
        assertEquals(paketler.size + 1, satirlar.size)
    }

    /** Çekirdeğin yazdığı ZIP standart okuyucuyla açılır (Android ve paylaşım hedefleri java.util.zip kullanır). */
    @Test
    fun cekirdekZipiStandartOkuyucuylaAcilir() {
        val notalar = listOf(Note(57, 0.0, 1.0, 1, null, 1), Note(59, 1.0, 1.0, 1, null, 2))
        val parti = VoiceLine("b", "Bas", "Bas", notalar)
        val olcu = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0, 1.0), 2.0))
        val kareler = (0 until 200).map { PitchSample(it * 0.01, if (it < 100) 57.0 else 59.2) }
        val r = Scorer.evaluate(parti, olcu, kareler, ScoringSettings())
        val bilgi = HataBilgisi("1", 1, "android", "jvm", "2026-12-03T10:00:00", "E", "e", "b", "Bas", 1, 1, "1", "1", emptyMap(), null, onay = true)
        val pcm = ShortArray(22050) { (kotlin.math.sin(2 * Math.PI * 220 * it / 22050.0) * 8000).toInt().toShort() }
        val zip = HataPaketi.paketle(bilgi, HataAnalizi.kur(kareler, r), KayitSesi(pcm, 22050, 0.0))
        // Betik ve saha testi için örnek paket (build altında; git dışı)
        File("build/saha-ornek").apply { mkdirs() }.resolve(HataPaketi.dosyaAdi(bilgi.tarih)).writeBytes(zip)
        val okunan = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(zip)).use { z -> while (true) { val e = z.nextEntry ?: break; okunan[e.name] = z.readBytes() } }
        assertEquals(listOf("hata.json", "analiz.json", "kayit.wav"), okunan.keys.toList())
        java.util.zip.ZipFile(File.createTempFile("hata", ".zip").apply { writeBytes(zip); deleteOnExit() }).use { assertEquals(3, it.size()) }
        // Yeniden analiz yolu: WAV'dan çıkan kareler 220 Hz (La3 = 57) bulur
        val (geri, hiz) = HataPaketi.wavOku(okunan.getValue("kayit.wav"))
        val k = perdeKareleri(geri, hiz, 0.0).mapNotNull { it.midi }
        assertTrue(k.isNotEmpty() && k.all { kotlin.math.abs(it - 57.0) < 0.2 }, "WAV perdesi: ${k.take(5)}")
    }

    private fun sayi(v: Any?): Double? = (v as? Number)?.toDouble()
    private fun f(d: Double) = String.format(Locale.ROOT, "%.3f", d)

    /** Paketteki nota listesinden parti ve ölçüler (ölçü sınırları notalardan; ölçüde nota yoksa ölçü atlanır). */
    private fun partiVeOlculer(a: HataAnalizi): Pair<VoiceLine, List<Measure>> {
        val notalar = a.notalar.mapIndexed { i, n -> Note(n.midi, n.basSn, n.sureSn, n.olcu, null, if (n.grup >= 0) n.grup else 100_000 + i) }
        val olculer = a.notalar.groupBy { it.olcu }.toSortedMap().map { (sira, ns) ->
            val bas = ns.minOf { it.basSn }; val son = ns.maxOf { it.basSn + it.sureSn }
            Measure(sira, a.olculer.firstOrNull { it.sira == sira }?.etiket ?: sira.toString(), bas, son, listOf(bas))
        }
        return VoiceLine("saha", "saha", "saha", notalar) to olculer
    }

    /** Uygulamanın perde zinciri (PitchTracker: YIN, güven eşiği, medyan süzgeci); zaman pencerenin ortası, eser zamanı. */
    private fun perdeKareleri(pcm: ShortArray, hiz: Int, baslangicSn: Double): List<PitchSample> {
        val t = PitchTracker(hiz)
        val out = ArrayList<PitchSample>()
        val blok = 2048
        var i = 0
        while (i < pcm.size) {
            val n = minOf(blok, pcm.size - i)
            val r = t.push(FloatArray(n) { pcm[i + it] / 32768f })
            for (j in r.indices step 2) out += PitchSample(baslangicSn + r[j] / hiz - t.windowSec / 2, r[j + 1].takeIf { !it.isNaN() })
            i += n
        }
        return out
    }
}
