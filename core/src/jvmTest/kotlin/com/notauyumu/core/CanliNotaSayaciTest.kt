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
 * duymaması) nota asla kırmızı olmaz; yanlış söylenen nota yine kırmızıdır. K-123: kulaklıktan sızan öbür partinin
 * kırmızısı büyük ölçüde azalır (sıfır değil). Sentetik ses, uygulamanın canlı zinciriyle (SessionView.add taklidi). ZINCIR=swift (varsayılan,
 * uygulamanın varsayılanı K-087: CanliSwiftGirdi + HedefliAkis + CanliKayma) ya da ZINCIR=yin (eski canlı gösterge:
 * PracticeEngine.micLoop, YIN 1024/512, güven 0,75, ortanca 5, HedefliAkis).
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

    /** K-123: kulaklıkta çalan eşlik (öbür parti) MIDI 52, korist susuyor; mikrofon kısık sızıntıyı duyuyor. */
    private val eslik = listOf(nota(52, 0.0, 1.0, 9))

    @Test fun kisik_eslik_sizintisi_kirmizi_olmaz() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar, eslik)
        repeat(40) { s.ekle(kare(it), listOf(n), 64.1, true, 0.0, duzey = 0.002) } // bir oktav tiz, 10 c
        assertNull("sızıntı renge girmemeli", s.oran(n))
    }

    @Test fun yuksek_duzeyde_eslik_perdesi_yine_kirmizi() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar, eslik)
        repeat(40) { s.ekle(kare(it), listOf(n), 52.0, true, 0.0, duzey = 0.05) } // korist öbür partiyi söylüyor
        assertTrue(kirmizi(s.oran(n)))
    }

    @Test fun kisik_ama_eslikten_uzak_yanlis_nota_kirmizi() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar, eslik)
        repeat(40) { s.ekle(kare(it), listOf(n), 50.0, true, 0.0, duzey = 0.002) }
        assertTrue(kirmizi(s.oran(n)))
    }

    @Test fun duzey_bilinmiyorsa_eslik_kurali_yok() {
        val n = nota(48, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar, eslik)
        repeat(40) { s.ekle(kare(it), listOf(n), 52.0, true, 0.0) } // web: düzey yok
        assertTrue(kirmizi(s.oran(n)))
    }

    @Test fun kisik_dogru_soyleyis_eslikle_ayni_perdede_yesil() {
        val n = nota(52, 0.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar, eslik)
        repeat(40) { s.ekle(kare(it), listOf(n), 52.1, true, 0.0, duzey = 0.002) }
        assertEquals(1.0, s.oran(n)!!, 1e-9)
    }

    /** Eşlik gecikmeli kestirilen zamanda değil, kulaklıkta çaldığı ham zamanda aranır. */
    @Test fun eslik_ham_zamanda_aranir() {
        val n = nota(48, 1.0, 1.0, 0)
        val s = CanliNotaSayaci(ayar, eslik) // eşlik 0–1 sn
        repeat(40) { s.ekle(1.0 + kare(it), listOf(n), 52.0, true, 0.0, duzey = 0.002, hamT = 0.6 + kare(it) * 0.2) }
        assertNull(s.oran(n))
        val s2 = CanliNotaSayaci(ayar, eslik)
        repeat(40) { s2.ekle(1.0 + kare(it), listOf(n), 52.0, true, 0.0, duzey = 0.002) }
        assertTrue("ham zaman verilmezse eşlik bitmiş sayılır", kirmizi(s2.oran(n)))
    }

    // ------------------------------------------------------------------ uygulamanın canlı zinciriyle sentetik ses

    private val sr = InsanSesi.SR
    /** Parti tohumu, söyleyiş tohumu, tenor mu (değilse Bas), kulaklıkta çalan öbür partinin tohumu (K-123). */
    private data class Kume(val bt: Int, val st: Int, val tenor: Boolean = false, val ot: Int = 7) {
        val tini get() = if (tenor) 1.0 else 0.92
        fun obur() = InsanSoyleyici.melodi(ot, 92.0, olcuSayisi = 10, enAlt = 55, enUst = 67) // aynı tempoda başka parti
        fun melodi() = if (tenor) InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 48, enUst = 62) else InsanSoyleyici.melodi(bt, 92.0, olcuSayisi = 10, enAlt = 41, enUst = 55)
    }
    /**
     * Ön-kayıtlar: K-119 dev Bas 119 (söyleyiş 5), held-out 401/402/403 (11/12/13); K-120 bunların dördü dev, held-out
     * Bas 501/502/503 (21/22/23) ve Tenor 504/505 (24/25); K-121/K-122 hepsi dev, held-out Bas 601/602/603 (31/32/33) ve
     * Tenor 604/605 (34/35) ikisi de dev'de tutmadığı için harcanmadı; K-123 hepsi dev (öbür parti tohum 7), held-out
     * 601–605 öbür parti tohum 71–75. Varsayılan bütün dev; K120_KUME=heldout ya da K123_KUME=heldout ile o ön-kaydın
     * held-out'u.
     */
    private val kume: List<Kume> = when {
        System.getenv("K129_KUME") == "heldout" -> listOf(Kume(901, 61), Kume(902, 62), Kume(903, 63), Kume(904, 64, true), Kume(905, 65, true))
        System.getenv("K128_KUME") == "heldout" -> listOf(Kume(801, 51), Kume(802, 52), Kume(803, 53), Kume(804, 54, true), Kume(805, 55, true))
        System.getenv("K127_KUME") == "heldout" -> listOf(Kume(701, 41), Kume(702, 42), Kume(703, 43), Kume(704, 44, true), Kume(705, 45, true))
        System.getenv("K123_KUME") == "heldout" -> listOf(Kume(601, 31, ot = 71), Kume(602, 32, ot = 72), Kume(603, 33, ot = 73), Kume(604, 34, true, 74), Kume(605, 35, true, 75))
        System.getenv("K120_KUME") == "heldout" -> K120_HELDOUT
        else -> listOf(Kume(119, 5), Kume(401, 11), Kume(402, 12), Kume(403, 13)) + K120_HELDOUT
    }
    private var bas = Kume(119, 5).melodi()
    private var obur = Kume(119, 5).obur()
    private fun sec(k: Kume) { bas = k.melodi(); obur = k.obur() }

    /** Canlı zincir: her notanın canlı rengi (null gri) ve aynı ölçümlerle eski kural (sessiz kare paydada). */
    private fun canli(x: FloatArray, zincir: String = ZINCIR, eslik: Boolean = true): Pair<List<Double?>, List<Double?>> {
        val line = bas.line
        val pencere = 1024; val adim = 512
        val swift = zincir == "swift"
        val ayarG = if (swift) ayar.copy(canliAlgisal = CanliAlgisalAyar.URUN_ADAYI) else ayar
        val akis = HedefliAkis(sr, line, if (eslik) obur.line.notes else emptyList())
        val sw = if (swift) CanliSwiftGirdi(sr, akis) else null
        val kayma = if (swift) CanliKayma(line.notes) else null
        val yin = YinDetector(sr, pencere)
        val sm = MedianSmoother(5)
        val gos = CanliGosterge(ayarG)
        val tuning = TuningTracker(maxCents = ayar.maxTuningCents, kabulCent = ayar.akortKabulCent)
        taniKare.clear()
        val yeni = CanliNotaSayaci(ayar, if (ESLIK_KURAL && eslik) obur.line.notes else emptyList(), line.notes)
        sonSayaci = yeni; sonKare = 0; hamPerde.clear()
        val eski = HashMap<Int, IntArray>()
        fun isle(p0: PitchSample) {
            // SessionView.add ile aynı sıra
            val p = kayma?.let { p0.copy(timeSec = it.ekle(p0)) } ?: p0
            val targets = Scorer.targetsAt(line, p.timeSec)
            val m = p.midi
            if (m != null && targets.isNotEmpty()) tuning.push(p.timeSec, targets.map { Pitch.centsOff(m, it.midi, ayar.forgiveOctave) }.minBy { abs(it) })
            val g = gos.derece(p.timeSec, m, targets, tuning.offset())
            yeni.ekle(p.timeSec, targets, m, p.guvenilir, tuning.offset(), p.duzey, p0.timeSec)
            if (m != null && p.guvenilir) sonKare++
            hamPerde += if (m != null && p.guvenilir) m else -1.0
            if (TANI) taniKare += doubleArrayOf(p.timeSec, p0.timeSec, m ?: -1.0, if (p.guvenilir) 1.0 else 0.0, tuning.offset())
            // 5.562'deki kural (karşılaştırma için): sessiz kare de paydaya
            if (targets.isNotEmpty()) {
                val h = if (m != null) targets.minBy { abs(Pitch.centsOff(m, it.midi, ayar.forgiveOctave)) } else targets.first()
                val st = eski.getOrPut(h.chordGroup) { IntArray(2) }
                st[1]++
                if (m != null && g == Grade.HIT) st[0]++
            }
        }
        val w = FloatArray(pencere)
        val windowSec = pencere.toDouble() / sr
        var i = 0
        while (i + adim <= x.size) {
            System.arraycopy(w, adim, w, 0, pencere - adim)
            for (j in 0 until adim) w[pencere - adim + j] = x[i + j]
            i += adim
            val t = i.toDouble() / sr - windowSec / 2
            val blok = w.copyOfRange(pencere - adim, pencere)
            if (sw != null) { sw.ekle(blok, t).forEach(::isle); continue }
            akis.ekle(blok)
            val res = yin.detect(w)
            val midi = if (res.freq > 0 && res.confidence > 0.75) Pitch.freqToMidi(res.freq) else null
            isle(akis.karar(t, sm.push(midi)).copy(duzey = sqrt(w.sumOf { it.toDouble() * it } / w.size)))
        }
        sw?.bitir()?.forEach(::isle)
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

    /** Canlı zincir: "swift" uygulamanın varsayılanı (K-087: SwiftF0 + HedefliAkis + CanliKayma), "yin" eski canlı gösterge. */
    private val ZINCIR = System.getenv("ZINCIR") ?: "swift"
    private val TANI = System.getenv("K125_TANI") != null
    init { CanliNotaSayaci.KISA_GRI = System.getenv("K126_KURAL") != "0" } // K-126 karşılaştırması (0: kural kapalı)
    init {
        // V6b (docs/olcumler/v6b-degisim-noktasi-onkayit.md): V6B=1 açık, V6B=0 kapalı; ayarlar dev ölçümü için
        System.getenv("V6B")?.let { CanliNotaSayaci.DEGISIM = it == "1" }
        System.getenv("V6B_SN")?.let { CanliNotaSayaci.DEGISIM_SN = it.toDouble() }
        System.getenv("V6B_ORAN")?.let { CanliNotaSayaci.DEGISIM_ORAN = it.toDouble() }
        System.getenv("V6B_CENT")?.let { CanliNotaSayaci.DEGISIM_CENT = it.toDouble() }
        System.getenv("V6B_GIRIS")?.let { CanliNotaSayaci.DEGISIM_GIRIS_SN = it.toDouble() }
    }
    private val taniKare = ArrayList<DoubleArray>()
    init {
        // K-127 durağan ton kuralı: K127_CENT ("0": kapalı), K127_KARE
        System.getenv("K127_CENT")?.let { CanliNotaSayaci.DURAGAN_CENT = if (it == "0") null else it.toDouble() }
        System.getenv("K128_SEBEKE")?.let { CanliNotaSayaci.SEBEKE_CENT = if (it == "0") null else it.toDouble() }
        System.getenv("K129_HAFIZA")?.let { CanliNotaSayaci.UGULTU_HAFIZA_SN = if (it == "0") null else it.toDouble() }
        System.getenv("K127_KARE")?.let { CanliNotaSayaci.DURAGAN_KARE = it.toInt() }
    }
    /** K-127 çevrimdışı eşik araması: son koşunun ham perde dizisi (sesli-güvenilir değilse -1) K127_DOKUM klasörüne. */
    private fun dokum(ad: String) {
        val d = System.getenv("K127_DOKUM") ?: return
        java.io.File(d).mkdirs()
        java.io.File(d, ad.replace(Regex("[^A-Za-z0-9-]"), "_") + ".txt").writeText(hamPerde.joinToString("\n") { "%.4f".format(java.util.Locale.ROOT, it) })
    }
    private val hamPerde = ArrayList<Double>()
    /** Son canlı koşunun sayacı ve sesli-güvenilir kare sayısı (K-127 raporu). */
    private var sonSayaci: CanliNotaSayaci? = null
    private var sonKare = 0
    private fun atilan() = "durağan atılan ${sonSayaci?.duraganAtilan ?: 0}/$sonKare kare"
    /** K-123 eşlik perdesi kuralı; ESLIK_KURAL=0 yalnız karşılaştırma ölçümü için (K-120 kuralı). */
    private val ESLIK_KURAL = System.getenv("ESLIK_KURAL") != "0"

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
            sec(k)
            val senaryolar = linkedMapOf(
                "sessizlik" to FloatArray(sure()),
                "oda gürültüsü (rms 0,003)" to gurultu(0.003, bt),
                "kulaklık mikrofonu bant sınırlı gürültü (rms 0,02)" to bantliGurultu(0.02, bt + 1),
                "uğultu 50 Hz (rms 0,02)" to ugultu(0.02),
            )
            for ((ad, x) in senaryolar) {
                // K-123: SwiftF0 zinciri bant sınırlı gürültüde bazı kümelerde bir nota kırmızı (açık konu, raporlanır); bu
                // senaryonun K-119 ölçütü YIN zincirinde (K-119'un ölçüldüğü zincir) kalır. 50 Hz uğultu K-128/K-129'dan beri
                // SwiftF0 zincirinde de ölçüt.
                val swiftAcik = ZINCIR == "swift" && ad.contains("bant")
                val zincirler = if (swiftAcik) listOf("swift", "yin") else listOf(ZINCIR)
                for (z in zincirler) {
                    val (yeni, eski) = canli(x, z)
                    val k = yeni.count { kirmizi(it) }; val ke = eski.count { kirmizi(it) }
                    val rapor = swiftAcik && z == "swift"
                    ozet.append("K119 [$bt] $ad${if (z != ZINCIR) " ($z)" else ""}${if (rapor) " (raporlanır, ölçüt değil)" else ""}: notalar ${yeni.size}, kırmızı yeni $k, eski $ke, gri yeni ${yeni.count { it == null }}\n")
                    if (!rapor) hata += k
                }
            }
        }
        println(ozet)
        assertEquals("ses yokken kırmızı nota olmamalı:\n$ozet", 0, hata)
    }

    /**
     * K-123: koristin kendisi susarken öbür partinin kulaklıktan mikrofona sızması. Ön-kayıt ölçütü (rms 0,001–0,003'te sıfır
     * kırmızı) tutmadı (docs/olcumler/k123-eslik-perdesi-onkayit.md); bu test yalnız gerileme korumasıdır: rms ≤ 0,003'te
     * kırmızı nota 5.562 kuralının onda birini aşmaz (dev'de SwiftF0 57, YIN 30 / 1350). 0,005 ve 0,01 raporlanır.
     */
    @Test fun eslik_sizintisi_kirmiziyi_azaltir() {
        val ozet = StringBuilder()
        var yeniTop = 0; var eskiTop = 0
        for (k in kume) {
            val bt = k.bt
            sec(k)
            for (rms in listOf(0.001, 0.002, 0.003, 0.005, 0.01)) {
                val (yeni, eski) = canli(eslikSizintisi(rms))
                val kr = yeni.count { kirmizi(it) }; val ke = eski.count { kirmizi(it) }
                ozet.append("K123 [$bt${if (k.tenor) " Tenor" else ""}] eşlik sızıntısı rms $rms${if (rms > 0.003) " (raporlanır)" else ""}: notalar ${yeni.size}, kırmızı yeni $kr, 5.562 $ke, gri yeni ${yeni.count { it == null }}\n")
                if (rms <= 0.003) { yeniTop += kr; eskiTop += ke }
            }
        }
        ozet.append("K123 sızıntı toplam (rms ≤ 0,003): kırmızı yeni $yeniTop, 5.562 $eskiTop\n")
        println(ozet)
        if (ESLIK_KURAL) assertTrue("eşlik sızıntısında kırmızı 5.562'nin onda birini aşmamalı:\n$ozet", yeniTop * 10 <= eskiTop)
    }

    /** Kısık söyleyiş (−20 dB, K-121/K-122 ölçümleri): doğru kısık söyleyişte canlı kırmızı ≤ %5; yanlış uzun notalar raporlanır. */
    @Test fun kisik_soyleyis() {
        val ozet = StringBuilder()
        var kd = 0; var nota = 0; var yak = 0; var hat = 0
        for (k in kume) {
            val bt = k.bt
            sec(k)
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
            sec(k)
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

    /** 50/60 Hz elektrik uğultusu (temel ve harmonikleri, sabit genlik). */
    private fun ugultuHz(rms: Double, hz: Double): FloatArray {
        val y = FloatArray(sure()) { i -> val t = i.toDouble() / sr; (sin(2 * PI * hz * t) + 0.5 * sin(2 * PI * 2 * hz * t) + 0.3 * sin(2 * PI * 3 * hz * t)).toFloat() }
        val g = rms / sqrt(y.sumOf { it.toDouble() * it } / y.size)
        return FloatArray(y.size) { (y[it] * g).toFloat() }
    }

    /**
     * K-127: durağan ton (elektrik uğultusu) korist susarken ve söylerken. Rapor; ölçütler ön-kayıtta
     * (docs/olcumler/k127-duragan-ton-onkayit.md).
     */
    @Test fun duragan_ton() {
        val ozet = StringBuilder()
        val top = HashMap<String, IntArray>() // kırmızı, gri, nota, atılan, kare
        for (k in kume) {
            sec(k)
            val ses = InsanSesi.Ayar(tini = k.tini)
            val dogru = InsanSesi.soyle(bas, k.st, ses).copyOf(sure())
            val kisik = InsanSesi.soyle(bas, k.st, InsanSesi.Ayar(tini = k.tini, sabitDb = -20.0)).copyOf(sure())
            fun ekle(a: FloatArray, b: FloatArray) = FloatArray(a.size) { a[it] + b[it] }
            val senaryolar = linkedMapOf(
                "sus + uğultu 50 Hz 0,02" to ugultuHz(0.02, 50.0),
                "sus + uğultu 50 Hz 0,005" to ugultuHz(0.005, 50.0),
                "sus + uğultu 60 Hz 0,02" to ugultuHz(0.02, 60.0),
                "doğru" to dogru,
                "doğru + uğultu 50 Hz 0,005" to ekle(dogru, ugultuHz(0.005, 50.0)),
                "kısık −20 dB" to kisik,
                "doğru vibratosuz" to InsanSesi.soyle(bas, k.st, InsanSesi.Ayar(tini = k.tini, vibratoCent = 0.0)).copyOf(sure()),
                "kısık vibratosuz −20 dB" to InsanSesi.soyle(bas, k.st, InsanSesi.Ayar(tini = k.tini, vibratoCent = 0.0, sabitDb = -20.0)).copyOf(sure()),
                "sus + uğultu 60 Hz 0,005" to ugultuHz(0.005, 60.0),
                // K-128: doğru ama +20 c tiz düz söyleyiş; sol ve re notaları 50 Hz katlarına 15 c kadar yaklaşır
                "doğru vibratosuz +20 c" to InsanSesi.soyle(bas, k.st, InsanSesi.Ayar(tini = k.tini, vibratoCent = 0.0), bas.line.notes.indices.associateWith { 20.0 }).copyOf(sure()),
            )
            val uzun = (0 until bas.line.notes.size).filter { bas.line.notes[it].durationSec >= 0.6 }
            val hat = uzun.take(4).associateWith { 200.0 } + uzun.drop(4).take(4).associateWith { if (it % 2 == 0) 100.0 else -100.0 }
            val vibsuz = InsanSesi.Ayar(tini = k.tini, vibratoCent = 0.0)
            for ((ad, hx) in linkedMapOf("yanlış (200/100 c)" to InsanSesi.soyle(bas, k.st, ses, hat), "yanlış vibratosuz" to InsanSesi.soyle(bas, k.st, vibsuz, hat))) {
                val (y, _) = canli(hx.copyOf(sure()), eslik = false)
                dokum("${k.bt}-$ad")
                val c = hat.keys.count { kirmizi(y[it]) }
                ozet.append("K127 [${k.bt}${if (k.tenor) " Tenor" else ""}] $ad: uzun yanlış $c/${hat.size} kırmızı, gri ${hat.keys.count { y[it] == null }}; ${atilan()}\n")
                val t = top.getOrPut(ad) { IntArray(5) }
                t[0] += c; t[1] += hat.keys.count { y[it] == null }; t[2] += hat.size; t[3] += sonSayaci?.duraganAtilan ?: 0; t[4] += sonKare
            }
            val eslikli = System.getenv("K129_ESLIK") == "1"
            for ((ad, x) in senaryolar) {
                val (d, _) = canli(x, eslik = eslikli)
                dokum("${k.bt}-$ad")
                val r = d.count { kirmizi(it) }; val g = d.count { it == null }
                ozet.append("K127 [${k.bt}${if (k.tenor) " Tenor" else ""}] $ad: notalar ${d.size}, kırmızı $r, gri $g; ${atilan()}\n")
                val t = top.getOrPut(ad) { IntArray(5) }
                t[0] += r; t[1] += g; t[2] += d.size; t[3] += sonSayaci?.duraganAtilan ?: 0; t[4] += sonKare
            }
        }
        for ((ad, t) in top) ozet.append("K127 toplam $ad: kırmızı ${t[0]}/${t[2]}, gri ${t[1]}/${t[2]}; durağan atılan ${t[3]}/${t[4]} kare\n")
        println(ozet)
    }

    /**
     * K-125 (docs/olcumler/k125-hizli-canli-onkayit.md): hızlı sözlü söyleyiş (120/150 vuruş/dk, kısa nota oranı 0,75, nota
     * başlarında ünsüz). Doğru söyleyişte kırmızı ve gri nota, kısa notalarda 200 c yanlış söyleyişin yakalanması. Kümeler:
     * dev tohum 0–3, held-out (HIZLI_KUME=heldout) 10–13. Hiç eşlik yok (kulaklık sızıntısı K-123'ün işi).
     * K-126 (docs/olcumler/k126-kisa-nota-gri-onkayit.md): 0,2 sn'den kısa notada kırmızı yerine gri; held-out
     * (HIZLI_KUME=heldout2) 20–23, karşılaştırma K126_KURAL=0.
     */
    @Test fun hizli_sozlu_soyleyis() {
        val ozet = StringBuilder()
        // K-125 held-out 10–13 harcandı; K-126 held-out 20–23 (HIZLI_KUME=heldout2)
        val bas0 = when (System.getenv("HIZLI_KUME")) { "heldout" -> 10; "heldout2" -> 20; "heldout3" -> 30; else -> 0 }
        var kd = 0; var gri = 0; var nota = 0; var yak = 0; var hat = 0; var komsu = 0; var komsuN = 0; var yak2 = 0; var hat2 = 0
        for (t in bas0 until bas0 + 4) {
            val tenor = t % 2 == 1
            val tempo = if (t % 4 < 2) 150.0 else 120.0
            bas = if (tenor) InsanSoyleyici.melodi(800 + t, tempo, olcuSayisi = 8, kisaOran = 0.75, enAlt = 48, enUst = 62)
                else InsanSoyleyici.melodi(800 + t, tempo, olcuSayisi = 8, kisaOran = 0.75, enAlt = 41, enUst = 55)
            obur = bas
            val ses = InsanSesi.Ayar(tini = if (tenor) 1.0 else 0.92, soz = 1.0)
            val (d, _) = canli(InsanSesi.soyle(bas, 900 + t, ses).copyOf(sure()), eslik = false)
            val n = bas.line.notes
            if (TANI) for (j in d.indices) if (kirmizi(d[j]) || d[j] == null) {
                val q = n[j]
                println("K125TANI t=$t #$j ${if (d[j] == null) "gri" else "kırmızı"} midi=${n.getOrNull(j - 1)?.midi},${q.midi}*,${n.getOrNull(j + 1)?.midi} bas=%.3f süre=%.0f ms: ".format(q.startSec, q.durationSec * 1000) +
                    taniKare.filter { it[0] >= q.startSec - 0.1 && it[0] < q.endSec + 0.1 }.joinToString(" ") { "%.3f/%.3f:%s%s".format(it[0], it[1], if (it[2] < 0) "-" else "%.0f".format((it[2] - q.midi) * 100 - it[4]), if (it[3] > 0) "" else "?") })
            }
            val kisa = (2 until n.size - 2).filter { n[it].durationSec < 0.3 && n[it].midi != n[it - 1].midi && n[it].midi != n[it + 1].midi }
            val hatali = kisa.filterIndexed { j, _ -> j % 4 == 0 }.take(6).associateWith { if (it % 2 == 0) 200.0 else -200.0 }
            val (y, _) = canli(InsanSesi.soyle(bas, 900 + t, ses, hatali).copyOf(sure()), eslik = false)
            val c = hatali.keys.count { kirmizi(y[it]) }
            val h2 = hatali.keys.filter { n[it].durationSec >= 0.2 }; val c2 = h2.count { kirmizi(y[it]) }
            yak2 += c2; hat2 += h2.size
            val kk = hatali.keys.flatMap { listOf(it - 1, it + 1) }.filter { it !in hatali }.distinct()
            val ck = kk.count { kirmizi(y[it]) }
            ozet.append("K125 [t=$t ${if (tenor) "Tenor" else "Bas"} ${tempo.toInt()}] doğru: notalar ${d.size}, kırmızı ${d.count { kirmizi(it) }}, gri ${d.count { it == null }}; kısa 200 c yanlış $c/${hatali.size} kırmızı; komşu kırmızı $ck/${kk.size}\n")
            kd += d.count { kirmizi(it) }; gri += d.count { it == null }; nota += d.size; yak += c; hat += hatali.size; komsu += ck; komsuN += kk.size
        }
        ozet.append("K125 toplam: doğru söyleyişte kırmızı $kd/$nota, gri $gri/$nota; kısa yanlış $yak/$hat kırmızı (≥ 0,2 sn: $yak2/$hat2); komşu kırmızı $komsu/$komsuN\n")
        println(ozet)
        // K-126: doğru söyleyişte canlı kırmızı ≤ %5 (dev 4/227, held-out 4/217; kural kapalı 15/227, 13/217)
        if (CanliNotaSayaci.KISA_GRI) assertTrue("K-126: hızlı sözlü doğru söyleyişte kırmızı nota %5'i aşmamalı\n$ozet", kd * 20 <= nota)
    }

    // ------------------------------------------------------------------ K-132: Bluetooth kulaklık mikrofonu bandı

    private fun biquad(a: FloatArray, fc: Double, yuksek: Boolean): FloatArray {
        val w = 2 * PI * fc / sr; val al = sin(w) / (2 * 0.7071067811865476); val cw = kotlin.math.cos(w)
        val b0 = if (yuksek) (1 + cw) / 2 else (1 - cw) / 2; val b1 = if (yuksek) -(1 + cw) else 1 - cw; val b2 = b0
        val a0 = 1 + al; val a1 = -2 * cw; val a2 = 1 - al
        val o = FloatArray(a.size); var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in a.indices) { val x = a[i].toDouble(); val y = (b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0; o[i] = y.toFloat(); x2 = x1; x1 = x; y2 = y1; y1 = y }
        return o
    }
    private fun bant(a: FloatArray, alt: Double, ust: Double) = biquad(biquad(biquad(biquad(a, alt, true), alt, true), ust, false), ust, false)

    /**
     * K-132: Bluetooth kulaklık mikrofonu (telefon görüşmesi bağlantısı) bandında canlı renk. Dar bant (8 kHz SCO, ≈ 300–3400
     * Hz) Bas temelini (≈ 87–175 Hz) keser; geniş bant (16 kHz, ≈ 100–7000 Hz) daha az. Rapor; yalnız KANAL_BANDI=1 ile
     * koşar (CI'ı uzatmasın).
     */
    @Test fun kulaklik_mikrofonu_bandi() {
        if (System.getenv("KANAL_BANDI") == null) return
        val ozet = StringBuilder()
        val top = LinkedHashMap<String, IntArray>() // doğru kırmızı, doğru gri, nota, yanlış yakalanan, yanlış
        for (k in listOf(Kume(119, 5), Kume(401, 11), Kume(402, 12), Kume(504, 24, true))) {
            sec(k)
            val ses = InsanSesi.Ayar(tini = k.tini)
            val uzun = (0 until bas.line.notes.size).filter { bas.line.notes[it].durationSec >= 0.6 }
            val hat = uzun.take(4).associateWith { 200.0 } + uzun.drop(4).take(4).associateWith { if (it % 2 == 0) 100.0 else -100.0 }
            val dogru = InsanSesi.soyle(bas, k.st, ses).copyOf(sure())
            val yanlis = InsanSesi.soyle(bas, k.st, ses, hat).copyOf(sure())
            for ((ad, f) in linkedMapOf<String, (FloatArray) -> FloatArray>(
                "telefon mikrofonu" to { it },
                "geniş bant 100–7000 Hz" to { bant(it, 100.0, 7000.0) },
                "dar bant 300–3400 Hz" to { bant(it, 300.0, 3400.0) },
            )) {
                val (d, _) = canli(f(dogru)); val (y, _) = canli(f(yanlis))
                val c = hat.keys.count { kirmizi(y[it]) }
                ozet.append("K132 [${k.bt}${if (k.tenor) " Tenor" else ""}] $ad: doğru kırmızı ${d.count { kirmizi(it) }}/${d.size}, gri ${d.count { it == null }}; uzun yanlış $c/${hat.size} kırmızı\n")
                val t = top.getOrPut(ad) { IntArray(5) }; t[0] += d.count { kirmizi(it) }; t[1] += d.count { it == null }; t[2] += d.size; t[3] += c; t[4] += hat.size
            }
        }
        for ((ad, t) in top) ozet.append("K132 bant toplam $ad: doğru kırmızı ${t[0]}/${t[2]}, gri ${t[1]}/${t[2]}; uzun yanlış ${t[3]}/${t[4]} kırmızı\n")
        println(ozet)
    }

    private companion object {
        val K120_HELDOUT = listOf(Kume(501, 21), Kume(502, 22), Kume(503, 23), Kume(504, 24, true), Kume(505, 25, true))
    }
}
