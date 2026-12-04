package com.notauyumu.core.kulliyat

import com.notauyumu.core.PitchSample
import com.notauyumu.core.Scorer
import com.notauyumu.core.ScoringSettings
import com.notauyumu.core.SoyleSonrasiOlcum
import com.notauyumu.core.X2Ayar
import com.notauyumu.core.X5Ogrenilmis
import com.notauyumu.core.X5Yontem
import com.notauyumu.core.ZamanliSes
import com.notauyumu.core.paket.Json
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File

/**
 * X5 aile 2 (q) eğitim dökümü — ÖLÇÜT DEĞİL. X5TeshisTest'in `urun` zinciriyle aynı ölçüm (SoyleSonrasiOlcum + X2 kapısı +
 * Basic Pitch oktav kararı); her nota için ürünle AYNI [X5Ogrenilmis.ozellikler] vektörü ve verilen yavaş puanlama
 * ayarlarında [Scorer] sonucu (değerlendirildi, doğruluk). `scripts/x5q_ogren.py` bunu okur.
 *
 * X5Q_DOKUM=<jsonl> X5_DIZIN=.../x5 X5Q_KUME=dev|egitim-q|egitim-qz [X5_YARI=cift] [X5_YONTEM=ölçüm bayrakları, ör. a,f]
 * [X5Q_PUAN="yok;c;c,h"] ./gradlew :core:jvmTest --tests '*X5QOzellikTest*'
 * Dev kümesinde yalnız çift yarı dökülür (tek yarı dışarıda tutulan değerlendirme; X5-AILE-ORTAK).
 */
class X5QOzellikTest {
    private val sr = BasicPitch.SAMPLE_RATE

    @Test
    fun dok() {
        val cikti = System.getenv("X5Q_DOKUM")?.takeIf { it.isNotBlank() } ?: return
        val kok = File(System.getenv("X5_DIZIN") ?: error("X5_DIZIN"))
        val kume = System.getenv("X5Q_KUME") ?: "dev"
        val yari = System.getenv("X5_YARI")?.takeIf { it.isNotBlank() }
        require(kume != "dev" || yari == "cift") { "dev kümesinde yalnız X5_YARI=cift dökülür (tek yarı dışarıda tutulur)" }
        require(kume != "test") { "test kümesine dokunulmaz" }
        val olcumX5 = X5Yontem.ayristir(System.getenv("X5_YONTEM"))
        require(!olcumX5.q) { "X5_YONTEM'de q olmaz (döküm tabanı)" }
        val puanAyar = (System.getenv("X5Q_PUAN") ?: "yok").split(';').map { it.trim() }.filter { it.isNotEmpty() }
        val parcalar = (File(kok, kume).listFiles { f -> f.isDirectory && File(f, "ses/etiket.json").exists() }?.sortedBy { it.name } ?: emptyList())
            .filter { yari == null || (ozetParite(it.name) == 0) == (yari == "cift") }
        println("X5Q döküm: $kume ${yari ?: "hepsi"} ${parcalar.size} parça, ölçüm ${olcumX5.ad}, puan $puanAyar")
        val satirlar = ArrayList<String>()
        KulliyatVeri.paralelSirali(parcalar, { p ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planli(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val olc = listOf("temiz", "hatali").associateWith { v -> olc(KulliyatVeri.wav(File(p, "ses/$v.wav")), line, olcumX5).sortedBy { it.timeSec } }
            Triple(et, score, olc)
        }) { p, (et, score, olc) ->
            val line = score.lines.first { it.id == et["parti"] }
            @Suppress("UNCHECKED_CAST") val etn = et["notalar"] as List<Map<String, Any?>>
            if (line.notes.size != etn.size) { println("X5Q ${p.name}: nota sayısı tutmuyor; atlandı"); return@paralelSirali }
            val bas = score.measures.first().startSec
            val bit = minOf(score.measures.last().endSec, (et["sure"] as Number).toDouble())
            val aralik = line.notes.indices.filter { line.notes[it].startSec >= bas - 1e-6 && line.notes[it].startSec < bit - 1e-6 }
            val notes = aralik.map { line.notes[it] }
            for ((v, kareler) in olc) {
                val puan = puanAyar.associateWith { a ->
                    val s = ScoringSettings(x5 = X5Yontem.ayristir(listOf(a, System.getenv("X5_YONTEM") ?: "").joinToString(",")))
                    Scorer.evaluate(line, score.measures, kareler, s, bas, bit).notes.associateBy { it.note }
                }
                val oz = X5Ogrenilmis.ozellikler(notes, kareler)
                val ozAt = aralik.withIndex().associate { (k, i) -> i to oz[k] }
                val qh = aralik.withIndex().associate { (k, i) -> i to X5Ogrenilmis.hizliMi(notes, k) }
                val nl = line.notes.indices.map { i ->
                    val e = etn[i]
                    linkedMapOf(
                        "i" to i, "plan_sure" to e["plan_sure"], "pasaj" to e["pasaj"], "aralikta" to (i in ozAt),
                        "qh" to (qh[i] ?: false), "hata" to (v == "hatali" && e["hata"] != null), "hata_tur" to e["hata"],
                        "puan" to puan.mapValues { (_, r) -> r[line.notes[i]]?.let { listOf(it.evaluated, it.accuracy) } },
                        "x" to ozAt[i]?.toList(),
                    )
                }
                satirlar += Json.write(linkedMapOf("parca" to p.name, "kume" to kume, "surum" to v, "parti" to et["parti_ad"], "notalar" to nl))
            }
        }
        File(cikti).writeText(satirlar.joinToString("\n") + "\n")
        println("X5Q yazıldı: $cikti (${satirlar.size} satır)")
    }

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    private fun kanitlayici(x: FloatArray): OktavKanitlayici {
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        return OktavKanitlayici(bpModel, zs)
    }

    /** X5TeshisTest `urun` zinciri ile aynı (tek parti; arka plan notası yok). */
    private fun olc(x: FloatArray, line: com.notauyumu.core.VoiceLine, x5: X5Yontem): List<PitchSample> {
        val once = SoyleSonrasiOlcum.olc(x, sr, line, emptyList(), siniflandirici = SiniflandiriciKapi.siniflandirici, ayar = X2Ayar.URUN, x5 = x5)
        return SoyleSonrasiOlcum.oktavla(once, line, emptyList(), kanitlayici(x)::kanit).kareler
    }

    private companion object {
        fun ozetParite(kimlik: String): Int {
            val h = java.security.MessageDigest.getInstance("SHA-1").digest(kimlik.toByteArray(Charsets.UTF_8))
            return (h.take(4).joinToString("") { "%02x".format(it) }.toLong(16) % 2).toInt()
        }
    }
}
