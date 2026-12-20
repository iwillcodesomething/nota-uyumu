package com.notauyumu.studio.data

import android.content.Context
import android.net.Uri
import com.notauyumu.core.KoroSonucu
import java.io.File
import java.security.MessageDigest

/**
 * V4 şef özeti: koristlerden gelen sonuç dosyaları (`nota-uyumu-sonuc`) uygulamanın kendi klasöründe. Aynı içerik bir kez
 * tutulur (ad içeriğin özetidir). Dosyalar yalnız bu cihazda kalır; ses ve kişi adı içermez.
 */
class SefSonuclari(ctx: Context) {
    private val klasor = File(ctx.filesDir, "sef-sonuclari")

    /** Adresteki dosya bir sonuç dosyasıysa okur ve ekler; değilse null (öbür içe aktarma yolu sürer). Bozuksa hata fırlatır. */
    fun dene(ctx: Context, uri: Uri): KoroSonucu? {
        val bas = ctx.contentResolver.openInputStream(uri)?.use { s ->
            val b = ByteArray(256); var o = 0
            while (o < b.size) { val n = s.read(b, o, b.size - o); if (n < 0) break; o += n }
            b.copyOf(o)
        } ?: return null
        if (!KoroSonucu.sonucDosyasiMi(bas)) return null
        val veri = ctx.contentResolver.openInputStream(uri)?.use { s ->
            val cikti = java.io.ByteArrayOutputStream()
            val t = ByteArray(16 * 1024); var top = 0
            while (true) {
                val n = s.read(t); if (n < 0) break
                top += n
                require(top <= KoroSonucu.EN_BUYUK_BAYT) { "Sonuç dosyası çok büyük" }
                cikti.write(t, 0, n)
            }
            cikti.toByteArray()
        } ?: return null
        val metin = veri.decodeToString()
        val k = KoroSonucu.oku(metin)
        klasor.mkdirs()
        val ad = MessageDigest.getInstance("SHA-256").digest(k.json().encodeToByteArray()).joinToString("") { "%02x".format(it) }.take(24)
        val hedef = File(klasor, "$ad.json")
        if (!hedef.exists()) {
            val gecici = File(klasor, "$ad.json.yaziliyor")
            gecici.writeText(k.json())
            if (!gecici.renameTo(hedef)) { hedef.writeText(k.json()); gecici.delete() }
        }
        return k
    }

    fun hepsi(): List<KoroSonucu> = klasor.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        .mapNotNull { f -> runCatching { KoroSonucu.oku(f.readText()) }.getOrNull() }

    fun temizle() { klasor.listFiles()?.forEach { it.delete() } }
}
