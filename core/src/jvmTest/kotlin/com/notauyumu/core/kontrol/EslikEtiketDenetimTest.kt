package com.notauyumu.core.kontrol

import com.notauyumu.core.GercekSesTest
import com.notauyumu.core.align.KayitAnalizi
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import org.junit.Test
import java.io.File

/**
 * K-082 K2 §1 etiket denetimi (teşhis, ölçüt değil; ön-kayıt docs/olcumler/k082-K2-onkayit.md). Gerçek tek partili kayıtların
 * kayıt zamanına taşınmış notasını ([KayitAnalizi.analiz], hakemin kullandığı hiza) döker: hedef partinin ve öbür partilerin
 * notaları. Susların enerjisi ve perdesi Python'da ölçülür (`scripts/k082_k2.py etiket`). Yalnız ESLIK_ETIKET=<çıktı dizini>
 * ile koşar; çıktı gerçek kayıttan türetilmiştir, git dışı (scratchpad).
 */
class EslikEtiketDenetimTest {
    @Test
    fun dokum() {
        val cikti = File(System.getenv("ESLIK_ETIKET") ?: return).apply { mkdirs() }
        val ozel = listOf(File("../testdata-ozel"), File("testdata-ozel")).first { it.isDirectory }
        @Suppress("UNCHECKED_CAST")
        val kayitlar = (Json.parse(File(ozel, "cikti/ses-analiz.json").readText()) as Map<String, Any?>)["kayitlar"] as List<Map<String, Any?>>
        GercekSesTest.ortamAyarlari()
        val kendi = setOf("Bisiklet_Bass_yeni.wav", "K_z_lc_k_-_Alto.m4a", "K_z_lc_k_-_Soprano.m4a", "K_z_lc_klar_Bass_F_rat.mp3", "Jentends_le_moulin_soprano-tenor.m4a")
        for (k in kayitlar) {
            val ad = k["kayit"] as String
            val eserAd = k["eser"] as String
            val score = ScoreCodec.decode(File(ozel, "cikti/skor-g3j/$eserAd.json").readText())
            val act = GercekSesTest.etkinlikler(ozel, File(ozel, "ses/$ad"))
            val o = KayitAnalizi.analiz(score, act) ?: run { println("ETIKET $ad: analiz yok"); null } ?: continue
            val hedef = o.partiler.firstOrNull { p -> o.eser.lines.any { it.id == p && !it.accompaniment } }
            val d = linkedMapOf<String, Any?>(
                "kayit" to ad, "etiket" to if (ad in kendi) "kendi" else "eslik", "eser" to eserAd, "tur" to o.tur.ad, "partiler" to o.partiler, "hedef" to hedef,
                "aciklanmayan" to o.aciklanmayan, "uyum" to o.uyum, "guc" to o.guc,
                "satirlar" to o.eser.lines.map { l ->
                    linkedMapOf("id" to l.id, "ad" to l.name, "eslik" to l.accompaniment,
                        "notalar" to l.notes.map { listOf(r4(it.startSec), r4(it.durationSec), it.midi) })
                },
            )
            File(cikti, "$ad.json").writeText(Json.write(d))
            println("ETIKET $ad: ${o.tur.ad} hedef=$hedef partiler=${o.partiler}")
        }
    }

    private fun r4(x: Double) = Math.round(x * 10000) / 10000.0
}
