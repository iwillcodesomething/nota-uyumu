@file:OptIn(ExperimentalJsExport::class)

package com.notauyumu.core.web

import com.notauyumu.core.PartiTercihi

/**
 * Görev 6 D2: kayıtlı parti ([kod]: S1…B2) ile eserdeki parti adları arasında en yakın eşleşme (Android ile aynı
 * kural, [PartiTercihi]). [adlar]: eserdeki söylenen partilerin adları, sırasıyla. Dönen: sıra; eşleşme yoksa -1.
 */
@JsExport
fun partiEsle(kod: String, adlar: Array<String>): Int = PartiTercihi.esle(kod, adlar.toList()) ?: -1

/** Geçerli tercih kodları (S1, S2, A1, A2, T1, T2, B1, B2), sırasıyla. */
@JsExport
fun partiKodlari(): Array<String> = PartiTercihi.SECENEKLER.toTypedArray()
