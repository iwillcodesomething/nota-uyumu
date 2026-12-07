package com.notauyumu.studio.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.notauyumu.core.OlcuGuveni
import com.notauyumu.core.Score
import com.notauyumu.core.porte.PorteDilimi
import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Görev 7 §5.1 (K-083): Android porte görünümü. OpenSheetMusicDisplay ve ortak sürücü (`assets/porte/surucu.js`, web ile
 * aynı dosya) çevrimdışı bir WebView'da çalışır: sayfa [WebViewAssetLoader] ile APK varlıklarından açılır, başka her
 * istek 403 ile geri çevrilir ve ağ yüklemeleri kapalıdır (R-1; uygulamanın INTERNET izni de yok).
 */
object PorteVarliklari {
    const val ALAN = WebViewAssetLoader.DEFAULT_DOMAIN
    const val SAYFA = "https://$ALAN/assets/porte/porte.html"

    fun yukleyici(ctx: Context): WebViewAssetLoader = WebViewAssetLoader.Builder()
        .setDomain(ALAN)
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
        .build()
}

/** Yalnız APK varlıklarını veren istemci: bilinmeyen her adres (ağ dahil) boş 403 yanıtı alır, sayfa başka yere gidemez. */
class PorteIstemcisi(private val yukleyici: WebViewAssetLoader) : WebViewClient() {
    fun yanit(url: Uri): WebResourceResponse =
        yukleyici.shouldInterceptRequest(url) ?: WebResourceResponse("text/plain", "utf-8", 403, "Yasak", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse = yanit(request.url)

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
}

/**
 * JavaScript köprüsü (`window.NotaPorteKopru`). [dilim] sürücünün istediği ölçü dilimini çekirdekten (PorteDilimi) üretir;
 * JavaBridge iş parçacığında çağrılır, sonuçlar önbellekte tutulur.
 */
class PorteKoprusu(private val anaIs: (Runnable) -> Unit = { Handler(Looper.getMainLooper()).post(it) }) {
    @Volatile private var veri: Veri? = null
    private val onbellek = ConcurrentHashMap<Int, String>()

    /** Sayfa yüklendi ve kütüphane hazır mı (ana iş parçacığında bildirilir). */
    var hazirDinleyici: ((Boolean) -> Unit)? = null
    /** İlk dilimin çizim süresi (ms); ölçüm ve test için. */
    var sonIlkCizimMs: Double? = null; private set
    var sonHata: String? = null; private set

    class Veri(val score: Score, val dilimler: List<IntRange>)

    fun kur(score: Score, boy: Int) {
        onbellek.clear()
        veri = Veri(score, PorteDilimi.araliklar(score.measures.size, boy))
        sonIlkCizimMs = null
    }

    @JavascriptInterface
    fun dilim(i: Int): String {
        val v = veri ?: return ""
        val a = v.dilimler.getOrNull(i) ?: return ""
        return onbellek.getOrPut(i) { PorteDilimi.xml(v.score, a) }
    }

    @JavascriptInterface
    fun hazir(tamam: Boolean) { anaIs(Runnable { hazirDinleyici?.invoke(tamam) }) }

    @JavascriptInterface
    fun ilkCizim(ms: Double) { sonIlkCizimMs = ms }

    @JavascriptInterface
    fun hata(ileti: String) { sonHata = ileti }

    companion object { const val AD = "NotaPorteKopru" }
}

/**
 * Porte WebView'ını eser ekranı açılınca önceden kurar (K-083: kütüphane çalışma ekranından önce yüklenir); çalışma
 * ekranı aynı WebView'ı kullanır. Yalnız ana iş parçacığında.
 */
class PorteOnYukleyici {
    val kopru = PorteKoprusu()
    var webView: WebView? = null; private set
    /** Sayfa yüklendi, kütüphane hazır. */
    var hazir by mutableStateOf(false); private set
    /** Kütüphane yüklenemedi: arayüz ruloya döner. */
    var basarisiz by mutableStateOf(false); private set

    @SuppressLint("SetJavaScriptEnabled")
    fun hazirla(ctx: Context): WebView {
        webView?.let { return it }
        val app = ctx.applicationContext
        val wv = WebView(app)
        wv.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            domStorageEnabled = false
            setGeolocationEnabled(false)
            mediaPlaybackRequiresUserGesture = true
        }
        wv.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        wv.webViewClient = PorteIstemcisi(PorteVarliklari.yukleyici(app))
        kopru.hazirDinleyici = { tamam -> hazir = tamam; basarisiz = !tamam }
        wv.addJavascriptInterface(kopru, PorteKoprusu.AD)
        wv.loadUrl(PorteVarliklari.SAYFA)
        webView = wv
        return wv
    }

    fun js(kod: String) { webView?.evaluateJavascript(kod, null) }

    fun birak() {
        webView?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }
        webView = null
        hazir = false
    }
}

/** Görev 7 §5.1: çalışma ekranında porte ya da piyano rulosu (tercih kalıcı). */
enum class CalismaGorunumu { PORTE, RULO }

internal const val CALISMA_PORTE = "calisma-porte"

private fun Color.css(): String = String.format(java.util.Locale.ROOT, "#%06X", toArgb() and 0xFFFFFF)

/**
 * Porte görünümü. İmleç sürücünün kendi karesinde yürür ([saat] ile ayarlanır, 0,5 sn'de bir düzeltilir); nota başı
 * renkleri mevcut canlı veriden ([SessionView.noteAccuracy], rulodaki kural) 150 ms'de bir yalnız değişenler gönderilir.
 */
@Composable
internal fun PorteGorunumu(vm: AppViewModel, s: SessionView, aciklama: String, modifier: Modifier) {
    val on = vm.porte
    AndroidView(
        factory = { ctx -> on.hazirla(ctx).also { (it.parent as? ViewGroup)?.removeView(it) } },
        modifier = modifier.testTag(CALISMA_PORTE).semantics { contentDescription = aciklama },
    )
    val gizli = vm.digerleriGizli
    LaunchedEffect(s, on.hazir, gizli) {
        if (!on.hazir) return@LaunchedEffect
        on.kopru.kur(s.score, PorteDilimi.VARSAYILAN_BOY)
        val ayar = PorteDilimi.ayarJson(s.score, s.line.id)
        val ilkOlcu = (s.score.measureAt(s.from)?.index ?: 1)
        val secenek = com.notauyumu.core.paket.Json.write(
            linkedMapOf(
                "renkler" to linkedMapOf("metin" to Palette.Text.css(), "vurgu" to Palette.Accent.css(), "zemin" to Palette.Surface.css(), "bant" to "rgba(${(Palette.Accent.red * 255).toInt()},${(Palette.Accent.green * 255).toInt()},${(Palette.Accent.blue * 255).toInt()},0.10)"),
                "digerleri" to if (gizli) "gizli" else "soluk",
                "baslangicOlcu" to ilkOlcu,
                "zoom" to 0.75,
            ),
        )
        on.js("porteKur($ayar,$secenek)")
        val guvensiz = s.score.measures.filter { !OlcuGuveni.guvenilir(it) }.map { it.index }.toSet()
        val gonderilen = arrayOfNulls<String>(s.line.notes.size)
        var sonSaat = 0L
        var sonZaman = s.now
        while (true) {
            val simdi = System.nanoTime()
            if (simdi - sonSaat > 500_000_000L) {
                // Hız gözlenen ilerlemeden (duraklama ya da geri sayımda 0); sürücü iki ayar arasında kendi karesinde yürür
                val hiz = if (sonSaat == 0L) 1.0 else ((s.now - sonZaman) / ((simdi - sonSaat) / 1e9)).coerceIn(0.0, 2.0)
                sonSaat = simdi; sonZaman = s.now
                on.js("porte&&porte.saat(${s.now},$hiz)")
            }
            val degisen = StringBuilder()
            for ((i, n) in s.line.notes.withIndex()) {
                val aktif = s.now >= n.startSec && s.now < n.endSec
                val renk = when {
                    n.measureIndex in guvensiz -> Palette.Muted.css()
                    aktif -> Palette.Accent.css()
                    n.endSec <= s.now && vm.mode == Mode.SING -> s.noteAccuracy(n)?.let { Palette.accuracy(it).css() }
                    else -> null
                }
                if (renk != gonderilen[i]) {
                    gonderilen[i] = renk
                    if (degisen.isNotEmpty()) degisen.append(',')
                    degisen.append('"').append(i).append("\":").append(if (renk == null) "null" else "\"$renk\"")
                }
            }
            if (degisen.isNotEmpty()) on.js("porte&&porte.renkler_({$degisen})")
            delay(150)
        }
    }
}
