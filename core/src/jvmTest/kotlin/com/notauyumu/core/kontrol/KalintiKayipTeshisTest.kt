package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.log10

/**
 * K-076 tur 5 teşhisi (yalnız KALINTI_KAYIP=1; seçim değil): TAM kâhin hizada, bayraklı (kalıntı) yolda referans üstü
 * kayıtlarda hatalı ve temiz korist notalarının nereye kaybolduğu. Kayıt başına bir JSON (KALINTI_KAYIP_CIKTI dizini):
 * kayıt düzeyi (güvenilmez, bayrak öncesi kalıntı grisi) ve nota başına: gerçek hata, bayrak ÖNCESİ motor kararı (durum, gri
 * nedeni), yakalandı mı, yazılı ve söylenen perdede kalıntı oranı ve bileşenleri, ham / temizlenmiş çıkarımda o pencerede
 * bölüt var mı. Külliyat [KontrolRefustuTest] ile aynı (KONTROL_REFUSTU_DIZIN/KUME); çıkarım önbelleği aynı anahtarlarla.
 * Ayar env: KONTROL_KALINTI_ESIKLER'in ilki (varsayılan 3).
 */
class KalintiKayipTeshisTest {
    @Test
    fun kayipTeshisi() {
        assumeTrue("KALINTI_KAYIP=1 değil", System.getenv("KALINTI_KAYIP") == "1")
        val kok = File(System.getenv("KONTROL_REFUSTU_DIZIN") ?: "../testdata-ozel/kontrol-refustu")
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "dev"
        val cikti = File(System.getenv("KALINTI_KAYIP_CIKTI") ?: "build/kalinti-kayip").apply { mkdirs() }
        val dizinler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }?.sortedBy { it.name } ?: emptyList()
        assumeTrue(dizinler.isNotEmpty())
        val esik = System.getenv("KONTROL_KALINTI_ESIKLER")?.split(",")?.first()?.trim()?.toDouble() ?: 3.0
        val ka = KalintiTemizleyici.Ayar(oranEsikDb = esik)
        val kaOn = ka.copy(kayitGriEsik = 2.0)
        val motor = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = ka))
        val motorOn = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = kaOn))
        val temizEtiket = "kalinti-r2-q${ka.quantil}-b${ka.beta}-g${ka.gecikmeSonra}-d${if (ka.koristDisla) 1 else 0}-kahintam"
        val eserler = HashMap<String, Score>()
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            if (d["kosul"] == "esliksiz" || d["referans_dosyasi"] == null) return@paralelSirali
            val sadeceKayit = System.getenv("KALINTI_KAYIP_KOSUL")?.let { d["kosul"] !in it.split(",") } ?: (d["kosul"] != "refustu")
            if (sadeceKayit) return@paralelSirali
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = KontrolRefustuTest.sesOku(kayitF, sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, d["referans_dosyasi"] as String), sr)
            val e = synchronized(eserler) { eserler.getOrPut(d["eser"] as String) { ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText()) } }
            val parti = d["parti"] as String
            val kt = KontrolRefustuTest.kahinTam(d, e, parti)
            val g = KontrolGirdisi(ses, sr, e, d["eser"] as String, parti, calinanReferans = ref, calinanReferansOrnekleme = sr, calinanHiza = kt.hiza, kahin = kt)
            val on = motor.referansOnHizala(g)
            val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, kt.hiza!!, e, parti, ka)
            val c = CikarimOnbellek.al(kayitF, "refustu-$kume-$temizEtiket", dir.name) { Cikarim.sesten(t.ses, sr) }
                .let { Cikarim(it.kareSn, it.kareMidi, it.notalar, EslikAlgisi.puan(t.ses, sr, it.kareSn, it.kareMidi)) }
            val cHam = CikarimOnbellek.al(kayitF, "refustu-$kume", dir.name) { Cikarim.sesten(ses, sr) }
            val tani = HashMap<String, Double>()
            val s = motor.degerlendir(g, c, { _, _ -> }, tani, t, on)
            val s2 = motorOn.degerlendir(g, c, { _, _ -> }, null, t.kararAyari(kaOn), on)
            val benim = s2.notalar.groupBy { it.notaIndeksi }
            @Suppress("UNCHECKED_CAST") val notalar = d["notalar"] as List<Map<String, Any?>>
            fun bolut(cc: Cikarim, a: Double, b: Double, midi: Double): Map<String, Any?> {
                val o = cc.notalar.filter { it.sonSn > a && it.basSn < b }
                val yakin = o.filter { abs(it.midi - midi) <= 0.6 }
                return mapOf("bolut" to o.size, "yakin" to yakin.size, "yakin_sn" to yakin.sumOf { minOf(it.sonSn, b) - maxOf(it.basSn, a) })
            }
            val nlist = notalar.map { n ->
                val tRef = (n["kayit_bas"] as Number?)?.toDouble() ?: (n["plan_bas"] as Number).toDouble()
                val bn = benim[(n["nota_indeksi"] as Number).toInt()]?.filter { it.kayitBasSn != null && abs(it.kayitBasSn - tRef) <= 1.5 }?.minByOrNull { abs(it.kayitBasSn!! - tRef) }
                val yakalandi = bn != null && s2.hatalar.any { h -> h.tur != HataTuru.FAZLA_NOTA && bn.notaIndeksi in h.notaIndeksleri && bn.olcu in h.olcuBas..h.olcuSon }
                val midi = (n["midi"] as Number).toDouble()
                val kb = (n["kayit_bas"] as Number?)?.toDouble(); val ks = (n["kayit_son"] as Number?)?.toDouble()
                val pb = (n["plan_bas"] as Number).toDouble()
                val a = kb ?: pb; val b = ks ?: (pb + 0.5)
                val soy = midi + (((n["perde_cent"] as Number?)?.toDouble()) ?: 0.0) / 100
                val bl = t.bilesenler(a, b, soy)
                val blY = t.bilesenler(a, b, midi)
                @Suppress("UNCHECKED_CAST")
                linkedMapOf<String, Any?>("i" to n["nota_indeksi"], "olcu" to n["olcu"], "midi" to midi, "hata" to (n["hata"] as Map<String, Any?>?)?.get("tur"),
                    "etkilenen" to n["etkilenen"], "perde_cent" to n["perde_cent"], "a" to a, "b" to b,
                    "durum" to bn?.durum?.name, "gri" to bn?.griNeden?.name, "sapma" to bn?.sapmaCent, "m_bas" to bn?.kayitBasSn, "m_son" to bn?.kayitSonSn,
                    "yakalandi" to yakalandi, "oran_soy" to t.oranDb(a, b, soy), "oran_yaz" to t.oranDb(a, b, midi),
                    "E_soy" to 10 * log10(bl[0] + 1e-30), "K_soy" to 10 * log10(bl[1] + 1e-30), "G_soy" to 10 * log10(bl[2] + 1e-30),
                    "E_yaz" to 10 * log10(blY[0] + 1e-30), "K_yaz" to 10 * log10(blY[1] + 1e-30),
                    "ham" to bolut(cHam, a, b, soy), "temiz" to bolut(c, a, b, soy),
                    "m_oran" to if (bn?.kayitBasSn != null && bn.kayitSonSn != null && bn.sapmaCent != null) t.oranDb(bn.kayitBasSn, bn.kayitSonSn, bn.yaziliMidi + bn.sapmaCent / 100) else null)
            }
            @Suppress("UNCHECKED_CAST") val r = d["refustu"] as Map<String, Any?>
            val kayit = linkedMapOf<String, Any?>("ornek" to dir.name, "eser" to d["eser"], "tur" to r["tur"], "duzey_db" to r["duzey_db"],
                "partili" to r["koristin_partisi_var"], "hoparlor" to (r["hoparlor"] as Map<*, *>?)?.get("tur"), "guvenilmez" to s.eslikNedeniyleGuvenilmez,
                "kosul" to d["kosul"], "kalinti_gri" to tani["kalinti_gri"], "n_motor" to s2.notalar.size,
                "on_puan" to s2.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }, "on_yesil" to s2.notalar.count { it.durum == NotaDurumu.DOGRU },
                "on_eslik_gri" to s2.notalar.count { it.griNeden == GriNeden.ESLIK }, "on_sessiz" to s2.notalar.count { it.griNeden == GriNeden.SESSIZ }, "ton_gecersiz" to tani["ton_gecersiz"], "aciklanan_pay" to t.aciklananPay,
                "s_hata" to s.hatalar.map { it.tur.name }, "on_hata" to s2.hatalar.map { listOf(it.tur.name, it.notaIndeksleri, it.olcuBas) }, "notalar" to nlist)
            File(cikti, "${dir.name}.json").writeText(Json.write(kayit))
        }) { _, _ -> }
        println("KALINTI_KAYIP → $cikti")
    }
}
