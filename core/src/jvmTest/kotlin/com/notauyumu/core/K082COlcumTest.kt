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
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.math.abs

/**
 * K-082 yöntem C ölçümü (ön-kayıt docs/olcumler/k082-C-onkayit.md). Yalnız K082C ortam değişkeniyle koşar; iki aşama:
 *
 *  - K082C=kare: ses Söyle sonucunun ürün yolundan geçer ([SoyleSonrasiOlcum.olc] + [SoyleSonrasiOlcum.oktavla]); kareler
 *    K082C_ONBELLEK dizinine yazılır (git dışı). Aday bağımsız; puanlama yok.
 *  - K082C=puan: önbellekteki karelerle [Scorer.evaluate] taban ve K082C_VARYANT (virgüllü) ayarlarıyla; ayrıca doğru eşte
 *    toptan kaydırma denetimi (K082C_KAYDIR, cent). Çıktı K082C_CIKTI dizinine kayıt başına JSON. Tablolar: scripts/k082c_ozet.py.
 *
 * K082C_KUME (virgüllü): egitim | disarida (testdata-ozel/insan-dogrusu-v1; test kümesi reddedilir) | gercek-egitim | gercek-dis
 * (testdata-ozel/ses içindeki tek partili kayıtlar; eser bazlı bölme ön-kayıt §2).
 */
class K082COlcumTest {
    private val sr = BasicPitch.SAMPLE_RATE
    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }
    private val ozel by lazy { listOfNotNull(System.getenv("K082C_OZEL")?.let(::File), File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok") }
    private val onbellek by lazy { File(System.getenv("K082C_ONBELLEK") ?: error("K082C_ONBELLEK gerekli")).apply { mkdirs() } }

    private fun bp(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    /** Ürün Söyle yolu kareleri (taban ölçüm; adaylar bunu değiştirmez). */
    private fun kareler(ses: FloatArray, line: VoiceLine, arka: List<Note>, obur: List<Note>): List<PitchSample> {
        val olcum = SoyleSonrasiOlcum.olc(ses, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici)
        val kl = bp(ses)
        return SoyleSonrasiOlcum.oktavla(olcum, line, obur, kl::kanit).kareler.sortedBy { it.timeSec }
    }

    private fun yaz(f: File, k: List<PitchSample>) {
        val g = File(f.path + ".yaz")
        DataOutputStream(g.outputStream().buffered()).use { o ->
            o.writeInt(k.size)
            for (p in k) { o.writeDouble(p.timeSec); o.writeDouble(p.midi ?: Double.NaN); o.writeBoolean(p.guvenilir); o.writeBoolean(p.kapandi); o.writeDouble(p.notaBasiSn ?: Double.NaN) }
        }
        check(g.renameTo(f))
    }

    private fun oku(f: File): List<PitchSample> = DataInputStream(f.inputStream().buffered()).use { d ->
        List(d.readInt()) { val t = d.readDouble(); val m = d.readDouble(); val g = d.readBoolean(); val k = d.readBoolean(); val nb = d.readDouble()
            PitchSample(t, m.takeIf { v -> !v.isNaN() }, g, k, nb.takeIf { v -> !v.isNaN() }) }
    }

    private val gercekEgitimEseri = "k_z_lc_klar_oldu_mu_1"

    private fun kumeler(): List<String> = (System.getenv("K082C_KUME") ?: error("K082C_KUME gerekli")).split(',').filter { it.isNotBlank() }.onEach {
        check(it in setOf("egitim", "disarida", "gercek-egitim", "gercek-dis")) { "K082C_KUME: $it (test kümesi bu ölçümde kullanılmaz)" }
    }

    private fun insanKayitlari(kume: String): List<File> =
        File(ozel, "insan-dogrusu-v1/$kume").listFiles { f -> File(f, "ses/etiket.json").exists() }!!.sortedBy { it.name }

    @Suppress("UNCHECKED_CAST")
    private fun gercekKayitlari(): List<Map<String, Any?>> =
        (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>

    @Test
    fun k082C() {
        when (System.getenv("K082C") ?: return) {
            "kare" -> for (k in kumeler()) if (k.startsWith("gercek")) gercekKare() else insanKare(k)
            "puan" -> for (k in kumeler()) if (k.startsWith("gercek")) gercekPuan(k) else insanPuan(k)
            else -> error("K082C: kare | puan")
        }
    }

    private fun insanKare(kume: String) {
        val kayitlar = insanKayitlari(kume)
        println("K082C kare $kume: ${kayitlar.size} kayıt")
        for (p in kayitlar) {
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            check(et["kume"] == kume) { "bölme uyuşmuyor: ${p.name}" }
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            @Suppress("UNCHECKED_CAST") val dosyalar = et["dosyalar"] as Map<String, String>
            for (v in listOf("temiz", "hatali")) {
                val f = File(onbellek, "$kume-${p.name}-$v.kare")
                if (f.exists()) continue
                yaz(f, kareler(GercekSesTest.coz(File(p, dosyalar.getValue(v))), line, arka, obur))
            }
            println("K082C kare $kume ${p.name}")
        }
    }

    /** Gerçek tek partili kayıtlar (K-082 A ile aynı seçim); eser + parti kimliği de önbelleğe (puan aşaması analiz yapmaz). */
    private fun gercekKare() {
        GercekSesTest.ortamAyarlari()
        for (k in gercekKayitlari()) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val f = File(onbellek, "gercek-$ad.kare")
            if (f.exists()) continue
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val o = KayitAnalizi.analiz(score, GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad")))
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) { println("K082C $ad atlandı"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val arka = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val obur = o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            File(onbellek, "gercek-$ad.eser.json").writeText(ScoreCodec.encode(o.eser))
            File(onbellek, "gercek-$ad.bilgi.json").writeText(Json.write(linkedMapOf("kayit" to ad, "eser" to eserAd, "parti" to line.id,
                "kume" to if (eserAd == gercekEgitimEseri) "gercek-egitim" else "gercek-dis")))
            yaz(f, kareler(ses, line, arka, obur))
            println("K082C kare gerçek $ad (${line.name}, eser $eserAd)")
        }
    }

    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }
    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }

    /** taban + K082C_VARYANT; en çok kayma eşlikli kayıtta [AkortKaymaAyar.ESLIKLI_EN_COK], aksi halde 45 (ön-kayıt §4). */
    private fun varyantlar(eslikli: Boolean): Map<String, ScoringSettings> {
        val taban = ScoringSettings()
        val enCok = if (eslikli) AkortKaymaAyar.ESLIKLI_EN_COK else taban.maxTuningCents
        return linkedMapOf("taban" to taban) + (System.getenv("K082C_VARYANT") ?: "").split(',').filter { it.isNotBlank() }
            // "-E0" (Ek 1, C2b): eşlikli kayıtta aday kapalı (taban)
            .associateWith { if (eslikli && it.endsWith("-E0")) taban else taban.copy(akortKaymasi = AkortKaymaAyar.adla(it, enCok)) }
    }

    private val kaydirmalar: List<Int> by lazy { (System.getenv("K082C_KAYDIR") ?: "-100,100,-50,50").split(',').filter { it.isNotBlank() }.map { it.trim().toInt() } }

    private class Puan(val v: Map<Note, Map<String, List<Any?>>>, val kayma: Map<String, List<Double?>?>)

    /** Aynı karelerle her varyant: nota → varyant → [değerlendirildi, doğruluk, merkez]. */
    private fun puanla(kareler: List<PitchSample>, line: VoiceLine, measures: List<Measure>, bit: Double, ayarlar: Map<String, ScoringSettings>, kisa: Boolean = false): Puan {
        val bas = measures.first().startSec
        val out = HashMap<Note, LinkedHashMap<String, List<Any?>>>()
        val kayma = LinkedHashMap<String, List<Double?>?>()
        for ((ad, a) in ayarlar) {
            val r = Scorer.evaluate(line, measures, kareler, a, bas, bit)
            kayma[ad] = r.akortKaymasi?.let { listOf(r1(it.basCent), r1(it.sonCent), r1(it.enBuyukCent)) }
            for (nr in r.notes) out.getOrPut(nr.note) { LinkedHashMap() }[ad] = if (kisa) listOf(nr.evaluated, r3(nr.accuracy)) else listOf(nr.evaluated, r3(nr.accuracy), r1(nr.medyanSapma))
        }
        return Puan(out, kayma)
    }

    /** Genel pes/tiz denetimi (ön-kayıt §3.5): kareler ölçüm zincirinden sonra toptan [c] cent kaydırılır. */
    private fun kaydir(kareler: List<PitchSample>, c: Int) = kareler.map { p -> p.midi?.let { p.copy(midi = it + c / 100.0) } ?: p }

    private fun cikti() = File(System.getenv("K082C_CIKTI") ?: error("K082C_CIKTI gerekli")).apply { mkdirs() }

    private fun insanPuan(kume: String) {
        val kayitlar = insanKayitlari(kume)
        println("K082C puan $kume: ${kayitlar.size} kayıt, varyant ${varyantlar(false).keys}")
        for (p in kayitlar) {
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            check(et["kume"] == kume) { "bölme uyuşmuyor: ${p.name}" }
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val bit = minOf(score.measures.last().endSec, (et["sure"] as Number).toDouble())
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sira = line.notes.withIndex().associate { (i, n) -> n to i } // etiket i ↔ nota i
            fun etiket(n: Note) = sira[n]?.let { etiketler.getOrNull(it) }
            @Suppress("UNCHECKED_CAST") val eslikli = (et["kosul"] as Map<String, Any?>)["eslik"] == true
            val ayarlar = varyantlar(eslikli)
            val es = linkedMapOf<String, Any?>()
            var kayma: Any? = null
            for (v in listOf("temiz", "hatali")) {
                val kareler = oku(File(onbellek, "$kume-${p.name}-$v.kare"))
                val sonuc = puanla(kareler, line, score.measures, bit, ayarlar)
                val kay = if (v == "temiz") kaydirmalar.associateWith { puanla(kaydir(kareler, it), line, score.measures, bit, ayarlar, kisa = true).v } else emptyMap()
                if (v == "temiz") kayma = sonuc.kayma
                es[v] = line.notes.filter { it.startSec < bit && etiket(it) != null }.sortedBy { it.startSec }.map { n ->
                    val e = etiket(n)
                    val m = linkedMapOf<String, Any?>("t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "hata" to e?.get("hata"), "v" to sonuc.v[n])
                    if (kay.isNotEmpty()) m["kaydir"] = kay.entries.associate { (c, s) -> "$c" to s[n] }
                    m
                }
            }
            File(cikti(), "$kume--${p.name}.json").writeText(Json.write(linkedMapOf("kayit" to p.name, "eser" to et["eser"], "kume" to kume,
                "parti" to et["parti_grubu"], "eslik" to eslikli, "kayma" to kayma, "notalar" to es)))
        }
        println("K082C puan $kume yazıldı")
    }

    private fun gercekPuan(kume: String) {
        val ayarlar = varyantlar(false) // gerçek tek sesli kayıtlar eşliksiz
        for (b in onbellek.listFiles { f -> f.name.startsWith("gercek-") && f.name.endsWith(".bilgi.json") }!!.sortedBy { it.name }) {
            @Suppress("UNCHECKED_CAST") val bilgi = Json.parse(b.readText()) as Map<String, Any?>
            if (bilgi["kume"] != kume) continue
            val ad = bilgi["kayit"] as String
            val eser = ScoreCodec.decode(File(onbellek, "gercek-$ad.eser.json").readText())
            val line = eser.lines.first { it.id == bilgi["parti"] }
            val kareler = oku(File(onbellek, "gercek-$ad.kare"))
            val hakemF = File(ozel, "hakem/$ad.json")
            @Suppress("UNCHECKED_CAST")
            val hk = if (hakemF.exists()) (Json.parse(hakemF.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> else emptyList()
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f ->
                ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>).map { (it["t"] as Number).toDouble() } } ?: emptyList()
            fun hakem(n: Note): String? = if (gun.any { abs(it - n.startSec) < 1e-3 }) "KAYIT_SAPMASI"
                else hk.firstOrNull { abs((it["t"] as Number).toDouble() - n.startSec) < 1e-3 }?.get("sinif") as String?
            val m = eser.measures
            val bit = m.last().endSec
            val sonuc = puanla(kareler, line, m, bit, ayarlar)
            val kay = kaydirmalar.associateWith { puanla(kaydir(kareler, it), line, m, bit, ayarlar, kisa = true).v }
            val notalar = line.notes.sortedBy { it.startSec }.map { n ->
                linkedMapOf("t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "hakem" to hakem(n), "v" to sonuc.v[n],
                    "kaydir" to kay.entries.associate { (c, s) -> "$c" to s[n] })
            }
            File(cikti(), "$kume--$ad.json").writeText(Json.write(linkedMapOf("kayit" to ad, "kume" to kume, "parti" to line.name, "eslik" to null,
                "kayma" to sonuc.kayma, "notalar" to linkedMapOf("temiz" to notalar))))
            println("K082C puan gerçek $ad (${line.name}) yazıldı")
        }
    }
}
