package com.notauyumu.core.kontrol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-076 3(c) [KalintiTemizleyici] (ön-kayıt docs/olcumler/v5-sizinti-c-onkayit.md §4): sentetik, telifsiz
 * ([KalintiSentez]). Korist susarken kalan sızıntı nota başına "kalıntı baskın" çıkmalı (M-RU.2'nin çekirdek koşulu);
 * referansta koristin KENDİ partisi (hoca sesi) varken doğru ve yanlış söyleyen koristin notaları kalıntıdan ayrılmalı
 * (oran ayırt ediciliği); temizleme korist SDR'sini artırmalı.
 */
class KalintiTemizleyiciTest {
    private val sr = 16000
    private val yanlis = mapOf(3 to 2, 7 to -1, 11 to 12, 14 to -2)

    private fun temizle(o: KalintiSentez.Ornek, ayar: KalintiTemizleyici.Ayar = KalintiTemizleyici.Ayar()) =
        KalintiTemizleyici.temizle(o.kayit, sr, o.referans, sr, o.hiza, o.eser, "Soprano", ayar)

    /** Söylenen notalar: söylenen perdede, pencerenin çekirdeğinde oran. */
    private fun soyleyenOran(o: KalintiSentez.Ornek, s: KalintiTemizleyici.Sonuc) =
        o.soylenen.map { (_, n) -> s.oranDb(n.bas + 0.1, n.son - 0.05, n.midi) }

    /**
     * Susan korist: perde izleyicinin bulacağı perde, notanın penceresinde referansta çalan perdelerden (Soprano, Alto,
     * piyano) temizlenmiş seste enerjisi en büyük olanı; oran orada.
     */
    private fun susanOran(o: KalintiSentez.Ornek, s: KalintiTemizleyici.Sonuc): List<Double> {
        val hat = o.eser.lines.associate { it.id to it.notes }
        return s.notalar.map { n ->
            val i = n.notaIndeksi
            val adaylar = listOf(hat.getValue("s")[i].midi, hat.getValue("a")[i].midi, hat.getValue("s")[i].midi - 12, hat.getValue("a")[i].midi - 12)
            val b = n.kayitBas + 0.1; val e = n.kayitSon - 0.05
            val m = adaylar.maxBy { s.enerji(b, e, it.toDouble()) }
            s.oranDb(b, e, m.toDouble())
        }
    }

    @Test fun susarkenKalanSizintiNotaBasinaKalintiBaskin() {
        for (partili in listOf(true, false)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 2)
            val s = temizle(o)
            assertEquals(KalintiSentez.NOTA, s.notalar.size, "hiza ile her yazılı nota bir kez")
            val r = susanOran(o, s)
            val gecen = r.count { it >= s.ayar.oranEsikDb }
            println("KALINTI susar partili=$partili oran(dB) en büyük ${r.max().f()} ortanca ${r.sorted()[r.size / 2].f()} eşik üstü $gecen/${r.size}")
            assertEquals(0, gecen, "susarken eşik üstü nota (puanlanabilir) olmamalı: ${r.map { it.f() }}")
        }
    }

    @Test fun ayniPartiReferanstayken_dogruVeYanlisKoristKalintidanAyrilir() {
        val sOrnek = KalintiSentez.ornek(sr, koristPartisi = true, susar = true, tohum = 3)
        val susan = susanOran(sOrnek, temizle(sOrnek))
        val esik = KalintiTemizleyici.Ayar().oranEsikDb
        for (duzey in listOf(0.0, -6.0)) {
            val dog = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, duzeyDb = duzey, tohum = 4)
            val yan = KalintiSentez.ornek(sr, koristPartisi = true, susar = false, yanlis = yanlis, duzeyDb = duzey, tohum = 5)
            val rd = soyleyenOran(dog, temizle(dog)); val ry = soyleyenOran(yan, temizle(yan))
            val ryHata = yan.soylenen.withIndex().filter { it.value.first in yanlis }.map { ry[it.index] }
            val auc = KalintiSentez.auc(rd + ry, susan)
            println("KALINTI ayirt duzey=$duzey AUC ${auc.f()} dogru eşik üstü ${rd.count { it >= esik }}/${rd.size} (en küçük ${rd.min().f()}, ortanca ${rd.sorted()[rd.size / 2].f()}) " +
                "yanlış ${ry.count { it >= esik }}/${ry.size} hatalı notalar ${ryHata.map { it.f() }} susan en büyük ${susan.max().f()} | doğru ${rd.map { it.f() }} susan ${susan.map { it.f() }}")
            assertTrue(auc >= 0.98, "ayırt edicilik AUC $auc")
            // yanlış söylenen notalar (hocanın perdesinden farklı) kalıntı baskın sayılmamalı: yakalanabilir
            assertTrue(ryHata.all { it >= esik }, "yanlış notalar gri olur: $ryHata")
            if (duzey == 0.0) assertTrue(rd.count { it >= esik } >= rd.size * 0.75, "0 dB'de doğru notaların ≥ %75'i değerlendirilir: $rd")
        }
    }

    @Test fun temizlemeKoristSdrsiniArtirir() {
        for ((partili, yan) in listOf(true to emptyMap(), true to yanlis, false to yanlis)) {
            val o = KalintiSentez.ornek(sr, koristPartisi = partili, susar = false, yanlis = yan, duzeyDb = 0.0, tohum = 6)
            val s = temizle(o)
            val ham = KalintiSentez.sdrDb(o.korist, o.kayit); val tem = KalintiSentez.sdrDb(o.korist, s.ses)
            println("KALINTI SDR partili=$partili yanlış=${yan.isNotEmpty()} ham ${ham.f()} dB → temiz ${tem.f()} dB (+${(tem - ham).f()})")
            assertTrue(tem - ham >= 5.0, "SDR kazancı ${tem - ham} dB")
        }
    }

    @Test fun onTemizlenmisGirdiDeKabulEdilir() {
        // (a)/(b) çıktısı yerine: sızıntısı 12 dB azaltılmış kayıt. Arayüz aynı; susan korist yine kalıntı baskın.
        val o = KalintiSentez.ornek(sr, koristPartisi = true, susar = true, tohum = 8)
        val on = FloatArray(o.kayit.size) { o.kayit[it] * 0.25f }
        val s = KalintiTemizleyici.temizle(on, sr, o.referans, sr, o.hiza, o.eser, "Soprano")
        assertEquals(on.size, s.ses.size)
        assertTrue(susanOran(o, s).all { it < s.ayar.oranEsikDb })
    }

    /**
     * Tur 3 (ön-kayıt §7.1): sızıntı sınaması. Kulaklıkta (sızıntı yok; hiza verilse de) koristin partisi dışında doğrusal
     * kestirim bir şey açıklamaz → [KalintiTemizleyici.Sonuc.sizintiYok]; sızıntılı kayıtta (korist +12 dB'ye kadar, parti
     * var/yok) ve susarken değil.
     */
    @Test fun sizintiSinamasi_kulaklikVeSizintiAyrilir() {
        // sınama varsayılan kapalı (tur 4, Y-65): bayrak açıkça verilir, beklenti aynı
        val sa = KalintiTemizleyici.Ayar(sizintiSinamaDb = 0.5)
        for (partili in listOf(true, false)) {
            val k = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = false, yanlis = yanlis, tohum = 31, sizintisiz = true), sa)
            println("KALINTI sınama kulaklık partili=$partili ERLE ${k.disErleGucluDb.f()} dB pay ${k.disRefPay.f()}")
            assertTrue(k.sizintiYok, "kulaklık sızıntısız sayılmalı: ${k.disErleGucluDb} dB")
            for (duzey in listOf(0.0, 6.0, 12.0)) {
                val r = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = false, yanlis = yanlis, duzeyDb = duzey, tohum = 32), sa)
                println("KALINTI sınama sızıntı partili=$partili düzey=$duzey ERLE ${r.disErleGucluDb.f()} dB pay ${r.disRefPay.f()}")
                assertTrue(!r.sizintiYok, "sızıntılı kayıt (düzey $duzey) sızıntısız sayıldı: ${r.disErleGucluDb} dB")
            }
            val su = temizle(KalintiSentez.ornek(sr, koristPartisi = partili, susar = true, tohum = 33), sa)
            assertTrue(!su.sizintiYok, "susar kayıt sızıntısız sayıldı: ${su.disErleGucluDb} dB")
        }
    }

    private fun Double.f() = ((this * 10).toLong() / 10.0).toString()
}
