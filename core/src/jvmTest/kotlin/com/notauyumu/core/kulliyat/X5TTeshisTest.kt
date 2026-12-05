package com.notauyumu.core.kulliyat

import com.notauyumu.core.OktavKarari
import com.notauyumu.core.PitchSample
import com.notauyumu.core.SoyleSonrasiOlcum
import com.notauyumu.core.SwiftF0
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.X2Ayar
import com.notauyumu.core.X5Ogrenilmis
import com.notauyumu.core.X5SinifOktav
import com.notauyumu.core.X5Sinir
import com.notauyumu.core.X5Spektral
import com.notauyumu.core.X5Yontem
import com.notauyumu.core.ZamanliSes
import com.notauyumu.core.paket.Json
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * X5 aile 5 (t) teşhisi — ÖLÇÜT DEĞİL (ön-kayıt `docs/olcumler/x5-aile-5-onkayit.md` aşama 1). X5STeshisTest ile aynı
 * zincir, parça ve yarı seçimi; (t) varyantları ürün dalının kendisiyle ([SoyleSonrasiOlcum.oktavla] `x5.t`), oktav
 * kararından sonra. Satırlar: taban (t kapalı), "kor" (bilgi: bütün notalarda kör oktav, spektral yok), 8 t varyantı. Her nota: d = güvenilir sesli karelerin ortancası −
 * yazılı (cent; [X5Ogrenilmis.olcumler]), T = ortanca(d_j, j ∈ i±4, j ≠ i), r = d − T.
 * M1: doğru hızlı notalarda |r| > 100 c; M2: eklenen hatalı hızlı notalarda |r| < 60 c; ölçülemeyen (d yok) ayrıca.
 *
 * X5T=1 X5_DIZIN=.../x5 [X5_KUME=dev] X5_YARI=cift [X5S_OLCUM="a,f;yok"] [X5S_CIKTI=...json] ./gradlew :core:jvmTest --tests '*X5TTeshisTest*'
 * Dev kümesinde yalnız çift yarı (tek yarı dışarıda tutulur); test kümesine dokunulmaz.
 */
class X5TTeshisTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private class Say { var n = 0; var m1 = 0; var yok = 0; var oktav = 0; var asagi = 0 }

    @Test
    fun teshis() {
        if (System.getenv("X5T") != "1") return
        val kok = File(System.getenv("X5_DIZIN") ?: error("X5_DIZIN"))
        val kume = System.getenv("X5_KUME") ?: "dev"
        val yari = System.getenv("X5_YARI")?.takeIf { it.isNotBlank() }
        require(kume != "test") { "test kümesine dokunulmaz" }
        require(kume != "dev" || yari == "cift") { "dev kümesinde teşhis yalnız X5_YARI=cift" }
        val olcumler = (System.getenv("X5S_OLCUM") ?: "a,f;yok").split(';').map { it.trim() }
        val varyantlar: List<X5SinifOktav.Ayar?> = listOf(null, KOR) + listOf(false, true).flatMap { kor -> X5Spektral.Kestirici.entries.flatMap { k -> listOf(0.25, 0.5).map { X5SinifOktav.Ayar(k, it, kor) } } }
        fun vAd(v: X5SinifOktav.Ayar?) = if (v === KOR) "kor" else v?.ad ?: "taban"
        val parcalar = (File(kok, kume).listFiles { f -> f.isDirectory && File(f, "ses/etiket.json").exists() }?.sortedBy { it.name } ?: emptyList())
            .filter { yari == null || (ozetParite(it.name) == 0) == (yari == "cift") }
        println("X5T teşhis: $kume ${yari ?: "hepsi"} ${parcalar.size} parça, ölçüm $olcumler")
        // anahtar: ölçüm|varyant|tür(dogru|hata)|dilim
        val say = LinkedHashMap<String, Say>()
        var kanca = 0; var kancaFark = 0
        KulliyatVeri.paralelSirali(parcalar, { p ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planli(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val sonuc = HashMap<String, List<Double?>>() // ölçüm|varyant|sürüm → d
            var kf = 0; var kn = 0
            for (v in listOf("temiz", "hatali")) {
                val x = KulliyatVeri.wav(File(p, "ses/$v.wav"))
                val bk = HashMap<Pair<Double, Double>, OktavKarari.NotaKaniti?>()
                val kl = kanitlayici(x)
                val kanit: (Double, Double) -> OktavKarari.NotaKaniti? = { a, b -> bk.getOrPut(a to b) { kl.kanit(a, b) } }
                for (m in olcumler) {
                    val x5 = X5Yontem.ayristir(m)
                    val once = SoyleSonrasiOlcum.olc(x, sr, line, emptyList(), siniflandirici = SiniflandiriciKapi.siniflandirici, ayar = X2Ayar.URUN, x5 = x5)
                    val ez: (Double) -> Double = if (x5.a) X5Sinir.eserZamani(x, sr, line, SwiftF0.detect(x, sr).sesliEsikle(X2Ayar.URUN.sesliEsik), 0.0, null) else { o -> o / sr }
                    for (va in varyantlar) {
                        val son = when {
                            va == null -> SoyleSonrasiOlcum.oktavla(once, line, emptyList(), kanit).kareler
                            va === KOR -> OktavKarari(line, emptyList(), kanit, korOktav = true, korEnAzKare = X5SinifOktav.KOR_EN_AZ_KARE).duzelt(once)
                            else -> SoyleSonrasiOlcum.oktavla(once, line, emptyList(), kanit, x5.copy(t = true), x, sr, ez, va).kareler
                        }.sortedBy { it.timeSec }
                        sonuc["$m|${vAd(va)}|$v"] = X5Ogrenilmis.olcumler(line.notes, son).map { it.d }
                        // t kapalıyken ses verilse de ürün aynı (bayrak kapalı denetimi)
                        if (va == null && m == olcumler.first() && Math.floorMod(p.name.hashCode(), 4) == 0) {
                            val urun = SoyleSonrasiOlcum.oktavla(once, line, emptyList(), kanit, x5, x, sr, ez).kareler.sortedBy { it.timeSec }
                            kn++; if (!ayni(urun, son)) kf++
                        }
                    }
                }
            }
            Triple(et, line, Triple(sonuc, kn, kf))
        }) { p, (et, line, r) ->
            val (sonuc, kn, kf) = r
            kanca += kn; kancaFark += kf
            @Suppress("UNCHECKED_CAST") val etn = et["notalar"] as List<Map<String, Any?>>
            val notes = line.notes
            if (notes.size != etn.size) { println("X5T ${p.name}: nota sayısı tutmuyor; atlandı"); return@paralelSirali }
            for (m in olcumler) for (va in varyantlar) for (v in listOf("temiz", "hatali")) {
                val d = sonuc.getValue("$m|${vAd(va)}|$v")
                for (i in notes.indices) {
                    if (!X5Ogrenilmis.hizliMi(notes, i)) continue
                    val hata = v == "hatali" && etn[i]["hata"] != null
                    val ps = (etn[i]["plan_sure"] as Number).toDouble()
                    val dil = if (ps < 0.1) "<100" else if (ps < 0.15) "100-150" else "150-250"
                    val ton = (i - X5Ogrenilmis.TON_KOMSU..i + X5Ogrenilmis.TON_KOMSU).filter { it != i && it in notes.indices }.mapNotNull { d[it] }
                        .sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
                    for (g in listOf("hizli", dil, "parti:${et["parti_ad"]}") + (if (hata) listOf("tur:" + (etn[i]["hata"] as String).substringBefore(':')) else emptyList())) {
                        val s = say.getOrPut("$m|${vAd(va)}|${if (hata) "hata" else "dogru"}|$g") { Say() }
                        s.n++
                        val di = d[i]
                        if (di == null) { s.yok++; continue }
                        val rr = abs(di - ton)
                        if (if (hata) rr < 60 else rr > 100) s.m1++
                        if (!hata && rr > 600) { s.oktav++; if (di - ton < 0) s.asagi++ }
                    }
                }
            }
            println("X5T ${p.name} tamam")
        }
        fun y(a: Int, b: Int) = if (b == 0) "-" else "%%%.1f".format(100.0 * a / b)
        val json = linkedMapOf<String, Any?>("kume" to kume, "yari" to yari, "parca" to parcalar.size, "olcut_degil" to "X5 aile 5 aşama 1 teşhis",
            "urun_dali_denetimi" to mapOf("n" to kanca, "fark" to kancaFark))
        println("X5T t kapalı denetimi: $kanca kayıt, farklı $kancaFark")
        for (m in olcumler) for (va in varyantlar) {
            val ad = vAd(va)
            fun s(t: String, g: String) = say["$m|$ad|$t|$g"] ?: Say()
            val dg = s("dogru", "hizli"); val ht = s("hata", "hizli")
            // ölçülebilen notalar içinde oran (ölçülemeyen ayrıca)
            println("X5T TABLO ölçüm=%-4s %-8s M1 doğru |r|>100 %s (n=%d ölçülen, ölçülemeyen %s; oktav>600 %s, aşağı %s)  M2 hata |r|<60 %s (n=%d, ölçülemeyen %s)".format(
                m, ad, y(dg.m1, dg.n - dg.yok), dg.n - dg.yok, y(dg.yok, dg.n), y(dg.oktav, dg.n - dg.yok), y(dg.asagi, dg.n - dg.yok), y(ht.m1, ht.n - ht.yok), ht.n - ht.yok, y(ht.yok, ht.n)))
            for (g in listOf("<100", "100-150", "150-250", "tur:yarim", "tur:tam", "tur:oktav") + say.keys.filter { it.startsWith("$m|$ad|dogru|parti:") }.map { it.substringAfter("dogru|") }) {
                val a = s("dogru", g); val b = s("hata", g)
                if (a.n + b.n > 0) println("X5T   %-10s M1 %s (n=%d; oktav %s)  M2 %s (n=%d)".format(g, y(a.m1, a.n - a.yok), a.n - a.yok, y(a.oktav, a.n - a.yok), y(b.m1, b.n - b.yok), b.n - b.yok))
            }
            json["$m|$ad"] = say.filterKeys { it.startsWith("$m|$ad|") }.mapKeys { it.key.removePrefix("$m|$ad|") }
                .mapValues { (_, v) -> mapOf("n" to v.n, "olculemeyen" to v.yok, "sayi" to v.m1, "oktav" to v.oktav) }
        }
        System.getenv("X5S_CIKTI")?.takeIf { it.isNotBlank() }?.let { File(it).writeText(Json.write(json)) }
    }

    private fun ayni(a: List<PitchSample>, b: List<PitchSample>): Boolean =
        a.size == b.size && a.indices.all { a[it].timeSec == b[it].timeSec && a[it].midi == b[it].midi && a[it].guvenilir == b[it].guvenilir }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun kanitlayici(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    private companion object {
        /** Bilgi satırı: bütün notalarda kör oktav kararı (spektral yok). */
        val KOR = X5SinifOktav.Ayar(X5Spektral.Kestirici.ACF, -1.0, true)

        fun ozetParite(kimlik: String): Int {
            val h = java.security.MessageDigest.getInstance("SHA-1").digest(kimlik.toByteArray(Charsets.UTF_8))
            return (h.take(4).joinToString("") { "%02x".format(it) }.toLong(16) % 2).toInt()
        }
    }
}
