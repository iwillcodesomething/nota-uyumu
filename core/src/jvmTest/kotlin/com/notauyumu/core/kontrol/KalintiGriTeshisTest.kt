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
 * K-076 tur 8b teşhisi (yalnız KALINTI_GRI=1; seçim değil, ölçüt değil): taban T (R2-A + tur 4 (i), e3) TAM kâhin hizada
 * referans üstü kayıtlarda gri kalan her külliyat notasının hangi kuralla griye düştüğü. Ayar ve bölme [KontrolRefustuTest]
 * kalıntı koşusuyla aynı env'den (KONTROL_KALINTI_*, KONTROL_REFUSTU_BOLME); kâhin her zaman TAM. Kayıt başına JSON
 * (KALINTI_GRI_CIKTI): kayıt düzeyi (yol, bayrak, bayrak öncesi sayılar) ve nota başına: bayrak öncesi ve sonrası motor kararı,
 * gri nedeni, söylenen / yazılı perdede kalıntı oranı ve bileşenleri, temizlenmiş / ham seste o perdede bölüt.
 */
class KalintiGriTeshisTest {
    @Test
    fun griTeshisi() {
        assumeTrue("KALINTI_GRI=1 değil", System.getenv("KALINTI_GRI") == "1")
        fun env(ad: String) = System.getenv(ad)?.takeIf { it.isNotBlank() }
        val kok = File(env("KONTROL_REFUSTU_DIZIN") ?: "../testdata-ozel/kontrol-refustu")
        val kume = env("KONTROL_REFUSTU_KUME") ?: "dev"
        val cikti = File(env("KALINTI_GRI_CIKTI") ?: "build/kalinti-gri").apply { mkdirs() }
        var dizinler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }?.sortedBy { it.name } ?: emptyList()
        env("KONTROL_REFUSTU_BOLME")?.let { bolme ->
            @Suppress("UNCHECKED_CAST") val b = Json.parse(File(kok, "$kume/bolme.json").readText()) as Map<String, Any?>
            dizinler = dizinler.filter { b[it.name] == bolme }
        }
        val kosullar = (env("KALINTI_GRI_KOSUL") ?: "refustu").split(",")
        assumeTrue(dizinler.isNotEmpty())
        val ka0 = KalintiTemizleyici.Ayar().let { a ->
            a.copy(sizintiSinamaDb = env("KONTROL_KALINTI_SINAMA")?.toDouble() ?: a.sizintiSinamaDb,
                sinamaEslikKosulu = env("KONTROL_KALINTI_SINAMA_ESLIK")?.let { it == "1" } ?: a.sinamaEslikKosulu,
                oranEsikDb = env("KONTROL_KALINTI_ESIKLER")?.split(",")?.first()?.trim()?.toDouble() ?: 3.0)
        }
        val motor = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = ka0))
        val kaOn = ka0.copy(kayitGriEsik = 2.0)
        val motorOn = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = kaOn))
        // KALINTI_GRI_KAHIN=0: ürün hizası (ReferansHizalama), KontrolRefustuTest kalıntı koşusuyla aynı yol
        val kahinMi = env("KALINTI_GRI_KAHIN") != "0"
        val temizEtiket = "kalinti-r2-q${ka0.quantil}-b${ka0.beta}-g${ka0.gecikmeSonra}-d${if (ka0.koristDisla) 1 else 0}" + (if (kahinMi) "-kahintam" else "")
        val eserler = HashMap<String, Score>()
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            if (d["kosul"] !in kosullar || d["referans_dosyasi"] == null) return@paralelSirali
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = KontrolRefustuTest.sesOku(kayitF, sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, d["referans_dosyasi"] as String), sr)
            val e = synchronized(eserler) { eserler.getOrPut(d["eser"] as String) { ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText()) } }
            val parti = d["parti"] as String
            val kt = if (kahinMi) KontrolRefustuTest.kahinTam(d, e, parti) else null
            val g = KontrolGirdisi(ses, sr, e, d["eser"] as String, parti, calinanReferans = ref, calinanReferansOrnekleme = sr, calinanHiza = kt?.hiza, kahin = kt)
            val on = motor.referansOnHizala(g)
            val hiza = g.calinanHiza ?: on?.kalintiHizasi ?: return@paralelSirali
            val t = KalintiTemizleyici.temizle(ses, sr, ref, sr, hiza, e, parti, ka0)
            val cHam = CikarimOnbellek.al(kayitF, "refustu-$kume", dir.name) { Cikarim.sesten(ses, sr) }
            var yok = t.sizintiYok
            if (yok && ka0.sinamaEslikKosulu) {
                val p = EslikAlgisi.puan(ses, sr, cHam.kareSn, cHam.kareMidi)
                if (!p.isNaN() && p >= motor.ayar.eslikEsik) yok = false
            }
            val sesC = if (yok) ses else t.ses
            val c = CikarimOnbellek.al(kayitF, if (yok) "refustu-$kume" else "refustu-$kume-$temizEtiket", dir.name) { Cikarim.sesten(sesC, sr) }
                .let { Cikarim(it.kareSn, it.kareMidi, it.notalar, EslikAlgisi.puan(sesC, sr, it.kareSn, it.kareMidi)) }
            val tani = HashMap<String, Double>()
            val s = motor.degerlendir(g, c, { _, _ -> }, tani, if (yok) null else t, on)
            val s2 = motorOn.degerlendir(g, c, { _, _ -> }, null, if (yok) null else t.kararAyari(kaOn), on)
            @Suppress("UNCHECKED_CAST") val notalar = d["notalar"] as List<Map<String, Any?>>
            fun bolut(cc: Cikarim, a: Double, b: Double, midi: Double): Map<String, Any?> {
                val o = cc.notalar.filter { it.sonSn > a && it.basSn < b }
                val yakin = o.filter { abs(it.midi - midi) <= 0.6 }
                return mapOf("bolut" to o.size, "yakin" to yakin.size, "yakin_sn" to yakin.sumOf { minOf(it.sonSn, b) - maxOf(it.basSn, a) })
            }
            fun eslestir(ss: KontrolSonucu, n: Map<String, Any?>): KontrolNotasi? {
                val tRef = (n["kayit_bas"] as Number?)?.toDouble() ?: (n["plan_bas"] as Number).toDouble()
                return ss.notalar.filter { it.notaIndeksi == (n["nota_indeksi"] as Number).toInt() && it.kayitBasSn != null && abs(it.kayitBasSn - tRef) <= 1.5 }
                    .minByOrNull { abs(it.kayitBasSn!! - tRef) }
            }
            fun yakalandi(ss: KontrolSonucu, bn: KontrolNotasi?) = bn != null && ss.hatalar.any { h ->
                h.tur != HataTuru.FAZLA_NOTA && h.tur != HataTuru.ERKEN && h.tur != HataTuru.GEC && bn.notaIndeksi in h.notaIndeksleri && bn.olcu in h.olcuBas..h.olcuSon
            }
            val nlist = notalar.map { n ->
                val bn = eslestir(s, n); val bo = eslestir(s2, n)
                val midi = (n["midi"] as Number).toDouble()
                val kb = (n["kayit_bas"] as Number?)?.toDouble(); val ks = (n["kayit_son"] as Number?)?.toDouble()
                val pb = (n["plan_bas"] as Number).toDouble()
                val a = kb ?: pb; val b = ks ?: (pb + 0.5)
                val soy = midi + (((n["perde_cent"] as Number?)?.toDouble()) ?: 0.0) / 100
                val bl = t.bilesenler(a, b, soy)
                @Suppress("UNCHECKED_CAST")
                linkedMapOf<String, Any?>("i" to n["nota_indeksi"], "olcu" to n["olcu"], "midi" to midi, "hata" to (n["hata"] as Map<String, Any?>?)?.get("tur"),
                    "etkilenen" to n["etkilenen"], "onceki_gecis" to n["onceki_gecis"], "gecis" to n["gecis"], "perde_cent" to n["perde_cent"], "a" to a, "b" to b,
                    "sure" to b - a, "soylendi" to (kb != null),
                    "durum" to bn?.durum?.name, "gri" to bn?.griNeden?.name, "yak" to yakalandi(s, bn),
                    "on_durum" to bo?.durum?.name, "on_gri" to bo?.griNeden?.name, "on_sapma" to bo?.sapmaCent, "on_yak" to yakalandi(s2, bo),
                    "m_bas" to bo?.kayitBasSn, "m_son" to bo?.kayitSonSn,
                    "oran_soy" to t.oranDb(a, b, soy), "oran_yaz" to t.oranDb(a, b, midi),
                    "m_oran" to if (bo?.kayitBasSn != null && bo.kayitSonSn != null && bo.sapmaCent != null) t.oranDb(bo.kayitBasSn, bo.kayitSonSn, bo.yaziliMidi + bo.sapmaCent / 100) else null,
                    "E_soy" to 10 * log10(bl[0] + 1e-30), "K_soy" to 10 * log10(bl[1] + 1e-30), "G_soy" to 10 * log10(bl[2] + 1e-30),
                    "ham" to bolut(cHam, a, b, soy), "temiz" to bolut(c, a, b, soy))
            }
            @Suppress("UNCHECKED_CAST") val r = d["refustu"] as Map<String, Any?>
            val kayit = linkedMapOf<String, Any?>("ornek" to dir.name, "eser" to d["eser"], "kosul" to d["kosul"], "tur" to r["tur"], "duzey_db" to r["duzey_db"],
                "partili" to r["koristin_partisi_var"], "hoparlor" to (r["hoparlor"] as Map<*, *>?)?.get("tur"),
                "kodek" to ((r["kodek"] as Map<*, *>?)?.get("kayit") as Map<*, *>?)?.get("bicim"),
                "duraklatma" to (r["duraklatmalar"] as List<*>?)?.size, "geri_sarma" to (r["geri_sarmalar"] as List<*>?)?.size,
                "sizinti_yok" to yok, "guvenilmez" to s.eslikNedeniyleGuvenilmez, "kalinti_gri" to tani["kalinti_gri"],
                "dis_erle" to t.disErleGucluDb, "aciklanan_pay" to t.aciklananPay,
                "n_motor" to s2.notalar.size, "on_puan" to s2.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI },
                "on_yesil" to s2.notalar.count { it.durum == NotaDurumu.DOGRU }, "on_eslik_gri" to s2.notalar.count { it.griNeden == GriNeden.ESLIK },
                "notalar" to nlist)
            File(cikti, "${dir.name}.json").writeText(Json.write(kayit))
        }) { _, _ -> }
        println("KALINTI_GRI → $cikti")
    }
}
