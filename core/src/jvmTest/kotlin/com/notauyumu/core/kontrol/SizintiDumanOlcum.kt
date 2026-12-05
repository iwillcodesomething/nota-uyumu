package com.notauyumu.core.kontrol

import com.notauyumu.core.Score
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.kontrol.sizinti.SizintiCikarma
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor
import kotlin.test.Test

/**
 * K-076 m.3(b) duman ölçümü (ön-kayıt `docs/olcumler/v5-sizinti-b-onkayit.md` §5): `kontrol-refustu/<küme>` örnekleri
 * motordan bayrak KAPALI ve AÇIK geçer; hizalama KÂHİN (`dogruluk.refustu.referans_yeri.parcalar`, saat kayması dahil),
 * çünkü `ReferansHizalama` başka işte. Çıktı: M-RU.2 (korist susarken puanlanan oran, yeşil sayısı), M-RU.4 (hata yakalama),
 * haksız ceza ve değ. yok — her biri değ. yok oranıyla. `SIZINTI_DUMAN=1`; dev yalnız ölçüm kuyruğundan
 * (`SIZINTI_DUMAN_KUME=dev`). Kod çözme yerel ffmpeg ile (ağ yok).
 */
class SizintiDumanOlcum {
    private fun coz(f: File, sr: Int): FloatArray {
        val p = ProcessBuilder("ffmpeg", "-v", "error", "-nostdin", "-i", f.path, "-ac", "1", "-ar", "$sr", "-f", "f32le", "-")
            .redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val b = p.inputStream.readBytes(); check(p.waitFor() == 0) { "ffmpeg: $f" }
        val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(b.size / 4) { bb.getFloat() }
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.m(k: String) = this[k] as Map<String, Any?>?
    private fun Any?.d() = (this as Number).toDouble()

    /** Çalınan sinyal kayıt zaman çizgisinde (üreticideki `calinan_sinyal` ile aynı; uç yumuşatması yok). */
    private fun kahinHizala(d: Map<String, Any?>, ref: FloatArray, n: Int, sr: Int): FloatArray? {
        val ry = d.m("refustu")?.m("referans_yeri") ?: return null
        @Suppress("UNCHECKED_CAST") val parcalar = ry["parcalar"] as List<Map<String, Any?>>
        val y = FloatArray(n)
        for (p in parcalar) {
            val n0 = Math.round(p["kayit_bas"].d() * sr).toInt(); val n1 = minOf(n, Math.round(p["kayit_son"].d() * sr).toInt())
            val r0 = p["referans_bas"].d() * sr; val hiz = p["hiz"].d()
            for (i in n0 until n1) {
                val t = r0 + (i - n0) * hiz; val k = floor(t).toInt(); val f = (t - k).toFloat()
                if (k >= 0 && k + 1 < ref.size) y[i] += ref[k] * (1 - f) + ref[k + 1] * f
            }
        }
        return y
    }

    @Test
    fun dumanOlc() {
        assumeTrue("SIZINTI_DUMAN=1 değil", System.getenv("SIZINTI_DUMAN") == "1")
        val kok = File(System.getenv("SIZINTI_DUMAN_DIZIN") ?: "../testdata-ozel/kontrol-refustu")
        val kume = System.getenv("SIZINTI_DUMAN_KUME") ?: "duman"
        val ornekler = File(kok, kume).listFiles { f -> File(f, "dogruluk.json").exists() }?.sortedBy { it.name } ?: emptyList()
        assumeTrue("külliyat yok: $kok/$kume", ornekler.isNotEmpty())
        val sAyar = SizintiCikarma.Ayar(suzgecSn = System.getenv("SIZINTI_L")?.toDouble() ?: 0.25,
            gecis = System.getenv("SIZINTI_GECIS")?.toInt() ?: 2, ileriMs = System.getenv("SIZINTI_ILERI")?.toDouble() ?: 10.0)
        val eserler = HashMap<String, Score>()
        val hizalanmis = HashMap<String, FloatArray?>()
        val kapali = SembolikKontrolMotoru()
        val acik = SembolikKontrolMotoru(SembolikKontrolMotoru.Ayar(sizintiCikarma = sAyar), referansHizalayici = { g -> hizalanmis[g.eserId + "#" + g.ses.size] })
        val sonuc = mapOf("kapali" to ArrayList<Pair<Map<String, Any?>, KontrolSonucu>>(), "acik" to ArrayList())
        for (dir in ornekler) {
            @Suppress("UNCHECKED_CAST") val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val sr = (d["sr"] as Number).toInt()
            val ses = coz(File(dir, d["kayit_dosyasi"] as String), sr)
            val refAd = d["referans_dosyasi"] as String?
            val ref = refAd?.let { coz(File(dir, it), sr) }
            val e = eserler.getOrPut(d["eser"] as String) { ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText()) }
            hizalanmis[d["eser"] as String + "#" + ses.size] = ref?.let { r -> if (d.m("refustu")?.get("kulaklik") == true) null else kahinHizala(d, r, ses.size, sr) }
            val g = KontrolGirdisi(ses, sr, e, d["eser"] as String, d["parti"] as String, referansSes = ref, referansOrnekleme = sr)
            for ((ad, m) in listOf("kapali" to kapali, "acik" to acik)) {
                val t0 = System.nanoTime()
                val s = m.kontrolEt(g) { _, _ -> }
                sonuc[ad]!! += d to s
                val pu = s.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI }
                println("SIZINTI-DUMAN ${dir.name} ${d["kosul"]} ${d.m("refustu")?.get("tur")} $ad: yer ${s.yer::class.simpleName} " +
                    "nota ${s.notalar.size} puanlanan $pu yesil ${s.notalar.count { it.durum == NotaDurumu.DOGRU }} " +
                    "esliksiz-guvenilmez ${s.eslikNedeniyleGuvenilmez} ${"%.1f".format((System.nanoTime() - t0) / 1e9)} sn")
            }
        }
        for ((ad, l) in sonuc) {
            val susar = l.filter { it.first.m("refustu")?.get("korist_susar") == true }
            val toplam = susar.sumOf { it.second.notalar.size }
            val puanlanan = susar.sumOf { p -> p.second.notalar.count { it.durum != NotaDurumu.DEGERLENDIRILEMEDI } }
            val yesil = susar.sumOf { p -> p.second.notalar.count { it.durum == NotaDurumu.DOGRU } }
            val nd = NotaDegerlendirme(l.filter { it.first.m("refustu")?.get("korist_susar") != true }, kapali.ayar)
            println("SIZINTI-OZET $ad M-RU.2 susar kayıt ${susar.size}: puanlanan $puanlanan/$toplam yeşil $yesil")
            println("SIZINTI-OZET $ad hata ${Json.write(nd.hataJson())}")
            println("SIZINTI-OZET $ad haksiz ${Json.write(nd.haksizJson())}")
            println("SIZINTI-OZET $ad tumuyle-guvenilmez ${l.count { it.second.eslikNedeniyleGuvenilmez }}/${l.size}")
        }
    }
}
