package com.notauyumu.core.kulliyat

import com.notauyumu.core.OlcuGuveni
import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * Görev 7 Ek 1 §2.4 (hizalama ve tempo): sentetik kayıtların uygulamanın hattıyla (Basic Pitch → KayitAnalizi)
 * notaya oturtulması. Doğru cevap üretimden: her notanın gerçek başlangıcı (etiket "bas": tempo haritası + şarkıcının
 * nota başı sapması) ve çalınan ölçü yolu (form açılımı).
 *
 * - Tempo: her doğru nota başına, aynı perdeli en yakın uygulama notası; hata ms; medyan, %95, kaçırma (> 300 ms).
 *   "tek": yalnız parti (temiz.wav); "tutti": öbür partiler arka planda (arkaplan_temiz.wav).
 * - Ölçü yolu: bulunan ölçü etiketleri dizisinin doğru yolla örtüşmesi (LCS / doğru uzunluk).
 * - Güven: LCS ile eşleşen ölçü başı doğru yoldan < 300 ms ise ölçü doğru; yanlış ölçülerin "güvenilir" sayılan payı
 *   ve doğru ölçülerin kapsaması (HizalamaGuveniGercekTest ile aynı adlar).
 *
 * Çalıştırma: KULLIYAT=1 KULLIYAT_KUME=dev|test. Çıktı: <külliyat>/sonuc/<küme>/tempo.json.
 */
class KulliyatTempoTest {
    @Test
    fun kulliyatTempoVeHizalama() {
        if (!KulliyatVeri.etkin()) return
        val kok = KulliyatVeri.kok() ?: return
        val kume = KulliyatVeri.kume()
        val model = OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes())
        val hatalar = mapOf("tek" to ArrayList<Double>(), "tutti" to ArrayList())
        val yollar = ArrayList<Double>()
        var yanlis = 0; var yanlisGuvenilir = 0; var dogru = 0; var dogruGuvenilir = 0
        val satirlar = ArrayList<Map<String, Any?>>()
        val t0 = System.nanoTime()
        for (p in KulliyatVeri.parcalar(kok, kume)) {
            val etF = File(p, "ses/etiket.json")
            if (!etF.exists()) continue
            val et = KulliyatVeri.json(etF)
            val score = KulliyatVeri.skor(p)
            @Suppress("UNCHECKED_CAST") val notalar = et["notalar"] as List<Map<String, Any?>>
            @Suppress("UNCHECKED_CAST") val olculer = et["olculer"] as List<Map<String, Any?>>
            val satir = linkedMapOf<String, Any?>("parca" to p.name, "parti" to et["parti_ad"])
            for ((grup, ad) in listOf("tek" to "temiz", "tutti" to "arkaplan_temiz")) {
                val act = etkinlik(model, File(p, "ses/$ad.wav"))
                val o = KayitAnalizi.analiz(score, act)
                if (o == null) { satir["${grup}_eslesmedi"] = true; notalar.forEach { _ -> hatalar.getValue(grup) += 1000.0 }; continue }
                val hat = o.eser.lines.firstOrNull { it.id == et["parti"] }
                val h = notalar.map { e ->
                    val midi = (e["midi"] as Number).toInt() + o.yarimSes
                    val t = (e["bas"] as Number).toDouble()
                    hat?.notes?.filter { it.midi == midi && abs(it.startSec - t) < 1.0 }?.minOfOrNull { abs(it.startSec - t) * 1000 } ?: 1000.0
                }
                if (System.getenv("KULLIYAT_TANI") == "1") for ((e, v) in notalar.zip(h)) if (v > 300) {
                    val t = (e["bas"] as Number).toDouble()
                    val yakin = hat?.notes?.minByOrNull { abs(it.startSec - t) }
                    println("KULLIYAT-TANI ${p.name} $grup kaçırma t=%.2f plan=%s midi=${e["midi"]} süre=%.2f yakın=%s@%.2f ölçü=${e["olcu"]} hata=${e["hata"]}".format(
                        t, e["plan_bas"], (e["son"] as Number).toDouble() - t, yakin?.midi, yakin?.startSec ?: -1.0))
                }
                hatalar.getValue(grup) += h
                satir["${grup}_medyan_ms"] = KulliyatVeri.yuzde(h, 0.5)
                satir["${grup}_kacirma"] = h.count { it > 300 }.toDouble() / maxOf(1, h.size)
                if (grup != "tek") continue
                // Ölçü yolu ve güven (tek parti kaydında)
                val sure = (et["sure"] as Number).toDouble()
                val bulunan = o.eser.measures.filter { it.startSec < sure - 0.5 }
                val dogruYol = olculer.map { it["etiket"] as String }
                val es = KulliyatVeri.lcs(bulunan.map { it.label }, dogruYol)
                val ortu = es.size.toDouble() / maxOf(1, dogruYol.size)
                yollar += ortu; satir["yol_ortusme"] = ortu
                val eslesen = es.toMap()
                for ((i, m) in bulunan.withIndex()) {
                    val j = eslesen[i]
                    val d = j != null && abs(m.startSec - (olculer[j]["plan_bas"] as Number).toDouble()) < 0.3
                    val g = OlcuGuveni.guvenilir(m)
                    if (d) { dogru++; if (g) dogruGuvenilir++ } else { yanlis++; if (g) yanlisGuvenilir++ }
                }
            }
            println("KULLIYAT-TEMPO ${p.name}: " + satir.entries.drop(2).joinToString { (k, v) -> "$k=${if (v is Double) "%.3f".format(v) else v}" })
            satirlar += satir
        }
        val olcutler = linkedMapOf<String, Any?>()
        for ((grup, h) in hatalar) {
            if (h.isEmpty()) continue
            olcutler["tempo_${grup}_medyan"] = linkedMapOf("deger" to KulliyatVeri.yuzde(h, 0.5), "birim" to "ms", "n" to h.size)
            olcutler["tempo_${grup}_p95"] = linkedMapOf("deger" to KulliyatVeri.yuzde(h, 0.95), "birim" to "ms", "n" to h.size)
            olcutler["tempo_${grup}_kacirma"] = linkedMapOf("deger" to 100.0 * h.count { it > 300 } / h.size, "birim" to "%", "n" to h.size)
        }
        if (yollar.isNotEmpty()) {
            olcutler["yol_ortusme"] = linkedMapOf("deger" to 100 * yollar.average(), "birim" to "%", "n" to yollar.size)
            olcutler["yol_ortusme_en_dusuk"] = linkedMapOf("deger" to 100 * yollar.min(), "birim" to "%", "n" to yollar.size)
            olcutler["hizalama_guveni_yanlis_guvenilir"] = linkedMapOf("deger" to 100.0 * yanlisGuvenilir / maxOf(1, yanlis), "birim" to "%", "n" to yanlis)
            olcutler["hizalama_guveni_kapsama"] = linkedMapOf("deger" to 100.0 * dogruGuvenilir / maxOf(1, dogru), "birim" to "%", "n" to dogru)
        }
        println("KULLIYAT-TEMPO TOPLU ($kume, ${satirlar.size} parça, %.0f sn): ".format((System.nanoTime() - t0) / 1e9) +
            olcutler.entries.joinToString { (k, v) -> "$k=%.1f".format((v as Map<*, *>)["deger"] as Double) })
        KulliyatVeri.sonucYaz(kok, kume, "tempo", linkedMapOf("kume" to kume, "parca" to satirlar.size, "olcutler" to olcutler, "parcalar" to satirlar,
            "sure_sn" to (System.nanoTime() - t0) / 1e9))
    }

    /** Basic Pitch etkinlikleri, kaydın yanında önbellekte (<ad>.act / .onset). */
    private fun etkinlik(model: BasicPitch.Model, wav: File): BasicPitch.Activations {
        val f = File(wav.parentFile, wav.nameWithoutExtension + ".act"); val fo = File(wav.parentFile, wav.nameWithoutExtension + ".onset")
        if (f.exists() && fo.exists() && f.lastModified() >= wav.lastModified()) {
            val a = ActivationStore.decode(f.readBytes()); val o = ActivationStore.decode(fo.readBytes())
            return BasicPitch.Activations(a.nFrames, a.note, o.note)
        }
        val act = BasicPitch.run(model, KulliyatVeri.wav(wav))
        f.writeBytes(ActivationStore.encode(act))
        fo.writeBytes(ActivationStore.encode(BasicPitch.Activations(act.nFrames, act.onset, act.onset)))
        return act
    }
}
