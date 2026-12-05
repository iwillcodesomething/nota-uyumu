package com.notauyumu.core.kulliyat

import com.notauyumu.core.Measure
import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.paket.Json
import com.notauyumu.core.paket.ScoreCodec
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Görev 7 Ek 1 §2: test külliyatına (scripts/kulliyat_uret.py) erişim. Külliyat testdata-ozel/kulliyat altındadır
 * (repoya girmez); KULLIYAT_DIZIN ile değiştirilebilir. Küme KULLIYAT_KUME (dev | test | duman) ile seçilir.
 * Sonuçlar <kök>/sonuc/<küme>/<ölçüt>.json dosyalarına yazılır; scripts/kulliyat_olc.py toplar.
 */
object KulliyatVeri {
    // EK3 X2 yöntem 3: SwiftF0 sesli eşiği yalnız ölçümde değiştirilir (X2_SESLI_ESIK); sonuç adı "-sesli<e>" eki alır
    init { System.getenv("X2_SESLI_ESIK")?.toDoubleOrNull()?.let { com.notauyumu.core.SwiftF0.SESLI_ESIK = it } }

    fun kok(): File? = (System.getenv("KULLIYAT_DIZIN")?.let(::File)
        ?: listOf(File("../testdata-ozel/kulliyat"), File("testdata-ozel/kulliyat")).firstOrNull { it.isDirectory })?.takeIf { it.isDirectory }

    /** Ağır ölçümler yalnız KULLIYAT=1 ile (ölçüm kuyruğu); normal test koşusunda atlanır. */
    fun etkin(): Boolean = System.getenv("KULLIYAT") == "1"

    fun kume(): String = System.getenv("KULLIYAT_KUME") ?: "dev"

    /** Kümenin parça klasörleri (ad sırasıyla); KULLIYAT_SINIR ile ilk N parça. */
    fun parcalar(kok: File, kume: String = kume()): List<File> {
        val l = File(kok, kume).listFiles { f -> f.isDirectory && File(f, "nota.json").exists() }?.sortedBy { it.name } ?: emptyList()
        // K-043 c: KULLIYAT_YARI=tek|cift → yalnız tek/çift sıralı parçalar (x2_kapi_egit.py X2_YARI ile aynı ad sırası;
        // x2.json'u olan parçalar arasında). Dışarıda bırakma ölçümü için.
        val yari = System.getenv("KULLIYAT_YARI")
        val y = if (yari == "tek" || yari == "cift") l.filter { File(it, "ses/x2/x2.json").exists() }.let { x -> x.filterIndexed { i, _ -> i % 2 == (if (yari == "cift") 0 else 1) } } else l
        val n = System.getenv("KULLIYAT_SINIR")?.toIntOrNull() ?: return y
        return y.take(n)
    }

    /** Commit edilen duman alt kümesi (core/src/jvmTest/resources/kulliyat-duman). */
    fun duman(): List<File> = listOf(File("src/jvmTest/resources/kulliyat-duman"), File("core/src/jvmTest/resources/kulliyat-duman"))
        .firstOrNull { it.isDirectory }?.listFiles { f -> f.isDirectory }?.sortedBy { it.name } ?: emptyList()

    @Suppress("UNCHECKED_CAST")
    fun json(f: File): Map<String, Any?> = Json.parse(f.readText()) as Map<String, Any?>

    fun skor(parca: File): Score = ScoreCodec.decode(File(parca, "nota.json").readText())

    /** 16 bit tek kanallı WAV (üreticinin yazdığı biçim) → float. */
    fun wav(f: File): FloatArray {
        val b = f.readBytes()
        var i = 12
        while (i + 8 <= b.size) {
            val ad = String(b, i, 4, Charsets.US_ASCII)
            val n = ByteBuffer.wrap(b, i + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (ad == "data") {
                val sb = ByteBuffer.wrap(b, i + 8, minOf(n, b.size - i - 8)).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                return FloatArray(sb.remaining()) { sb.get(it) / 32768f }
            }
            i += 8 + n + (n and 1)
        }
        error("WAV veri bölümü yok: $f")
    }

    /**
     * Çalınma sırasına açılmış eser, kaydın tempo haritasına (etiket.json → tempo_haritasi: [yazılı sn, çalınan sn])
     * taşınır: uygulamada korist eşlikle birlikte söylediğinde eser zamanı bilinir; şarkıcının nota başı sapması
     * (etiketteki "bas") bunun üstüne gelen kendi hatasıdır.
     */
    fun planli(score: Score, etiket: Map<String, Any?>): Score {
        @Suppress("UNCHECKED_CAST")
        val h = (etiket["tempo_haritasi"] as List<List<Number>>).map { it[0].toDouble() to it[1].toDouble() }
        fun w(t: Double): Double {
            if (t <= h.first().first) return h.first().second + (t - h.first().first)
            if (t >= h.last().first) return h.last().second + (t - h.last().first)
            var lo = 0; var hi = h.size - 1
            while (hi - lo > 1) { val m = (lo + hi) / 2; if (h[m].first <= t) lo = m else hi = m }
            val (a0, b0) = h[lo]; val (a1, b1) = h[hi]
            return b0 + (b1 - b0) * (t - a0) / (a1 - a0)
        }
        val acik = score.formaGoreAc()
        return acik.copy(
            measures = acik.measures.map { m -> m.copy(startSec = w(m.startSec), endSec = w(m.endSec), beats = m.beats.map(::w)) },
            lines = acik.lines.map { l -> l.copy(notes = l.notes.map { n -> val s = w(n.startSec); n.copy(startSec = s, durationSec = w(n.endSec) - s) }) },
        )
    }

    /** EK3 X2.3: PERDE_KAYNAGI=swiftf0 ise ölçer SwiftF0 ile çalışır ve sonuç adı "-swiftf0" ekiyle yazılır (önce/sonra). */
    /** K-065: bas aralığı çapraz doğrulaması (BAS_CAPRAZ=<cent>; boş: kapalı); sonuç adı "-bc<cent>" eki alır. */
    fun basCapraz(): Double? = System.getenv("BAS_CAPRAZ")?.toDoubleOrNull()

    fun perdeKaynagi(): com.notauyumu.core.PerdeKaynagi =
        if (System.getenv("PERDE_KAYNAGI") == "swiftf0") com.notauyumu.core.PerdeKaynagi.SWIFTF0 else com.notauyumu.core.PerdeKaynagi.YIN

    /**
     * EK3 X2 (K-043 b–c): X2_KAPI=mn04 ise ölçer hedefe bakmayan [SiniflandiriciKapi]'yı (ürün kodu, saf Kotlin mn04 +
     * lojistik) kullanır ve sonuç adı "-kapi" ekiyle yazılır (PERDE_KAYNAGI ekiyle birleşir: x2-swiftf0-kapi.json).
     */
    fun kapiAdi(): String? = when (val k = System.getenv("X2_KAPI")) {
        null, "", "yok" -> null
        "mn04" -> k
        else -> error("X2_KAPI bilinmiyor: $k (mn04 ya da boş)")
    }

    /** [ses] ([sr] Hz) kaydı için kare kapısı; X2_KAPI yoksa null (eski davranış). */
    fun kapi(ses: FloatArray, sr: Int): com.notauyumu.core.KareKapisi? {
        if (kapiAdi() == null) return null
        val kural = kapiKurali() ?: return SiniflandiriciKapi.olustur(ses, sr)
        val p = SiniflandiriciKapi.siniflandirici.pencerePuanlari(ses, sr, SiniflandiriciKapi.lojistik)
        val esik = System.getenv("X2_KAPI_ESIK")?.toDouble() ?: p.esik
        return com.notauyumu.core.siniflandirici.DiziKapisi.olustur(p, com.notauyumu.core.SwiftF0.detect(ses, sr), kural, esik,
            System.getenv("X2_KAPI_GUVEN_PAY")?.toDouble() ?: 1.0, ifade = x5.f)
    }

    /** K-045 karar kuralı (X2_KAPI_KURAL: pencere | yarim | dizi | dizi_guven); yoksa prototipin pencere kuralı. */
    fun kapiKurali(): com.notauyumu.core.siniflandirici.KapiKurali? = when (val k = System.getenv("X2_KAPI_KURAL")) {
        null, "" -> null
        "pencere" -> com.notauyumu.core.siniflandirici.KapiKurali.PENCERE
        "yarim" -> com.notauyumu.core.siniflandirici.KapiKurali.YARIM_SANIYE
        "dizi" -> com.notauyumu.core.siniflandirici.KapiKurali.DIZI
        "dizi_guven" -> com.notauyumu.core.siniflandirici.KapiKurali.DIZI_GUVEN
        else -> error("X2_KAPI_KURAL bilinmiyor: $k")
    }

    fun sonucYaz(kok: File, kume: String, ad: String, veri: Map<String, Any?>) {
        val d = File(kok, "sonuc/$kume").apply { mkdirs() }
        val ek = (if (perdeKaynagi() == com.notauyumu.core.PerdeKaynagi.SWIFTF0) "-swiftf0" else "") + (if (kapiAdi() != null) "-kapi" else "") +
            (if (kapiAdi() != null && System.getenv("X2_KAPI_AGIRLIK") != null) "-yariegitim" else "") +
            (if (kapiAdi() != null) System.getenv("X2_KAPI_KURAL")?.takeIf { it.isNotEmpty() }?.let { "-$it" } ?: "" else "") +
            (System.getenv("KULLIYAT_YARI")?.takeIf { it == "tek" || it == "cift" }?.let { "-yari$it" } ?: "") +
            (System.getenv("X2_SESLI_ESIK")?.takeIf { it.isNotEmpty() }?.let { "-sesli$it" } ?: "") +
            // EK3 X2 yöntem 4: ağırlık dosyası adda yok; aynı ayarlı iki ağırlığın sonucu birbirini ezmesin (X2_ETIKET=y4 → "-y4")
            (System.getenv("X2_ETIKET")?.takeIf { it.matches(Regex("[A-Za-z0-9_.]+")) }?.let { "-$it" } ?: "") +
            (if (x5 == com.notauyumu.core.X5Yontem()) "" else "-x5" + x5.ad.substringBefore(' ').replace(",", "").replace("yok", "") +
                (if (x5.konturDogru != com.notauyumu.core.Scorer.KONTUR_DOGRU_CENT || x5.konturHata != com.notauyumu.core.Scorer.KONTUR_HATA_CENT) "-k${x5.konturDogru.toInt()}_${x5.konturHata.toInt()}" else "")) +
            (basCapraz()?.let { "-bc${it.toInt()}" } ?: "") + (a1Izgara()?.let { "-izgara$it" } ?: "") +
            com.notauyumu.core.BasAyar.ortamdan(System::getenv).ek
        File(d, "$ad$ek.json").writeText(Json.write(veri + ("perde_kaynagi" to perdeKaynagi().name) + ("kapi" to (kapiAdi() ?: "yok")) +
            ("kapi_agirlik" to (System.getenv("X2_KAPI_AGIRLIK") ?: "kaynak")) +
            ("kapi_kural" to (System.getenv("X2_KAPI_KURAL") ?: "pencere")) + ("kapi_esik" to System.getenv("X2_KAPI_ESIK")) + ("yari" to (System.getenv("KULLIYAT_YARI") ?: "hepsi")) +
            ("sesli_esik" to com.notauyumu.core.SwiftF0.SESLI_ESIK) + ("etiket" to System.getenv("X2_ETIKET")) + ("x5_yontem" to x5.ad)))
    }

    /** X5.2: yöntem bayrakları (X5_YONTEM=a,b,c,d,e; X5_KONTUR=dogru,hata); sonuç adı "-x5<harfler>" eki alır. */
    val x5: com.notauyumu.core.X5Yontem by lazy { com.notauyumu.core.X5Yontem.ayristir(System.getenv("X5_YONTEM"), System.getenv("X5_KONTUR")) }

    /** Puanlama ayarı: varsayılan + X5.2 bayrakları + A1 akort ızgarası (A1_IZGARA=<sn>); bayraksız [com.notauyumu.core.ScoringSettings] ile aynı. */
    fun puanAyari(): com.notauyumu.core.ScoringSettings = com.notauyumu.core.ScoringSettings(x5 = x5, akortIzgaraSn = a1Izgara() ?: 0.0)

    /** Görev 7 A1 (ön-kayıt a1-bas-onkayit.md): akort ızgarası penceresi (sn); null: kapalı. */
    fun a1Izgara(): Double? = System.getenv("A1_IZGARA")?.toDoubleOrNull()

    /**
     * Külliyat ölçeri (KulliyatPuanTest, KulliyatX2Test): [perdeKaynagi] ve [kapi] ile [com.notauyumu.core.HedefliOlcer]; X5.2 (a)
     * açıksa SwiftF0 16 ms ızgarası ve nota başı bükümü ([com.notauyumu.core.X5Sinir]), ürün Söyle sonrası yoluyla aynı.
     */
    fun olcer(x: FloatArray, sr: Int, line: com.notauyumu.core.VoiceLine, obur: List<com.notauyumu.core.Note>): com.notauyumu.core.HedefliOlcer {
        val kapi = kapi(x, sr)
        if (!x5.a) return com.notauyumu.core.HedefliOlcer(sr, line, obur, calanHarmonik = 6, kaynak = perdeKaynagi(), kapi = kapi, basCapraz = basCapraz(),
            bas = com.notauyumu.core.BasAyar.ortamdan(System::getenv))
        val sw = com.notauyumu.core.SwiftF0.detect(x, sr)
        val ez = com.notauyumu.core.X5Sinir.eserZamani(x, sr, line, sw, 0.0, null)
        return com.notauyumu.core.HedefliOlcer(sr, line, obur, calanHarmonik = 6, kaynak = com.notauyumu.core.PerdeKaynagi.SWIFTF0, kapi = kapi,
            eserZamani = ez, swiftF0 = sw, swiftIzgara = true)
    }

    /** K-043: külliyat ölçümünün iş parçacığı sayısı (KULLIYAT_IS; varsayılan çekirdek sayısı). */
    fun isSayisi(): Int = (System.getenv("KULLIYAT_IS")?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)

    /**
     * K-043: [liste]'nin ağır işini ([f], parça başına ölçüm) [isSayisi] iş parçacığında yapar; [tuket] sonuçları girdi
     * sırasıyla ve tek iş parçacığında alır. Sayaçlar ve çıktı sıralı koşudakiyle aynıdır. Bellek için en çok 2 × iş
     * sayısı sonuç bekler.
     */
    fun <A, B> paralelSirali(liste: List<A>, f: (A) -> B, tuket: (A, B) -> Unit) {
        val n = isSayisi()
        if (n == 1) { liste.forEach { tuket(it, f(it)) }; return }
        val havuz = java.util.concurrent.Executors.newFixedThreadPool(n)
        try {
            val bekleyen = ArrayDeque<Pair<A, java.util.concurrent.Future<B>>>()
            val it = liste.iterator()
            while (it.hasNext() || bekleyen.isNotEmpty()) {
                while (it.hasNext() && bekleyen.size < 2 * n) { val a = it.next(); bekleyen.addLast(a to havuz.submit(java.util.concurrent.Callable { f(a) })) }
                val (a, gelecek) = bekleyen.removeFirst()
                val sonuc = try { gelecek.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
                tuket(a, sonuc)
            }
        } finally { havuz.shutdownNow() }
    }

    /**
     * CI dilimleri (sentetik-olcum.yml): ağır ölçümün (parça başına perde zinciri) sonucu "ham" dosyaya yazılıp sonra
     * okunabilir. Varsayılan kapalı; kapalıyken [dilimli] tam olarak [paralelSirali]'dir.
     * - `OLCUM_HAM=yaz`: yalnız ağır iş ([ham] bloğu) koşar ve `OLCUM_HAM_DIZIN/<ölçüt>/<küme>/<parça>.bin`'e yazılır;
     *   sayım ve sonuç dosyası yazılmaz ([dilimli] false döner). Dilim = o işin külliyatındaki parçalar.
     * - `OLCUM_HAM=oku`: ağır iş yapılmaz, sonucu ham dosyadan (kayıpsız: double ham bitleri) okunur; sayım ve sonuç
     *   tam koşudakiyle aynı kodla, aynı sırayla üretilir. Ham dosya eksikse ölçüm durur (eksik parça sayılmaz).
     */
    fun hamMod(): String? = System.getenv("OLCUM_HAM")?.takeIf { it.isNotBlank() }?.also { require(it == "yaz" || it == "oku") { "OLCUM_HAM=yaz|oku: $it" } }

    /** [paralelSirali]; `OLCUM_HAM=yaz` ise yalnız [f] koşar ve false döner (çağıran sonuç yazmaz). */
    fun <A, B> dilimli(liste: List<A>, f: (A) -> B, tuket: (A, B) -> Unit): Boolean {
        if (hamMod() != "yaz") { paralelSirali(liste, f, tuket); return true }
        paralelSirali(liste, f) { _, _ -> }
        return false
    }

    /** Parçanın ağır sonucu: ham mod kapalıyken doğrudan [hesapla]; `yaz` ise hesaplayıp yazar; `oku` ise dosyadan okur. */
    fun <T> ham(olcut: String, kume: String, parca: File, kodla: (T, java.io.DataOutputStream) -> Unit, coz: (java.io.DataInputStream) -> T, hesapla: () -> T): T {
        val mod = hamMod() ?: return hesapla()
        val f = File(File(System.getenv("OLCUM_HAM_DIZIN") ?: error("OLCUM_HAM_DIZIN gerekli"), "$olcut/$kume"), parca.name + ".bin")
        if (mod == "oku") {
            require(f.isFile) { "ham dosya yok: $f" }
            return java.io.DataInputStream(java.io.BufferedInputStream(f.inputStream())).use(coz)
        }
        val v = hesapla()
        f.parentFile.mkdirs()
        val gecici = File(f.parentFile, f.name + ".yaziliyor")
        java.io.DataOutputStream(java.io.BufferedOutputStream(gecici.outputStream())).use { kodla(v, it) }
        check(gecici.renameTo(f)) { "yazılamadı: $f" }
        return v
    }

    /** Kayıpsız [com.notauyumu.core.PitchSample] kodlayıcısı (bütün alanlar; double ham bitleri). */
    fun ornekKodla(p: com.notauyumu.core.PitchSample, o: java.io.DataOutputStream) {
        o.writeLong(java.lang.Double.doubleToRawLongBits(p.timeSec))
        o.writeBoolean(p.midi != null); o.writeLong(java.lang.Double.doubleToRawLongBits(p.midi ?: 0.0))
        o.writeBoolean(p.guvenilir); o.writeBoolean(p.kapandi)
        o.writeBoolean(p.notaBasiSn != null); o.writeLong(java.lang.Double.doubleToRawLongBits(p.notaBasiSn ?: 0.0))
    }

    fun ornekCoz(i: java.io.DataInputStream): com.notauyumu.core.PitchSample {
        val t = java.lang.Double.longBitsToDouble(i.readLong())
        val mVar = i.readBoolean(); val m = java.lang.Double.longBitsToDouble(i.readLong())
        val g = i.readBoolean(); val k = i.readBoolean()
        val nVar = i.readBoolean(); val n = java.lang.Double.longBitsToDouble(i.readLong())
        return com.notauyumu.core.PitchSample(t, if (mVar) m else null, g, k, if (nVar) n else null)
    }

    /** Sıralı harita (ad → liste) kodlayıcısı; anahtar sırası korunur. */
    fun <E> haritaKodla(h: Map<String, List<E>>, o: java.io.DataOutputStream, e: (E, java.io.DataOutputStream) -> Unit) {
        o.writeInt(h.size)
        for ((k, l) in h) { o.writeUTF(k); o.writeInt(l.size); for (x in l) e(x, o) }
    }

    fun <E> haritaCoz(i: java.io.DataInputStream, e: (java.io.DataInputStream) -> E): LinkedHashMap<String, List<E>> {
        val h = LinkedHashMap<String, List<E>>()
        repeat(i.readInt()) { val k = i.readUTF(); val n = i.readInt(); h[k] = ArrayList<E>(n).apply { repeat(n) { add(e(i)) } } }
        return h
    }

    fun yuzde(liste: List<Double>, p: Double): Double {
        if (liste.isEmpty()) return Double.NaN
        val s = liste.sorted()
        val k = (s.size - 1) * p
        val a = kotlin.math.floor(k).toInt(); val b = kotlin.math.ceil(k).toInt()
        return s[a] + (s[b] - s[a]) * (k - a)
    }

    /** İki dizinin en uzun ortak alt dizisi uzunluğu ve eşleşen indis çiftleri. */
    fun <T> lcs(a: List<T>, b: List<T>): List<Pair<Int, Int>> {
        val d = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed())
            d[i][j] = if (a[i] == b[j]) d[i + 1][j + 1] + 1 else maxOf(d[i + 1][j], d[i][j + 1])
        val out = ArrayList<Pair<Int, Int>>()
        var i = 0; var j = 0
        while (i < a.size && j < b.size) {
            when {
                a[i] == b[j] -> { out += i to j; i++; j++ }
                d[i + 1][j] >= d[i][j + 1] -> i++
                else -> j++
            }
        }
        return out
    }

}
