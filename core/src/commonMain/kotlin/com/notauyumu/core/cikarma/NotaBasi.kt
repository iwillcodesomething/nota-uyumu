package com.notauyumu.core.cikarma

import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln1p
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Öğrenilmiş nota başı dedektörü (EK3 X4 (A)): `scripts/x4_ortak.nb_*` aktarımı. 10 ms karede 19 özellik (16 kHz ses +
 * SwiftF0 izi), ±8 kare bağlam (323 giriş), 16 gizli birimli MLP (ReLU), sigmoid → kare başına "burada nota başlıyor"
 * olasılığı. [uygula], bölütleyicinin notalarını bu olasılığın tepelerine yaslar ve aynı perdeli tekrarı böler.
 * Ağırlık [NotaBasiAgirlik] (`scripts/x4_nota_basi_disa_aktar.py`). Altın test: `NotaBasiAltinTest` (jvmTest).
 */
object NotaBasi {
    const val HOP_SN = 0.01
    val OZELLIK_ADLARI = listOf(
        "zarf_db", "zarf_d1", "zarf_d3", "cukur", "tiz_oran", "aki", "guven", "guven_d2", "perde_sicrama", "sesli",
        "zarf_taban", "aki_dusuk", "aki_orta", "aki_yuksek", "aki_tiz", "perde_sicrama1", "perde_sicrama6",
        "vib_once", "vib_sonra",
    )
    val K = OZELLIK_ADLARI.size

    private const val SR = 16000
    private const val H = 160
    private const val W = 512
    private const val KUTU = W / 2 + 1
    private const val EPS = 1e-10

    /** Kare özellikleri: n_kare × [K] float32, satır öncelikli. */
    class Ozellikler(val nKare: Int, val veri: FloatArray) {
        operator fun get(k: Int, f: Int): Float = veri[k * K + f]
    }

    /**
     * `x4_ortak.nb_ozellikler`: [x16] 16 kHz mono; SwiftF0 izi ([swZaman] sn, [swHz], [swGuven]). Kare sayısı
     * max(1, ⌊n / 160⌋). Tayf iki geçişte yeniden hesaplanır (bant en büyüğü bütün parçadan): bellek O(kare · özellik).
     */
    fun ozellikler(x16: FloatArray, swZaman: DoubleArray, swHz: DoubleArray, swGuven: DoubleArray): Ozellikler {
        val n = max(1, x16.size / H)
        val pad = DoubleArray(W / 2 + x16.size + W).also { p -> for (i in x16.indices) p[W / 2 + i] = x16[i].toDouble() }
        val hann = DoubleArray(W) { 0.5 + 0.5 * cos(PI * (1 - W + 2 * it).toDouble() / (W - 1)) }
        val f = DoubleArray(KUTU) { it * (1.0 / (W * (1.0 / SR))) }
        fun bant(a: Double, b: Double): IntRange {
            val ilk = f.indexOfFirst { it >= a }; val son = f.indexOfLast { it < b }
            return ilk..son
        }
        val alc = bant(100.0, 2500.0); val tiz = bant(2500.0, 8000.0)
        // akı bantları: genel (0,1–5 kHz), düşük, orta, yüksek, tiz
        val akiBant = arrayOf(bant(100.0, 5000.0), bant(100.0, 600.0), bant(600.0, 2000.0), bant(2000.0, 5000.0), tiz)
        val fft = Fft(W)
        val re = DoubleArray(W); val im = DoubleArray(W); val S = DoubleArray(KUTU)
        fun tayf(k: Int) {
            for (j in 0 until W) { re[j] = pad[k * H + j] * hann[j]; im[j] = 0.0 }
            fft.transform(re, im)
            for (b in 0 until KUTU) S[b] = sqrt(re[b] * re[b] + im[b] * im[b])
        }
        // 1. geçiş: bant enerjileri ve akı bantlarının en büyüğü
        val tizOran = DoubleArray(n)
        val bantMax = DoubleArray(akiBant.size)
        for (k in 0 until n) {
            tayf(k)
            var ea = 0.0; var et = 0.0
            for (b in alc) ea += S[b] * S[b]
            for (b in tiz) et += S[b] * S[b]
            tizOran[k] = (10 * log10(et + EPS) - 10 * log10(ea + EPS)).coerceIn(-60.0, 20.0)
            for (i in akiBant.indices) for (b in akiBant[i]) if (S[b] > bantMax[i]) bantMax[i] = S[b]
        }
        // 2. geçiş: spektral akı (yarım dalga doğrultulmuş log genlik farkı)
        val akiHam = Array(akiBant.size) { DoubleArray(n) }
        val onceki = Array(akiBant.size) { DoubleArray(akiBant[it].count()) }
        val simdi = Array(akiBant.size) { DoubleArray(akiBant[it].count()) }
        for (k in 0 until n) {
            tayf(k)
            for (i in akiBant.indices) {
                val bb = akiBant[i]; val o = onceki[i]; val s = simdi[i]
                val bol = bantMax[i] + EPS
                var t = 0.0
                for ((q, b) in bb.withIndex()) {
                    s[q] = ln1p(1000 * S[b] / bol)
                    if (k > 0) t += max(s[q] - o[q], 0.0)
                }
                akiHam[i][k] = t
                onceki[i] = s; simdi[i] = o
            }
        }
        val aki = Array(akiBant.size) { i ->
            val a = akiHam[i]
            val pozitif = a.filter { it > 0 }
            val olcek = if (pozitif.isNotEmpty()) Diziler.ortanca(pozitif.toDoubleArray()) + EPS else 1.0
            DoubleArray(n) { k -> ln1p(if (pozitif.isNotEmpty()) a[k] / olcek else a[k]) }
        }
        // 20 ms RMS zarfı (kare merkezli)
        val w2 = 320
        var db = DoubleArray(n) { k ->
            var t = 0.0
            for (j in 0 until w2) { val v = pad[(k * H + j - w2 / 2 + W / 2).coerceIn(0, pad.size - 1)]; t += v * v }
            20 * log10(sqrt(t / w2) + 1e-7)
        }
        val p95 = Diziler.yuzdelik(db, 95.0)
        db = DoubleArray(n) { max(db[it] - p95, -60.0) }
        val d1 = DoubleArray(n) { if (it >= 1) db[it] - db[it - 1] else 0.0 }
        val d3 = DoubleArray(n) { if (it >= 3) db[it] - db[it - 3] else 0.0 }
        val cuk = Diziler.cukur(db, 2, 12)
        // SwiftF0 izi kare ızgarasına
        val g = DoubleArray(n) { Diziler.interp(it * HOP_SN, swZaman, swGuven, 0.0, 0.0) }
        val m = DoubleArray(n) {
            val j = Diziler.ara(swZaman, it * HOP_SN).coerceIn(0, swZaman.size - 1)
            if (swHz[j] > 0) 69 + 12 * log2(max(swHz[j], 1e-9) / 440.0) else 0.0
        }
        val ses = BooleanArray(n) { g[it] >= 0.5 && m[it] > 0 }
        val g2 = DoubleArray(n) { if (it >= 2) g[it] - g[it - 2] else 0.0 }
        fun sicrama(d: Int) = DoubleArray(n) { k ->
            val a = k - d; val b = k + d
            if (a >= 0 && b < n && ses[a] && ses[b]) min(abs(m[b] - m[a]), 3.0) else 0.0
        }
        val p10 = Diziler.yuzdelik(db, 10.0)
        // vibrato şiddeti: sesli ve |Δm| < 0,5 olan kare farklarının önceki/sonraki 150 ms'deki RMS'i
        val cs2 = DoubleArray(n + 1); val csn = DoubleArray(n + 1)
        for (k in 0 until n) {
            var dm = 0.0; var gec = 0.0
            if (k >= 1) {
                val fark = m[k] - m[k - 1]
                if (ses[k] && ses[k - 1] && abs(fark) < 0.5) { dm = fark; gec = 1.0 }
            }
            cs2[k + 1] = cs2[k] + dm * dm
            csn[k + 1] = csn[k] + gec
        }
        val vw = 15
        fun vib(a0: Int, a1: Int) = sqrt((cs2[a1] - cs2[a0]) / max(csn[a1] - csn[a0], 1.0))
        val ps3 = sicrama(3); val ps1 = sicrama(1); val ps6 = sicrama(6)
        val veri = FloatArray(n * K)
        for (k in 0 until n) {
            val o = k * K
            veri[o] = (db[k] / 10).toFloat()
            veri[o + 1] = (d1[k] / 5).toFloat()
            veri[o + 2] = (d3[k] / 10).toFloat()
            veri[o + 3] = (cuk[k] / 5).toFloat()
            veri[o + 4] = (tizOran[k] / 10).toFloat()
            veri[o + 5] = aki[0][k].toFloat()
            veri[o + 6] = g[k].toFloat()
            veri[o + 7] = g2[k].toFloat()
            veri[o + 8] = ps3[k].toFloat()
            veri[o + 9] = if (ses[k]) 1f else 0f
            veri[o + 10] = ((db[k] - p10) / 10).toFloat()
            veri[o + 11] = aki[1][k].toFloat()
            veri[o + 12] = aki[2][k].toFloat()
            veri[o + 13] = aki[3][k].toFloat()
            veri[o + 14] = aki[4][k].toFloat()
            veri[o + 15] = ps1[k].toFloat()
            veri[o + 16] = ps6[k].toFloat()
            veri[o + 17] = (10 * vib(max(k - vw, 0), k)).toFloat()
            veri[o + 18] = (10 * vib(k, min(k + vw, n))).toFloat()
        }
        return Ozellikler(n, veri)
    }

    /** `x4_ortak.nb_olasilik`: kare başına nota başı olasılığı. */
    fun olasilik(oz: Ozellikler): DoubleArray {
        val a = Agirlik
        val n = oz.nKare
        val B = NotaBasiAgirlik.BAGLAM; val nOz = NotaBasiAgirlik.N_OZ; val G = NotaBasiAgirlik.GIZLI
        val x = DoubleArray(a.giris)
        val h = DoubleArray(G)
        return DoubleArray(n) { i ->
            for (d in -B..B) {
                val satir = (i + d).coerceIn(0, n - 1)
                for (f in 0 until nOz) {
                    val c = (d + B) * nOz + f
                    x[c] = (oz.veri[satir * K + f].toDouble() - a.ort[c]) / a.olcek[c]
                }
            }
            h.fill(0.0)
            for (c in 0 until a.giris) { val v = x[c]; val o = c * G; for (j in 0 until G) h[j] += v * a.w1[o + j] }
            var z = 0.0
            for (j in 0 until G) z += max(h[j] + a.b1[j], 0.0) * a.w2[j]
            z += a.b2
            1.0 / (1.0 + exp(-z.coerceIn(-30.0, 30.0)))
        }
    }

    /** `x4_ortak.nb_tepeler`: ±[yaricap] karedeki en büyüğü olan ve ≥ [esik] kareler. */
    fun tepeler(p: DoubleArray, esik: Double, yaricap: Int = 5): IntArray {
        val mx = Diziler.enBuyukSuzgec(p, yaricap)
        return p.indices.filter { p[it] >= esik && p[it] >= mx[it] }.toIntArray()
    }

    /**
     * `x4_ortak.nb_uygula` ayarı. Varsayılan [MODEL]: model JSON'unun `uygula_ayar`'ı ([NotaBasiAgirlik]).
     * [yaslaSecim]: 0 en büyük tepe, 1 başa en yakın tepe, 2 uzaklık (p − [yaslaCeza] · |Δt| en büyük).
     */
    data class UygulaAyar(
        val bolEsik: Double = NotaBasiAgirlik.BOL_ESIK,
        val bolKenarSn: Double = NotaBasiAgirlik.BOL_KENAR_SN,
        val yaslaEsik: Double = NotaBasiAgirlik.YASLA_ESIK,
        val yaslaOnceSn: Double = NotaBasiAgirlik.YASLA_ONCE_SN,
        val yaslaSonraSn: Double = NotaBasiAgirlik.YASLA_SONRA_SN,
        val yaslaSecim: Int = NotaBasiAgirlik.YASLA_SECIM,
        val yaslaCeza: Double = NotaBasiAgirlik.YASLA_CEZA,
        val minSn: Double = NotaBasiAgirlik.MIN_SN,
        val birlestirEsik: Double = NotaBasiAgirlik.BIRLESTIR_ESIK,
        val birlestirBoslukSn: Double = NotaBasiAgirlik.BIRLESTIR_BOSLUK_SN,
        val kanitSn: Double = NotaBasiAgirlik.KANIT_SN,
        val kisaSn: Double = NotaBasiAgirlik.KISA_SN,
        val kisaEsik: Double = NotaBasiAgirlik.KISA_ESIK,
        val kisaIleriEsik: Double = NotaBasiAgirlik.KISA_ILERI_ESIK,
        val boslukYaslaSn: Double = NotaBasiAgirlik.BOSLUK_YASLA_SN,
        val boslukYaslaKaymaSn: Double = NotaBasiAgirlik.BOSLUK_YASLA_KAYMA_SN,
    ) {
        companion object {
            val MODEL = UygulaAyar()
        }
    }

    /**
     * `x4_ortak.nb_uygula`: her notanın başı [bas − yaslaOnce, bas + yaslaSonra] içindeki ≥ yaslaEsik tepelerden
     * birine ([UygulaAyar.yaslaSecim]) taşınır; tepe yoksa ve önceki (başka perdeli) bölütleyici notası en çok
     * boslukYaslaSn önce bitiyorsa baş onun sonuna alınır (legato perde değişimi). Notanın içinde (kenarlardan
     * ≥ bolKenar) ≥ bolEsik tepe varsa orada bölünür. Sonra [temizle]: desteksiz aynı perdeli sınır birleşir, kısa
     * geçiş parçası komşusuna katılır.
     */
    fun uygula(notalar: List<CikanNota>, p: DoubleArray, A: UygulaAyar = UygulaAyar.MODEL): List<CikanNota> {
        if (notalar.isEmpty() || p.isEmpty()) return notalar.toList()
        val tep = tepeler(p, min(A.bolEsik, A.yaslaEsik))
        val tz = DoubleArray(tep.size) { tep[it] * HOP_SN }
        val tp = DoubleArray(tep.size) { p[tep[it]] }
        val out = ArrayList<CikanNota>()
        var onceki: CikanNota? = null
        for (nota in notalar) {
            val b = nota.basSn; val e = nota.sonSn
            var bas = b
            var sec = -1
            for (i in tz.indices) {
                if (tz[i] >= b - A.yaslaOnceSn && tz[i] <= b + A.yaslaSonraSn && tp[i] >= A.yaslaEsik) {
                    if (sec < 0) { sec = i; continue }
                    when (A.yaslaSecim) {
                        1 -> if (abs(tz[i] - b) < abs(tz[sec] - b)) sec = i
                        2 -> if (tp[i] - A.yaslaCeza * abs(tz[i] - b) > tp[sec] - A.yaslaCeza * abs(tz[sec] - b)) sec = i
                        else -> if (tp[i] > tp[sec]) sec = i
                    }
                }
            }
            val o = onceki
            if (sec < 0 && A.boslukYaslaSn > 0 && o != null && o.midi != nota.midi &&
                b - o.sonSn > 0 && b - o.sonSn <= A.boslukYaslaSn) bas = o.sonSn + A.boslukYaslaKaymaSn
            onceki = nota
            if (sec >= 0) bas = tz[sec]
            val kes = arrayListOf(bas)
            for (i in tz.indices) {
                if (tz[i] >= bas + A.bolKenarSn && tz[i] <= e - A.bolKenarSn && tp[i] >= A.bolEsik &&
                    tz[i] - kes.last() >= A.bolKenarSn) kes += tz[i]
            }
            kes += e
            for (u in 0 until kes.size - 1) if (kes[u + 1] - kes[u] >= A.minSn) out += nota.copy(basSn = kes[u], sonSn = kes[u + 1])
        }
        val sirali = PerdeBolutleyici.sirala(out, A.minSn)
        return if (A.birlestirEsik > 0 || A.kisaSn > 0) temizle(sirali, p, A) else sirali
    }

    /** `x4_ortak._nb_kanit`: t ± w içindeki karelerin (zaman k · HOP_SN) en büyük olasılığı. */
    private fun kanit(p: DoubleArray, t: Double, w: Double): Double {
        var m = 0.0
        var bulundu = false
        for (k in p.indices) {
            val z = k * HOP_SN
            if (z >= t - w - 1e-9 && z <= t + w + 1e-9) { m = if (bulundu) max(m, p[k]) else p[k]; bulundu = true }
        }
        return m
    }

    /** `x4_ortak._nb_temizle` (nb_uygula sürüm 2). */
    private fun temizle(girdi: List<CikanNota>, p: DoubleArray, A: UygulaAyar): List<CikanNota> {
        var out = girdi
        val bos = A.birlestirBoslukSn
        if (A.birlestirEsik > 0 && out.isNotEmpty()) {
            val r = arrayListOf(out[0])
            for (o in out.drop(1)) {
                val q = r.last()
                if (q.midi == o.midi && o.basSn - q.sonSn <= bos && kanit(p, o.basSn, A.kanitSn) < A.birlestirEsik) {
                    r[r.size - 1] = q.copy(sonSn = o.sonSn)
                } else r += o
            }
            out = r
        }
        if (A.kisaSn > 0) {
            val g = out.toMutableList()
            val r = ArrayList<CikanNota>()
            var i = 0
            while (i < g.size) {
                val o = g[i]
                if (o.sonSn - o.basSn < A.kisaSn) {
                    val k = kanit(p, o.basSn, A.kanitSn)
                    if (k < A.kisaEsik && r.isNotEmpty() && o.basSn - r.last().sonSn <= bos) {
                        r[r.size - 1] = r.last().copy(sonSn = o.sonSn)   // geçiş parçası: önceki notaya
                        i++; continue
                    }
                    if (k >= A.kisaEsik && i + 1 < g.size && g[i + 1].midi != o.midi && g[i + 1].basSn - o.sonSn <= bos &&
                        kanit(p, g[i + 1].basSn, A.kanitSn) < A.kisaIleriEsik) {
                        g[i + 1] = g[i + 1].copy(basSn = o.basSn)       // atakta yanlış perdeli kısa parça
                        i++; continue
                    }
                }
                r += o
                i++
            }
            out = r
        }
        return out
    }

    /** Çözülmüş ağırlıklar (ilk kullanımda bir kez). */
    private object Agirlik {
        val giris = NotaBasiAgirlik.GIRIS
        private val G = NotaBasiAgirlik.GIZLI
        private val d: DoubleArray = run {
            val b = base64Coz(NotaBasiAgirlik.PARCALAR, NotaBasiAgirlik.BAYT)
            DoubleArray(b.size / 8) { i ->
                var v = 0L
                for (k in 7 downTo 0) v = (v shl 8) or (b[8 * i + k].toLong() and 0xff)
                Double.fromBits(v)
            }
        }
        val ort = d.copyOfRange(0, giris)
        val olcek = d.copyOfRange(giris, 2 * giris)
        val w1 = d.copyOfRange(2 * giris, 2 * giris + giris * G)
        val b1 = d.copyOfRange(2 * giris + giris * G, 2 * giris + giris * G + G)
        val w2 = d.copyOfRange(2 * giris + giris * G + G, 2 * giris + giris * G + 2 * G)
        val b2 = d[2 * giris + giris * G + 2 * G]

        init { check(d.size == 2 * giris + giris * G + 2 * G + 1) { "nota başı ağırlıkları bozuk: ${d.size} sayı" } }

        private fun base64Coz(parcalar: Array<String>, bayt: Int): ByteArray {
            val tablo = IntArray(128) { -1 }
            val abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
            for (i in abc.indices) tablo[abc[i].code] = i
            val out = ByteArray(bayt)
            var n = 0; var tampon = 0; var bit = 0
            for (p in parcalar) for (ch in p) {
                if (ch == '=') continue
                tampon = (tampon shl 6) or tablo[ch.code]
                bit += 6
                if (bit >= 8) { bit -= 8; out[n++] = (tampon shr bit).toByte(); tampon = tampon and ((1 shl bit) - 1) }
            }
            check(n == bayt) { "nota başı ağırlıkları bozuk: $n / $bayt bayt" }
            return out
        }
    }
}
