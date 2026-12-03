package com.notauyumu.studio.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.notauyumu.core.PartiTercihi
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.data.PieceEntry

/**
 * Görev 6 D1–D2: korist ve hazırlayan modları, koristin partisi ve son çalışılan eser sırası. Hepsi cihazda,
 * "korist" adlı SharedPreferences dosyasında (eser kitaplığından ayrı; veri taşıma için: anahtarlar parti, hazirlayan,
 * son|<eser kimliği>).
 */
class KoristDurumu(app: Application) {
    private val sp = app.getSharedPreferences(DOSYA, Context.MODE_PRIVATE)

    /** Kayıtlı parti: S1…B2 (PartiTercihi.SECENEKLER) ya da [BILMIYORUM]; hiç sorulmadıysa null. */
    var parti by mutableStateOf(runCatching { sp.getString(PARTI, null) }.getOrNull()?.takeIf { it == BILMIYORUM || PartiTercihi.gecerli(it) })
        private set

    /** Hazırlayan modu (Ayarlar → "Eser hazırlayan benim"). Varsayılan korist modu: hazırlama araçları görünmez. */
    var hazirlayan by mutableStateOf(runCatching { sp.getBoolean(HAZIRLAYAN, false) }.getOrDefault(false))
        private set

    /** EK3 X0: Ayarlar → "Geliştirici yardımı". Açıkken sonuç ekranında "Bu sonuç yanlış" düğmesi görünür. */
    var gelistiriciYardimi by mutableStateOf(runCatching { sp.getBoolean(GELISTIRICI, false) }.getOrDefault(false))
        private set

    /** "Bu sonuç yanlış" düğmesi: hazırlayan modunda ya da geliştirici yardımı açıkken. */
    val hataDugmesiGorunur: Boolean get() = hataDugmesiGorunur(hazirlayan, gelistiriciYardimi)

    fun gelistiriciYardimiAyarla(v: Boolean) {
        gelistiriciYardimi = v
        sp.edit().putBoolean(GELISTIRICI, v).apply()
    }

    /** Son çalışma zamanları değişince artar (kitaplık sırası yeniden hesaplanır). */
    var surum by mutableIntStateOf(0)
        private set

    val partiSorulmadi: Boolean get() = parti == null

    fun partiKaydet(kod: String) {
        parti = kod
        sp.edit().putString(PARTI, kod).apply()
    }

    fun hazirlayanAyarla(v: Boolean) {
        hazirlayan = v
        sp.edit().putBoolean(HAZIRLAYAN, v).apply()
    }

    fun sonCalisma(id: String): Long = runCatching { sp.getLong(SON + id, 0L) }.getOrDefault(0L)

    fun calisildi(id: String) {
        sp.edit().putLong(SON + id, System.currentTimeMillis()).apply()
        surum++
    }

    /** Son çalışılan (ya da son eklenen) eser en üstte; örnek eser hiç çalışılmadıysa en altta. */
    fun sirala(entries: List<PieceEntry>): List<PieceEntry> =
        entries.sortedByDescending { maxOf(sonCalisma(it.id), it.addedAt) }

    /**
     * Eserin hangi partiyle açılacağı: bu eserde elle seçilen ([sonSecilen]) varsa o; yoksa kayıtlı partinin en yakın
     * eşleşmesi (çekirdek PartiTercihi, web ile aynı kural). [Acilis.sor]: eşleşme yok ve seçilecek birden çok parti var.
     */
    fun acilis(sesler: List<VoiceLine>, sonSecilen: String?): Acilis {
        sesler.firstOrNull { it.id == sonSecilen }?.let { return Acilis(it.id, false) }
        val k = parti ?: return Acilis(null, false)
        if (k == BILMIYORUM) return Acilis(null, false)
        val i = PartiTercihi.esle(k, sesler.map { it.name })
        return if (i != null) Acilis(sesler[i].id, false) else Acilis(null, sesler.size > 1)
    }

    data class Acilis(val lineId: String?, val sor: Boolean)

    companion object {
        const val DOSYA = "korist"
        const val BILMIYORUM = "?"
        private const val PARTI = "parti"
        private const val HAZIRLAYAN = "hazirlayan"
        private const val SON = "son|"
        private const val GELISTIRICI = "gelistirici"

        /** EK3 X0 görünürlük kuralı (web'de hazırlayan yok: yalnız geliştirici yardımı). */
        fun hataDugmesiGorunur(hazirlayan: Boolean, gelistiriciYardimi: Boolean): Boolean = hazirlayan || gelistiriciYardimi
        /** Ekrandaki sıra: Soprano 1 … Bas 2, sonra Bilmiyorum. */
        val SECENEKLER: List<String> = PartiTercihi.SECENEKLER + BILMIYORUM
    }
}

/** Eser ekranında sorulan parti sorusu: [GENEL] "Partin ne?" (hiç sorulmadı), [YOK] eserde kayıtlı parti yok. */
enum class PartiSorusu { GENEL, YOK }
