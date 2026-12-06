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
        // tur 4: KALINTI_TESHIS_TON (cent) ton tavanı adayı, KALINTI_TESHIS_SINAMA (dB) sınama adayı (varsayılan ikisi kapalı)
        val ka = KalintiTemizleyici.Ayar(oranEsikDb = 3.0, tonTavanCent = System.getenv("KALINTI_TESHIS_TON")?.toDouble(),
            sizintiSinamaDb = System.getenv("KALINTI_TESHIS_SINAMA")?.toDouble(), cvOlc = true)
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
            // KALINTI_TESHIS_KAHIN=1: hiza dogruluk.json'dan (bilinen; teşhis karşılaştırması)
            val h = if (System.getenv("KALINTI_TESHIS_KAHIN") == "1") {
                @Suppress("UNCHECKED_CAST") val ry = r["referans_yeri"] as Map<String, Any?>
                @Suppress("UNCHECKED_CAST") val pl = ry["parcalar"] as List<Map<String, Any?>>
                KalintiTemizleyici.ReferansHizasi(pl.map { q -> KalintiTemizleyici.HizaParcasi((q["kayit_bas"] as Number).toDouble(), (q["kayit_son"] as Number).toDouble(),
                    (q["referans_bas"] as Number).toDouble(), (q["hiz"] as Number?)?.toDouble() ?: 1.0) }, (ry["bas_bosluk_sn"] as Number).toDouble())
            } else on?.kalintiHizasi
            val sb = StringBuilder("${dir.name} ${d["kosul"]} ${r["tur"]} duzey=${"%.1f".format((r["duzey_db"] as Number?)?.toDouble() ?: Double.NaN)} " +
                "hop=${(r["hoparlor"] as Map<*, *>?)?.get("tur")} hatali=${d["hatali"]}")
            if (on != null) sb.append(" icerir=${on.hizalama.icerir} z=${"%.1f".format(on.hizalama.enIyiZ)} parca=${on.hizalama.parcalar.count { !it.kromaYedek }} kapsanan=${"%.1f".format(on.hizalama.kapsananSn)}/${"%.1f".format(ses.size.toDouble() / sr)} eslem=${on.eslem != null}")
            if (on != null && System.getenv("KALINTI_TESHIS_HIZA") == "1") {
                for (p in on.hizalama.parcalar) sb.append("\n    parça kayıt ${"%.3f".format(p.kayitBas)}-${"%.3f".format(p.kayitSon)} ref ${"%.3f".format(p.refBas)}-${"%.3f".format(p.refSon)} hiz ${"%.7f".format(p.hiz)} kroma=${p.kromaYedek}" +
                    (on.eslem?.let { e -> " nota ${"%.2f".format(e.notaSn(p.refBas))}-${"%.2f".format(e.notaSn(p.refSon))}" } ?: ""))
                @Suppress("UNCHECKED_CAST") val ry = r["referans_yeri"] as Map<String, Any?>?
                @Suppress("UNCHECKED_CAST") (ry?.get("parcalar") as List<Map<String, Any?>>?)?.forEach { q ->
                    sb.append("\n    GERÇEK kayıt ${"%.3f".format((q["kayit_bas"] as Number).toDouble())}-${"%.3f".format((q["kayit_son"] as Number).toDouble())} ref ${"%.3f".format((q["referans_bas"] as Number).toDouble())} hiz ${q["hiz"]} bosluk ${ry["bas_bosluk_sn"]}")
                }
            }
            if (ref != null && h != null) {
                val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, h, e, parti, ka)
                sb.append(" pay=${"%.1f".format(10 * log10(t.aciklananPay))}dB disErle=${"%.1f".format(t.disErleDb)}dB disRef=${"%.2f".format(t.disRefPay)} disGuclu=${"%.1f".format(t.disErleGucluDb)}dB")
                // tur 4: kutu başına dış ERLE (güçlü hücreler); bant ortancaları ve kutular üstünde nicelikler
                sb.append(" sessiz=${"%.1f".format(t.sessizSn)}sn sessizErle=${"%.1f".format(t.sessizErleDb)}dB sessizGuclu=${"%.1f".format(t.sessizErleGucluDb)}dB asiriUyum=${"%.2f".format(t.asiriUyumDb)}dB cvR=${"%.2f".format(t.cvAciklamaR)}")
                sb.append("\n    blokERLE(5sn) " + t.disErleBlokDb.joinToString(" ") { if (it.isNaN()) "-" else "%.1f".format(it) })
                val ke = t.disErleKutuDb
                fun ort(x: List<Double>) = if (x.isEmpty()) Double.NaN else x.sorted()[x.size / 2]
                val bantlar = listOf(0.0 to 350.0, 350.0 to 1000.0, 1000.0 to 3000.0, 3000.0 to 8000.0)
                sb.append("\n    kutuERLE bant(ortanca) " + bantlar.joinToString(" ") { (a, b) ->
                    val v = ke.indices.filter { it * t.kutuHz >= a && it * t.kutuHz < b && !ke[it].isNaN() }.map { ke[it] }
                    "${a.toInt()}-${b.toInt()}:${"%.1f".format(ort(v))}(${v.size})" })
                val tum = ke.filter { !it.isNaN() }.sorted()
                if (tum.isNotEmpty()) sb.append(" kutular q50/q75/q90 ${"%.1f".format(tum[tum.size / 2])}/${"%.1f".format(tum[(tum.size * 3) / 4])}/${"%.1f".format(tum[(tum.size * 9) / 10])} >3dB pay ${"%.2f".format(tum.count { it > 3 }.toDouble() / tum.size)}")
                // tur 4: ham sesin K-051 eşlik puanı (bayraksız yolun kayıt düzeyi kapısı)
                if (System.getenv("KALINTI_TESHIS_HAM") == "1") sb.append(" hamEslik=${"%.3f".format(Cikarim.sesten(ses, sr).eslikPuani)}")
                val c = Cikarim.sesten(t.ses, sr)
                val tani = HashMap<String, Double>()
                val s = motor.degerlendir(g, c, { _, _ -> }, tani, t, on)
                sb.append(" kgri=${"%.2f".format(tani["kalinti_gri"] ?: Double.NaN)} guvenilmez=${s.eslikNedeniyleGuvenilmez} sizintiYok=${t.sizintiYok}" +
                    " yer=${s.yer} tonHam a=${"%.0f".format(tani["ton_ham_a"] ?: Double.NaN)} b=${"%.2f".format(tani["ton_ham_b"] ?: Double.NaN)} enBuyuk=${"%.0f".format(tani["ton_ham_en_buyuk"] ?: Double.NaN)} n=${tani["ton_n"]?.toInt()} gecersiz=${tani["ton_gecersiz"]}")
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
