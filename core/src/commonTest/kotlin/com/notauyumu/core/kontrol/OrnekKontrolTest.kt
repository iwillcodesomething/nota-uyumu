package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class OrnekKontrolTest {
    /** 24 ölçü, ölçü başına 4 çeyrek nota; tek parti. */
    private fun eser(): Score {
        val notalar = (0 until 96).map { i -> Note(60 + (i % 7), i * 0.5, 0.5, i / 4 + 1, null, i) }
        val olculer = (0 until 24).map { Measure(it + 1, "${it + 1}", it * 2.0, (it + 1) * 2.0, listOf(it * 2.0, it * 2.0 + 0.5, it * 2.0 + 1.0, it * 2.0 + 1.5), 4.0) }
        return Score("Deneme", null, listOf(VoiceLine("alto", "Alto", "Alto", notalar)), olculer, 120.0)
    }

    private fun girdi(baslangic: Int? = null, parti: String = "alto") =
        KontrolGirdisi(FloatArray(100), 22050, eser(), "e1", parti, baslangicOlcusu = baslangic)

    private fun calistir(mod: OrnekKontrol.Mod = OrnekKontrol.Mod.NORMAL, g: KontrolGirdisi = girdi(), tohum: Long = 7L) =
        OrnekKontrol(tohum, mod).kontrolEt(g) { _, _ -> }

    @Test fun deterministik() {
        assertEquals(calistir(), calistir())
        assertNotEquals(calistir(), calistir(tohum = 99L))
    }

    @Test fun bolumSekizOnAltiOlcuVeCogunluDogru() {
        val s = calistir()
        val y = assertIs<YerSonucu.Bulundu>(s.yer)
        assertTrue(y.olcuSon - y.olcuBas + 1 in 8..16, "ölçü sayısı")
        assertTrue(s.notalar.all { it.olcu in y.olcuBas..y.olcuSon })
        val dogru = s.notalar.count { it.durum == NotaDurumu.DOGRU }
        assertTrue(dogru * 2 > s.notalar.size, "çoğu doğru: $dogru / ${s.notalar.size}")
        val degerlendirilen = s.notalar.size - s.notalar.count { it.durum == NotaDurumu.DEGERLENDIRILEMEDI }
        assertEquals(dogru.toDouble() / degerlendirilen, s.dogruOrani!!, 1e-9)
    }

    @Test fun hataTurleriVeGriNedenleriVar() {
        val s = calistir()
        val turler = s.hatalar.map { it.tur }.toSet()
        assertTrue(turler.containsAll(listOf(HataTuru.PERDE, HataTuru.OKTAV, HataTuru.ERKEN, HataTuru.GEC, HataTuru.EKSIK_NOTA)), "$turler")
        val gri = s.notalar.filter { it.durum == NotaDurumu.DEGERLENDIRILEMEDI }.mapNotNull { it.griNeden }.toSet()
        assertTrue(gri.size >= 2, "gri nedenler: $gri")
        assertEquals(-15.0, s.ton!!.kaymaCent)
        // her hata, notalardaki HATALI bir notaya denk gelir
        val hataliIdx = s.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }.toSet()
        assertEquals(hataliIdx, s.hatalar.flatMap { it.notaIndeksleri }.toSet())
        assertTrue(!s.eslikNedeniyleGuvenilmez)
    }

    @Test fun bulunamadiModuBaslangicOlcusuyleCozulur() {
        val b = calistir(OrnekKontrol.Mod.BULUNAMADI)
        assertIs<YerSonucu.Bulunamadi>(b.yer)
        assertTrue(b.notalar.isEmpty())
        val c = calistir(OrnekKontrol.Mod.BULUNAMADI, girdi(baslangic = 5))
        assertEquals(5, assertIs<YerSonucu.Bulundu>(c.yer).olcuBas)
    }

    @Test fun eslikliModGuvenilmezIsaretler() {
        assertTrue(calistir(OrnekKontrol.Mod.ESLIKLI).eslikNedeniyleGuvenilmez)
    }

    @Test fun jsonGidisDonusVeIlerleme() {
        val adimlar = ArrayList<Double>()
        val s = OrnekKontrol().kontrolEt(girdi(parti = "Alto")) { _, o -> adimlar += o }
        // JSON ondalıkları yuvarlar; kararlı olan şey yazıldıktan sonraki hâldir
        assertEquals(s.json(), KontrolSonucu.json(s.json()).json())
        assertTrue(adimlar.isNotEmpty() && adimlar.zipWithNext().all { (a, b) -> b >= a } && adimlar.last() <= 1.0)
    }
}
