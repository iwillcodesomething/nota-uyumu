package com.notauyumu.core

import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import org.junit.Test
import java.io.File

/**
 * EK §2.4: "notada olmayan ses" payının kaynağı (J'entends %14–20). Yerel; GERCEK_SES=1 ve GercekSesTest önbellekleri.
 *
 * KayitAnalizi.aciklanmayanPay'ın saydığı her (kare, perde) etkinliği Hakem sınıflarına ayrılır:
 *  - HIZALAMA_HATASI: aynı ses (oktav ve ±1 yarım ses affıyla) notada ±0,2 sn içinde çalıyor (başlangıç/bitiş kayması);
 *  - HESAPLAMA (hesaplama hatası): o anda çalan bir notanın 3., 5., 6. ya da 7. harmoniği (oktav katlama bunları affetmez);
 *  - OMR_HATASI: gözle doğrulanmış doğru notada (testdata-ozel/dogru/<eser>.txt) o anda çalıyor ama okunan notada yok;
 *  - DUZENLEME_FARKI: kalan payın ölçü içinde yoğunlaştığı (ölçü payı ≥ %30) ölçülerde;
 *  - BELIRSIZ: geri kalan.
 * Çıktı: testdata-ozel/hakem/<kayıt>-fazla.json (yalnız sayılar), ölçü başına pay.
 */
class NotadaOlmayanTest {
    @Test
    fun notadaOlmayanSesinKaynagi() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        GercekSesTest.ortamAyarlari()
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        val yalniz = (System.getenv("GERCEK_KAYIT") ?: "jentends_le_moulin.mp3,J_etends_le_moulin_-_Alto_Bas.m4a,Jentends_le_moulin_soprano-tenor.m4a").split(',').toSet()
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            if (ad !in yalniz) continue
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/" + (System.getenv("SKOR_DIZIN") ?: "skor") + "/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: continue
            val dogru = dogruNotalar(ozel, eserAd, o.eser)
            val d = KayitAnalizi.aciklanmayanDokum(o.eser, act, dogru = dogru)
            val toplam = d.toplam.toDouble().coerceAtLeast(1.0)
            println("FAZLA $ad pay=%.3f (toplam ${d.toplam} etkinlik): ".format(d.pay) + d.siniflar.entries.joinToString { "${it.key}=${it.value} (%.1f%%)".format(100 * it.value / toplam) })
            println("FAZLA $ad ölçü payı ≥%30: " + d.olcuPayi.withIndex().filter { it.value >= 0.3 }.joinToString { "${o.eser.measures[it.index].label}:%.0f".format(it.value * 100) })
            File(ozel, "hakem").mkdirs()
            File(ozel, "hakem/$ad-fazla.json").writeText(Json.write(linkedMapOf("kayit" to ad, "pay" to d.pay, "toplam" to d.toplam, "siniflar" to d.siniflar,
                "olcuPayi" to o.eser.measures.mapIndexed { i, m -> listOf(m.label, d.olcuPayi[i]) })))
        }
    }

    /**
     * Doğru notanın kayıt zamanına taşınmış hali: okunan notayla aynı ölçü ve sıradaki nota, doğru perdesiyle (yalnız doğru
     * notanın kapsadığı ölçüler). Piyano doğru notada yok; ses partileri parti sırasıyla (S, A, D → okunan 2., 3., Solo) eşlenir.
     */
    private fun dogruNotalar(ozel: File, eserAd: String, eser: Score): List<Note>? {
        val ad = GercekPuanTest.PDF_DOGRU[eserAd] ?: return null
        val pdf = Hakem.pdfOku(File(ozel, "dogru/$ad.txt"))
        if (pdf.isEmpty()) return null
        val out = ArrayList<Note>()
        for (l in eser.lines.filter { !it.accompaniment }) {
            val tur = KayitAnalizi.sesTurleri(eser)[l.id]
            val anahtar = when { l.name.startsWith("Solo") -> "D"; tur != null -> Hakem.kisaltma(tur); else -> null } ?: continue
            val p = pdf[anahtar] ?: continue
            val sira = HashMap<Int, Int>()
            for (n in l.notes.distinctBy { it.chordGroup }.sortedBy { it.startSec }) {
                val i = sira.getOrDefault(n.measureIndex, 0); sira[n.measureIndex] = i + 1
                val etiket = eser.measures.getOrNull(n.measureIndex - 1)?.label ?: continue
                val dp = p[etiket]?.getOrNull(i) ?: continue
                out += n.copy(midi = dp)
            }
        }
        return out
    }
}
