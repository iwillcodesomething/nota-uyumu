package com.notauyumu.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.notauyumu.studio.R
import com.notauyumu.studio.data.SorunRaporu

/**
 * GOREV-6 D4: uygulama içi Yardım. Kurulum, bilinmeyen uygulama izni (Samsung, Xiaomi, Pixel), güncelleme, eser açma.
 * Metin strings_yardim.xml'de, docs/KORISTLER-ICIN.md ile aynı içerik. Ağ çağrısı yok; adres yalnız metin olarak yazar.
 * Giriş noktası: [YardimBaglantisi] (kitaplıkta; Ayarlar ekranı da çağırabilir).
 */
@Composable
fun YardimBaglantisi(vm: AppViewModel, modifier: Modifier = Modifier) {
    var acik by rememberSaveable { mutableStateOf(false) }
    Text(
        stringResource(R.string.yardim_ac),
        style = MaterialTheme.typography.labelLarge, color = Palette.Accent,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { acik = true }.padding(vertical = 14.dp),
    )
    if (acik) YardimPenceresi(vm.surum) { acik = false }
}

/** Bölümler: (başlık, metin) kaynakları. Görsel yerleri docs/KORISTLER-ICIN.md'de işaretli. */
internal val YARDIM_BOLUMLERI = listOf(
    R.string.yardim_kurulum_baslik to R.string.yardim_kurulum,
    R.string.yardim_izin_baslik to R.string.yardim_izin_giris,
    R.string.yardim_samsung_baslik to R.string.yardim_samsung,
    R.string.yardim_xiaomi_baslik to R.string.yardim_xiaomi,
    R.string.yardim_pixel_baslik to R.string.yardim_pixel,
    R.string.yardim_guncelleme_baslik to R.string.yardim_guncelleme,
    R.string.yardim_eser_baslik to R.string.yardim_eser,
    R.string.yardim_sorun_baslik to R.string.yardim_sorun,
)

@Composable
fun YardimPenceresi(surum: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Palette.Ink) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
                    Text(stringResource(R.string.yardim_ekran_baslik), style = MaterialTheme.typography.titleLarge, color = Palette.Text, modifier = Modifier.semantics { heading() })
                }
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.yardim_surum, surum), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                    for ((baslik, metin) in YARDIM_BOLUMLERI) {
                        Spacer(Modifier.height(20.dp))
                        Text(stringResource(baslik), style = MaterialTheme.typography.titleMedium, color = Palette.Text, modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(metin), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                    }
                    Spacer(Modifier.height(24.dp))
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kapat), color = Palette.Accent) }
                }
            }
        }
    }
}

/**
 * GOREV-6 D5: önceki açılışta uygulama çöktüyse bir kez sorulur. Paylaş: Sorun bildir raporu (son çökmenin yığın izi
 * dahil) paylaşım sayfasıyla açılır; kullanıcı WhatsApp ya da e-postayı seçer. Ağ çağrısı yok.
 */
@Composable
fun CokmeSorusu(vm: AppViewModel) {
    val ctx = LocalContext.current
    var bekleyen by remember { mutableStateOf(SorunRaporu.bekleyenCokme(ctx) != null) }
    if (!bekleyen) return
    fun kapat() { SorunRaporu.cokmeSoruldu(ctx); bekleyen = false }
    AlertDialog(
        onDismissRequest = { kapat() },
        title = { Text(stringResource(R.string.cokme_baslik)) },
        text = {
            Column {
                Text(stringResource(R.string.cokme_soru), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.cokme_aciklama), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            }
        },
        confirmButton = { TextButton(onClick = { kapat(); vm.sorunBildir() }) { Text(stringResource(R.string.cokme_paylas), color = Palette.Accent) } },
        dismissButton = { TextButton(onClick = { kapat() }) { Text(stringResource(R.string.cokme_simdi_degil)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/**
 * GOREV-6 D5: mikrofon izni reddedildi. Android bir daha sormayacaksa (ikinci ret ya da "bir daha sorma") izin yalnız
 * ayarlardan verilebilir; o zaman yol tarif edilir, değilse Söyle'ye yeniden basması yeter.
 */
internal fun mikrofonReddiMetni(ctx: android.content.Context): Int =
    if (mikrofonAyarlardan(ctx)) R.string.mikrofon_izni_ayarlar else R.string.mikrofon_izni_soyle

/** true: Android mikrofon iznini bir daha sormayacak; izin yalnız uygulamanın ayar sayfasından verilir. */
internal fun mikrofonAyarlardan(ctx: android.content.Context): Boolean {
    val etkinlik = generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull()
    return !(etkinlik != null && androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(etkinlik, android.Manifest.permission.RECORD_AUDIO))
}

/**
 * K-108 (B): izin sonucu. Mikrofon reddedildiyse ileti (Android bir daha sormayacaksa "Ayarları aç" düğmesiyle);
 * mikrofon verildi ama bildirim reddedildiyse kayıt bildirimi olmayacağı söylenir. Mikrofon verildiyse true.
 */
internal fun izinSonucu(vm: AppViewModel, ctx: android.content.Context, sonuc: Map<String, Boolean>, redMetni: Int = mikrofonReddiMetni(ctx)): Boolean {
    if (sonuc[android.Manifest.permission.RECORD_AUDIO] != true) {
        vm.iletiAyarlar = mikrofonAyarlardan(ctx)
        vm.message = ctx.getString(redMetni)
        return false
    }
    if (android.os.Build.VERSION.SDK_INT >= 33 && sonuc[android.Manifest.permission.POST_NOTIFICATIONS] == false) vm.message = ctx.getString(R.string.bildirim_izni_kapali)
    return true
}
