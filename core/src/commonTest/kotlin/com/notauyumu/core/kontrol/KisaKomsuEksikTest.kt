package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.cikarma.CikanNota
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * K-076 kaçan/haksız teşhisi (ön-kayıt docs/olcumler/v5-refustu-kacan.md §4): [SembolikKontrolMotoru.Ayar.eksikKomsuKisaSn].
 * Legato kısa nota komşunun bölütüne karışınca eski kural EKSİK (haksız kırmızı) der; bayrak açıkken gri. Bayrak kapalı
 * (varsayılan) davranış bit bit aynı; sessiz kalan kısa nota bayrakla da EKSİK.
 */
class KisaKomsuEksikTest {
    /** Ölçü başına 4 nota: 0,6 + 0,2 + 0,4 + 0,6 sn (ölçü 1,8 sn), 16 ölçü; ardışık perdeler farklı. */
    private val SURELER = doubleArrayOf(0.6, 0.2, 0.4, 0.6)

    private fun eser(): Score {
        val r = Random(5); var p = 64; var t = 0.0
        val notalar = (0 until 64).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(55, 76) }
            val n = Note(p, t, SURELER[i % 4], i / 4 + 1, null, i); t += SURELER[i % 4]; n
        }
        val olculer = (0 until 16).map { k -> val b = k * 1.8; Measure(k + 1, "${k + 1}", b, b + 1.8, listOf(b, b + 0.6, b + 0.8, b + 1.2), 4.0) }
        return Score("Kisa", null, listOf(VoiceLine("s", "Soprano", "Soprano", notalar)), olculer, 100.0)
    }

    /** Bölüt (kayıt sn) + karelerdeki perde (MIDI; NaN sessiz). */
    private class Bolut(val bas: Double, val son: Double, val midi: Double)

    /** Yazılı 16..47 kayıtta 1,0 sn'den (tempo 1); [degistir] bölüt listesini düzenler. */
    private fun soyle(e: Score, degistir: (MutableList<Bolut>, Map<Int, Int>) -> Unit = { _, _ -> }): List<Bolut> {
        val n = e.lines[0].notes
        val out = ArrayList<Bolut>(); val yer = HashMap<Int, Int>()
        for (i in 16..47) {
            val b = 1.0 + n[i].startSec - n[16].startSec
            yer[i] = out.size
            out += Bolut(b, b + n[i].durationSec - 0.03, n[i].midi.toDouble())
        }
        degistir(out, yer)
        return out
    }

    /** [kare]: kare perdesini veren parçalar (bölütten ayrı: karışmış bölütte kareler komşunun perdesini taşır). */
    private fun cikarim(bolutler: List<Bolut>, kare: List<Bolut> = bolutler): Cikarim {
        val L = bolutler.maxOf { it.son } + 1.0
        val t = DoubleArray((L / 0.016).toInt()) { it * 0.016 + 0.008 }
        val m = DoubleArray(t.size) { k ->
            val n = kare.firstOrNull { t[k] >= it.bas && t[k] < it.son }
            if (n == null || n.midi.isNaN()) Double.NaN else n.midi + 0.08 * sin(2 * PI * 5.0 * t[k])
        }
        return Cikarim(t, m, bolutler.filter { !it.midi.isNaN() }.map { CikanNota(it.bas, it.son, it.midi.roundToInt(), 0.9) }, Double.NaN)
    }

    private fun kontrol(e: Score, c: Cikarim, ayar: SembolikKontrolMotoru.Ayar): KontrolSonucu {
        val L = c.kareSn.last() + 0.5
        return SembolikKontrolMotoru(ayar).degerlendir(KontrolGirdisi(FloatArray((L * 1000).toInt()), 1000, e, "e", "Soprano"), c)
    }

    /**
     * Kural, eşleşmeyen notanın penceresine bakar; bitiş çapası birleşik bölütün sonunu komşunun bitişi sayıp pencereyi
     * sıfıra yakın daraltır (sentetikte gri OLCULEMEDI; gerçek kayıtta pencere 0,1–0,3 sn kayık kalıyor). Kuralı yalıtmak için
     * iki testte bitiş çapası kapalı ([KAPALI_BC] taban).
     */
    private val KAPALI_BC = SembolikKontrolMotoru.Ayar(bitisCapasi = false)
    private val ACIK = KAPALI_BC.copy(eksikKomsuKisaSn = 0.30)

    /** 21 (0,2 sn) bir önceki notanın (20) bölütüne karışmış: kareler 20'nin perdesini taşır, 21'in kendi bölütü yok. */
    private fun karisik(e: Score): Pair<List<Bolut>, List<Bolut>> {
        val b = soyle(e)
        val i20 = 20 - 16; val i21 = 21 - 16
        val birlesik = b.toMutableList().apply { this[i20] = Bolut(b[i20].bas, b[i21].son, b[i20].midi); removeAt(i21) }
        return birlesik to birlesik
    }

    @Test fun kapaliykenVarsayilanlaAyni() {
        val e = eser()
        for (c in listOf(cikarim(soyle(e)), karisik(e).let { (b, k) -> cikarim(b, k) })) {
            assertEquals(kontrol(e, c, SembolikKontrolMotoru.Ayar()).json(), kontrol(e, c, SembolikKontrolMotoru.Ayar(eksikKomsuKisaSn = 0.0)).json())
        }
        // hatasız kayıtta bayrak açık da aynı sonuç
        val c = cikarim(soyle(e))
        assertEquals(kontrol(e, c, SembolikKontrolMotoru.Ayar()).json(), kontrol(e, c, ACIK).json())
    }

    @Test fun karismisKisaNotaAcikkenGriKapaliykenEksik() {
        val e = eser()
        val (b, k) = karisik(e)
        val c = cikarim(b, k)
        val eski = kontrol(e, c, KAPALI_BC)
        val yeni = kontrol(e, c, ACIK)
        val n21eski = eski.notalar.single { it.notaIndeksi == 21 }
        val n21yeni = yeni.notalar.single { it.notaIndeksi == 21 }
        assertEquals(NotaDurumu.HATALI, n21eski.durum, eski.notalar.toString())
        assertTrue(eski.hatalar.any { it.tur == HataTuru.EKSIK_NOTA && 21 in it.notaIndeksleri })
        assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, n21yeni.durum)
        assertEquals(GriNeden.KISA_NOTA, n21yeni.griNeden)
        // başka hiçbir nota değişmez
        assertEquals(eski.notalar.filter { it.notaIndeksi != 21 }, yeni.notalar.filter { it.notaIndeksi != 21 })
    }

    @Test fun sessizKisaNotaAcikkenDeEksikVeSonucAyni() {
        val e = eser()
        // 25 (0,2 sn) söylenmedi: sessiz pencere (eksik notanın asıl yolu); 28 (0,6 sn) söylenmedi, 27 onun yerini de tutuyor
        val b = soyle(e) { l, y ->
            l[y[25]!!] = Bolut(l[y[25]!!].bas, l[y[25]!!].son, Double.NaN)
            l[y[27]!!] = Bolut(l[y[27]!!].bas, l[y[28]!!].son, l[y[27]!!].midi)
            l.removeAt(y[28]!!)
        }
        val c = cikarim(b)
        val acik = SembolikKontrolMotoru.Ayar(eksikKomsuKisaSn = 0.30)
        val s = kontrol(e, c, acik)
        assertTrue(s.hatalar.any { it.tur == HataTuru.EKSIK_NOTA && 25 in it.notaIndeksleri }, s.notalar.filter { it.notaIndeksi in 24..29 }.toString())
        // kural yalnız "komşu bölütü + kısa nota" yolunu değiştirir: bu kayıtta sonuç bayraksızla bit bit aynı
        assertEquals(kontrol(e, c, SembolikKontrolMotoru.Ayar()).json(), s.json())
    }

    /** Ön-kayıt §10: iki oktav aşağı söylenen nota bayrakla gri (oktav ötesi), bayraksız OKTAV; bir oktav her iki durumda OKTAV. */
    @Test fun ikiOktavBayraklaGri() {
        val e = eser()
        val c = cikarim(soyle(e) { l, y ->
            l[y[22]!!] = Bolut(l[y[22]!!].bas, l[y[22]!!].son, l[y[22]!!].midi - 24.0)
            l[y[30]!!] = Bolut(l[y[30]!!].bas, l[y[30]!!].son, l[y[30]!!].midi - 12.0)
        })
        val eski = kontrol(e, c, SembolikKontrolMotoru.Ayar())
        val yeni = kontrol(e, c, SembolikKontrolMotoru.Ayar(oktavYalnizBir = true))
        assertTrue(eski.hatalar.any { it.tur == HataTuru.OKTAV && 22 in it.notaIndeksleri }, eski.hatalar.toString())
        assertEquals(NotaDurumu.DEGERLENDIRILEMEDI, yeni.notalar.single { it.notaIndeksi == 22 }.durum)
        assertTrue(yeni.hatalar.any { it.tur == HataTuru.OKTAV && 30 in it.notaIndeksleri })
        assertEquals(eski.notalar.filter { it.notaIndeksi != 22 }, yeni.notalar.filter { it.notaIndeksi != 22 })
        val hatasiz = cikarim(soyle(e))
        assertEquals(kontrol(e, hatasiz, SembolikKontrolMotoru.Ayar()).json(), kontrol(e, hatasiz, SembolikKontrolMotoru.Ayar(oktavYalnizBir = true)).json())
    }
}
