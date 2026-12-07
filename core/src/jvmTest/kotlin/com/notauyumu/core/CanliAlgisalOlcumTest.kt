package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.siniflandirici.LojistikKapi
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * K-082 yöntem D ölçümü (ön-kayıt docs/olcumler/k082-D-onkayit.md; ölçüt değil, döküm). Yalnız CANLI_D ile koşar:
 *  - CANLI_D=sentetik: testdata-ozel/insan-dogrusu-v1/<CANLI_D_KUME> (egitim | disarida; test koşulmaz), temiz + hatali eş.
 *  - CANLI_D=gercek: testdata-ozel/ses'teki tek partili kayıtlar (teşhisle aynı seçim), CANLI_D_KAYIT ile süzülür.
 * Canlı taklit [InsanDogrusuTeshisTest]'teki ile aynı (YIN 1024/512, 22 050 Hz, güven 0,75, ortanca 5, [HedefliAkis],
 * [TuningTracker]); aynı kareler taban ([Scorer.canliDerece]) ve her adayla ([CanliGosterge]) derecelendirilir.
 * EK 1 (ön-kayıt): girdi zincirleri YIN (taban), SW (sonuç zincirinin ölçüm adımı, kapısız: HedefliOlcer SWIFTF0) ve SWK
 * (SW + X2 kapısının nedensel karşılığı); her girdide taban gösterge ve adaylar. Ayrıca nota başına Söyle sonucu (ürün
 * zinciri, çelişki oranı için) ve girdi başına JVM işlem süresi. CANLI_D_GIRDI ile süzülür (varsayılan hepsi).
 * Çıktı CANLI_D_CIKTI'ya (git dışı). Sayım: scripts/k082_d_olc.py.
 */
class CanliAlgisalOlcumTest {
    private val sr = BasicPitch.SAMPLE_RATE

    companion object {
        /** Ön-kayıt §2: 12 aday (H 200) + yedek 12 (H 250). Ad: W<ms>-X<c>-O<0|1>-H<ms>. */
        val ADAYLAR: Map<String, CanliAlgisalAyar> = buildMap {
            for (h in listOf(200, 250)) for (w in listOf(150, 200, 250)) for (x in listOf(50, 80)) for (o in listOf(1, 0))
                put("W$w-X$x-O$o-H$h", CanliAlgisalAyar(pencereSn = w / 1000.0, histerezisSn = h / 1000.0, sabitYayilimCent = x.toDouble(), oktavKarari = o == 1))
            // Ön-kayıt EK 2: G (geçiş payı) × Hokt (oktav histerezisi); X50, O1 sabit. Ad: W<ms>-H<ms>-G<ms>-K<ms>.
            for (h in listOf(200, 250)) for (w in listOf(150, 200)) for (g in listOf(0, 150, 300)) for (k in listOf(0, 500)) {
                if (g == 0 && k == 0) continue
                put("W$w-H$h-G$g-K$k", CanliAlgisalAyar(pencereSn = w / 1000.0, histerezisSn = h / 1000.0, gecisSn = g / 1000.0, oktavHisterezisSn = k / 1000.0))
            }
        }
    }

    @Test
    fun canliAlgisalOlcum() {
        val kip = System.getenv("CANLI_D") ?: return
        val cikti = File(System.getenv("CANLI_D_CIKTI") ?: error("CANLI_D_CIKTI gerekli")).apply { mkdirs() }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: error("testdata-ozel yok")
        val adaylar = System.getenv("CANLI_D_ADAY")?.split(',')?.associateWith { ADAYLAR.getValue(it) } ?: ADAYLAR
        when (kip) {
            "sentetik" -> sentetik(File(ozel, "insan-dogrusu-v1"), cikti, adaylar)
            "gercek" -> gercek(ozel, cikti, adaylar)
            else -> error("CANLI_D: $kip")
        }
    }

    private fun sentetik(kok: File, cikti: File, adaylar: Map<String, CanliAlgisalAyar>) {
        val kume = System.getenv("CANLI_D_KUME") ?: error("CANLI_D_KUME gerekli (egitim | disarida)")
        require(kume == "egitim" || kume == "disarida") { "test kümesine dokunulmaz" }
        for (p in KulliyatVeri.parcalar(kok, kume)) {
            val f = File(cikti, "sentetik-$kume-${p.name}.json")
            if (f.exists()) continue
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planliKesin(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val arka = AltParti.arkaPlanNotalari(score, line)
            @Suppress("UNCHECKED_CAST") val dosyalar = et["dosyalar"] as Map<String, String>
            val dok = linkedMapOf<String, Any?>("kayit" to p.name, "eser" to et["eser"], "parti" to et["parti_ad"], "kume" to kume,
                "notalar" to line.notes.map { listOf(r3(it.startSec), r3(it.durationSec), it.midi) })
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            val bas = score.measures.first().startSec; val bit = minOf(score.measures.last().endSec, (et["sure"] as Number).toDouble())
            for (es in listOf("temiz", "hatali")) dok[es] = hepsi(GercekSesTest.coz(File(p, dosyalar.getValue(es))), line, score.measures, arka, obur, bas, bit, adaylar)
            f.writeText(Json.write(dok))
            println("CANLI_D sentetik $kume ${p.name} yazıldı")
        }
    }

    private fun gercek(ozel: File, cikti: File, adaylar: Map<String, CanliAlgisalAyar>) {
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val sec = System.getenv("CANLI_D_KAYIT")?.split(',')
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (sec != null && ad !in sec) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val o = KayitAnalizi.analiz(score, GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad")))
            if (o == null || o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) { println("CANLI_D $ad atlandı"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val arka = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val hakemF = File(ozel, "hakem/$ad.json")
            @Suppress("UNCHECKED_CAST")
            val hk = if (hakemF.exists()) (Json.parse(hakemF.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>> else emptyList()
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f ->
                ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>).map { (it["t"] as Number).toDouble() } } ?: emptyList()
            fun hakem(n: Note): String? = if (gun.any { abs(it - n.startSec) < 1e-3 }) "KAYIT_SAPMASI"
                else hk.firstOrNull { abs((it["t"] as Number).toDouble() - n.startSec) < 1e-3 }?.get("sinif") as String?
            val dok = linkedMapOf<String, Any?>("kayit" to ad, "eser" to eserAd, "parti" to line.name,
                "notalar" to line.notes.sortedBy { it.startSec }.map { listOf(r3(it.startSec), r3(it.durationSec), it.midi, hakem(it)) },
                "temiz" to hepsi(GercekSesTest.coz(File(ozel, "ses/$ad")), line, o.eser.measures, arka,
                    o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes },
                    o.eser.measures.first().startSec, o.eser.measures.last().endSec, adaylar))
            File(cikti, "gercek-$ad.json").writeText(Json.write(dok))
            println("CANLI_D gerçek $ad (${line.name}) yazıldı")
        }
    }

    private fun r3(x: Double): Double = Math.round(x * 1000) / 1000.0
    private fun r1(x: Double?): Double? = x?.let { Math.round(it * 10) / 10.0 }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun bp(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    /**
     * Bir kaydın bütün dökümü: girdi başına canlı kareler ([canli]), girdi başına JVM süresi (ms; kare perdesi + kapı) ve nota
     * başına Söyle sonucu ([sonuc]: yazılı başlangıç, değerlendirildi mi, doğruluk; ürün zinciri, teşhisle aynı).
     */
    private fun hepsi(x: FloatArray, line: VoiceLine, measures: List<Measure>, arka: List<Note>, obur: List<Note>, bas: Double, bit: Double,
                      adaylar: Map<String, CanliAlgisalAyar>): Map<String, Any?> {
        val girdiler = System.getenv("CANLI_D_GIRDI")?.split(',') ?: listOf("YIN", "SW", "SWK")
        var swSonuc: SwiftF0Sonuc? = null
        var swMs = 0.0
        fun sw(): SwiftF0Sonuc = swSonuc ?: run { val t0 = System.nanoTime(); SwiftF0.detect(x, sr).also { swMs = (System.nanoTime() - t0) / 1e6; swSonuc = it } }
        val out = linkedMapOf<String, Any?>("sure_sn" to r3(x.size.toDouble() / sr))
        val cpu = linkedMapOf<String, Double>()
        for (g in girdiler) {
            val t0 = System.nanoTime()
            val kareler: List<PitchSample> = when (g) {
                "YIN" -> yinKareleri(x, line, arka)
                "SW", "SWK" -> {
                    val s = sw().sesliEsikle(X2Ayar.SESLI_ESIK)
                    val kapi = if (g == "SWK") nedenselKapi(SiniflandiriciKapi.siniflandirici.pencerePuanlari(x, sr, LojistikKapi.VARSAYILAN), X2Ayar.KAPI_ESIK) else null
                    HedefliOlcer(sr, line, arka, 0.0, SoyleSonrasiOlcum.CALAN_HARMONIK, PerdeKaynagi.SWIFTF0, kapi, null, s).olc(x)
                }
                else -> error("CANLI_D_GIRDI: $g")
            }
            cpu[g] = r1((System.nanoTime() - t0) / 1e6 + if (g != "YIN") swMs else 0.0)!!
            out[g] = canli(kareler, line, adaylar)
        }
        out["cpu_ms"] = cpu
        out["sonuc"] = if (System.getenv("CANLI_D_SONUC") == "0") null else sonuc(x, line, measures, arka, obur, bas, bit, sw())
        return out
    }

    /** Söyle sonucu (ürün zinciri: X2Ayar.URUN ölçüm + kapı, Basic Pitch kör oktav, varsayılan Scorer); nota başına [t, değ, doğruluk]. */
    private fun sonuc(x: FloatArray, line: VoiceLine, measures: List<Measure>, arka: List<Note>, obur: List<Note>, bas: Double, bit: Double,
                      swf: SwiftF0Sonuc): List<List<Any?>> {
        val sw = PerdeKestirici { _, _ -> swf }
        val olcum = SoyleSonrasiOlcum.olc(x, sr, line, arka, siniflandirici = SiniflandiriciKapi.siniflandirici, swiftF0 = sw)
        val kl = bp(x)
        val kareler = SoyleSonrasiOlcum.oktavla(olcum, line, obur, kl::kanit).kareler.sortedBy { it.timeSec }
        val rap = Scorer.evaluate(line, measures, kareler, ScoringSettings(), bas, bit)
        return rap.notes.sortedBy { it.note.startSec }.map { listOf(r3(it.note.startSec), it.evaluated, r3(it.accuracy)) }
    }

    /**
     * X2 kapısının nedensel karşılığı (ön-kayıt EK 1, SWK): kare t için yalnız bitişi ≤ t + SwiftF0 akış gecikmesi olan en son
     * pencerenin puanı (DIZI kuralı dizinin sonunu beklediği için canlıda yok). Hiç pencere yoksa yabancı değil.
     */
    private fun nedenselKapi(p: com.notauyumu.core.siniflandirici.PencerePuanlari, esik: Double): KareKapisi {
        val yarim = com.notauyumu.core.siniflandirici.SesTuruSiniflandirici.PENCERE_SN / 2
        val ileri = SwiftF0.GECIKME_MS / 1000
        return KareKapisi { t ->
            var j = -1
            for (k in 0 until p.sayi) if (p.merkezSn[k] + yarim <= t + ileri + 1e-9) j = k else break
            j >= 0 && p.puan[j] < esik
        }
    }

    /** Bugünkü canlı (PracticeEngine.micLoop + SessionView.add taklidi; teşhisle aynı): YIN 1024/512, güven 0,75, ortanca 5, HedefliAkis. */
    private fun yinKareleri(x: FloatArray, line: VoiceLine, arka: List<Note>): List<PitchSample> {
        val pencere = 1024; val adim = 512
        val yin = YinDetector(sr, pencere)
        val sm = MedianSmoother(5)
        val akis = HedefliAkis(sr, line, arka)
        val w = FloatArray(pencere)
        val windowSec = pencere.toDouble() / sr
        val out = ArrayList<PitchSample>()
        var i = 0
        while (i + adim <= x.size) {
            System.arraycopy(w, adim, w, 0, pencere - adim)
            for (j in 0 until adim) w[pencere - adim + j] = x[i + j]
            i += adim
            akis.ekle(w.copyOfRange(pencere - adim, pencere))
            val res = yin.detect(w)
            val midi = if (res.freq > 0 && res.confidence > 0.75) Pitch.freqToMidi(res.freq) else null
            out += akis.karar(i.toDouble() / sr - windowSec / 2, sm.push(midi))
        }
        return out
    }

    /**
     * Kareler: {"t": [...], "m": [midi×100 | null], "taban": "HNMS…", "<aday>": "HNMS…"} (derecenin ilk harfi).
     * Akort ofseti tabandaki gibi [TuningTracker]'dan (adaydan bağımsız). Kapının yabancı dediği kare ölçümsüz (gri).
     */
    private fun canli(kareler: List<PitchSample>, line: VoiceLine, adaylar: Map<String, CanliAlgisalAyar>): Map<String, Any?> {
        val ayar = ScoringSettings.toleransla(25.0)
        val tuning = TuningTracker(maxCents = ayar.maxTuningCents, kabulCent = ayar.akortKabulCent)
        val taban = CanliGosterge(ayar)
        val gos = adaylar.mapValues { (_, a) -> CanliGosterge(ayar.copy(canliAlgisal = a)) }
        val sirali = line.notes.sortedBy { it.startSec }
        val ts = ArrayList<Double>(); val ms = ArrayList<Double?>()
        val dizi = (listOf("taban") + gos.keys).associateWith { StringBuilder() }
        for (p in kareler) {
            val targets = Scorer.targetsAt(line, p.timeSec)
            val m0 = p.midi
            if (ayar.adaptTuning && m0 != null && targets.isNotEmpty())
                tuning.push(p.timeSec, targets.map { Pitch.centsOff(m0, it.midi, ayar.forgiveOctave) }.minBy { abs(it) })
            val off = if (ayar.adaptTuning) tuning.offset() else 0.0
            val g0 = taban.derece(p.timeSec, m0, targets, off)
            check(g0 == Scorer.canliDerece(m0, targets, ayar, off))
            val bitis = targets.maxOfOrNull { it.endSec }
            val sonraki = if (bitis == null) emptyList() else sirali.firstOrNull { it.startSec >= bitis - 1e-6 }?.let { n -> sirali.filter { abs(it.startSec - n.startSec) < 1e-6 } } ?: emptyList()
            val gs = gos.mapValues { (_, g) -> g.derece(p.timeSec, m0, targets, off, sonraki) }
            if (targets.isEmpty() && m0 == null) continue
            ts += r3(p.timeSec); ms += m0?.let { r1(it * 100) }
            dizi.getValue("taban").append(g0.name[0])
            for ((ad, g) in gs) dizi.getValue(ad).append(g.name[0])
        }
        return linkedMapOf<String, Any?>("t" to ts, "m" to ms) + dizi.mapValues { it.value.toString() }
    }
}
