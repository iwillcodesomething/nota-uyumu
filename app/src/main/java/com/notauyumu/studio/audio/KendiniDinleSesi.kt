package com.notauyumu.studio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * V10 "Söyleyişini dinle": sonuç ekranında koristin kendi söyleyişini çalar. Ses yalnız bellekte; dosyaya yazılmaz,
 * gönderilmez. Parça parça yazılır (uzun oturum büyük tek ara bellek istemesin); iş iptal edilince (düğmeye yeniden
 * basmak, ekrandan çıkmak) çalma durur.
 */
object KendiniDinleSesi {
    private const val PARCA = 4096

    suspend fun cal(ses: FloatArray, hiz: Int) = withContext(Dispatchers.IO) {
        if (ses.isEmpty()) return@withContext
        val enAz = AudioTrack.getMinBufferSize(hiz, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(hiz).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(enAz, PARCA * 4 * 2)).setTransferMode(AudioTrack.MODE_STREAM).build()
        }.getOrNull() ?: return@withContext
        try {
            t.play()
            var i = 0
            while (i < ses.size) {
                coroutineContext.ensureActive()
                val n = minOf(PARCA, ses.size - i)
                val k = t.write(ses, i, n, AudioTrack.WRITE_BLOCKING)
                if (k <= 0) break
                i += k
            }
            // Ara bellekte kalanın çalınması için bekle
            delay(maxOf(enAz, PARCA * 8).toLong() * 1000L / 4 / hiz + 200)
        } finally { runCatching { t.pause(); t.flush(); t.stop() }; t.release() }
    }
}
