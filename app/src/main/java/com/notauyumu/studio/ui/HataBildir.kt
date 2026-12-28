package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.notauyumu.core.hata.HataSorunu
import com.notauyumu.studio.R

const val HATA_DUGMESI = "hata-dugmesi"
const val HATA_KAYIT_KUTUSU = "hata-kayit-kutusu"
const val HATA_HAZIRLA = "hata-hazirla"
/** V1: sorun türü satırlarının etiketi: "hata-sorun-" + [HataSorunu] değeri. */
const val HATA_SORUN = "hata-sorun-"

/**
 * EK3 X0: "Bu sonuç yanlış" düğmesi ve penceresi. Not isteğe bağlı; "Ham kaydı ekle" varsayılan kapalı (açık onay).
 * V1: pencerede tek dokunuşla sorun türü seçilir ([HataSorunu]; seçilmeyebilir).
 * [onHazirla] (not, ham kaydı ekle, sorun türü) yerel paketi kurup paylaşım sayfasını açar; ağ çağrısı yoktur (R-1).
 */
@Composable
internal fun HataBildirDugmesi(onHazirla: (String, Boolean, String?) -> Unit) {
    var acik by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { acik = true }, modifier = Modifier.heightIn(min = 48.dp).testTag(HATA_DUGMESI)) {
        Text(stringResource(R.string.hata_dugmesi), color = Palette.Muted)
    }
    if (acik) HataBildirPenceresi(onKapat = { acik = false }) { not, kayit, sorun -> acik = false; onHazirla(not, kayit, sorun) }
}

@Composable
internal fun HataBildirPenceresi(onKapat: () -> Unit, onHazirla: (String, Boolean, String?) -> Unit) {
    var not by rememberSaveable { mutableStateOf("") }
    var kayit by rememberSaveable { mutableStateOf(false) }
    var sorun by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text(stringResource(R.string.hata_baslik)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.hata_aciklama), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.hata_sorun_baslik), style = MaterialTheme.typography.titleSmall)
                for ((deger, metin) in listOf(
                    HataSorunu.DOGRU_KIRMIZI to R.string.hata_sorun_dogru_kirmizi,
                    HataSorunu.YANLIS_YESIL to R.string.hata_sorun_yanlis_yesil,
                    HataSorunu.GRI to R.string.hata_sorun_gri,
                    HataSorunu.BASKA to R.string.hata_sorun_baska,
                )) {
                    val secili = sorun == deger
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(HATA_SORUN + deger)
                            .selectable(selected = secili, role = Role.RadioButton) { sorun = deger },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = secili, onClick = null)
                        Text(stringResource(metin), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                OutlinedTextField(
                    value = not, onValueChange = { not = it.take(500) }, modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.hata_not)) },
                    placeholder = { Text(stringResource(R.string.hata_not_ornek)) }, minLines = 2,
                )
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(HATA_KAYIT_KUTUSU)
                        .toggleable(kayit, role = Role.Checkbox) { kayit = it },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(kayit, null, colors = CheckboxDefaults.colors(checkedColor = Palette.Accent))
                    Text(stringResource(R.string.hata_kayit_ekle), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
                }
                Text(stringResource(R.string.hata_kvkk), style = MaterialTheme.typography.bodySmall, color = Palette.Muted)
            }
        },
        confirmButton = {
            Button(onClick = { onHazirla(not.trim(), kayit, sorun) }, modifier = Modifier.testTag(HATA_HAZIRLA),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)) {
                Text(stringResource(R.string.hata_hazirla))
            }
        },
        dismissButton = { TextButton(onClick = onKapat) { Text(stringResource(R.string.vazgec)) } },
    )
}
