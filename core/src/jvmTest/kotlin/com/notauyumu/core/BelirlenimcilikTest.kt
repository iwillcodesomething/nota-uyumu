package com.notauyumu.core

import com.notauyumu.core.paket.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * GOREV-7 EK1 §5.4: aynı girdi ve aynı kodla iki koşu birebir aynı sayıyı vermeli. Küçük, sentetik alt küme:
 * Isınma Korali'nin iki partisi, sentetik korist (tohumlu hata, vibrato, gürültü, oda yankısı), YIN ve puanlama
 * (HoparlorDeneyi zinciri). Gerçek veri yok; CI'da çalışır.
 *
 * Süreç içi: iki koşu aynı süreçte karşılaştırılır (tohumsuz rastgelelik, paylaşılan durum).
 * Süreçler arası: BELIRLENIM_CIKTI verilirse sonuçlar oraya JSON olarak yazılır; scripts/belirlenimcilik.py testi iki
 * ayrı JVM'de çalıştırıp dosyaları karşılaştırır (kimlik tabanlı hashCode sırası, iş parçacığı sırası gibi süreçten
 * sürece değişen etkiler). Sayılar yuvarlanmadan, Double.toString ile (gidiş-dönüş kesin) yazılır.
 */
class BelirlenimcilikTest {
    private fun s(d: Double?) = d?.toString()

    fun sonuclar(): Map<String, Any?> {
        val eser = HoparlorDeneyi.eser()
        val out = linkedMapOf<String, Any?>()
        for (p in eser.lines.take(2)) {
            val (notalar, puan) = HoparlorDeneyi.calistir(HoparlorDeneyi.KOSULLAR[1], HoparlorDeneyi.YIN, p, eser, 1000L + p.id.hashCode(), ScoringSettings(hataCent = 80.0))
            out[p.id] = linkedMapOf(
                "puan" to puan.map { s(it) },
                "notalar" to notalar.map { listOf(it.hata.name, it.karar?.toString(), s(it.sapma), s(it.temizSapma)) },
            )
        }
        return out
    }

    @Test
    fun sentetikAltKume_ikiKosuBirebirAyni() {
        val a = sonuclar()
        val b = sonuclar()
        assertTrue("alt küme boş olmamalı", a.isNotEmpty())
        assertEquals("aynı süreçte iki koşu", Json.write(a), Json.write(b))
        System.getenv("BELIRLENIM_CIKTI")?.let { File(it).writeText(Json.write(a)) }
    }
}
