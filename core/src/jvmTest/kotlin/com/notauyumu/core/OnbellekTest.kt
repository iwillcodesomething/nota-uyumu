package com.notauyumu.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** GOREV-7 EK1 §5.3: ölçüm önbelleği. Sözleşme örneği scripts/test_onbellek.py ile aynı (Python ve Kotlin aynı anahtarı üretir). */
class OnbellekTest {
    private fun ornekAgac(): File = Files.createTempDirectory("onbellek-ornek").toFile().apply {
        File(this, "a").mkdirs(); File(this, "a/x.txt").writeText("x"); File(this, "b.txt").writeText("b")
    }

    @Test
    fun sozlesmeOrnegi_pythonlaAyni() {
        val d = ornekAgac()
        val kod = Onbellek.kodSurumu(d, listOf("a", "b.txt", "yok.onnx"))
        assertEquals("b4ae6a37e592b61b", kod)
        assertEquals("cc241f9784619da519fc36aad65ff5bc8e31925ac67e1957ec688fbf55a6ed7c", Onbellek.anahtar("abc", kod, "F-a=1"))
    }

    @Test
    fun ilkCagriHesaplar_ikincisiOkur_ayarDegisinceYenidenHesaplar() {
        val kok = Files.createTempDirectory("onbellek").toFile()
        var sayac = 0
        val o = Onbellek(kok, "perde", "k1")
        val hesapla = { sayac++; "egri".toByteArray() }
        assertArrayEquals("egri".toByteArray(), o.al("g", "x", hesapla = hesapla))
        assertArrayEquals("egri".toByteArray(), o.al("g", "x", hesapla = hesapla))
        assertEquals(1, sayac)
        o.al("g", "y", hesapla = hesapla)
        Onbellek(kok, "perde", "k2").al("g", "x", hesapla = hesapla)
        assertEquals(3, sayac)
        assertTrue(o.dosya("g", "x", "bin").path.startsWith(File(kok, "perde/k1").path))
    }

    @Test
    fun kodSurumu_yalnizAsamaDosyalarinaBagli() {
        val d = ornekAgac()
        File(d, "ilgisiz.txt").writeText("1")
        val s1 = Onbellek.kodSurumu(d, listOf("a", "b.txt"))
        File(d, "ilgisiz.txt").writeText("2")
        assertEquals(s1, Onbellek.kodSurumu(d, listOf("a", "b.txt")))
        File(d, "a/x.txt").writeText("y")
        assertNotEquals(s1, Onbellek.kodSurumu(d, listOf("a", "b.txt")))
    }

    @Test
    fun asamaYollari_pythonlaAyni() {
        val py = listOf("scripts/onbellek.py", "../scripts/onbellek.py").map(::File).first { it.exists() }.readText()
        for ((asama, yollar) in Onbellek.ASAMA_YOLLARI) {
            assertTrue("$asama Python'da tanımlı", py.contains("\"$asama\": ["))
            for (y in yollar) assertTrue("$asama: $y Python listesinde", py.contains(y.replace("core/src/commonMain/kotlin/com/notauyumu/core", "{_C}").replace("core/src/jvmMain/kotlin/com/notauyumu/core", "{_J}")))
        }
    }
}
