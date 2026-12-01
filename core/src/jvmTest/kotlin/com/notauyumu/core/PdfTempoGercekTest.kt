package com.notauyumu.core

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Özel PDF'lerde (repoya girmez) metin katmanından tempo okuma; yalnız GERCEK_SES=1 ile. Çıktıda yalnız sayılar. */
class PdfTempoGercekTest {
    @Test
    fun ozelPdfler() {
        assumeTrue(System.getenv("GERCEK_SES") == "1")
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        for (f in ozel.listFiles { x -> x.name.endsWith(".pdf") }!!.sortedBy { it.name }) {
            val t0 = System.nanoTime()
            val s = PdfTempo.oku(f.readBytes())
            if (System.getenv("PDF_METIN") == "1") println("PDFMETIN ${f.name} | ${PdfTempo.ilkSayfaMetni(f.readBytes())?.take(300)?.map { if (it.code in 32..126 || it.isLetter()) it else '·' }?.joinToString("")}")
            println("PDFTEMPO ${f.name} | ${s?.bpm} | ${s?.metin} | ${(System.nanoTime() - t0) / 1_000_000} ms")
        }
    }
}
