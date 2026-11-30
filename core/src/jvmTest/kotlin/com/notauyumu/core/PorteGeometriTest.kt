package com.notauyumu.core

import com.notauyumu.core.OmrLogicTest.Companion.loadGray
import com.notauyumu.core.omr.StaffFinder
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File

/**
 * Geliştirme aracı: GEOMETRI_DIR/<eser>/sayfa-*.png için porteleri ve sistemleri bulur, hazırlanmış sayfayı
 * (<eser>/hazir-XX.png) ve geometriyi (<eser>/geometri.json) yazar. Porte rolü özelliklerini Python'da
 * incelemek için kullanılır. Değişken yoksa hiçbir şey yapmaz.
 */
class PorteGeometriTest {
    @Test
    fun geometriDok() {
        val dir = System.getenv("GEOMETRI_DIR")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val only = System.getenv("GEOMETRI_ESER")?.split(',')?.toSet()
        dir.listFiles { x -> x.isDirectory && x.name != "cikti" }!!.sorted().forEach { eser ->
            if (only != null && eser.name !in only) return@forEach
            val sayfalar = ArrayList<Any?>()
            eser.listFiles { x -> x.name.startsWith("sayfa-") && x.extension == "png" }!!.sorted().forEachIndexed { pi, f ->
                val page = StaffFinder.preparePage(loadGray(f))
                val staves = StaffFinder.find(page)
                val systems = StaffFinder.systems(page, staves)
                val img = java.awt.image.BufferedImage(page.width, page.height, java.awt.image.BufferedImage.TYPE_BYTE_GRAY)
                img.raster.setDataElements(0, 0, page.width, page.height, page.pixels)
                javax.imageio.ImageIO.write(img, "png", File(eser, "hazir-%02d.png".format(pi + 1)))
                sayfalar += linkedMapOf(
                    "genislik" to page.width, "yukseklik" to page.height,
                    "sistemler" to systems.map { sys ->
                        sys.map { s ->
                            val xm = (s.x0 + s.x1) / 2.0
                            linkedMapOf("x0" to s.x0, "x1" to s.x1, "ust" to s.top(xm), "alt" to s.bottom(xm), "birim" to s.unit,
                                "xs" to s.xs.toList(), "usts" to s.tops.toList(), "alts" to s.bottoms.toList())
                        }
                    },
                )
            }
            File(eser, "geometri.json").writeText(Json.write(linkedMapOf("eser" to eser.name, "sayfalar" to sayfalar)))
            println("geometri ${eser.name}: ${sayfalar.size} sayfa")
        }
    }
}
