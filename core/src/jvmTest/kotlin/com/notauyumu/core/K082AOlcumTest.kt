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
 * K-082 yöntem A ölçümü (ön-kayıt docs/olcumler/k082-A-onkayit.md). Yalnız K082A ortam değişkeniyle koşar:
 *
 *  - K082A=egitim|disarida: testdata-ozel/insan-dogrusu-v1/<küme> (eser bazlı bölme; test kümesine dokunulmaz), her kayıtta
 *    doğru eş (temiz) ve hata eşi (hatali).
 *  - K082A=gercek: testdata-ozel/ses içindeki tek partili gerçek kayıtlar (InsanDogrusuTeshisTest ile aynı seçim), hakem sınıfıyla.
 *
 * Ses Söyle sonucunun ürün yolundan geçer ([SoyleSonrasiOlcum.olc] + [SoyleSonrasiOlcum.oktavla]); aynı karelerle
 * [Scorer.evaluate] taban (varsayılan [ScoringSettings]) ve K082A_VARYANT (virgüllü; varsayılan V1,V2,V3) ayarlarıyla koşar.
 * Çıktı K082A_CIKTI dizinine kayıt başına JSON (git dışı). Tablolar: scripts/k082_a_olc.py.
 */
class K082AOlcumTest {
    private val sr = BasicPitch.SAMPLE_RATE
    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun bp(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    private val varyantlar: Map<String, ScoringSettings> by lazy {
        val taban = ScoringSettings()
        linkedMapOf("taban" to taban) + (System.getenv("K082A_VARYANT") ?: "V1,V2,V3").split(',').filter { it.isNotBlank() }
            .associateWith { taban.copy(algisalPerde = AlgisalAyar.adla(it)) }
    }

    @Test
    fun k082A() {
        val kip = System.getenv("K082A") ?: return
        val cikti = File(System.getenv("K082A_CIKTI") ?: error("K082A_CIKTI gerekli")).apply { mkdirs() }
        val ozel = listOfNotNull(System.getenv("K082A_OZEL")?.let(::File), File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")
        when (kip) {
            "egitim", "disarida" -> insan(File(ozel, "insan-dogrusu-v1/$kip"), kip, cikti)
            "gercek" -> gercek(ozel, cikti)
            else -> error("K082A: $kip (test kümesi bu ölçümde kullanılmaz)")
        }
    }

    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }
    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }

    /** Ürün Söyle yolu kareleri, sonra her varyantla puan: nota → varyant → [değerlendirildi, doğruluk, merkez]. */
    private fun puanla(ses: FloatArray, line: VoiceLine, measures: List<Measure>, arka: List<Note>, obur: List<Note>, bit: Double): Map<Note, Map<String, List<Any?>>> {
        val olcum = SoyleSonrasiOlcum.olc(ses, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici)
        val kl = bp(ses)
        val kareler = SoyleSonrasiOlcum.oktavla(olcum, line, obur, kl::kanit).kareler.sortedBy { it.timeSec }
        val bas = measures.first().startSec
        val out = HashMap<Note, LinkedHashMap<String, List<Any?>>>()
        for ((ad, a) in varyantlar) {
            val r = Scorer.evaluate(line, measures, kareler, a, bas, bit)
            for (nr in r.notes) out.getOrPut(nr.note) { LinkedHashMap() }[ad] = listOf(nr.evaluated, r3(nr.accuracy), r1(nr.medyanSapma), nr.neden?.name)
        }
        return out
    }

    /** Kontrol: ürün motor ayarı (taban) ve K082A_KONTROL_VARYANT (varsayılan V1) algısal perdeyle. */
    private fun kontrolVaryantlari(): Map<String, com.notauyumu.core.kontrol.SembolikKontrolMotoru.Ayar> {
        val taban = com.notauyumu.core.kontrol.KontrolAyari().motorAyari()
        val v = System.getenv("K082A_KONTROL_VARYANT") ?: "V1"
        return linkedMapOf("taban" to taban, v to taban.copy(algisalPerde = AlgisalAyar.adla(v)))
    }

    private fun insan(dizin: File, kume: String, cikti: File) {
        val kayitlar = dizin.listFiles { f -> File(f, "ses/etiket.json").exists() }!!.sortedBy { it.name }
        val sinir = System.getenv("K082A_SINIR")?.toIntOrNull() ?: kayitlar.size
        println("K082A $kume: ${kayitlar.size} kayıt (ilk $sinir), varyant ${varyantlar.keys}")
        for (p in kayitlar.take(sinir)) {
            val f = File(cikti, (if (System.getenv("K082A_KONTROL") == "1") "kontrol-" else "") + "$kume-${p.name}.json")
            if (f.exists()) continue
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            check(et["kume"] == kume) { "bölme uyuşmuyor: ${p.name}" }
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et) // ölçüm düzeltmesi (K-082 D 6949866): kesin plan zamanı
            val line = score.lines.first { it.id == et["parti"] }
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            val bit = minOf(score.measures.last().endSec, (et["sure"] as Number).toDouble())
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            // Etiket notası ↔ parti notası: i. etiket = i. nota (planliKesin ile aynı eşleme)
            val sira = line.notes.withIndex().associate { (i, n) -> n to i }
            fun etiket(n: Note) = sira[n]?.let { etiketler.getOrNull(it) }
            @Suppress("UNCHECKED_CAST") val dosyalar = et["dosyalar"] as Map<String, String>
            val es = linkedMapOf<String, Any?>()
            val kontrolMu = System.getenv("K082A_KONTROL") == "1"
            val ham = if (kontrolMu) KulliyatVeri.skor(p) else null
            for (v in listOf("temiz", "hatali")) {
                val ses = GercekSesTest.coz(File(p, dosyalar.getValue(v)))
                if (kontrolMu) {
                    // Kontrol (ürün motoru) taban ve algısal: yazılı nota sırası → etiketteki yazili_nota (tekrarda sırayla)
                    val sira = HashMap<Int, ArrayList<Map<String, Any?>>>()
                    for (e in etiketler) sira.getOrPut((e["yazili_nota"] as Number).toInt()) { ArrayList() } += e
                    es[v] = kontrolVaryantlari().mapValues { (_, motorAyar) ->
                        val sk = com.notauyumu.core.kontrol.UrunKontrol.motor(motorAyar)
                            .kontrolEt(com.notauyumu.core.kontrol.KontrolGirdisi(ses, sr, ham!!, p.name, line.id)) { _, _ -> }
                        val kullanilan = HashMap<Int, Int>()
                        sk.notalar.sortedBy { it.kayitBasSn ?: Double.MAX_VALUE }.mapNotNull { kn ->
                            val l = sira[kn.notaIndeksi] ?: return@mapNotNull null
                            val k = kullanilan.getOrDefault(kn.notaIndeksi, 0); kullanilan[kn.notaIndeksi] = k + 1
                            val e = l.getOrNull(k) ?: return@mapNotNull null
                            listOf(e["hata"], (e["yazili_sure"] as Number?)?.toDouble()?.let(::r3), kn.durum.name, r1(kn.sapmaCent), kn.griNeden?.name, sk.eslikNedeniyleGuvenilmez)
                        }
                    }
                    continue
                }
                val sonuc = puanla(ses, line, score.measures, arka, obur, bit)
                es[v] = line.notes.filter { it.startSec < bit && etiket(it) != null }.sortedBy { it.startSec }.map { n ->
                    val e = etiket(n)
                    linkedMapOf("t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "etiketli" to (e != null),
                        "hata" to e?.get("hata"), "hizli" to e?.get("hizli"), "giris" to (e?.get("giris") != null), "v" to sonuc[n])
                }
            }
            val dok = linkedMapOf("kayit" to p.name, "eser" to et["eser"], "kume" to kume, "parti" to et["parti_ad"], "grup" to et["parti_grubu"],
                "kosul" to et["kosul"], "notalar" to es)
            f.writeText(Json.write(dok))
            println("K082A $kume ${p.name} yazıldı")
        }
    }

    private fun gercek(ozel: File, cikti: File) {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val o = KayitAnalizi.analiz(score, GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad")))
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) { println("K082A $ad atlandı"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val arka = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val obur = o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            val hakemF = File(ozel, "hakem/$ad.json")
            @Suppress("UNCHECKED_CAST")
            val hk = if (hakemF.exists()) (Json.parse(hakemF.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> else emptyList()
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f ->
                ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>).map { (it["t"] as Number).toDouble() } } ?: emptyList()
            fun hakem(n: Note): String? = if (gun.any { abs(it - n.startSec) < 1e-3 }) "KAYIT_SAPMASI"
                else hk.firstOrNull { abs((it["t"] as Number).toDouble() - n.startSec) < 1e-3 }?.get("sinif") as String?
            val m = o.eser.measures
            val sonuc = puanla(ses, line, m, arka, obur, m.last().endSec)
            val notalar = line.notes.sortedBy { it.startSec }.map { n ->
                linkedMapOf("t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "hakem" to hakem(n), "v" to sonuc[n])
            }
            File(cikti, "gercek-$ad.json").writeText(Json.write(linkedMapOf("kayit" to ad, "parti" to line.name, "notalar" to linkedMapOf("temiz" to notalar))))
            println("K082A gerçek $ad (${line.name}) yazıldı")
        }
    }
}
