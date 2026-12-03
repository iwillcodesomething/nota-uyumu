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
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R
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
            IconButton(onClick = { if (ed.dirty) confirmLeave = true else vm.closeEditor(save = false) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Text(stringResource(R.string.notayi_duzelt), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = { vm.undoEdit() }, enabled = ed.undo.isNotEmpty()) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.geri_al)) }
            Button(
                onClick = { vm.closeEditor(save = true) }, shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
                modifier = Modifier.padding(end = 8.dp),
            ) { Text(stringResource(R.string.kaydet)) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            score.lines.forEach { l ->
                val sel = l.id == line.id
                val bad = ed.hints[l.id]?.count { it.support < ScoreAligner.SUPPORT_OK } ?: 0
                Text(
                    partiAdi(l.name).let { ad -> if (bad > 0) stringResource(R.string.parti_sorunlu, ad, bad) else ad },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sel) Palette.OnAccent else Palette.Text,
                    modifier = Modifier.minimumInteractiveComponentSize().clip(CircleShape).background(if (sel) Palette.Accent else Palette.Surface)
                        .selectable(selected = sel, role = Role.Tab) { ed.lineId = l.id; ed.selected = null }.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        TextButton(onClick = { vm.toggleAccompaniment() }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(stringResource(if (line.accompaniment) R.string.porte_ses_partisi else R.string.porte_piyano), color = Palette.Accent)
        }
        Text(
            if (ed.act == null) stringResource(R.string.duzelt_ipucu_sessiz)
            else if (problems.isEmpty()) stringResource(R.string.duzelt_hepsi_duyuluyor)
            else stringResource(R.string.duzelt_kirmizi, problems.size),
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
        ) { Text(stringResource(R.string.sonraki_kirmizi), color = Palette.Accent) }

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
                    Text(stringResource(R.string.secili_nota, Pitch.name(note.midi), formatBeats(beats), score.measures.getOrNull(note.measureIndex - 1)?.label ?: note.measureIndex.toString()), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (hint != null) Text(stringResource(if (hint.support >= ScoreAligner.SUPPORT_OK) R.string.kayitta_var else R.string.kayitta_yok), color = if (hint.support >= ScoreAligner.SUPPORT_OK) Palette.Hit else Palette.Miss, style = MaterialTheme.typography.labelMedium)
                }
                hint?.suggestion?.let { sug ->
                    Button(
                        onClick = { vm.edit { s -> ScoreEditor.shift(s, sel, sug - note.midi) } }, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Hit, contentColor = Palette.OnAccent),
                    ) { Text(stringResource(R.string.oneri_uygula, Pitch.name(sug))) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolButton(stringResource(R.string.arac_yarim_pes), stringResource(R.string.arac_yarim_pes_aciklama)) { vm.edit { s -> ScoreEditor.shift(s, sel, -1) } }
                    ToolButton(stringResource(R.string.arac_yarim_tiz), stringResource(R.string.arac_yarim_tiz_aciklama)) { vm.edit { s -> ScoreEditor.shift(s, sel, +1) } }
                    ToolButton(stringResource(R.string.arac_oktav_pes), stringResource(R.string.arac_oktav_pes_aciklama)) { vm.edit { s -> ScoreEditor.shift(s, sel, -12) } }
                    ToolButton(stringResource(R.string.arac_oktav_tiz), stringResource(R.string.arac_oktav_tiz_aciklama)) { vm.edit { s -> ScoreEditor.shift(s, sel, +12) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolButton(stringResource(R.string.arac_sure_yarim), stringResource(R.string.arac_sure_yarim_aciklama)) { vm.edit { s -> ScoreEditor.scaleDuration(s, sel, 0.5) } }
                    ToolButton(stringResource(R.string.arac_sure_bucuk), stringResource(R.string.arac_sure_bucuk_aciklama)) { vm.edit { s -> ScoreEditor.scaleDuration(s, sel, 1.5) } }
                    ToolButton(stringResource(R.string.arac_sure_iki), stringResource(R.string.arac_sure_iki_aciklama)) { vm.edit { s -> ScoreEditor.scaleDuration(s, sel, 2.0) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ToolButton(stringResource(R.string.arac_sonrasina_ekle), stringResource(R.string.arac_sonrasina_ekle_aciklama)) { vm.editInsert { s -> ScoreEditor.insertAfter(s, sel) } }
                    ToolButton(stringResource(R.string.sil), stringResource(R.string.notayi_sil), danger = true) { vm.edit { s -> ScoreEditor.delete(s, sel) }; ed.selected = null }
                }
            }
        }
    }

    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text(stringResource(R.string.duzeltme_kaydet_baslik)) },
        text = { Text(stringResource(R.string.duzeltme_kaydet_metni)) },
        confirmButton = { TextButton(onClick = { confirmLeave = false; vm.closeEditor(save = true) }) { Text(stringResource(R.string.kaydet), color = Palette.Accent) } },
        dismissButton = { TextButton(onClick = { confirmLeave = false; vm.closeEditor(save = false) }) { Text(stringResource(R.string.kaydetme), color = Palette.Miss) } },
        containerColor = Palette.SurfaceHigh,
    )
}

@Composable
private fun formatBeats(b: Double): String {
    val r = (b * 4).roundToInt() / 4.0
    val txt = if (abs(r - r.roundToInt()) < 1e-6) "${r.roundToInt()}" else r.toString().replace('.', ',')
    return stringResource(R.string.vurus_sayisi, txt)
}

/**
 * Parti adı, kayıtla eşleşmede eklenen uyum bilgisi olmadan. Yeni biçim "Bas, uyum %85"; eski kayıtlarda
 * "Bas · uyum %85" kalmış olabilir, ikisi de kabul edilir.
 */
internal fun partiAdi(ad: String): String = ad.substringBefore(", uyum %").substringBefore(" · uyum")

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

/**
 * Bir ölçünün notaları (porte görünümü). EK3 X3 (c) onay ekranı da kullanır: [renk] notanın rengini belirler (null:
 * olağan), [golge] karşılaştırma notaları (eski porte) çerçeve olarak çizilir, [ekleVar] boş ölçüde "nota ekle".
 */
@Composable
internal fun MeasureRow(
    label: String, startSec: Double, endSec: Double, beats: List<Double>,
    notes: List<Pair<Int, com.notauyumu.core.Note>>,
    hints: List<ScoreAligner.NoteHint>?, lo: Int, hi: Int, selected: Int?,
    onSelect: (Int) -> Unit, onAdd: () -> Unit,
    renk: ((Int) -> androidx.compose.ui.graphics.Color?)? = null,
    golge: List<com.notauyumu.core.Note> = emptyList(),
    ekleVar: Boolean = true,
) {
    val measurer = rememberTextMeasurer()
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.pratik_olcu, label), style = MaterialTheme.typography.labelMedium, color = Palette.Muted, modifier = Modifier.weight(1f))
            if (notes.isEmpty() && ekleVar) TextButton(onClick = onAdd) { Text(stringResource(R.string.nota_ekle), color = Palette.Accent) }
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
            for (n in golge) {
                val x0 = ((n.startSec - startSec) / span * w).toFloat().coerceAtLeast(0f)
                val x1 = ((n.endSec - startSec) / span * w).toFloat().coerceAtMost(w)
                val y = h - (n.midi - lo + 1) * rowH
                val noteH = rowH.coerceAtLeast(10f) * 1.2f
                drawRoundRect(Palette.Muted, Offset(x0 + 1f, y - noteH * 0.1f), Size((x1 - x0 - 2f).coerceAtLeast(6f), noteH), CornerRadius(6f, 6f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            }
            for ((i, n) in notes) {
                val x0 = ((n.startSec - startSec) / span * w).toFloat().coerceAtLeast(0f)
                val x1 = ((n.endSec - startSec) / span * w).toFloat().coerceAtMost(w)
                val y = h - (n.midi - lo + 1) * rowH
                val hint = hints?.getOrNull(i)
                val color = renk?.invoke(i) ?: when {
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
