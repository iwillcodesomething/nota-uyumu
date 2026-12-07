package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.cikarma.X4Sentez
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * v5 F3/F4 uçtan uca: SENTETİK üretilmiş kısa ses (X4Sentez: 6 harmonik, vibrato, atak/bırakma, gürültü; külliyat ve
 * telifli kayıt yok) ürün motorundan ([UrunKontrol.motor]: SwiftF0 → X4 A → yer → hizalama → ton → sınıflama → eşlik
 * algısı) geçer ve [KontrolSonucu] döner. Android ve web aynı motoru çağırır; bu test JVM ve JS'de koşar.
 */
class KontrolUctanUcaTest {
    private val SR = 16000
    private val SURE = 0.5

    /** 8 ölçü × 4 nota, ardışık notalar farklı perdede (−4..+4, 0 yok), Soprano aralığı. */
    private fun eser(): Score {
        val r = Random(11); var p = 67
        val notalar = (0 until 32).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(60, 76) }
            Note(p, i * SURE, SURE, i / 4 + 1, null, i)
        }
        val olculer = (0 until 8).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        // önce başka bir parti: uygulamalar partiyi hat kimliğiyle ("s") verir, motor doğru hattı seçmeli
        val ra = Random(99)
        val alto = notalar.map { it.copy(midi = 53 + ra.nextInt(0, 10)) }
        return Score("Uçtan uca", null, listOf(VoiceLine("a", "Alto", "Alto", alto), VoiceLine("s", "Soprano", "Soprano", notalar)), olculer, 120.0)
    }

    /** Ölçü 3–6 (nota 8..23) 0,8 sn'den söylenir; [degistir] (indeks, midi) → söylenen midi. [ek] aynı anda çalan başka ses. */
    private fun ses(e: Score, degistir: (Int, Int) -> Int = { _, m -> m }, ek: List<X4Sentez.Nota> = emptyList()): FloatArray {
        val n = e.lines.single { it.id == "s" }.notes
        val soylenen = (8..23).map { i ->
            val b = 0.8 + (n[i].startSec - n[8].startSec)
            X4Sentez.Nota(b, b + SURE - 0.03, degistir(i, n[i].midi))
        }
        val sure = soylenen.last().son + 0.8
        return X4Sentez.ses(X4Sentez.uret(SR, sure, soylenen + ek, -55.0, 30.0, 5))
    }

    private fun kontrol(e: Score, x: FloatArray, parti: String = "s", baslangic: Int? = null): Pair<KontrolSonucu, List<String>> {
        val adimlar = ArrayList<String>()
        val s = UrunKontrol.motor().kontrolEt(KontrolGirdisi(x, SR, e, "uc", parti, baslangicOlcusu = baslangic)) { a, _ -> adimlar += a }
        // sözleşme: JSON gidiş-dönüşü kararlı (Android ve web sonucu JSON olarak taşır; ondalıklar JSON'da yuvarlanır)
        val geri = KontrolSonucu.json(s.json())
        assertEquals(s.json(), geri.json())
        assertEquals(s.yer, geri.yer); assertEquals(s.hatalar.size, geri.hatalar.size); assertEquals(s.eslikNedeniyleGuvenilmez, geri.eslikNedeniyleGuvenilmez)
        return s to adimlar
    }

    @Test fun temizKayitYerBulunurVeKirmiziYok() {
        val e = eser()
        val (s, adimlar) = kontrol(e, ses(e))
        val y = assertIs<YerSonucu.Bulundu>(s.yer, "yer: ${s.yer}")
        assertEquals(3, y.olcuBas); assertEquals(6, y.olcuSon)
        assertTrue(s.hatalar.isEmpty(), "temiz kayıtta hata: ${s.hatalar}")
        assertTrue((s.dogruOrani ?: 0.0) >= 0.9, "doğru oranı ${s.dogruOrani}, gri ${s.degerlendirilemeyenOrani}")
        assertTrue(s.degerlendirilemeyenOrani <= 0.1, "değerlendirilemeyen ${s.degerlendirilemeyenOrani}")
        assertTrue(!s.eslikNedeniyleGuvenilmez)
        assertEquals((8..23).toList(), s.notalar.map { it.notaIndeksi }, "Soprano hattının notaları")
        assertTrue(s.notalar.all { it.yaziliMidi >= 60 }, "Alto hattı seçilmiş")
        // ilerleme Türkçe metinle, motor anahtarıyla değil
        assertTrue(adimlar.isNotEmpty() && adimlar.all { it.first().isUpperCase() }, "adımlar: $adimlar")
    }

    @Test fun yanlisPerdeYerindeVeYonuylaBulunur() {
        val e = eser()
        val (s, _) = kontrol(e, ses(e, degistir = { i, m -> if (i == 15) m + 2 else m }))
        assertIs<YerSonucu.Bulundu>(s.yer)
        val h = s.hatalar.singleOrNull { 15 in it.notaIndeksleri }
        assertTrue(h != null && h.tur == HataTuru.PERDE && h.yon == 1 && h.olcuBas == 4, "hatalar: ${s.hatalar}")
        assertEquals(NotaDurumu.HATALI, s.notalar.single { it.notaIndeksi == 15 }.durum)
        assertTrue(s.hatalar.size <= 1, "fazladan hata: ${s.hatalar}")
    }

    @Test fun eslikliKayittaPuanYerineUyari() {
        val e = eser()
        // aynı anda başka partiler (piyano/alt partiler gibi): her yarım saniyede iki ayrı perde
        val r = Random(3)
        val eslik = (0 until 20).flatMap { k ->
            val b = 0.8 + k * SURE
            listOf(X4Sentez.Nota(b, b + SURE - 0.02, 48 + r.nextInt(0, 7)), X4Sentez.Nota(b, b + SURE - 0.02, 55 + r.nextInt(0, 7)))
        }
        val (s, _) = kontrol(e, ses(e, ek = eslik))
        assertTrue(s.eslikNedeniyleGuvenilmez, "eşlik işaretlenmedi")
        assertTrue(s.hatalar.isEmpty(), "eşlikte hata gösterilmez: ${s.hatalar}")
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI })
    }

    @Test fun sessizKayittaYerBulunamaz() {
        val e = eser()
        val (s, _) = kontrol(e, FloatArray(SR * 3))
        assertIs<YerSonucu.Bulunamadi>(s.yer)
        assertTrue(s.notalar.isEmpty() && s.hatalar.isEmpty())
    }

    /** Web Playwright testinin eseri (`web/tests/yardimci.ts` `kontrolPaketi`): bas, 8 ölçü; ölçü 1–3 = 5–7 (özdeş bölüm). */
    private val BAS = listOf(48, 50, 52, 53, 55, 53, 52, 50, 52, 55, 57, 55, 53, 52, 50, 47, 48, 50, 52, 53, 55, 53, 52, 50, 52, 55, 57, 55, 53, 52, 50, 48)

    private fun basEseri(): Score {
        val notalar = BAS.mapIndexed { i, m -> Note(m, i * SURE, SURE, i / 4 + 1, null, i) }
        val olculer = (0 until 8).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        return Score("Bas", null, listOf(VoiceLine("b", "Bas", "Bas", notalar)), olculer, 120.0)
    }

    /** Basın [notalar] indeksli notaları 0,8 sn'den art arda söylenir. */
    private fun basSesi(notalar: IntRange, tohum: Long): FloatArray {
        val soylenen = notalar.mapIndexed { k, i -> val b = 0.8 + k * SURE; X4Sentez.Nota(b, b + SURE - 0.03, BAS[i]) }
        return X4Sentez.ses(X4Sentez.uret(SR, soylenen.last().son + 0.8, soylenen, -55.0, 30.0, tohum))
    }

    /** Özdeş bölümü söyleyen kayıt eserde tek yere oturmaz → Bulunamadi (soru); kullanıcı 5 deyince 5–7 bulunur. */
    @Test fun ozdesBolumdeBulamazBaslangicOlcusuyleBulur() {
        val x = basSesi(0..11, 7)
        val (s, _) = kontrol(basEseri(), x, "b")
        assertIs<YerSonucu.Bulunamadi>(s.yer, "yer: ${s.yer}")
        val (s5, _) = kontrol(basEseri(), x, "b", baslangic = 5)
        val y = assertIs<YerSonucu.Bulundu>(s5.yer, "yer: ${s5.yer}")
        assertEquals(5, y.olcuBas); assertEquals(7, y.olcuSon)
        assertTrue(s5.hatalar.isEmpty(), "hatalar: ${s5.hatalar}")
    }

    /** Tur 4: özdeş bölümün kısa (8 nota, ölçü 1–2 = 5–6) kaydı da tek yere oturmaz → Bulunamadi, ilk geçiş seçilmez. */
    @Test fun ozdesBolumunKisaKaydindaBulamaz() {
        val (s, _) = kontrol(basEseri(), basSesi(0..7, 7), "b")
        assertIs<YerSonucu.Bulunamadi>(s.yer, "yer: ${s.yer}")
    }

    /** Çıkarım içi ilerleme geri çağrısı çıktıyı değiştirmez (bit bit), artan ve 1'de biter; ≥ 2 SwiftF0 penceresi. */
    @Test fun cikarimIlerlemesiCiktiyiDegistirmez() {
        val x = ses(eser())
        val a = Cikarim.sesten(x, SR)
        val oranlar = ArrayList<Double>()
        val b = Cikarim.sesten(x, SR) { oranlar += it }
        assertTrue(a.kareSn.contentEquals(b.kareSn))
        assertEquals(a.kareMidi.map { it.toRawBits() }, b.kareMidi.map { it.toRawBits() })
        assertEquals(a.notalar, b.notalar)
        assertEquals(a.eslikPuani.toRawBits(), b.eslikPuani.toRawBits())
        assertTrue(oranlar.size >= 5 && oranlar.zipWithNext().all { (p, q) -> q >= p } && oranlar.last() == 1.0, "oranlar: $oranlar")
        assertTrue(oranlar.count { it > 0.05 && it < 0.85 } >= 2, "SwiftF0 pencereleri: $oranlar")
    }

    /** "Notalar" adımı 0,05 → 0,4 arası ara ilerleme verir; geri çağrı fırlatınca (Android iptali) motor çıkarımın içinde durur. */
    @Test fun notalarAdimindaAraIlerlemeVeIptal() {
        val e = eser(); val x = ses(e)
        val notalar = UrunKontrol.adimMetni("notalar")
        val olaylar = ArrayList<Pair<String, Double>>()
        UrunKontrol.motor().kontrolEt(KontrolGirdisi(x, SR, e, "uc", "s")) { a, o -> olaylar += a to o }
        val n = olaylar.filter { it.first == notalar }.map { it.second }
        assertTrue(n.size >= 5 && n.first() == 0.05 && n.all { it in 0.05..0.4 } && n.zipWithNext().all { (p, q) -> q >= p }, "notalar: $n")
        assertTrue(n.count { it > 0.05 && it < 0.4 } >= 3, "ara ilerleme yok: $n")

        class Iptal : RuntimeException()
        val sonra = ArrayList<String>()
        var hata: Throwable? = null
        try {
            UrunKontrol.motor().kontrolEt(KontrolGirdisi(x, SR, e, "uc", "s")) { a, o ->
                sonra += a
                if (a == notalar && o > 0.05) throw Iptal()
            }
        } catch (t: Iptal) { hata = t }
        assertTrue(hata != null, "iptal işlemedi")
        assertTrue(sonra.all { it == notalar } && sonra.size == 2, "iptalden sonra adımlar: $sonra")
    }

    /** Web Playwright testinin kaydı: ölçü 3–6 (bas) → yer 3–6, kırmızı yok. */
    @Test fun basPartisiOlcu3ten6yaBulunur() {
        val (s, _) = kontrol(basEseri(), basSesi(8..23, 9), "b")
        val y = assertIs<YerSonucu.Bulundu>(s.yer, "yer: ${s.yer}")
        assertEquals(3, y.olcuBas); assertEquals(6, y.olcuSon)
        assertTrue(s.hatalar.isEmpty(), "hatalar: ${s.hatalar}")
    }
}
