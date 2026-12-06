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
            if (on != null && System.getenv("KALINTI_TESHIS_HIZA") == "1") {
                for (p in on.hizalama.parcalar) sb.append("\n    parça kayıt ${"%.2f".format(p.kayitBas)}-${"%.2f".format(p.kayitSon)} ref ${"%.2f".format(p.refBas)}-${"%.2f".format(p.refSon)} kroma=${p.kromaYedek}" +
                    (on.eslem?.let { e -> " nota ${"%.2f".format(e.notaSn(p.refBas))}-${"%.2f".format(e.notaSn(p.refSon))}" } ?: ""))
                @Suppress("UNCHECKED_CAST") val ry = r["referans_yeri"] as Map<String, Any?>?
                @Suppress("UNCHECKED_CAST") (ry?.get("parcalar") as List<Map<String, Any?>>?)?.forEach { q ->
                    sb.append("\n    GERÇEK kayıt ${"%.2f".format((q["kayit_bas"] as Number).toDouble())}-${"%.2f".format((q["kayit_son"] as Number).toDouble())} ref ${"%.2f".format((q["referans_bas"] as Number).toDouble())} bosluk ${ry["bas_bosluk_sn"]}")
                }
            }
            if (ref != null && h != null) {
                val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, h, e, parti, ka)
                sb.append(" pay=${"%.1f".format(10 * log10(t.aciklananPay))}dB disErle=${"%.1f".format(t.disErleDb)}dB disRef=${"%.2f".format(t.disRefPay)} disGuclu=${"%.1f".format(t.disErleGucluDb)}dB")
                val c = Cikarim.sesten(t.ses, sr)
                val tani = HashMap<String, Double>()
                val s = motor.degerlendir(g, c, { _, _ -> }, tani, t, on)
                sb.append(" kgri=${"%.2f".format(tani["kalinti_gri"] ?: Double.NaN)} guvenilmez=${s.eslikNedeniyleGuvenilmez}")
                sb.append("\n    düzey(dB:q25/q50 dB,n) " + t.duzeyOran.withIndex().filter { it.value[2] > 0 }.joinToString(" ") { (j, v) -> "${15 + 5 * j}:${"%.1f".format(10 * v[0])}/${"%.1f".format(10 * v[1])},${v[2].toInt()}" })
                if (d["kosul"] == "susar" || System.getenv("KALINTI_TESHIS_NOTA") == "1") {
                    // bayrak öncesi: kayıt düzeyi "güvenilir değil" hiç tetiklenmesin
                    val m2 = SembolikKontrolMotoru(motor.ayar.copy(kalinti = ka.copy(kayitGriEsik = 2.0)))
                    val s2 = m2.degerlendir(g, c, { _, _ -> }, null, t.kararAyari(ka.copy(kayitGriEsik = 2.0)), on)
                    val tonC = s2.ton.let { gt -> { ts: Double -> if (gt == null) 0.0 else gt.kaymaCent + gt.egimCentDk / 60 * ts } }
                    sb.append("\n    ton=${s2.ton}")
                    for (n in s2.notalar) if (n.durum != NotaDurumu.DEGERLENDIRILEMEDI) {
                        val olc = n.yaziliMidi + ((n.sapmaCent ?: 0.0) + tonC(((n.kayitBasSn ?: 0.0) + (n.kayitSonSn ?: 0.0)) / 2)) / 100
                        sb.append("\n    ${n.durum} i=${n.notaIndeksi} olcu=${n.olcu} yazili=${n.yaziliMidi} sapma=${"%.0f".format(n.sapmaCent ?: Double.NaN)} " +
                            "t=${"%.2f".format(n.kayitBasSn ?: -1.0)}-${"%.2f".format(n.kayitSonSn ?: -1.0)} oran=${"%.1f".format(t.oranDb(n.kayitBasSn ?: 0.0, n.kayitSonSn ?: 0.0, olc))} " +
                            t.bilesenler(n.kayitBasSn ?: 0.0, n.kayitSonSn ?: 0.0, olc).let { b -> "E/G=${"%.1f".format(10 * log10(b[0] / b[2]))} K/G=${"%.1f".format(10 * log10(b[1] / b[2]))}" })
                    }
                    for (h in s2.hatalar) sb.append("\n    HATA ${h.tur} ${h.notaIndeksleri} t=${"%.2f".format(h.kayitBasSn)}-${"%.2f".format(h.kayitSonSn)}")
                }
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
