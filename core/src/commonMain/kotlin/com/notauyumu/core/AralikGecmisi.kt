package com.notauyumu.core

/**
 * V12: "Zor aralıkları çalış"ta koristin her aralıktaki geçmişi (deneme ve "Buldun" sayısı). Liste zorlanılan aralıkla
 * başlar: zorluk = (bulunamayan + 1) / (deneme + 2) (hiç denenmemiş aralık 0,5; hep bulunan aşağı iner). Eşit zorlukta
 * [ZorAraliklar] sırası korunur. Yalnız cihazda saklanır (düz metin: "ilk>ikinci:deneme:bulunan;…").
 */
class AralikGecmisi private constructor(private val kayit: LinkedHashMap<Pair<Int, Int>, IntArray>) {
    constructor() : this(LinkedHashMap())

    fun ekle(ilk: Int, ikinci: Int, buldun: Boolean) {
        val k = kayit.getOrPut(ilk to ikinci) { IntArray(2) }
        k[0] = (k[0] + 1).coerceAtMost(EN_COK); if (buldun) k[1] = (k[1] + 1).coerceAtMost(k[0])
    }

    fun deneme(ilk: Int, ikinci: Int): Int = kayit[ilk to ikinci]?.get(0) ?: 0
    fun bulunan(ilk: Int, ikinci: Int): Int = kayit[ilk to ikinci]?.get(1) ?: 0

    fun zorluk(ilk: Int, ikinci: Int): Double {
        val d = deneme(ilk, ikinci); val b = bulunan(ilk, ikinci)
        return (d - b + 1).toDouble() / (d + 2)
    }

    fun sirala(araliklar: List<ZorAraliklar.Aralik>): List<ZorAraliklar.Aralik> =
        araliklar.sortedByDescending { zorluk(it.ilk.midi, it.ikinci.midi) }

    fun yaz(): String = kayit.entries.joinToString(";") { (k, v) -> "${k.first}>${k.second}:${v[0]}:${v[1]}" }

    companion object {
        /** Bir aralığın sayacı en çok bu kadar (eski denemeler sonsuz ağırlık kazanmasın). */
        const val EN_COK = 50

        /** Bozuk ya da boş metin boş geçmiş verir; tanınmayan parça atlanır. */
        fun oku(s: String?): AralikGecmisi {
            val m = LinkedHashMap<Pair<Int, Int>, IntArray>()
            if (s.isNullOrBlank()) return AralikGecmisi(m)
            for (p in s.split(';')) {
                val a = p.split(':'); if (a.size != 3) continue
                val iki = a[0].split('>'); if (iki.size != 2) continue
                val ilk = iki[0].toIntOrNull() ?: continue; val ikinci = iki[1].toIntOrNull() ?: continue
                val d = a[1].toIntOrNull() ?: continue; val b = a[2].toIntOrNull() ?: continue
                if (ilk !in 0..127 || ikinci !in 0..127 || d < 0 || b < 0) continue
                val dd = d.coerceAtMost(EN_COK)
                m[ilk to ikinci] = intArrayOf(dd, b.coerceAtMost(dd))
            }
            return AralikGecmisi(m)
        }
    }
}
