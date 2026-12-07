package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.floor

/**
 * K-076 "referans üstüne kayıt" ölçümü (ön-kayıt docs/olcumler/v5-refustu-onkayit.md §2, M-RU.1–M-RU.6).
 * Külliyat: `scripts/kontrol_refustu_kulliyat.py` → testdata-ozel/kontrol-refustu/<küme>/<örnek>/{kayit.<m4a|ogg|wav>,
 * referans.<wav|ogg>, dogruluk.json}. Kayıt ve çalınan referans okunur (wav doğrudan; m4a/ogg JVM testinde ffmpeg ile —
 * ürün yolu değil), çalınan referans [KontrolGirdisi.calinanReferans]'a verilir (doluyken motor yeri referans hizalamasından bulur, K-076 aşama 1).
 *
 * Yalnız KONTROL_REFUSTU=1 ile koşar (ağır; ölçüm kuyruğundan). Ortam:
 *   KONTROL_REFUSTU_KUME   dev | dev-ek | test | duman (varsayılan dev; test yarısı yalnız kilometre taşında bir kez;
 *                          dev-ek: yalnız kulaklık + eşliksiz, büyük örneklem)
 *   KONTROL_REFUSTU_BOLME  egitim | dis: yalnız <küme>/bolme.json'da o yarıya düşen örnekler (eser bazında bölme, dev ve
 *                          dev-ek); sonuç dizini sonuc/<küme>-<bölme>/ (bölmesiz sonuçların üstüne yazmaz)
 *   KONTROL_REFUSTU_DIZIN  külliyat kökü (varsayılan ../testdata-ozel/kontrol-refustu)
 *   KONTROL_REFUSTU_SINIR  ilk N örnek
 *   KONTROL_REFUSTU_SONUC_KOK  sonuç kökü (varsayılan <kök>/sonuc)
 *   KONTROL_DOKUM          örnek başına sonuç + tanı (scripts/kontrol_refustu_teshis.py girdisi)
 *   KULLIYAT_IS            iş parçacığı
 *   KONTROL_REFUSTU_KALINTI=1  K-076 3(c) kalıntı temizleme (hiza ReferansHizalama'dan, ürün yolu); KONTROL_KALINTI_KAHIN=1
 *                          hizayı dogruluk.json'dan alır (yalnız üst sınır ölçümü); KONTROL_KALINTI_{Q,BETA,GECIKME,ESIKLER,DISLA,SINAMA,SINAMA_ESLIK,TON,TON_BAYRAK,TON_SIZINTI,GECIS,PUAN_KOSUL}
 *   KONTROL_KAHIN_TAM=1    TAM kâhin ([KontrolKahini], ayrıştırma tablosu): yer, hiza (yer bükmesi/bölge) ve kalıntı temizleme hizası
 *                          dogruluk.json'dan ([kahinTam]); bütün koşullar (eşliksizde yalnız yer). Bayraklı ve bayraksız yolda;
 *                          çıktı bayraksızda sonuc/<küme>/kahintam/, bayraklıda etiketin sonunda "-kahintam" (eski çıktıların üstüne yazmaz).
 * Motor: varsayılan ayarlı [SembolikKontrolMotoru] (taban çizgisi = ae11511 motoru). Çıktı <kök>/sonuc/<küme>/refustu.json ve
 * refustu.md. Her satırda ölçütün yanında "değerlendirilemedi" oranı (kural 3).
 *
 * Nota eşleme [NotaDegerlendirme] ile aynı: aynı nota_indeksi, kayıt zamanı (yoksa plan zamanı) ±1,5 sn içinde en yakın motor
 * notası; motor notası yoksa ya da DEGERLENDIRILEMEDI ise gri. Hata yakalama: notayı kapsayan KontrolHatasi (FAZLA hariç;
 * bölüm modunda ERKEN/GEC hariç); FAZLA_NOTA: fazla aralığına değen herhangi bir hata. Yer doğruluğu [KontrolKulliyatTest] ile
 * aynı (±1 ölçü, çalınma ya da yazılı ölçüde).
 */
class KontrolRefustuTest {
    /** Ön-kayıt v5-refustu-kacan §4: KONTROL_EKSIK_KOMSU_KISA=<sn> → [SembolikKontrolMotoru.Ayar.eksikKomsuKisaSn] (yoksa kapalı). */
    private val eksikKomsu = System.getenv("KONTROL_EKSIK_KOMSU_KISA")?.takeIf { it.isNotBlank() }?.toDouble()
    /** Ön-kayıt v5-refustu-kacan §10: KONTROL_OKTAV_BIR=1 → [SembolikKontrolMotoru.Ayar.oktavYalnizBir]. */
    private val oktavBir = System.getenv("KONTROL_OKTAV_BIR") == "1"
    // K-076 yer sınıflaması (docs/olcumler/v5-refustu-yer-siniflama.md): KONTROL_REFUSTU_TUTUS=<ceza> referans → nota DTW tutuş
    // adımı, KONTROL_REFUSTU_YER_KURALI=<0|1> yer kenar kuralı (varsayılan ikisi de kapalı = eski yol)
    private val motor = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar().let { a -> eksikKomsu?.let { a.copy(eksikKomsuKisaSn = it) } ?: a }
        .let { a -> if (oktavBir) a.copy(oktavYalnizBir = true) else a }
        // ek ön-kayıt v5-dod-yakalama §2.3: KONTROL_A_ESLIKSIZ=1 → ayrimYalnizEsliksiz (A1/A2 yalnız referanssız kayıtta)
        .let { a -> if (System.getenv("KONTROL_A_ESLIKSIZ") == "1") a.copy(ayrimYalnizEsliksiz = true) else a }
        .let { a ->
            a.copy(refNotaTutusCezasi = System.getenv("KONTROL_REFUSTU_TUTUS")?.takeIf { it.isNotBlank() }?.toDouble() ?: a.refNotaTutusCezasi,
                refYerKurali = System.getenv("KONTROL_REFUSTU_YER_KURALI")?.takeIf { it.isNotBlank() }?.toInt() ?: a.refYerKurali,
                refYerPay = System.getenv("KONTROL_REFUSTU_YER_PAY")?.takeIf { it.isNotBlank() }?.toDouble() ?: a.refYerPay)
        }
        // v5 DoD yakalama (docs/olcumler/v5-dod-yakalama-onkayit.md): KONTROL_REF_HIZA=0 → ürün varsayılanı gibi referans hizalaması
        // kapalı (KontrolAyari() = referansHizalama false); yoksa ölçüm motorunun eski varsayılanı (true)
        .let { a -> if (System.getenv("KONTROL_REF_HIZA") == "0") a.copy(referansHizalama = false) else a }
        // yöntem H: KONTROL_KULAKLIK_HIZA=1 → [SembolikKontrolMotoru.Ayar.kulaklikHiza]
        .let { a -> if (System.getenv("KONTROL_KULAKLIK_HIZA") == "1") a.copy(kulaklikHiza = true) else a }
        .let { a -> if (System.getenv("KONTROL_KULAKLIK_KABA") == "1") a.copy(kulaklikKaba = true) else a }
        // H5/H6: KONTROL_KULAKLIK_KROMA=1 → kulaklikKroma; KONTROL_KH_KROMA_PAY=<sn> → kulaklikKromaPay (H6)
        .let { a -> if (System.getenv("KONTROL_KULAKLIK_KROMA") == "1") a.copy(kulaklikKroma = true) else a }
        .let { a -> System.getenv("KONTROL_KH_KROMA_PAY")?.takeIf { it.isNotBlank() }?.let { a.copy(kulaklikKromaPay = it.toDouble()) } ?: a }
        .let { a -> System.getenv("KONTROL_KH_YUKARI")?.takeIf { it.isNotBlank() }?.let { a.copy(kulaklikYukariCeza = it.toDouble()) } ?: a })
    /** Çıktı dizini eki (yeni bayrak açıkken; başka koşunun sonucunun üstüne yazılmasın). */
    private val bayrakEk = (eksikKomsu?.let { "-ek$it" } ?: "") + (if (oktavBir) "-ob" else "") +
        (if (System.getenv("KONTROL_REF_HIZA") == "0") "-rh0" else "") + (if (System.getenv("KONTROL_KULAKLIK_HIZA") == "1") "-kh" else "") + (if (System.getenv("KONTROL_KULAKLIK_KABA") == "1") "-kk" else "") +
        (System.getenv("KONTROL_KH_YUKARI")?.takeIf { it.isNotBlank() }?.let { "-ky$it" } ?: "") +
        (if (System.getenv("KONTROL_KULAKLIK_KROMA") == "1") "-kr" else "") + (if (System.getenv("KONTROL_A_ESLIKSIZ") == "1") "-ae" else "") + (System.getenv("KONTROL_KH_KROMA_PAY")?.takeIf { it.isNotBlank() }?.let { "-kp$it" } ?: "")
    // eğitim/dış yarı (geçici kural, ayrı bölme gelene dek): sha1(eser) çift = eğitim. KONTROL_REFUSTU_YARI=egitim|dis
    private val yari = System.getenv("KONTROL_REFUSTU_YARI")?.takeIf { it.isNotBlank() }
    private val yerEtiket = (motor.ayar.refNotaTutusCezasi?.let { "-tu$it" } ?: "") +
        (if (motor.ayar.refYerKurali != 0) "-yk${motor.ayar.refYerKurali}" + (if (motor.ayar.refYerPay != 0.5) "p${motor.ayar.refYerPay}" else "") else "") +
        (yari?.let { "-$it" } ?: "")

    class Ornek(val ad: String, val d: Map<String, Any?>, val s: KontrolSonucu, val sn: Double, val tani: Map<String, Double> = emptyMap())

    @Test
    fun refustuKulliyati() {
        assumeTrue("KONTROL_REFUSTU=1 değil (ağır ölçüm kuyruğundan koşar)", System.getenv("KONTROL_REFUSTU") == "1")
        val kok = (System.getenv("KONTROL_REFUSTU_DIZIN")?.let(::File)
            ?: listOf(File("../testdata-ozel/kontrol-refustu"), File("testdata-ozel/kontrol-refustu")).firstOrNull { it.isDirectory })
            ?.takeIf { it.isDirectory }
        assumeTrue("külliyat yok: python3 scripts/kontrol_refustu_kulliyat.py", kok != null)
        kok!!
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "dev"
        var dizinler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }?.sortedBy { it.name } ?: emptyList()
        val bolme = System.getenv("KONTROL_REFUSTU_BOLME")?.takeIf { it.isNotBlank() }
        if (bolme != null) {
            require(bolme == "egitim" || bolme == "dis") { "KONTROL_REFUSTU_BOLME egitim|dis olmalı: $bolme" }
            val bf = File(kok, "$kume/bolme.json")
            require(bf.isFile) { "bolme.json yok: $bf (python3 scripts/kontrol_refustu_kulliyat.py --yalniz-bolme --kume $kume)" }
            @Suppress("UNCHECKED_CAST")
            val b = Json.parse(bf.readText()) as Map<String, Any?>
            dizinler = dizinler.filter { b[it.name] == bolme }
        }
        // sonuç dizini adı (bölmeliyse "-egitim"/"-dis" eki); çıkarım önbelleği anahtarı küme adıyla kalır (aynı örnekler)
        val sonucAd = if (bolme == null) kume else "$kume-$bolme"
        System.getenv("KONTROL_REFUSTU_SINIR")?.toIntOrNull()?.let { dizinler = dizinler.take(it) }
        yari?.let { y ->
            require(y == "egitim" || y == "dis") { "KONTROL_REFUSTU_YARI: egitim | dis" }
            dizinler = dizinler.filter { dir ->
                @Suppress("UNCHECKED_CAST")
                val es = (Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>)["eser"] as String
                (egitimYarisi(es)) == (y == "egitim")
            }
        }
        assumeTrue("küme boş: $sonucAd", dizinler.isNotEmpty())
        val eserler = HashMap<String, Score>()
        fun eser(id: String): Score = synchronized(eserler) {
            eserler.getOrPut(id) { ScoreCodec.decode(File(kok, "eserler/$id/nota.json").readText()) }
        }

        // K-076 3(c) (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md): KONTROL_REFUSTU_KALINTI=1 → kalıntı temizleme; hiza ürün
        // yolundaki gibi ReferansHizalama'dan (KONTROL_KALINTI_KAHIN=1 ise dogruluk.json'dan, bilinen: üst sınır). Eşikler aynı
        // koşuda (temizleme ve çıkarım ortak).
        if (System.getenv("KONTROL_REFUSTU_KALINTI") == "1") return kalintiKosusu(kok, kume, sonucAd, dizinler, ::eser)

        val tam = System.getenv("KONTROL_KAHIN_TAM") == "1"
        val ornekler = ArrayList<Ornek>()
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = sesOku(kayitF, sr)
            val ref = (d["referans_dosyasi"] as String?)?.let { sesOku(File(dir, it), sr) }
            val e = eser(d["eser"] as String)
            val girdi = KontrolGirdisi(ses, sr, e, d["eser"] as String, d["parti"] as String,
                calinanReferans = ref, calinanReferansOrnekleme = if (ref != null) sr else 0,
                kahin = if (tam) kahinTam(d, e, d["parti"] as String) else null)
            val t0 = System.nanoTime()
            val tani = HashMap<String, Double>()
            val c = CikarimOnbellek.al(kayitF, "refustu-$kume", dir.name) { Cikarim.sesten(ses, sr) }
                .let { Cikarim(it.kareSn, it.kareMidi, it.notalar, EslikAlgisi.puan(ses, sr, it.kareSn, it.kareMidi)) }
            val s = motor.degerlendir(girdi, c, { _, _ -> }, tani)
            System.getenv("KONTROL_DOKUM")?.let { File(it).mkdirs(); File(it, "${dir.name}.json").writeText(s.json()); File(it, "${dir.name}.tani.json").writeText(Json.write(tani)) }
            Ornek(dir.name, d, s, (System.nanoTime() - t0) / 1e9)
        }) { _, o -> ornekler += o }

        val olcum = RefustuOlcum(ornekler, !motor.ayar.notaRitim)
        val json = linkedMapOf<String, Any?>(
            "surum" to 1, "kume" to sonucAd, "ornek_sayisi" to ornekler.size, "motor" to motor.javaClass.simpleName,
            "ayar" to motor.ayar.toString(), "calinan_referans_motora_verildi" to true,
            "hiza" to if (tam) "TAM kâhin: yer, hiza dogruluk.json'dan (KONTROL_KAHIN_TAM)" else "ReferansHizalama (ürün)",
            "olcutler" to olcum.json(), "hedef" to RefustuOlcum.HEDEF, "tanim" to RefustuOlcum.TANIM,
            "analiz_sn_ortalama" to ornekler.map { it.sn }.average(), "ayrinti" to olcum.ayrinti,
        )
        val out = File(sonucKok(kok), (if (tam) "$sonucAd/kahintam" else sonucAd) + (if (bayrakEk.isEmpty()) "" else "/" + bayrakEk.drop(1)) +
            (if (yerEtiket.isNotEmpty()) "/bayraksiz$yerEtiket" else "")).apply { mkdirs() }
        File(out, "refustu.json").writeText(Json.write(json))
        val md = olcum.markdown(sonucAd)
        File(out, "refustu.md").writeText(md)
        println("KONTROL_REFUSTU $sonucAd n=${ornekler.size}${if (tam) " kahintam" else ""} → $out\n$md")
    }

    private fun kalintiKosusu(kok: File, kume: String, sonucAd: String, dizinler: List<File>, eser: (String) -> Score) {
        fun env(ad: String) = System.getenv(ad)?.takeIf { it.isNotBlank() }
        val ka0 = KalintiTemizleyici.Ayar().let { a ->
            a.copy(quantil = env("KONTROL_KALINTI_Q")?.toDouble() ?: a.quantil, beta = env("KONTROL_KALINTI_BETA")?.toDouble() ?: a.beta,
                gecikmeSonra = env("KONTROL_KALINTI_GECIKME")?.toInt() ?: a.gecikmeSonra,
                koristDisla = env("KONTROL_KALINTI_DISLA")?.let { it == "1" } ?: a.koristDisla,
                sizintiSinamaDb = env("KONTROL_KALINTI_SINAMA").let { v -> if (v == null) a.sizintiSinamaDb else if (v == "yok") null else v.toDouble() },
                tonTavanCent = env("KONTROL_KALINTI_TON").let { v -> if (v == null) a.tonTavanCent else if (v == "yok") null else v.toDouble() },
                tonTavanBayrak = env("KONTROL_KALINTI_TON_BAYRAK")?.let { it == "1" } ?: a.tonTavanBayrak,
                // tur 4 (§8): çapraz doğrulamalı sınama eşiği, ton tavanı sızıntı koşulu, geçiş birleştirme
                sinamaEslikKosulu = env("KONTROL_KALINTI_SINAMA_ESLIK")?.let { it == "1" } ?: a.sinamaEslikKosulu,
                tonTavanSizintiR = env("KONTROL_KALINTI_TON_SIZINTI").let { v -> if (v == null) a.tonTavanSizintiR else if (v == "yok") null else v.toDouble() },
                gecisBirlestir = env("KONTROL_KALINTI_GECIS")?.let { it == "1" } ?: a.gecisBirlestir,
                // tur 5 (§9.2 9-A): kayıt bayrağında puanlanan koşulu
                kayitPuanKosulu = env("KONTROL_KALINTI_PUAN_KOSUL")?.let { it == "1" } ?: a.kayitPuanKosulu)
        }
        val esikler = (env("KONTROL_KALINTI_ESIKLER") ?: "${ka0.oranEsikDb}").split(",").map { it.trim().toDouble() }
        // KONTROL_KAHIN_TAM: yer + hiza + temizleme hizası kâhin (öncelikli); KONTROL_KALINTI_KAHIN: yalnız temizleme hizası (eski)
        val tam = env("KONTROL_KAHIN_TAM") == "1"
        val kahin = !tam && env("KONTROL_KALINTI_KAHIN") == "1"
        val kahinEk = if (tam) "-kahintam" else if (kahin) "-kahin" else ""
        // önbellek anahtarı yalnız temizlenmiş sesi belirleyen ayarlardan (karar ayarları çıkarımı değiştirmez)
        val temizEtiket = "kalinti-r2-q${ka0.quantil}-b${ka0.beta}-g${ka0.gecikmeSonra}-d${if (ka0.koristDisla) 1 else 0}" + kahinEk +
            (motor.ayar.refNotaTutusCezasi?.let { "-tu$it" } ?: "")   // temizleme hizası nota eşlemesini de kullanır
        val etiket = "kalinti-r2-q${ka0.quantil}-b${ka0.beta}-g${ka0.gecikmeSonra}-d${if (ka0.koristDisla) 1 else 0}" +
            (ka0.sizintiSinamaDb?.let { "-s$it" } ?: "") + (ka0.tonTavanCent?.let { "-t$it" + (if (ka0.tonTavanBayrak) "b" else "") } ?: "") +
            (if (ka0.sinamaEslikKosulu) "-se" else "") + (ka0.tonTavanSizintiR?.let { "-ts$it" } ?: "") + (if (ka0.gecisBirlestir) "-gb" else "") +
            (if (ka0.kayitPuanKosulu) "-pk" else "") + bayrakEk + kahinEk + yerEtiket
        val motorlar = esikler.map { e -> SembolikKontrolMotoru(motor.ayar.copy(kalinti = ka0.copy(oranEsikDb = e))) }
        val sonuclar = esikler.map { ArrayList<Ornek>() }
        val temizSn = ArrayList<Double>()
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val sr = (d["sr"] as Number).toInt()
            val kayitF = File(dir, d["kayit_dosyasi"] as String)
            val ses = sesOku(kayitF, sr)
            val ref = (d["referans_dosyasi"] as String?)?.let { sesOku(File(dir, it), sr) }
            @Suppress("UNCHECKED_CAST")
            val ry = (d["refustu"] as Map<String, Any?>?)?.get("referans_yeri") as Map<String, Any?>?
            @Suppress("UNCHECKED_CAST")
            val hizaK = if (!kahin) null else ry?.let { y ->
                KalintiTemizleyici.ReferansHizasi((y["parcalar"] as List<Map<String, Any?>>).map {
                    KalintiTemizleyici.HizaParcasi((it["kayit_bas"] as Number).toDouble(), (it["kayit_son"] as Number).toDouble(),
                        (it["referans_bas"] as Number).toDouble(), (it["hiz"] as Number).toDouble())
                }, (y["bas_bosluk_sn"] as Number).toDouble())
            }
            val e = eser(d["eser"] as String)
            val kt = if (tam) kahinTam(d, e, d["parti"] as String) else null
            val girdi = KontrolGirdisi(ses, sr, e, d["eser"] as String, d["parti"] as String,
                calinanReferans = ref, calinanReferansOrnekleme = if (ref != null) sr else 0, calinanHiza = kt?.hiza ?: hizaK, kahin = kt)
            val t0 = System.nanoTime()
            // ürün yolu: SembolikKontrolMotoru.kontrolEt ile aynı (hiza ham kayıttan, yer de aynı hizayı kullanır; tam kâhinde verilen hiza)
            val on = motor.referansOnHizala(girdi)
            val hiza = girdi.calinanHiza ?: on?.kalintiHizasi
            val t = if (ref != null && hiza != null) KalintiTemizleyici.temizle(ses, sr, ref, sr, hiza, e, d["parti"] as String, ka0) else null
            val tsn = (System.nanoTime() - t0) / 1e9
            // tur 3 (§7.1): sızıntı yoksa ürün yolu gibi bayraksız (ham sesten çıkarım, bayraksız koşunun önbelleği)
            var yok = t?.sizintiYok == true
            // tur 4 (§8.1): ham seste K-051 eşlik puanı eşik üstüyse "sızıntı yok" geçersiz (ürün yolu gibi)
            if (yok && ka0.sinamaEslikKosulu) {
                val ch = CikarimOnbellek.al(kayitF, "refustu-$kume", dir.name) { Cikarim.sesten(ses, sr) }
                val p = EslikAlgisi.puan(ses, sr, ch.kareSn, ch.kareMidi)
                if (!p.isNaN() && p >= motor.ayar.eslikEsik) yok = false
            }
            val sesC = if (yok) ses else t?.ses ?: ses
            val c = CikarimOnbellek.al(kayitF, if (yok || t == null) "refustu-$kume" else "refustu-$kume-$temizEtiket", dir.name) { Cikarim.sesten(sesC, sr) }
                .let { Cikarim(it.kareSn, it.kareMidi, it.notalar, EslikAlgisi.puan(sesC, sr, it.kareSn, it.kareMidi)) }
            val out = motorlar.map { m ->
                val t1 = System.nanoTime()
                val tani = HashMap<String, Double>()
                if (yok) tani["sizinti_yok"] = 1.0
                val s = m.degerlendir(girdi, c, { _, _ -> }, tani, t?.takeUnless { yok }?.kararAyari(m.ayar.kalinti!!), on)
                Ornek(dir.name, d, s, tsn + (System.nanoTime() - t1) / 1e9, tani)
            }
            System.getenv("KONTROL_DOKUM")?.let { File(it).mkdirs(); File(it, "${dir.name}.$etiket.json").writeText(out.last().s.json()) }
            out to tsn
        }) { _, (out, tsn) -> out.forEachIndexed { i, o -> sonuclar[i] += o }; temizSn += tsn }
        val ozet = StringBuilder("KONTROL_REFUSTU_KALINTI $sonucAd n=${dizinler.size} $etiket temizleme ort ${"%.2f".format(temizSn.average())} sn\n")
        for ((i, e) in esikler.withIndex()) {
            val olcum = RefustuOlcum(sonuclar[i], !motor.ayar.notaRitim)
            val out = File(sonucKok(kok), "$sonucAd/$etiket/e$e").apply { mkdirs() }
            File(out, "refustu.json").writeText(Json.write(linkedMapOf<String, Any?>(
                "surum" to 1, "kume" to sonucAd, "ornek_sayisi" to sonuclar[i].size, "motor" to "SembolikKontrolMotoru+KalintiTemizleyici",
                "ayar" to motorlar[i].ayar.toString(), "hiza" to if (tam) "TAM kâhin: yer, hiza ve temizleme hizası dogruluk.json'dan (KONTROL_KAHIN_TAM)" else if (kahin) "dogruluk.json (bilinen, kâhin; yalnız temizleme)" else "ReferansHizalama (ürün)", "olcutler" to olcum.json(),
                "hedef" to RefustuOlcum.HEDEF, "tanim" to RefustuOlcum.TANIM, "temizleme_sn_ortalama" to temizSn.average(),
                "ayrinti" to olcum.ayrinti)))
            val md = olcum.markdown(sonucAd)
            File(out, "refustu.md").writeText(md)
            ozet.append("\n### eşik $e dB\n").append(md)
        }
        println(ozet)
    }

    companion object {
        /** Sonuç kökü: KONTROL_REFUSTU_SONUC_KOK (aynı külliyatı koşan başka işlerin üstüne yazmamak için) ya da <kök>/sonuc. */
        fun sonucKok(kok: File): File =
            System.getenv("KONTROL_REFUSTU_SONUC_KOK")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(kok, "sonuc")

        /** Geçici eğitim/dış bölmesi: sha1(eser kimliği) tamsayı olarak çiftse eğitim. */
        fun egitimYarisi(eser: String): Boolean =
            (java.security.MessageDigest.getInstance("SHA-1").digest(eser.toByteArray()).last().toInt() and 1) == 0

        /**
         * TAM kâhin (KONTROL_KAHIN_TAM): yer = dogruluk.json `yer` (açılmış ölçü aralığı); hiza = `refustu.referans_yeri` parçaları
         * (kayıt sn ↔ referans sn) + referans sn ↔ nota sn eşlemesi. Eşleme noktaları üreticinin tempo eğrisinin (eser sn =
         * esle(yazılı sn)) örnekleri: ölçü başları (`olcu_basi_referans_sn` ↔ açılmış ölçü başı) ve her nota (`plan_bas` kayıt sn →
         * kendi geçişinin parçasıyla referans sn ↔ yazılı sn). Eski kâhin (basBosluk, eşlemesiz) tempo eğrisini yok sayıyordu.
         * Referans yoksa (eşliksiz) yalnız yer.
         */
        @Suppress("UNCHECKED_CAST")
        fun kahinTam(d: Map<String, Any?>, e: Score, parti: String): KontrolKahini {
            val y = d["yer"] as Map<String, Any?>
            val yer = if (y["var"] == true) (y["olcu_bas"] as Number).toInt()..(y["olcu_son"] as Number).toInt() else null
            val ry = (d["refustu"] as Map<String, Any?>?)?.get("referans_yeri") as Map<String, Any?>? ?: return KontrolKahini(yer, null)
            val parcalar = (ry["parcalar"] as List<Map<String, Any?>>).map {
                KalintiTemizleyici.HizaParcasi((it["kayit_bas"] as Number).toDouble(), (it["kayit_son"] as Number).toDouble(),
                    (it["referans_bas"] as Number).toDouble(), (it["hiz"] as Number).toDouble())
            }
            val nk = ArrayList<Pair<Double, Double>>()   // (nota sn, referans sn)
            val acik = e.formaGoreAc()
            val ob = (ry["olcu_basi_referans_sn"] as List<Any?>).map { (it as Number).toDouble() }
            if (ob.size == acik.measures.size) ob.forEachIndexed { k, r -> nk += acik.measures[k].startSec to r }
            val yz = SembolikKontrolMotoru.yaziliNotalar(e, parti).associateBy { it.indeks to it.olcu }
            for (n in d["notalar"] as List<Map<String, Any?>>) {
                val w = yz[(n["nota_indeksi"] as Number).toInt() to (n["olcu"] as Number).toInt()] ?: continue
                val p = parcalar.getOrNull((n["gecis"] as Number).toInt()) ?: continue
                val pb = (n["plan_bas"] as Number?)?.toDouble() ?: continue
                nk += w.basSn to p.referansBas + (pb - p.kayitBas) * p.hiz
            }
            val sirali = nk.sortedWith(compareBy({ it.first }, { it.second }))
            val tut = ArrayList<Pair<Double, Double>>()
            for (q in sirali) if (tut.isEmpty() || (q.first > tut.last().first + 1e-6 && q.second > tut.last().second + 1e-6)) tut += q
            val eslem = ReferansNotaEslemesi(DoubleArray(tut.size) { tut[it].second }, DoubleArray(tut.size) { tut[it].first }, 1.0)
            return KontrolKahini(yer, KalintiTemizleyici.ReferansHizasi(parcalar, (ry["bas_bosluk_sn"] as Number).toDouble(), eslem))
        }

        /** wav (üreticinin 16 bit tek kanal yazdığı) doğrudan; öbürü ffmpeg ile [sr] Hz tek kanal float (yalnız JVM ölçümü). */
        fun sesOku(f: File, sr: Int): FloatArray {
            if (f.name.endsWith(".wav")) return KulliyatVeri.wav(f)
            val p = ProcessBuilder("ffmpeg", "-v", "error", "-nostdin", "-i", f.path, "-ac", "1", "-ar", "$sr", "-f", "f32le", "-")
                .redirectError(ProcessBuilder.Redirect.INHERIT).start()
            val b = p.inputStream.readBytes()
            check(p.waitFor() == 0) { "ffmpeg çözemedi: $f" }
            val fb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            return FloatArray(fb.remaining()).also { fb.get(it) }
        }
    }
}

/** M-RU.1–M-RU.6 sayaçları ve alt gruplar (ön-kayıt §2). */
class RefustuOlcum(private val ornekler: List<KontrolRefustuTest.Ornek>, private val bolumModu: Boolean) {
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.m(k: String) = this[k] as Map<String, Any?>?
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.l(k: String) = (this[k] as List<Any?>?).orEmpty().map { it as Map<String, Any?> }
    private fun Any?.d() = (this as Number?)?.toDouble()
    private fun Any?.i() = (this as Number).toInt()

    class Satir {
        var kayit = 0; var guvenilmez = 0; var kayitBulamadi = 0
        var yerN = 0; var yerDogru = 0; var yerYanlis = 0; var yerBulamadi = 0
        var nota = 0; var notaGri = 0
        var temiz = 0; var temizGri = 0; var temizDeg = 0; var temizKirmizi = 0
        var hata = 0; var hataGri = 0; var hataYak = 0
        var susarKayit = 0; var susarDegYok = 0; var susarBeklenen = 0; var susarMotorNota = 0; var susarDogru = 0; var susarHatali = 0
        /** Susar: yer bulunan kayıt; kayıt düzeyi "güvenilir değil" bayrağından ÖNCE puanlanan / yeşil nota (motor tanısı, kalıntı yolu). */
        var susarYer = 0; var susarOnPuan = 0; var susarOnYesil = 0

        private fun o(a: Int, b: Int): Double? = if (b == 0) null else a.toDouble() / b
        fun json(): Map<String, Any?> = linkedMapOf(
            "kayit" to kayit,
            "M-RU.1_yer" to linkedMapOf("n" to yerN, "dogru_yer_orani" to o(yerDogru, yerN), "yanlis_yer_orani" to o(yerYanlis, yerN),
                "degerlendirilemedi_orani" to o(yerBulamadi, yerN)),
            "M-RU.2_susar" to linkedMapOf("kayit" to susarKayit, "beklenen_nota" to susarBeklenen, "motor_nota" to susarMotorNota,
                "puanlanan" to susarDogru + susarHatali, "puanlanan_orani" to o(susarDogru + susarHatali, susarBeklenen),
                "dogru_yesil" to susarDogru, "hatali_kirmizi" to susarHatali,
                "yer_bulunan_kayit" to susarYer, "bayrak_oncesi_puanlanan" to susarOnPuan, "bayrak_oncesi_yesil" to susarOnYesil,
                "bayrak_oncesi_puanlanan_orani" to o(susarOnPuan, susarBeklenen),
                "degerlendirilemedi_orani" to o(susarDegYok, susarKayit)),
            "M-RU.3_haksiz" to linkedMapOf("n_nota" to temiz, "degerlendirilen" to temizDeg, "haksiz_ceza_orani" to o(temizKirmizi, temizDeg),
                "degerlendirilemedi_orani" to o(temizGri, temiz)),
            "M-RU.4_yakalama" to linkedMapOf("n" to hata, "yakalama_orani" to o(hataYak, hata), "degerlendirilemedi_orani" to o(hataGri, hata)),
            "M-RU.5_gri" to linkedMapOf("n_nota" to nota, "gri_orani" to o(notaGri, nota)),
            "M-RU.6_guvenilmez" to linkedMapOf("kayit" to kayit, "guvenilmez_orani" to o(guvenilmez, kayit),
                "degerlendirilemedi_orani" to o(kayitBulamadi, kayit)),
        )
    }

    private val satirlar = sortedMapOf<String, Satir>()
    val ayrinti = ArrayList<Map<String, Any?>>()

    init { for (o in ornekler) topla(o) }

    /** Örneğin girdiği satırlar. ANA = referans üstüne (kosul refustu). */
    private fun gruplar(d: Map<String, Any?>): List<String> {
        val r = d.m("refustu")!!
        val kosul = d["kosul"] as String
        val out = mutableListOf("TUMU", "kosul:$kosul")
        val partili = r["koristin_partisi_var"] == true
        val duraklatmali = r.l("duraklatmalar").isNotEmpty() || r.l("geri_sarmalar").isNotEmpty()
        when (kosul) {
            "refustu" -> {
                out += listOf("ANA", "ANA:tur:${r["tur"]}", if (partili) "ANA:korist_partisi_var" else "ANA:korist_partisi_yok",
                    if (d["hatali"] == true) "ANA:hatali_korist" else "ANA:temiz_korist",
                    "ANA:kayit_kodek:${r.m("kodek")!!.m("kayit")!!["bicim"]}", "ANA:hoparlor:${r.m("hoparlor")?.get("tur")}")
                out += if (duraklatmali) "ANA:duraklatmali" else "ANA:duraklatmasiz"
                if (r.l("geri_sarmalar").isNotEmpty()) out += "ANA:geri_sarmali"
                r["duzey_db"].d()?.let { db -> val a = (floor(db / 6.0) * 6).toInt(); out += "ANA:duzey:[$a,${a + 6})" }
            }
            "susar" -> {
                out += "susar:tur:${r["tur"]}"
                if (partili) out += "susar:korist_partisi_var"
            }
            "kulaklik" -> if (duraklatmali) out += "kulaklik:duraklatmali"
        }
        return out
    }

    private fun yerDogruMu(d: Map<String, Any?>, y: YerSonucu.Bulundu): Boolean {
        val yer = d.m("yer")!!
        val tb = yer["olcu_bas"].i(); val ts = yer["olcu_son"].i()
        if (abs(y.olcuBas - tb) <= 1 && abs(y.olcuSon - ts) <= 1) return true
        val esl = (yer["olcu_eslemesi"] as List<*>).map { (it as Number).toInt() }
        fun yz(o: Int) = esl.getOrNull(o - 1) ?: -1000
        return abs(yz(y.olcuBas) - yz(tb)) <= 1 && abs(yz(y.olcuSon) - yz(ts)) <= 1
    }

    private fun topla(o: KontrolRefustuTest.Ornek) {
        val d = o.d; val s = o.s
        val ss = gruplar(d).map { satirlar.getOrPut(it) { Satir() } }
        val susar = d["kosul"] == "susar"
        val bulundu = s.yer is YerSonucu.Bulundu
        ss.forEach { it.kayit++; if (s.eslikNedeniyleGuvenilmez) it.guvenilmez++; if (!bulundu) it.kayitBulamadi++ }
        val benim = s.notalar.groupBy { it.notaIndeksi }
        fun hataOf(n: KontrolNotasi): KontrolHatasi? = s.hatalarAcik().firstOrNull { h ->
            h.tur != HataTuru.FAZLA_NOTA && !(bolumModu && (h.tur == HataTuru.ERKEN || h.tur == HataTuru.GEC)) &&
                n.notaIndeksi in h.notaIndeksleri && n.olcu in h.olcuBas..h.olcuSon
        }
        var yerSonuc: String? = null
        var yakalanan = 0; var hataN = 0; var kirmizi = 0; var gri = 0
        if (susar) {
            val puanlanan = s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
            ss.forEach {
                it.susarKayit++; if (!bulundu || s.eslikNedeniyleGuvenilmez) it.susarDegYok++
                if (bulundu) it.susarYer++
                it.susarOnPuan += (o.tani["puanlanan_bayrak_oncesi"] ?: 0.0).toInt(); it.susarOnYesil += (o.tani["yesil_bayrak_oncesi"] ?: 0.0).toInt()
                it.susarBeklenen += d.l("notalar").size; it.susarMotorNota += s.notalar.size
                it.susarDogru += s.notalar.count { n -> n.durum == NotaDurumu.DOGRU }
                it.susarHatali += s.notalar.count { n -> n.durum == NotaDurumu.HATALI }
            }
            yerSonuc = "susar"
            gri = s.notalar.size - puanlanan
        } else {
            if (d.m("yer")!!["var"] == true) {
                val y = s.yer
                yerSonuc = when {
                    y !is YerSonucu.Bulundu -> "bulamadim"
                    yerDogruMu(d, y) -> "dogru"
                    else -> "yanlis_yer"
                }
                ss.forEach {
                    it.yerN++
                    when (yerSonuc) { "dogru" -> it.yerDogru++; "yanlis_yer" -> it.yerYanlis++; else -> it.yerBulamadi++ }
                }
            }
            val fazlalar = d.l("fazla_notalar")
            for (n in d.l("notalar")) {
                val tRef = n["kayit_bas"].d() ?: n["plan_bas"].d() ?: 0.0
                val bn = benim[n["nota_indeksi"].i()]?.filter { it.kayitBasSn != null && abs(it.kayitBasSn - tRef) <= 1.5 }
                    ?.minByOrNull { abs(it.kayitBasSn!! - tRef) }
                val g = bn == null || bn.durum == NotaDurumu.DEGERLENDIRILEMEDI
                ss.forEach { it.nota++; if (g) it.notaGri++ }
                if (g) gri++
                val h = n.m("hata")
                // K-079 "son geçiş kazanır": geri sarmada sonraki geçişte yeniden söylenen notanın önceki söyleyişindeki hata
                // yakalama paydasından çıkar (üreteç `onceki_gecis`; v3 + K-079 etiketi; eski külliyatta alan yok → eski sayım)
                if (h != null && n["onceki_gecis"] == true) continue
                if (h != null) {
                    val yak = if (h["tur"] == "FAZLA_NOTA") {
                        val f = fazlalar.firstOrNull { it["ardindan_nota"].i() == n["nota_indeksi"].i() &&
                            it["kayit_bas"].d()!! >= (n["kayit_bas"].d() ?: 0.0) - 0.05 && it["kayit_bas"].d()!! <= (n["kayit_son"].d() ?: 0.0) + 0.3 }
                        f != null && s.hatalarAcik().any { it.kayitSonSn > f["kayit_bas"].d()!! && it.kayitBasSn < f["kayit_son"].d()!! }
                    } else bn != null && hataOf(bn) != null
                    hataN++; if (yak) yakalanan++
                    ss.forEach { it.hata++; if (g) it.hataGri++; if (yak) it.hataYak++ }
                } else if (n["etkilenen"] != true) {
                    val k = !g && bn!!.durum == NotaDurumu.HATALI
                    if (k) kirmizi++
                    ss.forEach { it.temiz++; if (g) it.temizGri++ else { it.temizDeg++; if (k) it.temizKirmizi++ } }
                }
            }
        }
        val r = d.m("refustu")!!
        ayrinti += linkedMapOf("ornek" to o.ad, "eser" to d["eser"], "kosul" to d["kosul"], "tur" to r["tur"], "hatali" to d["hatali"],
            "duzey_db" to r["duzey_db"], "yer" to yerSonuc, "guvenilmez" to s.eslikNedeniyleGuvenilmez,
            "bulunan" to (s.yer as? YerSonucu.Bulundu)?.let { mapOf("olcu_bas" to it.olcuBas, "olcu_son" to it.olcuSon) },
            "nota" to d.l("notalar").size, "motor_nota" to s.notalar.size, "gri" to gri, "hata" to hataN, "yakalanan" to yakalanan,
            "haksiz_kirmizi" to kirmizi, "dogru_yesil" to s.notalar.count { it.durum == NotaDurumu.DOGRU }, "analiz_sn" to o.sn)
    }

    fun json(): Map<String, Any?> = satirlar.mapValues { it.value.json() }

    fun markdown(kume: String): String {
        fun p(x: Any?) = (x as Double?)?.let { "%" + "%.1f".format(it * 100) } ?: "—"
        val sb = StringBuilder()
        sb.append("Referans üstüne kayıt ölçümü (K-076, M-RU.1–6), küme `$kume`, ${ornekler.size} örnek. Parantez: değ. yok.\n\n")
        sb.append("| Grup | Kayıt | M-RU.1 yer | M-RU.2 susarken puanlanan (yeşil) | M-RU.3 haksız | M-RU.4 yakalama | M-RU.5 gri | M-RU.6 güvenilmez |\n")
        sb.append("|---|---|---|---|---|---|---|---|\n")
        for ((g, s) in satirlar) {
            @Suppress("UNCHECKED_CAST") val j = s.json().mapValues { it.value as? Map<String, Any?> }
            val y = j["M-RU.1_yer"]!!; val su = j["M-RU.2_susar"]!!; val h = j["M-RU.3_haksiz"]!!; val yk = j["M-RU.4_yakalama"]!!
            val gr = j["M-RU.5_gri"]!!; val gv = j["M-RU.6_guvenilmez"]!!
            sb.append("| $g | ${s.kayit} | ${if (s.yerN == 0) "—" else "${p(y["dogru_yer_orani"])} (${p(y["degerlendirilemedi_orani"])}) n=${s.yerN}"} | ")
            sb.append(if (s.susarKayit == 0) "— | " else "${p(su["puanlanan_orani"])} (${su["dogru_yesil"]}) (${p(su["degerlendirilemedi_orani"])}) " +
                "[yer ${s.susarYer}/${s.susarKayit}; bayrak öncesi ${p(su["bayrak_oncesi_puanlanan_orani"])} (${s.susarOnYesil})] | ")
            sb.append("${if (s.temiz == 0) "—" else "${p(h["haksiz_ceza_orani"])} (${p(h["degerlendirilemedi_orani"])})"} | ")
            sb.append("${if (s.hata == 0) "—" else "${p(yk["yakalama_orani"])} (${p(yk["degerlendirilemedi_orani"])}) n=${s.hata}"} | ")
            sb.append("${if (s.nota == 0) "—" else p(gr["gri_orani"])} | ${p(gv["guvenilmez_orani"])} (${p(gv["degerlendirilemedi_orani"])}) |\n")
        }
        sb.append("\nHedef (ana satır): yer ≥ %99 (duraklatmalı ≥ %98); susarken puanlanan ≤ %1, yeşil 0; haksız ≤ %5; yakalama ≥ %98; ")
        sb.append("gri ≤ %10; güvenilmez ≤ %5.\n")
        return sb.toString()
    }

    companion object {
        val HEDEF: Map<String, Any?> = linkedMapOf(
            "M-RU.1" to mapOf("dogru_yer_en_az" to 0.99, "duraklatmali_en_az" to 0.98),
            "M-RU.2" to mapOf("puanlanan_en_cok" to 0.01, "yesil" to 0),
            "M-RU.3" to mapOf("haksiz_en_cok" to 0.05), "M-RU.4" to mapOf("yakalama_en_az" to 0.98, "korist_partisi_var_en_az" to 0.98),
            "M-RU.5" to mapOf("gri_en_cok" to 0.10), "M-RU.6" to mapOf("guvenilmez_en_cok" to 0.05),
        )
        val TANIM: Map<String, Any?> = linkedMapOf(
            "M-RU.1" to "korist söyleyen kayıtta (susar hariç, yer var) bulunan yer ±1 ölçü; değ. yok = bulamadım",
            "M-RU.2" to "susar kayıtlarında motorun DOGRU/HATALI dediği nota / referansta çalınan korist partisi notası; yeşil = DOGRU sayısı; değ. yok = yer bulunamayan ya da güvenilmez kayıt",
            "M-RU.3" to "hatasız, etkilenmemiş korist notasından değerlendirilenlerde HATALI oranı; değ. yok = gri",
            "M-RU.4" to "PERDE/OKTAV/EKSIK_NOTA: eşlenen notayı kapsayan hata; FAZLA_NOTA: fazla aralığına değen hata; değ. yok = gri; K-079: geri sarmada sonraki geçişte yeniden söylenen notanın önceki söyleyişi (onceki_gecis) paydada değil",
            "M-RU.5" to "korist notalarından eşleşmeyen ya da DEGERLENDIRILEMEDI oranı (susar hariç)",
            "M-RU.6" to "eslikNedeniyleGuvenilmez kayıt oranı; değ. yok = yer bulunamayan kayıt",
        )
    }
}
