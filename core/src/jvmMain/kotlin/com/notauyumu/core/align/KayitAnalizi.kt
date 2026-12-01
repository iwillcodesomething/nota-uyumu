package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.transcribe.BasicPitch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Bir çalışma kaydının notaya göre otomatik özeti (Ek görev 3 §1.3): kayıt türü, hangi partiler, ton farkı,
 * eserin hangi bölümü, tempo. Uygulama kayıt seçilince bu özeti gösterir; kullanıcı yanlışsa düzeltir.
 *
 * Yöntem: kayıt önce bütün partilerle (kroma) eşlenir; her parti için "notalarının kayıtta duyulan payı" (uyum)
 * ölçülür. Uyumu [VAR] ve üstünde olan partiler kayıtta var sayılır; sonra eşleme yalnız bu partilerle
 * yinelenir (tek partili kayıtta bütün partilerin kroması gürültü olur) ve uyum yeniden ölçülür.
 */
object KayitAnalizi {
    /** Bu uyum ve üstündeki parti kayıtta söyleniyor/çalınıyor sayılır. */
    var VAR = 0.5

    enum class Tur(val ad: String) { TEK_PARTI("tek parti"), BIRKAC_PARTI("birkaç parti"), TUTTI("tutti"), TUTTI_PIYANO("tutti + piyano"), PARTI_PIYANO("parti + piyano"), YALNIZ_PIYANO("yalnız piyano") }

    data class TempoDegisimi(val olcuBas: String, val olcuBit: String, val tur: String, val oran: Double)

    data class Ozet(
        val tur: Tur,
        /** Kayıtta var sayılan partilerin id'leri (ses + eşlik). */
        val partiler: List<String>,
        /** Her partinin kayıtla uyumu (0..1). */
        val uyum: Map<String, Double>,
        /** Kayıt notadan kaç yarım ses yüksek (+) ya da pes (−). */
        val yarimSes: Int,
        /** Eşleme maliyeti (0 iyi; uygulama 0,28 üstünü reddeder). */
        val maliyet: Double,
        val ilkOlcu: String,
        val sonOlcu: String,
        /** Kayıt eserin bütün ölçülerini kapsıyor mu. */
        val tamami: Boolean,
        /** Kayıtta geri dönüş (tekrar, dolap) sayısı. */
        val tekrar: Int,
        /** Ortalama (medyan) tempo, çeyrek nota / dakika. */
        val tempo: Double,
        val tempoDegisimleri: List<TempoDegisimi>,
        /** Kayıt zamanına taşınmış eser (uygulama bunu kullanır). */
        val eser: Score,
    ) {
        /** Kullanıcıya gösterilecek tek satır, ör. "Bas partisi, ölçü 1–64, notadan 1 yarım ses yüksek". */
        fun metin(adlar: Map<String, String>): String {
            val p = when (tur) {
                Tur.YALNIZ_PIYANO -> "Yalnız piyano"
                Tur.TUTTI -> "Bütün partiler (tutti)"
                Tur.TUTTI_PIYANO -> "Bütün partiler ve piyano"
                else -> partiler.mapNotNull { adlar[it] }.joinToString(" + ") + if (tur == Tur.TEK_PARTI) " partisi" else ""
            }
            val bolum = if (tamami) "eserin tamamı" else "ölçü $ilkOlcu–$sonOlcu"
            val ton = when {
                yarimSes == 0 -> "notayla aynı tonda"
                else -> "notadan ${abs(yarimSes)} yarım ses ${if (yarimSes > 0) "yüksek" else "pes"}"
            }
            val tek = if (tekrar > 0) ", $tekrar tekrar" else ""
            return "$p, $bolum$tek, $ton, tempo ≈ ${tempo.roundToInt()}"
        }
    }

    fun analiz(score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Ozet? {
        val ilk = ScoreAligner.alignAnyKey(score, act, time) ?: return null
        fun hizala(s: Score, m: ScoreAligner.Match) =
            ScoreAligner.refineOnsets(ScoreAligner.retime(ScoreAligner.transpose(s, m.semitones), m.alignment), act, time)
        val kaba = hizala(score, ilk)
        val uyum0 = ScoreAligner.agreement(kaba, act, time)
        val var0 = score.lines.filter { (uyum0[it.id] ?: 0.0) >= VAR }.map { it.id }.toSet()
        // Yalnız kayıtta duyulan partilerle yeniden eşle (tek parti kaydında öbür partiler eşlemeyi bozar)
        var match = ilk; var eser = kaba; var uyum = uyum0
        if (var0.isNotEmpty() && var0.size < score.lines.size) {
            val alt = score.copy(lines = score.lines.filter { it.id in var0 })
            val m2 = ScoreAligner.alignAnyKey(alt, act, time)
            if (m2 != null && m2.alignment.cost <= ilk.alignment.cost + 0.02) {
                match = m2
                eser = hizala(score, m2)
                uyum = ScoreAligner.agreement(eser, act, time)
            }
        }
        val varolan = score.lines.filter { (uyum[it.id] ?: 0.0) >= VAR }
        val sesler = score.lines.filter { !it.accompaniment }
        val sesVar = varolan.filter { !it.accompaniment }
        val piyanoVar = varolan.any { it.accompaniment }
        val tur = when {
            sesVar.isEmpty() && piyanoVar -> Tur.YALNIZ_PIYANO
            sesVar.size == sesler.size && sesler.size > 1 -> if (piyanoVar) Tur.TUTTI_PIYANO else Tur.TUTTI
            piyanoVar -> Tur.PARTI_PIYANO
            sesVar.size <= 1 -> Tur.TEK_PARTI
            else -> Tur.BIRKAC_PARTI
        }
        val olculer = eser.measures
        val etiketler = olculer.map { it.label.toIntOrNull() }
        val tekrar = etiketler.zipWithNext().count { (a, b) -> a != null && b != null && b <= a }
        val tamami = score.measures.map { it.label }.toSet().all { l -> olculer.any { it.label == l } }
        val (tempo, degisim) = tempoAnalizi(eser)
        return Ozet(tur, varolan.map { it.id }, uyum, match.semitones, match.alignment.cost,
            olculer.firstOrNull()?.label ?: "", olculer.lastOrNull()?.label ?: "", tamami, tekrar, tempo, degisim, eser)
    }

    /** Ölçü başına tempo (çeyrek/dk); medyan ve %15'ten büyük sapmalar (yavaşlama, hızlanma, fermata). */
    fun tempoAnalizi(eser: Score): Pair<Double, List<TempoDegisimi>> {
        val m = eser.measures
        val t = m.map { o ->
            val q = if (o.quarters > 0) o.quarters else o.beats.size.toDouble().coerceAtLeast(1.0)
            val d = o.endSec - o.startSec
            if (d > 0.05) q * 60 / d else Double.NaN
        }
        val gecerli = t.filter { !it.isNaN() }.sorted()
        if (gecerli.isEmpty()) return 0.0 to emptyList()
        val medyan = gecerli[gecerli.size / 2]
        val out = ArrayList<TempoDegisimi>()
        var i = 0
        while (i < t.size) {
            val r = t[i] / medyan
            if (t[i].isNaN() || r in 0.85..1.15) { i++; continue }
            val yavas = r < 0.85
            var j = i
            while (j + 1 < t.size && !t[j + 1].isNaN() && (if (yavas) t[j + 1] / medyan < 0.85 else t[j + 1] / medyan > 1.15)) j++
            val oran = (i..j).map { t[it] / medyan }.average()
            val tur = when {
                yavas && i == j && oran < 0.6 -> "fermata/duraklama"
                yavas -> "yavaşlama"
                else -> "hızlanma"
            }
            out += TempoDegisimi(m[i].label, m[j].label, tur, oran)
            i = j + 1
        }
        return medyan to out
    }
}
