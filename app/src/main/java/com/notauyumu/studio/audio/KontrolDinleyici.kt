package com.notauyumu.studio.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import com.notauyumu.core.Arrangement
import com.notauyumu.core.MixSettings
import com.notauyumu.core.Note
import com.notauyumu.core.SoundKind
import com.notauyumu.core.SynthEvent
import com.notauyumu.core.SynthRenderer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

/**
 * v5 F3: Kontrol sonucundaki bir hatanın A/B dinlemesi. Önce doğrusu (notanın [SynthRenderer] ile sentezi), 300 ms ara,
 * sonra kayıttan o dilim. Ses önce tek dizi olarak hazırlanır ([hazirla]; Android'siz denenir), sonra [cal] çalar.
 */
object KontrolDinleyici {
    const val HIZ = 44100
    const val ARA_MS = 300
    /** Kayıt diliminin hata aralığının iki yanındaki payı (sn). */
    const val PAY_SN = 0.15

    /** [dogruSonu]: örnek sırası; bundan sonra ara, sonra kayıt başlar. [kayitBasi]: kayıt diliminin başladığı örnek (yoksa -1). */
    class Parca(val ornekler: FloatArray, val dogruSonu: Int, val kayitBasi: Int)

    /**
     * [dogru]: doğru çalınacak notalar (eser zamanında); [kayit]/[kayitHizi]: çözülmüş kayıt (yoksa null);
     * [kayitAraligi]: kayıtta çalınacak dilim (sn, pay eklenir).
     */
    fun hazirla(dogru: List<Note>, kayit: FloatArray?, kayitHizi: Int, kayitAraligi: Pair<Double, Double>?): Parca {
        val bas = dogru.minOfOrNull { it.startSec } ?: 0.0
        val olaylar = dogru.map { SynthEvent(it.startSec - bas, max(it.durationSec, 0.45), it.midi, SoundKind.OWN) }
        val son = olaylar.maxOfOrNull { it.startSec + it.durSec } ?: 0.0
        val duzen = Arrangement(olaylar, scoreOffsetSec = bas, lengthSec = son + 0.15, countInSec = 0.0)
        val karisim = MixSettings(ownGain = 1f, othersGain = 0f, metronome = false, countIn = false, startingPitch = false, accompanimentGain = 0f)
        val renderer = SynthRenderer(HIZ, duzen, karisim)
        val n = ceil(duzen.lengthSec * HIZ).toInt()
        val sentez = FloatArray(n)
        val blok = FloatArray(4096)
        var yaz = 0
        while (yaz < n) {
            renderer.render(blok)
            val k = minOf(blok.size, n - yaz)
            for (i in 0 until k) sentez[yaz + i] = blok[i] * 2.5f
            yaz += k
        }
        val dilim = if (kayit != null && kayitAraligi != null) dilimle(kayit, kayitHizi, kayitAraligi) else null
        val ara = HIZ * ARA_MS / 1000
        if (dilim == null) return Parca(sentez, sentez.size, -1)
        val hepsi = FloatArray(sentez.size + ara + dilim.size)
        sentez.copyInto(hepsi)
        dilim.copyInto(hepsi, sentez.size + ara)
        return Parca(hepsi, sentez.size, sentez.size + ara)
    }

    /** Kayıttan [aralik] ± [PAY_SN] dilimi, [HIZ]'a çevrilmiş ve ses düzeyi dengelenmiş. Boş dilim null. */
    fun dilimle(kayit: FloatArray, hiz: Int, aralik: Pair<Double, Double>): FloatArray? {
        val a = ((aralik.first - PAY_SN) * hiz).toInt().coerceIn(0, kayit.size)
        val b = ((aralik.second + PAY_SN) * hiz).toInt().coerceIn(0, kayit.size)
        if (b - a < hiz / 20) return null
        val d = AudioDecoder.resample(kayit.copyOfRange(a, b), hiz, HIZ).copyOf()
        val tepe = d.maxOfOrNull { abs(it) } ?: 0f
        if (tepe > 1e-4f) { val k = 0.6f / tepe; for (i in d.indices) d[i] *= k }
        return d
    }

    /** Çalan oturum; [durdur] ile kesilir. [faz]: 1 doğrusu, 2 kayıt, 0 bitti. Geri çağrımlar ana iş parçacığındadır. */
    class Oturum internal constructor(private val parca: Parca, private val faz: (Int) -> Unit) {
        @Volatile private var dur = false
        private val ana = Handler(Looper.getMainLooper())
        private var iplik: Thread? = null

        internal fun baslat() {
            iplik = Thread({
                var track: AudioTrack? = null
                try {
                    val boyut = AudioTrack.getMinBufferSize(HIZ, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT).coerceAtLeast(16384)
                    track = AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(AudioFormat.Builder().setSampleRate(HIZ).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(boyut).setTransferMode(AudioTrack.MODE_STREAM).build()
                    track.play()
                    ana.post { if (!dur) faz(1) }
                    var i = 0
                    var sonFaz = 1
                    val x = parca.ornekler
                    while (i < x.size && !dur) {
                        val k = minOf(2048, x.size - i)
                        if (track.write(x, i, k, AudioTrack.WRITE_BLOCKING) < 0) break
                        i += k
                        if (parca.kayitBasi in 0..i && sonFaz == 1) { sonFaz = 2; ana.post { if (!dur) faz(2) } }
                    }
                    if (!dur) { track.stop() } else track.pause()
                } catch (_: Throwable) {
                } finally {
                    runCatching { track?.release() }
                    ana.post { faz(0) }
                }
            }, "nu-kontrol-ab").apply { start() }
        }

        fun durdur() { dur = true }
    }

    fun cal(parca: Parca, faz: (Int) -> Unit): Oturum = Oturum(parca, faz).also { it.baslat() }
}
