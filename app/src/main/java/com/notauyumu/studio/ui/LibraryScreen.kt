package com.notauyumu.studio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.semantics.heading

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup

import androidx.compose.material3.HorizontalDivider

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import com.notauyumu.studio.data.Library
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R
import com.notauyumu.studio.data.PieceEntry

@Composable
fun LibraryScreen(vm: AppViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.import(uri)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.pendingAudio = uri
    }
    val context = LocalContext.current
    // Kamera uygulaması açıkken sistem bu etkinliği kapatabilir; çekilen fotoğrafın adresi geri dönüşte kaybolmasın
    var photoUri by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = photoUri
        if (ok && u != null) vm.importScanned(listOf(u))
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) vm.importScanned(uris)
    }
    fun takePhoto() {
        val dir = java.io.File(context.cacheDir, "photos").apply { mkdirs() }
        val f = java.io.File(dir, "sayfa-${System.currentTimeMillis()}.jpg")
        val u = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", f)
        photoUri = u
        camera.launch(u)
    }
    vm.pendingAudio?.let { uri -> RecordingKindDialog(onDismiss = { vm.pendingAudio = null }) { kind, voices -> vm.importRecording(uri, kind, voices) } }
    vm.importProgress?.let { (f, label) -> ImportProgressDialog(vm.importTitle, f, label, vm::cancelImport) }
    var showCredits by rememberSaveable { mutableStateOf(false) }
    if (showCredits) CreditsDialog(vm) { showCredits = false }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.kitaplik_alt_baslik),
                style = MaterialTheme.typography.bodyLarge, color = Palette.Muted,
            )
            Spacer(Modifier.height(20.dp))
            PrepareCard(onStart = { vm.prepareStep = 1; picker.launch(arrayOf("application/pdf", "image/*")) })
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { picker.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) {
                Icon(Icons.Outlined.FileOpen, null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.kitaplik_ac), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(10.dp))
            // Büyük yazıda iki düğme yan yana sığmaz (kelime bölünür): alt alta
            val buyukYazi = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f
            val fotoDugme: @Composable (Modifier) -> Unit = { m ->
                OutlinedButton(onClick = { takePhoto() }, modifier = m.heightIn(min = 56.dp), shape = MaterialTheme.shapes.small) {
                    Icon(Icons.Outlined.PhotoCamera, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.kitaplik_fotograf_cek))
                }
            }
            val galeriDugme: @Composable (Modifier) -> Unit = { m ->
                OutlinedButton(
                    onClick = { gallery.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = m.heightIn(min = 56.dp), shape = MaterialTheme.shapes.small,
                ) { Icon(Icons.Outlined.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.kitaplik_galeriden)) }
            }
            if (buyukYazi) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { fotoDugme(Modifier.fillMaxWidth()); galeriDugme(Modifier.fillMaxWidth()) }
            else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { fotoDugme(Modifier.weight(1f)); galeriDugme(Modifier.weight(1f)) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(Icons.Outlined.GraphicEq, null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.kitaplik_ses_kaydindan), style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(12.dp))
            SectionLabel(stringResource(R.string.kitaplik_eserlerin))
        }
        items(vm.entries, key = { it.id }) { e -> PieceCard(e) { vm.openPiece(e) } }
        item {
            Spacer(Modifier.height(8.dp))
            GruptanAcmaYardimi()
            Spacer(Modifier.height(8.dp))
            HelpCard()
            YardimBaglantisi(vm) // GOREV-6 D4: kurulum ve güncelleme rehberi
            Spacer(Modifier.height(12.dp))
            PrivacyNote()
            Text(
                stringResource(R.string.kitaplik_lisans_satiri),
                style = MaterialTheme.typography.labelMedium, color = Palette.Muted,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { showCredits = true }.padding(vertical = 14.dp),
            )
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    // Üst/alt boşluk bölüm başlığının kendi ritmi; yerleşim çağırandan gelir
    Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Text, modifier = modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
}

@Composable
private fun PieceCard(e: PieceEntry, onClick: () -> Unit) {
    // Kart yerine çizgiyle ayrılmış satır (web ile aynı liste dili)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(e.composer, e.lineNames.joinToString(", ").takeIf { it.isNotEmpty() && !e.isDemo })
                if (sub.isNotEmpty()) Text(sub.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.Muted)
        }
        HorizontalDivider(color = Palette.Line)
    }
}

/** "Gruptan gelen dosyayı nasıl açarım": WhatsApp'tan gelen Koro Paketi için adım adım (Android). */
@Composable
private fun GruptanAcmaYardimi() {
    var acik by remember { mutableStateOf(false) }
    // Ok yalnız çizimde döner (graphicsLayer); açıklama açılırken yukarıdan iner
    val okAcisi by animateFloatAsState(if (acik) 90f else 0f, tween(Hareket.KISA, easing = Hareket.Vurgulu), label = "okAcisi")
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = stringResource(if (acik) R.string.kapat else R.string.ac)) { acik = !acik },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.gruptan_baslik), style = MaterialTheme.typography.titleMedium, color = Palette.Accent, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.Accent, modifier = Modifier.graphicsLayer { rotationZ = okAcisi })
        }
        AnimatedVisibility(
            acik,
            enter = expandVertically(tween(Hareket.KISA, easing = Hareket.Girer)) + fadeIn(tween(Hareket.KISA)),
            exit = shrinkVertically(tween(Hareket.KISA, easing = Hareket.Cikar)) + fadeOut(tween(Hareket.KISA)),
            label = "gruptanAcma",
        ) { Text(
            stringResource(R.string.gruptan_adimlar),
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.padding(bottom = 8.dp),
        ) }
    }
}

@Composable
private fun HelpCard() {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface.copy(alpha = 0.6f)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lightbulb, null, tint = Palette.Accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.yardim_baslik), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.yardim_metni),
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
        )
    }
}

@Composable
private fun RecordingKindDialog(onDismiss: () -> Unit, onConfirm: (Library.RecordingKind, Int) -> Unit) {
    var tutti by remember { mutableStateOf(false) }
    var voices by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kayit_turu_baslik)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceRow(stringResource(R.string.kayit_turu_tek), stringResource(R.string.kayit_turu_tek_aciklama), !tutti) { tutti = false }
                ChoiceRow(stringResource(R.string.kayit_turu_tutti), stringResource(R.string.kayit_turu_tutti_aciklama), tutti) { tutti = true }
                }
                if (tutti) {
                    Text(stringResource(R.string.kayit_turu_kac_ses), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    val opts = listOf(0 to stringResource(R.string.kayit_turu_oto), 2 to "2", 3 to "3", 4 to "4", 5 to "5", 6 to "6")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        opts.forEachIndexed { i, (n, label) ->
                            SegmentedButton(
                                selected = voices == n, onClick = { voices = n },
                                shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = Palette.Accent.copy(alpha = 0.18f), activeContentColor = Palette.Accent, inactiveContainerColor = Palette.Surface),
                                icon = {},
                            ) { Text(label, maxLines = 1) }
                        }
                    }
                    Text(when (voices) { 0 -> stringResource(R.string.kayit_turu_oto_aciklama); 5 -> stringResource(R.string.kayit_turu_5_ses); 4 -> stringResource(R.string.kayit_turu_4_ses); else -> "" }, style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                }
                Text(stringResource(R.string.kayit_turu_telefonda), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(if (tutti) Library.RecordingKind.TUTTI else Library.RecordingKind.SINGLE, voices) }) { Text(stringResource(R.string.cozumle), color = Palette.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

@Composable
private fun ChoiceRow(title: String, body: String, selected: Boolean, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.small
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) Palette.Accent.copy(alpha = 0.12f) else Palette.Surface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) Palette.Accent else Palette.Line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
    }
}

@Composable
internal fun ImportProgressDialog(title: String, fraction: Float, label: String, onCancel: () -> Unit) {
    // Uzun okumalarda ekran kapanıp uygulama arka plana düşmesin
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.ilerleme_etiketi, label, (fraction * 100).toInt()), style = MaterialTheme.typography.bodyLarge)
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = Palette.Accent, trackColor = Palette.Line, drawStopIndicator = {})
                Text(stringResource(R.string.ilerleme_uzun_surer), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

@Composable
private fun CreditsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(context) {
        runCatching {
            context.getString(R.string.hakkinda_metni, vm.surum) +
                context.assets.open("basic-pitch/NOTICE.txt").bufferedReader().readText() +
                context.getString(R.string.hakkinda_onnx) +
                context.assets.open("basic-pitch/LICENSE.txt").bufferedReader().readText() +
                context.getString(R.string.hakkinda_diger) +
                context.assets.open("lisans/OFL-atkinson.txt").bufferedReader().readText()
        }.getOrDefault(context.getString(R.string.hakkinda_okunamadi))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.hakkinda)) },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) { Text(text, style = MaterialTheme.typography.bodyMedium) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.kapat)) } },
        dismissButton = {
            Row {
                TextButton(onClick = { onDismiss(); vm.yenilikleriAc() }) { Text(stringResource(R.string.yenilikler)) }
                TextButton(onClick = { onDismiss(); vm.sorunBildir() }) { Text(stringResource(R.string.sorun_bildir)) }
            }
        },
        containerColor = Palette.SurfaceHigh,
    )
}

/** Şef ya da hazırlayan kişi için: PDF → okuma → çalışma sesiyle hizalama → düzeltme → Koro Paketi. */
@Composable
private fun PrepareCard(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface)
            .border(1.dp, Palette.Accent.copy(alpha = 0.6f), MaterialTheme.shapes.medium).clickable(onClick = onStart).padding(16.dp),
    ) {
        Text(stringResource(R.string.eser_hazirla), style = MaterialTheme.typography.titleMedium, color = Palette.Accent)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.eser_hazirla_aciklama),
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
        )
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        stringResource(R.string.gizlilik_notu),
        style = MaterialTheme.typography.labelMedium, color = Palette.Muted,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
