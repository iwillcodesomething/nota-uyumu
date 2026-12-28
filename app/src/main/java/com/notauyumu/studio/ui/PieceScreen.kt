package com.notauyumu.studio.ui

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.semantics.contentDescription

import androidx.compose.ui.semantics.semantics

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.heightIn

import androidx.compose.material3.HorizontalDivider

import androidx.compose.ui.semantics.Role

import androidx.compose.foundation.selection.selectableGroup

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import com.notauyumu.studio.data.PieceEntry
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R
import androidx.core.content.ContextCompat
import com.notauyumu.core.VoiceLine
import kotlin.math.roundToInt

@Composable
fun PieceScreen(vm: AppViewModel) {
    val piece = vm.piece ?: return
    val score = piece.score
    val p = vm.prefs
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var ilkNotaAcik by remember { mutableStateOf(false) }
    // V9: zor aralıklar penceresi; izin istenirken hangi pencerenin açılacağı
    var zorAralikAcik by remember { mutableStateOf(false) }
    var izinSonrasiAralik by remember { mutableStateOf(false) }
    val referencePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importAligned(uri) }
    val partiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.partiKaydiEkle(uri) }
    val partiVar = remember(piece.entry.id, vm.partiKayitSurumu) { vm.partiKaydiVar() }
    // Görev 6 D1: korist modunda eser hazırlama araçları (düzeltme, paketleme, kayıt eşleme, parti kaydı, tempo) görünmez
    val hazirlayan = vm.korist.hazirlayan
    vm.partiSorusu?.let { PartiSorusuDialog(vm, it) }
    vm.importProgress?.let { (f, label) -> ImportProgressDialog(vm.importTitle, f, label, vm::cancelImport) }
    vm.kayitTaslagi?.let { KayitOzetiDialog(vm, it) }
    vm.partiKaydiSorusu?.let { PartiKaydiSorusuDialog(vm, it) }
    vm.altPartiKaydiSorusu?.let { AltPartiKaydiSorusuDialog(vm, it) } // EK3 X3
    vm.altKayitOnerisi?.let { AltKayitOnayDialog(vm, it) } // EK3 X3 (c)
    vm.altPartiSecimi?.let { AltPartiSecimDialog(vm, it) } // EK3 X3: korist bir kez alt parti seçer

    // EK2 E4: mikrofonla birlikte bildirim izni de istenir (Android 13+); "Kayıt yapılıyor" bildirimi ve "Kaydı durdur" görünsün
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { sonuc ->
        // GOREV-6 D5, K-108: red iletisi (gerekirse "Ayarları aç"), bildirim reddinde not
        if (izinSonucu(vm, context, sonuc)) vm.startSession(Mode.SING)
    }
    val micPermissionLatency = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.gecikmeOlc() else vm.message = context.getString(R.string.mikrofon_izni_olcum)
    }
    fun measureLatency() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.gecikmeOlc()
        else micPermissionLatency.launch(Manifest.permission.RECORD_AUDIO)
    }
    // V2: "İlk notanı bul" yalnız mikrofon ister (bildirim gerekmez: kayıt pencere açıkken sürer)
    val ilkNotaIzni = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { if (izinSonrasiAralik) zorAralikAcik = true else ilkNotaAcik = true } else vm.message = context.getString(R.string.ilk_nota_izin)
    }
    fun ilkNotayiBul(aralik: Boolean = false) {
        izinSonrasiAralik = aralik
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { if (aralik) zorAralikAcik = true else ilkNotaAcik = true }
        else ilkNotaIzni.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun sing() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startSession(Mode.SING)
        else micPermission.launch(if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(Manifest.permission.RECORD_AUDIO))
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Spacer(Modifier.weight(1f))
            if (hazirlayan && !piece.entry.isDemo) IconButton(onClick = { vm.openEditor() }) { Icon(Icons.Outlined.Edit, stringResource(R.string.notayi_duzelt), tint = Palette.Muted) }
            if (hazirlayan) IconButton(onClick = { showShare = true }) { Icon(Icons.Outlined.Share, stringResource(R.string.paylas), tint = Palette.Muted) }
            if (!piece.entry.isDemo) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.eseri_sil), tint = Palette.Muted) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            vm.prepareStep?.let { step -> PrepareBanner(step, piece.entry.isDemo, onAudio = { referencePicker.launch(arrayOf("audio/*")) }, onSkipAudio = { vm.prepareStep = 3; vm.openEditor() }, onEdit = { vm.openEditor() }, onShare = { showShare = true }, onClose = { vm.prepareStep = null }) }
            Text(score.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            val minutes = score.durationSec.roundToInt().let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }
            val rec = score.fromRecording
            val aligned = rec && score.composer?.startsWith(com.notauyumu.studio.data.Library.ALIGNED_LABEL) == true
            Text(
                (if (aligned) listOfNotNull(score.composer, minutes)
                else if (rec) listOfNotNull(score.composer, pluralStringResource(R.plurals.bolum_sayisi, score.measures.size, score.measures.size), minutes)
                else listOfNotNull(score.composer, pluralStringResource(R.plurals.olcu_sayisi, piece.yazili.measures.size, piece.yazili.measures.size), stringResource(R.string.vurus_dk, score.tempoBpm.roundToInt()), minutes)).joinToString(", "),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )

            if (score.composer == com.notauyumu.core.omr.OmrScoreBuilder.SOURCE_LABEL) Text(
                stringResource(R.string.omr_notu),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )
            // Görev 4 B: parti kaydı eklenmiş eserde tempo kayıttan gelir; elle değiştirilemez
            if (hazirlayan && score.composer == com.notauyumu.core.omr.OmrScoreBuilder.SOURCE_LABEL && !partiVar) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text(stringResource(R.string.notadaki_tempo), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    val bpm = score.tempoBpm.roundToInt()
                    val azalt = stringResource(R.string.tempo_azalt)
                    val artir = stringResource(R.string.tempo_artir)
                    TextButton(onClick = { vm.setBaseTempo(bpm - 5) }, modifier = Modifier.semantics { contentDescription = azalt }) { Text("−5", color = Palette.Accent) }
                    Text("$bpm", style = MaterialTheme.typography.titleLarge, color = Palette.Accent)
                    TextButton(onClick = { vm.setBaseTempo(bpm + 5) }, modifier = Modifier.semantics { contentDescription = artir }) { Text("+5", color = Palette.Accent) }
                }
                TapTempoButton { vm.setBaseTempo(it) }
            }
            if (!hazirlayan) {
                // Korist: referans kaydı kartı yok; kayıt varsa yalnız hangi tempoda çalındığı
                if (rec || partiVar) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Icon(Icons.Outlined.Headphones, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.kayittaki_tempo_yuzde, p.tempoPercent), style = MaterialTheme.typography.bodyLarge)
                }
            } else if (aligned) Text(
                stringResource(R.string.eslesmis_notu),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            ) else if (rec) Text(
                stringResource(R.string.kayittan_notu),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )
            if (hazirlayan && !rec) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = stringResource(R.string.kayit_sec)) { referencePicker.launch(arrayOf("audio/*")) }.padding(vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Headphones, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.kayitla_eslestir), style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                    Text(
                        stringResource(R.string.kayitla_eslestir_aciklama),
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                    )
                }
            }
            // Görev 3 A.3: tekrar ve dönüş işaretleri (form); kayda göre zamanlanmış eserde ölçüler zaten kayıttaki sırada
            if (!rec) {
                val formMetni = (piece.yazili.form ?: com.notauyumu.core.Form()).metin(piece.yazili.measures.map { it.label }, formMetinleri())
                val satir = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = (if (piece.entry.isDemo || !hazirlayan) satir else satir.clickable(onClickLabel = stringResource(R.string.formu_duzelt)) { vm.formuAc() })
                        .heightIn(min = 48.dp).padding(vertical = 8.dp),
                ) {
                    Icon(Icons.Outlined.Repeat, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.form_satiri), style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                        Text(formMetni, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    }
                    if (hazirlayan && !piece.entry.isDemo) Text(stringResource(R.string.formu_duzelt), style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                }
            }
            if (hazirlayan && !piece.entry.isDemo) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = stringResource(R.string.parti_kaydi_sec)) { partiPicker.launch(arrayOf("audio/*")) }.padding(vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Mic, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.parti_kaydi_ekle), style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                    Text(
                        stringResource(if (partiVar) R.string.parti_kaydi_var else R.string.parti_kaydi_aciklama),
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                    )
                }
            }
            if (hazirlayan && partiVar) PartiKaydiSilmeDugmeleri(vm) // EK3 X1: her kaydın kendi düğmesi, toplu silme ayrı
            if (hazirlayan) AltPartiBolumu(vm) // EK3 X3: tenoru (ya da S, A, B) ikiye bölme
            SectionLabel(stringResource(R.string.bolum_partin))
            // Görev 6 D2: parti kartları yerine kompakt seçici; seçili partinin aralığı ve en iyi sonucu tek satırda
            KompaktPartiSecici(score.voices, vm.lineId) { vm.selectLine(it) }
            score.voices.firstOrNull { it.id == vm.lineId }?.let { line ->
                val best = vm.best(line.id)
                Text(
                    pluralStringResource(R.plurals.parti_ozeti, line.notes.size, line.rangeLabel, line.notes.size) +
                        (best?.let { ", " + stringResource(R.string.en_iyi) + " " + stringResource(R.string.yuzde, (it * 100).roundToInt()) } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                )
            }
            if (score.hasAccompaniment) Text(
                stringResource(R.string.piyano_esligi_notu),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )

            SectionLabel(stringResource(R.string.bolum_calisma))
            SettingCard(Modifier.fillMaxWidth()) {
                val bpm = (score.tempoBpm * p.tempoPercent / 100).roundToInt()
                // Görev 4 B: hangi tempo ve hızda çalındığı açıkça ("Kayıttaki tempo, %100")
                LabeledValue(stringResource(R.string.tempo), if (rec || partiVar) stringResource(R.string.kayittaki_tempo_yuzde, p.tempoPercent) else stringResource(R.string.tempo_yuzde_vurus, p.tempoPercent, bpm))
                if (partiVar && !rec && p.tempoPercent != 100) Text(stringResource(R.string.kayit_yavaslar, p.tempoPercent), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                if (rec) Text(stringResource(R.string.kayit_zamanlamasi_notu), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                Slider(
                    value = p.tempoPercent.toFloat(), onValueChange = { vm.updatePrefs(p.copy(tempoPercent = (it / 5).roundToInt() * 5)) },
                    valueRange = 40f..130f, steps = 17, colors = sliderColors(),
                )
                if (score.measures.size > 1) {
                    val r = vm.range
                    val first = score.measures[r.first - 1].label
                    val last = score.measures[r.last - 1].label
                    LabeledValue(stringResource(if (rec && !aligned) R.string.bolumler else R.string.olculer), if (r.first == 1 && r.last == score.measures.size) stringResource(R.string.aralik_tumu, first, last) else stringResource(R.string.aralik, first, last))
                    RangeSlider(
                        value = r.first.toFloat()..r.last.toFloat(),
                        onValueChange = { vm.selectRange(it.start.roundToInt()..it.endInclusive.roundToInt()) },
                        valueRange = 1f..score.measures.size.toFloat(),
                        steps = (score.measures.size - 2).coerceAtLeast(0),
                        colors = SliderDefaults.colors(thumbColor = Palette.Accent, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.Line, activeTickColor = Palette.OnAccent.copy(alpha = 0.4f), inactiveTickColor = Palette.Line),
                    )
                }
                LabeledValue(stringResource(R.string.degerlendirme), stringResource(R.string.tolerans_payi, p.toleranceCents))
                val options = listOf(25 to stringResource(R.string.tolerans_normal), 40 to stringResource(R.string.tolerans_rahat))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { i, (c, label) ->
                        SegmentedButton(
                            selected = p.toleranceCents == c,
                            onClick = { vm.updatePrefs(p.copy(toleranceCents = c)) },
                            shape = SegmentedButtonDefaults.itemShape(i, options.size),
                            colors = SegmentedButtonDefaults.colors(activeContainerColor = Palette.Accent.copy(alpha = 0.18f), activeContentColor = Palette.Accent, inactiveContainerColor = Palette.Surface),
                        ) { Text(label, maxLines = 1) }
                    }
                }
            }

            SectionLabel(stringResource(R.string.bolum_ses))
            SettingCard(Modifier.fillMaxWidth()) {
                LabeledValue(stringResource(R.string.kendi_partin), gainLabel(p.ownGain))
                Slider(p.ownGain, { vm.updatePrefs(p.copy(ownGain = it)) }, colors = sliderColors())
                LabeledValue(stringResource(R.string.diger_partiler), gainLabel(p.othersGain))
                Slider(p.othersGain, { vm.updatePrefs(p.copy(othersGain = it)) }, colors = sliderColors())
                if (score.hasAccompaniment) {
                    LabeledValue(stringResource(R.string.piyano_esligi), gainLabel(p.accompanimentGain))
                    Slider(p.accompanimentGain, { vm.updatePrefs(p.copy(accompanimentGain = it)) }, colors = sliderColors())
                }
                if (rec) {
                    LabeledValue(stringResource(R.string.calisma_sesi), gainLabel(p.backingGain))
                    Slider(p.backingGain, { vm.updatePrefs(p.copy(backingGain = it)) }, colors = sliderColors())
                    if (p.tempoPercent != 100) Text(stringResource(R.string.kayit_yavaslar, p.tempoPercent), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                } else SwitchRow(stringResource(R.string.metronom), p.metronome) { vm.updatePrefs(p.copy(metronome = it)) }
                SwitchRow(stringResource(R.string.oktav_affet), p.forgiveOctave) { vm.updatePrefs(p.copy(forgiveOctave = it)) }
                TextButton(onClick = { showAdvanced = !showAdvanced }) { Text(stringResource(if (showAdvanced) R.string.gelismis_gizle else R.string.gelismis), color = Palette.Muted) }
                AnimatedVisibility(
                    showAdvanced,
                    enter = expandVertically(tween(Hareket.KISA, easing = Hareket.Girer)) + fadeIn(tween(Hareket.KISA)),
                    exit = shrinkVertically(tween(Hareket.KISA, easing = Hareket.Cikar)) + fadeOut(tween(Hareket.KISA)),
                    label = "gelismis",
                ) { Column {
                    LabeledValue(stringResource(R.string.gecikme_telafisi), stringResource(R.string.milisaniye, p.latencyMs))
                    Slider(p.latencyMs.toFloat(), { vm.updatePrefs(p.copy(latencyMs = (it / 10).roundToInt() * 10)) }, valueRange = 0f..400f, colors = sliderColors())
                    Text(
                        stringResource(R.string.gecikme_aciklama),
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                    )
                    OutlinedButton(onClick = { measureLatency() }, enabled = !vm.gecikmeOlculuyor) {
                        Text(stringResource(if (vm.gecikmeOlculuyor) R.string.dinliyor else R.string.gecikmeyi_olc))
                    }
                    // K-082 D: deneysel canlı gösterge (varsayılan kapalı); son oturumun gecikme ve işlem yükü ölçümü
                    SwitchRow(stringResource(R.string.yeni_canli_gosterge), p.yeniCanliGosterge) { vm.updatePrefs(p.copy(yeniCanliGosterge = it)) }
                    Text(stringResource(R.string.yeni_canli_gosterge_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    vm.canliOlcumMetni?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
                    // K-131: kulaklık mikrofonu (varsayılan açık)
                    SwitchRow(stringResource(R.string.kulaklik_mikrofonu), p.kulaklikMikrofonu) { vm.updatePrefs(p.copy(kulaklikMikrofonu = it)) }
                    Text(stringResource(R.string.kulaklik_mikrofonu_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                } }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(Icons.Outlined.Headphones, null, tint = Palette.Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.kulaklik_ipucu), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            }
            Spacer(Modifier.height(8.dp))
        }
        // Görev 6 D6: Dinle'ye hazırlık bitmeden basıldıysa kısa bilgi; oturum hazır olunca kendiliğinden başlar
        if (vm.hazirlaniyor) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Palette.Muted)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.hazirlaniyor), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        // v5 F5: "Bu bölümü çalış" ile gelindiyse bölüm başlığı ve "yeniden kontrol et"
        vm.kontrol.calisilan?.takeIf { it.eser.id == piece.entry.id && it.bolum != null }?.let { c ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.kontrol_bolum_banner, c.partiAdi, KontrolMetni.olcuAraligi(context, c.bolum!!)), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                Row {
                    TextButton(onClick = vm.kontrol::calisilaniYenidenKontrol, modifier = Modifier.heightIn(min = 48.dp).testTag(ESER_BOLUM_YENIDEN)) { Text(stringResource(R.string.kontrol_bolum_yeniden)) }
                    TextButton(onClick = vm.kontrol::calisilaniKapat, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kapat), color = Palette.Muted) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { vm.startSession(Mode.LISTEN) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp), shape = MaterialTheme.shapes.small) {
                Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.dinle))
            }
            Button(
                onClick = { sing() }, modifier = Modifier.weight(1.4f).heightIn(min = 56.dp), shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) { Icon(Icons.Outlined.Mic, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.soyle), style = MaterialTheme.typography.labelLarge) }
        }
        // v5 F5: eser sayfasından Kontrol (eser ve parti seçili gelir; kayıt seçimi ve kayıt kullanıcının elinde, R-4)
        val partiHatti = score.lines.firstOrNull { it.id == vm.lineId }
        if (partiHatti != null) TextButton(
            onClick = { vm.kontrol.hedefeGit(piece.entry, partiHatti.id, partiHatti.name, vm.kontrol.calisilan?.takeIf { it.eser.id == piece.entry.id }?.bolum) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag(ESER_KONTROL),
        ) { Text(stringResource(R.string.kontrol_eser_kontrol)) }
        // V2: partinin (seçili ölçü aralığındaki) ilk notasını çal, sonra dinle
        val ilkNota = partiHatti?.let { com.notauyumu.core.IlkNotaBulucu.hedefNota(it, vm.range.first) }
        if (ilkNota != null) {
            TextButton(
                onClick = { ilkNotayiBul() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag(ILK_NOTA_DUGMESI),
            ) { Text(stringResource(R.string.ilk_nota_dugmesi)) }
            if (ilkNotaAcik) IlkNotaPenceresi(ilkNota.midi, p.toleranceCents.toDouble(), p.forgiveOctave, onKapat = { ilkNotaAcik = false })
        }
        // V9: partinin zor aralıkları (büyük sıçramalar)
        // V12: sıra koristin geçmişine göre; pencere açıkken değişmez (açılışta yeniden hesaplanır)
        val araliklar = remember(partiHatti, zorAralikAcik) { partiHatti?.let { vm.zorAraliklar(it) }.orEmpty() }
        if (araliklar.isNotEmpty()) {
            TextButton(
                onClick = { ilkNotayiBul(aralik = true) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag(ZOR_ARALIK_DUGMESI),
            ) { Text(stringResource(R.string.zor_aralik_dugmesi, araliklar.size)) }
            if (zorAralikAcik && partiHatti != null) ZorAralikPenceresi(araliklar, p.toleranceCents.toDouble(), p.forgiveOctave, onKapat = { zorAralikAcik = false },
                onSonuc = { a, b -> vm.aralikSonucu(partiHatti, a, b) })
        }
        // V11: seçili aralığın ilk akorlu ölçüsünde kendi notanı akorun içinde duy (mikrofon gerekmez)
        val akorOlcusu = remember(score, partiHatti, vm.range.first) { partiHatti?.let { com.notauyumu.core.AkordaNota.ilkAkorOlcusu(score, it.id, vm.range.first) } }
        if (partiHatti != null && akorOlcusu != null) {
            val etiket = score.measures.getOrNull(akorOlcusu - 1)?.label ?: akorOlcusu.toString()
            TextButton(
                onClick = { vm.akordaNotaDinle(score, partiHatti.id, akorOlcusu) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp).testTag(AKORDA_NOTA_DUGMESI),
            ) { Text(if (vm.akorCaliyor) stringResource(R.string.akorda_nota_durdur) else stringResource(R.string.akorda_nota_dugmesi, etiket)) }
        }
        DisposableEffect(Unit) { onDispose { vm.akorDurdur() } }
    }

    vm.soyleSorusu?.let { SoyleSorusuDialog(vm, it) }

    if (showShare) ShareDialog(vm, piece.entry, onDismiss = { showShare = false })

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.silme_baslik)) },
        text = { Text(stringResource(R.string.silme_metni, score.title)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deletePiece(piece.entry) }) { Text(stringResource(R.string.sil), color = Palette.Miss) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.vazgec)) } },
    )
}

/**
 * K-024: kulaklık takılı değilken (ya da anlaşılamadığında) Söyle iki yol sunar: kulaklık tak (algılanınca başlar)
 * ya da eşliksiz söyle (başlangıç notası, sonra sessizlik ve görsel vuruş).
 */
@Composable
private fun SoyleSorusuDialog(vm: AppViewModel, soru: SoyleSorusu) {
    AlertDialog(
        onDismissRequest = vm::soyleSorusunuKapat,
        title = { Text(stringResource(if (soru.belirsiz) R.string.soyle_soru_baslik_belirsiz else R.string.soyle_soru_baslik)) },
        text = {
            Column {
                Text(stringResource(if (soru.bekliyor) R.string.kulaklik_bekleniyor else R.string.soyle_soru_metni), style = MaterialTheme.typography.bodyLarge)
                if (!soru.bekliyor) {
                    Spacer(Modifier.height(8.dp))
                    SwitchRow(stringResource(R.string.esliksiz_akor), vm.esliksizAkor) { vm.esliksizAkorAyarla(it) }
                }
            }
        },
        confirmButton = {
            if (soru.bekliyor) Button(
                onClick = { vm.soyleSecildi(SoyleYolu.KULAKLIK) }, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) { Text(stringResource(R.string.basla)) }
            else Button(
                onClick = { vm.soyleSecildi(SoyleYolu.ESLIKSIZ) }, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) { Text(stringResource(R.string.esliksiz_soyle)) }
        },
        dismissButton = {
            if (soru.bekliyor) TextButton(onClick = vm::soyleSorusunuKapat, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) }
            else OutlinedButton(onClick = vm::kulaklikTak, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kulaklik_tak)) }
        },
    )
}

/**
 * Kayıt özeti (Ek görev 3 §1.5): uygulama kaydın hangi partiler olduğunu, notanın hangi bölümünü kapsadığını ve
 * ton farkını kendisi bulur; yanlışsa kullanıcı partileri ve ton farkını düzeltip yeniden eşletir.
 */
/**
 * EK2 E2 §4–5: parti kaydı tek parti olarak kesinleşmedi. Uygulama reddetmez, sorar: "Bu kayıt büyük ölçüde Bas (%97).
 * Diğer partilerin izleri çok zayıf. Bas referansı olarak kullanılsın mı?" [Evet] [Hayır, çok partili]. Hazırlayan her
 * zaman elle bir parti seçebilir ("Bu kayıt yalnız: Bas"); elle seçim kalite uyarısıyla kabul edilir, engellenmez.
 */
@Composable
private fun PartiKaydiSorusuDialog(vm: AppViewModel, s: com.notauyumu.studio.data.Library.PartiKaydiSorusu) {
    AlertDialog(
        onDismissRequest = vm::partiKaydiSorusuKapat,
        title = { Text(stringResource(R.string.parti_sorusu_baslik)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val soru = when {
                    s.partiAdi == null -> stringResource(R.string.parti_sorusu_cok)
                    s.kanitZayif || s.yuzde == null -> stringResource(R.string.kayit_tek_parti_sorusu_zayif, s.partiAdi)
                    else -> stringResource(R.string.kayit_tek_parti_sorusu, s.partiAdi, s.yuzde)
                }
                Text(soru, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (s.diger.isNotEmpty()) Text(stringResource(R.string.parti_sorusu_diger, s.diger.joinToString()), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                Text(stringResource(R.string.parti_sorusu_elle), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                s.adaylar.filter { it.first != s.parti }.forEach { (id, ad) ->
                    OutlinedButton(onClick = { vm.partiKaydiSorusuSec(id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.bu_kayit_yalniz, ad))
                    }
                }
            }
        },
        confirmButton = {
            if (s.parti != null) Button(
                onClick = vm::partiKaydiSorusuEvet, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) { Text(stringResource(R.string.evet)) }
        },
        dismissButton = {
            TextButton(onClick = vm::partiKaydiSorusuCokPartili, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.hayir_cok_partili)) }
        },
    )
}

@Composable
private fun KayitOzetiDialog(vm: AppViewModel, t: com.notauyumu.studio.data.Library.KayitTaslagi) {
    // EK2 E2: varsayılan seçim, harmonik farkındalıklı varlık kararıyla kayıtta var sayılan partiler (eskiden uyum ≥ %50:
    // yalnız bas söyleyen kayıtta bas harmoniklerinden tenor da seçili geliyordu)
    val varsayilan = remember(t) { t.ozet.duyulan.toSet() }
    val secili = remember(t) { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(varsayilan) } }
    var yarim by remember(t) { mutableStateOf(t.ozet.yarimSes) }
    val degisti = secili.toSet() != varsayilan || yarim != t.ozet.yarimSes
    AlertDialog(
        onDismissRequest = vm::kayitVazgec,
        title = { Text(stringResource(if (t.duzeltildi) R.string.duzeltilmis_eslesme else R.string.bu_kayit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val ozetEtiketi = stringResource(R.string.kayit_ozeti, t.metin)
                Text(t.metin + ".", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { contentDescription = ozetEtiketi })
                // EK2 E2 §4: tek parti kesinleşmediyse sor (reddetme); seçim aşağıda düzeltilebilir
                if (t.ozet.sorulacak && !t.duzeltildi) {
                    val ad = t.score.lines.firstOrNull { it.id == t.ozet.partiler.single() }?.name ?: ""
                    val y = t.ozet.baskinYuzde
                    val zayif = t.ozet.varlik?.kanitlar?.get(t.ozet.partiler.single())?.var_ != true
                    Text(if (zayif || y == null) stringResource(R.string.kayit_tek_parti_sorusu_zayif, ad) else stringResource(R.string.kayit_tek_parti_sorusu, ad, y),
                        style = MaterialTheme.typography.bodyLarge, color = Palette.Accent)
                }
                Text(stringResource(R.string.kayit_ozeti_duzelt), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                t.score.lines.forEach { l ->
                    // EK2 E2 §5: "kayıtta duyulan %56" yerine güven düzeyi (harmonik farkındalıklı kanıttan)
                    val k = t.ozet.varlik?.kanitlar?.get(l.id)
                    val etiket = when {
                        k == null -> stringResource(if (l.id in varsayilan) R.string.kayitta_parti_var else R.string.kayitta_parti_yok, l.name)
                        k.ozgu < com.notauyumu.core.align.PartiVarligi.EN_AZ_OZGU -> stringResource(if (l.id in varsayilan) R.string.kayitta_parti_var else R.string.kayitta_parti_bilinmiyor, l.name)
                        k.duzey >= 3 -> stringResource(R.string.kayitta_parti_guclu, l.name)
                        k.duzey == 2 || l.id in varsayilan -> stringResource(R.string.kayitta_parti_var, l.name)
                        k.duzey == 1 -> stringResource(R.string.kayitta_parti_zayif, l.name)
                        else -> stringResource(R.string.kayitta_parti_yok, l.name)
                    }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(l.id in secili, role = Role.Checkbox) { c -> if (c) secili.add(l.id) else secili.remove(l.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(l.id in secili, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent, checkmarkColor = Palette.OnAccent))
                        Text(etiket, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(stringResource(R.string.ton_farki), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pesEtiketi = stringResource(R.string.yarim_ses_pes)
                    val tizEtiketi = stringResource(R.string.yarim_ses_tiz)
                    OutlinedButton(onClick = { yarim = (yarim - 1).coerceAtLeast(-6) }, modifier = Modifier.semantics { contentDescription = pesEtiketi }) { Text("−") }
                    Text(
                        when { yarim == 0 -> stringResource(R.string.ton_ayni); yarim > 0 -> stringResource(R.string.ton_yuksek, yarim); else -> stringResource(R.string.ton_pes, -yarim) },
                        style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    OutlinedButton(onClick = { yarim = (yarim + 1).coerceAtMost(6) }, modifier = Modifier.semantics { contentDescription = tizEtiketi }) { Text("+") }
                }
            }
        },
        confirmButton = {
            if (degisti) Button(onClick = { vm.kayitDuzelt(secili.toList(), yarim) }, enabled = secili.isNotEmpty()) { Text(stringResource(R.string.yeniden_esle)) }
            else Button(onClick = vm::kayitOnayla) { Text(stringResource(R.string.dogru_ekle)) }
        },
        dismissButton = { TextButton(onClick = vm::kayitVazgec) { Text(stringResource(R.string.vazgec)) } },
    )
}

@Composable
private fun gainLabel(g: Float) = if (g <= 0.01f) stringResource(R.string.kapali) else stringResource(R.string.yuzde, (g * 100).roundToInt())

@Composable
private fun sliderColors() = SliderDefaults.colors(thumbColor = Palette.Accent, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.Line, activeTickColor = Palette.OnAccent.copy(alpha = 0.4f), inactiveTickColor = Palette.Line)

@Composable
private fun SettingCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(horizontal = 16.dp, vertical = 12.dp), content = content)
}

@Composable
private fun LabeledValue(label: String, value: String?, modifier: Modifier = Modifier) {
    // Değer yoksa (ör. yalnız başlık) sağdaki metin hiç çizilmez
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (value != null) {
            Spacer(Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium, color = Palette.Accent)
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked, null, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent, checkedThumbColor = Palette.OnAccent))
    }
}

/** "Eser hazırla" akışında hangi adımda olunduğunu ve sıradaki işi gösterir. */
@Composable
private fun PrepareBanner(step: Int, demo: Boolean, onAudio: () -> Unit, onSkipAudio: () -> Unit, onEdit: () -> Unit, onShare: () -> Unit, onClose: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Accent.copy(alpha = 0.12f))
            .border(1.dp, Palette.Accent, MaterialTheme.shapes.medium).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.hazirla_adim, step.coerceIn(2, 4)), style = MaterialTheme.typography.labelLarge, color = Palette.Accent, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text(stringResource(R.string.kapat), color = Palette.Muted) }
        }
        when {
            step <= 2 -> {
                Text(stringResource(R.string.hazirla_adim2), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAudio, colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) { Text(stringResource(R.string.calisma_sesini_sec)) }
                    TextButton(onClick = onSkipAudio) { Text(stringResource(R.string.ses_yok_gec), color = Palette.Muted) }
                }
            }
            step == 3 -> {
                Text(stringResource(R.string.hazirla_adim3), style = MaterialTheme.typography.bodyMedium)
                if (!demo) Button(onClick = onEdit, colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) { Text(stringResource(R.string.duzeltme_ekranini_ac)) }
            }
            else -> {
                Text(stringResource(R.string.hazirla_adim4), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onShare, colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) { Text(stringResource(R.string.koro_paketi_paylas)) }
            }
        }
    }
}

/** Paylaşım: Koro Paketi (bir ya da birden çok eser, isteğe bağlı çalışma sesi) ya da MusicXML. */
@Composable
private fun ShareDialog(vm: AppViewModel, current: PieceEntry, onDismiss: () -> Unit) {
    val chosen = remember { androidx.compose.runtime.mutableStateListOf(current.id) }
    var withAudio by remember { mutableStateOf(true) }
    var title by remember { mutableStateOf(current.title) }
    val anyAudio = chosen.any { vm.hasBacking(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.paylas)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.paylas_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.paket_adi)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.pakete_girecek), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                vm.entries.forEach { e ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(e.id in chosen, role = Role.Checkbox) { c -> if (c) chosen.add(e.id) else chosen.remove(e.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(e.id in chosen, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent, checkmarkColor = Palette.OnAccent))
                        Text(e.title, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (anyAudio) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(withAudio, role = Role.Checkbox) { withAudio = it }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(withAudio, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent, checkmarkColor = Palette.OnAccent))
                    Text(stringResource(R.string.calisma_sesini_ekle), style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { onDismiss(); vm.shareMusicXml() }) { Text(stringResource(R.string.musicxml_paylas), color = Palette.Muted) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); vm.sharePackage(vm.entries.map { it.id }.filter { it in chosen }, title, withAudio) }, enabled = chosen.isNotEmpty()) {
                Text(stringResource(R.string.koro_paketi_olustur), color = Palette.Accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/** Dokunarak tempo verme: vuruşlara en az 3 kez dokun; ♩/dk eserin temposu olur. */
@Composable
private fun TapTempoButton(onTempo: (Int) -> Unit) {
    val tap = remember { com.notauyumu.core.TapTempo() }
    var shown by remember { mutableStateOf<Int?>(null) }
    OutlinedButton(
        onClick = {
            val bpm = tap.tap(System.nanoTime() / 1e9)
            if (bpm != null) { shown = bpm.roundToInt(); onTempo(bpm.roundToInt()) }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.small,
    ) { Text(shown?.let { stringResource(R.string.dokunmaya_devam, it) } ?: stringResource(R.string.tempoyu_dokunarak)) }
}

const val AKORDA_NOTA_DUGMESI = "akorda-nota-dugmesi"
