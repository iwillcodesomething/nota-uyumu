package com.notauyumu.core.kontrol

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v5 DoD yakalama yöntem H ([KulaklikHizalama], [SembolikKontrolMotoru.Ayar.kulaklikHiza]; ön-kayıt
 * docs/olcumler/v5-dod-yakalama-onkayit.md). Bayrak kapalıyken motor bit bit aynı; kulaklıklı (sızıntısız) sentetik kayıtta
 * hiza koristin sesinden bulunur, geri sarmada parça parça. Sentetik, telifsiz ([KalintiSentez]).
 */
class KulaklikHizalamaTest {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)
    /** Sentezde referans sn = nota sn + 0,5. */
    private fun eslem(o: KalintiSentez.Ornek) = o.eser.durationSec.let { d -> ReferansNotaEslemesi(doubleArrayOf(0.5, 0.5 + d), doubleArrayOf(0.0, d), 1.0) }

    @Test fun bayrakKapali_bitBitAyni() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, tohum = 41, sizintisiz = true)
        // ürün varsayılanı (KontrolAyari()) ve ölçüm motoru: bayrak alanı açıkça false verilse de sonuç aynı
        for (a in listOf(KontrolAyari().motorAyari(), SembolikKontrolMotoru.Ayar())) for (ref in listOf(true, false)) {
            val g = KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano", calinanReferans = if (ref) o.referans else null,
                calinanReferansOrnekleme = if (ref) sr else 0)
            val x = SembolikKontrolMotoru(a).kontrolEt(g) { _, _ -> }
            val y = SembolikKontrolMotoru(a.copy(kulaklikHiza = false, kulaklikKaba = false, kulaklikYukariCeza = KulaklikHizalama.ATLAMA_CEZA,
                kulaklikKroma = false, kulaklikKromaPay = null)).kontrolEt(g) { _, _ -> }
            assertEquals(x.json(), y.json())
        }
        // ürün varsayılanında referans verilse de yok sayılır (bayrak kapalı): referanssız sonuçla aynı
        val u = SembolikKontrolMotoru(KontrolAyari().motorAyari())
        val a = u.kontrolEt(KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano", calinanReferans = o.referans, calinanReferansOrnekleme = sr)) { _, _ -> }
        val b = u.kontrolEt(KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano")) { _, _ -> }
        assertEquals(a.json(), b.json())
    }

    @Test fun tekParca_otelemeBulunur() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, tohum = 23, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        val yz = SembolikKontrolMotoru.yaziliNotalar(o.eser, "Soprano")
        val h = assertNotNull(KulaklikHizalama.hizala(c.kareSn, c.kareMidi, o.kayit.size.toDouble() / sr, o.referans.size.toDouble() / sr, eslem(o), yz))
        val gp = o.hiza.parcalar.single()
        // söylenen her notanın başında tahmin edilen referans anı gerçeğe 0,15 sn yakın
        for ((_, n) in o.soylenen) {
            val p = h.hizalama.parcalar.firstOrNull { n.bas >= it.kayitBas && n.bas <= it.kayitSon } ?: continue
            val gercek = gp.referansBas + (n.bas - gp.kayitBas) * gp.hiz
            assertTrue(abs(p.ref(n.bas) - gercek) <= 0.15, "nota ${n.bas}: ${p.ref(n.bas)} ↔ $gercek")
        }
        assertTrue(h.uyum >= 0.8, "uyum ${h.uyum}")
    }

    @Test fun geriSarma_parcaParca() {
        val plan = listOf(0.5 to 9.5, 3.5 to 12.5)
        val o = KalintiSentez.geriSarmali(sr, plan, tohum = 47, ara = 1.5, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        val yz = SembolikKontrolMotoru.yaziliNotalar(o.eser, "Soprano")
        val h = assertNotNull(KulaklikHizalama.hizala(c.kareSn, c.kareMidi, o.kayit.size.toDouble() / sr, o.referans.size.toDouble() / sr, eslem(o), yz))
        var iyi = 0
        for ((_, n) in o.soylenen) {
            val g = o.hiza.parcalar.first { n.bas >= it.kayitBas - 0.05 && n.bas <= it.kayitSon }
            val p = h.hizalama.parcalar.firstOrNull { n.bas >= it.kayitBas && n.bas <= it.kayitSon } ?: continue
            if (abs(p.ref(n.bas) - (g.referansBas + (n.bas - g.kayitBas))) <= 0.15) iyi++
        }
        assertTrue(iyi >= o.soylenen.size - 2, "doğru hizalanan $iyi / ${o.soylenen.size}: ${h.hizalama.parcalar}")
    }

    @Test fun motor_kulaklikta_yanlislarYakalanir() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, tohum = 23, sizintisiz = true)
        val m = SembolikKontrolMotoru(KontrolAyari().motorAyari().copy(kulaklikHiza = true))
        val tani = HashMap<String, Double>()
        val g = KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano", calinanReferans = o.referans, calinanReferansOrnekleme = sr)
        val s = m.degerlendir(g, Cikarim.sesten(o.kayit, sr), { _, _ -> }, tani)
        assertEquals(1.0, tani["ref_yol"], "referans yolu açılmadı: $tani")
        for (i in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && (it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV) }, "nota $i yakalanmadı: ${s.hatalar}")
    }

    @Test fun sesYoksa_hizaYok() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = true, tohum = 5, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        val yz = SembolikKontrolMotoru.yaziliNotalar(o.eser, "Soprano")
        assertNull(KulaklikHizalama.hizala(c.kareSn, c.kareMidi, o.kayit.size.toDouble() / sr, o.referans.size.toDouble() / sr, eslem(o), yz))
    }

    /** H3: yönlü sıçrama (artıran sıçrama pahalı) geri sarmalı kayıtta da parçaları bulur. */
    @Test fun yonlu_geriSarma_parcaParca() {
        val plan = listOf(0.5 to 9.5, 3.5 to 12.5)
        val o = KalintiSentez.geriSarmali(sr, plan, tohum = 47, ara = 1.5, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        val yz = SembolikKontrolMotoru.yaziliNotalar(o.eser, "Soprano")
        val h = assertNotNull(KulaklikHizalama.hizala(c.kareSn, c.kareMidi, o.kayit.size.toDouble() / sr, o.referans.size.toDouble() / sr, eslem(o), yz,
            KulaklikHizalama.YUKARI_CEZA_H3))
        var iyi = 0
        for ((_, n) in o.soylenen) {
            val g = o.hiza.parcalar.first { n.bas >= it.kayitBas - 0.05 && n.bas <= it.kayitSon }
            val p = h.hizalama.parcalar.firstOrNull { n.bas >= it.kayitBas && n.bas <= it.kayitSon } ?: continue
            if (abs(p.ref(n.bas) - (g.referansBas + (n.bas - g.kayitBas))) <= 0.15) iyi++
        }
        assertTrue(iyi >= o.soylenen.size - 2, "doğru hizalanan $iyi / ${o.soylenen.size}: ${h.hizalama.parcalar}")
    }

    /** H4: geri sarmalı kulaklık kaydında son geçişin yanlışları yakalanır (önceki geçişin bölütleri düşer). */
    @Test fun kaba_geriSarma_sonGecisYakalanir() {
        val plan = listOf(0.5 to 9.5, 3.5 to 12.5)
        val yanlis = mapOf((1 to 8) to 2, (1 to 13) to -2)
        val o = KalintiSentez.geriSarmali(sr, plan, yanlis = yanlis, tohum = 47, ara = 1.5, sizintisiz = true)
        val m = SembolikKontrolMotoru(KontrolAyari().motorAyari().copy(kulaklikKaba = true, kulaklikYukariCeza = KulaklikHizalama.YUKARI_CEZA_H3))
        val tani = HashMap<String, Double>()
        val g = KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano", calinanReferans = o.referans, calinanReferansOrnekleme = sr)
        val s = m.degerlendir(g, Cikarim.sesten(o.kayit, sr), { _, _ -> }, tani)
        assertEquals(1.0, tani["h4"], "H4 yolu açılmadı: $tani")
        for ((_, i) in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && it.tur == HataTuru.PERDE }, "nota $i yakalanmadı: ${s.hatalar}")
    }

    private fun kroma(o: KalintiSentez.Ornek) =
        Kroma.sesten(com.notauyumu.core.dsp.YenidenOrnekleyici.donustur(o.referans, sr, ReferansHizalama.FS), ReferansHizalama.FS, KulaklikHizalama.ADIM)

    /** H5 (§2.2): eşlemesiz kroma hizası geri sarmalı kayıtta referans zamanını parça parça bulur. */
    @Test fun kroma_geriSarma_parcaParca() {
        val plan = listOf(0.5 to 9.5, 3.5 to 12.5)
        val o = KalintiSentez.geriSarmali(sr, plan, tohum = 47, ara = 1.5, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        val h = assertNotNull(KulaklikHizalama.hizalaKroma(c.kareSn, c.kareMidi, o.kayit.size.toDouble() / sr, kroma(o), o.referans.size.toDouble() / sr))
        var iyi = 0
        for ((_, n) in o.soylenen) {
            val g = o.hiza.parcalar.first { n.bas >= it.kayitBas - 0.05 && n.bas <= it.kayitSon }
            val p = h.hizalama.parcalar.firstOrNull { n.bas >= it.kayitBas && n.bas <= it.kayitSon } ?: continue
            if (abs(p.ref(n.bas) - (g.referansBas + (n.bas - g.kayitBas))) <= 0.15) iyi++
        }
        assertTrue(iyi >= o.soylenen.size - 2, "doğru hizalanan $iyi / ${o.soylenen.size}: ${h.hizalama.parcalar}")
    }

    /** H5: geri sarmalı kulaklık kaydında son geçişin yanlışları yakalanır. */
    @Test fun kroma_geriSarma_sonGecisYakalanir() {
        val plan = listOf(0.5 to 9.5, 3.5 to 12.5)
        val yanlis = mapOf((1 to 8) to 2, (1 to 13) to -2)
        val o = KalintiSentez.geriSarmali(sr, plan, yanlis = yanlis, tohum = 47, ara = 1.5, sizintisiz = true)
        val m = SembolikKontrolMotoru(KontrolAyari().motorAyari().copy(kulaklikKroma = true, kulaklikYukariCeza = KulaklikHizalama.YUKARI_CEZA_H3))
        val tani = HashMap<String, Double>()
        val g = KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano", calinanReferans = o.referans, calinanReferansOrnekleme = sr)
        val s = m.degerlendir(g, Cikarim.sesten(o.kayit, sr), { _, _ -> }, tani)
        assertEquals(1.0, tani["h4"], "H5 yolu açılmadı: $tani")
        for ((_, i) in yanlis.keys) assertTrue(s.hatalar.any { i in it.notaIndeksleri && it.tur == HataTuru.PERDE }, "nota $i yakalanmadı: ${s.hatalar}")
    }

    @Test fun kroma_sesYoksa_hizaYok() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = true, tohum = 5, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        assertNull(KulaklikHizalama.hizalaKroma(c.kareSn, c.kareMidi, o.kayit.size.toDouble() / sr, kroma(o), o.referans.size.toDouble() / sr))
    }

    /** §2.3 A1E/A2E: ayrım bayrağıyla A1/A2 yalnız referanssız kayıtta; referans verildiyse A1/A2 kapalıyla bit bit aynı. */
    @Test fun ayrimYalnizEsliksiz_kosulaGore() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, tohum = 41, sizintisiz = true)
        val c = Cikarim.sesten(o.kayit, sr)
        val taban = KontrolAyari().motorAyari()
        val a = taban.copy(eksikKomsuKisaSn = 0.3, oktavYalnizBir = true)
        for (ref in listOf(true, false)) {
            val g = KontrolGirdisi(o.kayit, sr, o.eser, "kh", "Soprano", calinanReferans = if (ref) o.referans else null,
                calinanReferansOrnekleme = if (ref) sr else 0)
            val x = SembolikKontrolMotoru(a.copy(ayrimYalnizEsliksiz = true)).degerlendir(g, c)
            val y = SembolikKontrolMotoru(if (ref) taban else a).degerlendir(g, c)
            assertEquals(y.json(), x.json())
        }
    }
}
