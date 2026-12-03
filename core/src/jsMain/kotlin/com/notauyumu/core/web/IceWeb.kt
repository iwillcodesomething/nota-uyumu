@file:OptIn(ExperimentalJsExport::class)

package com.notauyumu.core.web

import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.ice.GuvenliIce
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.core.ice.IceSinirlar
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.ice.Sihirli
import com.notauyumu.core.ice.ZipDenetci
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.KoroPaketi

/*
 * EK2 E1: web oynatıcının güvenli içe aktarma kapısı. Android ile aynı denetimler (sihirli bayt, ZIP alt türü, yol,
 * sınırlar, manifest ve nota doğrulama) Kotlin çekirdeğinden gelir; JS'e istisna değil kodlu sonuç (JSON) geçer.
 */

/** Dosyanın baş kısmından türü (DosyaTuru adı). */
@JsExport
fun iceDosyaTuru(bas: ByteArray): String = Sihirli.tani(bas).name

/** ZIP içindeki adlardan alt tür (KORO_PAKETI, APK, BELGE, MXL, ZIP). */
@JsExport
fun iceZipTuru(adlar: Array<String>): String = Sihirli.zipTuru(adlar.toList()).name

/** ZIP içi yol güvenli mi (göreli, "..", mutlak yol, ters bölü yok). */
@JsExport
fun iceYolGuvenli(ad: String): Boolean = ZipDenetci.yolGuvenli(ad)

/** Dosyanın son 64 KB'ında ZIP sonu var mı (yarım inmiş paket). */
@JsExport
fun iceZipSonuVar(kuyruk: ByteArray): Boolean = Sihirli.zipSonuVar(kuyruk)

/** Sınırlar (bayt): paket, zipAcikToplam, zipDosya, zipOran, zipOranEsik, manifest, notaJson. */
@JsExport
fun iceSinirlar(): String = Json.write(linkedMapOf(
    "paket" to IceSinirlar.PAKET, "zipAcikToplam" to IceSinirlar.ZIP_ACIK_TOPLAM, "zipDosya" to IceSinirlar.ZIP_DOSYA,
    "zipOran" to IceSinirlar.ZIP_ORAN, "zipOranEsik" to IceSinirlar.ZIP_ORAN_ESIK, "manifest" to IceSinirlar.MANIFEST,
    "notaJson" to IceSinirlar.NOTA_JSON,
))

/** Bütün ret kodları (web metinleri birim testi her kodun metni olduğunu denetler). */
@JsExport
fun iceKodlari(): Array<String> = IceHataKodu.entries.map { it.name }.toTypedArray()

/** paket.json'u doğrular: {tamam:true, manifest:<normalleştirilmiş>} ya da {tamam:false, kod, ayrinti}. İstisna fırlatmaz. */
@JsExport
fun icePaketDenetle(manifestJson: String): String = when (val s = GuvenliIce.manifest(manifestJson)) {
    is IceSonuc.Tamam -> Json.write(linkedMapOf("tamam" to true, "manifest" to Json.parse(KoroPaketi.encodeManifest(s.deger))))
    is IceSonuc.Ret -> Json.write(linkedMapOf("tamam" to false, "kod" to s.hata.kod.name, "ayrinti" to s.hata.ayrinti))
}

/** nota.json'u çözer ve formunu açar (oynatıcının yapacağı her şey): {tamam} ya da {tamam:false, kod, ayrinti}. */
@JsExport
fun iceNotaDenetle(notaJson: String): String {
    val s = GuvenliIce.sinirla(IceHataKodu.NOTA_BOZUK) {
        val score = when (val n = GuvenliIce.nota(notaJson)) {
            is IceSonuc.Ret -> throw com.notauyumu.core.ice.IceRet(n.hata)
            is IceSonuc.Tamam -> n.deger
        }
        score.formaGoreAc()
        if (score.lines.isEmpty()) throw com.notauyumu.core.ice.IceRet(com.notauyumu.core.ice.IceHata(IceHataKodu.NOTA_BOZUK, null, "partisiz eser"))
    }
    return when (s) {
        is IceSonuc.Tamam -> Json.write(linkedMapOf("tamam" to true))
        is IceSonuc.Ret -> Json.write(linkedMapOf("tamam" to false, "kod" to s.hata.kod.name, "ayrinti" to s.hata.ayrinti))
    }
}
