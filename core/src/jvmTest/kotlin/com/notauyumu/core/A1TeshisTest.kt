package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File

/**
 * Görev 7 A1 teşhisi (A1_TESHIS=1; yerel, testdata-ozel gerekir; ağır ölçüm değil). GercekPuanTest'in ürün
 * yapılandırmasıyla (K-069: kör oktav, `|a2kor0` anahtarı) yazdığı TEMİZ perde izini önbellekten (onbellek/perde) okur,
 * hakem sınıfını #65'in yazdığı `hakem/<kayıt>.json` + `hakem/guncelleme-<kayıt>.json` dosyalarından alır ve doğrulanmış
 * her değerlendirilmiş notayı nota düzeyinde döker: puan, neden kodu, medyan sapma, kareler (cent, güvenilir), ön-oktav
 * hedefli ölçer kareleri ve dalları, kör SwiftF0 ve kör YIN kareleri, Basic Pitch kanıtı (hedef ±2, ±12). Önbellekte
 * olmayan kayıt ölçülmez, atlanır. Çıktı: testdata-ozel/cikti-a1/a1-teshis.json (git dışı; telifli içerik commit edilmez).
 * Sınıflandırma `scripts/a1_teshis.py`.
 *
 * A1_TESHIS_ANAHTAR: önbellek anahtarının sonu (varsayılan "|a2kor0", ürün). A1_KAYIT: virgüllü kayıt adları.
 * A1_BP=0: Basic Pitch kanıtını atlar.
 */
class A1TeshisTest {
    private val sr = BasicPitch.SAMPLE_RATE

    @Test
    fun a1Teshis() {
        if (System.getenv("A1_TESHIS") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val secKayit = System.getenv("A1_KAYIT")?.split(',')
        val ek = System.getenv("A1_TESHIS_ANAHTAR") ?: "|a2kor0"
        GercekSesTest.ortamAyarlari()
        val cikti = ArrayList<Map<String, Any?>>()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (secKayit != null && ad !in secKayit) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            if (o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) continue
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val oburNotalar = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val temiz = onbellek(ses, ozel, "g7-olcer-1|${line.id}|null|null|null|null|null$ek")
                ?: run { println("A1 $ad temiz ölçüm önbellekte yok; atlandı"); null } ?: continue
            val bas = o.eser.measures.first().startSec; val bit = o.eser.measures.last().endSec
            val ayar = ScoringSettings()
            val rap = Scorer.evaluate(line, o.eser.measures, temiz, ayar, bas, bit)
            // Hakem: #65'in yazdığı sınıflar (sıra = notanın satırdaki sırası) + güncelleme (KAYIT_SAPMASI)
            if (!File(ozel, "hakem/$ad.json").exists()) { println("A1 $ad hakem dosyası yok (PDF doğru nota eşlenmedi); atlandı"); continue }
            @Suppress("UNCHECKED_CAST")
            val hk = (Json.parse(File(ozel, "hakem/$ad.json").readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f -> ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>)
                .map { (it["t"] as Number).toDouble() } } ?: emptyList()
            val sinifT = hk.associate { (it["t"] as Number).toDouble() to it["sinif"] as String }
            fun sinif(n: Note): String = if (gun.any { kotlin.math.abs(it - n.startSec) < 1e-4 }) "KAYIT_SAPMASI"
                else sinifT.entries.firstOrNull { kotlin.math.abs(it.key - n.startSec) < 1e-4 }?.value ?: "YOK"
            // Ön-oktav hedefli ölçer (dallar), kör SwiftF0, kör YIN
            val dallar = ArrayList<Pair<PitchSample, HedefliYol>>()
            HedefliOlcer(sr, line, oburNotalar).olc(ses) { p, yol -> dallar += p to yol }
            val sw = SwiftF0.detect(ses, sr)
            val pt = PitchTracker(sr, guven = 0.75)
            val yo = pt.push(ses)
            val yin = List(yo.size / 2) { i -> PitchSample((yo[2 * i] - pt.windowSec * sr / 2) / sr, yo[2 * i + 1].takeIf { !it.isNaN() }) }
            val kl = if (System.getenv("A1_BP") != "0") bp(ses) else null
            val sirali = rap.notes.distinctBy { it.note.chordGroup }.sortedBy { it.note.startSec }
            val notalar = ArrayList<Map<String, Any?>>()
            for ((i, r) in sirali.withIndex()) {
                val n = r.note
                val sn = sinif(n)
                if (sn != "UYUYOR") continue
                val t0 = n.startSec - 0.05; val t1 = n.endSec + 0.05
                fun c(m: Double?) = m?.let { (it - n.midi) * 100 }
                val bpk = kl?.kanit(n.startSec, n.endSec)?.let { kk ->
                    val ix = kk.zaman.indices.filter { kk.zaman[it] >= n.startSec && kk.zaman[it] < n.endSec }
                    (-14..14).filter { n.midi + it in 21..108 }.associate { d -> d.toString() to ix.map { kk.olasilik[it][n.midi + d - 21].toDouble() }.average() }
                }
                notalar += linkedMapOf(
                    "t" to n.startSec, "sure" to n.durationSec, "midi" to n.midi, "olcu" to o.eser.measures.getOrNull(n.measureIndex - 1)?.label,
                    "onceki" to sirali.getOrNull(i - 1)?.note?.midi, "sonraki" to sirali.getOrNull(i + 1)?.note?.midi,
                    "oncekiBitis" to sirali.getOrNull(i - 1)?.note?.endSec, "sonrakiBas" to sirali.getOrNull(i + 1)?.note?.startSec,
                    "degerlendirildi" to r.evaluated, "dogruluk" to r.accuracy, "neden" to r.neden?.name, "medyan" to r.medyanSapma,
                    "ortalama" to r.meanCents, "sesli" to r.voicedRatio, "kisaBirim" to r.kisaBirim, "grup" to r.grup, "hizalamaGuvensiz" to r.hizalamaGuvensiz,
                    "kare" to temiz.filter { it.timeSec >= t0 && it.timeSec < t1 }.map { listOf(it.timeSec, c(it.midi), it.guvenilir) },
                    "dal" to dallar.filter { it.first.timeSec >= t0 && it.first.timeSec < t1 }.map { (p, y) -> listOf(p.timeSec, c(p.midi), p.guvenilir, y.name) },
                    "swift" to sw.zamanSn.indices.filter { sw.zamanSn[it] >= t0 && sw.zamanSn[it] < t1 }
                        .map { listOf(sw.zamanSn[it], if (sw.hz[it] > 0) (Pitch.freqToMidi(sw.hz[it]) - n.midi) * 100 else null, sw.sesli(it)) },
                    "yin" to yin.filter { it.timeSec >= t0 && it.timeSec < t1 }.map { listOf(it.timeSec, c(it.midi)) },
                    "bp" to bpk)
            }
            println("A1 $ad ${notalar.size} doğrulanmış nota; kırmızı ${notalar.count { it["degerlendirildi"] == true && (it["dogruluk"] as Double) < 0.5 }}")
            cikti += linkedMapOf("kayit" to ad, "parti" to line.name, "egilim" to rap.tendencyCents, "notalar" to notalar)
        }
        val d = File(ozel, "cikti-a1").apply { mkdirs() }
        File(d, "a1-teshis" + (System.getenv("A1_CIKTI_EK") ?: "") + ".json").writeText(Json.write(mapOf("kayitlar" to cikti)))
    }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun bp(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    /** GercekPuanTest.onbellekli'nin okuma yarısı: yoksa null (ölçmez). */
    private fun onbellek(x: FloatArray, ozel: File, anahtar: String): List<PitchSample>? {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        val bb = java.nio.ByteBuffer.allocate(x.size * 4); bb.asFloatBuffer().put(x); md.update(bb.array())
        md.update(anahtar.toByteArray())
        val dosya = File(ozel, "onbellek/perde/" + md.digest().joinToString("") { "%02x".format(it) } + ".bin")
        if (!dosya.exists()) return null
        val d = java.io.DataInputStream(dosya.inputStream().buffered())
        return d.use { List(it.readInt()) { _ -> val t = it.readDouble(); val m = it.readDouble(); PitchSample(t, m.takeIf { v -> !v.isNaN() }, it.readBoolean()) } }
    }
}
