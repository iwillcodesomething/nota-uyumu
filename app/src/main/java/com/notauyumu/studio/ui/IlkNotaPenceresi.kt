package com.notauyumu.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
const val ZOR_ARALIK_DUGMESI = "zor-aralik-dugmesi"
const val ZOR_ARALIK_SONRAKI = "zor-aralik-sonraki"

private enum class IlkNotaAsamasi { CALIYOR, DINLIYOR, BULDUN, SURE_DOLDU, MIKROFON_YOK }

/**
 * V2 "İlk notanı bul": partinin ilk notasını çalar, sonra dinler; ekranda kaç cent tiz ya da pes olduğu ve "buldun"a
 * ne kadar kaldığı görünür. Karar kuralı çekirdekte ([IlkNotaBulucu]); pencere kapanınca mikrofon kapanır.
 *
 * V9: aynı pencere aralık alıştırmasında da kullanılır: önce [calinanMidi] çalar, korist [hedefMidi]'yi bulur. [baslik],
 * [caliyorMetni] ve [buldunMetni] verilmezse "İlk notanı bul" metinleri; [onSonraki] verilirse "Sonraki" düğmesi görünür.
 */
@Composable
internal fun IlkNotaPenceresi(
    hedefMidi: Int, toleransCent: Double, oktavAffet: Boolean, onKapat: () -> Unit,
    calinanMidi: Int = hedefMidi,
    baslik: String? = null,
    caliyorMetni: String? = null,
    buldunMetni: String? = null,
    onSonraki: (() -> Unit)? = null,
    /** V12: dinleme bitince sonuç ("Buldun" mu); mikrofon açılamadıysa ya da pencere kapandıysa çağrılmaz. */
    onSonuc: ((Boolean) -> Unit)? = null,
) {
    var asama by remember { mutableStateOf(IlkNotaAsamasi.CALIYOR) }
    var durum by remember { mutableStateOf<IlkNotaBulucu.Durum?>(null) }
    var tur by remember { mutableIntStateOf(0) }
    val bulucu = remember(hedefMidi, toleransCent, oktavAffet) { IlkNotaBulucu(hedefMidi, toleransCent, oktavAffet) }
    LaunchedEffect(tur, hedefMidi, calinanMidi) {
        asama = IlkNotaAsamasi.CALIYOR; durum = null
        IlkNotaSesi.cal(calinanMidi)
        asama = IlkNotaAsamasi.DINLIYOR
        val acildi = IlkNotaSesi.dinle(bulucu) { durum = it }
        asama = when {
            !acildi -> IlkNotaAsamasi.MIKROFON_YOK
            bulucu.buldun -> IlkNotaAsamasi.BULDUN
            else -> IlkNotaAsamasi.SURE_DOLDU
        }
        if (acildi) onSonuc?.invoke(bulucu.buldun)
    }
    val ad = Pitch.name(hedefMidi)
    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text(baslik ?: stringResource(R.string.ilk_nota_baslik, ad)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val d = durum
                val c = d?.cent
                val (metin, renk) = when (asama) {
                    IlkNotaAsamasi.CALIYOR -> (caliyorMetni ?: stringResource(R.string.ilk_nota_caliyor)) to Palette.Text
                    IlkNotaAsamasi.BULDUN -> (buldunMetni ?: stringResource(R.string.ilk_nota_buldun)) to Palette.Hit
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
            Row {
                TextButton(onClick = { tur++ }, enabled = asama != IlkNotaAsamasi.CALIYOR, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.ilk_nota_tekrar))
                }
                if (onSonraki != null) TextButton(onClick = onSonraki, enabled = asama != IlkNotaAsamasi.CALIYOR,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(ZOR_ARALIK_SONRAKI)) {
                    Text(stringResource(R.string.zor_aralik_sonraki))
                }
            }
        },
        dismissButton = { TextButton(onClick = onKapat, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.kapat)) } },
        containerColor = Palette.SurfaceHigh,
    )
}

/**
 * V9: partinin zor aralıkları (büyük sıçramalar, [com.notauyumu.core.ZorAraliklar]) sırayla: ilk nota çalar, korist ikinciyi
 * bulur. Son aralıktan sonra "Sonraki" ilk aralığa döner.
 */
@Composable
internal fun ZorAralikPenceresi(
    araliklar: List<com.notauyumu.core.ZorAraliklar.Aralik>, toleransCent: Double, oktavAffet: Boolean, onKapat: () -> Unit,
    onSonuc: (com.notauyumu.core.ZorAraliklar.Aralik, Boolean) -> Unit = { _, _ -> },
) {
    if (araliklar.isEmpty()) return
    var sira by remember { mutableIntStateOf(0) }
    val a = araliklar[sira % araliklar.size]
    val ilk = Pitch.name(a.ilk.midi); val ikinci = Pitch.name(a.ikinci.midi)
    IlkNotaPenceresi(
        hedefMidi = a.ikinci.midi, toleransCent = toleransCent, oktavAffet = oktavAffet, onKapat = onKapat,
        calinanMidi = a.ilk.midi,
        baslik = stringResource(R.string.zor_aralik_baslik, sira % araliklar.size + 1, araliklar.size, ilk, ikinci, a.ilk.measureIndex),
        caliyorMetni = stringResource(R.string.zor_aralik_caliyor, ilk, ikinci),
        buldunMetni = stringResource(R.string.zor_aralik_buldun),
        onSonraki = if (araliklar.size > 1) ({ sira += 1 }) else null,
        onSonuc = { b -> onSonuc(a, b) },
    )
}
