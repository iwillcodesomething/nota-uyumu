package com.notauyumu.core.siniflandirici

import com.notauyumu.core.paket.Json
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@JsModule("node:fs")
@JsNonModule
private external object NodeFs {
    fun existsSync(yol: String): Boolean
    fun readFileSync(yol: String): dynamic
}

private fun existsSync(yol: String) = NodeFs.existsSync(yol)
private fun readFileSync(yol: String): dynamic = NodeFs.readFileSync(yol)

/**
 * EK3 X2: [SesTuruSiniflandirici] Kotlin/JS'de (web aynı kod) JVM/ORT zinciriyle aynı puanı verir ve süresi (Node).
 * Ağırlık dosyası depodan Node `fs` ile okunur (yalnız test; ürün web'de paket dosyasını okur). Dosya bulunamazsa test
 * bir şey yapmadan geçer (ör. depo dışı koşu).
 */
class SesTuruSiniflandiriciJsTest {
    private fun oku(yol: String): ByteArray? {
        var d: String = js("process.cwd()") as String
        while (true) {
            val f = "$d/$yol"
            if (existsSync(f)) {
                val b = readFileSync(f)
                val n = b.length as Int
                return ByteArray(n) { (b[it] as Int).toByte() }
            }
            val ust = d.substringBeforeLast('/', "")
            if (ust.isEmpty() || ust == d) return null
            d = ust
        }
    }

    /** scripts/x2_kapi_egit.py `sentetik` ile aynı sinyal (jvmTest SiniflandiriciKapi.sentetik'in ortak kod hâli). */
    private fun sentetik(n: Int, sr: Int): FloatArray {
        var s = 12345UL
        return FloatArray(n) { i ->
            val t = i.toDouble() / sr
            var v = 0.3 * sin(2 * PI * 220.0 * t + 2.0 * sin(2 * PI * 5.0 * t)) + 0.15 * sin(2 * PI * 440.7 * t) +
                0.08 * sin(2 * PI * 1323.0 * t) + 0.05 * sin(2 * PI * (300.0 + 2000.0 * t) * t)
            s = s * 6364136223846793005UL + 1442695040888963407UL
            v += 0.05 * ((s shr 40).toDouble() / 16777216.0 - 0.5)
            if (t >= 1.2 && t < 1.4) v = 0.0
            (round(v * 32767.0) / 32768.0).toFloat()
        }
    }

    @Test
    fun puanEgitimZinciriyleAyniVeSure() {
        val b = oku("app/src/main/assets/siniflandirici/mn04.bin") ?: return
        val j = oku("core/src/jvmTest/resources/siniflandirici/kapi-lojistik.json") ?: return
        @Suppress("UNCHECKED_CAST") val ornek = ((Json.parse(j.decodeToString()) as Map<String, Any?>)["ornek"] as Map<String, Any?>)["puan"] as List<Number>
        val t0 = js("Date.now()") as Double
        val s = SesTuruSiniflandirici(b)
        val t1 = js("Date.now()") as Double
        val p = s.pencerePuanlari(sentetik(3 * 22050, 22050), 22050)
        assertEquals(ornek.size, p.sayi)
        var fark = 0.0
        for (i in ornek.indices) fark = max(fark, abs(p.puan[i] - ornek[i].toDouble()))
        println("SINIFLANDIRICI-JS puan en büyük |Δ| (ORT/numpy eğitim zincirine karşı) $fark")
        assertTrue(fark <= 1e-3, "puan |Δ| $fark")
        // Süre: 10 sn 44,1 kHz ses (ısınmadan sonra)
        val ses = sentetik(441000, 44100)
        val t2 = js("Date.now()") as Double
        val q = s.pencerePuanlari(ses, 44100)
        val t3 = js("Date.now()") as Double
        val a32 = com.notauyumu.core.dsp.YenidenOrnekleyici.donustur(ses, 44100, 32000)
        val t4 = js("Date.now()") as Double
        val lm = SesTuruSiniflandirici.logMel(a32)
        val t5 = js("Date.now()") as Double
        println("SINIFLANDIRICI-SURE JS (Node) yükleme ${t1 - t0} ms; 10 sn ses ${t3 - t2} ms (${(t3 - t2) / 10} ms / ses sn), " +
            "${q.sayi} pencere; bunun 32 kHz'e örneklemesi ${t4 - t3} ms, log-mel ${t5 - t4} ms (${lm[0].size} kare)")
    }
}
