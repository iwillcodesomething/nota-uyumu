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
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow

/**
 * K-082 O (ön-kayıt docs/olcumler/k082-O-onkayit.md): Söyle SONUCUNDA oktav kararı kaynaklı haksız kırmızı. Yalnız ortam
 * değişkeniyle koşar (ağır iş; `scripts/agir_is.sh` altında).
 *
 *  - K082_O=gercek: testdata-ozel/ses içindeki tek partili gerçek kayıtlar (InsanDogrusuTeshisTest ile aynı seçim ve hakem).
 *    K082_O_HATA=1 ise doğru notalara oktav ve yarım ses hatası eklenir (GercekPuanTest'in WSOLA kaydırması; kayıt başına en
 *    çok 40 nota, 8'li gruplar) ve yakalama ölçülür.
 *  - K082_O=egitim | disarida: insan-dogrusu-v1 külliyatının o yarısı (K082_O_KOK ile başka kök); doğru eş (`temiz`) ve
 *    hatalı eş (`hatali`). Nota zamanı [KulliyatVeri.planliKesin] (i. etiket = i. nota).
 *
 * Zincir ürünle aynı: [SoyleSonrasiOlcum.olc] (X2Ayar.URUN) → [SoyleSonrasiOlcum.oktavla] → [Scorer.evaluate] (varsayılan
 * [ScoringSettings]). Ölçüm ve Basic Pitch kanıtı kayıt başına bir kez hesaplanır; K082_O_VARYANT (virgüllü
 * [OktavAyar.ayristir] adları) her varyantın oktav adımını aynı ölçümle yeniden koşar. Çıktı: K082_O_CIKTI dizinine
 * kayıt başına JSON (git dışı; scratchpad). Tablolar `scripts/k082_oktav.py`.
 */
class K082OktavTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    /** Kayıt başına Basic Pitch kanıtı; aynı nota aralığı varyantlar arasında bir kez hesaplanır. */
    private inner class Kanit(x: FloatArray) {
        private val kl: OktavKanitlayici
        private val bellek = HashMap<Pair<Double, Double>, OktavKarari.NotaKaniti?>()
        init {
            val zs = ZamanliSes(sr)
            var i = 0
            while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
            kl = OktavKanitlayici(bpModel, zs, calistirici = OlcumOnbellek.varsayilan.basicPitchCalistirici(bpModel))
        }
        fun kanit(t0: Double, t1: Double): OktavKarari.NotaKaniti? = bellek.getOrPut(t0 to t1) { kl.kanit(t0, t1) }
    }

    private val varyantlar: List<String> = System.getenv("K082_O_VARYANT")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

    @Test
    fun olc() {
        val kip = System.getenv("K082_O") ?: return
        val cikti = File(System.getenv("K082_O_CIKTI") ?: error("K082_O_CIKTI gerekli")).apply { mkdirs() }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")
        // Birden çok kip virgülle (ağır iş kilidi bir kez alınsın diye)
        for (k in kip.split(',')) when (k) {
            "gercek" -> gercek(ozel, cikti)
            "egitim", "disarida" -> sentetik(File(System.getenv("K082_O_KOK") ?: File(ozel, "insan-dogrusu-v1").path), k, cikti)
            else -> error("K082_O: $k (test kümesine bu testle dokunulmaz)")
        }
    }

    private fun gercek(ozel: File, cikti: File) {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val sec = System.getenv("K082_O_KAYIT")?.split(',')
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (sec != null && ad !in sec) continue
            val f = File(cikti, "gercek-$ad.json")
            if (f.exists()) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act)
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) { println("K082O $ad atlandı: ${o?.tur?.ad}"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val arka = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val obur = o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            val hakemF = File(ozel, "hakem/$ad.json")
            @Suppress("UNCHECKED_CAST")
            val hk = if (hakemF.exists()) (Json.parse(hakemF.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> else emptyList()
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { g ->
                ((Json.parse(g.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>).map { (it["t"] as Number).toDouble() } } ?: emptyList()
            fun hakem(n: Note): String? = if (gun.any { abs(it - n.startSec) < 1e-3 }) "KAYIT_SAPMASI"
                else hk.firstOrNull { abs((it["t"] as Number).toDouble() - n.startSec) < 1e-3 }?.get("sinif") as String?
            val t0 = System.nanoTime()
            val z = Zincir(ses, line, o.eser.measures, arka, obur)
            val dok = linkedMapOf<String, Any?>("kayit" to ad, "parti" to line.name, "eser" to eserAd, "es" to "gercek", "hakem_dosyasi" to hakemF.exists(),
                "notalar" to z.notalar({ n -> hakem(n) ?: "ETIKETSIZ" }, ayrinti = true))
            if (System.getenv("K082_O_HATA") == "1") dok["hata_ekleme"] = hataEkle(ad, ses, line, o.eser.measures, arka, obur, z) { n -> (hakem(n) ?: "UYUYOR") == "UYUYOR" }
            f.writeText(Json.write(dok))
            println("K082O gerçek $ad (${line.name}) %.0f sn".format((System.nanoTime() - t0) / 1e9))
        }
    }

    private fun sentetik(kok: File, kume: String, cikti: File) {
        val parcalar = File(kok, kume).listFiles { d -> d.isDirectory && File(d, "ses/etiket.json").exists() }!!.sortedBy { it.name }
            .let { l -> System.getenv("K082_O_SINIR")?.toIntOrNull()?.let { n -> List(minOf(n, l.size)) { i -> l[i * l.size / minOf(n, l.size)] } } ?: l }
        println("K082O $kume: ${parcalar.size} kayıt, varyant $varyantlar")
        val isler = parcalar.flatMap { p -> listOf("temiz", "hatali").map { p to it } }.filter { (p, es) -> !File(cikti, "$kume-${p.name}-$es.json").exists() }
        KulliyatVeri.paralelSirali(isler, { (p, es) ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val bilgi = KulliyatVeri.json(File(p, "bilgi.json"))
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val ses = GercekSesTest.coz(File(p, "ses").listFiles()!!.first { it.name.startsWith("$es.") }, sr)
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sira = line.notes.withIndex().associate { (i, nn) -> nn to i }
            // Doğru eşte bütün etiketli notalar doğru; hatalı eşte etiketin `hata` alanı (ör. "oktav:-1200"). Etiketsiz nota: söylenmedi.
            fun sinif(nn: Note): String = sira[nn]?.let { etiketler.getOrNull(it) }?.let { e -> if (es == "temiz" || e["hata"] == null) "UYUYOR" else e["hata"] as String } ?: "SOYLENMEDI"
            val z = Zincir(ses, line, score.measures, arka, obur, sure = (et["sure"] as Number).toDouble())
            linkedMapOf<String, Any?>("kayit" to p.name, "parti" to bilgi["grup"], "eser" to bilgi["eser"], "es" to es, "kosul" to bilgi["kosul"],
                "notalar" to z.notalar(::sinif, ayrinti = es == "temiz"))
        }) { (p, es), dok ->
            File(cikti, "$kume-${p.name}-$es.json").writeText(Json.write(dok))
            println("K082O $kume ${p.name} $es yazıldı")
        }
    }

    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }
    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }

    /** Bir kaydın ürün zinciri: ölçüm bir kez, oktav adımı taban + her varyant için. */
    private inner class Zincir(val ses: FloatArray, val line: VoiceLine, val measures: List<Measure>, arka: List<Note>, val obur: List<Note>, sure: Double = Double.MAX_VALUE) {
        val yollar = ArrayList<HedefliYol>()
        var swSonuc: SwiftF0Sonuc? = null
        private val onb = OlcumOnbellek.varsayilan.perdeKestirici
        val olcum: List<PitchSample> = SoyleSonrasiOlcum.olc(ses, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici,
            swiftF0 = PerdeKestirici { x, r -> swSonuc ?: onb.kestir(x, r).also { swSonuc = it } }, iz = { _, y -> yollar += y })
        val kanit = Kanit(ses)
        val bas = measures.first().startSec; val bit = minOf(measures.last().endSec, sure)
        val ayar = ScoringSettings()
        val taban: List<PitchSample> = SoyleSonrasiOlcum.oktavla(olcum, line, obur, kanit::kanit).kareler
        val tabanRap = Scorer.evaluate(line, measures, taban.sortedBy { it.timeSec }, ayar, bas, bit)
        val varyantRap: Map<String, PerformanceReport> = varyantlar.associateWith { v ->
            Scorer.evaluate(line, measures, SoyleSonrasiOlcum.oktavla(olcum, line, obur, kanit::kanit, oktavAyar = OktavAyar.ayristir(v),
                guven = swSonuc?.let { OktavAyar.guvenIslevi(it) }).kareler.sortedBy { it.timeSec }, ayar, bas, bit)
        }

        private fun ozet(r: NoteResult?): List<Any?>? = r?.let { listOf(it.evaluated, r3(it.accuracy), r1(it.medyanSapma), it.neden?.name) }

        fun notalar(sinif: (Note) -> String, ayrinti: Boolean): List<Map<String, Any?>> {
            val sonuc = tabanRap.notes.associateBy { it.note }
            val vs = varyantRap.mapValues { (_, r) -> r.notes.associateBy { it.note } }
            val sirali = line.notes.sortedBy { it.startSec }
            val swf = swSonuc
            return sirali.mapIndexedNotNull { i, n ->
                if (n.startSec >= bit) return@mapIndexedNotNull null
                val r = sonuc[n]
                val d = linkedMapOf<String, Any?>("i" to i, "t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "sinif" to sinif(n),
                    "onceki" to sirali.getOrNull(i - 1)?.let { listOf(it.midi, r3(it.endSec)) }, "sonraki" to sirali.getOrNull(i + 1)?.let { listOf(it.midi, r3(it.startSec)) },
                    "taban" to ozet(r), "kisa" to r?.kisaBirim, "birim" to r?.grup, "var" to vs.mapValues { (_, m) -> ozet(m[n]) })
                // Ayrıntı: oktav kararının gördüğü pencere ([bas, son)) ve çevresi; yalnız oktavla ilgisi olan notalarda
                val ix = olcum.indices.filter { olcum[it].timeSec >= n.startSec - 0.06 && olcum[it].timeSec < n.endSec + 0.06 }
                val uzak = ix.count { j -> olcum[j].midi?.let { abs(it - n.midi) * 100 > 500 } == true }
                val degisen = ix.count { j -> olcum[j].midi != taban[j].midi || olcum[j].guvenilir != taban[j].guvenilir }
                val kirmizi = r != null && r.evaluated && r.accuracy < 0.5
                d["uzak"] = uzak; d["degisen"] = degisen
                if (ayrinti && (uzak > 0 || degisen > 0 || kirmizi)) {
                    d["once"] = ix.map { j -> listOf(r3(olcum[j].timeSec), r1(olcum[j].midi?.let { it * 100 }), olcum[j].guvenilir, yollar.getOrNull(j)?.name) }
                    d["son"] = ix.map { j -> listOf(r1(taban[j].midi?.let { it * 100 }), taban[j].guvenilir) }
                    if (swf != null) d["sw"] = swf.zamanSn.indices.filter { swf.zamanSn[it] >= n.startSec - 0.06 && swf.zamanSn[it] < n.endSec + 0.06 }
                        .map { j -> listOf(r3(swf.zamanSn[j]), if (swf.hz[j] > 0) r1(Pitch.freqToMidi(swf.hz[j]) * 100) else null, r3(swf.guven[j])) }
                    // Basic Pitch: oktav kararının penceresinde ([bas, son)) perde başına ortalama olasılık (≥ 0,03 olanlar)
                    val b0 = n.startSec + minOf(0.2 * n.durationSec, 0.12); val b1 = n.endSec - 0.04
                    kanit.kanit(n.startSec, n.endSec)?.let { k ->
                        val fr = k.zaman.indices.filter { k.zaman[it] >= b0 && k.zaman[it] < b1 }
                        if (fr.isNotEmpty()) d["bp"] = (0 until 88).mapNotNull { p -> val v = fr.sumOf { k.olasilik[it][p].toDouble() } / fr.size; if (v >= 0.03) listOf(p + 21, r3(v)) else null }
                        d["bp_kare"] = fr.size
                    }
                }
                d
            }
        }
    }

    /**
     * Gerçek kayıtta hata ekleme (GercekPuanTest'in yöntemi, küçültülmüş): tabanda yeşil (doğruluk ≥ 0,999), hakemce doğru,
     * ≥ 0,25 sn notalardan tohumlu rastgele en çok 40'ı; 8'li gruplarla oktav (midi ≥ 60: −1200, değilse +1200) ve yarım ses
     * (+100 / −100 dönüşümlü) kaydırılır, bütün zincir yeniden koşar. Çıktı: [tür, t, midi, taban özeti, varyant özetleri].
     */
    private fun hataEkle(ad: String, ses: FloatArray, line: VoiceLine, measures: List<Measure>, arka: List<Note>, obur: List<Note>, z: Zincir, dogru: (Note) -> Boolean): List<List<Any?>> {
        val birimNotalari = z.tabanRap.notes.filter { it.grup >= 0 }.groupBy { it.grup }.mapValues { (_, l) -> l.map { it.note } }
        fun birimi(n: Note): List<Note> = z.tabanRap.notes.firstOrNull { it.note == n }?.grup?.takeIf { it >= 0 }?.let { birimNotalari[it] } ?: listOf(n)
        val adaylar = z.tabanRap.notes.filter { it.evaluated && it.accuracy >= 0.999 && dogru(it.note) }
            .distinctBy { if (it.grup >= 0) -1 - it.grup else it.note.chordGroup }.map { it.note }
            .filter { n -> birimi(n).let { b -> b.all(dogru) && b.last().endSec - b.first().startSec >= 0.25 } }
        val rnd = Random(ad.hashCode().toLong())
        val out = ArrayList<List<Any?>>()
        for (tur in listOf("oktav", "yarim")) {
            val secilen = adaylar.shuffled(rnd).take(minOf(40, adaylar.size))
            for (g in secilen.chunked(8)) {
                val y = ses.copyOf()
                g.forEachIndexed { k, n ->
                    val cent = if (tur == "oktav") (if (n.midi >= 60) -1200.0 else 1200.0) else if (k % 2 == 0) 100.0 else -100.0
                    for (u in birimi(n)) kaydir(y, u.startSec, u.endSec, cent)
                }
                val z2 = Zincir(y, line, measures, arka, obur)
                fun oz(r: NoteResult?): List<Any?>? = r?.let { listOf(it.evaluated, r3(it.accuracy), r1(it.medyanSapma), it.neden?.name) }
                for (n in g) out += listOf(tur, r3(n.startSec), n.midi, oz(z2.tabanRap.notes.firstOrNull { it.note == n }),
                    z2.varyantRap.mapValues { (_, r) -> oz(r.notes.firstOrNull { it.note == n }) })
            }
        }
        return out
    }

    /** [t0, t1) bölgesini süresini koruyarak [cent] kaydırır (WSOLA + yeniden örnekleme), kenarlar 15 ms geçişli (GercekPuanTest ile aynı). */
    private fun kaydir(x: FloatArray, t0: Double, t1: Double, cent: Double) {
        val s0 = (t0 * sr).toInt().coerceIn(0, x.size); val s1 = (t1 * sr).toInt().coerceIn(s0, x.size)
        if (s1 - s0 < sr / 20) return
        val pay = (0.05 * sr).toInt()
        val a = maxOf(0, s0 - pay); val b = minOf(x.size, s1 + pay)
        val seg = x.copyOfRange(a, b)
        val r = 2.0.pow(cent / 1200)
        val uzun = TimeStretch.stretch(seg, sr, 1 / r)
        val gecis = (0.015 * sr).toInt()
        for (i in s0 until s1) {
            val j = (i - a) * r
            val j0 = j.toInt(); val f = j - j0
            val v = if (j0 + 1 < uzun.size) uzun[j0].toDouble() * (1 - f) + uzun[j0 + 1].toDouble() * f else 0.0
            val w = minOf(1.0, (i - s0).toDouble() / gecis, (s1 - 1 - i).toDouble() / gecis)
            x[i] = (x[i] * (1 - w) + v * w).toFloat()
        }
    }
}
