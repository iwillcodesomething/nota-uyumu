package com.notauyumu.core.omr

import com.notauyumu.core.Score
import com.notauyumu.core.ScoreFormatException

/** Sayfa görüntülerinden (PDF sayfası ya da fotoğraf) eser çıkarır. Tamamen cihazda çalışır. */
object OmrPipeline {
    fun interface Reader { fun read(staffImage: GrayImage): List<OmrSymbol> }

    /**
     * K-101: isteğe bağlı aşama olayı (aşama, başlangıç mı): "hazirla" (preparePage), "porte" (porte ve sistem bulma),
     * "tempo" (tempo işaretleri) önce true, bitince false ile çağrılır; süreyi dinleyen ölçer (duvar ya da iş parçacığı
     * CPU saati). null iken hiçbir şey yapılmaz; çıktıyı etkilemez (ölçüm ve telefonda süre için).
     */
    @Volatile var asamaOlayi: ((String, Boolean) -> Unit)? = null

    /** [progress]: (0..1, açıklama). */
    /** [metin]: isteğe bağlı OCR; form metinlerini ("D.S. al Coda", "Fine", "To Coda") okumak için (Görev 3 A). */
    /** [soz]: isteğe bağlı hece OCR'ı; şarkı sözünü okur (G5 T11, DENEYSEL: uygulamada verilmez, K-019). */
    fun read(title: String, pages: List<GrayImage>, reader: Reader, metin: FormIsaretBulucu.MetinOkuyucu? = null, baglariBirlestir: Boolean = true,
             soz: SozOkuyucu.HeceOkuyucu? = null, tempoMetin: FormIsaretBulucu.MetinOkuyucu? = null, progress: (Float, String) -> Unit = { _, _ -> }): Score =
        oku(title, pages.size, { pages[it] }, reader, metin, baglariBirlestir, soz, tempoMetin = tempoMetin, progress = progress).score

    /** [oku]'nun sonucu. [yarim]: düşük bellek uyarısıyla durduruldu; [score] yalnız ilk [okunanSayfa] sayfayı içerir. */
    class Sonuc(val score: Score, val okunanSayfa: Int, val toplamSayfa: Int, val tempoIsaretleri: List<TempoIsaretOkuyucu.Isaret> = emptyList()) {
        val yarim: Boolean get() = okunanSayfa < toplamSayfa
    }

    /** Daha hiçbir sayfa okunamadan durdurulduysa (düşük bellek) fırlatılır. */
    class Durduruldu : RuntimeException("durduruldu")

    /**
     * G7 §4.4: sayfa sayfa okuma. Her sayfa [sayfa] ile o an yüklenir, hazırlanır, portelerine bölünür ve okunur; sonra
     * yalnız sıkıştırılmış hâli tutulur (form işaretleri ve söz için sonra bir kez açılır). Böylece bellekte aynı anda tek
     * sayfa (ve ara tamponları) bulunur; önceden 24 sayfanın hem özgün hem hazırlanmış hâli birlikte duruyordu.
     * [durdur] her sayfa sonunda sorulur (ör. sistemin düşük bellek uyarısı): true ise okuma durur, o ana kadarki
     * sayfalarla eser kurulur ([Sonuc.yarim]).
     */
    fun oku(title: String, sayfaSayisi: Int, sayfa: (Int) -> GrayImage, reader: Reader, metin: FormIsaretBulucu.MetinOkuyucu? = null,
            baglariBirlestir: Boolean = true, soz: SozOkuyucu.HeceOkuyucu? = null, durdur: () -> Boolean = { false },
            tempoMetin: FormIsaretBulucu.MetinOkuyucu? = null, rakam: TempoIsaretOkuyucu.RakamOkuyucu? = null,
            progress: (Float, String) -> Unit = { _, _ -> }): Sonuc {
        val t0 = System.nanoTime()
        var portelerBitti = 0
        var okunanSayfa = 0
        val systems = ArrayList<List<List<OmrSymbol>>>()
        val layouts = ArrayList<List<StaffLayout>>()
        // (sayfa sırası, sistem): sayfa görüntüsü sıkıştırılmış olarak [saklanan]da
        val sistemYerleri = ArrayList<Pair<Int, List<Staff>>>()
        val sayfaPorteleri = ArrayList<List<Staff>>() // her sistem için sayfasının bütün porteleri
        val saklanan = ArrayList<SikiSayfa>()
        fun ilerleme(pi: Int, icinde: Float) = 0.02f + 0.96f * (pi + icinde) / sayfaSayisi
        fun eta(pi: Int): String {
            if (pi < 1) return ""
            val left = (System.nanoTime() - t0) / 1e9 / pi * (sayfaSayisi - pi)
            return when {
                left < 60 -> ", yaklaşık ${(left / 10).toInt() * 10 + 10} sn kaldı"
                else -> ", yaklaşık ${(left / 60 + 0.5).toInt()} dk kaldı"
            }
        }
        for (pi in 0 until sayfaSayisi) {
            if (pi > 0 && durdur()) break
            progress(ilerleme(pi, 0f), "Sayfa ${pi + 1} hazırlanıyor")
            // K-097: yedekler (StaffFinder.yedek…) kapalıyken preparePage + find + systems ile aynı
            val ham = sayfa(pi)
            val ao = asamaOlayi
            ao?.invoke("hazirla", true)
            val hazir = StaffFinder.preparePage(ham)
            ao?.invoke("hazirla", false); ao?.invoke("porte", true)
            val sp = StaffFinder.sayfaPorteleri(hazir)
            ao?.invoke("porte", false)
            val page = sp.page; val staves = sp.staves; val sys = sp.systems
            var k = 0
            for (system in sys) {
                sistemYerleri += pi to system
                sayfaPorteleri += staves
                layouts += StaffFinder.layout(page, system)
                systems += system.map { st ->
                    progress(ilerleme(pi, 0.05f + 0.95f * k / maxOf(1, staves.size)), "Sayfa ${pi + 1} / $sayfaSayisi: porte ${k + 1} / ${staves.size} okunuyor${eta(pi)}")
                    val symbols = reader.read(StaffFinder.modelInput(page, staves, staves.indexOf(st)))
                    k++; portelerBitti++
                    symbols
                }
            }
            saklanan += SikiSayfa.sikistir(page)
            okunanSayfa = pi + 1
        }
        if (okunanSayfa == 0) throw Durduruldu()
        if (portelerBitti == 0) throw ScoreFormatException("Sayfada porte bulunamadı. Notanın düz, net ve tamamı görünecek şekilde çekildiğinden emin olun.")
        // Sıkıştırılmış sayfalar gerektikçe açılır; aynı anda yalnız bir tanesi bellekte
        var acikNo = -1; var acik: GrayImage? = null
        fun sayfaGoruntusu(no: Int): GrayImage { if (no != acikNo) { acik = null; acik = saklanan[no].ac(); acikNo = no }; return acik!! }
        val sistemUstleri = object : AbstractList<Pair<GrayImage, List<Staff>>>() {
            override val size get() = sistemYerleri.size
            override fun get(index: Int) = sayfaGoruntusu(sistemYerleri[index].first) to sistemYerleri[index].second
        }
        val sistemOlculeri = ArrayList<Int>()
        var score0 = OmrScoreBuilder.build(title, systems, layouts = layouts, sistemOlculeri = sistemOlculeri, baglariBirlestir = baglariBirlestir)
        if (soz != null && score0.lines.isNotEmpty() && sistemOlculeri.size == systems.size) {
            val sozler = runCatching { sozleriOku(systems, sistemUstleri, sayfaPorteleri, sistemOlculeri, score0, soz) }.getOrNull()
            if (sozler != null) score0 = OmrScoreBuilder.build(title, systems, layouts = layouts, baglariBirlestir = baglariBirlestir, sozler = sozler)
        }
        if (score0.lines.isEmpty()) throw ScoreFormatException("Notalar okunamadı. Daha net bir görüntü deneyin.")
        var score = runCatching { formIsaretleriEkle(score0, sistemUstleri, sistemOlculeri, metin) }.getOrDefault(score0)
        // §7.1 (DENEYSEL): görüntüden tempo işaretleri; yalnız okuyucu verildiğinde (K-019)
        var tempolar = emptyList<TempoIsaretOkuyucu.Isaret>()
        if (tempoMetin != null && sistemUstleri.size == sistemOlculeri.size) {
            asamaOlayi?.invoke("tempo", true)
            tempolar = runCatching { tempoIsaretleri(score, sistemUstleri, sistemOlculeri, tempoMetin, rakam, sayfaPorteleri) }.getOrDefault(emptyList())
            asamaOlayi?.invoke("tempo", false)
            score = runCatching { TempoIsaretOkuyucu.uygula(score, tempolar) }.getOrDefault(score)
        }
        acik = null
        progress(1f, "Hazır")
        return Sonuc(score, okunanSayfa, sayfaSayisi, tempolar)
    }

    /** Hazırlanmış sayfanın kayıpsız sıkıştırılmış hâli (temizlenmiş nota sayfası çoğunlukla beyaz: ≈ 20 kat küçülür). */
    class SikiSayfa(private val w: Int, private val h: Int, private val veri: ByteArray) {
        val boyut: Int get() = veri.size
        fun ac(): GrayImage {
            val px = ByteArray(w * h)
            val inf = java.util.zip.Inflater()
            try { inf.setInput(veri); var n = 0; while (n < px.size && !inf.finished()) n += inf.inflate(px, n, px.size - n) } finally { inf.end() }
            return GrayImage(w, h, px)
        }

        companion object {
            fun sikistir(g: GrayImage): SikiSayfa {
                val d = java.util.zip.Deflater(1)
                try {
                    d.setInput(g.pixels); d.finish()
                    val out = java.io.ByteArrayOutputStream(g.pixels.size / 16)
                    val buf = ByteArray(1 shl 16)
                    while (!d.finished()) { val n = d.deflate(buf); out.write(buf, 0, n) }
                    return SikiSayfa(g.width, g.height, out.toByteArray())
                } finally { d.end() }
            }
        }
    }

    /** Sistemlerdeki tempo işaretleri, ölçüleri eserin 1 tabanlı sırasında. */
    private fun tempoIsaretleri(score: Score, sistemler: List<Pair<GrayImage, List<Staff>>>, olcuSayilari: List<Int>,
                                metin: FormIsaretBulucu.MetinOkuyucu, rakam: TempoIsaretOkuyucu.RakamOkuyucu?,
                                sayfaPorteleri: List<List<Staff>> = emptyList()): List<TempoIsaretOkuyucu.Isaret> {
        val out = ArrayList<TempoIsaretOkuyucu.Isaret>()
        var bas = 0
        for ((i, sp) in sistemler.withIndex()) {
            val uz = (bas until bas + olcuSayilari[i]).map { score.measures.getOrNull(it)?.quarters ?: 4.0 }
            TempoIsaretOkuyucu.sistemde(sp.first, sp.second, uz, metin, rakam, sayfaPorteleri.getOrNull(i) ?: emptyList()).forEach { out += it.copy(olcu = bas + it.olcu + 1) }
            bas += olcuSayilari[i]
        }
        return out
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
