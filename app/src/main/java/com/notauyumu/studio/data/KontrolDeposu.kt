package com.notauyumu.studio.data

import android.content.Context
import com.notauyumu.core.kontrol.KontrolSonucu
import org.json.JSONObject
import java.io.File

/**
 * v5 F3: Kontrol geçmişinin diskteki yeri (yalnız uygulama alanı; ağ yok, R-1).
 * `files/kontrol/<eserId>/<kontrolId>/{sonuc.json, kayit.<uzantı>, bilgi.json}`; gelen ses (Paylaş, dosya seçici, kayıt)
 * analiz bitene kadar `files/kontrol/gelen/` altında durur. Silinen kayıt `files/kontrol-cop/` altına taşınır; 10 sn
 * "Geri al" süresi dolunca kalıcı silinir (X1 düzeni).
 */
class KontrolDeposu(private val ctx: Context) {
    class Kayit(val id: String, val eserId: String, val dizin: File, val sonuc: KontrolSonucu, val baslik: String, val tarih: Long,
        /** K-076: sonuç "Deneysel: referans üstüne kayıt" motoruyla üretildi (sonuç ekranında "Deneysel – doğrulama sürüyor"). */
        val deneysel: Boolean = false,
        /** v5 hikâye 5: "Mutlak değerlendirme" açıkken üretildi (ton düzeltmesi yok; [com.notauyumu.core.kontrol.KontrolAyari.mutlak]). */
        val mutlak: Boolean = false) {
        val ses: File? get() = dizin.listFiles { f -> f.name.startsWith("kayit.") }?.firstOrNull()
    }

    /** Çöpe taşınmış kayıt: [geriAl] yerine koyar, [kesinlestir] siler. */
    class CopIslemi internal constructor(val baslik: String, internal val cop: File, internal val yer: File)

    private val kok get() = File(ctx.filesDir, "kontrol")
    private val copKlasoru get() = File(ctx.filesDir, "kontrol-cop")

    fun gelenKlasoru(): File = File(kok, GELEN).apply { mkdirs() }

    /** Gelen sesin uzantısı kalsın (çözücü uzantıya bakmaz ama dosya yöneticisinde anlaşılır olsun). */
    fun gelenDosya(uzanti: String = "ses"): File = File(gelenKlasoru(), "gelen-" + System.currentTimeMillis() + "." + uzanti.filter { it.isLetterOrDigit() }.ifEmpty { "ses" })

    /** Gelen klasöründe 1 günden eski artıklar silinir (yarım kalmış akışlar). */
    fun gelenTemizle() {
        val sinir = System.currentTimeMillis() - 24 * 3600_000L
        gelenKlasoru().listFiles()?.filter { it.lastModified() < sinir }?.forEach { it.delete() }
    }

    /** Sonucu ve sesi geçmişe yazar. [ses] kopyalanır (kaynak dosyayı çağıran siler). */
    fun kaydet(eserId: String, baslik: String, sonuc: KontrolSonucu, ses: File?, simdi: Long = System.currentTimeMillis(), deneysel: Boolean = false, mutlak: Boolean = false): Kayit {
        val id = "k" + simdi + "-" + java.util.UUID.randomUUID().toString().take(6)
        val d = File(File(kok, guvenli(eserId)), id).apply { mkdirs() }
        File(d, "sonuc.json").writeText(sonuc.json())
        File(d, "bilgi.json").writeText(JSONObject().put("baslik", baslik).put("tarih", simdi).apply { if (deneysel) put("deneysel", true); if (mutlak) put("mutlak", true) }.toString())
        ses?.takeIf { it.isFile }?.copyTo(File(d, "kayit." + ses.extension.ifEmpty { "ses" }), overwrite = true)
        return Kayit(id, eserId, d, sonuc, baslik, simdi, deneysel, mutlak)
    }

    /** Geçmiş, yeniden eskiye. Bozuk kayıt atlanır (arayüze sızmaz). */
    fun liste(): List<Kayit> = kok.listFiles { f -> f.isDirectory && f.name != GELEN }.orEmpty().flatMap { eser ->
        eser.listFiles { f -> f.isDirectory }.orEmpty().mapNotNull { oku(eser.name, it) }
    }.sortedByDescending { it.tarih }

    private fun oku(eserDizini: String, d: File): Kayit? = runCatching {
        val s = KontrolSonucu.json(File(d, "sonuc.json").readText())
        val b = runCatching { JSONObject(File(d, "bilgi.json").readText()) }.getOrNull()
        Kayit(d.name, s.eserId.ifEmpty { eserDizini }, d, s, b?.optString("baslik").orEmpty(), b?.optLong("tarih") ?: d.lastModified(), b?.optBoolean("deneysel", false) == true,
            b?.optBoolean("mutlak", false) == true)
    }.getOrNull()

    fun copeTasi(k: Kayit): CopIslemi? {
        copKlasoru.mkdirs()
        val hedef = File(copKlasoru, k.id)
        if (hedef.exists()) hedef.deleteRecursively()
        if (!k.dizin.renameTo(hedef)) return null
        return CopIslemi(k.baslik, hedef, k.dizin)
    }

    fun geriAl(i: CopIslemi) {
        i.yer.parentFile?.mkdirs()
        if (i.cop.exists() && !i.yer.exists()) i.cop.renameTo(i.yer)
    }

    fun kesinlestir(i: CopIslemi) { i.cop.deleteRecursively() }

    /** Açılışta: önceki oturumdan çöpte kalanlar (geri alma süresi geçti) silinir. */
    fun copuBosalt() { copKlasoru.deleteRecursively() }

    private fun guvenli(ad: String) = ad.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifEmpty { "eser" }

    companion object { const val GELEN = "gelen" }
}
