package com.notauyumu.studio.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * GOREV-6 D5: çalışma sırasında dışarıdan gelen kesintiler. Oturum başlarken [baslat], biterken [bitir] çağrılır.
 *
 * - Kulaklık çıkarıldı (ACTION_AUDIO_BECOMING_NOISY): ses birden hoparlöre geçmesin, çalma durur.
 * - Telefon araması (ses odağı geçici olarak gitti, telefon çalıyor ya da görüşmede): çalışma durur.
 * - Başka bir uygulama sesi aldı (ses odağı gitti): çalışma durur.
 *
 * Bildirim sesi gibi kısa kesintiler (ses kısılabilir odak kaybı) yok sayılır. İzin gerekmez (telefon durumu okunmaz;
 * arama, ses yöneticisinin kipinden anlaşılır).
 */
class SesKesintisi(private val ctx: Context, private val bildir: (Neden) -> Unit) {
    enum class Neden { KULAKLIK_CIKTI, ARAMA, BASKA_UYGULAMA }

    private val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var alici: BroadcastReceiver? = null
    private var odak: AudioFocusRequest? = null
    @Volatile private var bitti = false
    /** Kulaklık çıkınca durulsun mu (eşliksiz söylerken telefon zaten susar; durmaya gerek yok). */
    var kulaklikIzlensin = true

    private val dinleyici = AudioManager.OnAudioFocusChangeListener { d ->
        when (d) {
            AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> gonder(if (aramada()) Neden.ARAMA else Neden.BASKA_UYGULAMA)
            else -> Unit // AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK (bildirim) ve geri kazanım
        }
    }

    private fun aramada(): Boolean = runCatching {
        am.mode == AudioManager.MODE_RINGTONE || am.mode == AudioManager.MODE_IN_CALL || am.mode == AudioManager.MODE_IN_COMMUNICATION ||
            (Build.VERSION.SDK_INT >= 33 && am.mode == AudioManager.MODE_CALL_SCREENING)
    }.getOrDefault(false)

    private fun gonder(n: Neden) {
        if (bitti) return
        if (n == Neden.KULAKLIK_CIKTI && !kulaklikIzlensin) return
        bildir(n)
    }

    fun baslat() {
        bitti = false
        val a = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { if (i?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) gonder(Neden.KULAKLIK_CIKTI) }
        }
        // Sistem yayını; yalnız sistem gönderebilir
        runCatching { ContextCompat.registerReceiver(ctx, a, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_EXPORTED) }
            .onSuccess { alici = a }
        val istek = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener(dinleyici)
            .setWillPauseWhenDucked(false)
            .build()
        // Odak alınamazsa (görüşme sürüyor) çalışma yine başlar; kesinti gelirse bildirilir
        runCatching { am.requestAudioFocus(istek) }.onSuccess { odak = istek }
    }

    fun bitir() {
        bitti = true
        alici?.let { runCatching { ctx.unregisterReceiver(it) } }
        alici = null
        odak?.let { runCatching { am.abandonAudioFocusRequest(it) } }
        odak = null
    }
}
