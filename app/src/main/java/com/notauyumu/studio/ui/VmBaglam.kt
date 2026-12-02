package com.notauyumu.studio.ui

import androidx.annotation.StringRes
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PieceEntry
import kotlinx.coroutines.CoroutineScope

/**
 * Görev 5 T13: AppViewModel'den ayrılan ekran durum sınıflarının (DuzeltmeDurumu, FormDuzenDurumu) uygulamanın ortak
 * durumuna erişimi. Yalnız gereken kadar: kitaplık, ileti, ekran, meşgul göstergesi, açık eser, eser açma.
 */
internal interface VmBaglam {
    val library: Library
    val kapsam: CoroutineScope
    fun m(@StringRes id: Int, vararg args: Any): String
    var message: String?
    fun ekranAc(s: Screen)
    fun mesgul(b: Boolean)
    val piece: LoadedPiece?
    var prepareStep: Int?
    val entries: List<PieceEntry>
    fun girisleriYenile()
    fun openPiece(e: PieceEntry)
    fun partiKayitlariDegisti()
}
