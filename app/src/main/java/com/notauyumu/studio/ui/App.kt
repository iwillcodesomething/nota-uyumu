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

@Composable
fun App(vm: AppViewModel) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let {
            vm.iletiGecmisi.addLast(it); if (vm.iletiGecmisi.size > 15) vm.iletiGecmisi.removeFirst()
            snackbar.showSnackbar(it); vm.message = null
        }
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
            context.startActivity(android.content.Intent.createChooser(send, "Paylaş"))
        }.onFailure { vm.message = "Paylaşma ekranı açılamadı. Telefonda WhatsApp ya da başka bir paylaşım uygulaması olmalı." }
    }

    vm.yenilikler?.let { metin ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { vm.yenilikler = null },
            title = { androidx.compose.material3.Text("Yenilikler") },
            text = {
                androidx.compose.foundation.layout.Column(Modifier.heightIn(max = 460.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    androidx.compose.material3.Text(metin, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { vm.yenilikler = null }) { androidx.compose.material3.Text("Tamam") } },
            containerColor = Palette.SurfaceHigh,
        )
    }

    Surface(Modifier.fillMaxSize(), color = Palette.Ink) {
        Box(Modifier.fillMaxSize().systemBarsPadding()) {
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
                }
            }
            if (vm.busy) LinearProgressIndicator(Modifier.align(Alignment.TopCenter).padding(top = 0.dp))
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }
}
