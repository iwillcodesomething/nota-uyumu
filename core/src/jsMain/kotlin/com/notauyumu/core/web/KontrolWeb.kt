@file:OptIn(ExperimentalJsExport::class)

package com.notauyumu.core.web

import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.OrnekKontrol
import com.notauyumu.core.paket.ScoreCodec

/*
 * v5 F4: web Kontrol sekmesinin çekirdek kapısı. Sözleşme `KontrolSonucu` DEĞİŞMEZ; web yalnız JSON sonucunu görür.
 * Motor tek yerden seçilir ([webKontrolMotoru]): gerçek analiz çekirdeği hazır olunca yalnız bu işlev değişir (Android'de
 * `KontrolMotorlari.varsayilan`). Şimdilik SAHTE motor (OrnekKontrol): sese bakmaz, arayüzü uçtan uca denemek içindir.
 */

/**
 * Web'in kullandığı motor. varsayım: Android'deki gibi sahte motor, 4 saniyeden kısa kaydı eserde "bulamaz" (yer sorusu
 * görünsün); [baslangicOlcusu] verilirse bulur.
 */
internal fun webKontrolMotoru(sureSn: Double): KontrolMotoru =
    OrnekKontrol(mod = if (sureSn < 4.0) OrnekKontrol.Mod.BULUNAMADI else OrnekKontrol.Mod.NORMAL)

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
    val sureSn = ses.size.toDouble() / ornekleme.coerceAtLeast(1)
    return webKontrolMotoru(sureSn).kontrolEt(girdi) { adim, oran -> ilerleme(adim, oran) }.json()
}
