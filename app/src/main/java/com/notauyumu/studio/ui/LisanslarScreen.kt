package com.notauyumu.studio.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.notauyumu.studio.R
import org.json.JSONObject

/**
 * GOREV-7 B1: Hakkında → Lisanslar. Bütün üçüncü taraf bileşenler ve lisansları, lisans metinleri (assets/lisans),
 * Basic Pitch NOTICE'ı ve bu sürümün kaynak kodu bağlantısı (AGPL). Veri `assets/lisans/bilesenler.json`'dan gelir;
 * `scripts/lisans_uret.py` üretir, web oynatıcının Lisanslar penceresi de aynı dosyayı okur.
 * Uygulama internete bağlanmaz: kaynak bağlantısı yalnız dış tarayıcıda açılır (LocalUriHandler), adres seçilebilir metin.
 */
internal data class LisansBileseni(
    val ad: String, val sahip: String?, val lisans: String, val url: String, val aciklama: String?, val surum: String?,
    val paketSayisi: Int, val metin: String?, val notice: String?,
)

internal data class LisansVerisi(val kaynak: String, val agplMetni: String, val gruplar: List<Pair<String, List<LisansBileseni>>>)

/** Depo adresi; asıl değer bilesenler.json'daki "kaynak" (yedek olarak burada da durur). */
private const val KAYNAK = "https://github.com/iwillcodesomething/nota-uyumu"

internal fun lisansVerisiOku(context: Context): LisansVerisi {
    val j = JSONObject(context.assets.open("lisans/bilesenler.json").bufferedReader().use { it.readText() })
    val metinler = j.getJSONObject("lisans_metinleri")
    val gruplar = (0 until j.getJSONArray("gruplar").length()).map { gi ->
        val g = j.getJSONArray("gruplar").getJSONObject(gi)
        val b = g.getJSONArray("bilesenler")
        g.getString("id") to (0 until b.length()).map { i ->
            val o = b.getJSONObject(i)
            fun s(k: String) = o.optString(k).takeIf { it.isNotEmpty() }
            LisansBileseni(
                ad = o.getString("ad"), sahip = s("sahip"), lisans = o.getString("lisans"), url = o.getString("url"),
                aciklama = s("aciklama"), surum = s("surum"), paketSayisi = o.optJSONArray("paketler")?.length() ?: 0,
                // Android yalnız kendi varlıklarındaki metinleri gösterir; web paketlerinin metni web penceresinde
                metin = s("metin")?.let { metinler.optString(it) }?.takeIf { it.isNotEmpty() }, notice = s("notice"),
            )
        }
    }
    return LisansVerisi(j.optString("kaynak", KAYNAK), metinler.getString("AGPL-3.0"), gruplar)
}

/** Yayımlanan sürümün etiketi (CI KAYNAK_ETIKETI, yerelde main): kaynak kodu bağlantısı bu etikete gider. */
internal fun kaynakAdresi(kaynak: String, etiket: String) = "$kaynak/tree/$etiket"

@Composable
fun LisanslarEkrani(surum: String, onYenilikler: () -> Unit, onSorunBildir: () -> Unit, onKapat: () -> Unit) {
    Dialog(onDismissRequest = onKapat, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LisanslarIcerik(surum, onYenilikler, onSorunBildir, onKapat)
    }
}

@Composable
internal fun LisanslarIcerik(surum: String, onYenilikler: () -> Unit, onSorunBildir: () -> Unit, onKapat: () -> Unit) {
    val context = LocalContext.current
    val veri = remember(context) { runCatching { lisansVerisiOku(context) }.getOrNull() }
    val etiket = stringResource(R.string.kaynak_etiketi)
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize().background(Palette.Ink)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onKapat) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Text(stringResource(R.string.lisanslar_baslik), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            item {
                Text(stringResource(R.string.ayar_surum, surum), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                Text(stringResource(R.string.lisanslar_giris), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                val adres = kaynakAdresi(veri?.kaynak ?: KAYNAK, etiket)
                TextButton(onClick = { runCatching { uri.openUri(adres) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.lisanslar_kaynak_bag, etiket))
                }
                SelectionContainer { Text(adres, style = MaterialTheme.typography.bodySmall, color = Palette.Muted) }
                Text(stringResource(R.string.lisanslar_kaynak_not), style = MaterialTheme.typography.bodySmall, color = Palette.Muted, modifier = Modifier.padding(top = 4.dp))
                if (veri != null) AcilirMetin(stringResource(R.string.lisanslar_agpl_metni), veri.agplMetni)
            }
            if (veri == null) item { Text(stringResource(R.string.lisanslar_okunamadi), modifier = Modifier.padding(top = 16.dp)) }
            veri?.gruplar?.filter { it.second.isNotEmpty() }?.forEach { (id, bilesenler) ->
                item(key = "g-$id") {
                    SectionLabel(stringResource(grupBasligi(id)))
                    if (id == "gelistirme") Text(stringResource(R.string.lisanslar_gelistirme_not), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
                items(bilesenler, key = { "$id-${it.ad}" }) { b -> BilesenSatiri(b) }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onKapat(); onYenilikler() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.yenilikler)) }
                    TextButton(onClick = { onKapat(); onSorunBildir() }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.sorun_bildir)) }
                }
            }
        }
    }
}

private fun grupBasligi(id: String) = when (id) {
    "uygulama" -> R.string.lisanslar_grup_uygulama
    "web" -> R.string.lisanslar_grup_web
    else -> R.string.lisanslar_grup_gelistirme
}

@Composable
private fun BilesenSatiri(b: LisansBileseni) {
    var acik by rememberSaveable(b.ad) { mutableStateOf(false) }
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val durum = stringResource(if (acik) R.string.lisanslar_acik else R.string.lisanslar_kapali)
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = Palette.Line)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { acik = !acik }
                .semantics { stateDescription = durum }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.lisanslar_ozet, b.ad, b.lisans), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (acik) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = Palette.Muted)
        }
        if (acik) {
            b.aciklama?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            val ek = listOfNotNull(b.sahip, b.surum, if (b.paketSayisi > 0) stringResource(R.string.lisanslar_paket_sayisi, b.paketSayisi) else null)
            if (ek.isNotEmpty()) Text(ek.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Palette.Muted, modifier = Modifier.padding(top = 4.dp))
            if (b.url.startsWith("https://")) {
                TextButton(onClick = { runCatching { uri.openUri(b.url) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.lisanslar_proje_sayfasi, b.ad))
                }
            }
            b.metin?.let { MetinBolumu(stringResource(R.string.lisanslar_metni), varlikOku(context, it)) }
            b.notice?.let { MetinBolumu(stringResource(R.string.lisanslar_notice), varlikOku(context, it)) }
        }
    }
}

@Composable
private fun varlikOku(context: Context, yol: String): String {
    val okunamadi = stringResource(R.string.lisanslar_okunamadi)
    return remember(yol) { runCatching { context.assets.open(yol).bufferedReader().use { it.readText() } }.getOrDefault(okunamadi) }
}

@Composable
private fun MetinBolumu(baslik: String, metin: String) {
    Text(baslik, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
    SelectionContainer { Text(metin, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 4.dp)) }
}

/** AGPL metni gibi uzun bir metni açılır bölümde gösterir. */
@Composable
private fun AcilirMetin(baslik: String, yol: String) {
    var acik by rememberSaveable(yol) { mutableStateOf(false) }
    val context = LocalContext.current
    val durum = stringResource(if (acik) R.string.lisanslar_acik else R.string.lisanslar_kapali)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { acik = !acik }
            .semantics { stateDescription = durum },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(baslik, style = MaterialTheme.typography.titleMedium, color = Palette.Accent, modifier = Modifier.weight(1f))
        Icon(if (acik) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = Palette.Muted)
    }
    if (acik) SelectionContainer { Text(varlikOku(context, yol), style = MaterialTheme.typography.bodySmall) }
}
