package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.UrunKontrol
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
 * K-082 §5 teşhisi (GOREV-INSAN-DOGRUSU; ölçüt değil). Yalnız ortam değişkeniyle koşar; ürün kodunu değiştirmez.
 *
 *  - INSAN_TESHIS=gercek: testdata-ozel/ses içindeki tek partili gerçek kayıtlar (KayitAnalizi TEK_PARTI); çok sesli kayıtlar
 *    nedeniyle atlanır ve yazılır.
 *  - INSAN_TESHIS=sentetik: külliyatın (testdata-ozel/kulliyat, INSAN_TESHIS_KUME, varsayılan dev) doğru eşi (`temiz.wav`);
 *    INSAN_TESHIS_PARTI_BASI parti başına parça (varsayılan 12, ada göre sıralı, eşit aralıklı seçim).
 *
 * Her kayıt için üç ürün yolu aynı sesle koşar ve nota düzeyinde dökülür:
 *  1. Söyle sonucu: [SoyleSonrasiOlcum.olc] (X2Ayar.URUN: SwiftF0 + kapı) → [SoyleSonrasiOlcum.oktavla] (Basic Pitch, kör oktav)
 *     → [Scorer.evaluate] (varsayılan [ScoringSettings]); karar kareleri [Scorer.evaluate]'in `tani` geri çağrısından.
 *     Yalnız teşhis için aynı karelerle `vibratoOrtalama=true`, `portamentoPay=0.2/0.3` sonuçları da yazılır.
 *  2. Kontrol: [UrunKontrol.urun] (ürün motoru, varsayılan ayar) ham kayıt + yazılı notayla (INSAN_TESHIS_KONTROL=0 kapatır).
 *  3. Canlı gösterge: PracticeEngine.micLoop + SessionView.add'in kare kare taklidi (YIN 1024/512, güven 0,75, ortanca 5,
 *     [HedefliAkis], [TuningTracker], [Scorer.canliDerece]); gecikme 0 kabul edilir.
 *
 * Çıktı: INSAN_TESHIS_CIKTI dizinine kayıt başına JSON (git dışı; gerçek kayıttan türetilmiş sayısal döküm). Sınıflandırma ve
 * tablolar `scripts/insan_dogrusu_teshis.py`.
 */
class InsanDogrusuTeshisTest {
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
    fun insanDogrusuTeshis() {
        val kip = System.getenv("INSAN_TESHIS") ?: return
        val cikti = File(System.getenv("INSAN_TESHIS_CIKTI") ?: error("INSAN_TESHIS_CIKTI gerekli")).apply { mkdirs() }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")
        when (kip) {
            "gercek" -> gercek(ozel, cikti)
            "sentetik" -> sentetik(cikti)
            else -> error("INSAN_TESHIS: $kip")
        }
    }

    private fun gercek(ozel: File, cikti: File) {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val sec = System.getenv("INSAN_TESHIS_KAYIT")?.split(',')
        val atlanan = ArrayList<Map<String, Any?>>()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (sec != null && ad !in sec) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act)
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) {
                println("INSAN $ad atlandı: ${o?.tur?.ad}, notada olmayan %${((o?.aciklanmayan ?: 0.0) * 100).toInt()}")
                atlanan += linkedMapOf("kayit" to ad, "tur" to o?.tur?.ad, "aciklanmayan" to o?.aciklanmayan); continue
            }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val arka = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val obur = o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            // Hakem (GercekPuanTest #65'in yazdığı): sınıf notanın başlangıç zamanıyla eşlenir
            val hakemF = File(ozel, "hakem/$ad.json")
            @Suppress("UNCHECKED_CAST")
            val hk = if (hakemF.exists()) (Json.parse(hakemF.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> else emptyList()
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f ->
                ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>).map { (it["t"] as Number).toDouble() } } ?: emptyList()
            fun hakem(n: Note): String? = if (gun.any { abs(it - n.startSec) < 1e-3 }) "KAYIT_SAPMASI"
                else hk.firstOrNull { abs((it["t"] as Number).toDouble() - n.startSec) < 1e-3 }?.get("sinif") as String?
            val dok = dokum(ses, line, o.eser.measures, arka, obur, ::hakem, kontrolEser = score, eserId = eserAd)
            dok["kayit"] = ad; dok["parti"] = line.name; dok["eser"] = eserAd; dok["tempo"] = k["tempo"]
            dok["hakem_dosyasi"] = hakemF.exists(); dok["hakem_n"] = hk.size
            File(cikti, "gercek-$ad.json").writeText(Json.write(dok))
            println("INSAN $ad (${line.name}) yazıldı: hakem eşleşen ${dok["hakem_eslesen"]}/${hk.size}")
        }
        File(cikti, "gercek-atlanan.json").writeText(Json.write(mapOf("atlanan" to atlanan)))
    }

    private fun sentetik(cikti: File) {
        val kok = KulliyatVeri.kok() ?: error("külliyat yok")
        val kume = System.getenv("INSAN_TESHIS_KUME") ?: "dev"
        val n = System.getenv("INSAN_TESHIS_PARTI_BASI")?.toIntOrNull() ?: 12
        val hepsi = KulliyatVeri.parcalar(kok, kume).filter { File(it, "ses/etiket.json").exists() && File(it, "ses/temiz.wav").exists() }.sortedBy { it.name }
        val partiye = hepsi.groupBy { (KulliyatVeri.json(File(it, "ses/etiket.json"))["parti_ad"] as String).substringBefore(' ') }
        val secilen = partiye.toSortedMap().flatMap { (_, l) -> if (l.size <= n) l else List(n) { i -> l[i * l.size / n] } }
        println("INSAN sentetik: ${hepsi.size} parça, seçilen ${secilen.size} (${partiye.mapValues { it.value.size }})")
        for (p in secilen) {
            val f = File(cikti, "sentetik-${p.name}.json")
            if (f.exists()) continue
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val ham = KulliyatVeri.skor(p)
            val score = KulliyatVeri.planli(ham, et)
            val line = score.lines.first { it.id == et["parti"] }
            val ses = KulliyatVeri.wav(File(p, "ses/temiz.wav"))
            val arka = AltParti.arkaPlanNotalari(score, line)
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sira = line.notes.withIndex().associate { (i, nn) -> nn to i }
            // Sentetikte doğru cevap üretimden: doğru eşte bütün notalar doğru; hatalı eşte hata eklenecek notalar ayrıca işaretli
            fun sinif(nn: Note): String? = sira[nn]?.let { etiketler.getOrNull(it) }?.let { e -> if (e["hata"] == null) "UYUYOR" else "HATA_ESI" }
            val dok = dokum(ses, line, score.measures, arka, obur, ::sinif, kontrolEser = ham, eserId = p.name, sure = (et["sure"] as Number).toDouble())
            dok["kayit"] = p.name; dok["parti"] = et["parti_ad"]; dok["sarkici"] = et["sarkici"]; dok["ortam"] = et["ortam"]
            dok["etiket"] = line.notes.indices.map { i -> etiketler.getOrNull(i)?.let { e -> listOf(e["bas"], e["son"], e["merkez_cent"], e["kayma_cent"], e["dogal_cent"], e["hata"]) } }
            f.writeText(Json.write(dok))
            println("INSAN sentetik ${p.name} ${et["parti_ad"]} yazıldı")
        }
    }

    private fun r3(x: Double?): Double? = x?.let { Math.round(it * 1000) / 1000.0 }
    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }

    /** Üç ürün yolu + kör SwiftF0; nota başına döküm. */
    private fun dokum(ses: FloatArray, line: VoiceLine, measures: List<Measure>, arka: List<Note>, obur: List<Note>, sinif: (Note) -> String?,
                      kontrolEser: Score?, eserId: String, sure: Double = Double.MAX_VALUE): LinkedHashMap<String, Any?> {
        // Kör SwiftF0 (ürün zinciriyle aynı sonuç: sarmalayıcı tek kez hesaplar)
        var swSonuc: SwiftF0Sonuc? = null
        val sw = PerdeKestirici { x, r -> swSonuc ?: SwiftF0.detect(x, r).also { swSonuc = it } }
        val olcum = SoyleSonrasiOlcum.olc(ses, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici, swiftF0 = sw)
        val kl = bp(ses)
        val kareler = SoyleSonrasiOlcum.oktavla(olcum, line, obur, kl::kanit).kareler.sortedBy { it.timeSec }
        val bas = measures.first().startSec; val bit = minOf(measures.last().endSec, sure)
        val birimKare = HashMap<Note, List<List<Any?>>>()
        val birimAsama = HashMap<Note, String>()
        val ayar = ScoringSettings()
        val rap = Scorer.evaluate(line, measures, kareler, ayar, bas, bit, tani = { bt ->
            val k = bt.kareler.map { listOf(r3(it.t), r1(it.midi?.let { m -> m * 100 }), it.guvenilir, it.kapandi, r1(it.sapma), it.rubato) }
            bt.notalar.forEach { birimKare[it] = k; birimAsama[it] = bt.asama.name }
        })
        val varyant = linkedMapOf(
            "vibOrt" to ayar.copy(vibratoOrtalama = true), "porta02" to ayar.copy(portamentoPay = 0.2), "porta03" to ayar.copy(portamentoPay = 0.3),
            "vibOrt_porta02" to ayar.copy(vibratoOrtalama = true, portamentoPay = 0.2),
        ).mapValues { (_, a) -> Scorer.evaluate(line, measures, kareler, a, bas, bit).notes.associateBy { it.note } }
        val sonuc = rap.notes.associateBy { it.note }
        val swf = swSonuc ?: SwiftF0.detect(ses, sr)
        // Kontrol (ürün motoru)
        // Kontrol: ürün motoru; ayrıca YALNIZ teşhis için eşlik kapısı kapalı (gerçek kayıtta eşlik algısı bütün notaları gri
        // yaparsa altındaki perde/ritim kararını görmek için)
        fun kontrolDok(motor: com.notauyumu.core.kontrol.KontrolMotoru) = runCatching {
            val t0 = System.nanoTime()
            val s = motor.kontrolEt(KontrolGirdisi(ses, sr, kontrolEser!!, eserId, line.id)) { _, _ -> }
            println("INSAN kontrol %.1f sn, yer ${s.yer}, eşlik ${s.eslikNedeniyleGuvenilmez}".format((System.nanoTime() - t0) / 1e9))
            linkedMapOf("yer" to s.yer.toString(), "eslik" to s.eslikNedeniyleGuvenilmez,
                "hatalar" to s.hatalar.map { listOf(it.tur.name, r3(it.kayitBasSn), r3(it.kayitSonSn), it.notaIndeksleri, r1(it.miktarCent), r1(it.miktarMs)) },
                "notalar" to s.notalar.map { listOf(it.notaIndeksi, it.yaziliMidi, r3(it.kayitBasSn), r3(it.kayitSonSn), it.durum.name, r1(it.sapmaCent), r1(it.zamanSapmaMs), it.griNeden?.name) })
        }.getOrElse { e -> println("INSAN kontrol hata: $e"); linkedMapOf("hata" to e.toString()) }
        val kontrolAcik = kontrolEser != null && System.getenv("INSAN_TESHIS_KONTROL") != "0"
        val kontrol = if (kontrolAcik) kontrolDok(UrunKontrol.urun()) else null
        val kontrolEsliksiz = if (kontrolAcik && kontrol?.get("eslik") == true)
            kontrolDok(UrunKontrol.motor(com.notauyumu.core.kontrol.KontrolAyari().motorAyari().copy(eslikEsik = Double.POSITIVE_INFINITY))) else null
        // Canlı gösterge
        val canli = canli(ses, line, arka)
        val sirali = line.notes.sortedBy { it.startSec }
        var eslesen = 0
        val notalar = sirali.mapIndexed { i, n ->
            val r = sonuc[n]
            val hs = sinif(n)
            if (hs != null) eslesen++
            val olc = measures.firstOrNull { it.index == n.measureIndex }
            val bpm = olc?.let { m -> if (m.beats.size >= 1) 60.0 * m.beats.size / (m.endSec - m.startSec) else null }
            val ix = swf.zamanSn.indices.filter { swf.zamanSn[it] >= n.startSec - 0.15 && swf.zamanSn[it] < n.endSec + 0.15 }
            linkedMapOf(
                "i" to i, "t" to r3(n.startSec), "sure" to r3(n.durationSec), "midi" to n.midi, "olcu" to n.measureIndex, "grup_akor" to n.chordGroup,
                "bpm" to r1(bpm), "hakem" to hs, "lyric" to (n.lyric != null),
                "onceki" to sirali.getOrNull(i - 1)?.let { listOf(it.midi, r3(it.startSec), r3(it.endSec)) },
                "sonraki" to sirali.getOrNull(i + 1)?.let { listOf(it.midi, r3(it.startSec), r3(it.endSec)) },
                "deg" to r?.evaluated, "acc" to r?.accuracy?.let { r3(it) }, "merkez" to r1(r?.medyanSapma), "ort" to r1(r?.meanCents), "sesli" to r?.voicedRatio?.let { r3(it) },
                "neden" to r?.neden?.name, "kisa" to r?.kisaBirim, "birim" to r?.grup, "hizGuv" to r?.hizalamaGuvensiz, "asama" to birimAsama[n],
                "var" to varyant.mapValues { (_, m) -> m[n]?.let { listOf(it.evaluated, r3(it.accuracy), r1(it.medyanSapma)) } },
                "kare" to birimKare[n],
                "sw" to ix.map { j -> listOf(r3(swf.zamanSn[j]), if (swf.hz[j] > 0) r1(Pitch.freqToMidi(swf.hz[j]) * 100) else null, r3(swf.guven[j])) },
            )
        }
        return linkedMapOf("notalar" to notalar, "hakem_eslesen" to eslesen, "egilim" to rap.tendencyCents, "kontrol" to kontrol, "kontrol_eslik_kapali" to kontrolEsliksiz, "canli" to canli)
    }

    /** PracticeEngine.micLoop + SessionView.add taklidi (22 050 Hz analiz; gecikme 0). Kare: [t, gösterilen midi×100, derece, akort ofseti, HedefliAkis dalı, ortanca süzülmüş YIN midi×100]. */
    private fun canli(x: FloatArray, line: VoiceLine, arka: List<Note>): List<List<Any?>> {
        val pencere = 1024; val adim = 512
        val yin = YinDetector(sr, pencere)
        val sm = MedianSmoother(5)
        val akis = HedefliAkis(sr, line, arka)
        val ayar = ScoringSettings.toleransla(25.0)
        val tuning = TuningTracker(maxCents = ayar.maxTuningCents, kabulCent = ayar.akortKabulCent)
        val w = FloatArray(pencere)
        val windowSec = pencere.toDouble() / sr
        val out = ArrayList<List<Any?>>()
        var i = 0
        while (i + adim <= x.size) {
            System.arraycopy(w, adim, w, 0, pencere - adim)
            for (j in 0 until adim) w[pencere - adim + j] = x[i + j]
            i += adim
            akis.ekle(w.copyOfRange(pencere - adim, pencere))
            val res = yin.detect(w)
            val midi = if (res.freq > 0 && res.confidence > 0.75) Pitch.freqToMidi(res.freq) else null
            val s = sm.push(midi)
            val t = i.toDouble() / sr - windowSec / 2
            val p = akis.karar(t, s)
            val targets = Scorer.targetsAt(line, p.timeSec)
            val m0 = p.midi
            if (ayar.adaptTuning && m0 != null && targets.isNotEmpty())
                tuning.push(p.timeSec, targets.map { Pitch.centsOff(m0, it.midi, ayar.forgiveOctave) }.minBy { abs(it) })
            val off = if (ayar.adaptTuning) tuning.offset() else 0.0
            val g = Scorer.canliDerece(p.midi, targets, ayar, off)
            if (targets.isEmpty() && m0 == null) continue
            out += listOf(r3(p.timeSec), r1(m0?.let { it * 100 }), g.name[0].toString(), r1(off), akis.sonYol.name, r1(s?.let { it * 100 }))
        }
        return out
    }
}
