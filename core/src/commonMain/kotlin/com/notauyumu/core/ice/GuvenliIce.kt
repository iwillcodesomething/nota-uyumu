package com.notauyumu.core.ice

import com.notauyumu.core.Score
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.ScoreCodec

/** Dosyanın hangi seçiciden/girişten geldiği: beklenen türü ve boyut sınırını belirler. */
enum class Amac {
    /** "Gruptan gelen eseri aç" (web), paylaşım hedefi: yalnız Koro Paketi. */
    KORO_PAKETI,
    /** Android "Dosya aç" / "Birlikte aç": Koro Paketi, MusicXML (.musicxml/.xml/.mxl); PDF ve fotoğraf eser hazırlamaya gider. */
    NOTA,
    /** "Eser hazırla": PDF ya da nota fotoğrafı. */
    ESER_SAYFASI,
    /** Kayıttan eser, referans kayıt, parti kaydı. */
    SES_KAYDI,
}

/** Okumadan önce denetlenen sınırlar (EK2 E1). */
object IceSinirlar {
    const val MB = 1024L * 1024L
    /** Koro Paketi dosyası. */
    const val PAKET = 500 * MB
    /** Tek ses dosyası. */
    const val SES = 200 * MB
    /** MusicXML (düz ya da .mxl). Gerçek dosyalar birkaç MB'tır. */
    const val NOTA = 20 * MB
    /** PDF ya da fotoğraf. */
    const val ESER_SAYFASI = 100 * MB
    /** ZIP: açılmış toplam boyut. Ses dosyaları sıkıştırılmadan (STORED) yazıldığı için paket sınırının biraz üstü yeter. */
    const val ZIP_ACIK_TOPLAM = 600 * MB
    /** ZIP: en çok dosya sayısı (gerçek paket: eser başına 2–10 dosya). */
    const val ZIP_DOSYA = 2000
    /** ZIP: bir girdinin açılmış/sıkışık oranı bu değeri aşarsa bomba sayılır (JSON ≈ 5–20, ses ≈ 1). */
    const val ZIP_ORAN = 100
    /** Oran yalnız açılmış hâli bu boyutu aşan girdide değerlendirilir (küçük dosyalarda oran anlamsız). */
    const val ZIP_ORAN_ESIK = 1 * MB
    /** paket.json ve tek nota.json'un en büyük açılmış boyutu. */
    const val MANIFEST = 1 * MB
    const val NOTA_JSON = 20 * MB

    fun amacSiniri(a: Amac): Long = when (a) {
        Amac.KORO_PAKETI -> PAKET
        Amac.NOTA -> PAKET
        Amac.ESER_SAYFASI -> ESER_SAYFASI
        Amac.SES_KAYDI -> SES
    }
}

/** Sihirli bayt denetimi: tür uzantıyla ya da MIME ile değil, içerikle belirlenir. */
object Sihirli {
    /** Türü tanımak için okunan baş kısım. */
    const val BAS = 4096

    private fun ByteArray.bas(vararg b: Int, at: Int = 0): Boolean =
        size >= at + b.size && b.indices.all { this[at + it] == b[it].toByte() }

    private fun ByteArray.ascii(s: String, at: Int = 0): Boolean =
        size >= at + s.length && s.indices.all { this[at + it] == s[it].code.toByte() }

    fun tani(bas: ByteArray): DosyaTuru {
        if (bas.isEmpty()) return DosyaTuru.BOS
        return when {
            bas.bas(0x50, 0x4B, 0x03, 0x04) || bas.bas(0x50, 0x4B, 0x05, 0x06) || bas.bas(0x50, 0x4B, 0x07, 0x08) -> DosyaTuru.ZIP
            bas.ascii("%PDF-") -> DosyaTuru.PDF
            bas.bas(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> DosyaTuru.PNG
            bas.bas(0xFF, 0xD8, 0xFF) -> DosyaTuru.JPEG
            bas.ascii("GIF87a") || bas.ascii("GIF89a") -> DosyaTuru.GIF
            bas.ascii("RIFF") && bas.ascii("WEBP", 8) -> DosyaTuru.WEBP
            bas.ascii("RIFF") && bas.ascii("WAVE", 8) -> DosyaTuru.WAV
            bas.ascii("ID3") -> DosyaTuru.MP3
            // MPEG çerçeve eşzamanı, yalnız katman II/III: katman I (FF FE/FF FF) neredeyse hiç yok, FF FE ise UTF-16 BOM'u
            bas.size >= 2 && bas[0] == 0xFF.toByte() && (bas[1].toInt() and 0xE0) == 0xE0 && (bas[1].toInt() and 0x06).let { it == 0x02 || it == 0x04 } -> DosyaTuru.MP3
            // AAC ADTS (katman 00) ve AMR (ses kaydedici uygulamaları): telefonun çözücüsü açar; M4A ailesinden sayılır
            bas.size >= 2 && bas[0] == 0xFF.toByte() && (bas[1].toInt() and 0xF6) == 0xF0 -> DosyaTuru.M4A
            bas.ascii("#!AMR") -> DosyaTuru.M4A
            // Matroska/WebM: bazı kaydediciler sesi bu kapta yazar
            bas.bas(0x1A, 0x45, 0xDF, 0xA3) -> DosyaTuru.MP4_VIDEO
            bas.ascii("OggS") -> DosyaTuru.OGG
            bas.ascii("fLaC") -> DosyaTuru.FLAC
            bas.ascii("ftyp", 4) -> ftyp(bas)
            else -> metin(bas)
        }
    }

    /** ISO taban medya (MP4 ailesi): marka koduna göre ses, video ya da HEIC. */
    private fun ftyp(b: ByteArray): DosyaTuru {
        val marka = if (b.size >= 12) b.copyOfRange(8, 12).decodeToString() else ""
        return when (marka) {
            "M4A ", "M4B ", "M4P ", "F4A " -> DosyaTuru.M4A
            "heic", "heix", "hevc", "hevx", "mif1", "msf1", "avif" -> DosyaTuru.HEIC
            else -> DosyaTuru.MP4_VIDEO
        }
    }

    /** Metin dosyaları: XML (MusicXML'i tanır), JSON, düz metin; değilse bilinmiyor. */
    private fun metin(b: ByteArray): DosyaTuru {
        val s: String = when {
            b.bas(0xEF, 0xBB, 0xBF) -> b.copyOfRange(3, b.size).decodeToString()
            b.bas(0xFF, 0xFE) -> utf16(b, 2, kucukSonlu = true) ?: return DosyaTuru.BILINMIYOR
            b.bas(0xFE, 0xFF) -> utf16(b, 2, kucukSonlu = false) ?: return DosyaTuru.BILINMIYOR
            else -> b.decodeToString()
        }
        // Denetim karakteri çoksa ikili veridir
        val denetim = s.count { it.code < 32 && it != '\n' && it != '\r' && it != '\t' } + s.count { it == '�' }
        if (s.isEmpty() || denetim > s.length / 50) return DosyaTuru.BILINMIYOR
        val t = s.trimStart()
        return when {
            t.startsWith("<") -> if ("<score-partwise" in s || "<score-timewise" in s) DosyaTuru.MUSICXML else DosyaTuru.XML
            t.startsWith("{") || t.startsWith("[") -> DosyaTuru.JSON
            else -> DosyaTuru.METIN
        }
    }

    private fun utf16(b: ByteArray, bas: Int, kucukSonlu: Boolean): String? {
        val sb = StringBuilder()
        var i = bas
        while (i + 1 < b.size) {
            val lo = b[i].toInt() and 0xFF; val hi = b[i + 1].toInt() and 0xFF
            sb.append((if (kucukSonlu) (hi shl 8) or lo else (lo shl 8) or hi).toChar())
            i += 2
        }
        // Rastgele baytlar UTF-16'da neredeyse hep geçerli karakterdir (çoğu Doğu Asya bloğundan); gerçek XML/metin dosyası
        // ise büyük ölçüde işaretleme ve Latin harfleridir. Karakterlerin yarısı U+0800 altında değilse metin sayılmaz.
        if (sb.isNotEmpty() && sb.count { it.code < 0x800 } * 2 < sb.length) return null
        return sb.toString()
    }

    /** ZIP'in alt türü, içindeki dosya adlarından. */
    fun zipTuru(adlar: Collection<String>): DosyaTuru = when {
        KoroPaketi.MANIFEST in adlar -> DosyaTuru.KORO_PAKETI
        "AndroidManifest.xml" in adlar || adlar.any { it.endsWith(".dex") } -> DosyaTuru.APK
        "[Content_Types].xml" in adlar || "mimetype" in adlar || "content.xml" in adlar ||
            adlar.any { it.startsWith("word/") || it.startsWith("xl/") || it.startsWith("ppt/") } -> DosyaTuru.BELGE
        "META-INF/container.xml" in adlar || adlar.any { it.endsWith(".musicxml") } -> DosyaTuru.MXL
        else -> DosyaTuru.ZIP
    }

    /** ZIP'in sonu ("PK\u0005\u0006", merkez dizin sonu) dosyanın son 64 KB'ında mı. Yarım inmiş dosyada yoktur. */
    fun zipSonuVar(kuyruk: ByteArray): Boolean {
        for (i in kuyruk.size - 22 downTo 0) {
            if (kuyruk[i] == 0x50.toByte() && kuyruk[i + 1] == 0x4b.toByte() && kuyruk[i + 2] == 0x05.toByte() && kuyruk[i + 3] == 0x06.toByte()) return true
        }
        return false
    }

    /** ZIP sonunu aramak için okunacak kuyruk uzunluğu (en uzun yorum 65535 + 22). */
    const val KUYRUK = 65_557
}

/** İç akış: ret, sınırdan dışarı [IceSonuc.Ret] olarak çıkar. */
class IceRet(val hata: IceHata) : Exception(hata.ayrinti.ifEmpty { hata.kod.name })

/**
 * ZIP güvenliği: yol aşımı, dosya sayısı, toplam açılmış boyut ve sıkıştırma oranı. Başlıktaki boyutlara güvenilmez;
 * sayaçlar gerçekten açılan bayt üzerinden ilerler ([okundu]).
 */
class ZipDenetci(
    private val toplamSinir: Long = IceSinirlar.ZIP_ACIK_TOPLAM,
    private val dosyaSiniri: Int = IceSinirlar.ZIP_DOSYA,
) {
    private var dosya = 0
    private var toplam = 0L
    private var girdiAcik = 0L
    private var girdiSikisik = -1L
    private var girdiAdi = ""

    fun sayiDenetle(n: Int) {
        if (n > dosyaSiniri) throw IceRet(IceHata(IceHataKodu.ZIP_COK_DOSYA, DosyaTuru.ZIP, "$n dosya (sınır $dosyaSiniri)"))
    }

    fun yolDenetle(ad: String) {
        if (!yolGuvenli(ad)) throw IceRet(IceHata(IceHataKodu.ZIP_YOL_ASIMI, DosyaTuru.ZIP, "geçersiz yol: ${ad.take(120)}"))
    }

    /** Yeni girdi. [sikisik]: merkez dizindeki sıkışık boyut (bilinmiyorsa -1). */
    fun girdi(ad: String, sikisik: Long) {
        yolDenetle(ad)
        sayiDenetle(++dosya)
        girdiAdi = ad; girdiAcik = 0; girdiSikisik = sikisik
    }

    /** [n] bayt açıldı; [girdiSiniri]: bu girdinin en büyük açılmış boyutu. */
    fun okundu(n: Int, girdiSiniri: Long = Long.MAX_VALUE) {
        toplam += n; girdiAcik += n
        if (toplam > toplamSinir) throw IceRet(IceHata(IceHataKodu.ZIP_BOMBASI, DosyaTuru.ZIP, "açılmış toplam ${toplam / IceSinirlar.MB} MB üstü (sınır ${toplamSinir / IceSinirlar.MB} MB)"))
        if (girdiAcik > girdiSiniri) throw IceRet(IceHata(IceHataKodu.ZIP_BOMBASI, DosyaTuru.ZIP, "$girdiAdi: ${girdiAcik / 1024} KB üstü (sınır ${girdiSiniri / 1024} KB)"))
        if (girdiAcik > IceSinirlar.ZIP_ORAN_ESIK && girdiSikisik >= 0 && girdiAcik > IceSinirlar.ZIP_ORAN * maxOf(girdiSikisik, 1L))
            throw IceRet(IceHata(IceHataKodu.ZIP_BOMBASI, DosyaTuru.ZIP, "$girdiAdi: sıkıştırma oranı ${girdiAcik / maxOf(girdiSikisik, 1L)}:1 (sınır ${IceSinirlar.ZIP_ORAN}:1)"))
    }

    companion object {
        /** Göreli, "..", boş parça, ters bölü ve sürücü harfi yok; NUL yok. */
        fun yolGuvenli(p: String): Boolean = p.isNotEmpty() && p.length <= 512 && !p.startsWith("/") && !p.contains('\\') &&
            !p.contains(':') && !p.contains('\u0000') && p.trimEnd('/').split('/').none { it == ".." || it.isEmpty() || it == "." }
    }
}

/** Platformdan bağımsız güvenli içe aktarma denetimleri. */
object GuvenliIce {
    /** Amaca uygun türler. NOTA amacında PDF/görsel kabul edilir (arayüz eser hazırlamaya yönlendirir). */
    fun kabul(amac: Amac, t: DosyaTuru): Boolean = when (amac) {
        Amac.KORO_PAKETI -> t == DosyaTuru.ZIP || t == DosyaTuru.KORO_PAKETI
        Amac.NOTA -> t.zipMi || t == DosyaTuru.MUSICXML || t == DosyaTuru.XML || t == DosyaTuru.PDF || t.gorselMi
        Amac.ESER_SAYFASI -> t == DosyaTuru.PDF || t.gorselMi
        Amac.SES_KAYDI -> t.sesMi || t == DosyaTuru.MP4_VIDEO
    }

    /** Boyut ve baş kısma göre ön denetim; okumadan önce. [boyut] bilinmiyorsa -1. Dönen: içerikten tanınan tür. */
    fun onDenetim(amac: Amac, boyut: Long, bas: ByteArray): IceSonuc<DosyaTuru> {
        if (boyut == 0L || (boyut < 0 && bas.isEmpty())) return IceSonuc.Ret(IceHata(IceHataKodu.BOS_DOSYA, DosyaTuru.BOS, "0 bayt"))
        val sinir = IceSinirlar.amacSiniri(amac)
        if (boyut > sinir) return IceSonuc.Ret(IceHata(IceHataKodu.COK_BUYUK, null, "${boyut / IceSinirlar.MB} MB (sınır ${sinir / IceSinirlar.MB} MB)"))
        val t = Sihirli.tani(bas)
        if (!kabul(amac, t)) return IceSonuc.Ret(IceHata(IceHataKodu.YANLIS_TUR, t, "içerik: $t"))
        // MusicXML ve PDF/görsel için kendi sınırları (paket sınırından küçük)
        if (amac == Amac.NOTA && (t == DosyaTuru.MUSICXML || t == DosyaTuru.XML) && boyut > IceSinirlar.NOTA)
            return IceSonuc.Ret(IceHata(IceHataKodu.COK_BUYUK, t, "${boyut / IceSinirlar.MB} MB (sınır ${IceSinirlar.NOTA / IceSinirlar.MB} MB)"))
        if (amac == Amac.NOTA && (t == DosyaTuru.PDF || t.gorselMi) && boyut > IceSinirlar.ESER_SAYFASI)
            return IceSonuc.Ret(IceHata(IceHataKodu.COK_BUYUK, t, "${boyut / IceSinirlar.MB} MB (sınır ${IceSinirlar.ESER_SAYFASI / IceSinirlar.MB} MB)"))
        return IceSonuc.Tamam(t)
    }

    /** ZIP içeriği bilindikten sonra: Koro Paketi bekleyen girişte başka ZIP türlerinin ret kodu; uygunsa null. */
    fun zipTuruHatasi(amac: Amac, t: DosyaTuru): IceHata? = when {
        t == DosyaTuru.KORO_PAKETI -> null
        amac == Amac.NOTA && t == DosyaTuru.MXL -> null
        t == DosyaTuru.ZIP -> IceHata(IceHataKodu.PAKET_DEGIL, t, "Bu dosya bir Koro Paketi değil: ZIP içinde ${KoroPaketi.MANIFEST} yok.")
        else -> IceHata(IceHataKodu.YANLIS_TUR, t, "ZIP içeriği: $t")
    }

    /** paket.json metnini doğrular. */
    fun manifest(metin: String): IceSonuc<PaketManifest> = sinirla(IceHataKodu.MANIFEST_BOZUK) { KoroPaketi.decodeManifest(metin) }

    /** nota.json metnini çözer. */
    fun nota(metin: String): IceSonuc<Score> = sinirla(IceHataKodu.NOTA_BOZUK) { ScoreCodec.decode(metin) }

    /**
     * Sınır: blok ne fırlatırsa fırlatsın sonuç döner. [PaketException] ve [IceRet] kendi kodunu taşır; yığın taşması
     * [varsayilan] koduyla, bellek yetmezliği COK_BUYUK ile, öbür her şey [varsayilan] ile ve ayrıntıda sınıf adıyla döner.
     */
    fun <T> sinirla(varsayilan: IceHataKodu, blok: () -> T): IceSonuc<T> = try {
        IceSonuc.Tamam(blok())
    } catch (e: IceRet) {
        IceSonuc.Ret(e.hata)
    } catch (e: PaketException) {
        IceSonuc.Ret(IceHata(e.kod ?: varsayilan, null, e.message.orEmpty()))
    } catch (e: Throwable) {
        val ad = e::class.simpleName ?: "Hata"
        val kod = if (ad == "OutOfMemoryError") IceHataKodu.COK_BUYUK else varsayilan
        IceSonuc.Ret(IceHata(kod, null, "$ad: ${e.message.orEmpty().take(200)}"))
    }
}
