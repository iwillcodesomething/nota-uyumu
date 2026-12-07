package com.notauyumu.core

import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.After
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow

/**
 * Ek görev 3 §5: puanlamanın gerçek kayıtlarla doğrulanması. Yerel; GERCEK_SES=1 ve GercekSesTest önbellekleri gerekir.
 *
 * Parti kayıtları "doğru söylenmiş" referans sayılır. Yalnız tek partili ve notada olmayan ses içermeyen kayıtlar
 * kullanılır (çok sesli kayıtta tek sesli perde izleyici öbür partileri de duyar; o durum hoparlör deneyinin
 * konusudur). Kayıt, uygulamanın puanlama zinciriyle (PitchTracker → Scorer) "korist söylüyormuş gibi" puanlanır.
 *
 * 1) Haksız ceza: hedef ≥ 95 puan. Ceza alan notalar nedenine göre sınıflanır: kayıt notadan farklı (kayıtta yazılan
 *    perde duyulmuyor: OMR hatası ya da yorum), portamento (sapma yalnız notanın başında), vibrato (geniş salınım),
 *    akort kayması (medyan sapma 35–70 cent), kısa/ünsüz (sesli kısım az), diğer.
 * 2) Yanlışı doğru sayma: notaların bir kısmında kaydın kendisi bölgesel olarak perde kaydırılır (WSOLA ile süre
 *    korunarak): ±50 cent (sınır), ±100 cent (yarım ses), +300 cent (yanlış nota), ±1200 (oktav). Hedef: hatalı
 *    notaların ≥ %99'u yanlış sayılsın. Oktav, ürünün kuralı gereği (Scoring.forgiveOctave) ayrıca raporlanır.
 */
class GercekPuanTest {
    @After fun yerelHizalamaSifirla() { com.notauyumu.core.align.ScoreAligner.yerelHizalama = true }
    private val sr = BasicPitch.SAMPLE_RATE

    companion object {
        /** X5.1: Söyle sonrası ürün zinciriyle ölç (X5_URUN=1); çıktı adları "-x5urun" eki alır. */
        val X5_URUN = System.getenv("X5_URUN") == "1"

        /** X5.2: yöntem bayrakları (X5_YONTEM=a,b,c,d,e; X5_KONTUR=dogru,hata); (a) yalnız X5_URUN=1 zincirinde etkilidir. */
        val X5: X5Yontem = X5Yontem.ayristir(System.getenv("X5_YONTEM"), System.getenv("X5_KONTUR"))

        /** Çıktı adı eki: "-x5urun" ve açık X5.2 bayrakları ("-x5abc", kontur eşikleri değiştiyse "-k60_90"). */
        val X5_EK: String get() = (if (X5_URUN) "-x5urun" else "") + (if (X5 == X5Yontem()) "" else "-x5" +
            X5.ad.substringBefore(' ').replace(",", "").replace("yok", "") +
            (if (X5.konturDogru != Scorer.KONTUR_DOGRU_CENT || X5.konturHata != Scorer.KONTUR_HATA_CENT) "-k${X5.konturDogru.toInt()}_${X5.konturHata.toInt()}" else ""))

        /**
         * Görev 7 A2 tur 2: oktav kararında kör adım ([OktavKarari.korOktav]). K-069'dan beri ürün varsayılanı açık (KARE=0,
         * #65 ile aynı önbellek anahtarı); `A2_KOR_OKTAV=0` eski davranış (#46 anahtarı ve sonucu). Ayar [A2Olcum].
         */
        val A2_KOR_OKTAV = A2Olcum.AYAR.korOktav
        val A2_KOR_KARE = A2Olcum.AYAR.korEnAzKare

        /** K-065: bas aralığı çapraz doğrulaması (BAS_CAPRAZ=<cent>; boş: kapalı). */
        val BAS_CAPRAZ = System.getenv("BAS_CAPRAZ")?.toDoubleOrNull()

        /** Bas üç yöntem (bas-uc-yontem-onkayit.md): BAS_TEMEL, BAS_UZUN, BAS_SINIF (boş: kapalı; anahtar/ad eki yok). */
        val BAS: BasAyar = BasAyar.ortamdan(System::getenv)

        /** Görev 7 A1 (ön-kayıt a1-bas-onkayit.md): akort ızgarası penceresi (A1_IZGARA=<sn>; boş: kapalı, Karar #3). */
        val A1_IZGARA = System.getenv("A1_IZGARA")?.toDoubleOrNull()

        /**
         * A1 seçim/karar yarısı (A1_YARI=egitim: tek sıralı ölçüler, dogrulama: çift sıralı; boş: hepsi). Yalnız sayım
         * süzülür (haksız, değ. yok, hata yakalama); ölçüm, hata eklenen notalar ve hakem aynı kalır.
         */
        val A1_YARI = System.getenv("A1_YARI")?.takeIf { it.isNotBlank() }
        fun a1Yarida(n: Note): Boolean = when (A1_YARI) { null -> true; "egitim" -> n.measureIndex % 2 == 1; "dogrulama" -> n.measureIndex % 2 == 0; else -> error("A1_YARI: $A1_YARI") }

        /** Eser → gözle doğrulanmış doğru nota dosyası (testdata-ozel/dogru/<ad>.txt). */
        val PDF_DOGRU = mapOf("k_z_lc_klar_oldu_mu_1" to "kizilciklar", "Bisiklet_SSATB" to "bisiklet", "jentends_le_moulin" to "jentends")
    }

    @Test
    fun gercekKayitlarlaPuanlama() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val sonuc = ArrayList<Map<String, Any?>>()
        val x5Kayitlar = ArrayList<Map<String, Any?>>() // X5.1: nota düzeyi döküm (scripts/x5_gercek_rapor.py okur)
        val tumHatalar = HashMap<String, IntArray>() // tür → [yakalanan, toplam]
        val tumBelirsizlik = ArrayList<Double>()
        val tumHataEklenen = IntArray(2)
        val tumKodlar = java.util.TreeMap<String, Int>()
        val kisaSay = IntArray(4) // [kısa doğrulanmış, haksız ceza, hata eklenen kısa, yakalanan]
        val tumSiniflar = LinkedHashMap<String, IntArray>() // hata/sınır/oktav → [kırmızı, toplam, sarı/kırmızı]
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (System.getenv("GERCEK_KAYIT")?.split(',')?.contains(ad) == false) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            if (o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) {
                println("PUAN $ad atlandı: ${o.tur.ad}, notada olmayan ses %${(o.aciklanmayan * 100).toInt()}"); continue
            }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val tol = System.getenv("TOL")?.toDoubleOrNull()
            val ayar0 = if (tol != null) ScoringSettings.toleransla(tol) else ScoringSettings()
            val ayar = ayar0.copy(akortKabulCent = System.getenv("AKORT_KABUL")?.toDoubleOrNull() ?: ayar0.akortKabulCent,
                vibratoOrtalama = System.getenv("ONLEM") == "vibrato", portamentoPay = if (System.getenv("ONLEM") == "portamento") 0.15 else 0.0,
                enAzSesliSn = if (System.getenv("ONLEM") == "unsuz") 0.12 else 0.0,
                // Görev 7 Ek 1 §1: faktöriyel deney (F_A merkez, F_B güvenlik, F_C kontur; 0/1)
                faktorPlatoMerkez = System.getenv("F_A") == "1", faktorGuvenlik = System.getenv("F_B") == "1", faktorKontur = System.getenv("F_C") != "0", x5 = X5,
                akortIzgaraSn = A1_IZGARA ?: 0.0,
                // K-082 A (ön-kayıt k082-A-onkayit.md): ALGISAL=V1|V2|V3; boş: kapalı (ürün)
                algisalPerde = AlgisalAyar.adla(System.getenv("ALGISAL")))
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            // EK2 E2 §6: tek parti kaydında arka planda öbür parti yok; yazılı perdelerindeki ses söyleyenin harmoniğidir
            // (KayitAnalizi.arkaPlanNotalari). E2_ARKA=eski: düzeltme öncesi (bütün öbür ses partileri) — T1 önce/sonra.
            val oburNotalar = if (System.getenv("E2_ARKA") == "eski") o.eser.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
                else KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            hedefli = if (System.getenv("OLCER") != "yin") { x ->
                // X5.1: X5_URUN=1 → Söyle sonrası ürün zinciri (SwiftF0 + X2 kapısı, X2Ayar.URUN); yoksa eski hedefli YIN
                val s = if (X5_URUN) SoyleSonrasiOlcum.olc(x, sr, line, oburNotalar, siniflandirici = com.notauyumu.core.kulliyat.SiniflandiriciKapi.siniflandirici, x5 = X5, basCapraz = BAS_CAPRAZ, bas = BAS,
                    swiftF0 = OlcumOnbellek.varsayilan.perdeKestirici)  // OLCUM_ONBELLEK=1: zincirin içindeki SwiftF0 önbellekte (bit-aynı)
                    else HedefliOlcer(sr, line, oburNotalar, calanHarmonik = System.getenv("OLCER_HARMONIK")?.toIntOrNull() ?: 6, basCapraz = BAS_CAPRAZ, bas = BAS).olc(x)
                // Görev 6 T1/T2: oktav şüphesi olan notalarda Basic Pitch ile oktav kararı (OKTAV=0 kapatır)
                // OKTAV_ESIK, SINIR ve kör oktav (K-069: ürün varsayılanı; A2_KOR_OKTAV=0 eski) A2Olcum.gercekPuanOktavKarari'nda
                if (System.getenv("OKTAV") == "0") s else bpKanitlayici(x).let { kl -> A2Olcum.gercekPuanOktavKarari(line, oburNotalar, kl::kanit,
                    sinirTani = if (System.getenv("OKTAV_TANI") == "1" && x === ses) { n, sp, h, k -> println("SINIRTANI t=%.2f ${Pitch.name(n.midi)} sapma=%+.0f hedef=%.2f komşu=%.2f".format(n.startSec, sp, h, k)) } else null,
                    tani = if (System.getenv("OKTAV_TANI") == "1") { n, o, h, k -> println("OKTAVTANI t=%.2f ${Pitch.name(n.midi)} o=$o hedef=%.2f oktav=%.2f".format(n.startSec, h, k)) } else null).let { ok ->
                    ok.duzelt(s).also { oktavSay[0] += ok.supheli; oktavSay[1] += ok.bakilan; oktavSay[2] += ok.duzeltilen; oktavSay[3] += ok.korBakilan; oktavSay[4] += ok.korDuzeltilen; bpSure += kl.sureNs }
                } }
            } else null
            oktavSay.fill(0); bpSure = 0
            // Ölçer sürümü: hedefli + oktav kararı ayarları (değişince önbellek geçersiz)
            onbellekAnahtari = (if (System.getenv("YEREL") == "0") "yerel0|" else "") + "g7-olcer-1|${line.id}|${System.getenv("OLCER")}|${System.getenv("OKTAV")}|${System.getenv("OKTAV_ESIK")}|${System.getenv("SINIR")}|${System.getenv("OLCER_HARMONIK")}" + (if (X5_URUN) "|x5urun" else "") + (if (X5_URUN && X5.a) "|x5a" else "") + (if (X5_URUN && X5.p) "|x5p" else "") +
                (if (A2_KOR_OKTAV) "|a2kor$A2_KOR_KARE" else "") + (BAS_CAPRAZ?.let { "|bc$it" } ?: "") + BAS.ek.replace('-', '|')
            val bas = o.eser.measures.first().startSec; val bit = o.eser.measures.last().endSec
            Scorer.platoNedenleri.fill(0)
            val rap = Scorer.evaluate(line, o.eser.measures, olc(ses), ayar, bas, bit).let { x5r(it, ses, line, o.eser.measures, olc(ses), ayar) }
            println("PUAN $ad G7 değerlendirilemedi nedenleri (temiz ölçüm): az ölçüm ${Scorer.platoNedenleri[0]}, plato yok ${Scorer.platoNedenleri[1]}, artık büyük ${Scorer.platoNedenleri[2]}, tahminler ayrışık ${Scorer.platoNedenleri[3]}")
            // Ceza alan notalar ve nedenleri
            // EK §1.3: üç yönlü hakem (PDF doğru nota, OMR, kayıtta duyulan); ölçütler yalnız UYUYOR notalarda
            val pdf = Hakem.pdfOku(File(ozel, "dogru/" + (PDF_DOGRU[eserAd] ?: "-") + ".txt")).let { m -> m[Hakem.kisaltma(line.name)] ?: m[line.name.substringBefore(' ').uppercase()] }
            if (pdf == null) {
                // EK §1.3: "doğrulanmış nota" üç kaynağı (PDF, OMR, kayıt) ister; partisi gözle doğrulanmış notayla
                // eşlenemeyen kayıt puan ve hata ölçümüne alınmaz (ör. OMR parti adını okuyamadıysa)
                println("PUAN $ad atlandı: '${line.name}' partisi PDF doğru notasıyla eşlenemedi (EK §1.3)"); continue
            }
            val hakem = Hakem(ses, sr).siniflandir(line, o.eser.measures, pdf)
            Hakem.yaz(ozel, ad, line.name, pdf != null, hakem)
            val sinif = hakem.associate { it.nota.chordGroup to it.sinif }.toMutableMap()
            // Görev 7 A1: hakem güncellemesi (ölçüt değil, veri düzeltmesi). Ceza alan doğrulanmış notada iki bağımsız kanıt
            // birlikte ≥ 80 c aynı yönde sapma gösteriyorsa (a: YIN + Basic Pitch komşu yarım sesi hedeften güçlü görüyor;
            // b: spektrumdaki harmonik konumları) kaydı söyleyen gerçekten farklı söylemiştir: KAYIT_SAPMASI, ölçümden çıkar.
            if (System.getenv("HAKEM_GUNCELLE") != "0") {
                val hkg = Hakem(ses, sr)
                val kl = bpKanitlayici(ses)
                val guncel = ArrayList<Map<String, Any?>>()
                // A1: hakem güncellemesi (veri düzeltmesi) puanlama deneyinden bağımsız olsun: ızgara açıkken taban puanlamayla
                val rapH = if (ayar.akortIzgaraSn > 0) Scorer.evaluate(line, o.eser.measures, olc(ses), ayar.copy(akortIzgaraSn = 0.0), bas, bit) else rap
                for (nr in rapH.notes.filter { it.evaluated && it.accuracy < 0.5 && sinif[it.note.chordGroup] == Hakem.Sinif.UYUYOR }) {
                    val n = nr.note; val m = nr.medyanSapma ?: continue
                    if (kotlin.math.abs(m) < 80 || kotlin.math.abs(m) >= 300) continue
                    val k = kl.kanit(n.startSec, n.endSec) ?: continue
                    fun bp(midi: Int) = k.zaman.indices.filter { k.zaman[it] >= n.startSec && k.zaman[it] < n.endSec }.map { k.olasilik[it][midi - 21].toDouble() }.average()
                    val komsu = bp(n.midi + if (m > 0) 1 else -1); val hedef = bp(n.midi)
                    val harm = hkg.harmonikSapma(n.midi, n.startSec + 0.25 * n.durationSec, n.endSec - 0.1 * n.durationSec) ?: continue
                    val a = komsu > hedef; val b = kotlin.math.abs(harm) >= 80 && harm * m > 0
                    if (a && b) {
                        sinif[n.chordGroup] = Hakem.Sinif.KAYIT_SAPMASI
                        guncel += linkedMapOf("t" to n.startSec, "yazili" to Pitch.name(n.midi), "olcerSapma" to m, "bpHedef" to hedef, "bpKomsu" to komsu, "harmonikSapma" to harm)
                    }
                }
                println("PUAN $ad G7 hakem güncellemesi: ${guncel.size} nota KAYIT_SAPMASI (iki bağımsız kanıt ≥ 80 c)")
                File(File(ozel, "hakem").apply { mkdirs() }, "guncelleme-$ad.json").writeText(Json.write(linkedMapOf("kayit" to ad, "kural" to "ölçer ≥ 80 c ve Basic Pitch komşu > hedef ve harmonik sapma ≥ 80 c aynı yönde", "notalar" to guncel)))
            }
            // Arka plan oranı (ölçerden bağımsız): notanın ortasında, öbür partilerin o anki notalarından (yazılı notayla
            // aynı perde ya da oktavı olmayanlar) en güçlüsünün yazılı notaya oranı. Tek sesli kayıtta ~0; alıştırma kaydında
            // öbür partiler de çalıyorsa yüksek. Kulaklıklı kullanımda mikrofon yalnız koristi duyar (DoD 3 kanıtı).
            val hk = Hakem(ses, sr)
            val oranlar = line.notes.distinctBy { it.chordGroup }.filter { it.durationSec >= 0.25 }.mapNotNull { n ->
                val t0 = n.startSec + 0.08; val t1 = n.endSec - 0.04
                val obur = o.eser.lines.filter { it.id != line.id }.flatMap { l -> l.notes.filter { it.startSec < t1 && it.endSec > t0 } }
                    .map { it.midi }.filter { (it - n.midi).mod(12) != 0 }.distinct()
                if (obur.isEmpty()) null else {
                    val y = hk.belirginlik(n.midi, t0, t1)
                    if (y <= 0) null else obur.maxOf { hk.belirginlik(it, t0, t1) } / y
                }
            }.sorted()
            val arkaPlan = if (oranlar.isEmpty()) Double.NaN else oranlar[oranlar.size / 2]
            println("PUAN $ad arka plan oranı (öbür partilerin sesi / söylenen nota, ortanca): %.2f (${oranlar.size} nota)".format(arkaPlan))
            fun dogrulanmis(n: Note) = sinif[n.chordGroup] == Hakem.Sinif.UYUYOR
            fun sayimda(n: Note) = dogrulanmis(n) && a1Yarida(n)
            val sayilar = Hakem.Sinif.values().associate { c -> c.name to hakem.count { it.sinif == c } }
            println("PUAN $ad hakem (${hakem.size} nota, PDF doğru nota ${if (pdf != null) "var" else "yok"}): $sayilar")
            val dRap = rap.notes.filter { it.evaluated && sayimda(it.note) }
            val dw = dRap.sumOf { it.note.durationSec }
            val puanD = if (dw > 0) dRap.sumOf { it.accuracy * it.note.durationSec } / dw * 100 else Double.NaN
            // Doğrulanmış notalarda ceza alanların nedeni (EK §3.3)
            val ornek = olc(ses)
            val nedenler = HashMap<String, Int>()
            dRap.filter { it.accuracy < 0.5 }.forEach { nr ->
                val sp = ornek.filter { it.timeSec >= nr.note.startSec && it.timeSec < nr.note.endSec && it.midi != null }.map { (it.midi!! - nr.note.midi) * 100 }
                val katlanmis = sp.map { c -> c - 1200 * Math.round(c / 1200) }
                val neden = when {
                    sp.size < 3 -> "kısa/ünsüz"
                    sp.sorted()[sp.size / 2].let { abs(it) > 600 } -> "ölçer alt/üst harmoniğe kaydı"
                    katlanmis.drop(katlanmis.size / 3).let { r -> r.isNotEmpty() && abs(r.sorted()[r.size / 2]) < 35 } -> "portamento"
                    katlanmis.sorted().let { v -> v[v.size * 9 / 10] - v[v.size / 10] } > 120 -> "vibrato"
                    abs(katlanmis.sorted()[katlanmis.size / 2]) in 35.0..80.0 -> "akort/sınır"
                    else -> "diğer"
                }
                nedenler[neden] = (nedenler[neden] ?: 0) + 1
                if (System.getenv("PUAN_DETAY") == "1") {
                    val olc = o.eser.measures[nr.note.measureIndex - 1]
                    val med = sp.sorted().getOrNull(sp.size / 2)
                    println("PUANDETAY ${ad.take(14)} ölçü ${olc.label} t=%.2f yazılı=${Pitch.name(nr.note.midi)} ölçülen=${med?.let { "%+.0f c".format(it) } ?: "-"} sesli=%.2f doğru=%.2f neden=$neden".format(nr.note.startSec, nr.voicedRatio, nr.accuracy))
                }
            }
            // Görev 4: haksız ceza (doğrulanmış notanın yanlış sayılması), yeşil dışı gösterilme, bölünmüş nota
            val dTum = rap.notes.filter { sayimda(it.note) && !it.hizalamaGuvensiz }.distinctBy { it.note.chordGroup }
            val degerlendirilemeyen = dTum.count { !it.evaluated }.toDouble() / maxOf(1, dTum.size)
            println("PUAN $ad G5 değerlendirilemeyen (doğrulanmış notalarda) %${"%.1f".format(100 * degerlendirilemeyen)} (${dTum.size} nota)")
            val haksiz = dRap.distinctBy { it.note.chordGroup }.let { l -> l.count { it.accuracy < 0.5 }.toDouble() / maxOf(1, l.size) }
            // Görev 7 Ek 1 §1.4: neden kodu dağılımı (doğrulanmış notalar, birim başına bir)
            val kodDagilimi = rap.notes.filter { dogrulanmis(it.note) }.distinctBy { it.note.chordGroup }.groupingBy { it.neden?.name ?: "YOK" }.eachCount().toSortedMap()
            println("PUAN $ad G7 neden kodları (doğrulanmış): $kodDagilimi")
            kodDagilimi.forEach { (k, v) -> tumKodlar[k] = (tumKodlar[k] ?: 0) + v }
            // Görev 7: plato kuralı dışında kalan kısa birimler (< 3 ölçüm, eski ortanca yöntemi) ayrı raporlanır
            dRap.distinctBy { it.note.chordGroup }.filter { it.kisaBirim }.let { k ->
                println("PUAN $ad G7 kısa birim (eski ortanca): ${k.size} doğrulanmış nota, haksız ceza ${k.count { it.accuracy < 0.5 }} (%%%.1f)".format(100.0 * k.count { it.accuracy < 0.5 } / maxOf(1, k.size)))
                kisaSay[0] += k.size; kisaSay[1] += k.count { it.accuracy < 0.5 }
            }
            val yesilDisi = dRap.distinctBy { it.note.chordGroup }.let { l -> l.count { it.accuracy < 0.999 }.toDouble() / maxOf(1, l.size) }
            val sirali = rap.notes.distinctBy { it.note.chordGroup }.sortedBy { it.note.startSec }
            val ardisikAyni = sirali.zipWithNext().filter { (a, b) -> a.note.midi == b.note.midi && b.note.startSec - a.note.endSec < 0.03 }
            val bolunmus = ardisikAyni.count { (a, b) -> a.grup < 0 || a.grup != b.grup }
            val olcuAsan = ardisikAyni.count { (a, b) -> a.note.measureIndex != b.note.measureIndex }
            println("PUAN $ad G4 tolerans ${ayar.toleranceCents.toInt()}: haksız ceza %${"%.1f".format(100 * haksiz)}, yeşil dışı %${"%.1f".format(100 * yesilDisi)} (${dRap.distinctBy { it.note.chordGroup }.size} doğrulanmış nota); aynı perdeli ardışık ${ardisikAyni.size} (ölçü çizgisini aşan $olcuAsan), ayrı puanlanan (bölünmüş) $bolunmus")
            println("PUAN $ad (${line.name}): tüm notalar ${"%.1f".format(rap.overall * 100)}, doğrulanmış ${dRap.size} notada ${"%.1f".format(puanD)} puan; ceza alan doğrulanmış ${nedenler.values.sum()}: $nedenler")
            // §3.4: "orijinal tempo" uçtan uca (doğrulanmış notalarda)
            val tempolar = listOf(70, 50).associateWith { pct ->
                val yavas = TimeStretch.stretch(ses, sr, pct / 100.0)
                val olcekli = o.eser.scaled(pct / 100.0)
                val l2 = olcekli.lines.first { it.id == line.id }
                val r2 = Scorer.evaluate(l2, olcekli.measures, olc(yavas), ayar, bas * 100 / pct, bit * 100 / pct)
                val d2 = r2.notes.filter { it.evaluated && sinif[it.note.chordGroup] == Hakem.Sinif.UYUYOR }
                val w2 = d2.sumOf { it.note.durationSec }
                if (w2 > 0) d2.sumOf { it.accuracy * it.note.durationSec } / w2 * 100 else Double.NaN
            }
            println("PUAN $ad orijinal tempo (doğrulanmış): %100 ${"%.1f".format(puanD)}, " + tempolar.entries.joinToString { "%${it.key} ${"%.1f".format(it.value)}" })
            // EK §1.4 hata ekleme: yalnız doğrulanmış ve kulaklıkla doğru sayılan notalara. Oktav varsayılan ayarda (hata).
            val rnd = Random(ad.hashCode().toLong())
            val perdeSinifi = line.notes.map { ((it.midi % 12) + 12) % 12 }.toSet()
            fun diyatonik(m: Int): Double { for (d in 1..3) if (((m + d) % 12) in perdeSinifi) return d * 100.0; return 200.0 }
            val turler = listOf("+40" to 40.0, "-40" to -40.0, "+60" to 60.0, "-60" to -60.0, "+100" to 100.0, "-100" to -100.0,
                "+200" to 200.0, "-200" to -200.0, "+300" to 300.0, "-300" to -300.0, "diyatonik" to 0.0, "oktav" to 0.0)
            val belirsizlik = ArrayList<Double>()
            val belirsizlikKucuk = ArrayList<Double>()
            val hataEklenen = IntArray(2) // [eklenen hata, değerlendirilemedi]
            val yakalama = LinkedHashMap<String, IntArray>() // [kırmızı (yanlış), toplam, -, sarı ya da kırmızı]
            // Sınıf, eklenen kaymaya değil ortaya çıkan sapmaya göre (söyleyenin kendi sapması + kayma; PUANLAMA.md):
            // ≥ 80 c "hata", 35–80 c "sınır", < 35 c sayılmaz. Oktav ayrı sınıf.
            val sinifSay = LinkedHashMap<String, IntArray>() // sınıf → [kırmızı, toplam, sarı/kırmızı]
            val temizSapma = rap.notes.associate { it.note to (it.medyanSapma ?: 0.0) }
            // Kayıtta öbür partiler de duyuluyorsa (alıştırma kaydı), notada aynı anda aynı perdeyi ya da oktavını söyleyen
            // başka parti varken eklenen hata ölçülemez: arka plandaki ses doğru perdeyi kayıtta tutar. Bu notalar hata
            // ekleme testine alınmaz (sayısı raporlanır). Kulaklıklı gerçek kullanımda mikrofon yalnız koristi duyar.
            fun unison(n: Note) = o.eser.lines.any { l -> l.id != line.id && l.notes.any { m ->
                minOf(m.endSec, n.endSec) - maxOf(m.startSec, n.startSec) > 0.5 * n.durationSec && (m.midi - n.midi).mod(12) == 0 } }
            // Görev 4: hata birime (birlikte puanlanan notalar: bağ, aynı perdeli legato, melizma) uygulanır; birimin bütün
            // notaları doğrulanmış olmalı. Birim tek nota sayıldığı için ölçüt değişmez.
            val birimNotalari = rap.notes.filter { it.grup >= 0 }.groupBy { it.grup }.mapValues { (_, l) -> l.map { it.note } }
            fun birimi(n: Note): List<Note> = rap.notes.firstOrNull { it.note == n }?.grup?.takeIf { it >= 0 }?.let { birimNotalari[it] } ?: listOf(n)
            // Görev 7 Ek 1 §1.1: hata eklenecek birimler bütün kombinasyonlarda aynı olsun diye başlangıç ayarıyla (faktörler 0) seçilir
            val rapRef = Scorer.evaluate(line, o.eser.measures, olc(ses), ayar.copy(faktorPlatoMerkez = false, faktorGuvenlik = false, faktorKontur = false, akortIzgaraSn = 0.0), bas, bit)
            val adaylarTum = rapRef.notes.filter { it.evaluated && it.accuracy >= 0.999 && dogrulanmis(it.note) }
                .distinctBy { if (it.grup >= 0) -1 - it.grup else it.note.chordGroup }
                .map { it.note }.filter { n -> birimi(n).let { b -> b.all { dogrulanmis(it) } && b.last().endSec - b.first().startSec >= 0.25 } }
            val adaylar = adaylarTum.filterNot { n -> birimi(n).any { unison(it) } } // birimin hiçbir notası arka planla aynı perdede olmamalı
            println("PUAN $ad hata ekleme adayı ${adaylar.size} nota (öbür partiyle aynı perde olduğu için çıkarılan ${adaylarTum.size - adaylar.size})")
            // Görev 7 Ek 1 §1.2 (E2): kısa birimlere ayrıca hata eklenir (yarım ses, ±200, diyatonik); kontur denetiminin
            // kısa birimlerde hata yakalaması böyle ölçülür. Ana yakalama ölçütüne katılmaz (karşılaştırılabilirlik).
            val x5Hatalar = ArrayList<Map<String, Any?>>()
            fun x5Hata(kaynak: String, n: Note, tad: String, nr: NoteResult) {
                x5Hatalar += linkedMapOf("kaynak" to kaynak, "t" to n.startSec, "sure" to n.durationSec, "midi" to n.midi, "tur" to tad,
                    "degerlendirildi" to nr.evaluated, "kirmizi" to (nr.evaluated && nr.accuracy < 0.5), "neden" to nr.neden?.name)
            }
            run {
                val kisaAday = rap.notes.filter { it.kisaBirim && it.evaluated && it.accuracy >= 0.999 && dogrulanmis(it.note) && !unison(it.note) }
                    .distinctBy { if (it.grup >= 0) -1 - it.grup else it.note.chordGroup }.map { it.note }
                for ((tad, cent) in listOf("+100" to 100.0, "-100" to -100.0, "+200" to 200.0, "-200" to -200.0)) {
                    for (g in kisaAday.chunked(6)) {
                        val y = ses.copyOf()
                        for (n in g) for (u in birimi(n)) kaydir(y, u.startSec, u.endSec, cent)
                        val r2 = Scorer.evaluate(line, o.eser.measures, olc(y), ayar.copy(forgiveOctave = false), bas, bit)
                        for (n in g) {
                            val nr = r2.notes.firstOrNull { it.note == n } ?: continue
                            kisaSay[2]++
                            x5Hata("kisa_birim", n, tad, nr)
                            if (nr.evaluated && nr.accuracy < 0.5) kisaSay[3]++
                        }
                    }
                }
                println("PUAN $ad G7 kısa birim hata ekleme: ${kisaAday.size} aday birim × 4 tür")
            }
            for ((tad, cent0) in turler) {
                val secilen = adaylar.shuffled(rnd).take(minOf(40, adaylar.size))
                for (g in secilen.chunked(8)) {
                    val y = ses.copyOf()
                    for (n in g) {
                        val cent = when (tad) { "oktav" -> if (n.midi >= 60) -1200.0 else 1200.0; "diyatonik" -> diyatonik(n.midi); else -> cent0 }
                        for (u in birimi(n)) kaydir(y, u.startSec, u.endSec, cent)
                    }
                    val r2 = Scorer.evaluate(line, o.eser.measures, olc(y), ayar.copy(forgiveOctave = false), bas, bit)
                    for (n in g) {
                        val nr = r2.notes.firstOrNull { it.note == n } ?: continue
                        if (!a1Yarida(n)) continue
                        hataEklenen[0]++
                        x5Hata("ana", n, tad, nr)
                        if (!nr.evaluated) { hataEklenen[1]++; continue } // Görev 7: hata eklenen ama değerlendirilemeyen birim
                        val a = yakalama.getOrPut(tad) { IntArray(4) }
                        a[1]++
                        if (nr.accuracy < 0.5) a[0]++
                        if (nr.accuracy < 0.999) a[3]++
                        val kayma = when (tad) { "oktav" -> 1200.0; "diyatonik" -> diyatonik(n.midi); else -> cent0 }
                        val sonuc = abs((temizSapma[n] ?: 0.0) + kayma)
                        // Ölçer belirsizliği (Görev 4 A.2): ±100 c kaydırmada ölçülen merkezin beklenenden farkı
                        if (cent0.let { abs(it) == 100.0 }) nr.medyanSapma?.let { olc -> belirsizlik += olc - (temizSapma[n] ?: 0.0) - kayma }
                        // Görev 5 T1: ölçerin izleme hassasiyeti, yakalama penceresi içindeki küçük kaymalarla (±40, ±60 c)
                        if (cent0.let { abs(it) == 40.0 || abs(it) == 60.0 }) nr.medyanSapma?.let { olc -> belirsizlikKucuk += olc - (temizSapma[n] ?: 0.0) - kayma }
                        if (System.getenv("TANI") == "1" && cent0.let { abs(it) == 40.0 || abs(it) == 60.0 }) nr.medyanSapma?.let { m -> if (abs(m - (temizSapma[n] ?: 0.0) - kayma) > 50) {
                            val ks = olc(y).filter { it.timeSec >= n.startSec && it.timeSec < n.endSec }
                            println("TANI $tad t=%.2f yazılı=${Pitch.name(n.midi)} birim=${birimi(n).size} ölçülen=%+.0f beklenen=%+.0f öbür=${o.eser.lines.filter { it.id != line.id }.flatMap { l -> l.notes.filter { it.startSec < n.endSec && it.endSec > n.startSec }.map { Pitch.name(it.midi) } }} ".format(n.startSec, m, (temizSapma[n] ?: 0.0) + kayma) +
                                ks.joinToString(" ") { k -> k.midi?.let { q -> "%+.0f".format((q - n.midi) * 100) } ?: "-" }) } }
                        val sn = when { tad == "oktav" -> "oktav"; sonuc >= 80 -> "hata"; sonuc > ayar.toleranceCents -> "sınır"; else -> null }
                        if (sn != null) { val b = sinifSay.getOrPut(sn) { IntArray(3) }; b[1]++; if (nr.accuracy < 0.5) b[0]++; if (nr.accuracy < 0.999) b[2]++ }
                        // Ölçüm belirsizliği payıyla (çizginin 10 cent üstü ve 10 cent altı ayrıca): DoD 4 tanım kararı için
                        if (tad != "oktav" && sonuc >= 90) { val b = sinifSay.getOrPut("hata≥90") { IntArray(3) }; b[1]++; if (nr.accuracy < 0.5) b[0]++; if (nr.accuracy < 0.999) b[2]++ }
                        if (tad != "oktav" && sonuc > 45 && sonuc < 70) { val b = sinifSay.getOrPut("sınır 45–70") { IntArray(3) }; b[1]++; if (nr.accuracy < 0.5) b[0]++; if (nr.accuracy < 0.999) b[2]++ }
                        if (sn == "hata" && nr.accuracy >= 0.5 && System.getenv("HATA_KARE") == "1") {
                            val ks = olc(y).filter { it.timeSec >= n.startSec - 0.05 && it.timeSec < n.endSec + 0.05 }
                            println("HATAKARE ${ad.take(10)} $tad t=%.2f yazılı=${Pitch.name(n.midi)} birim=${birimi(n).size} ".format(n.startSec) +
                                ks.joinToString(" ") { k -> "%.2f:%s%s".format(k.timeSec, k.midi?.let { m -> "%+.0f".format((m - n.midi) * 100) } ?: "-", if (k.guvenilir) "" else "?") })
                        }
                        if (sn == "hata" && nr.accuracy >= 0.5 && System.getenv("HATA_DETAY") == "1")
                            println("HATADETAY ${ad.take(12)} $tad öbür=${o.eser.lines.filter { it.id != line.id }.flatMap { l -> l.notes.filter { it.startSec < n.endSec && it.endSec > n.startSec }.map { "${l.name.take(4)}:${Pitch.name(it.midi)}" } }} t=%.2f süre=%.2f yazılı=${Pitch.name(n.midi)} temiz=%+.0f beklenen=%+.0f ölçülen=${nr.medyanSapma?.let { "%+.0f".format(it) }} sesli=%.2f puan=%.2f".format(n.startSec, n.durationSec, temizSapma[n] ?: 0.0, (temizSapma[n] ?: 0.0) + kayma, nr.voicedRatio, nr.accuracy))
                    }
                }
            }
            var belirsizlikStd: Double? = null
            var belirsizlikKucukStd: Double? = null
            if (belirsizlikKucuk.size >= 5) {
                val ort = belirsizlikKucuk.average()
                belirsizlikKucukStd = kotlin.math.sqrt(belirsizlikKucuk.sumOf { (it - ort) * (it - ort) } / (belirsizlikKucuk.size - 1))
                println("PUAN $ad G5 ölçer belirsizliği (±40/±60 c kaydırma, ${belirsizlikKucuk.size} birim): std %.1f c, ortalama %+.1f c".format(belirsizlikKucukStd, ort))
            }
            if (belirsizlik.size >= 5) {
                val ort = belirsizlik.average(); val sd = kotlin.math.sqrt(belirsizlik.sumOf { (it - ort) * (it - ort) } / (belirsizlik.size - 1))
                belirsizlikStd = sd
                println("PUAN $ad G4 ölçer belirsizliği (±100 c kaydırma, ${belirsizlik.size} birim): std %.1f c, ortalama %+.1f c".format(sd, ort))
            println("PUAN $ad G7 hata eklenen ${hataEklenen[0]} birimin ${hataEklenen[1]} tanesi değerlendirilemedi (%%%.1f)".format(100.0 * hataEklenen[1] / maxOf(1, hataEklenen[0])))
            tumHataEklenen[0] += hataEklenen[0]; tumHataEklenen[1] += hataEklenen[1]
            println("PUAN $ad G6 oktav kararı: şüpheli ${oktavSay[0]}, Basic Pitch'e bakılan ${oktavSay[1]}, düzeltilen ${oktavSay[2]}" + (if (A2_KOR_OKTAV) "; A2 kör adım: bakılan ${oktavSay[3]}, taşınan ${oktavSay[4]}" else "") + " (tüm deneylerde toplam); Basic Pitch süresi %.1f sn".format(bpSure / 1e9))
                tumBelirsizlik += belirsizlik
            }
            yakalama.forEach { (t, a) -> tumHatalar.getOrPut(t) { IntArray(4) }.let { b -> for (i in 0..3) b[i] += a[i] } }
            sinifSay.forEach { (t, a) -> tumSiniflar.getOrPut(t) { IntArray(3) }.let { b -> for (i in 0..2) b[i] += a[i] } }
            println("PUAN $ad sınıfa göre: " + sinifSay.entries.joinToString { (t, a) -> "$t kırmızı ${a[0]}/${a[1]}, sarı/kırmızı ${a[2]}/${a[1]}" })
            println("PUAN $ad hata yakalama (kırmızı/toplam; sınırda sarı+kırmızı): " + yakalama.entries.joinToString { (t, a) -> "$t ${a[0]}/${a[1]}" + if (t.endsWith("40") || t.endsWith("60")) " (sarı/kırmızı ${a[3]})" else "" })
            // X5.1: hızlı nota (< 250 ms) tek başına hata ekleme (X5_GERCEK=1) ve nota düzeyi döküm (her zaman; gözlem)
            if (System.getenv("X5_GERCEK") == "1") x5TekNotaHata(line, o.eser.measures, rap, ses, ayar, bas, bit, ::dogrulanmis, ::unison, x5Hatalar)
            val x5Sirali = rap.notes.distinctBy { it.note.chordGroup }.sortedBy { it.note.startSec }
            val x5Birim = rap.notes.filter { it.grup >= 0 }.groupBy { it.grup }.mapValues { (_, l) -> l.maxOf { it.note.endSec } - l.minOf { it.note.startSec } }
            x5Kayitlar += linkedMapOf("kayit" to ad, "eser" to eserAd, "parti" to line.name, "olcer" to (if (X5_URUN) "urun" else System.getenv("OLCER") ?: "hedefli"),
                "notalar" to x5Sirali.map { r -> linkedMapOf("t" to r.note.startSec, "sure" to r.note.durationSec, "midi" to r.note.midi,
                    "olcu" to (o.eser.measures.getOrNull(r.note.measureIndex - 1)?.label ?: "${r.note.measureIndex}"), "grup" to r.grup,
                    "birim_sure" to (x5Birim[r.grup] ?: r.note.durationSec), "dogrulanmis" to dogrulanmis(r.note), "hizalama_guvensiz" to r.hizalamaGuvensiz,
                    "degerlendirildi" to r.evaluated, "dogruluk" to r.accuracy, "neden" to r.neden?.name, "kisa_birim" to r.kisaBirim) },
                "hatalar" to x5Hatalar)
            sonuc += linkedMapOf("kayit" to ad, "eser" to eserAd, "parti" to line.name, "puan" to rap.overall * 100, "puanDogrulanmis" to puanD,
                "nota" to rap.notes.size, "dogrulanmisNota" to dRap.size, "arkaPlanOrani" to arkaPlan, "hakem" to sayilar, "tempolar" to tempolar,
                "cezaNedenleri" to nedenler, "tolerans" to ayar.toleranceCents, "haksizCeza" to haksiz, "yesilDisi" to yesilDisi, "ayniPerdeArdisik" to ardisikAyni.size, "olcuAsanAyniPerde" to olcuAsan, "bolunmus" to bolunmus, "degerlendirilemeyen" to degerlendirilemeyen, "belirsizlikStd" to belirsizlikStd, "belirsizlikKucukStd" to belirsizlikKucukStd, "olcer" to (System.getenv("OLCER") ?: "hedefli"), "hataDegerlendirilemeyen" to (if (hataEklenen[0] > 0) hataEklenen[1].toDouble() / hataEklenen[0] else 0.0), "yakalama" to yakalama.mapValues { it.value.toList() })
        }
        if (tumBelirsizlik.size >= 5) tumBelirsizlik.average().let { o -> println("PUAN TOPLU G4 ölçer belirsizliği: std %.1f c (${tumBelirsizlik.size} birim)".format(kotlin.math.sqrt(tumBelirsizlik.sumOf { (it - o) * (it - o) } / (tumBelirsizlik.size - 1)))) }
        println("PUAN TOPLU sınıfa göre: " + tumSiniflar.entries.joinToString { (t, a) -> "$t kırmızı ${a[0]}/${a[1]} (%${"%.1f".format(100.0 * a[0] / maxOf(1, a[1]))}), sarı/kırmızı ${a[2]}/${a[1]} (%${"%.1f".format(100.0 * a[2] / maxOf(1, a[1]))})" })
        println("PUAN TOPLU G7 neden kodları (doğrulanmış): $tumKodlar")
        println("PUAN TOPLU G7 kısa birim: ${kisaSay[0]} doğrulanmış nota, haksız ceza ${kisaSay[1]}; hata eklenen ${kisaSay[2]} kısa birimin ${kisaSay[3]} tanesi yakalandı (%%%.1f)".format(100.0 * kisaSay[3] / maxOf(1, kisaSay[2])))
        println("PUAN TOPLU G7 hata eklenen birimlerde değerlendirilemeyen: ${tumHataEklenen[1]}/${tumHataEklenen[0]} (%%%.1f)".format(100.0 * tumHataEklenen[1] / maxOf(1, tumHataEklenen[0])))
        println("PUAN TOPLU yakalama: " + tumHatalar.entries.joinToString { (t, a) -> "$t ${a[0]}/${a[1]} (%${"%.1f".format(100.0 * a[0] / maxOf(1, a[1]))})" })
        File(GercekSesTest.cikti(ozel), "x5-gercek-notalar" + X5_EK + BAS.ek + ".json").writeText(Json.write(mapOf("kayitlar" to x5Kayitlar)))
        File(GercekSesTest.cikti(ozel), "puan-gercek" + (System.getenv("TOL")?.let { "-tol$it" } ?: "") + (System.getenv("ALGISAL")?.takeIf { it.isNotBlank() }?.let { "-alg$it" } ?: "") + X5_EK + (A1_IZGARA?.let { "-izgara$it" } ?: "") + BAS.ek + (A1_YARI?.let { "-$it" } ?: "") + ".json").writeText(Json.write(mapOf("kayitlar" to sonuc, "toplu" to tumHatalar.mapValues { it.value.toList() }, "siniflar" to tumSiniflar.mapValues { it.value.toList() }, "hataDegerlendirilemeyen" to tumHataEklenen.toList(), "nedenKodlari" to tumKodlar, "kisaBirim" to kisaSay.toList(),
            "faktorler" to mapOf("F_A" to (System.getenv("F_A") ?: "0"), "F_B" to (System.getenv("F_B") ?: "0"), "F_C" to (System.getenv("F_C") ?: "1")))))
    }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }
    private val oktavSay = IntArray(5) // şüpheli, Basic Pitch'e bakılan, düzeltilen; A2 kör adım: bakılan, taşınan
    private var bpSure = 0L

    /**
     * X5.1: hızlı notaya (< 250 ms, ≥ 50 ms: [kaydir] sınırı) TEK NOTA olarak hata ekleme (birime değil; Scorer'ın kısa birim
     * kuralı notayı komşularıyla birleştirse de hata yalnız o notadadır). Adaylar: hatasız ölçümde doğru (yeşil) ve
     * doğrulanmış, arka planla aynı perdede olmayan notalar. Türler ±100, ±200 c, oktav; tür başına en çok 24 nota, aynı
     * denemedeki iki nota arasında en az 4 nota. Her hatalı notanın ±3 komşusunun (hatasız ölçümde değerlendirilmiş ve
     * kırmızı olmayan, doğrulanmış) bu denemedeki sonucu da yazılır (zincirleme).
     */
    private fun x5TekNotaHata(line: VoiceLine, olculer: List<Measure>, rap: PerformanceReport, ses: FloatArray, ayar: ScoringSettings, bas: Double, bit: Double,
                              dogrulanmis: (Note) -> Boolean, unison: (Note) -> Boolean, cikti: MutableList<Map<String, Any?>>) {
        val sirali = rap.notes.distinctBy { it.note.chordGroup }.sortedBy { it.note.startSec }
        val sira = sirali.withIndex().associate { (i, r) -> r.note to i }
        val aday = sirali.filter { it.evaluated && it.accuracy >= 0.999 && dogrulanmis(it.note) && !unison(it.note) && it.note.durationSec < 0.25 && it.note.durationSec >= 0.05 }.map { it.note }
        val rnd = Random(line.id.hashCode().toLong() * 31 + 5)
        for ((tad, cent0) in listOf("+100" to 100.0, "-100" to -100.0, "+200" to 200.0, "-200" to -200.0, "oktav" to 0.0)) {
            val kalan = aday.shuffled(rnd).take(24).toMutableList()
            while (kalan.isNotEmpty()) {
                val grup = ArrayList<Note>()
                for (n in kalan.toList()) if (grup.size < 6 && grup.none { abs(sira.getValue(it) - sira.getValue(n)) < 4 }) { grup += n; kalan -= n }
                val y = ses.copyOf()
                for (n in grup) kaydir(y, n.startSec, n.endSec, if (tad == "oktav") (if (n.midi >= 60) -1200.0 else 1200.0) else cent0)
                val r2 = Scorer.evaluate(line, olculer, olc(y), ayar.copy(forgiveOctave = false), bas, bit)
                    .let { x5r(it, y, line, olculer, olc(y), ayar.copy(forgiveOctave = false)) }.notes.associateBy { it.note }
                for (n in grup) {
                    val nr = r2[n] ?: continue
                    val k = sira.getValue(n)
                    val komsu = (k - 3..k + 3).filter { it != k && it in sirali.indices }.map { sirali[it] }
                        .filter { it.evaluated && it.accuracy >= 0.5 && dogrulanmis(it.note) }
                    cikti += linkedMapOf("kaynak" to "x5_tek", "t" to n.startSec, "sure" to n.durationSec, "midi" to n.midi, "tur" to tad,
                        "degerlendirildi" to nr.evaluated, "kirmizi" to (nr.evaluated && nr.accuracy < 0.5), "neden" to nr.neden?.name,
                        "komsu_n" to komsu.size, "komsu_kirmizi" to komsu.count { r2[it.note]?.let { q -> q.evaluated && q.accuracy < 0.5 } == true },
                        "komsu_deg_yok" to komsu.count { r2[it.note]?.evaluated != true })
                }
            }
        }
    }

    /**
     * X5 aile 3 (r): X5_URUN=1 ve X5_YONTEM'de r varsa hızlı pasaj notaları üç kestiricinin oyuyla ([X5Kanit]); Basic Pitch
     * ürünün oktav kanıtlayıcısıyla yalnız pasaj bölgelerinde (a da açıksa bütün kayıtta bir kez, bükülmüş zamanla).
     * Ayar X5_R=E,B (verilmezse [X5Kanit.VARSAYILAN]).
     */
    private fun x5r(rap: PerformanceReport, x: FloatArray, line: VoiceLine, olculer: List<Measure>, ornekler: List<PitchSample>, ayar: ScoringSettings): PerformanceReport {
        if (!(X5_URUN && X5.r)) return rap
        val rAyar = System.getenv("X5_R")?.takeIf { it.isNotBlank() }?.split(',')?.let { X5Kanit.VARSAYILAN.copy(esikCent = it[0].trim().toDouble(), bpEsik = it[1].trim().toDouble()) } ?: X5Kanit.VARSAYILAN
        val sw = OlcumOnbellek.varsayilan.swiftF0(x, sr) { SwiftF0.detect(x, sr) }.sesliEsikle(X2Ayar.URUN.sesliEsik)  // OLCUM_ONBELLEK=1: bit-aynı önbellek
        val kapi = SoyleSonrasiOlcum.kapi(x, sr, com.notauyumu.core.kulliyat.SiniflandiriciKapi.siniflandirici, X2Ayar.URUN, sw, X5)
        val k = if (X5.a) {
            val ez = X5Sinir.eserZamani(x, sr, line, sw, 0.0, null)
            val akt = OlcumOnbellek.varsayilan.basicPitch(x) { BasicPitch.run(bpModel, x) }
            val bp = OktavKarari.NotaKaniti(DoubleArray(akt.nFrames) { ez(BasicPitch.frameToTime(it) * sr) }, akt.note)
            X5Kanit.kanitlar(x, sr, line, sw, kapi, ez, { _, _ -> bp }, rAyar)
        } else X5Kanit.kanitlar(x, sr, line, sw, kapi, { o -> o / sr }, bpKanitlayici(x)::kanit, rAyar)
        return X5Kanit.uygula(rap, olculer, k, X5Kanit.akort(line, ornekler, ayar), ayar, rAyar)
    }

    /** Uygulamanın yolu: ses [ZamanliSes]'e bloklar hâlinde yazılır (kayıt zamanı = eser zamanı), kanıt oradan çıkarılır. */
    private fun bpKanitlayici(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs, calistirici = OlcumOnbellek.varsayilan.basicPitchCalistirici(bpModel))  // OLCUM_ONBELLEK=1: bit-aynı
    }

    /** Uygulamanın perde ölçümü (Android ile aynı ayarlar). */
    /** Görev 5 T1: varsayılan hedef bilgili ölçer (uygulamanın yolu); OLCER=yin eski kör YIN. */
    private var hedefli: ((FloatArray) -> List<PitchSample>)? = null

    /**
     * Görev 7 Ek 1 §5.3: perde ölçümleri önbellekte (girdi sesinin SHA-1'i + parti + ölçer sürümü). Faktöriyel deneyde
     * yalnız puanlama aşaması değişir; aynı ses bir kez ölçülür. PERDE_ONBELLEK=0 kapatır.
     */
    private var onbellekAnahtari: String = ""
    private val onbellekDizin by lazy {
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.isDirectory }
        File(ozel, "onbellek/perde").apply { mkdirs() }
    }

    private fun onbellekli(x: FloatArray, f: (FloatArray) -> List<PitchSample>): List<PitchSample> {
        if (OlcumOnbellek.varsayilan.acik) return OlcumOnbellek.varsayilan.perdeIzi(x, sr, onbellekAnahtari) { f(x) }  // kod sürümlü, kayıpsız (OLCUM_ONBELLEK=1)
        if (System.getenv("PERDE_ONBELLEK") == "0") return f(x)
        val salt = System.getenv("PERDE_ONBELLEK") == "salt" // A1: yalnız önbellekten (ölçüm yok; eksikse durur)
        val md = java.security.MessageDigest.getInstance("SHA-1")
        val bb = java.nio.ByteBuffer.allocate(x.size * 4); bb.asFloatBuffer().put(x); md.update(bb.array())
        md.update(onbellekAnahtari.toByteArray())
        val dosya = File(onbellekDizin, md.digest().joinToString("") { "%02x".format(it) } + ".bin")
        if (dosya.exists()) {
            val d = java.io.DataInputStream(dosya.inputStream().buffered())
            // X5 (p): nota başı da saklanır (anahtar "|x5p" ile ayrı dosya; eski biçim değişmez)
            val nb = X5_URUN && X5.p
            return d.use { List(it.readInt()) { _ -> val t = it.readDouble(); val m = it.readDouble(); val g = it.readBoolean()
                PitchSample(t, m.takeIf { v -> !v.isNaN() }, g, notaBasiSn = if (nb) it.readDouble().takeIf { v -> !v.isNaN() } else null) } }
        }
        check(!salt) { "PERDE_ONBELLEK=salt: ölçüm önbellekte yok (${dosya.name}); ağır ölçüm kuyruktan" }
        val r = f(x)
        java.io.DataOutputStream(dosya.outputStream().buffered()).use { o -> o.writeInt(r.size); r.forEach { p -> o.writeDouble(p.timeSec); o.writeDouble(p.midi ?: Double.NaN); o.writeBoolean(p.guvenilir)
            if (X5_URUN && X5.p) o.writeDouble(p.notaBasiSn ?: Double.NaN) } }
        return r
    }

    private fun olc(x: FloatArray): List<PitchSample> {
        hedefli?.let { h -> return onbellekli(x, h) }
        val ayar = System.getenv("YIN_AYAR")?.split(',')?.map { it.toInt() }
        val guven = System.getenv("YIN_GUVEN")?.toDoubleOrNull() ?: 0.75
        val pt = if (ayar != null) PitchTracker(sr, ayar[0], ayar[1], ayar[2], guven) else PitchTracker(sr, guven = guven)
        val o = pt.push(x)
        return List(o.size / 2) { i -> PitchSample((o[2 * i] - pt.windowSec * sr / 2) / sr, o[2 * i + 1].takeIf { !it.isNaN() }) }
    }

    /** [t0, t1) bölgesini süresini koruyarak [cent] kaydırır (WSOLA + yeniden örnekleme), kenarlar 15 ms geçişli. */
    private fun kaydir(x: FloatArray, t0: Double, t1: Double, cent: Double) {
        val s0 = (t0 * sr).toInt().coerceIn(0, x.size); val s1 = (t1 * sr).toInt().coerceIn(s0, x.size)
        if (s1 - s0 < sr / 20) return
        val pay = (0.05 * sr).toInt()
        val a = maxOf(0, s0 - pay); val b = minOf(x.size, s1 + pay)
        val seg = x.copyOfRange(a, b)
        val r = 2.0.pow(cent / 1200)
        val uzun = TimeStretch.stretch(seg, sr, 1 / r) // r kat uzun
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
