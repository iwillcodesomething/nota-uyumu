@file:OptIn(ExperimentalJsExport::class)

package com.notauyumu.core.web

import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolAyari
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.ReferansHizalama
import com.notauyumu.core.kontrol.UrunKontrol
import com.notauyumu.core.paket.ScoreCodec

/*
 * v5 F4: web Kontrol sekmesinin çekirdek kapısı. Sözleşme `KontrolSonucu` DEĞİŞMEZ; web yalnız JSON sonucunu görür.
 * Motor tek yerden seçilir ([webKontrolMotoru]); Android'deki gibi ürün motoru [UrunKontrol.motor] (gerçek çekirdek:
 * SwiftF0 perde izi → X4 A notaları → yer → hizalama → ton → sınıflama → eşlik algısı, K-051). Saf Kotlin/JS; ağ yok
 * (R-1). Worker'da (`web/src/kontrol-isci.ts`) koşar; ana iş parçacığı yalnız worker kurulamazsa yedek.
 * Sahte motor (OrnekKontrol) yalnız çekirdek testlerinde kalır.
 */

/** Web'in kullandığı motor: ürün motoru (Android `KontrolMotorlari.varsayilan` ile aynı). [mutlak]: "Mutlak değerlendirme". */
internal fun webKontrolMotoru(mutlak: Boolean = false): KontrolMotoru = UrunKontrol.urun(KontrolAyari(mutlak = mutlak)) // web'de deneysel anahtar yok (kapalı)

/**
 * Kaydı eserin bir partisine göre denetler; [KontrolSonucu] JSON'u döner. [kaynak] "NOTA" ya da "REFERANS".
 * [baslangicOlcusu] <= 0: yok. [mutlak]: "Mutlak değerlendirme" (ton düzeltmesi yok). [ilerleme] (adım metni, 0..1) sık
 * çağrılır; worker onu ana iş parçacığına iletir.
 */
/** K-109: Kontrol'e gelen kayıt sessiz mi ([com.notauyumu.core.kontrol.SesDenetimi]; Android ile aynı ölçüt). */
@JsExport
fun kayitSessiz(ses: FloatArray, ornekleme: Int): Boolean = com.notauyumu.core.kontrol.SesDenetimi.sessiz(ses, ornekleme)

@JsExport
fun kontrolEt(
    notaJson: String, eserId: String, parti: String, kaynak: String, ses: FloatArray, ornekleme: Int, baslangicOlcusu: Int,
    mutlak: Boolean, ilerleme: (String, Double) -> Unit,
): String {
    val girdi = KontrolGirdisi(
        ses = ses, ornekleme = ornekleme, eser = ScoreCodec.decode(notaJson), eserId = eserId, parti = parti,
        kaynak = if (kaynak == "REFERANS") KaynakTuru.REFERANS else KaynakTuru.NOTA,
        baslangicOlcusu = baslangicOlcusu.takeIf { it > 0 },
    )
    return webKontrolMotoru(mutlak).kontrolEt(girdi) { adim, oran -> ilerleme(adim, oran) }.json()
}

/**
 * K-076: [kontrolEt] ile aynı; ek olarak kayıt alınırken çalınan kayıt ([calinan], [calinanOrnekleme] Hz; yoksa null).
 * [calinanNotaZamaninda]: çalınan, eserin kendi kaydı (nota onun zamanında). Çalınan null ise sonuç [kontrolEt]'inkiyle aynıdır.
 */
@JsExport
fun kontrolEtReferansla(
    notaJson: String, eserId: String, parti: String, kaynak: String, ses: FloatArray, ornekleme: Int, baslangicOlcusu: Int,
    calinan: FloatArray?, calinanOrnekleme: Int, calinanNotaZamaninda: Boolean,
    ilerleme: (String, Double) -> Unit,
): String {
    val girdi = KontrolGirdisi(
        ses = ses, ornekleme = ornekleme, eser = ScoreCodec.decode(notaJson), eserId = eserId, parti = parti,
        kaynak = if (kaynak == "REFERANS") KaynakTuru.REFERANS else KaynakTuru.NOTA,
        baslangicOlcusu = baslangicOlcusu.takeIf { it > 0 },
        calinanReferans = calinan, calinanReferansOrnekleme = calinanOrnekleme, calinanReferansNotaZamaninda = calinanNotaZamaninda,
    )
    return webKontrolMotoru().kontrolEt(girdi) { adim, oran -> ilerleme(adim, oran) }.json()
}

/** K-076: kayıtta [calinan] kaydı duyuluyor mu (ilk 60 sn, hızlı denetim); "Bu kaydı çalmış olabilirsin" önerisi için. */
@JsExport
fun calinanDuyuluyor(ses: FloatArray, ornekleme: Int, calinan: FloatArray, calinanOrnekleme: Int): Boolean =
    runCatching { ReferansHizalama.tara(ses, ornekleme, calinan, calinanOrnekleme).icerir }.getOrDefault(false)
