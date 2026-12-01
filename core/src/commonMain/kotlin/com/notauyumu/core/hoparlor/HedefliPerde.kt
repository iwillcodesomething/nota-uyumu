package com.notauyumu.core.hoparlor

import com.notauyumu.core.Pitch
import com.notauyumu.core.dsp.Fft
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow

/**
 * Hedefi bilen perde tahmini (docs/GOREV-2-EK.md §2.5). Kör YIN yerine: o an söylenmesi gereken nota bilinir,
 * koristin sesi yalnız hedefin harmonik bantlarında (±[aramaCent]) aranır. Hoparlörden o anda çalan perdelerin
 * harmonikleriyle (bozulma payıyla 8. harmoniğe kadar) çakışan bantlar kullanılmaz. Bir bantta kanıt sayılmak için
 * mikrofondaki güç, o bantta beklenen yankı + gürültünün [kanitDb] üstünde olmalı. Yeterli serbest bant yoksa
 * an "değerlendirilemedi" sayılır: tahmin yapılmaz.
 *
 * Tek iş parçacığı; bir oturum için bir örnek. Ortak çekirdek: Android ve web (AudioWorklet) aynı kodu kullanır.
 */
internal var AYRINTI = false

class HedefliPerde(
    val sr: Int,
    private val kal: Kalibrasyon.Sonuc?,
    val pencere: Int = 2048,
    private val kanitDb: Double = 10.0,
    private val aramaCent: Double = 130.0,
    private val cakismaCent: Double = 45.0,
    private val enAzSerbest: Int = 2,
    private val enAzKanit: Int = 2,
    /** Çalan seslerin kaç harmoniği "dolu" sayılır (sentez tınısı + hoparlör bozulması). */
    private val calanHarmonik: Int = 8,
    /** Spektral tabana (gürültü) göre kanıt eşiği (dB). */
    /** 15 → 10 dB (gerçek korist sesiyle ölçüm, K-022). */
    private val tabanKanitDb: Double = HedefliPerdeSebep.tabanDb ?: 10.0,
    /** Hedefin alt harmoniklerinden (k ≤ 6, serbest olanlar) en az bu oranı kanıtlı olmalı; yoksa ses hedefte değil. */
    /** 0,75 → 0,5 (gerçek bas sesinin alt harmonikleri zayıf, K-022). */
    private val butunluk: Double = HedefliPerdeSebep.butunluk ?: 0.5,
) {
    private val fft = Fft(pencere)
    private val w = DoubleArray(pencere) { 0.5 - 0.5 * cos(2 * PI * it / pencere) }
    private val wEnerji = w.sumOf { it * it }
    private val nb = pencere / 2 + 1
    private val refTut = DoubleArray(nb) // yankı kuyruğu için sönümlü tepe tutucu
    private val re = DoubleArray(pencere); private val im = DoubleArray(pencere)
    private val pMik = DoubleArray(nb); private val pRef = DoubleArray(nb)
    private val gurultu: Double = kal?.let { 10.0.pow(it.gurultuDb / 10) * wEnerji } ?: (1e-9 * wEnerji)

    /**
     * Son karede koristin sesinin beklenen yankıya oranı (dB); yalnız hedef nota varken ve yankı yolu biliniyorken
     * (hoparlör, kalibrasyon yapılmış), yoksa null. Oturum düzeyindeki puan kapısı için (HoparlorDegerlendirici).
     */
    var sonOranDb: Double? = null
        private set

    /** Bir karede ne bulunduğu: [midi] null = ses yok; [guvenilir] false = değerlendirilemedi. */
    data class Kare(val midi: Double?, val guvenilir: Boolean, val serbest: Int, val kanit: Int, val ayrinti: String = "")

    /** Tanı için (testler): hangi denetimin hangi kararı verdiği sayılır; ürün kodu kullanmaz. */
    private fun sebep(ad: String) { HedefliPerdeSebep.sayac?.let { it[ad] = (it[ad] ?: 0) + 1 } }

    private fun spektrum(x: FloatArray, out: DoubleArray) {
        for (i in 0 until pencere) { re[i] = x[i] * w[i]; im[i] = 0.0 }
        fft.transform(re, im)
        for (i in 0 until nb) out[i] = re[i] * re[i] + im[i] * im[i]
    }

    /**
     * [mik]: mikrofon penceresi; [ref]: hoparlöre giden sinyalin aynı ana denk gelen penceresi (gecikme
     * kalibrasyondan; kulaklıkta null). [hedefler]: o an söylenmesi gereken notalar (midi). [calanlar]: o an
     * hoparlörden duyulan (yankı kuyruğu dâhil) perdeler. [adimSn]: ardışık çağrılar arası süre (kuyruk sönümü).
     */
    fun kare(mik: FloatArray, ref: FloatArray?, hedefler: IntArray, calanlar: IntArray, adimSn: Double): Kare {
        spektrum(mik, pMik)
        if (ref != null && kal != null) {
            spektrum(ref, pRef)
            val son = exp(-6.91 * adimSn / max(kal.rt60, 0.1))
            for (i in 0 until nb) refTut[i] = max(pRef[i], refTut[i] * son)
        }
        sonOranDb = null
        if (hedefler.isEmpty()) return Kare(null, true, 0, 0)
        if (ref != null && kal != null) {
            // Koristin sesi / beklenen yankı (80 Hz – 5 kHz toplam güç). Mikrofondaki güç yankıyı da içerir.
            var m = 0.0; var y = 0.0
            val b0 = maxOf(1, (80.0 * pencere / sr).toInt()); val b1 = minOf(nb - 1, (minOf(5000.0, sr * 0.45) * pencere / sr).toInt())
            for (b in b0..b1) {
                m += pMik[b]
                y += kal.bantKazanci[minOf(Kalibrasyon.BANT - 1, b * Kalibrasyon.BANT / nb)] * refTut[b]
            }
            if (y > 0) sonOranDb = 10 * kotlin.math.log10(max(m / y, 1e-6))
        }
        val hedef = hedefler.max()
        // Adaylar: hedef ve oktavları (§2.5). Puanlama oktavı affeder (Scoring.forgiveOctave); başka oktavda söyleyen
        // korist hedefin bütün bantlarını doldurmaz (bir oktav tiz) ya da en güçlü kısmisi hedefin katı değildir
        // (bir oktav pes). Önce hedef denenir; ses orada bulunamazsa oktavlar.
        val asil = dene(hedef, hedef, calanlar)
        if (asil.midi != null) return asil
        var oktavKapali = false
        for (aday in intArrayOf(hedef - 12, hedef + 12)) {
            val f = Pitch.midiToFreq(aday.toDouble())
            if (f < 70.0 || 2 * f > minOf(5000.0, sr * 0.45)) continue
            val o = dene(aday, hedef, calanlar)
            if (o.midi != null) return o
            if (!o.guvenilir) oktavKapali = true
        }
        // Ses hedefte değil ama oktav adayı hoparlörde çalan bir partiyle kapalı: korist o oktavda söylüyor olabilir;
        // "ses yok" demek haksız ceza olur, an değerlendirilemedi sayılır.
        if (asil.guvenilir && oktavKapali) return asil.copy(guvenilir = false)
        return asil
    }

    /** [hedef] perdesi hipotezini sınar; [nota]: söylenmesi gereken nota (unison/oktav dolu bantları için). */
    private fun dene(hedef: Int, nota: Int, calanlar: IntArray): Kare {
        val f0 = Pitch.midiToFreq(hedef.toDouble())
        val calanF = DoubleArray(calanlar.size) { Pitch.midiToFreq(calanlar[it].toDouble()) }
        var serbest = 0; var altSerbest = 0; var altKanit = 0; var enAltSerbest = 0; var enAltKanit = 0
        val centler = ArrayList<Pair<Double, Double>>() // (cent, ağırlık)
        var k = 1
        while (k * f0 < minOf(5000.0, sr * 0.45) && k <= 12) {
            val merkez = k * f0
            val alt = merkez * 2.0.pow(-aramaCent / 1200); val ust = merkez * 2.0.pow(aramaCent / 1200)
            // Çalan bir perdenin harmoniği bu bandın (çakışma payıyla) içinde mi?
            val pay = 2.0.pow(cakismaCent / 1200)
            // Hedefle unison/oktav ilişkisindeki çalan perde: bütün harmonik katları hedefinkilerle çakışır (yankı ve
            // hoparlör bozulması tam bu frekanslara düşer); bu perdelerin tüm katları dolu sayılır. Görev tanımı:
            // unison ve oktav anları güvenle değerlendirilemiyorsa "değerlendirilemedi" sayılır.
            val dolu = calanF.indices.any { ci ->
                val fc = calanF[ci]
                val mMax = if ((calanlar[ci] - nota).mod(12) == 0) 16 else calanHarmonik
                (1..mMax).any { m -> val h = m * fc; h >= alt / pay && h <= ust * pay }
            }
            if (!dolu) {
                serbest++
                val b0 = maxOf(1, (alt * pencere / sr).toInt()); val b1 = minOf(nb - 2, (ust * pencere / sr).toInt() + 1)
                var tepe = -1; var tv = 0.0
                for (b in b0..b1) if (pMik[b] > tv) { tv = pMik[b]; tepe = b }
                if (tepe > 0) {
                    // Gürültü: karenin kendi tabanı (çevredeki binlerin medyanı) ve kalibrasyondaki taban; perdeli bir
                    // kısmi bu tabanın belirgin üstündedir, nefes ve ünsüz gürültüsünün tepeleri değildir.
                    val taban = max(gurultu, yerelTaban(tepe))
                    val esik = max(beklenenYanki(tepe) * 10.0.pow(kanitDb / 10), taban * 10.0.pow(tabanKanitDb / 10))
                    if (k <= 6) altSerbest++
                    if (k <= 3) enAltSerbest++
                    if (tv >= esik && pMik[tepe] >= pMik[tepe - 1] && pMik[tepe] >= pMik[tepe + 1] && !sizinti(tepe, tv)) {
                        // Parabolik tepe (log güç)
                        val a = ln(pMik[tepe - 1] + 1e-30); val b = ln(pMik[tepe] + 1e-30); val c = ln(pMik[tepe + 1] + 1e-30)
                        val d = (a - 2 * b + c).let { if (abs(it) < 1e-12) 0.0 else 0.5 * (a - c) / it }.coerceIn(-0.5, 0.5)
                        val fr = (tepe + d) * sr / pencere
                        val cent = 1200 * log2(fr / merkez)
                        if (abs(cent) <= aramaCent) { centler += cent to k.toDouble(); if (k <= 6) altKanit++; if (k <= 3) enAltKanit++ }
                    }
                }
            }
            k++
        }
        if (serbest < enAzSerbest) { sebep("değerlendirilemedi: serbest bant az"); return Kare(null, false, serbest, centler.size) }
        if (centler.size < enAzKanit) { sebep("yok: kanıt az"); return Kare(null, true, serbest, centler.size) }
        // Harmonik bütünlüğü: ses gerçekten hedefin çevresindeyse alt harmoniklerin çoğu kanıtlıdır. Başka bir
        // perdedeki sesin (yanlış nota) üst harmonikleri hedefin birkaç harmoniğine rastlayabilir; o durumda ses
        // "hedefte değil" sayılır (doğru sayılmaz).
        if (altSerbest >= 2 && altKanit < butunluk * altSerbest) { sebep("yok: alt harmonik bütünlüğü"); return Kare(null, true, serbest, centler.size) }
        if (enAltSerbest >= 1 && enAltKanit == 0) { sebep("yok: ilk 3 harmonikte kanıt yok"); return Kare(null, true, serbest, centler.size) }
        // Ağırlıklı medyan (yüksek harmonik daha hassas); harmonikler birbirini tutmuyorsa ses yok sayılır
        val s = centler.sortedBy { it.first }
        val top = s.sumOf { it.second }
        var acc = 0.0; var med = s.last().first
        for ((c, wk) in s) { acc += wk; if (acc >= top / 2) { med = c; break } }
        val uyan = s.filter { abs(it.first - med) <= 35 }
        if (uyan.size < enAzKanit) { sebep("yok: uyan kanıt az"); return Kare(null, true, serbest, centler.size) }
        // Harmonik tutarlılığı: gerçek bir seste bütün harmonikler aynı sapmayı gösterir (vibrato hepsini birlikte
        // kaydırır). Kanıtların çoğu medyandan uzaksa bunlar başka bir perdenin rastlantısal kesişmeleridir.
        if (uyan.size < 0.6 * centler.size) { sebep("yok: harmonik tutarlılığı"); return Kare(null, true, serbest, centler.size) }
        val ort = uyan.sumOf { it.first * it.second } / uyan.sumOf { it.second }
        // Rakip hipotez: yankı ve gürültüyle açıklanamayan en güçlü tepeler (koristin sesi) hedefin harmonik dizisinde
        // olmalı. Ses başka bir perdedeyse (yanlış nota), en güçlü kısmilerinin çoğu hedefin katlarına düşmez; bazı
        // üst harmonikleri rastlasa bile ses hedefte sayılmaz.
        if (!enGucluTepelerAciklaniyor(Pitch.midiToFreq(hedef + ort / 100.0))) { sebep("yok: en güçlü tepeler açıklanmıyor"); return Kare(null, true, serbest, centler.size) }
        sebep("bulundu")
        return Kare(hedef + ort / 100.0, true, serbest, uyan.size, if (AYRINTI) centler.joinToString { "k${it.second.toInt()}:${it.first.toInt()}" } + " alt=$altKanit/$altSerbest" else "")
    }

    /**
     * Pencere sızıntısı: Hann penceresinin yan lobları ana lobdan en az 31 dB aşağıdadır. Yakında (±6 bin) bu
     * tepeden 25 dB'den güçlü bir tepe varsa, bu "tepe" o güçlü sesin yan lobudur; kanıt sayılmaz.
     */
    private val tepeBin = IntArray(64); private val tepeGuc = DoubleArray(64)

    private fun enGucluTepelerAciklaniyor(f0: Double): Boolean {
        // Belirgin tepeler (80 Hz – 5 kHz): yerel en büyük, sızıntı değil, beklenen yankının ve tabanın üstünde
        var n = 0
        val b0 = maxOf(2, (80.0 * pencere / sr).toInt()); val b1 = minOf(nb - 2, (minOf(5000.0, sr * 0.45) * pencere / sr).toInt())
        for (b in b0..b1) {
            val v = pMik[b]
            if (v < pMik[b - 1] || v < pMik[b + 1]) continue
            val esik = max(beklenenYanki(b) * 10.0.pow(kanitDb / 10), max(gurultu, yerelTaban(b)) * 10.0.pow(tabanKanitDb / 10))
            if (v < esik || sizinti(b, v)) continue
            // En güçlü 64'ü tut
            if (n < 64) { tepeBin[n] = b; tepeGuc[n] = v; n++ }
            else { var mi = 0; for (i in 1 until 64) if (tepeGuc[i] < tepeGuc[mi]) mi = i; if (v > tepeGuc[mi]) { tepeBin[mi] = b; tepeGuc[mi] = v } }
        }
        if (n == 0) return true
        // En güçlü 3 tepe
        val sira = (0 until n).sortedByDescending { tepeGuc[it] }.take(3)
        var aciklanan = 0
        for ((r, i) in sira.withIndex()) {
            val fr = tepeBin[i].toDouble() * sr / pencere
            val k = kotlin.math.round(fr / f0).coerceAtLeast(1.0)
            val ok = abs(1200 * log2(fr / (k * f0))) <= 60 + 1200 * log2(1 + 0.5 * sr / pencere / fr)
            if (ok) aciklanan++ else if (r == 0) return false // en güçlü tepe hedefin katı değilse ses hedefte değil
        }
        return aciklanan >= minOf(2, sira.size)
    }

    private val tabanBuf = DoubleArray(33)
    private fun yerelTaban(bin: Int): Double {
        val a = maxOf(1, bin - 16); val b = minOf(nb - 1, bin + 16)
        val n = b - a + 1
        for (i in 0 until n) tabanBuf[i] = pMik[a + i]
        tabanBuf.sort(0, n)
        return tabanBuf[n / 2]
    }

    private fun sizinti(bin: Int, deger: Double): Boolean {
        val sinir = deger * 10.0.pow(2.5)
        for (j in maxOf(1, bin - 6)..minOf(nb - 1, bin + 6)) if (abs(j - bin) >= 2 && pMik[j] > sinir) return true
        return false
    }

    private fun beklenenYanki(bin: Int): Double {
        val k = kal ?: return 0.0
        val bant = minOf(Kalibrasyon.BANT - 1, bin * Kalibrasyon.BANT / nb)
        // Komşu bantların en büyüğü (sızıntı ve sönüm payı)
        val g = maxOf(k.bantKazanci[bant], k.bantKazanci[maxOf(0, bant - 1)], k.bantKazanci[minOf(Kalibrasyon.BANT - 1, bant + 1)])
        var r = refTut[bin]
        if (bin > 0) r = max(r, refTut[bin - 1]); if (bin + 1 < nb) r = max(r, refTut[bin + 1])
        return g * r
    }
}

/** Tanı sayacı (yalnız testlerde açılır): HedefliPerde'nin "ses yok / değerlendirilemedi / bulundu" kararlarının nedenleri. */
object HedefliPerdeSebep {
    var sayac: MutableMap<String, Int>? = null
    /** Yalnız ölçüm deneyleri için (null: ürün değeri). */
    var tabanDb: Double? = null
    var butunluk: Double? = null
    var kanitDb: Double? = null
}
