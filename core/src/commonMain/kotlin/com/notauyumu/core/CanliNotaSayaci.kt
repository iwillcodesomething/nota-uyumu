package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.ln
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
 * K-128 (docs/olcumler/k128-sebeke-ugultusu-onkayit.md): korist susarken elektrik uğultusu (50/60 Hz) SwiftF0 zincirinde
 * perde veriyor, notaların çoğu kırmızı oluyordu. Perdesi [DURAGAN_KARE] ölçüm boyunca [DURAGAN_CENT] içinde kalan ve
 * şebeke frekansının bir katına [SEBEKE_CENT] yakın ses renge sayılmaz ([duraganMi]). Yalnız düzlüğe bakan K-127 vibratosuz
 * uzun notayı da attığı için tutmadı (Y-247).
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
    /** V6b: koristin partisinin notaları (değişim noktasıyla nota sınırı için; boşsa kural uygulanmaz). */
    notalar: List<Note> = emptyList(),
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
        if (duraganMi(if (guvenilir) midi else null, hamT)) { duraganAtilan++; izEkle(sessizIz(t, hamT)); return }
        if (midi == null || !guvenilir || targets.isEmpty()) { kosuEkle(null); izEkle(sessizIz(t, hamT)); return }
        val hedef = targets.minBy { abs(Pitch.centsOff(midi, it.midi, ayar.forgiveOctave)) }
        val c = Pitch.centsOff(midi, hedef.midi, ayar.forgiveOctave) - akortCent
        val katli = c - 1200.0 * round(c / 1200.0)
        if (duzey != null && duzey < ESLIK_DUZEY && abs(katli) > ayar.toleranceCents && eslikteMi(minOf(t, hamT), maxOf(t, hamT), midi, akortCent)) {
            sizinti[hedef.chordGroup] = (sizinti[hedef.chordGroup] ?: 0) + 1
            kosuEkle(null)
            izEkle(sessizIz(t, hamT))
            return
        }
        // [t, katlı sapma, ölçülen perde, akort, etkin (K-128 geri alınca 0), ham zaman]
        val kare = doubleArrayOf(t, katli, midi, akortCent, 1.0, hamT)
        izEkle(kare)
        kareler.getOrPut(hedef.chordGroup) { ArrayList() } += kare
        kosuEkle(hedef.chordGroup to kare)
        val b = baslar[hedef.chordGroup]
        if (b == null || hedef.startSec < b) baslar[hedef.chordGroup] = hedef.startSec
    }

    // K-128: süren sesli ölçüm koşusunun son perdeleri (halka) ve bu koşuda renge eklenen kareler
    private val sonPerde = DoubleArray(DURAGAN_KARE)
    private var sesliArdisik = 0
    private val kosuEk = ArrayDeque<Pair<Int, DoubleArray>?>()
    private var duraganKosu = false
    // K-129: son anlaşılan uğultunun perdesi ve son görüldüğü zaman (ham zaman)
    private var ugultuMidi = Double.NaN
    private var ugultuT = Double.NEGATIVE_INFINITY
    /** K-128: durağanlık yüzünden renge sayılmayan (ya da geri alınan) kare sayısı. */
    var duraganAtilan = 0
        private set

    /**
     * K-128: son [DURAGAN_KARE] ölçümün hepsi sesliyse, perdeleri [DURAGAN_CENT] içinde kalıyorsa ve ortası şebeke frekansının
     * (50/60 Hz) 1.–4. katına [SEBEKE_CENT] yakınsa bu ölçümler elektrik uğultusudur. Bu katlar eşit düzende notalardan
     * 35–50 c uzak: doğru söyleyen korist oraya ancak uzun süre düz ve tiz/pes kalarak düşer. İlk kez anlaşıldığında koşunun
     * önceki kareleri de renkten geri alınır.
     */
    private fun duraganMi(midi: Double?, t: Double): Boolean {
        val esik = DURAGAN_CENT ?: return false
        if (midi == null) { sesliArdisik = 0; kosuEk.clear(); duraganKosu = false; return false }
        // K-129: uğultu kısa bir boşlukla bölününce yeni koşu pencereyi dolduramadan renge sayılıyordu; anlaşılmış
        // uğultunun perdesine yakın ölçüm [UGULTU_HAFIZA_SN] boyunca doğrudan uğultu sayılır
        val hafiza = UGULTU_HAFIZA_SN
        if (hafiza != null && !ugultuMidi.isNaN() && t - ugultuT <= hafiza && abs(midi - ugultuMidi) * 100.0 <= esik) {
            ugultuT = t
            sonPerde[sesliArdisik % sonPerde.size] = midi
            sesliArdisik++
            return true
        }
        sonPerde[sesliArdisik % sonPerde.size] = midi
        sesliArdisik++
        if (sesliArdisik < sonPerde.size) { duraganKosu = false; return false }
        var en = Double.MAX_VALUE; var ey = -Double.MAX_VALUE
        for (v in sonPerde) { if (v < en) en = v; if (v > ey) ey = v }
        if ((ey - en) * 100.0 > esik || !sebekeMi((ey + en) / 2.0)) { duraganKosu = false; return false }
        if (!duraganKosu) {
            for (e in kosuEk) if (e != null && kareler[e.first]?.remove(e.second) == true) { duraganAtilan++; e.second[4] = 0.0 }
            kosuEk.clear()
            duraganKosu = true
        }
        ugultuMidi = (ey + en) / 2.0; ugultuT = t
        return true
    }

    /** K-128: [midi], 50 ya da 60 Hz'in 1.–4. katına [SEBEKE_CENT] içinde mi (null: koşul kapalı, her perde geçer). */
    private fun sebekeMi(midi: Double): Boolean {
        val esik = SEBEKE_CENT ?: return true
        for (taban in SEBEKE_HZ) for (k in 1..4) {
            val h = 69.0 + 12.0 * ln(taban * k / 440.0) / ln(2.0)
            if (abs(midi - h) * 100.0 <= esik) return true
        }
        return false
    }

    private fun kosuEkle(e: Pair<Int, DoubleArray>?) {
        if (DURAGAN_CENT == null || sesliArdisik == 0) return
        kosuEk.addLast(e)
        while (kosuEk.size >= sonPerde.size) kosuEk.removeFirst()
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
        val secili = (if (DEGISIM) degisimKareleri(n) else null)
            ?: k.filter { it[0] >= bas }.let { if (it.size < EN_AZ_SESLI) k else it }
        val m = abs(Scorer.merkezPerde(secili.map { it[1] }, ayar) ?: return null)
        val o = when {
            m <= ayar.toleranceCents -> 1.0
            m >= ayar.hataCent - Scorer.ESIK_PAYI -> 0.0
            else -> 1.0 - 0.5 * (m - ayar.toleranceCents) / (ayar.hataCent - ayar.toleranceCents)
        }
        // K-126: çok kısa notada canlı ölçer notaya çoğu zaman yetişemiyor; kırmızı yerine gri (karar sonuç ekranında)
        return if (KISA_GRI && n.durationSec < KISA_GRI_SN && PuanRengi.of(o) == PuanRengi.KIRMIZI) null else o
    }

    // ------------------------------------------------------------------ V6b: hedeften bağımsız değişim noktası

    private class Grup(val bas: Double, val son: Double, val notalar: List<Note>)
    private val gruplar: List<Grup> = notalar.groupBy { it.chordGroup }.values
        .map { g -> Grup(g.minOf { it.startSec }, g.maxOf { it.endSec }, g) }.sortedBy { it.bas }
    private val grupSira: Map<Int, Int> = HashMap<Int, Int>().also { m -> gruplar.forEachIndexed { i, g -> for (x in g.notalar) m[x.chordGroup] = i } }

    /**
     * Bütün ölçüm izi, ham zaman sırasıyla: [t, katlı sapma, perde, akort, etkin, ham zaman]; ses yoksa perde NaN. Komşuluk
     * ham zamana göre ([CanliKayma] kestirimi değişince gösterge zamanı geri sıçrayabilir), sınırlar gösterge zamanında.
     */
    private val iz = ArrayList<DoubleArray>()
    private fun sessizIz(t: Double, hamT: Double) = doubleArrayOf(t, 0.0, Double.NaN, 0.0, 0.0, hamT)
    private fun izEkle(e: DoubleArray) {
        if (gruplar.isEmpty()) return
        var i = iz.size
        while (i > 0 && iz[i - 1][5] > e[5]) i--
        iz.add(i, e)
    }
    private fun sesli(e: DoubleArray) = !e[2].isNaN() && e[4] > 0.0
    /** Gösterge zamanı [t]'den önce kalan ilk indis (kayma payıyla geniş; çağıran zamanı yine süzer). */
    private fun altSinir(t: Double): Int {
        val pay = KAYMA_PAYI_SN + (iz.lastOrNull()?.let { it[5] - it[0] } ?: 0.0)
        val h = t + pay - 2 * KAYMA_PAYI_SN
        var a = 0; var b = iz.size
        while (a < b) { val m = (a + b) ushr 1; if (iz[m][5] < h) a = m + 1 else b = m }
        return a
    }

    /**
     * V6b: [b] (iki bitişik notanın yazılı sınırı) çevresinde ±[d] içinde, söylenen perdenin değiştiği an. Hedefe bakmaz
     * (Y-180 dersi): yalnız ölçülen perdeye göre art arda iki ölçümün ortalaması önceki ikisinden en az [DEGISIM_CENT]
     * (oktav katlanmış) uzaksa ve yeni iki ölçüm kendi aralarında [DEGISIM_DURAGAN_CENT] içindeyse ya da sessizlikten sonra
     * sesli iki ölçüm başlıyorsa aday; en büyük sıçrama (sessizlikten başlama en büyük sayılır), eşitse sınıra en yakın.
     */
    private fun degisim(b: Double, d: Double): Double? {
        val i0 = altSinir(b - d - 0.1); val i1 = minOf(iz.size, altSinir(b + d + 0.1 + 2 * KAYMA_PAYI_SN))
        var enIyi: Double? = null; var enPuan = -1.0
        for (k in i0 + 1 until i1) {
            val sag = ArrayList<DoubleArray>(2)
            var j = k
            while (j < iz.size && sag.size < 2 && iz[j][5] - iz[k][5] <= DEGISIM_YAKIN_SN) { if (sesli(iz[j])) sag += iz[j]; j++ }
            if (sag.size < 2 || !sesli(iz[k])) continue
            if (abs(katla((sag[1][2] - sag[0][2]) * 100.0)) > DEGISIM_DURAGAN_CENT) continue
            val sol = ArrayList<DoubleArray>(2)
            j = k - 1
            while (j >= 0 && sol.size < 2 && iz[k][5] - iz[j][5] <= DEGISIM_YAKIN_SN) { if (sesli(iz[j])) sol += iz[j]; j-- }
            val (an, puan) = if (sol.isEmpty()) {
                // sessizlikten sonra başlayan ses (ünsüz, nefes): önceki ölçüm sessiz olmalı
                if (sesli(iz[k - 1])) continue
                iz[k][0] - YARIM_KARE_SN to 10000.0
            } else if (sol.size == 2) {
                val c = katla(((sag[0][2] + sag[1][2]) - (sol[0][2] + sol[1][2])) * 50.0)
                if (abs(c) < DEGISIM_CENT) continue
                (sol[0][0] + sag[0][0]) / 2.0 to abs(c)
            } else continue
            if (abs(an - b) > d) continue
            if (puan > enPuan || (puan == enPuan && abs(an - b) < abs(enIyi!! - b))) { enIyi = an; enPuan = puan }
        }
        return enIyi
    }

    private fun katla(c: Double) = c - 1200.0 * round(c / 1200.0)

    /** V6b: notanın sınırları değişim noktasına çekilerek seçilen kareler ([t, katlı sapma]); yetmezse null (eski kural). */
    private fun degisimKareleri(n: Note): List<DoubleArray>? {
        val gi = grupSira[n.chordGroup] ?: return null
        val g = gruplar[gi]
        val onceki = gruplar.getOrNull(gi - 1)?.takeIf { abs(it.son - g.bas) < BITISIK_SN }
        val sonraki = gruplar.getOrNull(gi + 1)?.takeIf { abs(g.son - it.bas) < BITISIK_SN }
        fun pay(a: Grup) = minOf(DEGISIM_SN, DEGISIM_ORAN * minOf(a.son - a.bas, g.son - g.bas))
        val basD = onceki?.let { degisim(g.bas, pay(it)) }
        val sonD = sonraki?.let { degisim(g.son, pay(it)) }
        if (basD == null && sonD == null) return null
        val bas = basD?.let { it + DEGISIM_GIRIS_SN } ?: (g.bas + GIRIS_SN)
        val son = sonD ?: g.son
        val out = ArrayList<DoubleArray>()
        for (i in altSinir(bas) until iz.size) {
            val e = iz[i]
            if (e[0] >= son + 2 * KAYMA_PAYI_SN) break
            if (e[0] < bas || e[0] >= son || !sesli(e)) continue
            val h = g.notalar.minBy { abs(Pitch.centsOff(e[2], it.midi, ayar.forgiveOctave)) }
            out += doubleArrayOf(e[0], katla(Pitch.centsOff(e[2], h.midi, ayar.forgiveOctave) - e[3]))
        }
        return out.takeIf { it.size >= EN_AZ_SESLI }
    }

    companion object {
        /** V6b: değişim noktası kuralı açık mı. */
        var DEGISIM = false
        /** V6b: sınır en çok bu kadar kayar (sn) ... */
        var DEGISIM_SN = 0.08
        /** ... ve iki notadan kısasının bu oranı kadar. */
        var DEGISIM_ORAN = 0.5
        /** V6b: perde değişimi sayılan en küçük sıçrama (cent, oktav katlanmış). */
        var DEGISIM_CENT = 60.0
        /** V6b: yeni perdenin iki ölçümü kendi arasında bu kadar cent içinde olmalı. */
        var DEGISIM_DURAGAN_CENT = 40.0
        /** V6b: değişim noktasına çekilen başlangıçtan atılan süre (sn; yazılı başta [GIRIS_SN]). */
        var DEGISIM_GIRIS_SN = 0.03
        private const val DEGISIM_YAKIN_SN = 0.075
        private const val YARIM_KARE_SN = 0.0116
        private const val BITISIK_SN = 0.03
        /** Gösterge zamanının ham zamandan geri sıçrayabileceği pay (sn; [CanliKayma] adımı). */
        private const val KAYMA_PAYI_SN = 0.15
        /** K-126: çok kısa nota kuralı açık mı (ölçüm karşılaştırması için). */
        var KISA_GRI = true
        /** K-126: yazılı süresi bundan kısa notada canlı renk kırmızı olmaz, gri kalır (sn). */
        const val KISA_GRI_SN = 0.20
        const val EN_AZ_SESLI = 3
        /** K-128: durağan ton eşiği (cent; null kapalı). */
        var DURAGAN_CENT: Double? = 12.0
        /** K-128: durağanlık penceresi (kare; canlı ızgarada ≈ 23 ms, 50 kare ≈ 1,16 sn). */
        var DURAGAN_KARE = 50
        /** K-128: durağan koşu yalnız şebeke frekansı katlarına bu kadar cent yakınsa atılır (null: koşul kapalı). */
        var SEBEKE_CENT: Double? = 15.0
        /** K-129: anlaşılan uğultunun perdesi bu kadar saniye hatırlanır (null kapalı). */
        var UGULTU_HAFIZA_SN: Double? = 5.0
        private val SEBEKE_HZ = doubleArrayOf(50.0, 60.0)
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
