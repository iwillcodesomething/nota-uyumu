package com.notauyumu.core.cikarma

import com.notauyumu.core.SwiftF0
import com.notauyumu.core.SwiftF0Sonuc
import com.notauyumu.core.paket.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max

/**
 * EK3 X4 (A) altın test: saf Kotlin [SestenNotaCikarma] ile Python zinciri (`scripts/x4_cikarma_altin.py`, beklenti
 * `resources/x4/cikarma-altin.json`) aynı sentetik seslerde karşılaştırılır. Ses iki tarafta da aynı formülle üretilir
 * ([X4Sentez]; önce örnek toplamları denetlenir).
 *
 * Toleranslar (16 kHz durumlarında, Python'un perde iziyle; ayrım yeniden örnekleyici ve SwiftF0 farkını dışarıda bırakır):
 * - özellikler: |fark| ≤ 1e-4 (float32 çıktı; JSON 6 anlamlı basamak),
 * - olasılık: |fark| ≤ 1e-9,
 * - yalın bölütleyici ve nota başı uygulanmış notalar: sayı ve midi aynı, sınırlar ±1e-9 sn, güven ±1e-9.
 * Uçtan uca (Kotlin SwiftF0 ve 22,05 kHz'de [com.notauyumu.core.dsp.PoliFazOrnekleme] ile): nota sayısı ve midi aynı, sınırlar ±10 ms.
 */
class SestenNotaCikarmaAltinTest {
    @Suppress("UNCHECKED_CAST")
    private val altin = Json.parse(javaClass.getResourceAsStream("/x4/cikarma-altin.json")!!.readBytes().decodeToString()) as Map<String, Any?>

    @Suppress("UNCHECKED_CAST")
    private val durumlar = altin["durumlar"] as List<Map<String, Any?>>

    private fun Map<String, Any?>.d(k: String) = (this[k] as Number).toDouble()

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.dizi(k: String) = (this[k] as List<Any?>).map { (it as Number).toDouble() }.toDoubleArray()

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.notalar(k: String) = (this[k] as List<List<Any?>>).map {
        CikanNota((it[0] as Number).toDouble(), (it[1] as Number).toDouble(), (it[2] as Number).toInt(), (it[3] as Number).toDouble())
    }

    @Suppress("UNCHECKED_CAST")
    private fun ses(d: Map<String, Any?>): ShortArray {
        val notalar = (d["notalar"] as List<List<Any?>>).map {
            X4Sentez.Nota((it[0] as Number).toDouble(), (it[1] as Number).toDouble(), (it[2] as Number).toInt())
        }
        val q = X4Sentez.uret(d.d("sr").toInt(), d.d("sure"), notalar, d.d("gurultu_db"), d.d("vib_cent"), d.d("tohum").toLong())
        assertEquals("${d["ad"]}: örnek sayısı", d.d("ornek_sayisi").toInt(), q.size)
        assertEquals("${d["ad"]}: örnek toplamı (sentez Python'la aynı değil)", d.d("toplam").toLong(), q.sumOf { it.toLong() })
        assertEquals("${d["ad"]}: kareler toplamı", d.d("kare_toplam").toLong(), q.sumOf { it.toLong() * it })
        return q
    }

    private fun pythonPerde(d: Map<String, Any?>): SwiftF0Sonuc {
        val hz = d.dizi("swift_hz"); val g = d.dizi("swift_guven")
        // Python'un zaman damgası (k · 256) / 16000 (x4_nota_olc._SwiftF0Ort); Kotlin SwiftF0 k · 0,016 verir (son bitte
        // farklı olabilir: sınırdaki karenin güven ortalamasına girip girmediğini değiştirir, notaları değiştirmez)
        return SwiftF0Sonuc(DoubleArray(hz.size) { it * SwiftF0.HOP / 16000.0 }, hz, g, DoubleArray(hz.size))
    }

    private fun ayniNotalar(ad: String, beklenen: List<CikanNota>, bulunan: List<CikanNota>, sinirTol: Double, guvenTol: Double?) {
        assertEquals("$ad: nota sayısı\nbeklenen $beklenen\nbulunan $bulunan", beklenen.size, bulunan.size)
        for ((i, b) in beklenen.withIndex()) {
            val k = bulunan[i]
            assertEquals("$ad nota $i midi", b.midi, k.midi)
            assertEquals("$ad nota $i baş", b.basSn, k.basSn, sinirTol)
            assertEquals("$ad nota $i son", b.sonSn, k.sonSn, sinirTol)
            if (guvenTol != null) assertEquals("$ad nota $i güven", b.guven, k.guven, guvenTol)
        }
    }

    private fun enBuyukSinirFarki(a: List<CikanNota>, b: List<CikanNota>) =
        a.zip(b).maxOfOrNull { (x, y) -> max(abs(x.basSn - y.basSn), abs(x.sonSn - y.sonSn)) } ?: 0.0

    @Test
    fun pythonPerdesiyleAraCiktilarAyni() {
        val rapor = StringBuilder()
        for (d in durumlar.filter { it.d("sr").toInt() == 16000 }) {
            val ad = d["ad"] as String
            val x = X4Sentez.ses(ses(d))
            val r = SestenNotaCikarma.perdeden(x, 16000, x, pythonPerde(d))
            // özellikler
            @Suppress("UNCHECKED_CAST")
            val oz = d["ozellikler"] as List<List<Any?>>
            assertEquals("$ad: kare sayısı", oz.size, r.ozellikler.nKare)
            val fark = DoubleArray(NotaBasi.K)
            for (k in oz.indices) for (f in 0 until NotaBasi.K) {
                fark[f] = max(fark[f], abs((oz[k][f] as Number).toDouble() - r.ozellikler[k, f]))
            }
            for (f in 0 until NotaBasi.K) assertTrue("$ad: özellik ${NotaBasi.OZELLIK_ADLARI[f]} farkı ${fark[f]}", fark[f] <= 1e-4)
            // olasılık
            val p = d.dizi("olasilik")
            var pFark = 0.0
            for (k in p.indices) pFark = max(pFark, abs(p[k] - r.olasilik[k]))
            assertTrue("$ad: olasılık farkı $pFark", pFark <= 1e-9)
            // notalar
            ayniNotalar("$ad yalın", d.notalar("yalin"), r.yalin, 1e-9, 1e-9)
            ayniNotalar("$ad nota başı", d.notalar("notalar_nb"), r.notalar, 1e-9, 1e-9)
            // uygulama, Python olasılığıyla da aynı
            ayniNotalar("$ad uygula(py p)", d.notalar("notalar_nb"), NotaBasi.uygula(d.notalar("yalin"), p, perde = pythonPerde(d)), 1e-9, 1e-9)
            rapor.append("$ad: en büyük özellik farkı ${fark.max()} (${NotaBasi.OZELLIK_ADLARI[fark.indices.maxBy { fark[it] }]}), " +
                "olasılık farkı $pFark, nota ${r.notalar.size}\n")
        }
        println("X4 altın (Python perde iziyle):\n$rapor")
    }

    @Test
    fun uctanUcaKotlinSwiftF0() {
        val rapor = StringBuilder()
        for (d in durumlar) {
            val ad = d["ad"] as String
            val sr = d.d("sr").toInt()
            val x = X4Sentez.ses(ses(d))
            val r = SestenNotaCikarma.ayrintili(x, sr)
            var cent = 0.0; var guven = 0.0
            if (sr == 16000) {
                val py = pythonPerde(d)
                assertEquals(py.size, r.perde.size)
                for (k in 0 until py.size) {
                    guven = max(guven, abs(py.guven[k] - r.perde.guven[k]))
                    if (py.guven[k] >= 0.5) cent = max(cent, abs(1200 * ln(py.hz[k] / r.perde.hz[k]) / ln(2.0)))
                }
            }
            ayniNotalar("$ad uçtan uca yalın", d.notalar("yalin"), r.yalin, 0.010, null)
            ayniNotalar("$ad uçtan uca", d.notalar("notalar_nb"), r.notalar, 0.010, null)
            assertEquals(r.notalar, SestenNotaCikarma.cikar(x, sr))
            rapor.append("$ad (sr $sr): nota ${r.notalar.size}, en büyük sınır farkı yalın ${enBuyukSinirFarki(d.notalar("yalin"), r.yalin)} " +
                "nb ${enBuyukSinirFarki(d.notalar("notalar_nb"), r.notalar)} sn" +
                (if (sr == 16000) ", SwiftF0 sesli cent farkı $cent, güven farkı $guven" else "") + "\n")
        }
        println("X4 altın (uçtan uca Kotlin):\n$rapor")
    }

    @Test
    fun yenidenOrneklemeScipyIleAyni() {
        // PoliFazOrnekleme = scipy.signal.resample_poly (22 050 → 16 000 Hz): her 37. örnek, ±1e-7 (float32 son bit)
        for (d in durumlar.filter { it.d("sr").toInt() != 16000 }) {
            val x16 = com.notauyumu.core.dsp.PoliFazOrnekleme.donustur(X4Sentez.ses(ses(d)), d.d("sr").toInt(), 16000)
            assertEquals(d.d("x16_n").toInt(), x16.size)
            val py = d.dizi("x16_ornek")
            var fark = 0.0; var ayni = 0
            for (i in py.indices) { val f = abs(py[i] - x16[37 * i]); fark = max(fark, f); if (f == 0.0) ayni++ }
            println("${d["ad"]}: yeniden örnekleme en büyük fark $fark, bit bit aynı $ayni/${py.size}")
            assertTrue("${d["ad"]}: yeniden örnekleme farkı $fark", fark <= 1e-7)
        }
    }

    @Test
    fun agirlikJsonIleAyni() {
        // Üretilmiş Kotlin sabitinin kaynağı depodaki model (betik --kontrol ile de denetlenir: scripts/test_x4_cikarma.py)
        assertEquals(27, NotaBasiAgirlik.N_OZ)
        assertEquals(12, NotaBasiAgirlik.BAGLAM)
        assertEquals(NotaBasi.OZELLIK_ADLARI, (altin["ozellik_adlari"] as List<*>).map { it as String })
    }
}
