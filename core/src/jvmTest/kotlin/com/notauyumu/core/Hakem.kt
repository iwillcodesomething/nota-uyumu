package com.notauyumu.core

import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.paket.Json
import java.io.File
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Görev 3 EK §1.3: kayıtla notanın uyuşmadığı her nota için üç yönlü karar (PDF'teki doğru nota, OMR çıktısı,
 * kayıtta duyulan). Perde izleyiciden (YIN) bağımsızdır: kayıtta bir perdenin "duyulması", o perdenin temel frekansı
 * ve harmoniklerindeki enerjinin (harmonik toplam) notanın ortasındaki değeridir. Böylece "kaydı söyleyen farklı
 * söyledi" ile "ölçer yanıldı" (ör. arka planda öbür partiler) ayrılır.
 *
 * Sınıflar: UYUYOR (doğrulanmış nota), OMR_HATASI, HIZALAMA_HATASI, KAYIT_SAPMASI, DUZENLEME_FARKI, BELIRSIZ.
 * Puanlama ölçütleri yalnız UYUYOR notalarda hesaplanır (EK §1.3 kuralı).
 */
class Hakem(private val ses: FloatArray, private val sr: Int) {
    enum class Sinif { UYUYOR, OMR_HATASI, HIZALAMA_HATASI, KAYIT_SAPMASI, DUZENLEME_FARKI, BELIRSIZ }

    data class Karar(val nota: Note, val olcu: String, val sira: Int, val yazili: Int, val pdf: Int?, val duyulan: Int?, val sinif: Sinif, val oran: Double)

    private val n = 4096
    private val adim = 256
    private val kare = maxOf(0, (ses.size - n) / adim)
    private val binSay = 4200 * n / sr
    private val spek: Array<FloatArray> = run {
        val fft = Fft(n); val re = DoubleArray(n); val im = DoubleArray(n)
        val w = DoubleArray(n) { 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / n) }
        Array(kare) { f ->
            for (i in 0 until n) { re[i] = ses[f * adim + i] * w[i]; im[i] = 0.0 }
            fft.transform(re, im)
            FloatArray(binSay) { k -> sqrt(re[k] * re[k] + im[k] * im[k]).toFloat() }
        }
    }

    /** [t0, t1) aralığında perdenin harmonik toplamı (ilk 5 harmonik, 0,8^h ağırlıklı; ±30 cent içinde tepe). */
    fun belirginlik(midi: Int, t0: Double, t1: Double): Double {
        val f0 = Pitch.midiToFreq(midi.toDouble())
        val a = ((t0 * sr - n / 2) / adim).toInt().coerceIn(0, kare); val b = ((t1 * sr - n / 2) / adim).toInt().coerceIn(a, kare)
        if (b <= a) return 0.0
        var top = 0.0
        for (f in a until b) {
            var s = 0.0
            for (h in 1..5) {
                val lo = (h * f0 * 2.0.pow(-0.3 / 12) * n / sr).toInt(); val hi = (h * f0 * 2.0.pow(0.3 / 12) * n / sr).toInt() + 1
                if (hi >= binSay) break
                var m = 0f; for (k in lo..hi) if (spek[f][k] > m) m = spek[f][k]
                s += m * 0.8.pow(h - 1)
            }
            top += s
        }
        return top / (b - a)
    }

    /**
     * Görev 7 A1 (hakem güncellemesi, ikinci bağımsız kanıt): [t0, t1) aralığında yazılı perdenin ilk 6 harmoniğinin
     * spektrumdaki tepe konumlarının (±150 c arama, parabolik tepe) yazılı perdeye göre cent sapması; harmonikler ve
     * kareler üstünden ortanca. Tepe bulunamazsa null.
     */
    fun harmonikSapma(midi: Int, t0: Double, t1: Double): Double? {
        val f0 = Pitch.midiToFreq(midi.toDouble())
        val a = ((t0 * sr - n / 2) / adim).toInt().coerceIn(0, kare); val b = ((t1 * sr - n / 2) / adim).toInt().coerceIn(a, kare)
        val c = ArrayList<Double>()
        for (f in a until b) for (h in 1..6) {
            val lo = (h * f0 * 2.0.pow(-1.5 / 12) * n / sr).toInt(); val hi = (h * f0 * 2.0.pow(1.5 / 12) * n / sr).toInt() + 1
            if (hi + 1 >= binSay || lo < 1) break
            var k = lo; for (j in lo..hi) if (spek[f][j] > spek[f][k]) k = j
            if (k == lo || k == hi) continue
            val y0 = spek[f][k - 1].toDouble(); val y1 = spek[f][k].toDouble(); val y2 = spek[f][k + 1].toDouble()
            val d = (y0 - y2) / (2 * (y0 - 2 * y1 + y2)).let { if (it == 0.0) 1e-9 else it }
            val fr = (k + d.coerceIn(-0.5, 0.5)) * sr / n
            c += 1200 * kotlin.math.ln(fr / (h * f0)) / kotlin.math.ln(2.0)
        }
        return c.sorted().getOrNull(c.size / 2)
    }

    /**
     * Bir partinin notalarını sınıflar. [pdf]: (ölçü etiketi → o ölçüdeki doğru perdeler, sırayla) ya da null
     * (doğru nota yoksa OMR doğru kabul edilir ve bu raporlanır).
     */
    fun siniflandir(line: VoiceLine, measures: List<Measure>, pdf: Map<String, List<Int>>?): List<Karar> {
        val notalar = line.notes.distinctBy { it.chordGroup }.sortedBy { it.startSec }
        val olcuSira = HashMap<Int, Int>()
        val ham = notalar.map { nt ->
            val sira = olcuSira.getOrDefault(nt.measureIndex, 0); olcuSira[nt.measureIndex] = sira + 1
            val olcu = measures.getOrNull(nt.measureIndex - 1)?.label ?: "?"
            val p = pdf?.get(olcu)?.getOrNull(sira)
            // Notanın orta bölümü (atak ve bırakış dışarıda)
            val pay = minOf(0.08, nt.durationSec * 0.2)
            val t0 = nt.startSec + pay; val t1 = nt.endSec - pay
            val yazili = belirginlik(nt.midi, t0, t1)
            // Aday perdeler: ±7 yarım ses (yazılı ve oktavları hariç)
            var enIyi = nt.midi; var enIyiB = yazili
            for (d in -7..7) {
                if (d == 0) continue
                val b = belirginlik(nt.midi + d, t0, t1)
                if (b > enIyiB) { enIyi = nt.midi + d; enIyiB = b }
            }
            Triple(nt, Triple(olcu, sira, p), Triple(yazili, enIyi, enIyiB))
        }
        // Ses yok sayılacak düzey: notaların en güçlü adayının medyanının %15'i (kayıt düzeyinden bağımsız)
        val esik = ham.map { it.third.third }.sorted().let { it[it.size / 2] } * 0.15
        val out = ArrayList<Karar>()
        for ((i, h) in ham.withIndex()) {
            val (nt, k) = h; val (olcu, sira, p) = k; val (yazili, duyulan, duyulanB) = h.third
            val oran = if (duyulanB > 0) yazili / duyulanB else 0.0
            val sinif = when {
                p != null && p != nt.midi -> Sinif.OMR_HATASI
                oran >= 0.7 && yazili >= esik -> Sinif.UYUYOR
                duyulanB < esik -> Sinif.BELIRSIZ // ses yok ya da çok zayıf: karar verilemez
                else -> {
                    // Komşu notanın perdesi şimdi duyuluyorsa ya da yazılı perde ±0,3 sn kaydırınca duyuluyorsa: hizalama
                    val komsu = listOfNotNull(ham.getOrNull(i - 1)?.first, ham.getOrNull(i + 1)?.first).any { it.midi == duyulan }
                    val kaymis = listOf(-0.3, 0.3).any { s -> belirginlik(nt.midi, nt.startSec + s, nt.endSec + s) >= 0.7 * duyulanB }
                    if (komsu || kaymis) Sinif.HIZALAMA_HATASI else Sinif.KAYIT_SAPMASI
                }
            }
            out += Karar(nt, olcu, sira, nt.midi, p, if (sinif == Sinif.UYUYOR) nt.midi else duyulan, sinif, oran)
        }
        // Aynı ölçüde notaların yarısından fazlası (en az 3) sapıyorsa: ölçü düzeyinde başka bir düzenleme
        out.groupBy { it.nota.measureIndex }.forEach { (_, ks) ->
            if (ks.count { it.sinif == Sinif.KAYIT_SAPMASI } >= maxOf(3, ks.size / 2 + 1))
                ks.forEach { kk -> if (kk.sinif == Sinif.KAYIT_SAPMASI) out[out.indexOf(kk)] = kk.copy(sinif = Sinif.DUZENLEME_FARKI) }
        }
        return out
    }

    companion object {
        /** testdata-ozel/dogru/<eser>.txt biçimi: "olcu: a-b", "S: E4/4 B4/8 | …". Parti adının ilk harfiyle eşlenir. */
        fun pdfOku(f: File): Map<String, Map<String, List<Int>>> {
            if (!f.exists()) return emptyMap()
            var bas = 1
            val out = HashMap<String, Map<String, List<Int>>>()
            for (satir in f.readLines()) {
                val s = satir.trim()
                if (s.startsWith("#") || s.isEmpty()) continue
                if (s.startsWith("olcu:")) { bas = s.substringAfter(':').trim().substringBefore('-').trim().toIntOrNull() ?: 1; continue }
                val ad0 = s.substringBefore(':', "")
                if (ad0.isEmpty() || ad0.contains(' ') || ad0 in setOf("zaman", "tempo")) continue
                // "S@86: …" partinin 86. ölçüden başlayan devamı (önceden "S@86" ayrı bir parti sanılıyordu, devam okunmuyordu)
                val ad = ad0.substringBefore('@')
                val b = ad0.substringAfter('@', "").toIntOrNull() ?: bas
                val olculer = s.substringAfter(':').split('|')
                out[ad.uppercase()] = (out[ad.uppercase()] ?: emptyMap()) + olculer.mapIndexed { i, o ->
                    "${b + i}" to o.trim().split(Regex("\\s+")).filter { it.isNotEmpty() && !it.startsWith("r/") }.mapNotNull { perde(it.substringBefore('/')) }
                }.toMap()
            }
            return out
        }

        /** Parti adından doğru nota dosyasındaki kısaltma: Soprano → S, Mezzo → MS, Alto → A, Tenor → T, Bas → B. */
        fun kisaltma(ad: String): String = when {
            ad.startsWith("Mezzo", true) -> "MS"
            ad.startsWith("Bas", true) -> "B"
            else -> ad.take(1).uppercase()
        }

        fun perde(s: String): Int? {
            val m = Regex("^([A-G])([#b]?)(-?\\d)$").find(s) ?: return null
            val pc = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11).getValue(m.groupValues[1][0]) +
                when (m.groupValues[2]) { "#" -> 1; "b" -> -1; else -> 0 }
            return (m.groupValues[3].toInt() + 1) * 12 + pc
        }

        /** Sonucu testdata-ozel/hakem/<kayit>.json'a yazar (yalnız sayılar, etiketler). */
        fun yaz(ozel: File, kayit: String, parti: String, pdfVar: Boolean, k: List<Karar>) {
            val d = File(ozel, "hakem").apply { mkdirs() }
            val say = Sinif.values().associate { s -> s.name to k.count { it.sinif == s } }
            File(d, "$kayit.json").writeText(Json.write(linkedMapOf("kayit" to kayit, "parti" to parti, "pdfDogruNota" to pdfVar, "sayilar" to say,
                "notalar" to k.map { linkedMapOf("olcu" to it.olcu, "sira" to it.sira, "t" to it.nota.startSec, "yazili" to Pitch.name(it.yazili),
                    "pdf" to it.pdf?.let { p -> Pitch.name(p) }, "duyulan" to it.duyulan?.let { p -> Pitch.name(p) }, "sinif" to it.sinif.name, "oran" to it.oran) })))
        }
    }
}
