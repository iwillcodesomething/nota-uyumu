package com.notauyumu.studio.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R

/** Silme sorusunun hedefi: tek parti ([lineId], [ad]) ya da bütün kayıtlar ([lineId] null, [sayi] kayıt). */
private data class SilmeHedefi(val lineId: String?, val ad: String, val sayi: Int)

/**
 * EK3 X1: eser ekranında (yalnız hazırlayan) her parti kaydının kendi kaldırma düğmesi ("Bas kaydını kaldır") ve, iki ya
 * da daha çok kayıt varsa, ayrı ve açıkça adlandırılmış toplu silme. İkisi de önce onay sorar.
 */
@Composable
internal fun PartiKaydiSilmeDugmeleri(vm: AppViewModel) {
    val kayitlar = remember(vm.piece?.entry?.id, vm.partiKayitSurumu) { vm.kayitliPartiler() }
    var soru by remember { mutableStateOf<SilmeHedefi?>(null) }
    for ((id, ad) in kayitlar) TextButton(onClick = { soru = SilmeHedefi(id, ad, 1) }) {
        Text(stringResource(R.string.parti_kaydini_kaldir, ad), color = Palette.Miss)
    }
    if (kayitlar.size > 1) TextButton(onClick = { soru = SilmeHedefi(null, "", kayitlar.size) }) {
        Text(pluralStringResource(R.plurals.butun_kayitlari_kaldir, kayitlar.size, kayitlar.size), color = Palette.Miss)
    }
    soru?.let { h ->
        AlertDialog(
            onDismissRequest = { soru = null },
            title = { Text(if (h.lineId != null) stringResource(R.string.parti_kaydi_sil_baslik, h.ad) else stringResource(R.string.butun_kayit_sil_baslik)) },
            text = { Text(if (h.lineId != null) stringResource(R.string.parti_kaydi_sil_metni, h.ad) else pluralStringResource(R.plurals.butun_kayit_sil_metni, h.sayi, h.sayi)) },
            confirmButton = {
                TextButton(onClick = {
                    soru = null
                    if (h.lineId != null) vm.partiKaydiniSil(h.lineId) else vm.butunPartiKayitlariniSil()
                }) { Text(stringResource(R.string.kaldir), color = Palette.Miss) }
            },
            dismissButton = { TextButton(onClick = { soru = null }) { Text(stringResource(R.string.vazgec)) } },
            containerColor = Palette.SurfaceHigh,
        )
    }
}

/**
 * EK3 X1: silmeden sonra Snackbar'da "Geri al". Süreyi görünüm modeli tutar ([AppViewModel.GeriAlma.SURE_MS]); süre
 * bitince [AppViewModel.geriAlma] null olur, bu etki iptal edilir ve Snackbar kapanır.
 */
@Composable
internal fun GeriAlmaSnackbar(vm: AppViewModel, snackbar: SnackbarHostState) {
    val g = vm.geriAlma
    val etiket = stringResource(R.string.geri_al)
    LaunchedEffect(g) {
        if (g == null) return@LaunchedEffect
        if (snackbar.showSnackbar(g.metin, actionLabel = etiket, duration = SnackbarDuration.Indefinite) == SnackbarResult.ActionPerformed) vm.silmeyiGeriAl()
    }
}
