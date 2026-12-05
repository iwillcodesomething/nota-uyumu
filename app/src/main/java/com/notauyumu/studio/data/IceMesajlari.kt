package com.notauyumu.studio.data

import android.content.Context
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.IceHata
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.core.ice.IceSinirlar
import com.notauyumu.studio.R

/**
 * EK2 E1: ret kodu → kullanıcı iletisi (Türkçe, ne seçildi / ne bekleniyor / ne yapmalı). Teknik ayrıntı ayrı
 * ([ayrinti]); yalnız "Ayrıntılar" penceresinde görünür. Her kodun metni IceMesajlariTest'te denetlenir.
 */
object IceMesajlari {
    fun metin(ctx: Context, h: IceHata, amac: Amac): String = when (h.kod) {
        IceHataKodu.BOS_DOSYA -> ctx.getString(R.string.ice_bos_dosya)
        IceHataKodu.COK_BUYUK -> ctx.getString(R.string.ice_cok_buyuk, (sinir(amac, h.bulunan) / IceSinirlar.MB).toInt())
        IceHataKodu.YANLIS_TUR -> yanlisTur(ctx, h.bulunan ?: DosyaTuru.BILINMIYOR, amac)
        IceHataKodu.ZIP_BOZUK -> ctx.getString(R.string.ice_zip_bozuk)
        // GOREV-6 D5'teki ileti (WhatsApp'tan yeniden indir) aynen kalır
        IceHataKodu.ZIP_KESIK -> ctx.getString(R.string.paket_eksik_inmis)
        IceHataKodu.ZIP_YOL_ASIMI -> ctx.getString(R.string.ice_zip_yol_asimi)
        IceHataKodu.ZIP_BOMBASI -> ctx.getString(R.string.ice_zip_bombasi)
        IceHataKodu.ZIP_COK_DOSYA -> ctx.getString(R.string.ice_zip_cok_dosya)
        IceHataKodu.PAKET_DEGIL -> ctx.getString(R.string.ice_paket_degil)
        IceHataKodu.MANIFEST_BOZUK -> ctx.getString(R.string.ice_manifest_bozuk)
        IceHataKodu.SURUM_YENI -> ctx.getString(R.string.ice_surum_yeni)
        IceHataKodu.PAKETTE_ESER_YOK -> ctx.getString(R.string.ice_pakette_eser_yok)
        IceHataKodu.NOTA_BOZUK -> ctx.getString(
            if (h.bulunan == DosyaTuru.MUSICXML || h.bulunan == DosyaTuru.MXL || h.bulunan == DosyaTuru.XML) R.string.ice_nota_bozuk_musicxml else R.string.ice_nota_bozuk_paket)
        IceHataKodu.SES_BOZUK -> ctx.getString(R.string.ice_ses_bozuk)
        IceHataKodu.DEPOLAMA_DOLU -> ctx.getString(R.string.depolama_dolu)
        IceHataKodu.OKUNAMADI -> ctx.getString(R.string.dosya_acilamadi)
        IceHataKodu.BEKLENMEYEN -> ctx.getString(R.string.ice_beklenmeyen)
    }

    /** "Ayrıntılar" penceresinin metni: kod, içerikten tanınan tür ve teknik açıklama. */
    fun ayrinti(ctx: Context, h: IceHata): String = listOfNotNull(
        ctx.getString(R.string.ice_ayrinti_kod, h.kod.name),
        h.bulunan?.let { ctx.getString(R.string.ice_ayrinti_tur, it.name) },
        h.ayrinti.takeIf { it.isNotBlank() },
    ).joinToString("\n")

    private fun sinir(amac: Amac, t: DosyaTuru?): Long = when {
        amac == Amac.NOTA && t == DosyaTuru.MUSICXML || t == DosyaTuru.MXL -> IceSinirlar.NOTA
        amac == Amac.NOTA && (t == DosyaTuru.PDF || t?.gorselMi == true) -> IceSinirlar.ESER_SAYFASI
        else -> IceSinirlar.amacSiniri(amac)
    }

    private fun yanlisTur(ctx: Context, t: DosyaTuru, amac: Amac): String {
        val beklenen = ctx.getString(when (amac) {
            Amac.KORO_PAKETI -> R.string.ice_beklenen_paket
            Amac.NOTA -> R.string.ice_beklenen_nota
            Amac.ESER_SAYFASI -> R.string.ice_beklenen_sayfa
            Amac.SES_KAYDI -> R.string.ice_beklenen_ses
        })
        val bulunan = ctx.getString(when {
            t == DosyaTuru.PDF -> R.string.ice_tur_pdf
            t.gorselMi -> R.string.ice_tur_gorsel
            t.sesMi -> R.string.ice_tur_ses
            t == DosyaTuru.MP4_VIDEO -> R.string.ice_tur_video
            t == DosyaTuru.APK -> R.string.ice_tur_apk
            t == DosyaTuru.BELGE -> R.string.ice_tur_belge
            t == DosyaTuru.ZIP -> R.string.ice_tur_zip
            t == DosyaTuru.MUSICXML || t == DosyaTuru.MXL -> R.string.ice_tur_musicxml
            t == DosyaTuru.KORO_PAKETI -> R.string.ice_tur_paket
            t == DosyaTuru.XML -> R.string.ice_tur_xml
            t == DosyaTuru.JSON || t == DosyaTuru.METIN -> R.string.ice_tur_metin
            else -> R.string.ice_tur_bilinmiyor
        })
        val oneri = ctx.getString(when {
            amac == Amac.SES_KAYDI && (t == DosyaTuru.PDF || t.gorselMi) -> R.string.ice_oneri_eser_hazirla
            amac == Amac.SES_KAYDI && (t.zipMi || t == DosyaTuru.MUSICXML) -> R.string.ice_oneri_nota_ac
            amac == Amac.SES_KAYDI -> R.string.ice_oneri_ses_sec
            amac == Amac.ESER_SAYFASI && (t.sesMi || t == DosyaTuru.MP4_VIDEO) -> R.string.ice_oneri_kayit
            amac == Amac.ESER_SAYFASI && (t.zipMi || t == DosyaTuru.MUSICXML) -> R.string.ice_oneri_nota_ac
            amac == Amac.ESER_SAYFASI -> R.string.ice_oneri_sayfa_sec
            t == DosyaTuru.PDF || t.gorselMi -> R.string.ice_oneri_eser_hazirla
            t.sesMi || t == DosyaTuru.MP4_VIDEO -> R.string.ice_oneri_kayit
            else -> R.string.ice_oneri_paket
        })
        return ctx.getString(R.string.ice_yanlis_tur, beklenen, bulunan, oneri)
    }
}
