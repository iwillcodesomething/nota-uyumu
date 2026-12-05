package com.notauyumu.studio.data

import android.content.Context
import com.notauyumu.core.siniflandirici.SesTuruSiniflandirici

/**
 * EK3 X2 (K-043): ses türü sınıflandırıcısının ağırlık dosyası (`assets/siniflandirici/mn04.bin`, ≈3,9 MB;
 * `scripts/mn04_disa_aktar.py` üretir). Çekirdek ([SesTuruSiniflandirici]) baytları alır; dosya uygulamanın içindedir,
 * ağ çağrısı yok (R-1). Ayrıştırma bir kez yapılır, nesne paylaşılır (durumsuz, iş parçacıkları arasında güvenli).
 */
object SiniflandiriciVarligi {
    const val YOL = "siniflandirici/mn04.bin"

    @Volatile private var onbellek: SesTuruSiniflandirici? = null

    fun agirlik(ctx: Context): ByteArray = ctx.assets.open(YOL).use { it.readBytes() }

    /** Paylaşılan sınıflandırıcı; ilk çağrıda dosya okunup ayrıştırılır (ana iş parçacığında çağırma). */
    fun siniflandirici(ctx: Context): SesTuruSiniflandirici =
        onbellek ?: synchronized(this) { onbellek ?: SesTuruSiniflandirici(agirlik(ctx.applicationContext)).also { onbellek = it } }
}
