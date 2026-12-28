package com.notauyumu.studio.ui

import androidx.compose.material3.TextButton

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Score
import com.notauyumu.core.EgilimYonu
import com.notauyumu.core.Sonuc
import com.notauyumu.core.PuanRengi
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import kotlin.math.roundToInt

/** Bağlantı: görünüm modelinden durumu okur, olayları ona iletir. Çizim [ResultContent]'te. */
@Composable
fun ResultScreen(vm: AppViewModel) {
    val r = vm.report ?: return
    val piece = vm.piece ?: return
    ResultContent(
        r = r, score = piece.score, newRecord = vm.newRecord, toleransCent = vm.prefs.toleranceCents.toDouble(),
        onBack = vm::back, onPracticeMeasures = vm::practiceMeasures, onShareResult = vm::shareResult,
        onExportCsv = vm::ayrintiyiPaylas, onSingAgain = { vm.startSession(Mode.SING) },
        hazirlayan = vm.korist.hazirlayan,
        hataGorunur = vm.korist.hataDugmesiGorunur, onHataPaketi = vm::hataPaketiPaylas,
        gecmis = vm.gecmis, simdiMs = remember(r) { System.currentTimeMillis() },
        kayitKalitesiNotu = remember(piece) { vm.library.kayitKalitesiNotu(piece.entry.id) },
        tempoYuzde = vm.prefs.tempoPercent, onCalismaPlani = vm::calismaPlaniniUygula,
        onCalismaPlaniDinle = vm::calismaPlaniniDinle,
        girisler = vm.girisOzeti,
        onSonucDosyasi = vm::sonucDosyasiPaylas,
        kendiSesiVar = remember(r) { vm.kendiSesiVar() },
        kendiniDinliyor = vm.kendiniDinliyor,
        onKendiniDinle = vm::kendiniDinle,
    )
    // V10: ekrandan çıkınca çalma durur
    DisposableEffect(Unit) { onDispose { vm.kendiniDinlemeyiDurdur() } }
}

/** Sonuç ekranının çizimi: yalnız değişmez veri ve olay geri çağrıları alır (örnek veriyle çizilebilir, test edilebilir). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResultContent(
    r: PerformanceReport,
    score: Score,
    newRecord: Boolean,
    toleransCent: Double,
    onBack: () -> Unit,
    onPracticeMeasures: (IntRange) -> Unit,
    onShareResult: () -> Unit,
    onExportCsv: () -> Unit,
    onSingAgain: () -> Unit,
    /** K-030, G7 §4.3: geliştirici ve hazırlayan araçları (nota nota CSV) yalnız "Eser hazırlayan benim" açıkken. */
    hazirlayan: Boolean = false,
    /** EK3 X0: "Bu sonuç yanlış" (V1'den beri uygulamada her zaman görünür; önizlemede kapalı). */
    hataGorunur: Boolean = false,
    onHataPaketi: (String, Boolean, String?) -> Unit = { _, _, _ -> },
    /** Görev 7 §6.1: bu eser ve partinin son denemeleri (eskiden yeniye, bu deneme dâhil) ve "şimdi" (geçen hafta hesabı). */
    gecmis: List<com.notauyumu.core.Deneme> = emptyList(),
    simdiMs: Long = 0L,
    /** Görev 7 §6.2: eserin parti kaydında öbür partiler duyuluyor; puanlar yol gösterici (küçük not). */
    kayitKalitesiNotu: Boolean = false,
    /** K-091 (v7): şimdiki tempo yüzdesi ve çalışma planı düğmesi (aralık, önerilen tempo ya da null). */
    tempoYuzde: Int = 100,
    onCalismaPlani: (IntRange, Int?) -> Unit = { r, _ -> onPracticeMeasures(r) },
    /** K-105 (v7): çok zayıf döngüde "Önce dinle" (aralık, önerilen tempo ya da null). */
    onCalismaPlaniDinle: (IntRange, Int?) -> Unit = { _, _ -> },
    /** V3: giriş zamanlaması (yalnız bilgi). */
    girisler: com.notauyumu.core.GirisZamanlamasi.Ozet? = null,
    /** V4: şef için sonuç dosyası. */
    onSonucDosyasi: () -> Unit = {},
    kendiSesiVar: Boolean = false,
    kendiniDinliyor: Boolean = false,
    onKendiniDinle: () -> Unit = {},
) {
    val pct = (r.overall * 100).roundToInt()
    val anim = remember { Animatable(0f) }
    // Halka sıfırdan dolar (giriş hareketi); değer yalnız Canvas çiziminde okunur, ekran her karede yeniden oluşturulmaz
    LaunchedEffect(r) { anim.animateTo(r.overall.toFloat(), tween(Hareket.DOLUM, easing = Hareket.Vurgulu)) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Text(r.lineName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val genelRenk = PuanRengi.of(r.overall)
            Box(Modifier.size(200.dp).padding(top = 8.dp).testTag(PUAN_GOSTERGESI).semantics { puanRengi = genelRenk }, contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 14.dp.toPx()
                    val inset = w / 2
                    val sz = Size(size.width - w, size.height - w)
                    drawArc(Palette.Line, 135f, 270f, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                    drawArc(Palette.puan(genelRenk), 135f, 270f * anim.value, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.yuzde, pct), style = MaterialTheme.typography.displaySmall)
                    Text(stringResource(verdict(r.overall)), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
            }
            if (newRecord) Text(stringResource(R.string.en_iyi_sonucun), color = Palette.Accent, style = MaterialTheme.typography.titleMedium)
            if (gecmis.size >= 2) GecmisGrafigi(gecmis, Modifier.fillMaxWidth())
            val gelisme = remember(gecmis, simdiMs) { com.notauyumu.core.IlerlemeGecmisi.enCokGelisen(gecmis, simdiMs) }
            if (gelisme != null) Insight(
                stringResource(if (score.fromRecording) R.string.gecmis_gelisme_bolum else R.string.gecmis_gelisme, gelisme.etiket,
                    (gelisme.once * 100).roundToInt(), (gelisme.sonra * 100).roundToInt()),
                Modifier.fillMaxWidth().testTag(GECMIS_GELISME),
            )

            // GOREV-5 T6: tavsiye yalnız eğilim ≥ 15 cent ve notaların en az %30'u tolerans dışındaysa (karar çekirdekte)
            val egilim = remember(r, toleransCent) { Sonuc.egilim(r, toleransCent) }
            Insight(egilim?.let {
                when (it.yon) {
                    EgilimYonu.TIZ -> stringResource(if (it.biraz) R.string.egilim_tiz else R.string.egilim_tiz_cok, it.cent)
                    EgilimYonu.PES -> stringResource(if (it.biraz) R.string.egilim_pes else R.string.egilim_pes_cok, it.cent)
                    EgilimYonu.DENGEDE -> stringResource(R.string.egilim_dengede)
                }
            }, Modifier.fillMaxWidth())
            // V3: susmadan sonraki girişler (puanı değiştirmez; ölçülemeyen girişte bir şey denmez)
            girisler?.let { g -> GirisMetni(g, score)?.let { Insight(it, Modifier.fillMaxWidth().testTag(GIRIS_ZAMANLAMASI)) } }
            // GOREV-3-EK §2.1: kayda oturmayan ölçüler puana katılmadı
            if (r.degerlendirilenOlcuOrani < 0.999) Insight(stringResource(R.string.degerlendirilen_olcu_orani, (r.degerlendirilenOlcuOrani * 100).roundToInt()), Modifier.fillMaxWidth())
            if (r.kayitKontrolOnerilir) Insight(stringResource(R.string.kayit_form_kontrol), Modifier.fillMaxWidth())
            // Görev 7 Ek 1 §1.4 + K-115: değerlendirilemeyen (gri) notalar tek kutuda; neden biliniyorsa neden ve puan tabanı
            val nedenler = remember(r) { com.notauyumu.core.NedenKodu.degerlendirilemeyenOzeti(r.notes) }
            val icerde = (r.evaluatedRatio * 100).roundToInt()
            if (nedenler.isNotEmpty()) {
                val parcalar = nedenler.map { (k, n) ->
                    when (k) {
                        "kisa" -> stringResource(R.string.neden_kisa, n)
                        "belirsiz" -> stringResource(R.string.neden_belirsiz, n)
                        "hizalama" -> stringResource(R.string.neden_hizalama, n)
                        else -> stringResource(R.string.neden_arkaplan, n)
                    }
                }
                val arkaplan = nedenler.any { (k, _) -> k != "kisa" && k != "belirsiz" && k != "hizalama" }
                val metin = listOfNotNull(
                    stringResource(R.string.neden_ozet_bas, parcalar.joinToString(", ")),
                    if (r.evaluatedRatio < 0.999) stringResource(R.string.puan_tabani, icerde) else null,
                    if (arkaplan) stringResource(R.string.sessiz_yer_onerisi) else null,
                ).joinToString(" ")
                Insight(metin, Modifier.fillMaxWidth())
            } else if (r.evaluatedRatio < 0.999) {
                Insight(stringResource(R.string.gri_puan_tabani, 100 - icerde, icerde), Modifier.fillMaxWidth())
            }
            if (kayitKalitesiNotu) Text(stringResource(R.string.kayit_kalitesi_notu), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                modifier = Modifier.fillMaxWidth().testTag(KAYIT_KALITESI_NOTU))
            if (r.voicedRatio < 0.45) Insight(stringResource(R.string.mikrofon_az_duydu, (r.voicedRatio * 100).roundToInt()), Modifier.fillMaxWidth())

            if (r.measures.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(if (score.fromRecording) R.string.bolumler else R.string.olculer))
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        r.measures.forEach { m ->
                            val calisEtiketi = stringResource(if (score.fromRecording) R.string.bu_bolumu_calis else R.string.bu_olcuyu_calis)
                            // G7 §4.2: renk kutunun zemininde ve alt çizgisinde; sayı her renkte metin renginde (okunurluk)
                            val pr = PuanRengi.of(m.accuracy)
                            val renk = Palette.puan(pr)
                            Column(
                                Modifier.widthIn(min = 48.dp).clip(MaterialTheme.shapes.small)
                                    .background(renk.copy(alpha = 0.22f).compositeOver(Palette.Surface))
                                    .drawBehind { val h = 4.dp.toPx(); drawRect(renk, Offset(0f, size.height - h), Size(size.width, h)) }
                                    .testTag(OLCU_KUTUSU).semantics { puanRengi = pr }
                                    .clickable(onClickLabel = calisEtiketi, role = Role.Button) { onPracticeMeasures(m.measureIndex..m.measureIndex) }
                                    .padding(top = 6.dp, bottom = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(m.label, style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                                Text("${(m.accuracy * 100).roundToInt()}", style = MaterialTheme.typography.titleMedium, color = Palette.Text, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 4.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(if (score.fromRecording) R.string.bolume_dokun else R.string.olcuye_dokun), style = MaterialTheme.typography.bodyMedium, color = Palette.Muted)
                }
            }

            // GOREV-5 T5: en fazla 3 döngü, her biri en fazla 2 ölçü; eşiği geçen ölçüler girmez (karar çekirdekte)
            val zor = remember(r) { Sonuc.zorYerler(r.measures) }
            if (zor.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    SectionLabel(stringResource(R.string.zor_yerler_baslik))
                    Spacer(Modifier.height(6.dp))
                    val etiketler = zor.map { z ->
                        when {
                            z.ilk == z.son -> stringResource(if (score.fromRecording) R.string.zor_yer_bolum else R.string.zor_yer_olcu, z.ilkEtiket)
                            else -> stringResource(if (score.fromRecording) R.string.zor_yer_bolumler else R.string.zor_yer_olculer, z.ilkEtiket, z.sonEtiket)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        zor.forEachIndexed { i, z ->
                            OutlinedButton(onClick = { onPracticeMeasures(z.ilk..z.son) }, modifier = Modifier.heightIn(min = 52.dp), shape = MaterialTheme.shapes.small) {
                                Icon(Icons.Outlined.Repeat, null); Spacer(Modifier.width(8.dp)); Text(etiketler[i])
                            }
                        }
                    }
                    // K-093 (v7 P3): zor yerin türü (aynı yöne sapma ya da duyulmayan ses); karar çekirdekte
                    val ipuclari = remember(r, toleransCent) { zor.map { Sonuc.zorYerIpucu(r, it.ilk, it.son, toleransCent) } }
                    ipuclari.forEachIndexed { i, ip ->
                        if (ip != null) Text(
                            when (ip.tur) {
                                com.notauyumu.core.IpucuTuru.PES -> stringResource(R.string.zor_yer_ipucu_pes, etiketler[i], ip.cent)
                                com.notauyumu.core.IpucuTuru.TIZ -> stringResource(R.string.zor_yer_ipucu_tiz, etiketler[i], ip.cent)
                                com.notauyumu.core.IpucuTuru.SESSIZ -> stringResource(R.string.zor_yer_ipucu_sessiz, etiketler[i])
                                com.notauyumu.core.IpucuTuru.ATLAMA -> stringResource(R.string.zor_yer_ipucu_atlama, etiketler[i], aralikAdi(ip.yarimSes)) // K-104
                            },
                            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                            modifier = Modifier.padding(top = 6.dp).testTag(ZOR_YER_IPUCU),
                        )
                    }
                }
            }
            // K-091 (v7 pedagoji): son denemelerde ısrarla zayıf kalan yerler ve tempo önerisi (karar çekirdekte)
            val plan = remember(gecmis, tempoYuzde) { com.notauyumu.core.CalismaPlani.oner(gecmis, tempoYuzde) }
            if (plan != null) Column(Modifier.fillMaxWidth().testTag(CALISMA_PLANI)) {
                plan.oturan?.let { o ->
                    Insight(
                        stringResource(if (score.fromRecording) R.string.calisma_plani_oturan_bolum else R.string.calisma_plani_oturan, o.etiket,
                            (o.once * 100).roundToInt(), (o.simdi * 100).roundToInt()),
                        Modifier.fillMaxWidth(),
                    )
                    if (plan.yerler.isNotEmpty()) Spacer(Modifier.height(10.dp))
                }
                if (plan.hizlandir != null && plan.hizlandirAralik != null) {
                    Insight(stringResource(R.string.calisma_plani_hizlandir), Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onCalismaPlani(plan.hizlandirAralik!!, plan.hizlandir) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.small,
                    ) { Text(stringResource(R.string.calisma_plani_hizlandir_dugme, plan.hizlandir!!)) }
                    if (plan.yerler.isNotEmpty()) Spacer(Modifier.height(10.dp))
                }
                if (plan.yerler.isNotEmpty()) {
                    SectionLabel(stringResource(R.string.calisma_plani_baslik))
                    Spacer(Modifier.height(6.dp))
                    plan.yerler.forEachIndexed { i, y ->
                        val tempo = if (i == 0) plan.tempoYuzde else null
                        val yer = when {
                            y.ilk == y.son -> stringResource(if (score.fromRecording) R.string.zor_yer_bolum else R.string.zor_yer_olcu, y.ilkEtiket)
                            else -> stringResource(if (score.fromRecording) R.string.zor_yer_bolumler else R.string.zor_yer_olculer, y.ilkEtiket, y.sonEtiket)
                        }
                        OutlinedButton(
                            onClick = { onCalismaPlani(y.ilk..y.son, tempo) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.small,
                        ) {
                            Icon(Icons.Outlined.Repeat, null); Spacer(Modifier.width(8.dp))
                            Text(if (tempo != null) stringResource(R.string.calisma_plani_tempo, yer, tempo) else yer)
                        }
                        Text(
                            if (tempo != null) stringResource(R.string.calisma_plani_not_tempo, y.denemeSayisi, y.zayifDeneme, tempo)
                            else stringResource(R.string.calisma_plani_not, y.denemeSayisi, y.zayifDeneme),
                            style = MaterialTheme.typography.bodyMedium, color = Palette.Muted,
                        )
                        // K-105 (v7 P5): çok zayıf döngüde söylemeden önce dinleme önerisi (karar çekirdekte)
                        if (y.onceDinle) {
                            Text(
                                stringResource(R.string.calisma_plani_once_dinle_not, (y.ortalama * 100).roundToInt()),
                                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, modifier = Modifier.padding(top = 4.dp),
                            )
                            TextButton(
                                onClick = { onCalismaPlaniDinle(y.ilk..y.son, tempo) },
                                modifier = Modifier.heightIn(min = 48.dp).testTag(ONCE_DINLE),
                            ) { Text(stringResource(R.string.calisma_plani_once_dinle)) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            OutlinedButton(onClick = onShareResult, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = MaterialTheme.shapes.small) {
                Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.sonucu_gonder))
            }
            Text(stringResource(R.string.sonuc_paylasim_notu), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            // V10: koristin kendi söyleyişi (bellekteki mikrofon sesi; dosyaya yazılmaz)
            if (kendiSesiVar) TextButton(onClick = onKendiniDinle, modifier = Modifier.heightIn(min = 48.dp).testTag(KENDINI_DINLE)) {
                Text(stringResource(if (kendiniDinliyor) R.string.kendini_dinle_durdur else R.string.kendini_dinle))
            }
            // V4: şefin özet tablosu için küçük sonuç dosyası (ses ve isim yok)
            TextButton(onClick = onSonucDosyasi, modifier = Modifier.heightIn(min = 48.dp).testTag(SONUC_DOSYASI)) { Text(stringResource(R.string.sonuc_dosyasi_gonder)) }
            if (hazirlayan) TextButton(onClick = onExportCsv, modifier = Modifier.testTag(CSV_DUGMESI)) { Text(stringResource(R.string.csv_aktar), color = Palette.Muted) }
            if (hataGorunur) HataBildirDugmesi(onHataPaketi)
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = onSingAgain,
            modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp), shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.Accent, contentColor = Palette.OnAccent),
        ) { Icon(Icons.Outlined.Mic, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.tekrar_soyle), style = MaterialTheme.typography.labelLarge) }
    }
}

/** Ekran testleri için: puan göstergesinin ve ölçü kutularının renk kararı (G7 §4.2). */
val PuanRengiAnahtari = SemanticsPropertyKey<PuanRengi>("PuanRengi")
var SemanticsPropertyReceiver.puanRengi by PuanRengiAnahtari
const val PUAN_GOSTERGESI = "puan-gostergesi"
const val OLCU_KUTUSU = "olcu-kutusu"
const val GECMIS_GRAFIGI = "gecmis-grafigi"
const val GECMIS_GELISME = "gecmis-gelisme"
const val CALISMA_PLANI = "calisma-plani"
const val ZOR_YER_IPUCU = "zor-yer-ipucu"
const val ONCE_DINLE = "once-dinle"

/** K-104: aralığın adı (yarım ses; 5..12, daha genişi tek ad). Web'de metinler.ts aralikAdi ile aynı. */
@Composable
fun aralikAdi(yarimSes: Int): String = stringResource(
    when (yarimSes) {
        5 -> R.string.aralik_5; 6 -> R.string.aralik_6; 7 -> R.string.aralik_7; 8 -> R.string.aralik_8
        9 -> R.string.aralik_9; 10 -> R.string.aralik_10; 11 -> R.string.aralik_11; 12 -> R.string.aralik_12
        else -> R.string.aralik_genis
    }
)
const val KAYIT_KALITESI_NOTU = "kayit-kalitesi-notu"
const val CSV_DUGMESI = "csv-aktar"

@StringRes
private fun verdict(a: Double) = when {
    a >= 0.9 -> R.string.hukum_temiz
    a >= 0.75 -> R.string.hukum_iyi
    a >= 0.55 -> R.string.hukum_oturuyor
    else -> R.string.hukum_zaman_ver
}

/**
 * Görev 7 §6.1: son denemelerin genel puanı, küçük çizgi grafik (eskiden yeniye; son nokta bu deneme, büyük).
 * Ekran okuyucu yüzdeleri sırayla duyar.
 */
@Composable
private fun GecmisGrafigi(gecmis: List<com.notauyumu.core.Deneme>, modifier: Modifier = Modifier) {
    val yuzdeler = gecmis.map { (it.genel * 100).roundToInt() }
    val aciklama = stringResource(R.string.gecmis_aciklama, gecmis.size, yuzdeler.joinToString(", ") { "%$it" })
    Column(modifier.clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(14.dp)) {
        Text(stringResource(R.string.gecmis_baslik), style = MaterialTheme.typography.labelLarge, color = Palette.Muted)
        Spacer(Modifier.height(8.dp))
        val cizgi = Palette.Line; val vurgu = Palette.Accent
        Canvas(Modifier.fillMaxWidth().height(56.dp).testTag(GECMIS_GRAFIGI).semantics { contentDescription = aciklama }) {
            val pay = 6.dp.toPx()
            val w = size.width - 2 * pay; val h = size.height - 2 * pay
            fun nokta(i: Int) = Offset(pay + if (gecmis.size == 1) w / 2 else w * i / (gecmis.size - 1), pay + h * (1 - gecmis[i].genel.toFloat().coerceIn(0f, 1f)))
            drawLine(cizgi, Offset(pay, pay + h), Offset(pay + w, pay + h), 1.dp.toPx())
            for (i in 1 until gecmis.size) drawLine(vurgu, nokta(i - 1), nokta(i), 2.dp.toPx(), StrokeCap.Round)
            for (i in gecmis.indices) drawCircle(if (i == gecmis.lastIndex) vurgu else Palette.puan(PuanRengi.of(gecmis[i].genel)), (if (i == gecmis.lastIndex) 5f else 3.5f).dp.toPx(), nokta(i))
        }
    }
}

const val GIRIS_ZAMANLAMASI = "giris-zamanlamasi"
const val SONUC_DOSYASI = "sonuc-dosyasi"
const val KENDINI_DINLE = "kendini-dinle"

/** V3: giriş zamanlaması metni; söylenecek bir şey yoksa null. En çok 3 giriş, zaman sırasıyla. */
@Composable
private fun GirisMetni(g: com.notauyumu.core.GirisZamanlamasi.Ozet, score: Score): String? {
    val tr = java.util.Locale.forLanguageTag("tr")
    fun sn(x: Double) = String.format(tr, "%.1f", kotlin.math.abs(x))
    val parcalar = ArrayList<String>()
    g.genelKaymaSn?.let { k -> parcalar += stringResource(if (k > 0) R.string.giris_genel_gec else R.string.giris_genel_erken, sn(k)) }
    val referans = g.genelKaymaSn ?: 0.0
    val uyarilar = g.uyarilar.sortedBy { it.nota.startSec }
    for (u in uyarilar.take(3)) {
        val etiket = score.measures.getOrNull(u.nota.measureIndex - 1)?.label ?: "${u.nota.measureIndex}"
        val gec = u.karar == com.notauyumu.core.GirisZamanlamasi.Karar.GEC
        val fark = sn((u.sapmaSn ?: 0.0) - referans)
        parcalar += when {
            score.fromRecording -> stringResource(if (gec) R.string.giris_gec_bolum else R.string.giris_erken_bolum, etiket, fark)
            else -> stringResource(if (gec) R.string.giris_gec else R.string.giris_erken, etiket, fark)
        }
    }
    if (uyarilar.size > 3) parcalar += stringResource(R.string.giris_daha, uyarilar.size - 3)
    return parcalar.takeIf { it.isNotEmpty() }?.joinToString(" ")
}

@Composable
private fun Insight(text: String?, modifier: Modifier = Modifier) {
    if (text == null) return
    Text(
        text,
        modifier.clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(14.dp),
        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start,
    )
}
