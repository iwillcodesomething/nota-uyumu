package com.notauyumu.core

import com.notauyumu.core.paket.Json
import org.junit.Test
import java.io.File

/**
 * Görev 3 A.2 / DoD 1: gerçek eserlerde form işaretlerinin okunma doğruluğu. Yerel; GERCEK_SES=1.
 *
 * Doğru form: testdata-ozel/dogru/form/<eser>.json — sayfalardan gözle okunur:
 * {"tekrarBas":[..], "tekrarSon":[..], "dolaplar":[[ölçü, no], ..], "segno":n, "coda":n, "codayaGit":n, "ds":n, "dc":n, "fine":n}.
 * İşaret = (tür, ölçü) çifti; doğruluk = doğru okunan işaret / doğru formdaki işaret; fazladan okunanlar ayrıca sayılır.
 * Sonuç: testdata-ozel/cikti/form-okuma.json.
 */
class FormOkumaTest {
    @Test
    fun formIsaretleriOkunur() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        if (System.getenv("FORM_AYRINTI") == "1") com.notauyumu.core.omr.FormIsaretBulucu.ayrinti = { if (it.startsWith("İŞARET")) println("FORMAYR $it") }
        val eserler = GercekSesTest().eserleriOku(ozel)
        val dogruDir = File(ozel, "dogru/form")
        val sonuc = ArrayList<Map<String, Any?>>()
        var topDogru = 0; var topToplam = 0; var topFazla = 0
        for ((ad, s) in eserler) {
            val okunan = s.form ?: Form()
            println("FORM $ad (${s.measures.size} ölçü): okunan = ${okunan.metin(s.measures.map { it.label })}")
            val df = File(dogruDir, "$ad.json")
            if (!df.exists()) { sonuc += linkedMapOf("eser" to ad, "okunan" to okunan.toMap()); continue }
            @Suppress("UNCHECKED_CAST")
            val dogru = Form.fromMap(Json.parse(df.readText()) as Map<String, Any?>)!!
            val d = isaretler(dogru); val o = isaretler(okunan)
            val dogruOkunan = d.intersect(o).size
            topDogru += dogruOkunan; topToplam += d.size; topFazla += (o - d).size
            println("FORM $ad doğru = ${dogru.metin(s.measures.map { it.label })} | ${dogruOkunan}/${d.size} işaret, fazla ${(o - d).size}; eksik: ${(d - o).sorted()}; fazla: ${(o - d).sorted()}")
            sonuc += linkedMapOf("eser" to ad, "isaret" to d.size, "dogruOkunan" to dogruOkunan, "fazla" to (o - d).size,
                "eksik" to (d - o).sorted(), "fazlalar" to (o - d).sorted(), "okunan" to okunan.toMap())
        }
        println("FORM TOPLU: $topDogru/$topToplam işaret doğru (%${if (topToplam > 0) 100 * topDogru / topToplam else 0}), fazla $topFazla")
        File(ozel, "cikti/form-okuma.json").writeText(Json.write(mapOf("eserler" to sonuc, "dogru" to topDogru, "toplam" to topToplam, "fazla" to topFazla)))
    }

    private fun isaretler(f: Form): Set<String> {
        val out = HashSet<String>()
        f.tekrarBas.forEach { out += "tekrarBas@$it" }
        f.tekrarSon.forEach { out += "tekrarSon@$it" }
        f.dolaplar.forEach { (m, n) -> out += "dolap$n@$m" }
        f.segno?.let { out += "segno@$it" }; f.coda?.let { out += "coda@$it" }; f.codayaGit?.let { out += "codayaGit@$it" }
        f.dsOlcu?.let { out += "ds@$it" }; f.dcOlcu?.let { out += "dc@$it" }; f.fine?.let { out += "fine@$it" }
        return out
    }
}
