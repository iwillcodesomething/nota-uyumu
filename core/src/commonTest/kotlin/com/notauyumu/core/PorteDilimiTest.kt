package com.notauyumu.core

import com.notauyumu.core.paket.Json
import com.notauyumu.core.porte.PorteDilimi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Görev 7 §5.1 (K-083): porte dilimleri, sürücü verisi ve tekrar açılımında konum. Puanlamaya dokunmaz. */
class PorteDilimiTest {
    /** [olcu] ölçülük 4/4 eser, 120 vuruş/dk (ölçü 2 sn): soprano (sözlü), bas ve piyano eşliği. */
    private fun eser(olcu: Int, form: Form? = null): Score {
        val olculer = (1..olcu).map { i -> Measure(i, "$i", (i - 1) * 2.0, i * 2.0, (0 until 4).map { (i - 1) * 2.0 + it * 0.5 }, quarters = 4.0) }
        var grup = 0
        fun hat(id: String, ad: String, parti: String, perde: (Int) -> Int, soz: Boolean) = VoiceLine(id, ad, parti,
            (1..olcu).flatMap { i -> (0 until 2).map { k -> Note(perde(i), (i - 1) * 2.0 + k, 1.0, i, lyric = if (soz) "la$i$k" else null, chordGroup = grup++) } })
        return Score(
            "Deneme", null,
            listOf(
                hat("s", "Soprano", "Soprano", { 72 }, true),
                // Bas: yalnız 13. ölçüde tiz notalar; anahtar bütün esere göre fa kalmalı
                hat("b", "Bas", "Bas", { if (it == 13) 64 else 43 }, false),
                hat("p", "Piyano", VoiceLine.ACCOMPANIMENT, { 60 }, false),
            ),
            olculer, 120.0, form = form,
        )
    }

    private fun olcuNumaralari(xml: String, parca: String = "P1"): List<String> {
        val p = Regex("<part id=\"$parca\">(.*?)</part>", RegexOption.DOT_MATCHES_ALL).find(xml)!!.groupValues[1]
        return Regex("<measure number=\"([^\"]+)\"").findAll(p).map { it.groupValues[1] }.toList()
    }

    @Test
    fun araliklarOlcuBoyuylaBolunur() {
        assertEquals(listOf(1..8, 9..16, 17..20), PorteDilimi.araliklar(20, 8))
        assertEquals(listOf(1..4), PorteDilimi.araliklar(4, 8))
        assertEquals(emptyList(), PorteDilimi.araliklar(0, 8))
        assertEquals(672 / 8, PorteDilimi.araliklar(672, 8).size)
    }

    @Test
    fun dilimKendiBasinaGecerliVeEslikYok() {
        val s = eser(20)
        val xml = PorteDilimi.xml(s, 9..16)
        assertEquals((9..16).map { "$it" }, olcuNumaralari(xml))
        assertEquals((9..16).map { "$it" }, olcuNumaralari(xml, "P2"))
        assertFalse(xml.contains("<part id=\"P3\">"), "piyano eşliği porteye girmez")
        assertTrue(xml.contains("<divisions>12</divisions>"), "ilk ölçüde bölüm sayısı")
        assertFalse(xml.contains("<metronome>"), "dilime metronom işareti yazılmaz")
        // Bas partisinin 9–16 diliminde 13. ölçünün tiz notalarına rağmen fa anahtarı (bütün esere göre)
        val bas = Regex("<part id=\"P2\">(.*?)</part>", RegexOption.DOT_MATCHES_ALL).find(xml)!!.groupValues[1]
        assertTrue(bas.contains("<sign>F</sign>"), "bas fa anahtarında kalır")
        // Sözler dilimde
        assertTrue(xml.contains("<text>la90</text>") && xml.contains("<text>la161</text>"))
        assertFalse(xml.contains("<text>la81</text>"), "önceki dilimin sözü yok")
        // Tam eserin yazımı değişmedi (varsayılan parametreler)
        val tam = com.notauyumu.core.paket.MusicXmlWriter.write(s)
        assertTrue(tam.contains("<metronome>") && tam.contains("<part id=\"P3\">"))
    }

    @Test
    fun ayarJsonuSurucuIcinTutarli() {
        val s = eser(20)
        @Suppress("UNCHECKED_CAST")
        val a = Json.parse(PorteDilimi.ayarJson(s, "b", 8)) as Map<String, Any?>
        assertEquals(12.0, (a["bolum"] as Number).toDouble())
        assertEquals(listOf("Soprano", "Bas"), a["partiler"])
        assertEquals(1.0, (a["parti"] as Number).toDouble())
        val olculer = a["olculer"] as List<List<Any?>>
        assertEquals(20, olculer.size)
        assertEquals(listOf(2.0, 4.0, 48.0, 48.0), olculer[1].take(4).map { (it as Number).toDouble() })
        val notalar = a["notalar"] as List<List<Number>>
        assertEquals(40, notalar.size, "hattın her notası")
        // 2. ölçünün ikinci notası (ölçüde iki ikilik): mutlak bölüm 48 + 24, iki çeyrek
        assertEquals(listOf(72.0, 96.0), notalar[3].map { it.toDouble() })
        assertEquals(listOf(listOf(1.0, 8.0), listOf(9.0, 16.0), listOf(17.0, 20.0)), (a["dilimler"] as List<List<Number>>).map { l -> l.map { it.toDouble() } })
        // Eşlik hattı seçilirse parti -1 (porte yalnız söylenen hatları gösterir)
        @Suppress("UNCHECKED_CAST")
        val e = Json.parse(PorteDilimi.ayarJson(s, "p")) as Map<String, Any?>
        assertEquals(-1.0, (e["parti"] as Number).toDouble())
        assertEquals(emptyList<Any?>(), e["notalar"])
    }

    @Test
    fun tekrarAcilimindaPorteCalinmaSirasiyla() {
        // 1–2 :‖ 3–4 → çalınma sırası 1 2 1 2 3 4
        val s = eser(4, Form(tekrarSon = setOf(2))).formaGoreAc()
        assertEquals(listOf("1", "2", "1", "2", "3", "4"), s.measures.map { it.label })
        val xml = PorteDilimi.xml(s, 1..6)
        assertEquals(listOf("1", "2", "1", "2", "3", "4"), olcuNumaralari(xml))
        // Tekrarın içindeki an (5. sn: 3. çalınan ölçü = yazılı 1. ölçü) porte üzerinde 3. ölçüdedir
        assertEquals(2 to 12, PorteDilimi.konum(s, 4.5))
        // İkinci dilim (5–6) yazılı 3–4'ü verir
        assertEquals(listOf("3", "4"), olcuNumaralari(PorteDilimi.xml(s, 5..6)))
    }

    @Test
    fun dilimSinirindanTasanNotaKesilir() {
        // 2. ölçünün ortasından 3. ölçünün ortasına uzun nota (Re5, sözlü): 1–2 dilimi 2. ölçünün sonunda keser (dilim
        // sonunda bağ çizilmez); 3–4 dilimi başında sözsüz gösterir
        val base = eser(4)
        val uzun = Note(74, 3.0, 2.0, 2, lyric = "uzun", chordGroup = 999)
        val s = base.copy(lines = base.lines.map { l -> if (l.id == "s") l.copy(notes = (l.notes.filter { it.startSec != 3.0 && it.startSec != 4.0 } + uzun).sortedBy { it.startSec }) else l })
        val ilk = PorteDilimi.xml(s, 1..2)
        val ikinci = PorteDilimi.xml(s, 3..4)
        assertTrue(ilk.contains("<step>D</step>"), "ilk dilimde görünür")
        assertTrue(ikinci.contains("<step>D</step>"), "ikinci dilimin başında görünür")
        assertTrue(ilk.contains("<text>uzun</text>") && !ikinci.contains("<text>uzun</text>"), "söz yalnız kendi diliminde")
        assertEquals(listOf("1", "2"), olcuNumaralari(ilk))
        assertEquals(listOf("3", "4"), olcuNumaralari(ikinci))
    }
}
