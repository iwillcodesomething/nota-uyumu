package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.OmrLogicTest.Companion.resource
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.concurrent.thread

/**
 * G7 §4.4 bellek ölçümü (yalnız BELLEK_OLCUM=1 ile; yığın sınırı BELLEK_XMX, ör. 300m: core/build.gradle.kts).
 * 24 farklı sayfa nesnesi (uygulamadaki gibi her sayfa ayrı çizilir), model yükleme dahil. Çıktı:
 * - yığın tepesi: kullanılan yığının en yüksek artışı (çöp dahil; eski PERFORMANS.md yöntemi),
 * - canlı yığın tepesi: her çöp toplamadan sonra kalan yığının en yükseği (gerçekten tutulan bellek),
 * - RSS tepesi artışı: Java yığını + ONNX Runtime yerel belleği (model ağırlıkları, ara tensörler).
 * BELLEK_YOL=liste: önceki yol (24 sayfa birlikte listede); sayfa: uygulamanın yeni yolu (sayfa gerektikçe yüklenir).
 */
class OmrBellekOlcumTest {
    private fun file(rel: String) = listOf("../$rel", rel).map(::File).firstOrNull { it.exists() }
    private fun rssMb(): Long = runCatching {
        File("/proc/self/status").readLines().first { it.startsWith("VmRSS:") }.split(Regex("\\s+"))[1].toLong() / 1024
    }.getOrDefault(0L)

    @Test
    fun olc() {
        assumeTrue(System.getenv("BELLEK_OLCUM") == "1")
        val yol = System.getenv("BELLEK_YOL") ?: "sayfa"
        val e = file("app/src/main/assets/homr/encoder.onnx")!!; val d = file("app/src/main/assets/homr/decoder.onnx")!!
        val rt = Runtime.getRuntime(); System.gc(); Thread.sleep(200)
        val havuzlar = ManagementFactory.getMemoryPoolMXBeans().filter { it.type == java.lang.management.MemoryType.HEAP && it.isCollectionUsageThresholdSupported }
        fun canli() = havuzlar.sumOf { it.collectionUsage?.used ?: 0L }
        val taban = rt.totalMemory() - rt.freeMemory(); val canliTaban = canli(); val rssTaban = rssMb()
        val ayrilanTaban = rt.totalMemory(); var ayrilanTepe = ayrilanTaban; var tepe = taban; var canliTepe = canliTaban; var rssTepe = rssTaban; var sur = true
        val izci = thread(isDaemon = true) {
            while (sur) { ayrilanTepe = maxOf(ayrilanTepe, rt.totalMemory()); tepe = maxOf(tepe, rt.totalMemory() - rt.freeMemory()); canliTepe = maxOf(canliTepe, canli()); rssTepe = maxOf(rssTepe, rssMb()); Thread.sleep(20) }
        }
        val t0 = System.currentTimeMillis()
        val n = System.getenv("BELLEK_SAYFA")?.toInt() ?: 24
        var rssModel = 0L
        val ayar = HomrModel.Ayar.ortamdan()
        val olcu = HomrModel(e.path, d.path, ayar = ayar).use { m ->
            rssModel = rssMb() - rssTaban
            val r = OmrPipeline.Reader { m.read(it) }
            if (yol == "liste") OmrPipeline.read("uzun", List(n) { loadGray(resource("tabi.png")) }, r).measures.size
            else OmrPipeline.oku("uzun", n, { loadGray(resource("tabi.png")) }, r).score.measures.size
        }
        sur = false; izci.join()
        println("BELLEK ayar=%s".format(ayar))
        println("BELLEK sayfa=%d rss_model_yuklenince=%d MB jvm_ayrilan_yigin_artisi=%d MB".format(n, rssModel, (ayrilanTepe - ayrilanTaban) shr 20))
        println("BELLEK yol=%s yigin_tepe=%d MB canli_yigin_tepe=%d MB rss_artis_tepe=%d MB sure=%.0f sn olcu=%d encoder=%.1f MB xmx=%d MB".format(
            yol, (tepe - taban) shr 20, (canliTepe - canliTaban) shr 20, rssTepe - rssTaban, (System.currentTimeMillis() - t0) / 1000.0, olcu,
            e.length() / 1e6, rt.maxMemory() shr 20))
    }
}
