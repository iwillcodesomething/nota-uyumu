package com.notauyumu.studio.arkaplan

import android.content.Context
import android.net.Uri
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolAyari
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.OrnekKontrol
import com.notauyumu.core.kontrol.SesDenetimi
import com.notauyumu.core.kontrol.SessizKayitHatasi
import com.notauyumu.core.kontrol.UrunKontrol
import com.notauyumu.core.kontrol.YerSonucu
import com.notauyumu.studio.R
import com.notauyumu.studio.audio.AudioDecoder
import com.notauyumu.studio.data.Library
import org.json.JSONObject
import java.io.File

/**
 * v5 F3: motor seçimi ve test kancaları. Ürün yolu [varsayilan]: gerçek çekirdek ([UrunKontrol.motor]: SwiftF0 perde izi →
 * X4 A notaları → yer → hizalama → ton kestirimi → sınıflama → eşlik algısı, K-051); web ile aynı kod. Ağır işin içinde
 * (WorkManager, `Dispatchers.Default`) koşar, ana iş parçacığını bloklamaz. Sahte motor ([sahte]) yalnız test/önizleme.
 */
object KontrolMotorlari {
    /** Yalnız test: motoru ve sesin çözülmesini (Robolectric'te MediaCodec yok) değiştirir. */
    @Volatile var motor: KontrolMotoru? = null
    @Volatile var coz: ((Context, File) -> Pair<FloatArray, Int>)? = null

    /**
     * Ürün motoru (gerçek analiz), deneysel anahtarlar kapalı: K-076 öncesiyle bit bit aynı. K-081: tek ürün yolu; referans
     * üstü deneysel motor uygulamadan kaldırıldı (çekirdekte kalır).
     */
    val varsayilan: KontrolMotoru = UrunKontrol.urun()

    /** v5 hikâye 5: "Mutlak değerlendirme" (ton düzeltmesi kapalı; her nota yazılı perdesine göre). Web ile aynı ayar. */
    val mutlak: KontrolMotoru = UrunKontrol.urun(KontrolAyari(mutlak = true))

    /**
     * Yalnız test/önizleme: SAHTE motor ([OrnekKontrol]; sese bakmaz). 4 saniyeden kısa kaydı eserde "bulamaz"
     * (Bulunamadi), böylece "Başlangıç ölçüsünü seç" akışı belirlenimci sınanır.
     */
    val sahte = KontrolMotoru { girdi, ilerleme ->
        val sn = girdi.ses.size.toDouble() / girdi.ornekleme.coerceAtLeast(1)
        OrnekKontrol(mod = if (sn < 4.0) OrnekKontrol.Mod.BULUNAMADI else OrnekKontrol.Mod.NORMAL).kontrolEt(girdi, ilerleme)
    }
}

/**
 * Kontrol ağır işi (K-044). Adımlar: "coz" (kayıt → tek kanal ses, `ses.f32`), "kontrol" (motor → `kontrol.json`).
 * Sonuç dosyası iş klasöründe kalır; görünüm modeli okuyup geçmişe yazar ve işi temizler.
 */
object KontrolTuru : AgirIsler.Tur {
    override val ad = "kontrol"
    override val suruyorMetni = R.string.is_kontrol_suruyor
    override val bittiMetni = R.string.is_kontrol_bitti
    override val olmadiMetni = R.string.is_kontrol_olmadi
    private const val COZ = "coz"
    private const val COZ_PAYI = 0.35f
    private const val SES_ORNEKLEME = "ornekleme"

    override fun adimlar(b: AgirIsler.Baglam) = listOf(COZ, "kontrol")
    override fun agirlik(adim: String) = if (adim == COZ) COZ_PAYI else 1f - COZ_PAYI

    /**
     * [ses] iş klasörüne kopyalanır. [baslangicOlcusu]: "Başlangıç ölçüsünü seç" sorusunun yanıtı. [mutlak]: "Mutlak
     * değerlendirme" anahtarı (iş bilgisinde yalnız açıkken yazılır; yoksa kapalı).
     */
    fun hazirla(
        ctx: Context, ses: File, eserId: String, parti: String, kaynak: KaynakTuru, baslik: String,
        baslangicOlcusu: Int? = null, gelen: File? = null, mutlak: Boolean = false,
    ): String = AgirIsler.hazirla(
        ctx, ad, baslik, listOf(Uri.fromFile(ses)),
        JSONObject().put("eser", eserId).put("parti", parti).put("kaynak", kaynak.name)
            .put("baslangic", baslangicOlcusu ?: -1).put("gelen", gelen?.absolutePath ?: "")
            .apply { if (mutlak) put(MUTLAK, true) },
    )

    /** İş bilgisi: "Mutlak değerlendirme" açık mıydı. */
    const val MUTLAK = "mutlak"

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        when (adim) {
            COZ -> {
                b.ilerle(0f, b.ctx.getString(R.string.asama_kayit_okunuyor))
                val (ses, hiz) = KontrolMotorlari.coz?.invoke(b.ctx, b.girdi()) ?: (AudioDecoder.decode(b.ctx, Uri.fromFile(b.girdi())) { b.ilerle(it, b.ctx.getString(R.string.asama_kayit_okunuyor)) } to AudioDecoder.TARGET_RATE)
                // K-109: sessiz kayıt (mikrofon kapalı, yanlış dosya) analize girmez; ileti ne yapılacağını söyler
                if (SesDenetimi.sessiz(ses, hiz)) throw SessizKayitHatasi()
                b.yazAkis("ses.f32") { IsKodlari.sesYaz(it, ses) }
                b.yaz("ses.json", JSONObject().put(SES_ORNEKLEME, hiz).toString())
            }
            "kontrol" -> {
                val ses = IsKodlari.sesOku(b.dosya("ses.f32"))
                val hiz = JSONObject(b.oku("ses.json")).getInt(SES_ORNEKLEME)
                val eserId = b.bilgi.getString("eser")
                val eser = Library(b.ctx).calinacak(eserId).first
                // K-081: iş bilgisinde eski (K-076) "deneysel"/"calinan" alanları olsa bile yok sayılır: çalınan kayıt
                // hazırlanmaz, motor her zaman kapalı yol
                val girdi = KontrolGirdisi(
                    ses = ses, ornekleme = hiz, eser = eser, eserId = eserId, parti = b.bilgi.getString("parti"),
                    kaynak = KaynakTuru.valueOf(b.bilgi.optString("kaynak", KaynakTuru.NOTA.name)),
                    baslangicOlcusu = b.bilgi.optInt("baslangic", -1).takeIf { it > 0 },
                )
                val urun = if (b.bilgi.optBoolean(MUTLAK, false)) KontrolMotorlari.mutlak else KontrolMotorlari.varsayilan
                val sonuc = (KontrolMotorlari.motor ?: urun)
                    .kontrolEt(girdi) { adimMetni, oran -> b.ilerle(oran.toFloat(), adimMetni) }
                b.yaz("kontrol.json", sonuc.json())
            }
        }
    }

    override fun sonuc(b: AgirIsler.Baglam): AgirIsler.Son.Tamam {
        val s = KontrolSonucu.json(b.oku("kontrol.json"))
        return AgirIsler.Son.Tamam(b.bilgi.getString("eser"), ek = mapOf("yer" to if (s.yer is YerSonucu.Bulundu) "bulundu" else "bulunamadi"))
    }

    /** Bitmiş işin sonucu (iş klasöründen). */
    fun sonucOku(ctx: Context, id: String): KontrolSonucu? =
        runCatching { KontrolSonucu.json(File(AgirIsler.klasor(ctx, id), "kontrol.json").readText()) }.getOrNull()

    override fun hataIletisi(ctx: Context, e: Throwable): String =
        if (e is SessizKayitHatasi) ctx.getString(R.string.kontrol_kayit_sessiz)
        else ctx.getString(R.string.is_kontrol_hata, e.message ?: e.javaClass.simpleName)
}
