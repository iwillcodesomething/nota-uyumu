package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notauyumu.core.IlkNotaBulucu
import com.notauyumu.core.Pitch
import com.notauyumu.studio.R
import com.notauyumu.studio.audio.IlkNotaSesi
import kotlin.math.abs
import kotlin.math.roundToInt

const val ILK_NOTA_DUGMESI = "ilk-nota-dugmesi"
const val ILK_NOTA_DURUM = "ilk-nota-durum"

private enum class IlkNotaAsamasi { CALIYOR, DINLIYOR, BULDUN, SURE_DOLDU, MIKROFON_YOK }

/**
 * V2 "İlk notanı bul": partinin ilk notasını çalar, sonra dinler; ekranda kaç cent tiz ya da pes olduğu ve "buldun"a
 * ne kadar kaldığı görünür. Karar kuralı çekirdekte ([IlkNotaBulucu]); pencere kapanınca mikrofon kapanır.
 */
@Composable
internal fun IlkNotaPenceresi(hedefMidi: Int, toleransCent: Double, oktavAffet: Boolean, onKapat: () -> Unit) {
    var asama by remember { mutableStateOf(IlkNotaAsamasi.CALIYOR) }
    var durum by remember { mutableStateOf<IlkNotaBulucu.Durum?>(null) }
    var tur by remember { mutableIntStateOf(0) }
    val bulucu = remember(hedefMidi, toleransCent, oktavAffet) { IlkNotaBulucu(hedefMidi, toleransCent, oktavAffet) }
    LaunchedEffect(tur) {
        asama = IlkNotaAsamasi.CALIYOR; durum = null
        IlkNotaSesi.cal(hedefMidi)
        asama = IlkNotaAsamasi.DINLIYOR
        val acildi = IlkNotaSesi.dinle(bulucu) { durum = it }
        asama = when {
            !acildi -> IlkNotaAsamasi.MIKROFON_YOK
            bulucu.buldun -> IlkNotaAsamasi.BULDUN
            else -> IlkNotaAsamasi.SURE_DOLDU
        }
    }
    val ad = Pitch.name(hedefMidi)
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text(stringResource(R.string.ilk_nota_baslik, ad)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val d = durum
                val c = d?.cent
                val (metin, renk) = when (asama) {
                    IlkNotaAsamasi.CALIYOR -> stringResource(R.string.ilk_nota_caliyor) to Palette.Text
                    IlkNotaAsamasi.BULDUN -> stringResource(R.string.ilk_nota_buldun) to Palette.Hit
                    IlkNotaAsamasi.SURE_DOLDU -> stringResource(R.string.ilk_nota_sure_doldu) to Palette.Text
                    IlkNotaAsamasi.MIKROFON_YOK -> stringResource(R.string.ilk_nota_mikrofon_yok) to Palette.Miss
                    IlkNotaAsamasi.DINLIYOR -> when {
                        d == null || c == null -> stringResource(R.string.ilk_nota_soyle) to Palette.Text
                        d.oktav < 0 -> stringResource(R.string.ilk_nota_oktav_pes) to Palette.Near
                        d.oktav > 0 -> stringResource(R.string.ilk_nota_oktav_tiz) to Palette.Near
                        d.yon == IlkNotaBulucu.Yon.ICINDE -> stringResource(R.string.ilk_nota_icinde) to Palette.Hit
                        d.yon == IlkNotaBulucu.Yon.PES -> stringResource(R.string.ilk_nota_pes, abs(c).roundToInt()) to (if (abs(c) <= 50) Palette.Near else Palette.Miss)
                        else -> stringResource(R.string.ilk_nota_tiz, abs(c).roundToInt()) to (if (abs(c) <= 50) Palette.Near else Palette.Miss)
                    }
                }
                Text(
                    metin, style = MaterialTheme.typography.headlineSmall, color = renk,
                    modifier = Modifier.testTag(ILK_NOTA_DURUM).semantics {
                        // Ekran okuyucu yalnız aşama değişince okusun (cent sayısı saniyede onlarca kez değişir)
                        if (asama != IlkNotaAsamasi.DINLIYOR) liveRegion = LiveRegionMode.Polite
                    },
                )
                if (asama == IlkNotaAsamasi.DINLIYOR || asama == IlkNotaAsamasi.BULDUN) LinearProgressIndicator(
                    progress = { (durum?.ilerleme ?: 0.0).toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = Palette.Hit,
                )
                Text(stringResource(R.string.ilk_nota_aciklama, toleransCent.roundToInt()), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
            }
        },
        confirmButton = {
            TextButton(onClick = { tur++ }, enabled = asama != IlkNotaAsamasi.CALIYOR, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.ilk_nota_tekrar))
            }
        },
        dismissButton = { TextButton(onClick = onKapat, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kapat)) } },
        containerColor = Palette.SurfaceHigh,
    )
}
