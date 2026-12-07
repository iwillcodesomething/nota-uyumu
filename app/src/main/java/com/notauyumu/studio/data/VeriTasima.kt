package com.notauyumu.studio.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Kayıtlı verinin biçim sürümü ve taşıma (GOREV-6 D5). Veri `SharedPreferences("library")` ve `files/scores/` altındadır;
 * biçim sürümü `veriSurumu` anahtarında tutulur.
 *
 * - Sürüm 2 (v2.x, anahtar yok): eser listesi `pieces` (JSON dizi), en iyi sonuçlar `best` (JSON nesne, `eser|parti`),
 *   ayarlar düz anahtarlar (`tolerans4`, `octave2`, ...), `bpm|eser`, `lastLine|eser`.
 * - Sürüm 3 (v3.0): aynı anahtarlar, ayrıca `veriSurumu = 3`. Taşıma eski ve artık okunmayan anahtarları siler
 *   (`tolerance`, `octave`: Görev 4 ve K-018'den önce) ve okunamayan JSON'u açılışta çökme yerine onarır.
 * - Sürüm 4 (v4.2, Görev 7 §6.1): ayrıca ilerleme geçmişi `gecmis` (JSON nesne, `eser|parti` → son 10 deneme;
 *   biçim [com.notauyumu.core.IlerlemeGecmisi]). Taşıma boş geçmiş yazar; okunamayan geçmiş varsa boşaltır ve ham
 *   metni `gecmis_bozuk_yedek`'e koyar. Eski sonuçlar (`best`) aynen kalır; geçmişe uydurma deneme eklenmez.
 *
 * Taşıma hiçbir eseri, sonucu ya da ayarı silmez. Bilinmeyen (daha yeni) bir sürümle karşılaşırsa veriye dokunmaz:
 * eski bir APK yeni sürümün verisini bozmasın.
 */
object VeriTasima {
    const val SURUM = 4
    const val GECMIS = "gecmis"
    const val ANAHTAR = "veriSurumu"
    /** Sürüm 2'de yazılan ama artık okunmayan anahtarlar. */
    private val ESKI_ANAHTARLAR = listOf("tolerance", "octave")

    data class Sonuc(val onceki: Int, val sonraki: Int, val onarilan: List<String>)

    /** Kitaplık açılırken bir kez çağrılır; ucuzdur (tek okuma) ve tekrar çağrılabilir. */
    fun tasi(ctx: Context): Sonuc = tasi(ctx.getSharedPreferences("library", Context.MODE_PRIVATE))

    fun surum(p: SharedPreferences): Int = when {
        p.contains(ANAHTAR) -> p.getInt(ANAHTAR, SURUM)
        // Anahtar yok: hiç veri yoksa yeni kurulum, varsa v2.x
        p.all.isEmpty() -> 0
        else -> 2
    }

    fun tasi(p: SharedPreferences): Sonuc {
        val onceki = surum(p)
        if (onceki >= SURUM) return Sonuc(onceki, onceki, emptyList())
        val e = p.edit()
        val onarilan = ArrayList<String>()
        if (onceki in 1..2) {
            ESKI_ANAHTARLAR.filter { p.contains(it) }.forEach { e.remove(it) }
            onarDizi(p, "pieces")?.let { (yeni, ham) -> e.putString("pieces", yeni).putString("pieces_bozuk_yedek", ham); onarilan += "pieces" }
            onarNesne(p, "best")?.let { (yeni, ham) -> e.putString("best", yeni).putString("best_bozuk_yedek", ham); onarilan += "best" }
        }
        if (onceki in 0..3) {
            val ham = p.getString(GECMIS, null)
            if (ham == null) e.putString(GECMIS, "{}")
            else if (!com.notauyumu.core.IlerlemeGecmisi.gecerli(ham)) { e.putString(GECMIS, "{}").putString("gecmis_bozuk_yedek", ham); onarilan += GECMIS }
        }
        e.putInt(ANAHTAR, SURUM).commit()
        return Sonuc(onceki, SURUM, onarilan)
    }

    /**
     * Eser listesi okunamıyorsa okunabilen eserleri kurtarır (yeni metin, eski ham metin); sağlamsa null.
     * Eksik alanlı eser kaydı da atılır (eserin dosyaları diskte kalır, paket yeniden açılınca geri gelir).
     */
    private fun onarDizi(p: SharedPreferences, k: String): Pair<String, String>? {
        val ham = p.getString(k, null) ?: return null
        val arr = runCatching { JSONArray(ham) }.getOrNull()
        if (arr != null && (0 until arr.length()).all { gecerliEser(arr.opt(it)) }) return null
        val out = JSONArray()
        if (arr != null) for (i in 0 until arr.length()) arr.opt(i).takeIf(::gecerliEser)?.let { out.put(it) }
        else Regex("""\{[^{}]*\}""").findAll(ham).forEach { m -> runCatching { JSONObject(m.value) }.getOrNull()?.takeIf(::gecerliEser)?.let { out.put(it) } }
        return out.toString() to ham
    }

    private fun gecerliEser(o: Any?): Boolean =
        o is JSONObject && o.optString("id").isNotEmpty() && o.has("title") && runCatching { o.getLong("addedAt") }.isSuccess

    private fun onarNesne(p: SharedPreferences, k: String): Pair<String, String>? {
        val ham = p.getString(k, null) ?: return null
        if (runCatching { JSONObject(ham) }.isSuccess) return null
        return "{}" to ham
    }
}
