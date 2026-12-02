package com.notauyumu.core.omr

import com.notauyumu.core.Score
import com.notauyumu.core.ScoreFormatException

/** Sayfa görüntülerinden (PDF sayfası ya da fotoğraf) eser çıkarır. Tamamen cihazda çalışır. */
object OmrPipeline {
    fun interface Reader { fun read(staffImage: GrayImage): List<OmrSymbol> }

    /** [progress]: (0..1, açıklama). */
    /** [metin]: isteğe bağlı OCR; form metinlerini ("D.S. al Coda", "Fine", "To Coda") okumak için (Görev 3 A). */
    /** [soz]: isteğe bağlı hece OCR'ı; şarkı sözünü okur (G5 T11, DENEYSEL: uygulamada verilmez, K-019). */
    fun read(title: String, pages: List<GrayImage>, reader: Reader, metin: FormIsaretBulucu.MetinOkuyucu? = null, baglariBirlestir: Boolean = true,
             soz: SozOkuyucu.HeceOkuyucu? = null, progress: (Float, String) -> Unit = { _, _ -> }): Score {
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
                left < 60 -> ", yaklaşık ${(left / 10).toInt() * 10 + 10} sn kaldı"
                else -> ", yaklaşık ${(left / 60 + 0.5).toInt()} dk kaldı"
            }
        }
        val systems = ArrayList<List<List<OmrSymbol>>>()
        val layouts = ArrayList<List<StaffLayout>>()
        val sistemUstleri = ArrayList<Pair<GrayImage, List<Staff>>>()
        prepared.forEachIndexed { pi, (page, staves, sys) ->
            for (system in sys) {
                sistemUstleri += page to system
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
        var score0 = OmrScoreBuilder.build(title, systems, layouts = layouts, sistemOlculeri = sistemOlculeri, baglariBirlestir = baglariBirlestir)
        if (soz != null && score0.lines.isNotEmpty() && sistemOlculeri.size == systems.size) {
            val sozler = runCatching { sozleriOku(systems, sistemUstleri, prepared.flatMap { t -> t.third.map { t.second } }, sistemOlculeri, score0, soz) }.getOrNull()
            if (sozler != null) score0 = OmrScoreBuilder.build(title, systems, layouts = layouts, baglariBirlestir = baglariBirlestir, sozler = sozler)
        }
        if (score0.lines.isEmpty()) throw ScoreFormatException("Notalar okunamadı. Daha net bir görüntü deneyin.")
        val score = runCatching { formIsaretleriEkle(score0, sistemUstleri, sistemOlculeri, metin) }.getOrDefault(score0)
        progress(1f, "Hazır")
        return score
    }

    /** Her sistemin her portesi için hece eşlemesi (G5 T11). [sayfaPorteleri]: sistemin sayfasındaki bütün porteler. */
    private fun sozleriOku(systems: List<List<List<OmrSymbol>>>, sistemler: List<Pair<GrayImage, List<Staff>>>, sayfaPorteleri: List<List<Staff>>,
                           olcuSayilari: List<Int>, score: Score, soz: SozOkuyucu.HeceOkuyucu): List<List<Map<Pair<Int, Int>, String>>> {
        var bas = 0
        return systems.indices.map { si ->
            val (page, sistem) = sistemler[si]
            val uz = (bas until bas + olcuSayilari[si]).map { score.measures.getOrNull(it)?.quarters ?: 4.0 }
            bas += olcuSayilari[si]
            val sinirlar = if (uz.isEmpty()) emptyList() else FormIsaretBulucu.olcuSinirlari(page, sistem, uz)
            val tum = sayfaPorteleri[si]
            sistem.mapIndexed { k, st ->
                val sonraki = tum.getOrNull(tum.indexOf(st) + 1)
                val heceler = SozOkuyucu.heceler(page, st, sonraki, soz)
                SozOkuyucu.esle(SozOkuyucu.baslangiclar(systems[si][k]), heceler, sinirlar, st.x1, st.unit)
            }
        }
    }

    /** Simge ve metin işaretlerini (segno, Coda, D.S./D.C., Fine) bulup formun tekrar/dolap bilgisine ekler. */
    fun formIsaretleriEkle(score: com.notauyumu.core.Score, sistemler: List<Pair<GrayImage, List<Staff>>>, olcuSayilari: List<Int>, metin: FormIsaretBulucu.MetinOkuyucu?): com.notauyumu.core.Score {
        if (sistemler.size != olcuSayilari.size) return score
        val bulunan = ArrayList<Pair<Int, FormIsaretBulucu.Isaret>>() // (mutlak ölçü 1 tabanlı, işaret)
        var bas = 0
        for ((i, sp) in sistemler.withIndex()) {
            val uz = (bas until bas + olcuSayilari[i]).map { score.measures.getOrNull(it)?.quarters ?: 4.0 }
            FormIsaretBulucu.sistemde(sp.first, sp.second, uz, metin).forEach {
                bulunan += (bas + it.olcu + 1) to it
                FormIsaretBulucu.ayrinti?.invoke("İŞARET ölçü=${bas + it.olcu + 1} ${it.tur} ${it.ozellik}")
            }
            bas += olcuSayilari[i]
        }
        if (bulunan.isEmpty()) return score
        val n = score.measures.size
        var segno: Int? = null; var ds: Int? = null; var dc: Int? = null; var fine: Int? = null; var codayaGit: Int? = null; var coda: Int? = null
        for ((m, isr) in bulunan) when (isr.tur) {
            // Simgeler çizgiye oturur: m = çizgiden başlayan ölçü. İlk segno hedef, sonraki D.S. (çizgiden önceki ölçü)
            FormIsaretBulucu.Tur.SEGNO -> if (segno == null) segno = m else if (m - 1 > segno!!) ds = ds ?: (m - 1)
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
        // Öncül: dolap yalnız bir tekrar sonunun üstünde (1. dolap) ya da hemen ardında (2. dolap) olur
        val sonlar = score.form?.tekrarSon ?: emptySet()
        for ((a, b) in parantez) {
            // Numara yapıdan: tekrar sonunu içeren parantez 1. dolap, tekrar sonunun hemen ardındaki 2. dolap
            val no = when {
                (a..b).any { it in sonlar } -> 1
                (a - 1) in sonlar -> 2
                else -> continue
            }
            if ((a..b).none { dolap.containsKey(it) }) for (m in a..b) dolap[m] = no
            // 2. dolap bulunduysa 1. dolap, hemen önceki tekrar sonu ölçüsüdür
            if (no == 2 && !dolap.containsKey(a - 1)) dolap[a - 1] = 1
        }
        // Coda simgeleri: biri "Coda'ya git" (ölçü başındaysa önceki ölçünün sonundan), sonuncusu Coda'nın başı
        val gitMetinleri = bulunan.filter { it.second.tur == FormIsaretBulucu.Tur.CODAYA_GIT }.map { it.first }
        // "To Coda" metninin yanındaki ⊕ o metne aittir (Coda'nın başı değildir)
        val codalar = bulunan.filter { it.second.tur == FormIsaretBulucu.Tur.CODA_SIMGE && gitMetinleri.none { g -> kotlin.math.abs(g - it.first) <= 1 } }.sortedBy { it.first }
        if (codalar.size >= 2) {
            if (codayaGit == null) codayaGit = codalar.first().first - 1
            if (coda == null) coda = codalar.last().first
        } else if (codalar.size == 1) {
            val c = codalar.single().first
            if (coda == null && codayaGit != null && c > codayaGit!!) coda = c
            else if (codayaGit == null && coda != null && c < coda!!) codayaGit = c - 1
            else if (coda == null) coda = c
        }
        // Dolap numaraları yapıdan (homr'un ve görüntünün): tekrar sonundaki 1, hemen ardındaki 2
        for (m in dolap.keys.toList()) {
            when { m in sonlar -> dolap[m] = 1; (m - 1) in sonlar -> { dolap[m] = 2; if (!dolap.containsKey(m - 1)) dolap[m - 1] = 1 } }
        }
        // D.S. metni okunamadıysa: segno ve Coda birlikteyse D.S. Coda'dan hemen önceki ölçüdedir ("D.S. al Coda")
        if (ds == null && segno != null && coda != null && coda!! > segno!! + 2) ds = coda!! - 1
        fun gecerli(x: Int?) = x?.takeIf { it in 1..n }
        // Öncül: D.S. yoksa segno ve "Coda'ya git" anlamsızdır; D.S./D.C. yoksa Coda da (yalnız başlık metni olabilir)
        if (ds == null) segno = null
        if (ds == null && dc == null) { codayaGit = null; coda = null; fine = null }
        val f0 = score.form ?: com.notauyumu.core.Form()
        val f = f0.copy(dolaplar = dolap, segno = gecerli(segno), dsOlcu = gecerli(ds), dcOlcu = gecerli(dc), fine = gecerli(fine), codayaGit = gecerli(codayaGit), coda = gecerli(coda))
        return score.copy(form = f.takeIf { !it.bos })
    }
}
