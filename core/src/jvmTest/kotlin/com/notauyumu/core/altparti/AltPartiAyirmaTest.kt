package com.notauyumu.core.altparti

import com.notauyumu.core.AltParti
import com.notauyumu.core.AltPartiYolu
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.Note
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * EK3 X3 DoD: akorlu porteden (ve MusicXML ses ayrımından) 1./2. alt parti notalarının doğru çıkarılması ≥ %98, her parti
 * (Soprano, Alto, Tenor, Bas) için ayrı test. Külliyat: [AltPartiKulliyati] (sentetik; her partide 40 akorlu, 20 ses
 * ayrımlı, 10 tek sesli parça). Doğruluk: doğru çıkarılan nota / (doğru cevaptaki nota + fazladan nota); bir nota perde,
 * başlangıç ve süresi (±1 ms) tutarsa doğrudur. "Değerlendirilemedi": parti bölünemedi (aday değil). Kendiliğinden
 * seçilen yol da denetlenir (akor → AKOR, ses → SES, tek → ORTAK). Sonuç build/altparti/ayirma-<parti>.txt'ye yazılır.
 */
class AltPartiAyirmaTest {
    private fun dogru(a: Note, b: AltPartiKulliyati.N) = a.midi == b.midi && abs(a.startSec - b.basSn) < 1e-3 && abs(a.durationSec - b.sureSn) < 1e-3

    /** (doğru, doğru cevaptaki, fazladan) */
    private fun karsilastir(cikan: List<Note>, cevap: List<AltPartiKulliyati.N>): Triple<Int, Int, Int> {
        val kalan = cikan.toMutableList()
        var d = 0
        for (c in cevap) { val i = kalan.indexOfFirst { dogru(it, c) }; if (i >= 0) { kalan.removeAt(i); d++ } }
        return Triple(d, cevap.size, kalan.size)
    }

    private fun olc(aile: Char) {
        val satirlar = ArrayList<String>()
        var dogruTop = 0; var cevapTop = 0; var fazlaTop = 0; var degYok = 0; var yolHata = 0; var parca = 0
        val plan = List(40) { AltPartiKulliyati.Yazim.AKOR } + List(20) { AltPartiKulliyati.Yazim.SES } + List(10) { AltPartiKulliyati.Yazim.TEK }
        plan.forEachIndexed { i, yazim ->
            val p = AltPartiKulliyati.uret(aile, yazim, i + 1)
            parca++
            val eser = MusicXmlParser.parse(p.xml.encodeToByteArray())
            val aday = AltParti.adaylar(eser).firstOrNull { it.partName == p.ad }
            if (aday == null) { degYok++; satirlar += "${p.tohum} $yazim değerlendirilemedi (aday yok)"; return@forEachIndexed }
            val beklenen = when (yazim) { AltPartiKulliyati.Yazim.AKOR -> AltPartiYolu.AKOR; AltPartiKulliyati.Yazim.SES -> AltPartiYolu.SES; else -> AltPartiYolu.ORTAK }
            if (aday.oneri != beklenen) yolHata++
            val bolunmus = AltParti.bol(eser, p.ad)
            // Kayıpsız taşınır (nota.json sürüm 2) ve öbür partiler değişmez
            val geri = ScoreCodec.decode(ScoreCodec.encode(bolunmus))
            assertEquals(ScoreCodec.encode(bolunmus), ScoreCodec.encode(geri))
            for (l in eser.lines.filter { it.partName != p.ad }) assertEquals(l, bolunmus.lines.first { it.id == l.id })
            val h1 = geri.lines.first { it.name == AltParti.ad(p.ad, 1) }
            val h2 = geri.lines.first { it.name == AltParti.ad(p.ad, 2) }
            val (d1, c1, f1) = karsilastir(h1.notes, p.t1)
            val (d2, c2, f2) = karsilastir(h2.notes, p.t2)
            dogruTop += d1 + d2; cevapTop += c1 + c2; fazlaTop += f1 + f2
            satirlar += "${p.tohum} $yazim yol=${aday.oneri} 1: $d1/$c1 (+$f1) 2: $d2/$c2 (+$f2)"
        }
        val oran = dogruTop.toDouble() / (cevapTop + fazlaTop)
        val ozet = "ALTPARTI_AYIRMA ${AltPartiKulliyati.AD[aile]}: doğruluk %.2f%% ($dogruTop/${cevapTop + fazlaTop} nota, fazladan $fazlaTop), değerlendirilemedi $degYok/$parca (%%%.1f), yanlış yol $yolHata".format(oran * 100, 100.0 * degYok / parca)
        println(ozet)
        File("build/altparti").apply { mkdirs() }.resolve("ayirma-$aile.txt").writeText((listOf(ozet) + satirlar).joinToString("\n") + "\n")
        assertEquals("değerlendirilemedi", 0, degYok)
        assertEquals("kendiliğinden seçilen yol", 0, yolHata)
        assertTrue(ozet, oran >= 0.98)
    }

    @Test fun soprano() = olc('S')
    @Test fun alto() = olc('A')
    @Test fun tenor() = olc('T')
    @Test fun bas() = olc('B')
}
