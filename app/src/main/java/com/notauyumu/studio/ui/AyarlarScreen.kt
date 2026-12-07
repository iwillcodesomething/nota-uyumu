package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.notauyumu.studio.R

const val CIHAZ_KONTROLU_DUGMESI = "cihaz-kontrolu-dugmesi"

/** Görev 6 D1–D2: parti, "Eser hazırlayan benim" anahtarı, yardım, gizlilik ve hakkında. */
@Composable
fun AyarlarScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var showCredits by rememberSaveable { mutableStateOf(false) }
    if (showCredits) LisanslarEkrani(vm.surum, vm::yenilikleriAc, vm::sorunBildir) { showCredits = false }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.ayarlar), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            SectionLabel(stringResource(R.string.bolum_partin))
            Text(stringResource(R.string.parti_ayar_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            PartiIzgarasi(vm.korist.parti) { kod ->
                vm.partiSecildi(kod)
                vm.message = context.getString(R.string.parti_kaydedildi, context.getString(partiAdiKaynagi(kod)))
            }
            if (vm.korist.parti == KoristDurumu.BILMIYORUM) Text(stringResource(R.string.parti_bilmiyorum_not), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            Spacer(Modifier.height(8.dp))
            // Hazırlayan modu: PDF, fotoğraf, galeri, ses kaydından parti, referans kaydı, düzeltme, paketleme
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .toggleable(vm.korist.hazirlayan, role = Role.Switch) { vm.korist.hazirlayanAyarla(it) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hazirlayan_benim), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.hazirlayan_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
                Switch(vm.korist.hazirlayan, null, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent, checkedThumbColor = Palette.OnAccent))
            }
            // EK3 X0: "Bu sonuç yanlış" düğmesi (hazırlayan modunda zaten görünür)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .toggleable(vm.korist.gelistiriciYardimi, role = Role.Switch) { vm.korist.gelistiriciYardimiAyarla(it) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.gelistirici_yardimi), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.gelistirici_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
                Switch(vm.korist.gelistiriciYardimi, null, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent, checkedThumbColor = Palette.OnAccent))
            }
            // Görev 7 §6.3
            SectionLabel(stringResource(R.string.cihaz_kontrolu))
            Text(stringResource(R.string.cihaz_kontrolu_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            TextButton(onClick = { vm.cihazKontroluAc() }, modifier = Modifier.heightIn(min = 48.dp).testTag(CIHAZ_KONTROLU_DUGMESI)) { Text(stringResource(R.string.cihaz_kontrolu)) }
            SectionLabel(stringResource(R.string.ayar_yardim))
            GruptanAcmaYardimi()
            YardimBaglantisi(vm) // GOREV-6 D4: kurulum ve güncelleme rehberi
            if (vm.korist.hazirlayan) HelpCard()
            ArkaPlanYardimi() // EK2 E4: Samsung pil yardımı
            SectionLabel(stringResource(R.string.ayar_gizlilik))
            PrivacyNote()
            SectionLabel(stringResource(R.string.ayar_hakkinda))
            Text(stringResource(R.string.ayar_surum, vm.surum), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            TextButton(onClick = { showCredits = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.lisanslar_yenilikler)) }
            Spacer(Modifier.height(16.dp))
        }
    }
}
