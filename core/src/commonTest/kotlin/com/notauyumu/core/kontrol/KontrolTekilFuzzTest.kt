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
 * K-079 değişmezi (fuzz; sentetik çıkarım, ses yok, hızlı, JVM + JS): motor çıktısında bir nota konumu (ilk nota indeksi +
 * ölçü) hata listesinde EN FAZLA bir kez. Girdiler rastgele: yanlış perde/oktav, söylenmeyen nota, notanın ardında bir ya da
 * iki fazla bölüt, zamanlama oynaması; ürün ayarı (ritim kapalı) ve bütün ritim uyarıları açık ayar.
 */
class KontrolTekilFuzzTest {
    private val SURE = 0.6

    private fun eser(tohum: Int): Score {
        val r = Random(tohum); var p = 64
        val notalar = (0 until 64).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(55, 76) }
            Note(p, i * SURE, SURE, i / 4 + 1, null, i)
        }
        val olculer = (0 until 16).map { k -> val b = k * 4 * SURE; Measure(k + 1, "${k + 1}", b, b + 4 * SURE, List(4) { b + it * SURE }, 4.0) }
        return Score("Fuzz", null, listOf(VoiceLine("s", "Soprano", "Soprano", notalar)), olculer, 100.0)
    }

    private class Bolut(val bas: Double, val son: Double, val midi: Double)

    private fun soyle(e: Score, r: Random): List<Bolut> {
        val n = e.lines[0].notes
        val out = ArrayList<Bolut>()
        for (i in 16..47) {
            val b = 1.0 + (n[i].startSec - n[16].startSec) * 1.2 + r.nextDouble(-0.06, 0.06) + (if (r.nextDouble() < 0.08) r.nextDouble(-0.25, 0.25) else 0.0)
            val s = b + SURE * 1.2 - 0.05
            val x = r.nextDouble()
            if (x < 0.06) continue // söylenmedi (EKSIK)
            val kay = when {
                x < 0.16 -> listOf(-3, -2, -1, 1, 2, 3)[r.nextInt(6)].toDouble()
                x < 0.20 -> if (r.nextBoolean()) 12.0 else -12.0
                else -> r.nextDouble(-0.1, 0.1)
            }
            val m = n[i].midi + kay
            val fazla = r.nextDouble().let { if (it < 0.15) 1 else if (it < 0.22) 2 else 0 }
            if (fazla == 0) { out += Bolut(b, s, m); continue }
            // notanın ardında 1–2 fazla bölüt (komşulardan uzak perde)
            val pay = (s - b) / (fazla + 2)
            out += Bolut(b, b + 2 * pay - 0.01, m)
            for (f in 0 until fazla) out += Bolut(b + (2 + f) * pay, b + (3 + f) * pay - 0.01, n[i].midi + (if (r.nextBoolean()) 6.0 else -6.0) + f)
        }
        return out
    }

    private fun cikarim(sn: List<Bolut>): Cikarim {
        val L = sn.maxOf { it.son } + 1.0
        val t = DoubleArray((L / 0.016).toInt()) { it * 0.016 + 0.008 }
        val m = DoubleArray(t.size) { k -> sn.firstOrNull { t[k] >= it.bas && t[k] < it.son }?.let { it.midi + 0.08 * sin(2 * PI * 5.0 * t[k]) } ?: Double.NaN }
        return Cikarim(t, m, sn.map { CikanNota(it.bas, it.son, it.midi.roundToInt(), 0.9) })
    }

    private val ayarlar = listOf(
        "urun" to SembolikKontrolMotoru.Ayar(),
        "ritim" to SembolikKontrolMotoru.Ayar(notaRitim = true, bolumRitim = BolumRitim.Ayar(), girisRitim = GirisRitim.Ayar(), ritimEgilim = RitimEgilim.Ayar()),
    )

    @Test fun rastgeleGirdilerdeNotaKonumuTekil() {
        val sayac = HashMap<String, Int>(); val hamSayac = HashMap<String, Int>(); val kayip = ArrayList<String>()
        var toplam = 0
        for (tohum in 0 until 120) for ((ad, ayar) in ayarlar) {
            val r = Random(tohum * 7919 + 13)
            val e = eser(tohum % 5 + 1)
            val sn = soyle(e, r)
            val L = sn.maxOf { it.son } + 1.0
            val g = KontrolGirdisi(FloatArray((L * 1000).toInt()), 1000, e, "e", "Soprano")
            val m = SembolikKontrolMotoru(ayar)
            val ham = m.degerlendirHam(g, cikarim(sn))
            val s = m.degerlendir(g, cikarim(sn))
            toplam++
            // kanıt: tekilleştirmeden önce motor aynı konuma birden çok hata koyuyordu (K-079 öncesi çökme nedeni)
            for (y in KontrolDegismez.yinelenenler(ham)) hamSayac["$ad:$y"] = (hamSayac["$ad:$y"] ?: 0) + 1
            for (y in KontrolDegismez.yinelenenler(s)) sayac["$ad:$y"] = (sayac["$ad:$y"] ?: 0) + 1
            KontrolDegismez.kayipVarMi(ham, s)?.let { kayip += "$ad/$tohum: $it" }
            if (KontrolDegismez.yinelenenler(ham).isEmpty()) assertEquals(ham.json(), s.json(), "yinelenme yokken çıktı değişti")
        }
        println("TEKIL fuzz: $toplam koşu; tekilleştirme öncesi yinelenen konum türleri: $hamSayac; sonrası: $sayac")
        assertTrue(hamSayac.isNotEmpty(), "sınama düzeni: fuzz yinelenme üretmeli (fazla bölüt + nota hatası)")
        assertTrue(sayac.isEmpty(), "yinelenen nota konumu: $sayac")
        assertTrue(kayip.isEmpty(), "birleştirmede hata türü/yönü kayboldu: ${kayip.take(5)}")
    }

    /**
     * Geri sarmalı referans üstü kayıt (deneysel anahtar AÇIK, ürün yolu, kâhinsiz): son geçiş kazanır, bir yazılı nota
     * sonuçta bir kez (W'de indeks tekrarı yok); hata listesinde nota konumu tekil.
     */
    @Test fun geriSarmaliRefustuNotaBirKez() {
        val sr = 16000
        val plan = listOf(0.5 to 9.5, 5.0 to 12.5)
        val bulgular = ArrayList<String>()
        for ((tohum, duzey) in listOf(47 to 6.0, 51 to 0.0, 52 to -6.0)) {
            val o = KalintiSentez.geriSarmali(sr, plan, yanlis = mapOf((0 to 8) to 2, (1 to 9) to -1, (1 to 13) to 2), duzeyDb = duzey, tohum = tohum)
            val g = KontrolGirdisi(o.kayit, sr, o.eser, "kalinti", "Soprano", calinanReferans = o.referans, calinanReferansOrnekleme = sr)
            val s = UrunKontrol.urun(KontrolAyari(deneyselRefustu = true)).kontrolEt(g) { _, _ -> }
            assertEquals(s, s.tekillestir(), "ürün çıktısı zaten tekil olmalı")
            val tekrar = s.notalar.groupingBy { it.notaIndeksi to it.olcu }.eachCount().filterValues { it > 1 }
            val indeksTekrar = s.notalar.groupingBy { it.notaIndeksi }.eachCount().filterValues { it > 1 }
            println("TEKIL geri sarma tohum $tohum düzey $duzey: yer ${s.yer} nota ${s.notalar.size} hatalar ${s.hatalar.map { "${it.tur}${it.notaIndeksleri}@${it.olcuBas}" }} yinelenen ${KontrolDegismez.yinelenenler(s)}")
            assertTrue(s.notalar.isNotEmpty(), "sınama düzeni: sonuç boş (${s.yer})")
            if (tekrar.isNotEmpty() || indeksTekrar.isNotEmpty()) bulgular += "tohum $tohum: notalar'da tekrar $tekrar / $indeksTekrar"
            KontrolDegismez.yinelenenler(s).takeIf { it.isNotEmpty() }?.let { bulgular += "tohum $tohum: hata konumu yineleniyor $it" }
        }
        assertTrue(bulgular.isEmpty(), bulgular.joinToString("\n"))
    }
}

/** K-079 değişmezi denetimi (testler ortak). */
internal object KontrolDegismez {
    /** Aynı (ilk nota indeksi, ölçü) konumuna düşen hata gruplarının tür imzaları ("PERDE+FAZLA_NOTA" gibi). */
    fun yinelenenler(s: KontrolSonucu): List<String> =
        s.hatalar.filter { it.notaIndeksleri.isNotEmpty() }.groupBy { it.notaIndeksleri.first() to it.olcuBas }.values
            .filter { it.size > 1 }.map { g -> g.joinToString("+") { it.tur.name } }

    /**
     * Ek şart (Ekrem, K-079): birleştirmede hiçbir hata kaybolmaz. Ham ve tekil çıktının (tür, yön) çoklu kümesi ve geri açılmış
     * hataların tamamı (alanlarıyla) aynı; tekil çıktının birincil + ek türleri hamın tür kümesini verir. Sorun yoksa null.
     */
    fun kayipVarMi(ham: KontrolSonucu, tekil: KontrolSonucu): String? {
        fun torba(l: List<KontrolHatasi>) = l.groupingBy { it.tur to it.yon }.eachCount()
        val satirTurleri = tekil.hatalar.flatMap { listOf(it.tur to it.yon) + it.ekler.map { e -> e.tur to e.yon } }.groupingBy { it }.eachCount()
        return when {
            torba(ham.hatalar) != satirTurleri -> "tür/yön: ham ${torba(ham.hatalar)} tekil $satirTurleri"
            ham.hatalar.toSet() != tekil.hatalarAcik().toSet() || ham.hatalar.size != tekil.hatalarAcik().size -> "açılmış hatalar hamla aynı değil"
            ham.hatalar.map { it.tur }.toSet() != tekil.hatalar.flatMap { listOf(it.tur) + it.ekTurler }.toSet() -> "tür kümesi değişti"
            else -> null
        }
    }
}
