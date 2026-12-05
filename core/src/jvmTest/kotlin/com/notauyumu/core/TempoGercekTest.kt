package com.notauyumu.core

import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.After
import org.junit.Test
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Ek görev 3 §3 (DoD 4): tempo haritasının gerçek kayıtta nota başlangıç hatası. Yerel; GERCEK_SES=1 ve
 * GercekSesTest'in önbellekleri (skor, etkinlik, ses-analiz.json) gerekir.
 *
 * Doğru cevap (nota başlangıçları) iki bağımsız yöntemle bulunur ve yalnız ikisinin uyuştuğu anlar sayılır:
 *  A) spektral akı (STFT 1024 / 128 örnek adım, log büyüklüğün pozitif farkı, yerel medyan eşiği, tepe seçimi),
 *  B) perde izi (YIN, 5,8 ms adım): sesin başladığı ya da perdenin ≥ 60 cent değiştiği ve 40 ms sürdüğü an.
 * A'nın tepesi, B'nin bir başlangıcı 50 ms içindeyse doğru cevaptır (zamanı A'nınki: akı daha keskin). Uygulamanın
 * hiçbir parçası (Basic Pitch, hizalama) doğru cevapta kullanılmaz.
 *
 * Bölümler (her kayıtta): tempo haritasından düz tempolu 4 ölçü, yavaşlama/hızlanma içeren bölüm, fermata/duraklama ve
 * ardından 2 ölçü. Hata: doğru cevaptaki her başlangıca en yakın nota başlangıcı (kayıtta bulunan partiler).
 * Sonuç: testdata-ozel/cikti/tempo-gercek.json; görsel inceleme için bölüm başına spektrogram + işaretler (PNG).
 */
class TempoGercekTest {
    @After fun yerelHizalamaSifirla() { com.notauyumu.core.align.ScoreAligner.yerelHizalama = true }
    private val sr = BasicPitch.SAMPLE_RATE
    private val adim = 128
    private val CAPRAZ_TOL = 0.05
    private val PENCERE = System.getenv("TEMPO_PENCERE")?.toDoubleOrNull() ?: 1.0

    @Test
    fun gercekKayittaTempoHaritasiHatasi() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val analiz = File(GercekSesTest.cikti(ozel), "ses-analiz.json").takeIf { it.exists() } ?: return
        val yalniz = System.getenv("GERCEK_KAYIT")?.split(',')?.map { it.trim() }?.toSet()
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(analiz.readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val gorsel = File(System.getenv("TEMPO_CIKTI") ?: GercekSesTest.cikti(ozel).path, "tempo").apply { mkdirs() }
        GercekSesTest.ortamAyarlari()
        System.getenv("PENCERE")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.refineWindow = it }
        System.getenv("TEPE")?.toFloatOrNull()?.let { com.notauyumu.core.align.ScoreAligner.refineMinPeak = it }
        val toplu = ArrayList<Double>(); val topluTek = ArrayList<Double>(); val topluCok = ArrayList<Double>()
        val topluBaskin = ArrayList<Double>(); val topluOto = ArrayList<Double>()
        val sonuc = ArrayList<Map<String, Any?>>()
        val ortak = ArrayList<OrtakKayit>(); val bitirler = ArrayList<() -> Unit>()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (yalniz != null && ad !in yalniz) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val es = KayitAnalizi.eslesme(score, act) ?: continue
            val o0 = KayitAnalizi.analiz(score, act, es = es) ?: continue
            val partiler = o0.partiler.toSet().ifEmpty { score.lines.map { it.id }.toSet() }
            // Öne çıkarılmış partili çalışma kaydında bütün partiler duyulur
            val duyulan = if (o0.tur == KayitAnalizi.Tur.TUTTI_VURGULU) score.lines.filter { (o0.uyum[it.id] ?: 0.0) >= KayitAnalizi.VAR }.map { it.id }.toSet() else partiler
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            // G7 A4 (NMF=1): tutti ve piyanolu kayıtta NMF ile ayrılmış partilerin başlangıçlarıyla ikinci inceltme; süre ölçülür
            val tekParti0 = o0.tur == KayitAnalizi.Tur.TEK_PARTI || o0.tur == KayitAnalizi.Tur.BIRKAC_PARTI
            val o = if (System.getenv("NMF") == "1" && !tekParti0) {
                System.getenv("NMF_ESIK")?.toDoubleOrNull()?.let { com.notauyumu.core.align.ScoreAligner.nmfEsik = it }
                System.getenv("NMF_TOLERANS")?.toDoubleOrNull()?.let { com.notauyumu.core.align.NmfAyirma.tolerans = it }
                val t0 = System.nanoTime()
                val b = com.notauyumu.core.align.NmfAyirma.baslangiclar(ses, sr, o0.eser.copy(lines = o0.eser.lines.filter { it.id in duyulan || it.accompaniment }))
                val yeni = o0.copy(eser = com.notauyumu.core.align.ScoreAligner.nmfIncelt(o0.eser, b))
                val sn = (System.nanoTime() - t0) / 1e9; val dk = ses.size.toDouble() / sr / 60
                println("NMF-SURE $ad: %.1f sn, kayıt %.2f dk, 4 dk için %.1f sn (JVM)".format(sn, dk, sn / dk * 4))
                yeni
            } else if (System.getenv("AYIRMA_X4B") == "1" && !tekParti0) {
                // K-066: X4 (B) ayırmasıyla parti başına ayrılmış sinyalde Basic Pitch + nota başı inceltme (AyirmaX4b)
                val t0 = System.nanoTime()
                val acik = score.formaGoreAc(es.donusteTekrar)
                val serbest = com.notauyumu.core.align.ScoreAligner.tempoSerbest(acik).let { f -> acik.measures.filterIndexed { i, _ -> f[i] }.map { it.label }.toSet() }
                val model = listOf("../app/src/main/assets/basic-pitch/nmp.onnx", "app/src/main/assets/basic-pitch/nmp.onnx").map(::File).first { it.exists() }
                val ay = com.notauyumu.core.transcribe.OrtBasicPitchModel(model.readBytes()).use { m ->
                    AyirmaX4b.incelt(ses, sr, o0.eser, duyulan, serbest, { x -> OlcumOnbellek.varsayilan.basicPitch(x) { BasicPitch.run(m, x) } })
                }
                val sn = (System.nanoTime() - t0) / 1e9; val dk = ses.size.toDouble() / sr / 60
                println("AYIRMA-SURE $ad: %.1f sn, kayıt %.2f dk, partiler ${ay.ayrilmis.entries.joinToString(" ") { (id, h) -> "$id(baskın=${h.atlandi}, dB=${h.baskinlikDb?.let { "%.2f".format(it) }}, boş=${h.bosNota}/${h.nota})" }}".format(sn, dk))
                o0.copy(eser = ay.eser)
            } else o0
            val (aki, akiTepe) = spektralAki(ses, 0.06)
            val zayifTepe = spektralAki(ses, 0.015).second.toDoubleArray()
            // B) Notaya özgü enerji yükselişi: notanın temel frekansı ve 3 harmoniğindeki enerjinin ani artışı.
            // A) ile 30 ms içinde uyuşan adaylar nota sırasına uydurulur (TempoOlcum.eslestir); arama penceresi
            // uygulamanın nota zamanının ±PENCERE sn'si (kaçırma eşiği 300 ms'nin üstünde: kaçırmalar görünür kalır).
            val spek = Spektrum(ses)
            // EK görev 4 (kuyruk): büyük hatalı notaların incelemesinde (TEMPOKARAR) tek partili kayıtlarda 71 notanın 38'inde
            // notanın perdesi yalnız uygulamanın zamanında baskındı, yalnız doğru cevapta baskın olan 4'tü: kuyruğun çoğu doğru
            // cevap yönteminin hatasıydı (aday, notanın perdesinin hiç baskın olmadığı bir yükselişti). Aday, girişten sonraki
            // kısa aralıkta notanın perdesi komşu perdelerden (±1..7 yarım ses) baskın değilse kabul edilmez.
            // Uygulamanın zamanı kullanılmaz (yanlılık yok).
            val hakemSpek = Hakem(ses, sr)
            fun baskin(midi: Int, t0: Double, t1: Double): Double {
                val y = hakemSpek.belirginlik(midi, t0, t1)
                val e = (-7..7).filter { it != 0 }.maxOf { hakemSpek.belirginlik(midi + it, t0, t1) }
                return if (e > 0) y / e else 0.0
            }
            val baskinlikSarti = System.getenv("TEMPO_BASKIN") != "0"
            val dogruNota = HashMap<Note, Double>()
            var notaSayisi = 0
            // G5 T9: nota durumları (otomatik uzlaşma, uyuşmazlık, perde baskınlığıyla elenen) ve elle etiketler
            val durum = LinkedHashMap<String, String>()
            val notaAnahtar = HashMap<Note, String>()
            val adayKayit = LinkedHashMap<String, Map<String, Any?>>()
            // G7 A5: TEMPO_ETIKET_DIZIN ile başka etiket dizini (ortak testdata-ozel/dogru/ değişmeden denemek için)
            val etiketDosya = File(System.getenv("TEMPO_ETIKET_DIZIN")?.let(::File) ?: File(ozel, "dogru/tempo-etiket"), "$ad.json")
            @Suppress("UNCHECKED_CAST")
            val etiketler: Map<String, Map<String, Any?>> = if (etiketDosya.exists()) ((Json.parse(etiketDosya.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>)
                .associateBy { it["anahtar"] as String } else emptyMap()
            val perde = PerdeGucu(spek)
            // Kayıtta duyulan bütün notalar (perde yükselişini başka bir partinin aynı perdeli notası da verebilir)
            val duyulanNotalar = o.eser.lines.filter { it.id in duyulan }.flatMap { l -> l.notes.distinctBy { it.chordGroup } }
            for (l in o.eser.lines.filter { it.id in duyulan }) {
                val notalar = l.notes.distinctBy { it.chordGroup }.sortedBy { it.startSec }
                notaSayisi += notalar.size
                val adaylar = notalar.mapIndexed { i, n ->
                    val anahtar = "${l.id}#$i"; notaAnahtar[n] = anahtar
                    // Kök neden (systematic-debugging, Bisiklet Bas görseli): bağlı söylenen notanın kendi girişi perdeye özgü
                    // yükseliş vermez, aynı perdeli bir sonraki notanın (nefesten sonra) girişi verir ve ona atanırdı. Pencere,
                    // aynı perdeli en yakın komşu notaya olan uzaklığın yarısıyla sınırlanır: bir aday iki aynı perdeli notaya ait olamaz.
                    // EK görev 4 (kuyruk, TEMPODETAY incelemesi): çok partili kayıtta yükseliş başka bir partinin aynı perdeli
                    // (ya da 2. harmoniği bu perdeye düşen, bir oktav pes) notasından da gelir; komşu bütün duyulan partilerde aranır.
                    val komsu = TempoOlcum.komsuUzaklik(n, if (System.getenv("TEMPO_TEK_HAT") == "1") notalar else duyulanNotalar)
                    val w = minOf(PENCERE, komsu / 2)
                    // Üç bağımsız yöntem (GOREV-3-EK §1.2, G5 T9): A spektral akı tepesi, B perdeye özgü enerji yükselişi,
                    // C perde (f0) geçişi: önceki notanın perdesinden bu notanın perdesine geçiş ya da sessizlikten sonra bu
                    // perdenin belirmesi. Legato geçişte A ve B tepki vermez, C verir. İki yöntemin 30 ms içinde uyuştuğu an kabul.
                    val a0 = n.startSec - w; val a1 = n.startSec + w
                    val aA = zayifTepe.filter { it in a0..a1 }
                    val aB = spek.yukselis(n.midi, a0, a1).map { (t, g) -> TempoOlcum.Aday(t, g) }
                    val onceki = notalar.getOrNull(i - 1)
                    val aC = perde.gecis(n.midi, onceki?.takeIf { it.midi != n.midi && n.startSec - it.endSec < 0.08 }?.midi, a0, a1)
                    val u = TempoOlcum.uzlas(aA, aB, aC)
                    val ub = if (!baskinlikSarti) u else u.filter { baskin(n.midi, it.t + 0.02, it.t + n.durationSec.coerceIn(0.08, 0.3)) >= 1.0 }
                    // Tek belirgin aday yoksa nota belirsizdir: uygulamanın zamanına yakınlık seçim ölçütü değildir (yanlılık olmasın)
                    val enb = ub.maxOfOrNull { it.guc } ?: 0.0
                    val tek = if (ub.count { it.guc >= 0.6 * enb } == 1) ub.filter { it.guc >= 0.6 * enb } else emptyList()
                    durum[anahtar] = when {
                        tek.isNotEmpty() -> "otomatik"
                        u.isNotEmpty() && ub.isEmpty() -> "baskinlik"
                        aA.isEmpty() && aB.isEmpty() && aC.isEmpty() -> "aday-yok"
                        else -> "uyusmazlik"
                    }
                    adayKayit[anahtar] = linkedMapOf("anahtar" to anahtar, "parti" to l.name, "midi" to n.midi, "perde" to Pitch.name(n.midi), "onceki" to onceki?.let { Pitch.name(it.midi) }, "oncekiMidi" to onceki?.midi,
                        "uyg" to n.startSec, "sure" to n.durationSec, "olcu" to o.eser.measures.getOrNull(n.measureIndex - 1)?.label, "durum" to durum[anahtar],
                        "A" to aA, "B" to aB.map { it.t }, "C" to aC.map { it.t }, "uzlasma" to u.map { it.t })
                    tek
                }
                TempoOlcum.eslestir(adaylar).forEachIndexed { i, t -> if (t != null) dogruNota[notalar[i]] = t }
                // Sıraya uymadığı için eşleştirmede düşen otomatik aday: uyuşmazlık sayılır
                notalar.forEach { n -> val k = notaAnahtar.getValue(n); if (durum[k] == "otomatik" && n !in dogruNota) durum[k] = "uyusmazlik" }
                if (System.getenv("TEMPO_DETAY") == "1") {
                    // Notanın perdesi o aralıkta baskın mı: yazılı perdenin harmonik toplamı / ±1..7 yarım sesteki en büyüğü
                    var uygHakli = 0; var dogruHakli = 0; var ikisi = 0; var hicbiri = 0
                    for (n in notalar) {
                        val t = dogruNota[n] ?: continue
                        if (abs(n.startSec - t) < 0.3) continue
                        val d = minOf(n.durationSec, 0.3).coerceAtLeast(0.08)
                        val bu = baskin(n.midi, n.startSec + 0.02, n.startSec + d); val bd = baskin(n.midi, t + 0.02, t + d)
                        when { bu >= 1.0 && bd >= 1.0 -> ikisi++; bu >= 1.0 -> uygHakli++; bd >= 1.0 -> dogruHakli++; else -> hicbiri++ }
                    }
                    println("TEMPOKARAR $ad ${l.name.take(10)}: büyük hatalı notalarda perde baskın olan an — yalnız uygulamanın zamanında $uygHakli, yalnız doğru cevapta $dogruHakli, ikisinde $ikisi, hiçbirinde $hicbiri")
                }
                if (System.getenv("TEMPO_DETAY") == "1") {
                    // İnceleme: büyük hatalı notaların komşuları ve bütün yükseliş adayları (pencere ±1,5 sn)
                    for ((i, n) in notalar.withIndex()) {
                        val t = dogruNota[n] ?: continue
                        if (abs(n.startSec - t) < 0.3) continue
                        val c = spek.yukselis(n.midi, n.startSec - 1.5, n.startSec + 1.5).joinToString(" ") { (x, g) -> "%.2f/%.1f".format(x, g) }
                        val kom = (maxOf(0, i - 2)..minOf(notalar.size - 1, i + 2)).joinToString(" ") { j -> "${if (j == i) "*" else ""}${Pitch.name(notalar[j].midi)}@%.2f-%.2f".format(notalar[j].startSec, notalar[j].endSec) }
                        println("TEMPODETAY $ad ${l.name.take(8)} ölçü ${o.eser.measures.getOrNull(n.measureIndex - 1)?.label} uyg=%.2f doğru=%.2f hata=%+.0f ms | komşular: $kom | adaylar: $c".format(n.startSec, t, (n.startSec - t) * 1000))
                    }
                }
            }
            // G5 T9: elle (görselle) karara bağlanan notalar. Etiket: kayıttaki başlangıç (sn) ya da null (belirsiz, ölçüme girmez).
            val elle = HashMap<Note, Double>(); val elleBaskin = HashMap<Note, Double>(); var elleBelirsiz = 0; var elleBaskinBelirsiz = 0; var bagDevam = 0
            for ((n, k) in notaAnahtar) {
                val e = etiketler[k] ?: continue
                if ((e["midi"] as? Number)?.toInt() != n.midi) continue
                val t = (e["t"] as? Number)?.toDouble()
                val bas = e["kaynak"] == "baskinlik"
                // G7 A5: neden = "bag": notada önceki notaya bağlı (OMR bağı okumuyor), kayıtta atak yok; başlangıcı olmayan nota
                if (t == null && e["neden"] == "bag") { bagDevam++; dogruNota.remove(n); continue }
                if (t == null) { if (bas) elleBaskinBelirsiz++ else elleBelirsiz++; dogruNota.remove(n); continue }
                (if (bas) elleBaskin else elle)[n] = t
                dogruNota[n] = t
            }
            // G6 T9: istatistikler bütün kayıtların doğru başlangıçları çapraz doğrulandıktan sonra ([caprazDogrula])
            val anahtarNota = notaAnahtar.entries.associate { it.value to it.key }
            ortak += OrtakKayit(ad, eserAd, BasicPitch.frameToTime(act.nFrames - 1), o.eser.measures.joinToString(",") { it.label },
                anahtarNota, dogruNota, (elle.keys + elleBaskin.keys).toSet())
            bitirler += {
            // G6 T7: hakem incelemesi için doğru başlangıçların dökümü (nota, müzik zamanı q, uygulamanın ve doğru zaman)
            System.getenv("TEMPO_DOKUM")?.let { d -> dokum(File(d), ad, score, es, o, dogruNota) }
            // Örneklem (sabit tohum): uyuşmazlıklardan 30, baskınlıkla elenenlerden 10; görsel inceleme için adaylarıyla yazılır
            val rnd = java.util.Random(ad.hashCode().toLong())
            fun orneklem(d: String, k: Int) = durum.filter { it.value == d }.keys.toMutableList().also { java.util.Collections.shuffle(it, rnd) }.take(k)
            val ornek = orneklem("uyusmazlik", 30).map { it to "uyusmazlik" } + orneklem("baskinlik", 10).map { it to "baskinlik" }
            System.getenv("TEMPO_ORNEK_DIZIN")?.let { d ->
                File(d).mkdirs()
                File(d, "ornek-$ad.json").writeText(Json.write(mapOf("kayit" to ad, "notalar" to ornek.map { (k, kay) ->
                    val dk = adayKayit.getValue(k)
                    val t0 = (dk["uyg"] as Double) - 1.0; val t1 = (dk["uyg"] as Double) + 1.0
                    val komsular = o.eser.lines.filter { it.id in duyulan }.flatMap { it.notes }.filter { it.endSec > t0 && it.startSec < t1 }.map { listOf(it.midi, it.startSec, it.durationSec) }
                    dk + mapOf("kaynak" to kay, "komsular" to komsular)
                })))
            }
            // G7 A5: kayıttaki bütün notalar adaylarıyla ve son doğru başlangıçla (elle etiketleme için; git dışı)
            System.getenv("TEMPO_TUM_DIZIN")?.let { d ->
                File(d).mkdirs()
                val anahtarNota = notaAnahtar.entries.associate { it.value to it.key }
                File(d, "tum-$ad.json").writeText(Json.write(mapOf("kayit" to ad, "notalar" to adayKayit.values.map { dk ->
                    dk + mapOf("dogru" to anahtarNota[dk["anahtar"]]?.let { dogruNota[it] }, "elle" to (etiketler[dk["anahtar"]] != null))
                })))
            }
            val sayim = durum.values.groupingBy { it }.eachCount()
            println("TEMPO-DURUM $ad: $sayim; elle: uyuşmazlık ${elle.size} (+$elleBelirsiz belirsiz), baskınlık ${elleBaskin.size} (+$elleBaskinBelirsiz belirsiz)")
            fun hataIst(m: Map<Note, Double>) = TempoOlcum.istatistik(m.map { (n, t) -> abs(n.startSec - t) * 1000 })
            val bolumler = TempoOlcum.bolumSec(o.eser) + ("tum" to o.eser.measures.indices)
            val tekParti = o.tur == KayitAnalizi.Tur.TEK_PARTI || o.tur == KayitAnalizi.Tur.BIRKAC_PARTI
            val bs = ArrayList<Map<String, Any?>>()
            for ((tur, aralik) in bolumler) {
                val t0 = o.eser.measures[aralik.first].startSec; val t1 = o.eser.measures[aralik.last].endSec
                val d = dogruNota.entries.filter { it.key.startSec in t0..t1 }
                // İşaretli hata: uygulamanın zamanı − doğru zaman (ms); kırpılmaz, atılmaz
                val isaretli = d.map { (n, t) -> (n.startSec - t) * 1000 }
                val hatalar = isaretli.map { abs(it) }
                val sonra = if (tur == "fermata") {
                    val s0 = o.eser.measures.getOrNull(aralik.first + 2)?.startSec ?: t1
                    d.filter { it.key.startSec >= s0 }.map { (n, t) -> abs(n.startSec - t) * 1000 }
                } else null
                val ist = TempoOlcum.istatistik(hatalar)
                val etiket = TempoOlcum.etiket(o.eser, aralik)
                bs += linkedMapOf("tur" to tur, "olcu" to etiket, "bas" to t0, "bit" to t1) + ist +
                    linkedMapOf("isaretliMedyan" to TempoOlcum.yuzde(isaretli, 0.5), "fermataSonrasiMedyan" to sonra?.let { TempoOlcum.yuzde(it, 0.5) },
                        "fermataSonrasiN" to sonra?.size, "hatalar" to hatalar)
                println("TEMPO $ad $tur ölçü $etiket: n=${hatalar.size} medyan=%.0f ms %%95=%.0f ms kaçırma=%%%.1f ≤50ms=%%%.0f".format(
                    TempoOlcum.yuzde(hatalar, 0.5), TempoOlcum.yuzde(hatalar, 0.95), 100.0 * hatalar.count { it > 300 } / maxOf(1, hatalar.size),
                    100.0 * hatalar.count { it <= 50 } / maxOf(1, hatalar.size)) + (sonra?.let { " fermata sonrası medyan=%.0f ms (n=${it.size})".format(TempoOlcum.yuzde(it, 0.5)) } ?: ""))
                if (tur == "tum") { toplu += hatalar; (if (tekParti) topluTek else topluCok) += hatalar }
            }
            // İnceleme: en büyük 6 hatanın çevresi (spektrogram + işaretler), yalnız testdata-ozel'e
            val notaBas = o.eser.lines.filter { it.id in duyulan }.flatMap { l -> l.notes.map { it.startSec } }.sorted().toDoubleArray()
            dogruNota.entries.sortedByDescending { abs(it.key.startSec - it.value) }.take(6).forEachIndexed { i, (n, t) ->
                resim(File(gorsel, "${ad.substringBeforeLast('.')}-buyuk$i.png"), ses, minOf(n.startSec, t) - 1.0, maxOf(n.startSec, t) + 1.0, aki, akiTepe, emptyList(), listOf(t), notaBas)
            }
            val belirsiz = 1.0 - dogruNota.size.toDouble() / maxOf(1, notaSayisi)
            println("TEMPO $ad doğru başlangıç ${dogruNota.size}/$notaSayisi nota (belirsiz %${"%.0f".format(belirsiz * 100)})")
            sonuc += linkedMapOf("kayit" to ad, "eser" to eserAd, "tur" to o.tur.ad, "tekParti" to tekParti,
                "akiTepe" to akiTepe.size, "dogru" to dogruNota.size, "nota" to notaSayisi, "bagDevam" to bagDevam, "belirsizOran" to belirsiz, "bolumler" to bs,
                "durumlar" to sayim, "baskinlikElenenOran" to (sayim["baskinlik"] ?: 0).toDouble() / maxOf(1, notaSayisi),
                "elle" to linkedMapOf("uyusmazlik" to elle.size, "uyusmazlikBelirsiz" to elleBelirsiz, "baskinlik" to elleBaskin.size, "baskinlikBelirsiz" to elleBaskinBelirsiz),
                "hataOtomatik" to hataIst(dogruNota.filterKeys { it !in elle && it !in elleBaskin }), "hataElleUyusmazlik" to hataIst(elle), "hataElleBaskinlik" to hataIst(elleBaskin))
            topluBaskin += elleBaskin.map { (n, t) -> abs(n.startSec - t) * 1000 }
            topluOto += dogruNota.filterKeys { it !in elle && it !in elleBaskin }.map { (n, t) -> abs(n.startSec - t) * 1000 }
            }
        }
        val capraz = caprazDogrula(ortak)
        bitirler.forEach { it() }
        val gruplar = linkedMapOf<String, Any?>()
        for ((ad, h) in listOf("hepsi" to toplu, "tek parti" to topluTek, "tutti/piyanolu" to topluCok)) {
            val ist = TempoOlcum.istatistik(h)
            @Suppress("UNCHECKED_CAST")
            val kararlar = if (h.isEmpty()) emptyMap() else mapOf("medyan" to TempoOlcum.karar(ist["medyanGA"] as List<Double>, 60.0), "p95" to TempoOlcum.karar(ist["p95GA"] as List<Double>, 150.0),
                "kacirma" to if ((ist["kacirma"] as Double) <= 0.02) "tuttu" else "tutmadı")
            gruplar[ad] = ist + ("karar" to kararlar)
            println("TEMPO TOPLU $ad: $ist karar=$kararlar")
        }
        fun temiz(x: Any?): Any? = when (x) {
            is Double -> x.takeIf { it.isFinite() }
            is Map<*, *> -> x.entries.associate { it.key to temiz(it.value) }
            is List<*> -> x.map { temiz(it) }
            else -> x
        }
        // Yanlılık: perde baskınlığıyla elenip elle doğrulanan notalarda hata, otomatik kabul edilenlerle karşılaştırılır
        val yanlilik = linkedMapOf("otomatik" to TempoOlcum.istatistik(topluOto), "baskinlikElenenElle" to TempoOlcum.istatistik(topluBaskin))
        println("TEMPO YANLILIK: $yanlilik")
        val cikti = System.getenv("TEMPO_CIKTI")?.let(::File) ?: GercekSesTest.cikti(ozel)
        File(cikti, "tempo-gercek.json").writeText(Json.write(temiz(mapOf("kayitlar" to sonuc, "gruplar" to gruplar, "yanlilik" to yanlilik, "caprazDogrulama" to capraz))))
    }

    /**
     * G6 T7: hakem dökümü. Her ölçü (etiket, kayıt zamanı, çeyrek) ve doğru başlangıcı bilinen her nota: ölçü sırası, müzik
     * zamanı (çeyrek, ölçü sınırları sabit tempolu ilk eşlemeden), uygulamanın zamanı, doğru zaman.
     */
    private fun dokum(dizin: File, ad: String, score: Score, es: KayitAnalizi.Eslesme, o: KayitAnalizi.Ozet, dogru: Map<Note, Double>) {
        dizin.mkdirs()
        val acik = score.formaGoreAc(es.donusteTekrar)
        val ilk = com.notauyumu.core.align.ScoreAligner.retime(com.notauyumu.core.align.ScoreAligner.transpose(acik, es.match.semitones), es.match.alignment)
        val q0 = DoubleArray(ilk.measures.size + 1)
        for (i in ilk.measures.indices) q0[i + 1] = q0[i] + ilk.measures[i].quarters
        val notalar = ArrayList<Map<String, Any?>>()
        for ((li, l) in o.eser.lines.withIndex()) {
            val pl = ilk.lines[li]
            if (pl.notes.size != l.notes.size) continue
            for ((i, n) in l.notes.withIndex()) {
                val t = dogru[n] ?: continue
                val p = pl.notes[i]; val mi = p.measureIndex - 1
                val m = ilk.measures.getOrNull(mi) ?: continue
                val q = q0[mi] + (p.startSec - m.startSec) / (m.endSec - m.startSec).coerceAtLeast(1e-6) * m.quarters
                notalar += linkedMapOf("parti" to l.id, "midi" to n.midi, "olcu" to mi, "q" to q, "uyg" to n.startSec, "dogru" to t)
            }
        }
        File(dizin, "$ad.json").writeText(Json.write(mapOf("kayit" to ad, "notadaYok" to o.notadaYok.map { listOf(it.start, it.endInclusive) },
            "sicramalar" to o.sicramalar.map { "${it.olcuBas}→${it.olcuBit} ×%.2f".format(it.oran) },
            "olculer" to o.eser.measures.mapIndexed { i, m -> linkedMapOf("etiket" to m.label, "bas" to m.startSec, "bit" to m.endSec, "q" to m.quarters, "q0" to q0.getOrNull(i)) },
            "notalar" to notalar)))
    }

    /** G6 T9: bir kaydın doğru başlangıçları (nota anahtarı "parti#sıra" ile), aynı icranın öbür karışımlarıyla karşılaştırmak için. */
    class OrtakKayit(val ad: String, val eser: String, val sure: Double, val yol: String, val notalar: Map<String, Note>,
                     val dogru: MutableMap<Note, Double>, val elle: Set<Note>)

    /**
     * G6 T9: aynı icranın farklı karışımları (aynı eser, süre farkı < 50 ms, aynı ölçü yolu; ör. Bisiklet Alto/Mezzo/Soprano
     * çalışma kayıtları, zarf korelasyonunda kayma 0 ms) aynı zaman çizelgesindedir. Bir notanın doğru başlangıcı iki ya da
     * daha çok karışımda bulunduysa karşılaştırılır: [CAPRAZ_TOL] içinde uyuşuyorsa ortancası alınır, uyuşmuyorsa nota
     * hepsinden çıkarılır (belirsiz). Yalnız bir karışımda bulunan doğru başlangıç (o partinin öne çıktığı karışım) öbürlerine
     * de yazılır. Elle etiketler değişmez. Uygulamanın zamanı hiçbir adımda kullanılmaz. TEMPO_CAPRAZ=0 kapatır.
     */
    private fun caprazDogrula(ortak: List<OrtakKayit>): Map<String, Any?> {
        if (System.getenv("TEMPO_CAPRAZ") == "0") return emptyMap()
        val out = linkedMapOf<String, Any?>()
        val gruplar = ortak.groupBy { Triple(it.eser, it.yol, (it.sure * 20).roundToLong()) }.values.filter { it.size >= 2 }
        for (g in gruplar) {
            val anahtarlar = g.flatMap { k -> k.dogru.keys.mapNotNull { n -> k.notalar.entries.firstOrNull { it.value === n }?.key } }.toSet()
            var uyusan = 0; var celisen = 0; var tasinan = 0
            val farklar = ArrayList<Double>()
            val once = g.associate { it.ad to it.dogru.size }
            for (a in anahtarlar) {
                val bulunan = g.mapNotNull { k -> k.notalar[a]?.let { n -> k.dogru[n] } }
                if (bulunan.isEmpty()) continue
                val sirali = bulunan.sorted()
                if (sirali.size >= 2) {
                    if (sirali.last() - sirali.first() > CAPRAZ_TOL) {
                        celisen++
                        for (k in g) { val n = k.notalar[a] ?: continue; if (n !in k.elle) k.dogru.remove(n) }
                        continue
                    }
                    uyusan++; farklar += (sirali.last() - sirali.first()) * 1000
                }
                val t = sirali[sirali.size / 2]
                for (k in g) {
                    val n = k.notalar[a] ?: continue
                    if (n in k.elle) continue
                    if (n !in k.dogru) tasinan++
                    k.dogru[n] = t
                }
            }
            val ad = g.joinToString("+") { it.ad }
            out[ad] = linkedMapOf("uyusan" to uyusan, "celisen" to celisen, "tasinan" to tasinan,
                "farkMedyanMs" to TempoOlcum.yuzde(farklar, 0.5), "farkP95Ms" to TempoOlcum.yuzde(farklar, 0.95),
                "once" to once, "sonra" to g.associate { it.ad to it.dogru.size })
            println("TEMPO ÇAPRAZ $ad: ${out[ad]}")
        }
        return out
    }

    private fun enYakin(a: DoubleArray, t: Double): Double? {
        if (a.isEmpty()) return null
        var i = a.binarySearch(t); if (i < 0) i = -i - 1
        return listOfNotNull(a.getOrNull(i - 1), a.getOrNull(i)).minBy { abs(it - t) }
    }

    /** A) Spektral akı ve tepeleri (sn). */
    private fun spektralAki(x: FloatArray, esik: Double): Pair<DoubleArray, List<Double>> {
        val n = 1024; val fft = Fft(n)
        val w = DoubleArray(n) { 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / n) }
        val kare = (x.size - n) / adim
        val onceki = DoubleArray(n / 2)
        val aki = DoubleArray(kare)
        val re = DoubleArray(n); val im = DoubleArray(n)
        // Yalnız 80 Hz – 5 kHz (ses ve piyano; nefes ve uğultu dışarıda)
        val b0 = 80 * n / sr; val b1 = 5000 * n / sr
        for (f in 0 until kare) {
            for (i in 0 until n) { re[i] = x[f * adim + i] * w[i]; im[i] = 0.0 }
            fft.transform(re, im)
            var s = 0.0
            for (b in b0 until b1) {
                val m = ln(1 + 100 * sqrt(re[b] * re[b] + im[b] * im[b]))
                s += maxOf(0.0, m - onceki[b]); onceki[b] = m
            }
            aki[f] = s
        }
        val enb = aki.maxOrNull() ?: 1.0
        for (i in aki.indices) aki[i] /= enb
        // Tepe: ±30 ms yerel en büyük, yerel medyan (±0,25 sn) + 0,06'nın üstünde, en az 70 ms arayla
        val r = (0.03 * sr / adim).toInt(); val m = (0.25 * sr / adim).toInt()
        val tepe = ArrayList<Double>()
        var son = -1e9
        for (i in aki.indices) {
            val a = maxOf(0, i - r); val b = minOf(aki.size - 1, i + r)
            if ((a..b).any { aki[it] > aki[i] }) continue
            val p = aki.copyOfRange(maxOf(0, i - m), minOf(aki.size, i + m)).sorted()
            if (aki[i] < p[p.size / 2] + esik) continue
            val t = (i * adim + n / 2).toDouble() / sr
            if (t - son < 0.07) continue
            tepe += t; son = t
        }
        return aki to tepe
    }

    /** Kısa zamanlı spektrum (2048 / 128 örnek adım, 0–4 kHz büyüklükleri); notaya özgü enerji yükselişi için. */
    private inner class Spektrum(x: FloatArray) {
        val n = 2048
        val kare = maxOf(0, (x.size - n) / adim)
        val bin = 4000 * n / sr
        val b = Array(kare) { FloatArray(bin) }
        init {
            val fft = Fft(n); val re = DoubleArray(n); val im = DoubleArray(n)
            val w = DoubleArray(n) { 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / n) }
            for (f in 0 until kare) {
                for (i in 0 until n) { re[i] = x[f * adim + i] * w[i]; im[i] = 0.0 }
                fft.transform(re, im)
                for (k in 0 until bin) b[f][k] = sqrt(re[k] * re[k] + im[k] * im[k]).toFloat()
            }
        }
        private val toplamLog = DoubleArray(kare) { f -> var t = 0.0; for (k in 3 until bin) t += b[f][k]; ln(1e-4 + t) }
        private val onbellek = HashMap<Int, DoubleArray>()
        /** Perdenin (yuvarlanmış MIDI) log enerji türevi: ±4 kare (≈ ±23 ms) farkı. */
        private fun turev(midi: Int): DoubleArray = onbellek.getOrPut(midi) {
            val f0 = Pitch.midiToFreq(midi.toDouble())
            val e = DoubleArray(kare)
            for (h in 1..4) {
                val lo = (h * f0 * Math.pow(2.0, -0.4 / 12) * n / sr).toInt(); val hi = maxOf(lo, (h * f0 * Math.pow(2.0, 0.4 / 12) * n / sr).toInt() + 1)
                if (hi >= bin) break
                for (f in 0 until kare) { var m = 0f; for (k in lo..hi) if (b[f][k] > m) m = b[f][k]; e[f] += m.toDouble() / h }
            }
            // Perdeye özgü: perdenin harmonik enerjisinin toplam enerjiye oranındaki artış (nefesten sonraki her girişte
            // bütün bantlar yükselir; oran ise yalnız o perde başlayınca yükselir). Ayrıca perdenin kendi enerjisi de artmalı.
            val le = DoubleArray(kare) { ln(1e-4 + e[it]) }
            val lr = DoubleArray(kare) { le[it] - toplamLog[it] }
            DoubleArray(kare) { f -> if (f < 4 || f >= kare - 4 || le[f + 4] - le[f - 4] < 0.3) 0.0 else lr[f + 4] - lr[f - 4] }
        }
        /** [t0, t1] içinde enerji yükselişi tepeleri: (zaman sn, güç); güç ≥ 0,7 (yaklaşık iki kat enerji). */
        fun yukselis(midi: Int, t0: Double, t1: Double): List<Pair<Double, Double>> {
            val d = turev(midi)
            val f0 = maxOf(1, ((t0 * sr - n / 2) / adim).toInt()); val f1 = minOf(kare - 2, ((t1 * sr - n / 2) / adim).toInt())
            val out = ArrayList<Pair<Double, Double>>()
            for (f in f0..f1) if (d[f] >= 0.7 && d[f] >= d[f - 1] && d[f] > d[f + 1] && (maxOf(0, f - 5)..minOf(kare - 1, f + 5)).all { d[it] <= d[f] })
                out += ((f * adim + n / 2).toDouble() / sr) to d[f]
            return out
        }
    }

    /**
     * G5 T9, yöntem C: perde gücü (harmonik toplam, ilk 5 harmonik 0,8^h ağırlıklı, ±30 cent içinde tepe; [Spektrum] üstünde,
     * 5,8 ms adım, 3 kare yumuşatılmış). [gecis]: önceki perdeden ([onceki]) bu perdeye geçiş anları; önceki perde yoksa
     * (sessizlikten sonra) perdenin kendi tepesinin %25'ini geçtiği an.
     */
    private inner class PerdeGucu(private val sp: Spektrum) {
        private val onb = HashMap<Int, DoubleArray>()
        private fun guc(midi: Int): DoubleArray = onb.getOrPut(midi) {
            val f0 = Pitch.midiToFreq(midi.toDouble())
            val e = DoubleArray(sp.kare)
            for (h in 1..5) {
                val lo = (h * f0 * Math.pow(2.0, -0.3 / 12) * sp.n / sr).toInt(); val hi = maxOf(lo, (h * f0 * Math.pow(2.0, 0.3 / 12) * sp.n / sr).toInt() + 1)
                if (hi >= sp.bin) break
                val w = Math.pow(0.8, h - 1.0)
                for (f in 0 until sp.kare) { var m = 0f; for (k in lo..hi) if (sp.b[f][k] > m) m = sp.b[f][k]; e[f] += m * w }
            }
            DoubleArray(sp.kare) { f -> (maxOf(0, f - 1)..minOf(sp.kare - 1, f + 1)).sumOf { e[it] } / 3 }
        }
        fun gecis(midi: Int, onceki: Int?, t0: Double, t1: Double): List<TempoOlcum.Aday> {
            val fps = sr.toDouble() / adim
            val f0 = maxOf(0, ((t0 * sr - sp.n / 2) / adim).toInt()); val f1 = minOf(sp.kare - 1, ((t1 * sr - sp.n / 2) / adim).toInt())
            if (f1 - f0 < 4) return emptyList()
            val g = guc(midi)
            val fark = if (onceki != null) { val p = guc(onceki); DoubleArray(f1 - f0 + 1) { ln(1e-3 + g[f0 + it]) - ln(1e-3 + p[f0 + it]) } }
            else { val tepe = (f0..f1).maxOf { g[it] }; DoubleArray(f1 - f0 + 1) { ln(1e-3 + g[f0 + it]) - ln(1e-3 + 0.25 * tepe) } }
            return TempoOlcum.perdeGecisleri(fark, fps, (f0 * adim + sp.n / 2).toDouble() / sr)
        }
    }

    /** Görsel inceleme: spektrogram (üstte), akı eğrisi, işaretler: A tepeleri (mavi), B başlangıçları (yeşil), doğru (beyaz), nota (kırmızı). */
    private fun resim(f: File, x: FloatArray, t0: Double, t1: Double, aki: DoubleArray, tepe: List<Double>, perde: List<Double>, dogru: List<Double>, nota: DoubleArray) {
        val gen = 1600; val yuk = 520
        val img = BufferedImage(gen, yuk, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = Color.BLACK; g.fillRect(0, 0, gen, yuk)
        val n = 1024; val fft = Fft(n)
        val re = DoubleArray(n); val im = DoubleArray(n)
        fun px(t: Double) = ((t - t0) / (t1 - t0) * gen).toInt()
        for (c in 0 until gen) {
            val s = ((t0 + (t1 - t0) * c / gen) * sr).toInt()
            if (s < 0 || s + n > x.size) continue
            for (i in 0 until n) { re[i] = x[s + i].toDouble() * (0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * i / n)); im[i] = 0.0 }
            fft.transform(re, im)
            for (r in 0 until 380) {
                val b = 2 + r * 230 / 380 // ~0–5 kHz
                val v = (ln(1 + 50 * sqrt(re[b] * re[b] + im[b] * im[b])) / 6).coerceIn(0.0, 1.0)
                img.setRGB(c, 379 - r, Color((v * 255).toInt(), (v * 200).toInt(), (v * 80).toInt()).rgb)
            }
        }
        g.color = Color.GRAY
        for (c in 0 until gen) { val i = (((t0 + (t1 - t0) * c / gen) * sr - n / 2) / adim).toInt(); if (i in aki.indices) g.drawLine(c, 500, c, 500 - (aki[i] * 110).toInt()) }
        fun cizgi(ts: Iterable<Double>, c: Color, y0: Int, y1: Int) { g.color = c; for (t in ts) if (t in t0..t1) g.drawLine(px(t), y0, px(t), y1) }
        cizgi(nota.asIterable(), Color.RED, 0, 120)
        cizgi(tepe, Color.CYAN, 380, 440)
        cizgi(perde, Color.GREEN, 440, 500)
        cizgi(dogru, Color.WHITE, 120, 380)
        g.dispose()
        ImageIO.write(img, "png", f)
    }
}
