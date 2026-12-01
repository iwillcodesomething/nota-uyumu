package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater

/** PdfTempo: elle kurulan küçük PDF'lerle (telifsiz) metin katmanından tempo okuma. */
class PdfTempoTest {
    private fun flate(s: String): String {
        val d = Deflater(); d.setInput(s.toByteArray(Charsets.ISO_8859_1)); d.finish()
        val out = ByteArrayOutputStream(); val buf = ByteArray(4096)
        while (!d.finished()) { val n = d.deflate(buf); out.write(buf, 0, n) }
        return String(out.toByteArray(), Charsets.ISO_8859_1)
    }

    private fun akis(icerik: String, sikistir: Boolean, ek: String = ""): String {
        val v = if (sikistir) flate(icerik) else icerik
        return "<< /Length ${v.length}${if (sikistir) " /Filter /FlateDecode" else ""}$ek >>\nstream\n$v\nendstream"
    }

    /** [nesneler]: 1'den başlayarak sıralı nesne gövdeleri; 1 katalog, 2 sayfalar, 3 sayfa olmalı. */
    private fun pdf(nesneler: List<String>): ByteArray {
        val sb = StringBuilder("%PDF-1.4\n")
        nesneler.forEachIndexed { i, g -> sb.append("${i + 1} 0 obj\n$g\nendobj\n") }
        sb.append("trailer << /Root 1 0 R >>\n%%EOF")
        return sb.toString().toByteArray(Charsets.ISO_8859_1)
    }

    private fun tekYazi(icerik: String, sikistir: Boolean = false) = pdf(listOf(
        "<< /Type /Catalog /Pages 2 0 R >>",
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        "<< /Type /Page /Parent 2 0 R /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>",
        akis(icerik, sikistir),
        "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>",
    ))

    @Test
    fun duzMetinVeVurusBirimi() {
        assertEquals(120.0, PdfTempo.oku(tekYazi("BT /F1 12 Tf 50 700 Td (Allegro q = 120) Tj ET"))!!.bpm, 1e-9)
        // Harf harf konumlanmış ve sıkıştırılmış: "1 1 2"
        assertEquals(112.0, PdfTempo.oku(tekYazi("BT /F1 12 Tf 50 700 Td (q) Tj 10 0 Td (=) Tj 10 0 Td (1) Tj 5 0 Td (1) Tj 5 0 Td (2) Tj ET", sikistir = true))!!.bpm, 1e-9)
        // Yarım nota birimi (Maestro'da h): h = 60 → çeyrek 120
        assertEquals(120.0, PdfTempo.oku(tekYazi("BT /F1 12 Tf (h = 60) Tj ET"))!!.bpm, 1e-9)
        // Sözlü tempo
        assertEquals(80.0, PdfTempo.oku(tekYazi("BT /F1 12 Tf (Andante con moto) Tj ET"))!!.bpm, 1e-9)
        // Ölçü numarası gibi alakasız sayılar tempo sayılmaz; metin yoksa null
        assertNull(PdfTempo.oku(tekYazi("BT /F1 12 Tf (Soprano 12 Alto 13) Tj ET")))
        assertNull(PdfTempo.oku(tekYazi("q 100 0 0 100 0 0 cm /Im1 Do Q")))
    }

    @Test
    fun identityHVeToUnicodeTablosu() {
        // Glif kodları: 0001 → U+E1D5 (SMuFL çeyrek), 0002 → '=', 0003..0005 → '9','6',' ' (bfrange ile rakamlar)
        val cmap = """/CIDInit /ProcSet findresource begin 12 dict begin begincmap
            1 begincodespacerange <0000> <FFFF> endcodespacerange
            2 beginbfchar <0001> <E1D5> <0002> <003D> endbfchar
            1 beginbfrange <0010> <0019> <0030> endbfrange
            endcmap CMapName currentdict /CMap defineresource pop end end"""
        val icerik = "BT /F1 12 Tf <0001> Tj 8 0 Td <0002> Tj 8 0 Td <00190016> Tj ET" // ♩ = 96
        val b = pdf(listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>",
            akis(icerik, true),
            "<< /Type /Font /Subtype /Type0 /BaseFont /Leland /Encoding /Identity-H /ToUnicode 6 0 R >>",
            akis(cmap, true),
        ))
        val s = PdfTempo.oku(b)!!
        assertEquals(96.0, s.bpm, 1e-9)
    }

    @Test
    fun formNesnesiIcindekiMetinVeMirasKaynak() {
        // Sayfa yalnız bir form nesnesi çizer; metin ve yazı tipi formun kendi kaynaklarında. Kaynak /Pages'ten miras.
        val b = pdf(listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 /Resources << /XObject << /Fm0 5 0 R >> >> >>",
            "<< /Type /Page /Parent 2 0 R /Contents 4 0 R >>",
            akis("q /Fm0 Do Q", false),
            akis("BT /F1 10 Tf (With intensity \\( q = 138\\)) Tj ET", true, " /Type /XObject /Subtype /Form /Resources << /Font << /F1 6 0 R >> >>"),
            "<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman /Encoding /WinAnsiEncoding >>",
        ))
        assertEquals(138.0, PdfTempo.oku(b)!!.bpm, 1e-9)
    }

    @Test
    fun bozukGirdiHataAtmaz() {
        assertNull(PdfTempo.oku("bu bir pdf değil".toByteArray()))
        assertNull(PdfTempo.oku(ByteArray(0)))
    }
}
