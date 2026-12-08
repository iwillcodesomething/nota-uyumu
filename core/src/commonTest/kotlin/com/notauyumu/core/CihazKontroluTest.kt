package com.notauyumu.core

import com.notauyumu.core.paket.Json
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Görev 7 §6.3: cihaz kontrolü hesapları ve rapor biçimi. */
class CihazKontroluTest {
    @Test
    fun seviyeGurultuTabaniVeSes() {
        val sr = 16000
        val r = kotlin.random.Random(1)
        val sessiz = FloatArray(sr) { ((r.nextDouble() - 0.5) * 0.002).toFloat() } // ~ -65 dBFS
        val sesli = FloatArray(sr) { (0.25 * sin(2 * PI * 220 * it / sr)).toFloat() } // RMS 0,177 → -15 dBFS
        val s = CihazKontrolu.seviye(sessiz, sesli, sr)
        assertTrue(s.gurultuTabaniDbfs in -70.0..-60.0, "taban ${s.gurultuTabaniDbfs}")
        assertEquals(-15.1, s.sesDbfs, 0.2)
        assertTrue(s.farkDb > 40)
    }

    @Test
    fun akicilikVeYenileme() {
        val araliklar = List(120) { if (it % 20 == 0) 33.3 else 16.7 }
        val a = CihazKontrolu.akicilik(araliklar)!!
        assertEquals(120, a.kareSayisi)
        assertEquals(16.7, a.ortancaMs, 1e-9)
        assertEquals(0.05, a.takilmaOrani, 1e-9)
        assertEquals(59.9, CihazKontrolu.yenilemeHizi(araliklar)!!, 0.1)
        assertNull(CihazKontrolu.akicilik(listOf(16.7, 16.7)))
    }

    @Test
    fun raporJsonVeOzet() {
        val r = CihazKontrolu.Rapor(
            "android", "Samsung SM-S936B", "Android 16", "5.0.0", "07.12.2026 01:00",
            mikrofon = CihazKontrolu.Seviye(-62.4, -18.0), hoparlorMikrofonMs = 140, duyulanBip = 5, toplamBip = 6,
            cikislar = listOf("hoparlör", "kablolu kulaklık"), kulaklikVar = true, dinleGecikmeMs = 52.36,
            omrSn = 12.34, omrTepeBellekMb = 412.0, omrNota = 120, ekranHz = 120.0,
            akicilik = CihazKontrolu.akicilik(List(60) { 8.3 }), atlanan = listOf("ornek"),
        )
        @Suppress("UNCHECKED_CAST") val o = Json.parse(CihazKontrolu.json(r)) as Map<String, Any?>
        assertEquals("nota-uyumu-cihaz-kontrolu", o["bicim"])
        assertEquals(140.0, (o["hoparlorMikrofonMs"] as Number).toDouble())
        assertEquals(52.4, (o["dinleGecikmeMs"] as Number).toDouble())
        val ozet = CihazKontrolu.ozet(r)
        assertTrue("Mikrofon: gürültü tabanı -62,4 dBFS, ses -18 dBFS, fark 44,4 dB" in ozet, ozet)
        assertTrue("Hoparlör-mikrofon gecikmesi: 140 ms (5 / 6 bip duyuldu)" in ozet, ozet)
        assertTrue("Kulaklık: takılı (çıkışlar: hoparlör, kablolu kulaklık)" in ozet, ozet)
        assertTrue("Isınma Korali nota okuma: 12,3 sn, tepe bellek 412 MB, 120 nota" in ozet, ozet)
        assertTrue("Yapılamadı: ornek" in ozet)
    }

    @Test
    fun bosOlcumJsonuBozmaz() {
        val r = CihazKontrolu.Rapor("web", "?", "?", "?", "?", mikrofon = CihazKontrolu.seviye(FloatArray(0), FloatArray(0), 16000))
        val m = (Json.parse(CihazKontrolu.json(r)) as Map<*, *>)["mikrofon"] as Map<*, *>
        assertNull(m["gurultuTabaniDbfs"])
    }

    @Test
    fun webRaporuBipSayisizVeCikisAdlari() {
        val r = CihazKontrolu.Rapor("web", "Mac", "Safari 18", "5.0.0", "?", hoparlorMikrofonMs = 210)
        assertTrue("Hoparlör-mikrofon gecikmesi: 210 ms\n" in CihazKontrolu.ozet(r) + "\n")
        assertEquals("kablolu kulaklık", CihazKontrolu.cikisAdi(CikisAygiti.KABLOLU_KULAKLIK))
        assertEquals(CikisAygiti.entries.size, CikisAygiti.entries.map { CihazKontrolu.cikisAdi(it) }.toSet().size)
    }
}
