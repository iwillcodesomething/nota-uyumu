package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.log10

/**
 * K-076 3(c) tur 3 teşhisi (yalnız KALINTI_TESHIS=1; duman/küçük küme, seçim değil): örnek başına referans hizası,
 * doğrusal kestirimin açıkladığı güç payı ([KalintiTemizleyici.Sonuc.aciklananPay]) koristin partisi dışında ERLE
 * ([KalintiTemizleyici.Sonuc.disErleDb]), kalıntı gri oranı. Külliyat [KontrolRefustuTest] ile aynı (KONTROL_REFUSTU_DIZIN/KUME).
 */
class KalintiTeshisTest {
    @Test
    fun teshis() {
        assumeTrue("KALINTI_TESHIS=1 değil", System.getenv("KALINTI_TESHIS") == "1")
        val kok = File(System.getenv("KONTROL_REFUSTU_DIZIN") ?: "../testdata-ozel/kontrol-refustu")
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "duman"
        val dizinler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }?.sortedBy { it.name } ?: emptyList()
        assumeTrue(dizinler.isNotEmpty())
        val ka = KalintiTemizleyici.Ayar(oranEsikDb = 3.0)
        val motor = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = ka))
        val eserler = HashMap<String, Score>()
        val satirlar = sortedMapOf<String, String>()
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            @Suppress("UNCHECKED_CAST") val r = d["refustu"] as Map<String, Any?>
            val sr = (d["sr"] as Number).toInt()
            val ses = KontrolRefustuTest.sesOku(File(dir, d["kayit_dosyasi"] as String), sr)
            val ref = (d["referans_dosyasi"] as String?)?.let { KontrolRefustuTest.sesOku(File(dir, it), sr) }
            val e = synchronized(eserler) { eserler.getOrPut(d["eser"] as String) { ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText()) } }
            val parti = d["parti"] as String
            val g = KontrolGirdisi(ses, sr, e, d["eser"] as String, parti, calinanReferans = ref, calinanReferansOrnekleme = if (ref != null) sr else 0)
            val on = motor.referansOnHizala(g)
            val h = on?.kalintiHizasi
            val sb = StringBuilder("${dir.name} ${d["kosul"]} ${r["tur"]} duzey=${"%.1f".format((r["duzey_db"] as Number?)?.toDouble() ?: Double.NaN)} " +
                "hop=${(r["hoparlor"] as Map<*, *>?)?.get("tur")} hatali=${d["hatali"]}")
            if (on != null) sb.append(" icerir=${on.hizalama.icerir} z=${"%.1f".format(on.hizalama.enIyiZ)} parca=${on.hizalama.parcalar.count { !it.kromaYedek }} kapsanan=${"%.1f".format(on.hizalama.kapsananSn)}/${"%.1f".format(ses.size.toDouble() / sr)} eslem=${on.eslem != null}")
            if (ref != null && h != null) {
                val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, h, e, parti, ka)
                sb.append(" pay=${"%.1f".format(10 * log10(t.aciklananPay))}dB disErle=${"%.1f".format(t.disErleDb)}dB disRef=${"%.2f".format(t.disRefPay)} disGuclu=${"%.1f".format(t.disErleGucluDb)}dB")
                val c = Cikarim.sesten(t.ses, sr)
                val tani = HashMap<String, Double>()
                val s = motor.degerlendir(g, c, { _, _ -> }, tani, t, on)
                sb.append(" kgri=${"%.2f".format(tani["kalinti_gri"] ?: Double.NaN)} guvenilmez=${s.eslikNedeniyleGuvenilmez}")
                val oranlar = t.notalar.map { it.yaziliOranDb }.sorted()
                if (oranlar.isNotEmpty()) sb.append(" yaziliOran medyan=${"%.1f".format(oranlar[oranlar.size / 2])}")
            }
            dir.name to sb.toString()
        }) { _, (a, b) -> satirlar[a] = b }
        val metin = satirlar.values.joinToString("\n")
        System.getenv("KALINTI_TESHIS_CIKTI")?.let { File(it).writeText(metin + "\n") }
        println("KALINTI_TESHIS\n$metin")
    }
}
