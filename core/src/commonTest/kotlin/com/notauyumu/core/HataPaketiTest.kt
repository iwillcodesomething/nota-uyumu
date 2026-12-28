package com.notauyumu.core

import com.notauyumu.core.hata.HataAnalizi
import com.notauyumu.core.hata.HataBilgisi
import com.notauyumu.core.hata.HataPaketi
import com.notauyumu.core.hata.HataSorunu
import com.notauyumu.core.hata.KayitSesi
import com.notauyumu.core.hata.Zip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** EK3 X0: hata paketi şemasının gidiş-dönüşü (JVM ve JS aynı kod, aynı bayt). */
class HataPaketiTest {
    private val notalar = listOf(Note(60, 0.0, 1.0, 1, null, 1), Note(62, 1.0, 1.0, 1, null, 2), Note(64, 2.0, 1.0, 2, null, 3))
    private val parti = VoiceLine("p1-v1", "Bas", "Bas", notalar)
    private val olculer = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0, 1.0), 2.0), Measure(2, "2", 2.0, 3.0, listOf(2.0), 1.0))

    /** 100 kare/sn; ikinci nota yarım ses tiz, üçüncü notanın ikinci yarısı sessiz ve güvensiz. */
    private val kareler = (0 until 300).map { i ->
        val t = i * 0.01
        when {
            t < 1.0 -> PitchSample(t, 60.02)
            t < 2.0 -> PitchSample(t, 63.0)
            t < 2.5 -> PitchSample(t, 64.0)
            else -> PitchSample(t, null, guvenilir = false)
        }
    }

    private fun rapor() = Scorer.evaluate(parti, olculer, kareler, ScoringSettings.toleransla(25.0))

    private fun bilgi(onay: Boolean) = HataBilgisi(
        uygulamaSurumu = "4.1.0-deneme.1", uygulamaKodu = 410L, platform = "android", cihaz = "Deneme Telefon, Android 15",
        tarih = "2026-12-03T14:05:09", eserBaslik = "Test Korali", eserId = "test-korali", lineId = "p1-v1", partiAdi = "Bas",
        ilkOlcu = 1, sonOlcu = 2, ilkOlcuEtiketi = "1", sonOlcuEtiketi = "2",
        ayarlar = linkedMapOf("tempoYuzde" to 100L, "gecikmeMs" to 120L, "toleransCent" to 25L, "oktavAffet" to false, "yol" to "kulaklik", "kendiDuzey" to 0.9),
        not = "burada doğru söyledim \"tırnak\"\nikinci satır", onay = onay,
    )

    @Test
    fun dosyaAdiTarihten() {
        assertEquals("nota-uyumu-hata-20261203-140509.zip", HataPaketi.dosyaAdi("2026-12-03T14:05:09"))
        assertEquals("nota-uyumu-hata-20260102-030405.zip", HataPaketi.dosyaAdi("2026-01-02T03:04:05.123+03:00"))
        assertFailsWith<IllegalArgumentException> { HataPaketi.dosyaAdi("dün") }
    }

    @Test
    fun analizGidisDonus() {
        val r = rapor()
        val a = HataAnalizi.kur(kareler.shuffled(kotlin.random.Random(3)), r, linkedMapOf("kalibrasyon" to null, "oktavKarari" to "oktav_supheli=0"))
        val geri = HataAnalizi.oku(a.json())
        // JSON'da sayılar 6 ondalık haneye yuvarlanır: karşılaştırma yazılmış biçim üzerinden (ikinci yazım aynı bayt)
        assertEquals(a.json(), geri.json())
        assertEquals(a.kareler.map { it.guvenilir }, geri.kareler.map { it.guvenilir })
        assertEquals(300, geri.kareler.size)
        // Kareler zaman sırasında; Hz MIDI'den
        assertTrue(geri.kareler.zipWithNext().all { (x, y) -> x.t <= y.t })
        assertEquals(261.6, geri.kareler.first().hz!!, 0.5)
        assertEquals(r.notes.size, geri.notalar.size)
        assertEquals(r.overall, geri.genel, 1e-6)
        // CSV'deki alanlar: neden kodu ve değerlendirildi bilgisi korunur
        assertEquals(r.notes.map { it.neden?.name }, geri.notalar.map { it.neden })
        assertEquals("Do4", geri.notalar.first().nota)
    }

    @Test
    fun bilgiGidisDonus() {
        val b = bilgi(onay = true)
        val geri = HataBilgisi.oku(b.json())
        assertEquals(b, geri)
        assertTrue(b.json().startsWith("{\"bicim\":\"nota-uyumu-hata\",\"surum\":1,"))
        assertFailsWith<IllegalArgumentException> { HataBilgisi.oku("{\"bicim\":\"baska\",\"surum\":1}") }
        assertFailsWith<IllegalArgumentException> { HataBilgisi.oku("{\"bicim\":\"nota-uyumu-hata\",\"surum\":99}") }
    }

    @Test
    fun sorunTuruGidisDonus() {
        // V1: seçilen sorun türü yazılır ve okunur; seçimsiz paket "sorun" anahtarı taşımaz (eski paketle aynı bayt)
        for (s in HataSorunu.HEPSI) {
            val b = bilgi(onay = false).copy(sorun = s)
            assertEquals(b, HataBilgisi.oku(b.json()))
            assertTrue(b.json().contains("\"sorun\":\"$s\""))
        }
        val secimsiz = bilgi(onay = false)
        assertTrue(!secimsiz.json().contains("sorun"))
        assertEquals(null, HataBilgisi.oku(secimsiz.json()).sorun)
        // Bilinmeyen değer yok sayılır (ileride eklenen tür eski okuyucuyu bozmaz)
        val bilinmeyen = secimsiz.json().replaceFirst("\"hamKayitVar\"", "\"sorun\":\"uzayli\",\"hamKayitVar\"")
        assertEquals(null, HataBilgisi.oku(bilinmeyen).sorun)
    }

    @Test
    fun onayYokkenKayitGirmez() {
        val ses = KayitSesi(ShortArray(22050) { (it % 100 * 100).toShort() }, 22050, -0.25)
        val a = HataAnalizi.kur(kareler, rapor())
        val onaysiz = Zip.oku(HataPaketi.paketle(bilgi(onay = false), a, ses))
        assertEquals(setOf(HataPaketi.HATA, HataPaketi.ANALIZ), onaysiz.keys)
        val b0 = HataBilgisi.oku(onaysiz.getValue(HataPaketi.HATA).decodeToString())
        assertFalse(b0.hamKayitVar); assertFalse(b0.onay); assertNull(b0.kayit)

        val onayli = Zip.oku(HataPaketi.paketle(bilgi(onay = true), a, ses))
        assertEquals(listOf(HataPaketi.HATA, HataPaketi.ANALIZ, HataPaketi.KAYIT), onayli.keys.toList())
        val b1 = HataBilgisi.oku(onayli.getValue(HataPaketi.HATA).decodeToString())
        assertTrue(b1.hamKayitVar); assertTrue(b1.onay)
        assertEquals(22050, b1.kayit!!.hiz); assertEquals(1.0, b1.kayit!!.sureSn, 1e-9); assertEquals(-0.25, b1.kayit!!.baslangicSn, 1e-9)
        val (pcm, hiz) = HataPaketi.wavOku(onayli.getValue(HataPaketi.KAYIT))
        assertEquals(22050, hiz)
        assertTrue(ses.ornekler.contentEquals(pcm))
        assertEquals(a.json(), onayli.getValue(HataPaketi.ANALIZ).decodeToString())

        // Onay var ama ses yok (ör. deneysel hoparlör modu): kayit.wav yok, hamKayitVar false
        val sessiz = Zip.oku(HataPaketi.paketle(bilgi(onay = true), a, null))
        assertFalse(HataPaketi.KAYIT in sessiz)
        assertFalse(HataBilgisi.oku(sessiz.getValue(HataPaketi.HATA).decodeToString()).hamKayitVar)
    }

    @Test
    fun zipAyniIcerikAyniBayt() {
        val d = linkedMapOf("a.txt" to "merhaba".encodeToByteArray(), "ğüşİ/b.bin" to ByteArray(1000) { it.toByte() })
        val z1 = Zip.yaz(d); val z2 = Zip.yaz(d)
        assertTrue(z1.contentEquals(z2))
        val geri = Zip.oku(z1)
        assertEquals(d.keys, geri.keys)
        d.forEach { (k, v) -> assertTrue(v.contentEquals(geri.getValue(k))) }
        // Bilinen CRC-32 ("123456789" → CBF43926)
        assertEquals(0xCBF43926.toInt(), Zip.crc32("123456789".encodeToByteArray()))
    }
}
