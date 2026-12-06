package com.notauyumu.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notauyumu.core.kontrol.HataTuru
import com.notauyumu.core.kontrol.KontrolNotasi
import com.notauyumu.core.kontrol.KontrolSonucu
import com.notauyumu.core.kontrol.NotaDurumu

/** Notanın konum kimliği (nota + ölçü); aynı konumdaki satırın [HataSatiri.kimlik]'i ile aynıdır (K-079). */
internal fun notaKimligi(n: KontrolNotasi): String = "${n.notaIndeksi}:${n.olcu}"

/** Porte çizimindeki bir notanın yeri (testler ve dokunma için). */
internal class PorteNotasi(val nota: KontrolNotasi, val x: Float, val sira: Int)

/**
 * v5 F3: kaydın kapsadığı ölçülerin porte görünümü. Mevcut ekranlarda yazılı nota çizen bir bileşen olmadığından, uygulamanın
 * kayan porte diliyle (yatay perde çizgileri, ölçü çizgileri) çizilir: her nota perdesine göre bir daire; yeşil doğru,
 * kırmızı hatalı (↑ tiz, ↓ pes, ← erken, → geç), gri değerlendirilemedi. [gri]: eşlik nedeniyle hepsi gri.
 * Dokunulan nota [onNota] ile bildirilir. Yalnız kaydın kapsadığı ölçüler çizilir; yatay kaydırılır.
 */
@Composable
internal fun KontrolPorte(
    sonuc: KontrolSonucu, gri: Boolean, secili: String?, onNota: (KontrolNotasi) -> Unit, aciklama: String, modifier: Modifier = Modifier,
) {
    val tm = rememberTextMeasurer()
    val notalar = sonuc.notalar.sortedWith(compareBy({ it.olcu }, { it.notaIndeksi }))
    // K-072: ERKEN/GEC bölüm uyarısıdır (notaya işaret konmaz; nota rengi perdeden)
    val hataTuru = remember(sonuc) {
        // FAZLA notaya işaret koymaz; birleşik hatalar açılır (K-079), aynı notada FAZLA nota hatasının üzerine yazmaz
        sonuc.hatalarAcik().filter { it.tur != HataTuru.ERKEN && it.tur != HataTuru.GEC && it.tur != HataTuru.FAZLA_NOTA }.flatMap { h -> h.notaIndeksleri.map { it to h } }.toMap()
    }
    val ortanca = remember(sonuc) { notalar.map { it.yaziliMidi }.sorted().let { if (it.isEmpty()) 64.0 else it[it.size / 2].toDouble() } }
    val kayma = 34f // dp: nota aralığı
    val olcuBosluk = 14f
    // Nota yerleri (dp)
    val yerler = remember(sonuc) {
        var x = 12f
        var onceki = Int.MIN_VALUE
        notalar.mapIndexed { i, n ->
            if (n.olcu != onceki) { if (onceki != Int.MIN_VALUE) x += olcuBosluk; onceki = n.olcu }
            PorteNotasi(n, x + kayma / 2, i).also { x += kayma }
        }
    }
    val genislik = (yerler.lastOrNull()?.x ?: 0f) + kayma
    val dogruRenk = Palette.Hit; val hataRenk = Palette.Miss; val griRenk = Palette.Target
    val cizgi = Palette.Staff; val ince = Palette.Line; val vurgu = Palette.Accent; val metin = Palette.Muted
    val kaydirma = rememberScrollState()
    androidx.compose.foundation.layout.Box(modifier.horizontalScroll(kaydirma).semantics { contentDescription = aciklama }) {
        Canvas(
            Modifier.width(maxOf(genislik, 200f).dp).height(150.dp).pointerInput(yerler) {
                detectTapGestures { o ->
                    val px = density
                    yerler.minByOrNull { kotlin.math.abs(it.x * px - o.x) }?.takeIf { kotlin.math.abs(it.x * px - o.x) < 24 * px }?.let { onNota(it.nota) }
                }
            },
        ) {
            val dp = density
            val h = size.height
            val yarim = 5.dp.toPx() // bir yarım ses
            val tabanMidi = ortanca - 8.0 // portenin alt çizgisi
            fun y(midi: Double) = (h - 34.dp.toPx() - ((midi - tabanMidi) * yarim).toFloat()).coerceIn(24.dp.toPx(), h - 6.dp.toPx())
            // 5 çizgi: 4 yarım ses arayla
            for (k in 0..4) drawLine(cizgi, Offset(0f, y(tabanMidi + k * 4)), Offset(size.width, y(tabanMidi + k * 4)), 1.dp.toPx())
            // ölçü çizgileri ve numaraları
            var onceki = Int.MIN_VALUE
            yerler.forEach { p ->
                if (p.nota.olcu != onceki) {
                    val bx = (p.x - kayma / 2 - olcuBosluk / 2) * dp
                    if (onceki != Int.MIN_VALUE) drawLine(ince, Offset(bx, y(tabanMidi + 16)), Offset(bx, y(tabanMidi)), 1.dp.toPx())
                    val r = tm.measure(p.nota.olcu.toString(), TextStyle(fontSize = 11.sp, color = metin))
                    drawText(r, topLeft = Offset((p.x - kayma / 2) * dp + 2.dp.toPx(), 2.dp.toPx()))
                    onceki = p.nota.olcu
                }
            }
            // notalar
            yerler.forEach { p ->
                val n = p.nota
                val cx = p.x * dp
                val cy = y(n.yaziliMidi.toDouble())
                val renk: Color = if (gri) griRenk else when (n.durum) {
                    NotaDurumu.DOGRU -> dogruRenk; NotaDurumu.HATALI -> hataRenk; NotaDurumu.DEGERLENDIRILEMEDI -> griRenk
                }
                val r = 7.dp.toPx()
                val eksik = !gri && n.durum == NotaDurumu.HATALI && hataTuru[n.notaIndeksi]?.tur == HataTuru.EKSIK_NOTA
                if (eksik) drawCircle(renk, r, Offset(cx, cy), style = Stroke(2.dp.toPx())) else drawCircle(renk, r, Offset(cx, cy))
                if (notaKimligi(n) == secili) drawCircle(vurgu, r + 5.dp.toPx(), Offset(cx, cy), style = Stroke(2.dp.toPx()))
                if (!gri && n.durum == NotaDurumu.HATALI) {
                    val m = 5.dp.toPx(); val ust = cy - r - 9.dp.toPx(); val alt = cy + r + 9.dp.toPx()
                    when (hataTuru[n.notaIndeksi]?.tur) {
                        HataTuru.PERDE, HataTuru.OKTAV -> if ((hataTuru[n.notaIndeksi]?.yon ?: 0) > 0)
                            drawPath(Path().apply { moveTo(cx, ust - m); lineTo(cx - m, ust + m * 0.6f); lineTo(cx + m, ust + m * 0.6f); close() }, hataRenk)
                        else drawPath(Path().apply { moveTo(cx, alt + m); lineTo(cx - m, alt - m * 0.6f); lineTo(cx + m, alt - m * 0.6f); close() }, hataRenk)
                        HataTuru.ERKEN -> drawLine(hataRenk, Offset(cx - r - 9.dp.toPx(), cy), Offset(cx - r - 2.dp.toPx(), cy), 3.dp.toPx())
                        HataTuru.GEC -> drawLine(hataRenk, Offset(cx + r + 2.dp.toPx(), cy), Offset(cx + r + 9.dp.toPx(), cy), 3.dp.toPx())
                        else -> Unit
                    }
                }
            }
        }
    }
}
