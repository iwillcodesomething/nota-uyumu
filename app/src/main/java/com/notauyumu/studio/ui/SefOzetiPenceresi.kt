package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notauyumu.core.SefOzeti
import com.notauyumu.studio.R

const val SEF_OZETI = "sef-ozeti"

/** Metin kaynaklarıyla şef özeti cümleleri (çekirdekte dil yok). */
private class AndroidSefMetinleri(private val ctx: android.content.Context) : SefOzeti.SefMetinleri {
    override fun baslik(eser: String, sonuc: Int) = ctx.getString(R.string.sef_ozeti_eser, eser, sonuc)
    override fun parti(ad: String, sonuc: Int, yuzde: Int) = ctx.getString(R.string.sef_ozeti_parti, ad, sonuc, yuzde)
    override fun zor(olculer: String) = ctx.getString(R.string.sef_ozeti_zor, olculer)
    override fun giris(sonuc: Int) = ctx.getString(R.string.sef_ozeti_giris, sonuc)
}

/**
 * V4 şef özeti: koristlerden gelen sonuç dosyaları eser eser, parti parti. Özet düz metin olarak paylaşılabilir;
 * dosyalar silinebilir (sorarak).
 */
@Composable
internal fun SefOzetiPenceresi(vm: AppViewModel) {
    val ctx = LocalContext.current
    val eserler = remember(vm.sefSonuclari) { SefOzeti.birlestir(vm.sefSonuclari) }
    val metinler = remember(ctx) { AndroidSefMetinleri(ctx) }
    val metin = remember(eserler) { eserler.joinToString("\n\n") { SefOzeti.metin(it, metinler) } }
    var silSorusu by rememberSaveable { mutableStateOf(false) }
    if (silSorusu) {
        AlertDialog(
            onDismissRequest = { silSorusu = false },
            title = { Text(stringResource(R.string.sef_ozeti_sil_soru, vm.sefSonuclari.size)) },
            confirmButton = { TextButton(onClick = { silSorusu = false; vm.sefSonuclariniSil() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sil), color = Palette.Miss) } },
            dismissButton = { TextButton(onClick = { silSorusu = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
            containerColor = Palette.SurfaceHigh,
        )
        return
    }
    AlertDialog(
        onDismissRequest = { vm.sefOzetiAcik = false },
        title = { Text(stringResource(R.string.sef_ozeti_baslik)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()).testTag(SEF_OZETI), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (e in eserler) {
                    Text(metinler.baslik(e.baslik, e.sonuc), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    for (p in e.partiler) {
                        val satir = buildString {
                            append(metinler.parti(p.ad, p.sonuc, kotlin.math.round(p.ortalama * 100).toInt()))
                            if (p.zorOlculer.isNotEmpty()) append(' ').append(metinler.zor(p.zorOlculer.joinToString(", ")))
                            if (p.girisUyarili > 0) append(' ').append(metinler.giris(p.girisUyarili))
                        }
                        Text(satir, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(stringResource(R.string.sef_ozeti_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                TextButton(onClick = { silSorusu = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sef_ozeti_temizle), color = Palette.Miss) }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.sefOzetiPaylas(metin) }, enabled = eserler.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sef_ozeti_paylas)) }
        },
        dismissButton = { TextButton(onClick = { vm.sefOzetiAcik = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kapat)) } },
        containerColor = Palette.SurfaceHigh,
    )
}
