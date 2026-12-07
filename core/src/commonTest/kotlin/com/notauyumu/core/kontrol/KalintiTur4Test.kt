package com.notauyumu.core.kontrol

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-076 tur 4 (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md §8): sentetik, telifsiz ([KalintiSentez]).
 * §8.1 sızıntı sınamasının eşlik koşulu, §8.2 ton tavanının sızıntı koşulu (çapraz doğrulama), §8.3 geri sarmada geçiş birleştirme.
 */
class KalintiTur4Test {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)

    private fun temizle(o: KalintiSentez.Ornek, ayar: KalintiTemizleyici.Ayar) =
        KalintiTemizleyici.temizle(o.kayit, sr, o.referans, sr, o.hiza, o.eser, "Soprano", ayar)

    private fun girdi(o: KalintiSentez.Ornek, kahin: Boolean = true) = KontrolGirdisi(o.kayit, sr, o.eser, "kalinti", "Soprano",
        calinanReferans = o.referans, calinanReferansOrnekleme = sr, calinanHiza = if (kahin) o.hiza else null)

    /**
     * §8.1: tur 3 sınaması (ERLE < 0,5 dB) kulaklıkta "sızıntı yok" der; ham seste K-051 eşlik puanı eşik altındayken
     * bayraksız yol (bit bit aynı), eşik üstündeyken (rd-0136 türü: yüksek korist düzeyli referans üstü kayıt) kalıntı yolu sürer.
     * Ham sesin eşlik puanı sentetikte sabitlenir (çıkarıcı sarmalanır; yolun kablolaması sınanır).
     */
    @Test fun sinamaEslikKosulu_hamdaEslikYokkenBayraksiz() = sinamaEslik(0.01)

    @Test fun sinamaEslikKosulu_hamdaEslikDuyuluyorsaKalintiYoluSurer() = sinamaEslik(0.5)

    private fun sinamaEslik(puan: Double) {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, tohum = 41, sizintisiz = true)
        assertTrue(temizle(o, KalintiTemizleyici.Ayar(sizintiSinamaDb = 0.5)).sizintiYok, "sınama düzeni: kulaklık sızıntısız sayılmalı")
        fun cikarici(hamPuan: Double): (FloatArray, Int, (Double) -> Unit) -> Cikarim = { ses, s, il ->
            val c = Cikarim.sesten(ses, s, il)
            if (ses === o.kayit) Cikarim(c.kareSn, c.kareMidi, c.notalar, hamPuan) else c
        }
        val sinama = KalintiTemizleyici.Ayar(sizintiSinamaDb = 0.5)
        val kosullu = KalintiTemizleyici.Ayar(sizintiSinamaDb = 0.5, sinamaEslikKosulu = true)
        run {
            val bayraksiz = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(), cikarici(puan)).kontrolEt(girdi(o)) { _, _ -> }
            val a = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = sinama), cikarici(puan)).kontrolEt(girdi(o)) { _, _ -> }
            val b = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kalinti = kosullu), cikarici(puan)).kontrolEt(girdi(o)) { _, _ -> }
            println("KALINTI tur4 eşlik koşulu ham puan $puan: bayraksız güvenilmez ${bayraksiz.eslikNedeniyleGuvenilmez}, tur 3 ${a.eslikNedeniyleGuvenilmez}, koşullu ${b.eslikNedeniyleGuvenilmez}")
            assertEquals(bayraksiz.json(), a.json(), "tur 3 sınaması bayraksızla aynı olmalı")
            if (puan < 0.08) assertEquals(bayraksiz.json(), b.json(), "ham seste eşlik yokken koşullu sınama bayraksızla aynı olmalı")
            else {
                assertTrue(bayraksiz.eslikNedeniyleGuvenilmez, "sınama düzeni: bayraksız yol eşlik kapısında düşmeli")
                assertTrue(!b.eslikNedeniyleGuvenilmez && b.notalar.any { it.durum != NotaDurumu.DEGERLENDIRILEMEDI },
                    "ham seste eşlik duyulurken kalıntı yolu sürmeli (K-051 kapısı yerine kalıntı kuralı)")
            }
        }
    }

    /**
     * §8.2 ölçüsü: çapraz doğrulanmış açıklama oranı sızıntısız kayıtta ≈ −1 (eşik −0,8 altında), susarken ve 0 dB sızıntıda
     * eşik üstü. Yüksek korist düzeyinde (kısa sentetik kayıt) −1'e yaklaşır: yalnız muhafazakâr yönde (tavanı kaldırmak) kullanılır.
     */
    @Test fun cvOrani_kulaklikVeSizintiAyrilir() {
        val a = KalintiTemizleyici.Ayar(cvOlc = true)
        for (partili in listOf(true, false)) {
            val k = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = false, yanlis = yanlis, tohum = 41, sizintisiz = true), a)
            val su = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 43), a)
            val r0 = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 42), a)
            val r12 = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = false, yanlis = yanlis, duzeyDb = 12.0, tohum = 42), a)
            println("KALINTI tur4 cv partili=$partili kulaklık R ${k.cvAciklamaR.f()} susar ${su.cvAciklamaR.f()} 0 dB ${r0.cvAciklamaR.f()} 12 dB ${r12.cvAciklamaR.f()}")
            assertTrue(k.cvAciklamaR < -0.8, "kulaklık R ${k.cvAciklamaR}")
            assertTrue(su.cvAciklamaR > -0.8, "susar R ${su.cvAciklamaR}")
            assertTrue(r0.cvAciklamaR > -0.8, "0 dB sızıntı R ${r0.cvAciklamaR}")
        }
    }

    /** Çapraz doğrulama ölçüsü açıkken temizlenmiş ses ve oranlar değişmez (bit bit aynı). */
    @Test fun cvOlcumuTemizlemeyiDegistirmez() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 6.0, tohum = 44)
        val a = temizle(o, KalintiTemizleyici.Ayar())
        val b = temizle(o, KalintiTemizleyici.Ayar(cvOlc = true))
        assertTrue(a.cvAciklamaR.isNaN() && !b.cvAciklamaR.isNaN())
        assertTrue(a.ses.contentEquals(b.ses), "çapraz doğrulama ölçüsü temizlenmiş sesi değiştirdi")
        assertEquals(a.notalar.map { it.yaziliOranDb }, b.notalar.map { it.yaziliOranDb })
    }

    /**
     * §8.2: korist bütün notaları +2 yarım ses söylüyor (genel ton +200 c). Sızıntısız kayıtta (kulaklık) tavan kalıntı çöpüne
     * değil koristin kendisine düşer: koşullu tavan uygulanmaz (kayıt güvenilir, ton raporlanır). Sızıntılı kayıtta koşullu
     * tavan koşulsuzla aynı (güvenilmez).
     */
    private val hepsi = (0 until KalintiSentez.NOTA).associateWith { 2 }
    private val kosulsuz = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar(tonTavanCent = 100.0)))
    private val kosullu = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar(tonTavanCent = 100.0, tonTavanSizintiR = -0.8)))

    @Test fun tonTavani_sizintisizKayittaUygulanmaz() {
        val kul = KalintiSentez.ornek(sr, koristPartisi = false, susar = false, yanlis = hepsi, tohum = 45, sizintisiz = true)
        val a = kosulsuz.kontrolEt(girdi(kul)) { _, _ -> }
        val b = kosullu.kontrolEt(girdi(kul)) { _, _ -> }
        println("KALINTI tur4 ton kulaklık: koşulsuz güvenilmez ${a.eslikNedeniyleGuvenilmez} ton ${a.ton}; koşullu ${b.eslikNedeniyleGuvenilmez} ton ${b.ton}")
        assertTrue(a.eslikNedeniyleGuvenilmez, "koşulsuz tavan kulaklıkta tetiklenmeliydi (sınama düzeni)")
        assertTrue(!b.eslikNedeniyleGuvenilmez, "sızıntısız kayıtta koşullu tavan uygulanmamalı")
        assertTrue(b.ton != null && abs(b.ton!!.kaymaCent - 200) < 60, "ton raporlanmalı: ${b.ton}")
    }

    @Test fun tonTavani_sizintiliKayittaKosulsuzlaAyni() {
        val siz = KalintiSentez.ornek(sr, koristPartisi = false, susar = false, yanlis = hepsi, duzeyDb = 0.0, tohum = 46)
        val c = kosulsuz.kontrolEt(girdi(siz)) { _, _ -> }
        val d = kosullu.kontrolEt(girdi(siz)) { _, _ -> }
        println("KALINTI tur4 ton sızıntı: koşulsuz ${c.eslikNedeniyleGuvenilmez} koşullu ${d.eslikNedeniyleGuvenilmez}")
        assertEquals(c.json(), d.json(), "sızıntılı kayıtta koşullu tavan koşulsuzla aynı olmalı")
    }

    /**
     * §8.3: oynatıcı 0,5–9,5 sn çalınıp 5,0'a geri sarılıyor (notalar 6–11 iki kez). Birleştirmede iki geçişin notaları da
     * kendi kayıt zamanında değerlendirilir; ilk geçişteki yanlış nota yakalanır. Birleştirme kapalıyken son geçiş kazanır.
     */
    @Test fun geriSarma_gecislerBirlestirilir() {
        val plan = listOf(0.5 to 9.5, 5.0 to 12.5)
        val o = KalintiSentez.geriSarmali(sr, plan, yanlis = mapOf((0 to 8) to 2), duzeyDb = 6.0, tohum = 47)
        val eski = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar())).kontrolEt(girdi(o, kahin = false)) { _, _ -> }
        val yeni = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar(gecisBirlestir = true))).kontrolEt(girdi(o, kahin = false)) { _, _ -> }
        fun ozet(s: KontrolSonucu) = s.notalar.groupingBy { it.notaIndeksi }.eachCount()
        println("KALINTI tur4 geçiş: eski yer ${eski.yer} nota ${eski.notalar.size} ${ozet(eski)} hatalar ${eski.hatalar.map { "${it.tur}${it.notaIndeksleri}@${it.kayitBasSn.f()}" }}")
        println("KALINTI tur4 geçiş: yeni yer ${yeni.yer} nota ${yeni.notalar.size} ${ozet(yeni)} hatalar ${yeni.hatalar.map { "${it.tur}${it.notaIndeksleri}@${it.kayitBasSn.f()}" }}")
        val ilkGecis8 = o.soylenen.first { it.first == 8 }.second
        assertTrue(eski.hatalar.none { 8 in it.notaIndeksleri && abs(it.kayitBasSn - ilkGecis8.bas) < 0.5 }, "eski yolda ilk geçiş değerlendirilmez (sınama düzeni)")
        for (i in 6..11) assertEquals(2, ozet(yeni)[i], "nota $i iki geçişte de olmalı")
        assertTrue(yeni.hatalar.any { 8 in it.notaIndeksleri && abs(it.kayitBasSn - ilkGecis8.bas) < 0.5 && (it.tur == HataTuru.PERDE || it.tur == HataTuru.OKTAV) },
            "ilk geçişteki yanlış nota yakalanmadı")
        for (n in yeni.notalar) if (n.durum != NotaDurumu.DEGERLENDIRILEMEDI) {
            val dogru = o.soylenen.filter { it.first == n.notaIndeksi }.minOf { abs(it.second.bas - (n.kayitBasSn ?: 1e9)) }
            assertTrue(dogru < 0.3, "nota ${n.notaIndeksi} yanlış geçişe/zamana oturdu: ${n.kayitBasSn}")
        }
        val haksiz = yeni.notalar.filter { it.durum == NotaDurumu.HATALI && !(it.notaIndeksi == 8 && abs((it.kayitBasSn ?: 0.0) - ilkGecis8.bas) < 0.5) }
        assertTrue(haksiz.isEmpty(), "haksız kırmızı: $haksiz")
    }

    /** §8.3: geri sarma yokken birleştirme bayrağı sonucu değiştirmez (bit bit aynı). */
    @Test fun geriSarmaYokken_gecisBayragiBitBitAyni() {
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = 0.0, tohum = 48)
        val a = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar())).kontrolEt(girdi(o, kahin = false)) { _, _ -> }
        val b = UrunKontrol.motor(SembolikKontrolMotoru.Ayar(kalinti = KalintiTemizleyici.Ayar(gecisBirlestir = true))).kontrolEt(girdi(o, kahin = false)) { _, _ -> }
        assertEquals(a.json(), b.json())
    }

    private fun Double.f() = ((this * 100).toLong() / 100.0).toString()
}
