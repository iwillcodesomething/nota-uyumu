package com.notauyumu.core

import com.notauyumu.core.dsp.Fft
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Hoparlörle puanlama deneyi (docs/GOREV-2-EK.md §2.7). Bilinen perdelerle "söyleyen" sentetik bir korist,
 * telefon hoparlöründen çalan öbür partiler (küçük hoparlör bozulması + oda yankısı) ve gürültü mikrofonda
 * karıştırılır; değerlendirme zinciri bu sesten nota nota karar verir. Her notanın doğru mu yanlış mı söylendiği
 * bilindiği için haksız ceza ve yanlışı doğru sayma oranları doğrudan sayılır.
 */
object HoparlorDeneyi {
    const val SR = 22050

    /** [dogru]: true doğru söyleyiş, false yanlış, null sınır bölgesi (±50 cent: tolerans ±35'in hemen dışı, vibratoyla belirsiz). */
    enum class Hata(val cent: Double, val dogru: Boolean?) {
        YOK(0.0, true), ART20(20.0, true), EKSI20(-20.0, true),
        ART50(50.0, null), EKSI50(-50.0, null), YARIM_SES(100.0, false), EKSI_YARIM(-100.0, false),
        YANLIS_NOTA(300.0, false), GEC_GIRIS(0.0, true), OKTAV(1200.0, true);

        /** Söylenen sapma (cent). Oktav kayması gerçekçi yönde: tiz partiler (Do4 ve üstü) bir oktav pes, pes partiler bir oktav tiz söylenir. */
        fun sapma(midi: Int): Double = if (this == OKTAV) (if (midi >= 60) -1200.0 else 1200.0) else cent
    }

    data class Kosul(
        val ad: String,
        /** Korist sesinin mikrofondaki yankıya oranı (dB). Küçük = hoparlör yüksek. */
        val koristYankiDb: Double = 0.0,
        val rt60: Double = 0.5,
        val gurultuDb: Double = -55.0,
        /** Hoparlör bozulması (tanh sürüşü); ses düzeyi arttıkça büyür. */
        val surus: Double = 1.5,
        /** Kendi partisi hoparlörden çalıyor mu (2.1 öncesi). */
        val kendiCalar: Boolean = false,
        /** Öbür partiler hoparlör tınısında mı (2.1, sentez tasarımı). */
        val tini: Boolean = true,
        val gecikme: Double = 0.12,
    )

    /** Değerlendirme zinciri: mikrofon sesi + bilinen bilgiler → perde örnekleri (NaN/null: sessiz ya da değerlendirilemedi). */
    fun interface Zincir {
        fun ornekler(mik: FloatArray, girdi: Girdi): List<PitchSample>
    }

    /** Zincirin kullanabileceği bilinenler: çalınan ses (referans), eser, söylenen parti, kalibrasyon. */
    class Girdi(val temiz: Boolean = false, val kalMik: FloatArray, val tini: Boolean, val referans: FloatArray, val eser: Score, val parti: VoiceLine, val gecikme: Double, val yankiYolu: FloatArray, val calan: Arrangement, val kal: com.notauyumu.core.hoparlor.Kalibrasyon.Sonuc)

    /** Kalibrasyonu simüle eder: sweep aynı hoparlör ve odadan geçip aynı kazançla mikrofona düşer. */
    fun kalibre(k: Kosul, h: FloatArray, ky: Double, rnd: Random): com.notauyumu.core.hoparlor.Kalibrasyon.Sonuc = kalibreKayitla(k, h, ky, rnd).first

    fun kalibreKayitla(k: Kosul, h: FloatArray, ky: Double, rnd: Random): Pair<com.notauyumu.core.hoparlor.Kalibrasyon.Sonuc, FloatArray> {
        val x = com.notauyumu.core.hoparlor.Kalibrasyon.sinyal(SR)
        val y = Fft.evris(hoparlor(x, k.surus), h)
        val g = 10.0.pow(k.gurultuDb / 20)
        val mik = FloatArray(x.size) { (y[it] * ky + rnd.nextGaussian() * g).toFloat() }
        return com.notauyumu.core.hoparlor.Kalibrasyon.coz(mik, SR) to mik
    }

    /** [karar]: hoparlörlü zincirin kararı (null: değerlendirilemedi); [temiz]: aynı söyleyişin kulaklıkla kararı. */
    data class NotaSonuc(val hata: Hata, val unison: Boolean, val karar: Boolean?, val sure: Double, val temiz: Boolean?, val nota: Note? = null, val sapma: Double? = null, val temizSapma: Double? = null)

    // ---------------------------------------------------------------- sentez

    private val unluler = listOf(doubleArrayOf(700.0, 1220.0, 2600.0), doubleArrayOf(500.0, 900.0, 2400.0), doubleArrayOf(350.0, 800.0, 2300.0), doubleArrayOf(450.0, 1700.0, 2500.0))

    /** Formantlı, vibratolu, ünsüz ve nefes içeren tek ses. Notaların hatası [hatalar] ile verilir. */
    fun korist(parti: VoiceLine, sure: Double, hatalar: List<Hata>, rnd: Random): FloatArray {
        val out = FloatArray((sure * SR).toInt() + SR)
        for ((i, n) in parti.notes.withIndex()) {
            val h = hatalar[i]
            val bas = n.startSec + (if (h == Hata.GEC_GIRIS) 0.12 else 0.0)
            val bit = n.endSec - 0.03 // nefes payı
            if (bit <= bas + 0.05) continue
            val hedef = n.midi + h.sapma(n.midi) / 100.0
            val f = unluler[i % unluler.size]
            val vibDer = 0.25 + rnd.nextDouble() * 0.15; val vibHiz = 5.0 + rnd.nextDouble()
            val egilim = (rnd.nextDouble() - 0.5) * 0.08 // ±4 cent sapma
            var faz = 0.0
            val s0 = (bas * SR).toInt(); val s1 = (bit * SR).toInt()
            for (s in s0 until minOf(s1, out.size)) {
                val t = (s - s0).toDouble() / SR
                val vib = if (t > 0.25) vibDer * sin(2 * PI * vibHiz * t) else 0.0
                val frek = Pitch.midiToFreq(hedef + egilim + vib)
                faz += 2 * PI * frek / SR
                var x = 0.0
                var k = 1
                while (k * frek < 5000) {
                    val fk = k * frek
                    var a = 0.0
                    for ((j, fm) in f.withIndex()) { val bw = 80.0 + 40 * j; a += exp(-((fk - fm) * (fk - fm)) / (2 * bw * bw)) / (j + 1) }
                    x += (0.15 + a) / k * sin(k * faz)
                    k++
                }
                val atak = minOf(1.0, t / 0.06); val birak = minOf(1.0, (s1 - s).toDouble() / SR / 0.06)
                var y = x * atak * birak * 0.25
                if (t < 0.035) y += (rnd.nextGaussian() * 0.05) // ünsüz
                y += rnd.nextGaussian() * 0.003 // nefes
                out[s] += y.toFloat()
            }
        }
        return out
    }

    /** Telefon gövdesi + oda dürtü yanıtı: [gecikme]'de doğrudan yol, ardından RT60 ile sönen yansımalar. */
    fun durtu(rt60: Double, gecikme: Double, rnd: Random): FloatArray {
        val d = (gecikme * SR).toInt()
        val n = d + (rt60 * SR).toInt()
        val h = FloatArray(n)
        h[d] = 1f; h[d + 1] = 0.5f; h[d + 3] = -0.3f // gövde
        for (i in d + (0.004 * SR).toInt() until n) {
            val t = (i - d).toDouble() / SR
            h[i] += (rnd.nextGaussian() * 0.12 * exp(-6.91 * t / rt60)).toFloat()
        }
        return h
    }

    /** Küçük hoparlör: 300 Hz altı zayıf (yüksek geçiren), sürüşe bağlı yumuşak kırpma (harmonik bozulma). */
    fun hoparlor(x: FloatArray, surus: Double): FloatArray {
        val a = exp(-2 * PI * 300.0 / SR)
        var px = 0.0; var py = 0.0; var px2 = 0.0; var py2 = 0.0
        return FloatArray(x.size) { i ->
            val v = x[i].toDouble()
            val y = a * (py + v - px); px = v; py = y
            val y2 = a * (py2 + y - px2); px2 = y; py2 = y2
            (tanh(surus * y2) / surus).toFloat()
        }
    }

    private fun rms(x: FloatArray): Double { var s = 0.0; var n = 0; for (v in x) if (v != 0f) { s += v * v; n++ }; return sqrt(s / maxOf(n, 1)) }

    // ---------------------------------------------------------------- deney

    fun eser(): Score = MusicXmlParser.parse(listOf("../app/src/main/assets/isinma-korali.musicxml", "app/src/main/assets/isinma-korali.musicxml").map(::File).first { it.exists() }.readBytes())

    /** Notanın çalınan bir partiyle unison/oktav olduğu anlar (kapsama hedefinin dışında tutulur). */
    fun unison(eser: Score, parti: VoiceLine, n: Note): Boolean = eser.lines.filter { it.id != parti.id }.any { l ->
        l.notes.any { o -> o.startSec < n.endSec && o.endSec > n.startSec && (o.midi - n.midi) % 12 == 0 }
    }

    /** Gerçekçi hata dağılımı (puan farkı için): çoğu nota doğru, az sayıda büyük hata. */
    var gercekciDagilim = false
    private fun gercekciHata(rnd: Random): Hata {
        val x = rnd.nextDouble()
        return when {
            x < 0.55 -> Hata.YOK
            x < 0.70 -> if (rnd.nextBoolean()) Hata.ART20 else Hata.EKSI20
            x < 0.78 -> Hata.GEC_GIRIS
            x < 0.86 -> if (rnd.nextBoolean()) Hata.ART50 else Hata.EKSI50
            x < 0.95 -> if (rnd.nextBoolean()) Hata.YARIM_SES else Hata.EKSI_YARIM
            x < 0.98 -> Hata.YANLIS_NOTA
            else -> Hata.OKTAV
        }
    }

    fun calistir(k: Kosul, zincir: Zincir, parti: VoiceLine, eser: Score, tohum: Long, ayar: ScoringSettings = ScoringSettings(hataCent = System.getenv("HP_HATA")?.toDoubleOrNull() ?: 80.0, sertSinir = System.getenv("HP_SERT") == "1")): Pair<List<NotaSonuc>, DoubleArray> {
        val rnd = Random(tohum)
        val hatalar = parti.notes.map { if (gercekciDagilim) gercekciHata(rnd) else Hata.entries[rnd.nextInt(Hata.entries.size)] }
        val sure = eser.durationSec + 1.0
        val ses = korist(parti, sure, hatalar, rnd)
        val mix = MixSettings(ownGain = if (k.kendiCalar) 0.9f else 0f, othersGain = 0.35f * 0.6f, metronome = false, countIn = false, startingPitch = false, accompanimentGain = 0f, hoparlorTinisi = k.tini)
        val arr = ArrangementBuilder.build(eser, parti.id, mix, 0.0, eser.durationSec)
        val r = SynthRenderer(SR, arr, mix)
        val ref = ArrayList<Float>(); val buf = FloatArray(1024)
        while (r.render(buf)) buf.forEach { ref += it }
        val referans = FloatArray(ses.size) { if (it < ref.size) ref[it] else 0f }
        val h = durtu(k.rt60, k.gecikme, rnd)
        val yanki = Fft.evris(hoparlor(referans, k.surus), h).copyOf(ses.size)
        // Düzeyler: korist sabit, yankı koşula göre
        val ky = rms(ses) / maxOf(rms(yanki), 1e-9) / 10.0.pow(k.koristYankiDb / 20)
        val gurultu = 10.0.pow(k.gurultuDb / 20)
        // Korist hoparlörden duyduğuyla senkron söyler: sesi mikrofona yankıyla aynı gecikmeyle ulaşır (doğrudan yol)
        val d = (k.gecikme * SR).toInt()
        val mik = FloatArray(ses.size) { (( if (it >= d) ses[it - d] else 0f) + yanki[it] * ky + rnd.nextGaussian() * gurultu).toFloat() }
        val temiz = FloatArray(ses.size) { (ses[it] + rnd.nextGaussian() * gurultu).toFloat() }
        val (kal, kalMik) = kalibreKayitla(k, h, ky, rnd)
        val girdi = Girdi(false, kalMik, k.tini, referans, eser, parti, k.gecikme, h, arr, kal)
        val rap = Scorer.evaluate(parti, eser.measures, zincir.ornekler(mik, girdi), ayar)
        val temizRap = Scorer.evaluate(parti, eser.measures, YIN.ornekler(temiz, Girdi(true, kalMik, k.tini, referans, eser, parti, k.gecikme, h, arr, kal)), ayar)
        val temizKarar = temizRap.notes.associate { it.note to (it.evaluated && it.accuracy >= 0.5) }
        val temizSapma = temizRap.notes.associate { it.note to it.meanCents }
        val sonuc = rap.notes.map { nr ->
            val h0 = hatalar[parti.notes.indexOf(nr.note)]
            val karar: Boolean? = if (nr.evaluated) nr.accuracy >= 0.5 else null
            NotaSonuc(h0, unison(eser, parti, nr.note), karar, nr.note.durationSec, temizKarar[nr.note], nr.note, nr.meanCents.takeIf { nr.evaluated }, temizSapma[nr.note])
        }
        if (System.getenv("DETAY") == "1") {
            val dogruNotalar = rap.notes.filter { it.evaluated && hatalar[parti.notes.indexOf(it.note)].dogru == true }
            val tz = temizRap.notes.associateBy { it.note }
            rap.notes.filter { it.evaluated && ((hatalar[parti.notes.indexOf(it.note)] == Hata.OKTAV && it.accuracy < 0.5) || (hatalar[parti.notes.indexOf(it.note)].dogru == false && it.accuracy >= 0.5)) }.forEach { nr ->
                val t = temizRap.notes.first { it.note == nr.note }
                println("OKTAVY ${parti.name} ${hatalar[parti.notes.indexOf(nr.note)]} midi=${nr.note.midi} ses=%.2f dogru=%.2f sapma=%s | temiz ses=%.2f dogru=%.2f sapma=%s".format(nr.voicedRatio, nr.accuracy, nr.meanCents?.toInt(), t.voicedRatio, t.accuracy, t.meanCents?.toInt()))
            }
            dogruNotalar.forEach { nr -> println("SESLI hop=%.2f/%.2f temiz=%.2f/%.2f".format(nr.voicedRatio, nr.accuracy, tz[nr.note]!!.voicedRatio, tz[nr.note]!!.accuracy)) }
        }
        // Aynı notalar: kulaklıklı puan, hoparlörlü zincirin değerlendirdiği notalarla sınırlanarak
        val degerlendirilen = rap.notes.filter { it.evaluated }.map { it.note }.toSet()
        val ayni = temizRap.notes.filter { it.note in degerlendirilen }.distinctBy { it.note.chordGroup }
        val aw = ayni.sumOf { it.note.durationSec }
        val temizAyni = if (aw > 0) ayni.sumOf { it.accuracy * it.note.durationSec } / aw else 0.0
        return sonuc to doubleArrayOf(rap.overall * 100, temizAyni * 100, temizRap.overall * 100, if (kal.puanYok) 1.0 else 0.0)
    }

    /** Bugünkü zincir: YIN (PitchTracker), kör. */
    /** Kör YIN. Hoparlörlü mikrofonda zaman, kalibrasyonla ölçülen gecikme kadar geri alınır (uygulamadaki gecikme telafisi). */
    val YIN = Zincir { mik, g ->
        val pt = PitchTracker(SR)
        val p = pt.push(mik)
        val d = if (g.temiz) 0.0 else g.kal.gecikmeSn
        (0 until p.size / 2).map { i -> PitchSample(p[2 * i] / SR - pt.windowSec / 2 - d, p[2 * i + 1].takeIf { !it.isNaN() }) }
    }

    /** 2.5: hedefi bilen perde (kalibrasyonla); isteğe bağlı 2.4 yankı silici. */
    fun hedefli(aec: (Girdi) -> com.notauyumu.core.hoparlor.YankiSiler? = { null }, kanitDb: Double = 10.0) = Zincir { mik, g ->
        val d = com.notauyumu.core.hoparlor.HoparlorDegerlendirici(SR, g.kal, g.parti, g.calan.events, g.calan.scoreOffsetSec, aec = aec(g), kanitDb = kanitDb, hoparlorTinisi = g.tini)
        val out = ArrayList<PitchSample>()
        val blok = 1024
        var i = 0
        while (i < mik.size) { val e = minOf(mik.size, i + blok); out += d.isle(mik.copyOfRange(i, e), g.referans.copyOfRange(i, e)); i = e }
        if (System.getenv("ORAN") == "1") println("ORAN ${g.parti.name} rt60=%.2f korist/yankı=%s dB puanGüvenilir=${d.puanGuvenilir}".format(g.kal.rt60, d.koristYankiDb?.let { "%.1f".format(it) }))
        out
    }

    /** 2.4 yankı silici: kalibrasyon gecikmesine hizalı, sweep'le ön eğitilmiş PBFDAF. */
    fun aec(g: Girdi): com.notauyumu.core.hoparlor.YankiSiler {
        val on = maxOf(0, (g.kal.gecikmeSn * SR).toInt() - 64)
        val a = com.notauyumu.core.hoparlor.PbfdafYankiSiler(SR, on, kuyrukSn = minOf(0.5, g.kal.rt60 * 0.5))
        a.egit(com.notauyumu.core.hoparlor.Kalibrasyon.sinyal(SR), g.kalMik)
        return a
    }

    /** Yalnız 2.4: yankı silindikten sonra kör YIN. */
    val AEC_YIN = Zincir { mik, g ->
        val a = aec(g); val out = FloatArray(mik.size); var i = 0
        while (i < mik.size) { val e = minOf(mik.size, i + 1024); a.isle(mik.copyOfRange(i, e), g.referans.copyOfRange(i, e)).copyInto(out, i); i = e }
        YIN.ornekler(out, g)
    }

    data class Ozet(val haksizCeza: Double, val yanlisDogru: Double, val kapsama: Double, val puanFarkiMedyan: Double, val puanFarki95: Double, val doguNot: Int, val yanlisNot: Int, val sinirUyum: Double, val mutlakHaksiz: Double, val toplamFarkMedyan: Double = 0.0, val yanlisDogruHoparlor: Double = 0.0, val yanlisDogruKulaklik: Double = 0.0, val puanVerilen: Double = 1.0, val centRmse: Double = 0.0, val temizCentRmse: Double = 0.0)

    /** Cent hatası (RMSE): değerlendirilen notada ölçülen ortalama sapma ile enjekte edilen sapmanın farkı (±100 cent'e kadar hatalar; oktav katlanır). */
    private fun rmseCent(f: List<Double>) = if (f.isEmpty()) 0.0 else kotlin.math.sqrt(f.sumOf { it * it } / f.size)

    fun ozet(sonuclar: List<NotaSonuc>, puanlar: List<DoubleArray>): Ozet {
        val deg = sonuclar.filter { it.karar != null }
        // Haksız ceza "hoparlör yüzünden": kulaklıkla doğru sayılan doğru söyleyiş, hoparlörle yanlış sayıldı
        val dogru = deg.filter { it.hata.dogru == true && it.temiz == true }; val yanlis = deg.filter { it.hata.dogru == false }
        val sinir = deg.filter { it.hata.dogru == null }
        val mutlak = deg.filter { it.hata.dogru == true }
        val kapsamaHavuzu = sonuclar.filter { !it.unison }
        val farklar = puanlar.map { abs(it[0] - it[1]) }.sorted()
        val toplamFark = puanlar.map { abs(it[0] - it[2]) }.sorted()
        return Ozet(
            haksizCeza = dogru.count { it.karar == false }.toDouble() / maxOf(dogru.size, 1),
            yanlisDogru = yanlis.count { it.karar == true }.toDouble() / maxOf(yanlis.size, 1),
            kapsama = kapsamaHavuzu.count { it.karar != null }.toDouble() / maxOf(kapsamaHavuzu.size, 1),
            puanFarkiMedyan = farklar[farklar.size / 2], puanFarki95 = farklar[(farklar.size * 0.95).toInt().coerceAtMost(farklar.size - 1)],
            doguNot = dogru.size, yanlisNot = yanlis.size,
            sinirUyum = sinir.count { it.karar == it.temiz }.toDouble() / maxOf(sinir.size, 1),
            mutlakHaksiz = mutlak.count { it.karar == false }.toDouble() / maxOf(mutlak.size, 1),
            toplamFarkMedyan = toplamFark[toplamFark.size / 2],
            // Hoparlör kaynaklı: kulaklıkla yanlış sayılan hatalı söyleyiş hoparlörle doğru sayıldı
            yanlisDogruHoparlor = yanlis.count { it.karar == true && it.temiz == false }.toDouble() / maxOf(yanlis.count { it.temiz == false }, 1),
            yanlisDogruKulaklik = yanlis.count { it.temiz == true }.toDouble() / maxOf(yanlis.size, 1),
            centRmse = rmseCent(deg.mapNotNull { r -> r.sapma?.let { it - r.hata.cent }.takeIf { abs(r.hata.cent) <= 100 } }),
            temizCentRmse = rmseCent(deg.mapNotNull { r -> r.temizSapma?.let { it - r.hata.cent }.takeIf { abs(r.hata.cent) <= 100 } }),
            puanVerilen = puanlar.count { it.size < 4 || it[3] == 0.0 }.toDouble() / maxOf(puanlar.size, 1),
        )
    }

    /** Koşul taraması: ses düzeyi (korist/yankı oranı), oda, gürültü, bozulma. */
    val KOSULLAR = listOf(
        Kosul("sessiz oda, hoparlör kısık", koristYankiDb = 10.0, rt60 = 0.3),
        Kosul("oda, hoparlör orta", koristYankiDb = 0.0, rt60 = 0.5),
        Kosul("oda, hoparlör yüksek", koristYankiDb = -6.0, rt60 = 0.5, surus = 3.0),
        Kosul("yankılı salon, orta", koristYankiDb = 0.0, rt60 = 1.2),
        Kosul("yankılı salon, yüksek", koristYankiDb = -10.0, rt60 = 1.2, surus = 4.0),
        Kosul("gürültülü oda", koristYankiDb = 0.0, rt60 = 0.6, gurultuDb = -35.0),
    )
}
