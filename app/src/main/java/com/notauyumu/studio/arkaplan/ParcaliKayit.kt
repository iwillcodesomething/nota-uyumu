package com.notauyumu.studio.arkaplan

import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * EK2 E4 (Söyle): oturumun bilgisi. Süreç ölürse "yarım kalan çalışma" bu bilgiyle yeniden puanlanır.
 * [from]/[until] ölçeklenmiş (tempolu) eser zamanında saniyedir.
 */
data class YarimOturum(
    val eserId: String,
    val eserAdi: String,
    val lineId: String,
    val partiAdi: String,
    val tempoYuzde: Int,
    val ilkOlcu: Int,
    val sonOlcu: Int,
    val from: Double,
    val until: Double,
    val toleransCent: Int,
    val oktavAffi: Boolean,
    val esliksiz: Boolean,
    val baslangic: Long,
) {
    fun json(): String = JSONObject()
        .put("eserId", eserId).put("eserAdi", eserAdi).put("lineId", lineId).put("partiAdi", partiAdi)
        .put("tempoYuzde", tempoYuzde).put("ilkOlcu", ilkOlcu).put("sonOlcu", sonOlcu).put("from", from).put("until", until)
        .put("toleransCent", toleransCent).put("oktavAffi", oktavAffi).put("esliksiz", esliksiz).put("baslangic", baslangic)
        .toString()

    companion object {
        fun coz(s: String): YarimOturum? = runCatching {
            val o = JSONObject(s)
            YarimOturum(o.getString("eserId"), o.optString("eserAdi"), o.getString("lineId"), o.optString("partiAdi"), o.getInt("tempoYuzde"),
                o.getInt("ilkOlcu"), o.getInt("sonOlcu"), o.getDouble("from"), o.getDouble("until"), o.getInt("toleransCent"),
                o.optBoolean("oktavAffi"), o.optBoolean("esliksiz"), o.optLong("baslangic"))
        }.getOrNull()
    }
}

/**
 * EK2 E4 (Söyle): mikrofondan gelen (22,05 kHz, analiz hızında) ses parça parça diske yazılır. Her parça
 * [PARCA_SN] saniyelik bloklar toplanınca ayrı dosyaya önce geçici adla yazılır, sonra tek `rename` ile yerine konur;
 * böylece süreç ne zaman ölürse ölsün, tamamlanmış her parça bozulmadan okunur (en çok son, yazılmakta olan parça
 * kaybolur; M-E4.2'deki ≤ 1 blok toleransı). Her bloğun eser zamanı da saklanır: yeniden puanlama canlıdakiyle aynı
 * zaman çizgisinde yapılır.
 *
 * Ses yalnız uygulamanın kendi klasöründe durur ve cihazdan çıkmaz (R-1). Oturum olağan biçimde bitince (sonuç ekranı,
 * vazgeçme) klasör silinir; yalnız süreç ölümü ya da uygulamanın kapatılmasında "yarım kalan çalışma" olarak kalır ve
 * kullanıcı görünce ya da silince gider.
 *
 * [ekle] mikrofon iş parçacığından çağrılır; diske yazma ayrı tek iş parçacığında yapılır (ses iş parçacığı beklemez).
 */
class ParcaliKayit(val klasor: File, oturum: YarimOturum, private val sr: Int, private val blokBoyu: Int) {
    private val yazici = Executors.newSingleThreadExecutor { r -> Thread(r, "nu-parca").apply { priority = Thread.NORM_PRIORITY - 1 } }
    private val blokParca = maxOf(1, Math.round(PARCA_SN * sr / blokBoyu).toInt())
    private var ornekler = ShortArray(blokParca * blokBoyu)
    private var zamanlar = DoubleArray(blokParca)
    private var dolu = 0
    private var parcaNo = 0
    @Volatile var kapandi = false; private set

    init {
        klasor.mkdirs()
        atomikYaz(File(klasor, OTURUM), oturum.json().toByteArray())
    }

    /** [blok]: [blokBoyu] örnek (-1..1); [tSon]: bloğun son örneğinin eser zamanı (sn). */
    @Synchronized fun ekle(blok: FloatArray, tSon: Double) {
        if (kapandi || blok.size != blokBoyu) return
        val o = dolu * blokBoyu
        for (i in 0 until blokBoyu) ornekler[o + i] = (blok[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        zamanlar[dolu] = tSon
        dolu++
        if (dolu == blokParca) bosalt()
    }

    private fun bosalt() {
        if (dolu == 0) return
        val s = ornekler.copyOf(dolu * blokBoyu); val z = zamanlar.copyOf(dolu); val no = parcaNo++
        dolu = 0
        runCatching { yazici.execute { parcaYaz(File(klasor, "parca-%05d.pcm".format(no)), sr, blokBoyu, z, s) } }
    }

    /** Oturum bitti ya da durduruldu: elde kalan son blokları da yazar ve yazmanın bitmesini bekler. */
    @Synchronized fun kapat() {
        if (kapandi) return
        bosalt()
        kapandi = true
        yazici.shutdown()
        runCatching { yazici.awaitTermination(3, TimeUnit.SECONDS) }
    }

    /** Okunan kayıt: bloklar sırayla, her birinin eser zamanıyla. */
    class Okunan(val oturum: YarimOturum, val sr: Int, val blokBoyu: Int, val bloklar: List<Pair<FloatArray, Double>>) {
        val sureSn: Double get() = bloklar.size.toDouble() * blokBoyu / sr
    }

    companion object {
        const val PARCA_SN = 5.0
        const val OTURUM = "oturum.json"
        private const val SIHIR = 0x4E555032 // "NUP2"

        /** Yarım kalan kayıtların durduğu klasör. */
        fun kok(dosyalar: File) = File(dosyalar, "yarim-kayit")

        private fun atomikYaz(f: File, veri: ByteArray) {
            val gecici = File(f.parentFile, f.name + ".gecici")
            gecici.outputStream().use { it.write(veri); it.fd.sync() }
            if (!gecici.renameTo(f)) { f.delete(); gecici.renameTo(f) }
        }

        internal fun parcaYaz(f: File, sr: Int, blokBoyu: Int, zamanlar: DoubleArray, ornekler: ShortArray) {
            val gecici = File(f.parentFile, f.name + ".gecici")
            java.io.FileOutputStream(gecici).use { fo ->
                val d = DataOutputStream(java.io.BufferedOutputStream(fo, 1 shl 16))
                d.writeInt(SIHIR); d.writeInt(sr); d.writeInt(blokBoyu); d.writeInt(zamanlar.size)
                zamanlar.forEach { d.writeDouble(it) }
                ornekler.forEach { d.writeShort(it.toInt()) }
                d.flush()
                fo.fd.sync()
            }
            gecici.renameTo(f)
        }

        /** Klasördeki kaydı okur; geçici (yarım yazılmış) ya da bozuk parçalar atlanır. Oturum bilgisi yoksa null. */
        fun oku(klasor: File): Okunan? {
            val oturum = File(klasor, OTURUM).takeIf { it.isFile }?.let { YarimOturum.coz(it.readText()) } ?: return null
            var sr = 22050; var blokBoyu = 512
            val bloklar = ArrayList<Pair<FloatArray, Double>>()
            klasor.listFiles { f -> f.name.startsWith("parca-") && f.name.endsWith(".pcm") }.orEmpty().sortedBy { it.name }.forEach { f ->
                runCatching {
                    DataInputStream(f.inputStream().buffered(1 shl 16)).use { d ->
                        require(d.readInt() == SIHIR)
                        val r = d.readInt(); val b = d.readInt(); val n = d.readInt()
                        require(r in 8000..96000 && b in 1..65536 && n in 1..100000)
                        val z = DoubleArray(n) { d.readDouble() }
                        val parca = List(n) { i -> FloatArray(b) { d.readShort() / 32767f } to z[i] }
                        sr = r; blokBoyu = b
                        bloklar += parca
                    }
                }
            }
            return Okunan(oturum, sr, blokBoyu, bloklar)
        }

        /** Yarım kalan kayıtlar (en yenisi önce). */
        fun yarimKalanlar(dosyalar: File): List<File> =
            kok(dosyalar).listFiles { f -> f.isDirectory && File(f, OTURUM).isFile }.orEmpty().sortedByDescending { it.name }

        fun sil(klasor: File) { klasor.deleteRecursively() }
    }
}
