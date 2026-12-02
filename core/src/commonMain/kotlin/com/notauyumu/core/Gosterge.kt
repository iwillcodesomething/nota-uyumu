package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Canlı göstergede o anki sapma (GOREV-5 T4). Cent ve nota adı aynı referansa bağlıdır: [cent] hedef notaya göre
 * sapmadır ("Mi5'ten 60 cent tiz"); [yakinMidi] söylenen perdeye en yakın nota hedeften farklıysa o notadır
 * ("Fa5'e yakın"), aynıysa null. Oktav affı açıksa sapma oktav katlanmış hâliyle verilir; en yakın nota da ona göre.
 */
data class CanliSapma(val hedefMidi: Int, val cent: Double, val yakinMidi: Int?) {
    /** Ekranda gösterilen tam sayı cent (işaretsiz). */
    val gosterilenCent: Int get() = abs(cent).roundToInt()
    /** TIZ, PES ya da gösterilen cent 0 ise DENGEDE (tam üstünde). */
    val yon: EgilimYonu get() = when { gosterilenCent == 0 -> EgilimYonu.DENGEDE; cent > 0 -> EgilimYonu.TIZ; else -> EgilimYonu.PES }
    /** Hedefin ayrılma hâli, ör. "Mi5'ten". */
    val hedefden: String get() = Gosterge.ayrilma(Pitch.name(hedefMidi))
    /** En yakın notanın yönelme hâli, ör. "Fa5'e"; hedefle aynıysa null. */
    val yakina: String? get() = yakinMidi?.let { Gosterge.yonelme(Pitch.name(it)) }
}

object Gosterge {
    /**
     * [soylenenMidi] o anki ölçüm (null: ses yok), [hedefler] o anda çalması gereken notalar (akor olabilir). Akorda
     * söylenen perdeye en yakın hedef referans alınır. Ses ya da hedef yoksa null.
     */
    fun sapma(soylenenMidi: Double?, hedefler: List<Int>, oktavAffet: Boolean): CanliSapma? {
        if (soylenenMidi == null || soylenenMidi.isNaN() || hedefler.isEmpty()) return null
        val hedef = hedefler.minBy { abs(Pitch.centsOff(soylenenMidi, it, oktavAffet)) }
        val cent = Pitch.centsOff(soylenenMidi, hedef, oktavAffet)
        val yakin = (hedef + cent / 100.0).roundToInt()
        return CanliSapma(hedef, cent, yakin.takeIf { it != hedef })
    }

    /** Nota adına Türkçe ayrılma eki ("Mi5'ten", "Sol6'dan"). Ad rakamla biter; ek rakamın okunuşuna göre seçilir. */
    fun ayrilma(ad: String): String = ad + "'" + (EKLER[ad.lastOrNull()]?.first ?: "den")

    /** Nota adına Türkçe yönelme eki ("Fa5'e", "La2'ye", "Do6'ya"). */
    fun yonelme(ad: String): String = ad + "'" + (EKLER[ad.lastOrNull()]?.second ?: "e")

    // Rakamın okunuşu: sıfır, bir, iki, üç, dört, beş, altı, yedi, sekiz, dokuz
    private val EKLER = mapOf(
        '0' to ("dan" to "a"), '1' to ("den" to "e"), '2' to ("den" to "ye"), '3' to ("ten" to "e"), '4' to ("ten" to "e"),
        '5' to ("ten" to "e"), '6' to ("dan" to "ya"), '7' to ("den" to "ye"), '8' to ("den" to "e"), '9' to ("dan" to "a"),
    )
}
