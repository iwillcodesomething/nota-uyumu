package com.notauyumu.core.kontrol

import com.notauyumu.core.paket.Json
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * K-076 teşhis (ölçüm değil): külliyat örneklerinde [ReferansHizalama]'nın ara adımlarını ([ReferansHizalama.Teshis]) ve
 * sonucu JSON'a döker; tablo `scripts/refustu_hizalama_teshis.py` ile çıkar. Yalnız KONTROL_REFUSTU_TESHIS=<çıktı dizini>
 * ile koşar. Küme KONTROL_REFUSTU_KUME (varsayılan duman), kök KONTROL_REFUSTU_DIZIN. Tek iş parçacığı (teşhis nesnesi ortak).
 */
class ReferansTeshisTest {
    @Test
    fun hizalamaTeshisi() {
        val cikti = System.getenv("KONTROL_REFUSTU_TESHIS")
        assumeTrue("KONTROL_REFUSTU_TESHIS yok", cikti != null)
        val kok = (System.getenv("KONTROL_REFUSTU_DIZIN")?.let(::File)
            ?: listOf(File("../testdata-ozel/kontrol-refustu"), File("testdata-ozel/kontrol-refustu")).firstOrNull { it.isDirectory })
        assumeTrue("külliyat yok", kok?.isDirectory == true)
        val kume = System.getenv("KONTROL_REFUSTU_KUME") ?: "duman"
        val out = File(cikti!!).apply { mkdirs() }
        val dizinler = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "dogruluk.json").exists() }!!.sortedBy { it.name }
        for (dir in dizinler) {
            @Suppress("UNCHECKED_CAST")
            val d = Json.parse(File(dir, "dogruluk.json").readText()) as Map<String, Any?>
            val refAd = d["referans_dosyasi"] as String? ?: continue
            val sr = (d["sr"] as Number).toInt()
            val ses = KontrolRefustuTest.sesOku(File(dir, d["kayit_dosyasi"] as String), sr)
            val ref = KontrolRefustuTest.sesOku(File(dir, refAd), sr)
            val t = ReferansHizalama.Teshis()
            ReferansHizalama.teshis = t
            val s = try { ReferansHizalama.hizala(ses, sr, ref, sr) } finally { ReferansHizalama.teshis = null }
            fun l(a: List<DoubleArray>) = a.map { it.toList() }
            val j = linkedMapOf<String, Any?>(
                "ornek" to dir.name, "kaba" to l(t.kaba), "hiz_kaba" to t.hizKaba, "ilk_kaba" to t.ilkKaba, "ilk_bir" to t.ilkBir,
                "tur_hiz" to t.turHiz, "tur_nokta" to t.turNokta.map { it.toList() }, "ham" to l(t.ham), "deneme" to t.deneme,
                "kabul" to t.kabulZincir.toList(), "hiz" to s.hiz, "en_iyi_z" to s.enIyiZ,
                "parcalar" to s.parcalar.map { linkedMapOf("kb" to it.kayitBas, "ks" to it.kayitSon, "rb" to it.refBas, "hiz" to it.hiz, "kroma" to it.kromaYedek) },
            )
            File(out, "${dir.name}.json").writeText(Json.write(j))
        }
    }
}
