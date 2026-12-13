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

    private fun kare(i: Int) = i * 512.0 / 22050.0

    @Test fun ses_yokken_nota_gri_kalir() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(40) { s.ekle(kare(it), listOf(n), null, true, 0.0) }
        assertNull("sessiz nota renk almamalı", s.oran(n))
    }

    @Test fun guvenilmez_olcum_sayilmaz() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(40) { s.ekle(kare(it), listOf(n), 51.0, false, 0.0) }
        assertNull(s.oran(n))
    }

    @Test fun yanlis_soylenen_nota_kirmizi() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(40) { s.ekle(kare(it), listOf(n), 50.0, true, 0.0) }
        assertTrue(kirmizi(s.oran(n)))
    }

    @Test fun yarisi_sessiz_dogru_nota_yesil() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(20) { s.ekle(kare(it), listOf(n), null, true, 0.0) }
        repeat(20) { s.ekle(kare(20 + it), listOf(n), 48.05, true, 0.0) }
        assertEquals(1.0, s.oran(n)!!, 1e-9)
    }

    @Test fun ikiden_az_sesli_olcum_gri() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(2) { s.ekle(kare(it), listOf(n), 50.0, true, 0.0) }
        repeat(30) { s.ekle(kare(2 + it), listOf(n), null, true, 0.0) }
        assertNull(s.oran(n))
    }

    /** K-120: 55 c vibratolu, merkezi doğru nota yeşil (kare oranı kuralında karelerin çoğu ±25 c dışındaydı). */
    @Test fun vibratolu_dogru_nota_yesil() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(43) { s.ekle(kare(it), listOf(n), 48.0 + 0.55 * sin(2 * PI * 5.5 * kare(it)), true, 0.0) }
        assertEquals(PuanRengi.YESIL, PuanRengi.of(s.oran(n)!!))
    }

    /** K-120: canlı ölçerin bir oktav tiz ölçtüğü doğru nota kırmızı olmaz (oktav kararı sonuç ekranında). */
    @Test fun oktav_tiz_olculen_dogru_nota_kirmizi_olmaz() {
        val n = nota(41, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(43) { s.ekle(kare(it), listOf(n), 53.02, true, 0.0) }
        assertEquals(PuanRengi.YESIL, PuanRengi.of(s.oran(n)!!))
    }

    /** K-120: notanın ilk 100 ms'si (önceki notadan geçiş, ölçüm gecikmesi) renge sayılmaz. */
    @Test fun giris_gecisi_sayilmaz() {
        val n = nota(48, 0.0, 0.33, 0)
        val s = CanliNotaSayaci(ayar)
        for (i in 0 until 14) s.ekle(kare(i), listOf(n), if (kare(i) < 0.1) 50.0 else 48.0, true, 0.0)
        assertEquals(1.0, s.oran(n)!!, 1e-9)
    }

    /** K-120: akort kayması düşülür (canlı derecedeki gibi). */
    @Test fun akort_kaymasi_dusulur() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar)
        repeat(40) { s.ekle(kare(it), listOf(n), 48.4, true, 40.0) }
        assertEquals(1.0, s.oran(n)!!, 1e-9)
    }

    // ------------------------------------------------------------------ uygulamanın canlı zinciriyle sentetik ses

    private val sr = InsanSesi.SR
    /** Parti tohumu, söyleyiş tohumu, tenor mu (değilse Bas). */
    private data class Kume(val bt: Int, val st: Int, val tenor: Boolean = false) {
        val tini get() = if (tenor) 1.0 else 0.92
        fun melodi() = if (tenor) InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 48, enUst = 62) else InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 41, enUst = 55)
    }
    /**
     * Ön-kayıtlar: K-119 dev Bas 119 (söyleyiş 5), held-out 401/402/403 (11/12/13); K-120 bunların dördü dev, held-out
     * Bas 501/502/503 (21/22/23) ve Tenor 504/505 (24/25); K-121/K-122 hepsi dev, held-out Bas 601/602/603 (31/32/33) ve
     * Tenor 604/605 (34/35; ikisi de dev'de tutmadığı için harcanmadı). Varsayılan bütün dev; K120_KUME=heldout ya da
     * K121_KUME=heldout ile o ön-kaydın held-out'u.
     */
    private val kume: List<Kume> = when {
        System.getenv("K121_KUME") == "heldout" -> listOf(Kume(601, 31), Kume(602, 32), Kume(603, 33), Kume(604, 34, true), Kume(605, 35, true))
        System.getenv("K120_KUME") == "heldout" -> K120_HELDOUT
        else -> listOf(Kume(119, 5), Kume(401, 11), Kume(402, 12), Kume(403, 13)) + K120_HELDOUT
    }
    private var bas = Kume(119, 5).melodi()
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
            yeni.ekle(p.timeSec, targets, m, p.guvenilir, tuning.offset())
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
        for (k in kume) {
            val bt = k.bt
            bas = k.melodi()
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

    /**
     * Ölçüt değil (K-119…K-122 ön-kayıtları): koristin kendisi susarken öbür partinin kulaklıktan mikrofona sızması; düzeye
     * göre raporlanır. K-121 ve K-122 adayları bunu kırmızısız yapamadı (Y-244, Y-245).
     */
    @Test fun eslik_sizintisi_olcumu() {
        val ozet = StringBuilder()
        for (k in kume) {
            val bt = k.bt
            bas = k.melodi()
            for (rms in listOf(0.001, 0.002, 0.003, 0.005, 0.01)) {
                val (yeni, eski) = canli(eslikSizintisi(rms))
                ozet.append("K120 [$bt${if (k.tenor) " Tenor" else ""}] eşlik sızıntısı rms $rms: notalar ${yeni.size}, kırmızı yeni ${yeni.count { kirmizi(it) }}, 5.562 ${eski.count { kirmizi(it) }}, gri yeni ${yeni.count { it == null }}\n")
            }
        }
        println(ozet)
    }

    /** Kısık söyleyiş (−20 dB, K-121/K-122 ölçümleri): doğru kısık söyleyişte canlı kırmızı ≤ %5; yanlış uzun notalar raporlanır. */
    @Test fun kisik_soyleyis() {
        val ozet = StringBuilder()
        var kd = 0; var nota = 0; var yak = 0; var hat = 0
        for (k in kume) {
            val bt = k.bt
            bas = k.melodi()
            val ses = InsanSesi.Ayar(tini = k.tini, sabitDb = -20.0)
            val (d, _) = canli(InsanSesi.soyle(bas, k.st, ses).copyOf(sure()))
            val h200 = (0 until bas.line.notes.size).filter { bas.line.notes[it].durationSec >= 0.6 }.take(4).associateWith { 200.0 }
            val (y, _) = canli(InsanSesi.soyle(bas, k.st, ses, h200).copyOf(sure()))
            val c = h200.keys.count { kirmizi(y[it]) }
            ozet.append("K120 [$bt${if (k.tenor) " Tenor" else ""}] kısık −20 dB: doğru söyleyişte kırmızı ${d.count { kirmizi(it) }}/${d.size}, gri ${d.count { it == null }}; 200 c yanlış $c/${h200.size} kırmızı\n")
            kd += d.count { kirmizi(it) }; nota += d.size; yak += c; hat += h200.size
        }
        ozet.append("K120 kısık toplam: doğru söyleyişte kırmızı $kd/$nota; yanlış uzun nota $yak/$hat kırmızı\n")
        println(ozet)
        assertTrue("kısık doğru söyleyişte kırmızı %5'i aşmamalı\n$ozet", kd * 20 <= nota)
    }

    @Test fun dogru_soyleyis_yesil_yanlis_nota_kirmizi() {
        val ozet = StringBuilder()
        var kdTop = 0; var eskiTop = 0; var notaTop = 0; var yakTop = 0; var hatTop = 0
        for (k in kume) {
            val bt = k.bt
            bas = k.melodi()
            val ses = InsanSesi.Ayar(tini = k.tini)
            val dogru = InsanSesi.soyle(bas, k.st, ses).copyOf(sure())
            val (d, de) = canli(dogru)
            val uzun = (0 until bas.line.notes.size).filter { bas.line.notes[it].durationSec >= 0.6 }
            // K-119: uzun notaların ilk 4'ü 200 c; K-120: sonraki 4'ü ±100 c (yarım ses) yanlış
            val h200 = uzun.take(4).associateWith { 200.0 }
            val h100 = uzun.drop(4).take(4).associateWith { if (it % 2 == 0) 100.0 else -100.0 }
            val (y2, _) = canli(InsanSesi.soyle(bas, k.st, ses, h200).copyOf(sure()))
            val (y1, _) = canli(InsanSesi.soyle(bas, k.st, ses, h100).copyOf(sure()))
            val kd = d.count { kirmizi(it) }
            val c2 = h200.keys.count { kirmizi(y2[it]) }; val c1 = h100.keys.count { kirmizi(y1[it]) }
            ozet.append("K120 [$bt${if (k.tenor) " Tenor" else ""}] doğru söyleyiş: notalar ${d.size}, kırmızı yeni $kd, eski ${de.count { kirmizi(it) }}, gri ${d.count { it == null }}; 200 c yanlış $c2/${h200.size}, ±100 c yanlış $c1/${h100.size} kırmızı\n")
            kdTop += kd; eskiTop += de.count { kirmizi(it) }; notaTop += d.size; yakTop += c2 + c1; hatTop += h200.size + h100.size
        }
        ozet.append("K120 toplam: doğru söyleyişte kırmızı $kdTop/$notaTop (%.1f%%), eski kural $eskiTop; yanlış uzun nota $yakTop/$hatTop kırmızı\n".format(java.util.Locale.ROOT, 100.0 * kdTop / notaTop))
        println(ozet)
        // K-120 ölçüt 1: doğru söyleyişte kırmızı nota ≤ %5 (K-119'un "eski kuraldan fazla değil" şartı da kalır)
        assertTrue("doğru söyleyişte kırmızı nota %5'i aşmamalı\n$ozet", kdTop * 20 <= notaTop)
        assertTrue("doğru söyleyişte kırmızı eski kuraldan fazla olmamalı\n$ozet", kdTop <= eskiTop)
        assertEquals("yanlış söylenen uzun notalar kırmızı kalmalı\n$ozet", hatTop, yakTop)
    }

    private companion object {
        val K120_HELDOUT = listOf(Kume(501, 21), Kume(502, 22), Kume(503, 23), Kume(504, 24, true), Kume(505, 25, true))
    }
}
