package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * K-082 yöntem B ölçümü (ön-kayıt docs/olcumler/k082-B-onkayit.md). Yalnız K082B ortam değişkeniyle koşar (ağır iş).
 *
 *  - K082B=insan: testdata-ozel/insan-dogrusu-v1/<K082B_KUME> (egitim | disarida; test kullanılmaz), temiz ve hatalı eş.
 *  - K082B=gercek: teşhisteki tek partili gerçek kayıtlar (KayitAnalizi TEK_PARTI), hakem sınıfları.
 *
 * Söyle sonucu ürün yolu: [SoyleSonrasiOlcum.olc] (X2Ayar.URUN) → [SoyleSonrasiOlcum.oktavla] → [Scorer.evaluate]. Kareler
 * bir kez hesaplanıp K082B_ONBELLEK'e yazılır; varyantlar (K082B_VARYANT: taban,B1,…) aynı karelerle puanlanır. Çıktı
 * K082B_CIKTI'ya kayıt başına JSON (git dışı); özet `scripts/k082b_ozet.py`.
 */
class K082BOlcumTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun varyantlar(): List<Pair<String, ZamanPenceresi.Ayar?>> =
        (System.getenv("K082B_VARYANT") ?: "taban,B1,B2,B3,B4").split(',').map { ad ->
            ad to (if (ad == "taban") null else ZamanPenceresi.ADAYLAR.first { it.ad == ad })
        }

    @Test
    fun k082bOlcum() {
        val kip = System.getenv("K082B") ?: return
        val cikti = File(System.getenv("K082B_CIKTI") ?: error("K082B_CIKTI gerekli")).apply { mkdirs() }
        val onbellek = File(System.getenv("K082B_ONBELLEK") ?: error("K082B_ONBELLEK gerekli")).apply { mkdirs() }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")
        when (kip) {
            "insan" -> insan(ozel, cikti, onbellek)
            "gercek" -> gercek(ozel, cikti, onbellek)
            else -> error("K082B: $kip")
        }
    }

    // ---- Kareler (ürün yolu) ve önbellek ----

    private fun kareler(ses: FloatArray, line: VoiceLine, arka: List<Note>, obur: List<Note>): List<PitchSample> {
        val olcum = SoyleSonrasiOlcum.olc(ses, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici)
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < ses.size) { val b = minOf(ses.size, i + 512); zs.ekle(ses.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        val kl = OktavKanitlayici(bpModel, zs)
        return SoyleSonrasiOlcum.oktavla(olcum, line, obur, kl::kanit).kareler.sortedBy { it.timeSec }
    }

    private fun onbellekli(f: File, hesapla: () -> List<PitchSample>): List<PitchSample> {
        if (f.exists()) {
            @Suppress("UNCHECKED_CAST")
            return (Json.parse(f.readText()) as List<List<Any?>>).map { r ->
                PitchSample((r[0] as Number).toDouble(), (r[1] as Number?)?.toDouble(), r[2] == true, r[3] == true, (r[4] as Number?)?.toDouble())
            }
        }
        val k = hesapla()
        f.writeText(Json.write(k.map { listOf(it.timeSec, it.midi, it.guvenilir, it.kapandi, it.notaBasiSn) }))
        return k
    }

    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }
    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }

    /** Varyant başına nota sonuçları: [değerlendirildi, doğruluk, merkez, neden]. */
    private fun puanla(line: VoiceLine, measures: List<Measure>, k: List<PitchSample>, bas: Double, bit: Double): Map<String, Map<Note, List<Any?>>> =
        varyantlar().associate { (ad, a) ->
            ad to Scorer.evaluate(line, measures, k, ScoringSettings(zamanPenceresi = a), bas, bit).notes.associate { r ->
                r.note to listOf(r.evaluated, r3(r.accuracy), r1(r.medyanSapma), r.neden?.name)
            }
        }

    // ---- İnsanlaştırılmış külliyat ----

    private class Hazir(val et: Map<String, Any?>, val score: Score, val line: VoiceLine, val temiz: List<PitchSample>, val hatali: List<PitchSample>)

    private fun insan(ozel: File, cikti: File, onbellek: File) {
        val kume = System.getenv("K082B_KUME") ?: "egitim"
        require(kume == "egitim" || kume == "disarida") { "test kümesi kullanılmaz (ön-kayıt §3)" }
        val dizin = File(ozel, "insan-dogrusu-v1/$kume")
        val kayitlar = dizin.listFiles { f -> File(f, "ses/etiket.json").exists() }!!.sortedBy { it.name }
            .let { l -> System.getenv("K082B_SINIR")?.toIntOrNull()?.let { l.take(it) } ?: l }
        println("K082B insan $kume: ${kayitlar.size} kayıt, varyant ${varyantlar().map { it.first }}")
        val t0 = System.nanoTime()
        KulliyatVeri.paralelSirali(kayitlar, { p ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            @Suppress("UNCHECKED_CAST") val dosya = et["dosyalar"] as Map<String, String>
            fun k(es: String) = onbellekli(File(onbellek, "insan-$kume-${p.name}-$es.json")) {
                kareler(GercekSesTest.coz(File(p, dosya.getValue(es))), line, arka, obur)
            }
            Hazir(et, score, line, k("temiz"), k("hatali"))
        }) { p, hz ->
            val et = hz.et; val line = hz.line
            val sure = (et["sure"] as Number).toDouble()
            val bas = hz.score.measures.first().startSec; val bit = minOf(hz.score.measures.last().endSec, sure)
            val rT = puanla(line, hz.score.measures, hz.temiz, bas, bit)
            val rH = puanla(line, hz.score.measures, hz.hatali, bas, bit)
            @Suppress("UNCHECKED_CAST") val etk = et["notalar"] as List<Map<String, Any?>>
            val notalar = line.notes.withIndex().mapNotNull { (i, n) ->
                val e = etk.getOrNull(i) ?: return@mapNotNull null
                if (n.endSec > sure) return@mapNotNull null
                linkedMapOf("i" to i, "sure" to r3(n.durationSec), "midi" to n.midi, "hata" to e["hata"], "hata_cent" to e["hata_cent"],
                    "hizli" to e["hizli"], "kisa" to e["kisa"], "birim" to e["birim"], "legato" to e["legato"],
                    "giris_ms" to r1(((e["bas"] as Number).toDouble() - (e["plan_bas"] as Number).toDouble()) * 1000),
                    "T" to rT.mapValues { it.value[n] }, "H" to rH.mapValues { it.value[n] })
            }
            // Fazla nota: karelerinin (hatalı eşte, kayıt zamanı) hizalamadan sonra bir nota penceresine düşen payı
            @Suppress("UNCHECKED_CAST") val fazla = (et["fazla_notalar"] as List<Map<String, Any?>>).map { f ->
                val fb = (f["bas"] as Number).toDouble(); val fs = (f["son"] as Number).toDouble()
                val ic = hz.hatali.filter { it.timeSec >= fb && it.timeSec < fs && it.guvenilir && it.midi != null }
                val pay = varyantlar().associate { (ad, a) ->
                    val h = a?.let { ZamanPenceresi.hizala(line, hz.score.measures, hz.hatali, it) }
                    val ortulen = ic.count { q -> val tt = h?.yaziliZaman(q.timeSec) ?: q.timeSec; line.notes.any { tt >= it.startSec && tt < it.endSec } }
                    ad to (if (ic.isEmpty()) null else r3(ortulen.toDouble() / ic.size))
                }
                linkedMapOf("midi" to f["midi"], "bas" to fb, "son" to fs, "yer" to f["yer"], "ev_sahibi_i" to f["ev_sahibi_i"], "kare" to ic.size, "ortulen" to pay)
            }
            File(cikti, "insan-$kume-${p.name}.json").writeText(Json.write(linkedMapOf(
                "kayit" to p.name, "kume" to kume, "parti" to et["parti_ad"], "grup" to (et["parti_grubu"] ?: et["parti_ad"]),
                "tempo" to (et["kosul"] as Map<*, *>)["tempo_bpm"], "kosul" to et["kosul"], "notalar" to notalar, "fazla" to fazla)))
            println("K082B ${p.name} ${et["parti_ad"]} yazıldı (%.0f sn)".format((System.nanoTime() - t0) / 1e9))
        }
    }

    // ---- Gerçek kayıtlar (teşhisle aynı seçim) ----

    private fun gercek(ozel: File, cikti: File, onbellek: File) {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act)
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) { println("K082B $ad atlandı"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val arka = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val obur = o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            val kar = onbellekli(File(onbellek, "gercek-$ad.json")) { kareler(GercekSesTest.coz(File(ozel, "ses/$ad")), line, arka, obur) }
            val hakemF = File(ozel, "hakem/$ad.json")
            @Suppress("UNCHECKED_CAST")
            val hk = if (hakemF.exists()) (Json.parse(hakemF.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> else emptyList()
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f ->
                ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>).map { (it["t"] as Number).toDouble() } } ?: emptyList()
            fun hakem(n: Note): String? = if (gun.any { abs(it - n.startSec) < 1e-3 }) "KAYIT_SAPMASI"
                else hk.firstOrNull { abs((it["t"] as Number).toDouble() - n.startSec) < 1e-3 }?.get("sinif") as String?
            val ms = o.eser.measures
            val r = puanla(line, ms, kar, ms.first().startSec, ms.last().endSec)
            val notalar = line.notes.sortedBy { it.startSec }.mapIndexed { i, n ->
                linkedMapOf("i" to i, "t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "hakem" to hakem(n), "T" to r.mapValues { it.value[n] })
            }
            File(cikti, "gercek-$ad.json").writeText(Json.write(linkedMapOf("kayit" to ad, "parti" to line.name, "eser" to eserAd, "notalar" to notalar)))
            println("K082B gerçek $ad (${line.name}) yazıldı")
        }
    }
}
