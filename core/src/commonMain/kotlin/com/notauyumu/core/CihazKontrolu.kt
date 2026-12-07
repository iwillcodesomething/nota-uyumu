package com.notauyumu.core

import com.notauyumu.core.paket.Json
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Görev 7 §6.3: cihaz kontrolü sihirbazının ortak hesapları ve rapor biçimi (Android ve web aynı kod). Ölçümleri
 * platform yapar (mikrofon, çalma, ekran kareleri, OMR); burada sayılar özetlenir, JSON ve okunur Türkçe özet üretilir.
 * Rapor yalnız cihazda üretilir; kullanıcı kendisi paylaşır (ağ yok, R-1). Ses kaydı rapora girmez.
 */
object CihazKontrolu {
    const val SURUM = 1
    /** Ses seviyesi blok uzunluğu (sn). */
    private const val BLOK_SN = 0.05

    /** Mikrofon: sessizlikte gürültü tabanı (blok RMS'lerinin %10'luk dilimi) ve söylerken seviye (%90), dBFS. */
    data class Seviye(val gurultuTabaniDbfs: Double, val sesDbfs: Double) {
        val farkDb: Double get() = sesDbfs - gurultuTabaniDbfs
    }

    /** Ekran: kare aralıklarından yenileme hızı ve kaydırma akıcılığı. Takılma: ortancanın 1,5 katından uzun kare. */
    data class Akicilik(val kareSayisi: Int, val ortalamaHz: Double, val ortancaMs: Double, val p95Ms: Double, val takilmaOrani: Double)

    data class Rapor(
        val platform: String,
        val cihaz: String,
        val sistem: String,
        val uygulamaSurumu: String,
        val tarih: String,
        val mikrofon: Seviye? = null,
        /** Hoparlörden çalınan biplerin mikrofona ulaşma gecikmesi (ms) ve duyulan bip sayısı. */
        val hoparlorMikrofonMs: Int? = null,
        val duyulanBip: Int? = null,
        val toplamBip: Int? = null,
        /** Algılanan ses çıkışları (ör. "kablolu kulaklık", "Bluetooth", "hoparlör") ve kulaklık takılı mı. */
        val cikislar: List<String> = emptyList(),
        val kulaklikVar: Boolean? = null,
        /** Dinle'de sesin çalınmasından hoparlöre çıkmasına kadar geçen süre (ms; platformun bildirdiği ya da ölçülen). */
        val dinleGecikmeMs: Double? = null,
        /** Isınma Korali OMR süresi (sn), tepe bellek (MB) ve okunan nota sayısı; yalnız hazırlayan modunda. */
        val omrSn: Double? = null,
        val omrTepeBellekMb: Double? = null,
        val omrNota: Int? = null,
        val ekranHz: Double? = null,
        val akicilik: Akicilik? = null,
        /** Yapılamayan adımlar ve nedenleri (ör. "omr: hazırlayan modu kapalı"). */
        val atlanan: List<String> = emptyList(),
    )

    /** Çıkış aygıtının rapordaki adı. */
    fun cikisAdi(c: CikisAygiti): String = when (c) {
        CikisAygiti.DAHILI -> "telefon hoparlörü"
        CikisAygiti.KABLOLU_KULAKLIK -> "kablolu kulaklık"
        CikisAygiti.USB_KULAKLIK -> "USB kulaklık"
        CikisAygiti.BLUETOOTH_KULAKLIK -> "Bluetooth kulaklık"
        CikisAygiti.ISITME_CIHAZI -> "işitme cihazı"
        CikisAygiti.DIS_HOPARLOR -> "dış hoparlör"
        CikisAygiti.DIGER -> "diğer"
    }

    fun dbfs(rms: Double): Double = if (rms <= 1e-9) -180.0 else 20 * log10(rms)

    private fun blokRms(ses: FloatArray, sr: Int): List<Double> {
        val n = maxOf(1, (sr * BLOK_SN).toInt())
        return (0 until ses.size / n).map { b ->
            var s = 0.0
            for (i in b * n until (b + 1) * n) s += ses[i].toDouble() * ses[i]
            sqrt(s / n)
        }
    }

    private fun dilim(l: List<Double>, p: Double): Double {
        if (l.isEmpty()) return Double.NaN
        val s = l.sorted()
        return s[((s.size - 1) * p).roundToInt().coerceIn(0, s.size - 1)]
    }

    /** [sessiz]: kullanıcı susarken alınan kayıt; [sesli]: bir nota söylerken. */
    fun seviye(sessiz: FloatArray, sesli: FloatArray, sr: Int): Seviye =
        Seviye(yuvarla1(dbfs(dilim(blokRms(sessiz, sr), 0.1))), yuvarla1(dbfs(dilim(blokRms(sesli, sr), 0.9))))

    fun akicilik(araliklarMs: List<Double>): Akicilik? {
        val a = araliklarMs.filter { it.isFinite() && it > 0 }
        if (a.size < 10) return null
        val ortanca = dilim(a, 0.5)
        return Akicilik(a.size, yuvarla1(1000.0 / (a.sum() / a.size)), yuvarla1(ortanca), yuvarla1(dilim(a, 0.95)),
            kotlin.math.round(a.count { it > 1.5 * ortanca }.toDouble() / a.size * 1000) / 1000)
    }

    /** Kare aralıklarının ortancasından ekran yenileme hızı (Hz); platform bildirmiyorsa (web). */
    fun yenilemeHizi(araliklarMs: List<Double>): Double? =
        araliklarMs.filter { it.isFinite() && it > 0 }.takeIf { it.size >= 10 }?.let { yuvarla1(1000.0 / dilim(it, 0.5)) }

    fun json(r: Rapor): String = Json.write(linkedMapOf(
        "bicim" to "nota-uyumu-cihaz-kontrolu", "surum" to SURUM,
        "platform" to r.platform, "cihaz" to r.cihaz, "sistem" to r.sistem, "uygulama" to r.uygulamaSurumu, "tarih" to r.tarih,
        "mikrofon" to r.mikrofon?.let { linkedMapOf("gurultuTabaniDbfs" to sonlu(it.gurultuTabaniDbfs), "sesDbfs" to sonlu(it.sesDbfs), "farkDb" to sonlu(yuvarla1(it.farkDb))) },
        "hoparlorMikrofonMs" to r.hoparlorMikrofonMs, "duyulanBip" to r.duyulanBip, "toplamBip" to r.toplamBip,
        "cikislar" to r.cikislar, "kulaklikVar" to r.kulaklikVar,
        "dinleGecikmeMs" to sonlu(r.dinleGecikmeMs?.let(::yuvarla1)),
        "omr" to if (r.omrSn == null) null else linkedMapOf("sn" to sonlu(yuvarla1(r.omrSn)), "tepeBellekMb" to sonlu(r.omrTepeBellekMb?.let(::yuvarla1)), "nota" to r.omrNota),
        "ekranHz" to sonlu(r.ekranHz),
        "akicilik" to r.akicilik?.let { linkedMapOf("kare" to it.kareSayisi, "ortalamaHz" to it.ortalamaHz, "ortancaMs" to it.ortancaMs, "p95Ms" to it.p95Ms, "takilmaOrani" to it.takilmaOrani) },
        "atlanan" to r.atlanan,
    ))

    /** Okunur Türkçe özet (paylaşılan metin; JSON'un yanında). */
    fun ozet(r: Rapor): String = buildList {
        add("Nota Uyumu cihaz kontrolü (${r.tarih})")
        add("Cihaz: ${r.cihaz}, ${r.sistem}, uygulama ${r.uygulamaSurumu} (${r.platform})")
        r.mikrofon?.let { add("Mikrofon: gürültü tabanı ${sayi(it.gurultuTabaniDbfs)} dBFS, ses ${sayi(it.sesDbfs)} dBFS, fark ${sayi(it.farkDb)} dB") }
        r.hoparlorMikrofonMs?.let { add("Hoparlör-mikrofon gecikmesi: $it ms${if (r.duyulanBip != null && r.toplamBip != null) " (${r.duyulanBip} / ${r.toplamBip} bip duyuldu)" else ""}") }
        if (r.kulaklikVar != null || r.cikislar.isNotEmpty())
            add("Kulaklık: ${if (r.kulaklikVar == true) "takılı" else "takılı değil"}${if (r.cikislar.isNotEmpty()) " (çıkışlar: ${r.cikislar.joinToString(", ")})" else ""}")
        r.dinleGecikmeMs?.let { add("Dinle ses gecikmesi: ${sayi(it)} ms") }
        r.omrSn?.let { add("Isınma Korali nota okuma: ${sayi(it)} sn${r.omrTepeBellekMb?.let { m -> ", tepe bellek ${sayi(m)} MB" } ?: ""}${r.omrNota?.let { n -> ", $n nota" } ?: ""}") }
        r.ekranHz?.let { add("Ekran yenileme: ${sayi(it)} Hz") }
        r.akicilik?.let { add("Kaydırma: ${it.kareSayisi} kare, ortalama ${sayi(it.ortalamaHz)} kare/sn, %95 ${sayi(it.p95Ms)} ms, takılan kare yüzde ${sayi(it.takilmaOrani * 100)}") }
        r.atlanan.forEach { add("Yapılamadı: $it") }
    }.joinToString("\n")

    private fun sonlu(x: Double?): Double? = x?.takeIf { it.isFinite() }

    private fun yuvarla1(x: Double) = if (x.isFinite()) kotlin.math.round(x * 10) / 10 else x

    /** Ondalık virgülle (Türkçe), bir basamak; tam sayıysa basamaksız. */
    private fun sayi(x: Double): String {
        val r = yuvarla1(x)
        val t = r.toLong()
        return if (t.toDouble() == r) "$t" else "$t,${(kotlin.math.abs(r - t) * 10).roundToInt()}".let { if (r < 0 && t == 0L) "-$it" else it }
    }
}
