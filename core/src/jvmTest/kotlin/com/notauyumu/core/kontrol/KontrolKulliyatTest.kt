package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.cikarma.SestenNotaCikarma
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * v5 F1 ölçüm iskeleti: `scripts/kontrol_kulliyat.py` külliyatını (testdata-ozel/kontrol/<küme>/<örnek>/{kayit.wav,
 * dogruluk.json}, eserler/<eser>/nota.json) okur, bir [KontrolMotoru] üzerinden v5 DoD ölçütlerini JSON'a yazar.
 *
 * Yalnız KONTROL_KULLIYAT=1 ile koşar (aksi halde hemen geçer; külliyat depoda yok). Ortam:
 *   KONTROL_KULLIYAT_KUME  dev | test | duman (varsayılan dev; test kümesi YALNIZ bir kez, F6'da)
 *   KONTROL_DIZIN          külliyat kökü (varsayılan ../testdata-ozel/kontrol)
 *   KONTROL_KULLIYAT_SINIR ilk N örnek
 *   KULLIYAT_IS            iş parçacığı sayısı (KulliyatVeri.isSayisi)
 * Çıktı: <kök>/sonuc/<küme>/kontrol.json. Her satırda n, oranlar ve `degerlendirilemedi_orani` bulunur (kural 3: o oranı
 * yükselterek gelen iyileşme sayılmaz).
 *
 * Motor F2'den beri [SembolikKontrolMotoru] (çıkarım `build/kontrol-onbellek`'te önbellekli; sonuç aynı, yalnız hız).
 * `KONTROL_MOTOR=yer` F1'in yalnız yer bulan [YerBulmaMotoru]'nu koşturur. Nota düzeyi ölçütler [NotaDegerlendirme]'de.
 *
 * Yer doğruluğu: bulunan [olcuBas, olcuSon] gerçek aralıkla çalınma ölçüsünde ya da (tekrarlı/formlu eserde aynı müzik) yazılı
 * ölçüde ±1 ölçü içinde ise DOĞRU; başka yer YANLIŞ; bulunamadi "bulamadim". İlgisiz kayıtta beklenen bulamadim
 * (doğru ret); bulunduysa yanlış yer.
 */
class KontrolKulliyatTest {
    /** Yalnız yer bulma yapan geçici motor (F2'de tam [KontrolMotoru] ile değişir). */
    class YerBulmaMotoru : KontrolMotoru {
        override fun kontrolEt(girdi: KontrolGirdisi, ilerleme: (adim: String, oran: Double) -> Unit): KontrolSonucu {
            ilerleme("notalar", 0.1)
            val cikan = SestenNotaCikarma.cikar(girdi.ses, girdi.ornekleme)
            val kayit = cikan.map { SembolikHizalama.KayitNotasi(it.midi.toDouble(), it.basSn, it.sonSn - it.basSn) }
            val acik = girdi.eser.formaGoreAc()
            val hat = acik.lines.firstOrNull { it.name == girdi.parti } ?: acik.lines.first { !it.accompaniment }
            val yazili = hat.notes.sortedBy { it.startSec }.mapIndexed { i, n -> SembolikHizalama.YaziliNota(i, n.measureIndex, n.midi, n.durationSec) }
            ilerleme("yer", 0.6)
            val s = SembolikHizalama.bul(kayit, yazili)
            ilerleme("bitti", 1.0)
            return KontrolSonucu(girdi.eserId, girdi.parti, girdi.kaynak, s.yer, emptyList(), emptyList(), null)
        }
    }

    /** F2 gerçek motoru; KONTROL_MOTOR=yer ise F1'in yalnız yer bulan motoru. */
    private val gercek = SembolikKontrolMotoru(ayarOrtamdan())
    private val motor: KontrolMotoru = if (System.getenv("KONTROL_MOTOR") == "yer") YerBulmaMotoru() else gercek

    /** Ortamdan ayar (yalnız geliştirme; ürün varsayılanı [SembolikKontrolMotoru.Ayar]). */
    private fun ayarOrtamdan(): SembolikKontrolMotoru.Ayar {
        var a = SembolikKontrolMotoru.Ayar()
        System.getenv("KONTROL_PERDE_ESIK")?.toDoubleOrNull()?.let { a = a.copy(perdeEsikCent = it) }
        System.getenv("KONTROL_RITIM_ESIK")?.toDoubleOrNull()?.let { a = a.copy(ritimEsikMs = it) }
        System.getenv("KONTROL_ESLIK_ESIK")?.toDoubleOrNull()?.let { a = a.copy(eslikEsik = it) }
        System.getenv("KONTROL_Z_MUTLAK")?.toDoubleOrNull()?.let { SembolikHizalama.Z_ESIK_MUTLAK = it }
        // tur 2 (ön-kayıt docs/olcumler/v5-f2-tur2-onkayit.md)
        System.getenv("KONTROL_RITIM_SIGMA")?.toDoubleOrNull()?.let { a = a.copy(ritimSigmaKat = it) }
        System.getenv("KONTROL_RITIM_BANT")?.toDoubleOrNull()?.let { a = a.copy(ritimBantMs = it) }
        System.getenv("KONTROL_RITIM_TAVAN")?.toDoubleOrNull()?.let { a = a.copy(ritimTavanMs = it) }
        System.getenv("KONTROL_OKTAV_OTESI")?.let { a = a.copy(oktavOtesiGri = it == "1") }
        System.getenv("KONTROL_YER_BANT")?.toIntOrNull()?.let { a = a.copy(yerPerdeBandi = it) }
        System.getenv("KONTROL_OZDES")?.toDoubleOrNull()?.let { a = a.copy(ozdesOran = it) }
        System.getenv("KONTROL_OZDES_MUTLAK")?.let { a = a.copy(ozdesMutlak = it == "1") }
        System.getenv("KONTROL_YER_EN_AZ")?.toIntOrNull()?.let { a = a.copy(yerEnAzNota = it) }
        System.getenv("KONTROL_KESIK")?.toDoubleOrNull()?.let { a = a.copy(kesikSonSn = it) }
        System.getenv("KONTROL_BITIS_CAPA")?.let { a = a.copy(bitisCapasi = it == "1") }
        // K-072 (ön-kayıt docs/olcumler/v5-bolum-ritim-onkayit.md): KONTROL_NOTA_RITIM=1 eski tek nota ERKEN/GEC (bölüm uyarısı kapalı)
        if (System.getenv("KONTROL_NOTA_RITIM") == "1") a = a.copy(notaRitim = true, bolumRitim = null)
        // K-075 (a) (ön-kayıt docs/olcumler/v5-ritim-iki-onkayit.md): KONTROL_GIRIS_Z=c giriş uyarısını açar
        System.getenv("KONTROL_GIRIS_Z")?.toDoubleOrNull()?.let { z -> a = a.copy(girisRitim = GirisRitim.Ayar(z = z)) }
        System.getenv("KONTROL_BOLUM_Z")?.toDoubleOrNull()?.let { z -> a = a.copy(bolumRitim = (a.bolumRitim ?: BolumRitim.Ayar()).copy(z = z)) }
        // K-075 (b) (ön-kayıt docs/olcumler/v5-ritim-egilim-onkayit.md): KONTROL_EGILIM_Z=c eğilim uyarısını açar
        System.getenv("KONTROL_EGILIM_Z")?.toDoubleOrNull()?.let { z -> a = a.copy(ritimEgilim = (a.ritimEgilim ?: RitimEgilim.Ayar()).copy(z = z)) }
        return a
    }

    private class Sonuc(val dogruluk: Map<String, Any?>, val yer: YerSonucu, val sn: Double, val cikanNota: Int, val kontrol: KontrolSonucu,
        val tani: Map<String, Double> = emptyMap())

    /**
     * K-075 (b): sentetik eserlerin rit./fermata işaretli YAZILI ölçüleri (nota.json bu işaretleri taşımaz; üreteçten,
     * scripts/kontrol_ritim_egilim.py isaret). KONTROL_EGILIM_ISARET = {eser: [ölçü, …]} JSON yolu. Yalnız eğilim açıkken.
     */
    private val egilimIsaret: Map<String, Set<Int>> = System.getenv("KONTROL_EGILIM_ISARET")?.let { yol ->
        @Suppress("UNCHECKED_CAST")
        (Json.parse(File(yol).readText()) as Map<String, Any?>).mapValues { (_, v) -> (v as List<Any?>).map { (it as Number).toInt() }.toSet() }
    } ?: emptyMap()

    private fun motorFor(eserId: String): SembolikKontrolMotoru {
        val ea = gercek.ayar.ritimEgilim ?: return gercek
        val m = egilimIsaret[eserId] ?: return gercek
        return SembolikKontrolMotoru(gercek.ayar.copy(ritimEgilim = ea.copy(isaretliOlculer = m)))
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.m(k: String) = this[k] as Map<String, Any?>?
    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.l(k: String) = this[k] as List<Any?>

    /** Bir satırın sayacı. */
    private class Say {
        var n = 0; var dogru = 0; var yanlis = 0; var bulamadim = 0; var dogruRet = 0
        fun json(ilgisiz: Boolean): Map<String, Any?> {
            fun o(k: Int) = if (n == 0) null else k.toDouble() / n
            return if (ilgisiz) mapOf("n" to n, "dogru_ret_orani" to o(dogruRet), "yanlis_yer_orani" to o(yanlis),
                "degerlendirilemedi_orani" to null)
            else mapOf("n" to n, "dogru_yer_orani" to o(dogru), "yanlis_yer_orani" to o(yanlis), "bulamadim_orani" to o(bulamadim),
                // yer bulmada "değerlendirilemedi" = bulamadım (kayıt hiç değerlendirilemedi); nota düzeyi F2'de
                "degerlendirilemedi_orani" to o(bulamadim))
        }
    }

    private fun yerDogruMu(d: Map<String, Any?>, y: YerSonucu.Bulundu): Boolean {
        val yer = d.m("yer")!!
        val tb = (yer["olcu_bas"] as Number).toInt(); val ts = (yer["olcu_son"] as Number).toInt()
        if (abs(y.olcuBas - tb) <= 1 && abs(y.olcuSon - ts) <= 1) return true
        val esl = yer.l("olcu_eslemesi").map { (it as Number).toInt() }
        fun yz(o: Int) = esl.getOrNull(o - 1) ?: -1000
        return abs(yz(y.olcuBas) - yz(tb)) <= 1 && abs(yz(y.olcuSon) - yz(ts)) <= 1
    }

    @Test
    fun kontrolKulliyati() {
        assumeTrue("KONTROL_KULLIYAT=1 değil (ağır ölçüm kuyruğundan koşar)", System.getenv("KONTROL_KULLIYAT") == "1")
        val kok = (System.getenv("KONTROL_DIZIN")?.let(::File)
            ?: listOf(File("../testdata-ozel/kontrol"), File("testdata-ozel/kontrol")).firstOrNull { it.isDirectory })
            ?.takeIf { it.isDirectory }
        assumeTrue("külliyat yok: python3 scripts/kontrol_kulliyat.py", kok != null)
        kok!!
        val kume = System.getenv("KONTROL_KULLIYAT_KUME") ?: "dev"
        var ornekler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }?.sortedBy { it.name } ?: emptyList()
        System.getenv("KONTROL_KULLIYAT_SINIR")?.toIntOrNull()?.let { ornekler = ornekler.take(it) }
        assumeTrue("küme boş: $kume", ornekler.isNotEmpty())
        val eserler = HashMap<String, Score>()

        fun eser(id: String): Score = synchronized(eserler) {
            eserler.getOrPut(id) { ScoreCodec.decode(File(kok, "eserler/$id/nota.json").readText()) }
        }

        val sonuclar = ArrayList<Pair<File, Sonuc>>()
        KulliyatVeri.paralelSirali(ornekler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val ses = KulliyatVeri.wav(File(dir, "kayit.wav"))
            val t0 = System.nanoTime()
            val ilerleme: (String, Double) -> Unit = { _, _ -> }
            val girdi = KontrolGirdisi(ses, (d["sr"] as Number).toInt(), eser(d["eser"] as String), d["eser"] as String, d["parti"] as String)
            val tani = HashMap<String, Double>()
            val s = if (motor === gercek) motorFor(d["eser"] as String).degerlendir(girdi, CikarimOnbellek.al(File(dir, "kayit.wav"), kume, dir.name) { Cikarim.sesten(ses, girdi.ornekleme) }
                .let { c -> Cikarim(c.kareSn, c.kareMidi, c.notalar, EslikAlgisi.puan(ses, girdi.ornekleme, c.kareSn, c.kareMidi)) }, ilerleme, tani)
            else motor.kontrolEt(girdi, ilerleme)
            System.getenv("KONTROL_DOKUM")?.let { File(it).mkdirs(); File(it, "${dir.name}.json").writeText(s.json()); File(it, "${dir.name}.tani.json").writeText(Json.write(tani)) }
            Sonuc(d, s.yer, (System.nanoTime() - t0) / 1e9, s.notalar.size, s, tani)
        }) { dir, s -> sonuclar += dir to s }

        // ---------- yer bulma
        val genel = Say(); val ilgisiz = Say()
        val kosulSay = HashMap<String, Say>(); val kapsamSay = HashMap<String, Say>()
        val ayrinti = ArrayList<Map<String, Any?>>()
        for ((dir, s) in sonuclar) {
            val d = s.dogruluk
            val var_ = (d.m("yer")!!["var"] as Boolean)
            val kosul = d["kosul"] as String; val kapsam = d["kapsam"] as String
            val sonuc: String
            if (!var_) {
                ilgisiz.n++
                if (s.yer is YerSonucu.Bulundu) { ilgisiz.yanlis++; sonuc = "yanlis_yer" } else { ilgisiz.dogruRet++; sonuc = "dogru_ret" }
            } else {
                val sayaclar = listOf(genel, kosulSay.getOrPut(kosul) { Say() }, kapsamSay.getOrPut(kapsam) { Say() })
                sayaclar.forEach { it.n++ }
                sonuc = when (val y = s.yer) {
                    is YerSonucu.Bulundu -> if (yerDogruMu(d, y)) { sayaclar.forEach { it.dogru++ }; "dogru" } else { sayaclar.forEach { it.yanlis++ }; "yanlis_yer" }
                    is YerSonucu.Bulunamadi -> { sayaclar.forEach { it.bulamadim++ }; "bulamadim" }
                }
            }
            ayrinti += mapOf("ornek" to dir.name, "eser" to d["eser"], "kosul" to kosul, "kapsam" to kapsam, "sure_sn" to d["sure_sn"],
                "sonuc" to sonuc, "bulunan" to (s.yer as? YerSonucu.Bulundu)?.let { mapOf("olcu_bas" to it.olcuBas, "olcu_son" to it.olcuSon) },
                "gercek" to d.m("yer")?.let { y -> if (y["var"] == true) mapOf("olcu_bas" to y["olcu_bas"], "olcu_son" to y["olcu_son"]) else null },
                "analiz_sn" to s.sn)
        }

        // ---------- nota düzeyi: hata yakalama, haksız ceza, ton, değerlendirilemedi (ön-kayıt docs/olcumler/v5-f2-onkayit.md §2)
        val nd = NotaDegerlendirme(sonuclar.map { it.second.dogruluk to it.second.kontrol }, gercek.ayar)
        // K-051 eşlik işareti (tur 3): eşlikli kayıtta işaretlenen, eşliksiz kayıtta yanlış işaret (yer bulunamasa da sayılır)
        val (eslikli, esliksiz) = sonuclar.map { it.second }.partition { it.dogruluk["kosul"] == "eslik" }
        val eslikIsaret = mapOf(
            "eslikli_n" to eslikli.size, "eslikli_isaretli" to eslikli.count { it.kontrol.eslikNedeniyleGuvenilmez },
            "esliksiz_n" to esliksiz.size, "esliksiz_yanlis_isaret" to esliksiz.count { it.kontrol.eslikNedeniyleGuvenilmez },
            "esliksiz_yanlis_isaret_orani" to if (esliksiz.isEmpty()) null else esliksiz.count { it.kontrol.eslikNedeniyleGuvenilmez }.toDouble() / esliksiz.size,
            "hedef" to mapOf("esliksiz_yanlis_isaret_orani_en_cok" to 0.02),
        )
        val sonucJson = mapOf(
            "surum" to 2, "kume" to kume, "ornek_sayisi" to sonuclar.size, "motor" to motor.javaClass.simpleName,
            "ayar" to mapOf("perde_esik_cent" to gercek.ayar.perdeEsikCent, "ritim_esik_ms" to gercek.ayar.ritimEsikMs, "tum" to gercek.ayar.toString()),
            "yer_bulma" to mapOf(
                "genel" to genel.json(false),
                "kosula_gore" to kosulSay.toSortedMap().mapValues { it.value.json(false) },
                "kapsama_gore" to kapsamSay.toSortedMap().mapValues { it.value.json(false) },
                "ilgisiz" to ilgisiz.json(true),
                "hedef" to mapOf("dogru_yer_orani_en_az" to 0.98, "yanlis_yer" to "yok (bulamadim demeli)"),
            ),
            "hata_yakalama" to nd.hataJson(),
            "haksiz_ceza" to nd.haksizJson(),
            "ton" to nd.tonJson(),
            "sahte_fazla" to nd.sahteFazlaJson(),
            "eslik_isareti" to eslikIsaret,
            "bolum_ritim" to nd.bolumJson(),
            // K-075 (b): eğilim parçaları (kural 3: sınanamayan parça payı); koşula göre
            "ritim_egilim" to sonuclar.groupBy { it.second.dogruluk["kosul"] as String }.toSortedMap().mapValues { (_, l) ->
                val parca = l.sumOf { it.second.tani["egilim_parca"] ?: 0.0 }; val sin = l.sumOf { it.second.tani["egilim_sinanan"] ?: 0.0 }
                mapOf("parca" to parca, "sinanan" to sin, "uyari" to l.sumOf { it.second.tani["egilim_uyari"] ?: 0.0 },
                    "sinanamayan_orani" to if (parca > 0) 1 - sin / parca else null)
            },
            "esik_taramasi" to nd.taramaJson(),
            "analiz_sn_ortalama" to if (sonuclar.isEmpty()) null else sonuclar.map { it.second.sn }.average(),
            "ayrinti" to ayrinti,
        )
        val d = (System.getenv("KONTROL_SONUC")?.let(::File) ?: File(kok, "sonuc/$kume")).apply { mkdirs() }
        File(d, "kontrol.json").writeText(Json.write(sonucJson))
        println("KONTROL_KULLIYAT $kume: n=${sonuclar.size} yer(genel)=${genel.json(false)} ilgisiz=${ilgisiz.json(true)}")
        nd.yazdir()
        println("ESLIK_ISARETI: $eslikIsaret")
        for (a in ayrinti) println("  ${a["ornek"]} ${a["kosul"]}/${a["kapsam"]} ${a["sonuc"]} bulunan=${a["bulunan"]} gercek=${a["gercek"]}")
    }
}
