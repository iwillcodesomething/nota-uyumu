@file:OptIn(ExperimentalJsExport::class)

package com.notauyumu.core.web

import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.UrunKontrol
import com.notauyumu.core.paket.ScoreCodec

/*
 * v5 F4: web Kontrol sekmesinin çekirdek kapısı. Sözleşme `KontrolSonucu` DEĞİŞMEZ; web yalnız JSON sonucunu görür.
 * Motor tek yerden seçilir ([webKontrolMotoru]); Android'deki gibi ürün motoru [UrunKontrol.motor] (gerçek çekirdek:
 * SwiftF0 perde izi → X4 A notaları → yer → hizalama → ton → sınıflama → eşlik algısı, K-051). Saf Kotlin/JS; ağ yok
 * (R-1). Worker'da (`web/src/kontrol-isci.ts`) koşar; ana iş parçacığı yalnız worker kurulamazsa yedek.
 * Sahte motor (OrnekKontrol) yalnız çekirdek testlerinde kalır.
 */

/** Web'in kullandığı motor: ürün motoru (Android `KontrolMotorlari.varsayilan` ile aynı). */
internal fun webKontrolMotoru(): KontrolMotoru = UrunKontrol.motor()

/**
 * Kaydı eserin bir partisine göre denetler; [KontrolSonucu] JSON'u döner. [kaynak] "NOTA" ya da "REFERANS".
 * [baslangicOlcusu] <= 0: yok. [ilerleme] (adım metni, 0..1) sık çağrılır; worker onu ana iş parçacığına iletir.
 */
@JsExport
fun kontrolEt(
    notaJson: String, eserId: String, parti: String, kaynak: String, ses: FloatArray, ornekleme: Int, baslangicOlcusu: Int,
    ilerleme: (String, Double) -> Unit,
): String {
    val girdi = KontrolGirdisi(
        ses = ses, ornekleme = ornekleme, eser = ScoreCodec.decode(notaJson), eserId = eserId, parti = parti,
        kaynak = if (kaynak == "REFERANS") KaynakTuru.REFERANS else KaynakTuru.NOTA,
        baslangicOlcusu = baslangicOlcusu.takeIf { it > 0 },
    )
    return webKontrolMotoru().kontrolEt(girdi) { adim, oran -> ilerleme(adim, oran) }.json()
}
