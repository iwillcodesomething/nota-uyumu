package com.notauyumu.core

import com.notauyumu.core.kulliyat.SiniflandiriciKapi
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.random.Random
import kotlin.test.Test

/**
 * V3 ölçümü (GIRIS_OLCUM=1 ile; ön-kayıt docs/olcumler/v3-giris-onkayit.md). Sentetik insan sesi ([InsanSesi]: kayıt boyu
 * sabit ±40 ms gecikme telafisi hatası, vibrato, oda gürültüsü; GIRIS_JITTER ile her notaya ek başlangıç sapması) ürünün Söyle sonrası
 * zincirinden (SwiftF0 + kapı + oktav kararı) geçer; kareler [GirisZamanlamasi]'na verilir. Girişlerin söylenen anı
 * bilinir: söylenen eserde giriş notası δ kadar kaydırılır (sonu aynı kalır), ölçüm yazılı esere göre yapılır.
 *
 * Koşullar: "dogru" (her girişte δ ∈ U(−80, +80) ms), "karisik" (girişlerin %35'inde δ = ±250 ms, ötekiler doğru),
 * "hep-gec" (bütün girişler +250 ms ± 30). Tohumlar GIRIS_TOHUM_BAS (varsayılan 0) ve GIRIS_TOHUM (varsayılan 3).
 * GIRIS_SOZ=0.3: sözlü söyleyiş (hece başında ünsüz). Test ölçütle düşmez; sonuç rapor edilir.
 */
class GirisZamanlamasiOlcumTest {
    private class Parti(val ad: String, val enAlt: Int, val enUst: Int, val tini: Double)
    private val partiler = listOf(Parti("Soprano", 60, 79, 1.22), Parti("Alto", 55, 74, 1.13), Parti("Tenor", 48, 67, 1.0), Parti("Bas", 40, 60, 0.92))
    private val tohumBas = System.getenv("GIRIS_TOHUM_BAS")?.toIntOrNull() ?: 0
    private val tohumSayisi = System.getenv("GIRIS_TOHUM")?.toIntOrNull() ?: 3
    private val soz = System.getenv("GIRIS_SOZ")?.toDoubleOrNull() ?: 0.0
    /** InsanSesi'nin her notaya eklediği başlangıç sapması (σ); girişin doğal oynaması zaten δ'da: varsayılan 0. */
    private val jitter = System.getenv("GIRIS_JITTER")?.toDoubleOrNull() ?: 0.0
    private val ayar = GirisZamanlamasi.URUN.let { a ->
        a.copy(esikSn = System.getenv("GIRIS_ESIK")?.toDoubleOrNull() ?: a.esikSn, yanlilikSn = System.getenv("GIRIS_YANLILIK")?.toDoubleOrNull() ?: a.yanlilikSn,
            goreli = System.getenv("GIRIS_GORELI")?.let { it == "1" } ?: a.goreli, guvensizKabul = System.getenv("GIRIS_GUVENSIZ")?.let { it == "1" } ?: a.guvensizKabul,
            kapiOncesiGeri = System.getenv("GIRIS_GERI")?.let { it == "1" } ?: a.kapiOncesiGeri)
    }

    private val bp by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    /** Cümleli melodi: 3–6 notalık cümleler, aralarında 1,5–3 vuruş sus; basamaklı perde. */
    private fun cumleli(seed: Int, tempo: Double, enAlt: Int, enUst: Int, olcuSayisi: Int = 16): InsanSoyleyici.Eser {
        val r = Random(seed)
        val vurus = 60.0 / tempo
        val notes = ArrayList<Note>()
        var midi = (enAlt + enUst) / 2
        var b = 0.5
        var g = 0
        val toplam = olcuSayisi * 4.0
        while (b < toplam - 4) {
            val adet = 3 + r.nextInt(4)
            for (k in 0 until adet) {
                val d = listOf(0.5, 1.0, 1.0, 1.5, 2.0)[r.nextInt(5)]
                if (b + d > toplam) break
                val adim = when (r.nextInt(10)) { in 0..3 -> 1; in 4..6 -> 2; 7 -> 0; 8 -> 3; else -> 5 }
                midi = (midi + (if (r.nextBoolean()) 1 else -1) * adim).coerceIn(enAlt, enUst)
                notes += Note(midi, b * vurus, d * vurus, (b / 4).toInt() + 1, null, g++)
                b += d
            }
            b += listOf(1.5, 2.0, 2.5, 3.0)[r.nextInt(4)]
        }
        val measures = (0 until olcuSayisi).map { m -> val s = m * 4 * vurus; Measure(m + 1, "${m + 1}", s, s + 4 * vurus, (0 until 4).map { s + it * vurus }, 4.0) }
        return InsanSoyleyici.Eser(VoiceLine("p", "Parti", "Parti", notes), measures, tempo)
    }

    private fun zses(x: FloatArray, sr: Int): ZamanliSes {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return zs
    }

    private class Sayac {
        var giris = 0; var olculen = 0; var uyari = 0
        var kaydirilan = 0; var yakalanan = 0; var kaydirilmayan = 0; var haksiz = 0
        var kayit = 0; var genelDogruYon = 0; var genelYanlis = 0
        val sapmalar = ArrayList<Double>()
    }

    @Test
    fun girisZamanlamasiOlcumu() {
        assumeTrue("GIRIS_OLCUM=1 ile çalışır (ağır ölçüm)", System.getenv("GIRIS_OLCUM") == "1")
        val kosullar = listOf("dogru", "karisik", "hep-gec")
        val sayac = kosullar.associateWith { Sayac() }
        val partiSayac = partiler.associateWith { Sayac() }
        for (tohum in tohumBas until tohumBas + tohumSayisi) for (p in partiler) for (kosul in kosullar) {
            val seed = tohum * 101 + p.enAlt
            val e = cumleli(seed, listOf(72.0, 84.0, 96.0)[tohum % 3], p.enAlt, p.enUst)
            val girisler = GirisZamanlamasi.girisNotalari(e.line.notes, 0.0, e.measures.last().endSec, ayar).toSet()
            val r = Random(seed * 31 + kosul.hashCode())
            val kayma = HashMap<Note, Double>()
            for (n in girisler) {
                val d = when (kosul) {
                    "dogru" -> r.nextDouble(-0.08, 0.08)
                    "karisik" -> if (r.nextDouble() < 0.35) (if (r.nextBoolean()) 0.25 else -0.25) else r.nextDouble(-0.08, 0.08)
                    else -> 0.25 + r.nextDouble(-0.03, 0.03)
                }
                kayma[n] = d
            }
            val soylenenNotalar = e.line.notes.map { n -> kayma[n]?.let { d -> n.copy(startSec = n.startSec + d, durationSec = n.durationSec - d) } ?: n }
            val soylenen = InsanSoyleyici.Eser(VoiceLine("p", "Parti", "Parti", soylenenNotalar), e.measures, e.tempo)
            val ses = InsanSesi.soyle(soylenen, seed, InsanSesi.Ayar(jitterSn = jitter, gecikmeSn = 0.04, tini = p.tini, soz = soz))
            val zs = zses(ses, InsanSesi.SR)
            val olcum = SoyleSonrasiOlcum.olc(zs, e.line, emptyList(), SiniflandiriciKapi.siniflandirici, X2Ayar.URUN)
            val kareler = SoyleSonrasiOlcum.oktavla(olcum, e.line, emptyList(), OktavKanitlayici(bp, zs)::kanit).kareler
            val oz = GirisZamanlamasi.analiz(e.line.notes, kareler, 0.0, e.measures.last().endSec, false, ayar)
            for (c in listOf(sayac.getValue(kosul), partiSayac.getValue(p))) {
                c.kayit++
                if (kosul == "hep-gec") { if (oz.genelKaymaSn != null && oz.genelKaymaSn > 0) c.genelDogruYon++ }
                else if (oz.genelKaymaSn != null) c.genelYanlis++
                for (g in oz.girisler) {
                    c.giris++
                    val d = kayma.getValue(g.nota)
                    if (g.sapmaSn != null) { c.olculen++; if (kosul == "dogru") c.sapmalar += g.sapmaSn - d }
                    val uyari = g.karar == GirisZamanlamasi.Karar.GEC || g.karar == GirisZamanlamasi.Karar.ERKEN
                    if (uyari) c.uyari++
                    val kaydirildi = kosul == "karisik" && kotlin.math.abs(d) > 0.2
                    if (kaydirildi && c === sayac.getValue(kosul) && System.getenv("GIRIS_TESHIS") != null)
                        println("TESHIS ${p.ad} t=$tohum d=%.3f sapma=%s karar=%s sure=%.2f".format(d, g.sapmaSn?.let { "%.3f".format(it) }, g.karar, g.nota.durationSec) +
                            if (g.karar == GirisZamanlamasi.Karar.ZAMANINDA) "\n   " + kareler.filter { it.timeSec >= g.nota.startSec - 0.35 && it.timeSec <= g.nota.startSec + 0.1 }.sortedBy { it.timeSec }
                                .joinToString(" ") { "%.2f:%s%s%s".format(it.timeSec - g.nota.startSec, it.midi?.let { m -> "%.0f".format((m - g.nota.midi) * 100) } ?: "-", if (it.guvenilir) "" else "G", if (it.kapandi) "K" else "") } +
                                "\n   OLCUM " + olcum.filter { it.timeSec >= g.nota.startSec - 0.35 && it.timeSec <= g.nota.startSec + 0.1 }.sortedBy { it.timeSec }
                                .joinToString(" ") { "%.2f:%s%s%s".format(it.timeSec - g.nota.startSec, it.midi?.let { m -> "%.0f".format((m - g.nota.midi) * 100) } ?: "-", if (it.guvenilir) "" else "G", if (it.kapandi) "K" else "") } else "")
                    if (kaydirildi) {
                        c.kaydirilan++
                        if ((d > 0 && g.karar == GirisZamanlamasi.Karar.GEC) || (d < 0 && g.karar == GirisZamanlamasi.Karar.ERKEN)) c.yakalanan++
                    } else {
                        c.kaydirilmayan++
                        if (uyari) c.haksiz++
                    }
                }
            }
        }
        fun y(a: Int, b: Int) = if (b == 0) "-" else "%%%.1f".format(100.0 * a / b).replace('.', ',')
        println("## V3 giriş zamanlaması ölçümü (tohum $tohumBas..${tohumBas + tohumSayisi - 1}, söz $soz, ek sapma σ $jitter, eşik ${ayar.esikSn}, yanlılık ${ayar.yanlilikSn}, göreli ${ayar.goreli}, güvensiz ${ayar.guvensizKabul}, kapı öncesi geri ${ayar.kapiOncesiGeri})")
        println("| Koşul | Kayıt | Giriş | Ölçülen | Haksız uyarı | Kaydırılan yakalama | Genel kayma |")
        println("|---|---|---|---|---|---|---|")
        for (k in kosullar) {
            val c = sayac.getValue(k)
            println("| $k | ${c.kayit} | ${c.giris} | ${y(c.olculen, c.giris)} | ${y(c.haksiz, c.kaydirilmayan)} (${c.haksiz}/${c.kaydirilmayan}) | ${y(c.yakalanan, c.kaydirilan)} (${c.yakalanan}/${c.kaydirilan}) | " +
                (if (k == "hep-gec") "doğru yönde ${c.genelDogruYon}/${c.kayit}" else "yanlış ${c.genelYanlis}/${c.kayit}") + " |")
        }
        for ((p, c) in partiSayac) println("Parti ${p.ad}: ölçülen ${y(c.olculen, c.giris)}, haksız ${y(c.haksiz, c.kaydirilmayan)}, yakalama ${y(c.yakalanan, c.kaydirilan)}")
        val s = sayac.getValue("dogru").sapmalar.sorted()
        if (s.isNotEmpty()) println("Ölçüm hatası (doğru koşul, ölçülen − söylenen): ortanca %.3f sn, %%5 %.3f, %%95 %.3f".format(s[s.size / 2], s[s.size / 20], s[s.size * 19 / 20]))
    }
}
