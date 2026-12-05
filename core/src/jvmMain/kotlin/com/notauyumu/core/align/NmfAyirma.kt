package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * G7 A4: nota bilgili kaynak ayırma (NMF). Kayıt, notadaki her (parti, perde) için bir bileşene ayrılır: şablon (W)
 * perdenin harmonik tarağıyla başlatılır ve yalnız harmoniklerin çevresindeki kutularda yaşar; etkinlik (H) yalnız o
 * partinin o perdedeki notalarının beklenen zamanlarının ±[tolerans] sn çevresinde sıfırdan farklıdır (çarpımsal
 * güncellemede sıfır sıfır kalır: kısıt). Böylece aynı perdeyi söyleyen iki parti, notadaki zamanlarıyla ayrılır.
 * Ayrıca bir düz (gürültü/ünsüz) bileşeni serbesttir. Güncelleme: KL ıraksaması, çarpımsal kurallar. Yalnız hazırlık
 * aşamasında, cihazda; dış API yok.
 *
 * Her notanın başlangıcı: kendi bileşeninin etkinliğinin, beklenen başlangıcın ±[tolerans] sn içindeki en büyük artışı;
 * güç = artış / notanın en büyük etkinliği.
 */
object NmfAyirma {
    const val HOP = 256
    const val PENCERE = 2048
    private const val ALT = 33
    private const val UST = 108
    private const val BOLME = 2
    private const val HARMONIK = 8
    @JvmStatic var tolerans = 0.4
    @JvmStatic var yineleme = 30

    class Baslangic(val t: Double, val guc: Double)

    /** Log-frekans büyüklük spektrogramı: [kare][kutu], kutu = (midi − ALT) × BOLME. */
    fun spektrogram(ses: FloatArray, sr: Int): Array<FloatArray> {
        val nb = (UST - ALT) * BOLME
        val nf = if (ses.size < PENCERE) 0 else (ses.size - PENCERE) / HOP + 1
        val fft = Fft(PENCERE)
        val w = DoubleArray(PENCERE) { 0.5 - 0.5 * cos(2 * PI * it / PENCERE) }
        val kutu = IntArray(PENCERE / 2) { k ->
            if (k == 0) -1 else {
                val m = 69 + 12 * ln(k.toDouble() * sr / PENCERE / 440.0) / ln(2.0)
                val b = ((m - ALT) * BOLME).roundToInt()
                if (b in 0 until nb) b else -1
            }
        }
        val re = DoubleArray(PENCERE); val im = DoubleArray(PENCERE)
        return Array(nf) { f ->
            val o = f * HOP
            for (i in 0 until PENCERE) { re[i] = ses[o + i] * w[i]; im[i] = 0.0 }
            fft.transform(re, im)
            val v = FloatArray(nb)
            for (k in 1 until PENCERE / 2) { val b = kutu[k]; if (b >= 0) v[b] += sqrt(re[k] * re[k] + im[k] * im[k]).toFloat() }
            v
        }
    }

    /** [eser]: kayıt zamanında nota (KayitAnalizi çıktısı). Dönüş: parti id → (nota sırası → başlangıç). */
    fun baslangiclar(ses: FloatArray, sr: Int, eser: Score, v: Array<FloatArray> = spektrogram(ses, sr)): Map<String, Map<Int, Baslangic>> {
        val nf = v.size; if (nf == 0) return emptyMap()
        val nb = v[0].size
        fun kare(t: Double) = ((t * sr - PENCERE / 2) / HOP).roundToInt().coerceIn(0, nf - 1)
        fun zaman(f: Int) = (f * HOP + PENCERE / 2).toDouble() / sr
        // Bileşenler: (parti, perde)
        val bilesen = LinkedHashMap<Pair<String, Int>, Int>()
        for (l in eser.lines) for (n in l.notes) if (n.midi - ALT in 0 until UST - ALT) bilesen.getOrPut(l.id to n.midi) { bilesen.size }
        val nc = bilesen.size + 1 // son: düz bileşen
        val gurultu = nc - 1
        // Şablonlar: harmonik tarak, seyrek (kutu listesi)
        val wKutu = Array(nc) { IntArray(0) }; val wDeger = Array(nc) { FloatArray(0) }
        for ((k, c) in bilesen) {
            val kutular = ArrayList<Int>(); val degerler = ArrayList<Float>()
            for (h in 1..HARMONIK) {
                val m = k.second + 12 * ln(h.toDouble()) / ln(2.0)
                val merkez = (m - ALT) * BOLME
                for (b in (merkez - 1.5).roundToInt()..(merkez + 1.5).roundToInt()) {
                    if (b !in 0 until nb || b in kutular) continue
                    kutular += b; degerler += (exp(-(b - merkez) * (b - merkez) / 2.0) / h).toFloat()
                }
            }
            wKutu[c] = kutular.toIntArray(); wDeger[c] = degerler.toFloatArray()
        }
        wKutu[gurultu] = IntArray(nb) { it }; wDeger[gurultu] = FloatArray(nb) { 1f }
        for (c in 0 until nc) { val s = wDeger[c].sum(); for (i in wDeger[c].indices) wDeger[c][i] /= s }
        // Etkinlik maskesi ve başlangıç değeri
        val ort = (v.sumOf { r -> r.sum().toDouble() } / nf).toFloat()
        val h = Array(nc) { FloatArray(nf) }
        val etkin = Array(nf) { ArrayList<Int>(4) }
        for (l in eser.lines) for (n in l.notes) {
            val c = bilesen[l.id to n.midi] ?: continue
            for (f in kare(n.startSec - tolerans)..kare(n.endSec + tolerans / 2)) if (h[c][f] == 0f) { h[c][f] = ort / 4; etkin[f] += c }
        }
        for (f in 0 until nf) { h[gurultu][f] = ort / 4; etkin[f] += gurultu }
        val yaklasik = Array(nf) { FloatArray(nb) }
        val eps = 1e-9f
        fun carp() {
            for (f in 0 until nf) {
                val r = yaklasik[f]; java.util.Arrays.fill(r, eps)
                for (c in etkin[f]) { val a = h[c][f]; if (a == 0f) continue; val kb = wKutu[c]; val wd = wDeger[c]; for (i in kb.indices) r[kb[i]] += wd[i] * a }
            }
        }
        repeat(yineleme) {
            carp()
            // H ← H ⊙ (Wᵀ(V/WH)) / (Wᵀ1); Wᵀ1 = 1 (sütunlar normalize)
            for (f in 0 until nf) {
                val r = yaklasik[f]; val vv = v[f]
                for (c in etkin[f]) {
                    val a = h[c][f]; if (a == 0f) continue
                    val kb = wKutu[c]; val wd = wDeger[c]; var s = 0f
                    for (i in kb.indices) s += wd[i] * vv[kb[i]] / r[kb[i]]
                    h[c][f] = a * s
                }
            }
            carp()
            // W ← W ⊙ ((V/WH)Hᵀ) / (1Hᵀ), yalnız taraktaki kutularda; sonra sütun toplamı 1, ölçek H'ye
            for (c in 0 until nc) {
                val kb = wKutu[c]; val wd = wDeger[c]; val pay = FloatArray(kb.size); var hs = 0f
                for (f in 0 until nf) {
                    val a = h[c][f]; if (a == 0f) continue
                    hs += a; val r = yaklasik[f]; val vv = v[f]
                    for (i in kb.indices) pay[i] += vv[kb[i]] / r[kb[i]] * a
                }
                if (hs <= 0f) continue
                var top = 0f
                for (i in kb.indices) { wd[i] *= pay[i] / hs; top += wd[i] }
                if (top > 0f) { for (i in kb.indices) wd[i] /= top; for (f in 0 until nf) h[c][f] *= top }
            }
        }
        // Başlangıçlar
        val out = LinkedHashMap<String, MutableMap<Int, Baslangic>>()
        val d = 3
        for (l in eser.lines) {
            val m = HashMap<Int, Baslangic>()
            for ((i, n) in l.notes.withIndex()) {
                val c = bilesen[l.id to n.midi] ?: continue
                val e = h[c]
                fun sm(f: Int): Float { var s = 0f; var k = 0; for (x in maxOf(0, f - 1)..minOf(nf - 1, f + 1)) { s += e[x]; k++ }; return s / k }
                // Aynı bileşenin bir önceki notasının başlangıcından önceye bakılmaz
                val once = l.notes.subList(0, i).lastOrNull { it.midi == n.midi }?.startSec
                val a = kare(maxOf(n.startSec - tolerans, (once ?: -1e9) + 0.08)); val b = kare(n.startSec + tolerans)
                var en = 0f; var ef = -1
                for (f in maxOf(a, d)..b) { val x = sm(f) - sm(f - d); if (x > en) { en = x; ef = f } }
                if (ef < 0) continue
                var tepe = 0f
                for (f in kare(n.startSec)..kare(n.endSec)) tepe = maxOf(tepe, sm(f))
                if (tepe <= 0f) continue
                m[i] = Baslangic(zaman(ef - d / 2), (en / tepe).toDouble())
            }
            out[l.id] = m
        }
        return out
    }

    // ------------------------------------------------------------------------------------------------- X4 (B) ayırma

    /**
     * EK3 X4 (B) ayarları. Varsayılanlar: `scripts/x4_ayirma.py` VARSAYILAN ile aynı (dev kümesinin çift sıralı
     * yarısında seçildi; docs/arastirma/ses-cikarma.md "(B) ölçüm").
     */
    data class AyirmaAyar(
        /** NMF'nin modellediği üst frekans (Hz); üstündeki kutular karenin üst bandındaki parti payını alır. */
        val fmax: Double = 8000.0,
        val harmonik: Int = 40,
        /** Harmonik çevresinde şablon desteği (± cent, en az ±2 kutu). */
        val genislikC: Double = 8.0,
        /** Etkinlik penceresi: nota başından önce / sonundan sonra (sn). */
        val on: Double = 0.2,
        val arka: Double = 0.2,
        val yineleme: Int = 40,
        /** İlk bu kadar yinelemede şablon (W) sabit, yalnız etkinlik güncellenir. */
        val wIlk: Int = 10,
        /** Wiener maske üssü. */
        val p: Double = 2.0,
        /** Hiçbir partiye ait olmayan serbest (düz) bileşen sayısı. */
        val gurultu: Int = 0,
        /** Maske = (Vp + τ·ort(Vp)) / (V + τ·ort(V)): modellenmeyen kutuda karenin parti payı. */
        val payTaban: Double = 0.1,
        /** Perde başına alt-perde şablonları (vibrato ve kayma izlenir): sayı ve aralık (cent). */
        val altSayi: Int = 9,
        val altAdimC: Double = 15.0,
        /** Eşlik hattı (piyano) akortludur: vibrato/kayma yok, yalnız yazılı perdenin şablonu (X4 B tur 2). */
        val eslikTek: Boolean = true,
    )

    /** [ses]: partinin ayrılmış sesi (girdiyle aynı uzunluk). [bosNota]: zamanında etkinliği sıfır kalan nota sayısı. */
    class AyrilmisParti(val ses: FloatArray, val bosNota: Int, val nota: Int)

    private const val A_PENCERE = 2048
    private const val A_HOP = 256

    /**
     * Nota bilgili parti ayırma: doğrusal STFT'de (2048/256, Hann) her (parti, perde, alt-perde) için harmonik tarak
     * şablonu; etkinlik yalnız notadaki zamanın [AyirmaAyar.on]/[AyirmaAyar.arka] çevresinde. KL çarpımsal güncelleme;
     * sonra parti başına Wiener maske (üs p) ve ISTFT (örtüşmeli toplama). [eser] kayıt zamanında olmalı (hizalanmış).
     * Dönüş: parti id → ayrılmış ses. Bellek: kare × fmax kutusu float iki kez (4 dk, 8 kHz: ~120 MB); STFT sentezde
     * yeniden hesaplanır. Python karşılığı: `scripts/x4_ayirma.py` yeni_ayir.
     */
    fun ayir(ses: FloatArray, sr: Int, eser: Score, ayar: AyirmaAyar = AyirmaAyar()): Map<String, AyrilmisParti> {
        val n = A_PENCERE; val hop = A_HOP; val nk = n / 2 + 1
        val nf = (ses.size + n / 2) / hop + 1
        val df = sr.toDouble() / n
        val kmax = minOf(nk, (ayar.fmax / df).toInt() + 1)
        val fft = Fft(n)
        val pen = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        fun kareAl(f: Int) {
            val o = f * hop - n / 2
            for (i in 0 until n) { val j = o + i; re[i] = if (j in ses.indices) ses[j] * pen[i] else 0.0; im[i] = 0.0 }
            fft.transform(re, im)
        }
        val v = Array(nf) { f -> kareAl(f); FloatArray(kmax) { k -> sqrt(re[k] * re[k] + im[k] * im[k]).toFloat() } }
        fun kare(t: Double) = (t * sr / hop).roundToInt().coerceIn(0, nf - 1)

        // Bileşenler: (parti, perde) → alt-perde sütunları; sahip: parti sırası (−1: serbest)
        val partiler = eser.lines.map { it.id }
        val perde = LinkedHashMap<Pair<String, Int>, IntArray>()
        val wKutu = ArrayList<IntArray>(); val wDeger = ArrayList<FloatArray>(); val sahip = ArrayList<Int>()
        val sapma = DoubleArray(ayar.altSayi) { ayar.altAdimC * (it - (ayar.altSayi - 1) / 2.0) }
        for ((pi, l) in eser.lines.withIndex()) for (nt in l.notes) {
            if (nt.midi !in 24..100 || (l.id to nt.midi) in perde) continue
            val sp = if (ayar.eslikTek && l.accompaniment) doubleArrayOf(0.0) else sapma
            perde[l.id to nt.midi] = IntArray(sp.size) { j ->
                val f0 = 440.0 * Math.pow(2.0, (nt.midi - 69 + sp[j] / 100) / 12)
                val deger = FloatArray(kmax)
                for (hh in 1..ayar.harmonik) {
                    val fh = f0 * hh; if (fh >= ayar.fmax) break
                    val gen = maxOf(2 * df, fh * (Math.pow(2.0, ayar.genislikC / 1200) - 1))
                    for (k in maxOf(0, ((fh - gen) / df).toInt())..minOf(kmax - 1, ((fh + gen) / df).toInt() + 1)) {
                        val fk = k * df; if (abs(fk - fh) > gen) continue
                        val u = (fk - fh) / (1.5 * df)
                        deger[k] += ((exp(-u * u) + 0.05) / hh).toFloat()
                    }
                }
                val kb = (0 until kmax).filter { deger[it] > 0f }.toIntArray()
                wKutu += kb; wDeger += FloatArray(kb.size) { deger[kb[it]] }; sahip += pi
                wKutu.size - 1
            }
        }
        val npc = wKutu.size
        for (j in 0 until ayar.gurultu) {
            wKutu += IntArray(kmax) { it }
            wDeger += FloatArray(kmax) { if (j == 0) 1f else (1.0 - 0.95 * it / maxOf(1, kmax - 1)).toFloat() }
            sahip += -1
        }
        val nc = wKutu.size
        for (c in 0 until nc) { val s = wDeger[c].sum(); if (s > 0f) for (i in wDeger[c].indices) wDeger[c][i] /= s }
        // Etkinlik: yalnız notadaki zamanın çevresinde sıfırdan farklı (çarpımsal güncellemede sıfır sıfır kalır)
        val ort = (v.sumOf { r -> r.sum().toDouble() } / nf).toFloat()
        val h = Array(nc) { FloatArray(nf) }
        val etkin = Array(nf) { ArrayList<Int>(8) }
        for (l in eser.lines) for (nt in l.notes) {
            val cs = perde[l.id to nt.midi] ?: continue
            for (f in kare(nt.startSec - ayar.on)..kare(nt.endSec + ayar.arka)) for (c in cs) if (h[c][f] == 0f) { h[c][f] = ort / 4; etkin[f] += c }
        }
        for (c in npc until nc) for (f in 0 until nf) { h[c][f] = ort / 4; etkin[f] += c }
        // KL çarpımsal güncelleme (W sütun toplamı 1 → Wᵀ1 = 1)
        val yaklasik = Array(nf) { FloatArray(kmax) }
        val eps = 1e-9f
        fun carp() {
            for (f in 0 until nf) {
                val r = yaklasik[f]; java.util.Arrays.fill(r, eps)
                for (c in etkin[f]) { val a = h[c][f]; if (a == 0f) continue; val kb = wKutu[c]; val wd = wDeger[c]; for (i in kb.indices) r[kb[i]] += wd[i] * a }
            }
        }
        for (y in 0 until ayar.yineleme) {
            carp()
            for (f in 0 until nf) {
                val r = yaklasik[f]; val vv = v[f]
                for (c in etkin[f]) {
                    val a = h[c][f]; if (a == 0f) continue
                    val kb = wKutu[c]; val wd = wDeger[c]; var s = 0f
                    for (i in kb.indices) s += wd[i] * vv[kb[i]] / r[kb[i]]
                    h[c][f] = a * s
                }
            }
            if (y < ayar.wIlk) continue
            carp()
            for (c in 0 until nc) {
                val kb = wKutu[c]; val wd = wDeger[c]; val pay = FloatArray(kb.size); var hs = 0f
                for (f in 0 until nf) {
                    val a = h[c][f]; if (a == 0f) continue
                    hs += a; val r = yaklasik[f]; val vv = v[f]
                    for (i in kb.indices) pay[i] += vv[kb[i]] / r[kb[i]] * a
                }
                if (hs <= 0f) continue
                var top = 0f
                for (i in kb.indices) { wd[i] *= pay[i] / hs; top += wd[i] }
                if (top > 0f) { for (i in kb.indices) wd[i] /= top; for (f in 0 until nf) h[c][f] *= top }
            }
        }
        // Değerlendirilemeyen nota: zamanında (bas…son) bileşenlerinin etkinliği sıfır
        var hEnBuyuk = 0f
        for (c in 0 until npc) for (x in h[c]) if (x > hEnBuyuk) hEnBuyuk = x
        val bos = IntArray(partiler.size); val say = IntArray(partiler.size)
        for ((pi, l) in eser.lines.withIndex()) for (nt in l.notes) {
            say[pi]++
            val cs = perde[l.id to nt.midi]
            var t = 0.0
            if (cs != null) for (f in kare(nt.startSec)..kare(nt.endSec)) for (c in cs) t += h[c][f]
            if (t <= 1e-6 * hEnBuyuk) bos[pi]++
        }
        // Wiener maske ve yeniden sentez (tüm partiler birlikte)
        val npt = partiler.size
        val uz = (nf - 1) * hop + n
        val cikis = Array(npt) { DoubleArray(uz) }
        val ws = DoubleArray(uz)
        val grup = Array(npt) { DoubleArray(kmax) }
        val serbest = DoubleArray(kmax)
        val tum = DoubleArray(kmax)
        val k2 = kmax / 2
        val mr = DoubleArray(n); val mi = DoubleArray(n)
        for (f in 0 until nf) {
            for (g in grup) java.util.Arrays.fill(g, 0.0)
            java.util.Arrays.fill(tum, 0.0)
            for (c in etkin[f]) {
                val a = h[c][f]; if (a == 0f) continue
                val kb = wKutu[c]; val wd = wDeger[c]
                if (sahip[c] >= 0) { val g = grup[sahip[c]]; for (i in kb.indices) g[kb[i]] += (wd[i] * a).toDouble() }
                else {
                    java.util.Arrays.fill(serbest, 0.0)
                    for (i in kb.indices) serbest[kb[i]] = (wd[i] * a).toDouble()
                    for (k in 0 until kmax) tum[k] += Math.pow(serbest[k], ayar.p)
                }
            }
            for (g in grup) for (k in 0 until kmax) { g[k] = Math.pow(g[k], ayar.p); tum[k] += g[k] }
            val tumOrt = tum.average()
            var tumUst = 0.0; for (k in k2 until kmax) tumUst += tum[k]
            kareAl(f)
            val o = f * hop
            for (i in 0 until n) ws[o + i] += pen[i] * pen[i]
            for (pi in 0 until npt) {
                val g = grup[pi]; val gOrt = g.average()
                var gUst = 0.0; for (k in k2 until kmax) gUst += g[k]
                val ust = gUst / (tumUst + 1e-12)
                for (k in 0 until nk) {
                    val m = if (k < kmax) (g[k] + ayar.payTaban * gOrt) / (tum[k] + ayar.payTaban * tumOrt + 1e-12) else ust
                    mr[k] = re[k] * m; mi[k] = im[k] * m
                    if (k in 1 until n / 2) { mr[n - k] = mr[k]; mi[n - k] = -mi[k] }
                }
                fft.transform(mr, mi, ters = true)
                val yy = cikis[pi]
                for (i in 0 until n) yy[o + i] += mr[i] * pen[i]
            }
        }
        val sonuc = LinkedHashMap<String, AyrilmisParti>()
        for ((pi, id) in partiler.withIndex()) {
            val yy = cikis[pi]
            sonuc[id] = AyrilmisParti(FloatArray(ses.size) { i -> val j = i + n / 2; (yy[j] / maxOf(ws[j], 1e-8)).toFloat() }, bos[pi], say[pi])
        }
        return sonuc
    }

    // ------------------------------------------------------------------------------------------------- K-047 (b) baskın yol

    /** K-047 (b) eşiği (dB): [baskinlikDb] bunu geçerse baskın yol. Dev kümesinin çift sıralı yarısında seçildi. */
    const val ATLA_ESIK_DB = 1.5

    /**
     * K-047 (b) tur 4: baskın yolda çıkışa geri katılan kayıt payı α; çıkış = α·kayıt + (1 − α)·ayrılmış. 1,0 = ayırma
     * tümüyle atlanır (tur 3). Dev çift yarıda seçildi (özgün koşul ortalaması α 0,4–0,7 arasında düz; ortası).
     */
    const val BASKIN_KARISIM = 0.6

    /**
     * Tek partinin ayrılmış sesi ya da (hedef zaten baskınsa) kayıtla karıştırılmış hâli. [atlandi]: baskın yol
     * (ses = α·kayıt + (1 − α)·ayrılmış; α = 1 ise kaydın kendisi). [baskinlikDb]: null ise hesaplanamadı (hedefin ya da
     * öbür partilerin notası yok, kayıt sessiz); ayırma olduğu gibi uygulanır.
     */
    class HedefSesi(val ses: FloatArray, val atlandi: Boolean, val baskinlikDb: Double?, val bosNota: Int, val nota: Int)

    /**
     * EK3 X4 (B), K-047 (b): hedef partinin sesi. Ayırma ([ayir]) yapılır; hedef kayıtta zaten baskınsa
     * ([baskinlikDb] ≥ [atlaEsikDb]) ayrılmış sese kayıt [baskinKarisim] payıyla geri katılır (öne çıkmış parti kaydında
     * tam ayırma SDR'yi düşürüyor; tam atlama ise ayırmanın kazancını sıfırlıyor). Yalnız ayrılmış sesin kullanıldığı yol
     * içindir; X4 (C) ayırma payı ([PartiVarligi.nmfPaylari]) [ayir]'ı doğrudan çağırır, bundan etkilenmez. Maliyet: iki
     * ayırma (kayıt + sentetik karışım). Python karşılığı: `scripts/x4_ayirma.py` olc (yeni) + baskinlik + baskin_cikis.
     */
    fun ayirHedef(
        ses: FloatArray, sr: Int, eser: Score, hedefId: String,
        ayar: AyirmaAyar = AyirmaAyar(), atlaEsikDb: Double = ATLA_ESIK_DB, baskinKarisim: Double = BASKIN_KARISIM,
    ): HedefSesi {
        val ay = ayir(ses, sr, eser, ayar).getValue(hedefId)
        val b = baskinlikDb(ses, ay.ses, sr, eser, hedefId, ayar)
        val baskin = b != null && b >= atlaEsikDb
        val cikis = when {
            !baskin -> ay.ses
            baskinKarisim >= 1.0 -> ses.copyOf()
            else -> FloatArray(ses.size) { (baskinKarisim * ses[it] + (1 - baskinKarisim) * ay.ses[it]).toFloat() }
        }
        return HedefSesi(cikis, baskin, b, ay.bosNota, ay.nota)
    }

    /** Ayrılmış sesin kayıttaki enerji payı Σy²/Σx²; kayıt sessizse null. */
    fun enerjiPayi(ses: FloatArray, y: FloatArray): Double? {
        var ex = 0.0; var ey = 0.0
        for (i in ses.indices) { ex += ses[i].toDouble() * ses[i]; ey += y[i].toDouble() * y[i] }
        return if (ex > 0) ey / ex else null
    }

    /**
     * K-047 (b): hedefin kayıtta baskınlığı (dB), hedef ses düzeyine bakmadan, yalnız kayıttan ve partisyondan.
     * logit_dB(kayıtta hedef payı) − logit_dB(aynı partisyonun eşit düzeyli sentetik karışımında hedef payı); pay,
     * ayırmanın ayrılmış hedef enerjisi / kayıt enerjisi. Sentetik karışım: hedef [sentezSes], öbür partiler
     * [sentezSes] ya da eşlikse [sentezPiyano], öbürlerinin toplam gücü hedefinkine eşit. Ayırmanın parçaya özgü
     * yanlılığı (ör. Bas'ın harmoniklerini üst partilerin şablonları alıyor) böylece düşer: eşit düzeyde ≈ 0 dB.
     */
    fun baskinlikDb(ses: FloatArray, ayrilmis: FloatArray, sr: Int, eser: Score, hedefId: String, ayar: AyirmaAyar = AyirmaAyar()): Double? {
        val pk = enerjiPayi(ses, ayrilmis) ?: return null
        val n = ses.size
        val hedef = eser.lines.firstOrNull { it.id == hedefId } ?: return null
        val h = sentezSes(hedef.notes, n, sr)
        val o = DoubleArray(n)
        for (l in eser.lines) if (l.id != hedefId) {
            val x = if (l.accompaniment) sentezPiyano(l.notes, n, sr) else sentezSes(l.notes, n, sr)
            for (i in 0 until n) o[i] += x[i]
        }
        var eh = 0.0; var eo = 0.0
        for (i in 0 until n) { eh += h[i] * h[i]; eo += o[i] * o[i] }
        if (eh <= 0 || eo <= 0) return null
        val k = sqrt(eh / eo)
        val karisim = FloatArray(n) { (h[it] + o[it] * k).toFloat() }
        val ps = enerjiPayi(karisim, ayir(karisim, sr, eser, ayar).getValue(hedefId).ses) ?: return null
        return logitDb(pk) - logitDb(ps)
    }

    private fun logitDb(p: Double): Double { val q = p.coerceIn(1e-6, 1 - 1e-6); return 10 * log10(q / (1 - q)) }

    /**
     * Partisyondan genel ses: her notada 5,5 Hz ±30 c vibrato, 1/h genlikli harmonikler (en yüksek vibratoda 8 kHz'in
     * altı), 30 ms giriş / 50 ms çıkış. Python: `x4_ayirma.sentez_ses`.
     */
    fun sentezSes(notalar: List<com.notauyumu.core.Note>, n: Int, sr: Int): DoubleArray {
        val x = DoubleArray(n)
        val vib = Math.pow(2.0, 30.0 / 1200)
        for (nt in notalar) {
            val a = maxOf(0, (nt.startSec * sr).toInt()); val e = minOf(n, (nt.endSec * sr).toInt())
            if (e <= a) continue
            val f0 = 440.0 * Math.pow(2.0, (nt.midi - 69) / 12.0)
            val hmax = (8000.0 / (f0 * vib)).toInt()
            var ph = 0.0
            for (i in a until e) {
                val t = (i - a).toDouble() / sr
                ph += 2 * PI * f0 * Math.pow(2.0, 30.0 / 1200 * sin(2 * PI * 5.5 * t)) / sr
                val zarf = minOf(1.0, t / 0.03) * minOf(1.0, (e - i).toDouble() / sr / 0.05)
                var s = 0.0
                for (hh in 1..hmax) s += sin(hh * ph) / hh
                x[i] += zarf * s
            }
        }
        return x
    }

    /** Eşlik (piyano) için genel ses: 5 harmonik (0,6^k), üstel sönüm. Python: `x4_ayirma.sentez_piyano`. */
    fun sentezPiyano(notalar: List<com.notauyumu.core.Note>, n: Int, sr: Int): DoubleArray {
        val x = DoubleArray(n)
        for (nt in notalar) {
            val a = maxOf(0, (nt.startSec * sr).toInt()); val e = minOf(n, (nt.endSec * sr).toInt())
            if (e <= a) continue
            val f = 440.0 * Math.pow(2.0, (nt.midi - 69) / 12.0)
            for (i in a until e) {
                val t = (i - a).toDouble() / sr
                var s = 0.0
                for (k in 0 until 5) s += Math.pow(0.6, k.toDouble()) * sin(2 * PI * f * (k + 1) * t)
                x[i] += s * exp(-2.5 * t)
            }
        }
        return x
    }
}
