package com.notauyumu.core.kontrol

import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.kulliyat.KulliyatVeri
import com.notauyumu.core.paket.Json
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * K-076 yer teşhisi (ölçüm değil; docs/olcumler/v5-refustu-yer7-onkayit.md): refüstü külliyatında hiza parçalarını
 * ([ReferansHizalama]) ve referans → nota eşlemesini ([ReferansNotaEslemesi]) üretecin bildiği gerçekle kıyaslar.
 * Yalnız KONTROL_YER_TESHIS=<çıktı dizini> ile koşar. KONTROL_REFUSTU_DIZIN / _KUME / _BOLME (eğitim) KontrolRefustuTest gibi;
 * KONTROL_YT_ORNEKLER=rd-0001,... (boşsa kümedeki bütün refüstü kayıtları); KONTROL_YT_VARYANT=yok,0.2,0.2s (tutuş cezası;
 * "s" eki: sessiz referans çerçevesinde tutuş cezasız). Satır başına: ölçü başı hatası (motor nota sn − gerçek) en büyük
 * ve > 0,5 sn ölçü sayısı; hiza parçaları ve gerçek parçalar.
 */
class YerTeshisTest {
    @Test
    fun yerTeshisi() {
        val cikti = System.getenv("KONTROL_YER_TESHIS")
        assumeTrue("KONTROL_YER_TESHIS yok", cikti != null)
        val kok = File(System.getenv("KONTROL_REFUSTU_DIZIN") ?: "")
        assumeTrue("külliyat yok", kok.isDirectory)
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "dev"
        val out = File(cikti!!).apply { mkdirs() }
        var dizinler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }!!.sortedBy { it.name }
        System.getenv("KONTROL_REFUSTU_BOLME")?.takeIf { it.isNotBlank() }?.let { bolme ->
            @Suppress("UNCHECKED_CAST")
            val b = Json.parse(File(kok, "$kume/bolme.json").readText()) as Map<String, Any?>
            dizinler = dizinler.filter { b[it.name] == bolme }
        }
        System.getenv("KONTROL_YT_ORNEKLER")?.takeIf { it.isNotBlank() }?.split(",")?.map { it.trim() }?.toSet()?.let { s ->
            dizinler = dizinler.filter { it.name in s }
        }
        val varyantlar = (System.getenv("KONTROL_YT_VARYANT") ?: "yok,0.2").split(",").map { it.trim() }
        val satirlar = ArrayList<String>()
        KulliyatVeri.paralelSirali(dizinler, { dir ->
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val refAd = d["referans_dosyasi"] as String? ?: return@paralelSirali null
            @Suppress("UNCHECKED_CAST")
            val ry = (d["refustu"] as Map<String, Any?>?)?.get("referans_yeri") as Map<String, Any?>? ?: return@paralelSirali null
            val sr = (d["sr"] as Number).toInt()
            val ses = KontrolRefustuTest.sesOku(File(dir, d["kayit_dosyasi"] as String), sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, refAd), sr)
            val e = ScoreCodec.decode(File(kok, "eserler/${d["eser"]}/nota.json").readText())
            val acik = e.formaGoreAc()
            val h = ReferansHizalama.hizala(ses, sr, ref, sr)
            @Suppress("UNCHECKED_CAST")
            val gp = (ry["parcalar"] as List<Map<String, Any?>>)
            val ob = (ry["olcu_basi_referans_sn"] as List<Any?>).map { (it as Number).toDouble() }
            // gerçek parçaların çaldığı referans aralığındaki ölçüler
            val olculer = ob.indices.filter { k -> gp.any { p -> ob[k] >= (p["referans_bas"] as Number).toDouble() - 0.5 && ob[k] <= (p["referans_son"] as Number).toDouble() + 0.5 } }
            val sb = StringBuilder()
            sb.append("${dir.name}\t${d["kosul"]}\t${d["eser"]}\tgercek=${gp.joinToString(";") { "%.2f-%.2f@%.2f".format((it["kayit_bas"] as Number).toDouble(), (it["kayit_son"] as Number).toDouble(), (it["referans_bas"] as Number).toDouble()) }}")
            sb.append("\thiza=${h.parcalar.joinToString(";") { "%.2f-%.2f@%.2f%s".format(it.kayitBas, it.kayitSon, it.refBas, if (it.kromaYedek) "k" else "") }}")
            val j = linkedMapOf<String, Any?>("ornek" to dir.name, "icerir" to h.icerir)
            for (v in varyantlar) {
                val ceza = if (v == "yok") null else v.trimEnd('s', 'd').toDouble()
                val eslem = ReferansNotaEslemesi.kur(ref, sr, e, false, ceza, sessizTutus = v.endsWith("s"), durgunTutus = v.endsWith("d"))
                if (eslem == null || ob.size != acik.measures.size) { sb.append("\t$v:esleme-yok"); continue }
                val hata = olculer.map { k -> eslem.notaSn(ob[k]) - acik.measures[k].startSec }
                val enb = hata.maxOfOrNull { abs(it) } ?: 0.0
                sb.append("\t$v:max=%.2f,>0.5=%d/%d".format(enb, hata.count { abs(it) > 0.5 }, hata.size))
                j[v] = olculer.zip(hata).map { (k, x) -> listOf(k + 1, x) }
                // yol: referans sn → (motor nota sn, gerçek nota sn; ölçü başlarından doğrusal)
                j["$v-yol"] = (0 until (ref.size.toDouble() / sr / 0.25).toInt()).map { q ->
                    val r = q * 0.25
                    val k = ob.indexOfLast { it <= r }
                    val g = if (k < 0 || k + 1 >= ob.size) null else acik.measures[k].startSec + (r - ob[k]) / (ob[k + 1] - ob[k]) * (acik.measures[k + 1].startSec - acik.measures[k].startSec)
                    listOf(r, eslem.notaSn(r), g)
                }
                // kenar notaları: gerçek pay (ölçü başlarından referans zamanı, gerçek parçalar) ve motor payı (hiza parçalarının
                // eşlemeyle yazılı aralığı); ikisinden biri (0, 1) olan notalar
                if (ob.size == acik.measures.size) {
                    fun refZ(w: Double): Double {
                        val k = acik.measures.indexOfLast { it.startSec <= w + 1e-9 }.coerceAtLeast(0)
                        val m = acik.measures[k]
                        val r1 = ob.getOrNull(k + 1) ?: (ob[k] + (m.endSec - m.startSec))
                        return ob[k] + (w - m.startSec) / (m.endSec - m.startSec) * (r1 - ob[k])
                    }
                    fun pay(a: Double, b: Double, x: Double, y: Double) = if (b <= a) (if (a in x..y) 1.0 else 0.0) else max(0.0, min(b, y) - max(a, x)) / (b - a)
                    val gAr = gp.map { (it["referans_bas"] as Number).toDouble() to (it["referans_son"] as Number).toDouble() }
                    val mAr = h.parcalar.filter { !it.kromaYedek }.map { eslem.notaSn(it.refBas) to eslem.notaSn(it.refSon) }
                    val kenar = ArrayList<String>()
                    for (y in SembolikKontrolMotoru.yaziliNotalar(e, d["parti"] as String)) {
                        val gpay = gAr.maxOfOrNull { (x, z) -> pay(refZ(y.basSn), refZ(y.basSn + y.sureSn), x, z) } ?: 0.0
                        val mpay = mAr.maxOfOrNull { (x, z) -> pay(y.basSn, y.basSn + y.sureSn, x, z) } ?: 0.0
                        if ((gpay > 0.01 && gpay < 0.99) || (mpay > 0.01 && mpay < 0.99) || (gpay >= 0.5) != (mpay >= 0.5))
                            kenar += "ö%d g%.2f m%.2f".format(y.olcu, gpay, mpay)
                    }
                    sb.append("\t$v:kenar[${kenar.joinToString(" ")}]")
                }
            }
            File(out, "${dir.name}.json").writeText(Json.write(j))
            sb.toString()
        }) { _, s -> if (s != null) satirlar += s }
        File(out, "ozet.tsv").writeText(satirlar.joinToString("\n") + "\n")
        println("YER_TESHIS\n" + satirlar.joinToString("\n"))
    }
}
