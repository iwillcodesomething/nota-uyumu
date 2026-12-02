package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.omr.OmrSymbol
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Test
import java.io.File

/**
 * G5 T10 ölçümü (yerel, gerçek eserler git dışında). BAG_DIZIN verilirse testdata-ozel/cikti/sayfalar/<eser>/ sayfalarını
 * homr ile okur (bağ eğrisi çıktısı dâhil; önbellek BAG_DIZIN/homr), her eser için iki çıktı yazar:
 *  - BAG_DIZIN/skor/<eser>.json: ürünün okuduğu eser (bağlar birleşik, legato bayraklı; ScoreCodec; BAG_FORM ile form metinleri
 *    gerçek ölçümdeki gibi Tesseract ile okunur),
 *  - BAG_DIZIN/bas/<eser>.json: nota başı düzeyinde (bağlar birleşmeden; her hattın notaları [ölçü, midi, sonrakine bağlı]).
 * Karşılaştırma `scripts/bag_olcum.py` ile yapılır. Değişken yoksa hiçbir şey yapmaz.
 */
class OmrBagOlcumTest {
    @Test
    fun bagOlcumu() {
        val cikis = System.getenv("BAG_DIZIN")?.let(::File) ?: return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.exists() }
        val only = System.getenv("BAG_ESER")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        val sayfalar = File(ozel, "cikti/sayfalar")
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
        File(cikis, "skor").mkdirs(); File(cikis, "bas").mkdirs()
        HomrModel(f("encoder.onnx"), f("decoder.onnx")).use { m ->
            val okuyucu = onbellekli(File(cikis, "homr"), m)
            for (d in sayfalar.listFiles { x -> x.isDirectory && x.name != "cikti" }!!.sorted()) {
                if (only != null && d.name !in only) continue
                val pages = d.listFiles { x -> x.extension == "png" }!!.sorted().map { loadGray(it) }
                if (pages.isEmpty()) continue
                val t = System.nanoTime()
                val s = runCatching { OmrPipeline.read(d.name, pages, okuyucu, metin = if (System.getenv("BAG_FORM") != null) GercekSesTest.TesseractOkuyucu else null) }.onFailure { println("BAG ${d.name} HATA ${it.message}") }.getOrNull() ?: continue
                val b = OmrPipeline.read(d.name, pages, okuyucu, baglariBirlestir = false)
                File(cikis, "skor/${d.name}.json").writeText(ScoreCodec.encode(s))
                File(cikis, "bas/${d.name}.json").writeText(Json.write(b.lines.map { l ->
                    linkedMapOf("id" to l.id, "ad" to l.name, "notalar" to l.notes.map { listOf(it.measureIndex, it.midi, if (it.legato) 1 else 0) })
                }))
                println("BAG ${d.name}: ${s.lines.sumOf { l -> l.notes.count { it.legato } }} legato, ${(System.nanoTime() - t) / 1e9} sn")
            }
        }
    }

    companion object {
        /** homr çıktısı porte görüntüsü başına önbellekte (bağ ve artikülasyon dâhil 6 alan). */
        fun onbellekli(dir: File, m: HomrModel): OmrPipeline.Reader {
            dir.mkdirs()
            return OmrPipeline.Reader { img ->
                val h = java.security.MessageDigest.getInstance("SHA-1").digest(img.pixels + byteArrayOf(img.width.toByte(), (img.width shr 8).toByte())).joinToString("") { "%02x".format(it) }
                val f = File(dir, "$h.json")
                if (f.exists()) {
                    @Suppress("UNCHECKED_CAST")
                    (Json.parse(f.readText()) as List<List<String>>).map { OmrSymbol(it[0], it[1], it[2], it[3], it[4], it[5]) }
                } else m.read(img).also { sy -> f.writeText(Json.write(sy.map { listOf(it.rhythm, it.pitch, it.lift, it.position, it.articulation, it.slur) })) }
            }
        }
    }
}
