package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ParcaKaydi
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Ek görev 3 §6: hoparlör deneyi gerçek müzik içeriğiyle (GOREV-2-EK §2.7). Yerel; GERCEK_SES=1.
 *
 * - "Korist": gerçek bir parti kaydı (Kızılcık: Alto ya da Soprano) ve bölgesel perde kaydırmayla hata eklenmiş kopyası.
 * - Hoparlörden çalan: öbür partilerin gerçek kayıtları, ParcaKaydi ile koristin zaman eksenine gerilmiş.
 * - Telefon + oda: HoparlorDeneyi'nin hoparlör/oda modeli ve koşulları; kalibrasyon aynı odadan geçen sweep'le.
 * - Karşılaştırma: aynı korist sesinin kulaklıkla (yalnız korist, uygulamanın perde izleyicisi) kararı.
 * Ölçütler sentetik deneyle aynı: haksız ceza (kulaklıkla doğru, hoparlörle yanlış), yanlışı doğru sayma (hoparlör
 * kaynaklı), kapsama, puan farkı. Hata türleri: doğru (kaydın kendisi), +100, −100, +300 cent.
 */
class HoparlorGercekTest {
    private val sr = HoparlorDeneyi.SR

    @Test
    fun gercekKayitlarlaHoparlorDeneyi() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val eserAd = "k_z_lc_klar_oldu_mu_1"
        val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eserAd.json").readText())
        val kayitlar = mapOf("K_z_lc_k_-_Soprano.m4a" to "Soprano", "K_z_lc_k_-_Alto.m4a" to "Alto", "K_z_lc_klar_Bass_F_rat.mp3" to "Bas")
        fun parti(ad: String) = score.lines.first { it.name.startsWith(ad) }.id
        val sonuc = ArrayList<Map<String, Any?>>()
        for (koristAd in listOf("K_z_lc_k_-_Alto.m4a", "K_z_lc_k_-_Soprano.m4a")) {
            val koristParti = parti(kayitlar.getValue(koristAd))
            val koristAct = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$koristAd"))
            val o = KayitAnalizi.analiz(score, koristAct, zorlaPartiler = listOf(koristParti)) ?: continue
            val eser = o.eser
            val line = eser.lines.first { it.id == koristParti }
            val korist = GercekSesTest.coz(File(ozel, "ses/$koristAd"))
            // Öbür partiler: kendi kayıtları koristin eksenine gerilir
            val calan = FloatArray(korist.size)
            for ((ad, p) in kayitlar) {
                if (ad == koristAd) continue
                val e = ParcaKaydi.esle(eser, score, GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad")), parti(p)) ?: continue
                val g = ParcaKaydi.ger(GercekSesTest.coz(File(ozel, "ses/$ad")), sr, e)
                for (i in calan.indices) if (i < g.size) calan[i] += g[i]
            }
            val calanIdler = eser.lines.filter { it.id != koristParti && kayitlar.values.any { v -> it.name.startsWith(v) } }.map { it.id }.toSet()
            val calanOlaylar = eser.lines.filter { it.id in calanIdler }.flatMap { l -> l.notes.map { SynthEvent(it.startSec, it.durationSec, it.midi, SoundKind.OTHER) } }
            val calanEser = eser.copy(lines = eser.lines.filter { it.id == koristParti || it.id in calanIdler })
            // Hata planı: notaların ~%40'ı hatalı (dört tür eşit)
            val rnd = Random(7)
            val turler = listOf(0.0, 100.0, -100.0, 300.0)
            val hata = line.notes.associateWith { n -> if (n.durationSec < 0.2 || rnd.nextDouble() < 0.6) 0.0 else turler[1 + rnd.nextInt(3)] }
            val soylenen = korist.copyOf()
            for ((n, c) in hata) if (c != 0.0) kaydir(soylenen, n.startSec, n.endSec, c)
            // Kulaklık (temiz) kararı
            val ayar = ScoringSettings()
            val bas = eser.measures.first().startSec; val bit = eser.measures.last().endSec
            val temiz = Scorer.evaluate(line, eser.measures, yin(soylenen), ayar, bas, bit)
            val temizKarar = temiz.notes.associate { it.note to (it.evaluated && it.accuracy >= 0.5) }
            for (k in HoparlorDeneyi.KOSULLAR) {
                val rr = Random(11)
                val h = HoparlorDeneyi.durtu(k.rt60, k.gecikme, rr)
                val yanki = Fft.evris(HoparlorDeneyi.hoparlor(calan, k.surus), h).copyOf(soylenen.size)
                val ky = rms(soylenen) / maxOf(rms(yanki), 1e-9) / 10.0.pow(k.koristYankiDb / 20)
                val gurultu = 10.0.pow(k.gurultuDb / 20)
                val d = (k.gecikme * sr).toInt()
                val mik = FloatArray(soylenen.size) { ((if (it >= d) soylenen[it - d] else 0f) + yanki[it] * ky + rr.nextGaussian() * gurultu).toFloat() }
                val (kal, _) = HoparlorDeneyi.kalibreKayitla(k, h, ky, rr)
                val deg = com.notauyumu.core.hoparlor.HoparlorDegerlendirici(sr, kal, line, calanOlaylar, 0.0, hoparlorTinisi = false)
                val ornek = ArrayList<PitchSample>()
                var i = 0
                while (i < mik.size) { val e = minOf(mik.size, i + 1024); ornek += deg.isle(mik.copyOfRange(i, e), calan.copyOfRange(i, e)); i = e }
                val rap = Scorer.evaluate(line, eser.measures, ornek, ayar, bas, bit)
                var dogruN = 0; var haksiz = 0; var yanlisN = 0; var yanlisDogru = 0; var yanlisHop = 0; var yanlisTemizYanlis = 0
                var kapsamaN = 0; var kapsamaD = 0
                for (nr in rap.notes) {
                    val c = hata[nr.note] ?: continue
                    val unison = HoparlorDeneyi.unison(calanEser, line, nr.note)
                    if (!unison) { kapsamaN++; if (nr.evaluated) kapsamaD++ }
                    if (!nr.evaluated) continue
                    val karar = nr.accuracy >= 0.5
                    if (c == 0.0) {
                        if (temizKarar[nr.note] == true) { dogruN++; if (!karar) haksiz++ }
                    } else {
                        yanlisN++; if (karar) yanlisDogru++
                        if (temizKarar[nr.note] == false) { yanlisTemizYanlis++; if (karar) yanlisHop++ }
                    }
                }
                // Aynı notalarda puan farkı
                val degNot = rap.notes.filter { it.evaluated }.map { it.note }.toSet()
                val ayni = temiz.notes.filter { it.note in degNot }
                val aw = ayni.sumOf { it.note.durationSec }
                val temizAyni = if (aw > 0) ayni.sumOf { it.accuracy * it.note.durationSec } / aw * 100 else 0.0
                val satir = linkedMapOf<String, Any?>("korist" to koristAd, "kosul" to k.ad, "puanYok" to kal.puanYok,
                    "haksiz" to haksiz.toDouble() / maxOf(1, dogruN), "dogruNota" to dogruN,
                    "yanlisDogru" to yanlisDogru.toDouble() / maxOf(1, yanlisN), "yanlisDogruHoparlor" to yanlisHop.toDouble() / maxOf(1, yanlisTemizYanlis), "yanlisNota" to yanlisN,
                    "kapsama" to kapsamaD.toDouble() / maxOf(1, kapsamaN), "puanFarki" to abs(rap.overall * 100 - temizAyni))
                println("HOPGERCEK $koristAd | ${k.ad} | haksız %.1f%% (${dogruN}) | yanlışı doğru %.1f%% (hoparlör kaynaklı %.1f%%, ${yanlisN}) | kapsama %.0f%% | puan farkı %.1f | ürün puan veriyor: ${!kal.puanYok}".format(
                    100.0 * haksiz / maxOf(1, dogruN), 100.0 * yanlisDogru / maxOf(1, yanlisN), 100.0 * yanlisHop / maxOf(1, yanlisTemizYanlis), 100.0 * kapsamaD / maxOf(1, kapsamaN), abs(rap.overall * 100 - temizAyni)))
                sonuc += satir
            }
            println("HOPGERCEK $koristAd kulaklıkla: ${"%.1f".format(temiz.overall * 100)} puan; doğru notalarda kulaklıkla doğru sayılan %${"%.0f".format(100.0 * hata.filter { it.value == 0.0 }.keys.count { temizKarar[it] == true } / maxOf(1, hata.count { it.value == 0.0 }))}")
        }
        File(ozel, "cikti/hoparlor-gercek.json").writeText(Json.write(mapOf("satirlar" to sonuc)))
    }

    private fun rms(x: FloatArray): Double { var s = 0.0; var n = 0; for (v in x) if (v != 0f) { s += v * v; n++ }; return sqrt(s / maxOf(n, 1)) }

    private fun yin(x: FloatArray): List<PitchSample> {
        val pt = PitchTracker(sr)
        val o = pt.push(x)
        return List(o.size / 2) { i -> PitchSample((o[2 * i] - pt.windowSec * sr / 2) / sr, o[2 * i + 1].takeIf { !it.isNaN() }) }
    }

    private fun kaydir(x: FloatArray, t0: Double, t1: Double, cent: Double) {
        val s0 = (t0 * sr).toInt().coerceIn(0, x.size); val s1 = (t1 * sr).toInt().coerceIn(s0, x.size)
        if (s1 - s0 < sr / 20) return
        val pay = (0.05 * sr).toInt()
        val a = maxOf(0, s0 - pay); val b = minOf(x.size, s1 + pay)
        val r = 2.0.pow(cent / 1200)
        val uzun = TimeStretch.stretch(x.copyOfRange(a, b), sr, 1 / r)
        val gecis = (0.015 * sr).toInt()
        for (i in s0 until s1) {
            val j = (i - a) * r; val j0 = j.toInt(); val f = j - j0
            val v = if (j0 + 1 < uzun.size) uzun[j0].toDouble() * (1 - f) + uzun[j0 + 1].toDouble() * f else 0.0
            val w = minOf(1.0, (i - s0).toDouble() / gecis, (s1 - 1 - i).toDouble() / gecis)
            x[i] = (x[i] * (1 - w) + v * w).toFloat()
        }
    }
}
