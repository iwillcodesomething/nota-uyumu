package com.notauyumu.studio.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.notauyumu.core.Grade
import com.notauyumu.core.PuanRengi
import com.notauyumu.studio.R

/**
 * Renkler tek kaynaktan gelir (tasarim/tokens.json → Tokens.kt; web ile aynı). Aydınlık ve karanlık tema
 * sistem ayarını izler. Ayrıntı: docs/TASARIM.md.
 */
object Palette {
    internal var r: Renkler = AydinlikRenkler
    /** Sayfa zemini. */
    val Ink get() = r.zemin
    val Surface get() = r.yuzey
    val SurfaceHigh get() = r.yuzey2
    val Line get() = r.cizgi
    val Text get() = r.metin
    val Muted get() = r.soluk
    /** Dolma kalem mavisi: birincil eylem ve seçim. */
    val Accent get() = r.vurgu
    /** Vurgu renginin üstündeki yazı. */
    val OnAccent get() = r.vurguUstu
    val Hit get() = r.dogru
    /** Sarı yazı (biraz pes/tiz metni): beyaz zeminde 4,5:1. Grafikte [Sari]. */
    val Near get() = r.yakin
    /** Sarı grafik (gösterge, ölçü kutusu, canlı perde): kahverengiye kaçmayan altın sarısı, zeminde 3:1 (G7 §4.2). */
    val Sari get() = r.sari
    val Miss get() = r.uzak
    val Target get() = r.hedef
    /** Kayan portedeki perde referans çizgileri. */
    val Staff get() = r.porte

    fun grade(g: Grade): Color = when (g) {
        Grade.HIT -> Hit
        Grade.NEAR -> Sari
        Grade.MISS -> Miss
        Grade.SILENT -> Muted
    }

    /** 0..1 doğruluğu renge çevirir: tek kural çekirdekte ([PuanRengi], web ile aynı; PUANLAMA.md "Renk kuralı"). */
    fun accuracy(a: Double): Color = puan(PuanRengi.of(a))

    fun puan(p: PuanRengi): Color = when (p) {
        PuanRengi.YESIL -> Hit
        PuanRengi.SARI -> Sari
        PuanRengi.KIRMIZI -> Miss
    }
}

/** Atkinson Hyperlegible Next (SIL OFL 1.1): az gören okurlar için tasarlanmış; prova salonunda uzaktan okunur. */
private val atkinson = FontFamily(
    Font(R.font.atkinson_normal, FontWeight.Normal),
    Font(R.font.atkinson_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)

private fun stil(o: IntArray) = TextStyle(fontFamily = atkinson, fontSize = o[0].sp, lineHeight = o[1].sp, fontWeight = FontWeight(o[2]))

private val type = Typography(
    displaySmall = stil(Olcek.sayi),
    headlineSmall = stil(Olcek.baslik),
    titleLarge = stil(Olcek.altbaslik),
    titleMedium = stil(Olcek.etiket).copy(fontSize = 17.sp, lineHeight = 22.sp),
    bodyLarge = stil(Olcek.govde),
    bodyMedium = stil(Olcek.kucuk),
    labelLarge = stil(Olcek.etiket),
    labelMedium = stil(Olcek.kucuk).copy(fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun NotaUyumuTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    Palette.r = if (dark) KaranlikRenkler else AydinlikRenkler
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = Palette.Accent, onPrimary = Palette.OnAccent, secondary = Palette.Hit,
        background = Palette.Ink, onBackground = Palette.Text, surface = Palette.Surface, onSurface = Palette.Text,
        surfaceVariant = Palette.SurfaceHigh, onSurfaceVariant = Palette.Muted, outline = Palette.Line, error = Palette.Miss,
        surfaceContainer = Palette.Surface, surfaceContainerHigh = Palette.SurfaceHigh, surfaceContainerHighest = Palette.SurfaceHigh,
        surfaceContainerLow = Palette.Surface, surfaceContainerLowest = Palette.Surface, surfaceTint = Palette.Accent,
    )
    // Köşeler tokens.json'daki "kose" ölçeğinden: denetimler 10, paneller 14 (web ile aynı)
    val shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(14.dp))
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
}

/**
 * Hareket süreleri ve yumuşatmaları tek yerde (M3 süre basamakları). Kısa süre tasarim/tokens.json'daki
 * hareket.sure_ms ile aynı (web: --hareket). Sistemde animasyonlar kapalıysa Compose bunları kendiliğinden sıfırlar.
 */
object Hareket {
    /** Küçük durum değişimi: açılır bölüm, ok dönüşü (M3 short3, tokens.json hareket.sure_ms). */
    const val KISA = 150
    /** Ekran geçişi (M3 medium2). */
    const val EKRAN = 300
    /** Sonuç halkasının dolması (M3 extraLong3). */
    const val DOLUM = 900
    /** Girerken yavaşlayan (M3 emphasized decelerate). */
    val Girer = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    /** Çıkarken hızlanan (M3 emphasized accelerate). */
    val Cikar = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    /** Yerinde değişen (M3 emphasized). */
    val Vurgulu = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}
