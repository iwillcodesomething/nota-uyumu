package com.notauyumu.core

import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow

/**
 * Ek görev 3 §5: puanlamanın gerçek kayıtlarla doğrulanması. Yerel; GERCEK_SES=1 ve GercekSesTest önbellekleri gerekir.
 *
 * Parti kayıtları "doğru söylenmiş" referans sayılır. Yalnız tek partili ve notada olmayan ses içermeyen kayıtlar
 * kullanılır (çok sesli kayıtta tek sesli perde izleyici öbür partileri de duyar; o durum hoparlör deneyinin
 * konusudur). Kayıt, uygulamanın puanlama zinciriyle (PitchTracker → Scorer) "korist söylüyormuş gibi" puanlanır.
 *
 * 1) Haksız ceza: hedef ≥ 95 puan. Ceza alan notalar nedenine göre sınıflanır: kayıt notadan farklı (kayıtta yazılan
 *    perde duyulmuyor: OMR hatası ya da yorum), portamento (sapma yalnız notanın başında), vibrato (geniş salınım),
 *    akort kayması (medyan sapma 35–70 cent), kısa/ünsüz (sesli kısım az), diğer.
 * 2) Yanlışı doğru sayma: notaların bir kısmında kaydın kendisi bölgesel olarak perde kaydırılır (WSOLA ile süre
 *    korunarak): ±50 cent (sınır), ±100 cent (yarım ses), +300 cent (yanlış nota), ±1200 (oktav). Hedef: hatalı
 *    notaların ≥ %99'u yanlış sayılsın. Oktav, ürünün kuralı gereği (Scoring.forgiveOctave) ayrıca raporlanır.
 */
class GercekPuanTest {
    private val sr = BasicPitch.SAMPLE_RATE

    @Test
    fun gercekKayitlarlaPuanlama() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val sonuc = ArrayList<Map<String, Any?>>()
        val tumHatalar = HashMap<String, IntArray>() // tür → [yakalanan, toplam]
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (System.getenv("GERCEK_KAYIT")?.split(',')?.contains(ad) == false) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            if (o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) {
                println("PUAN $ad atlandı: ${o.tur.ad}, notada olmayan ses %${(o.aciklanmayan * 100).toInt()}"); continue
            }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ayar = ScoringSettings()
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val bas = o.eser.measures.first().startSec; val bit = o.eser.measures.last().endSec
            val rap = Scorer.evaluate(line, o.eser.measures, olc(ses), ayar, bas, bit)
            // Ceza alan notalar ve nedenleri
            val ipucu = ScoreAligner.noteHints(o.eser, act).getValue(line.id)
            val ornek = olc(ses)
            val nedenler = HashMap<String, Int>()
            rap.notes.filter { it.evaluated && it.accuracy < 0.5 }.forEach { nr ->
                val i = line.notes.indexOf(nr.note)
                val s = ornek.filter { it.timeSec >= nr.note.startSec && it.timeSec < nr.note.endSec && it.midi != null }.map { (it.midi!! - nr.note.midi) * 100 }
                val neden = when {
                    i >= 0 && ipucu[i].support < ScoreAligner.SUPPORT_OK -> "kayıt notadan farklı"
                    s.size < 3 -> "kısa/ünsüz"
                    s.drop(s.size / 3).let { r -> r.isNotEmpty() && r.sorted()[r.size / 2].let { abs(it) } < 35 } -> "portamento"
                    s.sorted().let { v -> v[v.size * 9 / 10] - v[v.size / 10] } > 120 -> "vibrato"
                    abs(s.sorted()[s.size / 2]) in 35.0..70.0 -> "akort kayması"
                    else -> "diğer"
                }
                nedenler[neden] = (nedenler[neden] ?: 0) + 1
                if (System.getenv("PUAN_DETAY") == "1") {
                    val med = s.sorted().getOrNull(s.size / 2)
                    val olc = o.eser.measures[nr.note.measureIndex - 1]
                    val orta = (nr.note.startSec + nr.note.endSec) / 2
                    val obur = o.eser.lines.filter { it.id != line.id }.flatMap { l -> l.notes.filter { it.startSec <= orta && it.endSec > orta }.map { "${l.name.take(4)}:${Pitch.name(it.midi)}" } }
                    println("PUANDETAY ${ad.take(14)} ölçü ${olc.label} (${nr.note.measureIndex}) t=%.2f yazılı=${Pitch.name(nr.note.midi)} ölçülen=${med?.let { "%+.0f c".format(it) } ?: "-"} sesli=%.2f doğru=%.2f neden=$neden öbür=$obur".format(nr.note.startSec, nr.voicedRatio, nr.accuracy))
                }
            }
            println("PUAN $ad (${line.name}): ${"%.1f".format(rap.overall * 100)} puan, ${rap.notes.size} nota, ceza alan ${nedenler.values.sum()}: $nedenler")
            // §3.4: "orijinal tempo" uçtan uca: kayıt perde korunarak yavaşlatılır, nota (kayan şerit, sentez, puanlama aynı
            // zaman haritasını kullanır) aynı oranla ölçeklenir; puan değişmemeli
            val tempolar = listOf(70, 50).associateWith { pct ->
                val yavas = TimeStretch.stretch(ses, sr, pct / 100.0)
                val olcekli = o.eser.scaled(pct / 100.0)
                val l2 = olcekli.lines.first { it.id == line.id }
                Scorer.evaluate(l2, olcekli.measures, olc(yavas), ayar, bas * 100 / pct, bit * 100 / pct).overall * 100
            }
            println("PUAN $ad orijinal tempo: %100 ${"%.1f".format(rap.overall * 100)}, " + tempolar.entries.joinToString { "%${it.key} ${"%.1f".format(it.value)}" })
            // Hata enjeksiyonu
            val rnd = Random(ad.hashCode().toLong())
            val turler = listOf("+50" to 50.0, "-50" to -50.0, "+100" to 100.0, "-100" to -100.0, "+300" to 300.0, "oktav" to 0.0)
            val yakalama = LinkedHashMap<String, IntArray>()
            val adaylar = rap.notes.filter { it.evaluated && it.accuracy >= 0.5 && it.note.durationSec >= 0.25 }.map { it.note }
            for ((tad, cent0) in turler) {
                val secilen = adaylar.shuffled(rnd).take(minOf(40, adaylar.size))
                // Birbirine değmeyen notalara 4'er gruplar hâlinde uygula (bir kayıtta çok sayıda bölge)
                val gruplar = secilen.chunked(8)
                for (g in gruplar) {
                    val y = ses.copyOf()
                    for (n in g) {
                        val cent = if (tad == "oktav") (if (n.midi >= 60) -1200.0 else 1200.0) else cent0
                        kaydir(y, n.startSec, n.endSec, cent)
                    }
                    val r2 = Scorer.evaluate(line, o.eser.measures, olc(y), ayar, bas, bit)
                    val r3 = if (tad == "oktav") Scorer.evaluate(line, o.eser.measures, olc(y), ayar.copy(forgiveOctave = false), bas, bit) else null
                    for (n in g) {
                        val nr = r2.notes.firstOrNull { it.note == n } ?: continue
                        if (!nr.evaluated) continue
                        val a = yakalama.getOrPut(tad) { IntArray(3) }
                        a[1]++
                        if (nr.accuracy < 0.5) a[0]++
                        if (r3 != null && (r3.notes.firstOrNull { it.note == n }?.accuracy ?: 1.0) < 0.5) a[2]++
                    }
                }
            }
            yakalama.forEach { (t, a) -> tumHatalar.getOrPut(t) { IntArray(3) }.let { b -> for (i in 0..2) b[i] += a[i] } }
            println("PUAN $ad hata yakalama: " + yakalama.entries.joinToString { (t, a) -> "$t ${a[0]}/${a[1]}" + if (t == "oktav") " (oktav affı kapalıyken ${a[2]}/${a[1]})" else "" })
            sonuc += linkedMapOf("kayit" to ad, "eser" to eserAd, "parti" to line.name, "puan" to rap.overall * 100, "nota" to rap.notes.size, "tempolar" to tempolar,
                "cezaNedenleri" to nedenler, "yakalama" to yakalama.mapValues { it.value.toList() })
        }
        println("PUAN TOPLU yakalama: " + tumHatalar.entries.joinToString { (t, a) -> "$t ${a[0]}/${a[1]} (%${"%.1f".format(100.0 * a[0] / maxOf(1, a[1]))})" })
        File(ozel, "cikti/puan-gercek.json").writeText(Json.write(mapOf("kayitlar" to sonuc, "toplu" to tumHatalar.mapValues { it.value.toList() })))
    }

    /** Uygulamanın perde ölçümü (Android ile aynı ayarlar). */
    private fun olc(x: FloatArray): List<PitchSample> {
        val ayar = System.getenv("YIN_AYAR")?.split(',')?.map { it.toInt() }
        val guven = System.getenv("YIN_GUVEN")?.toDoubleOrNull() ?: 0.75
        val pt = if (ayar != null) PitchTracker(sr, ayar[0], ayar[1], ayar[2], guven) else PitchTracker(sr, guven = guven)
        val o = pt.push(x)
        return List(o.size / 2) { i -> PitchSample((o[2 * i] - pt.windowSec * sr / 2) / sr, o[2 * i + 1].takeIf { !it.isNaN() }) }
    }

    /** [t0, t1) bölgesini süresini koruyarak [cent] kaydırır (WSOLA + yeniden örnekleme), kenarlar 15 ms geçişli. */
    private fun kaydir(x: FloatArray, t0: Double, t1: Double, cent: Double) {
        val s0 = (t0 * sr).toInt().coerceIn(0, x.size); val s1 = (t1 * sr).toInt().coerceIn(s0, x.size)
        if (s1 - s0 < sr / 20) return
        val pay = (0.05 * sr).toInt()
        val a = maxOf(0, s0 - pay); val b = minOf(x.size, s1 + pay)
        val seg = x.copyOfRange(a, b)
        val r = 2.0.pow(cent / 1200)
        val uzun = TimeStretch.stretch(seg, sr, 1 / r) // r kat uzun
        val gecis = (0.015 * sr).toInt()
        for (i in s0 until s1) {
            val j = (i - a) * r
            val j0 = j.toInt(); val f = j - j0
            val v = if (j0 + 1 < uzun.size) uzun[j0].toDouble() * (1 - f) + uzun[j0 + 1].toDouble() * f else 0.0
            val w = minOf(1.0, (i - s0).toDouble() / gecis, (s1 - 1 - i).toDouble() / gecis)
            x[i] = (x[i] * (1 - w) + v * w).toFloat()
        }
    }
}
