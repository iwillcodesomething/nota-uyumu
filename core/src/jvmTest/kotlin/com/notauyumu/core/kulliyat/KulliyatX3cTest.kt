package com.notauyumu.core.kulliyat

import com.notauyumu.core.AltParti
import com.notauyumu.core.AltPartiYolu
import com.notauyumu.core.KayittanAltParti
import com.notauyumu.core.Note
import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.AltPartiOnerisi
import com.notauyumu.core.align.KayittanAltPartiCikarma
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * EK3 X3 (c) ölçümü: notada olmayan bölünme, sentetik külliyat (scripts/x3c_kulliyat.py → testdata-ozel/x3c). Her örnek
 * bir parça × bir parti (Soprano, Alto, Tenor, Bas ayrı tablolanır); porte tek ses, iki alt parti kaydı ayrı sentezlenmiş
 * (farklı şarkıcı, tını, tempo, oda). Uygulamanın yolu: parti ortak yolla ikiye bölünür, kayıt gerçek Basic Pitch
 * modelinden geçer ([BasicPitch.run], etkinlik wav'ın yanında önbellekte), [KayittanAltPartiCikarma.cikar].
 *
 * Ölçütler (EK3 X3 DoD):
 *  - x3c.dogruluk: doğru nota / max(doğru cevap, önerilen); doğru = perde aynı ve başlangıç ±50 ms (eser zamanı), birebir.
 *    Hedef ≥ %95. Yanında x3c.cikarilamayan (önerilen notalardan "çıkarılamadı", portedeki notayla doldurulan; R-3) ve
 *    x3c.eslesmeyen (kayıt eşlenemedi, öneri yok: bütün doğru cevap yanlış sayılır).
 *  - x3c.oneri: alt parti kaydının doğru alt partiye önerilmesi, uygulamanın önerisi ([AltPartiOnerisi.analiz]);
 *    (i) ilk kayıt (grup ortak yolda; alt parti porteyle aynıysa ayırt edilemez), (ii) ikinci kayıt (öbür kaydın çıkarımı
 *    kabul edilmiş, [KayittanAltParti.kabulEt]). Hedef ≥ %95; değerlendirilemedi (öneri yok) doğru sayılmaz, oranı ayrıca.
 *
 * Çalıştırma (ağır ölçüm, yalnız kuyruktan): X3C=1 X3C_KUME=dev|test [X3C_DIZIN=testdata-ozel/x3c] [X3C_SINIR=n].
 * Çıktı: <dizin>/sonuc-<küme>.json ve "X3C ..." satırları.
 */
class KulliyatX3cTest {
    private val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory }

    private class Say {
        var dogru = 0; var payda = 0; var onerilen = 0; var cikarilamayan = 0; var eslesmeyen = 0; var kayit = 0
        var ilkDogru = 0; var ilkYok = 0; var ilkYanlis = 0; var ikiDogru = 0; var ikiYok = 0; var ikiYanlis = 0
        fun pct(a: Int, b: Int) = if (b == 0) "-" else "%.1f%% (%d/%d)".format(100.0 * a / b, a, b)
        fun metin() = "doğruluk ${pct(dogru, payda)}, çıkarılamayan ${pct(cikarilamayan, onerilen)}, eşlenemeyen kayıt ${pct(eslesmeyen, kayit)}; " +
            "öneri ilk kayıt ${pct(ilkDogru, kayit)} (değ. yok ${pct(ilkYok, kayit)}, yanlış $ilkYanlis), ikinci kayıt ${pct(ikiDogru, kayit)} (değ. yok ${pct(ikiYok, kayit)}, yanlış $ikiYanlis)"
        fun harita() = linkedMapOf("dogruluk" to oran(dogru, payda), "dogru" to dogru, "payda" to payda, "cikarilamayan" to oran(cikarilamayan, onerilen),
            "eslesmeyen" to oran(eslesmeyen, kayit), "kayit" to kayit, "oneri_ilk" to oran(ilkDogru, kayit), "oneri_ilk_degyok" to oran(ilkYok, kayit),
            "oneri_ilk_yanlis" to ilkYanlis, "oneri_iki" to oran(ikiDogru, kayit), "oneri_iki_degyok" to oran(ikiYok, kayit), "oneri_iki_yanlis" to ikiYanlis)
        private fun oran(a: Int, b: Int) = if (b == 0) null else Math.round(10000.0 * a / b) / 10000.0
    }

    @Test
    fun x3cTablosu() {
        if (System.getenv("X3C") != "1") return
        val kok = System.getenv("X3C_DIZIN")?.let(::File) ?: File(ozel ?: return, "x3c")
        val kume = System.getenv("X3C_KUME") ?: "dev"
        val sinir = System.getenv("X3C_SINIR")?.toIntOrNull() ?: Int.MAX_VALUE
        val model by lazy { OrtBasicPitchModel(listOf(File("../app/src/main/assets/basic-pitch/nmp.onnx"), File("app/src/main/assets/basic-pitch/nmp.onnx")).first { it.exists() }.readBytes()) }
        val ornekler = (File(kok, kume).listFiles { f -> File(f, "etiket.json").isFile }?.sortedBy { it.name } ?: emptyList()).take(sinir)
        val sayac = LinkedHashMap<String, Say>()
        val toplam = Say()
        val satirlar = ArrayList<Map<String, Any?>>()
        for (d in ornekler) {
            @Suppress("UNCHECKED_CAST") val et = Json.parse(File(d, "etiket.json").readText()) as Map<String, Any?>
            val ad = et["parti"] as String
            val skor = ScoreCodec.decode(File(d, "nota.json").readText())
            val eser = AltParti.bol(skor, ad, AltPartiYolu.ORTAK)
            val hatlar = eser.lines.filter { it.altParti != null && it.partName == ad }.sortedBy { it.altParti!!.no }
            if (hatlar.size != 2) { println("X3C atlandı ${d.name}: $ad bölünemedi"); continue }
            @Suppress("UNCHECKED_CAST") val kayitlar = (et["kayitlar"] as List<Map<String, Any?>>).sortedBy { (it["no"] as Number).toInt() }
            val sure = (et["sure"] as Number).toDouble()
            val act = kayitlar.map { k -> etkinlik({ model }, File(d, k["ses"] as String)) }
            val s = sayac.getOrPut(ad) { Say() }
            for ((i, k) in kayitlar.withIndex()) {
                val no = (k["no"] as Number).toInt()
                @Suppress("UNCHECKED_CAST")
                val dogruCevap = (k["notalar"] as List<List<Number>>).filter { it[3].toDouble() < sure - 0.3 }
                    .map { Note(it[0].toInt(), it[1].toDouble(), it[2].toDouble(), 0, null, 0) }
                if (System.getenv("X3C_AYRINTI") == "1") {
                    KayittanAltPartiCikarma.tani = { println("X3C_TANI $it") }
                    println("X3C_OLAY " + KayittanAltPartiCikarma.BASIC_PITCH.cikar(act[i], BasicPitch::frameToTime, 30, 90).joinToString { "%d@%.2f-%.2f/%.2f".format(it.midi, it.basSn, it.sonSn, it.guc) })
                }
                val r = KayittanAltPartiCikarma.cikar(eser, hatlar[no - 1].id, act[i])
                val o = r?.oneri?.notalar.orEmpty()
                // Kayıt süresi sınırının ötesindeki önerilen notalar (kayıtta yok; ancak porteden doldurulmuş olabilir) sayılmaz
                val sonDogru = dogruCevap.maxOfOrNull { it.endSec } ?: 0.0
                val oSay = o.filter { it.nota.startSec < sonDogru + 0.05 }
                val dg = dogru(dogruCevap, oSay.map { it.nota })
                val cik = oSay.count { it.durum == KayittanAltParti.Durum.CIKARILAMADI }
                val ilk = AltPartiOnerisi.analiz(eser, act[i]).oneri?.no
                val ob = 3 - no
                val kabul = KayittanAltParti.kabulEt(eser, hatlar[no - 1].id, r?.oneri?.yeniNotalar ?: hatlar[no - 1].notes)
                val iki = AltPartiOnerisi.analiz(kabul, act[kayitlar.indexOfFirst { (it["no"] as Number).toInt() == ob }]).oneri?.no
                for (x in listOf(s, toplam)) {
                    x.kayit++; x.dogru += dg; x.payda += maxOf(dogruCevap.size, oSay.size); x.onerilen += oSay.size; x.cikarilamayan += cik
                    if (r == null) x.eslesmeyen++
                    when (ilk) { null -> x.ilkYok++; no -> x.ilkDogru++; else -> x.ilkYanlis++ }
                    when (iki) { null -> x.ikiYok++; ob -> x.ikiDogru++; else -> x.ikiYanlis++ }
                }
                satirlar += linkedMapOf("ornek" to d.name, "parti" to ad, "no" to no, "kayma" to k["kayma"], "dogru" to dg, "dogru_cevap" to dogruCevap.size,
                    "onerilen" to oSay.size, "cikarilamayan" to cik, "ton" to r?.yarimSes, "capa" to r?.capa, "maliyet" to r?.maliyet?.let { "%.3f".format(it) },
                    "oneri_ilk" to ilk, "oneri_iki" to iki, "pasajlar" to et["pasajlar"])
                if (System.getenv("X3C_AYRINTI") == "1") {
                    println("X3C_DOGRU " + dogruCevap.joinToString { "%d@%.2f".format(it.midi, it.startSec) })
                    println("X3C_PORTE " + hatlar[no - 1].notes.joinToString { "%d@%.2f".format(it.midi, it.startSec) })
                    println("X3C_ONERI " + o.joinToString { "%d@%.2f-%.2f%s%.1f".format(it.nota.midi, it.nota.startSec, it.nota.endSec, it.durum.name.take(1), it.guven) })
                }
                println("X3C ${d.name} no=$no doğru=$dg/${dogruCevap.size} önerilen=${oSay.size} çıkarılamayan=$cik ton=${r?.yarimSes} (kayma ${k["kayma"]}) çapa=${r?.capa} ilk=$ilk ikinci=$iki")
            }
        }
        for ((ad, s) in sayac) println("X3C $kume $ad: ${s.metin()}")
        println("X3C $kume TOPLAM: ${toplam.metin()}")
        File(kok, "sonuc-$kume.json").writeText(Json.write(linkedMapOf("kume" to kume, "toplam" to toplam.harita(),
            "partiler" to sayac.mapValues { it.value.harita() }, "ornekler" to satirlar)))
    }

    /** Doğru nota sayısı (birebir, başlangıç sırasıyla; perde aynı, başlangıç ±50 ms). */
    private fun dogru(d: List<Note>, o: List<Note>): Int {
        val kul = BooleanArray(o.size)
        var n = 0
        for (x in d) {
            val j = o.indices.firstOrNull { !kul[it] && o[it].midi == x.midi && abs(o[it].startSec - x.startSec) <= 0.05 } ?: continue
            kul[j] = true; n++
        }
        return n
    }

    private fun etkinlik(model: () -> BasicPitch.Model, wav: File): BasicPitch.Activations {
        val f = File(wav.parentFile, wav.nameWithoutExtension + ".act"); val fo = File(wav.parentFile, wav.nameWithoutExtension + ".onset")
        if (f.exists() && fo.exists() && f.lastModified() >= wav.lastModified()) {
            val a = ActivationStore.decode(f.readBytes()); val o = ActivationStore.decode(fo.readBytes())
            return BasicPitch.Activations(a.nFrames, a.note, o.note)
        }
        val ses = KulliyatVeri.wav(wav)
        // Uygulamadaki gibi: kısık kayıt normalize edilir (Library.transcribe)
        val tepe = ses.maxOf { abs(it) }.coerceAtLeast(1e-4f)
        if (tepe < 0.5f) { val g = 0.7f / tepe; for (i in ses.indices) ses[i] *= g }
        val act = BasicPitch.run(model(), ses)
        f.writeBytes(ActivationStore.encode(act))
        fo.writeBytes(ActivationStore.encode(BasicPitch.Activations(act.nFrames, act.onset, act.onset)))
        return act
    }
}
