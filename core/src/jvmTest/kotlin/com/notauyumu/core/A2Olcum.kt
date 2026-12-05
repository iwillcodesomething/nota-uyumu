package com.notauyumu.core

/**
 * K-069: ölçüm testlerinin kör oktav ayarı (GercekPuanTest, KulliyatPuanTest, KulliyatX2Test). Varsayılan ürün ayarıdır
 * ([OktavKarari.URUN_KOR_OKTAV], [OktavKarari.URUN_KOR_EN_AZ_KARE]); önce/sonra karşılaştırması için:
 * - `A2_KOR_OKTAV=0`: eski davranış (kör adım kapalı, #46 ve öncesi),
 * - `A2_KOR_OKTAV=1`: açık (#65),
 * - `A2_KOR_KARE=<n>`: kör adımın kare eşiği (verilmezse ürün değeri 0; #65 `A2_KOR_KARE=0` ile koştu).
 */
object A2Olcum {
    data class Ayar(val korOktav: Boolean, val korEnAzKare: Int)

    fun ayar(env: (String) -> String? = System::getenv): Ayar = Ayar(
        korOktav = when (env("A2_KOR_OKTAV")) { "0" -> false; "1" -> true; else -> OktavKarari.URUN_KOR_OKTAV },
        korEnAzKare = env("A2_KOR_KARE")?.toIntOrNull() ?: OktavKarari.URUN_KOR_EN_AZ_KARE,
    )

    val AYAR: Ayar = ayar()

    /**
     * GercekPuanTest'in oktav kararı (OKTAV_ESIK, SINIR, A2_KOR_OKTAV, A2_KOR_KARE ortam değişkenleriyle). Tanı geri
     * çağrıları çıktıyı değiştirmez.
     */
    fun gercekPuanOktavKarari(
        line: VoiceLine, obur: List<Note>, kanit: (Double, Double) -> OktavKarari.NotaKaniti?,
        env: (String) -> String? = System::getenv,
        tani: ((Note, Int, Double, Double) -> Unit)? = null,
        sinirTani: ((Note, Double, Double, Double) -> Unit)? = null,
    ): OktavKarari {
        val a = ayar(env)
        return OktavKarari(line, obur, kanit, esik = env("OKTAV_ESIK")?.toDoubleOrNull() ?: 0.3, sinirDenetimi = env("SINIR") != "0",
            tani = tani, sinirTani = sinirTani, korOktav = a.korOktav, korEnAzKare = a.korEnAzKare,
            korSinif = BasAyar.ortamdan(env).korSinif) // bas üç yöntem 3 (BAS_SINIF; boş: kapalı)
    }
}
