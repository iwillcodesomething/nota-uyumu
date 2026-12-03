package com.notauyumu.studio.arkaplan

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.notauyumu.studio.R

/**
 * EK2 E4 (Söyle): mikrofon ön plan servisi (tür microphone). Ekran kilitlenince ya da başka uygulamaya geçilince kayıt
 * ve canlı analiz sürsün diye vardır; mikrofonu kendisi açmaz (mikrofonu, kullanıcının başlattığı Söyle oturumu açar).
 *
 * R-4 (arka planda kendiliğinden mikrofon yok):
 * - Yalnız [baslat] ile ve yalnız uygulama öndeyken ([OnPlan.onde]) başlar; kullanıcı Söyle'ye basmadan çağrılmaz.
 * - Sistem servisi yeniden kurarsa (eylemsiz Intent) hiçbir şey açmadan kapanır; START_NOT_STICKY.
 * - "Kayıt yapılıyor" bildirimi servis sürdükçe durur ve her zaman "Kaydı durdur" eylemini taşır.
 */
class KayitServisi : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            EYLEM_BASLAT -> {
                val ok = runCatching {
                    ServiceCompat.startForeground(this, Bildirimler.NO_KAYIT, bildirim(this, intent.getStringExtra(EK_BASLIK)),
                        if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
                }.isSuccess
                calisiyor = ok
                if (!ok) stopSelf(startId)
            }
            EYLEM_DURDUR -> {
                // Bildirimden "Kaydı durdur": oturum o ana kadarki bölümle puanlanır
                durdurIstegi?.invoke()
                kapat()
            }
            else -> kapat() // sistem yeniden başlatması ya da bilinmeyen istek: mikrofon açılmaz
        }
        return START_NOT_STICKY
    }

    /** Son uygulamalardan kaydırıldı: kayıt güvenle kapatılır, yazılan parçalar "yarım kalan çalışma" olarak kalır. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        gorevKaldirildi?.invoke()
        kapat()
    }

    override fun onDestroy() { calisiyor = false; super.onDestroy() }

    private fun kapat() {
        calisiyor = false
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    companion object {
        const val EYLEM_BASLAT = "com.notauyumu.studio.kayit.BASLAT"
        const val EYLEM_DURDUR = "com.notauyumu.studio.kayit.DURDUR"
        const val EK_BASLIK = "baslik"

        /** Servis şu an ön planda mı (test ve görünüm modeli için). */
        @Volatile var calisiyor = false; private set
        /** "Kaydı durdur"a basılınca görünüm modelinin oturumu bitirmesi (ana iş parçacığında çağrılır). */
        @Volatile var durdurIstegi: (() -> Unit)? = null
        /** Uygulama kapatılınca (son uygulamalardan kaydırma) kaydı güvenle kapatma. */
        @Volatile var gorevKaldirildi: (() -> Unit)? = null

        /**
         * Kullanıcı Söyle'yi başlattığında çağrılır. Uygulama önde değilse başlatmaz ve false döner (R-4; Android 14+ zaten
         * arka plandan mikrofon servisine izin vermez).
         */
        fun baslat(ctx: Context, baslik: String): Boolean {
            if (!OnPlan.onde) return false
            return runCatching {
                ContextCompat.startForegroundService(ctx, Intent(ctx, KayitServisi::class.java).setAction(EYLEM_BASLAT).putExtra(EK_BASLIK, baslik))
            }.isSuccess
        }

        fun bitir(ctx: Context) { runCatching { ctx.stopService(Intent(ctx, KayitServisi::class.java)) } }

        fun bildirim(ctx: Context, baslik: String?): Notification {
            Bildirimler.kanallariKur(ctx)
            val durdur = PendingIntent.getService(ctx, 2, Intent(ctx, KayitServisi::class.java).setAction(EYLEM_DURDUR),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            return NotificationCompat.Builder(ctx, Bildirimler.KANAL_KAYIT)
                .setSmallIcon(R.drawable.ic_bildirim_kayit)
                .setContentTitle(ctx.getString(R.string.kayit_yapiliyor))
                .setContentText(baslik ?: ctx.getString(R.string.kayit_yapiliyor_metin))
                .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(baslik, ctx.getString(R.string.kayit_yapiliyor_metin)).joinToString("\n")))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(Bildirimler.uygulamayiAc(ctx, 3))
                .addAction(R.drawable.ic_bildirim_kayit, ctx.getString(R.string.kaydi_durdur), durdur)
                .build()
        }
    }
}
