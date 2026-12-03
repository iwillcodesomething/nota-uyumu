package com.notauyumu.core

import com.notauyumu.core.ice.BozukKulliyat
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketZip
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * EK2 E1 adım 0: bozuk girdi külliyatı çekirdeğin eski okuma yollarına (PaketZip.read, MusicXmlParser.parse) verilir.
 * Kabul edilen sonuç: geçerli girdi ya da beklenen tür istisna (PaketException / ScoreFormatException). Başka her
 * istisna ya da Error (StackOverflowError, OutOfMemoryError) arayüze sızar; tablo raporda ve docs/hafiza/MIMARI.md'de.
 */
class IceYenidenUretmeTest {
    private fun sonuc(f: () -> Unit): String = try {
        f(); "kabul"
    } catch (e: PaketException) { "ret (PaketException)" } catch (e: ScoreFormatException) { "ret (ScoreFormatException)" } catch (e: Throwable) { "SIZINTI: ${e.javaClass.simpleName}" }

    @Test fun eskiYollarTablosu() {
        val satirlar = ArrayList<String>()
        var sizinti = 0
        for (g in BozukKulliyat.girdiler()) {
            val b = g.uret()
            val p = sonuc { PaketZip.read(b) }
            val x = sonuc { MusicXmlParser.parse(b, "x") }
            if (p.startsWith("SIZINTI") || x.startsWith("SIZINTI")) sizinti++
            satirlar += "| ${g.ad} | $p | $x |"
        }
        println("| Girdi | PaketZip.read | MusicXmlParser.parse |\n|---|---|---|\n" + satirlar.joinToString("\n"))
        println("sızıntı: $sizinti / ${satirlar.size}")
        assertTrue(sizinti == 0, "çekirdek okuyucularda $sizinti girdi beklenmeyen istisna sızdırıyor")
    }
}
