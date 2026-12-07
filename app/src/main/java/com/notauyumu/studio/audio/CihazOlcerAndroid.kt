package com.notauyumu.studio.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Debug
import com.notauyumu.core.GecikmeOlcumu
import com.notauyumu.studio.ui.CihazOlcer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Görev 7 §6.3: cihaz kontrolünün Android ölçümleri. Mikrofon kaydı bellekte kalır, dosyaya yazılmaz; rapora yalnız
 * seviyeler girer. [gecikmeOlc], [cikislar] ve [omrOku] AppViewModel / Library'deki mevcut yollardır.
 */
class CihazOlcerAndroid(
    private val context: Context,
    override val uygulama: String,
    private val gecikmeOlc: suspend () -> GecikmeOlcumu.Sonuc?,
    private val cikislarOku: () -> Pair<List<String>, Boolean?>,
    /** Nota okuma: okunan nota sayısı. null ise (hazırlayan modu değil) adım yok. */
    private val omrOku: (suspend () -> Int)?,
) : CihazOlcer {
    override val cihaz: String = "${Build.MANUFACTURER} ${Build.MODEL}"
    override val sistem: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    override val ornekleme = HIZ

    @SuppressLint("MissingPermission")
    override suspend fun kaydet(sn: Double): FloatArray? = withContext(Dispatchers.IO) {
        val boyut = AudioRecord.getMinBufferSize(HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (boyut <= 0) return@withContext null
        val r = runCatching { AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, HIZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(boyut, 8192)) }.getOrNull()
        if (r == null || r.state != AudioRecord.STATE_INITIALIZED) { runCatching { r?.release() }; return@withContext null }
        try {
            val n = (sn * HIZ).toInt()
            val ham = ShortArray(n)
            r.startRecording()
            var i = 0
            while (i < n) { val k = r.read(ham, i, minOf(4096, n - i)); if (k <= 0) break; i += k }
            if (i < n / 2) null else FloatArray(i) { ham[it] / 32768f }
        } finally { runCatching { r.stop() }; r.release() }
    }

    override suspend fun gecikme() = gecikmeOlc()

    override fun cikislar() = cikislarOku()

    /** AudioTrack zaman damgası: yazılan kare ile hoparlöre çıkan kare arasındaki fark (çalma tamponu + donanım). */
    override suspend fun dinleGecikmesi(): Double? = withContext(Dispatchers.IO) {
        val boyut = AudioTrack.getMinBufferSize(HIZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT).coerceAtLeast(8192)
        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(HIZ).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(boyut).setTransferMode(AudioTrack.MODE_STREAM).build()
        }.getOrNull() ?: return@withContext null
        try {
            val sessiz = FloatArray(1024)
            var yazilan = 0L
            t.play()
            val olcumler = ArrayList<Double>()
            val ts = AudioTimestamp()
            val bitis = System.nanoTime() + 1_500_000_000L
            while (System.nanoTime() < bitis) {
                val k = t.write(sessiz, 0, sessiz.size, AudioTrack.WRITE_BLOCKING)
                if (k < 0) break
                yazilan += k
                if (t.getTimestamp(ts) && ts.framePosition > 0) {
                    val ms = (yazilan - ts.framePosition) * 1000.0 / HIZ - (System.nanoTime() - ts.nanoTime) / 1e6
                    if (ms > 0) olcumler += ms
                }
            }
            if (olcumler.size < 5) null else olcumler.sorted()[olcumler.size / 2]
        } finally { runCatching { t.stop() }; t.release() }
    }

    override suspend fun omr(): Triple<Double, Double?, Int>? {
        val oku = omrOku ?: return null
        val tepe = java.util.concurrent.atomic.AtomicLong(0)
        val bitti = java.util.concurrent.atomic.AtomicBoolean(false)
        val izci = Thread({
            while (!bitti.get()) { tepe.accumulateAndGet(runCatching { Debug.getPss() }.getOrDefault(0L)) { a, b -> maxOf(a, b) }; Thread.sleep(100) }
        }, "nu-cihaz-bellek").apply { isDaemon = true; start() }
        val t0 = System.nanoTime()
        val nota = try { oku() } finally { bitti.set(true); withContext(Dispatchers.IO) { izci.join(500) } }
        return Triple((System.nanoTime() - t0) / 1e9, tepe.get().takeIf { it > 0 }?.let { it / 1024.0 }, nota)
    }

    override fun ekranHz(): Double? = runCatching {
        (context.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager)
            .getDisplay(android.view.Display.DEFAULT_DISPLAY)?.refreshRate?.toDouble()
    }.getOrNull()

    companion object { const val HIZ = 44100 }
}
