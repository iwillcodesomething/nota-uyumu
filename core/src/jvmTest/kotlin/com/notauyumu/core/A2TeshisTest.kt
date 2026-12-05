package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import java.util.Random
import kotlin.math.abs
import kotlin.math.pow

/**
 * Görev 7 A2 teşhisi (A2_TESHIS=1; yerel, testdata-ozel gerekir). GercekPuanTest'in hata ekleme deneyini (aynı aday
 * seçimi, aynı rastgele sıra) YALNIZ perde önbelleğinden (onbellek/perde; GercekPuanTest'in yazdığı) yeniden kurar ve
 * kaçan (kırmızı olmayan) hataları kare kare döker. Önbellekte olmayan ses ölçülmez (ağır ölçüm değil), atlanır.
 * Kaçan her birim için: ölçü, yazılı perde, temiz merkez, hatalı merkez, son ölçüm kareleri (cent), oktav kararından
 * ÖNCEKİ hedefli ölçüm kareleri (yalnız birimin çevresindeki ±1,5 sn kırpılarak) ve dalları, Basic Pitch oktav kanıtı.
 * A2_KURAL=1: kör oktav kararının ([OktavKarari.korOktav]) temiz kayıtta doğrulanmış birimlerde ve hata eklenen birimlerde etkisini sayar.
 */
class A2TeshisTest {
    private val sr = BasicPitch.SAMPLE_RATE

    @Test
    fun a2Teshis() {
        if (System.getenv("A2_TESHIS") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val secKayit = System.getenv("A2_KAYIT")?.split(',')
        val secTur = (System.getenv("A2_TUR") ?: "oktav,+100,-100,diyatonik").split(',').toSet()
        GercekSesTest.ortamAyarlari()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (secKayit != null && ad !in secKayit) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            if (o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) continue
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ayar = ScoringSettings()
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val oburNotalar = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            anahtar = "g7-olcer-1|${line.id}|null|null|null|null|null"
            val bas = o.eser.measures.first().startSec; val bit = o.eser.measures.last().endSec
            val temiz = onbellek(ses, ozel) ?: run { println("A2 $ad temiz ölçüm önbellekte yok; atlandı"); null } ?: continue
            val rap = Scorer.evaluate(line, o.eser.measures, temiz, ayar, bas, bit)
            val pdf = Hakem.pdfOku(File(ozel, "dogru/" + (GercekPuanTest.PDF_DOGRU[eserAd] ?: "-") + ".txt")).let { m -> m[Hakem.kisaltma(line.name)] ?: m[line.name.substringBefore(' ').uppercase()] } ?: continue
            val hakem = Hakem(ses, sr).siniflandir(line, o.eser.measures, pdf)
            val sinif = hakem.associate { it.nota.chordGroup to it.sinif }.toMutableMap()
            run { // GercekPuanTest'teki hakem güncellemesinin aynısı (aday seçimi aynı olsun)
                val hkg = Hakem(ses, sr); val kl = bp(ses, 0.0)
                for (nr in rap.notes.filter { it.evaluated && it.accuracy < 0.5 && sinif[it.note.chordGroup] == Hakem.Sinif.UYUYOR }) {
                    val n = nr.note; val m = nr.medyanSapma ?: continue
                    if (abs(m) < 80 || abs(m) >= 300) continue
                    val kk = kl.kanit(n.startSec, n.endSec) ?: continue
                    fun b(midi: Int) = kk.zaman.indices.filter { kk.zaman[it] >= n.startSec && kk.zaman[it] < n.endSec }.map { kk.olasilik[it][midi - 21].toDouble() }.average()
                    val komsu = b(n.midi + if (m > 0) 1 else -1); val hedef = b(n.midi)
                    val harm = hkg.harmonikSapma(n.midi, n.startSec + 0.25 * n.durationSec, n.endSec - 0.1 * n.durationSec) ?: continue
                    if (komsu > hedef && abs(harm) >= 80 && harm * m > 0) sinif[n.chordGroup] = Hakem.Sinif.KAYIT_SAPMASI
                }
            }
            fun dogrulanmis(n: Note) = sinif[n.chordGroup] == Hakem.Sinif.UYUYOR
            val rnd = Random(ad.hashCode().toLong())
            val perdeSinifi = line.notes.map { ((it.midi % 12) + 12) % 12 }.toSet()
            fun diyatonik(m: Int): Double { for (d in 1..3) if (((m + d) % 12) in perdeSinifi) return d * 100.0; return 200.0 }
            val turler = listOf("+40" to 40.0, "-40" to -40.0, "+60" to 60.0, "-60" to -60.0, "+100" to 100.0, "-100" to -100.0,
                "+200" to 200.0, "-200" to -200.0, "+300" to 300.0, "-300" to -300.0, "diyatonik" to 0.0, "oktav" to 0.0)
            val temizSapma = rap.notes.associate { it.note to (it.medyanSapma ?: 0.0) }
            fun unison(n: Note) = o.eser.lines.any { l -> l.id != line.id && l.notes.any { m ->
                minOf(m.endSec, n.endSec) - maxOf(m.startSec, n.startSec) > 0.5 * n.durationSec && (m.midi - n.midi).mod(12) == 0 } }
            val birimNotalari = rap.notes.filter { it.grup >= 0 }.groupBy { it.grup }.mapValues { (_, l) -> l.map { it.note } }
            fun birimi(n: Note): List<Note> = rap.notes.firstOrNull { it.note == n }?.grup?.takeIf { it >= 0 }?.let { birimNotalari[it] } ?: listOf(n)
            val rapRef = Scorer.evaluate(line, o.eser.measures, temiz, ayar.copy(faktorPlatoMerkez = false, faktorGuvenlik = false, faktorKontur = false), bas, bit)
            val adaylar = rapRef.notes.filter { it.evaluated && it.accuracy >= 0.999 && dogrulanmis(it.note) }
                .distinctBy { if (it.grup >= 0) -1 - it.grup else it.note.chordGroup }
                .map { it.note }.filter { n -> birimi(n).let { b -> b.all { dogrulanmis(it) } && b.last().endSec - b.first().startSec >= 0.25 } }
                .filterNot { n -> birimi(n).any { unison(it) } }
            println("A2 $ad aday ${adaylar.size}")
            if (System.getenv("A2_HAKSIZ") == "1") haksizTeshis(ad, rap, temiz, ses, ::dogrulanmis)
            if (System.getenv("A2_KURAL") == "1") kuralTemiz(ad, line, o.eser.measures, temiz, rap, ayar, bas, bit, ::dogrulanmis, ses, oburNotalar)
            for ((tad, cent0) in turler) {
                val secilen = adaylar.shuffled(rnd).take(minOf(40, adaylar.size))
                if (tad !in secTur) continue
                var kacan = 0; var toplam = 0; var kuralYakalar = 0; var kuralDegYok = 0
                for (g in secilen.chunked(8)) {
                    val y = ses.copyOf()
                    for (n in g) {
                        val cent = when (tad) { "oktav" -> if (n.midi >= 60) -1200.0 else 1200.0; "diyatonik" -> diyatonik(n.midi); else -> cent0 }
                        for (u in birimi(n)) kaydir(y, u.startSec, u.endSec, cent)
                    }
                    val ornek = onbellek(y, ozel) ?: run { println("A2 $ad $tad grup önbellekte yok; atlandı"); null } ?: continue
                    val r2 = Scorer.evaluate(line, o.eser.measures, ornek, ayar.copy(forgiveOctave = false), bas, bit)
                    val r2k = if (System.getenv("A2_KURAL") == "1") Scorer.evaluate(line, o.eser.measures, OktavKarari(line, oburNotalar, bp(y, 0.0)::kanit, korOktav = true, korEnAzKare = System.getenv("A2_KOR_KARE")?.toIntOrNull() ?: OktavKarari.KOR_EN_AZ_KARE).korDuzelt(ornek), ayar.copy(forgiveOctave = false), bas, bit) else null
                    for (n in g) {
                        val nr = r2.notes.firstOrNull { it.note == n } ?: continue
                        if (!nr.evaluated) continue
                        toplam++
                        r2k?.notes?.firstOrNull { it.note == n }?.let { q -> if (!q.evaluated) kuralDegYok++ else if (q.accuracy < 0.5) kuralYakalar++ }
                        if (nr.accuracy < 0.5) continue
                        kacan++
                        val b = birimi(n)
                        val kayma = when (tad) { "oktav" -> 1200.0; "diyatonik" -> diyatonik(n.midi); else -> cent0 }
                        val olcu = o.eser.measures.getOrNull(n.measureIndex - 1)?.label
                        println("A2KACAN $ad $tad ölçü=$olcu t=%.2f–%.2f yazılı=${b.joinToString("/") { Pitch.name(it.midi) }} birim=${b.size} temiz=%+.0f beklenen=%+.0f ölçülen=${nr.medyanSapma?.let { "%+.0f".format(it) }} puan=%.2f neden=${nr.neden} sesli=%.2f".format(
                            b.first().startSec, b.last().endSec, temizSapma[n] ?: 0.0, (temizSapma[n] ?: 0.0) + kayma, nr.accuracy, nr.voicedRatio))
                        r2k?.notes?.firstOrNull { it.note == n }?.let { q -> println("A2KURALSONUC değerlendirildi=${q.evaluated} ölçülen=${q.medyanSapma?.let { "%+.0f".format(it) }} puan=%.2f neden=${q.neden}".format(q.accuracy)) }
                        val t0 = b.first().startSec; val t1 = b.last().endSec
                        println("A2KARE son  " + ornek.filter { it.timeSec >= t0 - 0.05 && it.timeSec < t1 + 0.05 }.joinToString(" ") { p -> "%.2f:%s%s".format(p.timeSec, p.midi?.let { m -> "%+.0f".format((m - n.midi) * 100) } ?: "-", if (p.guvenilir) "" else "?") })
                        val temizK = temiz.filter { it.timeSec >= t0 - 0.05 && it.timeSec < t1 + 0.05 }
                        println("A2KARE temiz " + temizK.joinToString(" ") { p -> "%.2f:%s%s".format(p.timeSec, p.midi?.let { m -> "%+.0f".format((m - n.midi) * 100) } ?: "-", if (p.guvenilir) "" else "?") })
                        // Oktav kararından önceki hedefli ölçüm (kırpılmış ses; YIN ve hedefli pencere yerel)
                        val c0 = maxOf(0.0, t0 - 1.5); val c1 = minOf(y.size.toDouble() / sr, t1 + 1.5)
                        val kirp = y.copyOfRange((c0 * sr).toInt(), (c1 * sr).toInt())
                        val dallar = ArrayList<Pair<PitchSample, HedefliYol>>()
                        val ham = HedefliOlcer(sr, line, oburNotalar, baslangicSn = c0).olc(kirp) { p, yol -> dallar += p to yol }
                        println("A2KARE önce " + dallar.filter { it.first.timeSec >= t0 - 0.05 && it.first.timeSec < t1 + 0.05 }.joinToString(" ") { (p, yol) ->
                            "%.2f:%s%s[%s]".format(p.timeSec, p.midi?.let { m -> "%+.0f".format((m - n.midi) * 100) } ?: "-", if (p.guvenilir) "" else "?", yol.name.take(6)) })
                        val kl = bp(kirp, c0)
                        val tek = line.copy(notes = b)
                        val ok = OktavKarari(tek, oburNotalar, kl::kanit, korOktav = false, tani = { nn, oo, h, kk -> println("A2BP ${Pitch.name(nn.midi)} t=%.2f YIN oktavı=%+d hedef(±1)=%.2f oktav(±1)=%.2f".format(nn.startSec, oo, h, kk)) })
                        ok.duzelt(ham)
                        println("A2BP şüpheli=${ok.supheli} bakılan=${ok.bakilan} düzeltilen=${ok.duzeltilen}")
                        val kk = kl.kanit(t0, t1)
                        if (kk != null) {
                            fun ort(m: Int) = kk.zaman.indices.filter { kk.zaman[it] >= t0 && kk.zaman[it] < t1 }.map { kk.olasilik[it][m - 21].toDouble() }.average()
                            val m0 = b.first().midi
                            println("A2BP perde ortalamaları: " + (-14..14).filter { m0 + it in 21..108 }.joinToString(" ") { d -> "%+d:%.2f".format(d, ort(m0 + d)) })
                        }
                    }
                }
                println("A2 $ad $tad kaçan $kacan/$toplam" + if (System.getenv("A2_KURAL") == "1") "; kuralla kırmızı $kuralYakalar/$toplam, kuralla değ. yok $kuralDegYok" else "")
            }
        }
    }

    /**
     * A2_HAKSIZ=1 (bas aralığı teşhisi): doğrulanmış her değerlendirilmiş notada hedefli YIN merkezi ile kör SwiftF0
     * merkezi (notanın çekirdeği) karşılaştırılır; kırmızı (haksız) ve kırmızı olmayan notalarda çelişki sayısı.
     */
    private fun haksizTeshis(ad: String, rap: PerformanceReport, temiz: List<PitchSample>, ses: FloatArray, dogrulanmis: (Note) -> Boolean) {
        val sw = SwiftF0.detect(ses, sr)
        val notalar = rap.notes.filter { it.evaluated && dogrulanmis(it.note) }.distinctBy { it.note.chordGroup }
        val esikler = listOf(35.0, 50.0, 80.0)
        val say = Array(esikler.size) { IntArray(4) } // [kırmızı çelişkili, kırmızı, kırmızı olmayan çelişkili, kırmızı olmayan]
        var swYok = 0
        for (r in notalar) {
            val n = r.note
            val bas = n.startSec + minOf(0.2 * n.durationSec, 0.12); val son = n.endSec - 0.04
            val y = temiz.filter { it.timeSec >= bas && it.timeSec < son && it.guvenilir && it.midi != null }.map { (it.midi!! - n.midi) * 100 }.sorted()
            val s = sw.zamanSn.indices.filter { sw.zamanSn[it] >= bas && sw.zamanSn[it] < son && sw.sesli(it) && sw.hz[it] > 0 }
                .map { (Pitch.freqToMidi(sw.hz[it]) - n.midi) * 100 }.map { c -> c - 1200 * Math.round(c / 1200.0) }.sorted()
            if (y.isEmpty() || s.size < 3) { swYok++; continue }
            val ym = y[y.size / 2]; val sm = s[s.size / 2]
            val kirmizi = r.accuracy < 0.5
            for ((k, e) in esikler.withIndex()) { val c = abs(ym - sm) > e; if (kirmizi) { say[k][1]++; if (c) say[k][0]++ } else { say[k][3]++; if (c) say[k][2]++ } }
            if (kirmizi) println("A2HAKSIZ $ad t=%.2f süre=%.2f ${Pitch.name(n.midi)} merkez=%+.0f yin=%+.0f swift=%+.0f (n=%d) yinYayılım=%.0f".format(
                n.startSec, n.durationSec, r.medyanSapma ?: Double.NaN, ym, sm, s.size, y[y.size * 9 / 10] - y[y.size / 10]))
        }
        for ((k, e) in esikler.withIndex()) println("A2 $ad YIN–SwiftF0 çelişkisi > %.0f c: kırmızı ${say[k][0]}/${say[k][1]}, kırmızı olmayan ${say[k][2]}/${say[k][3]} (SwiftF0 yetersiz $swYok)".format(e))
    }

    /** A2_KURAL=1: kuralın temiz ölçümde doğrulanmış birimlere etkisi (haksız ceza riski). */
    private fun kuralTemiz(ad: String, line: VoiceLine, olculer: List<Measure>, temiz: List<PitchSample>, rap: PerformanceReport, ayar: ScoringSettings,
                           bas: Double, bit: Double, dogrulanmis: (Note) -> Boolean, ses: FloatArray, obur: List<Note>) {
        val okk = OktavKarari(line, obur, bp(ses, 0.0)::kanit, korOktav = true, korEnAzKare = System.getenv("A2_KOR_KARE")?.toIntOrNull() ?: OktavKarari.KOR_EN_AZ_KARE)
        val katli = okk.korDuzelt(temiz)
        println("A2 $ad KURAL temiz: Basic Pitch'e bakılan ${okk.korBakilan} nota, kareleri taşınan ${okk.korDuzeltilen}")
        val degisenKare = temiz.indices.count { temiz[it].midi != katli[it].midi || temiz[it].guvenilir != katli[it].guvenilir }
        val r2 = Scorer.evaluate(line, olculer, katli, ayar, bas, bit)
        val once = rap.notes.filter { dogrulanmis(it.note) && !it.hizalamaGuvensiz }.distinctBy { it.note.chordGroup }.associateBy { it.note }
        val sonra = r2.notes.associateBy { it.note }
        var degisen = 0; var yeniKirmizi = 0; var kirmizidanCikan = 0; var yeniDegYok = 0
        for ((n, a) in once) {
            val b = sonra[n] ?: continue
            if (a.evaluated != b.evaluated || abs(a.accuracy - b.accuracy) > 1e-9) {
                degisen++
                println("A2KURAL $ad t=%.2f ${Pitch.name(n.midi)} önce=${a.evaluated}/%.2f sonra=${b.evaluated}/%.2f".format(n.startSec, a.accuracy, b.accuracy))
            }
            if (a.evaluated && b.evaluated && a.accuracy >= 0.5 && b.accuracy < 0.5) yeniKirmizi++
            if (a.evaluated && b.evaluated && a.accuracy < 0.5 && b.accuracy >= 0.5) kirmizidanCikan++
            if (a.evaluated && !b.evaluated) yeniDegYok++
        }
        val dd = once.values.filter { it.evaluated }
        println("A2 $ad KURAL temiz: değişen kare $degisenKare/${temiz.size}; doğrulanmış ${once.size} birimden değişen $degisen, yeni kırmızı $yeniKirmizi, kırmızıdan çıkan $kirmizidanCikan, yeni değ. yok $yeniDegYok; haksız önce %.2f%%".format(
            100.0 * dd.count { it.accuracy < 0.5 } / maxOf(1, dd.size)))
    }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun bp(x: FloatArray, t0: Double): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr + t0); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    private var anahtar = ""

    /** GercekPuanTest.onbellekli'nin okuma yarısı: yoksa null (ölçmez). */
    private fun onbellek(x: FloatArray, ozel: File): List<PitchSample>? {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        val bb = java.nio.ByteBuffer.allocate(x.size * 4); bb.asFloatBuffer().put(x); md.update(bb.array())
        md.update(anahtar.toByteArray())
        val dosya = File(ozel, "onbellek/perde/" + md.digest().joinToString("") { "%02x".format(it) } + ".bin")
        if (!dosya.exists()) return null
        val d = java.io.DataInputStream(dosya.inputStream().buffered())
        return d.use { List(it.readInt()) { _ -> val t = it.readDouble(); val m = it.readDouble(); PitchSample(t, m.takeIf { v -> !v.isNaN() }, it.readBoolean()) } }
    }

    /** GercekPuanTest.kaydir'ın aynısı. */
    private fun kaydir(x: FloatArray, t0: Double, t1: Double, cent: Double) {
        val s0 = (t0 * sr).toInt().coerceIn(0, x.size); val s1 = (t1 * sr).toInt().coerceIn(s0, x.size)
        if (s1 - s0 < sr / 20) return
        val pay = (0.05 * sr).toInt()
        val a = maxOf(0, s0 - pay); val b = minOf(x.size, s1 + pay)
        val seg = x.copyOfRange(a, b)
        val r = 2.0.pow(cent / 1200)
        val uzun = TimeStretch.stretch(seg, sr, 1 / r)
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
