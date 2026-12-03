package com.notauyumu.core.ice

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.paket.ScoreCodec
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/**
 * EK2 E1: bozuk ve alakasız girdi külliyatı. Tamamen sentetik (telifsiz); her girdi çalışma anında üretilir, depoya
 * dosya olarak girmez. JVM testleri, Robolectric testleri ve Android enstrümantasyon testi aynı listeyi kullanır.
 * 1 GB'lık boş dosya bayt dizisi olarak tutulamayacağı için burada yok; testler onu seyrek dosya olarak üretir.
 */
object BozukKulliyat {
    /** [ad]: test raporundaki ad; [uzanti]: dosyanın taşıyacağı uzantı (çoğu kez yanıltıcı); [beklenen]: beklenen ret kodu. */
    class Girdi(val ad: String, val uzanti: String, val beklenen: IceHataKodu?, val uret: () -> ByteArray)

    /** Geçerli, tek eserli küçük Koro Paketi (gerileme denetimi ve mutasyon tohumu). */
    fun gecerliPaket(baslik: String = "Deneme Paketi", eserSayisi: Int = 1): ByteArray {
        val files = LinkedHashMap<String, ByteArray>()
        val eserler = (0 until eserSayisi).map { i ->
            val s = kucukEser("Deneme Eseri ${i + 1}")
            val yol = "eserler/${i + 1}/nota.json"
            files[yol] = ScoreCodec.encode(s).encodeToByteArray()
            PaketEser("deneme-${i + 1}", s.title, null, s.tempoBpm, s.lines.map { it.name }, yol)
        }
        return PaketZip.toBytes(PaketManifest(baslik, eserler), files)
    }

    fun kucukEser(baslik: String): Score {
        val olculer = (0 until 4).map { i -> Measure(i + 1, "${i + 1}", i * 2.0, i * 2.0 + 2.0, listOf(i * 2.0, i * 2.0 + 0.5, i * 2.0 + 1.0, i * 2.0 + 1.5), 4.0) }
        fun hat(id: String, ad: String, kok: Int) = VoiceLine(id, ad, ad, (0 until 16).map { k ->
            Note(kok + listOf(0, 2, 4, 5)[k % 4], k * 0.5, 0.5, k / 4 + 1, chordGroup = k)
        })
        return Score(baslik, null, listOf(hat("S", "Soprano", 67), hat("A", "Alto", 62)), olculer, 120.0)
    }

    /** Elle yazılmış en küçük MusicXML (geçerli). */
    val GECERLI_MUSICXML = """<?xml version="1.0" encoding="UTF-8"?>
<score-partwise version="3.1"><part-list><score-part id="P1"><part-name>Soprano</part-name></score-part></part-list>
<part id="P1"><measure number="1"><attributes><divisions>1</divisions><time><beats>4</beats><beat-type>4</beat-type></time></attributes>
<note><pitch><step>C</step><octave>5</octave></pitch><duration>4</duration><voice>1</voice></note></measure></part></score-partwise>""".encodeToByteArray()

    fun zip(vararg dosyalar: Pair<String, ByteArray>, sikistir: Boolean = true): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            for ((ad, veri) in dosyalar) {
                val e = ZipEntry(ad)
                if (!sikistir) {
                    e.method = ZipEntry.STORED; e.size = veri.size.toLong(); e.compressedSize = veri.size.toLong()
                    e.crc = CRC32().also { it.update(veri) }.value
                }
                z.putNextEntry(e); z.write(veri); z.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    /** [mb] MB sıfırı tek girdide sıkıştırır (zip bombası); bellekte bütün açık hâl tutulmaz. */
    fun zipBombasi(mb: Int, adlar: List<String> = listOf("eserler/1/nota.json"), manifest: Boolean = true): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.setLevel(Deflater.BEST_COMPRESSION)
            if (manifest) { z.putNextEntry(ZipEntry("paket.json")); z.write(manifestMetni().encodeToByteArray()); z.closeEntry() }
            val sifir = ByteArray(1 shl 20)
            for (ad in adlar) {
                z.putNextEntry(ZipEntry(ad))
                repeat(mb) { z.write(sifir) }
                z.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    fun manifestMetni(surum: Int = 1, bicim: String = "nota-uyumu-koro-paketi", eserler: String? = null): String =
        """{"bicim":"$bicim","surum":$surum,"baslik":"Deneme","eserler":${eserler ?: """[{"id":"e1","baslik":"Eser","tempo":90,"sesGruplari":["Soprano"],"nota":"eserler/1/nota.json","sesler":[],"sayfalar":[]}]"""}}"""

    private fun rastgele(n: Int, tohum: Int) = Random(tohum).nextBytes(n)

    private val NOTA = ScoreCodec.encode(kucukEser("Eser")).encodeToByteArray()

    private fun paketManifestle(m: String, nota: ByteArray = NOTA) = zip("paket.json" to m.encodeToByteArray(), "eserler/1/nota.json" to nota)

    /** Bilinen sihirli baytlarla başlayan, gerisi rastgele dosya. */
    private fun basliklı(bas: ByteArray, n: Int = 4096, tohum: Int = 7) = bas + rastgele(n, tohum)

    val PDF = ("%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[]/Count 0>>endobj\n" +
        "trailer<</Root 1 0 R>>\n%%EOF\n").encodeToByteArray()
    val JPEG = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 16) + "JFIF".encodeToByteArray() + rastgele(2048, 3)
    val PNG = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10) + rastgele(1024, 4)

    fun girdiler(): List<Girdi> = listOf(
        Girdi("0 bayt", "notauyumu", IceHataKodu.BOS_DOSYA) { ByteArray(0) },
        Girdi("rastgele bayt", "notauyumu", IceHataKodu.YANLIS_TUR) { rastgele(64 * 1024, 1) },
        Girdi("PK ile başlayan rastgele", "notauyumu", IceHataKodu.ZIP_KESIK) { byteArrayOf(0x50, 0x4b, 3, 4) + rastgele(8192, 2) },
        Girdi("PDF (.notauyumu uzantılı)", "notauyumu", IceHataKodu.YANLIS_TUR) { PDF },
        Girdi("PDF", "pdf", IceHataKodu.YANLIS_TUR) { PDF },
        Girdi("JPG", "jpg", IceHataKodu.YANLIS_TUR) { JPEG },
        Girdi("PNG", "png", IceHataKodu.YANLIS_TUR) { PNG },
        Girdi("MP3 (ID3)", "mp3", IceHataKodu.YANLIS_TUR) { basliklı("ID3".encodeToByteArray() + byteArrayOf(3, 0, 0, 0, 0, 0, 0)) },
        Girdi("WAV", "wav", IceHataKodu.YANLIS_TUR) { basliklı("RIFF".encodeToByteArray() + byteArrayOf(0, 0, 0, 0) + "WAVEfmt ".encodeToByteArray()) },
        Girdi("M4A", "m4a", IceHataKodu.YANLIS_TUR) { basliklı(byteArrayOf(0, 0, 0, 0x20) + "ftypM4A ".encodeToByteArray()) },
        Girdi("MP4 video", "mp4", IceHataKodu.YANLIS_TUR) { basliklı(byteArrayOf(0, 0, 0, 0x20) + "ftypisom".encodeToByteArray()) },
        Girdi("OGG", "ogg", IceHataKodu.YANLIS_TUR) { basliklı("OggS".encodeToByteArray()) },
        Girdi("FLAC", "flac", IceHataKodu.YANLIS_TUR) { basliklı("fLaC".encodeToByteArray()) },
        Girdi("APK", "apk", IceHataKodu.YANLIS_TUR) { zip("AndroidManifest.xml" to rastgele(512, 5), "classes.dex" to ("dex\n035\u0000".encodeToByteArray() + rastgele(2048, 6)), "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\n".encodeToByteArray()) },
        Girdi("başka uygulamanın ZIP'i", "zip", IceHataKodu.PAKET_DEGIL) { zip("okubeni.txt" to "merhaba".encodeToByteArray(), "veri/tablo.csv" to "a,b\n1,2\n".encodeToByteArray()) },
        Girdi("Word belgesi (docx)", "notauyumu", IceHataKodu.YANLIS_TUR) { zip("[Content_Types].xml" to "<Types/>".encodeToByteArray(), "word/document.xml" to "<w:document/>".encodeToByteArray()) },
        Girdi("kesik ZIP (yarım inmiş paket)", "notauyumu", IceHataKodu.ZIP_KESIK) { gecerliPaket(eserSayisi = 3).let { it.copyOf(it.size * 6 / 10) } },
        Girdi("yol aşımlı ZIP (../)", "notauyumu", IceHataKodu.ZIP_YOL_ASIMI) { zip("paket.json" to manifestMetni().encodeToByteArray(), "eserler/1/nota.json" to NOTA, "../../disari.txt" to "x".encodeToByteArray()) },
        Girdi("mutlak yollu ZIP", "notauyumu", IceHataKodu.ZIP_YOL_ASIMI) { zip("paket.json" to manifestMetni().encodeToByteArray(), "eserler/1/nota.json" to NOTA, "/data/disari.txt" to "x".encodeToByteArray()) },
        Girdi("manifestte yol aşımı", "notauyumu", IceHataKodu.ZIP_YOL_ASIMI) { paketManifestle(manifestMetni(eserler = """[{"id":"e1","nota":"../nota.json","sesler":[]}]""")) },
        Girdi("zip bombası (64 MB sıfır)", "notauyumu", IceHataKodu.ZIP_BOMBASI) { zipBombasi(64) },
        Girdi("çok dosyalı ZIP (5000)", "notauyumu", IceHataKodu.ZIP_COK_DOSYA) { zip(*(arrayOf("paket.json" to manifestMetni().encodeToByteArray(), "eserler/1/nota.json" to NOTA) + (0 until 5000).map { "d/$it.txt" to ByteArray(1) })) },
        Girdi("bozuk JSON manifest", "notauyumu", IceHataKodu.MANIFEST_BOZUK) { paketManifestle("""{"bicim":"nota-uyumu-koro-paketi","surum":1,"eserler":[{"id":""") },
        Girdi("manifest yanlış yapı (eserler sayı)", "notauyumu", IceHataKodu.MANIFEST_BOZUK) { paketManifestle(manifestMetni(eserler = "[1,2,3]")) },
        Girdi("manifest çok derin iç içe", "notauyumu", IceHataKodu.MANIFEST_BOZUK) { paketManifestle("[".repeat(200_000)) },
        Girdi("manifest başka biçim", "notauyumu", IceHataKodu.PAKET_DEGIL) { paketManifestle(manifestMetni(bicim = "baska-uygulama")) },
        Girdi("gelecek sürüm manifesti", "notauyumu", IceHataKodu.SURUM_YENI) { paketManifestle(manifestMetni(surum = 99)) },
        Girdi("sürüm 0 manifesti", "notauyumu", IceHataKodu.MANIFEST_BOZUK) { paketManifestle(manifestMetni(surum = 0)) },
        Girdi("eser yok", "notauyumu", IceHataKodu.PAKETTE_ESER_YOK) { paketManifestle(manifestMetni(eserler = "[]")) },
        Girdi("nota dosyası eksik", "notauyumu", IceHataKodu.NOTA_BOZUK) { zip("paket.json" to manifestMetni().encodeToByteArray()) },
        Girdi("nota.json bozuk", "notauyumu", IceHataKodu.NOTA_BOZUK) { paketManifestle(manifestMetni(), "{\"bicim\":\"nota-uyumu-nota\",\"partiler\":[{".encodeToByteArray()) },
        Girdi("nota.json yanlış yapı", "notauyumu", IceHataKodu.NOTA_BOZUK) { paketManifestle(manifestMetni(), """{"bicim":"nota-uyumu-nota","surum":1,"olculer":[1],"partiler":[{"id":"S","notalar":[["x"]]}]}""".encodeToByteArray()) },
        Girdi("nota.json çok derin", "notauyumu", IceHataKodu.NOTA_BOZUK) { paketManifestle(manifestMetni(), ("{\"a\":" ).repeat(100_000).encodeToByteArray()) },
        Girdi("ikinci eseri bozuk paket", "notauyumu", IceHataKodu.NOTA_BOZUK) {
            val m = manifestMetni(eserler = """[{"id":"e1","baslik":"Bir","nota":"eserler/1/nota.json"},{"id":"e2","baslik":"İki","nota":"eserler/2/nota.json"}]""")
            zip("paket.json" to m.encodeToByteArray(), "eserler/1/nota.json" to NOTA, "eserler/2/nota.json" to "{bozuk".encodeToByteArray())
        },
        Girdi("HTML (.musicxml uzantılı)", "musicxml", IceHataKodu.YANLIS_TUR) { "<html><body>merhaba</body></html>".encodeToByteArray() },
        Girdi("milyar gülüş XML", "musicxml", IceHataKodu.YANLIS_TUR) {
            val sb = StringBuilder("<?xml version=\"1.0\"?>\n<!DOCTYPE score-partwise [\n<!ENTITY a \"aaaaaaaaaa\">\n")
            var onceki = "a"
            for (i in 1..9) { sb.append("<!ENTITY a$i \"" + "&$onceki;".repeat(10) + "\">\n"); onceki = "a$i" }
            sb.append("]>\n<score-partwise><part-list/><part id=\"P1\"><measure><note>&$onceki;</note></measure></part></score-partwise>")
            sb.toString().encodeToByteArray()
        },
        Girdi("bozuk .mxl (ZIP içinde nota yok)", "mxl", IceHataKodu.YANLIS_TUR) { zip("META-INF/container.xml" to "<container/>".encodeToByteArray()) },
        Girdi("JSON metni (.notauyumu uzantılı)", "notauyumu", IceHataKodu.YANLIS_TUR) { manifestMetni().encodeToByteArray() },
        Girdi("UTF-16 BOM'lu çöp", "musicxml", IceHataKodu.YANLIS_TUR) { byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + rastgele(1000, 9) },
    )
}
