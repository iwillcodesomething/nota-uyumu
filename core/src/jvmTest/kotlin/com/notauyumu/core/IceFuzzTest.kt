package com.notauyumu.core

import com.notauyumu.core.ice.BozukKulliyat
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.ice.PaketAcici
import com.notauyumu.core.paket.PaketZip
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * EK2 E1, M-E1.2: mutasyon fuzz'ı. Tohumlar: geçerli paketler, geçerli MusicXML ve bozuk girdi külliyatı. Her girdi
 * rastgele bozulur (bit çevirme, bayt yazma, kesme, ekleme, blok yineleme, sıfırlama; ayrıca ZIP içindeki JSON'un
 * bozulup paketin yeniden kurulması) ve üç okuyucuya verilir: PaketAcici.ac (dosyadan, atomik), PaketZip.oku (bellek),
 * MusicXmlParser.parse. Çökme = okuyucudan sızan istisna/Error; asılı = girdi başı 5 sn'yi aşan iş; yarım veri = ret
 * sonrası kalan hedef ya da geçici klasör.
 *
 * Girdi sayısı ICE_FUZZ_SAYI ortam değişkeninden (varsayılan 300: günlük test). 10.000 girdilik koşu ölçüm kuyruğundan:
 * `ICE_FUZZ_SAYI=10000 ./gradlew :core:jvmTest --tests com.notauyumu.core.IceFuzzTest`. Sonuç
 * core/build/ice-fuzz.json'a yazılır. Belirlenimci: tohum ICE_FUZZ_TOHUM (varsayılan 20261203).
 */
class IceFuzzTest {
    private val sayi = System.getenv("ICE_FUZZ_SAYI")?.toIntOrNull() ?: 300
    private val tohum = System.getenv("ICE_FUZZ_TOHUM")?.toLongOrNull() ?: 20261203L

    private fun tohumlar(): List<ByteArray> = listOf(
        BozukKulliyat.gecerliPaket(), BozukKulliyat.gecerliPaket(eserSayisi = 3), BozukKulliyat.GECERLI_MUSICXML,
        BozukKulliyat.zip("paket.json" to BozukKulliyat.manifestMetni().encodeToByteArray(),
            "eserler/1/nota.json" to com.notauyumu.core.paket.ScoreCodec.encode(BozukKulliyat.kucukEser("E")).encodeToByteArray(), sikistir = false),
    ) + BozukKulliyat.girdiler().filter { !it.ad.startsWith("zip bombası") && !it.ad.startsWith("çok dosyalı") }.map { it.uret() }

    private fun bozJson(r: Random, s: String): String {
        if (s.isEmpty()) return s
        val i = r.nextInt(s.length)
        return when (r.nextInt(6)) {
            0 -> s.substring(0, i)
            1 -> s.substring(0, i) + listOf("[", "{", "\"", "}", "]", ",", ":", "null", "-1e999", "\\u12", "9".repeat(400)).random(r) + s.substring(i)
            2 -> s.replaceFirst(Regex("\\d+"), listOf("-1", "0", "99", "1e308", "\"x\"", "[]", "{}").random(r))
            3 -> s.replaceFirst(Regex("\"[a-zA-Z]+\""), listOf("\"\"", "\"../x\"", "\"/x\"", "1", "null", "[1]").random(r))
            4 -> s.substring(0, i) + "[".repeat(r.nextInt(1, 5000)) + s.substring(i)
            else -> s.substring(0, i) + s.substring(minOf(s.length, i + r.nextInt(1, 40)))
        }
    }

    private fun mutasyon(r: Random, t: ByteArray): ByteArray {
        // Girdilerin otuzda biri tohumun kendisi: kabul yolu da (atomik yerleşme, geçici klasörün silinmesi) sınansın
        if (r.nextInt(30) == 0) return t.copyOf()
        var b = t.copyOf()
        repeat(r.nextInt(1, 4)) {
            if (b.isEmpty()) { b = r.nextBytes(r.nextInt(1, 64)); return@repeat }
            val i = r.nextInt(b.size)
            b = when (r.nextInt(8)) {
                0 -> b.also { it[i] = (it[i].toInt() xor (1 shl r.nextInt(8))).toByte() }
                1 -> b.also { val n = minOf(b.size - i, r.nextInt(1, 16)); for (k in 0 until n) it[i + k] = r.nextInt(256).toByte() }
                2 -> b.copyOf(i)
                3 -> b.copyOf(i) + r.nextBytes(r.nextInt(1, 32)) + b.copyOfRange(i, b.size)
                4 -> { val n = minOf(b.size - i, r.nextInt(1, 512)); b.copyOf(i + n) + b.copyOfRange(i, i + n) + b.copyOfRange(i + n, b.size) }
                5 -> b.also { val n = minOf(b.size - i, r.nextInt(1, 64)); for (k in 0 until n) it[i + k] = 0 }
                6 -> b.also { val n = minOf(b.size - i, 4); for (k in 0 until n) it[i + k] = listOf(0xFF, 0x7F, 0x80, 0x00).random(r).toByte() }
                else -> yenidenPaketle(r, b) ?: b
            }
        }
        return b
    }

    /** Geçerli bir ZIP ise içindeki bir JSON'u bozup yeniden paketler (yapısal mutasyon); değilse null. */
    private fun yenidenPaketle(r: Random, b: ByteArray): ByteArray? = runCatching {
        val dosyalar = LinkedHashMap<String, ByteArray>()
        java.util.zip.ZipInputStream(b.inputStream()).use { z -> while (true) { val e = z.nextEntry ?: break; dosyalar[e.name] = z.readBytes() } }
        val jsonlar = dosyalar.keys.filter { it.endsWith(".json") }
        if (jsonlar.isEmpty()) return null
        val k = jsonlar.random(r)
        dosyalar[k] = bozJson(r, dosyalar.getValue(k).decodeToString()).encodeToByteArray()
        BozukKulliyat.zip(*dosyalar.map { it.key to it.value }.toTypedArray())
    }.getOrNull()

    @Test fun mutasyonFuzzu() {
        val r = Random(tohum)
        val tohumlar = tohumlar()
        val dizin = Files.createTempDirectory("ice-fuzz").toFile()
        val havuz = Executors.newSingleThreadExecutor { Thread(null, it, "ice-fuzz", 512L * 1024 * 1024).apply { isDaemon = true } }
        var cokme = 0; var asili = 0; var yarim = 0; var kabul = 0; var ret = 0
        val ornekler = ArrayList<String>()
        val kodlar = HashMap<String, Int>()
        var enUzunMs = 0L
        val bas0 = System.nanoTime()
        try {
            for (n in 0 until sayi) {
                val girdi = mutasyon(r, tohumlar[r.nextInt(tohumlar.size)])
                val f = File(dizin, "g.notauyumu").apply { writeBytes(girdi) }
                val hedef = File(dizin, "acik")
                val bas = System.nanoTime()
                val is_ = havuz.submit<String> {
                    val a = PaketAcici.ac(f, hedef)
                    val b = PaketZip.oku(girdi)
                    // Bellekte okunduysa notalar da çözülür (Android'in eski yolu); yalnız PaketException beklenir
                    (b as? IceSonuc.Tamam)?.deger?.let { p -> p.manifest.pieces.forEach { e -> try { p.score(e) } catch (x: com.notauyumu.core.paket.PaketException) { } } }
                    try { MusicXmlParser.parse(girdi, "x") } catch (x: ScoreFormatException) { }
                    when (a) {
                        is IceSonuc.Tamam -> { hedef.deleteRecursively(); "kabul" }
                        is IceSonuc.Ret -> a.hata.kod.name
                    }
                }
                val sonuc = try {
                    is_.get(5, TimeUnit.SECONDS)
                } catch (e: TimeoutException) {
                    is_.cancel(true); "ASILI"
                } catch (e: java.util.concurrent.ExecutionException) {
                    "ÇÖKME:" + (e.cause?.javaClass?.simpleName ?: "?")
                }
                val ms = (System.nanoTime() - bas) / 1_000_000
                enUzunMs = maxOf(enUzunMs, ms)
                when {
                    sonuc == "ASILI" -> { asili++; if (ornekler.size < 20) ornekler += "#$n asılı (${girdi.size} bayt)" }
                    sonuc.startsWith("ÇÖKME") -> { cokme++; if (ornekler.size < 20) ornekler += "#$n $sonuc" }
                    sonuc == "kabul" -> kabul++
                    else -> { ret++; kodlar.merge(sonuc, 1, Int::plus) }
                }
                if (sonuc != "kabul" && (hedef.exists() || dizin.listFiles()!!.any { it.name.startsWith(".acik") })) {
                    yarim++; hedef.deleteRecursively(); dizin.listFiles()!!.filter { it.name.startsWith(".acik") }.forEach { it.deleteRecursively() }
                }
                if (sonuc == "ASILI") break // asılı iş çalışmaya devam eder; sonraki ölçüm güvenilmez
            }
        } finally {
            havuz.shutdownNow()
            dizin.deleteRecursively()
        }
        val sureSn = (System.nanoTime() - bas0) / 1e9
        val ozet = """{"girdi":$sayi,"tohum":$tohum,"cokme":$cokme,"asili":$asili,"yarimVeri":$yarim,"kabul":$kabul,"ret":$ret,""" +
            """"enUzunMs":$enUzunMs,"sureSn":${"%.1f".format(java.util.Locale.ROOT, sureSn)},"kodlar":{${kodlar.entries.sortedBy { it.key }.joinToString(",") { "\"${it.key}\":${it.value}" }}}}"""
        println("ICE-FUZZ $ozet")
        ornekler.forEach { println("  $it") }
        runCatching { File("build/ice-fuzz.json").apply { parentFile.mkdirs() }.writeText(ozet + "\n") }
        assertEquals(0, cokme, "çökme: $ornekler")
        assertEquals(0, asili, "asılı: $ornekler")
        assertEquals(0, yarim, "yarım veri")
        assertTrue(kabul + ret + cokme + asili == sayi)
    }
}
