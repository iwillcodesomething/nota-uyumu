package com.notauyumu.core.kontrol

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * K-076 m.3(a): referans üstüne kayıtta hoparlörden sızan BİLİNEN referansı kayıttan çıkarır
 * (ön-kayıt docs/olcumler/v5-sizinti-a-onkayit.md). Saf Kotlin, Android + web ortak; ağ yok (R-1).
 *
 * Girdi HİZALANMIŞ referanstır (kayıt zaman çizgisinde, saat kayması doğrusal düzeltilmiş; hizalama ayrı aşama). Yöntem:
 * STFT alanında bölme başına evrişimli aktarım işlevi (CTF, [Ayar.suzgecMs] uzunluğunda, [Ayar.payMs] nedensel olmayan payla)
 * NLMS ile; değişken adım + çift konuşma denetimi (μ = η·|Ŷ|²/|E|², η = |E|²–|Ŷ|² kovaryansından). İki geçiş: (1) kayıt
 * SONDAN BAŞA uyarlanır, ~[Ayar.anlikSn] aralıkla süzgeç anlık görüntüsü ve bölme artık gücü saklanır; (2) BAŞTAN SONA, (1)'in
 * son (= kaydın başında yakınsamış) süzgeciyle başlayıp uyarlanır; çıkarılan kestirim, ileri süzgeç ile geri anlık
 * görüntüsünün artık güce ters orantılı ağırlıklı ortalamasıdır (yumuşatılmış süzgeç). Son olarak Wiener: kalıntı PSD
 * R = η̂·|Ŷ|² (η̂ kaydın tamamından, geçiş 1), karar güdümlü kazanç.
 *
 * Kalıntı oranı (K-076 §4 kritik risk; API'nin parçası): kare başına korist enerjisi / kestirilen kalıntı (dB). Koristin
 * partisi referanstayken giderilemeyen kalıntı doğru söyleyiş gibi görünebilir; oran düşükse puanlama tarafı notayı gri yapar.
 */
class SizintiGiderici(val ayar: Ayar = Ayar()) {

    data class Ayar(
        /** STFT penceresi üst sınırı (ms; 2'nin kuvveti örnek, atlama pencere/4). */
        val pencereMs: Double = 128.0,
        /** Aktarım işlevi (oda + hoparlör) süresi; ≥ 250 ms yankı kuyruğu. */
        val suzgecMs: Double = 300.0,
        /** Nedensel olmayan pay: mikrofon bu kadar geciktirilmiş sayılır (hizalama hatası). */
        val payMs: Double = 20.0,
        val muMax: Double = 0.3,
        val muMin: Double = 0.02,
        /** Wiener kalıntı katsayısının alt sınırı (η̂ ∈ [etaMin, 1]). */
        val etaMin: Double = 0.01,
        /**
         * η₂ (kalıntı oranı) üst sınırı: koristin partisi referanstayken korist |Ŷ|² ile ilintili olur, kovaryans η̂'yı şişirir (korist kalıntı
         * sayılır → ayırt edicilik düşer). 1,0 = sınırsız (yalnız güvenli yön).
         */
        val etaTavan: Double = 1.0,
        /**
         * Kalıntı oranının η₂ kestirimi (geçiş 2 çıktısından, bant grubu başına; Wiener'in η̂'sı her zaman kovaryans):
         * 0 → kovaryans eğimi; q ∈ (0, 1) → referansın etkin olduğu karelerde Σ|O|²/Σ|Ŷ|² oranının q yüzdeliği (korist
         * sustuğu/nefes aldığı kareler kalıntıyı verir; korist hep söylerse fazla kestirir: güvenli yön).
         */
        val etaYuzdelik: Double = 0.25,
        /** Kalıntı oranında kalıntı kestirimine eklenen güvenlik payı (dB; büyük → daha çok gri). */
        val kalintiPayDb: Double = 0.0,
        /** Wiener kazanç tabanı. */
        val gMin: Double = 0.1,
        val wiener: Boolean = true,
        /** Geri geçiş anlık görüntü aralığı. */
        val anlikSn: Double = 1.0,
        /** Kalıntı oranı bandı (Hz). */
        val bantAltHz: Double = 100.0,
        val bantUstHz: Double = 5000.0,
        /** Puanlama: notanın ortanca kalıntı oranı (dB) bunun altındaysa nota gri (ESLIK), asla yeşil. */
        val notaEsikDb: Double = 6.0,
        /** Puanlama: kalıntı nedeniyle gri nota oranı bunu aşarsa kayıt "eşlik nedeniyle güvenilir değil" (K-076). */
        val kayitGriEsik: Double = 0.10,
    )

    /** Kare başına kalıntı oranı: kare i'nin merkezi [basSn] + i·[adimSn]. */
    class Kalinti(val basSn: Double, val adimSn: Double, val oranDb: FloatArray) {
        /** [a, b] aralığındaki karelerin ortanca oranı (dB); aralıkta kare yoksa en yakın kare; hiç kare yoksa NaN. */
        fun ortanca(a: Double, b: Double): Double {
            if (oranDb.isEmpty()) return Double.NaN
            val i0 = kotlin.math.ceil((a - basSn) / adimSn).toInt().coerceIn(0, oranDb.size - 1)
            val i1 = kotlin.math.floor((b - basSn) / adimSn).toInt().coerceIn(0, oranDb.size - 1)
            if (i1 < i0) return oranDb[(((a + b) / 2 - basSn) / adimSn).toInt().coerceIn(0, oranDb.size - 1)].toDouble()
            val d = FloatArray(i1 - i0 + 1) { oranDb[i0 + it] }; d.sort()
            return if (d.size % 2 == 1) d[d.size / 2].toDouble() else (d[d.size / 2 - 1] + d[d.size / 2]) / 2.0
        }
    }

    /** [sonum]: kalıntı kuyruğunun çerçeve başına güç sönümü (tanı). */
    class Sonuc(val temiz: FloatArray, val kalinti: Kalinti, val sonum: Double = Double.NaN, val etaOrt: Double = Double.NaN)

    /**
     * [kayit] ve hizalanmış [referans] (aynı [sr]; uzunluk farkı sıfırla tamamlanır) → temizlenmiş kayıt + kalıntı oranı.
     * [ilerleme] 0..1 (geçiş 1: 0–0,5; geçiş 2: 0,5–1); fırlatırsa iş orada durur (iptal).
     */
    fun isle(kayit: FloatArray, referans: FloatArray, sr: Int, ilerleme: ((Double) -> Unit)? = null): Sonuc {
        val n = nOf(sr, ayar.pencereMs); val hop = n / 4; val B = n / 2 + 1
        val len = kayit.size
        val F = if (len == 0) 0 else (len - 1 + n - hop) / hop + 1
        val D = kotlin.math.round(ayar.payMs / 1000.0 * sr / hop).toInt().coerceAtLeast(0)
        val K = (kotlin.math.ceil(ayar.suzgecMs / 1000.0 * sr / hop).toInt() + D).coerceAtLeast(1)
        val S = max(1, kotlin.math.round(ayar.anlikSn * sr / hop).toInt())
        val lam = exp(-hop.toDouble() / sr / 1.0)        // ~1 sn yumuşatma
        val win = DoubleArray(n) { sqrt(0.5 - 0.5 * cos(2 * PI * it / n)) }
        val bAlt = max(1, (ayar.bantAltHz * n / sr).toInt()); val bUst = min(B - 1, (ayar.bantUstHz * n / sr).toInt())
        val an = Analiz(n, hop, win, kayit, referans, K, B)

        // ---------- geçiş 1: sondan başa
        val snapSay = (F - 1) / S + 1
        val snapH = Array(snapSay) { FloatArray(0) }
        val snapP = Array(snapSay) { FloatArray(0) }
        val hb = Uyarlayici(K, B, ayar, lam)
        val pRes = DoubleArray(B) { 0.0 }
        // η̂ (Wiener) birikimleri: geri geçişin ısınma sonrası kısmı (kaydın sonundaki ilk ısınma dışarıda)
        val isinma = min(F / 5, kotlin.math.round(8.0 * sr / hop).toInt())
        val sE = DoubleArray(B); val sY = DoubleArray(B); val sEY = DoubleArray(B); val sYY = DoubleArray(B); var sN = 0
        val yhRe = DoubleArray(B); val yhIm = DoubleArray(B)
        val G = 16
        val grup = IntArray(B) { k -> if (k <= bAlt) 0 else min(G - 1, (G * kotlin.math.ln(k.toDouble() / bAlt) / kotlin.math.ln(max(bAlt + 1, bUst).toDouble() / bAlt)).toInt()) }
        for (l in F - 1 downTo 0) {
            an.hazirla(l, D)
            hb.tahmin(an, l + D, yhRe, yhIm)
            for (k in 0 until B) {
                val eR = an.yRe[k] - yhRe[k]; val eI = an.yIm[k] - yhIm[k]
                val e2 = eR * eR + eI * eI; val y2 = yhRe[k] * yhRe[k] + yhIm[k] * yhIm[k]
                pRes[k] = lam * pRes[k] + (1 - lam) * e2
                if (F - 1 - l >= isinma) { sE[k] += e2; sY[k] += y2; sEY[k] += e2 * y2; sYY[k] += y2 * y2 }
            }
            if (F - 1 - l >= isinma) sN++
            hb.uyarla(an, l + D, yhRe, yhIm)
            if (l % S == 0) {
                snapH[l / S] = hb.kopya()
                snapP[l / S] = FloatArray(B) { pRes[it].toFloat() }
            }
            if (ilerleme != null && l % 256 == 0) ilerleme(0.5 * (F - l).toDouble() / F)
        }
        val eta = DoubleArray(B) { k ->
            if (sN < 2) 1.0 else {
                val mE = sE[k] / sN; val mY = sY[k] / sN
                val v = sYY[k] / sN - mY * mY
                if (v <= 1e-30) ayar.etaMin else ((sEY[k] / sN - mE * mY) / v).coerceIn(ayar.etaMin, 1.0)
            }
        }
        // komşu bölmelerle yumuşat (bölme başına kestirim gürültülü)
        val etaS = DoubleArray(B) { k -> var s = 0.0; var c = 0; for (j in k - 2..k + 2) if (j in 0 until B) { s += eta[j]; c++ }; max(ayar.etaMin, s / c) }
        val pay = kotlin.math.exp(ayar.kalintiPayDb / 10 * kotlin.math.ln(10.0))

        // ---------- geçiş 2: baştan sona
        val hf = Uyarlayici(K, B, ayar, lam).also { it.yukle(hb) }
        val pF = DoubleArray(B) { pRes[it] }
        val ybRe = DoubleArray(B); val ybIm = DoubleArray(B)
        val sOnce = DoubleArray(B)
        // geç yankı / süzgeç dışı kuyruk: kalıntı en az bu oranla sönerek sürer (ρ geri süzgecin son musluklarının eğiminden)
        val rho = hb.sonumKatsayisi(D)
        val r0 = DoubleArray(B)
        val oRe = DoubleArray(B); val oIm = DoubleArray(B)
        // kalıntı oranı için bant grubu başına kare toplamları (Σ|O|², Σ|Ŷ|²); oran geçiş 2 bitince bunlardan
        val goE = Array(G) { FloatArray(F) }; val goC = Array(G) { FloatArray(F) }
        val out = DoubleArray(len); val norm = DoubleArray(len)
        val zRe = DoubleArray(n); val zIm = DoubleArray(n)
        val fft = an.fft
        for (l in 0 until F) {
            an.hazirla(l, D)
            hf.tahmin(an, l + D, yhRe, yhIm)
            val j0 = min(l / S, snapSay - 1); val j1 = min(j0 + 1, snapSay - 1)
            val a = if (j1 == j0) 0.0 else (l - j0 * S).toDouble() / S
            Uyarlayici.tahminAnlik(an, l + D, K, B, snapH[j0], snapH[j1], a, ybRe, ybIm)
            for (k in 0 until B) {
                val eR = an.yRe[k] - yhRe[k]; val eI = an.yIm[k] - yhIm[k]
                pF[k] = lam * pF[k] + (1 - lam) * (eR * eR + eI * eI)
                val pb = (1 - a) * snapP[j0][k] + a * snapP[j1][k]
                val w = if (pF[k] + pb <= 1e-30) 0.5 else pb / (pF[k] + pb)
                val cR = w * yhRe[k] + (1 - w) * ybRe[k]; val cI = w * yhIm[k] + (1 - w) * ybIm[k]
                oRe[k] = an.yRe[k] - cR; oIm[k] = an.yIm[k] - cI
                val c2 = cR * cR + cI * cI
                r0[k] = etaS[k] * c2
                if (k in bAlt..bUst) { val g = grup[k]; goE[g][l] += (oRe[k] * oRe[k] + oIm[k] * oIm[k]).toFloat(); goC[g][l] += c2.toFloat() }
            }
            for (k in 0 until B) {
                val oR = oRe[k]; val oI = oIm[k]
                val o2 = oR * oR + oI * oI
                val r = r0[k]
                var g = 1.0
                if (ayar.wiener && r > 1e-20) {
                    val gam = o2 / r
                    val xi = 0.9 * sOnce[k] / r + 0.1 * max(gam - 1.0, 0.0)
                    g = max(ayar.gMin, xi / (1.0 + xi))
                }
                sOnce[k] = g * g * o2
                zRe[k] = g * oR; zIm[k] = g * oI
            }
            hf.uyarla(an, l + D, yhRe, yhIm)
            // ters STFT (kök-Hann sentez, örtüşerek topla)
            for (k in 1 until B - 1) { zRe[n - k] = zRe[k]; zIm[n - k] = -zIm[k] }
            zIm[0] = 0.0; zIm[B - 1] = 0.0
            fft.transform(zRe, zIm, ters = true)
            val s0 = l * hop - (n - hop)
            for (i in 0 until n) {
                val t = s0 + i
                if (t in 0 until len) { out[t] += zRe[i] * win[i]; norm[t] += win[i] * win[i] }
            }
            if (ilerleme != null && l % 256 == 0) ilerleme(0.5 + 0.5 * l.toDouble() / F)
        }
        val temiz = FloatArray(len) { if (norm[it] > 1e-9) (out[it] / norm[it]).toFloat() else 0f }

        // ---------- kalıntı oranı (geçiş 2'nin tamamından): grup başına η₂ (kovaryans ya da etkin karelerde oran yüzdeliği),
        // R'_g(l) = max(η₂·Σ|Ŷ|², ρ·R'_g(l−1)) (sönen kuyruk); oran = Σ|O|² / (pay·ΣR') − 1 (dB, [−60, 60])
        val eta2 = DoubleArray(G) { g -> grupEta(goE[g], goC[g], F) }
        val oran = FloatArray(F)
        val rOnce = DoubleArray(G)
        for (l in 0 until F) {
            var sO = 0.0; var sR = 0.0
            for (g in 0 until G) {
                val r = max(eta2[g] * goC[g][l], rho * rOnce[g]); rOnce[g] = r
                sO += goE[g][l]; sR += r
            }
            sR *= pay
            oran[l] = (if (sR <= 1e-18) 60.0 else 10 * log10(max(sO / sR - 1.0, 1e-6))).coerceIn(-60.0, 60.0).toFloat()
        }
        val bas = (-(n - hop) + n / 2).toDouble() / sr
        return Sonuc(temiz, Kalinti(bas, hop.toDouble() / sr, oran), rho, eta2.average())
    }

    /** Bir bant grubunun kalıntı katsayısı: [Ayar.etaYuzdelik] > 0 → etkin karelerde e/c yüzdeliği, değilse kovaryans eğimi. */
    private fun grupEta(e: FloatArray, c: FloatArray, F: Int): Double {
        if (F < 10) return 1.0
        val sirali = c.copyOf().also { it.sort() }
        val esik = max(1e-20, 0.01 * sirali[(0.9 * (F - 1)).toInt()])
        val v: Double
        if (ayar.etaYuzdelik > 0) {
            val r = (0 until F).filter { c[it] > esik }.map { e[it].toDouble() / c[it] }.sorted()
            v = if (r.size < 10) 1.0 else r[(ayar.etaYuzdelik * (r.size - 1)).toInt()]
        } else {
            var mE = 0.0; var mC = 0.0; var sEC = 0.0; var sCC = 0.0
            for (l in 0 until F) { mE += e[l]; mC += c[l]; sEC += e[l].toDouble() * c[l]; sCC += c[l].toDouble() * c[l] }
            mE /= F; mC /= F
            val va = sCC / F - mC * mC
            v = if (va <= 1e-30) 1.0 else (sEC / F - mE * mC) / va
        }
        return v.coerceIn(ayar.etaMin, max(ayar.etaMin, ayar.etaTavan))
    }

    /** STFT çerçeveleri: referans halka tamponu (K çerçeve) + o anki kayıt çerçevesi. */
    internal class Analiz(val n: Int, val hop: Int, val win: DoubleArray, val y: FloatArray, val x: FloatArray, val K: Int, val B: Int) {
        val fft = Fft(n)
        val xRe = Array(K) { DoubleArray(B) }; val xIm = Array(K) { DoubleArray(B) }
        private val etiket = LongArray(K) { Long.MIN_VALUE }
        /** Halkadaki çerçevelerin bölme başına toplam gücü Σ_m |X|² (her [hazirla]'da yeniden). */
        val px = DoubleArray(B)
        val yRe = DoubleArray(B); val yIm = DoubleArray(B)
        private val re = DoubleArray(n); private val im = DoubleArray(n)
        var pxOrt = 0.0

        fun yuva(j: Int): Int = ((j % K) + K) % K

        /** Kayıt çerçevesi [l] + referans çerçeveleri [l+D-K+1, l+D]; yeni gereken referans çerçevesi kayıtla birlikte (tek FFT). */
        fun hazirla(l: Int, D: Int) {
            // y(l) ile eksik ilk x çerçevesini paketle; kalan eksikleri tek tek
            var paket = -1
            for (j in l + D - K + 1..l + D) if (etiket[yuva(j)] != j.toLong()) { paket = j; break }
            doldur(re, im, y, l, if (paket >= 0) x else null, paket)
            fft.transform(re, im)
            for (k in 0 until B) {
                val a = re[k]; val b = im[k]; val c = re[(n - k) % n]; val d = im[(n - k) % n]
                yRe[k] = (b + d) / 2; yIm[k] = (c - a) / 2
                if (paket >= 0) { val s = yuva(paket); xRe[s][k] = (a + c) / 2; xIm[s][k] = (b - d) / 2 }
            }
            if (paket >= 0) etiket[yuva(paket)] = paket.toLong()
            for (j in l + D - K + 1..l + D) {
                if (etiket[yuva(j)] == j.toLong()) continue
                doldur(re, im, x, j, null, 0)
                fft.transform(re, im)
                // tek gerçek sinyal im'e yazıldı: X = Y-formülü
                val s = yuva(j)
                for (k in 0 until B) { val a = re[k]; val b = im[k]; val c = re[(n - k) % n]; val d = im[(n - k) % n]; xRe[s][k] = (b + d) / 2; xIm[s][k] = (c - a) / 2 }
                etiket[s] = j.toLong()
            }
            var top = 0.0
            for (k in 0 until B) px[k] = 0.0
            for (m in 0 until K) { val r = xRe[m]; val i = xIm[m]; for (k in 0 until B) px[k] += r[k] * r[k] + i[k] * i[k] }
            for (k in 0 until B) top += px[k]
            pxOrt = top / B
        }

        /** re ← pencereli a-çerçevesi (yoksa 0), im ← pencereli b-çerçevesi. [imSig] im'e, [reSig] re'ye. */
        private fun doldur(re: DoubleArray, im: DoubleArray, imSig: FloatArray, imJ: Int, reSig: FloatArray?, reJ: Int) {
            val s1 = imJ * hop - (n - hop); val s2 = reJ * hop - (n - hop)
            for (i in 0 until n) {
                val t1 = s1 + i
                im[i] = if (t1 >= 0 && t1 < imSig.size) imSig[t1] * win[i] else 0.0
                val t2 = s2 + i
                re[i] = if (reSig != null && t2 >= 0 && t2 < reSig.size) reSig[t2] * win[i] else 0.0
            }
        }
    }

    /** Bölme başına K musluklu karmaşık NLMS (değişken adım, çift konuşma denetimi). Musluk m ↔ referans çerçevesi (son − m). */
    internal class Uyarlayici(val K: Int, val B: Int, val ayar: Ayar, val lam: Double) {
        val hRe = Array(K) { DoubleArray(B) }; val hIm = Array(K) { DoubleArray(B) }
        private val mE = DoubleArray(B); private val mY = DoubleArray(B); private val cEY = DoubleArray(B); private val vY = DoubleArray(B)
        private var pxOrt = 0.0

        fun tahmin(an: Analiz, son: Int, outRe: DoubleArray, outIm: DoubleArray) {
            for (k in 0 until B) { outRe[k] = 0.0; outIm[k] = 0.0 }
            for (m in 0 until K) {
                val s = an.yuva(son - m); val xr = an.xRe[s]; val xi = an.xIm[s]; val hr = hRe[m]; val hi = hIm[m]
                for (k in 0 until B) { outRe[k] += hr[k] * xr[k] - hi[k] * xi[k]; outIm[k] += hr[k] * xi[k] + hi[k] * xr[k] }
            }
        }

        fun uyarla(an: Analiz, son: Int, yhRe: DoubleArray, yhIm: DoubleArray) {
            pxOrt = lam * pxOrt + (1 - lam) * an.pxOrt
            val delta = 1e-3 * pxOrt + 1e-20
            val adimRe = DoubleArray(B); val adimIm = DoubleArray(B)
            for (k in 0 until B) {
                val eR = an.yRe[k] - yhRe[k]; val eI = an.yIm[k] - yhIm[k]
                val e2 = eR * eR + eI * eI; val y2 = yhRe[k] * yhRe[k] + yhIm[k] * yhIm[k]
                mE[k] = lam * mE[k] + (1 - lam) * e2; mY[k] = lam * mY[k] + (1 - lam) * y2
                cEY[k] = lam * cEY[k] + (1 - lam) * e2 * y2; vY[k] = lam * vY[k] + (1 - lam) * y2 * y2
                val v = vY[k] - mY[k] * mY[k]
                val eta = if (v <= 1e-30) 0.25 else ((cEY[k] - mE[k] * mY[k]) / v).coerceIn(0.005, 1.0)
                val mu = (eta * y2 / (e2 + 1e-30)).coerceIn(ayar.muMin, ayar.muMax)
                val g = if (an.px[k] <= delta * 1e-3) 0.0 else mu / (an.px[k] + delta)
                adimRe[k] = g * eR; adimIm[k] = g * eI
            }
            for (m in 0 until K) {
                val s = an.yuva(son - m); val xr = an.xRe[s]; val xi = an.xIm[s]; val hr = hRe[m]; val hi = hIm[m]
                // H += g·E·conj(X)
                for (k in 0 until B) { hr[k] += adimRe[k] * xr[k] + adimIm[k] * xi[k]; hi[k] += adimIm[k] * xr[k] - adimRe[k] * xi[k] }
            }
        }

        /** Oda sönümü: doğrudan yol sonrası ilk yarı musluk enerjisinin (bölmeler toplamı) çerçeve başına eğimi (güç), [0,3; 0,9]. */
        fun sonumKatsayisi(D: Int): Double {
            val m0 = D + 1; val m1 = min(K, m0 + max(3, (K - m0) / 2))
            if (m1 - m0 < 3) return 0.6
            var sx = 0.0; var sy = 0.0; var sxx = 0.0; var sxy = 0.0; var c = 0
            for (m in m0 until m1) {
                var e = 0.0; for (k in 0 until B) e += hRe[m][k] * hRe[m][k] + hIm[m][k] * hIm[m][k]
                val y = 10 * log10(e + 1e-30)
                sx += m; sy += y; sxx += m.toDouble() * m; sxy += m * y; c++
            }
            val egim = (c * sxy - sx * sy) / (c * sxx - sx * sx)
            return kotlin.math.exp(egim / 10 * kotlin.math.ln(10.0)).coerceIn(0.3, 0.9)
        }

        fun kopya(): FloatArray {
            val f = FloatArray(2 * K * B)
            for (m in 0 until K) for (k in 0 until B) { f[2 * (m * B + k)] = hRe[m][k].toFloat(); f[2 * (m * B + k) + 1] = hIm[m][k].toFloat() }
            return f
        }

        fun yukle(o: Uyarlayici) {
            for (m in 0 until K) { o.hRe[m].copyInto(hRe[m]); o.hIm[m].copyInto(hIm[m]) }
            o.mE.copyInto(mE); o.mY.copyInto(mY); o.cEY.copyInto(cEY); o.vY.copyInto(vY); pxOrt = o.pxOrt
        }

        companion object {
            /** İki anlık görüntünün doğrusal ara değeriyle tahmin. */
            fun tahminAnlik(an: Analiz, son: Int, K: Int, B: Int, h0: FloatArray, h1: FloatArray, a: Double, outRe: DoubleArray, outIm: DoubleArray) {
                for (k in 0 until B) { outRe[k] = 0.0; outIm[k] = 0.0 }
                val b = 1 - a
                for (m in 0 until K) {
                    val s = an.yuva(son - m); val xr = an.xRe[s]; val xi = an.xIm[s]
                    var p = 2 * m * B
                    for (k in 0 until B) {
                        val hr = b * h0[p] + a * h1[p]; val hi = b * h0[p + 1] + a * h1[p + 1]
                        outRe[k] += hr * xr[k] - hi * xi[k]; outIm[k] += hr * xi[k] + hi * xr[k]
                        p += 2
                    }
                }
            }
        }
    }

    companion object {
        /** Pencere: ≈ 46–64 ms, 2'nin kuvveti (16 kHz → 1024, 22,05 kHz → 1024, 44,1/48 kHz → 2048). */
        fun nOf(sr: Int, ms: Double = 64.0): Int { var n = 128; while (n * 2 <= ms / 1000.0 * sr) n *= 2; return n }
    }
}
