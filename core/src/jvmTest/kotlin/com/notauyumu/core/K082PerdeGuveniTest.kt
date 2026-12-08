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
 * K-082 yöntem P (perde kestirim hatası; ön-kayıt `docs/olcumler/k082-P-onkayit.md`). Ölçüt testi; yalnız ortam
 * değişkeniyle koşar (ağır iş, `scripts/agir_is.sh`).
 *
 *  - K082P=gercek: testdata-ozel/ses içindeki tek partili gerçek kayıtlar (teşhisle aynı seçim, hakem sınıfları).
 *  - K082P=insan: testdata-ozel/insan-dogrusu-v1/<K082P_KUME> (egitim | disarida; test kümesine dokunulmaz),
 *    her kaydın doğru eşi (temiz) ve hata eşi (hatali).
 *
 * Kayıt başına ürün zinciri ([SoyleSonrasiOlcum.olc] X2Ayar.URUN + [SoyleSonrasiOlcum.oktavla] K-069) bir kez koşar; kare
 * özellikleri (dal, SwiftF0 güveni, kör YIN) K082P_ONBELLEK dizinine yazılır (git dışı). Sonra aynı karelerle taban ve
 * [PerdeGuveni] adayları ([ADAYLAR]) [Scorer.evaluate] ile puanlanır; nota başına sonuç K082P_CIKTI'ya. Tablolar
 * `scripts/k082_perde_guveni.py`.
 */
class K082PerdeGuveniTest {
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

    @Test
    fun perdeGuveniOlcum() {
        val kip = System.getenv("K082P") ?: return
        val cikti = File(System.getenv("K082P_CIKTI") ?: error("K082P_CIKTI gerekli")).apply { mkdirs() }
        val onb = File(System.getenv("K082P_ONBELLEK") ?: File(cikti, "onbellek").path).apply { mkdirs() }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")
        when (kip) {
            "gercek" -> gercek(ozel, cikti, onb)
            "insan" -> insan(ozel, cikti, onb)
            else -> error("K082P: $kip")
        }
    }

    private fun gercek(ozel: File, cikti: File, onb: File) {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act)
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) { println("K082P $ad atlandı"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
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
            val oz = ozellik(File(onb, "gercek-$ad.json")) { GercekSesTest.coz(File(ozel, "ses/$ad")) to Triple(line, arka, obur) }
            val sonuc = puanla(line, o.eser.measures, oz, Double.MAX_VALUE) { n -> listOf(hakem(n)) }
            sonuc["kayit"] = ad; sonuc["parti"] = line.name; sonuc["tur"] = "gercek"
            File(cikti, "gercek-$ad.json").writeText(Json.write(sonuc))
            println("K082P gercek $ad (${line.name}) yazıldı")
        }
    }

    private fun insan(ozel: File, cikti: File, onb: File) {
        val kume = System.getenv("K082P_KUME") ?: "egitim"
        require(kume == "egitim" || kume == "disarida") { "test kümesine dokunulmaz" }
        val kok = File(ozel, "insan-dogrusu-v1/$kume")
        val parcalar = kok.listFiles { f -> f.isDirectory && File(f, "nota.json").exists() }!!.sortedBy { it.name }
        val sinir = System.getenv("K082P_SINIR")?.toIntOrNull()
        for (p in if (sinir != null) parcalar.take(sinir) else parcalar) for (es in listOf("temiz", "hatali")) {
            val f = File(cikti, "insan-$kume-${p.name}-$es.json")
            if (f.exists() && System.getenv("K082P_YENIDEN") == null) continue
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val ham = KulliyatVeri.skor(p)
            val score = planliKesin(ham, et)
            val line = score.lines.first { it.id == et["parti"] }
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sira = line.notes.withIndex().associate { (i, nn) -> nn to i }
            @Suppress("UNCHECKED_CAST") val dosya = File(p, (et["dosyalar"] as Map<String, Any?>)[es] as String)
            val oz = ozellik(File(onb, "insan-$kume-${p.name}-$es.json")) { GercekSesTest.coz(dosya) to Triple(line, arka, obur) }
            val sonuc = puanla(line, score.measures, oz, (et["sure"] as Number).toDouble()) { n ->
                val e = sira[n]?.let { etiketler.getOrNull(it) }
                listOf(e?.get("midi"), e?.get("hata"), e?.get("hata_cent"), e?.get("merkez_cent"), e?.get("hizli"), e?.get("kisa"))
            }
            sonuc["kayit"] = p.name; sonuc["parti"] = et["parti_ad"]; sonuc["tur"] = "insan"; sonuc["es"] = es; sonuc["kume"] = kume
            sonuc["eser"] = et["eser"]; sonuc["kosul"] = et["kosul"]
            f.writeText(Json.write(sonuc))
            println("K082P insan $kume ${p.name} $es (${et["parti_ad"]}) yazıldı")
        }
    }

    /**
     * Ölçüm düzeltmesi (k082-P-onkayit.md Ek 1; k082-D 6949866 `KulliyatVeri.planliKesin` kopyası): yazılı zaman etiketteki
     * kesin plandan (plan_bas, plan_son; i. etiket = i. nota). `planli` tempo haritasını seyrek örneklediği için fermata ve
     * cümle sonlarında notayı 0,1–0,4 sn kaydırıyordu.
     */
    private fun planliKesin(score: Score, etiket: Map<String, Any?>): Score {
        val p = KulliyatVeri.planli(score, etiket)
        @Suppress("UNCHECKED_CAST") val en = etiket["notalar"] as List<Map<String, Any?>>
        if (en.isEmpty() || en.first()["plan_bas"] == null) return p
        val id = etiket["parti"]
        return p.copy(lines = p.lines.map { l ->
            if (l.id != id) l else l.copy(notes = l.notes.mapIndexed { i, n ->
                val e = en.getOrNull(i) ?: return@mapIndexed n
                val b = (e["plan_bas"] as Number).toDouble(); val s = (e["plan_son"] as Number).toDouble()
                require((e["midi"] as Number).toInt() == n.midi || e["hata"] != null) { "etiket/nota sırası uyuşmuyor: $i" }
                n.copy(startSec = b, durationSec = s - b)
            })
        })
    }

    /** Ürün zinciri + kare özellikleri; önbellekte varsa oradan. */
    private fun ozellik(f: File, hazirla: () -> Pair<FloatArray, Triple<VoiceLine, List<Note>, List<Note>>>): PerdeGuveni.Kareler {
        if (f.exists()) return PerdeGuveni.Kareler.coz(KulliyatVeri.json(f))
        val (ses, lao) = hazirla()
        val (line, arka, obur) = lao
        var swSonuc: SwiftF0Sonuc? = null
        val sw = PerdeKestirici { x, r -> swSonuc ?: SwiftF0.detect(x, r).also { swSonuc = it } }
        val yollar = ArrayList<HedefliYol>()
        val olcum = SoyleSonrasiOlcum.olc(ses, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici, swiftF0 = sw, iz = { _, y -> yollar += y })
        val kl = bp(ses)
        val kareler = SoyleSonrasiOlcum.oktavla(olcum, line, obur, kl::kanit).kareler
        check(kareler.size == olcum.size && yollar.size == olcum.size)
        val k = PerdeGuveni.Kareler.hesapla(kareler, olcum, yollar, ses, sr, swSonuc ?: SwiftF0.detect(ses, sr))
        f.writeText(Json.write(k.yaz()))
        return k
    }

    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }
    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }

    /** Taban + adaylar; nota başına [deg, acc, merkez] her ayar için. */
    private fun puanla(line: VoiceLine, measures: List<Measure>, oz: PerdeGuveni.Kareler, sure: Double, etiket: (Note) -> List<Any?>): LinkedHashMap<String, Any?> {
        val bas = measures.first().startSec; val bit = minOf(measures.last().endSec, sure)
        val ayarlar = linkedMapOf<String, PerdeGuveniAyar?>("taban" to null).apply { putAll(ADAYLAR) }
        val sonuc = ayarlar.mapValues { (_, a) ->
            val k = if (a == null) oz.kareler else PerdeGuveni.uygula(oz, a)
            Scorer.evaluate(line, measures, k.sortedBy { it.timeSec }, ScoringSettings(perdeGuveni = a), bas, bit).notes.associateBy { it.note }
        }
        // Nota başına kare özetleri (alt sınıf teşhisi için): notanın [bas, son) içindeki kareler
        val sirali = line.notes.sortedBy { it.startSec }
        val notalar = sirali.mapIndexed { i, n ->
            val kk = oz.indeksler(n.startSec, n.endSec)
            linkedMapOf(
                "i" to i, "t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "etiket" to etiket(n),
                "onceki" to sirali.getOrNull(i - 1)?.midi, "sonraki" to sirali.getOrNull(i + 1)?.midi,
                "r" to sonuc.mapValues { (_, m) -> m[n]?.let { listOf(it.evaluated, r3(it.accuracy), r1(it.medyanSapma)) } },
                "kare" to kk.map { j -> listOf(r3(oz.t[j]), r1(oz.m[j]?.let { it * 100 }), oz.g[j], oz.yol[j], r1(oz.m0[j]?.let { it * 100 }),
                    r1(oz.swm[j]?.let { it * 100 }), r3(oz.swg[j]), r1(oz.ym[j]?.let { it * 100 }), r3(oz.yg[j])) },
            )
        }
        return linkedMapOf("notalar" to notalar, "adaylar" to ayarlar.keys.toList())
    }

    companion object {
        /** Ön-kayıtlı adaylar (k082-P-onkayit.md §3); başka varyant denenmez. */
        val ADAYLAR: Map<String, PerdeGuveniAyar> = PerdeGuveniAyar.ONKAYIT
    }
}
