package com.notauyumu.core

/**
 * Eser formu (Görev 3 A): tekrar çizgileri, dolaplar, segno/Coda, D.S./D.C., Fine. Ölçü numaraları 1 tabanlı sıradır
 * ([Measure.index]); dolaplar notada ayrı ölçüdür. Form OMR'den okunur ya da kullanıcı düzeltir ([kaynak]).
 *
 * D.S./D.C. sonrası (geri dönüşte) tekrarlar alınmaz ve dolaplardan sonuncusu çalınır; yaygın baskı kuralı budur.
 * Kullanıcı form düzenleyicide öbür yorumu seçebilir ([donusteTekrar]).
 */
data class Form(
    /** Tekrar başı (‖:) olan ölçüler. Tekrar sonuna karşılık tekrar başı yoksa eserin başından tekrarlanır. */
    val tekrarBas: Set<Int> = emptySet(),
    /** Tekrar sonu (:‖) olan ölçüler. */
    val tekrarSon: Set<Int> = emptySet(),
    /** Dolap ölçüleri: ölçü → dolap numarası (1, 2, …). */
    val dolaplar: Map<Int, Int> = emptyMap(),
    val segno: Int? = null,
    /** Coda'nın ilk ölçüsü. */
    val coda: Int? = null,
    /** Geri dönüşte bu ölçüden sonra Coda'ya atlanır ("To Coda" ⊕). */
    val codayaGit: Int? = null,
    /** D.S. (segnoya dön) bu ölçünün sonunda. */
    val dsOlcu: Int? = null,
    /** D.C. (başa dön) bu ölçünün sonunda. */
    val dcOlcu: Int? = null,
    /** Geri dönüşte bu ölçüde biter. */
    val fine: Int? = null,
    val kaynak: String = KAYNAK_OMR,
    /**
     * D.S./D.C. sonrası tekrarlar yeniden alınır mı. null: bilinmiyor (çalma baskı kuralıyla, hizalama iki yorumu da
     * dener); true/false: kullanıcı form düzenleyicide seçti.
     */
    val donusteTekrar: Boolean? = null,
) {
    val bos: Boolean get() = tekrarBas.isEmpty() && tekrarSon.isEmpty() && dolaplar.isEmpty() && segno == null && coda == null && dsOlcu == null && dcOlcu == null && fine == null

    /**
     * Formu çalınma sırasına açar: dönen liste ölçü sıralarıdır (tekrarlanan ölçüler birden çok kez). Tutarsız formda
     * (ör. sonsuz döngü) her ölçü en çok 6 kez geçer.
     */
    /**
     * [donusteTekrar]: D.S./D.C. sonrası tekrarlar da alınır (koroların yaygın yorumu); "Coda'ya git" o bölümün son
     * geçişinde uygulanır. Kayıt hangi yorumla söylendiyse hizalama ikisini de dener.
     */
    fun ac(olcuSayisi: Int, donusteTekrar: Boolean = false): List<Int> {
        val out = ArrayList<Int>()
        var i = 1
        var bolumBas = 1
        var gecis = 1
        var donuldu = false
        val sayac = IntArray(olcuSayisi + 2)
        val sonDolap = dolaplar.values.maxOrNull() ?: 1
        while (i in 1..olcuSayisi) {
            if (++sayac[i] > 6) break
            if (i in tekrarBas && !(gecis > 1 && i == bolumBas)) { bolumBas = i; gecis = 1 }
            val d = dolaplar[i]
            if (d != null) {
                val istenen = if (donuldu && !donusteTekrar) sonDolapBolumde(i) else gecis
                if (d != istenen) { i++; continue }
            }
            out += i
            if (donuldu && fine == i) break
            if (donuldu && codayaGit == i && coda != null && (!donusteTekrar || sonGecis(i, bolumBas, gecis))) { i = coda; continue }
            if (i in tekrarSon && (!donuldu || donusteTekrar)) {
                val dolapSayisi = dolapSayisiBolumde(bolumBas, i).coerceAtLeast(2)
                if (gecis < dolapSayisi && gecis < sonDolap.coerceAtLeast(2)) { gecis++; i = bolumBas; continue }
                gecis = 1; bolumBas = i + 1
            }
            // Dönüşte bölüm başı dönülen yerdir (tekrar başı işareti yoksa tekrar oradan alınır; eskiden önceki bölümde
            // kalıyordu ve dönüşte tekrar alınmıyordu)
            if (!donuldu && dsOlcu == i && segno != null) { donuldu = true; i = segno; bolumBas = segno; gecis = 1; continue }
            if (!donuldu && dcOlcu == i) { donuldu = true; i = 1; bolumBas = 1; gecis = 1; continue }
            i++
        }
        return out
    }

    /** [olcu] bölümün son geçişinde mi (bölümün ilerisinde tekrar sonu yoksa ya da geçiş sayısı dolduysa). */
    private fun sonGecis(olcu: Int, bolumBas: Int, gecis: Int): Boolean {
        val son = tekrarSon.filter { it >= olcu }.minOrNull() ?: return true
        if (tekrarBas.any { it in (olcu + 1)..son }) return true
        return gecis >= dolapSayisiBolumde(bolumBas, son).coerceAtLeast(2)
    }

    /**
     * Bu tekrar bölümünde kaç geçiş var: dolap yoksa 2, varsa bölümün dolap grubundaki en büyük numara. Dolap grubu,
     * tekrar sonunu içeren ya da hemen ardından başlayan ardışık dolap ölçüleridir.
     */
    private fun dolapSayisiBolumde(@Suppress("UNUSED_PARAMETER") bas: Int, son: Int): Int {
        val bas0 = when { dolaplar.containsKey(son) -> son; dolaplar.containsKey(son + 1) -> son + 1; else -> return 2 }
        var a = bas0; while (dolaplar.containsKey(a - 1)) a--
        var b = bas0; while (dolaplar.containsKey(b + 1)) b++
        return (a..b).mapNotNull { dolaplar[it] }.maxOrNull() ?: 2
    }

    /** Geri dönüşte ölçünün ait olduğu dolap grubunun son numarası. */
    private fun sonDolapBolumde(olcu: Int): Int {
        var a = olcu; while (dolaplar.containsKey(a - 1)) a--
        var b = olcu; while (dolaplar.containsKey(b + 1)) b++
        return (a..b).mapNotNull { dolaplar[it] }.maxOrNull() ?: 1
    }

    /**
     * Kullanıcıya gösterilecek kısa metin, ör. "1–16 → 2 kez, dolap 1: 15–16, dolap 2: 17–18; D.S. (24) al Coda (20 → 25)".
     * Arayüz kendi metin kaynağındaki kalıpları [s] ile verir (Android strings.xml, web metinler.ts).
     */
    fun metin(etiketler: List<String>, s: FormMetinleri = FormMetinleri()): String {
        if (bos) return s.tekrarYok
        fun e(i: Int) = etiketler.getOrNull(i - 1) ?: "$i"
        fun aralik(a: Int, b: Int) = if (a == b) e(a) else "${e(a)}–${e(b)}"
        val parcalar = ArrayList<String>()
        for (son in tekrarSon.sorted()) {
            val bas = tekrarBas.filter { it <= son }.maxOrNull() ?: 1
            val sb = StringBuilder(FormMetinleri.doldur(s.kez, aralik(bas, son), "${dolapSayisiBolumde(bas, son).coerceAtLeast(2)}"))
            // Bölüme ait dolaplar: tekrar sonunu içeren ardışık dolap grubu
            if (dolaplar.containsKey(son)) {
                var a = son; while (dolaplar.containsKey(a - 1)) a--
                var b = son; while (dolaplar.containsKey(b + 1)) b++
                val gruplar = (a..b).groupBy { dolaplar.getValue(it) }.entries.sortedBy { it.key }
                for ((n, olculer) in gruplar) sb.append(", ").append(FormMetinleri.doldur(s.dolap, "$n", aralik(olculer.min(), olculer.max())))
            }
            parcalar += sb.toString()
        }
        val donus = when {
            dsOlcu != null -> FormMetinleri.doldur(s.ds, e(dsOlcu))
            dcOlcu != null -> FormMetinleri.doldur(s.dc, e(dcOlcu))
            else -> null
        }
        if (donus != null) parcalar += donus + when {
            codayaGit != null && coda != null -> FormMetinleri.doldur(s.alCoda, e(codayaGit), e(coda))
            fine != null -> FormMetinleri.doldur(s.alFine, e(fine))
            else -> ""
        }
        if (donus != null && donusteTekrar == true) parcalar += s.donusteTekrarli
        return parcalar.joinToString(s.ayirici)
    }

    fun toMap(): Map<String, Any?> = linkedMapOf(
        "tekrarBas" to tekrarBas.sorted(), "tekrarSon" to tekrarSon.sorted(),
        "dolaplar" to dolaplar.entries.sortedBy { it.key }.map { listOf(it.key, it.value) },
        "segno" to segno, "coda" to coda, "codayaGit" to codayaGit, "ds" to dsOlcu, "dc" to dcOlcu, "fine" to fine,
        "kaynak" to kaynak,
    ).also { m -> if (donusteTekrar != null) m["donusteTekrar"] = donusteTekrar }

    companion object {
        const val KAYNAK_OMR = "omr"
        const val KAYNAK_KULLANICI = "kullanici"

        fun fromMap(m: Map<String, Any?>?): Form? {
            if (m == null) return null
            fun ints(k: String) = (m[k] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() }?.toSet() ?: emptySet()
            fun int(k: String) = (m[k] as? Number)?.toInt()
            val dolap = (m["dolaplar"] as? List<*>)?.mapNotNull { p -> (p as? List<*>)?.let { (it[0] as Number).toInt() to (it[1] as Number).toInt() } }?.toMap() ?: emptyMap()
            return Form(ints("tekrarBas"), ints("tekrarSon"), dolap, int("segno"), int("coda"), int("codayaGit"), int("ds"), int("dc"), int("fine"), m["kaynak"] as? String ?: KAYNAK_OMR, m["donusteTekrar"] as? Boolean)
        }
    }
}

/**
 * Form metninin kalıpları. Yer tutucular Android biçimindedir (%1$s, %2$s); varsayılanlar çekirdek içi kullanım ve
 * testler içindir, arayüz kendi metin kaynağından verir.
 */
class FormMetinleri(
    val tekrarYok: String = "Tekrar yok",
    /** %1$s ölçü aralığı, %2$s kaç kez. */
    val kez: String = "%1\$s → %2\$s kez",
    /** %1$s dolap numarası, %2$s ölçü(ler). */
    val dolap: String = "dolap %1\$s: %2\$s",
    val ds: String = "D.S. (%1\$s)",
    val dc: String = "D.C. (%1\$s)",
    /** %1$s "Coda'ya git" ölçüsü, %2$s Coda'nın ilk ölçüsü. */
    val alCoda: String = " al Coda (%1\$s → %2\$s)",
    val alFine: String = " al Fine (%1\$s)",
    val donusteTekrarli: String = "dönüşte tekrarlar alınır",
    val ayirici: String = "; ",
) {
    companion object {
        fun doldur(kalip: String, vararg d: String): String {
            var r = kalip
            d.forEachIndexed { i, v -> r = r.replace("%${i + 1}\$s", v) }
            return r
        }
    }
}

/**
 * Eseri formuna göre çalınma sırasına açar (Görev 3 A): tekrarlanan ölçüler ve notaları kopyalanır, zaman art arda
 * dizilir. Ölçü etiketleri korunur (aynı ölçünün her geçişi aynı etiketi taşır); dönen eserin formu yoktur.
 * Formu yoksa ya da form tekrar içermiyorsa eser olduğu gibi döner. [donusteTekrar] verilmezse formdaki kullanıcı seçimi
 * (yoksa baskı kuralı) kullanılır; çalma ve puanlama bu varsayılanla açar.
 */
fun Score.formaGoreAc(donusteTekrar: Boolean = form?.donusteTekrar ?: false): Score {
    val f = form ?: return this
    if (f.bos) return this
    val sira = f.ac(measures.size, donusteTekrar)
    if (sira == (1..measures.size).toList()) return copy(form = null)
    val olcuNotalari = lines.associate { l -> l.id to l.notes.groupBy { it.measureIndex } }
    val yeniOlcu = ArrayList<Measure>()
    val yeniNota = lines.associate { it.id to ArrayList<Note>() }
    var t = measures.firstOrNull()?.startSec ?: 0.0
    var grupKayma = 0
    val grupAdim = (lines.flatMap { it.notes }.maxOfOrNull { it.chordGroup } ?: 0) + 1
    for ((k, mi) in sira.withIndex()) {
        val m = measures[mi - 1]
        val kayma = t - m.startSec
        yeniOlcu += m.copy(index = k + 1, startSec = t, endSec = m.endSec + kayma, beats = m.beats.map { it + kayma })
        for (l in lines) olcuNotalari.getValue(l.id)[mi]?.forEach { n ->
            yeniNota.getValue(l.id) += n.copy(startSec = n.startSec + kayma, measureIndex = k + 1, chordGroup = n.chordGroup + grupKayma)
        }
        grupKayma += grupAdim
        t = m.endSec + kayma
    }
    return copy(measures = yeniOlcu, lines = lines.map { it.copy(notes = yeniNota.getValue(it.id)) }, form = null)
}
