package com.notauyumu.studio.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile

/**
 * v5 F3: Kontrol sekmesinde "Şimdi kaydet". Yalnız kayıt (canlı gösterge yok); mikrofonu kullanıcı başlatır (R-4) ve
 * kendisi bitirir ya da durdurma bildirimi bitirir. Ses 16 bit tek kanal WAV olarak [hedef]e yazılır; izin
 * çağıranın işidir.
 */
class KontrolKaydedici(
    private val hedef: File,
    /** K-132: kulaklık mikrofonu seçimi (Söyle ile aynı; null: Android'in seçtiği mikrofon). */
    private val yol: MikrofonYolu? = null,
) {
    /** K-132: kayıt başladıktan sonra gerçekte dinlenen mikrofon (bilinmiyorsa null). */
    val mikrofonTuru: MikrofonYolu.Tur? get() = yol?.tur

    @Volatile private var calisiyor = false
    @Volatile var yazilanOrnek = 0L; private set
    private var iplik: Thread? = null
    private var kayit: AudioRecord? = null

    val sureSn: Double get() = yazilanOrnek.toDouble() / HIZ
    val aktif: Boolean get() = calisiyor

    @SuppressLint("MissingPermission")
    fun baslat(): Boolean {
        if (calisiyor) return true
        val boyut = AudioRecord.getMinBufferSize(HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (boyut <= 0) return false
        yol?.hazirla()
        val r = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(boyut, 8192))
        }.getOrNull()
        if (r == null || r.state != AudioRecord.STATE_INITIALIZED) { runCatching { r?.release() }; yol?.birak(); return false }
        val dosya = runCatching { RandomAccessFile(hedef, "rw").also { it.setLength(0); it.write(ByteArray(44)) } }.getOrNull()
        if (dosya == null) { r.release(); yol?.birak(); return false }
        yol?.uygula(r)
        kayit = r
        yazilanOrnek = 0
        calisiyor = true
        r.startRecording()
        yol?.oku(r)
        iplik = Thread({
            val tampon = ByteArray(8192)
            try {
                while (calisiyor) {
                    val n = r.read(tampon, 0, tampon.size)
                    if (n <= 0) { if (n < 0) break else continue }
                    dosya.write(tampon, 0, n)
                    yazilanOrnek += n / 2
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { dosya.seek(0); dosya.write(wavBasligi(yazilanOrnek * 2)); dosya.close() }
            }
        }, "nu-kontrol-kayit").apply { start() }
        return true
    }

    /** Kaydı bitirir ve WAV başlığı yazılana kadar bekler. Süre (sn). */
    fun bitir(): Double {
        calisiyor = false
        runCatching { kayit?.stop() }
        runCatching { iplik?.join(2000) }
        runCatching { kayit?.release() }
        kayit = null
        yol?.birak()
        return sureSn
    }

    companion object {
        const val HIZ = 44100

        /** 44 baytlık PCM WAV başlığı. */
        fun wavBasligi(veriBayt: Long, hiz: Int = HIZ): ByteArray {
            fun i32(v: Long) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())
            fun i16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
            return "RIFF".toByteArray() + i32(36 + veriBayt) + "WAVEfmt ".toByteArray() + i32(16) + i16(1) + i16(1) +
                i32(hiz.toLong()) + i32(hiz * 2L) + i16(2) + i16(16) + "data".toByteArray() + i32(veriBayt)
        }
    }
}
