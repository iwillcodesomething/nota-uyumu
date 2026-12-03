package com.notauyumu.studio.arkaplan

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.notauyumu.studio.R
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * EK2 E4: Dinle (çalma) için Media3 oturum servisi. Ekran kapalıyken ve başka uygulamadayken çalma bu servis sayesinde
 * sürer (ön plan servisi, tür mediaPlayback; Media3 çalarken öne alır, duraklayınca bırakır). Bildirim ve kilit ekranı
 * denetimleri: oynat/durdur, bir ölçü geri/ileri (önceki/sonraki düğmeleri; Bluetooth kulaklığın düğmeleri de),
 * hız ve ilerleme çubuğu. Çalmanın kendisi görünüm modelindeki [com.notauyumu.studio.audio.PracticeEngine]'dedir;
 * servis yalnız [CalmaKoprusu] üzerinden yönetir.
 *
 * Neden ExoPlayer değil: ses, eserin partilerinden canlı sentezlenir (AudioTrack); oynatılacak bir dosya yoktur.
 * [SimpleBasePlayer] Media3'ün kendi oynatıcısı olmayan uygulamalar için verdiği yoldur.
 */
@OptIn(UnstableApi::class)
class DinleServisi : MediaSessionService() {
    private var oturum: MediaSession? = null
    private val kapsam = MainScope()

    override fun onCreate() {
        super.onCreate()
        val ic = KopruOynatici(Looper.getMainLooper())
        val oyn = OlcuAtlayanOynatici(ic)
        oturum = MediaSession.Builder(this, oyn)
            .setId("dinle")
            .setSessionActivity(Bildirimler.uygulamayiAc(this, 1))
            .setCallback(Geri())
            .setCustomLayout(ImmutableList.of(
                dugme(OLCU_GERI, R.string.bildirim_olcu_geri, R.drawable.ic_olcu_geri),
                dugme(HIZ, R.string.bildirim_hiz, R.drawable.ic_hiz),
                dugme(OLCU_ILERI, R.string.bildirim_olcu_ileri, R.drawable.ic_olcu_ileri),
            ))
            .build()
        kapsam.launch {
            CalmaKoprusu.durum.collect { d ->
                ic.yenile()
                // Dinle oturumu bitti (ekrandan çıkıldı ya da kapandı): bildirim kalkar, servis kapanır
                if (d == null) stopSelf()
            }
        }
    }

    private fun dugme(eylem: String, ad: Int, simge: Int): CommandButton = CommandButton.Builder()
        .setDisplayName(getString(ad))
        .setIconResId(simge)
        .setSessionCommand(SessionCommand(eylem, Bundle.EMPTY))
        .build()

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = oturum

    /** Son uygulamalardan kaydırıldı: kullanıcının isteği çalmanın durmasıdır; kalınan yer saklanır. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        CalmaKoprusu.denetim?.kapat()
        stopSelf()
    }

    override fun onDestroy() {
        kapsam.cancel()
        oturum?.run { player.release(); release() }
        oturum = null
        super.onDestroy()
    }

    private inner class Geri : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val komutlar = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(OLCU_GERI, Bundle.EMPTY))
                .add(SessionCommand(OLCU_ILERI, Bundle.EMPTY))
                .add(SessionCommand(HIZ, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(komutlar).build()
        }

        override fun onCustomCommand(session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            val d = CalmaKoprusu.denetim
            when (customCommand.customAction) {
                OLCU_GERI -> d?.olcuAtla(-1)
                OLCU_ILERI -> d?.olcuAtla(+1)
                HIZ -> d?.hizAyarla(CalmaKoprusu.sonrakiHiz(CalmaKoprusu.durum.value?.tempoYuzde ?: 100))
                else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    companion object {
        const val OLCU_GERI = "nu.olcu_geri"
        const val OLCU_ILERI = "nu.olcu_ileri"
        const val HIZ = "nu.hiz"

        /** Dinle başlarken (uygulama öndeyken) çağrılır; Media3 çalma sürdükçe servisi öne alır. */
        fun baslat(ctx: Context): Boolean = runCatching { ctx.startService(Intent(ctx, DinleServisi::class.java)) != null }.getOrDefault(false)
    }
}

/** Görünüm modelindeki Dinle oturumunu Media3'e oynatıcı olarak gösterir. Tek öğe: açık eser. */
@OptIn(UnstableApi::class)
internal class KopruOynatici(looper: Looper) : SimpleBasePlayer(looper) {
    fun yenile() = invalidateState()

    override fun getState(): State {
        val d = CalmaKoprusu.durum.value
        val b = State.Builder().setAvailableCommands(KOMUTLAR)
        if (d == null) return b.setPlaybackState(Player.STATE_IDLE).build()
        val oge = MediaItemData.Builder("eser")
            .setMediaMetadata(MediaMetadata.Builder().setTitle(d.baslik).setArtist(d.altBaslik).setDisplayTitle(d.baslik).build())
            .setDurationUs(d.sureMs * 1000)
            .setIsSeekable(true)
            .build()
        return b.setPlaylist(listOf(oge))
            .setCurrentMediaItemIndex(0)
            .setPlaybackState(if (d.bitti) Player.STATE_ENDED else Player.STATE_READY)
            .setPlayWhenReady(d.caliyor, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setContentPositionMs { CalmaKoprusu.denetim?.konumMs() ?: 0L }
            .setPlaybackParameters(PlaybackParameters(d.tempoYuzde / 100f))
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        CalmaKoprusu.denetim?.let { if (playWhenReady) it.oynat() else it.duraklat() }
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        val d = CalmaKoprusu.denetim ?: return Futures.immediateVoidFuture()
        when (seekCommand) {
            Player.COMMAND_SEEK_FORWARD, Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> d.olcuAtla(+1)
            Player.COMMAND_SEEK_BACK, Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> d.olcuAtla(-1)
            else -> if (positionMs >= 0) d.konumaGit(positionMs)
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleSetPlaybackParameters(playbackParameters: PlaybackParameters): ListenableFuture<*> {
        CalmaKoprusu.denetim?.hizAyarla(CalmaKoprusu.hizdanYuzde(playbackParameters.speed))
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        CalmaKoprusu.denetim?.duraklat()
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> = Futures.immediateVoidFuture()

    companion object {
        val KOMUTLAR: Player.Commands = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE, Player.COMMAND_STOP, Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM, Player.COMMAND_SEEK_FORWARD, Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SET_SPEED_AND_PITCH, Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_METADATA,
            Player.COMMAND_GET_TIMELINE, Player.COMMAND_RELEASE,
        ).build()
    }
}

/**
 * Tek öğeli listede Media3 "sonraki/önceki"yi yok sayar; bildirimdeki ve Bluetooth kulaklıktaki bu düğmeler burada
 * bir ölçü ileri/geri demektir.
 */
@OptIn(UnstableApi::class)
internal class OlcuAtlayanOynatici(private val ic: KopruOynatici) : ForwardingPlayer(ic) {
    private fun atla(fark: Int) { CalmaKoprusu.denetim?.olcuAtla(fark) }
    override fun seekToNext() = atla(+1)
    override fun seekToPrevious() = atla(-1)
    override fun seekToNextMediaItem() = atla(+1)
    override fun seekToPreviousMediaItem() = atla(-1)
    override fun seekForward() = atla(+1)
    override fun seekBack() = atla(-1)
    override fun hasNextMediaItem(): Boolean = CalmaKoprusu.durum.value != null
    override fun hasPreviousMediaItem(): Boolean = CalmaKoprusu.durum.value != null
}
