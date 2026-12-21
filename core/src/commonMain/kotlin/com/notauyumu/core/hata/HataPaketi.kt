package com.notauyumu.core.hata

import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Pitch
import com.notauyumu.core.PitchSample
import com.notauyumu.core.paket.Json

/**
 * EK3 X0: "Bu sonuç yanlış" hata paketi. Android ve web aynı kodla aynı JSON'u üretir (biçim: docs/HATA-PAKETI.md).
 * Paket yalnız cihazda kurulur; ağa gönderilmez (R-1), kullanıcı kendi eliyle paylaşır.
 *
 * İçerik (ZIP, sıkıştırmasız):
 *  - `hata.json`  [HataBilgisi]: sürüm, platform, cihaz, eser, parti, ölçü aralığı, ayarlar, not, onay.
 *  - `analiz.json` [HataAnalizi]: kare kare perde, nota sonuçları, genel puan, ek tanı bilgisi.
 *  - `kayit.wav`  yalnız kullanıcı "ham kaydı ekle"yi açıkça işaretlediyse: mono 16 bit PCM.
 */
object HataPaketi {
    const val BICIM = "nota-uyumu-hata"
    const val SURUM = 1
    const val HATA = "hata.json"
    const val ANALIZ = "analiz.json"
    const val KAYIT = "kayit.wav"

    /** "2026-12-03T14:05:09" (yerel saat) → "nota-uyumu-hata-20261203-140509.zip". */
    fun dosyaAdi(tarihIso: String): String {
        val r = Regex("""^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})""").find(tarihIso)
            ?: throw IllegalArgumentException("Tarih biçimi geçersiz: $tarihIso")
        val (y, a, g, s, d, sn) = r.destructured
        return "nota-uyumu-hata-$y$a$g-$s$d$sn.zip"
    }

    /**
     * Paketi kurar. [kayit] yalnız [HataBilgisi.onay] true ise pakete girer; `hamKayitVar` buna göre yazılır (onay
     * yokken ses hiçbir koşulda pakete girmez).
     */
    fun paketle(bilgi: HataBilgisi, analiz: HataAnalizi, kayit: KayitSesi?): ByteArray {
        val sesVar = bilgi.onay && kayit != null && kayit.ornekler.isNotEmpty()
        val b = bilgi.copy(
            hamKayitVar = sesVar,
            kayit = if (sesVar) KayitOzeti(kayit!!.hiz, kayit.baslangicSn, kayit.ornekler.size.toDouble() / kayit.hiz) else null,
        )
        val dosyalar = linkedMapOf(
            HATA to b.json().encodeToByteArray(),
            ANALIZ to analiz.json().encodeToByteArray(),
        )
        if (sesVar) dosyalar[KAYIT] = wav(kayit!!.ornekler, kayit.hiz)
        return Zip.yaz(dosyalar)
    }

    /** Mono 16 bit PCM WAV. */
    fun wav(pcm: ShortArray, hiz: Int): ByteArray {
        val veri = pcm.size * 2
        val out = ByteArray(44 + veri)
        fun yaz32(o: Int, v: Int) { out[o] = v.toByte(); out[o + 1] = (v shr 8).toByte(); out[o + 2] = (v shr 16).toByte(); out[o + 3] = (v shr 24).toByte() }
        fun yaz16(o: Int, v: Int) { out[o] = v.toByte(); out[o + 1] = (v shr 8).toByte() }
        fun yazMetin(o: Int, t: String) { t.forEachIndexed { i, c -> out[o + i] = c.code.toByte() } }
        yazMetin(0, "RIFF"); yaz32(4, 36 + veri); yazMetin(8, "WAVE"); yazMetin(12, "fmt ")
        yaz32(16, 16); yaz16(20, 1); yaz16(22, 1); yaz32(24, hiz); yaz32(28, hiz * 2); yaz16(32, 2); yaz16(34, 16)
        yazMetin(36, "data"); yaz32(40, veri)
        for (i in pcm.indices) { val v = pcm[i].toInt(); out[44 + 2 * i] = v.toByte(); out[45 + 2 * i] = (v shr 8).toByte() }
        return out
    }

    /** WAV'ı okur (yalnız mono 16 bit PCM; bu paketin yazdığı biçim). Dönen: örnekler ve hız. */
    fun wavOku(b: ByteArray): Pair<ShortArray, Int> {
        fun u32(o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)
        fun u16(o: Int) = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
        require(b.size >= 44 && b.decodeToString(0, 4) == "RIFF" && b.decodeToString(8, 12) == "WAVE") { "WAV değil" }
        var o = 12
        var hiz = 0; var bit = 0; var kanal = 0
        while (o + 8 <= b.size) {
            val ad = b.decodeToString(o, o + 4); val n = u32(o + 4)
            if (ad == "fmt ") { kanal = u16(o + 10); hiz = u32(o + 12); bit = u16(o + 22) }
            if (ad == "data") {
                require(kanal == 1 && bit == 16) { "Yalnız mono 16 bit WAV okunur" }
                val adet = minOf(n, b.size - o - 8) / 2
                return ShortArray(adet) { u16(o + 8 + 2 * it).toShort() } to hiz
            }
            o += 8 + n + (n and 1)
        }
        throw IllegalArgumentException("WAV'da veri yok")
    }

    /** Bellekteki float örnekleri ([-1, 1]) 16 bit'e çevirir. */
    fun pcm16(f: FloatArray): ShortArray = ShortArray(f.size) { (f[it].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
}

/** Pakete giren ses: [ornekler] mono 16 bit, [hiz] Hz, [baslangicSn] ilk örneğin eser zamanı (perde karelerinin ekseni). */
class KayitSesi(val ornekler: ShortArray, val hiz: Int, val baslangicSn: Double)

data class KayitOzeti(val hiz: Int, val baslangicSn: Double, val sureSn: Double)

/** `hata.json`. [ayarlar] düz anahtar → değer (sayı, metin, mantıksal); platforma göre değişebilir, anlamları belgede. */
data class HataBilgisi(
    val uygulamaSurumu: String,
    val uygulamaKodu: Long?,
    /** "android" | "web" */
    val platform: String,
    val cihaz: String,
    /** Yerel saat, ISO 8601 ("2026-12-03T14:05:09"). */
    val tarih: String,
    val eserBaslik: String,
    val eserId: String,
    val lineId: String,
    val partiAdi: String,
    val ilkOlcu: Int,
    val sonOlcu: Int,
    val ilkOlcuEtiketi: String?,
    val sonOlcuEtiketi: String?,
    val ayarlar: Map<String, Any?>,
    val not: String?,
    /** Kullanıcı "ham kaydı ekle"yi işaretledi (KVKK açık onayı). */
    val onay: Boolean,
    val hamKayitVar: Boolean = false,
    val kayit: KayitOzeti? = null,
    /** V1: kullanıcının tek dokunuşla seçtiği sorun türü ([HataSorunu]); seçilmediyse ya da eski pakette null. */
    val sorun: String? = null,
) {
    fun json(): String = Json.write(linkedMapOf(
        "bicim" to HataPaketi.BICIM, "surum" to HataPaketi.SURUM,
        "uygulama" to linkedMapOf("surum" to uygulamaSurumu, "kod" to uygulamaKodu),
        "platform" to platform, "cihaz" to cihaz, "tarih" to tarih,
        "eser" to linkedMapOf("baslik" to eserBaslik, "id" to eserId),
        "parti" to linkedMapOf("lineId" to lineId, "ad" to partiAdi),
        "olcuAraligi" to linkedMapOf("ilk" to ilkOlcu, "son" to sonOlcu, "ilkEtiket" to ilkOlcuEtiketi, "sonEtiket" to sonOlcuEtiketi),
        "ayarlar" to LinkedHashMap(ayarlar),
        "not" to not,
        "hamKayitVar" to hamKayitVar,
        "onay" to linkedMapOf("hamKayit" to onay),
        "kayit" to kayit?.let { linkedMapOf("hiz" to it.hiz, "baslangicSn" to it.baslangicSn, "sureSn" to it.sureSn) },
    ).apply {
        // Yalnız seçildiyse yazılır: seçimsiz paket önceki sürümlerle bayt bayt aynı kalır
        if (sorun != null) put("sorun", sorun)
    })

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun oku(metin: String): HataBilgisi {
            val m = Json.parse(metin) as? Map<String, Any?> ?: throw IllegalArgumentException("hata.json nesne değil")
            require(m["bicim"] == HataPaketi.BICIM) { "Hata paketi değil: ${m["bicim"]}" }
            val surum = (m["surum"] as? Double)?.toInt() ?: 0
            require(surum in 1..HataPaketi.SURUM) { "Desteklenmeyen hata paketi sürümü: $surum" }
            fun nesne(k: String) = m[k] as? Map<String, Any?> ?: emptyMap()
            val u = nesne("uygulama"); val e = nesne("eser"); val p = nesne("parti"); val o = nesne("olcuAraligi")
            val k = m["kayit"] as? Map<String, Any?>
            return HataBilgisi(
                uygulamaSurumu = u["surum"] as? String ?: "", uygulamaKodu = (u["kod"] as? Double)?.toLong(),
                platform = m["platform"] as? String ?: "", cihaz = m["cihaz"] as? String ?: "", tarih = m["tarih"] as? String ?: "",
                eserBaslik = e["baslik"] as? String ?: "", eserId = e["id"] as? String ?: "",
                lineId = p["lineId"] as? String ?: "", partiAdi = p["ad"] as? String ?: "",
                ilkOlcu = (o["ilk"] as? Double)?.toInt() ?: 1, sonOlcu = (o["son"] as? Double)?.toInt() ?: 1,
                ilkOlcuEtiketi = o["ilkEtiket"] as? String, sonOlcuEtiketi = o["sonEtiket"] as? String,
                ayarlar = nesne("ayarlar").mapValues { (_, v) -> if (v is Double && v == kotlin.math.floor(v) && kotlin.math.abs(v) < 1e9) v.toLong() else v },
                not = m["not"] as? String,
                onay = nesne("onay")["hamKayit"] == true,
                hamKayitVar = m["hamKayitVar"] == true,
                kayit = k?.let { KayitOzeti((it["hiz"] as Double).toInt(), it["baslangicSn"] as Double, it["sureSn"] as Double) },
                sorun = (m["sorun"] as? String)?.takeIf { it in HataSorunu.HEPSI },
            )
        }
    }
}

/**
 * V1: "Bu sonuç yanlış" penceresindeki tek dokunuşluk sorun türü. Saha gerileme testi paketi bu yönle raporlar:
 * [DOGRU_KIRMIZI] haksız kırmızı (doğru söyleyen yanlış sayıldı), [YANLIS_YESIL] kaçan hata, [GRI] değerlendirilmeyen.
 */
object HataSorunu {
    const val DOGRU_KIRMIZI = "dogru-kirmizi"
    const val YANLIS_YESIL = "yanlis-yesil"
    const val GRI = "gri"
    const val BASKA = "baska"
    val HEPSI = listOf(DOGRU_KIRMIZI, YANLIS_YESIL, GRI, BASKA)
}

/** Bir perde karesi: eser zamanı (sn), MIDI (null: sessiz), hedefli kararın güveni (false: puana girmedi). */
data class HataKaresi(val t: Double, val midi: Double?, val guvenilir: Boolean) {
    val hz: Double? get() = midi?.let { Pitch.midiToFreq(it) }
}

/** Nota sonucu: CSV'deki alanlar ve fazlası. */
data class HataNotasi(
    val sira: Int, val olcu: Int, val nota: String, val midi: Int, val basSn: Double, val sureSn: Double,
    val degerlendirildi: Boolean, val puan: Double, val ortalamaCent: Double?, val merkezCent: Double?,
    val neden: String?, val kontur: Boolean, val sesliOran: Double, val grup: Int, val hizalamaGuvensiz: Boolean,
)

data class HataOlcusu(val sira: Int, val etiket: String, val dogruluk: Double)

/** `analiz.json`. [ek]: platforma özgü tanı bilgisi (kalibrasyon, oktav kararı, söyleme yolu…). */
data class HataAnalizi(
    val kareler: List<HataKaresi>,
    val notalar: List<HataNotasi>,
    val olculer: List<HataOlcusu>,
    val genel: Double,
    val degerlendirilenOran: Double,
    val sesliOran: Double,
    val egilimCent: Double?,
    val degerlendirilenOlcuOrani: Double,
    val puanGosterilir: Boolean,
    val ek: Map<String, Any?> = emptyMap(),
) {
    fun json(): String = Json.write(linkedMapOf(
        "bicim" to "nota-uyumu-hata-analiz", "surum" to HataPaketi.SURUM,
        "genel" to genel, "degerlendirilenOran" to degerlendirilenOran, "sesliOran" to sesliOran,
        "egilimCent" to egilimCent, "degerlendirilenOlcuOrani" to degerlendirilenOlcuOrani, "puanGosterilir" to puanGosterilir,
        "ek" to LinkedHashMap(ek),
        "olculer" to olculer.map { linkedMapOf("sira" to it.sira, "etiket" to it.etiket, "dogruluk" to it.dogruluk) },
        "notaAlanlari" to NOTA_ALANLARI,
        "notalar" to notalar.map { n ->
            listOf(n.sira, n.olcu, n.nota, n.midi, n.basSn, n.sureSn, n.degerlendirildi, n.puan, n.ortalamaCent, n.merkezCent,
                n.neden, n.kontur, n.sesliOran, n.grup, n.hizalamaGuvensiz)
        },
        "kareAlanlari" to KARE_ALANLARI,
        "kareler" to kareler.map { k -> listOf(k.t, k.midi, k.hz, if (k.guvenilir) 1 else 0) },
    ))

    companion object {
        val KARE_ALANLARI = listOf("t", "midi", "hz", "guvenilir")
        val NOTA_ALANLARI = listOf("sira", "olcu", "nota", "midi", "basSn", "sureSn", "degerlendirildi", "puan", "ortalamaCent",
            "merkezCent", "neden", "kontur", "sesliOran", "grup", "hizalamaGuvensiz")

        /** Puanlamanın elindekilerden: zaman sıralı perde kareleri ve rapor. */
        fun kur(kareler: List<PitchSample>, r: PerformanceReport, ek: Map<String, Any?> = emptyMap()) = HataAnalizi(
            kareler = kareler.sortedBy { it.timeSec }.map { HataKaresi(it.timeSec, it.midi, it.guvenilir) },
            notalar = r.notes.mapIndexed { i, n ->
                HataNotasi(i + 1, n.note.measureIndex, Pitch.name(n.note.midi), n.note.midi, n.note.startSec, n.note.durationSec,
                    n.evaluated, n.accuracy, n.meanCents, n.medyanSapma, n.neden?.name, n.kisaBirim, n.voicedRatio, n.grup, n.hizalamaGuvensiz)
            },
            olculer = r.measures.map { HataOlcusu(it.measureIndex, it.label, it.accuracy) },
            genel = r.overall, degerlendirilenOran = r.evaluatedRatio, sesliOran = r.voicedRatio, egilimCent = r.tendencyCents,
            degerlendirilenOlcuOrani = r.degerlendirilenOlcuOrani, puanGosterilir = r.puanGosterilir, ek = ek,
        )

        @Suppress("UNCHECKED_CAST")
        fun oku(metin: String): HataAnalizi {
            val m = Json.parse(metin) as? Map<String, Any?> ?: throw IllegalArgumentException("analiz.json nesne değil")
            fun d(v: Any?) = v as Double
            fun dn(v: Any?) = v as? Double
            val ka = (m["kareAlanlari"] as List<String>)
            val na = (m["notaAlanlari"] as List<String>)
            val kareler = (m["kareler"] as List<List<Any?>>).map { s ->
                HataKaresi(d(s[ka.indexOf("t")]), dn(s[ka.indexOf("midi")]), d(s[ka.indexOf("guvenilir")]) != 0.0)
            }
            val notalar = (m["notalar"] as List<List<Any?>>).map { s ->
                fun a(ad: String) = s[na.indexOf(ad)]
                HataNotasi(d(a("sira")).toInt(), d(a("olcu")).toInt(), a("nota") as String, d(a("midi")).toInt(), d(a("basSn")), d(a("sureSn")),
                    a("degerlendirildi") == true, d(a("puan")), dn(a("ortalamaCent")), dn(a("merkezCent")), a("neden") as? String,
                    a("kontur") == true, d(a("sesliOran")), d(a("grup")).toInt(), a("hizalamaGuvensiz") == true)
            }
            val olculer = (m["olculer"] as List<Map<String, Any?>>).map { HataOlcusu(d(it["sira"]).toInt(), it["etiket"] as String, d(it["dogruluk"])) }
            return HataAnalizi(kareler, notalar, olculer, d(m["genel"]), d(m["degerlendirilenOran"]), d(m["sesliOran"]), dn(m["egilimCent"]),
                d(m["degerlendirilenOlcuOrani"]), m["puanGosterilir"] == true, (m["ek"] as? Map<String, Any?>).orEmpty())
        }
    }
}

/** Sıkıştırmasız (stored) ZIP yazıcı ve okuyucu; bağımlılıksız, JVM ve JS'te aynı bayt. */
object Zip {
    private val CRC = IntArray(256) { n -> var c = n; repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }; c }

    fun crc32(b: ByteArray): Int { var c = -1; for (x in b) c = CRC[(c xor x.toInt()) and 0xFF] xor (c ushr 8); return c.inv() }

    fun yaz(dosyalar: Map<String, ByteArray>): ByteArray {
        val parcalar = ArrayList<ByteArray>()
        val merkez = ArrayList<ByteArray>()
        var konum = 0
        for ((ad, veri) in dosyalar) {
            val adB = ad.encodeToByteArray()
            val crc = crc32(veri)
            val yerel = baslik(0x04034b50, adB, veri.size, crc, null)
            merkez += baslik(0x02014b50, adB, veri.size, crc, konum)
            parcalar += yerel; parcalar += veri
            konum += yerel.size + veri.size
        }
        val mBoy = merkez.sumOf { it.size }
        val son = ByteArray(22).also { s ->
            le(s, 0, 0x06054b50, 4); le(s, 8, dosyalar.size, 2); le(s, 10, dosyalar.size, 2); le(s, 12, mBoy, 4); le(s, 16, konum, 4)
        }
        val out = ByteArray(konum + mBoy + 22)
        var o = 0
        for (p in parcalar + merkez + listOf(son)) { p.copyInto(out, o); o += p.size }
        return out
    }

    /** Yalnız bu yazıcının biçimi (stored) okunur; sıkıştırılmış girdi reddedilir. */
    fun oku(b: ByteArray): Map<String, ByteArray> {
        fun u(o: Int, n: Int): Int { var v = 0; for (i in 0 until n) v = v or ((b[o + i].toInt() and 0xFF) shl (8 * i)); return v }
        val out = LinkedHashMap<String, ByteArray>()
        var o = 0
        while (o + 30 <= b.size && u(o, 4) == 0x04034b50) {
            require(u(o + 8, 2) == 0) { "Sıkıştırılmış ZIP girdisi okunmaz" }
            val boy = u(o + 18, 4); val adBoy = u(o + 26, 2); val ekBoy = u(o + 28, 2)
            val ad = b.decodeToString(o + 30, o + 30 + adBoy)
            val bas = o + 30 + adBoy + ekBoy
            require(bas + boy <= b.size) { "Kesik ZIP" }
            out[ad] = b.copyOfRange(bas, bas + boy)
            o = bas + boy
        }
        return out
    }

    private fun le(a: ByteArray, o: Int, v: Int, n: Int) { for (i in 0 until n) a[o + i] = (v ushr (8 * i)).toByte() }

    /** Yerel ([konum] null) ya da merkez dizin başlığı. Zaman sabit (1980-01-01): aynı içerik aynı bayt. */
    private fun baslik(imza: Int, ad: ByteArray, boy: Int, crc: Int, konum: Int?): ByteArray {
        val merkezi = konum != null
        val h = ByteArray((if (merkezi) 46 else 30) + ad.size)
        le(h, 0, imza, 4)
        var o = 4
        if (merkezi) { le(h, o, 20, 2); o += 2 }
        le(h, o, 20, 2); le(h, o + 2, 0x0800, 2) // sürüm 2.0, UTF-8 adlar
        le(h, o + 4, 0, 2) // stored
        le(h, o + 6, 0, 2); le(h, o + 8, 0x21, 2) // saat 00:00, tarih 1980-01-01
        le(h, o + 10, crc, 4); le(h, o + 14, boy, 4); le(h, o + 18, boy, 4); le(h, o + 22, ad.size, 2)
        if (merkezi) le(h, o + 36, konum!!, 4)
        ad.copyInto(h, h.size - ad.size)
        return h
    }
}
