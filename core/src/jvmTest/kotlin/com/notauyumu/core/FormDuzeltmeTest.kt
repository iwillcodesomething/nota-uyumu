package com.notauyumu.core

import com.notauyumu.core.FormDuzenleyici.Isaret
import com.notauyumu.core.paket.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Görev 3 A.3: nota okumanın kaçırdığı ya da fazladan okuduğu form işaretleri form düzenleyiciyle düzeltilebilir.
 * Her gerçek eserde okunan form ile doğru form (testdata-ozel/dogru/form) arasındaki fark, düzenleyicinin tek tek
 * işlemleriyle (kullanıcının dokunuşları) kapatılır; sonuç doğru formla ve onun çalınma sırasıyla aynı olmalı ve
 * denetimden geçmeli. Yerel; GERCEK_SES=1.
 */
class FormDuzeltmeTest {
    @Test
    fun okunamayanIsaretDuzenleyicileDuzelir() {
        if (System.getenv("GERCEK_SES") != "1") return
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).firstOrNull { it.isDirectory } ?: return
        val eserler = GercekSesTest().eserleriOku(ozel)
        val dogruDir = File(ozel, "dogru/form")
        // Nota okumanın son ölçülen çıktısı (FormOkumaTest yazar): eser → okunan form ve eksik işaretler
        val okuma = File(ozel, "cikti/form-okuma.json").takeIf { it.exists() }
            ?.let { (Json.parse(it.readText()) as Map<*, *>)["eserler"] as List<*> }.orEmpty().map { it as Map<*, *> }
            .associateBy { it["eser"] as String }
        var toplamEksik = 0
        for ((ad, s) in eserler) {
            val df = File(dogruDir, "$ad.json").takeIf { it.exists() } ?: continue
            @Suppress("UNCHECKED_CAST")
            val dogru = Form.fromMap(Json.parse(df.readText()) as Map<String, Any?>)!!
            @Suppress("UNCHECKED_CAST")
            val okunan = okuma[ad]?.let { Form.fromMap(it["okunan"] as Map<String, Any?>) } ?: s.form ?: Form()
            val eksik = (okuma[ad]?.get("eksik") as? List<*>).orEmpty().map { it as String }
            toplamEksik += eksik.size
            val (duzeltilmis, islem) = duzelt(okunan, dogru)
            val n = s.measures.size
            val et = s.measures.map { it.label }
            println("FORMDUZ $ad: okunan = ${okunan.metin(et)} | ${islem.size} işlem ${islem.joinToString()} | sonuç = ${duzeltilmis.metin(et)}")
            assertEquals(ad, dogru.copy(kaynak = Form.KAYNAK_KULLANICI), duzeltilmis.copy(kaynak = Form.KAYNAK_KULLANICI))
            assertEquals(ad, dogru.ac(n), FormDuzenleyici.calmaSirasi(duzeltilmis, n))
            assertEquals(ad, emptyList<FormDuzenleyici.Sorun>(), FormDuzenleyici.denetle(duzeltilmis, n))
            if (islem.isNotEmpty()) assertEquals(ad, Form.KAYNAK_KULLANICI, duzeltilmis.kaynak)
            // Okunamayan her işaret tek dokunuşla (bir işlem) eklenir; başka işlem gerekmez
            if ((okuma[ad]?.get("fazla") as? Number)?.toInt() == 0) assertEquals(ad, eksik.size, islem.size)
        }
        println("FORMDUZ TOPLU: okunamayan $toplamEksik işaret düzenleyiciyle düzeldi")
        // Bugün okunamayan işaret: Viva La Vida, Coda (65). Sonuç dosyası yoksa bu eser denetlenmemiş olur.
        if (okuma.isNotEmpty()) assertTrue(toplamEksik >= 1)
    }

    /** Okunan formu doğruya getiren düzenleyici işlemleri (eksikleri koy, fazlaları kaldır) ve sonucu. */
    private fun duzelt(okunan: Form, dogru: Form): Pair<Form, List<String>> {
        var f = okunan
        val islem = ArrayList<String>()
        fun kume(x: Form, i: Isaret): Set<Int> = when (i) {
            Isaret.TEKRAR_BAS -> x.tekrarBas; Isaret.TEKRAR_SON -> x.tekrarSon
            Isaret.SEGNO -> setOfNotNull(x.segno); Isaret.CODA -> setOfNotNull(x.coda); Isaret.CODAYA_GIT -> setOfNotNull(x.codayaGit)
            Isaret.DS -> setOfNotNull(x.dsOlcu); Isaret.DC -> setOfNotNull(x.dcOlcu); Isaret.FINE -> setOfNotNull(x.fine)
        }
        for (i in Isaret.entries) {
            for (o in kume(f, i) - kume(dogru, i)) { f = FormDuzenleyici.ayarla(f, i, o, false); islem += "$i@$o kaldır" }
            for (o in kume(dogru, i) - kume(f, i)) { f = FormDuzenleyici.ayarla(f, i, o, true); islem += "$i@$o koy" }
        }
        for (o in f.dolaplar.keys - dogru.dolaplar.keys) { f = FormDuzenleyici.dolap(f, o, null); islem += "dolap@$o kaldır" }
        for ((o, no) in dogru.dolaplar) if (f.dolaplar[o] != no) { f = FormDuzenleyici.dolap(f, o, no); islem += "dolap $no@$o" }
        return f to islem
    }
}
