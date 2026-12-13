package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.round

/**
 * Söyle ekranında geçen notanın canlı rengi (rulo ve porte görünümü; Android ve web aynı sınıf). Yalnız gösterimdir:
 * puana ve sonuç ekranına dokunmaz. Ön-kayıt ve sonuç: docs/olcumler/k119-canli-renk-onkayit.md (K-119),
 * docs/olcumler/k120-canli-renk-vibrato-onkayit.md (K-120).
 *
 * K-119: notaya yalnız **sesli ve güvenilir** ölçümler sayılır. Ses yokken (susmak, nefes, mikrofonun hiçbir şey
 * duymaması) ya da ölçüm güvenilmezken kare ne doğru ne yanlış sayılır. En az [EN_AZ_SESLI] sesli ölçüm yoksa [oran] null:
 * nota gri kalır, kırmızı olmaz.
 *
 * K-120: renk, sonuç ekranının nota puanı ölçeğiyle notanın **merkez perdesinden** ([Scorer.merkezPerde]; vibrato ortalanır)
 * verilir. Sapmalar en yakın oktava katlanır: canlı ölçer bas sesinde doğru notayı bir oktav tiz ölçebiliyor, oktav kararı
 * sonuç ekranında (Söyle sonrası). Notanın yazılı başından ilk [GIRIS_SN] saniyesi (ölçüm ortancasının gecikmesi ve
 * geçiş) atılır. Anlık nokta rengi ([CanliGosterge]) bundan etkilenmez.

 */
class CanliNotaSayaci(private val ayar: ScoringSettings) {
    /** Anahtar: chordGroup; değer: (zaman, oktavı katlanmış ve akortu düşülmüş sapma cent) çiftleri. */
    private val kareler = HashMap<Int, ArrayList<DoubleArray>>()
    private val baslar = HashMap<Int, Double>()

    /**
     * [t]: ölçümün eser zamanı; [targets]: o anda çalması gereken notalar; [midi]: ölçülen perde (null: ses yok);
     * [guvenilir]: ölçüm güvenilir mi; [akortCent]: canlı akort kayması (canlı derecede düşülen değer). Ölçüm en yakın
     * hedef notaya sayılır.
     */
    fun ekle(t: Double, targets: List<Note>, midi: Double?, guvenilir: Boolean, akortCent: Double) {
        if (midi == null || !guvenilir || targets.isEmpty()) return
        val hedef = targets.minBy { abs(Pitch.centsOff(midi, it.midi, ayar.forgiveOctave)) }
        val c = Pitch.centsOff(midi, hedef.midi, ayar.forgiveOctave) - akortCent
        val katli = c - 1200.0 * round(c / 1200.0)
        kareler.getOrPut(hedef.chordGroup) { ArrayList() } += doubleArrayOf(t, katli)
        val b = baslar[hedef.chordGroup]
        if (b == null || hedef.startSec < b) baslar[hedef.chordGroup] = hedef.startSec
    }

    /** Notanın canlı rengi için oran (0..1, [PuanRengi] ölçeği); en az [EN_AZ_SESLI] sesli ölçüm yoksa null (gri). */
    fun oran(n: Note): Double? {
        val k = kareler[n.chordGroup] ?: return null
        if (k.size < EN_AZ_SESLI) return null
        val bas = (baslar[n.chordGroup] ?: n.startSec) + GIRIS_SN
        val secili = k.filter { it[0] >= bas }.let { if (it.size < EN_AZ_SESLI) k else it }
        val m = abs(Scorer.merkezPerde(secili.map { it[1] }, ayar) ?: return null)
        return when {
            m <= ayar.toleranceCents -> 1.0
            m >= ayar.hataCent - Scorer.ESIK_PAYI -> 0.0
            else -> 1.0 - 0.5 * (m - ayar.toleranceCents) / (ayar.hataCent - ayar.toleranceCents)
        }
    }

    companion object {
        const val EN_AZ_SESLI = 3
        /** K-120: notanın yazılı başından atılan süre (sn). */
        const val GIRIS_SN = 0.10
    }
}
