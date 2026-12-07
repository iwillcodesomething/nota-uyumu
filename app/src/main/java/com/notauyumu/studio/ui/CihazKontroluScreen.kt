package com.notauyumu.studio.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.withFrameNanos
import androidx.core.content.ContextCompat
import com.notauyumu.core.CihazKontrolu
import com.notauyumu.studio.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

const val CIHAZ_ADIM = "cihaz-adim"
const val CIHAZ_BASLAT = "cihaz-baslat"
const val CIHAZ_SONRAKI = "cihaz-sonraki"
const val CIHAZ_ATLA = "cihaz-atla"
const val CIHAZ_SONUC = "cihaz-sonuc"
const val CIHAZ_RAPOR = "cihaz-rapor"
const val CIHAZ_PAYLAS = "cihaz-paylas"

/** Görev 7 §6.3: Ayarlar → "Cihaz kontrolü". Adım adım ölçüm; sonunda JSON ve okunur özet paylaşılır. */
@Composable
fun CihazKontroluScreen(vm: AppViewModel) {
    val d = vm.cihazKontrolu ?: return
    CihazKontroluIcerik(d, geri = vm::back, paylas = vm::cihazRaporunuPaylas) { vm.message = it }
}

@Composable
internal fun CihazKontroluIcerik(d: CihazKontroluDurumu, geri: () -> Unit, paylas: () -> Unit, mesaj: (String) -> Unit) {
    val context = LocalContext.current
    val ozetle: (CihazKontrolu.Rapor) -> String = { r -> adimOzeti(d.adim, r, context.getString(R.string.cihaz_kayit_alindi)) }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) d.baslat(ozetle) else mesaj(context.getString(R.string.mikrofon_izni_olcum))
    }
    fun baslat() {
        val mikrofonlu = d.adim == CihazAdim.SESSIZ || d.adim == CihazAdim.SESLI || d.adim == CihazAdim.GECIKME
        if (mikrofonlu && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) izin.launch(Manifest.permission.RECORD_AUDIO)
        else d.baslat(ozetle)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = geri) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Text(stringResource(R.string.cihaz_kontrolu), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        }
        LinearProgressIndicator(
            progress = { (d.sira + 1f) / d.adimlar.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            color = Palette.Accent,
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.cihaz_adim_sayaci, d.sira + 1, d.adimlar.size),
                style = MaterialTheme.typography.labelLarge, color = Palette.Muted, modifier = Modifier.testTag(CIHAZ_ADIM),
            )
            Text(stringResource(adimBasligi(d.adim)), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(adimAciklamasi(d.adim)), style = MaterialTheme.typography.bodyLarge)
            d.uyari?.let { Text(stringResource(R.string.cihaz_yapilamadi, it), color = Palette.Muted, style = MaterialTheme.typography.bodyMedium) }
            if (d.calisiyor) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.padding(end = 12.dp), color = Palette.Accent)
                Text(stringResource(R.string.cihaz_olculuyor))
            }
            if (d.adim == CihazAdim.EKRAN && d.sonMetin == null) EkranOlcumu { d.ekranSonucu(it, ozetle) }
            d.sonMetin?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag(CIHAZ_SONUC).semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (d.adim == CihazAdim.RAPOR) Text(d.ozet(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag(CIHAZ_RAPOR))
        }
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val dugme = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            val renk = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent)
            when {
                d.adim == CihazAdim.RAPOR -> {
                    Button(onClick = paylas, modifier = dugme.testTag(CIHAZ_PAYLAS), shape = MaterialTheme.shapes.small, colors = renk) {
                        Text(stringResource(R.string.cihaz_paylas), style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(onClick = geri, modifier = dugme, shape = MaterialTheme.shapes.small) { Text(stringResource(R.string.cihaz_bitir)) }
                }
                d.sonMetin != null || d.adim == CihazAdim.GIRIS -> Button(
                    onClick = { if (d.adim == CihazAdim.GIRIS) d.baslat(ozetle) else d.sonraki() },
                    modifier = dugme.testTag(CIHAZ_SONRAKI), shape = MaterialTheme.shapes.small, colors = renk,
                ) { Text(stringResource(if (d.adim == CihazAdim.GIRIS) R.string.cihaz_basla else R.string.cihaz_sonraki), style = MaterialTheme.typography.labelLarge) }
                d.adim != CihazAdim.EKRAN -> Button(
                    onClick = ::baslat, enabled = !d.calisiyor, modifier = dugme.testTag(CIHAZ_BASLAT), shape = MaterialTheme.shapes.small, colors = renk,
                ) { Text(stringResource(R.string.cihaz_olc), style = MaterialTheme.typography.labelLarge) }
            }
            if (d.adim != CihazAdim.GIRIS && d.adim != CihazAdim.RAPOR && d.sonMetin == null)
                TextButton(onClick = { d.atla(context.getString(R.string.cihaz_atlandi)) }, enabled = !d.calisiyor, modifier = Modifier.heightIn(min = 48.dp).testTag(CIHAZ_ATLA)) {
                    Text(stringResource(R.string.cihaz_atla))
                }
        }
    }
}

/** Ekran adımı: bir listeyi 3 sn kaydırır ve her karenin süresini toplar. */
@Composable
private fun EkranOlcumu(bitti: (List<Double>) -> Unit) {
    val liste = rememberLazyListState()
    var basladi by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        basladi = true
        val araliklar = ArrayList<Double>()
        coroutineScope {
            val kaydir = launch { liste.animateScrollBy(6000f, tween(3000, easing = LinearEasing)) }
            var once = withFrameNanos { it }
            while (kaydir.isActive) {
                val simdi = withFrameNanos { it }
                araliklar += (simdi - once) / 1e6
                once = simdi
            }
        }
        bitti(araliklar)
    }
    LazyColumn(Modifier.fillMaxWidth().height(240.dp), state = liste) {
        items(200) { i -> Text(stringResource(R.string.cihaz_ekran_satiri, i + 1), Modifier.padding(vertical = 10.dp)) }
    }
    if (!basladi) Spacer(Modifier.height(1.dp))
}

private fun adimBasligi(a: CihazAdim) = when (a) {
    CihazAdim.GIRIS -> R.string.cihaz_giris_baslik
    CihazAdim.SESSIZ -> R.string.cihaz_sessiz_baslik
    CihazAdim.SESLI -> R.string.cihaz_sesli_baslik
    CihazAdim.GECIKME -> R.string.cihaz_gecikme_baslik
    CihazAdim.CIKIS -> R.string.cihaz_cikis_baslik
    CihazAdim.DINLE -> R.string.cihaz_dinle_baslik
    CihazAdim.OMR -> R.string.cihaz_omr_baslik
    CihazAdim.EKRAN -> R.string.cihaz_ekran_baslik
    CihazAdim.RAPOR -> R.string.cihaz_rapor_baslik
}

private fun adimAciklamasi(a: CihazAdim) = when (a) {
    CihazAdim.GIRIS -> R.string.cihaz_giris_aciklama
    CihazAdim.SESSIZ -> R.string.cihaz_sessiz_aciklama
    CihazAdim.SESLI -> R.string.cihaz_sesli_aciklama
    CihazAdim.GECIKME -> R.string.cihaz_gecikme_aciklama
    CihazAdim.CIKIS -> R.string.cihaz_cikis_aciklama
    CihazAdim.DINLE -> R.string.cihaz_dinle_aciklama
    CihazAdim.OMR -> R.string.cihaz_omr_aciklama
    CihazAdim.EKRAN -> R.string.cihaz_ekran_aciklama
    CihazAdim.RAPOR -> R.string.cihaz_rapor_aciklama
}

/** Adımın sonucu: özetin o adıma ait satırları (özetle aynı metin). Sessiz adımın sonucu bir sonraki adımda hesaplanır. */
internal fun adimOzeti(adim: CihazAdim, r: CihazKontrolu.Rapor, yedek: String): String {
    val onekler = when (adim) {
        CihazAdim.SESLI -> listOf("Mikrofon")
        CihazAdim.GECIKME -> listOf("Hoparlör")
        CihazAdim.CIKIS -> listOf("Kulaklık")
        CihazAdim.DINLE -> listOf("Dinle")
        CihazAdim.OMR -> listOf("Isınma")
        CihazAdim.EKRAN -> listOf("Ekran", "Kaydırma")
        else -> emptyList()
    }
    return CihazKontrolu.ozet(r).lines().filter { l -> onekler.any { l.startsWith(it) } }.joinToString("\n").ifEmpty { yedek }
}
