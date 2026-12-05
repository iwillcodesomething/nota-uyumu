package com.notauyumu.studio.arkaplan

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.notauyumu.studio.MainActivity
import com.notauyumu.studio.R

/** EK2 E4: arka plan bildirim kanalları (kayıt ve ağır işler). Dinle'nin kanalını Media3 kendisi kurar. */
object Bildirimler {
    const val KANAL_KAYIT = "kayit"
    const val KANAL_IS = "agir-is"
    const val KANAL_IS_BITTI = "agir-is-bitti"

    const val NO_KAYIT = 4101
    const val NO_IS = 4102
    const val NO_IS_BITTI = 4103

    fun kanallariKur(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(KANAL_KAYIT, ctx.getString(R.string.kanal_kayit), NotificationManager.IMPORTANCE_LOW).apply {
            description = ctx.getString(R.string.kanal_kayit_aciklama); setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(KANAL_IS, ctx.getString(R.string.kanal_agir_is), NotificationManager.IMPORTANCE_LOW).apply {
            description = ctx.getString(R.string.kanal_agir_is_aciklama); setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(KANAL_IS_BITTI, ctx.getString(R.string.kanal_is_bitti), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = ctx.getString(R.string.kanal_is_bitti_aciklama)
        })
    }

    /** "İş bitti" bildiriminden gelen niyetteki ağır iş kimliği (uygulama açılınca o işin sonucuna gidilir). */
    const val EK_AGIR_IS = "com.notauyumu.studio.agir_is"

    /**
     * Bildirime dokununca uygulama açılır (yeni görev açmadan, var olanı öne getirir). [isId] verilirse niyet o ağır işin
     * kimliğini taşır ([EK_AGIR_IS]).
     */
    fun uygulamayiAc(ctx: Context, istek: Int = 0, isId: String? = null): PendingIntent = PendingIntent.getActivity(
        ctx, istek, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { isId?.let { putExtra(EK_AGIR_IS, it) } },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
