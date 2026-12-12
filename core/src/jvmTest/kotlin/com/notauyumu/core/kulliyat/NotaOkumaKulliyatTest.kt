package com.notauyumu.core.kulliyat

import com.notauyumu.core.OmrBagOlcumTest
import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.FormIsaretBulucu
import com.notauyumu.core.omr.GrayImage
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.omr.SozOkuyucu
import com.notauyumu.core.omr.TempoIsaretOkuyucu
import com.notauyumu.core.omr.TempoRakamTanici
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * v4.3 (GOREV-7 §7.1, §7.2) ölçüm dökümü; ön-kayıt `docs/olcumler/v43-onkayit.md`. Külliyatın gravür sayfaları OMR
 * hattıyla (homr önbellekli) ve isteğe bağlı yerel Tesseract'la okunur; okunan tempo işaretleri, ölçü zamanları ve
 * hatların [ölçü, midi, hece] dizileri JSON'a yazılır. Puanlama `scripts/v43_olc.py` (doğru: bilgi.json, nota.json).
 *
 * Ortam: NOTA_OKUMA=1, KULLIYAT_KUME=dev|test, NOTA_YARI=egitim|dis|hepsi (ad sırasında çift/tek indeks),
 * NOTA_TEMPO=T0|T1|T2|T3|T4|T5|T6|T7 (v6, K-094)|R1|R2|R3 ve R1Y|R2Y|R3Y (K-095)|D1…D3 ve D1Y…D3Y (K-096), NOTA_SOZ=yok|S0|S1|S2|S3, NOTA_SINIR=N, KULLIYAT_IS=iş parçacığı,
 * NOTA_PORTE=P0|P1|P2|P3 (K-097 porte bulma yedekleri; P0 bugünkü).
 * Çıktı: <külliyat>/sonuc/<küme>/v43/<tempo>[+<porte>]-<söz>-<yarı>.json (parça başına KulliyatOmrTest nota akışı
 * ölçütleri "omr" altında). Gerçek eser: NOTA_GERCEK=1 (cikti/sayfalar).
 */
class NotaOkumaKulliyatTest {
    @Test
    fun notaOkuma() {
        if (System.getenv("NOTA_OKUMA") != "1") return
        val tempo = System.getenv("NOTA_TEMPO") ?: "T0"
        val soz = System.getenv("NOTA_SOZ") ?: "yok"
        val sozEtiket = soz + (if (System.getenv("NOTA_S4") == "1") "+S4" else "") + (if (System.getenv("NOTA_S5") == "1") "+S5" else "")
        val yari = System.getenv("NOTA_YARI") ?: "egitim"
        // K-097: porte bulma yöntemi (P0 = bugünkü); P0 dışındakiler çıktı adında "+Pn" eki alır
        val porte = System.getenv("NOTA_PORTE") ?: "P0"
        porteYontemi(porte)
        val etiket = tempo + (if (porte != "P0") "+$porte" else "")
        val gercek = System.getenv("NOTA_GERCEK") == "1"
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.exists() }
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
        val ocrOnbellek = File(ozel, "onbellek/v43-ocr").apply { mkdirs() }
        SozOkuyucu.heceDenetimi = soz == "S2" // S2 eğitimde tutmadı (Y-142); S3 S1 üstüne
        SozOkuyucu.uzatmaMelizma = soz == "S3"
        // S4: NOTA_SOZ_TABAN (S0…S3) üstüne kapalı porte iki ses hecesi
        SozOkuyucu.kapaliIkiSes = System.getenv("NOTA_S4") == "1"
        SozOkuyucu.kitaEnSecimi = System.getenv("NOTA_S5") == "1"
        val sozOkuyucu: SozOkuyucu.HeceOkuyucu? = when (soz) {
            "S0" -> Hece(ocrOnbellek, "tur", satirKipi = false)
            "S1", "S2", "S3" -> Hece(ocrOnbellek, "tur+ita+lat+eng+fra", satirKipi = true)
            else -> null
        }
        // K-095: R1…R3 = T7 + kendi tanıyıcı (birleşik); "Y" son ekli (R1Y…) = yalnız kendi tanıyıcı (Tesseract'sız yol)
        // K-096: D1…D3 (ve D1Y…D3Y) = R3 üstüne düşük çözünürlük / fotoğraf yöntemleri (v6-dusuk-onkayit.md)
        val dYontem = tempo.startsWith("D")
        val dNo = if (dYontem) tempo.removeSuffix("Y").drop(1).toIntOrNull() ?: 0 else 0
        val rYontem = tempo.startsWith("R") || dYontem
        val tesseractsiz = rYontem && tempo.endsWith("Y")
        TempoIsaretOkuyucu.bitisikSayi = tempo == "T3" || tempo == "T4"
        TempoIsaretOkuyucu.egimBant = tempo == "T5" || tempo == "T6" || tempo == "T7" || rYontem
        TempoIsaretOkuyucu.ikiBant = tempo == "T7" || rYontem
        TempoIsaretOkuyucu.rakamTanici = rYontem
        TempoIsaretOkuyucu.sozcukSablon = rYontem && (dYontem || tempo.removeSuffix("Y") in setOf("R2", "R3"))
        val r3 = rYontem && (dYontem || tempo.removeSuffix("Y") == "R3")
        TempoRakamTanici.notaBagimsizBas = dNo >= 1
        TempoIsaretOkuyucu.genisBolge = dNo >= 2
        TempoIsaretOkuyucu.genisSayfaBasi = dNo >= 3
        TempoRakamTanici.bulanikSigma = if (r3) listOf(0.0, 1.0, 1.8) else listOf(0.0)
        TempoRakamTanici.esikEsit = if (r3) 0.65 else 0.55
        TempoRakamTanici.esikRakam = if (r3) 0.65 else 0.55
        TempoRakamTanici.esikUcuncu = if (r3) 0.7 else 0.65
        TempoIsaretOkuyucu.satirMetin = if (tempo == "T6" || tempo == "T7" || (rYontem && !tesseractsiz)) Tsv(ocrOnbellek, "eng+ita", "7") else null
        val tempoMetin0 = when {
            tesseractsiz -> FormIsaretBulucu.MetinOkuyucu { emptyList() }
            tempo in setOf("T1", "T2", "T4", "T5", "T6", "T7") || rYontem -> Tsv(ocrOnbellek, "eng+ita", "11")
            tempo == "T3" -> Tsv(ocrOnbellek, "eng+ita", "11", hedefBoy = 168)
            else -> null
        }
        // Tanı (yalnız eğitim yarısında kullanılır): NOTA_BANT_DIZIN verilirse her tempo bandı PNG olarak yazılır
        val bantDizin = System.getenv("NOTA_BANT_DIZIN")?.let { File(it).apply { mkdirs() } }
        val tempoMetin = if (bantDizin == null || tempoMetin0 == null) tempoMetin0 else FormIsaretBulucu.MetinOkuyucu { img ->
            val ad = ozet(img.pixels.joinToString(",") { it.toString() } + "${img.width}")
            yaz(img, File(bantDizin, "$ad.png")); TempoIsaretOkuyucu.ayrinti?.invoke("bant $ad"); tempoMetin0.oku(img)
        }
        val rakam = if (tempo == "T2") Rakam(ocrOnbellek) else null

        val girdiler: List<Pair<String, List<File>>>
        val cikis: File
        val parcaDizini = HashMap<String, File>()
        if (gercek) {
            girdiler = listOf("Bisiklet_SSATB", "k_z_lc_klar_oldu_mu_1").map { ad ->
                ad to File(ozel, "cikti/sayfalar/$ad").listFiles { x -> x.extension == "png" }!!.sorted()
            }
            cikis = File(ozel, "cikti/v43/$etiket-$sozEtiket-gercek.json")
        } else {
            val kok = KulliyatVeri.kok() ?: return
            val kume = KulliyatVeri.kume()
            val hepsi = KulliyatVeri.parcalar(kok, kume).filter { File(it, "gravur/sayfa-1.png").exists() }.sortedBy { it.name }
            val secili = when (yari) { "egitim" -> hepsi.filterIndexed { i, _ -> i % 2 == 0 }; "dis" -> hepsi.filterIndexed { i, _ -> i % 2 == 1 }; else -> hepsi }
                .let { l -> System.getenv("NOTA_SINIR")?.toIntOrNull()?.let { l.take(it) } ?: l }
                .let { l -> System.getenv("NOTA_PARCA")?.split(',')?.toSet()?.let { k -> l.filter { it.name in k } } ?: l }
            secili.forEach { parcaDizini[it.name] = it }
            girdiler = secili.map { p -> p.name to File(p, "gravur").listFiles { x -> x.name.startsWith("sayfa-") }!!.sortedBy { it.name.filter(Char::isDigit).toInt() } }
            cikis = File(kok, "sonuc/$kume/v43/$etiket-$sozEtiket-$yari" + (if (System.getenv("NOTA_PARCA") != null || System.getenv("NOTA_SINIR") != null) "-deneme" else "") + ".json")
        }
        cikis.parentFile.mkdirs()
        if (System.getenv("NOTA_AYRINTI") == "1") { TempoIsaretOkuyucu.ayrinti = { println("TEMPO| $it") }; TempoRakamTanici.ayrinti = { println("TEMPO| $it") }; SozOkuyucu.ayrinti = { println("SOZ| $it") } }
        val t0 = System.nanoTime()
        val satirlar = ArrayList<Map<String, Any?>>()
        HomrModel(f("encoder.onnx"), f("decoder.onnx")).use { m ->
            val onb = OmrBagOlcumTest.onbellekli(File(ozel, "onbellek/v43-homr"), m)
            val kilit = Any()
            val okuyucu = OmrPipeline.Reader { img -> synchronized(kilit) { onb.read(img) } }
            KulliyatVeri.paralelSirali(girdiler, { (ad, sayfalar) ->
                runCatching {
                    OmrPipeline.oku(ad, sayfalar.size, { loadGray(sayfalar[it]) }, okuyucu, soz = sozOkuyucu, tempoMetin = tempoMetin, rakam = rakam)
                }
            }) { (ad, _), r ->
                val s = r.getOrNull()
                if (s == null) { satirlar += linkedMapOf("parca" to ad, "hata" to (r.exceptionOrNull()?.message ?: "?")); println("V43 $ad HATA"); return@paralelSirali }
                val sc = s.score
                // K-097: KulliyatOmrTest'in nota akışı ölçütleri (aynı tanımlar: karsilastir, formAyni)
                val omr = parcaDizini[ad]?.let { d ->
                    val dogru = KulliyatVeri.skor(d)
                    val k = KulliyatOmrTest.karsilastir(dogru, sc)
                    linkedMapOf("benzerlik" to k.benzerlik, "parti" to k.partiDogru, "piyano" to (dogru.hasAccompaniment == sc.hasAccompaniment),
                        "form" to KulliyatOmrTest.formAyni(dogru.form, sc.form), "formlu" to (dogru.form != null && !dogru.form!!.bos),
                        "bag_ayni" to k.bagAyni, "bag_toplam" to k.bagToplam, "bag_gercek" to k.bagGercek, "bag_bulunan" to k.bagBulunan)
                }
                satirlar += linkedMapOf(
                    "parca" to ad,
                    "tempolar" to s.tempoIsaretleri.map { linkedMapOf("tur" to it.tur.name, "olcu" to it.olcu, "bpm" to it.bpm, "metin" to it.metin) },
                    "tempo_bpm" to sc.tempoBpm,
                    "olculer" to sc.measures.map { listOf(it.quarters, it.startSec, it.endSec) },
                    "hatlar" to sc.lines.filter { !it.accompaniment }.map { l -> linkedMapOf("id" to l.id, "ad" to l.name, "notalar" to l.notes.map { listOf(it.measureIndex, it.midi, it.lyric) }) },
                    "nota_ozet" to ozet(sc.lines.joinToString("|") { l -> l.notes.joinToString(",") { "${it.measureIndex}:${it.midi}" } }),
                    "omr" to omr,
                )
                println("V43 $ad tempo=${s.tempoIsaretleri.size} hece=${sc.lines.sumOf { l -> l.notes.count { it.lyric != null } }}")
            }
        }
        cikis.writeText(Json.write(linkedMapOf("tempo" to tempo, "porte" to porte, "soz" to sozEtiket, "yari" to yari, "sure_sn" to (System.nanoTime() - t0) / 1e9, "parcalar" to satirlar)))
        println("V43 bitti: ${satirlar.size} parça, ${"%.0f".format((System.nanoTime() - t0) / 1e9)} sn → $cikis")
    }

    companion object {
        /** K-097: porte bulma yöntemi (v6-porte-onkayit.md); P0 = bugünkü porte bulucu (bayraklar kapalı). */
        /** P0…P3 (K-097); S1…S2 (K-100) = P3 + sistem gruplaması yöntemleri (`v6-sistem-onkayit.md`). */
        fun porteYontemi(y: String) {
            val s = y.startsWith("S")
            val no = if (s) 3 else y.drop(1).toIntOrNull() ?: 0
            val sNo = if (s) y.drop(1).toIntOrNull() ?: 0 else 0
            com.notauyumu.core.omr.StaffFinder.yedekKoyulastirma = no >= 1
            com.notauyumu.core.omr.StaffFinder.yedekEgim = no >= 2
            com.notauyumu.core.omr.StaffFinder.yedekSistemEgim = no >= 3
            com.notauyumu.core.omr.StaffFinder.sistemSolBas = sNo >= 1
            com.notauyumu.core.omr.StaffFinder.sistemPerspektif = sNo >= 2
        }

        fun ozet(s: String): String = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)

        /** Tesseract komut satırı, disk önbellekli (görüntü + argüman özeti). Küçük kırpıntı [hedefBoy] piksele büyütülür. */
        fun tesseract(onbellek: File, img: GrayImage, args: List<String>, hedefBoy: Int = 0): Pair<String, Double> {
            val k = if (hedefBoy > 0) maxOf(1.0, hedefBoy.toDouble() / maxOf(1, img.height)) else 1.0
            val b = if (k > 1.0) img.resized((img.width * k).toInt().coerceAtLeast(1), (img.height * k).toInt().coerceAtLeast(1)) else img
            val pad = 16
            val md = MessageDigest.getInstance("SHA-1")
            md.update(b.pixels); md.update("${b.width}x${b.height}|${args.joinToString(" ")}".toByteArray())
            val anahtar = md.digest().joinToString("") { "%02x".format(it) }
            val f = File(onbellek, "${anahtar.take(2)}/$anahtar.txt")
            if (f.exists()) return f.readText() to k
            val bi = java.awt.image.BufferedImage(b.width + 2 * pad, b.height + 2 * pad, java.awt.image.BufferedImage.TYPE_BYTE_GRAY)
            for (y in 0 until bi.height) for (x in 0 until bi.width) {
                val sx = x - pad; val sy = y - pad
                bi.raster.setSample(x, y, 0, if (sx < 0 || sy < 0 || sx >= b.width || sy >= b.height) 255 else b[sx, sy])
            }
            val tmp = File.createTempFile("v43", ".png"); javax.imageio.ImageIO.write(bi, "png", tmp)
            val out = try {
                val pb = ProcessBuilder(listOf("tesseract", tmp.path, "stdout") + args).redirectError(ProcessBuilder.Redirect.DISCARD)
                pb.environment()["OMP_THREAD_LIMIT"] = "1"
                val p = pb.start(); val o = p.inputStream.bufferedReader().readText(); p.waitFor(); o
            } catch (e: Exception) { "" } finally { tmp.delete() }
            f.parentFile.mkdirs(); f.writeText(out)
            return out to k
        }

        fun yaz(img: GrayImage, f: File) {
            val bi = java.awt.image.BufferedImage(img.width, img.height, java.awt.image.BufferedImage.TYPE_BYTE_GRAY)
            for (y in 0 until img.height) for (x in 0 until img.width) bi.raster.setSample(x, y, 0, img[x, y])
            javax.imageio.ImageIO.write(bi, "png", f)
        }

        /** TSV çıktısından sözcükler (kırpıntı koordinatında; büyütme ve kenar geri alınır). */
        fun kelimeler(tsv: String, k: Double, enAzGuven: Double = 30.0): List<FormIsaretBulucu.Kelime> = tsv.lines().drop(1).mapNotNull { l ->
            val c = l.split('\t'); if (c.size < 12) return@mapNotNull null
            val conf = c[10].toDoubleOrNull() ?: -1.0; val t = c[11].trim()
            if (t.isEmpty() || conf < enAzGuven) null
            else {
                fun g(v: String) = ((v.toInt() - 16) / k).toInt()
                FormIsaretBulucu.Kelime(t, g(c[6]), g(c[7]), g(c[6]) + (c[8].toInt() / k).toInt(), g(c[7]) + (c[9].toInt() / k).toInt())
            }
        }
    }

    /** Tempo bandı: seyrek metin kipi (psm 11) TSV. */
    class Tsv(private val onbellek: File, private val dil: String, private val psm: String, private val hedefBoy: Int = 0) : FormIsaretBulucu.MetinOkuyucu {
        override fun oku(img: GrayImage): List<FormIsaretBulucu.Kelime> {
            val (o, k) = tesseract(onbellek, img, listOf("-l", dil, "--psm", psm, "tsv"), hedefBoy = hedefBoy)
            return kelimeler(o, k)
        }
    }

    /** T2: yalnız rakam, tek satır. */
    class Rakam(private val onbellek: File) : TempoIsaretOkuyucu.RakamOkuyucu {
        override fun oku(img: GrayImage): String =
            tesseract(onbellek, img, listOf("-l", "eng", "--psm", "7", "-c", "tessedit_char_whitelist=0123456789"), hedefBoy = 48).first.trim()
    }

    /** Söz: S0 tek hece kipi (G5 TesseractHece ile aynı çağrı), S1+ satır kipi (psm 7 TSV) + tek hece yedeği. */
    class Hece(private val onbellek: File, private val dil: String, private val satirKipi: Boolean) : SozOkuyucu.HeceOkuyucu {
        override fun hecele(metin: String): List<String> = SozOkuyucu.turkceHecele(metin)

        override fun oku(img: GrayImage): String =
            tesseract(onbellek, img, listOf("-l", dil, "--psm", if (img.width < 0.9 * img.height) "10" else "8"), hedefBoy = 64).first.trim().replace(Regex("\\s+"), "")

        override fun satir(img: GrayImage): List<FormIsaretBulucu.Kelime>? {
            if (!satirKipi) return null
            val (o, k) = tesseract(onbellek, img, listOf("-l", dil, "--psm", "7", "tsv"), hedefBoy = 64)
            return kelimeler(o, k, enAzGuven = 0.0)
        }
    }
}
