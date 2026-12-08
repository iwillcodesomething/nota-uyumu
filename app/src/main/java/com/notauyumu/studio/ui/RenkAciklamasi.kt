package com.notauyumu.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notauyumu.studio.R

/**
 * Görev 7 §5.3: çalışma ekranındaki renklerin açıklaması. Rulonun üstünde kart olarak durur, oturumu durdurmaz.
 * İlk Söyle'de bir kez kendiliğinden açılır ([AppViewModel.renkAciklamasiIlkKez]); sonra üst çubuktaki "?" ile.
 */
@Composable
fun RenkAciklamasi(onKapat: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier.fillMaxWidth().padding(12.dp).testTag("renk-aciklamasi").semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium, color = Palette.SurfaceHigh, tonalElevation = 2.dp, shadowElevation = 4.dp,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.renk_baslik), style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
            RenkSatiri(Palette.Hit, stringResource(R.string.renk_yesil))
            RenkSatiri(Palette.Sari, stringResource(R.string.renk_sari))
            RenkSatiri(Palette.Miss, stringResource(R.string.renk_kirmizi))
            RenkSatiri(Palette.Muted, stringResource(R.string.renk_gri))
            Text(stringResource(R.string.renk_cubuk), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onKapat, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.renk_anladim), color = Palette.Accent) }
            }
        }
    }
}

@Composable
private fun RenkSatiri(renk: Color, metin: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(14.dp)) { drawCircle(renk) }
        Spacer(Modifier.width(10.dp))
        Text(metin, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
    }
}
