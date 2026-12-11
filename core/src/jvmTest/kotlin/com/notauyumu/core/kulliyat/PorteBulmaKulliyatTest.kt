package com.notauyumu.core.kulliyat

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.StaffFinder
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File

/**
 * K-097 (v6 porte bulma) ölçüm dökümü; ön-kayıt `docs/olcumler/v6-porte-onkayit.md`. Külliyatın gravür sayfalarında
 * porte bulucu (StaffFinder.preparePage → find → systems) koşulur; sayfa başına bulunan sistemlerin porte sayıları
 * JSON'a yazılır. Doğru düzen (sayfa başına sistem ve sistem başına porte) Verovio SVG'sinden ayrıca üretilir
 * (depo dışı betik); puanlama depo dışı. homr ve OCR yok (hızlı).
 *
 * Ortam: PORTE_OLC=1, KULLIYAT_KUME=dev|egitim-bozuk, NOTA_YARI=egitim|dis|hepsi (NotaOkumaKulliyatTest ile aynı
 * ayrım), PORTE_YONTEM=P0|P1|P2|P3, PORTE_RESIM=<dizin> (tanı: bulunan portelerin işaretli küçük resmi; yalnız eğitim).
 * Çıktı: <külliyat>/sonuc/<küme>/porte/<yöntem>-<yarı>.json.
 */
class PorteBulmaKulliyatTest {
    @Test
    fun porteBulma() {
        if (System.getenv("PORTE_OLC") != "1") return
        val yontem = System.getenv("PORTE_YONTEM") ?: "P0"
        NotaOkumaKulliyatTest.porteYontemi(yontem)
        val yari = System.getenv("NOTA_YARI") ?: "egitim"
        val kok = KulliyatVeri.kok() ?: return
        val kume = KulliyatVeri.kume()
        val hepsi = KulliyatVeri.parcalar(kok, kume).filter { File(it, "gravur/sayfa-1.png").exists() }.sortedBy { it.name }
        val secili = when (yari) { "egitim" -> hepsi.filterIndexed { i, _ -> i % 2 == 0 }; "dis" -> hepsi.filterIndexed { i, _ -> i % 2 == 1 }; else -> hepsi }
            .let { l -> System.getenv("NOTA_PARCA")?.split(',')?.toSet()?.let { k -> l.filter { it.name in k } } ?: l }
        val resim = System.getenv("PORTE_RESIM")?.let { File(it).apply { mkdirs() } }
        val girdiler = secili.map { p -> p.name to File(p, "gravur").listFiles { x -> x.name.startsWith("sayfa-") }!!.sortedBy { it.name.filter(Char::isDigit).toInt() } }
        val satirlar = ArrayList<Map<String, Any?>>()
        val t0 = System.nanoTime()
        KulliyatVeri.paralelSirali(girdiler, { (ad, sayfalar) ->
            sayfalar.mapIndexed { i, f ->
                val sp = StaffFinder.sayfaPorteleri(StaffFinder.preparePage(loadGray(f)))
                val page = sp.page; val staves = sp.staves; val sys = sp.systems
                if (resim != null) isaretle(page, staves, File(resim, "$ad-${i + 1}.png"))
                linkedMapOf<String, Any?>("sistemler" to sys.map { it.size }, "birim" to staves.map { "%.1f".format(it.unit) })
            }
        }) { (ad, _), sayfalar ->
            satirlar += linkedMapOf("parca" to ad, "sayfalar" to sayfalar)
            println("PORTE $ad ${sayfalar.joinToString(" ") { (it["sistemler"] as List<*>).joinToString(",", "[", "]") }}")
        }
        val cikis = File(kok, "sonuc/$kume/porte/$yontem-$yari.json").apply { parentFile.mkdirs() }
        cikis.writeText(Json.write(linkedMapOf("yontem" to yontem, "yari" to yari, "sure_sn" to (System.nanoTime() - t0) / 1e9, "parcalar" to satirlar)))
        println("PORTE bitti: ${satirlar.size} parça → $cikis")
    }

    /** Tanı: hazırlanmış sayfanın yarı boyutu, bulunan portelerin üst/alt çizgisi koyu. */
    private fun isaretle(page: com.notauyumu.core.omr.GrayImage, staves: List<com.notauyumu.core.omr.Staff>, f: File) {
        val w = page.width / 2; val h = page.height / 2
        val bi = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) { val g = page[2 * x, 2 * y]; bi.setRGB(x, y, (g shl 16) or (g shl 8) or g) }
        for (s in staves) for (x in s.x0 until s.x1 step 2) {
            for (yy in listOf(s.top(x.toDouble()), s.bottom(x.toDouble()))) {
                val py = (yy / 2).toInt(); val px = x / 2
                if (py in 0 until h && px in 0 until w) bi.setRGB(px, py, 0xFF0000)
            }
        }
        javax.imageio.ImageIO.write(bi, "png", f)
    }
}
