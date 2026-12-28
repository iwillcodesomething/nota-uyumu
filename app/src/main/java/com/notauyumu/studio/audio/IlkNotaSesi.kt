package com.notauyumu.studio.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.notauyumu.core.IlkNotaBulucu
import com.notauyumu.core.PitchTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * V2 "İlk notanı bul": notayı çalar, sonra dinler. Çalma ve dinleme sırayla olur; mikrofon çalınan sesi duymaz, bu
 * yüzden kulaklıksız da çalışır. Kayıt bellekte işlenir, dosyaya yazılmaz, hiçbir yere gönderilmez.
 */
object IlkNotaSesi {
    private const val HIZ = 44100

    /** Notayı [sn] saniye çalar ve çalma bitene kadar bekler. */
    suspend fun cal(midi: Int, sn: Double = 2.0) = withContext(Dispatchers.IO) {
        val ton = IlkNotaBulucu.ton(midi, HIZ, sn)
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(HIZ).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(ton.size * 4).setTransferMode(AudioTrack.MODE_STATIC).build()
        }.getOrNull() ?: return@withContext
        try {
            t.write(ton, 0, ton.size, AudioTrack.WRITE_BLOCKING)
            t.play()
            // Çalma süresi + çıkış gecikmesi payı (Bluetooth kulaklıkta birkaç yüz ms)
            delay((sn * 1000).toLong() + 350)
        } finally { runCatching { t.stop() }; t.release() }
    }

    /**
     * Mikrofonu dinler; her perde karesinde [durum] ana iş parçacığında çağrılır. "Buldun" olunca, [enCokSn] dolunca ya
     * da iş iptal edilince durur. Mikrofon açılamazsa false döner.
     */
    @SuppressLint("MissingPermission")
    suspend fun dinle(bulucu: IlkNotaBulucu, enCokSn: Double = 30.0, durum: (IlkNotaBulucu.Durum) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val boyut = AudioRecord.getMinBufferSize(HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (boyut <= 0) return@withContext false
        val r = runCatching { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(boyut, 8192)) }.getOrNull()
        if (r == null || r.state != AudioRecord.STATE_INITIALIZED) { runCatching { r?.release() }; return@withContext false }
        val pt = PitchTracker(HIZ)
        val ham = ShortArray(2048)
        val blok = FloatArray(2048)
        try {
            r.startRecording()
            bulucu.sifirla()
            var okunan = 0L
            while (isActive && okunan < enCokSn * HIZ) {
                val k = r.read(ham, 0, ham.size)
                if (k <= 0) break
                okunan += k
                for (i in 0 until k) blok[i] = ham[i] / 32768f
                val o = pt.push(if (k == blok.size) blok else blok.copyOf(k))
                var j = 0
                var son: IlkNotaBulucu.Durum? = null
                while (j < o.size) {
                    val t = (o[j] - pt.windowSec * HIZ / 2) / HIZ
                    son = bulucu.ekle(t, o[j + 1].takeUnless { it.isNaN() })
                    j += 2
                }
                if (son != null) {
                    val d = son
                    withContext(Dispatchers.Main) { durum(d) }
                    if (d.buldun) break
                }
            }
            true
        } finally { runCatching { r.stop() }; r.release() }
    }
}
