package com.notauyumu.core.porte

import com.notauyumu.core.Score
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.MusicXmlWriter

/**
 * Görev 7 §5.1, K-083: porte görünümünün verisi. Porte (OpenSheetMusicDisplay) eseri bütün olarak değil ölçü
 * dilimleriyle çizer: her dilim kendi başına geçerli bir MusicXML'dir ([xml]), görünen dilim ve bir sonraki çizilir.
 *
 * Girdi çalınacak hâldeki eserdir (form açılmış: tekrarlar, dolaplar, D.S./D.C. çalınma sırasıyla, [com.notauyumu.core.formaGoreAc]).
 * Böylece porte de çalınma sırasıyla yazılır ve imleç tekrar ya da D.S. sonrasında doğru ölçüdedir; ölçüler notadaki
 * numaralarıyla görünür (tekrarlanan ölçü aynı numarayla yeniden çıkar).
 *
 * Bu nesne yalnız gösterim verisi üretir: puanlamaya ve canlı renklere dokunmaz (K-082). Nota başı renkleri arayüzün
 * mevcut canlı isabet verisinden gelir; burada yalnız notanın portedeki konumu verilir ([ayarJson] "notalar").
 */
object PorteDilimi {
    /**
     * Ölçülerek seçilen dilim boyu (ölçü). Ölçüm: `scripts/porte_olcum.mjs`, `docs/olcumler/v42-porte-olcum.md`.
     */
    const val VARSAYILAN_BOY = 8

    /** Porteye giren hatlar: eşlik (okunan piyano) dışındaki bütün hatlar, eserdeki sırasıyla. */
    fun hatlar(score: Score): List<VoiceLine> = score.lines.filter { !it.accompaniment }

    /** [olcuSayisi] ölçüyü [boy] ölçülük dilimlere böler (1 tabanlı, kapalı aralıklar). */
    fun araliklar(olcuSayisi: Int, boy: Int = VARSAYILAN_BOY): List<IntRange> {
        require(boy >= 1) { "dilim boyu en az 1" }
        if (olcuSayisi <= 0) return emptyList()
        return (1..olcuSayisi step boy).map { it..minOf(olcuSayisi, it + boy - 1) }
    }

    /**
     * [aralik] ölçülerinin (1 tabanlı sıra) MusicXML'i. Anahtar bütün eserdeki hattan seçilir (dilimden dilime anahtar
     * değişmesin); metronom işareti yazılmaz (tempo çalışma ekranının başlığında). Dilim sınırını aşan nota dilimin
     * sonunda kesilir; önceki dilimden taşan nota dilimin başında yeniden görünür.
     */
    fun xml(score: Score, aralik: IntRange): String {
        val a = aralik.first.coerceAtLeast(1)
        val b = aralik.last.coerceAtMost(score.measures.size)
        require(a <= b) { "boş dilim: $aralik" }
        val olculer = score.measures.subList(a - 1, b)
        val bas = olculer.first().startSec
        val son = olculer.last().endSec
        // Önceki dilimden taşan nota dilimin başında sözsüz görünür (söz kendi diliminde yazıldı)
        val hatlar = hatlar(score).map { l ->
            l.copy(notes = l.notes.filter { it.startSec < son - 1e-9 && it.endSec > bas + 1e-9 }.map { if (it.startSec < bas - 1e-9) it.copy(lyric = null) else it })
        }
        val dilim = score.copy(measures = olculer, lines = hatlar, form = null)
        return MusicXmlWriter.write(dilim, anahtarKaynagi = score, tempoYaz = false)
    }

    /**
     * Sürücünün (`porte/surucu.js`) kurulum verisi, JSON:
     * - olculer: [[başlangıç sn, bitiş sn, mutlak bölüm başı, bölüm uzunluğu, [vuruş saniyeleri]], …] (bölüm: çeyreğin 1/12'si)
     * - dilimler: [[ilk, son], …] 1 tabanlı ölçü sıraları
     * - partiler: porteye giren hatların adları; parti: çalışılan hattın bu listedeki sırası (0 tabanlı), yoksa -1
     * - notalar: çalışılan hattın her notası için [mutlak bölüm başı, mutlak bölüm sonu] (hattın nota sırasıyla)
     * - bolum: çeyrek nota başına bölüm (12)
     */
    fun ayarJson(score: Score, lineId: String, boy: Int = VARSAYILAN_BOY): String {
        val g = MusicXmlWriter.MeasureGrid(score)
        val hatlar = hatlar(score)
        val parti = hatlar.indexOfFirst { it.id == lineId }
        val olculer = score.measures.mapIndexed { i, m -> listOf(m.startSec, m.endSec, g.starts[i], g.lengthQ[i], m.beats) }
        val notalar = hatlar.getOrNull(parti)?.notes.orEmpty().map { n ->
            val (ms, ps) = g.locate(n.startSec)
            val (me, pe) = g.locate(n.endSec)
            val s = g.starts[ms] + ps
            listOf(s, maxOf(s + 1, g.starts[me] + pe))
        }
        return Json.write(
            linkedMapOf(
                "bolum" to MusicXmlWriter.DIV,
                "olculer" to olculer,
                "dilimler" to araliklar(score.measures.size, boy).map { listOf(it.first, it.last) },
                "partiler" to hatlar.map { it.name },
                "parti" to parti,
                "notalar" to notalar,
            ),
        )
    }

    /**
     * [t] anındaki konum: (ölçü sırası 0 tabanlı, ölçü içindeki bölüm). Vuruş saatleri biliniyorsa parça parça doğrusal
     * (MusicXmlWriter'ın yerleştirmesiyle aynı); sürücü aynı hesabı JavaScript'te yapar, bu sürüm testler içindir.
     */
    fun konum(score: Score, t: Double): Pair<Int, Int> = MusicXmlWriter.MeasureGrid(score).locate(t)
}
