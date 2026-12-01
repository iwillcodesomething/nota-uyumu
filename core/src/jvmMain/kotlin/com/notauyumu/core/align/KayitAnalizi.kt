package com.notauyumu.core.align

import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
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

    /** Öne çıkarılmış parti: ortalama gücü öbür partilerin medyanının en az bu katı. */
    var VURGU = 1.5

    enum class Tur(val ad: String) {
        TEK_PARTI("tek parti"), BIRKAC_PARTI("birkaç parti"), TUTTI("tutti"), TUTTI_PIYANO("tutti + piyano"),
        /** Çalışma kaydı: bütün partiler var, bir parti öne çıkarılmış. */
        TUTTI_VURGULU("tutti, bir parti öne çıkarılmış"),
        PARTI_PIYANO("parti + piyano"), YALNIZ_PIYANO("yalnız piyano"),
    }

    /** Eşleşme: notanın hangi parti alt kümesiyle (tümü, yalnız sesler ya da tek parti) en iyi eşlendiği. */
    /** [donusteTekrar]: kayıt formun "D.S./D.C. sonrası tekrarlar alınır" yorumuyla eşlendi (Görev 3 A). */
    class Eslesme(val maliyet: Double, val altKume: List<String>, val match: ScoreAligner.Match, val donusteTekrar: Boolean = false)

    /**
     * Kaydı notayla eşler. Tek partili bir kayıt bütün partilerin kromasıyla zayıf eşleşir; bu yüzden bütün partiler,
     * yalnız ses partileri, her ses partisi tek başına ve (3–4 ses partisinde) her parti çifti denenir; en düşük
     * maliyetli olan seçilir.
     */
    fun eslesme(
        score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime,
        /** Kullanıcı düzeltmesi: kayıtta yalnız bu partiler var. */
        zorlaPartiler: List<String>? = null,
        /** Kullanıcı düzeltmesi: kayıt notadan bu kadar yarım ses yüksek. */
        zorlaYarimSes: Int? = null,
    ): Eslesme? {
        // Görev 3 A: form biliniyorsa kayıt formuna göre açılmış esere eşlenir; sıçramalar yalnız bölüm sınırlarında.
        // D.S./D.C. varsa iki yorum (dönüşte tekrarlı/tekrarsız) denenir, maliyeti düşük olan seçilir; kullanıcı form
        // düzenleyicide birini seçtiyse yalnız o.
        val f = score.form
        if (f != null && !f.bos && (f.dsOlcu != null || f.dcOlcu != null) && f.donusteTekrar != null) {
            return eslesmeTek(score.formaGoreAc(f.donusteTekrar), act, time, zorlaPartiler, zorlaYarimSes, true, f.donusteTekrar)
        }
        if (f != null && !f.bos && (f.dsOlcu != null || f.dcOlcu != null)) {
            val a = eslesmeTek(score.formaGoreAc(false), act, time, zorlaPartiler, zorlaYarimSes, true, false)
            val b = eslesmeTek(score.formaGoreAc(true), act, time, zorlaPartiler, zorlaYarimSes, true, true)
            return listOfNotNull(a, b).minByOrNull { it.maliyet }
        }
        return eslesmeTek(score.formaGoreAc(), act, time, zorlaPartiler, zorlaYarimSes, f?.bos == false, false)
    }

    private fun eslesmeTek(
        score: Score, act: BasicPitch.Activations, time: (Int) -> Double, zorlaPartiler: List<String>?, zorlaYarimSes: Int?,
        formaGore: Boolean, donusteTekrar: Boolean,
    ): Eslesme? {
        val sesler = score.lines.filter { !it.accompaniment && it.notes.isNotEmpty() }
        val adaylar = LinkedHashSet<List<String>>()
        adaylar += score.lines.map { it.id }
        if (sesler.size < score.lines.size) adaylar += sesler.map { it.id }
        if (sesler.size > 1) sesler.forEach { adaylar += listOf(it.id) }
        // İki partili kayıtlar (ör. "soprano-tenor"): ses partisi azsa çiftler de denenir
        if (sesler.size in 3..4) for (i in sesler.indices) for (j in i + 1 until sesler.size) adaylar += listOf(sesler[i].id, sesler[j].id)
        if (zorlaPartiler != null) { adaylar.clear(); adaylar += zorlaPartiler }
        var en: Eslesme? = null
        for (a in adaylar) {
            val alt = score.copy(lines = score.lines.filter { it.id in a })
            val m = (if (zorlaYarimSes != null) ScoreAligner.alignKey(alt, act, zorlaYarimSes, time, formaGore) else ScoreAligner.alignAnyKey(alt, act, time, formaGore)) ?: continue
            if (en == null || m.alignment.cost < en.maliyet) en = Eslesme(m.alignment.cost, a, m, donusteTekrar)
        }
        return en
    }

    data class TempoDegisimi(val olcuBas: String, val olcuBit: String, val tur: String, val oran: Double)

    data class Ozet(
        val tur: Tur,
        /** Kayıtta var sayılan partilerin id'leri (ses + eşlik). */
        val partiler: List<String>,
        /** Her partinin kayıtla uyumu (0..1). */
        val uyum: Map<String, Double>,
        /** Her partinin kayıttaki ortalama duyulma gücü (0..1). */
        val guc: Map<String, Double>,
        /** Kayıt notadan kaç yarım ses yüksek (+) ya da pes (−). */
        val yarimSes: Int,
        /** Eşleme maliyeti (0 iyi; uygulama 0,28 üstünü reddeder). */
        val maliyet: Double,
        /** Kayıtta duyulan en küçük ve en büyük ölçü (notadaki sıraya göre). */
        val ilkOlcu: String,
        val sonOlcu: String,
        /** Kayıt eserin bütün ölçülerini kapsıyor mu. */
        val tamami: Boolean,
        /** Kayıtta geri dönüş (tekrar, dolap) sayısı. */
        val tekrar: Int,
        /** Ortalama (medyan) tempo, çeyrek nota / dakika. */
        val tempo: Double,
        val tempoDegisimleri: List<TempoDegisimi>,
        /**
         * Kayıtta duyulup notadaki hiçbir partinin (oktav farkı affedilerek) açıklamadığı seslerin payı (0..1).
         * Yüksekse kayıt başka bir düzenleme olabilir (ör. notada olmayan tenor/bas partisi).
         */
        val aciklanmayan: Double,
        /** Kayıt zamanına taşınmış eser (uygulama bunu kullanır). */
        val eser: Score,
    ) {
        /** Kullanıcıya gösterilecek tek satır, ör. "Bas partisi, ölçü 1–64, notadan 1 yarım ses yüksek". */
        fun metin(adlar: Map<String, String>): String {
            val p = when (tur) {
                Tur.YALNIZ_PIYANO -> "Yalnız piyano"
                Tur.TUTTI -> "Bütün partiler (tutti)"
                Tur.TUTTI_PIYANO -> "Bütün partiler ve piyano"
                Tur.TUTTI_VURGULU -> "Bütün partiler, ${partiler.mapNotNull { adlar[it] }.joinToString()} öne çıkarılmış"
                else -> partiler.mapNotNull { adlar[it] }.joinToString(" + ") + if (tur == Tur.TEK_PARTI) " partisi" else ""
            }
            val bolum = if (tamami) "eserin tamamı" else "ölçü $ilkOlcu–$sonOlcu"
            val ton = when {
                yarimSes == 0 -> "notayla aynı tonda"
                else -> "notadan ${abs(yarimSes)} yarım ses ${if (yarimSes > 0) "yüksek" else "pes"}"
            }
            val tek = if (tekrar > 0) ", $tekrar tekrar" else ""
            val fark = if (aciklanmayan >= FARKLI_DUZENLEME) ". Kayıtta notada olmayan sesler var (%${(aciklanmayan * 100).roundToInt()}): başka bir düzenleme olabilir" else ""
            return "$p, $bolum$tek, $ton, tempo ≈ ${tempo.roundToInt()}$fark"
        }
    }

    fun analiz(
        score: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime, es: Eslesme? = null,
        zorlaPartiler: List<String>? = null, zorlaYarimSes: Int? = null,
    ): Ozet? {
        val e = es ?: eslesme(score, act, time, zorlaPartiler, zorlaYarimSes) ?: return null
        val match = e.match
        // Eşleme formuna göre açılmış esere yapıldı; zamanlama da onun üstüne kurulur
        val acik = score.formaGoreAc(e.donusteTekrar)
        val eser = ScoreAligner.refineOnsets(ScoreAligner.retime(ScoreAligner.transpose(acik, match.semitones), match.alignment), act, time)
        val uyum = ScoreAligner.agreement(eser, act, time)
        val guc = ScoreAligner.meanSupport(eser, act, time)
        val varolan = if (zorlaPartiler != null) score.lines.filter { it.id in zorlaPartiler } else score.lines.filter { (uyum[it.id] ?: 0.0) >= VAR }
        val sesler = score.lines.filter { !it.accompaniment }
        val sesVar = varolan.filter { !it.accompaniment }
        val piyanoVar = varolan.any { it.accompaniment }
        // Öne çıkarılmış parti: bütün partiler varken birinin ortalama gücü öbürlerinin medyanından belirgin yüksek
        val sesGuc = sesVar.map { (guc[it.id] ?: 0.0) to it }.sortedByDescending { it.first }
        val vurgu = if (zorlaPartiler == null && sesVar.size >= 2) {
            val digerleri = sesGuc.drop(1).map { it.first }.sorted()
            val med = digerleri[digerleri.size / 2]
            sesGuc[0].second.takeIf { sesGuc[0].first >= VURGU * med }
        } else null
        val tur = when {
            sesVar.isEmpty() && piyanoVar -> Tur.YALNIZ_PIYANO
            vurgu != null && sesVar.size == sesler.size -> Tur.TUTTI_VURGULU
            sesVar.size == sesler.size && sesler.size > 1 -> if (piyanoVar) Tur.TUTTI_PIYANO else Tur.TUTTI
            piyanoVar -> Tur.PARTI_PIYANO
            sesVar.size <= 1 -> Tur.TEK_PARTI
            else -> Tur.BIRKAC_PARTI
        }
        val olculer = eser.measures
        val etiketler = olculer.map { it.label.toIntOrNull() }
        val tekrar = etiketler.zipWithNext().count { (a, b) -> a != null && b != null && b <= a }
        val tamami = score.measures.map { it.label }.toSet().all { l -> olculer.any { it.label == l } }
        // Kapsanan ölçüler: notadaki sıraya göre en küçük ve en büyük (tekrarlı kayıtta ilk/son ziyaret yanıltır)
        val sira = score.measures.withIndex().associate { it.value.label to it.index }
        val ziyaret = olculer.mapNotNull { m -> sira[m.label]?.let { it to m.label } }
        val kapsam = if (ziyaret.isEmpty()) ("" to "") else ziyaret.minBy { it.first }.second to ziyaret.maxBy { it.first }.second
        val (tempo, degisim) = tempoAnalizi(eser)
        val aciklanmayan = aciklanmayanPay(eser, act, time)
        val partiler = if (tur == Tur.TUTTI_VURGULU) listOf(vurgu!!.id) else varolan.map { it.id }
        return Ozet(tur, partiler, uyum, guc, match.semitones, match.alignment.cost,
            kapsam.first, kapsam.second, tamami, tekrar, tempo, degisim, aciklanmayan, eser)
    }

    /** Kayıtta notada olmayan ses payı bu ve üstündeyse özette uyarı verilir. */
    var FARKLI_DUZENLEME = 0.12

    /**
     * Kayıttaki belirgin seslerden (etkinlik ≥ 0,5) kaçının o anda notada (herhangi bir partide, ±1 yarım ses ve
     * oktav farkı affedilerek) karşılığı yok. Eserin kayıtla eşlenen zaman aralığında hesaplanır.
     */
    fun aciklanmayanPay(eser: Score, act: BasicPitch.Activations, time: (Int) -> Double = BasicPitch::frameToTime): Double {
        val notalar = eser.lines.flatMap { it.notes }.sortedBy { it.startSec }
        if (notalar.isEmpty()) return 0.0
        val bas = eser.measures.first().startSec; val bit = eser.measures.last().endSec
        var tum = 0; var acik = 0
        var k = 0
        val calan = ArrayList<com.notauyumu.core.Note>()
        for (f in 0 until act.nFrames) {
            val t = time(f)
            if (t < bas || t > bit) continue
            while (k < notalar.size && notalar[k].startSec <= t) { calan += notalar[k]; k++ }
            calan.removeAll { it.endSec < t }
            val sinif = BooleanArray(12)
            for (n in calan) for (d in -1..1) sinif[(n.midi + d).mod(12)] = true
            for (p in 0 until BasicPitch.N_PITCH) if (act.note[f][p] >= 0.5f) {
                tum++
                if (sinif[(p + BasicPitch.MIDI_OFFSET).mod(12)]) acik++
            }
        }
        return if (tum == 0) 0.0 else 1.0 - acik.toDouble() / tum
    }

    /**
     * Ölçü başına tempo (çeyrek/dk) ve belirgin değişimler. Ölçü süreleri hizalamadan geldiği için tek ölçüde
     * titrer; yavaşlama/hızlanma 3 ölçülük kayan medyanda en az 2 ölçü süren %15'ten büyük sapmadır. Fermata/
     * duraklama: tek bir ölçü medyanın %60'ından yavaş, komşuları olağan.
     */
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
        fun med3(i: Int): Double {
            val v = (i - 1..i + 1).mapNotNull { t.getOrNull(it)?.takeIf { x -> !x.isNaN() } }.sorted()
            return if (v.isEmpty()) Double.NaN else v[v.size / 2]
        }
        val ts = t.indices.map(::med3)
        val out = ArrayList<TempoDegisimi>()
        // Fermata/duraklama
        for (i in t.indices) {
            val r = t[i] / medyan
            if (!t[i].isNaN() && r < 0.6 && (ts.getOrNull(i - 1) ?: medyan) / medyan > 0.8 && (ts.getOrNull(i + 1) ?: medyan) / medyan > 0.8)
                out += TempoDegisimi(m[i].label, m[i].label, "fermata/duraklama", r)
        }
        var i = 0
        while (i < ts.size) {
            val r = ts[i] / medyan
            if (ts[i].isNaN() || r in 0.85..1.15) { i++; continue }
            val yavas = r < 0.85
            var j = i
            while (j + 1 < ts.size && !ts[j + 1].isNaN() && (if (yavas) ts[j + 1] / medyan < 0.85 else ts[j + 1] / medyan > 1.15)) j++
            if (j > i) out += TempoDegisimi(m[i].label, m[j].label, if (yavas) "yavaşlama" else "hızlanma", (i..j).map { ts[it] / medyan }.average())
            i = j + 1
        }
        return medyan to out.sortedBy { d -> m.indexOfFirst { it.label == d.olcuBas } }
    }
}
