package com.notauyumu.studio.audio

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * K-131: Söylerken hangi mikrofonun dinlendiği. Kulaklık bağlıyken Android kendiliğinden telefonun mikrofonunu kullanır;
 * Bluetooth kulaklığın mikrofonu ancak uygulama iletişim aygıtı olarak seçerse açılır. Kulaklığın gürültü önlemesi yalnız
 * kulağa gelen sesi temizler, telefonun mikrofonuna etkisi yoktur; telefon mikrofonu odadaki küçük sesleri de duyar.
 *
 * [kulaklikIste] açıkken: kablolu/USB kulaklık mikrofonu varsa kayıt ona yönlendirilir (ses yolu değişmez); Bluetooth
 * kulaklık mikrofonu varsa (Android 12+) iletişim aygıtı yapılır. Bilinen ödün: Bluetooth mikrofon açıkken kulaklık
 * telefon görüşmesi bağlantısına geçer, eşlik sesi dar bantlı (telefon görüşmesi kalitesinde) duyulur ve ses gecikmesi
 * değişebilir. Seçim olmazsa telefon mikrofonu kullanılır. Gerçekte kullanılan mikrofon kayıt başladıktan sonra
 * [AudioRecord.getRoutedDevice] ile okunur ([tur]).
 */
@android.annotation.SuppressLint("InlinedApi") // tür sabitleri derlemede gömülür; eski cihazda o tür hiç gelmez
class MikrofonYolu(private val am: AudioManager, private val kulaklikIste: Boolean) {
    enum class Tur { TELEFON, KABLOLU_KULAKLIK, BLUETOOTH_KULAKLIK }

    /** Kayıt başladıktan sonra gerçekte dinlenen mikrofon (başlamadan null). */
    @Volatile var tur: Tur? = null
        private set
    private var giris: AudioDeviceInfo? = null
    private var iletisimAcik = false

    /** Kayıttan önce: istenen kulaklık mikrofonunu bulur, Bluetooth ise iletişim aygıtı yapar. */
    fun hazirla() {
        if (!kulaklikIste) return
        val girisler = runCatching { am.getDevices(AudioManager.GET_DEVICES_INPUTS).toList() }.getOrDefault(emptyList())
        girisler.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }?.let { giris = it; return }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) bluetoothAc(girisler)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun bluetoothAc(girisler: List<AudioDeviceInfo>) {
        val bt = girisler.firstOrNull { btTuru(it.type) } ?: return
        val iletisim = runCatching { am.availableCommunicationDevices }.getOrDefault(emptyList()).firstOrNull { btTuru(it.type) } ?: return
        iletisimAcik = runCatching { am.setCommunicationDevice(iletisim) }.getOrDefault(false)
        if (iletisimAcik) giris = bt
    }

    /** Kayıt nesnesi kurulunca: tercih edilen giriş verilir (kurulmadan önce [hazirla]). */
    fun uygula(rec: AudioRecord) {
        giris?.let { d -> runCatching { rec.setPreferredDevice(d) } }
    }

    /** Kayıt başladıktan sonra: gerçekte dinlenen mikrofonun türü. */
    fun oku(rec: AudioRecord) {
        val d = runCatching { rec.routedDevice }.getOrNull() ?: giris
        tur = when {
            d == null -> Tur.TELEFON
            btTuru(d.type) -> Tur.BLUETOOTH_KULAKLIK
            d.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || d.type == AudioDeviceInfo.TYPE_USB_HEADSET -> Tur.KABLOLU_KULAKLIK
            else -> Tur.TELEFON
        }
    }

    /** Kayıt bitince: Bluetooth iletişim bağlantısı kapatılır (eşlik yeniden yüksek kaliteye döner). */
    fun birak() {
        if (iletisimAcik && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) bluetoothKapat()
        iletisimAcik = false
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun bluetoothKapat() { runCatching { am.clearCommunicationDevice() } }

    private fun btTuru(t: Int): Boolean =
        t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && t == AudioDeviceInfo.TYPE_BLE_HEADSET)
}
