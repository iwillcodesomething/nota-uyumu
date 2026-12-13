package com.notauyumu.core

import kotlin.math.abs

/**
 * K-119: Söyle ekranında geçen notanın canlı rengi (rulo ve porte görünümü; Android ve web aynı sınıf). Yalnız gösterimdir:
 * puana ve sonuç ekranına dokunmaz. Ön-kayıt ve sonuç: docs/olcumler/k119-canli-renk-onkayit.md.
 *
 * Notaya yalnız **sesli ve güvenilir** ölçümler sayılır. Ses yokken (susmak, nefes, mikrofonun hiçbir şey duymaması) ya da
 * ölçüm güvenilmezken kare ne doğru ne yanlış sayılır. En az [EN_AZ_SESLI] sesli ölçüm yoksa [oran] null: nota gri kalır,
 * kırmızı olmaz. Sonuç ekranı da sesi olmayan notayı gri gösterir (DEG_YOK_KISA). Renk: sesli ölçümlerin kaçının canlı
 * derecesi doğru (önceki kural, payda yalnız sesli ölçümler).
 *
 * Eski kural (5.562'ye kadar) sessiz kareyi paydaya katıyordu: hiç ses çıkarmayan koristin geçtiği her nota %0 olup
 * kırmızıya dönüyordu (S25+ bildirimi, 13.12.2026). Rengi merkez sapmadan vermek (K-119 madde 2) ölçütü tutmadı (Y-243).
 */
class CanliNotaSayaci(private val ayar: ScoringSettings) {
    /** Anahtar: chordGroup; değer: (doğru, sesli). */
    private val sayac = HashMap<Int, IntArray>()

    /**
     * [targets]: o anda çalması gereken notalar; [midi]: ölçülen perde (null: ses yok); [guvenilir]: ölçüm güvenilir mi;
     * [derece]: aynı ölçümün canlı derecesi. Ölçüm en yakın hedef notaya sayılır.
     */
    fun ekle(targets: List<Note>, midi: Double?, guvenilir: Boolean, derece: Grade) {
        if (midi == null || !guvenilir || targets.isEmpty()) return
        val hedef = targets.minBy { abs(Pitch.centsOff(midi, it.midi, ayar.forgiveOctave)) }
        val st = sayac.getOrPut(hedef.chordGroup) { IntArray(2) }
        st[1]++
        if (derece == Grade.HIT) st[0]++
    }

    /** Notanın canlı isabet oranı (0..1); en az [EN_AZ_SESLI] sesli ölçüm yoksa null (gri). */
    fun oran(n: Note): Double? = sayac[n.chordGroup]?.let { if (it[1] >= EN_AZ_SESLI) it[0].toDouble() / it[1] else null }

    companion object {
        const val EN_AZ_SESLI = 3
    }
}
