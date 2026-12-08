package com.notauyumu.core.kontrol

import com.notauyumu.core.GercekSesTest
import com.notauyumu.core.dsp.Fft
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File
import java.util.zip.GZIPOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * K-082 K (ön-kayıt docs/olcumler/k082-K-onkayit.md): eşlik kapısı adaylarının ölçümü için kayıt başına spektral tepe dökümü.
 * Yalnız ESLIK_DOKUM=<çıktı dizini> ile koşar (git dışı; gerçek kayıttan türetilmiş sayısal döküm, scratchpad'e).
 * Kaynaklar (mutlak yol): ESLIK_V3 (kontrol-refustu-v3; dev + dev-ek, test HARİÇ), ESLIK_ID (insan-dogrusu-v1; eğitim +
 * dışarıda, test HARİÇ, `temiz` eşi), ESLIK_GERCEK (testdata-ozel/ses). Çıkarım önbelleği KONTROL_ONBELLEK.
 *
 * Döküm, [EslikAlgisi.puan] ile aynı kareleri ve FFT'yi kullanır; tepe eşikleri gevşek (çıkarım Python'da yeniden
 * süzülür, `scripts/k082_eslik_kapisi.py`). Tabandaki puan ([EslikAlgisi.puan]) eşitlik denetimi için ayrıca yazılır.
 */
class EslikKapisiDokumTest {
    private data class Kayit(val kaynak: String, val ad: String, val kume: String, val etiket: String, val ses: File, val onbellekKume: String?, val ek: Map<String, Any?>)

    @Test
    fun dokum() {
        val cikti = File(System.getenv("ESLIK_DOKUM") ?: return).apply { mkdirs() }
        val liste = ArrayList<Kayit>()
        System.getenv("ESLIK_V3")?.let { kok ->
            for (kume in listOf("dev", "dev-ek")) {
                @Suppress("UNCHECKED_CAST")
                val bolme = Json.parse(File(kok, "$kume/bolme.json").readText()) as Map<String, Any?>
                File(kok, kume).listFiles()!!.filter { File(it, "dogruluk.json").isFile }.sortedBy { it.name }.forEach { d ->
                    @Suppress("UNCHECKED_CAST")
                    val j = Json.parse(File(d, "dogruluk.json").readText()) as Map<String, Any?>
                    val kosul = j["kosul"] as String
                    val et = when (kosul) { "esliksiz", "kulaklik" -> "kendi"; else -> "eslik" }
                    liste += Kayit("v3", "$kume/${d.name}", "$kume-${bolme[d.name]}", et, File(d, j["kayit_dosyasi"] as String), "refustu-$kume",
                        mapOf("kosul" to kosul, "parti" to j["parti"], "eser" to j["eser"]))
                }
            }
        }
        System.getenv("ESLIK_ID")?.let { kok ->
            for (kume in listOf("egitim", "disarida")) File(kok, kume).listFiles()!!.sortedBy { it.name }.forEach { d ->
                @Suppress("UNCHECKED_CAST")
                val b = Json.parse(File(d, "bilgi.json").readText()) as Map<String, Any?>
                @Suppress("UNCHECKED_CAST")
                val k = b["kosul"] as Map<String, Any?>
                val ses = File(d, "ses").listFiles()!!.first { it.name.startsWith("temiz.") }
                liste += Kayit("id", d.name, kume, if (k["eslik"] == true) "eslik" else "kendi", ses, "id-$kume",
                    mapOf("ortam" to k["ortam"], "kap" to k["kap"], "parti" to b["grup"], "eser" to b["eser"]))
            }
        }
        System.getenv("ESLIK_GERCEK")?.let { kok ->
            val kendi = setOf("Bisiklet_Bass_yeni.wav", "K_z_lc_k_-_Alto.m4a", "K_z_lc_k_-_Soprano.m4a", "K_z_lc_klar_Bass_F_rat.mp3", "Jentends_le_moulin_soprano-tenor.m4a")
            File(kok).listFiles()!!.filter { it.extension in setOf("wav", "m4a", "mp3") }.sortedBy { it.name }.forEach { f ->
                liste += Kayit("gercek", f.name, "gercek", if (f.name in kendi) "kendi" else "eslik", f, null, emptyMap())
            }
        }
        println("ESLIK döküm: ${liste.size} kayıt")
        val sr = 22050
        KulliyatVeri.paralelSirali(liste.filter { !File(cikti, dosyaAdi(it)).exists() }, { k ->
            val ses = if (k.kaynak == "v3") KontrolRefustuTest.sesOku(k.ses, sr) else GercekSesTest.coz(k.ses, sr)
            val c = if (k.onbellekKume != null) CikarimOnbellek.al(k.ses, k.onbellekKume, k.ad.substringAfter('/')) { Cikarim.sesten(ses, sr) }
                else Cikarim.sesten(ses, sr)
            val taban = EslikAlgisi.puan(ses, sr, c.kareSn, c.kareMidi)
            val d = tepeler(ses, sr, c.kareSn, c.kareMidi)
            d["kaynak"] = k.kaynak; d["ad"] = k.ad; d["kume"] = k.kume; d["etiket"] = k.etiket; d["taban"] = taban; d["ek"] = k.ek
            d
        }) { k, d ->
            GZIPOutputStream(File(cikti, dosyaAdi(k)).outputStream()).bufferedWriter().use { it.write(Json.write(d)) }
            println("ESLIK ${k.kaynak} ${k.ad} ${k.etiket} taban=${d["taban"]}")
        }
    }

    private fun dosyaAdi(k: Kayit) = "${k.kaynak}--${k.ad.replace('/', '_')}.json.gz"

    /** [EslikAlgisi.puan] kareleri: her 2. sesli kare; yerel tepe, ≥ 6 dB belirginlik, kare tepesinden ≤ 50 dB aşağı. */
    private fun tepeler(ses: FloatArray, sr: Int, kareSn: DoubleArray, kareMidi: DoubleArray): LinkedHashMap<String, Any?> {
        val n = Fft.kuvvet2((0.07 * sr).roundToInt()).coerceAtLeast(256)
        val fft = Fft(n)
        val pencere = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / (n - 1)) }
        val re = DoubleArray(n); val im = DoubleArray(n)
        val kutu = sr.toDouble() / n
        val lo = max(1, (EslikAlgisi.ALT_HZ / kutu).toInt()); val hi = min(n / 2 - 2, (EslikAlgisi.UST_HZ / kutu).toInt())
        val db = DoubleArray(n / 2)
        val komsu = DoubleArray(41)
        val kareler = ArrayList<List<Any?>>()
        val spektrumlar = ArrayList<FloatArray>()
        var k = 0
        while (k < kareSn.size) {
            val m = kareMidi[k]
            val c = (kareSn[k] * sr).roundToInt()
            if (!m.isNaN() && c - n / 2 >= 0 && c + n / 2 <= ses.size) {
                for (i in 0 until n) { re[i] = ses[c - n / 2 + i] * pencere[i]; im[i] = 0.0 }
                fft.transform(re, im)
                var mx = -1e9
                for (i in 0 until n / 2) { db[i] = 10 * log10(re[i] * re[i] + im[i] * im[i] + 1e-24); if (i in lo..hi && db[i] > mx) mx = db[i] }
                val tp = ArrayList<List<Number>>()
                for (i in lo..hi) {
                    if (db[i] < db[i - 1] || db[i] < db[i + 1] || db[i] < mx - 50) continue
                    val a = max(0, i - 20); val b = min(n / 2 - 1, i + 20); val say = b - a + 1
                    for (j in a..b) komsu[j - a] = db[j]
                    komsu.sort(0, say)
                    val bel = db[i] - komsu[say / 2]
                    if (bel < 6) continue
                    tp += listOf(i, r2(db[i] - mx), r2(bel))
                }
                kareler += listOf(k, r2(mx), tp)
                spektrumlar += FloatArray(hi - lo + 1) { db[lo + it].toFloat() }
            }
            k += EslikAlgisi.ADIM
        }
        // K1: kutu başına ortanca (analiz kareleri üstünden; mutlak dB)
        val ortanca = DoubleArray(hi - lo + 1) { b ->
            val v = FloatArray(spektrumlar.size) { spektrumlar[it][b] }; v.sort(); if (v.isEmpty()) Double.NaN else r2(v[v.size / 2].toDouble())
        }
        return linkedMapOf("n" to n, "kutu" to kutu, "lo" to lo, "hi" to hi,
            "kareSn" to kareSn.map { r4(it) }, "kareMidi" to kareMidi.map { if (it.isNaN()) null else r4(it) },
            "kareler" to kareler, "ortanca" to ortanca.toList())
    }

    private fun r2(x: Double) = Math.round(x * 100) / 100.0
    private fun r4(x: Double) = Math.round(x * 10000) / 10000.0
}
