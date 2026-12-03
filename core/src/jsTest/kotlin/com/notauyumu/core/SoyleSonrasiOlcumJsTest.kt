package com.notauyumu.core

import com.notauyumu.core.siniflandirici.SesTuruSiniflandirici
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@JsModule("node:fs")
@JsNonModule
private external object X2Fs {
    fun existsSync(yol: String): Boolean
    fun readFileSync(yol: String): dynamic
}

/**
 * EK3 X2 (K-045): web'in kullandığı Kotlin/JS çekirdeğinde [SoyleSonrasiOlcum], gerçek mn04 ağırlığıyla (Node `fs` ile
 * depodan; ürün web'de paket dosyasını okur). Kapı açıkken korist susarken gelen konuşma benzeri ses değerlendirilemedi;
 * JVM'deki `SoyleSonrasiOlcumJvmTest` ile aynı senaryo. Süre: 20 sn ses için tam zincir (Node; tarayıcıda ana iş parçacığı).
 * Ağırlık dosyası bulunamazsa test bir şey yapmadan geçer (depo dışı koşu).
 */
class SoyleSonrasiOlcumJsTest {
    private val sr = 22050
    private val parti = VoiceLine("s", "Soprano", "Soprano", listOf(
        Note(69, 0.0, 1.0, 1, chordGroup = 0), Note(57, 1.0, 1.0, 1, chordGroup = 1), Note(72, 2.0, 2.0, 2, chordGroup = 2)))

    private fun oku(yol: String): ByteArray? {
        var d: String = js("process.cwd()") as String
        while (true) {
            val f = "$d/$yol"
            if (X2Fs.existsSync(f)) {
                val b = X2Fs.readFileSync(f)
                val n = b.length as Int
                return ByteArray(n) { (b[it] as Int).toByte() }
            }
            val ust = d.substringBeforeLast('/', "")
            if (ust.isEmpty() || ust == d) return null
            d = ust
        }
    }

    @Test
    fun kapiAcikkenKonusmaDegerlendirilemezVeSure() {
        val b = oku("app/src/main/assets/siniflandirici/mn04.bin") ?: return
        val sinif = SesTuruSiniflandirici(b)
        val kapali = X2Ayarlari(PerdeKaynagi.YIN, false, X2Ayar.KAPI_KURALI, X2Ayar.KAPI_ESIK)
        val acik = kapali.copy(kapiAcik = true)
        val x = SentetikSes.koristVeKonusma(sr, 2.0, 4.0)
        val a = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList(), ayar = kapali)
        val k = SoyleSonrasiOlcum.olc(x, sr, parti, emptyList(), siniflandirici = sinif, ayar = acik)
        assertEquals(a.size, k.size)
        val konusma = a.indices.filter { a[it].timeSec in 2.3..3.7 && a[it].midi != null }
        val korist = a.indices.filter { a[it].timeSec in 0.3..1.7 && a[it].midi != null }
        val konusmaKalan = konusma.count { k[it].midi != null }
        val koristKalan = korist.count { k[it].midi != null }
        println("X2-BAGLAMA-JS [eşik ${X2Ayar.KAPI_ESIK}] konuşma: ${konusma.size} kareden kalan $konusmaKalan; korist: ${korist.size} kareden kalan $koristKalan")
        assertTrue(konusma.size > 20)
        assertTrue(konusmaKalan <= konusma.size / 10, "konuşmadan kalan $konusmaKalan / ${konusma.size}")

        // Süre: 20 sn ses (aynı 4 sn'lik desen yinelenir), tam zincir YIN + kapı (SwiftF0 + mn04 + ölçüm)
        val uzun = FloatArray(20 * sr) { x[it % x.size] }
        val t0 = js("Date.now()") as Double
        SoyleSonrasiOlcum.olc(uzun, sr, parti, emptyList(), ayar = kapali)
        val t1 = js("Date.now()") as Double
        SoyleSonrasiOlcum.olc(uzun, sr, parti, emptyList(), siniflandirici = sinif, ayar = acik)
        val t2 = js("Date.now()") as Double
        println("X2-BAGLAMA-SURE JS (Node) 20 sn ses: ölçüm YIN kapısız ${t1 - t0} ms; tam zincir YIN + kapı ${t2 - t1} ms")
    }
}
