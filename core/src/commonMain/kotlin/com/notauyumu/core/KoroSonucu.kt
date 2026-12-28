package com.notauyumu.core

import com.notauyumu.core.paket.Json
import kotlin.math.roundToInt

/**
 * V4 "Şef özeti" (20.12.2026): koristin bir denemesinin küçük, makine okunur özeti. Korist sonucu paylaşırken şefe bu
 * dosyayı da gönderir (WhatsApp belge); şefin telefonundaki uygulama dosyaları toplar ve parti × ölçü tablosu çıkarır.
 * Dosyada ses ve kişi adı yoktur: eser, parti, tarih, tempo ve ölçü ölçü yüzde. Uygulama dosyayı hiçbir yere kendisi
 * göndermez (R-1); her şey kullanıcının paylaşımıyla, sunucusuz.
 *
 * Biçim (`nota-uyumu-sonuc`, sürüm 1): `{"bicim":"nota-uyumu-sonuc","surum":1,"eser":{"id","baslik"},"parti":{"id","ad"},
 * "tarih":"2026-12-20T21:05:09","tempoYuzde":100,"genel":0.82,"olculer":[[sira,"etiket",oran],...],"girisUyarisi":0}`.
 * Okuyucu bilinmeyen anahtarı yok sayar; sınırları aşan ya da biçimi tutmayan dosyayı reddeder.
 */
data class KoroSonucu(
    val eserId: String,
    val eserBaslik: String,
    val partiId: String,
    val partiAdi: String,
    /** Yerel saat, ISO 8601. */
    val tarih: String,
    val tempoYuzde: Int,
    /** 0..1 */
    val genel: Double,
    val olculer: List<Olcu>,
    /** V3: bu denemede uyarı alan giriş sayısı (bilgi). */
    val girisUyarisi: Int = 0,
) {
    /** [sira]: 1 tabanlı ölçü sırası; [oran]: 0..1. */
    data class Olcu(val sira: Int, val etiket: String, val oran: Double)

    fun json(): String = Json.write(linkedMapOf(
        "bicim" to BICIM, "surum" to SURUM,
        "eser" to linkedMapOf("id" to eserId, "baslik" to eserBaslik),
        "parti" to linkedMapOf("id" to partiId, "ad" to partiAdi),
        "tarih" to tarih, "tempoYuzde" to tempoYuzde, "genel" to yuvarla(genel),
        "olculer" to olculer.map { listOf(it.sira, it.etiket, yuvarla(it.oran)) },
        "girisUyarisi" to girisUyarisi,
    ))

    companion object {
        const val BICIM = "nota-uyumu-sonuc"
        const val SURUM = 1
        /** Dosya uzantısı: WhatsApp belge olarak gönderir; uygulama içerikten tanır, uzantıya güvenmez. */
        const val UZANTI = "nusonuc"
        const val EN_BUYUK_BAYT = 256 * 1024
        private const val EN_COK_OLCU = 4000
        private const val EN_UZUN_METIN = 200

        private fun yuvarla(x: Double) = (x * 1000).roundToInt() / 1000.0

        /** Raporun özeti; [olcuEtiketleri] ölçü sırası → etiket (rapordaki etiket boşsa). */
        fun rapordan(
            r: PerformanceReport, eserId: String, eserBaslik: String, partiId: String, tarih: String, tempoYuzde: Int,
            girisUyarisi: Int = 0,
        ): KoroSonucu = KoroSonucu(
            eserId, eserBaslik.take(EN_UZUN_METIN), partiId, r.lineName.take(EN_UZUN_METIN), tarih, tempoYuzde, r.overall.coerceIn(0.0, 1.0),
            r.measures.map { Olcu(it.measureIndex, it.label.take(20), it.accuracy.coerceIn(0.0, 1.0)) }, girisUyarisi,
        )

        /** İlk baytlar bir sonuç dosyasına mı ait (BOM ve boşluk atlanır)? Yalnız yönlendirme içindir; [oku] yine denetler. */
        fun sonucDosyasiMi(bas: ByteArray): Boolean {
            val s = bas.decodeToString().trimStart('\uFEFF', ' ', '\n', '\r', '\t')
            if (!s.startsWith("{")) return false
            val i = s.indexOf("\"bicim\"")
            return i in 0..40 && s.substring(i).replace(" ", "").startsWith("\"bicim\":\"$BICIM\"")
        }

        @Suppress("UNCHECKED_CAST")
        fun oku(metin: String): KoroSonucu {
            require(metin.length <= EN_BUYUK_BAYT) { "Sonuç dosyası çok büyük" }
            val m = Json.parse(metin.trimStart('\uFEFF')) as? Map<String, Any?> ?: throw IllegalArgumentException("Sonuç dosyası nesne değil")
            require(m["bicim"] == BICIM) { "Sonuç dosyası değil" }
            val surum = (m["surum"] as? Double)?.toInt() ?: 0
            require(surum in 1..SURUM) { "Desteklenmeyen sonuç dosyası sürümü: $surum" }
            fun nesne(k: String) = m[k] as? Map<String, Any?> ?: throw IllegalArgumentException("$k yok")
            fun metin(v: Any?, ad: String): String {
                val s = v as? String ?: throw IllegalArgumentException("$ad yok")
                require(s.length <= EN_UZUN_METIN) { "$ad çok uzun" }
                return s
            }
            fun oran(v: Any?): Double {
                val d = v as? Double ?: throw IllegalArgumentException("oran sayı değil")
                require(!d.isNaN() && d in 0.0..1.0) { "oran 0–1 dışında" }
                return d
            }
            val e = nesne("eser"); val p = nesne("parti")
            val ham = m["olculer"] as? List<Any?> ?: throw IllegalArgumentException("olculer yok")
            require(ham.size <= EN_COK_OLCU) { "çok fazla ölçü" }
            val olculer = ham.map { x ->
                val l = x as? List<Any?> ?: throw IllegalArgumentException("ölçü dizi değil")
                require(l.size >= 3) { "ölçü eksik" }
                val sira = (l[0] as? Double)?.toInt() ?: throw IllegalArgumentException("ölçü sırası yok")
                require(sira in 1..EN_COK_OLCU) { "ölçü sırası geçersiz" }
                Olcu(sira, metin(l[1], "ölçü etiketi").take(20), oran(l[2]))
            }
            val tempo = (m["tempoYuzde"] as? Double)?.toInt() ?: 100
            return KoroSonucu(
                eserId = metin(e["id"], "eser id"), eserBaslik = metin(e["baslik"], "eser başlığı"),
                partiId = metin(p["id"], "parti id"), partiAdi = metin(p["ad"], "parti adı"),
                tarih = metin(m["tarih"], "tarih"), tempoYuzde = tempo.coerceIn(10, 400), genel = oran(m["genel"]),
                olculer = olculer, girisUyarisi = ((m["girisUyarisi"] as? Double)?.toInt() ?: 0).coerceIn(0, 10000),
            )
        }
    }
}

/**
 * V4: şefin topladığı [KoroSonucu] dosyalarının özeti. Aynı eserin sonuçları parti parti birleşir; başka eserlerin
 * dosyaları ayrı eser olarak sayılır. Aynı dosya iki kez gelirse bir sayılır.
 */
object SefOzeti {
    data class Parti(
        val ad: String,
        /** Bu partiden gelen (yinelenmeyen) sonuç sayısı. */
        val sonuc: Int,
        /** Genel puanların ortalaması (0..1). */
        val ortalama: Double,
        /** Ölçü sırası → (etiket, ortalama oran, kaç sonuçta var); sıra artan. */
        val olculer: List<Triple<Int, String, Double>>,
        /** Ortalaması [ZOR_ESIK]'in altındaki en zayıf en çok 3 ölçünün etiketi, zayıftan iyiye. */
        val zorOlculer: List<String>,
        /** Giriş uyarısı alan sonuç sayısı (V3). */
        val girisUyarili: Int,
    )

    data class Eser(val id: String, val baslik: String, val sonuc: Int, val partiler: List<Parti>, val enSonTarih: String)

    const val ZOR_ESIK = 0.7

    fun birlestir(dosyalar: List<KoroSonucu>): List<Eser> {
        val tekil = dosyalar.distinct()
        return tekil.groupBy { it.eserId }.map { (id, d) ->
            val partiler = d.groupBy { it.partiAdi }.map { (ad, s) ->
                val olcu = s.flatMap { it.olculer }.groupBy { it.sira }.entries.sortedBy { it.key }.map { (sira, l) ->
                    Triple(sira, l.first().etiket, l.sumOf { it.oran } / l.size)
                }
                val zor = olcu.filter { it.third < ZOR_ESIK }.sortedBy { it.third }.take(3).map { it.second }
                Parti(ad, s.size, s.sumOf { it.genel } / s.size, olcu, zor, s.count { it.girisUyarisi > 0 })
            }.sortedWith(compareBy({ PARTI_SIRASI.indexOfFirst { p -> it.ad.startsWith(p) }.let { i -> if (i < 0) 99 else i } }, { it.ad }))
            Eser(id, d.maxBy { it.tarih }.eserBaslik, d.size, partiler, d.maxOf { it.tarih })
        }.sortedByDescending { it.enSonTarih }
    }

    private val PARTI_SIRASI = listOf("Soprano", "Alto", "Tenor", "Bas")

    /** Paylaşılabilir düz metin (şefin koro grubuna ya da kendine göndereceği özet). */
    fun metin(e: Eser, satirlar: SefMetinleri): String = buildString {
        appendLine(satirlar.baslik(e.baslik, e.sonuc))
        for (p in e.partiler) {
            append(satirlar.parti(p.ad, p.sonuc, (p.ortalama * 100).roundToInt()))
            if (p.zorOlculer.isNotEmpty()) append(' ').append(satirlar.zor(p.zorOlculer.joinToString(", ")))
            if (p.girisUyarili > 0) append(' ').append(satirlar.giris(p.girisUyarili))
            appendLine()
        }
    }.trimEnd()

    /** Metin parçaları (uygulama kendi metin kaynaklarından verir; çekirdekte dil yok). */
    interface SefMetinleri {
        fun baslik(eser: String, sonuc: Int): String
        fun parti(ad: String, sonuc: Int, yuzde: Int): String
        fun zor(olculer: String): String
        fun giris(sonuc: Int): String
    }
}
