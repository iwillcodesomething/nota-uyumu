package com.notauyumu.core

import kotlin.math.abs
import kotlin.math.min

/**
 * K-082 yöntem A (GOREV-INSAN-DOGRUSU §3, §6 A) ayarı. Varsayılan KAPALI: [ScoringSettings.algisalPerde] ve
 * Kontrol'ün [com.notauyumu.core.kontrol.SembolikKontrolMotoru.Ayar.algisalPerde] null iken eski davranış bit bit aynı.
 * Ön-kayıt: docs/olcumler/k082-A-onkayit.md (varyantlar V1–V3).
 */
data class AlgisalAyar(
    /** Çekirdekte < [AlgisalPerde.EN_AZ_KARE] kare kalırsa: true → değerlendirilemedi (gri); false → çağıran eski merkezi kullanır. */
    val cekirdekAzGri: Boolean = true,
    /** true: vibratonun tam döngüleri üzerinden ortalama (döngü yoksa %10 kırpılmış ortalama); false: çekirdek ortancası. */
    val dongu: Boolean = true,
    /** true: bırakılma noktası da uyarlamalı (nota sonu düşüşü, sonraki notaya erken geçiş); false: notanın sonuna kadar. */
    val birakma: Boolean = true,
    /** V4 (ön-kayıt Ek 3): seviye notanın ikinci yarısı yerine bütün penceresinin ortancası (ölçer sıçramalarına dayanıklı). */
    val seviyeTum: Boolean = false,
    /** V4: Scorer'da güvenilir kare oranı (değerlendirilemedi kararı) eski sabit paylı pencerede denetlenir. */
    val guvenEskiPencere: Boolean = false,
) {
    companion object {
        /** Ön-kayıt V1: tam yöntem A. */
        val V1 = AlgisalAyar()
        /** V2: V1, ama çekirdek yetersizse gri yerine eski merkez (gri artışı olmasın). */
        val V2 = AlgisalAyar(cekirdekAzGri = false)
        /** V3: V2, ama vibrato döngü ortalaması yerine çekirdek ortancası (döngü ortalamasının katkısını ayırır). */
        val V3 = AlgisalAyar(cekirdekAzGri = false, dongu = false)
        /** V4 (Ek 3, eğitim sonucundan sonra): V2 + bütün pencere ortancası seviye + güven denetimi eski pencerede. */
        val V4 = AlgisalAyar(cekirdekAzGri = false, seviyeTum = true, guvenEskiPencere = true)

        fun adla(ad: String?): AlgisalAyar? = when (ad?.uppercase()) {
            null, "", "0", "YOK" -> null
            "V1" -> V1; "V2" -> V2; "V3" -> V3; "V4" -> V4
            else -> error("algısal perde varyantı bilinmiyor: $ad")
        }
    }
}

/**
 * K-082 yöntem A: notanın ALGISAL (kulağa gelen) perdesi. Perde eğrisi hedeften BAĞIMSIZ işlenir (Y-1): yalnız eğrinin
 * kendi kararlılığına bakılır; hedef yalnız sonuçta, merkez çağıranda hedefle karşılaştırılırken girer.
 *
 *  1. Seviye: notanın ikinci yarısındaki karelerin ortancası (eğrinin kendisinden; hedef yok).
 *  2. Sabitlenme noktası: 3 karelik kayan ortancanın art arda [KARARLI_KARE] karede seviyenin ±[KARARLI_CENT] içinde kaldığı
 *     ilk an (uyarlamalı). Üst sınır notanın %40'ı ya da 250 ms; aşılırsa nota "kayarak söylendi" ([Sonuc.kayarak]) ve çekirdek
 *     üst sınırdan başlar: kırmızı ancak OTURDUĞU perde de yanlışsa çıkar.
 *  3. Bırakılma noktası: aynı ölçüt sondan; en çok notanın %25'i ya da 150 ms kırpılır.
 *  4. Nota çekirdeği = sabitlenme → bırakılma; çekirdek ortancasından > [AYKIRI_CENT] uzak kareler (kısa oktav/harmonik sıçraması)
 *     atılır; < [EN_AZ_KARE] kare kalırsa değerlendirilemedi ya da eski merkez ([AlgisalAyar.cekirdekAzGri]).
 *  5. Merkez: vibratonun tam döngüleri (ortancanın yukarı kesişmeleri arası, 3,5–9 Hz) üzerinden ortalama; tam döngü yoksa
 *     %10 kırpılmış ortalama ([AlgisalAyar.dongu] false ise çekirdek ortancası).
 *
 * Eşiklerin gerekçesi (docs/olcumler/insan-parametreleri.md, gerçek 4 kayıt): vibrato ±12 c ortanca, p95 ±19 c; bas titremesi
 * p95 18 c → ±35 c bant vibrato tepesini ve titremeyi kararlı sayar, alttan kayarak girişi (ortanca 103 c, p5 44 c) saymaz.
 * Kayarak giriş süresi ortanca 96 ms, p95 146 ms (üstten 160 ms); sabitlenme/sesli süre ortalaması 0,10 → üst sınır
 * min(%40, 250 ms) gerçek girişlerin hepsini kapsar, daha uzun kayış "kayarak söylendi"dir.
 */
object AlgisalPerde {
    const val KARARLI_CENT = 35.0
    const val KARARLI_KARE = 3
    const val UST_ORAN = 0.4
    const val UST_SN = 0.25
    const val BIRAK_ORAN = 0.25
    const val BIRAK_SN = 0.15
    const val AYKIRI_CENT = 100.0
    const val EN_AZ_KARE = 3
    /** Vibrato döngüsü sayılan periyot aralığı (sn): 9 Hz … 3,5 Hz. */
    const val DONGU_EN_KISA = 1.0 / 9.0
    const val DONGU_EN_UZUN = 1.0 / 3.5

    enum class Durum {
        /** Çekirdekten merkez bulundu. */
        OLCULDU,
        /** Çekirdek yetersiz ve ayar gri istiyor: değerlendirilemedi. */
        GRI,
        /** Çekirdek yetersiz, ayar eski merkezi istiyor ya da hiç kare yok: merkez yok (çağıran karar verir). */
        YETERSIZ,
    }

    class Sonuc(val durum: Durum, val merkez: Double?, val sabitlenmeSn: Double, val birakmaSn: Double, val kayarak: Boolean, val cekirdekKare: Int)

    private fun ortanca(x: List<Double>): Double { val s = x.sorted(); return s[s.size / 2] }

    /**
     * [t] (sn, artan) ve [c] (cent; herhangi bir sabit referansa göre, ör. MIDI×100 ya da yavaş değişen bir ofsetle) sesli
     * güvenilir kareler; [bas]–[son] notanın (birimin) yazılı penceresi. Dönen merkez [c] ile aynı referanstadır.
     */
    fun kestir(t: List<Double>, c: List<Double>, bas: Double, son: Double, ayar: AlgisalAyar): Sonuc {
        require(t.size == c.size)
        val n = t.size
        val yetersiz = if (ayar.cekirdekAzGri) Durum.GRI else Durum.YETERSIZ
        if (n == 0) return Sonuc(Durum.YETERSIZ, null, bas, son, false, 0)
        val sure = (son - bas).coerceAtLeast(0.0)
        val ustSabit = bas + min(UST_ORAN * sure, UST_SN)
        val altBirak = son - min(BIRAK_ORAN * sure, BIRAK_SN)
        // 3 karelik kayan ortanca: tek karelik sıçrama sabitlenmeyi bozmaz
        val d = DoubleArray(n) { i -> if (n < 3) c[i] else ortanca(listOf(c[maxOf(0, i - 1)], c[i], c[min(n - 1, i + 1)])) }
        val ikinci = if (ayar.seviyeTum) (0 until n).toList() else (0 until n).filter { t[it] >= bas + sure / 2 }.ifEmpty { (0 until n).toList() }
        val seviye = ortanca(ikinci.map { d[it] })
        fun kararli(i: Int) = abs(d[i] - seviye) <= KARARLI_CENT
        val k = min(KARARLI_KARE, n)
        // Sabitlenme: art arda k kararlı karenin ilki
        var sab = -1
        for (i in 0..n - k) if ((i until i + k).all(::kararli)) { sab = i; break }
        var kayarak = false
        if (sab < 0 || t[sab] > ustSabit) {
            kayarak = true
            sab = (0 until n).firstOrNull { t[it] >= ustSabit } ?: n
        }
        // Bırakılma: sondan art arda k kararlı karenin sonuncusu; en çok [altBirak]'a kadar kırpılır
        var bir = n - 1
        if (ayar.birakma) {
            var e = -1
            for (i in n - 1 downTo k - 1) if ((i - k + 1..i).all(::kararli)) { e = i; break }
            val sinir = (0 until n).lastOrNull { t[it] < altBirak } ?: -1
            bir = maxOf(e, sinir)
        }
        val sabSn = if (sab < n) t[sab] else son
        val birSn = if (bir >= 0) t[bir] else bas
        if (sab > bir) return Sonuc(yetersiz, null, sabSn, birSn, kayarak, 0)
        val cek0 = (sab..bir).map { t[it] to c[it] }
        val o0 = ortanca(cek0.map { it.second })
        val cek = cek0.filter { abs(it.second - o0) <= AYKIRI_CENT }
        if (cek.size < EN_AZ_KARE) return Sonuc(yetersiz, null, sabSn, birSn, kayarak, cek.size)
        val merkez = if (!ayar.dongu) ortanca(cek.map { it.second }) else donguOrtalamasi(cek)
        return Sonuc(Durum.OLCULDU, merkez, sabSn, birSn, kayarak, cek.size)
    }

    /**
     * Vibratonun tam döngüleri üzerinden ortalama: ortanca kesişmeleri arası yarım döngüler [DONGU_EN_KISA]–[DONGU_EN_UZUN]
     * periyot bandındaysa, aynı yöndeki ilk ve son kesişme arası (tam döngüler) karelerin ortalaması (eşit aralıklı kareler:
     * süre ağırlıklı); tam döngü yoksa %10 kırpılmış ortalama.
     */
    fun donguOrtalamasi(cek: List<Pair<Double, Double>>): Double {
        val o = ortanca(cek.map { it.second })
        // Ortanca kesişmeleri (yön: +1 yukarı, −1 aşağı); ardışık iki kesişme arası yarım döngü
        val kes = ArrayList<Pair<Int, Int>>()
        for (i in 1 until cek.size) {
            if (cek[i - 1].second < o && cek[i].second >= o) kes += i to 1
            else if (cek[i - 1].second >= o && cek[i].second < o) kes += i to -1
        }
        // En uzun tutarlı tam döngü dizisi: yarım döngüler vibrato bandında, uçlar aynı yönde
        var enIyi = -1 to -1
        var a = 0
        for (j in 1..kes.size) {
            val kirildi = j == kes.size || (cek[kes[j].first].first - cek[kes[j - 1].first].first).let { it < DONGU_EN_KISA / 2 || it > DONGU_EN_UZUN / 2 }
            if (kirildi) {
                var b = j - 1
                if ((b - a) % 2 == 1) b--
                if (b - a >= 2 && (b - a) > (enIyi.second - enIyi.first)) enIyi = a to b
                a = j
            }
        }
        if (enIyi.first >= 0) {
            val s = cek.subList(kes[enIyi.first].first, kes[enIyi.second].first)
            if (s.size >= EN_AZ_KARE) return s.sumOf { it.second } / s.size
        }
        val x = cek.map { it.second }.sorted()
        val kk = x.size / 10
        return x.subList(kk, x.size - kk).average()
    }
}
