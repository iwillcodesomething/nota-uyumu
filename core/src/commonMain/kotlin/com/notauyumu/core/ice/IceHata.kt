package com.notauyumu.core.ice

/**
 * EK2 E1: güvenli içe aktarma katmanının ret kodları. Kod kararlıdır; kullanıcıya görünen metin platformda
 * (Android strings.xml `ice_<kod>`, web `M.ice`) kod ile seçilir. Birim testi her kodun iki tarafta metni olduğunu denetler.
 */
enum class IceHataKodu {
    /** 0 baytlık dosya. */
    BOS_DOSYA,
    /** Boyut sınırı aşıldı (okumadan önce). */
    COK_BUYUK,
    /** Beklenen türden başka bir dosya (içerikle tanındı): PDF, fotoğraf, ses, APK, belge… */
    YANLIS_TUR,
    /** ZIP imzası var ama arşiv okunamıyor. */
    ZIP_BOZUK,
    /** Arşivin sonu yok: yarım inmiş dosya. */
    ZIP_KESIK,
    /** Arşivde dışarı çıkan ("../") ya da mutlak yol. */
    ZIP_YOL_ASIMI,
    /** Açılmış boyut ya da sıkıştırma oranı sınırı aşıldı. */
    ZIP_BOMBASI,
    /** Arşivde çok fazla dosya. */
    ZIP_COK_DOSYA,
    /** ZIP ama Koro Paketi değil (paket.json yok ya da başka biçim). */
    PAKET_DEGIL,
    /** paket.json okunamadı ya da yapısı yanlış. */
    MANIFEST_BOZUK,
    /** Paket uygulamanın daha yeni bir sürümüyle hazırlanmış. */
    SURUM_YENI,
    /** Pakette eser yok. */
    PAKETTE_ESER_YOK,
    /** Paketteki ya da seçilen nota dosyası okunamadı. */
    NOTA_BOZUK,
    /** Ses dosyası çözülemedi. */
    SES_BOZUK,
    /** Telefonda yer yok. */
    DEPOLAMA_DOLU,
    /** Dosya açılamadı (izin, silinmiş, bağlantı koptu). */
    OKUNAMADI,
    /** Beklenmeyen hata (son savunma hattı); ayrıntı yalnız "Ayrıntılar" altında. */
    BEKLENMEYEN,
}

/** İçerikten tanınan dosya türü. */
enum class DosyaTuru {
    BOS, KORO_PAKETI, MXL, APK, BELGE, ZIP, PDF, PNG, JPEG, HEIC, GIF, WEBP,
    WAV, MP3, M4A, MP4_VIDEO, OGG, FLAC, MUSICXML, XML, JSON, METIN, BILINMIYOR;

    val sesMi: Boolean get() = this == WAV || this == MP3 || this == M4A || this == OGG || this == FLAC
    val gorselMi: Boolean get() = this == PNG || this == JPEG || this == HEIC || this == GIF || this == WEBP
    val zipMi: Boolean get() = this == KORO_PAKETI || this == MXL || this == APK || this == BELGE || this == ZIP
}

/** Ret: kod, dosyanın içerikten tanınan türü (varsa) ve yalnız "Ayrıntılar"da gösterilecek teknik açıklama. */
data class IceHata(val kod: IceHataKodu, val bulunan: DosyaTuru? = null, val ayrinti: String = "")

/** Bütün ayrıştırıcıların döndüğü sonuç; arayüze istisna sızmaz. */
sealed class IceSonuc<out T> {
    data class Tamam<T>(val deger: T) : IceSonuc<T>()
    data class Ret(val hata: IceHata) : IceSonuc<Nothing>()

    fun degerYaDaNull(): T? = (this as? Tamam<T>)?.deger
    fun hataYaDaNull(): IceHata? = (this as? Ret)?.hata
}
