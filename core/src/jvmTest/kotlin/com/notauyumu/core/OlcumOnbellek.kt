package com.notauyumu.core

import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.BasicPitchCalistirici
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer

/**
 * Ölçüm hızlandırma önbelleği (ANA-TALIMAT-v5 §5a). Ağır ölçüm testlerinin (GercekPuanTest, TempoGercekTest,
 * X5TeshisTest) tekrarlanan pahalı ara adımlarını (SwiftF0, Basic Pitch, perde izi; ürün zincirinin içindeki SwiftF0 ve oktav kanıtı da) girdi özetine göre diske yazar:
 * anahtar = sha256(ses örnekleri + sr) + kod sürümü ([Onbellek]: aşamanın kaynak dosyalarının özeti) + ayar.
 *
 * - Yalnız `OLCUM_ONBELLEK=1` ile açılır; varsayılan kapalı (kapalıyken [al] doğrudan hesaplar, diske dokunmaz).
 * - Bit-aynı kilidi: kodlayıcılar kayıpsızdır (float/double ham bitleri); OlcumOnbellekTest önbellekli ve önbelleksiz
 *   sonucun bit bit aynı olduğunu sentetik sesle denetler. (ActivationStore 8 bite nicemler, bu yüzden kullanılmaz.)
 * - Disk sınırı: `OLCUM_ONBELLEK_GB` (varsayılan 8). Aşım ya da boş alan < 2 GB olunca önce eski kod sürümlerinin
 *   klasörleri silinir; yine de sığmazsa yazma atlanır. Yazma hatası (disk dolu dahil) yutulur: ölçüm yarıda kalmaz.
 * - Kök: `ONBELLEK_DIZIN` ya da testdata-ozel/onbellek (git dışı).
 */
class OlcumOnbellek(
    val acik: Boolean,
    val kok: File,
    private val surum: (String) -> String,
    private val limitBayt: Long = 8L shl 30,
    private val enAzBosBayt: Long = 2L shl 30,
) {
    // Sayaçlar iş parçacığı güvenli (külliyat ölçümü kayıtları paralel koşar)
    private val isabetSay = java.util.concurrent.atomic.AtomicInteger()
    private val iskaSay = java.util.concurrent.atomic.AtomicInteger()
    val isabet: Int get() = isabetSay.get()
    val iska: Int get() = iskaSay.get()

    /** Ham bayt önbelleği: aşama, girdi özeti ve ayar için; yoksa [hesapla] çalışır ve yazılır. */
    fun al(asama: String, girdiSha: String, ayar: String = "", hesapla: () -> ByteArray): ByteArray {
        if (!acik) return hesapla()
        val o = Onbellek(kok, asama, surum(asama))
        val f = o.dosya(girdiSha, ayar, "bin")
        if (f.exists()) {
            runCatching { f.readBytes() }.getOrNull()?.let { isabetSay.incrementAndGet(); return it }
        }
        iskaSay.incrementAndGet()
        val v = hesapla()
        yaz(o, f, v)
        return v
    }

    private fun yaz(o: Onbellek, f: File, v: ByteArray) {
        try {
            if (boyut(kok) + v.size > limitBayt || kok.apply { mkdirs() }.usableSpace < enAzBosBayt + v.size) {
                eskiSurumleriSil(o)
                if (boyut(kok) + v.size > limitBayt || kok.usableSpace < enAzBosBayt + v.size) return
            }
            f.parentFile.mkdirs()
            // geçici ad süreç VE iş parçacığına özel: aynı anahtarı yazan iki iş parçacığı birbirinin dosyasını kesmez
            val gecici = File(f.path + "." + ProcessHandle.current().pid() + "-" + Thread.currentThread().id + ".yeni")
            gecici.writeBytes(v)
            if (!gecici.renameTo(f)) { f.writeBytes(v); gecici.delete() }
        } catch (_: java.io.IOException) {
            // disk dolu ya da yarışma: ölçüm sürer, yalnız önbelleğe yazılmaz
        }
    }

    /** Bu aşamanın bugünkü sürümü dışındaki sürüm klasörlerini siler. */
    private fun eskiSurumleriSil(o: Onbellek) {
        File(kok, o.asama).listFiles()?.filter { it.isDirectory && it.name != o.kodSurumu }?.forEach { it.deleteRecursively() }
    }

    private fun boyut(d: File): Long = if (!d.exists()) 0L else d.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    // ------------------------------------------------------------------------------------------ türler

    fun swiftF0(x: FloatArray, sr: Int, fmin: Double = SwiftF0.FMIN, fmax: Double = SwiftF0.FMAX, hesapla: () -> SwiftF0Sonuc): SwiftF0Sonuc {
        if (!acik) return hesapla()
        val b = al("swiftf0", sesSha(x, sr), "fmin=$fmin;fmax=$fmax") { swiftKodla(hesapla()) }
        return swiftCoz(b)
    }

    fun basicPitch(x: FloatArray, hesapla: () -> BasicPitch.Activations): BasicPitch.Activations {
        if (!acik) return hesapla()
        return aktCoz(al("basicpitch", sesSha(x, 22050), "akt-ham") { aktKodla(hesapla()) })
    }

    /**
     * Ürün zincirinin İÇİNDEKİ SwiftF0 için enjeksiyon ([SoyleSonrasiOlcum.olc] / `zincir` / `kapi`, `swiftF0 =`): "swiftf0"
     * aşaması, [swiftF0] ile aynı anahtar (ölçüm testinin doğrudan SwiftF0'ıyla paylaşılır). Kapalıyken ürünün kestiricisi.
     */
    val perdeKestirici: PerdeKestirici
        get() = if (!acik) PerdeKestirici.SWIFTF0 else PerdeKestirici { x, sr -> swiftF0(x, sr) { PerdeKestirici.SWIFTF0.kestir(x, sr) } }

    /**
     * [com.notauyumu.core.transcribe.OktavKanitlayici]'nın Basic Pitch'i (`calistirici =`): "oktavkanit" aşaması, anahtar
     * dilimin sha256'sı; ham bit (nicemleme yok). [model] ürünün nmp.onnx'i olmalı (aşamanın kod sürümü onu kapsar; sahte
     * modelle yalnız geçici kökte). Kapalıyken ürünün yolu ([BasicPitch.run]).
     */
    fun basicPitchCalistirici(model: BasicPitch.Model): BasicPitchCalistirici {
        val urun = BasicPitchCalistirici.model(model)
        if (!acik) return urun
        return BasicPitchCalistirici { x -> aktCoz(al("oktavkanit", sesSha(x, BasicPitch.SAMPLE_RATE), "akt-ham") { aktKodla(urun.calistir(x)) }) }
    }

    /** Perde izi gibi bütün çekirdeğe bağlı sonuçlar: [ayar] ölçerin bütün ayarlarını (ortam değişkenleri dahil) taşımalı. */
    fun perdeIzi(x: FloatArray, sr: Int, ayar: String, hesapla: () -> List<PitchSample>): List<PitchSample> {
        if (!acik) return hesapla()
        return izCoz(al("cekirdek", sesSha(x, sr), "perde-izi;$ayar") { izKodla(hesapla()) })
    }

    companion object {
        /** Ortam değişkenlerinden varsayılan örnek; kod sürümü aşama başına bir kez hesaplanır (kaynak özetleri). */
        val varsayilan: OlcumOnbellek by lazy {
            if (System.getenv("OLCUM_ONBELLEK") != "1") return@lazy OlcumOnbellek(false, File("."), { "" })  // kapalı: depo köküne bile bakılmaz
            val depo = Onbellek.depoKoku()
            val kok = System.getenv("ONBELLEK_DIZIN")?.let(::File) ?: File(File(depo, "testdata-ozel").canonicalFile, "onbellek")
            val gb = System.getenv("OLCUM_ONBELLEK_GB")?.toDoubleOrNull() ?: 8.0
            val onbellekSurum = HashMap<String, String>()
            OlcumOnbellek(System.getenv("OLCUM_ONBELLEK") == "1", kok, { a -> synchronized(onbellekSurum) { onbellekSurum.getOrPut(a) { Onbellek.varsayilan(a, depo).kodSurumu } } }, (gb * (1L shl 30)).toLong())
        }

        fun sesSha(x: FloatArray, sr: Int): String {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            md.update("sr=$sr;n=${x.size}\n".toByteArray())
            val bb = ByteBuffer.allocate(1 shl 16)
            var i = 0
            while (i < x.size) {
                bb.clear(); val n = minOf(x.size - i, bb.capacity() / 4)
                for (j in 0 until n) bb.putFloat(x[i + j])
                md.update(bb.array(), 0, n * 4); i += n
            }
            return Onbellek.hex(md.digest())
        }

        private inline fun yazBayt(f: (DataOutputStream) -> Unit): ByteArray = ByteArrayOutputStream().also { DataOutputStream(it).use(f) }.toByteArray()
        private fun DataOutputStream.dizi(a: DoubleArray) { writeInt(a.size); a.forEach { writeLong(java.lang.Double.doubleToRawLongBits(it)) } }
        private fun DataInputStream.dizi(): DoubleArray = DoubleArray(readInt()) { java.lang.Double.longBitsToDouble(readLong()) }
        private fun DataOutputStream.matris(m: Array<FloatArray>) { writeInt(m.size); m.forEach { r -> writeInt(r.size); r.forEach { writeInt(java.lang.Float.floatToRawIntBits(it)) } } }
        private fun DataInputStream.matris(): Array<FloatArray> = Array(readInt()) { FloatArray(readInt()).also { r -> for (k in r.indices) r[k] = java.lang.Float.intBitsToFloat(readInt()) } }

        fun swiftKodla(r: SwiftF0Sonuc): ByteArray = yazBayt { o -> o.dizi(r.zamanSn); o.dizi(r.hz); o.dizi(r.guven); o.dizi(r.duzeyDb); o.writeDouble(r.sesliEsik) }
        fun swiftCoz(b: ByteArray): SwiftF0Sonuc = DataInputStream(ByteArrayInputStream(b)).use { i -> SwiftF0Sonuc(i.dizi(), i.dizi(), i.dizi(), i.dizi(), i.readDouble()) }

        fun aktKodla(a: BasicPitch.Activations): ByteArray = yazBayt { o -> o.writeInt(a.nFrames); o.matris(a.note); o.matris(a.onset) }
        fun aktCoz(b: ByteArray): BasicPitch.Activations = DataInputStream(ByteArrayInputStream(b)).use { i -> val n = i.readInt(); BasicPitch.Activations(n, i.matris(), i.matris()) }

        fun izKodla(r: List<PitchSample>): ByteArray = yazBayt { o ->
            o.writeInt(r.size)
            r.forEach { p -> o.writeLong(java.lang.Double.doubleToRawLongBits(p.timeSec)); o.writeBoolean(p.midi != null); o.writeLong(java.lang.Double.doubleToRawLongBits(p.midi ?: 0.0)); o.writeBoolean(p.guvenilir); o.writeBoolean(p.kapandi) }
        }
        fun izCoz(b: ByteArray): List<PitchSample> = DataInputStream(ByteArrayInputStream(b)).use { i ->
            List(i.readInt()) { val t = java.lang.Double.longBitsToDouble(i.readLong()); val var0 = i.readBoolean(); val m = java.lang.Double.longBitsToDouble(i.readLong()); PitchSample(t, if (var0) m else null, i.readBoolean(), i.readBoolean()) }
        }
    }
}
