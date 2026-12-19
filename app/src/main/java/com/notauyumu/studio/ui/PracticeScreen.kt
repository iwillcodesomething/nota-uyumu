package com.notauyumu.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.notauyumu.studio.R
import androidx.compose.ui.unit.sp
import com.notauyumu.core.CanliSapma
import com.notauyumu.core.EgilimYonu
import com.notauyumu.core.Gosterge
import com.notauyumu.core.Grade
import com.notauyumu.core.Pitch
import com.notauyumu.core.OlcuGuveni
import kotlin.math.abs
import kotlin.math.roundToInt

private const val VISIBLE_SEC = 5.0
private const val PLAYHEAD = 0.28f

@Composable
fun PracticeScreen(vm: AppViewModel) {
    val s = vm.session ?: return
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(s) {
        while (true) { withFrameNanos { }; vm.tick() }
    }
    // Görev 7 §5.3: renk açıklaması ilk Söyle'de bir kez
    LaunchedEffect(s) { if (vm.mode == Mode.SING) vm.renkAciklamasiIlkKez() }

    // Görev 7 §6.4: geniş pencerede (WindowSizeClass genişliği Medium ya da Expanded: tablet, yatay telefon) iki sütun:
    // solda nota (rulo), sağda kontroller. Bölünmüş ekranda pencere daralınca tek sütuna döner.
    val ikiSutun = ikiSutunMu()
    Column(Modifier.fillMaxSize().testTag(if (ikiSutun) CALISMA_IKI_SUTUN else CALISMA_TEK_SUTUN)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.geri)) }
            Column(Modifier.weight(1f)) {
                Text(s.line.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(
                    durumMetni(vm, s),
                    style = MaterialTheme.typography.labelMedium, color = Palette.Muted,
                )
            }
            val konumSablonu = stringResource(if (s.score.fromRecording) R.string.pratik_bolum else R.string.pratik_olcu)
            FrameText(vm, s) { konumSablonu.format(s.measureLabelAt(maxOf(s.now, s.from))) }
            IconButton(onClick = { if (vm.renkAciklamasiAcik) vm.renkAciklamasiKapat() else vm.renkAciklamasiAc() }) {
                Icon(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.renk_baslik), tint = Palette.Muted)
            }
        }
        FrameProgress(vm, s)
        if (s.esliksiz) VurusGostergesi(vm, s)
        GorunumSecimi(vm)
        if (ikiSutun) Row(Modifier.weight(1f).fillMaxWidth()) {
            NotaAlani(vm, s, Modifier.weight(0.62f).fillMaxHeight())
            Column(Modifier.weight(0.38f).fillMaxHeight().testTag(CALISMA_KONTROLLER), verticalArrangement = Arrangement.Center) {
                Hud(vm, s)
                BitirDugmesi(vm)
            }
        } else {
            NotaAlani(vm, s, Modifier.weight(1f).fillMaxWidth())
            Box(Modifier.testTag(CALISMA_KONTROLLER)) { Column { Hud(vm, s); BitirDugmesi(vm) } }
        }
    }
}

/** Görev 7 §6.4: pencere genişliği sınıfı Compact değilse iki sütun (Material 3 WindowSizeClass eşikleri, 600 dp). */
@OptIn(androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
internal fun ikiSutunMu(): Boolean {
    val c = androidx.compose.ui.platform.LocalConfiguration.current
    val sinif = androidx.compose.material3.windowsizeclass.WindowSizeClass.calculateFromSize(
        androidx.compose.ui.unit.DpSize(c.screenWidthDp.dp, c.screenHeightDp.dp),
    )
    return sinif.widthSizeClass != androidx.compose.material3.windowsizeclass.WindowWidthSizeClass.Compact
}

internal const val CALISMA_IKI_SUTUN = "calisma-iki-sutun"
internal const val CALISMA_TEK_SUTUN = "calisma-tek-sutun"
internal const val CALISMA_NOTA = "calisma-nota"
internal const val CALISMA_KONTROLLER = "calisma-kontroller"

/** Görev 7 §5.1: porte (varsayılan) ya da piyano rulosu; portede öbür partileri gizleme. Seçim hatırlanır. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GorunumSecimi(vm: AppViewModel) {
    val secenekler = listOf(CalismaGorunumu.PORTE to stringResource(R.string.gorunum_porte), CalismaGorunumu.RULO to stringResource(R.string.gorunum_rulo))
    val baslik = stringResource(R.string.gorunum_baslik)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        androidx.compose.material3.SingleChoiceSegmentedButtonRow(Modifier.weight(1f).semantics { contentDescription = baslik }) {
            secenekler.forEachIndexed { i, (g, ad) ->
                SegmentedButton(
                    selected = vm.gorunum == g,
                    onClick = { vm.gorunumSec(g) },
                    shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(i, secenekler.size),
                    colors = androidx.compose.material3.SegmentedButtonDefaults.colors(activeContainerColor = Palette.Accent.copy(alpha = 0.18f), activeContentColor = Palette.Accent, inactiveContainerColor = Palette.Surface),
                    modifier = Modifier.testTag(if (g == CalismaGorunumu.PORTE) GORUNUM_PORTE else GORUNUM_RULO),
                ) { Text(ad, maxLines = 1) }
            }
        }
        if (vm.gorunum == CalismaGorunumu.PORTE) Row(
            Modifier.heightIn(min = 48.dp).toggleable(value = vm.digerleriGizli, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { vm.digerleriGizle(it) }),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Checkbox(checked = vm.digerleriGizli, onCheckedChange = null)
            Text(stringResource(R.string.digerlerini_gizle), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
        }
    }
}

internal const val GORUNUM_PORTE = "gorunum-porte"
internal const val GORUNUM_RULO = "gorunum-rulo"

/** Porte ya da rulo ve üstündeki renk açıklaması kartı. Porte kütüphanesi yüklenemezse rulo gösterilir. */
@Composable
private fun NotaAlani(vm: AppViewModel, s: SessionView, modifier: Modifier) {
    Box(modifier.testTag(CALISMA_NOTA)) {
        if (vm.gorunum == CalismaGorunumu.PORTE && !vm.porte.basarisiz) {
            PorteGorunumu(vm, s, stringResource(R.string.porte_aciklama, s.line.name), Modifier.fillMaxSize().background(Palette.Surface))
        } else PianoRoll(vm, s, Modifier.fillMaxSize())
        if (vm.renkAciklamasiAcik) RenkAciklamasi(onKapat = { vm.renkAciklamasiKapat() }, modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun BitirDugmesi(vm: AppViewModel) {
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
        if (vm.mode == Mode.SING) Button(
            onClick = { vm.stopSession(abandon = false) }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.SurfaceHigh, contentColor = Palette.Text),
        ) { Icon(Icons.Outlined.Flag, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.bitir_degerlendir)) }
        else Button(
            onClick = { vm.stopSession(abandon = true) }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = MaterialTheme.shapes.small,
            colors = ButtonDefaults.buttonColors(containerColor = Palette.SurfaceHigh, contentColor = Palette.Text),
        ) { Icon(Icons.Filled.Stop, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.durdur)) }
    }
}

/** Üst satırdaki durum: dinliyor/söylüyor, tempo ve hoparlör ayarının durumu. */
@Composable
private fun durumMetni(vm: AppViewModel, s: SessionView): String {
    val temel = durumMetniTemel(vm, s)
    // K-131: söylerken hangi mikrofonun dinlendiği
    if (vm.mode != Mode.SING || s.speakerMode) return temel
    val mik = when (vm.mikrofonTuru) {
        com.notauyumu.studio.audio.MikrofonYolu.Tur.TELEFON -> R.string.mikrofon_telefon
        com.notauyumu.studio.audio.MikrofonYolu.Tur.KABLOLU_KULAKLIK -> R.string.mikrofon_kulaklik_kablolu
        com.notauyumu.studio.audio.MikrofonYolu.Tur.BLUETOOTH_KULAKLIK -> R.string.mikrofon_kulaklik_bt
        null -> return temel
    }
    return stringResource(R.string.pratik_durum_ekli, temel.trimEnd('.'), stringResource(mik))
}

@Composable
private fun durumMetniTemel(vm: AppViewModel, s: SessionView): String {
    // Görev 4 B: hangi tempo ve hızda çalındığı ("Kayıttaki tempo, %100" ya da "%80, 72 vuruş/dk")
    val t = s.tempoMetni
    val durum = vm.hoparlorDurumu
    val temel = when {
        vm.mode != Mode.SING -> if (t.isNotEmpty()) stringResource(R.string.pratik_dinliyorsun_tempo, t) else stringResource(R.string.pratik_dinliyorsun)
        s.esliksiz -> return if (t.isNotEmpty()) stringResource(R.string.pratik_esliksiz_tempo, t) else stringResource(R.string.pratik_esliksiz)
        s.speakerMode -> return if (durum != null) stringResource(R.string.pratik_hoparlor_durum, durum) else stringResource(R.string.pratik_hoparlor)
        else -> if (t.isNotEmpty()) stringResource(R.string.pratik_soyluyorsun_tempo, t) else stringResource(R.string.pratik_soyluyorsun)
    }
    return if (durum != null) stringResource(R.string.pratik_durum_ekli, temel, durum) else temel
}

/**
 * Eşliksiz söylerken tempo (K-024): ölçüdeki her vuruş için bir nokta, ilk vuruş büyük. Gelen vuruşta nokta yanıp
 * söner. Hareket azaltma açıksa (sistem animasyonları kapalı) yanıp sönme yok: o anki vuruş sabit dolu gösterilir
 * ve yanında "Vuruş 2 / 4" yazar.
 */
@Composable
private fun VurusGostergesi(vm: AppViewModel, s: SessionView) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val hareketAz = remember {
        runCatching { android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    val sablon = stringResource(R.string.vurus_metni)
    val metin by remember(s) { derivedStateOf { vm.frame; s.vurus()?.first?.let { sablon.format(it.sira, it.sayi) } ?: "" } }
    val aciklama = stringResource(R.string.vurus_gostergesi)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.weight(1f).height(32.dp).semantics { contentDescription = aciklama }) {
            vm.frame // her karede yeniden çiz
            val v = s.vurus()
            val sayi = v?.first?.sayi ?: s.vuruslar.firstOrNull()?.sayi ?: 4
            val aralik = 40.dp.toPx()
            val bas = size.width / 2 - aralik * (sayi - 1) / 2
            for (i in 1..sayi) {
                val c = Offset(bas + (i - 1) * aralik, size.height / 2)
                val r = (if (i == 1) 12.dp else 8.dp).toPx()
                val simdiki = v != null && v.first.sira == i
                val parlak = when {
                    !simdiki -> 0f
                    hareketAz -> 1f
                    else -> (1f - (v!!.second / 0.3).toFloat()).coerceIn(0.25f, 1f)
                }
                drawCircle(Palette.Line, r, c)
                if (parlak > 0f) drawCircle(Palette.Accent.copy(alpha = parlak), r, c)
            }
        }
        if (hareketAz) Text(metin, style = MaterialTheme.typography.labelLarge, color = Palette.Text, modifier = Modifier.padding(start = 12.dp))
    }
}

/**
 * vm.frame her karede artar. Metin her karede hesaplanır ama yalnız değiştiğinde (ölçü geçince) yeniden çizilir:
 * derivedStateOf kare sayacını okur, sonucu eşitse bu kapsamı geçersiz kılmaz.
 */
@Composable
private fun FrameText(vm: AppViewModel, s: SessionView, text: () -> String) {
    val metin by remember(s) { derivedStateOf { vm.frame; text() } }
    Text(metin, style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
}

@Composable
private fun FrameProgress(vm: AppViewModel, s: SessionView) {
    // Kare sayacı yalnız çizimde okunur (progress lambdası): çubuk her karede yeniden çizilir, ekran oluşturulmaz
    LinearProgressIndicator(
        progress = { vm.frame; s.progress() },
        modifier = Modifier.fillMaxWidth().height(3.dp),
        color = Palette.Accent, trackColor = Palette.Line, drawStopIndicator = {},
    )
}

@Composable
private fun PianoRoll(vm: AppViewModel, s: SessionView, modifier: Modifier) {
    val tm = rememberTextMeasurer()
    // Görev 7 §5.2: dikey ölçek partinin aralığı ±2 yarım ses (web ile aynı çekirdek hesabı)
    val aralik = remember(s.line) { com.notauyumu.core.RuloGosterimi.aralik(s.line) }
    val lo = aralik.first
    val hi = aralik.last
    val hazirlan = stringResource(R.string.pratik_hazirlan)
    val oturmadi = stringResource(R.string.kayit_tam_oturmadi)
    // GOREV-3-EK §2.1: kayda tam oturmayan ölçüler (1 tabanlı sıra); notaları gri, puana katılmaz
    val guvensiz = remember(s.score) { s.score.measures.filter { !OlcuGuveni.guvenilir(it) }.map { it.index }.toSet() }
    val dinleSayim = stringResource(R.string.pratik_dinle_sayim)
    Canvas(modifier.background(Palette.Surface)) {
        @Suppress("UNUSED_VARIABLE") val f = vm.frame // her karede yeniden çiz
        val now = s.now
        val pps = size.width / VISIBLE_SEC.toFloat()
        val px = size.width * PLAYHEAD
        val rows = hi - lo + 1
        val rowH = size.height / rows
        fun x(t: Double) = px + ((t - now) * pps).toFloat()
        fun y(m: Double) = size.height - ((m - lo + 0.5) * rowH).toFloat()
        val tStart = now - PLAYHEAD * VISIBLE_SEC
        val tEnd = now + (1 - PLAYHEAD) * VISIBLE_SEC

        // Kayan porte: her Do ve Sol'da ince referans çizgisi, Do'da etiket (web ile aynı görünüm)
        for (m in lo..hi) {
            val pc = Math.floorMod(m, 12)
            if (pc == 0 || pc == 7) {
                val cy = y(m.toDouble())
                drawLine(if (pc == 0) Palette.Line else Palette.Staff, Offset(0f, cy), Offset(size.width, cy), if (pc == 0) 1.5f else 1f)
                if (pc == 0) label(tm, Pitch.name(m), Offset(6.dp.toPx(), cy - 8.dp.toPx()), Palette.Muted, 10, center = false)
            }
        }
        // Kayda oturmayan ölçüler: soluk zemin ve kısa açıklama
        for (m in s.score.measures) {
            if (m.index !in guvensiz || m.endSec < tStart || m.startSec > tEnd) continue
            val x0 = x(m.startSec).coerceAtLeast(0f); val x1 = x(m.endSec).coerceAtMost(size.width)
            drawRect(Palette.Muted.copy(alpha = 0.12f), Offset(x0, 0f), Size((x1 - x0).coerceAtLeast(0f), size.height))
            label(tm, oturmadi, Offset(x0 + 6.dp.toPx(), size.height - 14.dp.toPx()), Palette.Muted, 11, center = false)
        }
        // Ölçü çizgileri
        for (m in s.score.measures) {
            if (m.startSec < tStart - 1 || m.startSec > tEnd) continue
            val mx = x(m.startSec)
            drawLine(Palette.Line, Offset(mx, 0f), Offset(mx, size.height), 1.5f)
            label(tm, m.label, Offset(mx + 4.dp.toPx(), 10.dp.toPx()), Palette.Muted, 10, center = false)
        }
        // Çalışılan aralık dışını karart
        if (s.from > tStart) drawRect(Palette.Ink.copy(alpha = 0.7f), Offset(0f, 0f), Size(x(s.from).coerceAtLeast(0f), size.height))
        if (s.until < tEnd) { val ux = x(s.until); drawRect(Palette.Ink.copy(alpha = 0.7f), Offset(ux, 0f), Size(size.width - ux, size.height)) }

        // Hedef notalar
        val radius = CornerRadius(6.dp.toPx())
        val barH = rowH * 0.78f
        for (n in s.line.notes) {
            if (n.endSec < tStart || n.startSec > tEnd) continue
            val left = x(n.startSec) + 1.5f
            val right = x(n.endSec) - 1.5f
            val cy = y(n.midi.toDouble())
            val active = now >= n.startSec && now < n.endSec
            val past = n.endSec <= now
            val color = when {
                n.measureIndex in guvensiz -> Palette.Muted.copy(alpha = if (active) 0.55f else 0.35f)
                active -> Palette.Accent
                past && vm.mode == Mode.SING -> s.noteAccuracy(n)?.let { Palette.accuracy(it).copy(alpha = 0.75f) } ?: Palette.Target.copy(alpha = 0.3f)
                past -> Palette.Target.copy(alpha = 0.3f)
                else -> Palette.Target.copy(alpha = 0.55f)
            }
            drawRoundRect(color, Offset(left, cy - barH / 2), Size((right - left).coerceAtLeast(2f), barH), radius)
            if (right - left > 30.dp.toPx() && barH > 11.dp.toPx())
                label(tm, Pitch.solfege(n.midi), Offset(left + 6.dp.toPx(), cy), if (active) Palette.OnAccent else Palette.Text, 11, center = false, bold = true)
            n.lyric?.let { label(tm, it, Offset(left + 2.dp.toPx(), cy + barH / 2 + 8.dp.toPx()), if (active) Palette.Text else Palette.Muted, 11, center = false) }
        }
        // Legato bağı (G5 T10): sonraki notaya bağlı notadan ona alttan eğri
        for ((i, n) in s.line.notes.withIndex()) {
            if (!n.legato || n.endSec < tStart - 1 || n.startSec > tEnd) continue
            val m = s.line.notes.getOrNull(i + 1) ?: continue
            val ax = (x(n.startSec) + x(n.endSec)) / 2; val bx = (x(m.startSec) + x(m.endSec)) / 2
            val ay = y(n.midi.toDouble()) + barH / 2 + 2.dp.toPx(); val by = y(m.midi.toDouble()) + barH / 2 + 2.dp.toPx()
            val yol = Path().apply { moveTo(ax, ay); quadraticBezierTo((ax + bx) / 2, maxOf(ay, by) + 10.dp.toPx(), bx, by) }
            drawPath(yol, Palette.Muted, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
        }

        // Söylenen perde izi (Görev 7 §5.2: gösterim için yumuşatılmış; ses yokken ve nota değişiminde kesilir)
        if (vm.mode == Mode.SING) {
            val stroke = 4.dp.toPx()
            var prev: LiveSample? = null
            for (p in s.live) {
                if (p.timeSec < tStart) { prev = p; continue }
                val pv = prev
                if (pv != null && !p.kopuk && pv.shownMidi != null && p.shownMidi != null) {
                    drawLine(
                        Palette.grade(p.grade), Offset(x(pv.timeSec), y(pv.shownMidi)), Offset(x(p.timeSec), y(p.shownMidi)),
                        stroke, StrokeCap.Round,
                    )
                }
                prev = p
            }
            val last = s.live.lastOrNull()
            val lastMidi = last?.shownMidi
            // K-089: yeni canlı göstergede (SwiftF0) ölçüm okuma çizgisinin ~0,3–0,6 sn gerisinden gelir; "son 0,4 sn"
            // ölçütü bu yüzden noktayı hiç çizdirmiyordu. Ölçüm akışı sürüyorsa nokta, ölçümün kendi zamanında çizilir.
            if (last != null && lastMidi != null && now - s.sonKareGelisi < 0.4) {
                val c = Offset(x(last.timeSec), y(lastMidi))
                drawCircle(Palette.grade(last.grade).copy(alpha = 0.25f), 14.dp.toPx(), c)
                drawCircle(Palette.grade(last.grade), 6.dp.toPx(), c)
            }
        }
        // Okuma çizgisi
        drawLine(Palette.Accent.copy(alpha = 0.7f), Offset(px, 0f), Offset(px, size.height), 2.dp.toPx())

        s.countdown()?.let { c ->
            drawRect(Palette.Ink.copy(alpha = 0.7f))
            label(tm, "$c", Offset(size.width / 2, size.height / 2), Palette.Accent, 72, center = true, bold = true)
            label(tm, if (vm.mode == Mode.SING) hazirlan else dinleSayim, Offset(size.width / 2, size.height / 2 + 60.dp.toPx()), Palette.Text, 16, center = true)
        }
    }
}

private fun DrawScope.label(tm: TextMeasurer, text: String, at: Offset, color: Color, sizeSp: Int, center: Boolean, bold: Boolean = false) {
    val layout = tm.measure(text, TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center))
    val x = if (center) at.x - layout.size.width / 2 else at.x
    drawText(layout, topLeft = Offset(x, at.y - layout.size.height / 2))
}

/** Gösterge kutusunun ekranda görünen değerleri; yalnız bunlar değişince kutu yeniden oluşturulur. */
private data class HudDurumu(val hedef: String?, val soz: String?, val varHedef: Boolean, val sapma: CanliSapma?)

/** GOREV-5 T4: o anki sapma, hedefe göre (Android ve web aynı çekirdek fonksiyonu kullanır). */
private fun SessionView.canliSapma(): CanliSapma? =
    // K-089: söylenen perde, ölçüldüğü andaki hedefle karşılaştırılır (ölçüm gecikmeli gelir; nota geçişinde yanlış yön olmasın).
    // Ölçüm akışı durduysa (susunca) eski değer gösterilmez.
    if (now - sonKareGelisi >= 0.4) null
    else Gosterge.sapma(lastSungMidi, targetsAt(lastSungT ?: now).map { it.midi }, settings.forgiveOctave)

@Composable
private fun Hud(vm: AppViewModel, s: SessionView) {
    val durum by remember(s) {
        derivedStateOf {
            vm.frame
            val t = s.targetsAt(s.now).firstOrNull()
            // Cent tam sayıya yuvarlanır: kutu yalnız gösterilen değer değişince yeniden oluşturulur
            HudDurumu(t?.let { Pitch.name(it.midi) }, t?.lyric, t != null, s.canliSapma()?.let { it.copy(cent = it.cent.roundToInt().toDouble()) })
        }
    }
    val sing = vm.mode == Mode.SING
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp)
            .clip(MaterialTheme.shapes.medium).background(Palette.Surface).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(84.dp)) {
            Text(stringResource(R.string.hedef), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
            Text(durum.hedef ?: stringResource(R.string.bos_deger), style = MaterialTheme.typography.headlineSmall, color = Palette.Text)
            Text(durum.soz ?: " ", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, maxLines = 1)
        }
        if (sing) {
            Box(Modifier.weight(1f).height(56.dp).padding(horizontal = 8.dp)) { CentsMeter(s, durum.varHedef) { vm.frame } }
            Column(Modifier.width(112.dp), horizontalAlignment = Alignment.End) {
                val sp = durum.sapma
                Text(stringResource(R.string.sen), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
                Text(
                    when (sp?.yon) {
                        null -> stringResource(R.string.bos_deger)
                        EgilimYonu.TIZ -> stringResource(R.string.canli_tiz, sp.hedefden, sp.gosterilenCent)
                        EgilimYonu.PES -> stringResource(R.string.canli_pes, sp.hedefden, sp.gosterilenCent)
                        EgilimYonu.DENGEDE -> stringResource(R.string.canli_tam, Pitch.name(sp.hedefMidi))
                    },
                    style = MaterialTheme.typography.titleSmall, color = Palette.Text, textAlign = TextAlign.End, minLines = 2, maxLines = 2,
                )
                Text(sp?.yakina?.let { stringResource(R.string.canli_yakin, it) } ?: " ", style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, maxLines = 1)
            }
        } else {
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.once_dinle),
                style = MaterialTheme.typography.bodyMedium, color = Palette.Muted, textAlign = TextAlign.End, modifier = Modifier.weight(2f),
            )
        }
    }
}

@Composable
private fun CentsMeter(s: SessionView, hasTarget: Boolean, frame: () -> Long) {
    val tol = s.settings.toleranceCents.toFloat()
    Canvas(Modifier.fillMaxSize()) {
        frame() // kare sayacı çizimde okunur: ibre her karede kayar, kutu yeniden oluşturulmaz
        val cents = s.canliSapma()?.cent // göstergedeki metinle aynı referans (hedef)
        val range = 100f
        val mid = size.width / 2
        fun cx(c: Float) = mid + (c.coerceIn(-range, range) / range) * (size.width / 2)
        val cy = size.height / 2
        drawLine(Palette.Line, Offset(0f, cy), Offset(size.width, cy), 4.dp.toPx(), StrokeCap.Round)
        drawLine(Palette.Hit.copy(alpha = 0.45f), Offset(cx(-tol), cy), Offset(cx(tol), cy), 10.dp.toPx(), StrokeCap.Round)
        drawLine(Palette.Muted, Offset(mid, cy - 10.dp.toPx()), Offset(mid, cy + 10.dp.toPx()), 1.5.dp.toPx())
        if (cents != null && hasTarget) {
            val g = when { abs(cents) <= tol -> Grade.HIT; abs(cents) < s.settings.hataCent -> Grade.NEAR; else -> Grade.MISS }
            val nx = cx(cents.toFloat())
            drawLine(Palette.grade(g), Offset(nx, cy - 16.dp.toPx()), Offset(nx, cy + 16.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.pes), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
        Text(stringResource(R.string.tiz), style = MaterialTheme.typography.labelMedium, color = Palette.Muted)
    }
}
