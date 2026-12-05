package com.notauyumu.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * X5.2 (K-050) yöntemleri: her bayrak yapay kısa nota dizisinde beklenen davranışı verir; bayraklar kapalıyken eski yol.
 * Dizi: uzun Do4 (0,6 sn), 8 hızlı nota (130 ms: kısa birim kuralının 150 ms sınırının altında, kısa birim (120 ms) değil),
 * uzun Do4 (0,6 sn). Ölçüm her 10 ms (ya da 16 ms).
 */
class X5YontemTest {
    private val hizliPerde = listOf(62, 64, 65, 67, 69, 67, 65, 64)
    private val notalar: List<Note> = buildList {
        add(Note(60, 0.0, 0.6, 1, chordGroup = 0))
        var t = 0.6
        for ((i, m) in hizliPerde.withIndex()) { add(Note(m, t, 0.13, 1, chordGroup = i + 1)); t += 0.13 }
        add(Note(60, t, 0.6, 2, chordGroup = 9))
    }
    private val parti = VoiceLine("s", "Soprano", "Soprano", notalar)
    private val olculer = listOf(Measure(1, "1", 0.0, 1.64, listOf(0.0), 4.0), Measure(2, "2", 1.64, 2.24, listOf(1.64), 4.0))
    private val taban = ScoringSettings(adaptTuning = false)

    /** [adim] sn'de bir ölçüm; [sapma] (nota sırası, notanın başından geçen süre) → cent (null: ses yok). */
    private fun soyle(adim: Double = 0.01, sapma: (Int, Double) -> Double? = { _, _ -> 0.0 }): List<PitchSample> {
        val out = ArrayList<PitchSample>()
        var k = 0
        while (true) {
            val t = k * adim; k++
            if (t >= notalar.last().endSec) break
            val i = notalar.indexOfLast { t >= it.startSec }
            val c = sapma(i, t - notalar[i].startSec)
            out += PitchSample(t, c?.let { notalar[i].midi + it / 100.0 })
        }
        return out
    }

    private fun puanla(o: List<PitchSample>, x5: X5Yontem, s: ScoringSettings = taban, tani: ((BirimTani) -> Unit)? = null) =
        Scorer.evaluate(parti, olculer, o, s.copy(x5 = x5), tani = tani).notes.associateBy { notalar.indexOf(it.note) }

    // ---------------------------------------------------------------- ayar

    @Test fun varsayilanHepsiKapali() {
        assertEquals(X5Yontem(), X5Ayar.URUN)
        assertEquals(X5Yontem(), ScoringSettings().x5)
        assertEquals("yok", X5Yontem().ad)
        assertEquals(X5Yontem(), X5Yontem.ayristir(null))
        assertEquals(X5Yontem(), X5Yontem.ayristir(""))
    }

    @Test fun ortamMetniAyristirilir() {
        val y = X5Yontem.ayristir("a, c", "60,90")
        assertTrue(y.a && y.c && !y.b && !y.d && !y.e)
        assertEquals(60.0, y.konturDogru); assertEquals(90.0, y.konturHata)
        assertEquals("a,c kontur=60,90", y.ad)
        assertEquals(X5Yontem(a = true, b = true, c = true, d = true, e = true), X5Yontem.ayristir("a+b+c+d+e"))
        assertFailsWith<IllegalArgumentException> { X5Yontem.ayristir("a,z") }
        assertFailsWith<IllegalArgumentException> { X5Yontem.ayristir("a", "90,60") }
    }

    @Test fun bayraklarKapaliykenSonucAyni() {
        val o = soyle { i, _ -> if (i == 4) 200.0 else 0.0 }
        val eski = Scorer.evaluate(parti, olculer, o, taban)
        assertEquals(eski, Scorer.evaluate(parti, olculer, o, taban.copy(x5 = X5Yontem.ayristir(""))))
        // (a) ve (e) puanlamayı değiştirmez (a ölçümde, e canlı göstergede)
        assertEquals(eski.notes, Scorer.evaluate(parti, olculer, o, taban.copy(x5 = X5Yontem(a = true, e = true))).notes)
    }

    // ---------------------------------------------------------------- (c) zincirleme kesme

    @Test fun cKomsuPerdeyeDenkGelenHataYakalanir() {
        // Hızlı 4. nota (Fa4, 65) +200 c söylendi: komşusunun (Sol4, 67) perdesi. Eski yolda hızlı notalar tek birimde,
        // hata komşu aday ya da birim merkeziyle silinir; (c) ile nota kendi biriminde ve kırmızı.
        val o = soyle { i, _ -> if (i == 3) 200.0 else 0.0 }
        val eski = puanla(o, X5Yontem())
        val c = puanla(o, X5Yontem(c = true))
        assertTrue(eski.getValue(3).grup >= 0, "eski yolda hızlı nota birime katılır")
        assertEquals(-1, c.getValue(3).grup, "(c): nota kendi biriminde")
        assertTrue(c.getValue(3).evaluated && c.getValue(3).accuracy < 0.5, "(c): hata yakalanır: ${c.getValue(3)}")
        assertTrue(eski.getValue(3).accuracy >= 0.5, "eski yolda bu hata kaçıyordu (teşhis): ${eski.getValue(3)}")
    }

    @Test fun cHataKomsuyaTasinmaz() {
        // Hata komşu notaların puanını bozmaz (zincirleme): (c) ile hatalı notanın iki yanındaki notalar doğru
        val o = soyle { i, _ -> if (i == 4) 150.0 else 0.0 }
        val c = puanla(o, X5Yontem(c = true))
        for (j in listOf(1, 2, 3, 5, 6, 7)) assertTrue(c.getValue(j).evaluated && c.getValue(j).accuracy >= 0.999, "komşu $j: ${c.getValue(j)}")
        assertTrue(c.getValue(4).accuracy < 0.5)
    }

    @Test fun cRubatoPayiKisaNotayiYutmaz() {
        // Hızlı 5. nota (La4, 69) baştan sona önceki notanın perdesinde (Sol4, 67; −200 c): eski 50 ms'lik alt sınırlı pay
        // ve birim içi komşu aday bunu "rubato" sayabilir; (c) ile pay sürenin %25'i, nota kırmızı.
        val o = soyle { i, _ -> if (i == 5) -200.0 else 0.0 }
        val c = puanla(o, X5Yontem(c = true))
        assertTrue(c.getValue(5).evaluated && c.getValue(5).accuracy < 0.5, "${c.getValue(5)}")
    }

    @Test fun cOlculemeyenNotaKomsuyaKatilir() {
        // Hızlı 3. notada (Mi4) yalnız 2 sesli ölçüm: gerçekten ölçülemez, önceki birime katılır; ölçülebilen komşular ayrı
        val o = soyle { i, d -> if (i == 2 && d > 0.05) null else 0.0 }
        val c = puanla(o, X5Yontem(c = true))
        assertTrue(c.getValue(2).grup >= 0 && c.getValue(2).grup == c.getValue(1).grup, "${c.getValue(1)} / ${c.getValue(2)}")
        assertEquals(-1, c.getValue(4).grup)
    }

    @Test fun cAyniPerdeliBagBirlesirKalir() {
        // Aynı perdeli bitişik notalar (bağ, legato) (c) ile de tek birim
        val ns = listOf(Note(60, 0.0, 0.13, 1, chordGroup = 0), Note(60, 0.13, 0.13, 1, chordGroup = 1), Note(62, 0.26, 0.5, 1, chordGroup = 2))
        val g = Scorer.birimler(ns.map { listOf(it) }, sozVar = false, zincirKes = true)
        assertEquals(listOf(2, 1), g.map { it.size })
    }

    // ---------------------------------------------------------------- (b) geçiş bölgesi

    @Test fun bGecisBolgesiDegerlendirmeDisi() {
        val kareler = ArrayList<KareTani>()
        val birimler = ArrayList<BirimTani>()
        puanla(soyle(), X5Yontem(b = true, c = true)) { b -> birimler += b; kareler += b.kareler }
        for (b in birimler) for (n in b.notalar) {
            val g = X5Yontem.gecis(n.durationSec)
            assertTrue(b.kareler.none { it.t >= n.startSec && it.t < n.startSec + g - 1e-9 }, "geçiş karesi puanlandı: ${n.startSec}")
        }
        assertEquals(0.0325, X5Yontem.gecis(0.13), 1e-12)
        assertEquals(0.06, X5Yontem.gecis(0.6), 1e-12)
    }

    @Test fun bCekirdekYetersizseGri() {
        // 16 ms ızgarada 60 ms'lik nota: geçiş (15 ms) ve uç paylarından sonra < 3 güvenilir kare → değerlendirilemedi
        val ns = listOf(Note(60, 0.0, 0.6, 1, chordGroup = 0), Note(64, 0.6, 0.06, 1, chordGroup = 1), Note(60, 0.66, 0.6, 1, chordGroup = 2))
        val p = VoiceLine("s", "Soprano", "Soprano", ns)
        val o = (0 until 79).map { k -> val t = k * 0.016; PitchSample(t, ns.last { t >= it.startSec }.midi.toDouble()) }
        val asamalar = HashMap<Note, BirimTani.Asama>()
        val r = Scorer.evaluate(p, olculer, o, taban.copy(x5 = X5Yontem(b = true, c = true))) { b -> b.notalar.forEach { asamalar[it] = b.asama } }
            .notes.associateBy { it.note }
        val kisa = r.getValue(ns[1])
        assertFalse(kisa.evaluated)
        assertEquals(NedenKodu.DEG_YOK_KISA, kisa.neden)
        assertEquals(BirimTani.Asama.CEKIRDEK, asamalar[ns[1]])
        assertTrue(r.getValue(ns[0]).evaluated && r.getValue(ns[2]).evaluated)
    }

    @Test fun bYeterliCekirdekteNotaDegerlendirilir() {
        val c = puanla(soyle { i, _ -> if (i == 6) -100.0 else 0.0 }, X5Yontem(b = true, c = true))
        assertTrue(c.getValue(6).evaluated && c.getValue(6).accuracy < 0.5, "${c.getValue(6)}")
        assertTrue(c.getValue(5).evaluated && c.getValue(5).accuracy >= 0.999)
    }

    // ---------------------------------------------------------------- (d) F-c kısa birimde

    private val kParti = VoiceLine("s", "Soprano", "Soprano",
        listOf(Note(60, 0.0, 0.6, 1, chordGroup = 1), Note(62, 0.6, 0.2, 1, chordGroup = 2), Note(64, 0.8, 0.6, 1, chordGroup = 3)))
    private val kOlcu = listOf(Measure(1, "1", 0.0, 1.4, listOf(0.0), 4.0))

    private fun kontur(sapma: Double, x5: X5Yontem): NoteResult {
        val o = (0 until 140).map { i ->
            val t = i * 0.01
            val n = kParti.notes.last { t >= it.startSec }
            if (n.midi == 62 && i != 70 && i != 71) PitchSample(t, null) else PitchSample(t, n.midi + (if (n.midi == 62) sapma else 0.0) / 100)
        }
        return Scorer.evaluate(kParti, kOlcu, o, ScoringSettings(adaptTuning = false, timingToleranceSec = 0.0, x5 = x5)).notes.first { it.note.midi == 62 }
    }

    @Test fun dKonturKapanir() {
        assertEquals(NedenKodu.KONTUR_SINIR, kontur(65.0, X5Yontem()).neden)
        val r = kontur(65.0, X5Yontem(d = true))
        assertTrue(r.neden?.name?.startsWith("KONTUR") != true, "${r.neden}")
    }

    @Test fun dKonturEsikleriAyarlanir() {
        assertEquals(NedenKodu.KONTUR_DOGRU, kontur(65.0, X5Yontem(konturDogru = 70.0, konturHata = 90.0)).neden)
        assertEquals(NedenKodu.KONTUR_HATA, kontur(65.0, X5Yontem(konturDogru = 40.0, konturHata = 60.0)).neden)
    }

    // ---------------------------------------------------------------- (e) canlı gösterge

    @Test fun eKisaNotadaKirmiziYok() {
        val kisa = listOf(Note(64, 0.0, 0.1, 1, chordGroup = 0))
        val uzun = listOf(Note(64, 0.0, 0.5, 1, chordGroup = 0))
        val kapali = ScoringSettings()
        val acik = ScoringSettings(x5 = X5Yontem(e = true))
        assertEquals(Grade.MISS, Scorer.canliDerece(65.0, kisa, kapali))
        assertEquals(Grade.SILENT, Scorer.canliDerece(65.0, kisa, acik))
        assertEquals(Grade.MISS, Scorer.canliDerece(65.0, uzun, acik))
        assertEquals(Grade.HIT, Scorer.canliDerece(64.0, kisa, acik))
        assertEquals(Grade.NEAR, Scorer.canliDerece(64.4, kisa, acik))
        // (e) kapalıyken canlı derece eski [Scorer.grade] ile aynı
        for (m in listOf(null, 63.0, 64.0, 64.3, 64.6, 76.0)) assertEquals(Scorer.grade(m, listOf(64), kapali), Scorer.canliDerece(m, kisa, kapali))
    }

    // ---------------------------------------------------------------- (a) nota başı çapaları

    @Test fun aCapalarNotaBaslarinaEslenir() {
        // Tepeler notaların yazılı başından 30 ms sonra; biri (3. nota) zayıf (< eşik), biri iki notanın tam ortasında
        val tz = doubleArrayOf(0.03, 0.63, 0.76, 0.89, 0.955, 1.15)
        val tp = doubleArrayOf(0.95, 0.95, 0.95, 0.5, 0.95, 0.95)
        val c = X5Sinir.capalar(tz, tp, notalar)
        assertEquals(listOf(0.0 to 0.03, 0.6 to 0.63, 0.73 to 0.76), c.take(3).map { it.hedef to it.kaynak }.map { (h, k) -> r(h) to r(k) })
        assertTrue(c.none { r(it.kaynak) == 0.89 }, "eşik altı tepe çapa olmaz")
        // 0,955: 0,86 (65) ile 0,99 (67) arasında; pencere notanın yarı süresini (65 ms) aşmaz: yalnız birine eşlenebilir
        assertEquals(1, c.count { r(it.kaynak) == 0.955 })
        assertTrue(c.any { r(it.kaynak) == 1.15 && r(it.hedef) == 1.12 })
        for (i in 1 until c.size) assertTrue(c[i].kaynak > c[i - 1].kaynak && c[i].hedef > c[i - 1].hedef)
    }

    @Test fun aBukumCapalarArasindaDogrusal() {
        val b = X5Sinir.bukum(listOf(X5Sinir.Capa(1.03, 1.0), X5Sinir.Capa(2.0, 2.0)))
        assertEquals(1.0, b(1.03), 1e-12)
        assertEquals(2.0, b(2.0), 1e-12)
        assertEquals(0.47, b(0.5), 1e-12)          // ilk çapadan önce sabit kayma
        assertEquals(2.5, b(2.5), 1e-12)           // son çapadan sonra sabit kayma
        assertEquals(1.0 + 0.485 / 0.97, b(1.515), 1e-12)
        assertEquals(1.7, X5Sinir.bukum(emptyList())(1.7))
    }

    @Test fun aSoyleSonrasiSwiftIzgarasiVeBukum() {
        // Sentetik: 4 nota (0,25 sn) yazılıdan 40 ms geç söyleniyor. (a): kareler SwiftF0 ızgarasında (16 ms), ölçüm hedefe
        // bakmaz; büküm notaları yazılı başlara çeker (geç söyleyiş için daha az "önceki perde" karesi).
        val sr = 16000
        val ns = listOf(57, 60, 64, 67).mapIndexed { i, m -> Note(m, 0.3 + i * 0.25, 0.25, 1, chordGroup = i) }
        val p = VoiceLine("s", "Soprano", "Soprano", ns)
        val x = FloatArray((1.6 * sr).toInt())
        var faz = 0.0
        for (i in x.indices) {
            val t = i.toDouble() / sr - 0.04
            val n = ns.lastOrNull { t >= it.startSec } ?: continue
            if (t >= ns.last().endSec) break
            val f = 440.0 * 2.0.pow((n.midi - 69) / 12.0)
            faz += 2 * PI * f / sr
            val u = t - n.startSec
            val zarf = minOf(1.0, u / 0.01, (n.durationSec - u) / 0.01).coerceAtLeast(0.0)
            x[i] = (zarf * (0.3 * sin(faz) + 0.1 * sin(2 * faz))).toFloat()
        }
        val ayar = X2Ayarlari(PerdeKaynagi.SWIFTF0, false, com.notauyumu.core.siniflandirici.KapiKurali.DIZI, 0.0)
        val eski = SoyleSonrasiOlcum.olc(x, sr, p, emptyList(), ayar = ayar)
        val a = SoyleSonrasiOlcum.olc(x, sr, p, emptyList(), ayar = ayar, x5 = X5Yontem(a = true))
        val adimA = (a.last().timeSec - a.first().timeSec) / (a.size - 1)
        assertTrue(abs(adimA - SwiftF0.KARE_SN) < 0.002, "SwiftF0 ızgarası: $adimA")
        assertTrue(a.size > eski.size, "16 ms ızgara 23 ms'den sık: ${a.size} / ${eski.size}")
        for (i in 1 until a.size) assertTrue(a[i].timeSec >= a[i - 1].timeSec, "büküm monoton")
        // Yazılı pencerede notanın kendi perdesindeki sesli kare oranı büküm ile artar (ya da aynı kalır)
        fun isabet(o: List<PitchSample>) = ns.sumOf { n -> o.count { it.timeSec >= n.startSec && it.timeSec < n.endSec && it.midi != null && abs(it.midi!! - n.midi) < 0.5 } }.toDouble() /
            ns.sumOf { n -> o.count { it.timeSec >= n.startSec && it.timeSec < n.endSec } }
        assertTrue(isabet(a) >= isabet(eski) - 1e-9, "bükümle isabet ${isabet(a)} / eski ${isabet(eski)}")
    }

    // ---------------------------------------------------------------- (f) ifade düzeyinde kapı, (g) yalnız kapı karesi

    @Test fun fHizliPasajTekKapiKarariAlir() {
        // 0–3 sn kesintisiz ses; 1,0–2,0 sn arası her 130 ms'de 200 c adım (hızlı pasaj). Pencere puanı yalnız 1,5 sn
        // çevresinde düşük. Eski DIZI: hızlı notanın kısa dizisi kendi çevresindeki (düşük) pencerelerle yabancı; (f): bütün
        // ifade tek karar (ortalama yüksek). Oktav sıçraması (≥ 700 c) diziyi yine keser.
        val merkez = DoubleArray(12) { 0.5 + 0.25 * it }
        val p = com.notauyumu.core.siniflandirici.PencerePuanlari(merkez, DoubleArray(12) { if (abs(merkez[it] - 1.5) < 0.3) -3.0 else 2.0 }, 0.0)
        val n = 188
        val t = DoubleArray(n) { it * 0.016 }
        fun hz(x: Double): Double { val adim = if (x in 1.0..2.0) ((x - 1.0) / 0.13).toInt() % 3 else 0; return 220.0 * 2.0.pow(2.0 * adim / 12) }
        val sw = SwiftF0Sonuc(t, DoubleArray(n) { hz(t[it]) }, DoubleArray(n) { 0.95 }, DoubleArray(n))
        val dizi = com.notauyumu.core.siniflandirici.KapiKurali.DIZI
        val eski = com.notauyumu.core.siniflandirici.DiziKapisi.olustur(p, sw, dizi)
        val f = com.notauyumu.core.siniflandirici.DiziKapisi.olustur(p, sw, dizi, ifade = true)
        assertTrue(eski.yabanci(1.5), "eski: hızlı notanın kısa dizisi yabancı")
        assertFalse(f.yabanci(1.5), "(f): ifade tek karar")
        // Oktav sıçraması keser: 2,0 sn'den sonra bir oktav yukarı ve pencereler düşükse o kısım ayrı karar alır
        val sw2 = SwiftF0Sonuc(t, DoubleArray(n) { if (t[it] >= 2.0) 880.0 else 220.0 }, DoubleArray(n) { 0.95 }, DoubleArray(n))
        val p2 = com.notauyumu.core.siniflandirici.PencerePuanlari(merkez, DoubleArray(12) { if (merkez[it] >= 2.25) -3.0 else 2.0 }, 0.0)
        assertTrue(com.notauyumu.core.siniflandirici.DiziKapisi.olustur(p2, sw2, dizi, ifade = true).yabanci(2.9))
    }

    @Test fun gKapiKaresiYalnizKendisiDislanir() {
        // Son uzun notanın (0,6 sn) 0,15–0,40 sn'sini kapı attı (pencerenin yarısından çoğu): eski yol birimi değerlendirilemedi
        // yapar; (g) kalan kapısız karelerle puanlar. Kapının attığı kare hiçbir zaman puanlanmaz.
        val o = soyle().map { p ->
            val i = notalar.indexOfLast { p.timeSec >= it.startSec }
            val d = p.timeSec - notalar[i].startSec
            if (i == 9 && d >= 0.15 && d < 0.40) PitchSample(p.timeSec, null, false, kapandi = true) else p
        }
        val eski = puanla(o, X5Yontem(c = true))
        assertEquals(NedenKodu.DEG_YOK_ARKAPLAN, eski.getValue(9).neden)
        val kareler = ArrayList<KareTani>()
        val g = puanla(o, X5Yontem(c = true, g = true)) { b -> if (notalar[9] in b.notalar) kareler += b.kareler }
        assertTrue(g.getValue(9).evaluated && g.getValue(9).accuracy >= 0.999, "${g.getValue(9)}")
        assertTrue(kareler.none { it.kapandi && it.sapma != null })
        // Kapı her şeyi attıysa (g) de değerlendirilemedi
        val hepsi = soyle().map { p -> if (notalar.indexOfLast { p.timeSec >= it.startSec } == 9) PitchSample(p.timeSec, null, false, kapandi = true) else p }
        assertEquals(NedenKodu.DEG_YOK_ARKAPLAN, puanla(hepsi, X5Yontem(c = true, g = true)).getValue(9).neden)
    }

    // ---------------------------------------------------------------- (h) aynı perdeli tekrar ayrı

    /** Uzun Do4, 6 hızlı (130 ms) Mi4 tekrarı (yeniden atak), uzun Do4; 16 ms ölçüm. */
    private val tekrar: List<Note> = buildList {
        add(Note(60, 0.0, 0.6, 1, chordGroup = 0))
        var t = 0.6
        for (i in 0 until 6) { add(Note(64, t, 0.13, 1, chordGroup = i + 1)); t += 0.13 }
        add(Note(60, t, 0.6, 2, chordGroup = 7))
    }

    private fun tekrarSoyle(sapma: (Int) -> Double): List<PitchSample> = (0 until 125).map { k ->
        val t = k * 0.016
        val i = tekrar.indexOfLast { t >= it.startSec }
        PitchSample(t, tekrar[i].midi + sapma(i) / 100.0)
    }

    private fun tekrarPuanla(o: List<PitchSample>, x5: X5Yontem) = Scorer.evaluate(VoiceLine("s", "Soprano", "Soprano", tekrar),
        listOf(Measure(1, "1", 0.0, 1.38, listOf(0.0), 4.0), Measure(2, "2", 1.38, 1.98, listOf(1.38), 4.0)), o, taban.copy(x5 = x5))
        .notes.associateBy { tekrar.indexOf(it.note) }

    @Test fun hAyniPerdeliTekrarBirlesmez() {
        val ns = listOf(Note(60, 0.0, 0.13, 1, chordGroup = 0), Note(60, 0.13, 0.13, 1, chordGroup = 1), Note(62, 0.26, 0.5, 1, chordGroup = 2))
        assertEquals(listOf(2, 1), Scorer.birimler(ns.map { listOf(it) }, sozVar = false, zincirKes = true).map { it.size })
        assertEquals(listOf(1, 1, 1), Scorer.birimler(ns.map { listOf(it) }, sozVar = false, zincirKes = true, tekrarAyri = true).map { it.size })
        // (c) kapalıyken kısa nota kuralı yine birleştirir (h yalnız aynı perde kuralını kapatır)
        assertEquals(listOf(3), Scorer.birimler(ns.map { listOf(it) }, sozVar = false, zincirKes = false, tekrarAyri = true).map { it.size })
        assertEquals("c,h", X5Yontem.ayristir("c,h").ad)
    }

    @Test fun hTekrardakiHataYakalanir() {
        // Hızlı tekrarın 3. notası (Mi4) +200 c: (c) ile 6 tekrar tek birim, merkez hatayı siler (teşhis); (h) ile kırmızı
        val o = tekrarSoyle { i -> if (i == 3) 200.0 else 0.0 }
        val c = tekrarPuanla(o, X5Yontem(c = true))
        assertTrue(c.getValue(3).grup >= 0 && c.getValue(3).accuracy >= 0.5, "(c): birleşik birimde hata kaçıyordu: ${c.getValue(3)}")
        val h = tekrarPuanla(o, X5Yontem(c = true, h = true))
        assertEquals(-1, h.getValue(3).grup)
        assertTrue(h.getValue(3).evaluated && h.getValue(3).accuracy < 0.5, "(h): ${h.getValue(3)}")
        for (j in listOf(1, 2, 4, 5, 6)) assertTrue(h.getValue(j).evaluated && h.getValue(j).accuracy >= 0.999, "komşu $j: ${h.getValue(j)}")
    }

    @Test fun hHatasizTekrardaHaksizCezaYok() {
        val h = tekrarPuanla(tekrarSoyle { 0.0 }, X5Yontem(b = true, c = true, h = true))
        for (j in tekrar.indices) assertTrue(h.getValue(j).evaluated && h.getValue(j).accuracy >= 0.999, "$j: ${h.getValue(j)}")
    }

    @Test fun hKapaliykenSonucAyni() {
        val o = tekrarSoyle { i -> if (i == 3) 200.0 else 0.0 }
        assertEquals(tekrarPuanla(o, X5Yontem(c = true)), tekrarPuanla(o, X5Yontem.ayristir("c")))
        val eski = Scorer.evaluate(parti, olculer, soyle { i, _ -> if (i == 4) 200.0 else 0.0 }, taban)
        assertEquals(eski, Scorer.evaluate(parti, olculer, soyle { i, _ -> if (i == 4) 200.0 else 0.0 }, taban.copy(x5 = X5Yontem.ayristir(""))))
    }

    // ---------------------------------------------------------------- (i) önceki notanın perde kalıntısı

    @Test fun iAyristirilirVeAdaGirer() {
        val y = X5Yontem.ayristir("c,i")
        assertTrue(y.c && y.i && !y.h)
        assertEquals("c,i", y.ad)
        assertFalse(X5Yontem().i)
    }

    @Test fun iOncekiPerdeKalintisiCezalandirilmaz() {
        // Hızlı 4. nota (Fa4, 65) doğru söylendi ama ilk 85 ms'de ölçüm önceki notanın perdesinde (Mi4, 64; −100 c): SwiftF0
        // ve yankı kalıntısı. (c) ile pay %25 (32 ms), kalıntı çoğunlukta: haksız kırmızı. (i) kalıntıyı dışarıda tutar.
        val o = soyle { i, d -> if (i == 3 && d < 0.085) -100.0 else 0.0 }
        val c = puanla(o, X5Yontem(c = true))
        val ci = puanla(o, X5Yontem(c = true, i = true))
        assertTrue(c.getValue(3).evaluated && c.getValue(3).accuracy < 0.5, "(c) yalnız: haksız kırmızı (teşhis): ${c.getValue(3)}")
        assertTrue(ci.getValue(3).evaluated && ci.getValue(3).accuracy >= 0.5, "(i): değerlendirilir, kırmızı değil: ${ci.getValue(3)}")
        // komşular etkilenmez
        for (j in listOf(1, 2, 4, 5)) assertEquals(c.getValue(j), ci.getValue(j), "komşu $j")
    }

    @Test fun iButunNotaOncekiPerdedeyseHataYakalanir() {
        // Nota baştan sona önceki notanın perdesinde: kalıntı değil, gerçek hata olabilir; (i) ölçümleri dışarıda tutmaz
        val o = soyle { i, _ -> if (i == 5) -200.0 else 0.0 }
        val ci = puanla(o, X5Yontem(c = true, i = true))
        assertTrue(ci.getValue(5).evaluated && ci.getValue(5).accuracy < 0.5, "${ci.getValue(5)}")
    }

    @Test fun iSonrakiPerdedekiHatayaDokunmaz() {
        // Hata sonraki notanın perdesinde (+200 c, Sol4): (i) yalnız önceki notanın perdesine ve nota başına bakar
        val o = soyle { i, _ -> if (i == 3) 200.0 else 0.0 }
        assertEquals(puanla(o, X5Yontem(c = true)), puanla(o, X5Yontem(c = true, i = true)))
        assertTrue(puanla(o, X5Yontem(c = true, i = true)).getValue(3).accuracy < 0.5)
    }

    @Test fun iCKapaliykenSonucAyni() {
        // (c) kapalıyken hızlı notalar birleşik ve pay ≥ 50 ms; (i) tek başına puanı değiştirmez bu dizide
        val o = soyle { i, d -> if (i == 3 && d < 0.085) -100.0 else 0.0 }
        assertEquals(puanla(o, X5Yontem()), puanla(o, X5Yontem(i = true)))
    }

    // ---------------------------------------------------------------- (p) nota düzeyi (X5 aile 1)

    /** [o]'ya nota başlarını işler: her notanın yazılı başı + [kayma] (sn). */
    private fun basli(o: List<PitchSample>, kayma: Double = 0.0) =
        X5NotaDuzeyi.isaretle(o, DoubleArray(notalar.size) { notalar[it].startSec + kayma })

    @Test fun pAyristirmaVeIzgara() {
        val y = X5Yontem.ayristir("p")
        assertTrue(y.p && !y.a && !y.c)
        assertEquals("p", y.ad)
        assertFalse(X5Ayar.URUN.p)
        val iz = X5Yontem.pIzgara(y, "0.15,0.25;0.02,0.04,0.06;2,3")
        assertEquals(12, iz.size)
        assertTrue(iz.all { it.p })
        assertEquals("s150g20k2u", iz.first().pAd)
        assertEquals("p p=s150g20k2u", iz.first().ad)
        assertEquals(24, X5Yontem.pIzgara(y, "0.15,0.25;0.02,0.04,0.06;2,3;ayir,ustune").size)
        assertEquals(listOf(y), X5Yontem.pIzgara(y, null))
        assertFailsWith<IllegalArgumentException> { X5Yontem.pIzgara(y, "0.15;0.02") }
    }

    @Test fun pIsaretlemePerdeyiDegistirmez() {
        val o = soyle(adim = 0.016)
        val b = basli(o, 0.004)
        assertEquals(o.map { it.copy(notaBasiSn = null) }, b.map { it.copy(notaBasiSn = null) })
        assertEquals(notalar.size, b.count { it.notaBasiSn != null })
    }

    @Test fun pHizliHataNotaDuzeyindeYakalanir() {
        // Hızlı 4. nota (Fa4) +200 c (komşu Sol4'ün perdesi): eski yolda birim merkezinde kaçar; (p) ile nota kendi nota
        // başından sonrakinin başına kadar tek merkezle puanlanır, kırmızı; komşular doğru kalır.
        val o = basli(soyle(adim = 0.016) { i, _ -> if (i == 3) 200.0 else 0.0 })
        val eski = puanla(o, X5Yontem())
        val p = puanla(o, X5Yontem(p = true))
        assertTrue(eski.getValue(3).grup >= 0 && eski.getValue(3).accuracy >= 0.5, "eski yolda kaçıyordu (teşhis): ${eski.getValue(3)}")
        assertEquals(-1, p.getValue(3).grup)
        assertTrue(p.getValue(3).evaluated && p.getValue(3).accuracy < 0.5, "${p.getValue(3)}")
        assertEquals(200.0, p.getValue(3).medyanSapma!!, 1e-9)
        for (j in listOf(1, 2, 4, 5, 6, 7)) assertTrue(p.getValue(j).evaluated && p.getValue(j).accuracy >= 0.999, "komşu $j: ${p.getValue(j)}")
    }

    @Test fun pNotaBasiYoksaEskiDavranis() {
        // Nota başı işlenmemiş ölçümler: (p) açık da olsa sonuç eski yolla aynı (gri artmaz)
        val o = soyle(adim = 0.016) { i, _ -> if (i == 3) 200.0 else 0.0 }
        assertEquals(puanla(o, X5Yontem()), puanla(o, X5Yontem(p = true)))
    }

    @Test fun pGecisDislanirVeGecSoylenenNotaKaymayla() {
        // Şarkıcı her hızlı notaya 30 ms geç giriyor (o 30 ms önceki notanın perdesi) ve nota başları buna göre: (p) geçişi
        // ölçülen nota başından dışlar, hiçbir doğru nota kırmızı değil
        val gec = 0.03
        val ham = soyle(adim = 0.016) { i, d -> if (i in 2..8 && d < gec) (notalar[i - 1].midi - notalar[i].midi) * 100.0 else 0.0 }
        val o = X5NotaDuzeyi.isaretle(ham, DoubleArray(notalar.size) { notalar[it].startSec + if (it in 2..8) gec else 0.0 })
        val p = puanla(o, X5Yontem(p = true))
        for (j in 1..8) {
            assertEquals(-1, p.getValue(j).grup, "nota $j kendi başına")
            assertTrue(p.getValue(j).evaluated && p.getValue(j).accuracy >= 0.999, "nota $j: ${p.getValue(j)}")
        }
    }

    @Test fun pTutarsizKararliKisimdaKararYok() {
        // Kararlı kısım tutarsız (kareler +300 / 0 / −300 c dönüyor): bu notaya nota düzeyi karar verilmez (eski birim yolu),
        // komşularına verilir
        val o = basli(soyle(adim = 0.016) { i, d -> if (i == 3) 300.0 * (1 - (d / 0.016).toInt() % 3) else 0.0 })
        val k = X5NotaDuzeyi.kararlar(notalar.map { listOf(it) }, o, taban.copy(x5 = X5Yontem(p = true))) { 0.0 }
        assertFalse(notalar[3] in k)
        assertTrue(notalar[2] in k && notalar[4] in k)
        assertFalse(notalar[0] in k || notalar[9] in k, "uzun notalar nota düzeyi kararın dışında")
        // Üstüne yazma (varsayılan, pAyir=false): kararsız nota ve uzun notalar eski yolla bit bit aynı; ayırmada (A)
        // kararsız nota yalnız kalır
        val eski = puanla(o, X5Yontem())
        val u = puanla(o, X5Yontem(p = true))
        for (j in listOf(0, 3, 9)) assertEquals(eski.getValue(j), u.getValue(j), "nota $j")
        assertEquals(-1, puanla(o, X5Yontem(p = true, pAyir = true)).getValue(3).grup)
    }

    // ---------------------------------------------------------------- (q) X5 aile 2: öğrenilmiş karar

    /** Elle kurulmuş lojistik model: yalnız |d − ton| (≤ 300 c) özelliğine bakar; 60 c'de p = 0,5. Mekanizma testi için. */
    private val elleModel: X5OgrenilmisAgirlik.Model = run {
        val f = X5Ogrenilmis.N_OZ
        val w2 = DoubleArray(f); w2[X5Ogrenilmis.OZELLIK_ADLARI.indexOf("abs_rel_300")] = 0.1
        X5OgrenilmisAgirlik.Model(DoubleArray(f), DoubleArray(f) { 1.0 }, 0, DoubleArray(0), DoubleArray(0), w2, -6.0, 0.2, 0.8)
    }

    @Test fun qAyristirilirVeAdaGirer() {
        val y = X5Yontem.ayristir("c,q")
        assertTrue(y.q && y.c && !y.a)
        assertEquals("c,q", y.ad)
        assertFalse(X5Yontem().q)
        assertFalse(X5Ayar.URUN.q)
        assertEquals(X5Ogrenilmis.N_OZ, X5OgrenilmisAgirlik.MODEL.ort.size, "ağırlık dosyası özellik listesiyle uyumlu")
    }

    @Test fun qHizliHataKirmiziDogruYesilYavasAyni() {
        // Hızlı 4. nota +200 c; öbürleri doğru. Elle model: hatalı nota kırmızı, öbür hızlılar yeşil; yavaş notalar Scorer'daki gibi.
        val o = soyle { i, _ -> if (i == 4) 200.0 else 0.0 }.sortedBy { it.timeSec }
        val t0 = Scorer.evaluate(parti, olculer, o, taban)
        val q = X5Ogrenilmis.uygula(notalar, o, t0.notes, elleModel).associateBy { notalar.indexOf(it.note) }
        assertTrue(q.getValue(4).evaluated && q.getValue(4).accuracy < 0.5, "${q.getValue(4)}")
        assertEquals(NedenKodu.HATA_PERDE, q.getValue(4).neden)
        for (j in (1..8) - 4) assertTrue(q.getValue(j).evaluated && q.getValue(j).accuracy >= 0.5, "nota $j: ${q.getValue(j)}")
        val t = t0.notes.associateBy { notalar.indexOf(it.note) }
        assertEquals(t.getValue(0), q.getValue(0)); assertEquals(t.getValue(9), q.getValue(9))
    }

    @Test fun qSessizHizliNotaGriKirmiziDegil() {
        // 5. notada hiç ses yok (R-3): kırmızı değil, değerlendirilemedi; belirsiz bant (p ara) da gri
        val o = soyle { i, _ -> if (i == 5) null else if (i == 2) 60.0 else 0.0 }.sortedBy { it.timeSec }
        val t0 = Scorer.evaluate(parti, olculer, o, taban).notes
        val q = X5Ogrenilmis.uygula(notalar, o, t0, elleModel).associateBy { notalar.indexOf(it.note) }
        // özelliksiz nota: Scorer'ın sonucu kalır; Scorer'da da sonuç yoksa gri
        assertEquals(t0.first { it.note == notalar[5] }, q.getValue(5))
        val q2 = X5Ogrenilmis.uygula(notalar, o, t0.filter { it.note != notalar[5] }, elleModel).associateBy { notalar.indexOf(it.note) }
        assertFalse(q2.getValue(5).evaluated, "${q2.getValue(5)}")
        assertFalse(q.getValue(2).evaluated, "60 c: p = 0,5 belirsiz bantta: ${q.getValue(2)}")
        assertEquals(NedenKodu.DEG_YOK_BELIRSIZ, q.getValue(2).neden)
    }

    @Test fun qOzellikleriYaziliMutlakPerdeyeBakmaz() {
        // Eser ve söyleyiş birlikte 5 yarım ses aktarılınca özellikler aynı (yalnız yazılı aralık ve ölçülen − yazılı fark)
        val o = soyle { i, d -> if (i == 3) 120.0 + 30 * sin(2 * PI * 6 * d) else 10.0 }.sortedBy { it.timeSec }
        val a = X5Ogrenilmis.ozellikler(notalar, o)
        val notalar5 = notalar.map { it.copy(midi = it.midi + 5) }
        val b = X5Ogrenilmis.ozellikler(notalar5, o.map { it.copy(midi = it.midi?.plus(5)) })
        for (i in notalar.indices) {
            if (a[i] == null) { assertEquals(null, b[i]); continue }
            for (k in a[i]!!.indices) assertEquals(a[i]!![k], b[i]!![k], 1e-6, "nota $i özellik ${X5Ogrenilmis.OZELLIK_ADLARI[k]}")
        }
        assertTrue(a.subList(1, 9).all { it != null } && a[0] == null && a[9] == null, "yalnız hızlı notalar")
    }

    @Test fun qScorerYoluVeGenelPuan() {
        // Scorer içinden (bayrakla): hızlı notalar ürün modelinden, rapor tutarlı
        val o = soyle { i, _ -> if (i == 6) 200.0 else 0.0 }
        val r = Scorer.evaluate(parti, olculer, o, taban.copy(x5 = X5Yontem(q = true)))
        assertEquals(notalar.size, r.notes.size)
        assertTrue(r.overall in 0.0..1.0 && r.evaluatedRatio in 0.0..1.0)
        val m = r.notes.associateBy { notalar.indexOf(it.note) }
        assertTrue(m.getValue(6).evaluated && m.getValue(6).accuracy < 0.5, "ürün modeli +200 c'yi yakalar: ${m.getValue(6)}")
        assertTrue((1..8).filter { it != 6 }.none { m.getValue(it).evaluated && m.getValue(it).accuracy < 0.5 }, "doğru hızlı notada kırmızı yok: $m")
    }

    private fun r(x: Double) = kotlin.math.round(x * 1000) / 1000

    // ---------------------------------------------------------------- r (X5 aile 3: kanıt birleşimi)

    @Test fun rAyristirilirVeAdaGirer() {
        assertTrue(X5Yontem.ayristir("r").r)
        assertEquals("r", X5Yontem(r = true).ad)
        assertEquals(X5Yontem(a = true, r = true), X5Yontem.ayristir("a,r"))
        assertFalse(X5Ayar.URUN.r)
    }

    @Test fun rOyKurali() {
        val e = 50.0
        assertEquals(X5Kanit.Oy.DOGRU, X5Kanit.oy(listOf(10.0, -20.0, 120.0), e).oy)
        assertEquals(X5Kanit.Oy.DOGRU, X5Kanit.oy(listOf(10.0, null, -5.0), e).oy) // iki kanıtın uyuşması yeter
        assertEquals(X5Kanit.Oy.HATALI, X5Kanit.oy(listOf(105.0, 98.0, 0.0), e).oy) // ikisi aynı yanlış perdede
        assertEquals(X5Kanit.Oy.HATALI, X5Kanit.oy(listOf(-1195.0, null, -1200.0), e).oy)
        assertEquals(X5Kanit.Oy.GRI, X5Kanit.oy(listOf(0.0, 100.0, 200.0), e).oy) // çelişki: gri
        assertEquals(X5Kanit.Oy.GRI, X5Kanit.oy(listOf(100.0, -100.0, null), e).oy) // iki farklı yanlış perde: gri
        assertEquals(X5Kanit.Oy.GRI, X5Kanit.oy(listOf(0.0, null, null), e).oy) // tek kanıt: gri
        assertEquals(X5Kanit.Oy.GRI, X5Kanit.oy(listOf(null, null, null), e).oy)
    }

    @Test fun rPasajHizliNotalarVeBirKomsu() {
        // 8 hızlı nota (130 ms) + iki yanındaki uzun nota
        assertEquals(notalar.toSet(), X5Kanit.pasaj(notalar))
        // uzun notalar arasında tek hızlı nota: yalnız o ve ±1 komşu
        val ns = listOf(Note(60, 0.0, 0.6, 1, chordGroup = 0), Note(62, 0.6, 0.6, 1, chordGroup = 1), Note(64, 1.2, 0.1, 1, chordGroup = 2),
            Note(65, 1.3, 0.6, 1, chordGroup = 3), Note(67, 1.9, 0.6, 1, chordGroup = 4))
        assertEquals(setOf(ns[1], ns[2], ns[3]), X5Kanit.pasaj(ns))
        assertEquals(emptySet(), X5Kanit.pasaj(ns.filter { it.durationSec > 0.2 }))
    }

    @Test fun rUygulaPasajNotalariniOylar() {
        val o = soyle() // ürün ölçümü her notada doğru
        val s = taban
        val rap = Scorer.evaluate(parti, olculer, o, s)
        val k = mapOf(
            notalar[3] to X5Kanit.NotaKaniti(notalar[3].midi + 1.02, notalar[3].midi + 0.98, notalar[3].midi + 1.0, 0.6), // üçü +100 c
            notalar[4] to X5Kanit.NotaKaniti(notalar[4].midi + 0.0, notalar[4].midi + 1.0, notalar[4].midi + 2.0, 0.6),   // çelişki
            notalar[5] to X5Kanit.NotaKaniti(notalar[5].midi + 0.05, null, notalar[5].midi + 0.0, 0.6),                     // iki doğru
            notalar[6] to X5Kanit.NotaKaniti(notalar[6].midi + 0.0, notalar[6].midi + 1.0, notalar[6].midi + 1.0, 0.1),   // BP eşik altı
        )
        val y = X5Kanit.uygula(rap, olculer, k, { 0.0 }, s, X5Kanit.Ayar(esikCent = 50.0, bpEsik = 0.2)).notes.associateBy { notalar.indexOf(it.note) }
        assertTrue(y.getValue(3).evaluated && y.getValue(3).accuracy < 0.5); assertEquals(NedenKodu.HATA_PERDE, y.getValue(3).neden)
        assertFalse(y.getValue(4).evaluated); assertEquals(NedenKodu.DEG_YOK_BELIRSIZ, y.getValue(4).neden)
        assertTrue(y.getValue(5).evaluated && y.getValue(5).accuracy >= 0.5)
        assertFalse(y.getValue(6).evaluated) // SwiftF0 doğru, YIN yanlış, BP kanıt sayılmaz: çelişki
        // kanıtı olmayan notalar ürün sonucunu korur
        val eski = rap.notes.associateBy { notalar.indexOf(it.note) }
        for (i in listOf(0, 1, 2, 7, 8, 9)) assertEquals(eski.getValue(i), y.getValue(i))
    }

    @Test fun rKanitlarHedefsizOlcer() {
        // Sinüs dizisi; 3. nota +100 c söylenir. SwiftF0 izi ve Basic Pitch olasılıkları yapay, YIN gerçek.
        val sr = 22050
        val sapma = mapOf(3 to 100.0)
        fun hz(i: Int) = 440.0 * 2.0.pow((notalar[i].midi + (sapma[i] ?: 0.0) / 100 - 69) / 12.0)
        val n = (notalar.last().endSec * sr).toInt()
        var faz = 0.0
        val ses = FloatArray(n) { k -> val t = k.toDouble() / sr; val i = notalar.indexOfLast { t >= it.startSec }; faz += 2 * PI * hz(i) / sr; (0.3 * sin(faz)).toFloat() }
        val swZ = DoubleArray((notalar.last().endSec / 0.016).toInt()) { it * 0.016 }
        fun nota(t: Double) = notalar.indexOfLast { t >= it.startSec }.coerceAtLeast(0)
        val sw = SwiftF0Sonuc(swZ, DoubleArray(swZ.size) { hz(nota(swZ[it])) }, DoubleArray(swZ.size) { 0.9 }, DoubleArray(swZ.size) { -20.0 }, 0.2)
        val bpZ = DoubleArray((notalar.last().endSec / 0.0116).toInt()) { it * 0.0116 }
        val bp = OktavKarari.NotaKaniti(bpZ, Array(bpZ.size) { f -> FloatArray(88).also { v -> val i = nota(bpZ[f]); v[notalar[i].midi + (if (i == 3) 1 else 0) - 21] = 0.8f } })
        val k = X5Kanit.kanitlar(ses, sr, parti, sw, null, { o -> o / sr }, { _, _ -> bp })
        assertEquals(notalar.toSet(), k.keys)
        for (i in notalar.indices) {
            val beklenen = notalar[i].midi + (sapma[i] ?: 0.0) / 100
            val kn = k.getValue(notalar[i])
            assertEquals(beklenen, kn.swift!!, 0.05, "SwiftF0 $i")
            assertEquals(beklenen, kn.yin!!, 0.3, "YIN $i")
            assertEquals(beklenen, kn.bp!!, 0.01, "BP $i"); assertTrue(kn.bpGuc > 0.7)
        }
    }

    // ---------------------------------------------------------------- X5 aile 4 (s): tek spektral kestirim

    /** Harmonikli ses (6 harmonik, 1/h genlik); [sapma] nota → cent. */
    private fun harmonikSes(sr: Int, sapma: Map<Int, Double>, oktav: Int = 0): FloatArray {
        val n = (notalar.last().endSec * sr).toInt()
        var faz = 0.0
        return FloatArray(n) { k ->
            val t = k.toDouble() / sr; val i = notalar.indexOfLast { t >= it.startSec }
            faz += 2 * PI * 440.0 * 2.0.pow((notalar[i].midi + oktav * 12 + (sapma[i] ?: 0.0) / 100 - 69) / 12.0) / sr
            var v = 0.0; for (h in 1..6) v += sin(h * faz) / h
            (0.2 * v).toFloat()
        }
    }

    @Test fun sVarsayilanKapaliVeAyristirilir() {
        assertFalse(X5Yontem().s); assertFalse(X5Ayar.URUN.s)
        val y = X5Yontem.ayristir("a,f,s")
        assertTrue(y.s && y.a && y.f && !y.q && !y.p && !y.r)
        assertEquals("a,f,s", y.ad)
        assertEquals(X5Spektral.VARSAYILAN, y.sAyar)
    }

    @Test fun sKestiricilerHedefsizPerdeyiBulur() {
        // 130 ms'lik notaların kararlı kısmı; yazılı perde kestiriciye hiç verilmez
        val sr = 22050
        for (oktav in listOf(-1, 0)) {
            val ses = harmonikSes(sr, mapOf(4 to 100.0), oktav)
            for (k in X5Spektral.Kestirici.entries) for (i in 1..8) {
                val n = notalar[i]
                val m = X5Spektral.kestir(ses, sr, ((n.startSec + 0.25 * n.durationSec) * sr).toInt(), (n.endSec * sr).toInt(), k)!!
                val beklenen = n.midi + oktav * 12 + (if (i == 4) 1.0 else 0.0)
                assertEquals(beklenen, m, 0.15, "$k oktav=$oktav nota $i")
            }
        }
        // sessiz parça: kestirim yok
        assertEquals(null, X5Spektral.kestir(FloatArray(4000), sr, 0, 3000, X5Spektral.Kestirici.SHS))
    }

    @Test fun sYalnizHizliNotaninGuvenilirSesliKareleriniDegistirir() {
        val sr = 22050
        val ses = harmonikSes(sr, mapOf(3 to 200.0))
        // ölçümler: hızlı 3. notada kare kare yanlış (−300 c); bazı kareler sessiz, güvenilmez ya da kapının kapattığı
        val o = soyle { i, _ -> if (i == 3) -300.0 else 0.0 }.mapIndexed { k, p ->
            val i = notalar.indexOfLast { p.timeSec >= it.startSec }
            when {
                i == 3 && k % 4 == 0 -> p.copy(midi = null)
                i == 3 && k % 4 == 1 -> p.copy(guvenilir = false)
                i == 3 && k % 4 == 2 -> PitchSample(p.timeSec, null, false, kapandi = true)
                else -> p
            }
        }
        val y = X5Spektral.uygula(o, ses, sr, notalar, { s -> s / sr })
        var degisen = 0
        for ((a, b) in o.zip(y)) {
            val i = notalar.indexOfLast { a.timeSec >= it.startSec }
            if (i == 3 && a.guvenilir && a.midi != null) { assertEquals(notalar[3].midi + 2.0, b.midi!!, 0.15); degisen++ }
            else if (i == 3 || i == 0 || i == 9) assertEquals(a, b)  // sessiz/güvenilmez/kapandı ve yavaş notalar aynen
        }
        assertTrue(degisen >= 3)
        // ses yoksa ölçümler aynen
        assertEquals(o, X5Spektral.uygula(o, FloatArray(0), sr, notalar, { s -> s / sr }))
    }

    @Test fun sKisaPenceredeNotaDegismez() {
        val sr = 22050
        val kisa = listOf(Note(60, 0.0, 0.6, 1, chordGroup = 0), Note(64, 0.6, 0.035, 1, chordGroup = 1), Note(60, 0.635, 0.6, 1, chordGroup = 2))
        val ses = FloatArray((1.3 * sr).toInt()) { (0.3 * sin(2 * PI * 300.0 * it / sr)).toFloat() }
        val o = (0 until 120).map { PitchSample(it * 0.01, 61.0) }
        assertEquals(o, X5Spektral.uygula(o, ses, sr, kisa, { s -> s / sr }))
    }

    // ---------------------------------------------------------------- X5 aile 5 (t): perde sınıfı spektral, oktav üründen

    @Test fun tVarsayilanKapaliVeAyristirilir() {
        assertFalse(X5Yontem().t); assertFalse(X5Ayar.URUN.t)
        val y = X5Yontem.ayristir("a,f,t")
        assertTrue(y.t && y.a && y.f && !y.s && !y.q)
        assertEquals("a,f,t", y.ad)
        assertEquals(12.0 + 60.3, X5SinifOktav.katla(60.3, 71.9), 1e-9)
        assertEquals(60.3 - 24, X5SinifOktav.katla(60.3, 37.0), 1e-9)
    }

    @Test fun tPerdeSinifiSpektraldenOktavKarelerden() {
        // ses bir oktav aşağıda ve hızlı 3. notada +200 c; kareler (oktav kararı sonrası) yazılı oktavda, 3. notada −300 c
        val sr = 22050
        val ses = harmonikSes(sr, mapOf(3 to 200.0), oktav = -1)
        val o = soyle { i, _ -> if (i == 3) -300.0 else 0.0 }.mapIndexed { k, p ->
            val i = notalar.indexOfLast { p.timeSec >= it.startSec }
            when {
                i == 3 && k % 4 == 0 -> p.copy(midi = null)
                i == 3 && k % 4 == 1 -> p.copy(guvenilir = false)
                else -> p
            }
        }
        for (kest in X5Spektral.Kestirici.entries) {
            val y = X5SinifOktav.uygula(o, ses, sr, notalar, { s -> s / sr }, X5SinifOktav.Ayar(kest))
            var degisen = 0
            for ((a, b) in o.zip(y)) {
                val i = notalar.indexOfLast { a.timeSec >= it.startSec }
                if (i in 1..8 && a.guvenilir && a.midi != null) {
                    // oktav karelerden (yazılı oktav), perde sınıfı sesten (3. notada +200 c)
                    assertEquals(notalar[i].midi + (if (i == 3) 2.0 else 0.0), b.midi!!, 0.15, "$kest nota $i"); if (i == 3) degisen++
                } else assertEquals(a, b)  // sessiz/güvenilmez ve yavaş notalar aynen
            }
            assertTrue(degisen >= 3)
        }
        // ses yoksa ölçümler aynen
        assertEquals(o, X5SinifOktav.uygula(o, FloatArray(0), sr, notalar, { s -> s / sr }))
    }

    @Test fun tKorVaryantindaOktavBasvurudan() {
        val sr = 22050
        val ses = harmonikSes(sr, emptyMap())
        val o = soyle()
        // başvuru (kör oktav çıktısı) bir oktav yukarıda: hızlı notaların oktavı oradan, kareler o oktava taşınır
        val b = o.map { p -> p.midi?.let { p.copy(midi = it + 12) } ?: p }
        val y = X5SinifOktav.uygula(o, ses, sr, notalar, { s -> s / sr }, X5SinifOktav.Ayar(kor = true), basvuru = b)
        for ((a, c) in o.zip(y)) {
            val i = notalar.indexOfLast { a.timeSec >= it.startSec }
            if (i in 1..8) assertEquals(notalar[i].midi + 12.0, c.midi!!, 0.15) else assertEquals(a, c)
        }
    }

    @Test fun tOktavlaBayrakKapaliykenAynen() {
        val sr = 22050
        val ses = harmonikSes(sr, mapOf(3 to 200.0))
        val o = soyle { i, _ -> if (i == 3) -300.0 else 0.0 }
        val kanit: (Double, Double) -> OktavKarari.NotaKaniti? = { _, _ -> null }
        val kapali = SoyleSonrasiOlcum.oktavla(o, parti, emptyList(), kanit, X5Yontem(), ses, sr, { s -> s / sr }).kareler
        assertEquals(SoyleSonrasiOlcum.oktavla(o, parti, emptyList(), kanit).kareler, kapali)
        val acik = SoyleSonrasiOlcum.oktavla(o, parti, emptyList(), kanit, X5Yontem(t = true), ses, sr, { s -> s / sr }).kareler
        val ucuncu = acik.filter { it.timeSec >= notalar[3].startSec && it.timeSec < notalar[3].endSec }
        assertTrue(ucuncu.isNotEmpty() && ucuncu.all { abs(it.midi!! - (notalar[3].midi + 2.0)) < 0.15 })
    }
}
