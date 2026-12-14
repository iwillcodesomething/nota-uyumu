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
 *
 * K-126 (docs/olcumler/k126-kisa-nota-gri-onkayit.md): yazılı süresi [KISA_GRI_SN]'den kısa notada canlı ölçer (pencere,
 * insan geçişi, ünsüz) notanın perdesine çoğu zaman oturamıyor; doğru söyleyişi kırmızı yapıyordu. Bu notalarda kırmızı
 * yerine gri gösterilir; yanlış söylenen çok kısa nota canlı renkte kırmızı olmaz (bilinen ödün; sonuç ekranı karar verir).
 *
 * K-123 (docs/olcumler/k123-eslik-perdesi-onkayit.md): korist susarken kulaklıktan mikrofona sızan öbür parti, SwiftF0
 * canlı zincirinde düzeyden bağımsız perde verdiği için notaları kırmızıya boyuyordu. Kare kısıksa ([ESLIK_DUZEY] altı),
 * hedeften ±tolerans dışındaysa ve o sırada kulaklıkta çalan bir eşlik notasının perde sınıfına [ESLIK_CENT] içindeyse
 * sızıntı sayılır, renge girmez. Bir notada sızıntı sayılan kare kalan kareden çoksa (sızan sesin nota geçişleri) nota gri
 * kalır. Düzey bilinmiyorsa (web) kural uygulanmaz. Bilinen ödün: kısık sesle tam öbür partinin perdesinde söylenen yanlış
 * nota canlı renkte kırmızı olmayabilir; sonuç ekranı etkilenmez.
 */
class CanliNotaSayaci(
    private val ayar: ScoringSettings,
    /** K-123: kulaklıkta çalan öbür partilerin notaları (eser zamanında; eşliksiz söyleyişte boş). */
    eslik: List<Note> = emptyList(),
) {
    private val eslikSirali = eslik.sortedBy { it.startSec }
    /** Anahtar: chordGroup; değer: (zaman, oktavı katlanmış ve akortu düşülmüş sapma cent) çiftleri. */
    private val kareler = HashMap<Int, ArrayList<DoubleArray>>()
    private val baslar = HashMap<Int, Double>()
    /** K-123: notada sızıntı sayılıp renge girmeyen kare sayısı. */
    private val sizinti = HashMap<Int, Int>()

    /**
     * [t]: ölçümün eser zamanı; [targets]: o anda çalması gereken notalar; [midi]: ölçülen perde (null: ses yok);
     * [guvenilir]: ölçüm güvenilir mi; [akortCent]: canlı akort kayması (canlı derecede düşülen değer). Ölçüm en yakın
     * hedef notaya sayılır. [duzey]: ölçüm penceresinin RMS düzeyi ([PitchSample.duzey]; null: bilinmiyor, K-123 kuralı
     * uygulanmaz). [hamT]: ölçümün gecikme kestirimi düşülmemiş zamanı (eşlik kulaklıkta bu zamanda çalar; [CanliKayma]).
     */
    fun ekle(t: Double, targets: List<Note>, midi: Double?, guvenilir: Boolean, akortCent: Double, duzey: Double? = null, hamT: Double = t) {
        if (midi == null || !guvenilir || targets.isEmpty()) return
        val hedef = targets.minBy { abs(Pitch.centsOff(midi, it.midi, ayar.forgiveOctave)) }
        val c = Pitch.centsOff(midi, hedef.midi, ayar.forgiveOctave) - akortCent
        val katli = c - 1200.0 * round(c / 1200.0)
        if (duzey != null && duzey < ESLIK_DUZEY && abs(katli) > ayar.toleranceCents && eslikteMi(minOf(t, hamT), maxOf(t, hamT), midi, akortCent)) {
            sizinti[hedef.chordGroup] = (sizinti[hedef.chordGroup] ?: 0) + 1
            return
        }
        kareler.getOrPut(hedef.chordGroup) { ArrayList() } += doubleArrayOf(t, katli)
        val b = baslar[hedef.chordGroup]
        if (b == null || hedef.startSec < b) baslar[hedef.chordGroup] = hedef.startSec
    }

    /** K-123: [midi], [t] civarında çalan bir eşlik notasının perde sınıfına (oktav fark etmez) [ESLIK_CENT] içinde mi. */
    private fun eslikteMi(t0: Double, t1: Double, midi: Double, akortCent: Double): Boolean {
        for (e in eslikSirali) {
            if (e.startSec >= t1 + ESLIK_ON_SN) break
            if (e.endSec <= t0 - ESLIK_ARKA_SN) continue
            val d = (midi - e.midi) * 100.0 - akortCent
            if (abs(d - 1200.0 * round(d / 1200.0)) <= ESLIK_CENT) return true
        }
        return false
    }

    /** Notanın canlı rengi için oran (0..1, [PuanRengi] ölçeği); en az [EN_AZ_SESLI] sesli ölçüm yoksa null (gri). */
    fun oran(n: Note): Double? {
        val k = kareler[n.chordGroup] ?: return null
        if (k.size < EN_AZ_SESLI) return null
        if ((sizinti[n.chordGroup] ?: 0) > k.size) return null // K-123: çoğu sızıntı
        val bas = (baslar[n.chordGroup] ?: n.startSec) + GIRIS_SN
        val secili = k.filter { it[0] >= bas }.let { if (it.size < EN_AZ_SESLI) k else it }
        val m = abs(Scorer.merkezPerde(secili.map { it[1] }, ayar) ?: return null)
        val o = when {
            m <= ayar.toleranceCents -> 1.0
            m >= ayar.hataCent - Scorer.ESIK_PAYI -> 0.0
            else -> 1.0 - 0.5 * (m - ayar.toleranceCents) / (ayar.hataCent - ayar.toleranceCents)
        }
        // K-126: çok kısa notada canlı ölçer notaya çoğu zaman yetişemiyor; kırmızı yerine gri (karar sonuç ekranında)
        return if (KISA_GRI && n.durationSec < KISA_GRI_SN && PuanRengi.of(o) == PuanRengi.KIRMIZI) null else o
    }

    companion object {
        /** K-126: çok kısa nota kuralı açık mı (ölçüm karşılaştırması için). */
        var KISA_GRI = true
        /** K-126: yazılı süresi bundan kısa notada canlı renk kırmızı olmaz, gri kalır (sn). */
        const val KISA_GRI_SN = 0.20
        const val EN_AZ_SESLI = 3
        /** K-123: ölçülen perde çalan eşlik notasının perde sınıfına (oktav fark etmez) bu kadar yakınsa sızıntı sayılabilir. */
        const val ESLIK_CENT = 50.0
        /** K-123: yalnız düzeyi (ölçüm penceresi RMS) bunun altındaki kare sızıntı sayılabilir (normal söyleyiş ≈ 0,07). */
        const val ESLIK_DUZEY = 0.005
        /** K-123: eşlik notası penceresi (sn): ölçüm penceresi ve ortanca gecikmesi geriye, küçük pay ileriye. */
        const val ESLIK_ARKA_SN = 0.15
        const val ESLIK_ON_SN = 0.05
        /** K-120: notanın yazılı başından atılan süre (sn). */
        const val GIRIS_SN = 0.10
    }
}
