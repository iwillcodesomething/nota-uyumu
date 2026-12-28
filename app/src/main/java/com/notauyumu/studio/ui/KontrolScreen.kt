package com.notauyumu.studio.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import com.notauyumu.core.kontrol.NotaDurumu
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KaynakTuru
import com.notauyumu.studio.R
import java.text.DateFormat
import java.util.Date
import java.util.Locale

const val NAV_CALIS = "nav-calis"
const val NAV_KONTROL = "nav-kontrol"
const val KONTROL_DOSYADAN = "kontrol-dosyadan"
const val KONTROL_KAYDET = "kontrol-kaydet"
const val KONTROL_OZET = "kontrol-ozet"
const val KONTROL_PORTE = "kontrol-porte"
const val KONTROL_SATIR = "kontrol-satir"
const val KONTROL_MENU = "kontrol-menu"
const val KONTROL_HEDEF = "kontrol-hedef"
const val KONTROL_CALIS = "kontrol-calis"
const val KONTROL_SEC = "kontrol-sec"
const val KONTROL_ONCE_SONRA = "kontrol-once-sonra"
const val KONTROL_ZAMAN = "kontrol-zaman"
const val KONTROL_KAPSAM_NOTU = "kontrol-kapsam-notu"
const val KONTROL_ESLIK_ILETI = "kontrol-eslik-ileti"
const val KONTROL_DENEYSEL_ETIKET = "kontrol-deneysel-etiket"
const val KONTROL_MUTLAK = "kontrol-mutlak"
const val KONTROL_KAYMA = "kontrol-kayma"
const val ESER_KONTROL = "eser-kontrol"
const val ESER_BOLUM_YENIDEN = "eser-bolum-yeniden"

/** Alt gezinme: "Çalış" (kitaplık ve eser) ve "Kontrol". Yalnız bu iki üst düzey ekranda görünür; öbür ekranlar eskisi gibi tam ekran. */
@Composable
fun AltGezinme(vm: AppViewModel) {
    val s = vm.screen
    if (s != Screen.Library && s != Screen.Kontrol) return
    if (s == Screen.Library && vm.korist.partiSorulmadi) return
    NavigationBar(containerColor = Palette.Surface) {
        val renk = NavigationBarItemDefaults.colors(
            selectedIconColor = Palette.OnAccent, selectedTextColor = Palette.Accent, indicatorColor = Palette.Accent,
            unselectedIconColor = Palette.Muted, unselectedTextColor = Palette.Muted,
        )
        NavigationBarItem(
            selected = s == Screen.Library, onClick = { if (s != Screen.Library) vm.kontrolSekmesindenCik() },
            icon = { Icon(Icons.Outlined.MusicNote, null) }, label = { Text(stringResource(R.string.nav_calis)) },
            colors = renk, modifier = Modifier.testTag(NAV_CALIS),
        )
        NavigationBarItem(
            selected = s == Screen.Kontrol, onClick = { if (s != Screen.Kontrol) vm.ekranaGit(Screen.Kontrol) },
            icon = { Icon(Icons.Outlined.FactCheck, null) }, label = { Text(stringResource(R.string.nav_kontrol)) },
            colors = renk, modifier = Modifier.testTag(NAV_KONTROL),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KontrolScreen(vm: AppViewModel) {
    val k = vm.kontrol
    val context = LocalContext.current
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) k.sesGeldi(uri) }
    val referansSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) k.referansEkle(uri) }
    val notaSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) k.notaEkle(uris, pdf = context.contentResolver.getType(uris.first()) == "application/pdf")
    }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { sonuc ->
        if (izinSonucu(vm, context, sonuc, R.string.mikrofon_izni_ayarlar)) k.kayitBaslat() // K-108
    }
    fun kaydet() {
        if (k.mikrofonIzniVar()) k.kayitBaslat()
        else izin.launch(if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS) else arrayOf(Manifest.permission.RECORD_AUDIO))
    }
    var silinecek by remember { mutableStateOf<com.notauyumu.studio.data.KontrolDeposu.Kayit?>(null) }

    vm.importProgress?.let { (f, label) -> ImportProgressDialog(vm.importTitle, f, label, vm::cancelImport) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(stringResource(R.string.kontrol_baslik), style = MaterialTheme.typography.titleLarge, color = Palette.Text,
                modifier = Modifier.semantics { heading() })
        }
        item { Text(stringResource(R.string.kontrol_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
        item { KapsamNotu() }
        k.hedef?.let { h -> item { HedefKarti(h, onVazgec = k::hedefiBirak) } }
        // v5 hikâye 5: "Mutlak değerlendirme" (varsayılan kapalı; bu cihazda kalır; web ile aynı metin)
        item {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .toggleable(k.mutlak, role = Role.Switch, onValueChange = k::mutlakAyarla).padding(vertical = 6.dp).testTag(KONTROL_MUTLAK),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.kontrol_mutlak), style = MaterialTheme.typography.titleMedium, color = Palette.Text)
                    Text(stringResource(R.string.kontrol_mutlak_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
                Switch(k.mutlak, null, colors = SwitchDefaults.colors(checkedTrackColor = Palette.Accent, checkedThumbColor = Palette.OnAccent))
            }
        }
        item {
            if (k.kaydediyor) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.kontrol_kayit_suruyor, "%d:%02d".format(k.kayitSuresiSn / 60, k.kayitSuresiSn % 60)),
                        style = MaterialTheme.typography.titleMedium, color = Palette.Miss)
                    // K-132: hangi mikrofonun dinlendiği (Söyle ekranıyla aynı metin)
                    when (k.kayitMikrofonu) {
                        com.notauyumu.studio.audio.MikrofonYolu.Tur.TELEFON -> R.string.mikrofon_telefon
                        com.notauyumu.studio.audio.MikrofonYolu.Tur.KABLOLU_KULAKLIK -> R.string.mikrofon_kulaklik_kablolu
                        com.notauyumu.studio.audio.MikrofonYolu.Tur.BLUETOOTH_KULAKLIK -> R.string.mikrofon_kulaklik_bt
                        null -> null
                    }?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
                    Button(onClick = k::kayitBitir, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(KONTROL_KAYDET)) {
                        Text(stringResource(R.string.kontrol_kaydi_bitir))
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { secici.launch(arrayOf("audio/*", "application/ogg")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(KONTROL_DOSYADAN),
                    ) { Text(stringResource(R.string.kontrol_dosyadan_sec)) }
                    OutlinedButton(onClick = ::kaydet, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(KONTROL_KAYDET)) {
                        Text(stringResource(R.string.kontrol_simdi_kaydet))
                    }
                }
            }
        }
        item {
            Text(stringResource(R.string.kontrol_gecmis), style = MaterialTheme.typography.titleMedium, color = Palette.Text,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() })
        }
        if (k.gecmis.isEmpty()) item { Text(stringResource(R.string.kontrol_gecmis_bos), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
        items(k.gecmis, key = { it.id }) { g -> GecmisKarti(g, onAc = { k.ac(g) }, onSil = { silinecek = g }) }
        item { Spacer(Modifier.height(8.dp)) }
    }

    // Ses onayı ve eser/parti seçimi
    if (k.asama == KontrolDurumu.Asama.ONAY) AlertDialog(
        onDismissRequest = k::akisiIptal,
        title = { Text(stringResource(R.string.kontrol_onay_baslik)) },
        text = { Text(stringResource(R.string.kontrol_onay_metni), style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton(onClick = k::onayla, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kontrol_onay_tamam)) } },
        dismissButton = { TextButton(onClick = k::akisiIptal, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
    if (k.asama == KontrolDurumu.Asama.ESER || k.asama == KontrolDurumu.Asama.PARTI) {
        ModalBottomSheet(onDismissRequest = k::akisiIptal, containerColor = Palette.SurfaceHigh) {
            if (k.asama == KontrolDurumu.Asama.ESER) EserSecimi(k,
                onNota = { notaSecici.launch(arrayOf("application/pdf", "image/*")) },
                onReferans = { referansSecici.launch(arrayOf("audio/*", "application/ogg")) })
            else PartiSecimi(k)
        }
    }
    k.soru?.let { q -> YerSorusu(q.olcuSayisi, onYanit = k::soruYanit, onVazgec = k::soruVazgec) }
    silinecek?.let { g ->
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text(stringResource(R.string.kontrol_sil_baslik)) },
            text = { Text(stringResource(R.string.kontrol_sil_metni)) },
            confirmButton = { TextButton(onClick = { silinecek = null; k.sil(g) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kontrol_kaydi_sil), color = Palette.Miss) } },
            dismissButton = { TextButton(onClick = { silinecek = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
            containerColor = Palette.SurfaceHigh,
        )
    }
}

@Composable
private fun GecmisKarti(g: com.notauyumu.studio.data.KontrolDeposu.Kayit, onAc: () -> Unit, onSil: () -> Unit) {
    val ctx = LocalContext.current
    val tarih = remember(g.tarih) { DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("tr-TR")).format(Date(g.tarih)) }
    val ozet = remember(g.id) { KontrolMetni.ozet(ctx, g.sonuc) }
    val baslik = stringResource(R.string.kontrol_gecmis_baslik, g.baslik.ifEmpty { g.sonuc.parti }, tarih)
    val aralik = ozet.olcuBas
    val alt = when {
        aralik == null -> ""
        ozet.eslikGuvenilmez -> stringResource(R.string.kontrol_gecmis_ozet_eslik, ozet.olcuBas, ozet.olcuSon ?: ozet.olcuBas)
        ozet.dogruYuzde == null -> stringResource(R.string.kontrol_gecmis_ozet_yok, ozet.olcuBas, ozet.olcuSon ?: ozet.olcuBas)
        else -> stringResource(R.string.kontrol_gecmis_ozet, ozet.olcuBas, ozet.olcuSon ?: ozet.olcuBas, ozet.dogruYuzde)
    }
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface)
            .clickable(onClickLabel = stringResource(R.string.kontrol_gecmis_ac, g.baslik.ifEmpty { g.sonuc.parti }), onClick = onAc)
            .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(baslik, style = MaterialTheme.typography.titleSmall, color = Palette.Text)
            if (alt.isNotEmpty()) Text(alt, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        }
        IconButton(onClick = onSil, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.Delete, stringResource(R.string.kontrol_kaydi_sil), tint = Palette.Muted)
        }
    }
}

@Composable
private fun SatirSecenegi(baslik: String, aciklama: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
        Text(baslik, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
        if (aciklama != null) Text(aciklama, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
    }
}

/** "Hangi esere göre kontrol edilsin?": kitaplıktan seç, PDF ya da fotoğraf ekle, referans ses ekle. */
@Composable
private fun EserSecimi(k: KontrolDurumu, onNota: () -> Unit, onReferans: () -> Unit) {
    var kitaplik by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.padding(bottom = 24.dp)) {
        Text(stringResource(R.string.kontrol_eser_baslik), style = MaterialTheme.typography.titleLarge, color = Palette.Text,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() })
        SatirSecenegi(stringResource(R.string.kontrol_eser_kitaplik), null, { kitaplik = !kitaplik }, Modifier.testTag("kontrol-eser-kitaplik"))
        if (kitaplik) {
            val eserler = remember(kitaplik) { k.kitaplikEserleri() }
            if (eserler.isEmpty()) Text(stringResource(R.string.kontrol_eser_bos), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(eserler, key = { it.id }) { e ->
                    val ilk = e.id == eserler.first().id && eserler.size > 1
                    SatirSecenegi(e.title, if (ilk) stringResource(R.string.kontrol_eser_son) else e.composer, { k.eserSecildi(e) })
                }
            }
        }
        SatirSecenegi(stringResource(R.string.kontrol_eser_pdf), stringResource(R.string.kontrol_eser_pdf_acik), onNota, Modifier.testTag("kontrol-eser-pdf"))
        SatirSecenegi(stringResource(R.string.kontrol_eser_referans), stringResource(R.string.kontrol_eser_referans_acik), onReferans, Modifier.testTag("kontrol-eser-referans"))
    }
}

/** Parti seçimi; son parti ("önerilen") en üstte. */
@Composable
private fun PartiSecimi(k: KontrolDurumu) {
    val sirali = remember(k.partiler, k.oneriParti) { k.partiler.sortedByDescending { it.id == k.oneriParti } }
    Column(Modifier.padding(bottom = 24.dp)) {
        Text(stringResource(R.string.kontrol_parti_baslik), style = MaterialTheme.typography.titleLarge, color = Palette.Text,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() })
        k.secilenEser?.let { Text(it.title, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.padding(horizontal = 24.dp)) }
        LazyColumn(Modifier.heightIn(max = 420.dp)) {
            items(sirali, key = { it.id }) { h ->
                SatirSecenegi(h.name, if (h.id == k.oneriParti) stringResource(R.string.kontrol_parti_onerilen) else null, { k.partiSecildi(h) }, Modifier.testTag("kontrol-parti-" + h.id))
            }
        }
    }
}

/** Yazılan metin 1..[olcuSayisi] aralığında bir ölçü numarasıysa o numara, değilse null. */
internal fun baslangicOlcusu(metin: String, olcuSayisi: Int): Int? = metin.trim().toIntOrNull()?.takeIf { it in 1..olcuSayisi.coerceAtLeast(1) }

/** YerSonucu.Bulunamadi: "Başlangıç ölçüsünü seç". */
@Composable
internal fun YerSorusu(olcuSayisi: Int, onYanit: (Int) -> Unit, onVazgec: () -> Unit) {
    var metin by rememberSaveable { mutableStateOf("") }
    val sayi = baslangicOlcusu(metin, olcuSayisi)
    val gecerli = sayi != null
    AlertDialog(
        onDismissRequest = onVazgec,
        title = { Text(stringResource(R.string.kontrol_soru_baslik)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.kontrol_soru_metni), style = MaterialTheme.typography.bodyLarge)
                OutlinedTextField(
                    value = metin, onValueChange = { metin = it.filter(Char::isDigit).take(4) }, singleLine = true,
                    label = { Text(stringResource(R.string.kontrol_soru_alan)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = metin.isNotEmpty() && !gecerli,
                    supportingText = { if (metin.isNotEmpty() && !gecerli) Text(stringResource(R.string.kontrol_soru_gecersiz, olcuSayisi.coerceAtLeast(1))) },
                    modifier = Modifier.testTag("kontrol-soru-alan"),
                )
            }
        },
        confirmButton = { TextButton(onClick = { sayi?.let(onYanit) }, enabled = gecerli, modifier = Modifier.heightIn(min = 48.dp).testTag("kontrol-soru-tamam")) { Text(stringResource(R.string.kontrol_soru_tamam)) } },
        dismissButton = { TextButton(onClick = onVazgec, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/**
 * K-081 kapsam notu: Kontrol yalnız koristin kendi sesinin olduğu kayıtlar içindir. Kayıt seçmeden önce görünür; yüzey
 * zemininde ana metin rengi (yüksek kontrast), ekran okuyucu tek parça okur.
 */
@Composable
internal fun KapsamNotu() {
    Text(
        stringResource(R.string.kontrol_kapsam_notu), style = MaterialTheme.typography.bodyMedium, color = Palette.Text,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface)
            .padding(horizontal = 16.dp, vertical = 12.dp).testTag(KONTROL_KAPSAM_NOTU),
    )
}

// ---------------------------------------------------------------- sonuç ekranı

@Composable
fun KontrolSonucScreen(vm: AppViewModel) {
    val k = vm.kontrol
    val a = k.acik
    if (a == null) { androidx.compose.runtime.LaunchedEffect(Unit) { vm.back() }; return }
    var menu by remember { mutableStateOf(false) }
    var silSorusu by remember { mutableStateOf(false) }
    var hataAcik by remember { mutableStateOf(false) }
    val seciliKimlik = k.ab?.satir?.kimlik

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::back, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.geri), tint = Palette.Text) }
            Text(a.kayit.baslik.ifEmpty { stringResource(R.string.kontrol_sonuc_baslik) }, style = MaterialTheme.typography.titleMedium, color = Palette.Text,
                modifier = Modifier.weight(1f).semantics { heading() }, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            androidx.compose.foundation.layout.Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp).testTag(KONTROL_MENU)) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.kontrol_menu), tint = Palette.Text) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.hata_dugmesi)) }, onClick = { menu = false; hataAcik = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("kontrol-menu-yanlis"))
                    DropdownMenuItem(text = { Text(stringResource(R.string.kontrol_kaydi_sil), color = Palette.Miss) }, onClick = { menu = false; silSorusu = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("kontrol-menu-sil"))
                }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (a.kayit.deneysel) item {
                Text(stringResource(R.string.kontrol_deneysel_etiket), style = MaterialTheme.typography.labelLarge, color = Palette.Near,
                    modifier = Modifier.clip(MaterialTheme.shapes.small).background(Palette.Surface).padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag(KONTROL_DENEYSEL_ETIKET))
            }
            item { OzetKarti(a) }
            a.onceki?.let { o -> item { OnceSonraKarti(a, o) } }
            // K-079: porte dokunuşu notanın konumuyla (nota + ölçü) satırı bulur; satır kimliği aynı konumdan kurulur
            // K-081: eşlik algılandıysa porte (renkli nota) ve ölçü ölçü liste yok; özet kartında yalnız ileti (R-3)
            if (!a.ozet.eslikGuvenilmez) item { PorteKarti(a, seciliKimlik) { n -> a.satirlar.firstOrNull { it.kimlik == notaKimligi(n) }?.let(k::abDinle) } }
            KontrolMetni.kayma(a.kayit.sonuc, a.kayit.mutlak)?.let { ky -> item { KaymaKarti(ky) } }
            if (a.zaman.size > 1) item { ZamanKarti(a) }
            if (!a.ozet.eslikGuvenilmez) {
                item { Text(stringResource(R.string.kontrol_hatalar_baslik), style = MaterialTheme.typography.titleMedium, color = Palette.Text, modifier = Modifier.semantics { heading() }) }
                if (a.satirlar.isEmpty()) item { Text(stringResource(R.string.kontrol_hata_yok), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
                // K-079: anahtar benzersiz satır kimliği; savunma: yine de yinelenirse sıra eki (LazyColumn yinelenen anahtarda çöker)
                itemsIndexed(a.satirlar, key = { i, s -> if (a.kimlikTekil) s.kimlik else "${s.kimlik}#$i" }) { _, s ->
                    SatirKarti(s, secili = s.kimlik == seciliKimlik, isaretli = s.kimlik in k.secim, onClick = { k.abDinle(s) }, onIsaret = { k.secimDegistir(s) })
                }
            }
        }
        k.ab?.let { ab -> AbPaneli(ab, onTekrar = { k.abDinle(ab.satir) }, onDurdur = k::sesiDurdur) }
        val aralik = if (a.ozet.eslikGuvenilmez) null else k.calisAraligi(a)
        if (aralik != null) CalisCubugu(aralik, onCalis = { k.bolumuCalis(a, aralik) })
    }
    if (hataAcik) HataBildirPenceresi(onKapat = { hataAcik = false }) { not, kayit, sorun -> hataAcik = false; k.hataPaketiPaylas(not, kayit, sorun) }
    if (silSorusu) AlertDialog(
        onDismissRequest = { silSorusu = false },
        title = { Text(stringResource(R.string.kontrol_sil_baslik)) },
        text = { Text(stringResource(R.string.kontrol_sil_metni)) },
        confirmButton = { TextButton(onClick = { silSorusu = false; k.sil(a.kayit) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kontrol_kaydi_sil), color = Palette.Miss) } },
        dismissButton = { TextButton(onClick = { silSorusu = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

@Composable
internal fun OzetKarti(a: KontrolDurumu.Acik) {
    val o = a.ozet
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(16.dp).testTag(KONTROL_OZET),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (o.eslikGuvenilmez) {
            // K-081: "güvenilir değil" damgası ya da puan yerine ne olduğunu ve ne yapılacağını söyleyen ileti
            Text(stringResource(R.string.kontrol_eslik_ileti), style = MaterialTheme.typography.bodyLarge, color = Palette.Text,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag(KONTROL_ESLIK_ILETI))
        } else if (o.dogruYuzde != null) {
            Text(stringResource(R.string.kontrol_ozet_dogru, o.dogruYuzde), style = MaterialTheme.typography.headlineMedium, color = Palette.Text)
        } else {
            Text(stringResource(R.string.kontrol_ozet_yok), style = MaterialTheme.typography.titleMedium, color = Palette.Text)
        }
        if (!o.eslikGuvenilmez && o.degerlendirilemeyenYuzde > 0) {
            Text(stringResource(R.string.kontrol_ozet_degerlendirilemeyen, o.degerlendirilemeyenYuzde), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        }
        o.tonCumlesi?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Palette.Text) }
        if (o.olcuBas != null) Text(stringResource(R.string.kontrol_ozet_bolum, a.partiAdi, o.olcuBas, o.olcuSon ?: o.olcuBas), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
    }
}

@Composable
private fun PorteKarti(a: KontrolDurumu.Acik, secili: String?, onNota: (KontrolNotasi) -> Unit) {
    val o = a.ozet
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.kontrol_porte_baslik), style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
        KontrolPorte(
            a.kayit.sonuc, gri = false, secili = secili, onNota = onNota,
            aciklama = stringResource(R.string.kontrol_porte_aciklama, o.dogru, o.hatali, o.gri),
            modifier = Modifier.fillMaxWidth().testTag(KONTROL_PORTE),
        )
        Text(stringResource(R.string.kontrol_porte_renkler), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
    }
}

@Composable
private fun SatirKarti(s: HataSatiri, secili: Boolean, isaretli: Boolean, onClick: () -> Unit, onIsaret: () -> Unit) {
    // K-072: bölüm ritim uyarısı kırmızı değil (turuncu); gri değerlendirilemedi
    val renk = if (s.gri) Palette.Target else if (s.uyari) Palette.Near else Palette.Miss
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
            .background(Palette.Surface).then(if (secili) Modifier.border(BorderStroke(2.dp, Palette.Accent), MaterialTheme.shapes.medium) else Modifier)
            .clickable(onClickLabel = stringResource(R.string.kontrol_ab_baslik), onClick = onClick).padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp).testTag(KONTROL_SATIR),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.size(12.dp).clip(CircleShape).background(renk))
        Text(s.metin, style = MaterialTheme.typography.bodyLarge, color = if (s.gri) Palette.Muted else Palette.Text, modifier = Modifier.weight(1f))
        // Yalnız hatalı satır çalışılabilir (gri satır değerlendirilemedi: çalışılacak bir hata yok)
        if (!s.gri) {
            val etiket = stringResource(R.string.kontrol_sec)
            androidx.compose.material3.Checkbox(
                checked = isaretli, onCheckedChange = { onIsaret() },
                modifier = Modifier.size(48.dp).semantics { contentDescription = etiket }.testTag(KONTROL_SEC),
                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Palette.Accent, uncheckedColor = Palette.Muted, checkmarkColor = Palette.OnAccent),
            )
        }
    }
}

/** v5 F5: "Bu bölümü çalış" çubuğu (seçili satırlar ya da en çok hata olan bölüm). */
@Composable
private fun CalisCubugu(aralik: IntRange, onCalis: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().background(Palette.SurfaceHigh).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Button(
            onClick = onCalis, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(KONTROL_CALIS),
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
        ) { Text(stringResource(R.string.kontrol_calis_bolum) + ": " + KontrolMetni.olcuAraligi(ctx, aralik)) }
        Text(stringResource(R.string.kontrol_calis_ipucu), style = MaterialTheme.typography.labelMedium, color = Palette.Muted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** v5 F5: Kontrol sekmesinde eser ve parti önceden seçili. */
@Composable
internal fun HedefKarti(h: KontrolDurumu.Hedef, onVazgec: () -> Unit) {
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(start = 16.dp, top = 8.dp, bottom = 8.dp).testTag(KONTROL_HEDEF),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.kontrol_hedef_baslik, h.eser.title, h.partiAdi), style = MaterialTheme.typography.titleSmall, color = Palette.Text)
            Text(
                h.bolum?.let { stringResource(R.string.kontrol_hedef_bolum, KontrolMetni.olcuAraligi(ctx, it)) } ?: stringResource(R.string.kontrol_hedef_genel),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
            )
        }
        TextButton(onClick = onVazgec, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.vazgec)) }
    }
}

/** v5 F5: aynı bölümde önceki kontrolle bu kontrol, yan yana iki sütun. */
@Composable
internal fun OnceSonraKarti(a: KontrolDurumu.Acik, o: KontrolDurumu.Onceki) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(16.dp).testTag(KONTROL_ONCE_SONRA), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.kontrol_once_sonra_baslik), style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
        Text(KontrolMetni.olcuAraligi(ctx, o.aralik), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for ((baslik, olcu) in listOf(stringResource(R.string.kontrol_once_baslik, KontrolMetni.tarih(o.tarih)) to o.once, stringResource(R.string.kontrol_simdi_baslik) to o.simdi)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(baslik, style = MaterialTheme.typography.labelLarge, color = Palette.Text)
                    KontrolMetni.hucre(ctx, olcu).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
                }
            }
        }
    }
}

/**
 * v5 hikâye 5: yavaş kayma grafiği (web kaymaSvg ile aynı). Noktalar notaların yazılı perdeden ham sapması (ton düzeltmesi
 * geri eklenmiş), çizgi çekirdeğin ton kestirimi; orta kesikli çizgi yazılı perde, üstü tiz, altı pes. Kırmızı yalnız hatalı
 * notada (R-3).
 */
@Composable
internal fun KaymaKarti(k: KontrolMetni.Kayma) {
    val ctx = LocalContext.current
    val cumle = remember(k) { KontrolMetni.kaymaCumlesi(ctx, k) }
    val aciklama = stringResource(R.string.kontrol_kayma_grafik, cumle)
    val dogruRenk = Palette.Hit; val hataRenk = Palette.Miss; val tonRenk = Palette.Accent; val cizgi = Palette.Line
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(16.dp).testTag(KONTROL_KAYMA), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.kontrol_kayma_baslik), style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = aciklama }) {
            val pay = 6.dp.toPx()
            val sure = (k.son - k.bas).coerceAtLeast(1.0)
            val enB = maxOf(50.0, k.noktalar.maxOf { kotlin.math.abs(it.cent) }, kotlin.math.abs(k.tonBas), kotlin.math.abs(k.tonSon))
            fun x(t: Double) = (pay + (t - k.bas) / sure * (size.width - 2 * pay)).toFloat()
            fun y(c: Double) = (size.height / 2 - c.coerceIn(-enB, enB) / enB * (size.height / 2 - pay)).toFloat()
            drawLine(cizgi, androidx.compose.ui.geometry.Offset(0f, size.height / 2), androidx.compose.ui.geometry.Offset(size.width, size.height / 2),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            k.noktalar.forEach { p -> drawCircle(if (p.durum == NotaDurumu.HATALI) hataRenk else dogruRenk, 3.dp.toPx(), androidx.compose.ui.geometry.Offset(x(p.t), y(p.cent))) }
            drawLine(tonRenk, androidx.compose.ui.geometry.Offset(x(k.bas), y(k.tonBas)), androidx.compose.ui.geometry.Offset(x(k.son), y(k.tonSon)),
                strokeWidth = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
        Text(cumle, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
        Text(stringResource(R.string.kontrol_kayma_renkler), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
    }
}

/** v5 F5: bu eserin kontrolleri, zaman içinde doğru oranı ve (ayrı çizgi) değerlendirilemeyen oranı. Gri kırmızı değildir (R-3). */
@Composable
internal fun ZamanKarti(a: KontrolDurumu.Acik) {
    val ctx = LocalContext.current
    val aciklama = stringResource(R.string.kontrol_zaman_grafik)
    val dogruRenk = Palette.Hit; val griRenk = Palette.Target; val cizgi = Palette.Line
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(16.dp).testTag(KONTROL_ZAMAN), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.kontrol_zaman_baslik), style = MaterialTheme.typography.titleSmall, color = Palette.Text, modifier = Modifier.semantics { heading() })
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(80.dp).semantics { contentDescription = aciklama }) {
            val n = a.zaman.size
            fun x(i: Int) = if (n <= 1) size.width / 2 else size.width * i / (n - 1)
            fun y(d: Double) = size.height * (1f - d.toFloat().coerceIn(0f, 1f))
            drawLine(cizgi, androidx.compose.ui.geometry.Offset(0f, y(0.0)), androidx.compose.ui.geometry.Offset(size.width, y(0.0)))
            drawLine(cizgi, androidx.compose.ui.geometry.Offset(0f, y(1.0)), androidx.compose.ui.geometry.Offset(size.width, y(1.0)))
            fun seri(renk: androidx.compose.ui.graphics.Color, deger: (com.notauyumu.core.kontrol.GecmisNoktasi) -> Double?) {
                var onceki: androidx.compose.ui.geometry.Offset? = null
                a.zaman.forEachIndexed { i, nk ->
                    val d = deger(nk)
                    if (d == null) { onceki = null; return@forEachIndexed } // puan yok: çizgi kopar, sıfır çizilmez
                    val p = androidx.compose.ui.geometry.Offset(x(i), y(d))
                    onceki?.let { drawLine(renk, it, p, strokeWidth = 3f) }
                    drawCircle(renk, 6f, p)
                    onceki = p
                }
            }
            seri(griRenk) { it.olcu.degerlendirilemeyenOrani }
            seri(dogruRenk) { it.olcu.dogruOrani }
        }
        a.zaman.forEach { Text(KontrolMetni.zamanSatiri(ctx, it), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted) }
    }
}

@Composable
private fun AbPaneli(ab: KontrolDurumu.Ab, onTekrar: () -> Unit, onDurdur: () -> Unit) {
    val durum = when (ab.faz) {
        KontrolDurumu.AbFaz.HAZIRLANIYOR -> R.string.kontrol_ab_hazirlaniyor
        KontrolDurumu.AbFaz.DOGRUSU -> R.string.kontrol_ab_dogrusu
        KontrolDurumu.AbFaz.SENIN -> R.string.kontrol_ab_senin
        KontrolDurumu.AbFaz.OLMADI -> R.string.kontrol_ab_olmadi
        KontrolDurumu.AbFaz.BITTI -> R.string.kontrol_ab_baslik
    }
    Column(Modifier.fillMaxWidth().background(Palette.SurfaceHigh).padding(horizontal = 20.dp, vertical = 10.dp).testTag("kontrol-ab"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(ab.satir.metin, style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
        Text(stringResource(durum), style = MaterialTheme.typography.titleMedium, color = Palette.Text, modifier = Modifier.semantics { heading() })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onTekrar, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kontrol_ab_tekrar)) }
            TextButton(onClick = onDurdur, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kontrol_ab_durdur)) }
        }
    }
}
