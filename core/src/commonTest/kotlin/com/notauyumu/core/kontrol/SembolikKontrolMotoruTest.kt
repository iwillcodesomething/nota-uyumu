package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.cikarma.CikanNota
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * v5 F2 [SembolikKontrolMotoru] birim testleri, sentetik çıkarımla ([Cikarim]: 16 ms kare + bölütler; ses yok, hızlı, JVM + JS):
 * bilinen hatalı kayıtta tür/yön/miktar, gürültüde gri (R-3), ton kaymasında topluca kırmızı yok, ilgisiz kayıtta bulamadım,
 * başlangıç ölçüsü, eşlik (K-051).
 */
class SembolikKontrolMotoruTest {
    private val SURE = 0.6

    /** 64 nota, ölçü başına 4, ardışık notalar farklı perdede (−4..+4, 0 yok). */
    private fun eser(tohum: Int = 3): Score {
        val r = Random(tohum); var p = 64
        val notalar = (0 until 64).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(55, 76) }
            Note(p, i * SURE, SURE, i / 4 + 1, null, i)
        }
        val olculer = (0 until 16).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        return Score("Deneme", null, listOf(VoiceLine("s", "Soprano", "Soprano", notalar)), olculer, 100.0)
    }

    /** Söylenen nota: kayıt saniyesi, kesirli MIDI; [sesli] = false → karelerde perde yok (gürültü/ölçülemedi). */
    private class Soylenen(val bas: Double, val son: Double, val midi: Double, val sesli: Boolean = true)

    /** Yazılı 16..47 (ölçü 5–12), tempo ×1,2 (≈ 23 sn), kayıt 1,0 sn'den; [degistir] notayı değiştirir (null: söylenmez). */
    private fun soyle(e: Score, ton: (Double) -> Double = { 0.0 }, degistir: (Int, Soylenen) -> Soylenen? = { _, s -> s }): List<Soylenen> {
        val n = e.lines[0].notes
        return (16..47).mapNotNull { i ->
            val b = 1.0 + (n[i].startSec - n[16].startSec) * 1.2
            val s = b + SURE * 1.2 - 0.05
            degistir(i, Soylenen(b, s, n[i].midi + ton((b + s) / 2) / 100.0))
        }
    }

    private fun cikarim(sn: List<Soylenen>, eslik: Double = Double.NaN): Cikarim {
        val L = (sn.maxOf { it.son }) + 1.0
        val t = DoubleArray((L / 0.016).toInt()) { it * 0.016 + 0.008 }
        val m = DoubleArray(t.size) { k ->
            val n = sn.firstOrNull { t[k] >= it.bas && t[k] < it.son }
            if (n == null || !n.sesli) Double.NaN else n.midi + 0.08 * sin(2 * PI * 5.0 * t[k]) // ±8 c vibrato
        }
        return Cikarim(t, m, sn.map { CikanNota(it.bas, it.son, it.midi.roundToInt(), 0.9) }, eslik)
    }

    private fun kontrol(
        e: Score, sn: List<Soylenen>, baslangic: Int? = null, eslik: Double = Double.NaN,
        ayar: SembolikKontrolMotoru.Ayar = SembolikKontrolMotoru.Ayar(),
    ): KontrolSonucu {
        val L = sn.maxOf { it.son } + 1.0
        val g = KontrolGirdisi(FloatArray((L * 1000).toInt()), 1000, e, "e", "Soprano", baslangicOlcusu = baslangic)
        return SembolikKontrolMotoru(ayar).degerlendir(g, cikarim(sn, eslik))
    }

    /** K-072 öncesi davranış (tek nota ERKEN/GEC kırmızısı, bölüm uyarısı yok); yalnız karşılaştırma seçeneği. */
    private val ESKI_RITIM = SembolikKontrolMotoru.Ayar(notaRitim = true, bolumRitim = null)

    /** K-072 bölüm uyarısı açık (ön-kayıt eşiği c = 4,5). Motor varsayılanında kapalı (Y-54: dev hedefleri tutmadı). */
    private val BOLUM = SembolikKontrolMotoru.Ayar(bolumRitim = BolumRitim.Ayar())

    @Test fun hatasizKayittaYerDogruVeKirmiziYok() {
        val e = eser()
        val s = kontrol(e, soyle(e))
        val y = assertIs<YerSonucu.Bulundu>(s.yer)
        assertEquals(5, y.olcuBas); assertEquals(12, y.olcuSon)
        assertEquals(32, s.notalar.size)
        assertTrue(s.notalar.all { it.durum == NotaDurumu.DOGRU }, s.notalar.filter { it.durum != NotaDurumu.DOGRU }.toString())
        assertTrue(s.hatalar.isEmpty(), s.hatalar.toString())
        assertEquals(0.0, s.ton!!.kaymaCent, 3.0)
    }

    /** K-072: tek notanın 200 ms kayması nota rengine girmez (perde doğru → DOĞRU), bölüm uyarısı da çıkmaz; sapma raporlanır. */
    @Test fun bilinenHatalarTurYonMiktar() {
        val e = eser()
        val sn = soyle(e) { i, s ->
            when (i) {
                22 -> Soylenen(s.bas, s.son, s.midi + 1.0)                 // yarım ses tiz
                28 -> Soylenen(s.bas, s.son, s.midi - 12.0)                // oktav aşağı
                34 -> Soylenen(s.bas + 0.2, s.son + 0.03, s.midi)          // 200 ms geç (sonraki notaya taşmaz)
                40 -> null                                                 // söylenmedi
                else -> s
            }
        }
        val s = kontrol(e, sn)
        fun hata(i: Int) = s.hatalar.single { i in it.notaIndeksleri }
        hata(22).let { assertEquals(HataTuru.PERDE, it.tur); assertEquals(1, it.yon); assertEquals(100.0, it.miktarCent!!, 15.0); assertEquals(6, it.olcuBas) }
        hata(28).let { assertEquals(HataTuru.OKTAV, it.tur); assertEquals(-1, it.yon) }
        hata(40).let { assertEquals(HataTuru.EKSIK_NOTA, it.tur); assertEquals(11, it.olcuBas) }
        assertEquals(3, s.hatalar.size, s.hatalar.toString())
        val kirmizi = s.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }.toSet()
        assertEquals(setOf(22, 28, 40), kirmizi)
        s.notalar.single { it.notaIndeksi == 34 }.let { assertEquals(NotaDurumu.DOGRU, it.durum); assertEquals(200.0, it.zamanSapmaMs!!, 40.0) }
        // eski davranış (karşılaştırma seçeneği) aynı kayıtta tek nota GEC verir
        val eski = kontrol(e, sn, ayar = ESKI_RITIM)
        eski.hatalar.single { 34 in it.notaIndeksleri }.let { assertEquals(HataTuru.GEC, it.tur); assertEquals(1, it.yon); assertEquals(200.0, it.miktarMs!!, 40.0) }
        assertEquals(setOf(22, 28, 34, 40), eski.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }.toSet())
    }

    /** K-072: acele (tempo hızlanması, biriken öne kayma) bölüm uyarısı: çok notalı ERKEN, notalar kırmızı değil, tür ACELE. */
    @Test fun aceleBolumUyarisi() {
        val e = eser()
        // nota 30'dan itibaren her nota bir öncekinden 120 ms erken (≈ %17 hızlanma), 36'dan sonra kayma −840 ms'de kalır
        val sn = soyle(e) { i, s -> val d = -0.12 * (i - 29).coerceIn(0, 7); Soylenen(s.bas + d, s.son + d, s.midi) }
        val s = kontrol(e, sn, ayar = BOLUM)
        val u = s.hatalar.single { it.tur == HataTuru.ERKEN || it.tur == HataTuru.GEC }
        assertEquals(HataTuru.ERKEN, u.tur); assertEquals(-1, u.yon)
        assertTrue(u.notaIndeksleri.size >= 4 && u.notaIndeksleri.any { it in 31..37 }, u.toString())
        assertTrue(u.miktarMs!! < -100.0, u.toString())
        assertEquals(BolumRitim.Tur.ACELE, BolumRitim.tur(s, u))
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI }, s.notalar.filter { it.durum == NotaDurumu.HATALI }.toString())
        // varsayılan motorda bölüm uyarısı kapalı (Y-54): ne nota kırmızısı ne ritim hatası
        val v = kontrol(e, sn)
        assertTrue(v.hatalar.isEmpty() && v.notalar.none { it.durum == NotaDurumu.HATALI }, v.hatalar.toString())
    }

    /** K-072: geç giriş (nefesten sonra bütün bölüm 340 ms geride; < 0,35 sn: serbest uzatma sayılmaz; c = 4,5'te ≈ alt sınır) bölüm uyarısı: GEC, tür GEC_GIRIS (öncesinde sessizlik). */
    @Test fun gecGirisBolumUyarisi() {
        val e = eser()
        val sn = soyle(e) { i, s -> if (i >= 36) Soylenen(s.bas + 0.34, s.son + 0.34, s.midi) else s }
        val s = kontrol(e, sn, ayar = BOLUM)
        val u = s.hatalar.single { it.tur == HataTuru.ERKEN || it.tur == HataTuru.GEC }
        assertEquals(HataTuru.GEC, u.tur); assertEquals(1, u.yon)
        assertTrue(36 in u.notaIndeksleri, u.toString())
        assertEquals(BolumRitim.Tur.GEC_GIRIS, BolumRitim.tur(s, u))
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI })
    }

    /** K-072: doğal zamanlama sapması (±60 ms, her 9 notada bir 150 ms) bölüm uyarısı vermez. */
    @Test fun dogalSapmadaBolumUyarisiYok() {
        val e = eser()
        val r = Random(11)
        val sn = soyle(e) { i, s ->
            val d = (if (i % 9 == 4) 0.15 * (if (r.nextBoolean()) 1 else -1) else r.nextDouble(-0.06, 0.06))
            Soylenen(s.bas + d, s.son + d.coerceAtMost(0.0), s.midi)
        }
        val s = kontrol(e, sn, ayar = BOLUM)
        assertTrue(s.hatalar.none { it.tur == HataTuru.ERKEN || it.tur == HataTuru.GEC }, s.hatalar.toString())
    }

    @Test fun ardisikAyniHatalarBirlesir() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i in 24..26) Soylenen(s.bas, s.son, s.midi - 1.0) else s })
        val h = s.hatalar.single()
        assertEquals(HataTuru.PERDE, h.tur); assertEquals(-1, h.yon); assertEquals(listOf(24, 25, 26), h.notaIndeksleri)
        assertEquals(7, h.olcuBas); assertEquals(7, h.olcuSon)
    }

    @Test fun gurultuluNotalarGriAsalaKirmiziDegil() {
        val e = eser()
        // 20–23: bölüt var ama perdesi ölçülemiyor (gürültü)
        val sn = soyle(e) { i, s -> if (i in 20..23) Soylenen(s.bas, s.son, s.midi, sesli = false) else s }
        val s = kontrol(e, sn)
        for (i in 20..23) {
            val n = s.notalar.single { it.notaIndeksi == i }
            assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, n.durum, "nota $i: $n")
            assertTrue(n.griNeden != null)
        }
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI }, s.hatalar.toString())
        assertEquals(4.0 / 32, s.degerlendirilemeyenOrani, 1e-9)
    }

    @Test fun sabitTonKaymasindaTopluKirmiziYok() {
        val e = eser()
        val s = kontrol(e, soyle(e, ton = { -70.0 }))
        assertTrue(s.notalar.none { it.durum == NotaDurumu.HATALI }, s.hatalar.toString())
        assertEquals(-70.0, s.ton!!.kaymaCent, 5.0)
    }

    @Test fun yavasKaymadaTopluKirmiziYokVeEgimBildirilir() {
        val e = eser()
        // kayıt başında +10 c, dakikada −60 c (≈ 23 sn'lik kayıtta sonda ≈ −13 c); 38. nota ayrıca −60 c: kayma düzeltmesinden sonra yakalanır
        val sn = soyle(e, ton = { t -> 10.0 - 60.0 * t / 60 }) { i, s -> if (i == 38) Soylenen(s.bas, s.son, s.midi - 0.6) else s }
        val s = kontrol(e, sn)
        assertEquals(-60.0, s.ton!!.egimCentDk, 15.0)
        assertEquals(10.0, s.ton!!.kaymaCent, 6.0)
        val kirmizi = s.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }
        assertEquals(listOf(38), kirmizi, "yalnız eklenen −60 c'lik nota")
        assertEquals(-1, s.hatalar.single().yon)
    }

    @Test fun ilgisizKayittaBulamadim() {
        val e = eser(3)
        val baska = eser(11)
        val s = kontrol(e, soyle(baska))
        assertIs<YerSonucu.Bulunamadi>(s.yer)
        assertTrue(s.notalar.isEmpty() && s.hatalar.isEmpty())
    }

    @Test fun baslangicOlcusuVerilinceOradanHizalar() {
        val e = eser()
        val s = kontrol(e, soyle(e), baslangic = 5)
        val y = assertIs<YerSonucu.Bulundu>(s.yer)
        assertEquals(5, y.olcuBas)
        assertTrue(s.notalar.count { it.durum == NotaDurumu.DOGRU } >= 30)
    }

    @Test fun eslikAlgilanincaPuanYok() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i == 22) Soylenen(s.bas, s.son, s.midi + 1.0) else s }, eslik = 0.3)
        assertTrue(s.eslikNedeniyleGuvenilmez)
        assertTrue(s.notalar.all { it.durum == NotaDurumu.DEGERLENDIRILEMEDI && it.griNeden == GriNeden.ESLIK })
        assertTrue(s.hatalar.isEmpty())
        assertEquals(null, s.dogruOrani)
    }

    /**
     * Tur 2 (R2): eşiğe yakın ritim sapması (120 ± 20 ms bandı) gri, kırmızı değil; bandın üstü GEC. K-072'den sonra bu
     * davranış yalnız [ESKI_RITIM] seçeneğindedir; varsayılanda iki nota da DOĞRU (ritim nota rengine/griye girmez).
     */
    @Test fun ritimBelirsizlikBandindaGri() {
        val e = eser()
        val sn = soyle(e) { i, s ->
            when (i) {
                26 -> Soylenen(s.bas + 0.125, s.son + 0.02, s.midi)   // eşiğin hemen üstü: bantta
                36 -> Soylenen(s.bas + 0.2, s.son + 0.03, s.midi)     // açıkça geç
                else -> s
            }
        }
        val yeni = kontrol(e, sn)
        assertTrue(yeni.notalar.filter { it.notaIndeksi == 26 || it.notaIndeksi == 36 }.all { it.durum == NotaDurumu.DOGRU }, yeni.notalar.toString())
        assertTrue(yeni.hatalar.isEmpty(), yeni.hatalar.toString())
        val s = kontrol(e, sn, ayar = ESKI_RITIM)
        val n26 = s.notalar.single { it.notaIndeksi == 26 }
        assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, n26.durum, n26.toString())
        assertEquals(GriNeden.OLCULEMEDI, n26.griNeden)
        assertEquals(HataTuru.GEC, s.hatalar.single { 36 in it.notaIndeksleri }.tur)
        assertTrue(s.hatalar.none { 26 in it.notaIndeksleri }, s.hatalar.toString())
    }

    /** Tur 2 (E2): oktavdan büyük, oktav bandı dışında sapma (ör. 3. harmonik +1900 c) çıkarım hatasıdır: gri. */
    @Test fun oktavOtesiSapmaGri() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i == 30) Soylenen(s.bas, s.son, s.midi + 19.0) else s })
        val n = s.notalar.single { it.notaIndeksi == 30 }
        assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, n.durum, n.toString())
        assertTrue(s.hatalar.none { 30 in it.notaIndeksleri }, s.hatalar.toString())
    }

    /** Tur 2 (Y3): aynı müzik eserde iki ayrı yerde (ve tekrar işaretiyle değil) → bulamadım (yanlış yer yok). */
    @Test fun ozdesBolumdeBulamadim() {
        val e0 = eser()
        // 32–47 notaları 0–15'in aynısı: ölçü 9–12 ile 1–4 özdeş; kayıt 32–47
        val n0 = e0.lines[0].notes
        val n = n0.mapIndexed { i, x -> if (i in 32..47) x.copy(midi = n0[i - 32].midi) else x }
        val e = e0.copy(lines = listOf(e0.lines[0].copy(notes = n)))
        val sn = (32..47).map { i -> val b = 1.0 + (n[i].startSec - n[32].startSec) * 1.2; Soylenen(b, b + SURE * 1.2 - 0.05, n[i].midi.toDouble()) }
        assertIs<YerSonucu.Bulunamadi>(kontrol(e, sn).yer)
    }

    /**
     * Tur 4: aynı özdeş bölümün KISA (8 nota, biri bir tam ses yanlış) kaydı. Aralık yolu güvenle oturmaz, mutlak perde
     * yolu bulur; orada da ikinci aday (öbür geçiş) denetlenir → bulamadım (tur 3: ilk geçiş, ölçü 1–2, seçiliyordu).
     */
    @Test fun ozdesBolumunKisaKaydindaBulamadim() {
        val e0 = eser()
        val n0 = e0.lines[0].notes
        val n = n0.mapIndexed { i, x -> if (i in 32..47) x.copy(midi = n0[i - 32].midi) else x }
        val e = e0.copy(lines = listOf(e0.lines[0].copy(notes = n)))
        val sn = (32..39).map { i -> val b = 1.0 + (n[i].startSec - n[32].startSec) * 1.2; Soylenen(b, b + SURE * 1.2 - 0.05, n[i].midi.toDouble() + if (i == 36) 2 else 0) }
        val L = sn.maxOf { it.son } + 1.0
        val g = KontrolGirdisi(FloatArray((L * 1000).toInt()), 1000, e, "e", "Soprano")
        val tani = HashMap<String, Double>()
        assertIs<YerSonucu.Bulunamadi>(SembolikKontrolMotoru().degerlendir(g, cikarim(sn), tani = tani).yer, "tanı: $tani")
        assertEquals(1.0, tani["mutlak"], "mutlak yol: $tani")
        // denetim kapalıyken aynı kayıt bir yere (ilk ya da ikinci geçiş) oturur: test bir şeyi sınıyor
        assertIs<YerSonucu.Bulundu>(SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(ozdesMutlak = false)).degerlendir(g, cikarim(sn)).yer)
    }

    /** Tur 2 (Y1): kayıt son notanın içinde bitiyorsa (bölüt kaydın sonuna dayanıyor) o nota yer aralığına girmez. */
    @Test fun kesikSonNotaYerAraligindaDegil() {
        val e = eser()
        val n = e.lines[0].notes
        val sn = soyle(e)
        // 48. nota (ölçü 13'ün ilk notası) başladı, kayıt onun içinde bitti (bölüt kaydın sonuna dayanıyor)
        val b48 = 1.0 + (n[48].startSec - n[16].startSec) * 1.2
        val son = b48 + SURE * 1.2 - 0.06
        val kesik = sn + Soylenen(b48, son, n[48].midi.toDouble())
        val g = KontrolGirdisi(FloatArray(((son + 0.01) * 1000).toInt()), 1000, e, "e", "Soprano")
        val c = cikarim(kesik).let { x -> val k = x.kareSn.indices.filter { x.kareSn[it] < son + 0.01 }; Cikarim(DoubleArray(k.size) { x.kareSn[it] }, DoubleArray(k.size) { x.kareMidi[it] }, x.notalar) }
        val y = assertIs<YerSonucu.Bulundu>(SembolikKontrolMotoru().degerlendir(g, c).yer)
        assertEquals(5, y.olcuBas)
        assertEquals(12, y.olcuSon)
        // kural kapalıyken aynı kayıt ölçü 13'ü de sayar (testin bir şeyi sınadığının kanıtı)
        val y0 = assertIs<YerSonucu.Bulundu>(SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(kesikSonSn = 0.0)).degerlendir(g, c).yer)
        assertEquals(13, y0.olcuSon)
    }

    @Test fun tonBirDisaridaTekNotaKendiDuzeltmesiniCekmez() {
        val t = DoubleArray(30) { it.toDouble() }
        val d = DoubleArray(30) { if (it == 12) 60.0 else 0.0 }
        val k = TonKestirimi.kestir(t, d)
        assertTrue(abs(k.loo(12)) < 3.0, "loo=${k.loo(12)}")
        assertTrue(abs(d[12] - k.loo(12)) > 55.0)
    }

    @Test fun jsonGidipGelir() {
        val e = eser()
        val s = kontrol(e, soyle(e) { i, s -> if (i == 22) Soylenen(s.bas, s.son, s.midi + 1.0) else s })
        val g = KontrolSonucu.json(s.json()) // JSON 6 basamağa yuvarlar: ikinci tur birebir aynı, durumlar ve hatalar aynı
        assertEquals(g, KontrolSonucu.json(g.json()))
        assertEquals(s.notalar.map { it.durum }, g.notalar.map { it.durum })
        assertEquals(s.hatalar.map { it.tur to it.notaIndeksleri }, g.hatalar.map { it.tur to it.notaIndeksleri })
    }

    // ---------- K-076 (a) kalıntı korunağı (ön-kayıt docs/olcumler/v5-sizinti-a-onkayit.md §3)

    /** Kare başına kalıntı oranı: [baskin] aralıklarında −10 dB (kalıntı baskın), başka yerde +30 dB. */
    private fun kalinti(L: Double, baskin: List<ClosedFloatingPointRange<Double>>) =
        SizintiGiderici.Kalinti(0.0, 0.016, FloatArray((L / 0.016).toInt()) { k -> if (baskin.any { k * 0.016 in it }) -10f else 30f })

    private fun kontrolKalinti(e: Score, sn: List<Soylenen>, k: SizintiGiderici.Kalinti, ayar: SembolikKontrolMotoru.Ayar, eslik: Double = Double.NaN): KontrolSonucu {
        val L = sn.maxOf { it.son } + 1.0
        val g = KontrolGirdisi(FloatArray((L * 1000).toInt()), 1000, e, "e", "Soprano")
        val c = cikarim(sn, eslik)
        return SembolikKontrolMotoru(ayar).degerlendir(g, Cikarim(c.kareSn, c.kareMidi, c.notalar, c.eslikPuani, k))
    }

    private val SIZINTI = SembolikKontrolMotoru.Ayar(sizintiGiderici = SizintiGiderici.Ayar())

    @Test fun kalintiBaskinNotaGriAsalaYesilYaDaKirmiziDegil() {
        val e = eser()
        val sn = soyle(e) { i, s -> if (i == 22) Soylenen(s.bas, s.son, s.midi + 1.0) else s }
        val b22 = sn[22 - 16]; val b23 = sn[23 - 16]
        val s = kontrolKalinti(e, sn, kalinti(sn.maxOf { it.son } + 1.0, listOf(b22.bas..b23.son)), SIZINTI)
        for (i in listOf(22, 23)) s.notalar.single { it.notaIndeksi == i }.let { assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, it.durum); assertEquals(GriNeden.ESLIK, it.griNeden) }
        assertTrue(s.hatalar.none { 22 in it.notaIndeksleri }, s.hatalar.toString())
        assertTrue(!s.eslikNedeniyleGuvenilmez)
        assertEquals(30, s.notalar.count { it.durum == NotaDurumu.DOGRU })
    }

    @Test fun kalintiCokGriKayitGuvenilmez() {
        val e = eser(); val sn = soyle(e)
        val s = kontrolKalinti(e, sn, kalinti(sn.maxOf { it.son } + 1.0, listOf(0.0..1000.0)), SIZINTI)
        assertTrue(s.eslikNedeniyleGuvenilmez)
        assertTrue(s.notalar.all { it.durum == NotaDurumu.DEGERLENDIRILEMEDI } && s.hatalar.isEmpty())
    }

    /** Temizlenmiş kayıtta K-051 kayıt düzeyi eşlik kapısı yerine nota düzeyi kural işler; bayrak kapalıyken kalıntı yok sayılır. */
    @Test fun kalintiBayragiVeEslikKapisi() {
        val e = eser(); val sn = soyle(e) { i, s -> if (i == 22) Soylenen(s.bas, s.son, s.midi + 1.0) else s }
        val acik = kontrolKalinti(e, sn, kalinti(sn.maxOf { it.son } + 1.0, emptyList()), SIZINTI, eslik = 0.3)
        assertTrue(!acik.eslikNedeniyleGuvenilmez)
        assertEquals(setOf(22), acik.notalar.filter { it.durum == NotaDurumu.HATALI }.map { it.notaIndeksi }.toSet())
        val kapali = kontrolKalinti(e, sn, kalinti(sn.maxOf { it.son } + 1.0, listOf(0.0..1000.0)), SembolikKontrolMotoru.Ayar())
        assertEquals(kontrol(e, sn), kapali)
    }
}
