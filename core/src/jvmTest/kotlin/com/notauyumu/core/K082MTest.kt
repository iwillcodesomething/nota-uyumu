package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * K-082 yöntem M (haksız kırmızının ÖLÇER katmanındaki kaynağı; ön-kayıt `docs/olcumler/k082-M-onkayit.md`). Ölçüt testi;
 * yalnız ortam değişkeniyle koşar (ağır iş, `scripts/agir_is.sh`).
 *
 *  - K082M=teshis: yöntem P'nin çıktısı (K082M_P: nota sonuçları, K082M_PONB: ürün kareleri) + SwiftF0 adayları + öbür
 *    partilerin o anki perdeleri, kayıt başına K082M_CIKTI'ya (alt sınıf teşhisi `scripts/k082_m.py teshis`).
 *  - K082M=gercek | insan: ölçüm (aşağıda, [olcum]).
 */
class K082MTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }
    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }

    private class Kayit(val ad: String, val dosya: File, val line: VoiceLine, val arka: List<Note>, val obur: List<Note>,
                        val measures: List<Measure>, val sure: Double, val bilgi: Map<String, Any?>, val etiket: (Note) -> List<Any?>)

    private fun ozel(): File = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")

    /** Gerçek 5 tek partili kayıt (K082PerdeGuveniTest ile aynı seçim, hakem sınıfları). */
    private fun gercekKayitlar(ozel: File): List<Kayit> {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val out = ArrayList<Kayit>()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act)
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) continue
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
            out += Kayit("gercek-$ad", File(ozel, "ses/$ad"), line, arka, obur, o.eser.measures, Double.MAX_VALUE,
                linkedMapOf("kayit" to ad, "parti" to line.name, "tur" to "gercek")) { n -> listOf(hakem(n)) }
        }
        return out
    }

    /** İnsan doğrusu v1 (eğitim | disarida; test kümesine dokunulmaz), her kaydın doğru (temiz) ve hata (hatali) eşi. */
    private fun insanKayitlar(ozel: File, kume: String, esler: List<String>): List<Kayit> {
        require(kume == "egitim" || kume == "disarida") { "test kümesine dokunulmaz" }
        val kok = File(ozel, "insan-dogrusu-v1/$kume")
        val parcalar = kok.listFiles { f -> f.isDirectory && File(f, "nota.json").exists() }!!.sortedBy { it.name }
        val sinir = System.getenv("K082M_SINIR")?.toIntOrNull()
        val out = ArrayList<Kayit>()
        for (p in if (sinir != null) parcalar.take(sinir) else parcalar) for (es in esler) {
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sira = line.notes.withIndex().associate { (i, nn) -> nn to i }
            @Suppress("UNCHECKED_CAST") val dosya = File(p, (et["dosyalar"] as Map<String, Any?>)[es] as String)
            out += Kayit("insan-$kume-${p.name}-$es", dosya, line, arka, obur, score.measures, (et["sure"] as Number).toDouble(),
                linkedMapOf("kayit" to p.name, "parti" to et["parti_ad"], "tur" to "insan", "es" to es, "kume" to kume,
                    "eser" to et["eser"], "kosul" to et["kosul"])) { n ->
                val e = sira[n]?.let { etiketler.getOrNull(it) }
                listOf(e?.get("midi"), e?.get("hata"), e?.get("hata_cent"), e?.get("merkez_cent"), e?.get("hizli"), e?.get("kisa"))
            }
        }
        return out
    }

    /** SwiftF0 + adaylar (önbellek: K082M_ONBELLEK). */
    private fun adaylar(k: Kayit, onb: File, ses: () -> FloatArray): Pair<SwiftF0Sonuc, SwiftF0Adaylar> {
        val f = File(onb, "sw-${k.ad}.json")
        if (f.exists()) {
            val j = KulliyatVeri.json(f)
            @Suppress("UNCHECKED_CAST") fun d(a: String) = (j[a] as List<Any?>).map { (it as Number).toDouble() }.toDoubleArray()
            @Suppress("UNCHECKED_CAST") fun dd(a: String) = (j[a] as List<List<Any?>>).map { r -> r.map { (it as Number).toDouble() }.toDoubleArray() }.toTypedArray()
            return SwiftF0Sonuc(d("z"), d("hz"), d("g"), d("db")) to SwiftF0Adaylar(dd("ah"), dd("ap"))
        }
        val (s, a) = SwiftF0.detectAdayli(ses(), sr, ADAY_K)
        f.writeText(Json.write(linkedMapOf("z" to s.zamanSn.toList(), "hz" to s.hz.toList(), "g" to s.guven.toList(), "db" to s.duzeyDb.toList(),
            "ah" to a.hz.map { it.toList() }, "ap" to a.puan.map { it.toList() })))
        return s to a
    }

    private val bpModel by lazy {
        com.notauyumu.core.transcribe.OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    /** Basic Pitch nota olasılıkları (bütün kayıt; önbellek: K082M_ONBELLEK, 3 basamak). [zaman] kare zamanı (sn). */
    private class Bp(val zaman: DoubleArray, val not: Array<FloatArray>) {
        /** [t] anındaki karede yerel tepeler (olasılık ≥ [esik]): (midi, olasılık), olasılığa göre azalan. */
        fun tepeler(t: Double, esik: Double = 0.2): List<Pair<Int, Double>> {
            if (zaman.isEmpty()) return emptyList()
            var lo = 0; var hi = zaman.size - 1
            while (hi - lo > 1) { val m = (lo + hi) / 2; if (zaman[m] <= t) lo = m else hi = m }
            val i = if (abs(zaman[hi] - t) < abs(zaman[lo] - t)) hi else lo
            val r = not[i]
            return r.indices.filter { j -> r[j] >= esik && (j == 0 || r[j] >= r[j - 1]) && (j == r.size - 1 || r[j] > r[j + 1]) }
                .map { (it + BasicPitch.MIDI_OFFSET) to r[it].toDouble() }.sortedByDescending { it.second }
        }
    }

    private fun basicPitch(k: Kayit, onb: File, ses: () -> FloatArray): Bp {
        val f = File(onb, "bp-${k.ad}.json")
        if (f.exists()) {
            val j = KulliyatVeri.json(f)
            @Suppress("UNCHECKED_CAST")
            return Bp((j["z"] as List<Any?>).map { (it as Number).toDouble() }.toDoubleArray(),
                (j["n"] as List<List<Any?>>).map { r -> r.map { (it as Number).toFloat() }.toFloatArray() }.toTypedArray())
        }
        val act = BasicPitch.run(bpModel, ses())
        val z = DoubleArray(act.nFrames) { BasicPitch.frameToTime(it) }
        f.writeText(Json.write(linkedMapOf("z" to z.map { r3(it) }, "n" to act.note.map { r -> r.map { Math.round(it * 1000) / 1000.0 } })))
        return Bp(z, act.note)
    }

    @Test
    fun k082M() {
        val kip = System.getenv("K082M") ?: return
        val cikti = File(System.getenv("K082M_CIKTI") ?: error("K082M_CIKTI gerekli")).apply { mkdirs() }
        val onb = File(System.getenv("K082M_ONBELLEK") ?: File(cikti, "onbellek").path).apply { mkdirs() }
        val ozel = ozel()
        when (kip) {
            "teshis" -> teshis(ozel, cikti, onb)
            "gercek" -> olcum(gercekKayitlar(ozel), cikti, onb)
            "insan" -> olcum(insanKayitlar(ozel, System.getenv("K082M_KUME") ?: "egitim", listOf("temiz", "hatali")), cikti, onb)
            else -> error("K082M: $kip")
        }
    }

    /** Teşhis dökümü: P'nin nota sonuçları ve ürün kareleri + SwiftF0 adayları + öbür partiler. */
    private fun teshis(ozel: File, cikti: File, onb: File) {
        val pDir = File(System.getenv("K082M_P") ?: error("K082M_P gerekli"))
        val pOnb = File(System.getenv("K082M_PONB") ?: error("K082M_PONB gerekli"))
        val kume = System.getenv("K082M_KUME") ?: "egitim"
        val kayitlar = if (kume == "gercek") gercekKayitlar(ozel) else insanKayitlar(ozel, kume, listOf("temiz"))
        for (k in kayitlar) {
            val f = File(cikti, "teshis-${k.ad}.json")
            if (f.exists()) continue
            val pn = KulliyatVeri.json(File(pDir, "${k.ad}.json"))
            val oz = PerdeGuveni.Kareler.coz(KulliyatVeri.json(File(pOnb, "${k.ad}.json")))
            val sesB by lazy { GercekSesTest.coz(k.dosya) }
            val (sw, ad) = adaylar(k, onb) { sesB }
            val bp = basicPitch(k, onb) { sesB }
            val obur = k.obur.sortedBy { it.startSec }
            @Suppress("UNCHECKED_CAST") val pnot = pn["notalar"] as List<Map<String, Any?>>
            val sirali = k.line.notes.sortedBy { it.startSec }
            val notalar = sirali.mapIndexed { i, n ->
                val kk = oz.indeksler(n.startSec, n.endSec)
                val p = pnot[i]
                linkedMapOf(
                    "i" to i, "t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "etiket" to k.etiket(n),
                    "r" to (p["r"] as Map<*, *>)["taban"],
                    "obur" to obur.filter { it.startSec < n.endSec + 0.1 && it.endSec > n.startSec - 0.1 }.map { listOf(it.midi, r3(it.startSec), r3(it.endSec)) },
                    "kare" to kk.map { j ->
                        val s = Math.round(oz.t[j] / SwiftF0.KARE_SN).toInt().coerceIn(0, sw.size - 1)
                        listOf(r3(oz.t[j]), r1(oz.m[j]?.let { it * 100 }), oz.g[j], oz.yol[j], r3(sw.guven[s]), r1(sw.duzeyDb[s]),
                            ad.hz[s].map { r1(Pitch.freqToMidi(it) * 100) }, ad.puan[s].map { r3(it) },
                            bp.tepeler(oz.t[j]).map { listOf(it.first, r3(it.second)) })
                    },
                )
            }
            val sonuc = LinkedHashMap<String, Any?>(k.bilgi); sonuc["notalar"] = notalar
            f.writeText(Json.write(sonuc))
            println("K082M teşhis ${k.ad} yazıldı")
        }
    }

    /**
     * Ölçüm: kayıt başına taban (cokAday = null, ürün zinciri) ve [ADAYLAR] (K082M_ADAYLAR ile süzülür) aynı SwiftF0 ve
     * adaylarla; ürün zinciri [SoyleSonrasiOlcum.olc] X2Ayar.URUN → [SoyleSonrasiOlcum.oktavla] (K-069) → [Scorer.evaluate].
     * Nota başına [değerlendirildi, doğruluk, merkez] her ayar için; çıktı K082PerdeGuveniTest ile aynı biçim.
     */
    private fun olcum(kayitlar: List<Kayit>, cikti: File, onb: File) {
        val sec = System.getenv("K082M_ADAYLAR")?.split(",")?.toSet()
        val ayarlar = linkedMapOf<String, CokAdayAyar?>("taban" to null).apply { putAll(ADAYLAR.filterKeys { sec == null || it in sec }) }
        for (k in kayitlar) {
            val f = File(cikti, "${k.ad}.json")
            if (f.exists() && System.getenv("K082M_YENIDEN") == null) continue
            val ses = GercekSesTest.coz(k.dosya)
            val (sw, ad) = adaylar(k, onb) { ses }
            val bpT = if (ayarlar.values.any { it?.basicPitch == true }) basicPitch(k, onb) { ses } else null
            val ek: ((Int) -> List<Pair<Double, Double>>)? = bpT?.let { b -> { i: Int -> b.tepeler(sw.zamanSn[i], 0.0).map { it.first.toDouble() to it.second } } }
            val zs = ZamanliSes(sr)
            run { var i = 0; while (i < ses.size) { val b = minOf(ses.size, i + 512); zs.ekle(ses.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b } }
            val bpBellek = HashMap<Pair<Int, Int>, BasicPitch.Activations>()
            val kl = com.notauyumu.core.transcribe.OktavKanitlayici(bpModel, zs, calistirici = com.notauyumu.core.transcribe.BasicPitchCalistirici { x ->
                bpBellek.getOrPut(x.size to x.contentHashCode()) { BasicPitch.run(bpModel, x) } })
            val swK = PerdeKestirici { _, _ -> sw }
            val bas = k.measures.first().startSec; val bit = minOf(k.measures.last().endSec, k.sure)
            val degisen = LinkedHashMap<String, Int>()
            val sonuc = ayarlar.mapValues { (adi, a) ->
                val bpEk = if (a?.basicPitch == true) ek?.let { e -> { i: Int -> e(i).filter { it.second >= a.bpEsik }
                    .mapNotNull { (m, p) -> CokAday.incelt(ses, sr, sw.zamanSn[i], m)?.let { it to p * a.bpPuanKatsayi } } } } else null
                val olc = SoyleSonrasiOlcum.olc(ses, sr, k.line, k.arka, siniflandirici = com.notauyumu.core.kulliyat.SiniflandiriciKapi.siniflandirici,
                    swiftF0 = swK, cokAday = a, adaylar = ad, ekAday = bpEk)
                if (a != null) degisen[adi] = CokAday.sec(sw.sesliEsikle(X2Ayar.SESLI_ESIK), ad, a, bpEk).degisti
                val kar = SoyleSonrasiOlcum.oktavla(olc, k.line, k.obur, kl::kanit).kareler
                Scorer.evaluate(k.line, k.measures, kar.sortedBy { it.timeSec }, ScoringSettings(), bas, bit).notes.associateBy { it.note }
            }
            val notalar = k.line.notes.sortedBy { it.startSec }.mapIndexed { i, n ->
                linkedMapOf("i" to i, "t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "etiket" to k.etiket(n),
                    "r" to sonuc.mapValues { (_, m) -> m[n]?.let { listOf(it.evaluated, r3(it.accuracy), r1(it.medyanSapma)) } })
            }
            val j = LinkedHashMap<String, Any?>(k.bilgi); j["notalar"] = notalar; j["adaylar"] = ayarlar.keys.toList(); j["degisen_kare"] = degisen
            f.writeText(Json.write(j))
            println("K082M ${k.ad} yazıldı ${degisen}")
        }
    }

    companion object {
        /** Kare başına SwiftF0 aday sayısı. */
        const val ADAY_K = CokAday.K

        /** Ön-kayıtlı adaylar (k082-M-onkayit.md §3); başka varyant denenmez. */
        val ADAYLAR: Map<String, CokAdayAyar> = CokAdayAyar.ONKAYIT
    }
}
