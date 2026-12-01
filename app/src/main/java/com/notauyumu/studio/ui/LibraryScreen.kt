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
            Text("Nota Uyumu", style = MaterialTheme.typography.displaySmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(6.dp))
            Text(
                "Partini dinle, söyle, nerede kaydığını gör.",
                style = MaterialTheme.typography.bodyLarge, color = Palette.Muted,
            )
            Spacer(Modifier.height(20.dp))
            PrepareCard(onStart = { vm.prepareStep = 1; picker.launch(arrayOf("application/pdf", "image/*")) })
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { picker.launch(arrayOf("*/*")) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) {
                Icon(Icons.Outlined.FileOpen, null)
                Spacer(Modifier.width(10.dp))
                Text("Koro Paketi, PDF ya da MusicXML aç", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { takePhoto() }, modifier = Modifier.weight(1f).height(56.dp), shape = MaterialTheme.shapes.small) {
                    Icon(Icons.Outlined.PhotoCamera, null); Spacer(Modifier.width(8.dp)); Text("Fotoğraf çek")
                }
                OutlinedButton(
                    onClick = { gallery.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).height(56.dp), shape = MaterialTheme.shapes.small,
                ) { Icon(Icons.Outlined.PhotoLibrary, null); Spacer(Modifier.width(8.dp)); Text("Galeriden") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(Icons.Outlined.GraphicEq, null)
                Spacer(Modifier.width(10.dp))
                Text("Ses kaydından parti çıkar", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(12.dp))
            SectionLabel("Eserlerin")
        }
        items(vm.entries, key = { it.id }) { e -> PieceCard(e) { vm.openPiece(e) } }
        item {
            Spacer(Modifier.height(8.dp))
            GruptanAcmaYardimi()
            Spacer(Modifier.height(8.dp))
            HelpCard()
            Spacer(Modifier.height(12.dp))
            PrivacyNote()
            Text(
                "Açık kaynak (GNU AGPL-3.0). Nota okuma homr, ses çözümleme Basic Pitch. Lisanslar ve kaynak kodu",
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
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = if (acik) "Kapat" else "Aç") { acik = !acik },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Gruptan gelen dosyayı nasıl açarım?", style = MaterialTheme.typography.titleMedium, color = Palette.Accent, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.Accent, modifier = Modifier.graphicsLayer { rotationZ = okAcisi })
        }
        AnimatedVisibility(
            acik,
            enter = expandVertically(tween(Hareket.KISA, easing = Hareket.Girer)) + fadeIn(tween(Hareket.KISA)),
            exit = shrinkVertically(tween(Hareket.KISA, easing = Hareket.Cikar)) + fadeOut(tween(Hareket.KISA)),
            label = "gruptanAcma",
        ) { Text(
            "1. WhatsApp'ta adı .notauyumu (eski paketlerde .nuk) ile biten dosyaya dokun. İnmemişse önce indirme okuna dokun.\n" +
                "2. \"Birlikte aç\" listesinden Nota Uyumu'nu seç. Listede yoksa \"Diğer uygulamalar\"a bak.\n" +
                "3. Uygulama açılır, eser(ler) kitaplığa eklenir. Aynı paketi yeniden açarsan eser güncellenir, en iyi sonuçların kalır.\n\n" +
                "Olmazsa: dosyanın yanındaki üç noktadan \"Kaydet\" de, sonra burada \"Koro Paketi, PDF ya da MusicXML aç\"a dokun ve İndirilenler'den dosyayı seç.",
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
            Text("Hangi notalar okunur", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "• PDF nota (yayınevi ya da MuseScore çıktısı) ve MusicXML dosyaları.\n" +
                "• Notanın fotoğrafı: sayfayı düz bir yere koyun, gölge düşürmeden ve tamamı görünecek şekilde yukarıdan çekin.\n" +
                "• Okuma tamamen telefonda yapılır. Elle yazılmış notalar ve çok kıvrık sayfalar hatalı okunabilir; şarkı sözleri okunmaz.",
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
        title = { Text("Kayıtta ne var?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceRow("Tek parti", "Yalnız bir ses (ör. şefin gönderdiği alto kaydı). En doğru sonuç.", !tutti) { tutti = false }
                ChoiceRow("Tutti", "Bütün koro birlikte. Sesler perdelerine ve sürekliliklerine göre ayrılır; notası varsa eserin sayfasından “Kayıt bağla” çok daha doğru sonuç verir.", tutti) { tutti = true }
                }
                if (tutti) {
                    Text("Kaç ses var?", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    val opts = listOf(0 to "Oto", 2 to "2", 3 to "3", 4 to "4", 5 to "5", 6 to "6")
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
                    Text(if (voices == 0) "Ses sayısı kayıttan tahmin edilir." else if (voices == 5) "5 ses: Soprano, Mezzosoprano, Alto, Tenor, Bas" else if (voices == 4) "4 ses: Soprano, Alto, Tenor, Bas" else "", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                }
                Text("Çözümleme tamamen telefonda yapılır; internet gerekmez.", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(if (tutti) Library.RecordingKind.TUTTI else Library.RecordingKind.SINGLE, voices) }) { Text("Çözümle", color = Palette.Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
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
    androidx.compose.runtime.DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("$label…  %${(fraction * 100).toInt()}", style = MaterialTheme.typography.bodyLarge)
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = Palette.Accent, trackColor = Palette.Line, drawStopIndicator = {})
                Text("Uzun kayıtta ve çok sayfalı notada birkaç dakika sürebilir. İnternet gerekmez.", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text("Vazgeç") } },
        containerColor = Palette.SurfaceHigh,
    )
}

@Composable
private fun CreditsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val text = remember(context) {
        runCatching {
            "Sürüm ${vm.surum}\n\nNota Uyumu GNU AGPL-3.0 ile lisanslıdır. Kaynak kodu: https://github.com/iwillcodesomething/nota-uyumu\n\n" +
                "Nota okuma: homr — AGPL-3.0, https://github.com/liebharc/homr (model ağırlıkları DeepScoresV2, OpenScore Lieder, GrandStaff ve PDMX verileriyle eğitilmiştir)\n\n" +
                "Basic Pitch — Spotify AB (Apache License 2.0)\nhttps://github.com/spotify/basic-pitch\n\n" +
                context.assets.open("basic-pitch/NOTICE.txt").bufferedReader().readText() +
                "\n\nONNX Runtime — Microsoft (MIT License)\n\n" +
                context.assets.open("basic-pitch/LICENSE.txt").bufferedReader().readText()
        }.getOrDefault("Lisans metni okunamadı.")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hakkında") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) { Text(text, style = MaterialTheme.typography.bodyMedium) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Kapat") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onDismiss(); vm.yenilikleriAc() }) { Text("Yenilikler") }
                TextButton(onClick = { onDismiss(); vm.sorunBildir() }) { Text("Sorun bildir") }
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
        Text("Eser hazırla", style = MaterialTheme.typography.titleMedium, color = Palette.Accent)
        Spacer(Modifier.height(4.dp))
        Text(
            "Şef ya da hazırlayan kişi için. 1) PDF ya da fotoğraf seç  2) çalışma sesini seç  3) notaları kontrol et  4) Koro Paketi olarak gruba gönder. Koristler hazır hâlini açar.",
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
        )
    }
}

@Composable
private fun PrivacyNote() {
    Text(
        "Kaydın telefonundan çıkmaz. Söylediğin yalnız bu telefonda değerlendirilir. Dışarıya yalnız senin paylaştığın sonuç kartı ve paketler gider.",
        style = MaterialTheme.typography.labelMedium, color = Palette.Muted,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
