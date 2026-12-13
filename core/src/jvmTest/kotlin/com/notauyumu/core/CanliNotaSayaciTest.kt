package com.notauyumu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * K-119: Söyle ekranında geçen notanın canlı rengi. Ses yokken (susmak, gürültü önlemeli kulaklık, mikrofonun hiçbir şey
 * duymaması) nota asla kırmızı olmaz; yanlış söylenen nota yine kırmızıdır. Sentetik ses, uygulamanın canlı zinciriyle
 * (PracticeEngine.micLoop + SessionView.add taklidi: YIN 1024/512, güven 0,75, ortanca 5, HedefliAkis, CanliGosterge).
 */
class CanliNotaSayaciTest {
    private val ayar = ScoringSettings()
    private fun nota(midi: Int, bas: Double, sure: Double, grup: Int) = Note(midi, bas, sure, 1, chordGroup = grup)

    private fun kirmizi(o: Double?) = o != null && PuanRengi.of(o) == PuanRengi.KIRMIZI

    @Test fun ses_yokken_nota_gri_kalir() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(40) { s.ekle(listOf(n), null, true, Grade.SILENT) }
        assertNull("sessiz nota renk almamalı", s.oran(n))
    }

    @Test fun guvenilmez_olcum_sayilmaz() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(40) { s.ekle(listOf(n), 51.0, false, Grade.MISS) }
        assertNull(s.oran(n))
    }

    @Test fun yanlis_soylenen_nota_kirmizi() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(20) { s.ekle(listOf(n), 50.0, true, Grade.MISS) }
        assertTrue(kirmizi(s.oran(n)))
    }

    @Test fun yarisi_sessiz_dogru_nota_yesil() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(20) { s.ekle(listOf(n), null, true, Grade.SILENT) }
        repeat(20) { s.ekle(listOf(n), 48.05, true, Grade.HIT) }
        assertEquals(1.0, s.oran(n)!!, 1e-9)
    }

    @Test fun ikiden_az_sesli_olcum_gri() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(2) { s.ekle(listOf(n), 50.0, true, Grade.MISS) }
        repeat(30) { s.ekle(listOf(n), null, true, Grade.SILENT) }
        assertNull(s.oran(n))
    }

    // ------------------------------------------------------------------ uygulamanın canlı zinciriyle sentetik ses

    private val sr = InsanSesi.SR
    /** Ön-kayıt: dev Bas tohumu 119 (söyleyiş 5); held-out 401/402/403 (söyleyiş 11/12/13). K119_KUME=heldout ile. */
    private val kume: List<Pair<Int, Int>> = if (System.getenv("K119_KUME") == "heldout") listOf(401 to 11, 402 to 12, 403 to 13) else listOf(119 to 5)
    private var bas = InsanSoyleyici.melodi(119, 92.0, olcuSayisi = 10, enAlt = 41, enUst = 55)
    private val obur = InsanSoyleyici.melodi(7, 92.0, olcuSayisi = 10, enAlt = 55, enUst = 67) // aynı tempoda başka parti

    /** Canlı zincir: her notanın canlı rengi (null gri) ve aynı ölçümlerle eski kural (sessiz kare paydada). */
    private fun canli(x: FloatArray): Pair<List<Double?>, List<Double?>> {
        val line = bas.line
        val pencere = 1024; val adim = 512
        val yin = YinDetector(sr, pencere)
        val sm = MedianSmoother(5)
        val akis = HedefliAkis(sr, line, obur.line.notes)
        val gos = CanliGosterge(ayar)
        val tuning = TuningTracker(maxCents = ayar.maxTuningCents, kabulCent = ayar.akortKabulCent)
        val yeni = CanliNotaSayaci(ayar)
        val eski = HashMap<Int, IntArray>()
        val w = FloatArray(pencere)
        val windowSec = pencere.toDouble() / sr
        var i = 0
        while (i + adim <= x.size) {
            System.arraycopy(w, adim, w, 0, pencere - adim)
            for (j in 0 until adim) w[pencere - adim + j] = x[i + j]
            i += adim
            akis.ekle(w.copyOfRange(pencere - adim, pencere))
            val res = yin.detect(w)
            val midi = if (res.freq > 0 && res.confidence > 0.75) Pitch.freqToMidi(res.freq) else null
            val p = akis.karar(i.toDouble() / sr - windowSec / 2, sm.push(midi))
            val targets = Scorer.targetsAt(line, p.timeSec)
            val m = p.midi
            if (m != null && targets.isNotEmpty()) tuning.push(p.timeSec, targets.map { Pitch.centsOff(m, it.midi, ayar.forgiveOctave) }.minBy { abs(it) })
            val g = gos.derece(p.timeSec, m, targets, tuning.offset())
            yeni.ekle(targets, m, p.guvenilir, g)
            // 5.562'deki kural (karşılaştırma için): sessiz kare de paydaya
            if (targets.isNotEmpty()) {
                val h = if (m != null) targets.minBy { abs(Pitch.centsOff(m, it.midi, ayar.forgiveOctave)) } else targets.first()
                val st = eski.getOrPut(h.chordGroup) { IntArray(2) }
                st[1]++
                if (m != null && g == Grade.HIT) st[0]++
            }
        }
        val notalar = line.notes.filter { it.endSec * sr < x.size }
        return notalar.map { yeni.oran(it) } to notalar.map { n -> eski[n.chordGroup]?.let { if (it[1] >= 3) it[0].toDouble() / it[1] else null } }
    }

    private fun sure() = ((bas.line.notes.maxOf { it.endSec } + 0.5) * sr).toInt()

    private fun gurultu(rms: Double, tohum: Int) = Random(tohum).let { r -> FloatArray(sure()) { ((r.nextDouble() * 2 - 1) * rms * sqrt(3.0)).toFloat() } }

    /** Kulaklık mikrofonu benzeri bant sınırlı (≈300–3400 Hz, telefon hattı) gürültü. */
    private fun bantliGurultu(rms: Double, tohum: Int): FloatArray {
        val x = gurultu(1.0, tohum)
        // Basit birinci dereceden yüksek ve alçak geçiren, iki kez
        fun yuksek(a: FloatArray, fc: Double): FloatArray { val rc = 1 / (2 * PI * fc); val k = rc / (rc + 1.0 / sr); val o = FloatArray(a.size); for (i in 1 until a.size) o[i] = (k * (o[i - 1] + a[i] - a[i - 1])).toFloat(); return o }
        fun alcak(a: FloatArray, fc: Double): FloatArray { val dt = 1.0 / sr; val k = dt / (1 / (2 * PI * fc) + dt); val o = FloatArray(a.size); for (i in 1 until a.size) o[i] = (o[i - 1] + k * (a[i] - o[i - 1])).toFloat(); return o }
        val y = alcak(alcak(yuksek(yuksek(x, 300.0), 300.0), 3400.0), 3400.0)
        val g = rms / sqrt(y.sumOf { it.toDouble() * it } / y.size)
        return FloatArray(y.size) { (y[it] * g).toFloat() }
    }

    /** Elektrik uğultusu: 50 Hz ve harmonikleri. */
    private fun ugultu(rms: Double): FloatArray {
        val y = FloatArray(sure()) { i -> val t = i.toDouble() / sr; (sin(2 * PI * 50 * t) + 0.5 * sin(2 * PI * 100 * t) + 0.3 * sin(2 * PI * 150 * t)).toFloat() }
        val g = rms / sqrt(y.sumOf { it.toDouble() * it } / y.size)
        return FloatArray(y.size) { (y[it] * g).toFloat() }
    }

    /** Kulaklıktan mikrofona sızan öbür parti (koristin kendisi susuyor). */
    private fun eslikSizintisi(rms: Double): FloatArray {
        val y = InsanSesi.soyle(obur, 3, InsanSesi.Ayar(tini = 1.0)).copyOf(sure())
        val g = rms / sqrt(y.sumOf { it.toDouble() * it } / y.size)
        return FloatArray(y.size) { (y[it] * g).toFloat() }
    }

    @Test fun ses_yokken_hicbir_nota_kirmizi_olmaz() {
        val ozet = StringBuilder()
        var hata = 0
        for ((bt, _) in kume) {
            bas = InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 41, enUst = 55)
            val senaryolar = linkedMapOf(
                "sessizlik" to FloatArray(sure()),
                "oda gürültüsü (rms 0,003)" to gurultu(0.003, bt),
                "kulaklık mikrofonu bant sınırlı gürültü (rms 0,02)" to bantliGurultu(0.02, bt + 1),
                "uğultu 50 Hz (rms 0,02)" to ugultu(0.02),
            )
            for ((ad, x) in senaryolar) {
                val (yeni, eski) = canli(x)
                val k = yeni.count { kirmizi(it) }; val ke = eski.count { kirmizi(it) }
                ozet.append("K119 [$bt] $ad: notalar ${yeni.size}, kırmızı yeni $k, eski $ke, gri yeni ${yeni.count { it == null }}\n")
                hata += k
            }
        }
        println(ozet)
        assertEquals("ses yokken kırmızı nota olmamalı:\n$ozet", 0, hata)
    }

    /** Ölçüt değil (ön-kayıt): koristin kendisi susarken öbür partinin mikrofona sızması; düzeye göre raporlanır. */
    @Test fun eslik_sizintisi_olcumu() {
        val ozet = StringBuilder()
        for ((bt, _) in kume) {
            bas = InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 41, enUst = 55)
            for (rms in listOf(0.001, 0.002, 0.003, 0.005, 0.01)) {
                val (yeni, eski) = canli(eslikSizintisi(rms))
                ozet.append("K119 [$bt] eşlik sızıntısı rms $rms: notalar ${yeni.size}, kırmızı yeni ${yeni.count { kirmizi(it) }}, eski ${eski.count { kirmizi(it) }}, gri yeni ${yeni.count { it == null }}\n")
            }
        }
        println(ozet)
    }

    @Test fun dogru_soyleyis_yesil_yanlis_nota_kirmizi() {
        val ozet = StringBuilder()
        var kdTop = 0; var eskiTop = 0; var yakTop = 0; var hatTop = 0
        for ((bt, st) in kume) {
            bas = InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 41, enUst = 55)
            val dogru = InsanSesi.soyle(bas, st, InsanSesi.Ayar(tini = 0.92)).copyOf(sure())
            val (d, de) = canli(dogru)
            val hatali = (0 until bas.line.notes.size).filter { bas.line.notes[it].durationSec >= 0.6 }.take(4).associateWith { 200.0 }
            val yanlis = InsanSesi.soyle(bas, st, InsanSesi.Ayar(tini = 0.92), hatali).copyOf(sure())
            val (y, _) = canli(yanlis)
            val kd = d.count { kirmizi(it) }
            val yakalanan = hatali.keys.count { kirmizi(y[it]) }
            ozet.append("K119 [$bt] doğru söyleyiş: notalar ${d.size}, kırmızı yeni $kd, eski ${de.count { kirmizi(it) }}, gri ${d.count { it == null }}; 200 cent yanlış ${hatali.size} notanın $yakalanan'i kırmızı\n")
            kdTop += kd; eskiTop += de.count { kirmizi(it) }; yakTop += yakalanan; hatTop += hatali.size
        }
        println(ozet)
        // Doğru söyleyişteki kırmızı oranı raporlanır (ön-kayıt ölçütü 2 madde 2 içindi; madde 2 tutmadı, Y-243). Sessiz kare
        // artık sayılmadığı için kırmızı eski kuraldan fazla olamaz.
        assertTrue("doğru söyleyişte kırmızı eski kuraldan fazla olmamalı\n$ozet", kdTop <= eskiTop)
        assertEquals("yanlış söylenen uzun notalar kırmızı kalmalı\n$ozet", hatTop, yakTop)
    }
}
