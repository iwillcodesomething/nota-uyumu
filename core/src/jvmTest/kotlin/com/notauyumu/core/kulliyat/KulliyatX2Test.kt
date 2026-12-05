package com.notauyumu.core.kulliyat

import com.notauyumu.core.HedefliYol
import com.notauyumu.core.A2Olcum
import com.notauyumu.core.Note
import com.notauyumu.core.OktavKarari
import com.notauyumu.core.PitchSample
import com.notauyumu.core.Scorer
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.ZamanliSes
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OktavKanitlayici
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * EK3 X2.1 ve X2.5: dış ve alakasız seslerin puana girişi (teşhis + ölçüt). Girdi: `scripts/x2_kulliyat.py`'nin
 * külliyattaki sesli parçalara eklediği senaryolar (<parça>/ses/x2/ altındaki WAV dosyaları ve x2.json). Ölçüm zinciri uygulamanınki ve
 * KulliyatPuanTest'inkiyle aynı (HedefliOlcer → OktavKarari → Scorer, varsayılan ayarlar).
 *
 * Ölçütler (METRIKLER M-X2.*):
 * K-045: hedef yalnız konuşma, TV ve ani bağırma; başka şarkıcı (sus_sarkici, melodi_*, melodi_hatali_5) ve K-040'taki
 * aynı parti kapsam dışıdır, ölçülmez.
 * - M-X2.1 (sus_konusma, sus_tv, sus_bagirma; tür başına ayrı; bağırmada yalnız bağırma aralıkları): korist hiç söylemiyorken, partinin söylenecek notası olan karelerden puana giren (ölçülmüş ve
 *   güvenilir) karelerin oranı. Hedef ≤ %1. Ayrıca bu karelerin karar dalı (yol tablosu), kesintisiz yabancı dizinin
 *   uzunluğu (< 150 ms "kısa", değilse "uzun") ve nota düzeyinde: yabancı sesle puanlanmış nota oranı.
 * - M-X2.2 (konusma_5, tv_5): temiz korist + yabancı ses; hatasız notada haksız ceza (değerlendirilen notalarda kırmızı)
 *   ve değerlendirilemeyen oranı (bilgi; temizdeki haksız cezayla karşılaştırılır).
 * - M-X2.9 (konusma_5, tv_5, bagirma; K-045 korist koruma): korist söylerken arkada yabancı ses varken, temiz kayıtta
 *   ölçülmüş ve güvenilir olan hatasız nota karelerinden yabancılı kayıtta da ölçülmüş kalanlar (korist kalan ≥ %90) ve
 *   hatasız notalardan değerlendirilemeyenler (≤ %10), tür başına ayrı.
 * - M-X2.3 (bagirma): temizde kırmızı olmayan ama bağırma aralığına değen notalardan bağırmalı kayıtta kırmızı olanlar.
 *   Hedef ≤ %1.
 * - M-X2.4 (*_hatali*): eklenen gerçek hatalardan (|sapma| ≥ 80 c ve oktav) kırmızı yakalananlar. Hedef ≥ %98.
 *
 * Her senaryoda temiz kayıttaki sonuç da ölçülür (aynı parça), fark ve değerlendirilemeyen oranı yan yana yazılır
 * (KURALLAR: değerlendirilemeyeni yükselterek gelen iyileşme sayılmaz).
 *
 * Çalıştırma (ölçüm kuyruğu): KULLIYAT=1 KULLIYAT_KUME=dev|test [X2_EN_COK=N] [PERDE_KAYNAGI=swiftf0] [X2_KAPI=mn04].
 * Çıktı: <külliyat>/sonuc/<küme>/x2[-swiftf0][-kapi].json.
 */
class KulliyatX2Test {
    private val sr = BasicPitch.SAMPLE_RATE

    private class Sayac { var n = 0; var k = 0; fun ekle(b: Boolean) { n++; if (b) k++ }; fun oran() = if (n == 0) Double.NaN else 100.0 * k / n }

    @Test
    fun x2Olcum() {
        if (!KulliyatVeri.etkin()) return
        val kok = KulliyatVeri.kok() ?: return
        val kume = KulliyatVeri.kume()
        val enCok = System.getenv("X2_EN_COK")?.toIntOrNull() ?: Int.MAX_VALUE
        val say = LinkedHashMap<String, Sayac>()
        fun s(ad: String) = say.getOrPut(ad) { Sayac() }
        val yollar = LinkedHashMap<String, LinkedHashMap<String, Int>>()
        fun yol(senaryo: String, anahtar: String) { yollar.getOrPut(senaryo) { LinkedHashMap() }.merge(anahtar, 1, Int::plus) }
        val satirlar = ArrayList<Map<String, Any?>>()
        val t0 = System.nanoTime()
        var parcaSay = 0
        // K-043: ağır ölçüm (perde zinciri, kare yolu iziyle) parça başına paralel; sayım sıralı ve tek iş parçacığında
        val parcalar = KulliyatVeri.parcalar(kok, kume).filter { File(it, "ses/x2/x2.json").exists() }.take(enCok)
        // CI dilimleri: OLCUM_HAM=yaz|oku (KulliyatVeri.ham); kapalıyken davranış aynı
        val tamamlandi = KulliyatVeri.dilimli(parcalar, { p ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val x2 = KulliyatVeri.json(File(p, "ses/x2/x2.json"))
            val score = KulliyatVeri.planli(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            // Senaryo adları (wav varlığı dahil) ağır bloğun içinde: OLCUM_HAM=oku'da wav gerekmez, adlar ham dosyadan gelir
            val olculer = KulliyatVeri.ham("x2", kume, p, { h, o -> KulliyatVeri.haritaKodla(h, o, ::kareKodla) }, { KulliyatVeri.haritaCoz(it, ::kareCoz) }) {
                @Suppress("UNCHECKED_CAST") val adlar = listOf("temiz") + (x2["senaryolar"] as Map<String, Map<String, Any?>>)
                    .filter { (ad, sen) -> sen["yabanci"] !in KAPSAM_DISI && File(p, "ses/x2/$ad.wav").exists() }.keys.map { "x2/$it" }
                adlar.associateWith { ad ->
                    val yollar = ArrayList<Pair<PitchSample, HedefliYol>>()
                    olc(KulliyatVeri.wav(File(p, "ses/$ad.wav")), line, obur) { k, y -> yollar += k to y }
                    yollar
                }
            }
            Hazir(et, x2, score, line, obur, olculer)
        }) { p, hz ->
            parcaSay++
            val (et, x2, score, line, obur) = hz
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sure = (et["sure"] as Number).toDouble()
            val bas = score.measures.first().startSec
            val bit = minOf(score.measures.last().endSec, sure)
            val notalar = line.notes.withIndex().filter { (i, n) -> i < etiketler.size && n.endSec <= sure }
            fun puanla(ad: String, iz: ((PitchSample, HedefliYol) -> Unit)? = null): com.notauyumu.core.PerformanceReport {
                val k = hz.olculer.getValue(ad)
                if (iz != null) k.forEach { (o, y) -> iz(o, y) }
                return Scorer.evaluate(line, score.measures, k.map { it.first }, KulliyatVeri.puanAyari(), bas, bit)
            }
            val temiz = puanla("temiz").notes.associateBy { it.note }
            // M-X2.9: korist koruma. Kare zaman ızgarası temiz ve yabancılı kayıtta aynı (aynı uzunluk, aynı ölçer).
            fun korumaOlc(ad: String, tur: String) {
                val kT = hz.olculer.getValue("temiz"); val kY = hz.olculer.getValue("x2/$ad")
                val r = puanla("x2/$ad").notes.associateBy { it.note }
                for ((i, n) in notalar) {
                    if (etiketler[i]["hata"] != null) continue
                    val b = r[n] ?: continue
                    s("x2.9_degerlendirilemeyen_nota:$tur").ekle(!b.evaluated)
                    s("x2.9_degerlendirilemeyen_nota_temiz:$tur").ekle(temiz[n]?.evaluated != true)
                }
                for (j in 0 until minOf(kT.size, kY.size)) {
                    val t = kT[j].first
                    if (t.midi == null || !t.guvenilir || t.timeSec !in bas..bit) continue
                    val i = notalar.indexOfFirst { (_, n) -> t.timeSec >= n.startSec && t.timeSec < n.endSec }
                    if (i < 0 || etiketler[notalar[i].index]["hata"] != null) continue
                    s("x2.9_korist_kalan:$tur").ekle(kY[j].first.midi != null)
                    s("x2.9_korist_kapida_atilan:$tur").ekle(kY[j].second == HedefliYol.KAPI)
                }
            }
            val satir = linkedMapOf<String, Any?>("parca" to p.name, "parti" to et["parti_ad"])
            @Suppress("UNCHECKED_CAST") val senaryolar = x2["senaryolar"] as Map<String, Map<String, Any?>>
            for ((ad, sen) in senaryolar) {
                // wav yoksa ya da kapsam dışıysa ölçülmedi (olculer'de yok); OLCUM_HAM=oku'da wav'a bakılmaz, sonuç aynı
                if ("x2/$ad" !in hz.olculer) continue
                @Suppress("UNCHECKED_CAST") val araliklar = (sen["araliklar"] as List<List<Number>>).map { it[0].toDouble() to it[1].toDouble() }
                val tur = sen["yabanci"] as String
                // K-040: "yanımda aynı partiyi söyleyen" kapsam dışı (korist o durumda kayıt almaz); eski külliyatta durabilir
                // K-045: arkada başka şarkıcı kapsam dışı (korist sessiz ortamda söyler)
                if (tur in KAPSAM_DISI) continue
                if (sen["korist"] == "temiz") korumaOlc(ad, tur)
                when {
                    ad.startsWith("sus_") -> {
                        // M-X2.1: kare düzeyi; yalnız partinin söylenecek notası olan anlar (teşhis için yol ve dizi uzunluğu)
                        val kareler = ArrayList<Pair<PitchSample, HedefliYol>>()
                        val r = puanla("x2/$ad") { k, y -> kareler += k to y }
                        // Kare puana girer: değerlendirilen bir notanın içinde, perdesi ölçülmüş ve güvenilir. "ham": not
                        // değerlendirilmese de ölçülmüş ve güvenilir (zincirin karar katmanına ulaşan yabancı kare).
                        val degerlendirilen = r.notes.filter { it.evaluated }.map { it.note }
                        val notaAni = kareler.filter { (k, _) -> k.timeSec in bas..bit && notalar.any { (_, n) -> k.timeSec >= n.startSec && k.timeSec < n.endSec } &&
                            // bağırma kısa ve seyrek (1–3 × 0,3–0,7 sn): yalnız bağırma anları; öbür türler bütün kayıt boyunca
                            (tur != "bagirma" || araliklar.any { (a, b) -> k.timeSec >= a && k.timeSec < b }) }
                        var dizi = 0
                        val diziler = ArrayList<Int>()
                        for ((k, y) in notaAni) {
                            val ham = k.midi != null && k.guvenilir
                            val puanlanan = ham && degerlendirilen.any { k.timeSec >= it.startSec && k.timeSec < it.endSec }
                            s("x2.1_puanlanan_kare").ekle(puanlanan)
                            s("x2.1_puanlanan_kare:$tur").ekle(puanlanan)
                            s("x2.1_ham_kare:$tur").ekle(ham)
                            s("x2.1_degerlendirilemeyen_kare").ekle(k.midi != null && !k.guvenilir)
                            if (puanlanan) { yol(ad, y.name); dizi++ } else if (dizi > 0) { diziler += dizi; dizi = 0 }
                        }
                        if (dizi > 0) diziler += dizi
                        // Kare aralığı ≈ 5,8 ms (PitchTracker); 150 ms ≈ 26 kare
                        for (d in diziler) yol(ad, if (d < 26) "dizi:kisa(<150ms)" else "dizi:uzun")
                        val puanlananNota = r.notes.count { it.evaluated && it.voicedRatio > 0.0 }
                        notalar.forEach { (_, n) -> r.notes.firstOrNull { it.note == n }?.let { s("x2.1_yabanciyla_puanlanan_nota:$tur").ekle(it.evaluated && it.voicedRatio > 0.0) } }
                        satir["$ad:kare"] = 100.0 * notaAni.count { (k, _) -> k.midi != null && k.guvenilir && degerlendirilen.any { k.timeSec >= it.startSec && k.timeSec < it.endSec } } / maxOf(1, notaAni.size)
                        satir["$ad:nota"] = puanlananNota
                    }
                    ad == "bagirma" -> {
                        val r = puanla("x2/$ad").notes.associateBy { it.note }
                        for ((i, n) in notalar) {
                            if (etiketler[i]["hata"] != null) continue
                            if (araliklar.none { (a, b) -> n.startSec < b && n.endSec > a }) continue
                            val t = temiz[n] ?: continue
                            if (!t.evaluated || t.accuracy < 0.5) continue
                            val b = r[n] ?: continue
                            s("x2.3_bagirmadan_kirmizi").ekle(b.evaluated && b.accuracy < 0.5)
                            // Tanı (sayım değil): kırmızı notanın ayrıntısı yollar'a; neden kırmızı olduğunu görmek için
                            if (b.evaluated && b.accuracy < 0.5) yol("x2.3_kirmizi_ayrinti", "${p.name} n$i t=${"%.2f".format(n.startSec)}-${"%.2f".format(n.endSec)} " +
                                "dogru=${"%.2f".format(b.accuracy)} sesli=${"%.2f".format(b.voicedRatio)} sapma=${b.meanCents?.let { "%.0f".format(it) }} " +
                                "temiz_sapma=${t.meanCents?.let { "%.0f".format(it) }} bagirma_ici=${"%.2f".format(araliklar.sumOf { (a, c) -> maxOf(0.0, minOf(c, n.endSec) - maxOf(a, n.startSec)) } / (n.endSec - n.startSec))}")
                            s("x2.3_bagirmada_degerlendirilemeyen").ekle(!b.evaluated)
                        }
                    }
                    sen["korist"] == "temiz" -> {
                        val r = puanla("x2/$ad").notes.associateBy { it.note }
                        var hp = 0; var np = 0
                        for ((i, n) in notalar) {
                            if (etiketler[i]["hata"] != null) continue
                            val b = r[n] ?: continue
                            s("x2.2_degerlendirilemeyen:$ad").ekle(!b.evaluated)
                            s("x2.2_degerlendirilemeyen_temiz:$ad").ekle(temiz[n]?.evaluated != true)
                            if (!b.evaluated) continue
                            s("x2.2_haksiz:$ad").ekle(b.accuracy < 0.5); np++; if (b.accuracy < 0.5) hp++
                            temiz[n]?.takeIf { it.evaluated }?.let { s("x2.2_haksiz_temiz:$ad").ekle(it.accuracy < 0.5) }
                        }
                        satir["$ad:haksiz"] = if (np > 0) 100.0 * hp / np else null
                    }
                    else -> {
                        // M-X2.4: hatalı korist + yabancı ses; KulliyatPuanTest'teki sınıflandırma (sapma ≥ 80 c ya da oktav)
                        val r = puanla("x2/$ad")
                        val rH = r.notes.associateBy { it.note }
                        for ((i, n) in notalar) {
                            val e = etiketler[i]
                            val hata = e["hata"] as String? ?: continue
                            val h = rH[n] ?: continue
                            if (h.grup >= 0) {
                                val uyeler = line.notes.indices.filter { rH[line.notes[it]]?.grup == h.grup }
                                if (uyeler.first() != i) continue
                                if (uyeler.any { etiketler.getOrNull(it)?.get("hata") != hata }) continue
                            }
                            s("x2.4_degerlendirilemeyen_hatali:$ad").ekle(!h.evaluated)
                            if (!h.evaluated) continue
                            val htur = hata.substringBefore(':')
                            val kayma = (e["hata_cent"] as Number).toDouble()
                            val temizSapma = temiz[n]?.medyanSapma ?: (e["dogal_cent"] as Number).toDouble()
                            val kirmizi = h.accuracy < 0.5
                            if (htur == "oktav" || htur == "kisa_aralik" || abs(temizSapma + kayma) >= 80) {
                                s("x2.4_yakalama:$ad").ekle(kirmizi)
                                s("x2.4_yakalama_hepsi").ekle(kirmizi)
                            }
                        }
                    }
                }
            }
            println("X2 ${p.name} ${et["parti_ad"]}: " + satir.entries.drop(2).joinToString { (k, v) -> "$k=${(v as? Double)?.let { "%.1f".format(it) } ?: v}" })
            satirlar += satir
        }
        if (!tamamlandi) { println("X2 ham yazıldı ($kume, ${parcalar.size} parça)"); return }
        val olcutler = linkedMapOf<String, Any?>()
        say.forEach { (ad, c) -> olcutler[ad] = linkedMapOf("deger" to c.oran(), "birim" to "%", "n" to c.n) }
        println("X2 TOPLU ($kume, $parcaSay parça, %.0f sn): ".format((System.nanoTime() - t0) / 1e9) +
            olcutler.entries.joinToString { (k, v) -> "$k=%.2f (n=%d)".format((v as Map<*, *>)["deger"] as Double, v["n"] as Int) })
        yollar.forEach { (sen, m) -> println("X2 YOL $sen: " + m.entries.sortedByDescending { it.value }.joinToString { "${it.key}=${it.value}" }) }
        KulliyatVeri.sonucYaz(kok, kume, "x2", linkedMapOf("kume" to kume, "parca" to parcaSay, "olcutler" to olcutler, "yollar" to yollar,
            "parcalar" to satirlar, "sure_sn" to (System.nanoTime() - t0) / 1e9))
    }

    private companion object {
        /** K-040 (aynı parti) ve K-045 (başka şarkıcı): kapsam dışı yabancı ses türleri. */
        val KAPSAM_DISI = setOf("ayni", "sarkici")
    }

    private fun kareKodla(k: Pair<PitchSample, HedefliYol>, o: java.io.DataOutputStream) { KulliyatVeri.ornekKodla(k.first, o); o.writeUTF(k.second.name) }
    private fun kareCoz(i: java.io.DataInputStream): Pair<PitchSample, HedefliYol> = KulliyatVeri.ornekCoz(i) to HedefliYol.valueOf(i.readUTF())

    private data class Hazir(val et: Map<String, Any?>, val x2: Map<String, Any?>, val score: com.notauyumu.core.Score, val line: VoiceLine,
                             val obur: List<Note>, val olculer: Map<String, List<Pair<PitchSample, HedefliYol>>>)

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    /** Uygulamanın ölçüm zinciri (KulliyatPuanTest ile aynı) + isteğe bağlı kare yolu izi. */
    private fun olc(x: FloatArray, line: VoiceLine, obur: List<Note>, iz: ((PitchSample, HedefliYol) -> Unit)?): List<PitchSample> {
        val yollar = ArrayList<HedefliYol>()
        val s = KulliyatVeri.olcer(x, sr, line, obur).olc(x) { _, y -> yollar += y }
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        val kl = OktavKanitlayici(bpModel, zs)
        // K-069: kör oktav ürün varsayılanı; A2_KOR_OKTAV=0 eski davranış
        val d = OktavKarari(line, obur, kl::kanit, korOktav = A2Olcum.AYAR.korOktav, korEnAzKare = A2Olcum.AYAR.korEnAzKare,
            korSinif = com.notauyumu.core.BasAyar.ortamdan(System::getenv).korSinif).duzelt(s)
        if (iz != null) d.forEachIndexed { j, k -> iz(k, yollar[j]) }
        return d
    }
}
