package com.notauyumu.core.kontrol

import com.notauyumu.core.Measure
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.cikarma.X4Sentez
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * v5 K11 "fuzz: yeni giriş yolları": Kontrol'ün yeni girişi (korist kaydı → ürün motoru) bozuk/alakasız/uç seslerle.
 * Dosya baş denetimi (Ogg/Opus, M4A, MP3, WAV…) mevcut İçe alma fuzz'ında ([com.notauyumu.core.IceFuzzTest],
 * `IceKulliyatTest.kulliyatKayittanEser`); bu test çözülmüş sesin motora girdiği yolu dener: çökme yok, asılma yok
 * (girdi başına 20 sn), sonuç JSON gidiş-dönüşü kararlı, "bulundu" ise yer eserin içinde, sessiz/alakasız seste yer
 * uydurulmaz. Eser ve sesler sentetik (belirlenimci tohum).
 */
class KontrolFuzzTest {
    private val SR = 16000

    private fun eser(): Score {
        val r = Random(3); var p = 52
        val notalar = (0 until 32).map { i ->
            if (i > 0) { var d = 0; while (d == 0) d = r.nextInt(-4, 5); p = (p + d).coerceIn(43, 62) }
            Note(p, i * 0.5, 0.5, i / 4 + 1, null, i)
        }
        val olculer = (0 until 8).map { k -> val b = k * 2.0; Measure(k + 1, "${k + 1}", b, b + 2.0, List(4) { b + it * 0.5 }, 4.0) }
        return Score("Fuzz", null, listOf(VoiceLine("b", "Bas", "Bas", notalar)), olculer, 120.0)
    }

    /** (ad, ses, örnekleme, sessiz/alakasız mı: true ise "bulundu" beklenmez). */
    private fun girdiler(e: Score): List<Triple<String, Pair<FloatArray, Int>, Boolean>> {
        val r = Random(20261206)
        val soylenen = e.lines[0].notes.subList(8, 24).mapIndexed { k, n -> X4Sentez.Nota(0.8 + k * 0.5, 0.8 + k * 0.5 + 0.47, n.midi) }
        val iyi = X4Sentez.ses(X4Sentez.uret(SR, 9.6, soylenen, -55.0, 30.0, 5))
        fun g(ad: String, x: FloatArray, sr: Int = SR, alakasiz: Boolean = false) = Triple(ad, x to sr, alakasiz)
        return listOf(
            g("boş", FloatArray(0), alakasiz = true),
            g("tek örnek", floatArrayOf(0.3f), alakasiz = true),
            g("100 ms", FloatArray(SR / 10) { (0.2 * Math.sin(it * 0.1)).toFloat() }, alakasiz = true),
            g("sessiz 30 sn", FloatArray(SR * 30), alakasiz = true),
            g("beyaz gürültü 10 sn", FloatArray(SR * 10) { r.nextFloat() * 2 - 1 }, alakasiz = true),
            g("DC +1", FloatArray(SR * 5) { 1f }, alakasiz = true),
            g("kırpılmış kare dalga", FloatArray(SR * 5) { if ((it / 40) % 2 == 0) 1f else -1f }, alakasiz = true),
            g("NaN dolu", FloatArray(SR * 3) { Float.NaN }, alakasiz = true),
            g("sonsuz", FloatArray(SR * 3) { if (it % 2 == 0) Float.POSITIVE_INFINITY else Float.NEGATIVE_INFINITY }, alakasiz = true),
            g("aralıkta NaN", iyi.copyOf().also { for (i in 1000 until 3000) it[i] = Float.NaN }),
            g("çok yüksek genlik", FloatArray(iyi.size) { iyi[it] * 1000f }),
            g("çok kısık", FloatArray(iyi.size) { iyi[it] * 1e-6f }),
            g("ters faz", FloatArray(iyi.size) { -iyi[it] }),
            g("8 kHz örnekleme", iyi.filterIndexed { i, _ -> i % 2 == 0 }.toFloatArray(), sr = 8000),
            g("48 kHz bildirimi (yanlış hız)", iyi, sr = 48000),
            g("örnekleme 1", iyi, sr = 1, alakasiz = true),
            g("örnekleme 0", iyi, sr = 0, alakasiz = true),
            g("ritim yok, tek perde 20 sn", FloatArray(SR * 20) { (0.3 * Math.sin(2 * Math.PI * 110.0 * it / SR)).toFloat() }, alakasiz = true),
            g("kesik kesik (her 50 ms susar)", FloatArray(iyi.size) { if ((it / 800) % 2 == 0) iyi[it] else 0f }),
            g("rastgele parçalar", FloatArray(SR * 8) { i -> if ((i / 1600) % 3 == 0) iyi[(i * 7) % iyi.size] else r.nextFloat() * 0.01f }),
        )
    }

    @Test fun bozukVeUcSeslerdeCokmeYok() {
        val e = eser()
        val motor = UrunKontrol.urun()
        val havuz = Executors.newSingleThreadExecutor { Thread(null, it, "kontrol-fuzz", 256L * 1024 * 1024).apply { isDaemon = true } }
        val sorunlar = ArrayList<String>()
        try {
            for ((ad, ses, alakasiz) in girdiler(e)) {
                val is_ = havuz.submit<KontrolSonucu> { motor.kontrolEt(KontrolGirdisi(ses.first, ses.second, e, "fuzz", "b")) { _, _ -> } }
                val s = try { is_.get(20, TimeUnit.SECONDS) } catch (x: TimeoutException) {
                    is_.cancel(true); sorunlar += "$ad: asılı"; break
                } catch (x: java.util.concurrent.ExecutionException) {
                    // sözleşme dışı örnekleme hızı açık bir IllegalArgumentException'la reddedilir; başka her istisna çökmedir
                    if (ses.second < UrunKontrol.EN_AZ_ORNEKLEME && x.cause is IllegalArgumentException) { println("NU_FUZZ $ad: reddedildi"); continue }
                    sorunlar += "$ad: çökme ${x.cause?.javaClass?.simpleName}: ${x.cause?.message}"; continue
                }
                if (ses.second < UrunKontrol.EN_AZ_ORNEKLEME) { sorunlar += "$ad: sözleşme dışı hız reddedilmedi"; continue }
                val geri = runCatching { KontrolSonucu.json(s.json()) }.getOrNull()
                if (geri == null || geri.json() != s.json()) sorunlar += "$ad: JSON gidiş-dönüşü"
                val y = s.yer
                if (y is YerSonucu.Bulundu) {
                    if (y.olcuBas < 1 || y.olcuSon > e.measures.size || y.olcuBas > y.olcuSon) sorunlar += "$ad: yer eser dışında ${y.olcuBas}–${y.olcuSon}"
                    if (alakasiz) sorunlar += "$ad: alakasız seste yer uyduruldu ${y.olcuBas}–${y.olcuSon}"
                }
                if (s.notalar.any { it.sapmaCent?.isNaN() == true }) sorunlar += "$ad: NaN sapma"
                println("NU_FUZZ $ad: ${if (y is YerSonucu.Bulundu) "bulundu ${y.olcuBas}–${y.olcuSon}" else "bulunamadı"}, ${s.hatalar.size} hata")
            }
        } finally { havuz.shutdownNow() }
        assertEquals(emptyList(), sorunlar)
    }
}
