package com.notauyumu.studio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.ui.platform.testTag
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
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.IconButton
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

const val KONTROL_ROZET = "kontrol-rozet"
const val GUNLUK_CALISMA = "gunluk-calisma"
const val SEF_OZETI_DUGMESI = "sef-ozeti-dugmesi"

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
    var gizlilikAcik by rememberSaveable { mutableStateOf(false) }
    if (gizlilikAcik) AlertDialog(
        onDismissRequest = { gizlilikAcik = false },
        title = { Text(stringResource(R.string.ayar_gizlilik)) },
        text = { Text(stringResource(R.string.gizlilik_notu), style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = { gizlilikAcik = false }) { Text(stringResource(R.string.kapat)) } },
        containerColor = Palette.SurfaceHigh,
    )
    // Görev 6 D3: yeni kurulumda önce parti sorulur (paketle açılışta bu soru eser ekranında gelir)
    if (vm.korist.partiSorulmadi) { IlkPartiSorusu(vm); return }
    val hazirlayan = vm.korist.hazirlayan
    val sirali = remember(vm.entries, vm.korist.surum) { vm.korist.sirala(vm.entries) }
    val yalnizOrnek = sirali.all { it.isDemo }
    val gunluk = remember(vm.entries) { vm.gunlukOneri() }
    // V4: şefe gelen sonuç dosyaları
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.sefSonuclariniYukle() }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Görev 6 D1: küçük başlık, en üstte eser listesi (son çalışılan en üstte), altta tek ana düğme
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = Palette.Text, modifier = Modifier.weight(1f).semantics { heading() })
                    IconButton(onClick = vm::ayarlariAc) { Icon(Icons.Outlined.Settings, stringResource(R.string.ayarlar), tint = Palette.Muted) }
                }
            }
            // K-106 (v7 P6): eserler arası tek çalışma önerisi (karar çekirdekte); geçmiş yoksa görünmez
            gunluk?.let { o ->
                sirali.firstOrNull { it.id == o.eserId }?.let { e -> item(key = "gunluk") { BugununCalismasi(o, e.title, e.fromRecording) { vm.gunlukOneriyiAc(o) } } }
            }
            if (vm.sefSonuclari.isNotEmpty()) item(key = "sef") {
                OutlinedButton(
                    onClick = { vm.sefOzetiAcik = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(SEF_OZETI_DUGMESI),
                    shape = MaterialTheme.shapes.small,
                ) { Text(stringResource(R.string.sef_ozeti_dugme, vm.sefSonuclari.size)) }
            }
            if (yalnizOrnek && !hazirlayan) {
                item { IlkAcilisRehberi() }
                item { SectionLabel(stringResource(R.string.ornek_eserle_dene)) }
            }
            val sonKontrol = vm.kontrol.sonKontroller()
            items(sirali, key = { it.id }) { e -> PieceCard(e, sonKontrol[e.id]?.let { KontrolMetni.rozet(context, it.sonuc, it.tarih) }) { vm.openPiece(e) } }
            // K-108 (B): üç adımlık tanıtım, eserlerin altında (listeyi aşağı itmez); "Anladım" ile bir kez kapanır
            if (vm.tanitimAcik && !hazirlayan) item(key = "tanitim") { TanitimKarti(vm::tanitimiKapat) }
            if (hazirlayan) item {
                // Hazırlayan modu: bugünkü bütün eser hazırlama araçları
                SectionLabel(stringResource(R.string.eser_hazirla))
                PrepareCard(onStart = { vm.prepareStep = 1; picker.launch(arrayOf("application/pdf", "image/*")) })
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
            }
            item {
                // Gizlilik: tek satır ve bağlantı
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gizlilik_kisa), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    TextButton(onClick = { gizlilikAcik = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.gizlilik_bag)) }
                }
            }
        }
        Button(
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
        ) {
            Icon(Icons.Outlined.FileOpen, null)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.gruptan_gelen_eseri_ac), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** K-106 (v7 P6): kitaplıkta "Bugünün çalışması": eser, döngü ve tempo tek düğmede; altında neden önerildiği. */
@Composable
fun BugununCalismasi(o: com.notauyumu.core.GunlukOneri, baslik: String, kayittan: Boolean, onAc: () -> Unit) {
    Column(Modifier.fillMaxWidth().testTag(GUNLUK_CALISMA)) {
        SectionLabel(stringResource(R.string.gunluk_calisma_baslik))
        Spacer(Modifier.height(6.dp))
        val y = o.yer
        val yer = when {
            y.ilk == y.son -> stringResource(if (kayittan) R.string.zor_yer_bolum else R.string.zor_yer_olcu, y.ilkEtiket)
            else -> stringResource(if (kayittan) R.string.zor_yer_bolumler else R.string.zor_yer_olculer, y.ilkEtiket, y.sonEtiket)
        }
        OutlinedButton(onClick = onAc, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.small) {
            Icon(Icons.Outlined.Repeat, null); Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.gunluk_calisma_dugme, baslik, yer, o.tempoYuzde), modifier = Modifier.weight(1f))
        }
        Text(
            stringResource(R.string.gunluk_calisma_not, kotlin.math.round(y.ortalama * 100).toInt()),
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Görev 6 D3, ilk adım: "Partin ne?" (yeni kurulum). Seçince kitaplık ilk açılış rehberiyle açılır. */
@Composable
private fun IlkPartiSorusu(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = Palette.Muted)
        Text(stringResource(R.string.parti_soru), style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.parti_aciklama), style = MaterialTheme.typography.bodyLarge, color = Palette.Muted)
        Spacer(Modifier.height(4.dp))
        PartiIzgarasi(null) { vm.partiSecildi(it) }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    // Üst/alt boşluk bölüm başlığının kendi ritmi; yerleşim çağırandan gelir
    Text(text, style = MaterialTheme.typography.titleLarge, color = Palette.Text, modifier = modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() })
}

@Composable
private fun PieceCard(e: PieceEntry, sonKontrol: String? = null, onClick: () -> Unit) {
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
                // v5 F5: son kontrol rozeti (puan yoksa yalnız tarih; gri renk, kırmızı değil: R-3)
                if (sonKontrol != null) Text(sonKontrol, style = MaterialTheme.typography.bodyMedium, color = Palette.Accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag(KONTROL_ROZET))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.Muted)
        }
        HorizontalDivider(color = Palette.Line)
    }
}

/** "Gruptan gelen dosyayı nasıl açarım": WhatsApp'tan gelen Koro Paketi için adım adım (Android). */
@Composable
internal fun GruptanAcmaYardimi() {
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
internal fun HelpCard() {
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
internal fun PrivacyNote() {
    Text(
        stringResource(R.string.gizlilik_notu),
        style = MaterialTheme.typography.labelMedium, color = Palette.Muted,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
