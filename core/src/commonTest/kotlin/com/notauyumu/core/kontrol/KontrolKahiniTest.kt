package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * K-076 ayrıştırma tablosu: ölçüm kâhini ([KontrolKahini], `KONTROL_KAHIN_TAM`). Boş kâhin sonucu değiştirmez (bit bit aynı);
 * verilen yer sonucun yeridir (referanslı, kalıntı yolu ve eşliksiz); verilen hiza motorun referans hizalamasının yerine geçer.
 * Sentetik, telifsiz ([KalintiSentez]).
 */
class KontrolKahiniTest {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)
    private val kalintili = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar()))

    /** Sentezde referans sn = nota sn + 0,5 (tempo eğrisi yok); eşleme iki noktadan. */
    private fun kahinHiza(o: KalintiSentez.Ornek): KalintiTemizleyici.ReferansHizasi {
        val d = o.eser.durationSec
        return KalintiTemizleyici.ReferansHizasi(o.hiza.parcalar, 0.5, ReferansNotaEslemesi(doubleArrayOf(0.5, 0.5 + d), doubleArrayOf(0.0, d), 1.0))
    }

    private fun girdi(o: KalintiSentez.Ornek, kahin: KontrolKahini?, referansli: Boolean = true) = KontrolGirdisi(o.kayit, sr, o.eser, "kahin", "Soprano",
        calinanReferans = if (referansli) o.referans else null, calinanReferansOrnekleme = if (referansli) sr else 0, kahin = kahin)

    @Test fun bosKahin_bitBitAyni() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 6.0, tohum = 41)
        for (m in listOf(UrunKontrol.motor(), kalintili)) for (ref in listOf(true, false)) {
            val a = m.kontrolEt(girdi(o, null, ref)) { _, _ -> }
            val b = m.kontrolEt(girdi(o, KontrolKahini(), ref)) { _, _ -> }
            assertEquals(a.json(), b.json(), "boş kâhin sonucu değiştirdi (referanslı=$ref)")
        }
    }

    @Test fun verilenYer_sonucunYeri() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 42)
        val k = KontrolKahini(2..3, kahinHiza(o))
        for (m in listOf(UrunKontrol.motor(), kalintili)) {
            val y = m.kontrolEt(girdi(o, k)) { _, _ -> }.yer
            assertIs<YerSonucu.Bulundu>(y); assertEquals(2, y.olcuBas); assertEquals(3, y.olcuSon)
        }
        // eşliksiz: referans yok, yalnız yer kâhini
        val y = UrunKontrol.motor().kontrolEt(girdi(o, KontrolKahini(2..3), referansli = false)) { _, _ -> }.yer
        assertIs<YerSonucu.Bulundu>(y); assertEquals(2, y.olcuBas); assertEquals(3, y.olcuSon)
    }

    @Test fun verilenHiza_motorHizasininYerine_yanlisYakalanir() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 23)
        val g = girdi(o, KontrolKahini(hiza = kahinHiza(o)))
        assertEquals(SembolikKontrolMotoru.KAHIN_Z, SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar()).referansOnHizala(g)!!.hizalama.enIyiZ)
        val s = kalintili.kontrolEt(g) { _, _ -> }
        assertIs<YerSonucu.Bulundu>(s.yer)
        for (i in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && (it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV) }, "nota $i yakalanmadı: ${s.hatalar}")
        val temiz = s.notalar.filter { it.notaIndeksi !in yanlis.keys && it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
        assertTrue(temiz.none { it.durum == NotaDurumu.HATALI }, "haksız kırmızı: ${temiz.filter { it.durum == NotaDurumu.HATALI }}")
    }
}
