package com.notauyumu.core.kontrol

import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.dsp.YenidenOrnekleyici
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * K-076 aşama 1 (ön-kayıt docs/olcumler/v5-refustu-onkayit.md §3): "referans üstüne kayıt"ta kayıt ↔ çalınan referans
 * hizalaması. Çalınan dosya elde birebir bulunan bilinen sinyaldir; kayıtta hoparlör + oda + mikrofon + sıkıştırmadan
 * geçmiş hâli vardır. Saf Kotlin (Android ve web ortak), ağ yok (R-1); kayıt sonradan işlenir, iki geçişli.
 *
 * Yöntem (iki ses de [FS] Hz'e indirilir):
 *  1. Kaba yer: 20 ms adımlı bant enerjisi eğrileri (16 log aralıklı bant); kaydın [Ayar.kabaPencereSn] pencereleri bütün referansta
 *     çapraz ilintiyle aranır (saat kayması birkaç ms'yi bulunca dalga biçimi ilintisi bozulur, eğri bozulmaz). Pencere
 *     başına en iyi 3 tepe (z = (tepe − ort) / ss) aday; pencereler arası en uzun tutarlı zincir (gecikme değişimi = atlama
 *     cezası) seçilir, zincir gecikme sıçramalarında parçalara (duraklatma, geri sarma, atlama) bölünür.
 *  2. İnce: her parçada [Ayar.incePencereSn] pencerelerle dalga biçimi GCC-PHAT (beyazlatma oda/hoparlör aktarımına karşı;
 *     bant [Ayar.inceAltHz]–[Ayar.inceUstHz]); referans dilimi kestirilen saat oranıyla yeniden örneklenir (Lanczos), tepe
 *     parabolik alt örnek. Üç tur: saat oranı = parça içi nokta çiftlerinin eğimlerinin Theil–Sen ortancası (bütün parçalar
 *     ortak saat), parça başına kesişim ortanca; arama aralığı her turda daralır, uyum dışı noktalar atılır.
 *  3. Parça sınırları: sınır çevresinde kısa çerçevede, parça içinden kestirilen sabit beyazlatmalı çapraz spektrum değeri
 *     (eşlemenin gecikmesinde; sızıntı payıyla doğrusal) "açık" ve "kapalı" düzeylerinin ortasından kesilir (kısa müzik susmaları [Ayar.sinirSessizSn] ile sınır sayılmaz).
 *  4. Yedek: GCC parçası olmayan, sesli, ≥ 4 sn aralıkta kroma kaydırma araması (saat oranı bilinirken DTW'nin doğrusal
 *     parça hâli); düşük güvenle.
 * Kayıt referansı içermiyorsa ([Sonuc.icerir] false; dalga biçimi kanıtı yok) motor eski (eşliksiz) yoldan gider.
 */
object ReferansHizalama {
    const val FS = 8000
    private const val NOV_ADIM = 160       // 20 ms
    private const val NOV_CERCEVE = 512
    private const val BANT = 16

    data class Ayar(
        val kabaPencereSn: Double = 6.0,
        val kabaAdimSn: Double = 1.0,
        /** Kaba pencere tepesi bu z'nin üstündeyse aday. */
        val kabaZEsik: Double = 6.0,
        val inceAltHz: Double = 200.0,
        val inceUstHz: Double = 3700.0,
        val incePencereSn: Double = 1.5,
        val inceAdimSn: Double = 0.5,
        val inceZEsik: Double = 7.0,
        /** Son turda noktanın doğrudan uzaklığı en çok (sn). */
        val inceUyumSn: Double = 0.0015,
        /** Zincirde tutarsız gecikmeye geçişin cezası (z birimi). */
        val atlamaCezasi: Double = 8.0,
        /** Aynı parça sayılan kaba gecikme farkı (sn) + saat kayması payı (sn/sn). */
        val ayniToleransSn: Double = 0.04,
        val kaymaPayi: Double = 0.002,
        val sinirCerceveSn: Double = 0.128,
        val sinirAdimSn: Double = 0.025,
        /** Sınır: değer en az bu kadar süre eşiğin altında kalmalı. */
        val sinirSessizSn: Double = 0.3,
        val enAzParcaSn: Double = 1.0,
        /** Parça en az bu kadar uyumlu ince nokta (0,5 sn arayla: ~3 sn kanıt) ister; daha kısası rastlantı olabilir. */
        val enAzInceNokta: Int = 6,
        /** Zincirde denenen ince pencerelerin en az bu oranı uyumlu nokta vermeli. */
        val enAzInceOran: Double = 0.25,
        val kromaYedek: Boolean = true,
        val kromaZEsik: Double = 5.0,
    )

    /** Kayıt [kayitBas, kayitSon) aralığında referans zamanı = [refBas] + (t − [kayitBas]) · [hiz]. */
    data class Parca(
        val kayitBas: Double, val kayitSon: Double, val refBas: Double, val hiz: Double,
        /** 0..1; GCC parçasında ince z'den, kroma yedeğinde düşük sabit. */
        val guven: Double, val kromaYedek: Boolean = false,
    ) {
        fun ref(t: Double): Double = refBas + (t - kayitBas) * hiz
        val refSon: Double get() = ref(kayitSon)
    }

    class Sonuc(
        val parcalar: List<Parca>,
        /** Ortak saat oranı (referans sn / kayıt sn). */
        val hiz: Double,
        /** En iyi kaba pencere z'si (tanı). */
        val enIyiZ: Double,
    ) {
        /** Kayıtta referansın dalga biçimi kanıtı var (en az bir GCC parçası). */
        val icerir: Boolean get() = parcalar.any { !it.kromaYedek }
        fun referansSn(t: Double): Double? = parcalar.firstOrNull { t >= it.kayitBas && t < it.kayitSon }?.ref(t)
        /** Referansın çaldığı kayıt süresi (GCC parçaları). */
        val kapsananSn: Double get() = parcalar.filter { !it.kromaYedek }.sumOf { it.kayitSon - it.kayitBas }
    }

    // ------------------------------------------------------------------ giriş noktaları

    fun hizala(kayit: FloatArray, srK: Int, ref: FloatArray, srR: Int, ayar: Ayar = Ayar(), ilerleme: ((Double) -> Unit)? = null): Sonuc {
        val kf = YenidenOrnekleyici.donustur(kayit, srK, FS)
        val rf = YenidenOrnekleyici.donustur(ref, srR, FS)
        ilerleme?.invoke(0.1)
        return hizalaIc(kf, rf, ayar, ilerleme)
    }

    /** Öneri için hızlı denetim: kaydın ilk [enCokSn] saniyesi bu referansı içeriyor mu. */
    fun tara(kayit: FloatArray, srK: Int, ref: FloatArray, srR: Int, enCokSn: Double = 60.0, ayar: Ayar = Ayar()): Sonuc =
        hizala(kayit.copyOf(min(kayit.size, (enCokSn * srK).toInt())), srK, ref, srR, ayar.copy(kromaYedek = false))

    // ------------------------------------------------------------------ iç

    /** Yalnız teşhis (jvmTest, tek iş parçacığı): ara adımların ham değerleri. Ürün yolunda null. */
    internal class Teshis {
        /** zincir, pencere merkezi (kayıt sn), d (ref − kayıt sn), z */
        val kaba = ArrayList<DoubleArray>()
        var hizKaba = 1.0; var ilkKaba = 0; var ilkBir = 0
        val turHiz = ArrayList<Double>()
        /** tur, zincir, pencere merkezi, referans merkezi (sn), z — eşikten önce, her pencere */
        val ham = ArrayList<DoubleArray>()
        /** tur sonunda (uyum süzgecinden sonra) zincir başına nokta sayısı */
        val turNokta = ArrayList<IntArray>()
        val deneme = ArrayList<Double>()
        var kabulZincir = IntArray(0)
    }
    internal var teshis: Teshis? = null

    private class Aday(val d: Double, val z: Double)
    private class Pencere(val merkez: Double, val adaylar: List<Aday>) // d: referans − kayıt (sn)
    private class Nokta(val t: Double, val r: Double, val z: Double)


    internal fun hizalaIc(kf: FloatArray, rf: FloatArray, ayar: Ayar, ilerleme: ((Double) -> Unit)? = null): Sonuc {
        // iki eğri türü: bant enerjisi (perde dağılımı; düzenli ritimde güçlü) ve bant başlangıcı (kodek, hoparlör süzgeci,
        // üstteki korist sesine dayanıklı); pencere başına iki türün adayları birleşir (aynı gecikme ±40 ms tek aday)
        val (ek, eb) = yenilik(kf); val (rk, rb) = yenilik(rf)
        val pencereler = kabaPencereler(ek, rk, ayar).zip(kabaPencereler(eb, rb, ayar)) { a, b ->
            val l = ArrayList<Aday>()
            for (c in (a.adaylar + b.adaylar).sortedByDescending { it.z }) if (l.none { abs(it.d - c.d) < 0.04 }) l += c
            Pencere(a.merkez, l.take(3))
        }
        ilerleme?.invoke(0.3)
        val enIyiZ = pencereler.maxOfOrNull { w -> w.adaylar.maxOfOrNull { it.z } ?: 0.0 } ?: 0.0
        val zincirler = zincir(pencereler, ayar)
        val tes = teshis
        tes?.let { t -> zincirler.forEachIndexed { k, z -> z.forEach { (p, a) -> t.kaba += doubleArrayOf(k.toDouble(), p.merkez, a.d, a.z) } } }
        if (zincirler.isEmpty()) return Sonuc(emptyList(), 1.0, enIyiZ)

        // ---- ince: üç tur (saat oranı ve kesişimler)
        val ince = Ince(kf, rf, ayar)
        var turNo = 0; var zincirNo = 0
        if (tes != null) ince.ham = { t, r, z -> tes.ham += doubleArrayOf(turNo.toDouble(), zincirNo.toDouble(), t, r, z) }
        // ilk model: zincirin kaba gecikmelerine doğrusal uyum; saat oranı uzun zincirlerin ortak eğiminden
        val modeller = zincirler.map { z -> if (z.size >= 2) dogrusal(z.map { it.first.merkez }, z.map { it.second.d }) else (z[0].second.d to 0.0) }
        val kabaEgim = zincirler.zip(modeller).filter { it.first.size >= 4 }.map { it.second.second }
        var hiz = (1.0 + (if (kabaEgim.isEmpty()) 0.0 else ortanca(kabaEgim))).coerceIn(0.9985, 1.0015)
        var kesisim = modeller.map { it.first }
        var noktalar: List<List<Nokta>> = emptyList()
        val aramalar = doubleArrayOf(0.08, 0.012, 0.004)
        // ilk tur iki saat oranıyla denenir: kaba eğimden (20 ms çözünürlüklü, gürültülü olabilir) ve 1,0 (cihazların
        // kayması çoğunlukla < %0,1); daha çok ince nokta veren seçilir
        fun ilkTur(h0: Double, kabaModel: Boolean): List<List<Nokta>> = zincirler.mapIndexed { k, z ->
            zincirNo = k; turNo = if (kabaModel) 0 else -1
            val t0 = z.first().first.merkez - ayar.kabaPencereSn / 2; val t1 = z.last().first.merkez + ayar.kabaPencereSn / 2
            val dOrt = ortanca(z.map { it.second.d })
            val map: (Double) -> Double = if (kabaModel) { t -> t + modeller[k].first + modeller[k].second * t } else { t -> t + dOrt }
            ince.noktalar(t0, t1, map, h0, aramalar[0])
        }
        val hizKaba = hiz
        val ilk = ilkTur(hiz, true).let { a ->
            tes?.ilkKaba = a.sumOf { it.size }
            if (hiz == 1.0) a else ilkTur(1.0, false).let { b -> tes?.ilkBir = b.sumOf { it.size }; if (b.sumOf { it.size } > a.sumOf { it.size }) { hiz = 1.0; b } else a }
        }
        tes?.hizKaba = hizKaba
        for ((tur, ara) in aramalar.withIndex()) {
            val h0 = hiz; val k0 = kesisim
            turNo = tur
            noktalar = if (tur == 0) ilk else zincirler.mapIndexed { k, z ->
                zincirNo = k
                val t0 = z.first().first.merkez - ayar.kabaPencereSn / 2; val t1 = z.last().first.merkez + ayar.kabaPencereSn / 2
                ince.noktalar(t0, t1, { t -> k0[k] + h0 * t }, h0, ara)
            }
            // saat oranı: parça içi çiftler (Δt ≥ 1 sn), Theil–Sen
            val egimler = ArrayList<Double>()
            for (ns in noktalar) {
                val adim = max(1, ns.size / 80)
                val s = ns.filterIndexed { i, _ -> i % adim == 0 }
                for (i in s.indices) for (j in i + 1 until s.size) {
                    val dt = s[j].t - s[i].t
                    if (dt >= 1.0) egimler += (s[j].r - s[i].r) / dt
                }
            }
            if (egimler.size >= 3) hiz = ortanca(egimler).coerceIn(0.9985, 1.0015)
            kesisim = noktalar.mapIndexed { k, ns -> if (ns.isEmpty()) kesisim[k] else ortanca(ns.map { it.r - hiz * it.t }) }
            // uyum dışı noktalar (yanlış tepe) atılır
            val pay = if (tur == aramalar.size - 1) ayar.inceUyumSn else ara / 2
            noktalar = noktalar.mapIndexed { k, ns -> ns.filter { abs(it.r - hiz * it.t - kesisim[k]) <= pay } }
            kesisim = noktalar.mapIndexed { k, ns -> if (ns.isEmpty()) kesisim[k] else ortanca(ns.map { it.r - hiz * it.t }) }
            tes?.turHiz?.add(hiz); tes?.turNokta?.add(IntArray(noktalar.size) { noktalar[it].size })
        }
        ilerleme?.invoke(0.7)

        // ---- parçalar: ince noktası yetmeyen zincir atılır; aynı kesişimli komşular birleşir
        class Ham(val a: Double, val t0: Double, val t1: Double, val guven: Double, val noktalar: List<Nokta>)
        // dalga biçimi kanıtı: zincir boyunca denenen ince pencerelerin en az [Ayar.enAzInceOran]'i aynı doğruya oturmalı
        // (aynı melodiyi senkron söyleyen ses ya da rastlantı birkaç noktada tutabilir; çalan kayıt hemen her pencerede tutar)
        val ham = noktalar.indices.filter { k ->
            val z = zincirler[k]
            val deneme = (z.last().first.merkez - z.first().first.merkez + ayar.kabaPencereSn - ayar.incePencereSn) / ayar.inceAdimSn + 1
            tes?.deneme?.add(deneme)
            noktalar[k].size >= max(ayar.enAzInceNokta.toDouble(), ayar.enAzInceOran * deneme)
        }.also { tes?.kabulZincir = it.toIntArray() }.map { k ->
            val ns = noktalar[k]
            Ham(kesisim[k], ns.first().t, ns.last().t, min(1.0, ortanca(ns.map { it.z }) / (2 * ayar.inceZEsik)), ns)
        }.sortedBy { it.t0 }
        val bir = ArrayList<Ham>()
        for (h in ham) {
            val o = bir.lastOrNull()
            if (o != null && abs(o.a - h.a) <= 0.002) bir[bir.size - 1] = Ham(o.a, o.t0, max(o.t1, h.t1), max(o.guven, h.guven), o.noktalar + h.noktalar)
            else bir += h
        }
        if (bir.isEmpty()) return Sonuc(emptyList(), hiz, enIyiZ)

        // ---- sınırlar
        val L = kf.size.toDouble() / FS
        val R = rf.size.toDouble() / FS
        val sinir = Sinir(kf, rf, ayar, hiz)
        val parcalar = ArrayList<Parca>()
        for ((k, h) in bir.withIndex()) {
            val map = { t: Double -> h.a + hiz * t }
            val gecerli0 = max(0.0, (0.0 - h.a) / hiz)
            val gecerli1 = min(L, (R - h.a) / hiz)
            val alt = max(gecerli0, if (k > 0) bir[k - 1].t1 else 0.0)
            val ust = min(gecerli1, if (k + 1 < bir.size) bir[k + 1].t0 else L)
            // Komşu ham parçalar üst üste binerse ya da geçerli bölge boşsa bu parçaya yer kalmaz (dev #81'de çöküyordu)
            if (ust - alt < ayar.enAzParcaSn) continue
            val duzey = sinir.duzey(map, h.noktalar.map { it.t })
            val yarim = ayar.incePencereSn / 2
            val bas = if (duzey == null) max(alt, h.t0 - yarim) else sinir.kenar(map, h.t0.coerceIn(alt, ust), alt, ust, -1, duzey)
            val son = if (duzey == null) min(ust, h.t1 + yarim) else sinir.kenar(map, h.t1.coerceIn(alt, ust), alt, ust, +1, duzey)
            if (son - bas >= ayar.enAzParcaSn) parcalar += Parca(bas, son, map(bas), hiz, h.guven)
        }
        parcalar.sortBy { it.kayitBas }
        for (i in 1 until parcalar.size) {
            val a = parcalar[i - 1]; val b = parcalar[i]
            if (a.kayitSon > b.kayitBas) {
                val m = (a.kayitSon + b.kayitBas) / 2
                parcalar[i - 1] = a.copy(kayitSon = m)
                parcalar[i] = b.copy(kayitBas = m, refBas = b.ref(m))
            }
        }
        ilerleme?.invoke(0.85)
        val sonuc = parcalar.filter { it.kayitSon - it.kayitBas >= ayar.enAzParcaSn }
        if (!ayar.kromaYedek || sonuc.isEmpty()) return Sonuc(sonuc, hiz, enIyiZ)
        return Sonuc(kromaYedekle(kf, rf, sonuc, hiz, ayar), hiz, enIyiZ)
    }

    // ---------------------------------------------------------------- kaba: başlangıç eğrisi ilintisi

    /**
     * 20 ms adımlı bant eğrileri, [BANT] log aralıklı bantta (150–3700 Hz): (1) log enerji, 1 sn yerel ortalaması çıkarılmış;
     * (2) log enerji artışı (yarım dalga), yerel ortalaması çıkarılıp yerel sapmasına bölünmüş. Perde bilgisi bantlar arası
     * dağılımda kalır.
     */
    private fun yenilik(x: FloatArray): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        val n = NOV_CERCEVE
        val fft = Fft(n)
        val han = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) }
        val sinir = IntArray(BANT + 1) { b -> (150.0 * (3700.0 / 150.0).let { r -> kotlin.math.exp(ln(r) * b / BANT) } / FS * n).toInt() }
        val say = x.size / NOV_ADIM + 1
        val e = Array(BANT) { DoubleArray(say) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (i in 0 until say) {
            val m = i * NOV_ADIM - n / 2
            for (k in 0 until n) { val p = m + k; re[k] = if (p in x.indices) x[p] * han[k] else 0.0; im[k] = 0.0 }
            fft.transform(re, im)
            for (b in 0 until BANT) {
                var s = 0.0
                for (k in sinir[b] until max(sinir[b] + 1, sinir[b + 1])) s += re[k] * re[k] + im[k] * im[k]
                e[b][i] = ln(1e-9 + s)
            }
        }
        // başlangıç eğrisi: log enerji artışı (yarım dalga), ±0,5 sn yerel ortalaması çıkarılır ve yerel sapmasına bölünür
        // (kodek, hoparlör süzgeci ve üstteki korist sesi bant düzeylerini değiştirse de çalgı başlangıçları kalır)
        val w = 25
        fun yerelOrt(a: DoubleArray): DoubleArray {
            val on = DoubleArray(say + 1)
            for (i in 0 until say) on[i + 1] = on[i] + a[i]
            return DoubleArray(say) { i -> val p = max(0, i - w); val q = min(say, i + w + 1); (on[q] - on[p]) / (q - p) }
        }
        val enerji = Array(BANT) { b -> val m = yerelOrt(e[b]); DoubleArray(say) { e[b][it] - m[it] } }
        val baslangic = Array(BANT) { b ->
            val a = e[b]
            val d = DoubleArray(say) { i -> if (i == 0) 0.0 else max(0.0, a[i] - a[i - 1]) }
            val m = yerelOrt(d)
            val c = DoubleArray(say) { d[it] - m[it] }
            val v = yerelOrt(DoubleArray(say) { c[it] * c[it] })
            DoubleArray(say) { c[it] / sqrt(v[it] + 1e-6) }
        }
        return enerji to baslangic
    }

    /** Kaba pencereler: bantların ilintileri toplamında en iyi 3 tepe (z ≥ eşik). İki bant tek FFT'de (karmaşık paketleme). */
    private fun kabaPencereler(nk: Array<DoubleArray>, nr: Array<DoubleArray>, ayar: Ayar): List<Pencere> {
        val fs = FS.toDouble() / NOV_ADIM
        val w = (ayar.kabaPencereSn * fs).toInt()
        val adim = max(1, (ayar.kabaAdimSn * fs).toInt())
        val kN = nk[0].size; val rN = nr[0].size
        if (kN < w / 2 || rN < w / 2) return emptyList()
        val n = Fft.kuvvet2(rN + w)
        val fft = Fft(n)
        val Rr = Array(BANT) { DoubleArray(n) }; val Ri = Array(BANT) { DoubleArray(n) }
        for (b in 0 until BANT step 2) {
            val ar = DoubleArray(n); val ai = DoubleArray(n)
            for (i in 0 until rN) { ar[i] = nr[b][i]; ai[i] = nr[b + 1][i] }
            fft.transform(ar, ai)
            for (k in 0 until n) {
                val m = (n - k) % n
                Rr[b][k] = 0.5 * (ar[k] + ar[m]); Ri[b][k] = 0.5 * (ai[k] - ai[m])
                Rr[b + 1][k] = 0.5 * (ai[k] + ai[m]); Ri[b + 1][k] = -0.5 * (ar[k] - ar[m])
            }
        }
        val out = ArrayList<Pencere>()
        val xr = DoubleArray(n); val xi = DoubleArray(n); val hr = DoubleArray(n); val hi = DoubleArray(n)
        var bas = 0
        while (bas + w / 2 <= kN) {
            hr.fill(0.0); hi.fill(0.0)
            var e = 0.0
            for (b in 0 until BANT step 2) {
                xr.fill(0.0); xi.fill(0.0)
                for (i in 0 until min(w, kN - bas)) { xr[i] = nk[b][bas + i]; xi[i] = nk[b + 1][bas + i]; e += xr[i] * xr[i] + xi[i] * xi[i] }
                fft.transform(xr, xi)
                for (k in 0 until n) {
                    val m = (n - k) % n
                    val a1r = 0.5 * (xr[k] + xr[m]); val a1i = 0.5 * (xi[k] - xi[m])
                    val a2r = 0.5 * (xi[k] + xi[m]); val a2i = -0.5 * (xr[k] - xr[m])
                    // Σ conj(X_b)·R_b
                    hr[k] += a1r * Rr[b][k] + a1i * Ri[b][k] + a2r * Rr[b + 1][k] + a2i * Ri[b + 1][k]
                    hi[k] += a1r * Ri[b][k] - a1i * Rr[b][k] + a2r * Ri[b + 1][k] - a2i * Rr[b + 1][k]
                }
            }
            if (e > 1e-9) {
                fft.transform(hr, hi, ters = true)
                out += Pencere((bas + w / 2) / fs, tepeler(hr, n, w, rN, fs, ayar.kabaZEsik).map { Aday(it.d - bas / fs, it.z) })
            } else out += Pencere((bas + w / 2) / fs, emptyList())
            bas += adim
        }
        return out
    }

    /** İlinti dizisinde en iyi 3 tepe (≥ 0,3 sn ayrık); konum = pencere başının referanstaki yeri (sn). */
    private fun tepeler(c: DoubleArray, n: Int, w: Int, refN: Int, fs: Double, zEsik: Double): List<Aday> {
        val lo = -w / 2; val hi = refN - w / 2
        var s = 0.0; var ss = 0.0; var say = 0
        for (t in lo..hi) { val v = c[if (t >= 0) t else n + t]; s += v; ss += v * v; say++ }
        val ort = s / say; val sd = sqrt(max(1e-30, ss / say - ort * ort))
        val out = ArrayList<Aday>()
        val yasak = ArrayList<Int>()
        val ayri = (0.3 * fs).toInt()
        repeat(3) {
            var en = Double.NEGATIVE_INFINITY; var et = 0
            for (t in lo..hi) {
                val v = c[if (t >= 0) t else n + t]
                if (v > en && yasak.none { abs(it - t) < ayri }) { en = v; et = t }
            }
            val z = (en - ort) / sd
            if (z < zEsik) return out
            out += Aday(et / fs, z); yasak += et
        }
        return out
    }

    /** Pencereler arası en uzun tutarlı zincir (DAG en uzun yol); gecikme sıçramalarında parçalara bölünür. */
    private fun zincir(p: List<Pencere>, ayar: Ayar): List<List<Pair<Pencere, Aday>>> {
        class Dugum(val w: Int, val a: Aday) { var puan = 0.0; var onceki: Dugum? = null }
        val dugum = p.mapIndexed { i, w -> w.adaylar.map { Dugum(i, it) } }
        fun uyumlu(x: Dugum, y: Dugum) = abs(y.a.d - x.a.d) <= ayar.ayniToleransSn + ayar.kaymaPayi * abs(p[y.w].merkez - p[x.w].merkez)
        val geri = 8
        var enIyi: Dugum? = null
        for (i in p.indices) for (d in dugum[i]) {
            val odul = min(d.a.z, 40.0) - ayar.kabaZEsik + 1.0
            d.puan = odul
            for (j in max(0, i - geri) until i) for (o in dugum[j]) {
                val v = o.puan + odul - (if (uyumlu(o, d)) 0.0 else ayar.atlamaCezasi)
                if (v > d.puan) { d.puan = v; d.onceki = o }
            }
            if (enIyi == null || d.puan > enIyi.puan) enIyi = d
        }
        val yol = ArrayList<Dugum>()
        var c = enIyi
        while (c != null) { yol += c; c = c.onceki }
        yol.reverse()
        val parcalar = ArrayList<MutableList<Pair<Pencere, Aday>>>()
        for ((k, d) in yol.withIndex()) {
            if (k == 0 || !uyumlu(yol[k - 1], d)) parcalar += mutableListOf<Pair<Pencere, Aday>>()
            parcalar.last() += p[d.w] to d.a
        }
        return parcalar
    }

    // ---------------------------------------------------------------- ince: dalga biçimi GCC-PHAT

    /** Lanczos (a = 6) çok fazlı tablo: kesirli konumda örnek. */
    private object Aradegerleme {
        const val A = 6
        const val FAZ = 512
        val tablo: Array<DoubleArray> = Array(FAZ + 1) { f ->
            val fr = f.toDouble() / FAZ
            DoubleArray(2 * A) { j ->
                val d = (j - A + 1) - fr
                if (abs(d) < 1e-12) 1.0 else if (abs(d) >= A) 0.0 else A * sin(PI * d) * sin(PI * d / A) / (PI * PI * d * d)
            }
        }

        /** x(bas + i·adim), i = 0 until n → hedef; enerji döner. */
        fun dilim(x: FloatArray, bas: Double, adim: Double, n: Int, hedef: DoubleArray): Double {
            var e = 0.0
            for (i in 0 until n) {
                val pos = bas + i * adim
                val k = floor(pos).toInt()
                val h = tablo[((pos - k) * FAZ).toInt().coerceIn(0, FAZ)]
                var s = 0.0
                val j0 = k - A + 1
                if (j0 >= 0 && j0 + 2 * A <= x.size) for (j in 0 until 2 * A) s += h[j] * x[j0 + j]
                else for (j in 0 until 2 * A) { val q = j0 + j; if (q in x.indices) s += h[j] * x[q] }
                hedef[i] = s; e += s * s
            }
            return e
        }
    }

    private class Ince(val kf: FloatArray, val rf: FloatArray, val ayar: Ayar) {
        val fs = FS.toDouble()
        val w = (ayar.incePencereSn * fs).toInt()
        val payEnCok = (0.08 * fs).toInt()
        val n = Fft.kuvvet2(2 * w + 2 * payEnCok)
        val fft = Fft(n)
        val kLo = (ayar.inceAltHz / fs * n).toInt(); val kHi = min(n / 2 - 1, (ayar.inceUstHz / fs * n).toInt())
        val xr = DoubleArray(n); val xi = DoubleArray(n); val yr = DoubleArray(n); val yi = DoubleArray(n)
        /** Teşhis: her pencerenin (merkez, referans merkezi, z) değeri eşikten önce. */
        var ham: ((Double, Double, Double) -> Unit)? = null

        /** [t0, t1] aralığında pencereler; [map] kayıt sn → referans sn (beklenen), arama ±[ara] sn. */
        fun noktalar(t0: Double, t1: Double, map: (Double) -> Double, hiz: Double, ara: Double): List<Nokta> {
            val pay = (ara * fs).toInt().coerceIn(2, payEnCok)
            val out = ArrayList<Nokta>()
            var t = max(0.0, t0)
            while (t + ayar.incePencereSn <= min(t1, kf.size / fs) + 1e-9) {
                val kb = (t * fs).toInt()
                val ts = kb / fs
                val rp = map(ts) * fs - pay * hiz                // dilimin başı (referans örneği)
                val m = w + 2 * pay
                if (rp >= 0 && rp + m * hiz + 8 < rf.size) {
                    xr.fill(0.0); xi.fill(0.0); yr.fill(0.0); yi.fill(0.0)
                    var ex = 0.0
                    for (i in 0 until w) { val v = kf[kb + i].toDouble(); xr[i] = v; ex += v * v }
                    val ey = Aradegerleme.dilim(rf, rp, hiz, m, yr)
                    if (ex > 1e-7 && ey > 1e-7) {
                        val c = gccPhat(fft, xr, xi, yr, yi, kLo, kHi)
                        var en = Double.NEGATIVE_INFINITY; var et = 0
                        for (tau in 0..2 * pay) if (c[tau] > en) { en = c[tau]; et = tau }
                        var s = 0.0; var ss = 0.0
                        for (v in c) { s += v; ss += v * v }
                        val ort = s / n; val sd = sqrt(max(1e-30, ss / n - ort * ort))
                        val zz = (en - ort) / sd
                        ham?.invoke(ts + w / (2 * fs), (rp + et * hiz) / fs + hiz * w / (2 * fs), zz)
                        if (zz >= ayar.inceZEsik && et in 1 until 2 * pay) {
                            val a = c[et - 1]; val b = c[et]; val cc = c[et + 1]
                            val den = a - 2 * b + cc
                            val kes = if (abs(den) > 1e-12) (0.5 * (a - cc) / den).coerceIn(-0.5, 0.5) else 0.0
                            // pencere başı referansta rp + (et + kes)·hiz örnek; merkez +w/2·hiz
                            val refBasi = (rp + (et + kes) * hiz) / fs
                            out += Nokta(ts + w / (2 * fs), refBasi + hiz * w / (2 * fs), zz)
                        }
                    }
                }
                t += ayar.inceAdimSn
            }
            return out
        }
    }

    /** GCC-PHAT: x (kayıt) ile y (referans) ilintisi c[τ] = Σ x[i]·y[i+τ] beyazlatılmış, bantta. Girdi dizileri bozulur. */
    private fun gccPhat(fft: Fft, xr: DoubleArray, xi: DoubleArray, yr: DoubleArray, yi: DoubleArray, kLo: Int, kHi: Int): DoubleArray {
        val n = fft.n
        fft.transform(xr, xi); fft.transform(yr, yi)
        val hr = DoubleArray(n); val hi = DoubleArray(n)
        for (k in kLo..kHi) {
            val cr = xr[k] * yr[k] + xi[k] * yi[k]; val ci = xr[k] * yi[k] - xi[k] * yr[k]
            val m = sqrt(cr * cr + ci * ci)
            if (m < 1e-20) continue
            hr[k] = cr / m; hi[k] = ci / m
            hr[n - k] = cr / m; hi[n - k] = -ci / m
        }
        fft.transform(hr, hi, ters = true)
        return hr
    }

    /**
     * Sınır bulucu: kısa (simetrik) çerçevede eşlemenin gecikmesinde (sıfır) ağırlıklı çapraz spektrum toplamı
     * v = Σ W(k)·Re(conj X·Y) / Σ W(k)·Ā(k). Ağırlık W = 1/Ā parçanın içinden (bütün çerçevelerin ortalama |X||Y|'si) bir kez
     * kestirilir: beyazlatma GCC-PHAT gibidir ama çerçeveden bağımsız olduğu için v çerçevedeki sızıntı payıyla DOĞRUSAL
     * değişir; yarı yol eşiği sınırı yanlılıksız verir (çerçeve başına PHAT kısmi çerçevede doyar, sınır kayar).
     */
    /**
     * Parça sınırı: kayıttaki sızıntının referansa göre "kazancı" G(t) = Σ w·Re(X·Ȳ) / Σ w·|Y|² (pay ve payda ±[K] çerçeve
     * üstünden toplanır). Kazanç, müziğin yüksekliğinden bağımsızdır (çalarken sabit, durunca ~0); referans sessizken
     * payda küçük kalır ve değer "bilinmiyor" sayılır (sınır sayılmaz).
     */
    private class Sinir(val kf: FloatArray, val rf: FloatArray, val ayar: Ayar, val hiz: Double) {
        val fs = FS.toDouble()
        val w = (ayar.sinirCerceveSn * fs).toInt()
        val n = Fft.kuvvet2(w)
        val fft = Fft(n)
        val kLo = (ayar.inceAltHz / fs * n).toInt(); val kHi = min(n / 2 - 1, (ayar.inceUstHz / fs * n).toInt())
        private val han = DoubleArray(w) { 0.5 - 0.5 * cos(2 * PI * (it + 0.5) / w) }
        private val xr = DoubleArray(n); private val xi = DoubleArray(n); private val yr = DoubleArray(n); private val yi = DoubleArray(n)
        private var agirlik = DoubleArray(n) { 1.0 }
        /** Hoparlör + oda aktarımı (bin başına, parçanın içinden kestirilir): kazanç müziğin tınısından bağımsız olsun. */
        private var hr = DoubleArray(n) { 1.0 }; private var hi = DoubleArray(n)
        private val onbellek = HashMap<Long, DoubleArray>()
        private var paydaEsik = 0.0
        private val K = 3

        private fun spektrum(map: (Double) -> Double, t: Double): Boolean {
            val kb = kotlin.math.round((t - ayar.sinirCerceveSn / 2) * fs).toInt()
            xr.fill(0.0); xi.fill(0.0); yr.fill(0.0); yi.fill(0.0)
            for (i in 0 until w) { val a = kb + i; if (a in kf.indices) xr[i] = kf[a].toDouble() * han[i] }
            val ey = Aradegerleme.dilim(rf, map(kb / fs) * fs, hiz, w, yr)
            for (i in 0 until w) yr[i] *= han[i]
            if (ey < 1e-10) return false
            fft.transform(xr, xi); fft.transform(yr, yi)
            return true
        }

        /** (pay, payda) tek çerçeve. */
        fun ciftDeger(map: (Double) -> Double, t: Double): DoubleArray {
            if (!spektrum(map, t)) return doubleArrayOf(0.0, 0.0)
            var p = 0.0; var q = 0.0
            for (k in kLo..kHi) {
                // beklenen sızıntı P = H·Y; pay Re(X·P̄), payda |P|²
                val pr = hr[k] * yr[k] - hi[k] * yi[k]; val pi = hr[k] * yi[k] + hi[k] * yr[k]
                p += agirlik[k] * (xr[k] * pr + xi[k] * pi); q += agirlik[k] * (pr * pr + pi * pi)
            }
            return doubleArrayOf(p, q)
        }

        private fun kazanc(map: (Double) -> Double, t: Double): Double {
            val h = ayar.sinirAdimSn
            var p = 0.0; var q = 0.0
            for (j in -K..K) { val c = ciftDeger(map, t + j * h); p += c[0]; q += c[1] }
            return if (q < paydaEsik) Double.NaN else p / q
        }

        /** Ağırlık (beyazlatma, kayıt tarafı) parçanın içinden; "açık" ve "kapalı" (yanlış gecikme) kazançları; ayrılmıyorsa null. */
        fun duzey(map: (Double) -> Double, ic: List<Double>): Pair<Double, Double>? {
            val ornek = ic.filterIndexed { i, _ -> i % max(1, ic.size / 16) == 0 }
            val a = DoubleArray(n); var say = 0
            val nr = DoubleArray(n); val ni = DoubleArray(n); val yy = DoubleArray(n)
            agirlik = DoubleArray(n) { 1.0 }
            var t = ic.first()
            while (t <= ic.last() + 1e-9) {
                if (spektrum(map, t)) {
                    for (k in kLo..kHi) {
                        a[k] += xr[k] * xr[k] + xi[k] * xi[k]
                        nr[k] += xr[k] * yr[k] + xi[k] * yi[k]; ni[k] += xi[k] * yr[k] - xr[k] * yi[k]
                        yy[k] += yr[k] * yr[k] + yi[k] * yi[k]
                    }
                    say++
                }
                t += 0.1
            }
            if (say < 3) return null
            val yOrt = (kLo..kHi).sumOf { yy[it] } / (kHi - kLo + 1)
            hr = DoubleArray(n) { k -> nr[k] / (yy[k] + 1e-3 * yOrt) }; hi = DoubleArray(n) { k -> ni[k] / (yy[k] + 1e-3 * yOrt) }
            val ort = (kLo..kHi).sumOf { a[it] } / (kHi - kLo + 1)
            agirlik = DoubleArray(n) { k -> if (k in kLo..kHi) ort / (a[k] + 1e-3 * ort) else 0.0 }
            val paydalar = ornek.map { ciftDeger(map, it)[1] * (2 * K + 1) }.sorted()
            paydaEsik = 0.05 * paydalar[paydalar.size / 2]
            val acik = ornek.map { kazanc(map, it) }.filter { !it.isNaN() }
            val kapali = (ornek.map { kazanc({ t -> map(t) + 0.311 }, it) } + ornek.map { kazanc({ t -> map(t) - 0.437 }, it) }).filter { !it.isNaN() }
            if (acik.size < 3 || kapali.size < 3) return null
            val ac = ortanca(acik); val k = ortanca(kapali)
            val sk = 1.4826 * ortanca(kapali.map { abs(it - k) }) + 1e-9
            return if (ac - k < 3 * sk) null else k to ac
        }

        /**
         * Parçanın [yon] (−1 baş, +1 son) kenarı: [t0]'da kazanç eşiğin üstündeyse dışa doğru, altındaysa içe doğru
         * (yanlış ince nokta) taranır; kazanç eşiğin altında [Ayar.sinirSessizSn] kalınca kesilir ("bilinmiyor" sürer).
         */
        fun kenar(map: (Double) -> Double, t0: Double, alt: Double, ust: Double, yon: Int, duzey: Pair<Double, Double>): Double {
            onbellek.clear()
            val esik = (duzey.first + duzey.second) / 2
            val h = ayar.sinirAdimSn
            fun puan(t: Double): Double = kazanc(map, t)
            val dis = if (yon > 0) ust else alt
            val ic = if (yon > 0) alt else ust
            fun icinde(t: Double, sinir: Double, y: Int) = if (y > 0) t <= sinir + 1e-9 else t >= sinir - 1e-9
            val p0 = puan(t0)
            if (p0.isNaN() || p0 >= esik) {
                val gerek = max(1, (ayar.sinirSessizSn / h).toInt())
                var t = t0; var onceki = if (p0.isNaN()) esik else p0
                while (icinde(t + yon * h, dis, yon)) {
                    val u = t + yon * h; val p = puan(u)
                    if (!p.isNaN() && p < esik) {
                        var j = 1; var q = u; var dondu = false
                        while (j < gerek && icinde(q + yon * h, dis, yon)) { q += yon * h; val r = puan(q); if (r.isNaN() || r >= esik) { dondu = true; break }; j++ }
                        if (!dondu) return t + yon * h * ((onceki - esik) / (onceki - p)).coerceIn(0.0, 1.0)
                    }
                    t = u; if (!p.isNaN()) onceki = p
                }
                return dis
            }
            var t = t0; var onceki = p0
            while (icinde(t - yon * h, ic, -yon)) {
                val u = t - yon * h; val p = puan(u)
                if (!p.isNaN() && p >= esik) return t - yon * h * ((esik - onceki) / (p - onceki)).coerceIn(0.0, 1.0)
                t = u; if (!p.isNaN()) onceki = p
            }
            return t0
        }
    }

    // ------------------------------------------------------------------ kroma yedeği

    private fun kromaYedekle(kf: FloatArray, rf: FloatArray, parcalar: List<Parca>, hiz: Double, ayar: Ayar): List<Parca> {
        val hop = 0.1
        val L = kf.size.toDouble() / FS
        val bosluklar = ArrayList<Pair<Double, Double>>()
        var t = 0.0
        for (p in parcalar) { if (p.kayitBas - t >= 4.0) bosluklar += t to p.kayitBas; t = max(t, p.kayitSon) }
        if (L - t >= 4.0) bosluklar += t to L
        if (bosluklar.isEmpty()) return parcalar
        val kk = Kroma.sesten(kf, FS, hop)
        val kr = Kroma.sesten(rf, FS, hop)
        val ek = ArrayList<Parca>()
        for ((a, b) in bosluklar) {
            val i0 = (a / hop).toInt() + 1; val i1 = min(kk.size, (b / hop).toInt() - 1)
            val sesli = (i0 until i1).filter { kk[it] != null }
            if (sesli.size < 30) continue
            val sonuc = ArrayList<Pair<Int, Double>>()
            for (o in -i1..kr.size) {
                var s = 0.0; var say = 0
                for (i in sesli) {
                    val j = kotlin.math.round(i * hiz).toInt() + o
                    if (j !in kr.indices) continue
                    val r = kr[j] ?: continue
                    s += Kroma.kos(kk[i]!!, r); say++
                }
                if (say >= sesli.size * 0.8) sonuc += o to s / say
            }
            if (sonuc.size < 20) continue
            val en = sonuc.maxByOrNull { it.second }!!
            val med = ortanca(sonuc.map { it.second })
            val mad = 1.4826 * ortanca(sonuc.map { abs(it.second - med) }) + 1e-6
            if ((en.second - med) / mad < ayar.kromaZEsik || en.second < 0.5) continue
            ek += Parca(a, b, (a / hop * hiz + en.first) * hop, hiz, 0.3, kromaYedek = true)
        }
        return (parcalar + ek).sortedBy { it.kayitBas }
    }

    // ------------------------------------------------------------------ yardımcılar

    internal fun ortanca(x: List<Double>): Double {
        if (x.isEmpty()) return 0.0
        val s = x.sorted(); val n = s.size
        return if (n % 2 == 1) s[n / 2] else 0.5 * (s[n / 2 - 1] + s[n / 2])
    }

    /** En küçük kareler y = a + b·x. */
    private fun dogrusal(x: List<Double>, y: List<Double>): Pair<Double, Double> {
        val mx = x.average(); val my = y.average()
        var sxy = 0.0; var sxx = 0.0
        for (i in x.indices) { sxy += (x[i] - mx) * (y[i] - my); sxx += (x[i] - mx) * (x[i] - mx) }
        val b = if (sxx > 1e-12) sxy / sxx else 0.0
        return (my - b * mx) to b
    }
}
