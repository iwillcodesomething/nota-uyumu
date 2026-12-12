package com.notauyumu.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.R

/** Parti kodunun ekrandaki adı ("B1" → "Bas 1"); bilinmeyen ya da "?" → "Bilmiyorum". */
fun partiAdiKaynagi(kod: String?): Int = when (kod) {
    "S1" -> R.string.parti_S1; "S2" -> R.string.parti_S2; "A1" -> R.string.parti_A1; "A2" -> R.string.parti_A2
    "T1" -> R.string.parti_T1; "T2" -> R.string.parti_T2; "B1" -> R.string.parti_B1; "B2" -> R.string.parti_B2
    else -> R.string.parti_bilmiyorum
}

@Composable
fun partiKodAdi(kod: String?): String = stringResource(partiAdiKaynagi(kod))

/** Tek bir seçenek: en az 48 dp, seçim renkle birlikte işaretle de görünür (renge bağlı değil). */
@Composable
internal fun Secenek(ad: String, secili: Boolean, modifier: Modifier = Modifier, yuvarlak: Boolean = false, onClick: () -> Unit) {
    val sekil = if (yuvarlak) RoundedCornerShape(24.dp) else MaterialTheme.shapes.small
    Row(
        modifier.heightIn(min = 48.dp).clip(sekil)
            .background(if (secili) Palette.Accent else Palette.Surface)
            .border(1.5.dp, if (secili) Palette.Accent else Palette.Line, sekil)
            .selectable(selected = secili, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (secili) { Icon(Icons.Filled.Check, null, tint = Palette.OnAccent, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(ad, style = MaterialTheme.typography.titleMedium, color = if (secili) Palette.OnAccent else Palette.Text, textAlign = TextAlign.Center)
    }
}

/** "Partin ne?" seçenekleri: Soprano 1/2, Alto 1/2, Tenor 1/2, Bas 1/2 iki sütunda, altta Bilmiyorum. */
@Composable
fun PartiIzgarasi(secili: String?, modifier: Modifier = Modifier, onSec: (String) -> Unit) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KoristDurumu.SECENEKLER.dropLast(1).chunked(2).forEach { ikili ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ikili.forEach { k -> Secenek(partiKodAdi(k), k == secili, Modifier.weight(1f)) { onSec(k) } }
            }
        }
        Secenek(partiKodAdi(KoristDurumu.BILMIYORUM), secili == KoristDurumu.BILMIYORUM, Modifier.fillMaxWidth()) { onSec(KoristDurumu.BILMIYORUM) }
    }
}

/** Görev 6 D2: eser ekranında parti kartları yerine kompakt seçici (satır satır akan yuvarlak seçenekler). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KompaktPartiSecici(sesler: List<VoiceLine>, seciliId: String?, onSec: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sesler.forEach { l -> Secenek(l.name, l.id == seciliId, yuvarlak = true) { onSec(l.id) } }
    }
}

/** Eser ekranındaki parti sorusu: "Partin ne?" (hiç sorulmadı) ya da "Hangi partiyi çalışacaksın?" (eserde yok). */
@Composable
fun PartiSorusuDialog(vm: AppViewModel, soru: PartiSorusu) {
    val piece = vm.piece ?: return
    AlertDialog(
        onDismissRequest = { vm.partiSorusunuKapat(null) },
        title = { Text(stringResource(if (soru == PartiSorusu.GENEL) R.string.parti_soru else R.string.parti_yok_baslik)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (soru == PartiSorusu.GENEL) {
                    Text(stringResource(R.string.parti_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    PartiIzgarasi(null) { vm.partiSecildi(it) }
                } else {
                    Text(stringResource(R.string.parti_yok_metni, partiKodAdi(vm.korist.parti)), style = MaterialTheme.typography.bodyLarge)
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        piece.score.voices.forEach { l -> Secenek(l.name, false, Modifier.fillMaxWidth()) { vm.partiSorusunuKapat(l.id) } }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { vm.partiSorusunuKapat(null) }) { Text(stringResource(R.string.kapat)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/**
 * Görev 6 D3: ilk açılış rehberi. İki görsel, kendi örnek eserimizle (Isınma Korali) çizilir: koro grubundaki dosya
 * ve "Birlikte aç" listesinde Nota Uyumu. Görseller süs; ekran okuyucu yalnız altındaki cümleyi okur.
 */
@Composable
fun IlkAcilisRehberi() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.rehber_baslik), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.rehber_metin), style = MaterialTheme.typography.bodyLarge)
        Gorsel {
            Text(stringResource(R.string.rehber_grup), style = MaterialTheme.typography.labelLarge, color = Palette.Muted)
            Spacer(Modifier.size(8.dp))
            Box {
                Column(Modifier.fillMaxWidth(0.85f).clip(MaterialTheme.shapes.small).background(Palette.Surface).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.rehber_sef), style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                    Row(Modifier.fillMaxWidth().border(1.dp, Palette.Line, MaterialTheme.shapes.small).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Description, null, tint = Palette.Accent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(stringResource(R.string.rehber_dosya), style = MaterialTheme.typography.labelLarge)
                            Text(stringResource(R.string.rehber_dosya_alt), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                        }
                    }
                    Text(stringResource(R.string.rehber_mesaj), style = MaterialTheme.typography.bodyMedium)
                }
                Dokunus(Modifier.align(Alignment.CenterEnd))
            }
        }
        Text(stringResource(R.string.rehber_adim1), style = MaterialTheme.typography.bodyLarge)
        Gorsel {
            Text(stringResource(R.string.rehber_birlikte_ac), style = MaterialTheme.typography.labelLarge, color = Palette.Muted)
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Uygulama(stringResource(R.string.app_name), vurgulu = true)
                Uygulama(stringResource(R.string.rehber_dosyalar), vurgulu = false)
            }
        }
        Text(stringResource(R.string.rehber_adim2), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * K-108 (B): ilk kullanımda üç adımlık kısa tanıtım. Kitaplıkta eserlerin altında durur (akışı kapatmaz, hiçbir
 * dokunuşu engellemez); "Anladım" ile bir kez kapanır. Düğme 48 dp dokunma alanında.
 */
@Composable
fun TanitimKarti(kapat: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.SurfaceHigh)
            .border(1.dp, Palette.Line, MaterialTheme.shapes.medium).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.tanitim_baslik), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.tanitim_adim1), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.tanitim_adim2), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.tanitim_adim3), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = kapat, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.tanitim_anladim), color = Palette.Accent)
        }
    }
}

@Composable
private fun Gorsel(icerik: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.SurfaceHigh)
            .border(1.dp, Palette.Line, MaterialTheme.shapes.medium).padding(12.dp)
            .clearAndSetSemantics { },
    ) { icerik() }
}

@Composable
private fun Uygulama(ad: String, vurgulu: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.medium).background(if (vurgulu) Palette.Accent else Palette.Line), contentAlignment = Alignment.Center) {
                if (vurgulu) Text(ad.take(1), style = MaterialTheme.typography.titleLarge, color = Palette.OnAccent)
            }
            if (vurgulu) Dokunus(Modifier.align(Alignment.BottomEnd))
        }
        Text(ad, style = MaterialTheme.typography.labelMedium)
    }
}

/** Parmağın değdiği yer. */
@Composable
private fun Dokunus(modifier: Modifier) {
    Box(modifier.size(28.dp).clip(CircleShape).background(Palette.Near.copy(alpha = 0.3f)).border(3.dp, Palette.Near, CircleShape))
}

