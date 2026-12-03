package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File

/**
 * Gerçek eserlerle ölçüm (scripts/gercek_olcum.py çağırır). GERCEK_DIR/<eser>/sayfa-*.png sayfalarını
 * uygulamanın OMR hattıyla okur, GERCEK_DIR/cikti/<eser>.json yazar: partiler (rol: ses/eşlik), notalar
 * (ölçü sırası, MIDI) ve sayfa başına süre. GERCEK_ESER verilirse yalnız o eser okunur.
 * Değişken yoksa hiçbir şey yapmaz. Telifli eserler testdata-ozel/ altında, git dışında durur.
 */
class GercekOlcumTest {
    @Test
    fun gercekEserleriOku() {
        val dir = System.getenv("GERCEK_DIR")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val only = System.getenv("GERCEK_ESER")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
        fun f(n: String) = listOf("../app/src/main/assets/homr/$n", "app/src/main/assets/homr/$n").map(::File).first { it.exists() }.path
        val out = File(dir, "cikti").apply { mkdirs() }
        // G7 §4.4: bellek ayarlarının okuma çıktısını değiştirmediği bu testle sınanır (BELLEK_AYAR, scripts/omr_esitlik.py)
        HomrModel(f("encoder.onnx"), f("decoder.onnx"), ayar = HomrModel.Ayar.ortamdan()).use { m ->
            dir.listFiles { x -> x.isDirectory && x.name != "cikti" }!!.sorted().forEach { eser ->
                if (only != null && eser.name !in only) return@forEach
                val pages = eser.listFiles { x -> x.extension == "png" }!!.sorted()
                if (pages.isEmpty()) return@forEach
                val t = System.nanoTime()
                val result = runCatching {
                    // Doğru notalar bağlı nota başlarını ayrı yazar: ölçüt nota başı okumayı ölçer, bağlar birleştirilmez (G5 T10)
                    OmrPipeline.read(eser.name, pages.map { loadGray(it) }, OmrPipeline.Reader { m.read(it) }, baglariBirlestir = false)
                }
                val sec = (System.nanoTime() - t) / 1e9
                val obj = LinkedHashMap<String, Any?>()
                obj["eser"] = eser.name
                obj["sayfa"] = pages.size
                obj["sure"] = sec
                result.onFailure { obj["hata"] = it.message ?: it.javaClass.simpleName }
                result.onSuccess { s ->
                    obj["olcuSayisi"] = s.measures.size
                    obj["partiler"] = s.lines.map { l ->
                        linkedMapOf(
                            "id" to l.id, "ad" to l.name,
                            "rol" to if (l.partName == "Piyano" || l.id.startsWith("omr-piano")) "eslik" else "ses",
                            "notalar" to l.notes.map { listOf(it.measureIndex, it.midi) },
                        )
                    }
                }
                File(out, "${eser.name}.json").writeText(Json.write(obj))
                println("gercek ${eser.name}: ${pages.size} sayfa, ${"%.1f".format(sec)} sn" + (result.exceptionOrNull()?.let { " HATA: ${it.message}" } ?: ""))
            }
        }
    }
}
