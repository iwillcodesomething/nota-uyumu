package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.FormIsaretBulucu
import com.notauyumu.core.omr.StaffFinder
import org.junit.Test
import java.io.File

/** Görev 3 A: form işaret bulucunun hata ayıklama dökümü (FORM_SAYFA=<eser>/sayfa-NN.png). Yerel. */
class FormIsaretAyrintiTest {
    @Test
    fun dok() {
        val yol = System.getenv("FORM_SAYFA") ?: return
        val f = listOf(File("../testdata-ozel/cikti/sayfalar/$yol"), File("testdata-ozel/cikti/sayfalar/$yol")).first { it.exists() }
        val page = StaffFinder.preparePage(loadGray(f))
        val staves = StaffFinder.find(page)
        FormIsaretBulucu.ayrinti = { println("AYR $it") }
        for ((i, sys) in StaffFinder.systems(page, staves).withIndex()) {
            val ust = sys.first()
            val n = (System.getenv("FORM_OLCU")?.split(',')?.getOrNull(i)?.toIntOrNull()) ?: (StaffFinder.barlines(page, ust).size + 1)
            println("AYR sistem $i ölçü=$n")
            FormIsaretBulucu.sistemde(page, sys, List(n) { 4.5 }).forEach { println("AYR -> $it") }
        }
        FormIsaretBulucu.ayrinti = null
    }
}
