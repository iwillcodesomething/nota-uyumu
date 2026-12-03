package com.notauyumu.core

import com.notauyumu.core.siniflandirici.KapiKurali
import com.notauyumu.core.siniflandirici.PencerePuanlari
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * EK3 X2 (K-045): Söyle sonrası ölçüm zinciri ([SoyleSonrasiOlcum]). Kapı kapalı ve YIN iken sonuç külliyat zinciriyle
 * (HedefliOlcer, kapısız) aynı; kapı açıkken korist susarken gelen konuşma benzeri sesin ölçülmüş kareleri
 * değerlendirilemedi olur (R-3), koristin söylediği kareler kalır. Sınıflandırıcı burada sahte puanlayıcıdır (karar
 * kuralının ve bağlamanın testi); gerçek mn04 ile aynı senaryo jvmTest `SoyleSonrasiOlcumJvmTest`'te.
 */
class SoyleSonrasiOlcumTest {
    private val sr = 22050
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
        Note(69, 0.0, 2.0, 1, chordGroup = 0), Note(72, 2.0, 2.0, 2, chordGroup = 1)))
    private val kapali = X2Ayarlari(PerdeKaynagi.YIN, false, KapiKurali.DIZI, 0.0)
    private val acik = X2Ayarlari(PerdeKaynagi.YIN, true, KapiKurali.DIZI, 0.0)

    /** 0–2 sn korist A4 söylüyor (hedef A4, sonra Do5) (harmonikli); 2–4 sn korist susuyor, konuşma benzeri ses (hece hece süzülen 150–210 Hz). */
    private val ses: FloatArray = SentetikSes.koristVeKonusma(sr, 2.0, 4.0)

    /** Sahte sınıflandırıcı: merkezi 2 sn'den önceki pencereler korist (+10), sonrakiler yabancı (−10); eşik 0. */
    private val sahte: (FloatArray, Int) -> PencerePuanlari = { x, r ->
        val n = maxOf(1, ((x.size.toDouble() / r - 1.0) / 0.25).toInt() + 1)
        val m = DoubleArray(n) { it * 0.25 + 0.5 }
        PencerePuanlari(m, DoubleArray(n) { if (m[it] < 2.0) 10.0 else -10.0 }, 0.0)
    }

    @Test
    fun varsayilanAyardaYenidenOlcumGerekmez() {
        assertFalse(kapali.yenidenOlcer)
        assertTrue(acik.yenidenOlcer)
        assertTrue(X2Ayarlari(PerdeKaynagi.SWIFTF0, false, KapiKurali.DIZI, 0.0).yenidenOlcer)
    }

    @Test
    fun kapaliykenKulliyatZinciriyleAyni() {
        val eski = HedefliOlcer(sr, parti, emptyList(), calanHarmonik = 6).olc(ses)
        assertEquals(eski, SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = kapali))
        // Puanlayıcı verilse de kapı kapalıyken kullanılmaz
        assertEquals(eski, SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = kapali, puanlayici = sahte))
        // Açık kapı, sınıflandırıcı yoksa (ağırlık yüklenemedi): kapısız
        assertEquals(eski, SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = acik))
        // Oktav kanıtı yoksa oktav adımı ölçümleri değiştirmez
        assertEquals(eski, SoyleSonrasiOlcum.zincir(ses, sr, parti, emptyList(), emptyList(), ayar = kapali).kareler)
    }

    @Test
    fun eserZamaniEslemesiDogrusalkenBaslangicSnIleAyni() {
        val a = SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), baslangicSn = 1.5, ayar = kapali)
        val b = HedefliOlcer(sr, parti, emptyList(), 1.5, 6).olc(ses)
        assertEquals(b, a)
        val c = SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = kapali, eserZamani = { it / sr + 1.5 })
        assertEquals(a.size, c.size)
        for (i in a.indices) { assertTrue(abs(a[i].timeSec - c[i].timeSec) < 1e-9); assertEquals(a[i].midi, c[i].midi) }
    }

    @Test
    fun zamanliSesCapalarindanEserZamani() {
        // Çalma hızı %50: eser zamanı ses zamanının yarısı hızla akar (her 512 örnekte bir çapa)
        val z = ZamanliSes(sr)
        var i = 0
        while (i < ses.size) { val b = minOf(ses.size, i + 512); z.ekle(ses.copyOfRange(i, b), 10.0 + 0.5 * (b - 1).toDouble() / sr); i = b }
        val k = SoyleSonrasiOlcum.olc(z, parti, emptyList(), ayar = kapali)
        val d = SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = kapali)
        assertEquals(d.size, k.size)
        for (j in d.indices) assertTrue(abs(k[j].timeSec - (10.0 + 0.5 * d[j].timeSec)) < 1e-6, "kare $j: ${k[j].timeSec}")
    }

    @Test
    fun kapiAcikkenKoristSusarkenKonusmaDegerlendirilemez() {
        val once = ArrayList<HedefliYol>()
        val sonra = ArrayList<HedefliYol>()
        val a = SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = kapali, iz = { _, y -> once += y })
        val b = SoyleSonrasiOlcum.olc(ses, sr, parti, emptyList(), ayar = acik, puanlayici = sahte, iz = { _, y -> sonra += y })
        assertEquals(a.size, b.size)
        val konusma = a.indices.filter { a[it].timeSec in 2.3..3.7 }
        val olculen = konusma.count { a[it].midi != null && a[it].guvenilir }
        assertTrue(olculen > konusma.size / 4, "kapısız ölçüm konuşmada perde bulmalı (koristin hatası sayılır): $olculen / ${konusma.size}")
        for (j in konusma) {
            assertEquals(null, b[j].midi, "kare ${a[j].timeSec}: konuşma ölçülmemeli")
            if (a[j].midi != null) { assertFalse(b[j].guvenilir); assertTrue(b[j].kapandi); assertEquals(HedefliYol.KAPI, sonra[j]) }
        }
        // Korist söylerken kareler kalır (M-X2.9'un sentetik karşılığı)
        val korist = a.indices.filter { a[it].timeSec in 0.3..1.7 && a[it].midi != null }
        assertTrue(korist.size > 20)
        for (j in korist) assertEquals(a[j], b[j], "kare ${a[j].timeSec}: korist kalmalı")
        // Puan: konuşma kırmızı değil, değerlendirilemedi
        val m = listOf(Measure(1, "1", 0.0, 2.0, listOf(0.0)), Measure(2, "2", 2.0, 4.0, listOf(2.0)))
        val rA = SoyleSonrasiOlcum.puanla(parti, m, a, ScoringSettings(), 0.0, 4.0)
        val rB = SoyleSonrasiOlcum.puanla(parti, m, b, ScoringSettings(), 0.0, 4.0)
        assertTrue(rA.notes[1].evaluated, "kapısız: konuşma notayı puanlar")
        assertFalse(rB.notes[1].evaluated, "kapılı: konuşmalı nota değerlendirilemedi")
        assertEquals(rA.notes[0].evaluated, rB.notes[0].evaluated)
        // Puan yoksa neden kapı (yalnız konuşmalı bölüm): metin hoparlör değil, "arka planda başka ses" (Android ve web)
        assertEquals(0.0, rA.kapiDegerlendirilemeyenOran)
        assertTrue(rB.kapiDegerlendirilemeyenOran > 0.4, "kapı oranı ${rB.kapiDegerlendirilemeyenOran}")
        val yalnizKonusma = SoyleSonrasiOlcum.puanla(parti, m, b, ScoringSettings(), 2.0, 4.0)
        assertFalse(yalnizKonusma.puanGosterilir)
        assertEquals(PuanYokNedeni.KAPI, yalnizKonusma.puanYokNedeni)
        assertEquals(null, SoyleSonrasiOlcum.puanla(parti, m, a, ScoringSettings(), 2.0, 4.0).puanYokNedeni)
        // Kapı kapalıyken hiçbir kare kapı işareti taşımaz (çıktı X2 öncesiyle aynı)
        assertTrue(a.none { it.kapandi })
    }
}

/** Testlerin ortak sentetik sesi (telif yok; aynı tohumla aynı örnekler). */
object SentetikSes {
    /**
     * [koristSn] sn korist A4 (440 Hz, 3 harmonik, hafif vibrato), sonra [toplamSn]'ye kadar korist susar ve konuşma benzeri
     * ses gelir: 0,14–0,26 sn heceler, her hecede 150–210 Hz arası süzülen perde, ünlü benzeri 5 harmonik, hece arası boşluk.
     */
    fun koristVeKonusma(sr: Int, koristSn: Double, toplamSn: Double, tohum: Long = 7): FloatArray {
        val x = FloatArray((toplamSn * sr).toInt())
        var faz = 0.0
        for (i in x.indices) {
            val t = i.toDouble() / sr
            if (t >= koristSn) break
            val f = 440.0 * (1 + 0.004 * sin(2 * PI * 5.5 * t))
            faz += 2 * PI * f / sr
            val zarf = minOf(1.0, t / 0.03, (koristSn - t) / 0.03)
            x[i] = (zarf * (0.25 * sin(faz) + 0.1 * sin(2 * faz) + 0.05 * sin(3 * faz))).toFloat()
        }
        var s = tohum
        fun r(): Double { s = s * 6364136223846793005L + 1442695040888963407L; return ((s ushr 11).toDouble() / (1L shl 53).toDouble()) }
        var t = koristSn + 0.05
        while (t < toplamSn - 0.1) {
            val d = 0.14 + 0.12 * r()
            val f0 = 150.0 + 60.0 * r(); val f1 = f0 * (0.85 + 0.3 * r())
            val a = (t * sr).toInt(); val b = minOf(x.size, ((t + d) * sr).toInt())
            var p = 0.0
            for (i in a until b) {
                val u = (i - a).toDouble() / (b - a)
                p += 2 * PI * (f0 + (f1 - f0) * u) / sr
                val zarf = sin(PI * u)
                var v = 0.0
                for (h in 1..5) v += sin(h * p) * (if (h == 2 || h == 3) 0.6 else 0.3) / h
                x[i] = (0.35 * zarf * v).toFloat()
            }
            t += d + 0.03 + 0.08 * r()
        }
        return x
    }
}
