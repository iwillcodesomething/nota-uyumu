package com.notauyumu.core.kulliyat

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
 * Görev 7 Ek 1 §2.4 (puanlama): sentetik kayıtlarla haksız ceza, hata yakalama, oktav, kontur (kısa birim) ve
 * değerlendirilemeyen oranı. GercekPuanTest'in mantığıyla aynı: uygulamanın ölçüm zinciri (HedefliOlcer → OktavKarari
 * → Scorer, varsayılan ScoringSettings) "korist söylüyormuş gibi" çalışır. Farkı: doğru cevap üretimden bilinir
 * (gerçek merkez perdesi ve eklenen hata), eser zamanı kaydın tempo haritasıdır (eşlikle söyleme).
 *
 * Senaryolar: temiz (tek parti, oda + gürültü + telefon mikrofonu), hatalı (aynı performans, birimlere hata
 * eklenmiş), arkaplan_temiz / arkaplan_hatali (öbür partiler −20…−3 dB). Sınıf, eklenen kaymaya değil ortaya çıkan
 * sapmaya göre (PUANLAMA.md): |temiz ölçülen sapma + kayma| ≥ 80 c "hata", 35–80 c "sınır"; ±1200 "oktav".
 *
 * Çalıştırma (ölçüm kuyruğu): KULLIYAT=1 KULLIYAT_KUME=dev|test [PERDE_KAYNAGI=swiftf0] [X2_KAPI=mn04].
 * Çıktı: <külliyat>/sonuc/<küme>/puan[-swiftf0][-kapi].json.
 */
class KulliyatPuanTest {
    private val sr = BasicPitch.SAMPLE_RATE

    private class Sayac { var n = 0; var k = 0; fun ekle(b: Boolean) { n++; if (b) k++ }; fun oran() = if (n == 0) Double.NaN else 100.0 * k / n }

    @Test
    fun kulliyatPuanlama() {
        if (!KulliyatVeri.etkin()) return
        val kok = KulliyatVeri.kok() ?: return
        val kume = KulliyatVeri.kume()
        val senaryolar = listOf("" to ("temiz" to "hatali"), "arkaplan_" to ("arkaplan_temiz" to "arkaplan_hatali"))
        val say = LinkedHashMap<String, Sayac>()
        fun s(ad: String) = say.getOrPut(ad) { Sayac() }
        val partiHaksiz = LinkedHashMap<String, Sayac>()
        val satirlar = ArrayList<Map<String, Any?>>()
        val t0 = System.nanoTime()
        // K-043: ağır ölçüm (perde zinciri) parça başına paralel; sayım sıralı ve tek iş parçacığında (sonuç aynı)
        val parcalar = KulliyatVeri.parcalar(kok, kume).filter { File(it, "ses/etiket.json").exists() }
        // CI dilimleri: OLCUM_HAM=yaz|oku (KulliyatVeri.ham); kapalıyken davranış aynı
        val tamamlandi = KulliyatVeri.dilimli(parcalar, { p ->
            val et = KulliyatVeri.json(File(p, "ses/etiket.json"))
            val score = KulliyatVeri.planli(KulliyatVeri.skor(p), et)
            val line = score.lines.first { it.id == et["parti"] }
            val obur = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }
            val olculer = KulliyatVeri.ham("puan", kume, p, { h, o -> KulliyatVeri.haritaKodla(h, o, KulliyatVeri::ornekKodla) }, { KulliyatVeri.haritaCoz(it, KulliyatVeri::ornekCoz) }) {
                senaryolar.flatMap { it.second.toList() }.associateWith { ad -> olc(KulliyatVeri.wav(File(p, "ses/$ad.wav")), line, obur) }
            }
            Hazir(et, score, line, obur, olculer)
        }) { p, hz ->
            val (et, score, line, obur) = hz
            @Suppress("UNCHECKED_CAST") val etiketler = et["notalar"] as List<Map<String, Any?>>
            val sure = (et["sure"] as Number).toDouble()
            val bas = score.measures.first().startSec
            val bit = minOf(score.measures.last().endSec, sure)
            val tini = (et["parti_ad"] as String).substringBefore(' ')
            val satir = linkedMapOf<String, Any?>("parca" to p.name, "parti" to et["parti_ad"], "nota" to etiketler.size)
            for ((onek, ikili) in senaryolar) {
                val (temizAd, hataliAd) = ikili
                val temiz = Scorer.evaluate(line, score.measures, hz.olculer.getValue(temizAd), KulliyatVeri.puanAyari(), bas, bit)
                val hatali = Scorer.evaluate(line, score.measures, hz.olculer.getValue(hataliAd), KulliyatVeri.puanAyari().copy(forgiveOctave = false), bas, bit)
                val rT = temiz.notes.associateBy { it.note }; val rH = hatali.notes.associateBy { it.note }
                var haksizP = 0; var degP = 0; var nP = 0
                for ((i, n) in line.notes.withIndex()) {
                    val e = etiketler.getOrNull(i) ?: break
                    if (n.endSec > sure) break
                    val t = rT[n] ?: continue
                    val kisa = e["kisa"] == true
                    // Temiz kayıt: hatasız notada kırmızı haksız cezadır
                    if (e["hata"] == null) {
                        s("${onek}degerlendirilemeyen").ekle(!t.evaluated); nP++
                        if (onek.isEmpty()) s("parti:$tini:degerlendirilemeyen").ekle(!t.evaluated)
                        if (!t.evaluated) degP++
                        if (t.evaluated) {
                            s("${onek}haksiz_ceza").ekle(t.accuracy < 0.5)
                            if (t.accuracy < 0.5) haksizP++
                            if (onek.isEmpty()) partiHaksiz.getOrPut(tini) { Sayac() }.ekle(t.accuracy < 0.5)
                            if (kisa) s("${onek}kisa_haksiz").ekle(t.accuracy < 0.5)
                        }
                    }
                    val hata = e["hata"] as String? ?: continue
                    val h = rH[n] ?: continue
                    // Hata birime uygulanır, birim bir kez sayılır. Uygulamanın birimi (Scorer.birimler) üreticininkinden
                    // farklıysa birimin merkez perdesi hatayı karıştırır: o birim ölçüme alınmaz, sayısı raporlanır.
                    if (h.grup >= 0) {
                        val uyeler = line.notes.indices.filter { rH[line.notes[it]]?.grup == h.grup }
                        if (uyeler.first() != i) continue
                        if (uyeler.any { etiketler.getOrNull(it)?.get("hata") != hata }) { s("${onek}birim_uyumsuz").ekle(true); continue }
                    }
                    s("${onek}degerlendirilemeyen_hatali").ekle(!h.evaluated)
                    if (onek.isEmpty()) s("parti:$tini:degerlendirilemeyen_hatali").ekle(!h.evaluated)
                    if (!h.evaluated) continue
                    val tur = hata.substringBefore(':')
                    val kayma = (e["hata_cent"] as Number).toDouble()
                    val temizSapma = t.medyanSapma ?: (e["dogal_cent"] as Number).toDouble()
                    val sonuc = abs(temizSapma + kayma)
                    val kirmizi = h.accuracy < 0.5
                    if (System.getenv("KULLIYAT_TANI") == "1" && !kirmizi && tur != "sinir")
                        println("KULLIYAT-TANI ${p.name} $onek$hata t=%.2f süre=%.2f gerçek baş=%s temiz=%+.0f hatalı=%s doğru=%.2f sesli=%.2f grup=${h.grup}/${hatali.notes.count { it.grup == h.grup && h.grup >= 0 }}".format(
                            n.startSec, n.durationSec, e["bas"], temizSapma, h.medyanSapma?.let { "%+.0f".format(it) }, h.accuracy, h.voicedRatio))
                    s("${onek}tur:$tur").ekle(kirmizi)
                    when {
                        tur == "oktav" -> s("${onek}oktav_yakalama").ekle(kirmizi)
                        tur == "kisa_aralik" -> s("${onek}kontur_yakalama").ekle(kirmizi)
                        sonuc >= 80 -> s("${onek}hata_yakalama").ekle(kirmizi)
                        sonuc > 35 -> s("${onek}sinir_gosterim").ekle(h.accuracy < 0.999)
                    }
                    // K-065: parti parti (bas aralığı yöntemi öbür partileri geriletmemeli); hata ≥ 80 c ve oktav birlikte
                    if (onek.isEmpty() && (tur == "oktav" || (tur != "kisa_aralik" && sonuc >= 80))) s("parti:$tini:hata_yakalama").ekle(kirmizi)
                    if (tur != "oktav" && sonuc >= 80 && kisa) s("${onek}kisa_hata_yakalama").ekle(kirmizi)
                }
                satir["${onek}haksiz"] = if (nP - degP > 0) 100.0 * haksizP / (nP - degP) else null
                satir["${onek}degerlendirilemeyen"] = if (nP > 0) 100.0 * degP / nP else null
            }
            println("KULLIYAT-PUAN ${p.name} ${et["parti_ad"]}: haksız %${satir["haksiz"]?.let { "%.1f".format(it) }} değ.yok %${satir["degerlendirilemeyen"]?.let { "%.1f".format(it) }} arka plan haksız %${satir["arkaplan_haksiz"]?.let { "%.1f".format(it) }}")
            satirlar += satir
        }
        if (!tamamlandi) { println("KULLIYAT-PUAN ham yazıldı ($kume, ${parcalar.size} parça)"); return }
        val olcutler = linkedMapOf<String, Any?>()
        fun yaz(ad: String, c: Sayac, birim: String = "%") { olcutler[ad] = linkedMapOf("deger" to c.oran(), "birim" to birim, "n" to c.n) }
        say.forEach { (ad, c) -> yaz(ad, c) }
        partiHaksiz.forEach { (t, c) -> yaz("haksiz_ceza_parti:$t", c) }
        partiHaksiz.values.filter { it.n >= 20 }.maxByOrNull { it.oran() }?.let { yaz("haksiz_ceza_en_kotu_parti", it) }
        println("KULLIYAT-PUAN TOPLU ($kume, ${satirlar.size} parça, %.0f sn): ".format((System.nanoTime() - t0) / 1e9) +
            olcutler.entries.joinToString { (k, v) -> "$k=%.1f".format((v as Map<*, *>)["deger"] as Double) })
        KulliyatVeri.sonucYaz(kok, kume, "puan", linkedMapOf("kume" to kume, "parca" to satirlar.size, "olcutler" to olcutler, "parcalar" to satirlar,
            "sure_sn" to (System.nanoTime() - t0) / 1e9))
    }

    private data class Hazir(val et: Map<String, Any?>, val score: com.notauyumu.core.Score, val line: VoiceLine, val obur: List<Note>, val olculer: Map<String, List<PitchSample>>)

    private val bpModel by lazy {
        OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
    }

    /** Uygulamanın ölçüm zinciri (GercekPuanTest ile aynı): hedefli ölçer + Basic Pitch oktav kararı. */
    private fun olc(x: FloatArray, line: VoiceLine, obur: List<Note>): List<PitchSample> {
        val s = KulliyatVeri.olcer(x, sr, line, obur).olc(x)
        if (System.getenv("OKTAV") == "0") return s
        val zs = ZamanliSes(sr)
        var i = 0
        while (i < x.size) { val b = minOf(x.size, i + 512); zs.ekle(x.copyOfRange(i, b), (b - 1).toDouble() / sr); i = b }
        val kl = OktavKanitlayici(bpModel, zs)
        // K-069: kör oktav ürün varsayılanı; A2_KOR_OKTAV=0 eski davranış
        return OktavKarari(line, obur, kl::kanit, korOktav = A2Olcum.AYAR.korOktav, korEnAzKare = A2Olcum.AYAR.korEnAzKare,
            korSinif = com.notauyumu.core.BasAyar.ortamdan(System::getenv).korSinif).duzelt(s)
    }
}
