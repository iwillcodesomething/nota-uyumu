package com.notauyumu.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notauyumu.core.Pitch
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.edit.ScoreEditor
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Nota düzeltme ekranı: ölçü ölçü kaydır, notaya dokun, düzelt. Çalışma sesi eklendiyse kayıtta duyulmayan
 * notalar kırmızı, kayıtta başka bir ses duyuluyorsa öneri gösterilir.
 */
@Composable
fun EditScreen(vm: AppViewModel) {
    val ed = vm.editor ?: return
    val score = ed.score
    val line = ed.line
    val hints = ed.hints[line.id]
    var confirmLeave by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val lo = (line.notes.minOfOrNull { it.midi } ?: 55) - 2
    val hi = (line.notes.maxOfOrNull { it.midi } ?: 67) + 2
    val problems = hints?.withIndex()?.filter { it.value.support < ScoreAligner.SUPPORT_OK }?.map { it.index } ?: emptyList()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (ed.dirty) confirmLeave = true else vm.closeEditor(save = false) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            Text("Notayı düzelt", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = { vm.undoEdit() }, enabled = ed.undo.isNotEmpty()) { Icon(Icons.AutoMirrored.Outlined.Undo, "Geri al") }
            Button(
                onClick = { vm.closeEditor(save = true) }, shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
                modifier = Modifier.padding(end = 8.dp),
            ) { Text("Kaydet") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            score.lines.forEach { l ->
                val sel = l.id == line.id
                val bad = ed.hints[l.id]?.count { it.support < ScoreAligner.SUPPORT_OK } ?: 0
                Text(
                    l.name.substringBefore(" · uyum") + if (bad > 0) "  ($bad)" else "",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) Palette.OnAccent else Palette.Text,
                    modifier = Modifier.minimumInteractiveComponentSize().clip(CircleShape).background(if (sel) Palette.Accent else Palette.Surface)
                        .selectable(selected = sel, role = Role.Tab) { ed.lineId = l.id; ed.selected = null }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        TextButton(onClick = { vm.toggleAccompaniment() }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(if (line.accompaniment) "Bu porte piyano değil, ses partisi" else "Bu porte piyano eşliği", color = Palette.Accent)
        }
        Text(
            if (ed.act == null) "Bir notaya dokun, sonra alttaki düğmelerle düzelt. (Çalışma sesi eklenmediği için kayıtla karşılaştırma yok.)"
            else if (problems.isEmpty()) "Bu partideki notaların hepsi çalışma sesinde duyuluyor."
            else "Kırmızı notalar çalışma sesinde duyulmuyor (${problems.size} nota). Öneri varsa tek dokunuşla uygula.",
            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (problems.isNotEmpty()) TextButton(
            onClick = {
                val cur = ed.selected?.takeIf { it.lineId == line.id }?.index ?: -1
                val next = problems.firstOrNull { it > cur } ?: problems.first()
                ed.selected = ScoreEditor.Ref(line.id, next)
                scope.launch { listState.animateScrollToItem((line.notes[next].measureIndex - 1).coerceAtLeast(0)) }
            },
            modifier = Modifier.padding(horizontal = 8.dp),
        ) { Text("Sonraki kırmızı notaya git", color = Palette.Accent) }

        LazyColumn(Modifier.weight(1f), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(score.measures, key = { i, _ -> i }) { mi, m ->
                val idx = remember(score, line.id, mi) { ScoreEditor.notesInMeasure(score, line.id, m.index) }
                MeasureRow(
                    label = m.label, startSec = m.startSec, endSec = m.endSec, beats = m.beats,
                    notes = idx.map { i -> i to line.notes[i] }, hints = hints, lo = lo, hi = hi,
                    selected = ed.selected?.takeIf { it.lineId == line.id }?.index,
                    onSelect = { i -> ed.selected = ScoreEditor.Ref(line.id, i) },
                    onAdd = { vm.editInsert { s -> ScoreEditor.insertInMeasure(s, line.id, m.index) } },
                )
            }
        }
        val sel = ed.selected?.takeIf { it.lineId == line.id }
        val note = sel?.let { ScoreEditor.note(score, it) }
        if (sel != null && note != null) {
            val hint = hints?.getOrNull(sel.index)
            Column(Modifier.fillMaxWidth().background(Palette.SurfaceHigh).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val beats = note.durationSec / ScoreEditor.beatSec(score, note)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${Pitch.name(note.midi)}, ${formatBeats(beats)}, ${score.measures.getOrNull(note.measureIndex - 1)?.label ?: note.measureIndex}. ölçü", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (hint != null) Text(if (hint.support >= ScoreAligner.SUPPORT_OK) "kayıtta var" else "kayıtta yok", color = if (hint.support >= ScoreAligner.SUPPORT_OK) Palette.Hit else Palette.Miss, style = MaterialTheme.typography.labelMedium)
                }
                hint?.suggestion?.let { sug ->
                    Button(
                        onClick = { vm.edit { s -> ScoreEditor.shift(s, sel, sug - note.midi) } }, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Hit, contentColor = Palette.OnAccent),
                    ) { Text("Kayıtta ${Pitch.name(sug)} duyuluyor — uygula") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolButton("½ ses ↓", "Yarım ses aşağı") { vm.edit { s -> ScoreEditor.shift(s, sel, -1) } }
                    ToolButton("½ ses ↑", "Yarım ses yukarı") { vm.edit { s -> ScoreEditor.shift(s, sel, +1) } }
                    ToolButton("Oktav ↓", "Bir oktav aşağı") { vm.edit { s -> ScoreEditor.shift(s, sel, -12) } }
                    ToolButton("Oktav ↑", "Bir oktav yukarı") { vm.edit { s -> ScoreEditor.shift(s, sel, +12) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolButton("Süre ÷2", "Süreyi yarıya indir") { vm.edit { s -> ScoreEditor.scaleDuration(s, sel, 0.5) } }
                    ToolButton("Süre ×1,5", "Süreyi bir buçuk katına çıkar") { vm.edit { s -> ScoreEditor.scaleDuration(s, sel, 1.5) } }
                    ToolButton("Süre ×2", "Süreyi iki katına çıkar") { vm.edit { s -> ScoreEditor.scaleDuration(s, sel, 2.0) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolButton("Sonrasına ekle", "Bu notadan sonra yeni nota ekle") { vm.editInsert { s -> ScoreEditor.insertAfter(s, sel) } }
                    ToolButton("Sil", "Notayı sil", danger = true) { vm.edit { s -> ScoreEditor.delete(s, sel) }; ed.selected = null }
                }
            }
        }
    }

    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text("Düzeltmeler kaydedilsin mi?") },
        text = { Text("Kaydetmezsen yaptığın değişiklikler kaybolur.") },
        confirmButton = { TextButton(onClick = { confirmLeave = false; vm.closeEditor(save = true) }) { Text("Kaydet", color = Palette.Accent) } },
        dismissButton = { TextButton(onClick = { confirmLeave = false; vm.closeEditor(save = false) }) { Text("Kaydetme", color = Palette.Miss) } },
        containerColor = Palette.SurfaceHigh,
    )
}

private fun formatBeats(b: Double): String {
    val r = (b * 4).roundToInt() / 4.0
    val txt = if (abs(r - r.roundToInt()) < 1e-6) "${r.roundToInt()}" else r.toString().replace('.', ',')
    return "$txt vuruş"
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ToolButton(label: String, description: String, danger: Boolean = false, onClick: () -> Unit) {
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = if (danger) Palette.Miss else Palette.Text,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).background(Palette.Surface)
            .border(1.dp, Palette.Line, MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(vertical = 14.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

@Composable
private fun MeasureRow(
    label: String, startSec: Double, endSec: Double, beats: List<Double>,
    notes: List<Pair<Int, com.notauyumu.core.Note>>,
    hints: List<ScoreAligner.NoteHint>?, lo: Int, hi: Int, selected: Int?,
    onSelect: (Int) -> Unit, onAdd: () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ölçü $label", style = MaterialTheme.typography.labelMedium, color = Palette.Muted, modifier = Modifier.weight(1f))
            if (notes.isEmpty()) TextButton(onClick = onAdd) { Text("Nota ekle", color = Palette.Accent) }
        }
        Spacer(Modifier.height(4.dp))
        val span = (endSec - startSec).coerceAtLeast(1e-3)
        Canvas(
            Modifier.fillMaxWidth().height(96.dp).pointerInput(notes, startSec, endSec) {
                detectTapGestures { pos ->
                    if (notes.isEmpty()) return@detectTapGestures
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val rows = (hi - lo).coerceAtLeast(1)
                    val best = notes.minBy { (_, n) ->
                        val x0 = ((n.startSec - startSec) / span * w).toFloat()
                        val x1 = ((n.endSec - startSec) / span * w).toFloat()
                        val y = h - (n.midi - lo + 0.5f) / rows * h
                        val dx = if (pos.x < x0) x0 - pos.x else if (pos.x > x1) pos.x - x1 else 0f
                        dx * dx + (pos.y - y) * (pos.y - y) * 0.3f
                    }
                    onSelect(best.first)
                }
            },
        ) {
            val w = size.width; val h = size.height
            val rows = (hi - lo).coerceAtLeast(1)
            val rowH = h / rows
            beats.forEach { b ->
                val x = ((b - startSec) / span * w).toFloat()
                drawLine(Palette.Line, Offset(x, 0f), Offset(x, h), 1f)
            }
            for ((i, n) in notes) {
                val x0 = ((n.startSec - startSec) / span * w).toFloat().coerceAtLeast(0f)
                val x1 = ((n.endSec - startSec) / span * w).toFloat().coerceAtMost(w)
                val y = h - (n.midi - lo + 1) * rowH
                val hint = hints?.getOrNull(i)
                val color = when {
                    i == selected -> Palette.Accent
                    hint != null && hint.support < ScoreAligner.SUPPORT_OK -> Palette.Miss
                    hint != null -> Palette.Hit
                    else -> Palette.Target
                }
                val noteH = rowH.coerceAtLeast(10f) * 1.2f
                drawRoundRect(color, Offset(x0 + 1f, y - noteH * 0.1f), Size((x1 - x0 - 2f).coerceAtLeast(6f), noteH), CornerRadius(6f, 6f))
                if (i == selected) drawRoundRect(Palette.Text, Offset(x0 + 1f, y - noteH * 0.1f), Size((x1 - x0 - 2f).coerceAtLeast(6f), noteH), CornerRadius(6f, 6f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                val name = Pitch.solfege(n.midi)
                val layout = measurer.measure(name, TextStyle(fontSize = 10.sp, color = Palette.Text))
                val ty = (y - layout.size.height - 2f).let { if (it < 0f) y + noteH + 1f else it }
                if (x1 - x0 > layout.size.width * 0.6f || i == selected) drawText(layout, topLeft = Offset(x0 + 2f, ty))
            }
        }
    }
}
