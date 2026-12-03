package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.notauyumu.studio.R
import com.notauyumu.studio.arkaplan.PilYardimi

/** EK2 E4: süreç ölümünden ya da uygulama kapatılmasından kalan Söyle kaydı; açılışta bir kez sorulur. */
@Composable
fun YarimKalanPenceresi(vm: AppViewModel) {
    val y = vm.yarimKalan ?: return
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.yarim_kalan_baslik)) },
        text = { Text(stringResource(R.string.yarim_kalan_metin, y.eserAdi, y.partiAdi, y.sureSn), style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = vm::yarimKalaniGor, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.yarim_kalan_gor)) } },
        dismissButton = { TextButton(onClick = vm::yarimKalaniSil, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.yarim_kalan_sil)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/**
 * EK2 E4 (Samsung pil yardımı): durum, kısa açıklama ve ilgili sistem ayarını açan tek düğme. İzin istenmez (K-039);
 * ayardan dönünce durum yeniden okunur.
 */
@Composable
fun ArkaPlanYardimi() {
    val context = LocalContext.current
    var durum by remember { mutableStateOf(PilYardimi.durum(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { durum = PilYardimi.durum(context) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.pil_baslik), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.pil_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        Text(stringResource(when (durum) {
            PilYardimi.Durum.SINIRSIZ -> R.string.pil_durum_sinirsiz
            PilYardimi.Durum.OPTIMIZE -> R.string.pil_durum_optimize
            PilYardimi.Durum.KISITLI -> R.string.pil_durum_kisitli
        }), style = MaterialTheme.typography.bodyMedium)
        if (durum != PilYardimi.Durum.SINIRSIZ) {
            val hata = stringResource(R.string.pil_ayari_acilamadi)
            var ileti by remember { mutableStateOf<String?>(null) }
            OutlinedButton(onClick = { if (!PilYardimi.ayariAc(context)) ileti = hata }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.pil_ayari_ac))
            }
            ileti?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
        }
    }
}
