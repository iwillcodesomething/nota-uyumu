package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.dsp.YenidenOrnekleyici
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * v5 DoD yakalama teşhisi (ölçüm değil; ön-kayıt docs/olcumler/v5-dod-yakalama-onkayit.md §2): yöntem H ([KulaklikHizalama])
 * hizasının doğruluğu, kulaklık kayıtlarında üreticinin bildiği hizaya (`refustu.referans_yeri`) göre. Kayıt anı → yazılı
 * zaman eşlemesi üç yoldan: kâhin (doğru), H hizası + kâhin eşlemesi (yalnız hiza hatası), H hizası + ürün eşlemesi (bütün yol).
 * Yalnız KONTROL_KH_TESHIS=1 ile (KONTROL_REFUSTU_DIZIN, KONTROL_REFUSTU_KUME, KONTROL_REFUSTU_BOLME).
 */
class KulaklikHizaTeshisTest {
    @Test
    fun teshis() {
        assumeTrue(System.getenv("KONTROL_KH_TESHIS") == "1")
        val kok = File(System.getenv("KONTROL_REFUSTU_DIZIN")!!)
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "dev-ek"
        val bolme = System.getenv("KONTROL_REFUSTU_BOLME") ?: "egitim"
        @Suppress("UNCHECKED_CAST")
        val b = Json.parse(File(kok, "$kume/bolme.json").readText()) as Map<String, Any?>
        val dizinler = File(kok, kume).listFiles { f -> f.isDirectory && b[f.name] == bolme }!!.sortedBy { it.name }.filter { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            d["kosul"] == "kulaklik"
        }
        val eserler = HashMap<String, Score>()
        fun eser(id: String): Score = synchronized(eserler) { eserler.getOrPut(id) { ScoreCodec.decode(File(kok, "eserler/$id/nota.json").readText()) } }
        val satirlar = ArrayList<String>()
        val yk = System.getenv("KONTROL_KH_YUKARI")?.toDouble() ?: KulaklikHizalama.ATLAMA_CEZA
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = KontrolRefustuTest.sesOku(kayitF, sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, d["referans_dosyasi"] as String), sr)
            val e = eser(d["eser"] as String)
            val parti = d["parti"] as String
            val c = CikarimOnbellek.al(kayitF, "refustu-$kume", dir.name) { Cikarim.sesten(ses, sr) }
            val kt = KontrolRefustuTest.kahinTam(d, e, parti).hiza!!
            val ek = kt.eslem!!
            val eu = ReferansNotaEslemesi.kur(ref, sr, e, false)
            val eu2 = ReferansNotaEslemesi.kur(ref, sr, e, false, 0.2)
            val yazili = SembolikKontrolMotoru.yaziliNotalar(e, parti)
            val L = ses.size.toDouble() / sr
            val hK = KulaklikHizalama.hizala(c.kareSn, c.kareMidi, L, ref.size.toDouble() / sr, ek, yazili, yk)
            val hU2 = eu2?.let { KulaklikHizalama.hizala(c.kareSn, c.kareMidi, L, ref.size.toDouble() / sr, it, yazili, yk) }
            val hU = eu?.let { KulaklikHizalama.hizala(c.kareSn, c.kareMidi, L, ref.size.toDouble() / sr, it, yazili, yk) }
            // H5/H6 (§2.2): eşlemesiz kroma hizası
            val kr = Kroma.sesten(YenidenOrnekleyici.donustur(ref, sr, ReferansHizalama.FS), ReferansHizalama.FS, KulaklikHizalama.ADIM)
            val hKr = KulaklikHizalama.hizalaKroma(c.kareSn, c.kareMidi, L, kr, ref.size.toDouble() / sr, KulaklikHizalama.YUKARI_CEZA_H3)
            // gerçek: söylenen notaların kayıt başlangıcı → yazılı zaman (kâhin)
            @Suppress("UNCHECKED_CAST")
            val notalar = (d["notalar"] as List<Map<String, Any?>>).filter { it["kayit_bas"] != null }
            val yz = yazili.associateBy { it.indeks to it.olcu }
            fun hata(h: KulaklikHizalama.Sonuc?, es: ReferansNotaEslemesi?): Pair<Int, Int> {
                if (h == null || es == null) return 0 to notalar.size
                var iyi = 0
                for (n in notalar) {
                    val t = (n["kayit_bas"] as Number).toDouble()
                    val w = yz[(n["nota_indeksi"] as Number).toInt() to (n["olcu"] as Number).toInt()]?.basSn ?: continue
                    val p = h.hizalama.parcalar.firstOrNull { t >= it.kayitBas - 0.05 && t <= it.kayitSon + 0.05 } ?: continue
                    if (abs(es.notaSn(p.ref(t)) - w) <= 0.25) iyi++
                }
                return iyi to notalar.size
            }
            // ürün eşlemesinin kendi hatası (gerçek referans anlarında)
            var eIyi = 0; var eN = 0; var eIyi2 = 0
            for (n in notalar) {
                val t = (n["kayit_bas"] as Number).toDouble()
                val w = yz[(n["nota_indeksi"] as Number).toInt() to (n["olcu"] as Number).toInt()]?.basSn ?: continue
                val r = kt.parcalar.firstOrNull { t >= it.kayitBas - 0.05 && t <= it.kayitSon + 0.05 }?.let { it.referansBas + (t - it.kayitBas) * it.hiz } ?: continue
                eN++; if (eu != null && abs(eu.notaSn(r) - w) <= 0.25) eIyi++
                if (eu2 != null && abs(eu2.notaSn(r) - w) <= 0.25) eIyi2++
            }
            // kroma hizasının referans zamanı doğruluğu (eşlemesiz; gerçek referans anına ±0,25 sn)
            var krR = 0
            for (n in notalar) {
                val t = (n["kayit_bas"] as Number).toDouble()
                val r = kt.parcalar.firstOrNull { t >= it.kayitBas - 0.05 && t <= it.kayitSon + 0.05 }?.let { it.referansBas + (t - it.kayitBas) * it.hiz } ?: continue
                val p = hKr?.hizalama?.parcalar?.firstOrNull { t >= it.kayitBas - 0.05 && t <= it.kayitSon + 0.05 } ?: continue
                if (abs(p.ref(t) - r) <= 0.25) krR++
            }
            val (a4, _) = hata(hKr, ek)
            val (a1, n1) = hata(hK, ek); val (a2, n2) = hata(hU, eu); val (a3, _) = hata(hU2, eu2)
            val gp = kt.parcalar.joinToString(" ") { "[%.1f-%.1f→%.1f]".format(it.kayitBas, it.kayitSon, it.referansBas) }
            val hp = hU?.hizalama?.parcalar?.joinToString(" ") { "[%.1f-%.1f→%.1f]".format(it.kayitBas, it.kayitSon, it.refBas) } ?: "yok"
            "KH ${dir.name} n=$n1 hizaK=$a1 tumU=$a2 eslemU=$eIyi/$eN tumU2=$a3 eslemU2=$eIyi2 kromaR=$krR kromaK=$a4 uyumK=${"%.2f".format(hK?.uyum ?: -1.0)} uyumU=${"%.2f".format(hU?.uyum ?: -1.0)} gercek=$gp tahmin=$hp"
        }) { _, s -> satirlar += s }
        val f = File(System.getenv("KONTROL_KH_CIKTI") ?: "build/kh-teshis.txt")
        f.writeText(satirlar.joinToString("\n") + "\n")
        println(satirlar.joinToString("\n"))
    }
}
