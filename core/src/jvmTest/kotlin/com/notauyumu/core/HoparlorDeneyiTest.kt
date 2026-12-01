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
        val sb = StringBuilder("| Zincir | Koşul | Haksız ceza (hoparlör kaynaklı) | Yanlışı doğru sayma: toplam (hoparlör kaynaklı) | Kulaklıkla da yanlışı doğru sayma | Kapsama (unison hariç) | Puan farkı (aynı notalar) medyan / %95 | Toplam puan farkı medyan | ±50 cent kulaklıkla aynı karar | Cent hatası RMSE (kulaklık) | Not (doğru/yanlış) | Ürün puan veriyor (2.9) |\n|---|---|---|---|---|---|---|---|---|---|---|---|\n")
        for ((ad, z) in zincirler) for (k in kosullar) {
            val sonuc = ArrayList<HoparlorDeneyi.NotaSonuc>(); val puan = ArrayList<DoubleArray>()
            for (p in eser.lines) for (t in 0 until tohum) {
                val (s, pp) = HoparlorDeneyi.calistir(k, z, p, eser, 1000L * t + p.id.hashCode())
                sonuc += s; puan += pp
                if (System.getenv("DETAY") == "1" && kotlin.math.abs(pp[0] - pp[1]) > 4) {
                    val ozel = s.filter { it.karar != null }.joinToString(" ") { "${it.hata.name.take(4)}:${if (it.karar == true) "D" else "Y"}${if (it.temiz == true) "d" else "y"}" }
                    println("FARK ${p.name} t$t hop=%.1f temiz=%.1f | $ozel".format(pp[0], pp[1]))
                }
            }
            val o = HoparlorDeneyi.ozet(sonuc, puan)
            if (System.getenv("DETAY") == "1") sonuc.groupBy { it.hata }.forEach { (h, l) ->
                val f = l.mapNotNull { r -> r.sapma?.let { it - h.cent } }.takeIf { kotlin.math.abs(h.cent) <= 100 }
                val ft = l.mapNotNull { r -> r.temizSapma?.let { it - h.cent } }.takeIf { kotlin.math.abs(h.cent) <= 100 }
                if (!f.isNullOrEmpty()) println("KAYMA $h hop_ort=%.1f hop_sd=%.1f temiz_ort=%.1f".format(f.average(), kotlin.math.sqrt(f.sumOf { (it - f.average()).let { d -> d * d } } / f.size), ft?.average() ?: 0.0))
                val d = l.filter { it.karar != null }
                println("DETAY $ad ${k.ad} $h n=${l.size} unison=${l.count { it.unison }} temiz_dogru=${l.count { it.temiz == true }} doğru_sayıldı=${d.count { it.karar == true }} yanlış_sayıldı=${d.count { it.karar == false }} değerlendirilmedi=${l.count { it.karar == null }}")
            }
            val satir = "| $ad | ${k.ad}${if (k.kendiCalar) " (kendi partisi çalıyor)" else ""} | %.1f%% | %.1f%% (%.1f%%) | %.1f%% | %.0f%% | %.1f / %.1f | %.1f | %.0f%% | %.1f (%.1f) | %d / %d | %.0f%% |".format(
                o.haksizCeza * 100, o.yanlisDogru * 100, o.yanlisDogruHoparlor * 100, o.yanlisDogruKulaklik * 100, o.kapsama * 100, o.puanFarkiMedyan, o.puanFarki95, o.toplamFarkMedyan, o.sinirUyum * 100, o.centRmse, o.temizCentRmse, o.doguNot, o.yanlisNot, o.puanVerilen * 100)
            println("HOPARLOR $satir"); sb.appendLine(satir)
        }
        return sb.toString()
    }

    @Test
    fun deney() {
        val tam = System.getenv("HOPARLOR_DENEYI") == "1"
        System.getenv("HP_TABAN")?.toDoubleOrNull()?.let { com.notauyumu.core.hoparlor.HedefliPerdeSebep.tabanDb = it }
        System.getenv("HP_BUTUNLUK")?.toDoubleOrNull()?.let { com.notauyumu.core.hoparlor.HedefliPerdeSebep.butunluk = it }
        System.getenv("HP_KANIT")?.toDoubleOrNull()?.let { com.notauyumu.core.hoparlor.HedefliPerdeSebep.kanitDb = it }
        if (System.getenv("HOPARLOR_KULAKLIK") == "1") { println(tablo(zincirler(), listOf(Kosul("kulaklık (yankı yok)", koristYankiDb = 80.0)), 6)); return }
        System.getenv("KOSUL")?.toIntOrNull()?.let { println(tablo(zincirler(), listOf(HoparlorDeneyi.KOSULLAR[it]), 6)); return }
        val kosullar = if (tam) HoparlorDeneyi.KOSULLAR + HoparlorDeneyi.KOSULLAR[1].copy(kendiCalar = true) else listOf(HoparlorDeneyi.KOSULLAR[1])
        HoparlorDeneyi.gercekciDagilim = System.getenv("DAGILIM") == "gercekci"
        val t = tablo(zincirler(), kosullar, System.getenv("TOHUM")?.toIntOrNull() ?: if (tam) 6 else 1)
        File("build").mkdirs(); File("build/hoparlor-deneyi.md").writeText(t)
    }

    companion object {
        fun zincirler(): List<Pair<String, Zincir>> = listOfNotNull(
            ("YIN (bugünkü)" to HoparlorDeneyi.YIN).takeIf { System.getenv("ZINCIR")?.contains("yin") != false },
            ("2.5 hedefli" to HoparlorDeneyi.hedefli()).takeIf { System.getenv("ZINCIR")?.contains("hedefli") != false },
            ("2.4 yankı silici + YIN" to HoparlorDeneyi.AEC_YIN).takeIf { System.getenv("ZINCIR")?.contains("aecyin") == true },
            ("2.4 + 2.5 (hepsi)" to HoparlorDeneyi.hedefli(aec = { HoparlorDeneyi.aec(it) })).takeIf { System.getenv("ZINCIR")?.contains("hepsi") == true },
        )
    }
}
