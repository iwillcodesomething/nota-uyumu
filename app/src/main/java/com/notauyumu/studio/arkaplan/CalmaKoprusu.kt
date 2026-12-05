package com.notauyumu.studio.arkaplan

import kotlinx.coroutines.flow.MutableStateFlow

/** EK2 E4: Dinle oturumunun bildirim ve kilit ekranına görünen durumu. Süre eser zamanında (ms). */
data class CalmaDurumu(
    val baslik: String,
    val altBaslik: String,
    val caliyor: Boolean,
    val bitti: Boolean,
    val sureMs: Long,
    val olcu: Int,
    val tempoYuzde: Int,
)

/**
 * Dinle'yi bildirimden, kilit ekranından ve Bluetooth düğmelerinden yönetmenin yolu. Görünüm modeli uygular; servis
 * ([DinleServisi]) yalnız bu arayüzü çağırır. Bütün çağrılar ana iş parçacığında gelir.
 */
interface CalmaDenetimi {
    fun oynat()
    fun duraklat()
    /** Bir ölçü ileri (+1) ya da geri (-1); çalma o ölçünün başından sürer. */
    fun olcuAtla(fark: Int)
    /** Kilit ekranındaki ilerleme çubuğu: verilen eser zamanının ölçüsünden çalar. */
    fun konumaGit(ms: Long)
    /** Tempo yüzdesi (ör. 100, 90, 80, 70). */
    fun hizAyarla(yuzde: Int)
    /** Çalma şu an eser zamanında nerede (ms). */
    fun konumMs(): Long
    /** Uygulama son uygulamalardan kaydırıldı: çalma durur, kalınan yer saklanır. */
    fun kapat()
}

/** Görünüm modeli ile Dinle servisi arasındaki süreç içi köprü. */
object CalmaKoprusu {
    /** null: Dinle oturumu yok (servis kendini kapatır). */
    val durum = MutableStateFlow<CalmaDurumu?>(null)
    @Volatile var denetim: CalmaDenetimi? = null

    /** Bildirimdeki "Hız" düğmesinin sırayla geçtiği tempolar. */
    val HIZLAR = listOf(100, 90, 80, 70)

    fun sonrakiHiz(simdiki: Int): Int {
        val i = HIZLAR.indexOf(simdiki)
        return if (i < 0) HIZLAR.first() else HIZLAR[(i + 1) % HIZLAR.size]
    }

    /** Kilit ekranından gelen hız (0,5–1,0 kat) en yakın 5'lik tempo yüzdesine yuvarlanır. */
    fun hizdanYuzde(hiz: Float): Int = (Math.round(hiz * 100f / 5f) * 5).coerceIn(50, 100)
}
