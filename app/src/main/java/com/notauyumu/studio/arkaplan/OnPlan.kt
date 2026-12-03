package com.notauyumu.studio.arkaplan

/**
 * EK2 E4: uygulama şu an önde mi (bir etkinlik görünür durumda). Mikrofon servisi yalnız uygulama öndeyken başlatılır
 * (Android 14+ kuralı ve R-4): kullanıcı Söyle'ye bastığında uygulama zaten öndedir. [com.notauyumu.studio.MainActivity]
 * onStart/onStop'ta günceller.
 */
object OnPlan {
    @Volatile var onde: Boolean = false
}
