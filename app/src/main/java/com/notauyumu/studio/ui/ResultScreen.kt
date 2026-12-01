package com.notauyumu.studio.ui

import androidx.compose.material3.TextButton

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Score
import com.notauyumu.core.Scorer
import kotlin.math.roundToInt

/** Bağlantı: görünüm modelinden durumu okur, olayları ona iletir. Çizim [ResultContent]'te. */
@Composable
fun ResultScreen(vm: AppViewModel) {
    val r = vm.report ?: return
    val piece = vm.piece ?: return
    ResultContent(
        r = r, score = piece.score, newRecord = vm.newRecord,
        onBack = vm::back, onPracticeMeasures = vm::practiceMeasures, onShareResult = vm::shareResult,
        onExportCsv = vm::ayrintiyiPaylas, onSingAgain = { vm.startSession(Mode.SING) },
    )
}

/** Sonuç ekranının çizimi: yalnız değişmez veri ve olay geri çağrıları alır (örnek veriyle çizilebilir, test edilebilir). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultContent(
    r: PerformanceReport,
    score: Score,
    newRecord: Boolean,
    onBack: () -> Unit,
    onPracticeMeasures: (IntRange) -> Unit,
    onShareResult: () -> Unit,
    onExportCsv: () -> Unit,
    onSingAgain: () -> Unit,
) {
    val pct = (r.overall * 100).roundToInt()
    val anim = remember { Animatable(0f) }
    // Halka sıfırdan dolar (giriş hareketi); değer yalnız Canvas çiziminde okunur, ekran her karede yeniden oluşturulmaz
    LaunchedEffect(r) { anim.animateTo(r.overall.toFloat(), tween(Hareket.DOLUM, easing = Hareket.Vurgulu)) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
            Text(r.lineName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(200.dp).padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 14.dp.toPx()
                    val inset = w / 2
                    val sz = Size(size.width - w, size.height - w)
                    drawArc(Palette.Line, 135f, 270f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                    drawArc(Palette.accuracy(r.overall), 135f, 270f * anim.value, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("%$pct", style = MaterialTheme.typography.displaySmall)
                    Text(verdict(r.overall), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
            }
            if (newRecord) Text("Bu partideki en iyi sonucun.", color = Palette.Accent, style = MaterialTheme.typography.titleMedium)

            Insight(Scorer.tendencyText(r.tendencyCents), Modifier.fillMaxWidth())
            if (r.evaluatedRatio < 0.999) Insight("Hoparlör yüzünden notaların %${(100 - r.evaluatedRatio * 100).roundToInt()}'i güvenle değerlendirilemedi (gri). Puan yalnız değerlendirilen %${(r.evaluatedRatio * 100).roundToInt()}'ten hesaplandı. Tam değerlendirme için kulaklık tak.", Modifier.fillMaxWidth())
            if (r.voicedRatio < 0.45) Insight("Mikrofon seni notaların yalnız %${(r.voicedRatio * 100).roundToInt()}'inde duydu. Telefonu biraz yaklaştır ya da daha gür söyle.", Modifier.fillMaxWidth())

            if (r.measures.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    SectionLabel(if (score.fromRecording) "Bölümler" else "Ölçüler")
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.measures.forEach { m ->
                            Column(
                                Modifier.width(48.dp).clip(MaterialTheme.shapes.small)
                                    .background(Palette.accuracy(m.accuracy).copy(alpha = 0.10f).compositeOver(Palette.Surface))
                                    .clickable(onClickLabel = "Bu ölçüyü çalış", role = Role.Button) { onPracticeMeasures(m.measureIndex..m.measureIndex) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(m.label, style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                                Text("${(m.accuracy * 100).roundToInt()}", style = MaterialTheme.typography.titleMedium, color = Palette.accuracy(m.accuracy))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(if (score.fromRecording) "Bir bölüme dokunarak yalnızca onu çalışabilirsin." else "Bir ölçüye dokunarak yalnızca onu çalışabilirsin.", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
            }

            val weak = r.weakestMeasures()
            if (weak.isNotEmpty()) {
                val lo = weak.minOf { it.measureIndex }
                val hi = weak.maxOf { it.measureIndex }
                val unit = if (score.fromRecording) "bölüm" else "ölçü"
                val label = if (lo == hi) "${weak.first().label}. $unit" else "${score.measures[lo - 1].label}–${score.measures[hi - 1].label}. ${unit}ler"
                OutlinedButton(onClick = { onPracticeMeasures(lo..hi) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) {
                    Icon(Icons.Outlined.Repeat, null); Spacer(Modifier.width(8.dp)); Text("Zor yerleri çalış: $label")
                }
            }
            OutlinedButton(onClick = onShareResult, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) {
                Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(8.dp)); Text("Sonucumu şefe gönder")
            }
            Text("Şefe yalnız sonuç kartı gider; ses kaydın telefonunda kalır.", style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            TextButton(onClick = onExportCsv) { Text("Nota nota ayrıntıyı dışa aktar (CSV)", color = Palette.Muted) }
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = onSingAgain,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp), shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
        ) { Icon(Icons.Outlined.Mic, null); Spacer(Modifier.width(8.dp)); Text("Tekrar söyle", style = MaterialTheme.typography.labelLarge) }
    }
}

private fun verdict(a: Double) = when {
    a >= 0.9 -> "Temiz söyledin."
    a >= 0.75 -> "İyi gidiyor."
    a >= 0.55 -> "Yerine oturuyor."
    else -> "Bu bölüme biraz daha zaman ver."
}

@Composable
private fun Insight(text: String?, modifier: Modifier = Modifier) {
    if (text == null) return
    Text(
        text,
        modifier.clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(14.dp),
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start,
    )
}
