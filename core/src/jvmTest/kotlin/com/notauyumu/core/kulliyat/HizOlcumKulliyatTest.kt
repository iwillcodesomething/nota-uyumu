package com.notauyumu.core.kulliyat

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.omr.OmrSymbol
import com.notauyumu.core.omr.OmrTelefonAyari
import com.notauyumu.core.omr.StaffFinder
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File

/**
 * K-101 (v6 hız) ölçüm dökümü; sonuç `docs/olcumler/v6-hiz-sonuc.md`. Telefon yolu ([OmrTelefonAyari.ac]: porte P3 +
 * Tesseract'sız tempo R3Y) tek iş parçacığında koşulur; homr okumaları NotaOkumaKulliyatTest'in önbelleğinden
 * (`onbellek/v43-homr`, yalnız okunur; önbellekte olmayan okuma modelle yapılır ama oraya yazılmaz), böylece süre yalnız
 * bizim kodumuzu ölçer. Parça başına: sayfa başına porte/sistem sayıları (doğrudan preparePage + sayfaPorteleri),
 * nota özeti ve tempo işaretleri (OmrPipeline.oku; NotaOkumaKulliyatTest ile aynı tanım), süreler (hazırlama, porte,
 * tempo; ns; iş parçacığı CPU saati, ".duvar" ekliler duvar saati). Karşılaştırma `scripts/hiz_karsilastir.py`.
 *
 * Ortam: HIZ_OLC=1, KULLIYAT_KUME=dev|egitim-bozuk|dis-yeni, NOTA_YARI=egitim|dis|hepsi, HIZ_CIKIS=<json dosyası>.
 */
class HizOlcumKulliyatTest {
    @Test
    fun hizOlcum() {
        if (System.getenv("HIZ_OLC") != "1") return
        val yari = System.getenv("NOTA_YARI") ?: "egitim"
        val kok = KulliyatVeri.kok() ?: return
        val kume = KulliyatVeri.kume()
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.exists() }
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
        val hepsi = KulliyatVeri.parcalar(kok, kume).filter { File(it, "gravur/sayfa-1.png").exists() }.sortedBy { it.name }
        val secili = when (yari) { "egitim" -> hepsi.filterIndexed { i, _ -> i % 2 == 0 }; "dis" -> hepsi.filterIndexed { i, _ -> i % 2 == 1 }; else -> hepsi }
            .let { l -> System.getenv("NOTA_PARCA")?.split(',')?.toSet()?.let { k -> l.filter { it.name in k } } ?: l }
        val cikis = File(System.getenv("HIZ_CIKIS") ?: error("HIZ_CIKIS")).apply { parentFile.mkdirs() }
        OmrTelefonAyari.ac()
        // Süreler bu iş parçacığının CPU saatiyle (başka işlerin yükünden az etkilenir) ve duvar saatiyle
        val mx = java.lang.management.ManagementFactory.getThreadMXBean()
        fun cpu() = mx.currentThreadCpuTime
        val sure = HashMap<String, Long>()
        val basla = HashMap<String, Pair<Long, Long>>()
        OmrPipeline.asamaOlayi = { a, b ->
            if (b) basla[a] = cpu() to System.nanoTime()
            else basla.remove(a)?.let { (c, w) -> sure[a] = (sure[a] ?: 0L) + (cpu() - c); sure["$a.duvar"] = (sure["$a.duvar"] ?: 0L) + (System.nanoTime() - w) }
        }
        val satirlar = ArrayList<Map<String, Any?>>()
        val toplam = HashMap<String, Long>()
        var sayfaSayisi = 0
        var eksik = 0
        try {
            HomrModel(f("encoder.onnx"), f("decoder.onnx")).use { m ->
                val dir = File(ozel, "onbellek/v43-homr")
                val okuyucu = OmrPipeline.Reader { img ->
                    val h = java.security.MessageDigest.getInstance("SHA-1").digest(img.pixels + byteArrayOf(img.width.toByte(), (img.width shr 8).toByte())).joinToString("") { "%02x".format(it) }
                    val fl = File(dir, "$h.json")
                    if (fl.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        (Json.parse(fl.readText()) as List<List<String>>).map { OmrSymbol(it[0], it[1], it[2], it[3], it[4], it[5]) }
                    } else { eksik++; m.read(img) }
                }
                for (p in secili) {
                    val ad = p.name
                    val sayfalar = File(p, "gravur").listFiles { x -> x.name.startsWith("sayfa-") }!!.sortedBy { it.name.filter(Char::isDigit).toInt() }
                    val goruntuler = sayfalar.map { loadGray(it) }
                    sayfaSayisi += goruntuler.size
                    // Doğrudan porte bulma (PorteBulmaKulliyatTest ile aynı çağrı), süreli
                    var hz = 0L; var pt = 0L; var hzD = 0L; var ptD = 0L
                    val porte = goruntuler.map { g ->
                        val ta = cpu(); val wa = System.nanoTime(); val hazir = StaffFinder.preparePage(g)
                        val tb = cpu(); val wb = System.nanoTime(); val sp = StaffFinder.sayfaPorteleri(hazir)
                        val tc = cpu(); val wc = System.nanoTime()
                        hz += tb - ta; pt += tc - tb; hzD += wb - wa; ptD += wc - wb
                        linkedMapOf<String, Any?>("sistemler" to sp.systems.map { it.size }, "porte" to sp.staves.size)
                    }
                    sure.clear()
                    val r = runCatching { OmrPipeline.oku(ad, goruntuler.size, { goruntuler[it] }, okuyucu, tempoMetin = OmrTelefonAyari.BOS_METIN) }
                    val s = r.getOrNull()
                    val satir = linkedMapOf<String, Any?>("parca" to ad, "sayfa" to porte)
                    if (s == null) satir["hata"] = r.exceptionOrNull()?.message ?: "?"
                    else {
                        val sc = s.score
                        satir["tempolar"] = s.tempoIsaretleri.map { linkedMapOf("tur" to it.tur.name, "olcu" to it.olcu, "bpm" to it.bpm, "metin" to it.metin) }
                        satir["nota_ozet"] = NotaOkumaKulliyatTest.ozet(sc.lines.joinToString("|") { l -> l.notes.joinToString(",") { "${it.measureIndex}:${it.midi}" } })
                    }
                    val sr = linkedMapOf("hazirla" to hz, "porte" to pt, "oku_hazirla" to (sure["hazirla"] ?: 0L), "oku_porte" to (sure["porte"] ?: 0L), "tempo" to (sure["tempo"] ?: 0L),
                        "hazirla.duvar" to hzD, "porte.duvar" to ptD, "tempo.duvar" to (sure["tempo.duvar"] ?: 0L))
                    sr.forEach { (k, v) -> toplam[k] = (toplam[k] ?: 0L) + v }
                    satir["sure_ns"] = sr
                    satirlar += satir
                    println("HIZ $ad sayfa=${goruntuler.size} hazirla=${hz / 1_000_000} porte=${pt / 1_000_000} tempo=${(sure["tempo"] ?: 0L) / 1_000_000} ms")
                }
            }
        } finally {
            OmrPipeline.asamaOlayi = null
            OmrTelefonAyari.kapat()
        }
        cikis.writeText(Json.write(linkedMapOf("kume" to kume, "yari" to yari, "sayfa_sayisi" to sayfaSayisi, "homr_eksik" to eksik,
            "toplam_ns" to toplam, "parcalar" to satirlar)))
        println("HIZ bitti: ${satirlar.size} parça, $sayfaSayisi sayfa, homr önbellek eksik=$eksik; " +
            toplam.entries.sortedBy { it.key }.joinToString { "${it.key}=${"%.2f".format(it.value / 1e9)} sn" } + " → $cikis")
    }
}
