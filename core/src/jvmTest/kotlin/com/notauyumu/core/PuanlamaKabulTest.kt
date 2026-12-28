package com.notauyumu.core

import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Puanlama kabul ölçümü (Bitti tanımı A; docs/olcumler/puanlama-kabul.md). Sentetik insan sesi ([InsanSesi]) ürünün
 * Söyle sonrası zincirinden geçer: [SoyleSonrasiOlcum.olc] (SwiftF0 + mn04 kapısı, [X2Ayar.URUN]) →
 * [SoyleSonrasiOlcum.oktavla] (Basic Pitch kanıtı) → [Scorer] (±25 c, [ScoringSettings.toleransla]). Kırmızı: değerlendirilen
 * ve doğruluğu < 0,5 (sonuç ekranı ve külliyat ölçümleriyle aynı tanım).
 *
 * Ölçütler (tek senaryo ve dört partinin toplamı için):
 * - doğru kabul: doğru söylenen notalardan değerlendirilen VE kırmızı olmayanlar / bütün notalar (gri başarı sayılmaz);
 *   hedef ≥ %95.
 * - yakalama: yarım ses ve üstü (±100 ya da ±200 c) yanlış söylenen notalardan kırmızı olanlar; hedef ≥ %90.
 * - taşma: yanlış notanın doğru söylenen komşularından, doğru söyleyişte kırmızı değilken yanlış söyleyişte kırmızı
 *   olanlar; hedef ≤ %5.
 *
 * Test hedefler tutmadı diye düşmez (hedef öneridir, raporlanır); ölçülen değer [GERILEME] taban çizgisinin altına
 * inerse düşer. Taban çizgisi ilk ölçümden konur ve yalnız iyileşmeyle yükseltilir (ölçüt gevşetilmez).
 */
class PuanlamaKabulTest {
    private class Parti(val ad: String, val enAlt: Int, val enUst: Int, val tini: Double)
    private class Senaryo(val ad: String, val aciklama: String, val tempolar: List<Double>, val kisaOran: Double, val ayar: InsanSesi.Ayar)
    private class Sayac(var nota: Int = 0, var dogru: Int = 0, var gri: Int = 0, var kirmizi: Int = 0,
                        var hata: Int = 0, var yakalanan: Int = 0, var komsu: Int = 0, var tasan: Int = 0,
                        var kayit: Int = 0, var puanYok: Int = 0, var kapiNota: Double = 0.0) {
        fun ekle(o: Sayac) { nota += o.nota; dogru += o.dogru; gri += o.gri; kirmizi += o.kirmizi; hata += o.hata; yakalanan += o.yakalanan; komsu += o.komsu; tasan += o.tasan
            kayit += o.kayit; puanYok += o.puanYok; kapiNota += o.kapiNota }
        val kabul get() = oran(dogru, nota)
        val yakalama get() = oran(yakalanan, hata)
        val tasma get() = oran(tasan, komsu)
        val griOran get() = oran(gri, nota)
        val haksiz get() = oran(kirmizi, nota)
    }

    private val partiler = listOf(Parti("Soprano", 60, 79, 1.22), Parti("Alto", 55, 74, 1.13), Parti("Tenor", 48, 67, 1.0), Parti("Bas", 40, 60, 0.92))
    private val ekSenaryolar = listOf(
        Senaryo("dinamik", "cümleden cümleye pp–f (0 ile −24 dB arası), uzun notada ±6 dB crescendo/decrescendo", listOf(72.0, 96.0), 0.4,
            InsanSesi.Ayar(dinamikDb = 24.0)),
        Senaryo("kisik12", "baştan sona 12 dB kısık", listOf(72.0, 96.0), 0.4, InsanSesi.Ayar(sabitDb = -12.0)),
        Senaryo("kisik20", "baştan sona 20 dB kısık", listOf(72.0, 96.0), 0.4, InsanSesi.Ayar(sabitDb = -20.0)),
        Senaryo("yuksek6", "baştan sona 6 dB yüksek", listOf(72.0, 96.0), 0.4, InsanSesi.Ayar(sabitDb = 6.0)),
        Senaryo("sozlu", "K-124: sözlü hızlı söyleyiş, her hece başında ünsüz (120–150 vuruş/dk, sekizlik ve onaltılıklar)", listOf(120.0, 150.0), 0.75,
            InsanSesi.Ayar(soz = 1.0)),
        Senaryo("sozlu-orta", "K-124: sözlü orta tempo, her hece başında ünsüz (72–96 vuruş/dk)", listOf(72.0, 96.0), 0.4, InsanSesi.Ayar(soz = 1.0)),
    )
    private val senaryolar = listOf(
        Senaryo("temel", "vibrato 55 c, nota başı σ 35 ms, legato kayış, akort kayması ±15 c", listOf(72.0, 96.0), 0.4, InsanSesi.Ayar()),
        Senaryo("vibrato", "geniş doğal vibrato 80 c", listOf(72.0, 96.0), 0.4, InsanSesi.Ayar(vibratoCent = 80.0)),
        Senaryo("giris150", "kayıt boyu sabit kayma ve cümle girişinde ek sapma, ikisi de ±150 ms", listOf(72.0, 96.0), 0.4,
            InsanSesi.Ayar(gecikmeSn = 0.15, girisSn = 0.15)),
        Senaryo("hizli", "hızlı legato geçişler (120–144 vuruş/dk, sekizlik ve onaltılıklar)", listOf(120.0, 144.0), 0.75, InsanSesi.Ayar()),
        Senaryo("nefes", "nota sonunda nefes (120–240 ms kesik ve nefes sesi)", listOf(72.0, 96.0), 0.3, InsanSesi.Ayar(nefes = 0.35)),
        Senaryo("uzun-dusus", "uzun notada 20 c perde düşüşü ve %40 ses azalması", listOf(60.0, 72.0), 0.1, InsanSesi.Ayar(dususCent = 20.0)),
    )

    /** Tohum sayısı (parti × senaryo başına melodi); KABUL_TOHUM ile artırılabilir. */
    private val tohumSayisi = System.getenv("KABUL_TOHUM")?.toIntOrNull() ?: 2
    /** İlk tohum (dışarıda tutulan yarı için 10). */
    private val tohumBas = System.getenv("KABUL_TOHUM_BAS")?.toIntOrNull() ?: 0
    /** Ürün puanlama ayarı; deney bayrakları ortam değişkeniyle (KABUL_AYAR=k107-kapali|k107-acik). */
    private val puanAyari = ScoringSettings.toleransla(25.0).let { a ->
        when (System.getenv("KABUL_AYAR")) { "k107-kapali" -> a.copy(kisaUyeAyri = false); "k107-acik" -> a.copy(kisaUyeAyri = true)
            "k114-kapali" -> a.copy(uzunAyri = false); "k114-acik" -> a.copy(uzunAyri = true); else -> a }
    }

    init { System.getenv("KABUL_PENCERE")?.let { KapiPartiUyumu.PENCERE_GENIS = it == "1" } } // K-132 karşılaştırması
    /** Söyle sonrası ölçüm ayarı: ürün; KABUL_KAPI=kapali kapısız, KABUL_UYUM=0 K-124 parti uyumu kapalı (karşılaştırma). */
    private val x2Ayari = X2Ayar.URUN.let { a -> if (System.getenv("KABUL_KAPI") == "kapali") a.copy(kapiAcik = false) else a }
        .let { a -> if (System.getenv("KABUL_UYUM") == "0") a.copy(partiUyumu = false) else a }
        .let { a -> when (System.getenv("KABUL_DUZEY")) { "1" -> a.copy(duzeyDengele = true); "0" -> a.copy(duzeyDengele = false); else -> a } }

    private val bp by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun zses(x: FloatArray, sr: Int): ZamanliSes {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return zs
    }

    /** Ürün zinciri: kayıttan ölçüm (perde kaynağı + kapı), oktav kararı, puan. */
    /**
     * K-132 (ölçüm): Bluetooth kulaklık mikrofonu bandı. KABUL_BANT="300-3400" (SCO dar bant) ya da "100-7000" (geniş bant):
     * kayıt bu banda 4. derece Butterworth ile süzülür. Yalnız ölçüm için; varsayılan süzgeç yok.
     */
    private val bant: Pair<Double, Double>? = System.getenv("KABUL_BANT")?.split("-")?.let { it[0].toDouble() to it[1].toDouble() }
    private fun biquad(a: FloatArray, fc: Double, yuksek: Boolean): FloatArray {
        val w = 2 * kotlin.math.PI * fc / InsanSesi.SR; val al = kotlin.math.sin(w) / (2 * 0.7071067811865476); val cw = kotlin.math.cos(w)
        val b0 = if (yuksek) (1 + cw) / 2 else (1 - cw) / 2; val b1 = if (yuksek) -(1 + cw) else 1 - cw; val b2 = b0
        val a0 = 1 + al; val a1 = -2 * cw; val a2 = 1 - al
        val o = FloatArray(a.size); var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
        for (i in a.indices) { val x = a[i].toDouble(); val y = (b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0; o[i] = y.toFloat(); x2 = x1; x1 = x; y2 = y1; y1 = y }
        return o
    }

    /** K-132 teşhis: son puanlamanın kareleri (KABUL_GRI2). */
    private var sonKareler: List<PitchSample> = emptyList()

    private fun puanla(e: InsanSoyleyici.Eser, x0: FloatArray): PerformanceReport {
        val x = bant?.let { (alt, ust) -> biquad(biquad(biquad(biquad(x0, alt, true), alt, true), ust, false), ust, false) } ?: x0
        val zs = zses(x, InsanSesi.SR)
        val olcum = SoyleSonrasiOlcum.olc(zs, e.line, emptyList(), SiniflandiriciKapi.siniflandirici, x2Ayari)
        val kl = OktavKanitlayici(bp, zs)
        val kareler = SoyleSonrasiOlcum.oktavla(olcum, e.line, emptyList(), kl::kanit).kareler
        sonKareler = kareler
        return SoyleSonrasiOlcum.puanla(e.line, e.measures, kareler, puanAyari, 0.0, e.measures.last().endSec)
    }

    /** Teşhis (KABUL_TESHIS=1 ile; ölçüt değil): gri notaların neden kodları, kapı açık/kapalı ve oktav adımı karşılaştırması. */
    @Test
    fun teshis() {
        if (System.getenv("KABUL_TESHIS") == null) return
        val kapisiz = X2Ayar.URUN.copy(kapiAcik = false)
        for (s in senaryolar.take(1)) for (p in partiler) for (t in 0 until 1) {
            val seed = t * 101 + p.enAlt
            val e = InsanSoyleyici.melodi(seed, s.tempolar[t % s.tempolar.size], kisaOran = s.kisaOran, enAlt = p.enAlt, enUst = p.enUst)
            val x = InsanSesi.soyle(e, seed, s.ayar.copy(tini = p.tini))
            println("TESHIS ${p.ad} tepe=%.3f rms=%.3f".format(x.maxOf { kotlin.math.abs(it) }, kotlin.math.sqrt(x.sumOf { (it * it).toDouble() } / x.size)))
            val zs = zses(x, InsanSesi.SR)
            for ((ad, ayar) in listOf("urun" to X2Ayar.URUN, "kapisiz" to kapisiz)) {
                val olcum = SoyleSonrasiOlcum.olc(zs, e.line, emptyList(), SiniflandiriciKapi.siniflandirici, ayar)
                val kl = OktavKanitlayici(bp, zs)
                val ok = SoyleSonrasiOlcum.oktavla(olcum, e.line, emptyList(), kl::kanit)
                for ((ad2, kareler) in listOf("oktavsiz" to olcum, "oktavli" to ok.kareler)) {
                    val r = SoyleSonrasiOlcum.puanla(e.line, e.measures, kareler, puanAyari, 0.0, e.measures.last().endSec)
                    val neden = r.notes.groupingBy { it.neden?.name ?: (if (it.evaluated) "deg" else "gri?") }.eachCount()
                    val sesli = olcum.count { it.midi != null }
                    val sapma = r.notes.mapNotNull { it.medyanSapma }.let { l -> if (l.isEmpty()) 0.0 else l.sorted()[l.size / 2] }
                    println("TESHIS ${s.ad} ${p.ad} $ad/$ad2 kare=${olcum.size} sesli=$sesli supheli=${ok.supheli} duzeltilen=${ok.duzeltilen} medyanSapma=%.1f neden=$neden".format(sapma))
                }
            }
        }
    }

    /**
     * Kare düzeyi teşhis (KABUL_KARE=1 ile; ölçüt değil): kaçan yanlış notanın birimi, üyeleri ve her karenin seçilen
     * hedefe sapması. KABUL_SENARYO, KABUL_TOHUM_BAS ve KABUL_TOHUM ile aynı kümeler.
     */
    @Test
    fun kareTeshisi() {
        if (System.getenv("KABUL_KARE") == null) return
        for (s in senaryolar) {
            if (System.getenv("KABUL_SENARYO")?.let { s.ad !in it.split(",") } == true) continue
            for (p in partiler) for (tohum in tohumBas until tohumBas + tohumSayisi) {
                val seed = tohum * 101 + p.enAlt
                val e = InsanSoyleyici.melodi(seed, s.tempolar[tohum % s.tempolar.size], kisaOran = s.kisaOran, enAlt = p.enAlt, enUst = p.enUst)
                val n = e.line.notes
                val hatali = hataliNotalar(n, seed)
                val x = InsanSesi.soyle(e, seed, s.ayar.copy(tini = p.tini), hatali)
                val zs = zses(x, InsanSesi.SR)
                val olcum = SoyleSonrasiOlcum.olc(zs, e.line, emptyList(), SiniflandiriciKapi.siniflandirici, if (System.getenv("KABUL_KAPI") == "kapali") X2Ayar.URUN.copy(kapiAcik = false) else X2Ayar.URUN)
                val kl = OktavKanitlayici(bp, zs)
                val kareler = SoyleSonrasiOlcum.oktavla(olcum, e.line, emptyList(), kl::kanit).kareler.sortedBy { it.timeSec }
                val tanilar = ArrayList<BirimTani>()
                val r = Scorer.evaluate(e.line, e.measures, kareler, puanAyari, 0.0, e.measures.last().endSec) { tanilar += it }
                val sonuc = r.notes.associateBy { it.note }
                for ((k, sapma) in hatali) {
                    if (kirmizi(sonuc[n[k]])) continue
                    val h = sonuc[n[k]]
                    println("KARE ${p.ad} t=$tohum k=$k sapma=$sapma acc=${h?.accuracy} olculen=${h?.medyanSapma} neden=${h?.neden}")
                    for (bt in tanilar.filter { n[k] in it.notalar }) {
                        println("  birim ${bt.asama} pencere=%.3f-%.3f pay=%.3f uyeler=".format(bt.bas, bt.bit, bt.pay) +
                            bt.notalar.joinToString(" ") { "${it.midi}@%.3f+%.0f".format(it.startSec, it.durationSec * 1000) + if (it == n[k]) "*" else "" })
                        for (kt in bt.kareler) println("    %.3f midi=%s guv=%s kapi=%s secilen=%s sapma=%s rubato=%s".format(kt.t,
                            kt.midi?.let { "%.2f".format(it) }, kt.guvenilir, kt.kapandi, kt.secilen?.midi, kt.sapma?.let { "%.0f".format(it) }, kt.rubato))
                    }
                }
            }
        }
    }

    /** Yanlış söyleyiş: 4 nota (≥ 200 ms, komşusu yanlış değil, komşularından farklı perdede) ±100 ya da ±200 c. */
    private fun hataliNotalar(n: List<Note>, seed: Int): Map<Int, Double> {
        val rr = Random(seed + 1000)
        val hatali = LinkedHashMap<Int, Double>()
        var deneme = 0
        while (hatali.size < 4 && deneme++ < 500) {
            val k = rr.nextInt(1, n.size - 1)
            if (n[k].durationSec >= 0.2 && (k - 1) !in hatali && (k + 1) !in hatali && k !in hatali &&
                n[k - 1].midi != n[k].midi && n[k + 1].midi != n[k].midi)
                hatali[k] = (if (rr.nextBoolean()) 1.0 else -1.0) * (if (rr.nextDouble() < 0.7) 100.0 else 200.0)
        }
        return hatali
    }

    private fun kirmizi(r: NoteResult?) = r != null && r.evaluated && r.accuracy < 0.5

    private fun olc(s: Senaryo, p: Parti, tohum: Int): Sayac {
        val c = Sayac()
        val seed = tohum * 101 + p.enAlt
        val e = InsanSoyleyici.melodi(seed, s.tempolar[tohum % s.tempolar.size], kisaOran = s.kisaOran, enAlt = p.enAlt, enUst = p.enUst)
        val n = e.line.notes
        val dogruR = puanla(e, InsanSesi.soyle(e, seed, s.ayar.copy(tini = p.tini)))
        c.kayit++; if (!dogruR.puanGosterilir) c.puanYok++
        c.kapiNota += dogruR.kapiDegerlendirilemeyenOran * n.size
        val dogru = dogruR.notes.associateBy { it.note }
        for (note in n) {
            val r = dogru[note]
            c.nota++
            when { r == null || !r.evaluated -> c.gri++; r.accuracy < 0.5 -> c.kirmizi++; else -> c.dogru++ }
            if (System.getenv("KABUL_GRI") != null && (r == null || !r.evaluated)) println("GRI ${s.ad} ${p.ad} t=$tohum neden=${r?.neden} sure=${"%.0f".format(note.durationSec * 1000)}ms")
            if (System.getenv("KABUL_GRI2") != null && (r == null || !r.evaluated)) println("  kareler: " + sonKareler.filter { it.timeSec >= note.startSec && it.timeSec < note.endSec }
                .joinToString(" ") { "%.2f:%s%s%s".format(it.timeSec, it.midi?.let { m -> "%.0f".format((m - note.midi) * 100) } ?: "-", if (it.kapandi) "K" else "", it.kapiOncesi?.midi?.let { m -> "(%.0f)".format((m - note.midi) * 100) } ?: "") })
        }
        val hatali = hataliNotalar(n, seed)
        val yanlis = puanla(e, InsanSesi.soyle(e, seed, s.ayar.copy(tini = p.tini), hatali)).notes.associateBy { it.note }
        for ((k, _) in hatali) {
            c.hata++
            if (kirmizi(yanlis[n[k]])) c.yakalanan++
            else if (System.getenv("KABUL_TESHIS") != null) {
                val h = yanlis[n[k]]
                println("KACAN ${s.ad} ${p.ad} t=$tohum k=$k sapma=${hatali[k]} sure=${"%.0f".format(n[k].durationSec * 1000)}ms once=${"%.0f".format(n[k - 1].durationSec * 1000)} sonra=${"%.0f".format(n[k + 1].durationSec * 1000)} deg=${h?.evaluated} acc=${h?.accuracy?.let { "%.2f".format(it) }} olculen=${h?.medyanSapma?.let { "%.0f".format(it) }} grup=${h?.grup} kisa=${h?.kisaBirim} neden=${h?.neden} midi=${(k - 3..k + 3).filter { it in n.indices }.joinToString(",") { "${n[it].midi}" + if (it == k) "*" else "" }} bas=${"%.3f".format(n[k].startSec)}")
            }
            for (j in listOf(k - 1, k + 1)) {
                if (j in hatali || kirmizi(dogru[n[j]])) continue
                c.komsu++
                if (kirmizi(yanlis[n[j]])) {
                    c.tasan++
                    if (System.getenv("KABUL_TESHIS") != null) {
                        val a = yanlis[n[j]]!!; val h = yanlis[n[k]]; val d = dogru[n[j]]
                        println("TASMA ${s.ad} ${p.ad} hata=$k(${"%.0f".format(n[k].durationSec * 1000)}ms grup=${h?.grup} ${h?.neden}) komsu=$j(${"%.0f".format(n[j].durationSec * 1000)}ms grup=${a.grup} kisa=${a.kisaBirim} sapma=${a.medyanSapma?.let { "%.0f".format(it) }} dogruSapma=${d?.medyanSapma?.let { "%.0f".format(it) }} ${a.neden})")
                    }
                }
            }
        }
        return c
    }

    @Test
    fun kabulOlcumu() {
        val basla = System.nanoTime()
        val satirlar = ArrayList<String>()
        val toplam = Sayac()
        val senaryoSonuc = LinkedHashMap<String, Sayac>()
        val partiSonuc = LinkedHashMap<String, Sayac>()
        for (s in senaryolar + if (System.getenv("KABUL_EK") != null) ekSenaryolar else emptyList()) {
            if (System.getenv("KABUL_SENARYO")?.let { s.ad !in it.split(",") } == true) continue
            val ss = Sayac()
            for (p in partiler) {
                val ps = Sayac()
                for (t in tohumBas until tohumBas + tohumSayisi) ps.ekle(olc(s, p, t))
                ss.ekle(ps)
                partiSonuc.getOrPut(p.ad) { Sayac() }.ekle(ps)
                satirlar += "| ${s.ad} | ${p.ad} | ${ps.nota} | ${yuzde(ps.kabul)} | ${yuzde(ps.griOran)} | ${yuzde(ps.haksiz)} | ${ps.hata} | ${yuzde(ps.yakalama)} | ${yuzde(ps.tasma)} |"
            }
            senaryoSonuc[s.ad] = ss
            toplam.ekle(ss)
        }
        val sureSn = (System.nanoTime() - basla) / 1e9
        val rapor = rapor(toplam, senaryoSonuc, partiSonuc, satirlar, sureSn)
        println(rapor)
        File("build/puanlama-kabul.md").apply { parentFile.mkdirs() }.writeText(rapor)
        System.getenv("GITHUB_STEP_SUMMARY")?.let { File(it).appendText(rapor + "\n") }
        println("KABUL toplam kabul=%.4f gri=%.4f yakalama=%.4f tasma=%.4f".format(toplam.kabul, toplam.griOran, toplam.yakalama, toplam.tasma))
        for ((ad, ss) in senaryoSonuc) println("KABUL $ad kabul=%.4f gri=%.4f yakalama=%.4f tasma=%.4f puanYok=%d/%d kapiGri=%.4f".format(ss.kabul, ss.griOran, ss.yakalama, ss.tasma,
            ss.puanYok, ss.kayit, ss.kapiNota / maxOf(1, ss.nota)))
        for ((ad, ps) in partiSonuc) println("KABUL parti=$ad kabul=%.4f gri=%.4f yakalama=%.4f tasma=%.4f".format(ps.kabul, ps.griOran, ps.yakalama, ps.tasma))

        // Gerileme denetimi: yalnız varsayılan tohum sayısında (taban çizgisi o kümede ölçüldü)
        if (tohumSayisi == 2 && tohumBas == 0) {
            assertTrue(toplam.kabul >= GERILEME.kabul, "doğru kabul geriledi: ${yuzde(toplam.kabul)} < ${yuzde(GERILEME.kabul)}")
            assertTrue(toplam.yakalama >= GERILEME.yakalama, "yakalama geriledi: ${yuzde(toplam.yakalama)} < ${yuzde(GERILEME.yakalama)}")
            assertTrue(toplam.tasma <= GERILEME.tasma, "taşma geriledi: ${yuzde(toplam.tasma)} > ${yuzde(GERILEME.tasma)}")
        }
    }

    private fun rapor(t: Sayac, sen: Map<String, Sayac>, par: Map<String, Sayac>, satirlar: List<String>, sureSn: Double): String = buildString {
        fun durum(ok: Boolean) = if (ok) "tuttu" else "TUTMADI"
        appendLine("## Puanlama kabul ölçümü (sentetik insan sesi, ürün zinciri, ±25 c)")
        appendLine()
        appendLine("| Ölçüt | Değer | Hedef | Durum |")
        appendLine("|---|---|---|---|")
        appendLine("| Doğru söylenen nota doğru sayılıyor (gri başarı sayılmaz) | ${yuzde(t.kabul)} | ≥ %95 | ${durum(t.kabul >= 0.95)} |")
        appendLine("| Yanlış nota (yarım ses ve üstü) yakalanıyor | ${yuzde(t.yakalama)} | ≥ %90 | ${durum(t.yakalama >= 0.90)} |")
        appendLine("| Kırmızının doğru komşu notaya taşması | ${yuzde(t.tasma)} | ≤ %5 | ${durum(t.tasma <= 0.05)} |")
        appendLine("| Değerlendirilemeyen (gri) doğru nota | ${yuzde(t.griOran)} | (bilgi) | |")
        appendLine()
        appendLine("Senaryo başına: " + sen.entries.joinToString("; ") { (a, s) -> "$a kabul ${yuzde(s.kabul)}, yakalama ${yuzde(s.yakalama)}, taşma ${yuzde(s.tasma)}" })
        appendLine()
        appendLine("Parti başına: " + par.entries.joinToString("; ") { (a, s) -> "$a kabul ${yuzde(s.kabul)}, yakalama ${yuzde(s.yakalama)}, taşma ${yuzde(s.tasma)}" })
        appendLine()
        appendLine("| Senaryo | Parti | Nota | Doğru kabul | Gri | Haksız kırmızı | Yanlış nota | Yakalama | Taşma |")
        appendLine("|---|---|---|---|---|---|---|---|---|")
        satirlar.forEach { appendLine(it) }
        appendLine()
        appendLine("Senaryolar: " + senaryolar.joinToString("; ") { "${it.ad}: ${it.aciklama}" } + ". Tohum: $tohumBas–${tohumBas + tohumSayisi - 1}. Süre %.0f sn.".format(sureSn))
    }

    private class Taban(val kabul: Double, val yakalama: Double, val tasma: Double)

    companion object {
        /**
         * Gerileme taban çizgisi: K-107 sonrası varsayılan 2 tohumda ölçülen kabul %98,1, yakalama %96,9, taşma %0,8
         * (docs/olcumler/puanlama-kabul.md); K-114 yakalamayı %97,9'a çıkardı, taban 0,958 → 0,969; kabul ve yakalamada 1 puan, taşmada 0,7 puan pay. Ölçüm belirlenimcidir
         * (sabit tohum); pay yalnız platformlar arası kayan nokta farkı içindir. Yalnız iyileşmeyle yükseltilir.
         */
        private val GERILEME = Taban(kabul = 0.97, yakalama = 0.969, tasma = 0.015)
        private fun oran(a: Int, b: Int) = if (b == 0) Double.NaN else a.toDouble() / b
        private fun yuzde(v: Double) = if (v.isNaN()) "-" else "%%%.1f".format(v * 100).replace('.', ',')
    }
}
