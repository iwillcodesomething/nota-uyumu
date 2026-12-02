package com.notauyumu.studio.data

import android.content.Context
import com.notauyumu.studio.R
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
    /** Son çökmenin kullanıcıya henüz sorulmadığını gösterir (GOREV-6 D5). */
    private fun bekleyen(ctx: Context) = File(ctx.filesDir, "cokme_soru_bekliyor")
    /** Yerel hata günlüğü: son çökmeler, en çok [GUNLUK_SINIR] bayt; telefondan yalnız kullanıcı paylaşırsa çıkar. */
    fun gunluk(ctx: Context) = File(ctx.filesDir, "hata_gunlugu.txt")
    private const val GUNLUK_SINIR = 64 * 1024

    @Volatile private var bizimki: Thread.UncaughtExceptionHandler? = null

    /**
     * Yakalanmamış hatayı yerel günlüğe ve bir sonraki açılışta sorulmak üzere dosyaya yazar, sonra sistemin
     * işleyicisine bırakır (uygulama kapanır). Bir kez kurulur; etkinlik yeniden oluşunca zincir uzamaz.
     */
    fun kur(ctx: Context) {
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        if (onceki != null && onceki === bizimki) return
        val app = ctx.applicationContext ?: ctx
        val h = Thread.UncaughtExceptionHandler { t, e ->
            runCatching { cokmeyiYaz(app, t, e) }
            onceki?.uncaughtException(t, e)
        }
        bizimki = h
        Thread.setDefaultUncaughtExceptionHandler(h)
    }

    /** Çökmeyi yazar (işleyici ve testler çağırır). */
    fun cokmeyiYaz(ctx: Context, t: Thread, e: Throwable) {
        val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
        val metin = "${zaman()} [${t.name}] ${surum(ctx).first}\n" + sw.toString().lineSequence().take(40).joinToString("\n")
        cokme(ctx).writeText(metin)
        bekleyen(ctx).writeText(zaman())
        val g = gunluk(ctx)
        val eski = if (g.exists()) g.readText() else ""
        g.writeText((eski + metin + "\n\n").takeLast(GUNLUK_SINIR))
    }

    /** Önceki açılışta çökme olduysa ve henüz sorulmadıysa çökmenin özeti (ilk satırlar); yoksa null. */
    fun bekleyenCokme(ctx: Context): String? = runCatching {
        if (!bekleyen(ctx).exists() || !cokme(ctx).exists()) null else cokme(ctx).readText().lineSequence().take(3).joinToString("\n")
    }.getOrNull()

    /** Kullanıcı soruyu yanıtladı (paylaştı ya da vazgeçti): bir daha sorulmaz. Günlük ve son çökme raporda kalır. */
    fun cokmeSoruldu(ctx: Context) { runCatching { bekleyen(ctx).delete() } }

    fun surum(ctx: Context): Pair<String, Long> = runCatching {
        val p = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        (p.versionName ?: "?") to (if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else @Suppress("DEPRECATION") p.versionCode.toLong())
    }.getOrDefault("?" to 0L)

    private fun zaman() = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale("tr")).format(Date())

    fun olustur(ctx: Context, sonIletiler: List<String>, eserSayisi: Int, ekran: String): String {
        val (ad, kod) = surum(ctx)
        val rt = Runtime.getRuntime()
        return buildString {
            appendLine(ctx.getString(R.string.rapor_baslik))
            appendLine(ctx.getString(R.string.rapor_tarih, zaman()))
            appendLine(ctx.getString(R.string.rapor_surum, ad, kod))
            appendLine(ctx.getString(R.string.rapor_cihaz, Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
            appendLine(ctx.getString(R.string.rapor_bellek, rt.maxMemory() / 1_048_576, (rt.totalMemory() - rt.freeMemory()) / 1_048_576))
            appendLine(ctx.getString(R.string.rapor_ekran, ekran, eserSayisi))
            appendLine()
            appendLine(ctx.getString(R.string.rapor_son_iletiler))
            if (sonIletiler.isEmpty()) appendLine(ctx.getString(R.string.rapor_yok)) else sonIletiler.forEach { appendLine("- $it") }
            cokme(ctx).takeIf { it.exists() }?.let { appendLine(); appendLine(ctx.getString(R.string.rapor_son_cokme)); appendLine(it.readText()) }
            appendLine()
            appendLine(ctx.getString(R.string.rapor_ne_yapiyordun))
        }
    }
}
