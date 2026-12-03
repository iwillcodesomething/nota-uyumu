package com.notauyumu.studio.arkaplan

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * EK2 E4 (Samsung pil yardımı): Samsung ve bazı üreticiler arka plandaki uygulamaları uyutur ("Derin uyku",
 * "Kısıtlı"). Durum izinsiz okunur; ayar sayfası izinsiz bir Intent'le açılır. REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
 * izni kullanılmaz (K-039): kullanıcı seçimi kendi yapar, uygulama sistemden "beni muaf tut" istemez.
 */
object PilYardimi {
    enum class Durum { SINIRSIZ, OPTIMIZE, KISITLI }

    fun durum(ctx: Context): Durum {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (Build.VERSION.SDK_INT >= 28 && runCatching { am?.isBackgroundRestricted }.getOrNull() == true) return Durum.KISITLI
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return if (runCatching { pm?.isIgnoringBatteryOptimizations(ctx.packageName) }.getOrNull() == true) Durum.SINIRSIZ else Durum.OPTIMIZE
    }

    fun samsung(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    /**
     * Uygulamanın kendi ayar sayfası (Samsung'da "Pil" → "Sınırsız" buradan seçilir). Açılamazsa genel pil
     * optimizasyonu listesi. Hiçbiri izin istemez.
     */
    fun ayarIntentleri(ctx: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
    ).map { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    fun ayariAc(ctx: Context): Boolean = ayarIntentleri(ctx).any { i -> runCatching { ctx.startActivity(i) }.isSuccess }
}
