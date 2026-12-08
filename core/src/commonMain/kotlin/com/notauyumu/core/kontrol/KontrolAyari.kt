package com.notauyumu.core.kontrol

/**
 * Kontrol ürün ayarı (kullanıcıya açık anahtarlar). Ürün motoru yalnız bundan kurulur ([UrunKontrol.urun]).
 *
 * [deneyselRefustu] (K-076, "Deneysel: referans üstüne kayıt"; varsayılan KAPALI):
 * - KAPALI: referans üstüne kayıt motoru hiç devrede değil; [KontrolGirdisi.calinanReferans] verilse de yok sayılır
 *   (referans hizalaması kapalı, kalıntı temizleme yok). Sonuç, K-076 birleşmesinden önceki iş dalı motoruyla (0720c60)
 *   bit bit aynıdır (`RefustuEsitlikTest`).
 * - AÇIK: çalınan referans doluyken yer ürün hizasından ([ReferansHizalama] + [ReferansNotaEslemesi]); R2-A kalıntı temizleme
 *   ([KalintiTemizleyici]) dev ölçümlerindeki e3 eşikle (oranEsikDb 3,0) ve tur 4 (i) sızıntı sınaması (sizintiSinamaDb 0,5 +
 *   sinamaEslikKosulu). Ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md §8.1. Sonuç ekranında "Deneysel – doğrulama sürüyor".
 */
data class KontrolAyari(
    val deneyselRefustu: Boolean = false,
    /**
     * Hikâye 5, "Mutlak değerlendirme" anahtarı (varsayılan KAPALI): açıkken notalar genel ton düzeltilmeden yazılı perdeye
     * göre değerlendirilir; ton yine raporlanır ([SembolikKontrolMotoru.Ayar.mutlak]). Kapalıyken motor ayarı öncekiyle aynı.
     */
    val mutlak: Boolean = false,
) {
    fun motorAyari(): SembolikKontrolMotoru.Ayar =
        (if (deneyselRefustu) SembolikKontrolMotoru.Ayar(referansHizalama = true, kalinti = DENEYSEL_KALINTI)
        else SembolikKontrolMotoru.Ayar(referansHizalama = false, kalinti = null)).let { if (mutlak) it.copy(mutlak = true) else it }
            // K-087 kesin iyileşme kuralı: A1E + A2E varsayılan (v5-dod-yakalama §5.3; yalnız referanssız/eşliksiz kayıtta)
            .copy(eksikKomsuKisaSn = 0.3, oktavYalnizBir = true, ayrimYalnizEsliksiz = true)

    companion object {
        /** Dev ölçümündeki (e3, R2-A + tur 4 (i)) kalıntı ayarı. */
        val DENEYSEL_KALINTI = KalintiTemizleyici.Ayar(oranEsikDb = 3.0, sizintiSinamaDb = 0.5, sinamaEslikKosulu = true)
    }
}
