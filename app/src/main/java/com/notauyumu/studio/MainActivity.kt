package com.notauyumu.studio

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.notauyumu.studio.ui.App
import com.notauyumu.studio.ui.AppViewModel
import com.notauyumu.studio.ui.NotaUyumuTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.notauyumu.studio.data.SorunRaporu.kur(applicationContext)
        enableEdgeToEdge()
        // EK2 E1: önceki oturumda yarım kalmış içe aktarmanın geçici dosyaları (süreç öldürüldüyse) silinir
        if (savedInstanceState == null) { com.notauyumu.studio.data.IceGirisi.temizle(applicationContext); handleIntent(intent) }
        setContent { NotaUyumuTheme { App(vm) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        com.notauyumu.studio.arkaplan.OnPlan.onde = true
    }

    override fun onStop() {
        super.onStop()
        com.notauyumu.studio.arkaplan.OnPlan.onde = false
        // EK2 E4: arka plan servisi kurulduysa Dinle ve Söyle sürer; kurulamadıysa ses/mikrofon açık kalmasın
        vm.onAppHidden()
    }

    private fun handleIntent(intent: Intent?) {
        // v5 F3: "Paylaş → Nota Uyumu" ile gelen ses Kontrol akışına gider; öbür dosyalar (nota, paket) eskisi gibi
        if (sesPaylasimi(intent)) { gelenAdres(intent)?.let(vm.kontrol::sesGeldi); return }
        gelenAdres(intent)?.let(vm::import)
        // EK2 E4: "iş bitti" bildirimi: o işin sonucuna gidilir
        runCatching { intent?.getStringExtra(com.notauyumu.studio.arkaplan.Bildirimler.EK_AGIR_IS) }.getOrNull()?.let(vm::agirIsSonucunaGit)
    }

    companion object {
        /** SEND ile gelen ses (ses türleri ya da Ogg). Tür yalnız yönlendirme içindir; içerik IceGirisi'nde yine denetlenir. */
        fun sesPaylasimi(intent: Intent?): Boolean = runCatching {
            intent?.action == Intent.ACTION_SEND && intent.type?.lowercase()?.let { it.startsWith("audio/") || it == "application/ogg" } == true
        }.getOrDefault(false)

        /**
         * "Birlikte aç" (VIEW) ve "Paylaş" (SEND). EK2 E1: başka uygulamadan gelen Intent'e güvenilmez; eksik adres, yanlış
         * türde ek ya da okunamayan Intent null verir, etkinliği düşürmez (eski Android'de yanlış türdeki ek
         * ClassCastException verir).
         */
        fun gelenAdres(intent: Intent?): Uri? = runCatching {
            when (intent?.action) {
                Intent.ACTION_VIEW -> intent.data
                Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    else @Suppress("DEPRECATION") (intent.getParcelableExtra<android.os.Parcelable>(Intent.EXTRA_STREAM) as? Uri)
                else -> null
            }
        }.getOrNull()
    }
}
