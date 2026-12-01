package com.notauyumu.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.notauyumu.core.Form
import com.notauyumu.core.FormDuzenleyici
import com.notauyumu.core.FormDuzenleyici.Isaret
import com.notauyumu.core.FormDuzenleyici.SorunTuru
import com.notauyumu.core.FormMetinleri
import com.notauyumu.studio.R

/**
 * Form düzenleyici (Görev 3 A.3): okunan tekrar ve dönüş işaretleri sade metinle ve çalınma sırasıyla gösterilir;
 * kullanıcı ölçüye dokunup işaretleri ekler ya da kaldırır. Tutarsız form kaydedilmez; sorun ölçüsüyle yazılır.
 */
@Composable
fun FormScreen(vm: AppViewModel) {
    val d = vm.formDuzen ?: return
    val f = d.form
    val et = d.etiketler
    val sorunlar = d.sorunlar
    val metinler = formMetinleri()
    val sorunMetinleri = sorunlar.map { sorunMetni(it, et) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Text(stringResource(R.string.formu_duzelt), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = { vm.formGeriAl() }, enabled = d.undo.isNotEmpty()) { Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.geri_al)) }
            Button(
                onClick = { vm.formuKapat(kaydet = true) }, enabled = d.dirty && sorunlar.isEmpty(), shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
                modifier = Modifier.padding(end = 8.dp),
            ) { Text(stringResource(R.string.kaydet)) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    Text(f.metin(et, metinler), style = MaterialTheme.typography.titleMedium, color = Palette.Accent)
                    Text(stringResource(R.string.form_ipucu), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    if (f.kaynak == Form.KAYNAK_KULLANICI) Text(stringResource(R.string.form_sen_duzelttin), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    Text(stringResource(R.string.form_calma_sirasi), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
                    Text(FormDuzenleyici.yolMetni(d.calmaSirasi, et), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.form_calma_sirasi_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    if (f.dsOlcu != null || f.dcOlcu != null) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(f.donusteTekrar == true, role = Role.Switch) { v -> vm.formDegistir { FormDuzenleyici.donusteTekrar(it, v) } }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.form_donuste_tekrar), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(f.donusteTekrar == true, null, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent, checkedThumbColor = Palette.OnAccent))
                        }
                        Text(stringResource(R.string.form_donuste_tekrar_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    }
                    if (sorunlar.isNotEmpty()) {
                        Text(stringResource(R.string.form_sorunlar), style = MaterialTheme.typography.titleMedium, color = Palette.Miss, modifier = Modifier.padding(top = 8.dp))
                        sorunMetinleri.forEach { s -> Text(s, style = MaterialTheme.typography.bodyMedium, color = Palette.Miss) }
                    }
                    Text(stringResource(R.string.form_olcu_sec), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.padding(top = 8.dp))
                }
                HorizontalDivider(color = Palette.Line)
            }
            itemsIndexed(et, key = { i, _ -> i }) { i, etiket ->
                val olcu = i + 1
                val isaretler = olcuIsaretleri(f, olcu)
                val ozet = if (isaretler.isEmpty()) stringResource(R.string.form_isaret_yok) else isaretler.joinToString(", ")
                val sec = d.secili == olcu
                val aciklama = stringResource(R.string.form_olcu_aciklama, etiket, ozet)
                Column {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .background(if (sec) Palette.Accent.copy(alpha = 0.12f) else Palette.Ink)
                            .selectable(selected = sec, role = Role.Button) { d.secili = if (sec) null else olcu }
                            .clearAndSetSemantics { contentDescription = aciklama }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.pratik_olcu, etiket), style = MaterialTheme.typography.bodyLarge, color = if (sec) Palette.Accent else Palette.Text)
                        Spacer(Modifier.width(12.dp))
                        Text(ozet, style = MaterialTheme.typography.bodyMedium, color = if (isaretler.isEmpty()) Palette.Muted else Palette.Text, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    }
                    HorizontalDivider(color = Palette.Line)
                }
            }
        }
        val secili = d.secili
        if (secili != null && secili in 1..et.size) OlcuPaneli(vm, f, secili, et[secili - 1])
    }

    if (d.cikisSor) AlertDialog(
        onDismissRequest = { d.cikisSor = false },
        title = { Text(stringResource(R.string.form_kaydet_baslik)) },
        text = {
            Text(if (sorunlar.isEmpty()) stringResource(R.string.duzeltme_kaydet_metni) else (listOf(stringResource(R.string.form_sorunlar)) + sorunMetinleri).joinToString("\n"))
        },
        confirmButton = {
            if (sorunlar.isEmpty()) TextButton(onClick = { vm.formuKapat(kaydet = true) }) { Text(stringResource(R.string.kaydet), color = Palette.Accent) }
            else TextButton(onClick = { d.cikisSor = false }) { Text(stringResource(R.string.formu_duzelt), color = Palette.Accent) }
        },
        dismissButton = { TextButton(onClick = { vm.formuKapat(kaydet = false) }) { Text(stringResource(R.string.kaydetme), color = Palette.Miss) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/** Seçili ölçünün işaretleri: her işaret açılıp kapanan bir düğme, dolap numarası tek seçim. */
@Composable
private fun OlcuPaneli(vm: AppViewModel, f: Form, olcu: Int, etiket: String) {
    Column(
        Modifier.fillMaxWidth().heightIn(max = 360.dp).background(Palette.SurfaceHigh).verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.form_secili_olcu, etiket), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        isaretSirasi.chunked(2).forEach { ikili ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                ikili.forEach { (isaret, ad) ->
                    val acik = FormDuzenleyici.var_(f, isaret, olcu)
                    Secim(stringResource(ad), acik, Role.Checkbox) { vm.formDegistir { FormDuzenleyici.ayarla(it, isaret, olcu, !acik) } }
                }
            }
        }
        Text(stringResource(R.string.form_dolap), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            val no = f.dolaplar[olcu]
            Secim(stringResource(R.string.form_dolap_yok), no == null, Role.RadioButton, stringResource(R.string.form_dolap_yok_aciklama)) { vm.formDegistir { FormDuzenleyici.dolap(it, olcu, null) } }
            for (n in 1..3) Secim("$n", no == n, Role.RadioButton, stringResource(R.string.form_dolap_no, n)) { vm.formDegistir { FormDuzenleyici.dolap(it, olcu, n) } }
        }
    }
}

private val isaretSirasi = listOf(
    Isaret.TEKRAR_BAS to R.string.form_tekrar_basi, Isaret.TEKRAR_SON to R.string.form_tekrar_sonu,
    Isaret.SEGNO to R.string.form_segno, Isaret.DS to R.string.form_ds,
    Isaret.DC to R.string.form_dc, Isaret.FINE to R.string.form_fine,
    Isaret.CODAYA_GIT to R.string.form_codaya_git, Isaret.CODA to R.string.form_coda,
)

@Composable
private fun RowScope.Secim(etiket: String, secili: Boolean, rol: Role, aciklama: String? = null, onClick: () -> Unit) {
    Text(
        etiket, style = MaterialTheme.typography.labelLarge, color = if (secili) Palette.OnAccent else Palette.Text, textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
            .background(if (secili) Palette.Accent else Palette.Surface)
            .border(1.dp, if (secili) Palette.Accent else Palette.Line, MaterialTheme.shapes.small)
            .let { m -> if (rol == Role.RadioButton) m.selectable(selected = secili, role = rol, onClick = onClick) else m.toggleable(secili, role = rol) { onClick() } }
            .let { m -> if (aciklama != null) m.semantics { contentDescription = aciklama } else m }
            .padding(horizontal = 6.dp, vertical = 14.dp),
    )
}

/** Bir ölçüdeki işaretlerin adları (liste satırı için). */
@Composable
private fun olcuIsaretleri(f: Form, olcu: Int): List<String> {
    val out = ArrayList<String>()
    for ((isaret, ad) in isaretSirasi) if (FormDuzenleyici.var_(f, isaret, olcu)) out += stringResource(ad)
    f.dolaplar[olcu]?.let { out += stringResource(R.string.form_dolap_no, it) }
    return out
}

/** Form metni kalıpları strings.xml'den (çekirdek Form.metin bunlarla kurar). */
@Composable
fun formMetinleri(): FormMetinleri = FormMetinleri(
    tekrarYok = stringResource(R.string.form_metin_tekrar_yok),
    kez = stringResource(R.string.form_metin_kez),
    dolap = stringResource(R.string.form_metin_dolap),
    ds = stringResource(R.string.form_metin_ds),
    dc = stringResource(R.string.form_metin_dc),
    alCoda = stringResource(R.string.form_metin_al_coda),
    alFine = stringResource(R.string.form_metin_al_fine),
    donusteTekrarli = stringResource(R.string.form_metin_donuste),
    ayirici = stringResource(R.string.form_metin_ayirici),
)

@Composable
private fun sorunMetni(s: FormDuzenleyici.Sorun, et: List<String>): String = stringResource(sorunKaynagi(s.tur), et.getOrNull(s.olcu - 1) ?: "${s.olcu}")

private fun sorunKaynagi(t: SorunTuru): Int = when (t) {
    SorunTuru.OLCU_DISI -> R.string.form_sorun_olcu_disi
    SorunTuru.TEKRAR_SONU_YOK -> R.string.form_sorun_tekrar_sonu_yok
    SorunTuru.DOLAP_TEKRARSIZ -> R.string.form_sorun_dolap_tekrarsiz
    SorunTuru.DS_SEGNOSUZ -> R.string.form_sorun_ds_segnosuz
    SorunTuru.DS_VE_DC -> R.string.form_sorun_ds_ve_dc
    SorunTuru.CODAYA_GIT_CODASIZ -> R.string.form_sorun_codaya_git_codasiz
    SorunTuru.CODA_ONCE -> R.string.form_sorun_coda_once
    SorunTuru.DONUS_YOK -> R.string.form_sorun_donus_yok
    SorunTuru.SEGNO_SONRA -> R.string.form_sorun_segno_sonra
}
