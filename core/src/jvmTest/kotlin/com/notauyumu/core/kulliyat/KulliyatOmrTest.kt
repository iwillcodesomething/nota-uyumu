package com.notauyumu.core.kulliyat

import com.notauyumu.core.Form
import com.notauyumu.core.GercekSesTest
import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.Score
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import org.junit.Test
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.math.abs

/**
 * Görev 7 Ek 1 §2.4 (OMR ve performans): külliyatın gravür sayfaları (Verovio, 4 yazı tipi, açık/kapalı porte;
 * temiz, taranmış, telefon fotoğrafı, düşük çözünürlük) uygulamanın OMR hattıyla okunur ve doğru notayla
 * karşılaştırılır.
 *
 * - Nota doğruluğu: her doğru ses hattı için okunan ses hatları arasından perde dizisi en çok benzeyen; benzerlik
 *   2·LCS/(|a|+|b|) (OmrModelTest ve scripts/omr_karsilastir.py ile aynı ölçüt); hatların ortalaması.
 * - Parti eşleme: okunan ses hattı sayısı doğru ve her doğru hat kendi sırasındaki okunan hatla en iyi eşleşiyor.
 * - Piyano ayrımı: eşlik partisi var/yok doğru.
 * - Form: tekrar, dolap, segno, Coda, D.S., Fine (Form karşılaştırması; ikisi de boşsa doğru).
 * - Bağ eğrileri (legato): LCS ile eşleşen notalarda legato bayrağının aynı olma oranı.
 * - Tempo işaretleri: her yazılı tempo işaretinde okunan ölçünün temposu (çeyrek × 60 / süre) %10 içinde.
 * - Performans: sayfa başına OMR süresi (medyan, %95) ve en yüksek yığın belleği. Makine boş değilse geçersizdir
 *   (EK §5.2); kuyruk dışında koşulan sonuçta "makine_yuku" kaydedilir.
 *
 * Çalıştırma: KULLIYAT=1 KULLIYAT_KUME=dev|test (KULLIYAT_OMR_SINIR=N ilk N parça; KULLIYAT_OCR=1 form metinleri
 * için Tesseract). Çıktı: <külliyat>/sonuc/<küme>/omr.json.
 */
class KulliyatOmrTest {
    @Test
    fun kulliyatOmr() {
        if (!KulliyatVeri.etkin()) return
        val kok = KulliyatVeri.kok() ?: return
        val kume = KulliyatVeri.kume()
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).firstOrNull { it.exists() }?.path
        val enc = f("encoder.onnx") ?: return; val dec = f("decoder.onnx") ?: return
        val parcalar = KulliyatVeri.parcalar(kok, kume).filter { File(it, "gravur/sayfa-1.png").exists() }
            .let { l -> System.getenv("KULLIYAT_OMR_SINIR")?.toIntOrNull()?.let { l.take(it) } ?: l }
        val benzerlik = ArrayList<Double>(); var partiDogru = 0; var piyanoDogru = 0; var formDogru = 0; var formluDogru = 0; var formlu = 0
        var bagAyni = 0; var bagToplam = 0; var bagGercek = 0; var bagBulunan = 0
        var tempoDogru = 0; var tempoToplam = 0; var hatali = 0
        val sayfaSure = ArrayList<Double>()
        val bozulmaBenzerlik = LinkedHashMap<String, ArrayList<Double>>()
        val satirlar = ArrayList<Map<String, Any?>>()
        val mem = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == java.lang.management.MemoryType.HEAP }
        mem.forEach { it.resetPeakUsage() }
        val yuk = ManagementFactory.getOperatingSystemMXBean().systemLoadAverage
        val t0 = System.nanoTime()
        HomrModel(enc, dec).use { m ->
            for (p in parcalar) {
                val bilgi = KulliyatVeri.json(File(p, "bilgi.json"))
                @Suppress("UNCHECKED_CAST") val duzen = bilgi["gravur"] as Map<String, Any?>
                val sayfalar = File(p, "gravur").listFiles { x -> x.name.startsWith("sayfa-") }!!.sortedBy { it.name.filter(Char::isDigit).toInt() }.map(::loadGray)
                val dogru = KulliyatVeri.skor(p)
                val ts = System.nanoTime()
                val okunan = runCatching {
                    OmrPipeline.read(p.name, sayfalar, OmrPipeline.Reader { m.read(it) }, metin = if (System.getenv("KULLIYAT_OCR") == "1") GercekSesTest.TesseractOkuyucu else null)
                }.onFailure { println("KULLIYAT-OMR ${p.name} HATA ${it.message}") }.getOrNull()
                sayfaSure += List(sayfalar.size) { (System.nanoTime() - ts) / 1e9 / sayfalar.size }
                val bozulma = duzen["bozulma"] as String
                if (okunan == null) { hatali++; benzerlik += 0.0; bozulmaBenzerlik.getOrPut(bozulma) { ArrayList() } += 0.0; continue }
                val k = karsilastir(dogru, okunan)
                benzerlik += k.benzerlik; bozulmaBenzerlik.getOrPut(bozulma) { ArrayList() } += k.benzerlik
                if (k.partiDogru) partiDogru++
                if (dogru.hasAccompaniment == okunan.hasAccompaniment) piyanoDogru++
                val fd = formAyni(dogru.form, okunan.form)
                if (fd) formDogru++
                if (dogru.form != null && !dogru.form!!.bos) { formlu++; if (fd) formluDogru++ }
                bagAyni += k.bagAyni; bagToplam += k.bagToplam; bagGercek += k.bagGercek; bagBulunan += k.bagBulunan
                @Suppress("UNCHECKED_CAST") val tempolar = bilgi["tempolar"] as List<Map<String, Any?>>
                for (t in tempolar) {
                    tempoToplam++
                    val oi = (t["olcu"] as Number).toInt()
                    val om = okunan.measures.getOrNull(oi - 1) ?: continue
                    val bpm = if (om.quarters > 0 && om.endSec > om.startSec) om.quarters * 60 / (om.endSec - om.startSec) else okunan.tempoBpm
                    if (abs(bpm / (t["bpm"] as Number).toDouble() - 1) <= 0.10) tempoDogru++
                }
                satirlar += linkedMapOf("parca" to p.name, "bozulma" to bozulma, "font" to duzen["font"], "kapali" to duzen["kapali"], "sayfa" to sayfalar.size,
                    "benzerlik" to k.benzerlik, "parti" to k.partiDogru, "form" to fd, "sure_sn" to (System.nanoTime() - ts) / 1e9)
                println("KULLIYAT-OMR ${p.name} ($bozulma, ${duzen["font"]}${if (duzen["kapali"] == true) ", kapalı" else ""}): benzerlik %.3f parti ${k.partiDogru} form $fd".format(k.benzerlik))
            }
        }
        val n = parcalar.size.coerceAtLeast(1)
        val tepeMb = mem.sumOf { it.peakUsage.used } / 1e6
        val olcutler = linkedMapOf<String, Any?>(
            "omr_nota_dogrulugu" to linkedMapOf("deger" to 100 * benzerlik.average(), "birim" to "%", "n" to benzerlik.size),
            "omr_parti_esleme" to linkedMapOf("deger" to 100.0 * partiDogru / n, "birim" to "%", "n" to n),
            "omr_piyano_ayrimi" to linkedMapOf("deger" to 100.0 * piyanoDogru / n, "birim" to "%", "n" to n),
            "omr_form" to linkedMapOf("deger" to 100.0 * formDogru / n, "birim" to "%", "n" to n),
            "omr_form_formlu" to linkedMapOf("deger" to 100.0 * formluDogru / formlu.coerceAtLeast(1), "birim" to "%", "n" to formlu),
            "omr_bag_ayni" to linkedMapOf("deger" to 100.0 * bagAyni / bagToplam.coerceAtLeast(1), "birim" to "%", "n" to bagToplam),
            "omr_bag_bulma" to linkedMapOf("deger" to 100.0 * bagBulunan / bagGercek.coerceAtLeast(1), "birim" to "%", "n" to bagGercek),
            "omr_tempo_isareti" to linkedMapOf("deger" to 100.0 * tempoDogru / tempoToplam.coerceAtLeast(1), "birim" to "%", "n" to tempoToplam),
            "omr_okunamayan" to linkedMapOf("deger" to 100.0 * hatali / n, "birim" to "%", "n" to n),
            "omr_sayfa_sure_medyan" to linkedMapOf("deger" to 1000 * KulliyatVeri.yuzde(sayfaSure, 0.5), "birim" to "ms", "n" to sayfaSure.size, "makine_yuku" to yuk),
            "omr_sayfa_sure_p95" to linkedMapOf("deger" to 1000 * KulliyatVeri.yuzde(sayfaSure, 0.95), "birim" to "ms", "n" to sayfaSure.size, "makine_yuku" to yuk),
            "omr_bellek_tepe" to linkedMapOf("deger" to tepeMb, "birim" to "MB", "n" to n, "makine_yuku" to yuk),
        )
        bozulmaBenzerlik.forEach { (b, l) -> olcutler["omr_nota_dogrulugu:$b"] = linkedMapOf("deger" to 100 * l.average(), "birim" to "%", "n" to l.size) }
        println("KULLIYAT-OMR TOPLU ($kume, ${parcalar.size} parça, %.0f sn, yük %.1f): ".format((System.nanoTime() - t0) / 1e9, yuk) +
            olcutler.entries.joinToString { (k, v) -> "$k=%.1f".format((v as Map<*, *>)["deger"] as Double) })
        KulliyatVeri.sonucYaz(kok, kume, "omr", linkedMapOf("kume" to kume, "parca" to parcalar.size, "olcutler" to olcutler, "parcalar" to satirlar,
            "sure_sn" to (System.nanoTime() - t0) / 1e9))
    }

    class Karsilastirma(val benzerlik: Double, val partiDogru: Boolean, val bagAyni: Int, val bagToplam: Int, val bagGercek: Int, val bagBulunan: Int)

    companion object {
        fun benzer(a: List<Int>, b: List<Int>): Double =
            if (a.isEmpty() && b.isEmpty()) 1.0 else 2.0 * KulliyatVeri.lcs(a, b).size / (a.size + b.size)

        fun karsilastir(dogru: Score, okunan: Score): Karsilastirma {
            val d = dogru.lines.filter { !it.accompaniment }
            val o = okunan.lines.filter { !it.accompaniment }
            if (o.isEmpty()) return Karsilastirma(0.0, false, 0, 0, 0, 0)
            var toplam = 0.0; var sira = true
            var ayni = 0; var bt = 0; var bg = 0; var bb = 0
            for ((i, l) in d.withIndex()) {
                val a = l.notes.map { it.midi }
                val enIyi = o.indices.maxByOrNull { benzer(a, o[it].notes.map { n -> n.midi }) }!!
                toplam += benzer(a, o[enIyi].notes.map { it.midi })
                if (enIyi != i) sira = false
                for ((x, y) in KulliyatVeri.lcs(a, o[enIyi].notes.map { it.midi })) {
                    val g = l.notes[x].legato; val b = o[enIyi].notes[y].legato
                    bt++; if (g == b) ayni++
                    if (g) { bg++; if (b) bb++ }
                }
            }
            return Karsilastirma(toplam / d.size, sira && o.size == d.size, ayni, bt, bg, bb)
        }

        fun formAyni(a: Form?, b: Form?): Boolean {
            val x = a?.takeIf { !it.bos }; val y = b?.takeIf { !it.bos }
            if (x == null || y == null) return x == null && y == null
            return x.tekrarBas == y.tekrarBas && x.tekrarSon == y.tekrarSon && x.dolaplar == y.dolaplar && x.segno == y.segno &&
                x.coda == y.coda && x.codayaGit == y.codayaGit && x.dsOlcu == y.dsOlcu && x.dcOlcu == y.dcOlcu && x.fine == y.fine
        }
    }
}
