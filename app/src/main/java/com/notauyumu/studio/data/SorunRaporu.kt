package com.notauyumu.studio.data

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Paylaşılabilir sorun raporu: sürüm, cihaz, son iletiler ve (varsa) son çökmenin yığın izi. Ses kaydı, nota
 * içeriği ya da kişisel bilgi girmez; kullanıcı raporu paylaşmadan önce metni görür (paylaşım ekranında).
 */
object SorunRaporu {
    private fun cokme(ctx: Context) = File(ctx.filesDir, "son_cokme.txt")

    /** Yakalanmamış hatayı bir sonraki açılışta rapora eklemek için dosyaya yazar, sonra sistemin işleyicisine bırakır. */
    fun kur(ctx: Context) {
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
                cokme(ctx).writeText("${zaman()} [${t.name}]\n" + sw.toString().lineSequence().take(40).joinToString("\n"))
            }
            onceki?.uncaughtException(t, e)
        }
    }

    fun surum(ctx: Context): Pair<String, Long> = runCatching {
        val p = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        (p.versionName ?: "?") to (if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong())
    }.getOrDefault("?" to 0L)

    private fun zaman() = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("tr")).format(Date())

    fun olustur(ctx: Context, sonIletiler: List<String>, eserSayisi: Int, ekran: String): String {
        val (ad, kod) = surum(ctx)
        val rt = Runtime.getRuntime()
        return buildString {
            appendLine("Nota Uyumu sorun raporu")
            appendLine("Tarih: ${zaman()}")
            appendLine("Sürüm: $ad ($kod)")
            appendLine("Cihaz: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Bellek: en çok ${rt.maxMemory() / 1_048_576} MB, kullanılan ${(rt.totalMemory() - rt.freeMemory()) / 1_048_576} MB")
            appendLine("Ekran: $ekran, kitaplıkta $eserSayisi eser")
            appendLine()
            appendLine("Son iletiler:")
            if (sonIletiler.isEmpty()) appendLine("(yok)") else sonIletiler.forEach { appendLine("- $it") }
            cokme(ctx).takeIf { it.exists() }?.let { appendLine(); appendLine("Son çökme:"); appendLine(it.readText()) }
            appendLine()
            appendLine("Ne yapıyordun? (buraya bir iki cümle yaz)")
        }
    }
}
