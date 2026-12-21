package com.notauyumu.studio.ui

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.heightIn

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R

@Composable
fun App(vm: AppViewModel) {
    val snackbar = remember { SnackbarHostState() }
    // İleti kalıcı durum: gösterildikten sonra arayüz siler (geçmişe yazmak görünüm modelinin işi)
    val ayrintilarEtiketi = stringResource(R.string.ice_ayrintilar)
    val ayarlarEtiketi = stringResource(R.string.izin_ayarlari_ac)
    val baglam = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(vm.message) {
        vm.message?.let { metin ->
            // EK2 E1: dosya reddinde teknik ayrıntı iletide değil, "Ayrıntılar" düğmesinin arkasında
            val ayrinti = vm.iletiAyrintisi
            vm.iletiAyrintisi = null
            // K-108 (B): izin bir daha sorulmayacaksa iletide uygulamanın ayar sayfasına giden düğme
            val ayarlar = vm.iletiAyarlar
            vm.iletiAyarlar = false
            if (ayarlar) {
                if (snackbar.showSnackbar(metin, actionLabel = ayarlarEtiketi, withDismissAction = true,
                        duration = androidx.compose.material3.SnackbarDuration.Long) == androidx.compose.material3.SnackbarResult.ActionPerformed)
                    runCatching { baglam.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", baglam.packageName, null)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            } else if (ayrinti == null) snackbar.showSnackbar(metin)
            else if (snackbar.showSnackbar(metin, actionLabel = ayrintilarEtiketi, withDismissAction = true,
                    duration = androidx.compose.material3.SnackbarDuration.Long) == androidx.compose.material3.SnackbarResult.ActionPerformed) vm.acikAyrinti = ayrinti
            vm.message = null
        }
    }
    GeriAlmaSnackbar(vm, snackbar) // EK3 X1: silmeden sonra 10 sn "Geri al"
    vm.acikAyrinti?.let { ayrinti ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { vm.acikAyrinti = null },
            title = { androidx.compose.material3.Text(stringResource(R.string.ice_ayrinti_baslik)) },
            text = { androidx.compose.material3.Text(ayrinti) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.acikAyrinti = null }) { androidx.compose.material3.Text(stringResource(R.string.tamam)) } },
        )
    }
    BackHandler(enabled = vm.screen != Screen.Library) { vm.back() }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(vm.share) {
        val req = vm.share ?: return@LaunchedEffect
        vm.share = null
        runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", req.file)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType(req.mime)
                .putExtra(android.content.Intent.EXTRA_STREAM, uri)
                .putExtra(android.content.Intent.EXTRA_TEXT, req.text)
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(android.content.Intent.createChooser(send, context.getString(R.string.paylas)))
        }.onFailure { vm.message = context.getString(R.string.paylasma_acilamadi) }
    }

    // V4: gelen sonuç dosyası hangi ekrandayken açılırsa açılsın özet gösterilir
    if (vm.sefOzetiAcik) SefOzetiPenceresi(vm)

    vm.yenilikler?.let { metin ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { vm.yenilikler = null },
            title = { androidx.compose.material3.Text(stringResource(R.string.yenilikler)) },
            text = {
                androidx.compose.foundation.layout.Column(Modifier.heightIn(max = 460.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    androidx.compose.material3.Text(metin, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.yenilikler = null }) { androidx.compose.material3.Text(stringResource(R.string.tamam)) } },
            containerColor = Palette.SurfaceHigh,
        )
    }

    CokmeSorusu(vm) // GOREV-6 D5: önceki açılışta çöktüyse bir kez sorar
    YarimKalanPenceresi(vm) // EK2 E4: süreç ölümünden kalan Söyle kaydı

    Surface(Modifier.fillMaxSize(), color = Palette.Ink) {
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = vm.screen,
                // Geniş ekranda (tablet, katlanabilir) içerik ortada en çok 840 dp; telefonda tam genişlik
                modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 840.dp).fillMaxHeight(),
                transitionSpec = {
                    fadeIn(tween(Hareket.EKRAN, easing = Hareket.Girer)) togetherWith fadeOut(tween(Hareket.KISA, easing = Hareket.Cikar))
                },
                label = "screen",
            ) { s ->
                when (s) {
                    Screen.Library -> LibraryScreen(vm)
                    Screen.Piece -> PieceScreen(vm)
                    Screen.Practice -> PracticeScreen(vm)
                    Screen.Result -> ResultScreen(vm)
                    Screen.Edit -> EditScreen(vm)
                    Screen.Form -> FormScreen(vm)
                    Screen.Ayarlar -> AyarlarScreen(vm)
                    Screen.Kontrol -> KontrolScreen(vm)
                    Screen.KontrolSonuc -> KontrolSonucScreen(vm)
                    Screen.CihazKontrolu -> CihazKontroluScreen(vm)
                }
            }
                }
                // v5 F3: alt gezinme yalnız "Çalış" (kitaplık) ve "Kontrol" ekranlarında
                AltGezinme(vm)
            }
            if (vm.busy) LinearProgressIndicator(Modifier.align(Alignment.TopCenter).padding(top = 0.dp))
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }
}
