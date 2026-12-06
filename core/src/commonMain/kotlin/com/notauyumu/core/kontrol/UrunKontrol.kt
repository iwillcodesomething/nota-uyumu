package com.notauyumu.core.kontrol

/**
 * Ürün yolunun Kontrol motoru (v5 F3/F4): Android (`KontrolMotorlari.varsayilan`) ve web (`KontrolWeb.kt`) yalnız bunu
 * çağırır. Gerçek çekirdek [SembolikKontrolMotoru]: ses → SwiftF0 perde izi + X4 (A) notaları ([Cikarim.sesten]) → yer →
 * hizalama → [TonKestirimi] → sınıflama; [EslikAlgisi] eşlikli kaydı işaretler (K-051). Sahte motor ([OrnekKontrol])
 * yalnız test ve önizleme içindir.
 *
 * Motorun ilerleme anahtarları ("notalar", "yer", …) burada kullanıcıya gösterilen kısa Türkçe metne çevrilir
 * (sözleşme: "ilerleme adımı Türkçe kısa metin"); motor ve ayarı değişmez (ölçülen yol).
 */
object UrunKontrol {
    /** Ürün motoru: Android ve web yalnız bunu çağırır. [ayar] varsayılanı (deneysel anahtarlar kapalı) bugünkü ürün. */
    fun urun(ayar: KontrolAyari = KontrolAyari()): KontrolMotoru = motor(ayar.motorAyari())

    /** Ham motor ayarıyla (ölçüm/test; ürün yolu [urun]). */
    fun motor(ayar: SembolikKontrolMotoru.Ayar = SembolikKontrolMotoru.Ayar()): KontrolMotoru {
        val m = SembolikKontrolMotoru(ayar)
        return KontrolMotoru { girdi, ilerleme -> m.kontrolEt(girdi) { adim, oran -> ilerleme(adimMetni(adim), oran) } }
    }

    /** Motor adım anahtarının ekranda görünen metni; bilinmeyen anahtar olduğu gibi döner. */
    fun adimMetni(anahtar: String): String = when (anahtar) {
        "notalar" -> "Kayıttaki notalar çıkarılıyor"
        "yer" -> "Eserde yer aranıyor"
        "hizala" -> "Notalar eşleştiriliyor"
        "degerlendir" -> "Notalar karşılaştırılıyor"
        "siniflandir" -> "Hatalar ayrılıyor"
        "bitti" -> "Sonuç hazırlanıyor"
        else -> anahtar
    }
}
