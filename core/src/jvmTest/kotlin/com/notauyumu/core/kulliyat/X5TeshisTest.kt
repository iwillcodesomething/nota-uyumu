package com.notauyumu.core.kulliyat

import com.notauyumu.core.BirimTani
import com.notauyumu.core.HedefliOlcer
import com.notauyumu.core.HedefliYol
import com.notauyumu.core.KareTani
import com.notauyumu.core.NedenKodu
import com.notauyumu.core.Note
import com.notauyumu.core.NoteResult
import com.notauyumu.core.PerdeKaynagi
import com.notauyumu.core.PitchSample
import com.notauyumu.core.OlcumOnbellek
import com.notauyumu.core.PitchTracker
import com.notauyumu.core.Scorer
import com.notauyumu.core.ScoringSettings
import com.notauyumu.core.SoyleSonrasiOlcum
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.X2Ayar
import com.notauyumu.core.X5Kanit
import com.notauyumu.core.X5Sinir
import com.notauyumu.core.X5Yontem
import com.notauyumu.core.OktavKarari
import com.notauyumu.core.SwiftF0
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.ZamanliSes
import com.notauyumu.core.paket.Json
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * X5.1 (K-050) teşhis — ÖLÇÜT DEĞİL. Girdi: `scripts/x5_kulliyat.py`'nin hızlı pasaj külliyatı (testdata-ozel/x5/<küme>/,
 * her parçada temiz.wav (hatasız), hatali.wav (tek notaya ±100/±200 c ya da oktav) ve ses/etiket.json).
 *
 * İki zincir:
 * - `urun`: Söyle sonrası analiz ([SoyleSonrasiOlcum]: SwiftF0 + X2 kapısı, [X2Ayar.URUN]) → oktav kararı (Basic Pitch) →
 *   [Scorer] (varsayılan ayar; F-c açık).
 * - `yin`: canlı yol ([HedefliOlcer] YIN, medyan 5, kapı yok) → oktav kararı → [Scorer]; karşılaştırma için.
 *
 * Yazdıkları (testdata-ozel/x5/sonuc-<küme>.json; her oranın yanında n ve değerlendirilemeyen):
 * - Süre dilimleri (notanın ızgaradaki çalınan süresi) < 100, 100–150, 150–250, > 250 ms: hatasız sürümde haksız ceza
 *   (değerlendirilen notada kırmızı), hatalı sürümde hata yakalama (hatalı notada kırmızı), değerlendirilemeyen oranları.
 * - Zincirleme: hızlı notanın (< 250 ms) iki yanındaki 3'er notada haksız ceza − genel haksız ceza (puan); hatalı sürümde
 *   hatalı hızlı notanın 3'er komşusunda (kendileri hatasız) haksız ceza − aynı notaların hatasız sürümdeki haksız cezası.
 * - Kök neden tablosu: her haksız / kaçan / değerlendirilemeyen nota için (hızlı ve yavaş ayrı anahtarda) kare kare karar dalından bir kod
 *   ([kokNeden]); ayrıca pasaj türü, parti ve vibratoya göre dilimler; ilk 300 sorunlu notanın ayrıntısı.
 *
 * Çalıştırma (ölçüm kuyruğu; tam küme ağır): X5=1 X5_KUME=dev|test|duman [X5_DIZIN=...] [X5_EN_COK=N] [X5_ZINCIR=urun,yin]
 *   [X5_YONTEM=a,b,c,d,e] [X5_KONTUR=dogru,hata] [X5_YARI=cift|tek] ./gradlew :core:jvmTest --tests '*X5TeshisTest*'
 * X5.2: X5_YONTEM yöntem bayrakları ([X5Yontem]; (a) yalnız `urun` zincirinde, ölçümde); X5_KONTUR F-c eşikleri (cent);
 * X5_YARI parça kimliği özetinin (SHA-1, ilk 8 onaltılık; scripts/kulliyat_nota.kume ile aynı özet) paritesi: çift yarı
 * eşik seçimi, tek yarı dışarıda tutulan değerlendirme. Yöntem ya da yarı verilince çıktı adı ek alır
 * (sonuc-<küme>[-<yarı>][-x5<harfler>[-k<doğru>_<hata>]].json); verilmezse eski ad.
 */
class X5TeshisTest {
    private val sr = BasicPitch.SAMPLE_RATE
    private val x5: X5Yontem = X5Yontem.ayristir(System.getenv("X5_YONTEM"), System.getenv("X5_KONTUR"))
    private val ayar = ScoringSettings(x5 = x5)
    /** X5 (p) parametre ızgarası (X5_P_IZGARA; [X5Yontem.pIzgara]): ölçüm bir kez, puanlama her birleşim için ayrı satır ("<zincir>~<pAd>"). */
    private val pIzgara: List<X5Yontem> = X5Yontem.pIzgara(x5, System.getenv("X5_P_IZGARA"))
    /** K-065: bas aralığı çapraz doğrulaması (BAS_CAPRAZ=<cent>; boş: kapalı); çıktı adı "-bc<cent>" eki alır. */
    private val basCapraz = System.getenv("BAS_CAPRAZ")?.toDoubleOrNull()

    /** Bas üç yöntem (BAS_TEMEL, BAS_UZUN, BAS_SINIF; bas-uc-yontem-onkayit.md); çıktı adı [BasAyar.ek] alır. */
    private val bas = com.notauyumu.core.BasAyar.ortamdan(System::getenv)

    private class Sayac { var n = 0; var k = 0; fun ekle(b: Boolean) { n++; if (b) k++ }; fun oran(): Double? = if (n == 0) null else 100.0 * k / n }

    /** Bir zincirin bir sürümdeki ölçümü: kareler (oktav sonrası), oktav öncesi, karar dalı, ham YIN (yalnız yin). */
    private class Olcum(val son: List<PitchSample>, val once: List<PitchSample>, val yol: List<HedefliYol>, val hamYin: List<Double?>?,
                        /** X5 aile 3 (r): pasaj notalarının üç kestirici kanıtı. */
                        val kanit: Map<Note, X5Kanit.NotaKaniti>? = null) {
        private val zaman = son.map { it.timeSec }.toDoubleArray()
        fun indis(t: Double): Int {
            var lo = 0; var hi = zaman.size - 1
            while (lo < hi) { val m = (lo + hi) / 2; if (zaman[m] < t - 1e-9) lo = m + 1 else hi = m }
            return lo
        }
    }

    private class Puanlama(val rapor: Map<Note, NoteResult>, val birim: Map<Note, BirimTani>,
                           /** (r): oy öncesi ürün raporu ve akort kayması (ızgara taraması için). */
                           val taban: PerformanceReport? = null, val akort: ((Double) -> Double)? = null)

    private class Hazir(val et: Map<String, Any?>, val line: VoiceLine, val olculer: List<com.notauyumu.core.Measure>,
                        val olcum: Map<String, Map<String, Olcum>>) // zincir → sürüm → ölçüm

    @Test
    fun x5Teshis() {
        if (System.getenv("X5") != "1") return
        val kume = System.getenv("X5_KUME") ?: "dev"
        val kok = (System.getenv("X5_DIZIN")?.let(::File) ?: listOf(File("../testdata-ozel/x5"), File("testdata-ozel/x5")).firstOrNull { it.isDirectory })
            ?.takeIf { it.isDirectory } ?: run { println("X5 külliyatı yok (python3 scripts/x5_kulliyat.py)"); return }
        val zincirler = (System.getenv("X5_ZINCIR") ?: "urun,yin").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        // (satır adı, ölçüm zinciri, puanlama ayarı); X5_P_IZGARA yoksa her zincir tek satır (eski ad)
        val pSayac = HashMap<String, IntArray>()
        val varyantlar = zincirler.flatMap { z -> pIzgara.map { v -> Triple(if (pIzgara.size == 1) z else "$z~${v.pAd}", z, ScoringSettings(x5 = v)) } }
        val enCok = System.getenv("X5_EN_COK")?.toIntOrNull() ?: Int.MAX_VALUE
        val yari = System.getenv("X5_YARI")?.takeIf { it.isNotBlank() }
        require(yari == null || yari == "cift" || yari == "tek") { "X5_YARI=cift|tek: $yari" }
        val parcalar = (File(kok, kume).listFiles { f -> f.isDirectory && File(f, "ses/etiket.json").exists() }?.sortedBy { it.name } ?: emptyList())
            .filter { yari == null || (ozetParite(it.name) == 0) == (yari == "cift") }.take(enCok)
        println("X5 yöntem: ${x5.ad} (X5_YONTEM=${System.getenv("X5_YONTEM") ?: ""}), yarı: ${yari ?: "hepsi"}, ${parcalar.size} parça")
        val t0 = System.nanoTime()
        val say = LinkedHashMap<String, Sayac>()
        fun s(ad: String) = say.getOrPut(ad) { Sayac() }
        val kok3 = LinkedHashMap<String, java.util.TreeMap<String, Int>>()
        fun kokEkle(z: String, tur: String, dilim: String, kod: String) {
            val hy = if (dilim == ">250") "yavas" else "hizli"
            for (anahtar in listOf("$z|$tur|$hy", "$z|$tur|$dilim")) kok3.getOrPut(anahtar) { java.util.TreeMap() }.merge(kod, 1, Int::plus)
            kok3.getOrPut("$z|$tur|ana:$hy") { java.util.TreeMap() }.merge(kod.substringBefore(':'), 1, Int::plus)
        }
        val ornekler = ArrayList<Map<String, Any?>>()
        val parcaSatir = ArrayList<Map<String, Any?>>()
        var parcaSay = 0
        val dokum = System.getenv("X5_DOKUM")?.takeIf { it.isNotBlank() }?.let { ArrayList<String>() }

        KulliyatVeri.paralelSirali(parcalar, { p ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planli(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val olc = zincirler.associateWith { z -> listOf("temiz", "hatali").associateWith { v -> olc(z, KulliyatVeri.wav(File(p, "ses/$v.wav")), line) } }
            Hazir(et, line, score.measures, olc)
        }) { p, hz ->
            parcaSay++
            @Suppress("UNCHECKED_CAST") val et = hz.et["notalar"] as List<Map<String, Any?>>
            val line = hz.line
            if (line.notes.size != et.size) { println("X5 ${p.name}: nota sayısı etiketle tutmuyor (${line.notes.size} / ${et.size}); atlandı"); return@paralelSirali }
            val sure = (hz.et["sure"] as Number).toDouble()
            val bas = hz.olculer.first().startSec
            val bit = minOf(hz.olculer.last().endSec, sure)
            val n = line.notes
            fun d(i: Int, k: String) = (et[i][k] as Number).toDouble()
            val hizli = n.indices.map { d(it, "plan_sure") < HIZLI_SN }
            val hataIdx = n.indices.filter { et[it]["hata"] != null }.toSet()
            val komsu = n.indices.filter { j -> !hizli[j] && n.indices.any { i -> hizli[i] && abs(i - j) in 1..3 } }.toSet()
            val komsuTum = n.indices.filter { j -> n.indices.any { i -> hizli[i] && abs(i - j) in 1..3 } }.toSet()
            val hataKomsu = n.indices.filter { j -> j !in hataIdx && hataIdx.any { i -> hizli[i] && abs(i - j) in 1..3 } }.toSet()
            val satir = linkedMapOf<String, Any?>("parca" to p.name, "parti" to hz.et["parti_ad"], "bpm" to hz.et["bpm"], "vibrato" to hz.et["vibrato"])
            for ((z, z0, ayarZ) in varyantlar) {
                val pOnce = com.notauyumu.core.X5NotaDuzeyi.sayac.copyOf()
                val pu = listOf("temiz", "hatali").associateWith { v -> hz.olcum.getValue(z0).getValue(v).let { o -> puanla(line, hz.olculer, o.son, bas, bit, ayarZ, o.kanit) } }
                if (x5.r && z0 == "urun") rTopla(n, et, hizli, hataIdx, pu.getValue("temiz"), pu.getValue("hatali"), hz.olcum.getValue(z0), hz.olculer)
                val tz = pu.getValue("temiz"); val hl = pu.getValue("hatali")
                if (ayarZ.x5.p) pSayac.getOrPut(z) { IntArray(6) }.let { c -> for (q in 0 until 6) c[q] += com.notauyumu.core.X5NotaDuzeyi.sayac[q] - pOnce[q] }
                var haksizParca = 0; var degParca = 0
                for (i in n.indices) {
                    val dil = dilim(d(i, "plan_sure"))
                    val pasaj = et[i]["pasaj"] as String
                    val ek = listOf("dilim:$dil", "pasaj:$pasaj:${if (hizli[i]) "hizli" else "yavas"}", "parti:${hz.et["parti_ad"]}:${if (hizli[i]) "hizli" else "yavas"}",
                        "vibrato:${hz.et["vibrato"]}:${if (hizli[i]) "hizli" else "yavas"}", if (hizli[i]) "hizli" else "yavas", "genel")
                    // Hatasız sürüm: haksız ceza ve değerlendirilemeyen
                    val r = tz.rapor[n[i]]
                    val deg = r?.evaluated == true
                    val haksiz = deg && r!!.accuracy < 0.5
                    for (e in ek) { s("$z|temiz_deg_yok|$e").ekle(!deg); if (deg) s("$z|haksiz|$e").ekle(haksiz) }
                    if (deg && haksiz) haksizParca++
                    if (!deg) degParca++
                    if (deg) {
                        if (i in komsu) s("$z|zincir|komsu_yavas").ekle(haksiz)
                        if (i in komsuTum) s("$z|zincir|komsu_tum").ekle(haksiz)
                        if (!hizli[i] && i !in komsu) s("$z|zincir|uzak_yavas").ekle(haksiz)
                    }
                    if (haksiz || !deg) {
                        val kod = kokNeden(z0, if (haksiz) Tur.HAKSIZ else Tur.DEG_YOK, i, n, et, r, tz.birim[n[i]], hz.olcum.getValue(z0).getValue("temiz"), "temiz", p.name)
                        kokEkle(z, if (haksiz) "haksiz" else "deg_yok_temiz", dil, kod)
                        if (ornekler.size < 300 && hizli[i]) ornekler += ornek(p.name, z, "temiz", if (haksiz) "haksiz" else "deg_yok", i, n, et, r, kod)
                    }
                    // Hatalı sürüm
                    val h = hl.rapor[n[i]]
                    val hDeg = h?.evaluated == true
                    if (i in hataIdx) {
                        val tur = (et[i]["hata"] as String).substringBefore(':')
                        for (e in ek + "tur:$tur:${if (hizli[i]) "hizli" else "yavas"}") { s("$z|hata_deg_yok|$e").ekle(!hDeg); if (hDeg) s("$z|yakalama|$e").ekle(h!!.accuracy < 0.5) }
                        if (!hDeg || h!!.accuracy >= 0.5) {
                            val kod = kokNeden(z0, if (hDeg) Tur.KACAN else Tur.DEG_YOK, i, n, et, h, hl.birim[n[i]], hz.olcum.getValue(z0).getValue("hatali"), "hatali", p.name)
                            kokEkle(z, if (hDeg) "kacan" else "deg_yok_hatali", dil, kod)
                            if (ornekler.size < 300 && hizli[i]) ornekler += ornek(p.name, z, "hatali", if (hDeg) "kacan" else "deg_yok", i, n, et, h, kod)
                        }
                    } else {
                        if (hDeg) s("$z|hatali_surumde_haksiz|genel").ekle(h!!.accuracy < 0.5)
                        if (i in hataKomsu) {
                            if (hDeg) s("$z|zincir2|hata_komsusu_hatali").ekle(h!!.accuracy < 0.5)
                            if (deg) s("$z|zincir2|hata_komsusu_temiz").ekle(haksiz)
                            s("$z|zincir2|hata_komsusu_deg_yok").ekle(!hDeg)
                            if (hDeg && h!!.accuracy < 0.5 && !(deg && haksiz)) {
                                val kod = kokNeden(z0, Tur.HAKSIZ, i, n, et, h, hl.birim[n[i]], hz.olcum.getValue(z0).getValue("hatali"), "hatali", p.name)
                                kokEkle(z, "zincir_komsu", dilim(d(i, "plan_sure")), kod)
                            }
                        }
                    }
                }
                // X5.2 tur 2 teşhisi: X5_DOKUM=<dosya> verilirse hızlı notaların birim ve kare ayrıntısı (JSON satırı)
                if (dokum != null) {
                    val gr = line.notes.groupBy { it.chordGroup }.values.map { g -> g.sortedByDescending { it.midi } }
                    val tabanBoy = HashMap<Note, Int>()
                    Scorer.birimler(gr, line.notes.count { it.lyric != null } * 2 > line.notes.size).forEach { b -> b.flatten().forEach { tabanBoy[it] = b.size } }
                    for (i in n.indices) for ((v, pp) in listOf("temiz" to tz, "hatali" to hl)) {
                        if (v == "hatali" && i !in hataIdx) continue
                        val r = pp.rapor[n[i]]; val bt = pp.birim[n[i]]
                        val kr = bt?.kareler?.map { k -> listOf(k.t, k.midi?.let { (it - n[i].midi) * 100 }, k.guvenilir, k.rubato, k.secilen?.let { it == n[i] }, k.sapma) }
                        dokum.add(Json.write(temizle(linkedMapOf("parca" to p.name, "surum" to v, "i" to i, "sure_ms" to n[i].durationSec * 1000, "plan_ms" to d(i, "plan_sure") * 1000,
                            "pasaj" to et[i]["pasaj"], "hata" to et[i]["hata"], "deg" to (r?.evaluated == true), "acc" to r?.accuracy, "med" to r?.medyanSapma,
                            "neden" to r?.neden?.name, "kisa" to r?.kisaBirim, "voiced" to r?.voicedRatio, "birim" to bt?.notalar?.size, "asama" to bt?.asama?.name,
                            "bas" to bt?.bas, "bit" to bt?.bit, "pay" to bt?.pay, "t0" to n[i].startSec, "t1" to n[i].endSec,
                            "sbas" to et[i]["bas"], "sson" to et[i]["son"], "taban_birim" to tabanBoy[n[i]],
                            "onceki" to n.getOrNull(i - 1)?.midi?.minus(n[i].midi), "sonraki" to n.getOrNull(i + 1)?.midi?.minus(n[i].midi), "kareler" to kr))))
                    }
                }
                satir["$z:haksiz_nota"] = haksizParca; satir["$z:deg_yok_nota"] = degParca
            }
            println("X5 ${p.name} ${hz.et["parti_ad"]} bpm=${hz.et["bpm"]} vib=${hz.et["vibrato"]}: " + satir.entries.drop(4).joinToString { "${it.key}=${it.value}" })
            parcaSatir += satir
        }

        // Özet ve JSON
        val sonuc = linkedMapOf<String, Any?>("kume" to kume, "parca" to parcaSay, "zincirler" to zincirler, "olcut_degil" to "X5.1 teşhis (ölçüt değil)",
            "x5_yontem" to linkedMapOf("a" to x5.a, "b" to x5.b, "c" to x5.c, "d" to x5.d, "e" to x5.e, "f" to x5.f, "g" to x5.g, "h" to x5.h, "i" to x5.i, "p" to x5.p, "p_izgara" to pIzgara.map { it.pAd }, "r" to x5.r, "kontur_dogru" to x5.konturDogru, "kontur_hata" to x5.konturHata, "ad" to x5.ad),
            "yari" to (yari ?: "hepsi"),
            "x2_ayar" to mapOf("perde" to X2Ayar.PERDE_KAYNAGI.name, "kapi" to X2Ayar.KAPI_ACIK, "kural" to X2Ayar.KAPI_KURALI.name, "esik" to X2Ayar.KAPI_ESIK, "sesli" to X2Ayar.SESLI_ESIK))
        for (z in varyantlar.map { it.first }) {
            val dil = linkedMapOf<String, Any?>()
            for (dd in DILIMLER + listOf("hizli", "yavas", "genel")) {
                val a = if (dd in DILIMLER) "dilim:$dd" else dd
                dil[dd] = linkedMapOf(
                    "haksiz_ceza" to s("$z|haksiz|$a").oran(), "haksiz_n" to s("$z|haksiz|$a").n,
                    "temiz_degerlendirilemeyen" to s("$z|temiz_deg_yok|$a").oran(), "temiz_n" to s("$z|temiz_deg_yok|$a").n,
                    "hata_yakalama" to s("$z|yakalama|$a").oran(), "yakalama_n" to s("$z|yakalama|$a").n,
                    "hatali_degerlendirilemeyen" to s("$z|hata_deg_yok|$a").oran(), "hata_n" to s("$z|hata_deg_yok|$a").n)
            }
            val genel = s("$z|haksiz|genel").oran()
            val zc = linkedMapOf<String, Any?>()
            for (k in listOf("komsu_yavas", "komsu_tum", "uzak_yavas")) zc[k] = linkedMapOf("haksiz" to s("$z|zincir|$k").oran(), "n" to s("$z|zincir|$k").n,
                "genelden_fark_puan" to s("$z|zincir|$k").oran()?.let { v -> genel?.let { v - it } })
            val k2h = s("$z|zincir2|hata_komsusu_hatali").oran(); val k2t = s("$z|zincir2|hata_komsusu_temiz").oran()
            zc["hata_komsusu"] = linkedMapOf("haksiz_hatali_surum" to k2h, "n" to s("$z|zincir2|hata_komsusu_hatali").n, "haksiz_temiz_surum" to k2t,
                "fark_puan" to k2h?.let { a -> k2t?.let { a - it } }, "degerlendirilemeyen" to s("$z|zincir2|hata_komsusu_deg_yok").oran())
            zc["genel_haksiz"] = genel
            val dilimler = say.keys.filter { it.startsWith("$z|") }.map { it.split('|', limit = 3) }.groupBy({ it[2] }, { it[1] })
                .filterKeys { !it.startsWith("dilim:") && it !in listOf("genel", "hizli", "yavas") && (it.startsWith("pasaj:") || it.startsWith("parti:") || it.startsWith("vibrato:") || it.startsWith("tur:")) }
                .mapValues { (k, metrikler) -> metrikler.distinct().associateWith { m -> linkedMapOf("oran" to s("$z|$m|$k").oran(), "n" to s("$z|$m|$k").n) } }.toSortedMap()
            val kn = kok3.filterKeys { it.startsWith("$z|") }.mapKeys { it.key.removePrefix("$z|") }.toSortedMap()
            sonuc[z] = linkedMapOf("dilimler" to dil, "zincirleme" to zc, "kok_neden" to kn, "kirilim" to dilimler)
            println("X5 TOPLU [$z] ($kume, $parcaSay parça, yöntem ${x5.ad}, yarı ${yari ?: "hepsi"})")
            pSayac[z]?.let { c -> println("  p karar (temiz+hatalı, hızlı grup): karar ${c[0]}, nota başı yok ${c[1]}, parça boş ${c[2]}, güvenilir az ${c[3]}, kare az ${c[4]}, tutarsız ${c[5]}") }
            for ((dd, v) in dil) { v as Map<*, *>
                println("  %-8s haksız %s (n=%s, değ.yok %s)  yakalama %s (n=%s, değ.yok %s)".format(dd, y(v["haksiz_ceza"]), v["haksiz_n"], y(v["temiz_degerlendirilemeyen"]),
                    y(v["hata_yakalama"]), v["yakalama_n"], y(v["hatali_degerlendirilemeyen"]))) }
            println("  zincirleme: komşu yavaş ${y(s("$z|zincir|komsu_yavas").oran())} (n=${s("$z|zincir|komsu_yavas").n}), komşu tüm ${y(s("$z|zincir|komsu_tum").oran())}, uzak yavaş ${y(s("$z|zincir|uzak_yavas").oran())}, genel ${y(genel)}; " +
                "hatalı hızlı notanın komşusu: hatalı sürümde ${y(k2h)} / hatasızda ${y(k2t)} (n=${s("$z|zincir2|hata_komsusu_hatali").n})")
            for ((k, v) in kn) if (k.endsWith("|hizli") || k.endsWith("|yavas")) println("  kök neden $k: $v")
        }
        if (x5.r) sonuc["r"] = rOzet()
        sonuc["parcalar"] = parcaSatir
        sonuc["ornekler"] = ornekler
        sonuc["sure_sn"] = (System.nanoTime() - t0) / 1e9
        val ek = (yari?.let { "-$it" } ?: "") + (if (x5 == X5Yontem()) "" else "-x5" + x5.ad.substringBefore(' ').replace(",", "").replace("yok", "") +
            (if (x5.konturDogru != Scorer.KONTUR_DOGRU_CENT || x5.konturHata != Scorer.KONTUR_HATA_CENT) "-k${x5.konturDogru.toInt()}_${x5.konturHata.toInt()}" else "")) +
            (basCapraz?.let { "-bc${it.toInt()}" } ?: "") + bas.ek
        val cikti = File(kok, "sonuc-$kume$ek.json")
        cikti.writeText(Json.write(temizle(sonuc)))
        if (dokum != null) File(System.getenv("X5_DOKUM")).writeText(dokum.joinToString("\n"))
        println("X5 yazıldı: $cikti (%.0f sn)".format((System.nanoTime() - t0) / 1e9))
    }

    private fun y(v: Any?) = (v as? Double)?.let { "%%%.1f".format(it) } ?: "-"

    /** NaN/sonsuz JSON'a yazılmaz. */
    private fun temizle(v: Any?): Any? = when (v) {
        is Double -> if (v.isNaN() || v.isInfinite()) null else v
        is Map<*, *> -> v.entries.associate { (k, x) -> k.toString() to temizle(x) }
        is List<*> -> v.map { temizle(it) }
        else -> v
    }

    private enum class Tur { HAKSIZ, KACAN, DEG_YOK }

    /**
     * Kök neden (kare kare karar dalı). Kod "ana:alt"; ana kodlar: F-c, oktav_karari, kisa_birim, pencere, yumusatma,
     * nota_siniri, hizalama_kaymasi, kapi, ses_yok, olcum, diger.
     *
     * Değerlendirilemeyen: birimin dalı (BOS → nota_siniri:pencere_bos, ARKAPLAN → kapı ya da hedefli belirsiz,
     * KISA (komşu yok) → F-c:komsu_yok, OLCUM → nedeni).
     * Haksız (hatasız notada kırmızı): F-c kararıysa F-c; sesli kare azsa ses_yok; değilse sapması > 50 c olan puan kareleri
     * tek tek sınıflanır, en sık sınıf kök nedendir:
     *  - kare bu notanın yazılı aralığı dışında (birimin başka üyesinde) → kisa_birim (komşunun karesi birimi bozdu);
     *  - kare bu notanın aralığında ama şarkıcı o anda bu notayı söylemiyor: notanın kendi başı geç / sonu erken →
     *    nota_siniri; komşu notanın söyleyişi taşmış → hizalama_kaymasi; portamento içinde → nota_siniri:gecis;
     *  - şarkıcı doğru perdede ama ölçüm yanlış: ölçüm komşu notanın perdesinde → yin'de ham YIN doğruysa yumusatma
     *    (medyan 5), değilse pencere; ölçüm oktavda → oktav (oktav kararı değiştirdiyse oktav_karari); öbürü → olcum.
     * Kaçan (hatalı notada kırmızı değil): F-c kararıysa F-c; notanın kendi kareleri hatayı gösteriyorsa: kareler komşu üyeyle
     * karşılaştırıldıysa (birim içi zamanlama payı) kisa_birim:komsu_aday, rubato payında atıldıysa kisa_birim:rubato, birim
     * birden çok notaysa kisa_birim:birim_merkezi (aykırı atma/ortalama hatayı sildi); kareler hatayı göstermiyorsa:
     * oktav kararı düzelttiyse oktav_karari, ham YIN gösteriyor medyan silmişse yumusatma, ölçüm komşu perdede ise pencere,
     * notanın kendi karesi yoksa nota_siniri:pay, değilse olcum.
     */
    private fun kokNeden(z: String, tur: Tur, i: Int, n: List<Note>, et: List<Map<String, Any?>>, r: NoteResult?, bt: BirimTani?, o: Olcum, surum: String, parca: String = ""): String {
        val kod = kokNeden0(z, tur, i, n, et, r, bt, o, surum)
        // X5_KARE=<parça>:<nota sırası>[,...]: o notanın birimini kare kare basar (elle doğrulama)
        if (System.getenv("X5_KARE")?.split(',')?.contains("$parca:$i") == true) {
            val e = et[i]
            println("X5KARE $parca:$i $z/$surum $tur kök=$kod yazılı=${n[i].midi} t=%.3f–%.3f söylenen=%s–%s geçiş=%s hata=${e["hata"]} sonuç=${r?.neden} doğruluk=${r?.accuracy} merkez=${r?.medyanSapma}".format(n[i].startSec, n[i].endSec, e["bas"], e["son"], e["gecis"]))
            println("  birim ${bt?.asama} notalar=${bt?.notalar?.map { it.midi }} pencere=%.3f–%.3f pay=%.3f".format(bt?.bas ?: Double.NaN, bt?.bit ?: Double.NaN, bt?.pay ?: Double.NaN))
            bt?.kareler?.forEach { k -> val j = o.indis(k.t)
                println("  %.3f ölç=%s önce=%s ham=%s yol=%s seçilen=%s sapma=%s%s%s".format(k.t, k.midi?.let { "%+.0f".format((it - n[i].midi) * 100) } ?: "-",
                    o.once.getOrNull(j)?.midi?.let { "%+.0f".format((it - n[i].midi) * 100) } ?: "-", o.hamYin?.getOrNull(j)?.let { "%+.0f".format((it - n[i].midi) * 100) } ?: "·",
                    o.yol.getOrNull(j), k.secilen?.midi, k.sapma?.let { "%+.0f".format(it) } ?: "-", if (k.rubato) " rubato" else "", if (!k.guvenilir) " güvenilmez" else "")) }
        }
        return kod
    }

    private fun kokNeden0(z: String, tur: Tur, i: Int, n: List<Note>, et: List<Map<String, Any?>>, r: NoteResult?, bt: BirimTani?, o: Olcum, surum: String): String {
        val not = n[i]
        if (bt == null) return "nota_siniri:pencere_bos"
        when (tur) {
            Tur.DEG_YOK -> return when (bt.asama) {
                BirimTani.Asama.HIZALAMA -> "hizalama_kaymasi:olcu_guvensiz"
                BirimTani.Asama.BOS -> "nota_siniri:pencere_bos"
                BirimTani.Asama.ARKAPLAN -> {
                    val kap = bt.kareler.count { it.kapandi }; val gv = bt.kareler.count { !it.guvenilir && !it.kapandi }
                    if (kap >= gv) "kapi" else "pencere:hedefli_belirsiz"
                }
                BirimTani.Asama.KISA -> "F-c:komsu_yok"
                BirimTani.Asama.CEKIRDEK -> "x5b:cekirdek_yetersiz"
                BirimTani.Asama.OLCUM -> "diger:${r?.neden?.name ?: "yok"}"
            }
            else -> {}
        }
        if (r?.neden in setOf(NedenKodu.KONTUR_HATA, NedenKodu.KONTUR_SINIR, NedenKodu.KONTUR_DOGRU)) return "F-c:${r!!.neden!!.name.lowercase()}"
        val cokUyeli = bt.notalar.map { it.midi }.distinct().size > 1
        fun merkez(j: Int) = (et[j][if (surum == "hatali") "merkez_hatali" else "merkez_cent"] as Number?)?.toDouble() ?: (et[j]["merkez_cent"] as Number).toDouble()
        fun gercekMidi(j: Int) = n[j].midi + merkez(j) / 100.0
        fun d(j: Int, k: String) = (et[j][k] as Number).toDouble()
        fun soylenen(t: Double): Int? = n.indices.firstOrNull { j -> t >= d(j, "bas") && t < d(j, "son") }
        fun komsuPerdede(m: Double, j: Int) = listOf(j - 1, j + 1).any { k -> k in n.indices && abs((m - gercekMidi(k)) * 100) <= 50 && abs((gercekMidi(k) - gercekMidi(j)) * 100) > 50 }
        fun oktavMi(m: Double, j: Int): Boolean { val c = (m - gercekMidi(j)) * 100; return abs(c) > 600 && abs(abs(c) - 1200) <= 100 || abs(abs(c) - 2400) <= 100 }
        val kareler = bt.kareler.filter { it.guvenilir }
        if (tur == Tur.HAKSIZ) {
            val puan = kareler.filter { !it.rubato }
            val sesli = puan.count { it.midi != null }
            if (puan.isNotEmpty() && sesli < 0.3 * puan.size) {
                val yollar = puan.filter { it.midi == null }.map { o.yol[o.indis(it.t)] }
                return "ses_yok:" + (yollar.groupingBy { it.name.lowercase() }.eachCount().maxByOrNull { it.value }?.key ?: "-")
            }
            val kotu = puan.filter { it.sapma != null && abs(it.sapma!!) > 50 }
            if (kotu.isEmpty()) return "diger:sapmasiz"
            val sinif = kotu.map { k ->
                val km = k.midi!!
                val icinde = k.t >= not.startSec && k.t < not.endSec
                if (!icinde) return@map if (cokUyeli) "kisa_birim:komsu_kare" else "nota_siniri:dis"
                val sj = soylenen(k.t)
                when {
                    sj == null || sj != i -> {
                        val gec = k.t < d(i, "bas"); val erken = k.t >= d(i, "son")
                        when {
                            sj == null && (gec || erken) && (d(i, "bas") - d(i, "plan_bas") > 0.01 || d(i, "plan_son") - d(i, "son") > 0.01) -> "nota_siniri:kendi_kayma"
                            sj == null -> "nota_siniri:bosluk"
                            else -> "hizalama_kaymasi:komsu_tasma"
                        }
                    }
                    k.t < d(i, "bas") + d(i, "gecis") -> "nota_siniri:gecis"
                    abs((km - gercekMidi(i)) * 100) <= 50 -> "diger:dogru_olcum_secim" // ölçüm doğru; aday seçimi/akort yüzünden sapmalı
                    oktavMi(km, i) -> { val j = o.indis(k.t); if (o.once[j].midi != o.son[j].midi) "oktav_karari" else "oktav:olcum" }
                    komsuPerdede(km, i) -> {
                        val ham = o.hamYin?.getOrNull(o.indis(k.t))
                        if (z == "yin" && ham != null && abs((ham - gercekMidi(i)) * 100) <= 50) "yumusatma" else "pencere:komsu_perde"
                    }
                    else -> { val ham = o.hamYin?.getOrNull(o.indis(k.t)); if (z == "yin" && ham != null && abs((ham - gercekMidi(i)) * 100) <= 50) "yumusatma" else "olcum" }
                }
            }
            return sinif.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
        }
        // KAÇAN: hatalı nota kırmızı değil
        val kendi = kareler.filter { it.t >= not.startSec && it.t < not.endSec && it.midi != null }
        if (kendi.isEmpty()) {
            val kesisim = minOf(bt.bit, not.endSec) - maxOf(bt.bas, not.startSec)
            if (kesisim <= 0.0) return "nota_siniri:pay"
            val ici = bt.kareler.filter { it.t >= not.startSec && it.t < not.endSec }
            if (ici.isEmpty()) return "nota_siniri:kare_yok"
            if (ici.count { it.kapandi } * 2 >= ici.size) return "kapi"
            return "ses_yok:" + (ici.map { o.yol[o.indis(it.t)] }.groupingBy { it.name.lowercase() }.eachCount().maxByOrNull { it.value }?.key ?: "-")
        }
        val beklenen = merkez(i)  // yazılı perdeye göre söylenen (hata dahil)
        val kendiSapma = kendi.map { (it.midi!! - not.midi) * 100 }.sorted()
        val med = kendiSapma[kendiSapma.size / 2]
        val hataGorunur = abs(med - beklenen) <= 60
        if (hataGorunur) {
            val komsuAday = kendi.count { it.secilen != null && it.secilen != not }
            val rubato = kendi.count { it.rubato }
            return when {
                rubato * 2 >= kendi.size -> "kisa_birim:rubato"
                komsuAday * 2 >= kendi.size -> "kisa_birim:komsu_aday"
                cokUyeli -> "kisa_birim:birim_merkezi"
                else -> "diger:gorunur"
            }
        }
        val j = kendi.map { o.indis(it.t) }
        val onceSapma = j.mapNotNull { o.once[it].midi?.let { m -> (m - not.midi) * 100 } }.sorted()
        if (onceSapma.isNotEmpty() && abs(onceSapma[onceSapma.size / 2] - beklenen) <= 60) return "oktav_karari"
        val ham = o.hamYin?.let { h -> j.mapNotNull { h.getOrNull(it) }.map { (it - not.midi) * 100 }.sorted() }
        if (z == "yin" && !ham.isNullOrEmpty() && abs(ham[ham.size / 2] - beklenen) <= 60) return "yumusatma"
        if (kendi.count { komsuPerdede(it.midi!!, i) } * 2 >= kendi.size) return "pencere:komsu_perde"
        if (kendi.count { soylenen(it.t) != i } * 2 >= kendi.size) return "nota_siniri:kayik"
        if (abs(med) <= 50) return "pencere:yazili_perde" // ölçüm hatayı değil yazılı perdeyi gösteriyor (hedefli kanıt hedefe çekti ya da komşudan)
        return "olcum"
    }

    private fun ornek(parca: String, z: String, surum: String, tur: String, i: Int, n: List<Note>, et: List<Map<String, Any?>>, r: NoteResult?, kod: String) = linkedMapOf(
        "parca" to parca, "zincir" to z, "surum" to surum, "tur" to tur, "i" to i, "midi" to n[i].midi, "t" to n[i].startSec, "sure_ms" to n[i].durationSec * 1000,
        "pasaj" to et[i]["pasaj"], "hata" to et[i]["hata"], "neden_kodu" to r?.neden?.name, "kisa_birim" to r?.kisaBirim, "grup" to r?.grup,
        "medyan_sapma" to r?.medyanSapma, "dogruluk" to r?.accuracy, "kok" to kod)

    private fun puanla(line: VoiceLine, olculer: List<com.notauyumu.core.Measure>, kareler: List<PitchSample>, bas: Double, bit: Double,
                       ayar: ScoringSettings = this.ayar, kanit: Map<Note, X5Kanit.NotaKaniti>? = null): Puanlama {
        val birim = HashMap<Note, BirimTani>()
        val r = Scorer.evaluate(line, olculer, kareler.sortedBy { it.timeSec }, ayar, bas, bit) { b -> b.notalar.forEach { birim[it] = b } }
        if (x5.r && kanit != null) {
            // X5 aile 3 (r): pasaj notaları oyla
            val ak = X5Kanit.akort(line, kareler, ayar)
            return Puanlama(X5Kanit.uygula(r, olculer, kanit, ak, ayar, rAyar).notes.associateBy { it.note }, birim, r, ak)
        }
        return Puanlama(r.notes.associateBy { it.note }, birim)
    }

    /** (r) ana ayar: X5_R=E,B (cent, Basic Pitch eşiği); verilmezse [X5Kanit.VARSAYILAN]. */
    private val rAyar: X5Kanit.Ayar = System.getenv("X5_R")?.takeIf { it.isNotBlank() }?.split(',')?.let { X5Kanit.VARSAYILAN.copy(esikCent = it[0].trim().toDouble(), bpEsik = it[1].trim().toDouble()) } ?: X5Kanit.VARSAYILAN

    /** (r) ızgara: X5_R_IZGARA=40,50,60;0.2,0.35 (E değerleri; B değerleri). Tek geçiş: kanıtlar kayıt başına bir kez ([rKanit]), her ızgara noktası yalnız X5Kanit.uygula ([rTopla]). */
    private val rIzgara: List<X5Kanit.Ayar> = System.getenv("X5_R_IZGARA")?.takeIf { it.isNotBlank() }?.split(';')?.let { (e, b) ->
        e.split(',').flatMap { ev -> b.split(',').map { bv -> X5Kanit.VARSAYILAN.copy(esikCent = ev.trim().toDouble(), bpEsik = bv.trim().toDouble()) } } } ?: emptyList()

    /** (r) kanıtlar: ürün zinciriyle aynı SwiftF0 (X2 sesli eşiği), X2 kapısı ve zaman eşlemesi; Basic Pitch bütün kayıtta bir kez. */
    private fun rKanit(x: FloatArray, line: VoiceLine): Map<Note, X5Kanit.NotaKaniti> {
        val sw = OlcumOnbellek.varsayilan.swiftF0(x, sr) { SwiftF0.detect(x, sr) }.sesliEsikle(X2Ayar.URUN.sesliEsik)  // OLCUM_ONBELLEK=1: bit-aynı önbellek
        val kapi = SoyleSonrasiOlcum.kapi(x, sr, SiniflandiriciKapi.siniflandirici, X2Ayar.URUN, sw, x5)
        val ez: (Double) -> Double = if (x5.a) X5Sinir.eserZamani(x, sr, line, sw, 0.0, null) else { o -> o / sr }
        val akt = OlcumOnbellek.varsayilan.basicPitch(x) { BasicPitch.run(bpModel, x) }
        val z = DoubleArray(akt.nFrames) { ez(BasicPitch.frameToTime(it) * sr) }
        val bp = OktavKarari.NotaKaniti(z, akt.note)
        return X5Kanit.kanitlar(x, sr, line, sw, kapi, ez, { _, _ -> bp }, rAyar)
    }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun kanitlayici(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs, calistirici = OlcumOnbellek.varsayilan.basicPitchCalistirici(bpModel))  // OLCUM_ONBELLEK=1: bit-aynı
    }

    /** Zincirin ölçümü (tek parti; arka plan notası yok). */
    private fun olc(z: String, x: FloatArray, line: VoiceLine): Olcum {
        val yol = ArrayList<HedefliYol>()
        return when (z) {
            "urun" -> {
                val once = SoyleSonrasiOlcum.olc(x, sr, line, emptyList(), siniflandirici = SiniflandiriciKapi.siniflandirici, ayar = X2Ayar.URUN, x5 = x5, basCapraz = basCapraz, bas = bas,
                    swiftF0 = OlcumOnbellek.varsayilan.perdeKestirici) { _, y -> yol += y }
                val son = SoyleSonrasiOlcum.oktavla(once, line, emptyList(), kanitlayici(x)::kanit, korSinif = bas.korSinif).kareler
                Olcum(son, once, yol, null, if (x5.r) rKanit(x, line) else null)
            }
            "yin" -> {
                val once = HedefliOlcer(sr, line, emptyList(), calanHarmonik = SoyleSonrasiOlcum.CALAN_HARMONIK, kaynak = PerdeKaynagi.YIN, basCapraz = basCapraz, bas = bas).olc(x) { _, y -> yol += y }
                val son = SoyleSonrasiOlcum.oktavla(once, line, emptyList(), kanitlayici(x)::kanit, korSinif = bas.korSinif).kareler
                // Ham YIN (medyan süzgeçsiz; aynı pencere ve adım: kareler birebir hizalı)
                val pt = PitchTracker(sr, suzgec = 1)
                val ham = ArrayList<Double?>()
                var i = 0
                while (i < x.size) { val y = pt.push(x.copyOfRange(i, minOf(x.size, i + 512))); for (j in 0 until y.size / 2) ham += y[2 * j + 1].takeIf { !it.isNaN() }; i += 512 }
                Olcum(son, once, yol, ham)
            }
            else -> error("X5_ZINCIR bilinmiyor: $z (urun | yin)")
        }
    }

    // ---------------------------------------------------------------- X5 aile 3 (r): ızgara ve kestirici özeti

    private val rSay = LinkedHashMap<String, Sayac>()
    private fun rs(a: String) = rSay.getOrPut(a) { Sayac() }
    private fun rAd(c: X5Kanit.Ayar) = "E%.0f B%.2f".format(c.esikCent, c.bpEsik)

    /** Bir parçanın (r) ızgara ölçümleri (ana döngüdeki tanımlarla aynı) ve kestiricilerin tek başına nota düzeyi sayıları. */
    private fun rTopla(n: List<Note>, et: List<Map<String, Any?>>, hizli: List<Boolean>, hataIdx: Set<Int>, tz: Puanlama, hl: Puanlama,
                       o: Map<String, Olcum>, olculer: List<com.notauyumu.core.Measure>) {
        val kt = o.getValue("temiz").kanit ?: return; val kh = o.getValue("hatali").kanit ?: return
        fun d(i: Int, k: String) = (et[i][k] as Number).toDouble()
        val komsuTum = n.indices.filter { j -> n.indices.any { i -> hizli[i] && abs(i - j) in 1..3 } }.toSet()
        val hataKomsu = n.indices.filter { j -> j !in hataIdx && hataIdx.any { i -> hizli[i] && abs(i - j) in 1..3 } }.toSet()
        for (c in (listOf(rAyar) + rIzgara).distinct()) {
            val a = rAd(c)
            val rt = X5Kanit.uygula(tz.taban!!, olculer, kt, tz.akort!!, ayar, c).notes.associateBy { it.note }
            val rh = X5Kanit.uygula(hl.taban!!, olculer, kh, hl.akort!!, ayar, c).notes.associateBy { it.note }
            for (i in n.indices) {
                val r = rt[n[i]]; val deg = r?.evaluated == true; val haksiz = deg && r!!.accuracy < 0.5
                val dil = dilim(d(i, "plan_sure"))
                for (g in listOfNotNull("genel", if (hizli[i]) "hizli" else null, dil.takeIf { hizli[i] })) {
                    rs("$a|degyok|$g").ekle(!deg); if (deg) rs("$a|haksiz|$g").ekle(haksiz)
                }
                if (deg && i in komsuTum) rs("$a|komsu_tum").ekle(haksiz)
                val h = rh[n[i]]; val hDeg = h?.evaluated == true
                if (i in hataIdx && hizli[i]) { rs("$a|hata_degyok").ekle(!hDeg); if (hDeg) rs("$a|yakalama").ekle(h!!.accuracy < 0.5) }
                if (i in hataKomsu) { if (hDeg) rs("$a|hk_hatali").ekle(h!!.accuracy < 0.5); if (deg) rs("$a|hk_temiz").ekle(haksiz) }
            }
        }
        // Kestiriciler tek başına (ana ayarın E ve B'si), yalnız hızlı notalar
        val e = rAyar.esikCent
        val adlar = listOf("SwiftF0", "YIN", "BasicPitch")
        for (i in n.indices) {
            if (!hizli[i]) continue
            for ((surum, kanit, pu) in listOf(Triple("temiz", kt, tz), Triple("hatali", kh, hl))) {
                if (surum == "hatali" && i !in hataIdx) continue
                val k = kanit[n[i]] ?: continue
                val (t0, t1) = X5Kanit.cekirdek(n[i])
                val sp = X5Kanit.sapmalar(listOf(n[i]), k, pu.akort!!((t0 + t1) / 2), ayar, rAyar.bpEsik)
                val tur = if (surum == "temiz") "temiz" else "hata"
                val hc = if (surum == "temiz") 0.0 else d(i, "hata_cent")
                for ((j, ad) in adlar.withIndex()) {
                    val v = sp[j]
                    rs("est|$ad|$tur|kanit").ekle(v != null)
                    if (v != null) { rs("est|$ad|$tur|dogru_perde").ekle(abs(v - hc) <= e); if (surum == "hatali") rs("est|$ad|hata|yakalar").ekle(abs(v) > e) }
                }
                for ((x, y) in listOf(0 to 1, 0 to 2, 1 to 2)) {
                    val a = sp[x]; val b = sp[y]
                    if (a != null && b != null) rs("est|${adlar[x]}-${adlar[y]}|$tur|uyusmaz").ekle(abs(a - b) > e)
                }
                val oy = X5Kanit.oy(sp, e).oy
                for (o2 in X5Kanit.Oy.values()) rs("est|oy|$tur|${o2.name}").ekle(oy == o2)
            }
        }
    }

    private fun rOzet(): Map<String, Any?> {
        val out = linkedMapOf<String, Any?>()
        println("X5R IZGARA (hızlı: haksız / <100 / 100-150 / değ.yok; yakalama (hatalı değ.yok); genel haksız (değ.yok); komşu tüm − genel; hata komşusu hatalı/hatasız)")
        for (c in (listOf(rAyar) + rIzgara).distinct()) {
            val a = rAd(c)
            fun o(k: String) = rs("$a|$k").oran()
            val g = o("haksiz|genel")
            println("X5R %s: hızlı haksız %s (n=%d) <100 %s 100-150 %s değ.yok %s | yakalama %s (n=%d, değ.yok %s) | genel haksız %s (değ.yok %s) | komşu %s | hk %s / %s".format(
                a, y(o("haksiz|hizli")), rs("$a|haksiz|hizli").n, y(o("haksiz|<100")), y(o("haksiz|100-150")), y(o("degyok|hizli")),
                y(o("yakalama")), rs("$a|yakalama").n, y(o("hata_degyok")), y(g), y(o("degyok|genel")),
                o("komsu_tum")?.let { v -> g?.let { "%+.1f".format(v - it) } } ?: "-", y(o("hk_hatali")), y(o("hk_temiz"))))
            out[a] = linkedMapOf("hizli_haksiz" to o("haksiz|hizli"), "hizli_n" to rs("$a|haksiz|hizli").n, "lt100_haksiz" to o("haksiz|<100"),
                "100_150_haksiz" to o("haksiz|100-150"), "150_250_haksiz" to o("haksiz|150-250"), "hizli_degyok" to o("degyok|hizli"),
                "lt100_degyok" to o("degyok|<100"), "yakalama" to o("yakalama"), "yakalama_n" to rs("$a|yakalama").n, "hata_degyok" to o("hata_degyok"),
                "genel_haksiz" to g, "genel_degyok" to o("degyok|genel"), "komsu_tum_haksiz" to o("komsu_tum"),
                "hata_komsusu_hatali" to o("hk_hatali"), "hata_komsusu_temiz" to o("hk_temiz"))
        }
        val est = linkedMapOf<String, Any?>()
        for ((k, v) in rSay) if (k.startsWith("est|")) { est[k.removePrefix("est|")] = linkedMapOf("oran" to v.oran(), "n" to v.n); println("X5R KESTIRICI ${k.removePrefix("est|")}: ${y(v.oran())} (n=${v.n})") }
        out["kestiriciler"] = est
        return out
    }

    private companion object {
        /** Parça kimliği özetinin paritesi (SHA-1'in ilk 8 onaltılığı; kulliyat_nota.kume'deki özetle aynı). */
        fun ozetParite(kimlik: String): Int {
            val h = java.security.MessageDigest.getInstance("SHA-1").digest(kimlik.toByteArray(Charsets.UTF_8))
            val ilk8 = h.take(4).joinToString("") { "%02x".format(it) }.toLong(16)
            return (ilk8 % 2).toInt()
        }
        const val HIZLI_SN = 0.25
        val DILIMLER = listOf("<100", "100-150", "150-250", ">250")
        fun dilim(sn: Double) = when { sn < 0.100 -> "<100"; sn < 0.150 -> "100-150"; sn < 0.250 -> "150-250"; else -> ">250" }
    }
}
