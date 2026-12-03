package com.notauyumu.studio.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.GuvenliIce
import com.notauyumu.core.ice.IceHata
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.core.ice.IceSinirlar
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.ice.PaketAcici
import com.notauyumu.core.ice.Sihirli
import java.io.File
import java.util.UUID

/** Ret, arayüze kadar taşınır ve orada metne çevrilir ([IceMesajlari]). */
class IceRetHatasi(val hata: IceHata, val amac: Amac) : Exception(hata.ayrinti.ifEmpty { hata.kod.name })

/** Uygulamanın geçici klasörüne alınmış, türü içerikten tanınmış dosya. Kullanıldıktan sonra [sil]. */
class GelenDosya(val dosya: File, val tur: DosyaTuru, val ad: String?) {
    fun sil() { dosya.delete() }
}

/**
 * EK2 E1: Android'deki bütün dosya girişlerinin (seçiciler, "Birlikte aç", "Paylaş") ortak kapısı. Boyut okumadan önce
 * denetlenir, tür baştaki baytlardan anlaşılır, dosya sınırlı kopyayla uygulamanın klasörüne alınır. İstisna fırlatmaz.
 */
object IceGirisi {
    /** Yarım kalmış içe aktarmaların klasörü; her açılışta ve her içe aktarmada temizlenir (yarım veri kalmaz). */
    fun geciciKlasor(ctx: Context) = File(ctx.filesDir, "ice-gecici").apply { mkdirs() }

    fun temizle(ctx: Context) { runCatching { File(ctx.filesDir, "ice-gecici").deleteRecursively() } }

    /** Sağlayıcının bildirdiği boyut (bilinmiyorsa -1). */
    fun boyut(ctx: Context, uri: Uri): Long {
        if (uri.scheme == "file") return uri.path?.let { File(it) }?.takeIf { it.exists() }?.length() ?: -1
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) return c.getLong(0)
            }
        }
        return runCatching { ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } }.getOrNull() ?: -1
    }

    /**
     * Dosyayı denetleyip uygulamanın geçici klasörüne alır. Sıra: boyut (sağlayıcıdan, okumadan önce) → baştaki
     * baytlar (sihirli bayt) → sınırlı kopya (sağlayıcı boyutu yanlış bildirse de sınırda durur) → ZIP alt türü.
     */
    fun al(ctx: Context, uri: Uri, amac: Amac): IceSonuc<GelenDosya> =
        try { IceSonuc.Tamam(alIc(ctx, uri, amac)) } catch (e: Throwable) { IceSonuc.Ret(hata(e, IceHataKodu.OKUNAMADI)) }

    /**
     * Kopyalamadan ön denetim (boyut + sihirli bayt): ses ve sayfa girişleri dosyayı kendi çözücülerine verir, burada
     * yalnız yanlış tür ve aşırı boyut ağır işten önce reddedilir. Geçmezse [IceRetHatasi] fırlatır.
     */
    fun onDenetle(ctx: Context, uri: Uri, amac: Amac): DosyaTuru {
        val sonuc = try {
            val boyut = boyut(ctx, uri)
            val bas = ac(ctx, uri).use { s ->
                val b = ByteArray(Sihirli.BAS); var o = 0
                while (o < b.size) { val n = s.read(b, o, b.size - o); if (n < 0) break; o += n }
                b.copyOf(o)
            }
            GuvenliIce.onDenetim(amac, if (boyut >= 0) boyut else if (bas.isEmpty()) 0 else -1, bas)
        } catch (e: Throwable) {
            throw IceRetHatasi(hata(e, IceHataKodu.OKUNAMADI), amac)
        }
        return when (sonuc) {
            is IceSonuc.Ret -> throw IceRetHatasi(sonuc.hata, amac)
            is IceSonuc.Tamam -> sonuc.deger
        }
    }

    private fun alIc(ctx: Context, uri: Uri, amac: Amac): GelenDosya {
        val boyut = boyut(ctx, uri)
        val bas = ac(ctx, uri).use { s ->
            val b = ByteArray(Sihirli.BAS); var o = 0
            while (o < b.size) { val n = s.read(b, o, b.size - o); if (n < 0) break; o += n }
            b.copyOf(o)
        }
        val on = GuvenliIce.onDenetim(amac, if (boyut >= 0) boyut else if (bas.isEmpty()) 0 else -1, bas)
        if (on is IceSonuc.Ret) throw IceRetHatasi(on.hata, amac)
        var tur = (on as IceSonuc.Tamam).deger
        val sinir = IceSinirlar.amacSiniri(amac)
        val hedef = File(geciciKlasor(ctx), "gelen-${UUID.randomUUID()}")
        try {
            ac(ctx, uri).use { i ->
                hedef.outputStream().use { o ->
                    val t = ByteArray(64 * 1024); var top = 0L
                    while (true) {
                        val n = i.read(t); if (n < 0) break
                        top += n
                        if (top > sinir) throw IceRetHatasi(IceHata(IceHataKodu.COK_BUYUK, tur, "kopyalanırken ${sinir / IceSinirlar.MB} MB aşıldı"), amac)
                        o.write(t, 0, n)
                    }
                }
            }
            if (hedef.length() == 0L) throw IceRetHatasi(IceHata(IceHataKodu.BOS_DOSYA, DosyaTuru.BOS, "0 bayt"), amac)
            if (tur == DosyaTuru.ZIP) {
                tur = PaketAcici.tur(hedef)
                GuvenliIce.zipTuruHatasi(amac, tur)?.let { h ->
                    // Yarım inmiş paket ZipFile'la okunamaz: ZIP sonu yoksa "yarım" denir, "başka ZIP" değil
                    if (!PaketAcici.zipSonuVar(hedef)) throw IceRetHatasi(IceHata(IceHataKodu.ZIP_KESIK, DosyaTuru.ZIP, "ZIP sonu yok (${hedef.length()} bayt)"), amac)
                    if (tur != DosyaTuru.BILINMIYOR) throw IceRetHatasi(h, amac)
                }
                if (tur == DosyaTuru.BILINMIYOR) throw IceRetHatasi(IceHata(IceHataKodu.ZIP_BOZUK, DosyaTuru.ZIP, "ZIP okunamadı"), amac)
            }
            return GelenDosya(hedef, tur, adi(ctx, uri))
        } catch (e: Throwable) {
            hedef.delete()
            throw e
        }
    }

    private fun ac(ctx: Context, uri: Uri) = ctx.contentResolver.openInputStream(uri)
        ?: throw IceRetHatasi(IceHata(IceHataKodu.OKUNAMADI, null, "openInputStream null"), Amac.NOTA)

    fun adi(ctx: Context, uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    /** Hatayı bir [IceHata]'ya çevirir (arayüzün tek yolu). */
    fun hata(e: Throwable, varsayilan: IceHataKodu = IceHataKodu.BEKLENMEYEN): IceHata = when {
        e is IceRetHatasi -> e.hata
        Depolama.doluMu(e) -> IceHata(IceHataKodu.DEPOLAMA_DOLU, null, e.message.orEmpty())
        e is OutOfMemoryError -> IceHata(IceHataKodu.COK_BUYUK, null, "OutOfMemoryError")
        e is SecurityException || e is java.io.FileNotFoundException -> IceHata(IceHataKodu.OKUNAMADI, null, "${e.javaClass.simpleName}: ${e.message}")
        else -> IceHata(varsayilan, null, "${e.javaClass.simpleName}: ${e.message.orEmpty().take(200)}")
    }
}
