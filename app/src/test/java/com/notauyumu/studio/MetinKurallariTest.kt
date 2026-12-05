package com.notauyumu.studio

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Metin kuralları (docs/TASARIM.md §3, UYUM-GOREVI §3 Metin): arayüz metinleri tek kaynakta (strings.xml) ve
 * TASARIM kurallarına uyar. Robolectric gerekmez; dosyaları düz metin olarak okur.
 */
class MetinKurallariTest {
    private val kok = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
    /** strings.xml ve GOREV-6'nın ayrı dosyası (strings_yardim.xml): values altındaki bütün strings*.xml. */
    private val strings = File(kok, "res/values").listFiles { f -> f.name.startsWith("strings") && f.extension == "xml" }!!
        .sortedBy { it.name }.joinToString("\n") { it.readText() }

    /** name → metin (string ve plurals item'ları). */
    private val metinler: List<Pair<String, String>> = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""").findAll(strings)
        .map { it.groupValues[1] to it.groupValues[2] }.toList() +
        Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).findAll(strings).flatMap { p ->
            Regex("""<item[^>]*>(.*?)</item>""").findAll(p.groupValues[2]).map { p.groupValues[1] to it.groupValues[1] }
        }.toList()

    private fun ihlal(ad: String, kosul: (String) -> Boolean): List<String> = metinler.filter { kosul(it.second) }.map { "${it.first}: ${it.second}" }

    private fun yok(kural: String, liste: List<String>) = assertTrue("$kural:\n" + liste.joinToString("\n"), liste.isEmpty())

    @Test fun metinlerVar() = assertTrue(metinler.size > 100)

    @Test fun unlemYok() = yok("Ünlem", ihlal("!") { "!" in it })

    @Test fun ortaNoktaAyiriciYok() = yok("\" · \" ayırıcı", ihlal(" · ") { " · " in it })

    @Test fun notaSimgesiYok() = yok("♩ simgesi", ihlal("♩") { "♩" in it || "¢" in it || "½" in it })

    @Test fun uzunCizgiYok() = yok("Uzun çizgi (—)", ihlal("—") { "—" in it && it.trim() != "—" })

    @Test fun abartiYok() = yok("Abartı/karne dili", ihlal("abartı") { m ->
        listOf("başarıyla", "harika", "mükemmel", "süper", "tebrik", "bravo").any { m.lowercase().contains(it) }
    })

    @Test fun bizDiliYok() = yok("Biz-dili", ihlal("biz") { m ->
        Regex("""\b\p{L}{3,}(y?alım|y?elim|y?alim)\b""").containsMatchIn(m.lowercase()) || Regex("""\b(biz|bizim)\b""").containsMatchIn(m.lowercase())
    })

    @Test fun buyukHarfliEtiketYok() {
        // Kısaltmalar ve özel adlar (lisans, veri kümesi) büyük harfle kalır
        val kisaltma = setOf("PDF", "WAV", "CSV", "AGPL", "GNU", "MIT", "ONNX", "API", "MB", "PDMX", "SIL", "APK", "MIUI", "POCO", "ZIP", "XML", "OGG", "FLAC")
        yok("Büyük harfli sözcük", ihlal("BÜYÜK") { m ->
            Regex("""\b[A-ZÇĞİÖŞÜ]{3,}\b""").findAll(m.replace(Regex("https?://\\S+"), "")).any { it.value !in kisaltma }
        })
    }

    /** Kotlin kaynaklarında Text("…"), contentDescription ya da ileti olarak elle yazılmış Türkçe metin kalmamalı. */
    @Test fun kotlindeElleMetinYok() {
        val harf = "[A-Za-zÇĞİÖŞÜçğıöşü]"
        val desen = Regex("""(Text\(|contentDescription = |onClickLabel = |message = |ScoreFormatException\(|progress\([^"]*, |Icon\([^"]*, )"$harf""")
        val bulunan = File(kok, "java").walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, satir -> if (desen.containsMatchIn(satir)) "${f.name}:${i + 1}: ${satir.trim()}" else null }
        }.toList()
        yok("Kotlin'de elle yazılmış arayüz metni", bulunan)
    }
}
