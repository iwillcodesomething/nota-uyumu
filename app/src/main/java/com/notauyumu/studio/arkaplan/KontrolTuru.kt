package com.notauyumu.studio.arkaplan

import android.content.Context
import android.net.Uri
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.core.kontrol.KontrolAyari
import com.notauyumu.core.kontrol.KontrolGirdisi
import com.notauyumu.core.kontrol.KontrolMotoru
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.OrnekKontrol
import com.notauyumu.core.kontrol.ReferansHizalama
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

    /** Ürün motoru (gerçek analiz), deneysel anahtarlar kapalı: K-076 öncesiyle bit bit aynı. */
    val varsayilan: KontrolMotoru = UrunKontrol.urun()

    /** K-076 "Deneysel: referans üstüne kayıt" açıkken ürün motoru. */
    val deneysel: KontrolMotoru = UrunKontrol.urun(KontrolAyari(deneyselRefustu = true))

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

    /** [ses] iş klasörüne kopyalanır. [baslangicOlcusu]: "Başlangıç ölçüsünü seç" sorusunun yanıtı. */
    fun hazirla(
        ctx: Context, ses: File, eserId: String, parti: String, kaynak: KaynakTuru, baslik: String,
        baslangicOlcusu: Int? = null, gelen: File? = null,
        /** K-076 "Kaydı alırken hangi kaydı çaldın?": [CALINAN_ESER], [CALINAN_YOK] ya da çalınan ses dosyasının yolu. */
        calinan: String = CALINAN_YOK,
        /** K-076 Kontrol ayarı "Deneysel: referans üstüne kayıt" açık mı; kapalıyken [calinan] yok sayılır (K-076 öncesi iş). */
        deneysel: Boolean = false,
    ): String = AgirIsler.hazirla(
        ctx, ad, baslik, listOf(Uri.fromFile(ses)),
        JSONObject().put("eser", eserId).put("parti", parti).put("kaynak", kaynak.name)
            .put("baslangic", baslangicOlcusu ?: -1).put("gelen", gelen?.absolutePath ?: "")
            .apply { if (deneysel) put("calinan", calinan).put(DENEYSEL, true) },
    )

    override fun adim(b: AgirIsler.Baglam, adim: String) {
        when (adim) {
            COZ -> {
                b.ilerle(0f, b.ctx.getString(R.string.asama_kayit_okunuyor))
                val (ses, hiz) = KontrolMotorlari.coz?.invoke(b.ctx, b.girdi()) ?: (AudioDecoder.decode(b.ctx, Uri.fromFile(b.girdi())) { b.ilerle(it, b.ctx.getString(R.string.asama_kayit_okunuyor)) } to AudioDecoder.TARGET_RATE)
                b.yazAkis("ses.f32") { IsKodlari.sesYaz(it, ses) }
                b.yaz("ses.json", JSONObject().put(SES_ORNEKLEME, hiz).toString())
            }
            "kontrol" -> {
                val ses = IsKodlari.sesOku(b.dosya("ses.f32"))
                val hiz = JSONObject(b.oku("ses.json")).getInt(SES_ORNEKLEME)
                val eserId = b.bilgi.getString("eser")
                val lib = Library(b.ctx)
                val eser = lib.calinacak(eserId).first
                val deneysel = b.bilgi.optBoolean(DENEYSEL, false)
                // anahtar kapalı: çalınan kayıt hiç hazırlanmaz (öneri taraması da yok), motor K-076 öncesiyle aynı
                val c = if (deneysel) calinanReferans(b, lib, eserId, ses, hiz) else Calinan()
                c.ileti?.let { b.yaz(CALINAN_DOSYASI, JSONObject().put("ileti", it).toString()) }
                val girdi = KontrolGirdisi(
                    ses = ses, ornekleme = hiz, eser = eser, eserId = eserId, parti = b.bilgi.getString("parti"),
                    kaynak = KaynakTuru.valueOf(b.bilgi.optString("kaynak", KaynakTuru.NOTA.name)),
                    baslangicOlcusu = b.bilgi.optInt("baslangic", -1).takeIf { it > 0 },
                    calinanReferans = c.ses, calinanReferansOrnekleme = c.ornekleme, calinanReferansNotaZamaninda = c.notaZamaninda,
                )
                val sonuc = (KontrolMotorlari.motor ?: if (deneysel) KontrolMotorlari.deneysel else KontrolMotorlari.varsayilan)
                    .kontrolEt(girdi) { adimMetni, oran -> b.ilerle(oran.toFloat(), adimMetni) }
                b.yaz("kontrol.json", sonuc.json())
            }
        }
    }

    const val CALINAN_ESER = "eser"
    const val CALINAN_YOK = "yok"
    /** İş bilgisi ve geçmiş kaydı anahtarı: analiz deneysel referans üstü motorla. */
    const val DENEYSEL = "deneysel"
    private const val CALINAN_DOSYASI = "calinan.json"

    private class Calinan(val ses: FloatArray? = null, val ornekleme: Int = 0, val notaZamaninda: Boolean = false, val ileti: String? = null)

    /**
     * K-076: çalınan referans. "Eserin kendi kaydı": kitaplıktaki kayıtlardan kayıtta duyulanı (hızlı hizalama denetimi,
     * [ReferansHizalama.tara]); dosya: çözülür. Seçilen kayıt duyulmuyorsa ya da "hiçbir şey" seçildiyse eserin kayıtları
     * denetlenir; eşleşen varsa öneri iletisi ("Bu kaydı çalmış olabilirsin: …"). Seçim kendiliğinden değiştirilmez.
     */
    private fun calinanReferans(b: AgirIsler.Baglam, lib: Library, eserId: String, ses: FloatArray, hiz: Int): Calinan {
        val secim = b.bilgi.optString("calinan", CALINAN_YOK)
        val adaylar by lazy { runCatching { lib.calinabilirKayitlar(eserId) }.getOrDefault(emptyList()) }
        fun duyulur(r: FloatArray, sr: Int) = runCatching { ReferansHizalama.tara(ses, hiz, r, sr).icerir }.getOrDefault(false)
        fun oneri(): String? = adaylar.firstOrNull { duyulur(it.second, AudioDecoder.TARGET_RATE) }?.let { b.ctx.getString(R.string.kontrol_calinan_oneri, it.first) }
        return when (secim) {
            CALINAN_YOK -> Calinan(ileti = oneri())
            CALINAN_ESER -> {
                val a = adaylar
                val e = if (a.size <= 1) a.firstOrNull() else a.firstOrNull { duyulur(it.second, AudioDecoder.TARGET_RATE) } ?: a.first()
                if (e == null) Calinan() else Calinan(e.second, AudioDecoder.TARGET_RATE, notaZamaninda = true)
            }
            else -> {
                val f = File(secim)
                val (r, sr) = runCatching { KontrolMotorlari.coz?.invoke(b.ctx, f) ?: (AudioDecoder.decode(b.ctx, Uri.fromFile(f)) {} to AudioDecoder.TARGET_RATE) }
                    .getOrNull() ?: return Calinan(ileti = oneri())
                if (duyulur(r, sr)) Calinan(r, sr) else Calinan(r, sr, ileti = oneri() ?: b.ctx.getString(R.string.kontrol_calinan_bulunamadi))
            }
        }
    }

    /** Bitmiş işin çalınan referans iletisi (öneri ya da "duyulmadı"); yoksa null. */
    fun calinanIletisi(ctx: Context, id: String): String? =
        runCatching { JSONObject(File(AgirIsler.klasor(ctx, id), CALINAN_DOSYASI).readText()).getString("ileti") }.getOrNull()

    override fun sonuc(b: AgirIsler.Baglam): AgirIsler.Son.Tamam {
        val s = KontrolSonucu.json(b.oku("kontrol.json"))
        return AgirIsler.Son.Tamam(b.bilgi.getString("eser"), ek = mapOf("yer" to if (s.yer is YerSonucu.Bulundu) "bulundu" else "bulunamadi"))
    }

    /** Bitmiş işin sonucu (iş klasöründen). */
    fun sonucOku(ctx: Context, id: String): KontrolSonucu? =
        runCatching { KontrolSonucu.json(File(AgirIsler.klasor(ctx, id), "kontrol.json").readText()) }.getOrNull()

    override fun hataIletisi(ctx: Context, e: Throwable): String = ctx.getString(R.string.is_kontrol_hata, e.message ?: e.javaClass.simpleName)
}
