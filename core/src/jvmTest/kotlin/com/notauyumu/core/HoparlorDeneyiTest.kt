package com.notauyumu.core

import com.notauyumu.core.HoparlorDeneyi.Kosul
import com.notauyumu.core.HoparlorDeneyi.Zincir
import org.junit.Test
import java.io.File

/**
 * Hoparlör deneyi koşucusu. Tam tarama: HOPARLOR_DENEYI=1 (her koşul × 4 parti × [tohum] tekrar). Sonuç tablosu
 * build/hoparlor-deneyi.md'ye yazılır ve docs/HOPARLOR.md'ye taşınır.
 */
class HoparlorDeneyiTest {
    private val eser = HoparlorDeneyi.eser()

    fun tablo(zincirler: List<Pair<String, Zincir>>, kosullar: List<Kosul>, tohum: Int): String {
        val sb = StringBuilder("| Zincir | Koşul | Haksız ceza | Yanlışı doğru sayma | Kapsama (unison hariç) | Puan farkı medyan / %95 | Not (doğru/yanlış) |\n|---|---|---|---|---|---|---|\n")
        for ((ad, z) in zincirler) for (k in kosullar) {
            val sonuc = ArrayList<HoparlorDeneyi.NotaSonuc>(); val puan = ArrayList<Pair<Double, Double>>()
            for (p in eser.lines) for (t in 0 until tohum) {
                val (s, pp) = HoparlorDeneyi.calistir(k, z, p, eser, 1000L * t + p.id.hashCode())
                sonuc += s; puan += pp
            }
            val o = HoparlorDeneyi.ozet(sonuc, puan)
            val satir = "| $ad | ${k.ad}${if (k.kendiCalar) " (kendi partisi çalıyor)" else ""} | %.1f%% | %.1f%% | %.0f%% | %.1f / %.1f | %d / %d |".format(
                o.haksizCeza * 100, o.yanlisDogru * 100, o.kapsama * 100, o.puanFarkiMedyan, o.puanFarki95, o.doguNot, o.yanlisNot)
            println("HOPARLOR $satir"); sb.appendLine(satir)
        }
        return sb.toString()
    }

    @Test
    fun deney() {
        val tam = System.getenv("HOPARLOR_DENEYI") == "1"
        if (System.getenv("HOPARLOR_KULAKLIK") == "1") { println(tablo(zincirler(), listOf(Kosul("kulaklık (yankı yok)", koristYankiDb = 80.0)), 6)); return }
        val kosullar = if (tam) HoparlorDeneyi.KOSULLAR + HoparlorDeneyi.KOSULLAR[1].copy(kendiCalar = true) else listOf(HoparlorDeneyi.KOSULLAR[1])
        val t = tablo(zincirler(), kosullar, if (tam) 6 else 1)
        File("build").mkdirs(); File("build/hoparlor-deneyi.md").writeText(t)
    }

    companion object {
        fun zincirler(): List<Pair<String, Zincir>> = listOf("YIN (bugünkü)" to HoparlorDeneyi.YIN)
    }
}
