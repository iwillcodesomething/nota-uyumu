package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.paket.Json

/*
 * v5 Kontrol çekirdek sözleşmesi (ANA-TALIMAT-v5 §4: "çekirdek arayüzünü ilk iş olarak sabitle").
 * Android (F3) ve web (F4) yalnız bu türleri görür; çekirdeğin içi (alt dizi hizalama, ton, X5 kararı) değişse de
 * bu yüzey sürüm alanıyla geriye uyumlu kalır. Ayrıntı: docs/hafiza/MIMARI.md "v5 Kontrol çekirdek sözleşmesi".
 */

/** Neye göre kontrol edildi (C2): yazılı nota ya da hocanın referans sesi. */
enum class KaynakTuru { NOTA, REFERANS }

/** Tek notanın sonucu. R-3: belirsizlik/gürültü asla HATALI değil, DEGERLENDIRILEMEDI. */
enum class NotaDurumu { DOGRU, HATALI, DEGERLENDIRILEMEDI }

/** Gri notanın kısa nedeni (sonuç ekranında gösterilir). */
enum class GriNeden { GURULTU, ESLIK, SESSIZ, KISA_NOTA, OLCULEMEDI, KAYNAK_BELIRSIZ }

/** Hata türü (v5 DoD: tür doğruluğu ≥ %95). */
enum class HataTuru { PERDE, OKTAV, ERKEN, GEC, EKSIK_NOTA, FAZLA_NOTA }

/** Kaydın eserde nerede olduğu (kısmi kayıt; DoD: doğru yer ≥ %98, bulamazsa "bulamadım", yanlış yer yok). */
sealed class YerSonucu {
    /** [olcuBas]..[olcuSon] (1 tabanlı, dahil) kayıtta [kayitBasSn] saniyesinden başlıyor. */
    data class Bulundu(val olcuBas: Int, val olcuSon: Int, val kayitBasSn: Double) : YerSonucu()
    /** Kayıt esere güvenle oturmadı; arayüz "başlangıç ölçüsünü seç" sorusu açar. */
    data class Bulunamadi(val neden: String) : YerSonucu()
}

/** Bir yazılı notanın kayıttaki ölçümü. Sapmalar ton düzeltmesinden SONRA (göreli değerlendirme). */
data class KontrolNotasi(
    val notaIndeksi: Int,
    val olcu: Int,
    val yaziliMidi: Int,
    val kayitBasSn: Double?,
    val kayitSonSn: Double?,
    val durum: NotaDurumu,
    val sapmaCent: Double? = null,
    val zamanSapmaMs: Double? = null,
    val griNeden: GriNeden? = null,
)

/** Kullanıcıya gösterilen hata (bir ya da birkaç ardışık nota). */
data class KontrolHatasi(
    val tur: HataTuru,
    val olcuBas: Int,
    val olcuSon: Int,
    val notaIndeksleri: List<Int>,
    /** +1 tiz / geç, −1 pes / erken, 0 yönsüz (eksik/fazla). */
    val yon: Int,
    val miktarCent: Double? = null,
    val miktarMs: Double? = null,
    val kayitBasSn: Double,
    val kayitSonSn: Double,
    /**
     * K-079: aynı nota konumuna ([konum]) düşen öbür hatalar (bu, birincil olandır; [KontrolSonucu.tekillestir]). Her biri
     * kendi tür/aralık/miktar alanlarıyla; kendi [ekler]'i boştur. Boşsa JSON'a yazılmaz (eski biçim bit bit aynı).
     */
    val ekler: List<KontrolHatasi> = emptyList(),
) {
    /** Birincil türden sonra aynı notaya düşen öbür türler (sırayla). */
    val ekTurler: List<HataTuru> get() = ekler.map { it.tur }

    /**
     * Nota konumu: (ilk nota indeksi, ölçü). Forma göre açılmış eserde aynı yazılı nota iki geçişte (tekrar işareti) farklı
     * ölçü numarasıyla iki ayrı konumdur; geri sarmada ise son geçiş kazandığı için konum bir kez görünür (K-079).
     */
    val konum: Pair<Int, Int>? get() = notaIndeksleri.firstOrNull()?.let { it to olcuBas }

    companion object {
        /** Birincil tür önceliği (küçük önce): nota hatası (OKTAV/PERDE/EKSIK) > ritim uyarısı (ERKEN/GEC) > FAZLA. */
        fun oncelik(t: HataTuru): Int = when (t) {
            HataTuru.OKTAV, HataTuru.PERDE, HataTuru.EKSIK_NOTA -> 0
            HataTuru.ERKEN, HataTuru.GEC -> 1
            HataTuru.FAZLA_NOTA -> 2
        }
    }
}

/** Genel ton: notalar topluca kırmızı olmaz (DoD); kayma kaydın başından sonuna doğrusal parçalarla. */
data class GenelTon(val kaymaCent: Double, val egimCentDk: Double)

data class KontrolSonucu(
    val eserId: String,
    val parti: String,
    val kaynak: KaynakTuru,
    val yer: YerSonucu,
    val notalar: List<KontrolNotasi>,
    val hatalar: List<KontrolHatasi>,
    val ton: GenelTon?,
    /** K-051: eşlikli kayıtta ölçüt tutmazsa puan yok, "Eşlik nedeniyle sonuç güvenilir değil". */
    val eslikNedeniyleGuvenilmez: Boolean = false,
    val surum: Int = SURUM,
) {
    private val degerlendirilen get() = notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
    /** Doğru nota oranı (değerlendirilen notalar içinde); değerlendirilen yoksa null. */
    val dogruOrani: Double? get() = degerlendirilen.takeIf { it > 0 }?.let { d -> notalar.count { it.durum == NotaDurumu.DOGRU }.toDouble() / d }
    val degerlendirilemeyenOrani: Double get() = if (notalar.isEmpty()) 0.0 else 1.0 - degerlendirilen.toDouble() / notalar.size

    fun json(): String = Json.write(KontrolJson.yaz(this))

    /**
     * K-079 değişmezi: bir nota konumu ([KontrolHatasi.konum]) [hatalar]'da EN FAZLA bir kez. Aynı konuma düşen hatalar tek
     * kayıtta birleşir: birincil [KontrolHatasi.oncelik]'e göre (eşitlikte listedeki ilk), öbürleri [KontrolHatasi.ekler]'de
     * (alanları korunur; [hatalarAcik] geri açar). Birleşik kayıt grubun ilk elemanının yerinde durur (liste kayıt zamanına
     * göre sıralı kalır). Yinelenme yoksa aynı nesne döner (çıktı bit bit aynı). Saf; motor ve eski kayıt yüklemesi çağırır.
     */
    fun tekillestir(): KontrolSonucu {
        val konumlar = hatalar.mapNotNull { it.konum }
        if (konumlar.size == konumlar.toSet().size && hatalar.none { it.ekler.isNotEmpty() }) return this
        val gruplar = LinkedHashMap<Any, MutableList<KontrolHatasi>>()
        for ((i, h) in hatalar.withIndex()) {
            val g = gruplar.getOrPut(h.konum ?: "konumsuz-$i") { ArrayList() }
            g += h.copy(ekler = emptyList()); g += h.ekler.map { it.copy(ekler = emptyList()) }
        }
        val yeni = gruplar.values.map { g ->
            if (g.size == 1) g[0] else {
                val b = g.minByOrNull { KontrolHatasi.oncelik(it.tur) }!!
                b.copy(ekler = g.filter { it !== b })
            }
        }
        return copy(hatalar = yeni)
    }

    /** Birleşmiş hataları geri açar (ölçüm/tanı: her hata kendi aralığıyla), kayıt zamanına göre sıralı. */
    fun hatalarAcik(): List<KontrolHatasi> =
        if (hatalar.none { it.ekler.isNotEmpty() }) hatalar
        else hatalar.flatMap { listOf(it.copy(ekler = emptyList())) + it.ekler }.sortedBy { it.kayitBasSn }

    companion object {
        const val SURUM = 1
        /** JSON'dan okur; eski (K-079 öncesi) kayıtlarda yinelenen nota konumu varsa birleştirir ([tekillestir]). */
        fun json(metin: String): KontrolSonucu = KontrolJson.oku(Json.parse(metin)).tekillestir()
    }
}

/**
 * Analiz girdisi. Ses tek kanal, örnekler [-1, 1]. [referansSes] = "neye göre kontrol" (yalnız [KaynakTuru.REFERANS]).
 * [calinanReferans] (K-076) = kayıt alınırken hoparlörden/kulaklıktan ÇALINAN dosyanın kendisi ("Kaydı alırken hangi kaydı
 * çaldın?"); kaynak NOTA iken de dolu olabilir, "hiçbir şey" ise null. Doluyken motor yeri kayıt ↔ referans hizalamasından
 * bulur ([ReferansHizalama]); kayıt referansı içermiyorsa eski yol. [calinanReferansNotaZamaninda]: çalınan dosya eserin
 * kitaplıktaki kendi kaydı (nota o kaydın zamanında); değilse referans notaya kroma DTW ile eşlenir ([ReferansNotaEslemesi]).
 */
class KontrolGirdisi(
    val ses: FloatArray,
    val ornekleme: Int,
    val eser: Score,
    val eserId: String,
    val parti: String,
    val kaynak: KaynakTuru = KaynakTuru.NOTA,
    val referansSes: FloatArray? = null,
    val referansOrnekleme: Int = 0,
    /** Kullanıcı "başlangıç ölçüsünü seç" sorusunu yanıtladıysa (YerSonucu.Bulunamadi sonrası). */
    val baslangicOlcusu: Int? = null,
    val calinanReferans: FloatArray? = null,
    val calinanReferansOrnekleme: Int = 0,
    val calinanReferansNotaZamaninda: Boolean = false,
    /**
     * K-076 3(c): YALNIZ ölçüm/test kâhini — kayda hizası bilinen çalınan referans (külliyatın `refustu.referans_yeri`;
     * ölçümde `KONTROL_KALINTI_KAHIN=1`). Ürün null bırakır: motor hizayı [ReferansHizalama] + [ReferansNotaEslemesi]'nden
     * kurar ve AYNI hizayı yer ve kalıntı temizleme için kullanır (tek kavram: kayıt sn ↔ referans sn parçaları + referans ↔
     * nota; ayrı bir "hizalamanın hizası" alanı yoktur). Yalnız [SembolikKontrolMotoru.Ayar.kalinti] açıkken okunur ve
     * yalnız temizlemeye girer (yer kararı motorun kendi hizalamasından).
     */
    val calinanHiza: KalintiTemizleyici.ReferansHizasi? = null,
    /**
     * K-076 ayrıştırma tablosu: YALNIZ ölçüm kâhini (`KONTROL_KAHIN_TAM=1`). Ürün null bırakır; null iken motor bit bit aynı.
     * Doluyken yer ve hiza motorun kendi bulduğu değil, verilen ([KontrolKahini]); çıkarım, puanlama ve bayraklar aynı.
     */
    val kahin: KontrolKahini? = null,
)

/**
 * YALNIZ ölçüm/test kâhini (K-076): darboğaz hizalamada mı, puanlama/motor/külliyatta mı ayırmak için bilinen yer ve hiza.
 * [yer]: çalınma sırasına açılmış ölçü aralığı (1 tabanlı); doluyken sonucun yeri tam bu aralıktır (bulamadım yok) ve referans
 * yolu yoksa yer araması bu aralıkla sınırlanır. [hiza]: kayıt sn ↔ referans sn parçaları + referans sn ↔ nota sn eşlemesi
 * ([KalintiTemizleyici.ReferansHizasi.eslem] dolu olmalı); doluyken motor [ReferansHizalama] + [ReferansNotaEslemesi] yerine
 * bunu kullanır (yer bükmesi, bölge ve kalıntı temizleme aynı hizadan). Yalnız [KontrolGirdisi.calinanReferans] doluyken okunur.
 */
class KontrolKahini(
    val yer: IntRange? = null,
    val hiza: KalintiTemizleyici.ReferansHizasi? = null,
)

/** Çekirdek giriş noktası. Uygulama E4 ağır işinin içinden çağırır; ilerleme adımı Türkçe kısa metin, oran 0..1. */
fun interface KontrolMotoru {
    fun kontrolEt(girdi: KontrolGirdisi, ilerleme: (adim: String, oran: Double) -> Unit): KontrolSonucu
}

internal object KontrolJson {
    fun yaz(s: KontrolSonucu): Map<String, Any?> = mapOf(
        "surum" to s.surum, "eserId" to s.eserId, "parti" to s.parti, "kaynak" to s.kaynak.name,
        "yer" to when (val y = s.yer) {
            is YerSonucu.Bulundu -> mapOf("tur" to "bulundu", "olcuBas" to y.olcuBas, "olcuSon" to y.olcuSon, "kayitBasSn" to y.kayitBasSn)
            is YerSonucu.Bulunamadi -> mapOf("tur" to "bulunamadi", "neden" to y.neden)
        },
        "notalar" to s.notalar.map {
            mapOf("i" to it.notaIndeksi, "olcu" to it.olcu, "midi" to it.yaziliMidi, "bas" to it.kayitBasSn, "son" to it.kayitSonSn,
                "durum" to it.durum.name, "cent" to it.sapmaCent, "ms" to it.zamanSapmaMs, "gri" to it.griNeden?.name)
        },
        "hatalar" to s.hatalar.map(::hata),
        "ton" to s.ton?.let { mapOf("kaymaCent" to it.kaymaCent, "egimCentDk" to it.egimCentDk) },
        "eslikGuvenilmez" to s.eslikNedeniyleGuvenilmez,
    )

    /** "ekler" yalnız doluysa (K-079): eski kayıtların ve altınların JSON'u bit bit aynı kalır. */
    private fun hata(h: KontrolHatasi): Map<String, Any?> {
        val m = linkedMapOf<String, Any?>("tur" to h.tur.name, "olcuBas" to h.olcuBas, "olcuSon" to h.olcuSon, "notalar" to h.notaIndeksleri,
            "yon" to h.yon, "cent" to h.miktarCent, "ms" to h.miktarMs, "bas" to h.kayitBasSn, "son" to h.kayitSonSn)
        if (h.ekler.isNotEmpty()) m["ekler"] = h.ekler.map(::hata)
        return m
    }

    @Suppress("UNCHECKED_CAST")
    private fun hataOku(it: Map<String, Any?>): KontrolHatasi {
        fun Any?.d() = (this as Number?)?.toDouble()
        fun Any?.i() = (this as Number).toInt()
        return KontrolHatasi(HataTuru.valueOf(it["tur"] as String), it["olcuBas"].i(), it["olcuSon"].i(), (it["notalar"] as List<Any?>).map { n -> n.i() },
            it["yon"].i(), it["cent"].d(), it["ms"].d(), it["bas"].d()!!, it["son"].d()!!,
            (it["ekler"] as List<Map<String, Any?>>?)?.map(::hataOku).orEmpty())
    }

    @Suppress("UNCHECKED_CAST")
    fun oku(v: Any?): KontrolSonucu {
        val m = v as Map<String, Any?>
        fun Any?.d() = (this as Number?)?.toDouble()
        fun Any?.i() = (this as Number).toInt()
        val y = m["yer"] as Map<String, Any?>
        return KontrolSonucu(
            eserId = m["eserId"] as String, parti = m["parti"] as String, kaynak = KaynakTuru.valueOf(m["kaynak"] as String),
            yer = if (y["tur"] == "bulundu") YerSonucu.Bulundu(y["olcuBas"].i(), y["olcuSon"].i(), y["kayitBasSn"].d()!!)
            else YerSonucu.Bulunamadi(y["neden"] as String),
            notalar = (m["notalar"] as List<Map<String, Any?>>).map {
                KontrolNotasi(it["i"].i(), it["olcu"].i(), it["midi"].i(), it["bas"].d(), it["son"].d(), NotaDurumu.valueOf(it["durum"] as String),
                    it["cent"].d(), it["ms"].d(), (it["gri"] as String?)?.let(GriNeden::valueOf))
            },
            hatalar = (m["hatalar"] as List<Map<String, Any?>>).map(::hataOku),
            ton = (m["ton"] as Map<String, Any?>?)?.let { GenelTon(it["kaymaCent"].d()!!, it["egimCentDk"].d()!!) },
            eslikNedeniyleGuvenilmez = m["eslikGuvenilmez"] as Boolean? ?: false,
            surum = m["surum"].i(),
        )
    }
}
