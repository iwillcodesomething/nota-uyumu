package com.notauyumu.core

/**
 * Görev 6 D2: koristin kayıtlı partisi ("Bas 1") ile eserdeki parti adları ("Bas", "Tenor, alt ses", "Bass II") arasında
 * en yakın eşleşme. Android ve web aynı kuralı kullanır (web: `partiEsle`).
 *
 * Tercih kodu: S1, S2, A1, A2, T1, T2, B1, B2 (ses ailesi + 1 ya da 2). "Bilmiyorum" bir kod değildir; çağıran taraf
 * eşleme yapmaz. Arayüz metni burada yok: kodların ekrandaki adları strings.xml ve metinler.ts'tedir.
 *
 * Kural (puan yüksek olan kazanır, eşitlikte eserdeki sıra):
 *  - aynı aile ve aynı numara ("Bas 1", "Bass I", "B1"; tek portede ikiye bölünmüş "Bas, üst ses"): 100
 *  - aynı aile, numarasız ("Bas"): 80
 *  - iki ailenin ortak portesinde üst ya da alt ses, aile o sese düşüyor ("Soprano Alto, alt ses" → Alto): 70
 *  - aynı aile, öbür numara ("Bas 2", ama "Bas 1" yok): 50
 *  - iki ailenin ortak portesi, ses belirtilmemiş ("Tenor Bas"): 30
 *  - bariton bas ailesinden sayılır, 10 puan eksikle; mezzosoprano alto ailesinden, 10 puan eksikle
 *  - başka aile: eşleşme yok. Hiçbir parti eşleşmezse null: kullanıcıya sorulur.
 */
object PartiTercihi {
    val SECENEKLER: List<String> = listOf("S1", "S2", "A1", "A2", "T1", "T2", "B1", "B2")

    fun gecerli(kod: String?): Boolean = kod in SECENEKLER

    /** [adlar] içinde [kod]'a en yakın partinin sırası; eşleşme yoksa null. */
    fun esle(kod: String, adlar: List<String>): Int? {
        if (!gecerli(kod)) return null
        val aile = kod[0]
        val no = kod[1].digitToInt()
        var enIyi: Int? = null
        var enIyiPuan = 0
        adlar.forEachIndexed { i, ad ->
            val p = puan(aile, no, cozumle(ad))
            if (p > enIyiPuan) { enIyiPuan = p; enIyi = i }
        }
        return enIyi
    }

    /** Bir parti adından çıkarılan bilgi: aileler (yazılış sırasıyla), numara (1/2), ortak portede üst/alt ses. */
    internal data class Cozum(val aileler: List<Char>, val eksik: Set<Char>, val no: Int?, val konum: Int?)

    private val AILE: Map<String, Char> = mapOf(
        "soprano" to 'S', "sopran" to 'S', "sop" to 'S', "s" to 'S', "soprani" to 'S',
        "alto" to 'A', "a" to 'A', "contralto" to 'A', "kontralto" to 'A', "alti" to 'A',
        "tenor" to 'T', "ten" to 'T', "t" to 'T', "tenore" to 'T', "tenori" to 'T',
        "bas" to 'B', "bass" to 'B', "basso" to 'B', "bassi" to 'B', "b" to 'B',
    )
    /** Yan aileler: bariton bas, mezzosoprano alto sayılır (puan eksik). */
    private val YAN: Map<String, Char> = mapOf(
        "bariton" to 'B', "baritone" to 'B', "baritono" to 'B', "bar" to 'B',
        "mezzo" to 'A', "mezzosoprano" to 'A', "mezzosopran" to 'A', "mez" to 'A',
    )
    private val SIRA = "SATB"

    internal fun cozumle(ad: String): Cozum {
        val kucuk = ad.replace('İ', 'i').replace('I', 'ı').lowercase()
            .replace('ı', 'i') // "Bass II" → "bass ıı" → "bass ii"; Türkçe ı/i farkı adlarda önemsiz
        // "S1", "B2", "T.1" gibi bitişik yazımlar ayrılır
        val ayrik = kucuk.replace(Regex("([a-zçğöşü])\\.?(\\d)"), "$1 $2")
        val kelimeler = ayrik.split(Regex("[^a-z0-9çğöşü]+")).filter { it.isNotEmpty() }
        val aileler = ArrayList<Char>()
        val eksik = HashSet<Char>()
        var no: Int? = null
        var konum: Int? = null
        kelimeler.forEachIndexed { i, k ->
            AILE[k]?.let { if (it !in aileler) aileler += it }
            YAN[k]?.let { if (it !in aileler) { aileler += it; eksik += it } }
            val sonraki = kelimeler.getOrNull(i + 1)
            when (k) {
                "1", "i" -> if (sonraki == "ses") konum = 1 else no = no ?: 1
                "2", "ii" -> if (sonraki == "ses") konum = 2 else no = no ?: 2
                "ust" , "üst" -> if (sonraki == "ses") konum = 1
                "alt" -> if (sonraki == "ses") konum = 2
            }
        }
        // Tek ailede "üst ses" / "1. ses" birinci, "alt ses" / "2. ses" ikinci partidir
        if (aileler.size == 1 && no == null && konum != null) { no = konum; konum = null }
        return Cozum(aileler.sortedBy { SIRA.indexOf(it) }, eksik, no, konum)
    }

    private fun puan(aile: Char, no: Int, c: Cozum): Int {
        if (aile !in c.aileler) return 0
        val eksi = if (aile in c.eksik) 10 else 0
        val p = when {
            c.aileler.size == 1 -> when (c.no) { no -> 100; null -> 80; else -> 50 }
            // Ortak porte: üst ses yukarıdaki aileye (S/A'da S), alt ses aşağıdakine düşer
            c.konum != null -> if (c.aileler[if (c.konum == 1) 0 else c.aileler.size - 1] == aile) 70 else 0
            else -> 30
        }
        return if (p == 0) 0 else p - eksi
    }
}
