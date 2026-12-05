package com.notauyumu.core.kontrol

import com.notauyumu.core.kontrol.SembolikHizalama.KayitNotasi
import com.notauyumu.core.kontrol.SembolikHizalama.YaziliNota
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SembolikHizalamaTest {
    /** Tekrarsız, sözde rastgele bir melodi (4 nota/ölçü, adımlar −4..+4). */
    private fun melodi(n: Int, tohum: Int = 7): List<YaziliNota> {
        val r = Random(tohum); var p = 60
        return (0 until n).map { i -> p = (p + r.nextInt(-4, 5)).coerceIn(50, 75); YaziliNota(i, i / 4 + 1, p, if (i % 3 == 0) 2.0 else 1.0) }
    }

    private fun kaydet(y: List<YaziliNota>, ton: Double, sn: Double = 0.5, bas: Double = 3.0): List<KayitNotasi> {
        var t = bas
        return y.map { val d = it.sureVurus * sn; KayitNotasi(it.midi + ton, t, d).also { t += d } }
    }

    @Test fun ortadakiParcayiTonKaymasiylaBulur() {
        val y = melodi(200)
        val parca = y.subList(80, 120) // ölçü 21–30
        val s = SembolikHizalama.bul(kaydet(parca, ton = -0.4), y)
        val yer = s.yer as YerSonucu.Bulundu
        assertEquals(21, yer.olcuBas)
        assertEquals(30, yer.olcuSon)
        assertEquals(3.0, yer.kayitBasSn, 1e-9)
        assertTrue(s.z >= SembolikHizalama.Z_ESIK)
    }

    @Test fun ilgisizKayittaBulamadim() {
        val y = melodi(200, tohum = 7)
        // Tek tohum kırılgandı (JVM geçti, JS kaldı); 10 ilgisiz melodinin hiçbiri yer bulmamalı.
        for (t in 90 until 100) {
            val s = SembolikHizalama.bul(kaydet(melodi(40, tohum = t), ton = 0.0), y)
            assertTrue(s.yer is YerSonucu.Bulunamadi, "tohum=$t z=${s.z} kapsama=${s.kapsama}")
        }
    }

    @Test fun farkliEserlerdeParcayiBulur() {
        for (t in 1..6) {
            val y = melodi(160, tohum = t)
            val yer = SembolikHizalama.bul(kaydet(y.subList(60, 100), ton = 0.3), y).yer
            assertTrue(yer is YerSonucu.Bulundu && yer.olcuBas == 16, "tohum=$t yer=$yer")
        }
    }

    @Test fun birkacHataliNotayaRagmenBulur() {
        val y = melodi(200)
        val k = kaydet(y.subList(40, 80), ton = 0.0).mapIndexed { i, n -> if (i % 9 == 4) n.copy(midi = n.midi + 1) else n }
        val yer = SembolikHizalama.bul(k, y).yer as YerSonucu.Bulundu
        assertEquals(11, yer.olcuBas)
    }

    @Test fun genelTonAykiriyaDayanikli() {
        val f = List(20) { -30.0 } + listOf(400.0, -500.0)
        assertEquals(-30.0, GenelTonKestirimi.sabit(f)!!, 5.0)
    }
}
