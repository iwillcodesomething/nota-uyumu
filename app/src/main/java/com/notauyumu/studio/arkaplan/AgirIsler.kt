package com.notauyumu.studio.arkaplan

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.notauyumu.core.ScoreFormatException
import com.notauyumu.core.omr.GrayImage
import com.notauyumu.core.omr.OmrSymbol
import com.notauyumu.studio.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * EK2 E4: ağır işlerin genel altyapısı (K-043, K-044). Uygulama kapatılsa ya da süreç öldürülse de iş sürer; bitince
 * bildirim gelir. İş türleri ([Tur]) yalnız bir adım listesi ve adım işlevi verir: nota okuma ([OmrTuru]), kayıttan eser
 * ([KayitTuru]), referans kaydı eşleme ([EsleTuru]), parti kaydı ([PartiTuru]), Söyle sonrası puan ([SoyleTuru]), Koro
 * Paketi ([PaketTuru]). X4 (sesten nota çıkarma) yeni bir [Tur] olarak [kaydet] ile eklenir.
 *
 * - **Kuyruk:** bütün ağır işler tek benzersiz zincirde ([ZINCIR], APPEND_OR_REPLACE): aynı anda en fazla bir iş koşar,
 *   öbürleri sırayla bekler. İstisna (K-047 c): Söyle sonrası puan [ZINCIR_ONCELIKLI]'de koşar; öbür işler adım
 *   aralarında öncelikli iş bitene dek bekler, adımın içindeyse kesilip sonra kontrol noktasından sürer.
 * - **Ağ yok (R-1, M-E4.5):** iş tanımında ağ kısıtı yok ([kisitlar]: NetworkType.NOT_REQUIRED); işler ağ kullanmaz.
 * - **Ön plan:** iş `setForeground` ile bildirim gösterir; tür Android 15+ mediaProcessing, eskilerde dataSync.
 * - **Kontrol noktası (M-E4.4):** girdiler önce iş klasörüne kopyalanır (seçicinin verdiği geçici izin süreç ölünce
 *   biter). Her adım ara çıktısını iş klasörüne atomik yazar (geçici ad + rename), sonra `adim-<ad>.tamam` işaretini
 *   yazar. İş yeniden koşunca işaretli adımlar atlanır; en çok yarım kalan adım yeniden yapılır. Nota okumada adımın
 *   içinde de porte başına kontrol noktası var ([PorteOnbellegi]). Her adım `adimlar.log`a çalışma numarasıyla yazılır
 *   (testler yeniden yapılan işi sayar), bellek kullanımı `bellek.log`a (Bölüm D bütçesi).
 * - **İdempotent:** iş kimliği iş hazırlanırken sabitlenir; eser yazan işler eseri bu kimlikle yazar, sonuç tek kez
 *   oluşur. Sonuç `sonuc.json`a (hata `hata.json`a) yazılır; görünüm modeli gösterince klasör silinir.
 */
object AgirIsler {
    const val ZINCIR = "agir-isler"
    /** K-047 (c): Söyle sonrası puan öbür ağır işleri beklemez; kendi zincirinde koşar, öbür işler adım arasında ona yol verir. */
    const val ZINCIR_ONCELIKLI = "agir-isler-oncelikli"
    const val ETIKET = "agir-is"
    const val ETIKET_OMR = "omr"
    const val EK_IS = "is"

    /** Süreç içi ilerleme ve sonuç (görünüm modeli dinler). */
    data class Durum(val oran: Float, val etiket: String, val son: Son? = null)

    sealed class Son {
        /**
         * [eserId]: işin yazdığı ya da işlediği eser; [okunan]/[toplam]: nota okumada sayfa; [tempo]: PDF'ten okunan
         * tempo; [ek]: türe özgü küçük sonuç alanları (ör. parti kaydında özet metni, pakette dosya yolu).
         */
        data class Tamam(val eserId: String?, val okunan: Int = 0, val toplam: Int = 0, val tempo: Double? = null, val ek: Map<String, String> = emptyMap()) : Son()
        /** [kod]: iptal, bellek_baslayamadi, bellek_yetmedi, format, diger. */
        data class Hata(val kod: String, val ileti: String?) : Son()
    }

    /**
     * Bir ağır iş türü. Yeni tür (ör. X4 sesten nota çıkarma) bu arayüzü uygular ve [kaydet] ile eklenir; kuyruk, ön
     * plan bildirimi, kontrol noktası, iptal ve bitiş bildirimi altyapıdan gelir.
     */
    interface Tur {
        /** is.json'daki "tur" alanı ve iş kimliğinin öneki. */
        val ad: String
        /** Bildirim metinleri: "%1$s" iş başlığıdır. */
        val suruyorMetni: Int
        val bittiMetni: Int
        val olmadiMetni: Int
        /** Bu işin sırayla yapılacak adımları (iş bilgisine göre değişebilir; aynı iş için hep aynı liste). */
        fun adimlar(b: Baglam): List<String>
        /** Adımın ilerleme payı (toplama oranla). */
        fun agirlik(adim: String): Float = 1f
        /**
         * Adımı yapar; ara çıktısını [Baglam.yaz] ile iş klasörüne yazar. Önceki adımların çıktısını diskten okur (süreç
         * ölmüş olabilir). İlerleme [Baglam.ilerle] ile (0..1, adımın içinde) bildirilir; orada durdurulabilir.
         */
        fun adim(b: Baglam, adim: String)
        /** Bütün adımlar bitti: sonucu diskteki çıktılardan kurar (hafif; model ya da hesap yok). */
        fun sonuc(b: Baglam): Son.Tamam
        /** Türe özgü hata eşlemesi; null ise genel eşleme. */
        fun hata(b: Baglam, e: Throwable): Son.Hata? = null
        /** Genel hata iletisi ("diger"). */
        fun hataIletisi(ctx: Context, e: Throwable): String? = null
    }

    /** Bir işin koşusu: iş klasörü, bilgisi ve ilerleme bildirimi. */
    class Baglam internal constructor(
        val ctx: Context, val id: String, val klasor: File, val bilgi: JSONObject, val calisma: Int,
        private val bildir: (Float, String) -> Unit,
    ) {
        internal var bas = 0f
        internal var pay = 1f
        /** Bu adımda yazılan çıktılar (başka işe kopyalanabilsin diye adım işaretine yazılır). */
        internal val yazilanlar = LinkedHashSet<String>()
        /** Adımın içinde ilerleme (0..1); iş iptal edildiyse ya da sistem durdurduysa burada durur. */
        fun ilerle(oran: Float, etiket: String) = bildir(bas + pay * oran.coerceIn(0f, 1f), etiket)
        fun dosya(ad: String) = File(klasor, ad)
        /** İşe kopyalanmış [i]. girdi. */
        fun girdi(i: Int = 0) = File(klasor, "girdi-$i")
        fun yaz(ad: String, metin: String) { yazAtomik(dosya(ad), metin); yazilanlar += ad }
        fun yazAkis(ad: String, yaz: (DataOutputStream) -> Unit) { yazAtomikAkis(dosya(ad), yaz); yazilanlar += ad }
        fun oku(ad: String): String = dosya(ad).readText()
    }

    private val turler = ConcurrentHashMap<String, Tur>()

    /** Yeni iş türü ekler (X4 ve testler). */
    fun kaydet(t: Tur) { turler[t.ad] = t }
    fun tur(ad: String): Tur? = turler[ad]

    init { listOf(OmrTuru, KayitTuru, EsleTuru, PartiTuru, SoyleTuru, PaketTuru, AltKayitTuru, KontrolTuru).forEach(::kaydet) }

    val durumlar = MutableStateFlow<Map<String, Durum>>(emptyMap())
    private val iptalEdilenler = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * Bu süreçte bitmiş işlerin diske yazılmayan büyük sonuçları (ör. referans kaydı eşlemesinin özeti). Süreç ölürse
     * kaybolur; o zaman tür, sonucu diskteki kontrol noktalarından yeniden kurar.
     */
    val bellekSonuclari = ConcurrentHashMap<String, Any>()

    /** İş koşarken durduruldu ama kullanıcı iptal etmedi (sistem, süreç kapanışı): iş yeniden koşar. */
    class Kesildi : RuntimeException("kesildi")

    fun kok(ctx: Context) = File(ctx.filesDir, "agir-is")
    fun klasor(ctx: Context, id: String) = File(kok(ctx), id.filter { it.isLetterOrDigit() || it == '-' })

    /** R-1: ağ istenmez. Testler (M-E4.5) bu tanımı denetler. */
    fun kisitlar(): Constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build()

    /** İş türü kimliğin önekidir ("omr-…", "paket-…"). */
    fun turAdi(id: String): String = id.substringBefore('-')

    /** K-047 (c): Söyle sonrası puan kuyruğun önündedir. */
    fun oncelikli(id: String): Boolean = turAdi(id) == "soyle"

    /** İşin gireceği WorkManager zinciri. */
    fun zincir(id: String): String = if (oncelikli(id)) ZINCIR_ONCELIKLI else ZINCIR

    fun istek(id: String): OneTimeWorkRequest = OneTimeWorkRequestBuilder<OmrIsci>()
        .setInputData(workDataOf(EK_IS to id))
        .setConstraints(kisitlar())
        .addTag(ETIKET).addTag(turAdi(id)).addTag("is:$id")
        .build()

    /**
     * İşi hazırlar: girdileri iş klasörüne kopyalar, iş bilgisini yazar. Uzun sürebilir (dosya kopyası); ana iş
     * parçacığında çağrılmaz. [oncekiIs] verilirse onun tamamlanmış ortak adımları ([ortakAdimlar]) bu işe kopyalanır
     * (ör. parti kaydı sorusundan sonra kayıt yeniden çözümlenmez).
     */
    fun hazirla(
        ctx: Context, tur: String, baslik: String, uris: List<Uri>, ek: JSONObject = JSONObject(),
        id: String = "$tur-" + java.util.UUID.randomUUID(), oncekiIs: String? = null, ortakAdimlar: List<String> = emptyList(),
        dosyalar: (File) -> Unit = {},
    ): String {
        require(turler.containsKey(tur)) { tur }
        val d = klasor(ctx, id).apply { deleteRecursively(); mkdirs() }
        uris.forEachIndexed { i, u ->
            val hedef = File(d, "girdi-$i")
            val kaynak = u.path?.let(::File)?.takeIf { u.scheme == "file" && it.isFile }
            if (kaynak != null) kaynak.copyTo(hedef, overwrite = true)
            else (ctx.contentResolver.openInputStream(u) ?: throw ScoreFormatException(ctx.getString(R.string.dosya_acilamadi))).use { inp ->
                hedef.outputStream().use { inp.copyTo(it, 1 shl 16) }
            }
        }
        oncekiIs?.let { klasor(ctx, it) }?.takeIf { it.isDirectory }?.let { o ->
            for (a in ortakAdimlar) {
                val isaret = File(o, "adim-$a.tamam")
                if (!isaret.isFile) continue
                runCatching { JSONObject(isaret.readText()).optJSONArray("cikti") }.getOrNull()?.let { c ->
                    for (k in 0 until c.length()) File(o, c.getString(k)).takeIf { it.isFile }?.copyTo(File(d, c.getString(k)), overwrite = true)
                }
                isaret.copyTo(File(d, isaret.name), overwrite = true)
            }
        }
        dosyalar(d)
        yazAtomik(File(d, "is.json"), JSONObject(ek.toString()).put("tur", tur).put("baslik", baslik).put("girdi", uris.size).toString())
        return id
    }

    /** Nota okuma işi (PDF ya da fotoğraflar). */
    fun omrHazirla(ctx: Context, uris: List<Uri>, pdf: Boolean, baslik: String, id: String = "omr-" + java.util.UUID.randomUUID()): String =
        hazirla(ctx, OmrTuru.ad, baslik, uris, JSONObject().put("pdf", pdf), id)

    /** İşi kuyruğa koyar. WorkManager yoksa (testler) false döner; çağıran işi kendisi koşturur. */
    fun kuyrugaAl(ctx: Context, id: String): Boolean = runCatching {
        WorkManager.getInstance(ctx).enqueueUniqueWork(zincir(id), ExistingWorkPolicy.APPEND_OR_REPLACE, istek(id))
    }.isSuccess

    fun iptal(ctx: Context, id: String) {
        iptalEdilenler += id
        runCatching { WorkManager.getInstance(ctx).cancelAllWorkByTag("is:$id") }
        // Daha başlamamış (kuyrukta bekleyen) iş: işçi hiç koşmayacak, iptal burada tamamlanır
        if (durumlar.value[id] == null) {
            iptalEdilenler -= id
            temizle(ctx, id)
            yayinla(id, Durum(0f, "", Son.Hata("iptal", null)))
        }
    }

    /** Bitmiş işin sonucu (diskten); bitmemişse null. */
    fun sonuc(ctx: Context, id: String): Son? {
        val d = klasor(ctx, id)
        File(d, "sonuc.json").takeIf { it.isFile }?.let { f ->
            return runCatching { JSONObject(f.readText()).let { o ->
                val ek = o.optJSONObject("ek")?.let { e -> e.keys().asSequence().associateWith { e.getString(it) } }.orEmpty()
                Son.Tamam(o.optString("eser").ifEmpty { null }, o.optInt("okunan"), o.optInt("toplam"), o.optDouble("tempo").takeIf { !it.isNaN() }, ek)
            } }.getOrNull()
        }
        File(d, "hata.json").takeIf { it.isFile }?.let { f ->
            return runCatching { JSONObject(f.readText()).let { o -> Son.Hata(o.getString("kod"), o.optString("ileti").ifEmpty { null }) } }.getOrNull()
        }
        return null
    }

    /** Diskte duran işler: (kimlik, sonuç ya da null = sürüyor/bekliyor), eskiden yeniye. */
    fun isler(ctx: Context): List<Pair<String, Son?>> =
        kok(ctx).listFiles { f -> File(f, "is.json").isFile }.orEmpty().sortedBy { it.lastModified() }.map { it.name to sonuc(ctx, it.name) }

    fun bilgi(ctx: Context, id: String): JSONObject? = runCatching { JSONObject(File(klasor(ctx, id), "is.json").readText()) }.getOrNull()

    fun baslik(ctx: Context, id: String): String? = bilgi(ctx, id)?.optString("baslik")

    /** Sonuç gösterildi: iş klasörü (girdi kopyaları, kontrol noktaları) silinir. */
    fun temizle(ctx: Context, id: String) { klasor(ctx, id).deleteRecursively(); durumlar.update { it - id }; bellekSonuclari -= id }

    /** İş bitene kadar bekler; ilerleme [ilerleme]'ye gelir. Sonuç dosyası varsa hemen döner. */
    suspend fun bekle(ctx: Context, id: String, ilerleme: (Float, String) -> Unit): Son {
        sonuc(ctx, id)?.let { return it }
        var son: Son? = null
        durumlar.first { m ->
            val d = m[id]
            if (d != null) { ilerleme(d.oran, d.etiket); son = d.son }
            son != null || !klasor(ctx, id).exists()
        }
        return son ?: Son.Hata("iptal", null)
    }

    private fun yayinla(id: String, d: Durum) = durumlar.update { it + (id to d) }

    /** Tamamlanmış adımın işareti. */
    fun adimTamam(ctx: Context, id: String, adim: String) = File(klasor(ctx, id), "adim-$adim.tamam").isFile

    /**
     * İşin kendisi (WorkManager işçisi ya da WorkManager yoksa görünüm modeli çağırır). Adımları sırayla yapar,
     * tamamlanmış adımları atlar, sonucu diske yazar ve döner; sonuç zaten varsa yeniden koşmaz. [durdu] her ilerlemede
     * ve adımlar arasında sorulur: true ise iş durur (kullanıcı iptali ise klasör silinir, değilse [Kesildi] fırlatılır
     * ve iş sonra kaldığı adımdan sürer).
     */
    fun calistir(ctx: Context, id: String, durdu: () -> Boolean = { false }, bildir: (Float, String) -> Unit = { _, _ -> }): Son {
        sonuc(ctx, id)?.let { return it.also { s -> yayinla(id, Durum(1f, "", s)) } }
        val d = klasor(ctx, id)
        val bilgi = runCatching { JSONObject(File(d, "is.json").readText()) }.getOrNull() ?: return Son.Hata("diger", null)
        val tur = turler[bilgi.optString("tur")] ?: return Son.Hata("diger", null)
        val calisma = (runCatching { File(d, "calisma.txt").readText().trim().toInt() }.getOrDefault(0) + 1).also { File(d, "calisma.txt").writeText("$it") }
        fun dur() { if (id in iptalEdilenler || durdu()) throw Iptal() }
        // K-047 (c): adımın içinde de (en çok saniyede bir) öncelikli işe bakılır; varsa iş kesilir (Kesildi → WorkManager
        // yeniden dener) ve sonra kontrol noktasından sürer. Bellekte iki ağır model aynı anda tutulmaz.
        var sonSorgu = 0L
        fun yolVer() {
            if (oncelikli(id)) return
            val simdi = System.nanoTime()
            if (sonSorgu != 0L && simdi - sonSorgu < 1_000_000_000L) return
            sonSorgu = simdi
            if (oncelikliBekliyor(ctx)) throw Iptal()
        }
        val b = Baglam(ctx, id, d, bilgi, calisma) { f, etiket -> dur(); yolVer(); yayinla(id, Durum(f, etiket)); bildir(f, etiket) }
        val son: Son = try {
            val adimlar = tur.adimlar(b)
            val toplam = adimlar.sumOf { tur.agirlik(it).toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
            var onceki = 0f
            for (a in adimlar) {
                val w = tur.agirlik(a)
                b.bas = onceki / toplam; b.pay = w / toplam
                if (!File(d, "adim-$a.tamam").isFile) {
                    dur()
                    if (!oncelikli(id)) while (oncelikliBekliyor(ctx)) { dur(); Thread.sleep(300) }
                    b.yazilanlar.clear()
                    val rss0 = rssKb()
                    tur.adim(b, a)
                    val cikti = b.yazilanlar.toList()
                    runCatching { File(d, "adimlar.log").appendText("$calisma $a\n") }
                    runCatching { File(d, "bellek.log").appendText("$calisma $a rss_once_kb=$rss0 rss_sonra_kb=${rssKb()} tepe_kb=${tepeKb()}\n") }
                    yazAtomik(File(d, "adim-$a.tamam"), JSONObject().put("calisma", calisma).put("cikti", JSONArray(cikti)).toString())
                }
                onceki += w
            }
            dur()
            tur.sonuc(b)
        } catch (e: Iptal) {
            if (id in iptalEdilenler) { iptalEdilenler -= id; temizle(ctx, id); yayinla(id, Durum(0f, "", Son.Hata("iptal", null))); return Son.Hata("iptal", null) }
            throw Kesildi()
        } catch (e: Throwable) {
            tur.hata(b, e) ?: when (e) {
                is ScoreFormatException -> Son.Hata("format", e.message)
                is OutOfMemoryError -> Son.Hata("bellek_yetmedi", null)
                else -> Son.Hata("diger", com.notauyumu.studio.data.Depolama.ileti(ctx, e) ?: tur.hataIletisi(ctx, e))
            }
        }
        when (son) {
            is Son.Tamam -> yazAtomik(File(d, "sonuc.json"), JSONObject().apply {
                son.eserId?.let { put("eser", it) }
                put("okunan", son.okunan); put("toplam", son.toplam)
                son.tempo?.let { put("tempo", it) }
                if (son.ek.isNotEmpty()) put("ek", JSONObject(son.ek))
            }.toString())
            is Son.Hata -> yazAtomik(File(d, "hata.json"), JSONObject().put("kod", son.kod).put("ileti", son.ileti ?: "").toString())
        }
        yayinla(id, Durum(1f, "", son))
        return son
    }

    private class Iptal : RuntimeException("iptal")

    /**
     * K-047 (c): öncelikli zincirde (Söyle puanı) bekleyen ya da koşan iş var mı. Öbür işler adım aralarında buna bakar
     * ve varsa bekler; adımın içindeki ilerleme bildirimlerinde görürlerse kesilip ([Kesildi]) sonra kontrol noktasından
     * sürerler. Böylece aynı anda yine tek ağır iş koşar ve Söyle puanı uzun bir nota okumanın bitmesini beklemez.
     * WorkManager yoksa (testler) false.
     */
    internal var oncelikliBekliyor: (Context) -> Boolean = { ctx ->
        runCatching {
            WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(ZINCIR_ONCELIKLI).get().any { !it.state.isFinished }
        }.getOrDefault(false)
    }

    /** Sürecin o anki ve en yüksek yerleşik belleği (kB; /proc/self/status). Okunamazsa -1. */
    internal fun rssKb(): Long = durumSatiri("VmRSS:")
    internal fun tepeKb(): Long = durumSatiri("VmHWM:")
    private fun durumSatiri(ad: String): Long = runCatching {
        File("/proc/self/status").readLines().first { it.startsWith(ad) }.substringAfter(':').trim().substringBefore(' ').toLong()
    }.getOrDefault(-1L)

    internal fun yazAtomik(f: File, metin: String) = yazAtomikAkis(f) { it.write(metin.toByteArray()) }

    /** Geçici dosyaya yazar, diske indirir, sonra tek rename ile yerine koyar (süreç ölse de yarım dosya kalmaz). */
    internal fun yazAtomikAkis(f: File, yaz: (DataOutputStream) -> Unit) {
        f.parentFile?.mkdirs()
        val g = File(f.parentFile, f.name + ".gecici")
        java.io.FileOutputStream(g).use { fo ->
            val o = DataOutputStream(BufferedOutputStream(fo, 1 shl 16))
            yaz(o); o.flush(); fo.fd.sync()
        }
        if (!g.renameTo(f)) { f.delete(); g.renameTo(f) }
    }

    /** Bildirim (ilerleme). */
    fun bildirim(ctx: Context, id: String, oran: Float, etiket: String): android.app.Notification {
        val tur = turler[bilgi(ctx, id)?.optString("tur") ?: turAdi(id)] ?: OmrTuru
        return NotificationCompat.Builder(ctx, Bildirimler.KANAL_IS)
            .setSmallIcon(R.drawable.ic_bildirim_is)
            .setContentTitle(ctx.getString(tur.suruyorMetni, baslik(ctx, id) ?: ""))
            .setContentText(etiket)
            .setProgress(1000, (oran.coerceIn(0f, 1f) * 1000).toInt(), oran <= 0f)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(Bildirimler.uygulamayiAc(ctx, 4))
            .build()
    }

    /** Ön plan türü: Android 15+ mediaProcessing (uzun medya işleme), eskilerde dataSync. */
    fun onPlanTuru(sdk: Int = Build.VERSION.SDK_INT): Int = when {
        sdk >= 35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
        sdk >= 29 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        else -> 0
    }

    /** "İş bitti" bildiriminin metni; uygulama öndeyse ya da iş iptal edildiyse null (bildirim yok). */
    fun bittiMetni(ctx: Context, id: String, son: Son, onde: Boolean = OnPlan.onde): String? {
        if (onde) return null // uygulama açıksa sonuç ekranda görünür
        val tur = turler[bilgi(ctx, id)?.optString("tur") ?: turAdi(id)] ?: OmrTuru
        val baslik = baslik(ctx, id) ?: ""
        return when (son) {
            is Son.Tamam -> ctx.getString(tur.bittiMetni, baslik)
            is Son.Hata -> if (son.kod == "iptal") null else ctx.getString(tur.olmadiMetni, baslik)
        }
    }

    fun bittiBildirimi(ctx: Context, id: String, son: Son) {
        val metin = bittiMetni(ctx, id, son) ?: return
        val b = NotificationCompat.Builder(ctx, Bildirimler.KANAL_IS_BITTI)
            .setSmallIcon(R.drawable.ic_bildirim_is)
            .setContentTitle(metin)
            .setContentText(ctx.getString(R.string.agir_is_ac))
            .setAutoCancel(true)
            // Bildirime dokununca uygulama açılır ve bu işin sonucuna gider (eser, sonuç ekranı, paylaşım)
            .setContentIntent(Bildirimler.uygulamayiAc(ctx, 5, isId = id))
            .build()
        // Android 13+: bildirim izni verilmediyse bildirim gösterilmez (iş yine biter, sonuç uygulama açılınca görünür)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        try { NotificationManagerCompat.from(ctx).notify(Bildirimler.NO_IS_BITTI, b) } catch (_: SecurityException) { }
    }
}

/**
 * Okunan portelerin kontrol noktası. Anahtar porte görüntüsünün özetidir: aynı sayfa aynı hazırlıktan geçince aynı
 * görüntü çıkar, okuma sonucu da aynıdır (model belirlenimci). Her model okuması `okumalar.log`a çalışma numarasıyla
 * yazılır (cihaz testi yeniden yapılan işi sayar, M-E4.4).
 */
class PorteOnbellegi(private val klasor: File, private val calisma: Int) {
    init { klasor.mkdirs() }

    fun oku(g: GrayImage, hesapla: (GrayImage) -> List<OmrSymbol>): List<OmrSymbol> {
        val k = anahtar(g)
        val f = File(klasor, "$k.json")
        if (f.isFile) runCatching { return coz(f.readText()) }
        val s = hesapla(g)
        AgirIsler.yazAtomik(f, JSONArray(s.map { JSONArray(listOf(it.rhythm, it.pitch, it.lift, it.position, it.articulation, it.slur)) }).toString())
        runCatching { File(klasor.parentFile, "okumalar.log").appendText("$calisma $k\n") }
        return s
    }

    companion object {
        fun anahtar(g: GrayImage): String {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(java.nio.ByteBuffer.allocate(8).putInt(g.width).putInt(g.height).array())
            md.update(g.pixels)
            return md.digest().joinToString("") { "%02x".format(it) }.take(32)
        }

        fun coz(s: String): List<OmrSymbol> {
            val a = JSONArray(s)
            return (0 until a.length()).map { i -> a.getJSONArray(i).let { o -> OmrSymbol(o.getString(0), o.getString(1), o.getString(2), o.getString(3), o.getString(4), o.getString(5)) } }
        }
    }
}

/**
 * WorkManager işçisi: ağır işi (türü ne olursa olsun) koşturur, ön plan bildirimini günceller, bitince bildirir. Adı
 * tarihsel (ilk tür nota okumaydı); kuyrukta bekleyen eski işler bu adla kayıtlı olduğu için değiştirilmez.
 */
class OmrIsci(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    private var sonBildirim = 0L

    private fun bilgi(oran: Float, etiket: String): ForegroundInfo {
        Bildirimler.kanallariKur(applicationContext)
        val id = inputData.getString(AgirIsler.EK_IS).orEmpty()
        val n = AgirIsler.bildirim(applicationContext, id, oran, etiket)
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(Bildirimler.NO_IS, n, AgirIsler.onPlanTuru()) else ForegroundInfo(Bildirimler.NO_IS, n)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = bilgi(0f, applicationContext.getString(R.string.asama_basliyor))

    override suspend fun doWork(): Result {
        val id = inputData.getString(AgirIsler.EK_IS) ?: return Result.failure()
        if (!File(AgirIsler.klasor(applicationContext, id), "is.json").isFile) return Result.success() // iptal edilmiş ya da gösterilmiş
        // Arka plandan başlayan yeniden denemede (süreç ölümünden sonra) ön plan izni olmayabilir; iş yine sürer
        runCatching { setForeground(getForegroundInfo()) }
        return try {
            val son = withContext(Dispatchers.Default) {
                // iptal: WorkManager durdurması ya da eşyordam iptali (her ilerleme bildiriminde sorulur; motor içi de)
                AgirIsler.calistir(applicationContext, id, durdu = { isStopped || !isActive }) { f, etiket ->
                    val simdi = SystemClock.elapsedRealtime()
                    if (simdi - sonBildirim > 1000) { sonBildirim = simdi; runCatching { setForegroundAsync(bilgi(f, etiket)) } }
                }
            }
            AgirIsler.bittiBildirimi(applicationContext, id, son)
            Result.success()
        } catch (e: AgirIsler.Kesildi) {
            Result.retry()
        }
    }
}
