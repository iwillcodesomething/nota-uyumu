package com.notauyumu.core

import kotlin.math.round

/**
 * K-082 O (ön-kayıt docs/olcumler/k082-O-onkayit.md): Söyle sonucunda oktav kararı kaynaklı haksız kırmızıyı azaltan
 * adayların bayrakları. K-087 (kesin iyileşme kuralı): [URUN] = O1 `k3`; O2, O3 kapalı. [KAPALI] iken [OktavKarari] çıktısı bit bit eskisiyle aynı.
 * Hiçbiri yazılı perdeye bakmaz (Y-1): karar ölçümlerin kendi kümelerinden, kestiricinin güveninden ve Basic Pitch'ten.
 */
data class OktavAyar(
    /**
     * O1 (kör adımı sıkılaştırma): kör oktav adımının kare eşiği ([OktavKarari.korEnAzKare] yerine). Ürün 0 (bölünme
     * aranmaz, her notada sorulur); ≥ 2 ise kareler yalnız ölçümlerin KENDİSİ iki oktava bölünmüşse taşınır. null: ürün.
     */
    val korBolunme: Int? = null,
    /**
     * O3 (kanıt çelişkisinde gri): ölçümler bölünmemişken ([korBolunme] ?: 2 kareden az öbür oktavda) Basic Pitch öbür
     * oktavı [OktavKarari.korOran] kat güçlü görüyorsa kareler taşınmaz, güvenilmez (gri) olur. Bölünmüşse eskisi gibi taşınır.
     */
    val korCeliskiGri: Boolean = false,
    /** Başvuru satırı (aday değil): kör adım kapalı (K-069 öncesi). */
    val korKapali: Boolean = false,
    /**
     * O2 (nota içi güven ağırlıklı çoğunluk): notanın yazılı zaman aralığındaki sesli karelerin güven ağırlıklı ortancasından
     * ≥ [cogunlukCent] uzak kareler, toplam güvenleri çoğunluk kümesinin toplam güveninin bu katını aşmıyorsa "ses yok" olur
     * (perde silinir). Kestiricinin güveni ([OktavKarari.guven]) verilmediyse hiçbir şey yapmaz. null: kapalı.
     */
    val cogunluk: Double? = null,
    /** O2: azınlık karelerinin ortalama güveni bundan büyükse dokunulmaz (null: şart yok). */
    val cogunlukGuven: Double? = null,
    val cogunlukCent: Double = 600.0,
) {
    val ad: String get() = listOfNotNull(
        korBolunme?.takeIf { !korCeliskiGri }?.let { "k$it" }, if (korCeliskiGri) "g${korBolunme ?: OktavKarari.KOR_EN_AZ_KARE}" else null,
        "korkapali".takeIf { korKapali },
        cogunluk?.let { "c${round(it * 100).toInt()}" + (cogunlukGuven?.let { g -> "g${round(g * 100).toInt()}" } ?: "") },
    ).joinToString("+").ifEmpty { "kapali" }

    companion object {
        val KAPALI = OktavAyar()

        /** TEK ayar yeri (Android, web ve ölçüm aynı değeri okur). */
        /** K-087 kesin iyileşme kuralı: O1 (`k3`, kör adım yalnız ölçüm bölünmüşse) varsayılan (k082-O-sonuc). */
        val URUN: OktavAyar = OktavAyar(korBolunme = 3)

        /**
         * "+" ile birleşen adlar: `k<n>` (O1), `g<n>` (O3), `c<oran%>` ya da `c<oran%>g<güven%>` (O2), `korkapali` (başvuru).
         * Ör. "k2", "c100g70", "k2+c50".
         */
        fun ayristir(ad: String?): OktavAyar {
            if (ad.isNullOrBlank() || ad == "kapali") return KAPALI
            var a = KAPALI
            for (p in ad.split('+')) a = when {
                p == "korkapali" -> a.copy(korKapali = true)
                p.startsWith("k") -> a.copy(korBolunme = p.drop(1).toInt())
                p.startsWith("g") -> a.copy(korCeliskiGri = true, korBolunme = p.drop(1).toInt())
                p.startsWith("c") -> p.drop(1).split('g').let { l -> a.copy(cogunluk = l[0].toInt() / 100.0, cogunlukGuven = l.getOrNull(1)?.let { it.toInt() / 100.0 }) }
                else -> error("OktavAyar: $p")
            }
            return a
        }

        /**
         * O2'nin güven kaynağı: [sw]'nin eser zamanı [t]'ye en yakın karesinin güveni. [eserdenKayda]: eser zamanı → kayıt
         * zamanı (sn); kayıt eser zamanıyla başlıyorsa özdeşlik.
         */
        fun guvenIslevi(sw: SwiftF0Sonuc, eserdenKayda: (Double) -> Double = { it }): (Double) -> Double? = { t ->
            if (sw.size == 0) null else sw.guven[round(eserdenKayda(t) / SwiftF0.KARE_SN).toInt().coerceIn(0, sw.size - 1)]
        }
    }
}
