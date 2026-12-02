package com.notauyumu.studio.data

import android.content.Context
import com.notauyumu.core.ScoreFormatException
import com.notauyumu.studio.R
import java.io.File
import java.io.IOException

/**
 * GOREV-6 D5: dosya denetimleri. Yer yoksa yazmaya başlamadan anlaşılır iletiyle durulur (yarım dosya kalmaz);
 * yazma sırasında yer biterse (ENOSPC) aynı ileti verilir. Yarım inmiş paket ve desteklenmeyen dosya türü de burada tanınır.
 */
object Depolama {
    /** Boş alan ölçümü; testler dolu depolamayı benzetmek için değiştirir. */
    @Volatile internal var bosAlan: (File) -> Long = { it.usableSpace }

    /** Telefonun kendi işleri için bırakılan pay. */
    private const val PAY = 8L * 1024 * 1024

    /** [gereken] bayt ve pay kadar yer yoksa [ScoreFormatException] (dolu depolama iletisiyle). */
    fun denetle(ctx: Context, dir: File, gereken: Long) {
        val bos = runCatching { bosAlan(dir) }.getOrDefault(Long.MAX_VALUE)
        if (bos in 0 until gereken + PAY) throw ScoreFormatException(ctx.getString(R.string.depolama_dolu))
    }

    /** Hata zincirinde "yer kalmadı" (ENOSPC) var mı. */
    fun doluMu(e: Throwable?): Boolean {
        var x = e
        while (x != null) {
            val m = x.message.orEmpty()
            if (x is IOException && ("ENOSPC" in m || "No space left" in m)) return true
            if (x.cause === x) break
            x = x.cause
        }
        return false
    }

    /** Yer biterse kullanıcı iletisi; değilse null. */
    fun ileti(ctx: Context, e: Throwable?): String? = if (doluMu(e)) ctx.getString(R.string.depolama_dolu) else null

    /**
     * Zip dosyasının sonu (merkez dizin sonu, "PK\u0005\u0006") son 64 KB içinde mi. WhatsApp'tan yarım inmiş paket bu
     * imzayı taşımaz; sıralı okuma ise ilk dosyaları okuyup "nota eksik" gibi yanıltıcı bir hata verebilir.
     */
    fun zipTam(b: ByteArray): Boolean {
        val bas = maxOf(0, b.size - 65_557)
        for (i in b.size - 22 downTo bas) {
            if (i < 0) break
            if (b[i] == 0x50.toByte() && b[i + 1] == 0x4b.toByte() && b[i + 2] == 0x05.toByte() && b[i + 3] == 0x06.toByte()) return true
        }
        return false
    }

    /** Zip baştan sona okunabiliyor mu (her dosyanın verisi ve sağlaması). */
    fun zipOkunur(b: ByteArray): Boolean = runCatching {
        java.util.zip.ZipInputStream(b.inputStream()).use { z ->
            val tampon = ByteArray(64 * 1024)
            while (z.nextEntry != null) while (z.read(tampon) >= 0) Unit
        }
    }.isSuccess

    /** MusicXML (düz metin, isteğe bağlı BOM ve boşlukla başlayan '<') ya da sıkıştırılmış MusicXML (.mxl, zip) olabilir mi. */
    fun notaOlabilir(b: ByteArray): Boolean {
        if (b.size >= 2 && b[0] == 'P'.code.toByte() && b[1] == 'K'.code.toByte()) return true
        var i = 0
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) i = 3
        // UTF-16 BOM'lu XML de kabul
        if (b.size >= 2 && ((b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()) || (b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()))) return true
        while (i < b.size && i < 4096 && b[i].toInt().toChar().isWhitespace()) i++
        return i < b.size && b[i] == '<'.code.toByte()
    }
}
