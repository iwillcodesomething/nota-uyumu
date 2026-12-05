package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.After
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Ek görev 3 §1: gerçek çalışma kayıtlarının içerikle eşleştirilmesi ve otomatik özeti. Yerel; telifli
 * dosyalar testdata-ozel/ altında, git dışında. GERCEK_SES=1 değilse hiçbir şey yapmaz.
 *
 * - Eserler: testdata-ozel/cikti/sayfalar/<eser>/sayfa-*.png (scripts/gercek_olcum.py hazırlar) uygulamanın OMR
 *   hattıyla okunur; sonuç testdata-ozel/cikti/skor/<eser>.json önbelleğine yazılır.
 * - Kayıtlar: testdata-ozel/ses/<kayıt> ffmpeg ile 22,05 kHz mono'ya çevrilir, Basic Pitch etkinlikleri
 *   testdata-ozel/cikti/act/<kayıt>.act önbelleğine yazılır.
 * - Her kayıt × her eser için eşleme maliyeti; en iyi eşleşmede [KayitAnalizi] özeti.
 *   Çıktı: testdata-ozel/cikti/ses-analiz.json (yalnız sayılar ve dosya adları).
 */
class GercekSesTest {
    @After fun yerelHizalamaSifirla() { com.notauyumu.core.align.ScoreAligner.yerelHizalama = true }
    private val kok = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory }

    @Test
    fun kayitlariEslestirVeOzetle() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = kok ?: return
        System.getenv("SICRAMA")?.toFloatOrNull()?.let { com.notauyumu.core.align.ScoreAligner.jumpPenalty = it }
        System.getenv("FORM_CEZA")?.toFloatOrNull()?.let { com.notauyumu.core.align.ScoreAligner.formSicramaCezasi = it }
        ortamAyarlari()
        val sesDir = File(ozel, "ses")
        val kayitlar = sesDir.listFiles { f -> f.extension.lowercase() in setOf("wav", "m4a", "mp3", "aac", "flac", "ogg") }!!.sorted()
        val yalniz = System.getenv("GERCEK_KAYIT")?.split(',')?.map { it.trim() }?.toSet()
        val eserler = eserleriOku(ozel)
        val etkinlik = kayitlar.filter { yalniz == null || it.name in yalniz }.associate { it.name to etkinlikler(ozel, it) }
        val sonuc = ArrayList<Map<String, Any?>>()
        for ((ad, act) in etkinlik) {
            val es = eserler.mapValues { (_, s) -> KayitAnalizi.eslesme(s, act) }
            val maliyet = es.mapValues { it.value?.maliyet ?: 9.0 }
            val sirali = maliyet.entries.sortedBy { it.value }
            val (enIyi, m1) = sirali.first()
            val m2 = sirali.getOrNull(1)?.value ?: 9.0
            println("SES $ad eşleşme: " + sirali.take(3).joinToString { "${it.key}=%.3f".format(it.value) })
            val o = KayitAnalizi.analiz(eserler.getValue(enIyi), act, es = es.getValue(enIyi))
            val r = linkedMapOf<String, Any?>("kayit" to ad, "sure" to BasicPitch.frameToTime(act.nFrames - 1), "eser" to enIyi,
                "maliyet" to m1, "ikinciMaliyet" to m2, "fark" to m2 - m1, "maliyetler" to maliyet)
            if (o != null) {
                val adlar = eserler.getValue(enIyi).lines.associate { it.id to it.name }
                r["tur"] = o.tur.ad
                r["partiler"] = o.partiler.map { adlar[it] }
                r["uyum"] = o.uyum.mapKeys { adlar[it.key] ?: it.key }
                r["guc"] = o.guc.mapKeys { adlar[it.key] ?: it.key }
                r["altKume"] = es.getValue(enIyi)!!.altKume.map { adlar[it] }
                r["yarimSes"] = o.yarimSes
                r["ilkOlcu"] = o.ilkOlcu; r["sonOlcu"] = o.sonOlcu; r["tamami"] = o.tamami; r["tekrar"] = o.tekrar
                r["tempo"] = o.tempo
                r["aciklanmayan"] = o.aciklanmayan
                r["tempoDegisimleri"] = o.tempoDegisimleri.map { linkedMapOf("bas" to it.olcuBas, "bit" to it.olcuBit, "tur" to it.tur, "oran" to it.oran) }
                r["ozet"] = o.metin(adlar)
                r["tempoSicrama"] = o.sicramalar.size
                r["tempoSicramalari"] = o.sicramalar.map { "${it.olcuBas}→${it.olcuBit} ×%.2f".format(it.oran) }
                r["ikizler"] = o.ikizler.map { linkedMapOf("parti" to adlar[it.parti], "kayma" to it.kayma, "uyum" to it.uyum, "oran" to it.oran, "ad" to it.ad, "ikizAd" to it.ikizAd) }
                // Ölçü yolu: ardışık ölçü dizileri (ör. "1–34, 25–60")
                val et = o.eser.measures.map { it.label }
                val yol = ArrayList<String>(); var bas = 0
                for (i in 1..et.size) if (i == et.size || et[i].toIntOrNull() != et[i - 1].toIntOrNull()?.plus(1)) { yol += if (bas == i - 1) et[bas] else "${et[bas]}–${et[i - 1]}"; bas = i }
                r["yol"] = yol.joinToString(", ")
                // DoD 2: doğru ölçü yoluyla örtüşme (partinin söylediği ölçülerde): LCS / doğru yol uzunluğu
                File(ozel, "dogru/yol/$ad.txt").takeIf { it.exists() }?.let { df ->
                    val dogru = df.readLines().filter { !it.startsWith("#") && it.isNotBlank() }.joinToString(",").split(',').map { it.trim() }
                    val soyleyen = o.partiler.toSet()
                    val sesli = o.eser.copy(lines = o.eser.lines.filter { it.id in soyleyen }).lines.flatMap { l -> l.notes.map { it.measureIndex } }.toSet()
                    val asilSesli = eserler.getValue(enIyi).lines.filter { it.id in soyleyen }.flatMap { l -> l.notes.map { n -> eserler.getValue(enIyi).measures[n.measureIndex - 1].label } }.toSet()
                    val bulunan = o.eser.measures.filter { it.index in sesli }.map { it.label }
                    val hedef = dogru.filter { it in asilSesli }
                    val ortu = lcs(bulunan, hedef).toDouble() / maxOf(1, hedef.size)
                    r["yolOrtusme"] = ortu
                    println("SES $ad yol örtüşmesi: %${"%.1f".format(ortu * 100)} (${hedef.size} ölçü)")
                }
                println("SES $ad tempo sıçraması (> ×${KayitAnalizi.SICRAMA}): ${o.sicramalar.size} ${r["tempoSicramalari"]}")
                println("SES $ad yol: ${r["yol"]} (${o.eser.measures.size} ölçü, %.0f–%.0f sn)".format(o.eser.measures.first().startSec, o.eser.measures.last().endSec))
                println("SES $ad → ${o.metin(adlar)} | uyum " + o.uyum.entries.joinToString { "${adlar[it.key]}=%.2f/%.2f".format(it.value, o.guc[it.key]) } + " | eşlenen: " + es.getValue(enIyi)!!.altKume.joinToString { adlar[it] ?: it })
            }
            sonuc += r
            if (o != null) ipuclari.getOrPut(enIyi) { ArrayList() } += Triple(ad, act, o)
        }
        File(cikti(ozel), "ses-analiz.json").writeText(Json.write(mapOf("kayitlar" to sonuc)))
        // §2: eser başına nota ipuçları (kayıtta duyulma, öneri), partinin bulunduğu kayıtlardan
        val ipDir = File(cikti(ozel), "ipuclari").apply { mkdirs() }
        for ((eserAd, liste) in ipuclari) File(ipDir, "$eserAd.json").writeText(Json.write(ipucuDok(eserAd, eserler.getValue(eserAd), liste)))
    }

    private val ipuclari = LinkedHashMap<String, ArrayList<Triple<String, BasicPitch.Activations, KayitAnalizi.Ozet>>>()

    /**
     * Notadaki her nota için: kayıt(lar)da duyulma payı (en yüksek), uygulamanın tek dokunuşla önereceği perde ve
     * kaydın bütün partiyi otomatik oktav düzeltmesi. Yalnız partinin kayıtta bulunduğu (uyum ≥ VAR) kayıtlar
     * sayılır. Tekrarlı kayıtta notanın her geçişi denenir.
     */
    private fun ipucuDok(eserAd: String, score: Score, liste: List<Triple<String, BasicPitch.Activations, KayitAnalizi.Ozet>>): Map<String, Any?> {
        val sira = score.measures.associate { it.label to it.index }
        val partiler = score.lines.map { l ->
            val asil = l.notes.groupBy { it.measureIndex }
            val destek = HashMap<Pair<Int, Int>, Double>(); val oneri = HashMap<Pair<Int, Int>, Int?>()
            var otomatik = 0
            val kayitlar = ArrayList<String>()
            for ((ad, act, o) in liste) {
                if ((o.uyum[l.id] ?: 0.0) < KayitAnalizi.VAR) continue
                kayitlar += ad
                val (fixed, fixes) = com.notauyumu.core.align.ScoreAligner.correct(o.eser, act)
                otomatik = maxOf(otomatik, if (fixes.any { it.lineId == l.id }) fixes.first { it.lineId == l.id }.to - fixes.first { it.lineId == l.id }.from else 0)
                val fl = fixed.lines.first { it.id == l.id }
                val h = com.notauyumu.core.align.ScoreAligner.noteHints(fixed, act).getValue(l.id)
                val olcuEtiketi = fixed.measures.associate { it.index to it.label }
                val sayac = HashMap<Int, Int>()
                fl.notes.forEachIndexed { i, n ->
                    val m = olcuEtiketi[n.measureIndex]?.let { sira[it] } ?: return@forEachIndexed
                    val k = sayac.getOrDefault(n.measureIndex, 0).also { sayac[n.measureIndex] = it + 1 }
                    if (asil[m]?.getOrNull(k) == null) return@forEachIndexed
                    val key = m to k
                    val sup = h[i].support
                    if (sup > (destek[key] ?: -1.0)) { destek[key] = sup; oneri[key] = h[i].suggestion?.minus(o.yarimSes)?.minus(otomatik) }
                }
            }
            linkedMapOf(
                "id" to l.id, "ad" to l.name, "rol" to if (l.accompaniment) "eslik" else "ses", "kayitlar" to kayitlar, "otomatikKaydirma" to otomatik,
                "notalar" to asil.toSortedMap().flatMap { (m, ns) -> ns.mapIndexed { k, n -> listOf(m, n.midi, destek[m to k], oneri[m to k]) } },
            )
        }
        return linkedMapOf("eser" to eserAd, "kayitlar" to liste.map { it.first }, "partiler" to partiler)
    }

    private fun lcs(a: List<String>, b: List<String>): Int {
        var prev = IntArray(b.size + 1)
        for (x in a) { val cur = IntArray(b.size + 1); for (j in b.indices) cur[j + 1] = if (x == b[j]) prev[j] + 1 else maxOf(prev[j + 1], cur[j]); prev = cur }
        return prev[b.size]
    }

    /** OMR sonuçları (önbellekli). */
    /** OMR sonuçları (önbellekli; SKOR_DIZIN ile önbellek klasörü seçilir). */
    fun eserleriOku(ozel: File): Map<String, Score> {
        val sayfalar = File(ozel, "cikti/sayfalar")
        val onbellek = File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor")).apply { mkdirs() }
        val dirs = sayfalar.listFiles { f -> f.isDirectory && f.name != "cikti" }!!.sorted().filter { d -> d.listFiles { f -> f.extension == "png" }!!.isNotEmpty() }
        val eksik = dirs.filter { !File(onbellek, "${it.name}.json").exists() }
        if (eksik.isNotEmpty()) {
            fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
            HomrModel(f("encoder.onnx"), f("decoder.onnx")).use { m ->
                for (d in eksik) {
                    val pages = d.listFiles { x -> x.extension == "png" }!!.sorted()
                    val ocr = if (System.getenv("OCR") == "0") null else TesseractOkuyucu
                    val s = runCatching { OmrPipeline.read(d.name, pages.map { loadGray(it) }, onbellekliOkuyucu(ozel, m), metin = ocr) }.getOrNull() ?: continue
                    File(onbellek, "${d.name}.json").writeText(ScoreCodec.encode(s))
                    println("SES eser okundu ${d.name}: ${s.lines.size} parti, ${s.measures.size} ölçü")
                }
            }
        }
        return dirs.mapNotNull { d -> File(onbellek, "${d.name}.json").takeIf { it.exists() }?.let { d.name to ScoreCodec.decode(it.readText()) } }.toMap()
    }

    /** Kaydın Basic Pitch etkinlikleri: nota ve başlangıç olasılıkları (önbellekli; ActivationStore yalnız notayı sakladığı için başlangıç ayrı dosyada). */
    private fun etkinlikler(ozel: File, kayit: File): BasicPitch.Activations = Companion.etkinlikler(ozel, kayit)

    /** homr çıktısı porte görüntüsü başına önbellekte (aynı görüntü → aynı semboller); deneme döngülerini hızlandırır. */
    private fun onbellekliOkuyucu(ozel: File, m: HomrModel): OmrPipeline.Reader {
        val dir = File(ozel, "cikti/homr-onbellek").apply { mkdirs() }
        return OmrPipeline.Reader { img ->
            val h = java.security.MessageDigest.getInstance("SHA-1").digest(img.pixels + byteArrayOf(img.width.toByte(), (img.width shr 8).toByte())).joinToString("") { "%02x".format(it) }
            val f = File(dir, "$h.json")
            if (f.exists()) {
                @Suppress("UNCHECKED_CAST")
                (Json.parse(f.readText()) as List<List<String>>).map { com.notauyumu.core.omr.OmrSymbol(it[0], it[1], it[2], it[3]) }
            } else m.read(img).also { sy -> f.writeText(Json.write(sy.map { listOf(it.rhythm, it.pitch, it.lift, it.position) })) }
        }
    }

    /** Tesseract (tur + ita) komut satırı; sözcükler ve kutuları (TSV). Görev 3 A: form metinleri. */
    object TesseractOkuyucu : com.notauyumu.core.omr.FormIsaretBulucu.MetinOkuyucu {
        override fun oku(img: com.notauyumu.core.omr.GrayImage): List<com.notauyumu.core.omr.FormIsaretBulucu.Kelime> {
            val bi = java.awt.image.BufferedImage(img.width, img.height, java.awt.image.BufferedImage.TYPE_BYTE_GRAY)
            for (y in 0 until img.height) for (x in 0 until img.width) { val v = img[x, y]; bi.raster.setSample(x, y, 0, v) }
            val tmp = File.createTempFile("form-ocr", ".png"); javax.imageio.ImageIO.write(bi, "png", tmp)
            return try {
                val p = ProcessBuilder("tesseract", tmp.path, "stdout", "-l", "tur+ita", "--psm", "11", "tsv").redirectErrorStream(false).start()
                val out = p.inputStream.bufferedReader().readLines(); p.waitFor()
                out.drop(1).mapNotNull { l ->
                    val c = l.split('\t'); if (c.size < 12) return@mapNotNull null
                    val conf = c[10].toDoubleOrNull() ?: -1.0; val t = c[11].trim()
                    if (t.isEmpty() || conf < 30) null
                    else com.notauyumu.core.omr.FormIsaretBulucu.Kelime(t, c[6].toInt(), c[7].toInt(), c[6].toInt() + c[8].toInt(), c[7].toInt() + c[9].toInt())
                }
            } catch (e: Exception) { emptyList() } finally { tmp.delete() }
        }
    }

    companion object {
        /** Ölçüm çıktılarının dizini: SES_CIKTI (paralel çalışan oturumlar ortak cikti/'yı ezmesin) ya da testdata-ozel/cikti. */
        fun cikti(ozel: File): File = System.getenv("SES_CIKTI")?.let(::File)?.apply { mkdirs() } ?: File(ozel, "cikti")

        /** Deneme ayarları (ölçümle seçmek için): TEMPO_DUZGUN (EK §2.2 düzgünlük cezası, 0 kapalı), SINIR_PENCERE. */
        fun ortamAyarlari() {
            System.getenv("TEMPO_DUZGUN")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.tempoDuzgunluk = it }
            System.getenv("SINIR_PENCERE")?.toIntOrNull()?.let { com.notauyumu.core.align.ScoreAligner.sinirPenceresi = it }
            System.getenv("TEPE_SAHIBI")?.let { com.notauyumu.core.align.ScoreAligner.tepeSahibi = it != "0" }
            System.getenv("CAPA_CEZA")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.capaCeza = it }
            System.getenv("CAPA_ORAN")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.capaOran = it }
            System.getenv("CAPA_PAY")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.capaPay = it }
            System.getenv("YEREL")?.let { com.notauyumu.core.align.ScoreAligner.yerelHizalama = it != "0" }
        }

        fun etkinlikler(ozel: File, kayit: File): BasicPitch.Activations {
            val onbellek = File(ozel, "cikti/act").apply { mkdirs() }
            val f = File(onbellek, "${kayit.name}.act"); val fo = File(onbellek, "${kayit.name}.onset")
            if (f.exists() && fo.exists()) {
                val a = ActivationStore.decode(f.readBytes()); val o = ActivationStore.decode(fo.readBytes())
                return BasicPitch.Activations(a.nFrames, a.note, o.note)
            }
            val ses = coz(kayit)
            val model = listOf("../app/src/main/assets/basic-pitch/nmp.onnx", "app/src/main/assets/basic-pitch/nmp.onnx").map(::File).first { it.exists() }
            val act = OrtBasicPitchModel(model.readBytes()).use { BasicPitch.run(it, ses) }
            f.writeBytes(ActivationStore.encode(act))
            fo.writeBytes(ActivationStore.encode(BasicPitch.Activations(act.nFrames, act.onset, act.onset)))
            return act
        }

        /** ffmpeg ile 22,05 kHz mono float. */
        fun coz(kayit: File, sr: Int = BasicPitch.SAMPLE_RATE): FloatArray {
            val p = ProcessBuilder("ffmpeg", "-v", "error", "-i", kayit.path, "-ac", "1", "-ar", "$sr", "-f", "f32le", "-")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start()
            val b = p.inputStream.readBytes(); p.waitFor()
            val fb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            return FloatArray(fb.remaining()).also { fb.get(it) }
        }
    }
}
