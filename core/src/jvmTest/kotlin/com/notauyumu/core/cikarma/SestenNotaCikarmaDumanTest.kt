package com.notauyumu.core.cikarma

import com.notauyumu.core.SwiftF0
import com.notauyumu.core.SwiftF0Sonuc
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.round

/**
 * EK3 X4 (A) duman: `scripts/x4_nota_olc.py --n 10`'un parçalarında (dev, eşit aralıklı 10 parça) Kotlin
 * [SestenNotaCikarma]'nın M-X4.1 F1'i, Python "swiftf0_yalin_nb" satırıyla karşılaştırılır. Yalnız X4_DUMAN=1 ile
 * koşar (külliyat testdata-ozel'de, depoda yok); varsayılanda atlanır. X4_DUMAN_PY=<x4_nota_olc --cikti JSON'u> verilirse
 * parça başına eşleşen ve tahmin sayısı ile mikro F1 Python'la aynı olmalı. Sonuç core/build/x4/x4-duman-kotlin.json.
 * Ölçüt Python `nota_eslestir`/`nota_olcutu` ile aynı (başlangıç ±50 ms, perde ±50 c, açgözlü birebir eşleme); doğru
 * cevap `x4_ortak.etiket_oku` ile aynı (etiket.json + kesilen kayıtta etiket_kesik.json, K-047 a).
 */
class SestenNotaCikarmaDumanTest {
    private class Ref(val bas: Double, val son: Double, val midi: Int, val merkezCent: Double)

    /** x4_ortak.nota_eslestir */
    private fun eslestir(ref: List<Ref>, tah: List<CikanNota>): Int {
        data class Cift(val fark: Double, val i: Int, val j: Int)
        val ciftler = ArrayList<Cift>()
        for ((i, r) in ref.withIndex()) for ((j, t) in tah.withIndex()) {
            if (abs(t.basSn - r.bas) <= 0.05 + 1e-9 && abs(100.0 * t.midi - r.merkezCent) <= 50.0) ciftler += Cift(abs(t.basSn - r.bas), i, j)
        }
        ciftler.sortWith(compareBy<Cift>({ it.fark }, { it.i }, { it.j }))
        val ri = HashSet<Int>(); val tj = HashSet<Int>()
        var n = 0
        for (c in ciftler) { if (c.i in ri || c.j in tj) continue; ri += c.i; tj += c.j; n++ }
        return n
    }

    /** x4_nota_olc.parcalari_sec(n = 10, yari = hepsi): temiz.wav'lı parçalar, ad sırası, np.linspace(0, L − 1, 10).round(). */
    private fun parcalar(kok: File): List<File> {
        val hep = File(kok, "dev").listFiles { f -> File(f, "ses/temiz.wav").isFile }!!.sortedBy { it.name }
        val adim = (hep.size - 1) / 9.0
        return (0 until 10).map { i -> hep[(if (i == 9) (hep.size - 1).toDouble() else round(i * adim)).toInt()] }
    }

    /**
     * Tanı (fark ararken): X4_DUMAN_X16=<dizin> ve <dizin>/<parça>.x16 (Python'un 16 kHz'e örneklediği ses, float32 LE)
     * varsa Kotlin yeniden örnekleyicisi yerine o kullanılır; ayrıca X4_DUMAN_PYPERDE=1 ve <parça>.swift.tsv (hz, güven)
     * varsa Python'un SwiftF0 izi. Yoksa null (ürün yolu).
     */
    private fun tani(ad: String, x: FloatArray, sr: Int): List<CikanNota>? {
        val dizin = System.getenv("X4_DUMAN_X16") ?: return null
        val f = File(dizin, "$ad.x16").takeIf { it.isFile } ?: return null
        val bb = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        val x16 = FloatArray(bb.remaining()) { bb.get(it) }
        val izDosya = File(dizin, "$ad.swift.tsv")
        val perde = if (System.getenv("X4_DUMAN_PYPERDE") == "1" && izDosya.isFile) {
            val s = izDosya.readLines().filter { it.isNotBlank() }.map { l -> l.split("\t").map { it.toDouble() } }
            SwiftF0Sonuc(DoubleArray(s.size) { it * SwiftF0.HOP / 16000.0 }, DoubleArray(s.size) { s[it][0] },
                DoubleArray(s.size) { s[it][1] }, DoubleArray(s.size))
        } else SwiftF0.detect(x16, 16000)
        return SestenNotaCikarma.perdeden(x, sr, x16, perde).notalar
    }

    @Suppress("UNCHECKED_CAST")
    @Test
    fun pythonIleAyniF1() {
        assumeTrue("X4_DUMAN=1 ile koşar", System.getenv("X4_DUMAN") == "1")
        val kok = KulliyatVeri.kok() ?: error("külliyat yok (KULLIYAT_DIZIN)")
        val py = System.getenv("X4_DUMAN_PY")?.let { Json.parse(File(it).readText()) as Map<String, Any?> }
        val pyParca = (py?.get("parcalar") as List<Map<String, Any?>>?)?.associateBy { it["parca"] as String }
        var e = 0; var nr = 0; var nt = 0
        val satirlar = ArrayList<Map<String, Any?>>()
        var sesSn = 0.0; var ms = 0L
        val farkli = ArrayList<String>()
        for (p in parcalar(kok)) {
            val etiket = KulliyatVeri.json(File(p, "ses/etiket.json"))
            // K-047 a (x4_ortak.etiket_oku): 75 sn'de kesilen kayıtta etiket_kesik.json'un ek notaları da doğru cevaptır
            val kesik = File(p, "ses/etiket_kesik.json")
            if ((etiket["sure"] as Number).toDouble() >= 75.0 - 1e-3) check(kesik.isFile) { "$kesik yok (scripts/x4_etiket_kesik.py)" }
            val ekNotalar = if (kesik.isFile) KulliyatVeri.json(kesik)["ek_notalar"] as List<Map<String, Any?>> else emptyList()
            val ref = ((etiket["notalar"] as List<Map<String, Any?>>) + ekNotalar).map {
                val midi = (it["midi"] as Number).toInt()
                Ref((it["bas"] as Number).toDouble(), (it["son"] as Number).toDouble(), midi,
                    100.0 * midi + (it["dogal_cent"] as Number).toDouble() + (it["kayma_cent"] as Number).toDouble())
            }
            val wav = File(p, "ses/temiz.wav")
            val x = KulliyatVeri.wav(wav)
            val sr = java.nio.ByteBuffer.wrap(wav.readBytes(), 24, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int  // fmt bölümü
            sesSn += x.size.toDouble() / sr
            val t0 = System.nanoTime()
            val tah = tani(p.name, x, sr) ?: SestenNotaCikarma.cikar(x, sr)
            ms += (System.nanoTime() - t0) / 1_000_000
            val es = eslestir(ref, tah)
            e += es; nr += ref.size; nt += tah.size
            val pyS = pyParca?.get(p.name)?.get("nota:swiftf0_yalin_nb") as Map<String, Any?>?
            println("${p.name}: ref ${ref.size} tahmin ${tah.size} eşleşen $es" +
                (pyS?.let { " | Python tahmin ${(it["n_tah"] as Number).toInt()} eşleşen ${(it["eslesen"] as Number).toInt()}" } ?: ""))
            satirlar += mapOf("parca" to p.name, "n_ref" to ref.size, "n_tah" to tah.size, "eslesen" to es)
            if (pyS != null && ((pyS["n_tah"] as Number).toInt() != tah.size || (pyS["eslesen"] as Number).toInt() != es)) {
                farkli += p.name
            }
            File("build/x4").mkdirs()
            File("build/x4/${p.name}.tsv").writeText(tah.joinToString("\n") { "${it.basSn}\t${it.sonSn}\t${it.midi}\t${it.guven}" } + "\n")
        }
        val pr = if (nt > 0) e.toDouble() / nt else 0.0
        val du = if (nr > 0) e.toDouble() / nr else 0.0
        val f1 = if (pr + du > 0) 2 * pr * du / (pr + du) else 0.0
        println("X4 duman Kotlin: F1 ${"%.4f".format(f1)} kesinlik ${"%.4f".format(pr)} duyarlık ${"%.4f".format(du)} " +
            "(n_ref $nr, n_tah $nt, eşleşen $e); ses ${"%.1f".format(sesSn)} sn, süre $ms ms")
        assertEquals("parça başına tahmin/eşleşen sayısı Python'dan farklı: $farkli", emptyList<String>(), farkli)
        val pyF1 = ((py?.get("nota") as Map<String, Any?>?)?.get("swiftf0_yalin_nb") as Map<String, Any?>?)?.get("f1") as Number?
        if (pyF1 != null) {
            println("X4 duman Python: F1 ${"%.4f".format(pyF1.toDouble())}")
            assertEquals("mikro F1 Python'la aynı", pyF1.toDouble(), f1, 1e-12)
        }
        File("build/x4").mkdirs()
        File("build/x4/x4-duman-kotlin.json").writeText(Json.write(mapOf("f1" to f1, "kesinlik" to pr, "duyarlik" to du,
            "n_ref" to nr, "n_tah" to nt, "eslesen" to e, "ses_sn" to sesSn, "sure_ms" to ms, "parcalar" to satirlar)))
    }
}
