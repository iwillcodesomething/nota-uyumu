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
 * Bas üç yöntem (ön-kayıt `docs/olcumler/bas-uc-yontem-onkayit.md`) — TEMİZ kayıt ölçümü (BAS_UC=1; yerel, testdata-ozel
 * gerekir). Hata eklenen sürümler ölçülmez (hata yakalama ve A2 oktav GercekPuanTest ile kuyruktan). Her kayıt bir kez
 * çözülür; her yapılandırma için iki zincir:
 * - `a1`: GercekPuanTest varsayılan yolu (HedefliOlcer YIN + A2Olcum oktav kararı, K-069 kör oktav) → A1 haksız / değ. yok;
 * - `x5`: GercekPuanTest `X5_URUN=1` yolu (SoyleSonrasiOlcum: SwiftF0 + X2 kapısı + aynı oktav kararı) → hızlı (< 250 ms)
 *   ve yavaş notada haksız / değ. yok (scripts/x5_gercek_rapor.py tanımı).
 * Hakem sınıfları #65'in yazdığı `hakem/<kayıt>.json` + `guncelleme-<kayıt>.json` (A1TeshisTest ile aynı). Sayım yalnız
 * A1_YARI yarısında (egitim varsayılan: tek sıralı ölçüler; dogrulama: çift; tum: hepsi).
 * BAS_UC_SEC: virgüllü yapılandırma adları (taban,bt25,bt50,bu90,bu140,bsbesli,bshepsi). Çıktı:
 * testdata-ozel/cikti-a1/bas-uc-<yarı>.json (git dışı; yalnız sayılar).
 */
class BasUcYontemTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private val izgara = linkedMapOf(
        "taban" to BasAyar.KAPALI,
        "bt25" to BasAyar(temelOran = 0.25), "bt50" to BasAyar(temelOran = 0.5),
        "bu90" to BasAyar(uzunPencere = 90.0), "bu140" to BasAyar(uzunPencere = 140.0),
        "bsbesli" to BasAyar(korSinif = BasAyar.KorSinif.BESLI), "bshepsi" to BasAyar(korSinif = BasAyar.KorSinif.HEPSI),
    )

    @Test
    fun basUcYontem() {
        if (System.getenv("BAS_UC") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val yari = System.getenv("A1_YARI")?.takeIf { it.isNotBlank() } ?: "egitim"
        fun yarida(n: Note) = when (yari) { "egitim" -> n.measureIndex % 2 == 1; "dogrulama" -> n.measureIndex % 2 == 0; "tum" -> true; else -> error(yari) }
        val sec = System.getenv("BAS_UC_SEC")?.split(',')?.map { it.trim() }
        val ayarlar = izgara.filterKeys { sec == null || it in sec }
        val zincirler = System.getenv("BAS_UC_ZINCIR")?.split(',') ?: listOf("a1", "x5")
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val sonuc = LinkedHashMap<String, Any?>()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor-g3j") + "/$eserAd.json").readText())
            val o = KayitAnalizi.analiz(score, GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))) ?: continue
            if (o.tur != KayitAnalizi.Tur.TEK_PARTI || o.aciklanmayan >= KayitAnalizi.FARKLI_DUZENLEME) continue
            if (!File(ozel, "hakem/$ad.json").exists()) { println("BASUC $ad hakem yok; atlandı"); continue }
            val line = o.eser.lines.first { it.id == o.partiler.single() }
            val ses = GercekSesTest.coz(File(ozel, "ses/$ad"))
            val obur = KayitAnalizi.arkaPlanNotalari(o, o.eser, line.id)
            val bas = o.eser.measures.first().startSec; val bit = o.eser.measures.last().endSec
            @Suppress("UNCHECKED_CAST")
            val hk = (Json.parse(File(ozel, "hakem/$ad.json").readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST")
            val gun = File(ozel, "hakem/guncelleme-$ad.json").takeIf { it.exists() }?.let { f -> ((Json.parse(f.readText()) as Map<String, Any?>)["notalar"] as List<Map<String, Any?>>)
                .map { (it["t"] as Number).toDouble() } } ?: emptyList()
            val sinifT = hk.associate { (it["t"] as Number).toDouble() to it["sinif"] as String }
            fun dogrulanmis(n: Note): Boolean = gun.none { kotlin.math.abs(it - n.startSec) < 1e-4 } &&
                sinifT.entries.firstOrNull { kotlin.math.abs(it.key - n.startSec) < 1e-4 }?.value == "UYUYOR"
            val kl = bp(ses)
            val olcumA1 = HashMap<String, List<PitchSample>>(); val olcumX5 = HashMap<String, List<PitchSample>>()
            val kayitSonuc = LinkedHashMap<String, Any?>()
            for ((ayAd, ay) in ayarlar) {
                val olcAnahtar = (ay.temelOran?.toString() ?: "") + "|" + (ay.uzunPencere?.toString() ?: "")
                for (z in zincirler) {
                    val t0 = System.nanoTime()
                    val once = (if (z == "a1") olcumA1 else olcumX5).getOrPut(olcAnahtar) {
                        val b = BasAyar(temelOran = ay.temelOran, uzunPencere = ay.uzunPencere)
                        if (z == "a1") HedefliOlcer(sr, line, obur, calanHarmonik = 6, bas = b).olc(ses)
                        else SoyleSonrasiOlcum.olc(ses, sr, line, obur, siniflandirici = com.notauyumu.core.kulliyat.SiniflandiriciKapi.siniflandirici, bas = b)
                    }
                    val ok = OktavKarari(line, obur, kl::kanit, korSinif = ay.korSinif)
                    val son = ok.duzelt(once)
                    if (z == "a1" && ayAd == "taban") tabanDenetimi(ozel, ses, line, son, ad)
                    val rap = Scorer.evaluate(line, o.eser.measures, son, ScoringSettings(), bas, bit)
                    val notalar = rap.notes.distinctBy { it.note.chordGroup }
                    val gecerli = notalar.filter { dogrulanmis(it.note) && yarida(it.note) && !it.hizalamaGuvensiz }
                    fun say(l: List<NoteResult>): Map<String, Any?> {
                        val ev = l.filter { it.evaluated }
                        return linkedMapOf("n" to l.size, "degerlendirilen" to ev.size, "kirmizi" to ev.count { it.accuracy < 0.5 },
                            "deg_yok" to (l.size - ev.size), "haksiz" to pct(ev.count { it.accuracy < 0.5 }, ev.size), "deg_yok_pct" to pct(l.size - ev.size, l.size))
                    }
                    // A1 tanımı (GercekPuanTest): haksız = değerlendirilen doğrulanmış (hizalama dahil) içinde kırmızı
                    val a1Ev = notalar.filter { it.evaluated && dogrulanmis(it.note) && yarida(it.note) }
                    val r = linkedMapOf<String, Any?>(
                        "a1_haksiz" to pct(a1Ev.count { it.accuracy < 0.5 }, a1Ev.size), "a1_kirmizi" to a1Ev.count { it.accuracy < 0.5 }, "a1_n" to a1Ev.size,
                        "a1_deg_yok" to pct(gecerli.count { !it.evaluated }, gecerli.size),
                        "hizli" to say(gecerli.filter { it.note.durationSec < 0.25 }), "yavas" to say(gecerli.filter { it.note.durationSec >= 0.25 }),
                        "oktav" to listOf(ok.supheli, ok.duzeltilen, ok.korBakilan, ok.korDuzeltilen, ok.korSinifTasinan), "sure_sn" to (System.nanoTime() - t0) / 1e9)
                    kayitSonuc["$z|$ayAd"] = r
                    @Suppress("UNCHECKED_CAST") val h = r["hizli"] as Map<String, Any?>
                    println("BASUC $yari ${ad.take(16)} ${line.name} $z $ayAd: A1 haksız %${r["a1_haksiz"]} (${r["a1_kirmizi"]}/${r["a1_n"]}) değ.yok %${r["a1_deg_yok"]}; hızlı haksız %${h["haksiz"]} (${h["kirmizi"]}/${h["degerlendirilen"]}) değ.yok %${h["deg_yok_pct"]}; sınıf taşınan ${ok.korSinifTasinan}")
                }
            }
            sonuc[ad] = linkedMapOf("parti" to line.name, "sonuc" to kayitSonuc)
        }
        File(File(ozel, "cikti-a1").apply { mkdirs() }, "bas-uc-$yari" + (System.getenv("BAS_UC_EK") ?: "") + ".json").writeText(Json.write(sonuc))
    }

    private fun pct(k: Int, n: Int): Double? = if (n == 0) null else Math.round(10000.0 * k / n) / 100.0

    /** Taban a1 ölçümü #65'in önbelleğindeki temiz perde iziyle bit bit aynı mı (yalnız bilgi). */
    private fun tabanDenetimi(ozel: File, ses: FloatArray, line: VoiceLine, son: List<PitchSample>, ad: String) {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        val bb = java.nio.ByteBuffer.allocate(ses.size * 4); bb.asFloatBuffer().put(ses); md.update(bb.array())
        md.update("g7-olcer-1|${line.id}|null|null|null|null|null|a2kor0".toByteArray())
        val f = File(ozel, "onbellek/perde/" + md.digest().joinToString("") { "%02x".format(it) } + ".bin")
        if (!f.exists()) { println("BASUC $ad taban denetimi: #65 önbelleği yok"); return }
        val c = java.io.DataInputStream(f.inputStream().buffered()).use { d -> List(d.readInt()) { _ -> val t = d.readDouble(); val m = d.readDouble(); PitchSample(t, m.takeIf { v -> !v.isNaN() }, d.readBoolean()) } }
        println("BASUC $ad taban denetimi: #65 önbelleğiyle ${if (c == son) "bit bit aynı" else "FARKLI (${c.size} / ${son.size})"}")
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
}
