package com.notauyumu.studio.data

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration

/**
 * G7 §4.4: uzun işlem (nota okuma) sırasında düşük bellek uyarısını izler. Sistem uyarısı (onTrimMemory, onLowMemory),
 * ActivityManager'ın "bellek az" bayrağı ya da Java yığınında [YIGIN_PAYI]'ndan az yer kalması işi durdurur; iş o
 * ana kadarki sayfaları kaydeder ve kullanıcıya söyler. [baslat] ile kaydolur, [close] ile bırakır.
 */
class BellekIzci(private val context: Context) : ComponentCallbacks2, java.io.Closeable {
    @Volatile var uyarildi = false
        private set

    private val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    fun baslat(): BellekIzci { uyarildi = false; context.registerComponentCallbacks(this); return this }

    /** Her sayfa sonunda sorulur. */
    fun durmali(): Boolean {
        if (uyarildi) return true
        val rt = Runtime.getRuntime()
        if (rt.maxMemory() - (rt.totalMemory() - rt.freeMemory()) < YIGIN_PAYI) { uyarildi = true; return true }
        val mi = ActivityManager.MemoryInfo()
        if (runCatching { am?.getMemoryInfo(mi) }.isSuccess && am != null && mi.lowMemory) { uyarildi = true; return true }
        return false
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) { if (dusukBellek(level)) uyarildi = true }

    @Deprecated("ComponentCallbacks")
    override fun onLowMemory() { uyarildi = true }

    override fun onConfigurationChanged(newConfig: Configuration) {}

    override fun close() { context.unregisterComponentCallbacks(this) }

    companion object {
        /** Bir sayfa ve ara tamponları için gereken en az boş yığın. */
        const val YIGIN_PAYI = 48L shl 20

        /**
         * Uygulama önplandayken "bellek azalıyor" (RUNNING_LOW, RUNNING_CRITICAL) ve arka plandayken "sıradaki kapatılacak
         * sensin" (MODERATE ve üstü) düzeyleri. UI_HIDDEN (yalnız ekran değişti) ve BACKGROUND işi durdurmaz.
         */
        @Suppress("DEPRECATION")
        fun dusukBellek(level: Int): Boolean =
            level in ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW until ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE
    }
}
