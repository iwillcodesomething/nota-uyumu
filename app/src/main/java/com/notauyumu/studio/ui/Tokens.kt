// Üretildi: scripts/tasarim_uret.py — elle değiştirme; tasarim/tokens.json'u düzenle.
package com.notauyumu.studio.ui

import androidx.compose.ui.graphics.Color

internal class Renkler(
    val zemin: Color,
    val yuzey: Color,
    val yuzey2: Color,
    val cizgi: Color,
    val metin: Color,
    val soluk: Color,
    val vurgu: Color,
    val vurguUstu: Color,
    val dogru: Color,
    val yakin: Color,
    val sari: Color,
    val uzak: Color,
    val hedef: Color,
    val porte: Color,
)

internal val AydinlikRenkler = Renkler(
    zemin = Color(0xFFF6F7F9),
    yuzey = Color(0xFFFFFFFF),
    yuzey2 = Color(0xFFECEFF4),
    cizgi = Color(0xFFD5DAE3),
    metin = Color(0xFF1B2130),
    soluk = Color(0xFF566074),
    vurgu = Color(0xFF2A55B8),
    vurguUstu = Color(0xFFFFFFFF),
    dogru = Color(0xFF1C7C54),
    yakin = Color(0xFF9A5F06),
    sari = Color(0xFFB58900),
    uzak = Color(0xFFC0392B),
    hedef = Color(0xFFA3ACBD),
    porte = Color(0xFFE1E5EC),
)

internal val KaranlikRenkler = Renkler(
    zemin = Color(0xFF14181F),
    yuzey = Color(0xFF1C212B),
    yuzey2 = Color(0xFF262C38),
    cizgi = Color(0xFF353C4B),
    metin = Color(0xFFE9ECF1),
    soluk = Color(0xFFA3ABBB),
    vurgu = Color(0xFF8FB0F7),
    vurguUstu = Color(0xFF0F1830),
    dogru = Color(0xFF5BC79A),
    yakin = Color(0xFFE2B45C),
    sari = Color(0xFFE2B45C),
    uzak = Color(0xFFF08A7E),
    hedef = Color(0xFF6F788C),
    porte = Color(0xFF2A303C),
)

internal object Olcek {
    val baslik = intArrayOf(28, 34, 700)
    val altbaslik = intArrayOf(20, 26, 600)
    val govde = intArrayOf(16, 24, 400)
    val kucuk = intArrayOf(14, 20, 400)
    val etiket = intArrayOf(14, 20, 600)
    val sayi = intArrayOf(44, 48, 700)
    const val KOSE_DENETIM = 10
    const val KOSE_PANEL = 14
}
