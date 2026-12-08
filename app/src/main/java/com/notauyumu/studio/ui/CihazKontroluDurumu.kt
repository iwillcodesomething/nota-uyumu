package com.notauyumu.studio.ui

import com.notauyumu.studio.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.notauyumu.core.CihazKontrolu
import com.notauyumu.core.GecikmeOlcumu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Görev 7 §6.3: "Cihaz kontrolü" sihirbazının ölçüm kaynakları. Android'de [com.notauyumu.studio.audio.CihazOlcerAndroid];
 * testlerde sahte. Hepsi cihazda çalışır; ağ yok (R-1), kayıt saklanmaz.
 */
interface CihazOlcer {
    /** Cihaz adı, sistem sürümü, uygulama sürümü. */
    val cihaz: String
    val sistem: String
    val uygulama: String
    /** Mikrofondan [sn] saniye kayıt (tek kanal, [ornekleme] Hz); izin yoksa ya da açılamazsa null. */
    suspend fun kaydet(sn: Double): FloatArray?
    val ornekleme: Int
    /** Ayarlar'daki "Gecikmeyi ölç" ile aynı ölçüm (bipler çalma motoruyla). */
    suspend fun gecikme(): GecikmeOlcumu.Sonuc?
    /** Algılanan ses çıkışları (okunur adlar) ve kulaklık takılı mı. */
    fun cikislar(): Pair<List<String>, Boolean?>
    /** Çalma gecikmesi (ms): platformun zaman damgasından. */
    suspend fun dinleGecikmesi(): Double?
    /** Isınma Korali sayfasının nota okuması: süre (sn), tepe bellek (MB), nota sayısı. Eser kaydedilmez. */
    suspend fun omr(): Triple<Double, Double?, Int>?
    /** Ekranın bildirdiği yenileme hızı (Hz). */
    fun ekranHz(): Double?
}

/** Sihirbazın adımları; her adım bir kez başlatılır, "Atla" ile geçilebilir. */
enum class CihazAdim { GIRIS, SESSIZ, SESLI, GECIKME, CIKIS, DINLE, OMR, EKRAN, RAPOR }

/**
 * Görev 7 §6.3: tek akış. Sessiz bekle → bir nota söyle → hoparlör-mikrofon gecikmesi → çıkışlar ve kulaklık →
 * Dinle gecikmesi → (hazırlayan) nota okuma → ekran kaydırma → rapor. Sonuç [CihazKontrolu.Rapor]; JSON ve özet
 * kullanıcının paylaşımı için.
 */
class CihazKontroluDurumu(
    private val olcer: CihazOlcer,
    private val hazirlayan: Boolean,
    private val kapsam: CoroutineScope,
    private val tarih: () -> String,
    /** Metin kaynağı (strings.xml): yapılamayan adımın nedeni rapora ve ekrana bununla yazılır. */
    private val yazi: (Int) -> String,
) {
    var adim by mutableStateOf(CihazAdim.GIRIS); private set
    var calisiyor by mutableStateOf(false); private set
    /** Son adımın okunur sonucu (ekranda gösterilir). */
    var sonMetin by mutableStateOf<String?>(null); private set
    /** Önceki adım yapılamadıysa nedeni (bir sonraki adımda gösterilir). */
    var uyari by mutableStateOf<String?>(null); private set
    var rapor by mutableStateOf(bos()); private set
    val atlanan = mutableStateListOf<String>()
    private var sessiz: FloatArray? = null
    private var is_: Job? = null

    val adimlar: List<CihazAdim> get() = CihazAdim.entries.filter { it != CihazAdim.OMR || hazirlayan }
    val sira: Int get() = adimlar.indexOf(adim)

    private fun bos() = CihazKontrolu.Rapor("android", olcer.cihaz, olcer.sistem, olcer.uygulama, tarih())

    private fun ilerle() {
        sonMetin = null
        uyari = null
        adim = adimlar.getOrElse(sira + 1) { CihazAdim.RAPOR }
        if (adim == CihazAdim.RAPOR) rapor = rapor.copy(atlanan = atlanan.toList(), tarih = tarih())
    }

    fun atla(neden: String) {
        if (calisiyor) return
        atlanan += "${adim.name.lowercase()}: $neden"
        ilerle()
    }

    fun sonraki() { if (!calisiyor) ilerle() }

    /** Bu adımın ölçümünü başlatır; bitince [sonMetin] dolar, kullanıcı "Sonraki" der. */
    fun baslat(metin: (CihazKontrolu.Rapor) -> String) {
        if (calisiyor) return
        if (adim == CihazAdim.GIRIS) { ilerle(); return }
        if (adim == CihazAdim.EKRAN || adim == CihazAdim.RAPOR) return
        calisiyor = true
        is_ = kapsam.launch {
            try {
                when (adim) {
                    CihazAdim.SESSIZ -> {
                        sessiz = olcer.kaydet(KAYIT_SN) ?: return@launch hata(yazi(R.string.cihaz_neden_mikrofon))
                    }
                    CihazAdim.SESLI -> {
                        val s = olcer.kaydet(KAYIT_SN) ?: return@launch hata(yazi(R.string.cihaz_neden_mikrofon))
                        rapor = rapor.copy(mikrofon = CihazKontrolu.seviye(sessiz ?: FloatArray(0), s, olcer.ornekleme))
                    }
                    CihazAdim.GECIKME -> {
                        val g = olcer.gecikme() ?: return@launch hata(yazi(R.string.cihaz_neden_bip))
                        rapor = rapor.copy(hoparlorMikrofonMs = g.gecikmeMs, duyulanBip = g.duyulanBip, toplamBip = GecikmeOlcumu.BIP_SAYISI)
                    }
                    CihazAdim.CIKIS -> {
                        val (c, k) = olcer.cikislar()
                        rapor = rapor.copy(cikislar = c, kulaklikVar = k)
                    }
                    CihazAdim.DINLE -> rapor = rapor.copy(dinleGecikmeMs = olcer.dinleGecikmesi() ?: return@launch hata(yazi(R.string.cihaz_neden_dinle)))
                    CihazAdim.OMR -> {
                        val (sn, mb, n) = olcer.omr() ?: return@launch hata(yazi(R.string.cihaz_neden_omr))
                        rapor = rapor.copy(omrSn = sn, omrTepeBellekMb = mb, omrNota = n)
                    }
                    else -> Unit
                }
                sonMetin = metin(rapor)
            } catch (x: Exception) {
                if (x is kotlinx.coroutines.CancellationException) throw x
                hata(x.message ?: x.javaClass.simpleName)
            } finally { calisiyor = false }
        }
    }

    /** Ekran adımı: kaydırma sırasında toplanan kare aralıkları (ms). */
    fun ekranSonucu(araliklarMs: List<Double>, metin: (CihazKontrolu.Rapor) -> String) {
        rapor = rapor.copy(ekranHz = olcer.ekranHz() ?: CihazKontrolu.yenilemeHizi(araliklarMs), akicilik = CihazKontrolu.akicilik(araliklarMs))
        sonMetin = metin(rapor)
    }

    private fun hata(neden: String) {
        atlanan += "${adim.name.lowercase()}: $neden"
        ilerle()
        uyari = neden
    }

    fun iptal() { is_?.cancel(); calisiyor = false }

    fun json(): String = CihazKontrolu.json(rapor)
    fun ozet(): String = CihazKontrolu.ozet(rapor)

    companion object { const val KAYIT_SN = 2.0 }
}
