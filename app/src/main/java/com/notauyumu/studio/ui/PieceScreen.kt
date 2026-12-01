package com.notauyumu.studio.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
    val referencePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.importAligned(uri) }
    val partiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.partiKaydiEkle(uri) }
    val partiVar = remember(piece.entry.id, vm.partiKayitSurumu) { vm.partiKaydiVar() }
    vm.importProgress?.let { (f, label) -> ImportProgressDialog(vm.importTitle, f, label, vm::cancelImport) }
    vm.kayitTaslagi?.let { KayitOzetiDialog(vm, it) }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.startSession(Mode.SING) else vm.message = "Söyleme modu için mikrofon izni gerekli."
    }
    val micPermissionLatency = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.gecikmeOlc() else vm.message = "Ölçüm için mikrofon izni gerekli."
    }
    fun measureLatency() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.gecikmeOlc()
        else micPermissionLatency.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun sing() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startSession(Mode.SING)
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            Spacer(Modifier.weight(1f))
            if (!piece.entry.isDemo) IconButton(onClick = { vm.openEditor() }) { Icon(Icons.Outlined.Edit, "Notayı düzelt", tint = Palette.Muted) }
            IconButton(onClick = { showShare = true }) { Icon(Icons.Outlined.Share, "Paylaş", tint = Palette.Muted) }
            if (!piece.entry.isDemo) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, "Sil", tint = Palette.Muted) }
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
                else if (rec) listOfNotNull(score.composer, "${score.measures.size} bölüm", minutes)
                else listOfNotNull(score.composer, "${score.measures.size} ölçü", "${score.tempoBpm.roundToInt()} vuruş/dk", minutes)).joinToString(", "),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )

            if (score.composer == com.notauyumu.core.omr.OmrScoreBuilder.SOURCE_LABEL) {
                Text(
                    "Bu nota otomatik okundu. Tempo işareti okunamaz; notadaki değeri aşağıya gir. Bazı notalar hatalı olabilir.",
                    style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Text("Notadaki tempo (vuruş/dk)", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    val bpm = score.tempoBpm.roundToInt()
                    TextButton(onClick = { vm.setBaseTempo(bpm - 5) }) { Text("−5", color = Palette.Accent) }
                    Text("$bpm", style = MaterialTheme.typography.titleLarge, color = Palette.Accent)
                    TextButton(onClick = { vm.setBaseTempo(bpm + 5) }) { Text("+5", color = Palette.Accent) }
                }
                TapTempoButton { vm.setBaseTempo(it) }
            }
            if (aligned) Text(
                "Notalar partisyondan, zamanlama kayıttan. Kayıt eşlik olarak çalar. Uyum yüzdesi düşük olan partide nota okuma hatası olabilir.",
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            ) else if (rec) Text(
                "Partiler ses kaydından çıkarıldı; seslerin kesiştiği yerlerde nota eksik ya da yanlış olabilir. Partisyon varsa onu ekleyip bu kayıtla eşleştir, partiler daha doğru olur.",
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )
            if (!rec) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = "Kayıt seç") { referencePicker.launch(arrayOf("audio/*")) }.padding(vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Headphones, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kayıtla eşleştir", style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                    Text(
                        "Eserin bir kaydını seç; notalar kaydın temposuna oturur, kayıt eşlik olarak çalar. Kayıt başka tonda ya da ortadan başlıyor olabilir.",
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                    )
                }
            }
            if (!piece.entry.isDemo) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = "Parti kaydı seç") { partiPicker.launch(arrayOf("audio/*")) }.padding(vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Mic, null, tint = Palette.Accent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Parti kaydı ekle", style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                    Text(
                        if (partiVar) "Bu eserde ayrı parti kayıtları var: dinlerken her parti kendi kaydından çalar. Başka bir partinin kaydını da ekleyebilirsin."
                        else "Bir partinin ayrı kaydını seç (ör. yalnız Bas). Uygulama hangi parti olduğunu bulur, kaydı eserin zamanına oturtur; dinlerken o parti gerçek kayıttan çalar.",
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                    )
                }
            }
            if (partiVar) TextButton(onClick = vm::partiKayitlariniSil) { Text("Parti kayıtlarını kaldır") }
            SectionLabel("Partin")
            Column(Modifier.fillMaxWidth().selectableGroup()) {
                HorizontalDivider(color = Palette.Line)
                score.voices.forEach { line ->
                    LineRow(line, selected = line.id == vm.lineId, best = vm.best(line.id)) { vm.selectLine(line.id) }
                }
            }
            if (score.hasAccompaniment) Text(
                "Piyano eşliği de okundu. Söylenecek partiler arasında değil; aşağıdaki Ses bölümünden açıp kısabilirsin.",
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )

            SectionLabel("Çalışma")
            SettingCard(Modifier.fillMaxWidth()) {
                val bpm = (score.tempoBpm * p.tempoPercent / 100).roundToInt()
                LabeledValue("Tempo", if (rec) (if (p.tempoPercent == 100) "Orijinal tempo" else "Orijinal tempo × %${p.tempoPercent}") else "%${p.tempoPercent}, $bpm vuruş/dk")
                if (rec) Text("Notalar, şerit ve puanlama çalışma sesindeki zamanlamayı izler; yavaşlamalar ve duraklamalar dâhil.", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                Slider(
                    value = p.tempoPercent.toFloat(), onValueChange = { vm.updatePrefs(p.copy(tempoPercent = (it / 5).roundToInt() * 5)) },
                    valueRange = 40f..130f, steps = 17, colors = sliderColors(),
                )
                if (score.measures.size > 1) {
                    val r = vm.range
                    val first = score.measures[r.first - 1].label
                    val last = score.measures[r.last - 1].label
                    LabeledValue(if (rec && !aligned) "Bölümler" else "Ölçüler", if (r.first == 1 && r.last == score.measures.size) "Tümü ($first–$last)" else "$first – $last")
                    RangeSlider(
                        value = r.first.toFloat()..r.last.toFloat(),
                        onValueChange = { vm.selectRange(it.start.roundToInt()..it.endInclusive.roundToInt()) },
                        valueRange = 1f..score.measures.size.toFloat(),
                        steps = (score.measures.size - 2).coerceAtLeast(0),
                        colors = SliderDefaults.colors(thumbColor = Palette.Accent, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.Line, activeTickColor = Palette.OnAccent.copy(alpha = 0.4f), inactiveTickColor = Palette.Line),
                    )
                }
                LabeledValue("Değerlendirme")
                val options = listOf(50 to "Rahat", 35 to "Normal", 20 to "Titiz")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { i, (c, label) ->
                        SegmentedButton(
                            selected = p.toleranceCents == c,
                            onClick = { vm.updatePrefs(p.copy(toleranceCents = c)) },
                            shape = SegmentedButtonDefaults.itemShape(i, options.size),
                            colors = SegmentedButtonDefaults.colors(activeContainerColor = Palette.Accent.copy(alpha = 0.18f), activeContentColor = Palette.Accent, inactiveContainerColor = Palette.Surface),
                        ) { Text("$label ±$c¢") }
                    }
                }
            }

            SectionLabel("Ses")
            SettingCard(Modifier.fillMaxWidth()) {
                LabeledValue("Kendi partin", gainLabel(p.ownGain))
                Slider(p.ownGain, { vm.updatePrefs(p.copy(ownGain = it)) }, colors = sliderColors())
                LabeledValue("Diğer partiler", gainLabel(p.othersGain))
                Slider(p.othersGain, { vm.updatePrefs(p.copy(othersGain = it)) }, colors = sliderColors())
                if (score.hasAccompaniment) {
                    LabeledValue("Piyano eşliği", gainLabel(p.accompanimentGain))
                    Slider(p.accompanimentGain, { vm.updatePrefs(p.copy(accompanimentGain = it)) }, colors = sliderColors())
                }
                if (rec) {
                    LabeledValue("Çalışma sesi", gainLabel(p.backingGain))
                    Slider(p.backingGain, { vm.updatePrefs(p.copy(backingGain = it)) }, colors = sliderColors())
                    if (p.tempoPercent != 100) Text("Kayıt %${p.tempoPercent} hıza yavaşlatılır; perdesi değişmez.", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                } else SwitchRow("Metronom", p.metronome) { vm.updatePrefs(p.copy(metronome = it)) }
                SwitchRow("Oktav farkını hata sayma", p.forgiveOctave) { vm.updatePrefs(p.copy(forgiveOctave = it)) }
                TextButton(onClick = { showAdvanced = !showAdvanced }) { Text(if (showAdvanced) "Gelişmiş ayarları gizle" else "Gelişmiş ayarlar", color = Palette.Muted) }
                AnimatedVisibility(
                    showAdvanced,
                    enter = expandVertically(tween(Hareket.KISA, easing = Hareket.Girer)) + fadeIn(tween(Hareket.KISA)),
                    exit = shrinkVertically(tween(Hareket.KISA, easing = Hareket.Cikar)) + fadeOut(tween(Hareket.KISA)),
                    label = "gelismis",
                ) { Column {
                    LabeledValue("Gecikme telafisi", "${p.latencyMs} ms")
                    Slider(p.latencyMs.toFloat(), { vm.updatePrefs(p.copy(latencyMs = (it / 10).roundToInt() * 10)) }, valueRange = 0f..400f, colors = sliderColors())
                    Text(
                        "Kulaklığı çıkar, telefonu sessiz bir odada masaya koy ve Ölç'e dokun: 6 saniye kısa bipler çalar, mikrofon ne kadar geç duyduğunu ölçer. Bluetooth kulaklıkla çalışacaksan elle artır (genelde 250–350 ms).",
                        style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                    )
                    OutlinedButton(onClick = { measureLatency() }, enabled = !vm.gecikmeOlculuyor) {
                        Text(if (vm.gecikmeOlculuyor) "Dinliyor…" else "Gecikmeyi ölç")
                    }
                } }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                Icon(Icons.Outlined.Headphones, null, tint = Palette.Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Kablolu kulaklıkla mikrofon yalnız seni duyar; ölçüm daha doğru olur.", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { vm.startSession(Mode.LISTEN) }, modifier = Modifier.weight(1f).height(56.dp), shape = MaterialTheme.shapes.small) {
                Icon(Icons.Outlined.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Dinle")
            }
            Button(
                onClick = { sing() }, modifier = Modifier.weight(1.4f).height(56.dp), shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) { Icon(Icons.Outlined.Mic, null); Spacer(Modifier.width(6.dp)); Text("Söyle", style = MaterialTheme.typography.labelLarge) }
        }
    }

    if (showShare) ShareDialog(vm, piece.entry, onDismiss = { showShare = false })

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Eser silinsin mi?") },
        text = { Text("“${score.title}” ve kayıtlı skorları bu telefondan silinecek.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deletePiece(piece.entry) }) { Text("Sil", color = Palette.Miss) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } },
    )
}

/**
 * Kayıt özeti (Ek görev 3 §1.5): uygulama kaydın hangi partiler olduğunu, notanın hangi bölümünü kapsadığını ve
 * ton farkını kendisi bulur; yanlışsa kullanıcı partileri ve ton farkını düzeltip yeniden eşletir.
 */
@Composable
private fun KayitOzetiDialog(vm: AppViewModel, t: com.notauyumu.studio.data.Library.KayitTaslagi) {
    val varsayilan = remember(t) { t.score.lines.filter { (t.ozet.uyum[it.id] ?: 0.0) >= com.notauyumu.core.align.KayitAnalizi.VAR }.map { it.id }.toSet() }
    val secili = remember(t) { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(varsayilan) } }
    var yarim by remember(t) { mutableStateOf(t.ozet.yarimSes) }
    val degisti = secili.toSet() != varsayilan || yarim != t.ozet.yarimSes
    AlertDialog(
        onDismissRequest = vm::kayitVazgec,
        title = { Text(if (t.duzeltildi) "Düzeltilmiş eşleşme" else "Bu kayıt") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t.metin + ".", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { contentDescription = "Kayıt özeti: ${t.metin}" })
                Text("Yanlışsa düzelt: kayıtta hangi partiler var?", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                t.score.lines.forEach { l ->
                    val pct = ((t.ozet.uyum[l.id] ?: 0.0) * 100).roundToInt()
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(l.id in secili, role = Role.Checkbox) { c -> if (c) secili.add(l.id) else secili.remove(l.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(l.id in secili, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent, checkmarkColor = Palette.OnAccent))
                        Text("${l.name}  (kayıtta duyulan %$pct)", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text("Ton farkı", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { yarim = (yarim - 1).coerceAtLeast(-6) }, modifier = Modifier.semantics { contentDescription = "Yarım ses pes" }) { Text("−") }
                    Text(
                        when { yarim == 0 -> "notayla aynı tonda"; yarim > 0 -> "notadan $yarim yarım ses yüksek"; else -> "notadan ${-yarim} yarım ses pes" },
                        style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    OutlinedButton(onClick = { yarim = (yarim + 1).coerceAtMost(6) }, modifier = Modifier.semantics { contentDescription = "Yarım ses tiz" }) { Text("+") }
                }
            }
        },
        confirmButton = {
            if (degisti) Button(onClick = { vm.kayitDuzelt(secili.toList(), yarim) }, enabled = secili.isNotEmpty()) { Text("Seçimime göre yeniden eşle") }
            else Button(onClick = vm::kayitOnayla) { Text("Doğru, ekle") }
        },
        dismissButton = { TextButton(onClick = vm::kayitVazgec) { Text("Vazgeç") } },
    )
}

private fun gainLabel(g: Float) = if (g <= 0.01f) "Kapalı" else "%${(g * 100).roundToInt()}"

@Composable
private fun sliderColors() = SliderDefaults.colors(thumbColor = Palette.Accent, activeTrackColor = Palette.Accent, inactiveTrackColor = Palette.Line, activeTickColor = Palette.OnAccent.copy(alpha = 0.4f), inactiveTickColor = Palette.Line)

@Composable
private fun SettingCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(horizontal = 16.dp, vertical = 12.dp), content = content)
}

@Composable
private fun LabeledValue(label: String, value: String? = null, modifier: Modifier = Modifier) {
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

@Composable
private fun LineRow(line: VoiceLine, selected: Boolean, best: Double?, onClick: () -> Unit) {
    // Kart yerine çizgiyle ayrılmış satır; seçim yalnız renkle değil, dolu işaret ve vurgu rengiyle (web ile aynı)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(22.dp).border(2.dp, if (selected) Palette.Accent else Palette.Line, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (selected) Box(Modifier.size(11.dp).clip(CircleShape).background(Palette.Accent)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(line.name, style = MaterialTheme.typography.titleMedium, color = if (selected) Palette.Accent else Palette.Text)
                Text("${line.rangeLabel}, ${line.notes.size} nota", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            }
            if (best != null) Column(horizontalAlignment = Alignment.End) {
                Text("%${(best * 100).roundToInt()}", style = MaterialTheme.typography.titleMedium, color = Palette.accuracy(best))
                Text("en iyi", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            }
        }
        HorizontalDivider(color = Palette.Line)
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
            Text("Eser hazırla, ${step.coerceIn(2, 4)}. adım (4 adımdan)", style = MaterialTheme.typography.labelLarge, color = Palette.Accent, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Kapat", color = Palette.Muted) }
        }
        when {
            step <= 2 -> {
                Text("Nota okundu. Şimdi bu eserin çalışma sesini seç (ör. şefin gönderdiği bas kaydı). Nota kayda oturtulur, tempo ve ton düzelir, hatalı notalar işaretlenir.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAudio, colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) { Text("Çalışma sesini seç") }
                    TextButton(onClick = onSkipAudio) { Text("Ses yok, geç", color = Palette.Muted) }
                }
            }
            step == 3 -> {
                Text("Notaları kontrol et: kırmızı notalar çalışma sesinde duyulmuyor.", style = MaterialTheme.typography.bodyMedium)
                if (!demo) Button(onClick = onEdit, colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) { Text("Düzeltme ekranını aç") }
            }
            else -> {
                Text("Hazır. Koro Paketi olarak paylaş; koro WhatsApp grubuna gönder.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onShare, colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) { Text("Koro Paketi olarak paylaş") }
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
        title = { Text("Paylaş") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Koro Paketi: koristler tek dokunuşla açar (Android uygulaması ya da iPhone'da web oynatıcı). Hiçbir yere yüklenmez; dosyayı WhatsApp grubuna sen gönderirsin.", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                OutlinedTextField(title, { title = it }, label = { Text("Paket adı (ör. Bahar Konseri)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Pakete girecek eserler", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                vm.entries.forEach { e ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(e.id in chosen, role = Role.Checkbox) { c -> if (c) chosen.add(e.id) else chosen.remove(e.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(e.id in chosen, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent, checkmarkColor = Palette.OnAccent))
                        Text(e.title, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (anyAudio) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(withAudio, role = Role.Checkbox) { withAudio = it }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(withAudio, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent, checkmarkColor = Palette.OnAccent))
                    Text("Çalışma sesini de ekle (dosya büyür, ~1,5 MB / 4 dk)", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { onDismiss(); vm.shareMusicXml() }) { Text("Yalnızca bu eseri MusicXML olarak paylaş (MuseScore için)", color = Palette.Muted) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); vm.sharePackage(vm.entries.map { it.id }.filter { it in chosen }, title, withAudio) }, enabled = chosen.isNotEmpty()) {
                Text("Koro Paketi oluştur", color = Palette.Accent)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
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
        modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small,
    ) { Text(shown?.let { "Dokunmaya devam et: $it vuruş/dk" } ?: "Tempoyu dokunarak ver") }
}
