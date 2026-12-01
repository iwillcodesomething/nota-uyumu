package com.notauyumu.core.omr

import com.notauyumu.core.Score
import com.notauyumu.core.ScoreFormatException

/** Sayfa görüntülerinden (PDF sayfası ya da fotoğraf) eser çıkarır. Tamamen cihazda çalışır. */
object OmrPipeline {
    fun interface Reader { fun read(staffImage: GrayImage): List<OmrSymbol> }

    /** [progress]: (0..1, açıklama). */
    /** [metin]: isteğe bağlı OCR; form metinlerini ("D.S. al Coda", "Fine", "To Coda") okumak için (Görev 3 A). */
    fun read(title: String, pages: List<GrayImage>, reader: Reader, metin: FormIsaretBulucu.MetinOkuyucu? = null, progress: (Float, String) -> Unit = { _, _ -> }): Score {
        val prepared = pages.mapIndexed { i, p ->
            progress(0.02f + 0.08f * i / pages.size, "Sayfa ${i + 1} hazırlanıyor")
            val page = StaffFinder.preparePage(p)
            val staves = StaffFinder.find(page)
            Triple(page, staves, StaffFinder.systems(page, staves))
        }
        val total = prepared.sumOf { it.second.size }
        if (total == 0) throw ScoreFormatException("Sayfada porte bulunamadı. Notanın düz, net ve tamamı görünecek şekilde çekildiğinden emin olun.")
        var done = 0
        val t0 = System.nanoTime()
        fun eta(): String {
            if (done < 2) return ""
            val left = (System.nanoTime() - t0) / 1e9 / done * (total - done)
            return when {
                left < 60 -> " · yaklaşık ${(left / 10).toInt() * 10 + 10} sn kaldı"
                else -> " · yaklaşık ${(left / 60 + 0.5).toInt()} dk kaldı"
            }
        }
        val systems = ArrayList<List<List<OmrSymbol>>>()
        val layouts = ArrayList<List<StaffLayout>>()
        val sistemUstleri = ArrayList<Pair<GrayImage, Staff>>()
        prepared.forEachIndexed { pi, (page, staves, sys) ->
            for (system in sys) {
                sistemUstleri += page to system.first()
                layouts += StaffFinder.layout(page, system)
                systems += system.map { st ->
                    progress(0.1f + 0.88f * done / total, "Sayfa ${pi + 1}: porte ${done + 1} / $total okunuyor${eta()}")
                    val symbols = reader.read(StaffFinder.modelInput(page, staves, staves.indexOf(st)))
                    done++
                    symbols
                }
            }
        }
        val sistemOlculeri = ArrayList<Int>()
        val score0 = OmrScoreBuilder.build(title, systems, layouts = layouts, sistemOlculeri = sistemOlculeri)
        if (score0.lines.isEmpty()) throw ScoreFormatException("Notalar okunamadı. Daha net bir görüntü deneyin.")
        val score = runCatching { formIsaretleriEkle(score0, sistemUstleri, sistemOlculeri, metin) }.getOrDefault(score0)
        progress(1f, "Hazır")
        return score
    }

    /** Simge ve metin işaretlerini (segno, Coda, D.S./D.C., Fine) bulup formun tekrar/dolap bilgisine ekler. */
    fun formIsaretleriEkle(score: com.notauyumu.core.Score, sistemler: List<Pair<GrayImage, Staff>>, olcuSayilari: List<Int>, metin: FormIsaretBulucu.MetinOkuyucu?): com.notauyumu.core.Score {
        if (sistemler.size != olcuSayilari.size) return score
        val bulunan = ArrayList<Pair<Int, FormIsaretBulucu.Isaret>>() // (mutlak ölçü 1 tabanlı, işaret)
        var bas = 0
        for ((i, sp) in sistemler.withIndex()) {
            FormIsaretBulucu.sistemde(sp.first, sp.second, olcuSayilari[i], metin).forEach { bulunan += (bas + it.olcu + 1) to it }
            bas += olcuSayilari[i]
        }
        if (bulunan.isEmpty()) return score
        val n = score.measures.size
        var segno: Int? = null; var ds: Int? = null; var dc: Int? = null; var fine: Int? = null; var codayaGit: Int? = null; var coda: Int? = null
        for ((m, isr) in bulunan) when (isr.tur) {
            FormIsaretBulucu.Tur.SEGNO -> if (isr.sonda && segno != null && m > segno!!) ds = ds ?: m else if (segno == null) segno = m
            FormIsaretBulucu.Tur.DS -> ds = m
            FormIsaretBulucu.Tur.DC -> dc = m
            FormIsaretBulucu.Tur.FINE -> fine = m
            FormIsaretBulucu.Tur.CODAYA_GIT -> codayaGit = m
            FormIsaretBulucu.Tur.CODA_METIN -> coda = coda ?: m
            FormIsaretBulucu.Tur.CODA_SIMGE, FormIsaretBulucu.Tur.DOLAP -> {}
        }
        // Dolaplar: homr'un vermediği parantezler görüntüden; ardışık parantezler 1, 2, … numaralanır
        val dolap = HashMap(score.form?.dolaplar ?: emptyMap())
        val parantez = bulunan.filter { it.second.tur == FormIsaretBulucu.Tur.DOLAP }
            .map { (m, isr) -> m to (m + isr.olcuSon - isr.olcu) }.distinct().sortedBy { it.first }
        var no = 0; var onceki = -10
        for ((a, b) in parantez) {
            no = if (a == onceki + 1) no + 1 else 1
            if ((a..b).none { dolap.containsKey(it) }) for (m in a..b) dolap[m] = no
            onceki = b
        }
        // Coda simgeleri: biri "Coda'ya git" (ölçü başındaysa önceki ölçünün sonundan), sonuncusu Coda'nın başı
        val codalar = bulunan.filter { it.second.tur == FormIsaretBulucu.Tur.CODA_SIMGE }.sortedBy { it.first }
        if (codalar.size >= 2) {
            val ilk = codalar.first(); val son = codalar.last()
            if (codayaGit == null) codayaGit = if (ilk.second.sonda) ilk.first else ilk.first - 1
            if (coda == null) coda = son.first
        } else if (codalar.size == 1) {
            val c = codalar.single()
            if (codayaGit != null && coda == null) coda = c.first
            else if (codayaGit == null && coda != null) codayaGit = if (c.second.sonda) c.first else c.first - 1
            else if (coda == null) coda = c.first
        }
        fun gecerli(x: Int?) = x?.takeIf { it in 1..n }
        val f0 = score.form ?: com.notauyumu.core.Form()
        val f = f0.copy(dolaplar = dolap, segno = gecerli(segno), dsOlcu = gecerli(ds), dcOlcu = gecerli(dc), fine = gecerli(fine), codayaGit = gecerli(codayaGit), coda = gecerli(coda))
        return score.copy(form = f.takeIf { !it.bos })
    }
}
