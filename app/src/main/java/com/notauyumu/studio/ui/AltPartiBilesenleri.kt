package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notauyumu.core.AltParti
import com.notauyumu.core.AltPartiYolu
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.R
import com.notauyumu.studio.data.Library

/**
 * EK3 X3 (hazırlayan): eser ekranında "Alt partiler" bölümü. Bölünebilir her parti için "Tenor partisini ikiye böl";
 * bölünmüş partiler için alt partiler ve yolları, "Bölmeyi kaldır". Örnek eserde yok (eser dosyası yazılamaz).
 */
@Composable
fun AltPartiBolumu(vm: AppViewModel) {
    val piece = vm.piece ?: return
    if (piece.entry.isDemo || piece.yazili.fromRecording) return
    val adaylar = remember(piece.yazili) { AltParti.adaylar(piece.yazili) }
    val gruplar = remember(piece.yazili) { AltParti.gruplar(piece.yazili) }
    if (adaylar.isEmpty() && gruplar.isEmpty()) return
    SectionLabel(stringResource(R.string.alt_parti_baslik))
    val adlar = piece.yazili.lines.associate { it.id to it.name }
    gruplar.forEach { g ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.alt_parti_grup, adlar[g.hatlar[0]] ?: "", adlar[g.hatlar.getOrElse(1) { "" }] ?: "", yolKisa(g.yol)),
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { vm.altPartiBirlestir(g) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.alt_parti_birlestir)) }
        }
    }
    adaylar.forEach { a ->
        OutlinedButton(onClick = { vm.altPartiBolAdayi = a }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.alt_parti_bol, a.partName))
        }
    }
    vm.altPartiBolAdayi?.let { AltPartiBolDialog(vm, it) }
}

@Composable
private fun yolKisa(y: AltPartiYolu): String = stringResource(when (y) {
    AltPartiYolu.AKOR -> R.string.alt_parti_kisa_akor
    AltPartiYolu.SES -> R.string.alt_parti_kisa_ses
    AltPartiYolu.ORTAK -> R.string.alt_parti_kisa_ortak
})

/** "Tenor partisini ikiye böl": yol kendiliğinden seçili gelir (önerilen), hazırlayan değiştirebilir. (c) henüz yok. */
@Composable
private fun AltPartiBolDialog(vm: AppViewModel, a: AltParti.Aday) {
    var secili by remember(a) { mutableStateOf(a.oneri) }
    AlertDialog(
        onDismissRequest = { vm.altPartiBolAdayi = null },
        title = { Text(stringResource(R.string.alt_parti_bol, a.partName)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.alt_parti_bol_aciklama, a.partName), style = MaterialTheme.typography.bodyMedium)
                for (y in listOf(AltPartiYolu.AKOR, AltPartiYolu.SES, AltPartiYolu.ORTAK).filter { it in a.yollar }) {
                    val metin = stringResource(when (y) {
                        AltPartiYolu.AKOR -> R.string.alt_parti_yol_akor
                        AltPartiYolu.SES -> R.string.alt_parti_yol_ses
                        AltPartiYolu.ORTAK -> R.string.alt_parti_yol_ortak
                    }, a.partName) + if (y == a.oneri) ", " + stringResource(R.string.alt_parti_onerilen) else ""
                    YolSatiri(metin, secili == y, true) { secili = y }
                }
                // (c) Notada olmayan bölünme: kayıttan çıkarma X4'ün sesten nota çıkarma hattını bekliyor
                YolSatiri(stringResource(R.string.alt_parti_yol_kayittan), false, false) {}
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.altPartiBol(a.partName, secili) }, modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
            ) { Text(stringResource(R.string.alt_parti_bol_dugme)) }
        },
        dismissButton = { TextButton(onClick = { vm.altPartiBolAdayi = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

@Composable
private fun YolSatiri(metin: String, secili: Boolean, etkin: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = secili, enabled = etkin, role = Role.RadioButton, onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = secili, onClick = null, enabled = etkin)
        Spacer(Modifier.width(8.dp))
        Text(metin, style = MaterialTheme.typography.bodyLarge, color = if (etkin) Palette.Text else Palette.Muted)
    }
}

/**
 * EK3 X3 madde 2 ve 4: parti kaydı bölünmüş bir partiye benziyor. "Bu kayıt Tenor gibi; Tenor 1 mi, Tenor 2 mi?" Öneri
 * (notayla benzerlik) üstte ve vurgulu; son kararı hazırlayan verir.
 */
@Composable
fun AltPartiKaydiSorusuDialog(vm: AppViewModel, s: Library.AltPartiSorusu) {
    AlertDialog(
        onDismissRequest = vm::altPartiKaydiSorusuKapat,
        title = { Text(stringResource(R.string.alt_parti_kaydi_baslik, s.grupAdi)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.alt_parti_kaydi_metni, s.grupAdi), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                val oneriAdi = s.hatlar.firstOrNull { it.first == s.oneri }?.second
                Text(
                    when {
                        oneriAdi == null -> stringResource(R.string.alt_parti_kaydi_ayni)
                        s.benzerlik != null -> stringResource(R.string.alt_parti_kaydi_oneri, oneriAdi, s.benzerlik)
                        else -> stringResource(R.string.alt_parti_kaydi_oneri_yuzdesiz, oneriAdi)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                )
                // Önerilen önce, vurgulu
                s.hatlar.sortedBy { if (it.first == s.oneri) 0 else 1 }.forEach { (id, ad) ->
                    if (id == s.oneri) Button(
                        onClick = { vm.altPartiKaydiSec(id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
                    ) { Text(stringResource(R.string.alt_parti_kaydi_bu, ad)) }
                    else OutlinedButton(onClick = { vm.altPartiKaydiSec(id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.alt_parti_kaydi_bu, ad))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = vm::altPartiKaydiSorusuKapat, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/**
 * EK3 X3 madde 5 (korist): kayıtlı partisi bölünmüş bir partiye düştü ve iki alt parti farklı. Bir kez sorulur; seçim
 * kayıtlı parti olur (S1…B2) ve sonraki eserlerde de geçerlidir.
 */
@Composable
fun AltPartiSecimDialog(vm: AppViewModel, hatlar: List<VoiceLine>) {
    val ad = hatlar.first().partName
    AlertDialog(
        onDismissRequest = { vm.altPartiSecildi(null) },
        title = { Text(stringResource(R.string.alt_parti_secim_baslik, ad)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.alt_parti_secim_metni, ad), style = MaterialTheme.typography.bodyLarge)
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    hatlar.forEach { l -> Secenek(l.name, l.id == vm.lineId, Modifier.fillMaxWidth()) { vm.altPartiSecildi(l) } }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { vm.altPartiSecildi(null) }) { Text(stringResource(R.string.kapat)) } },
        containerColor = Palette.SurfaceHigh,
    )
}
