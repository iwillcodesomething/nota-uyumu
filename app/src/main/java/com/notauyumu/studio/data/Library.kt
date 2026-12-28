package com.notauyumu.studio.data

import android.content.Context
import com.notauyumu.studio.R
import android.net.Uri
import android.provider.OpenableColumns
import com.notauyumu.core.BackingTrack
import com.notauyumu.core.Measure
import com.notauyumu.core.MusicXmlParser
import com.notauyumu.core.Note
import com.notauyumu.core.Score
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.ScoreFormatException
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.align.ActivationStore
import com.notauyumu.core.align.ScoreAligner
import com.notauyumu.core.paket.KoroPaketi
import com.notauyumu.core.ice.Amac
import com.notauyumu.core.ice.DosyaTuru
import com.notauyumu.core.ice.IceHata
import com.notauyumu.core.ice.IceHataKodu
import com.notauyumu.core.ice.IceSinirlar
import com.notauyumu.core.ice.IceSonuc
import com.notauyumu.core.ice.PaketAcici
import com.notauyumu.core.ice.Sihirli
import com.notauyumu.core.paket.MusicXmlWriter
import com.notauyumu.core.paket.PaketEser
import com.notauyumu.core.paket.PaketException
import com.notauyumu.core.paket.PaketManifest
import com.notauyumu.core.paket.PaketSes
import com.notauyumu.core.paket.PaketZip
import com.notauyumu.core.paket.ScoreCodec
import com.notauyumu.studio.audio.AacEncoder
import com.notauyumu.core.omr.GrayImage
import com.notauyumu.core.omr.HomrModel
import com.notauyumu.core.omr.OmrPipeline
import com.notauyumu.core.transcribe.BasicPitch
import com.notauyumu.core.transcribe.OrtBasicPitchModel
import com.notauyumu.core.transcribe.VoiceSplitter
import com.notauyumu.core.transcribe.VoiceTracker
import com.notauyumu.studio.audio.AudioDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

data class PieceEntry(
    val id: String,
    val title: String,
    val composer: String?,
    val lineNames: List<String>,
    val addedAt: Long,
    val isDemo: Boolean,
    val fromRecording: Boolean = false,
)

/** Kullanıcı ayarları; tüm eserler için ortak. */
data class PracticePrefs(
    val tempoPercent: Int = 100,
    val toleranceCents: Int = 25,
    val forgiveOctave: Boolean = false,
    val ownGain: Float = 0.9f,
    val othersGain: Float = 0.35f,
    val metronome: Boolean = true,
    val latencyMs: Int = 120,
    val backingGain: Float = 0.7f,
    /** Okunan piyano eşliğinin düzeyi. */
    val accompanimentGain: Float = 0.3f,
    /**
     * K-082 D (deneysel, varsayılan kapalı): Söyle canlı göstergesi yeni zincirle (SwiftF0 akışı + algısal perde + histerezis).
     * Ölçüm: docs/olcumler/k082-D-onkayit.md; ≤ 1/dk ölçütü tutmadığı için varsayılan değil.
     */
    val yeniCanliGosterge: Boolean = true, // K-087: D varsayılan açık
    /** K-131: kulaklık bağlıyken onun mikrofonuyla dinle (yoksa telefon mikrofonu). */
    val kulaklikMikrofonu: Boolean = true,
)

/**
 * Eser kitaplığı: içe aktarılan dosyalar uygulamanın kendi klasörüne kopyalanır,
 * özet bilgiler ve en iyi skorlar SharedPreferences'ta JSON olarak tutulur.
 */
class Library(private val context: Context, private val surec: String = SUREC) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "scores").apply { mkdirs() }

    // GOREV-6 D5: veri biçimi sürümü; v2.x verisi v3'e taşınır, okunamayan liste açılışı çökertmez
    init { runCatching { VeriTasima.tasi(prefs) }; runCatching { copuTemizle() } }

    companion object {
        const val DEMO_ID = "demo-isinma-korali"
        /** V8: yerleşik ses ısınması (çekirdekte üretilir; silinmez, düzeltilmez). */
        const val ISINMA_ID = "yerlesik-ses-isinmasi"
        /** Yerleşik (uygulamayla gelen) eser mi: örnek eser ya da ses ısınması. */
        fun yerlesik(id: String) = id == DEMO_ID || id == ISINMA_ID
        /** EK3 X1: çöpteki eser klasöründe eserin kitaplık kaydı. */
        private const val ESER_KAYDI = "eser.json"
        /** EK3 X1: bu sürecin kimliği; çöpte başka (ölmüş) süreçten kalan silmeler açılışta kesinleşir. */
        val SUREC: String = UUID.randomUUID().toString().take(8)
        /** Nota + kayıt eşleştirmesiyle oluşturulan eserlerin kaynak etiketi. */
        /** Eser dosyasına yazılan kaynak işareti (eşleşmiş eser bununla tanınır); arayüz metni değil, veri. strings.xml dışında kalır. */
        const val ALIGNED_LABEL = "Nota + kayıt"
        private const val DEMO_ASSET = "isinma-korali.musicxml"
    }

    fun entries(): List<PieceEntry> {
        val list = ArrayList<PieceEntry>()
        list += demoEntry()
        list += isinmaEntry()
        val arr = JSONArray(prefs.getString("pieces", "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val names = o.optJSONArray("lines")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            list += PieceEntry(o.getString("id"), duz(o.getString("title")), o.optString("composer").ifEmpty { null }?.let(::duz), names.map(::duz), o.getLong("addedAt"), false, o.optBoolean("rec"))
        }
        return list.sortedWith(compareBy<PieceEntry> { it.isDemo }.thenByDescending { it.addedAt })
    }

    private fun demoEntry() = PieceEntry(DEMO_ID, "Isınma Korali", context.getString(R.string.ornek_eser_alt), listOf("Soprano", "Alto", "Tenor", "Bas"), 0, true)

    /** V8: ses ısınması; örnek eserden sonra (addedAt 1) listelenir. */
    private fun isinmaEntry() = PieceEntry(ISINMA_ID, context.getString(R.string.ses_isinmasi_baslik), context.getString(R.string.ses_isinmasi_alt),
        com.notauyumu.core.SesIsinmasi.PARTILER.map { it.first }, 1, true)

    /**
     * Eski sürümlerin eser adlarına, kaynak satırına ve parti adlarına yazdığı " · " ayırıcısı ekranda virgül olur
     * (TASARIM §3 kural 1). Yeni kayıtlar zaten virgülle yazılır.
     */
    private fun duz(s: String) = s.replace(" · ", ", ")

    private fun duz(s: Score) = s.copy(title = duz(s.title), composer = s.composer?.let(::duz), lines = s.lines.map { it.copy(name = duz(it.name)) })

    /**
     * Eser dosyası bir anda yazılır: önce yanındaki geçici dosyaya, sonra adı değiştirilir. Okuyan (arka plan işi, ekran) yarım
     * yazılmış ya da boş dosya görmez; yazma yarıda kesilirse eski eser kalır.
     */
    private fun atomikYaz(f: File, metin: String) {
        val gecici = File(f.parentFile, f.name + ".yaziliyor")
        gecici.writeText(metin)
        if (!gecici.renameTo(f)) { f.writeText(metin); gecici.delete() }
    }

    fun load(id: String): Score {
        if (id == ISINMA_ID) return com.notauyumu.core.SesIsinmasi.eser(context.getString(R.string.ses_isinmasi_baslik))
        if (id != DEMO_ID && File(dir, "$id.json").exists()) {
            val text = File(dir, "$id.json").readText()
            return duz(if (text.contains("\"bicim\":\"${ScoreCodec.FORMAT}\"")) ScoreCodec.decode(text) else readRecordingScore(JSONObject(text)))
        }
        val bytes = if (id == DEMO_ID) context.assets.open(DEMO_ASSET).use { it.readBytes() }
        else File(dir, id).readBytes()
        return MusicXmlParser.parse(bytes)
    }

    /** Kayıttan çıkarılmış eserin özgün sesi (eşlik için). Yoksa null. */
    fun backing(id: String): BackingTrack? {
        val f = File(dir, "$id.pcm")
        if (!f.exists()) return null
        val bytes = f.readBytes()
        val sb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return BackingTrack(FloatArray(sb.remaining()) { sb.get() / 32768f }, AudioDecoder.TARGET_RATE)
    }

    enum class RecordingKind { SINGLE, TUTTI }

    /**
     * Ses kaydından eser oluşturur: çözme → Basic Pitch → ses ayırma. Tamamen telefonda çalışır.
     * [progress]: 0..1 ve aşama adı.
     */
    fun importRecording(uri: Uri, kind: RecordingKind, voices: Int, progress: (Float, String) -> Unit): PieceEntry {
        val (audio, act) = transcribe(uri, progress)
        val title = displayName(uri)?.substringBeforeLast('.') ?: context.getString(R.string.ses_kaydi)
        return importRecordingKur(audio, act, kind, voices, title, null, progress)
    }

    /**
     * EK2 E4: [importRecording]'in çözümlemeden sonraki adımı (ağır işte "ayır" adımı). [sabitId] verilirse eser o
     * kimlikle yazılır; iş yeniden koşsa da tek eser çıkar (idempotent).
     */
    fun importRecordingKur(audio: FloatArray, act: BasicPitch.Activations, kind: RecordingKind, voices: Int, title: String,
                           sabitId: String?, progress: (Float, String) -> Unit): PieceEntry {
        progress(0.92f, context.getString(R.string.asama_partiler_ayriliyor))
        val events = BasicPitch.notes(act, minMidi = VoiceSplitter.VOICE_MIN_MIDI, maxMidi = VoiceSplitter.VOICE_MAX_MIDI)
        if (events.isEmpty()) throw ScoreFormatException(context.getString(R.string.kayitta_nota_yok))
        val count = if (kind == RecordingKind.SINGLE) 1 else if (voices in 2..6) voices else VoiceTracker.estimateVoices(act)
        val lines = if (kind == RecordingKind.SINGLE) listOf(VoiceSplitter.monophonic(events)) else VoiceTracker.split(act, count)
        val names = VoiceSplitter.voiceNames(count)
        val score = VoiceSplitter.toScore(title, lines, names, audio.size.toDouble() / AudioDecoder.TARGET_RATE)
        if (score.lines.isEmpty()) throw ScoreFormatException(context.getString(R.string.kayittan_parti_yok))

        val id = sabitId ?: UUID.randomUUID().toString()
        atomikYaz(File(dir, "$id.json"), writeRecordingScore(score).toString())
        writePcm(id, audio)
        val o = JSONObject()
            .put("id", id).put("title", score.title).put("composer", if (kind == RecordingKind.SINGLE) context.getString(R.string.kaynak_ses_tek) else context.getString(R.string.kaynak_ses_tutti))
            .put("lines", JSONArray(score.lines.map { it.name })).put("addedAt", System.currentTimeMillis()).put("rec", true)
        // EK2 E4: aynı kimlikli eser varsa (ağır iş yeniden koştu) yerine yazılır, ikinci kez eklenmez
        val liste = JSONArray(prefs.getString("pieces", "[]")).let { a -> JSONArray((0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("id") != id }) }
        prefs.edit().putString("pieces", liste.put(o).toString()).commit()
        progress(1f, context.getString(R.string.asama_hazir))
        return PieceEntry(id, score.title, o.getString("composer"), score.lines.map { it.name }, o.getLong("addedAt"), false, true)
    }

    /** EK2 E4: ağır işin "çöz" adımı ([transcribe]). */
    fun kayitCoz(uri: Uri, progress: (Float, String) -> Unit): Pair<FloatArray, BasicPitch.Activations> = transcribe(uri, progress)

    /** Kaydı çözer, normalize eder ve Basic Pitch ile nota olasılıklarını çıkarır (ilerlemenin %0–90'ı). */
    private fun transcribe(uri: Uri, progress: (Float, String) -> Unit): Pair<FloatArray, BasicPitch.Activations> {
        progress(0f, context.getString(R.string.asama_kayit_okunuyor))
        val audio = AudioDecoder.decode(context, uri) { progress(it * 0.2f, context.getString(R.string.asama_kayit_okunuyor)) }
        return audio to sestenEtkinlik(audio, progress)
    }

    /** Normalize eder (çok kısık kayıtlar için; [audio] yerinde değişir) ve Basic Pitch etkinliğini çıkarır (ilerlemenin %20–90'ı). */
    private fun sestenEtkinlik(audio: FloatArray, progress: (Float, String) -> Unit): BasicPitch.Activations {
        val peak = audio.maxOfOrNull { kotlin.math.abs(it) }?.coerceAtLeast(1e-4f) ?: 1f
        if (peak < 0.5f) { val g = 0.7f / peak; for (i in audio.indices) audio[i] *= g }
        val modelBytes = context.assets.open("basic-pitch/nmp.onnx").use { it.readBytes() }
        return OrtBasicPitchModel(modelBytes).use { m ->
            BasicPitch.run(m, audio) { progress(0.2f + it * 0.7f, context.getString(R.string.asama_notalar_cikariliyor)) }
        }
    }

    private fun writePcm(id: String, audio: FloatArray) = pcmYaz(File(dir, "$id.pcm"), audio)

    private fun pcmYaz(f: File, audio: FloatArray) {
        val pcm = ByteBuffer.allocate(audio.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (v in audio) pcm.putShort((v.coerceIn(-1f, 1f) * 32767).toInt().toShort())
        f.writeBytes(pcm.array())
    }

    private fun pcmOku(f: File): FloatArray {
        val sb = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        return FloatArray(sb.remaining()) { sb.get() / 32768f }
    }

    // ---------------------------------------------------------------- Ek görev 3 §4: parti kayıtları

    private fun partiDosyasi(id: String, lineId: String) = File(dir, "$id.parti-${lineId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }}.pcm")

    /** Eserin ayrı parti kayıtları (eserin zaman eksenine gerilmiş); parti id'si → kayıt. */
    fun partRecordings(id: String): List<BackingTrack> {
        val score = runCatching { load(id) }.getOrNull() ?: return emptyList()
        return partRecordings(id, score.lines)
    }

    /**
     * Görev 6 D6: eser bellekteyse parti listesi oradan verilir; eser dosyası yeniden çözülmez (uzun eserde emülatörde
     * 0,6–2,1 sn sürüyordu).
     */
    fun partRecordings(id: String, lines: List<com.notauyumu.core.VoiceLine>): List<BackingTrack> {
        return lines.mapNotNull { l -> partiDosyasi(id, l.id).takeIf { it.exists() }?.let { BackingTrack(pcmOku(it), AudioDecoder.TARGET_RATE, l.id) } }
    }

    fun hasPartRecordings(id: String) = runCatching { load(id) }.getOrNull()?.lines?.any { partiDosyasi(id, it.id).exists() } == true

    /** Eserin bütün parti kayıtlarını ve eksenini hemen, kalıcı siler (form değişince, eser silinince). Geri alınabilir silme: [kayitlariCopeTasi]. */
    fun deletePartRecordings(id: String) { runCatching { load(id) }.getOrNull()?.lines?.forEach { partiDosyasi(id, it.id).delete() }; eksenDosyasi(id).delete() }

    /** Kaydı olan partilerin id'leri (eserdeki sırayla). */
    fun partiKayitlari(id: String, lines: List<VoiceLine>? = null): List<String> =
        (lines ?: runCatching { load(id) }.getOrNull()?.lines).orEmpty().filter { partiDosyasi(id, it.id).exists() }.map { it.id }

    // ---------------------------------------------------------------- EK3 X1: geri alınabilir silme (çöp)

    /**
     * Çöpe taşınmış bir silme: dosyalar `scores/cop/<eser>/<islem>/` altında bekler. [geriAl] geri taşır, [kesinlestir]
     * kalıcı siler. [partiler]: taşınan parti kayıtları; [eksen]: eksen dosyası da taşındı mı (son kayıt da silindiyse).
     */
    class CopIslemi internal constructor(val eserId: String, val klasor: File, val partiler: List<String>, val eksen: Boolean)

    private val copKoku get() = File(dir, "cop")

    /**
     * [lineIds]'in kayıtlarını eserin çöp klasörüne taşır (her dosya tek, atomik `rename`). Dosya bu sırada silinmez.
     * Eserde başka parti kaydı kalmıyorsa eksen dosyası da (en son) taşınır: eser notanın kendi zamanına döner. Başka
     * kayıt kalıyorsa eksen kalır. Taşınacak kayıt yoksa null.
     */
    fun kayitlariCopeTasi(id: String, lineIds: List<String>): CopIslemi? {
        val lines = runCatching { load(id) }.getOrNull()?.lines ?: return null
        val tasinacak = lineIds.distinct().filter { l -> lines.any { it.id == l } && partiDosyasi(id, l).exists() }
        if (tasinacak.isEmpty()) return null
        val klasor = File(copKoku, "${dosyaAdi(id)}/$surec-${UUID.randomUUID()}").apply { mkdirs() }
        val tasinan = ArrayList<String>()
        for (l in tasinacak) {
            val f = partiDosyasi(id, l)
            if (f.renameTo(File(klasor, f.name))) tasinan += l
        }
        // Parti kayıtları önce, eksen en son: arada süreç ölürse eksensiz kayıt kalmaz (kayıtsız eksen açılışta temizlenir)
        val eksen = tasinan.isNotEmpty() && partiKayitlari(id, lines).isEmpty() && eksenDosyasi(id).let { e -> e.exists() && e.renameTo(File(klasor, e.name)) }
        if (tasinan.isEmpty()) { klasor.deleteRecursively(); return null }
        return CopIslemi(id, klasor, tasinan, eksen)
    }

    /**
     * Çöpteki dosyaları yerine geri taşır. Önce eksen, sonra parti kayıtları (arada süreç ölürse kayıtsız eksen kalır,
     * açılışta temizlenir). Bu arada aynı yere yeni bir dosya yazıldıysa yenisi korunur. Geri gelen kayıt sayısı döner.
     */
    fun geriAl(islem: CopIslemi): Int {
        val id = islem.eserId
        if (islem.eksen) File(islem.klasor, eksenDosyasi(id).name).let { f -> if (f.exists() && !eksenDosyasi(id).exists()) f.renameTo(eksenDosyasi(id)) }
        var n = 0
        for (l in islem.partiler) {
            val hedef = partiDosyasi(id, l)
            val f = File(islem.klasor, hedef.name)
            if (f.exists() && !hedef.exists() && f.renameTo(hedef)) n++
        }
        islem.klasor.deleteRecursively()
        return n
    }

    /** Geri alma süresi bitti: çöpteki dosyalar kalıcı silinir. */
    fun kesinlestir(islem: CopIslemi) { islem.klasor.deleteRecursively(); islem.klasor.parentFile?.delete() }

    /**
     * Açılışta: ölmüş bir sürecin çöpte bıraktığı silmeler kalıcı silinir (kullanıcı onaylamıştı; geri alma süresi süreçle
     * bitti) ve parti kaydı kalmamış eserin eksen dosyası kaldırılır. Bu süreçte açılmış çöp klasörlerine dokunulmaz (aynı
     * süreçte ikinci bir Library örneği bekleyen geri almayı bozmasın).
     */
    private fun copuTemizle() {
        copKoku.listFiles()?.forEach { eser ->
            eser.listFiles()?.filter { !it.name.startsWith("$surec-") }?.forEach { it.deleteRecursively() }
            eser.delete() // boşsa
        }
        val adlar = dir.list()?.toSet() ?: return
        adlar.filter { it.endsWith(".eksen.json") }.forEach { e ->
            val id = e.removeSuffix(".eksen.json")
            if (adlar.none { it.startsWith("$id.parti-") && it.endsWith(".pcm") }) File(dir, e).delete()
        }
    }

    private fun dosyaAdi(id: String) = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }

    /**
     * EK2 E2 §4: parti kaydı tek parti olarak kesinleşmedi; uygulama reddetmez, sorar. [parti]: en olası parti (null:
     * kayıt büyük olasılıkla çok partili; kullanıcı yine de bir parti seçebilir). [yuzde]: baskın partinin enerji payı.
     * [adaylar]: elle seçilebilecek ses partileri (id → ad). [diger]: izi duyulan öbür partilerin adları.
     */
    class PartiKaydiSorusu(val uri: Uri, val parti: String?, val partiAdi: String?, val yuzde: Int?, val adaylar: List<Pair<String, String>>,
                      val diger: List<String>, val kanitZayif: Boolean) : Exception()

    /**
     * EK3 X3 madde 4: parti kaydı bölünmüş bir partiye ([grupAdi], ör. Tenor) benziyor; hangi alt partinin kaydı olduğunu
     * hazırlayan seçer. [hatlar]: 1. ve 2. alt parti (id → ad); [oneri]: önerilen alt partinin id'si (null: alt partiler
     * bu kayıtta ayırt edilemiyor, ikisi de uyar); [benzerlik]: önerilen alt partinin ayırt eden notalarının kayıtta duyulan
     * payı (yüzde).
     */
    class AltPartiSorusu(val uri: Uri, val grupAdi: String, val hatlar: List<Pair<String, String>>, val oneri: String?, val benzerlik: Int?) : Exception()

    /** Son çözümlenen kayıt: soru sonrası elle seçimde Basic Pitch yeniden koşmasın. */
    private var sonCozum: Triple<Uri, FloatArray, BasicPitch.Activations>? = null

    private fun cozumle(uri: Uri, progress: (Float, String) -> Unit): Pair<FloatArray, BasicPitch.Activations> {
        sonCozum?.takeIf { it.first == uri }?.let { return it.second to it.third }
        return transcribe(uri, progress).also { sonCozum = Triple(uri, it.first, it.second) }
    }

    /**
     * Bir partinin ayrı kaydı: kayıt yalnız o partiye eşlenir ve ölçü ölçü, perde bozulmadan eserin zaman eksenine
     * gerilir (eser bir kayda göre zamanlandıysa o kaydın eksenine). [lineId] null ise partiyi kayıt analizi bulur
     * (EK2 E2: harmonik farkındalıklı); tek parti kesinleşmezse [PartiKaydiSorusu] atar (asla reddetmez). [lineId] elle
     * seçildiyse kabul edilir; [kaliteUyarisi] ise dönen özete "başka partilerin izleri var" uyarısı eklenir.
     * Dönen: (parti id'si, kullanıcıya gösterilecek özet).
     */
    fun addPartRecording(id: String, uri: Uri, lineId: String?, kaliteUyarisi: Boolean = false, progress: (Float, String) -> Unit): Pair<String, String> {
        val ilk = ilkPartiKaydi(id)
        val (audio, act) = cozumle(uri, progress)
        return addPartRecordingKur(id, uri, audio, act, lineId, kaliteUyarisi, ilk, progress).also { sonCozum = null }
    }

    /** Eserin ilk parti kaydı mı (ortak ekseni bu kayıt kurar). EK2 E4: ağır iş bunu işi hazırlarken bir kez sorar. */
    fun ilkPartiKaydi(id: String): Boolean = !hasPartRecordings(id) && !loadTempolu(id).fromRecording

    /**
     * EK2 E4: [addPartRecording]'in çözümlemeden sonraki adımı (ağır işte "eşle" adımı). [ilkKayit] işi hazırlarken
     * belirlenir: adım ortada kesilip yeniden koşsa da (parti dosyası yazılmış olsa bile) aynı yol izlenir.
     */
    fun addPartRecordingKur(id: String, uri: Uri, audio: FloatArray, act: BasicPitch.Activations, lineId: String?, kaliteUyarisi: Boolean,
                            ilkKayit: Boolean, progress: (Float, String) -> Unit): Pair<String, String> {
        // Görev 4 B: çalınan eserle aynı eksen (eserin tempo ayarı uygulanmış; eskiden ayarsız nota kullanılıyordu)
        val score = loadTempolu(id)
        progress(0.92f, context.getString(R.string.asama_kayit_partiye_esleniyor))
        var parti = lineId
        if (parti == null) {
            // EK3 X3: alt partili eserde parti önce birleşik eserde bulunur; bölünmüş partiyse alt parti sorulur (öneriyle)
            val sonuc = com.notauyumu.core.align.AltPartiOnerisi.analiz(score, act, ses = audio, sr = AudioDecoder.TARGET_RATE)
            sonuc.oneri?.let { a ->
                val hatlar = a.hatlar.map { h -> h to (score.lines.firstOrNull { it.id == h }?.name ?: h) }
                val grupAdi = score.lines.firstOrNull { it.id == a.hatlar[0] }?.partName ?: hatlar[0].second
                val benzerlik = a.no?.let { (a.benzerlik[it - 1] * 100).roundToInt() }
                throw AltPartiSorusu(uri, grupAdi, hatlar, a.oneri, benzerlik)
            }
            val o = sonuc.ozet
            val adlar = score.lines.associate { it.id to it.name }
            val adaylar = score.lines.filter { !it.accompaniment && it.notes.isNotEmpty() }.map { it.id to it.name }
            if (o == null || !o.kesinTekParti) {
                // Sorulacak: büyük olasılıkla tek parti (öbürlerinin izi zayıf) ya da birden çok parti duyuluyor olabilir
                val tek = o?.partiler?.singleOrNull()?.takeIf { o.tur == com.notauyumu.core.align.KayitAnalizi.Tur.TEK_PARTI }
                val diger = o?.varlik?.kanitlar?.values?.filter { it.parti != tek && it.duzey >= 1 }?.mapNotNull { adlar[it.parti] }.orEmpty()
                val zayif = o?.varlik?.let { v -> tek != null && v.kanitlar[tek]?.var_ != true } ?: true
                throw PartiKaydiSorusu(uri, tek, tek?.let { adlar[it] }, o?.baskinYuzde, adaylar, diger, zayif)
            }
            parti = o.partiler.single()
        }
        val ad = score.lines.first { it.id == parti }.name
        // Görev 7 §6.2: kayıt eksene yerleştikten sonra arka plan oranı; eşik üstündeyse hazırlayana açık uyarı
        fun uyari(): String {
            val oran = arkaPlanOraniKaydet(id, parti)
            return when {
                com.notauyumu.core.ArkaPlanOrani.asildiMi(oran) -> " " + context.getString(R.string.parti_kaydi_arka_plan)
                kaliteUyarisi -> " " + context.getString(R.string.parti_kaydi_kalite_uyarisi)
                else -> ""
            }
        }
        if (ilkKayit) {
            // Görev 4 B: notaya göre zamanlanmış eserde ilk parti kaydı ortak ekseni kurar: eser kaydın zamanını (tempo
            // haritası) izler, kayıt gerilmeden kendi hızında çalar. Eskiden eksen notanın temposuydu (işaret yoksa 90)
            // ve kayıt ona göre yavaşlatılıyordu (Kızılcıklar bas: kayıt ×0,68 hızda).
            val eksen = com.notauyumu.core.align.ParcaKaydi.eksenKur(score, act, parti, audio.size.toDouble() / AudioDecoder.TARGET_RATE)
                ?: throw ScoreFormatException(context.getString(R.string.kayit_partiye_eslesmedi))
            val ozet = eksen.esleme.ozet
            if (ozet.maliyet > 0.32) throw ScoreFormatException(context.getString(R.string.partiye_benzemiyor, (ozet.maliyet * 100).roundToInt()))
            progress(0.96f, context.getString(R.string.asama_ortak_zaman))
            pcmYaz(partiDosyasi(id, parti), audio)
            eksenYaz(id, eksen.form, eksen.capalar)
            val metin = context.getString(R.string.parti_kaydi_eklendi, ad, ozet.metin(score.lines.associate { it.id to it.name }))
            return parti to context.getString(R.string.parti_kaydi_eksen, metin) + uyari()
        }
        // Ortak eksen: eserin çalındığı sıra ve zaman (form açılmış; ilk parti kaydının ya da ana kaydın zamanı)
        val e = com.notauyumu.core.align.ParcaKaydi.esle(calinacak(id).first, score, act, parti)
            ?: throw ScoreFormatException(context.getString(R.string.kayit_partiye_eslesmedi))
        if (e.ozet.maliyet > 0.32) throw ScoreFormatException(context.getString(R.string.partiye_benzemiyor, (e.ozet.maliyet * 100).roundToInt()))
        progress(0.96f, context.getString(R.string.asama_ortak_zaman))
        pcmYaz(partiDosyasi(id, parti), com.notauyumu.core.align.ParcaKaydi.ger(audio, AudioDecoder.TARGET_RATE, e))
        return parti to context.getString(R.string.parti_kaydi_eklendi, ad, e.ozet.metin(score.lines.associate { it.id to it.name })) + uyari()
    }

    // ---------------------------------------------------------------- Görev 7 §6.2: kayıt kalitesi (arka plan oranı)

    /**
     * Yazılmış parti kaydının arka plan oranını eserin çalınan zamanında hesaplar ve saklar (`arkaPlan|eser|parti`).
     * Hesaplanamazsa (öbür parti yok, kayıt okunamadı) kayıt silinir ve null döner.
     */
    fun arkaPlanOraniKaydet(id: String, parti: String): Double? {
        val oran = runCatching {
            val ses = partiDosyasi(id, parti).takeIf { it.exists() }?.let(::pcmOku) ?: return@runCatching null
            com.notauyumu.core.ArkaPlanOrani.hesapla(ses, AudioDecoder.TARGET_RATE, calinacak(id).first, parti)
        }.getOrNull()
        arkaPlanOraniYaz(id, parti, oran)
        return oran
    }

    private fun arkaPlanOraniYaz(id: String, parti: String, oran: Double?) {
        val k = "arkaPlan|$id|$parti"
        if (oran == null || !oran.isFinite()) prefs.edit().remove(k).apply() else prefs.edit().putFloat(k, oran.toFloat()).apply()
    }

    fun arkaPlanOrani(id: String, parti: String): Double? =
        "arkaPlan|$id|$parti".takeIf { prefs.contains(it) }?.let { prefs.getFloat(it, 0f).toDouble() }

    /**
     * Korist sonuç ekranı notu: eserin duran bir parti kaydında öbür partiler eşiğin üstünde duyuluyor (silinmiş kaydın
     * eski değeri sayılmaz).
     */
    fun kayitKalitesiNotu(id: String): Boolean = prefs.all.any { (k, v) ->
        k.startsWith("arkaPlan|$id|") && com.notauyumu.core.ArkaPlanOrani.asildiMi((v as? Float)?.toDouble()) &&
            partiDosyasi(id, k.removePrefix("arkaPlan|$id|")).exists()
    }

    // ---------------------------------------------------------------- Görev 4 B: ilk parti kaydının zamanı (eksen)

    private fun eksenDosyasi(id: String) = File(dir, "$id.eksen.json")

    private fun eksenYaz(id: String, form: com.notauyumu.core.Form?, capalar: List<Pair<Double, Double>>) {
        eksenDosyasi(id).writeText(com.notauyumu.core.paket.Json.write(mapOf("form" to form?.toMap(), "capalar" to capalar.map { listOf(it.first, it.second) })))
    }

    @Suppress("UNCHECKED_CAST")
    private fun eksenOku(id: String): Pair<com.notauyumu.core.Form?, List<Pair<Double, Double>>>? = runCatching {
        val m = com.notauyumu.core.paket.Json.parse(eksenDosyasi(id).takeIf { it.exists() }?.readText() ?: return null) as Map<String, Any?>
        val c = (m["capalar"] as List<List<Number>>).map { it[0].toDouble() to it[1].toDouble() }
        if (c.size < 2) null else com.notauyumu.core.Form.fromMap(m["form"] as? Map<String, Any?>) to c
    }.getOrNull()

    /**
     * Çalınacak eser (form açılmış; dinleme, söyleme, puanlama, parti kaydı ekseni) ve notada yazıldığı hâli. İlk parti
     * kaydı eksen kurduysa eser o kaydın zamanını izler.
     */
    fun calinacak(id: String): Pair<Score, Score> {
        val yazili = loadTempolu(id)
        val ek = eksenOku(id)?.takeIf { hasPartRecordings(id) } ?: return yazili.formaGoreAc() to yazili
        val acik = yazili.copy(form = ek.first ?: yazili.form).formaGoreAc()
        return com.notauyumu.core.align.ParcaKaydi.zamanla(acik, ek.second) to yazili
    }

    /** Kayıt seçildi, analiz edildi, henüz kaydedilmedi: kullanıcı özeti görür ve gerekirse düzeltir (Ek görev 3 §1.5). */
    class KayitTaslagi(
        val scoreId: String,
        val score: com.notauyumu.core.Score,
        val audio: FloatArray,
        val act: com.notauyumu.core.transcribe.BasicPitch.Activations,
        val ozet: com.notauyumu.core.align.KayitAnalizi.Ozet,
        /** Kullanıcı düzeltti mi. */
        val duzeltildi: Boolean = false,
    ) {
        val adlar: Map<String, String> get() = score.lines.associate { it.id to it.name }
        val metin: String get() = ozet.metin(adlar)
    }

    /**
     * Nota + referans kaydı, 1. adım: kayıt çözümlenir ve notaya eşlenir (kayıt eserin ortasından başlayabilir, tempo
     * farklı ve değişken olabilir, farklı tonda ya da tek parti olabilir). Sonuç bir özettir ("Bas partisi, ölçü 1–64,
     * notadan 1 yarım ses yüksek"); kaydetmek için [commitAligned].
     */
    fun analyzeRecording(scoreId: String, uri: Uri, progress: (Float, String) -> Unit): KayitTaslagi {
        // EK2 E2: parti kaydı sorusundan "Hayır, çok partili" ile gelindiyse çözümleme yeniden yapılmaz
        val (audio, act) = cozumle(uri, progress).also { sonCozum = null }
        return analyzeRecordingKur(scoreId, audio, act, progress)
    }

    /** EK2 E4: [analyzeRecording]'in çözümlemeden sonraki adımı (ağır işte "eşle" adımı). */
    fun analyzeRecordingKur(scoreId: String, audio: FloatArray, act: BasicPitch.Activations, progress: (Float, String) -> Unit): KayitTaslagi {
        val score = loadTempolu(scoreId)
        progress(0.92f, context.getString(R.string.asama_kayit_notaya_esleniyor))
        val ozet = com.notauyumu.core.align.KayitAnalizi.analiz(score, act, ses = audio, sr = AudioDecoder.TARGET_RATE)
            ?: throw ScoreFormatException(context.getString(R.string.kayit_notayla_eslesmedi_uzun))
        denetle(ozet)
        return KayitTaslagi(scoreId, score, audio, act, ozet)
    }

    /** Kullanıcının düzeltmesiyle (kayıttaki partiler, ton farkı) yeniden eşleme. */
    fun reanalyze(t: KayitTaslagi, partiler: List<String>?, yarimSes: Int?): KayitTaslagi {
        val ozet = com.notauyumu.core.align.KayitAnalizi.analiz(t.score, t.act, zorlaPartiler = partiler, zorlaYarimSes = yarimSes)
            ?: throw ScoreFormatException(context.getString(R.string.secimle_eslesmedi))
        return KayitTaslagi(t.scoreId, t.score, t.audio, t.act, ozet, duzeltildi = true)
    }

    private fun denetle(o: com.notauyumu.core.align.KayitAnalizi.Ozet) {
        if (o.maliyet > 0.28) throw ScoreFormatException(context.getString(R.string.notaya_benzemiyor_yuzde, (o.maliyet * 100).roundToInt()))
        val retimed = o.eser
        if (retimed.measures.size < 2) throw ScoreFormatException(context.getString(R.string.kayit_cok_kisa_bolum))
        // Tekrarlar doğaldır, ama dakikada 6'dan fazla sıçrama kaydın bu notaya ait olmadığını gösterir
        val jumps = retimed.measures.map { it.label.toIntOrNull() }.zipWithNext().count { (a, b) -> a != null && b != null && b != a + 1 }
        val minutes = (retimed.measures.last().endSec - retimed.measures.first().startSec) / 60
        if (minutes > 0 && jumps / minutes > 6) throw ScoreFormatException(context.getString(R.string.notaya_benzemiyor))
    }

    /**
     * 2. adım: kayıt zamanına taşınmış nota yeni bir eser olarak eklenir; kayıt senkron eşlik olur. Notası kayıtla
     * açıkça oktav farklı çıkan partiler (ör. okunamayan 8vb anahtarı) düzeltilir.
     */
    fun commitAligned(t: KayitTaslagi, progress: (Float, String) -> Unit = { _, _ -> }): PieceEntry {
        val score = t.score; val act = t.act; val audio = t.audio
        progress(0.96f, context.getString(R.string.asama_partiler_karsilastiriliyor))
        // EK2 E2 §6: oktav düzeltmesi yalnız kayıtta var sayılan partilerde (kayıtta olmayan partinin yazılı perdesinin bir
        // oktav yukarısında söyleyenin harmoniği duyulabilir; onu "parti oktav kaymış" saymamalı)
        val duyulan = t.ozet.duyulan.toSet()
        val (duzeltilmis0, fixes0) = ScoreAligner.correct(t.ozet.eser, act)
        val fixes = fixes0.filter { it.lineId in duyulan }
        val duzeltilmis = duzeltilmis0.copy(lines = duzeltilmis0.lines.map { l -> if (l.id in duyulan) l else t.ozet.eser.lines.first { it.id == l.id } })
        // GOREV-3-EK §2.1: kayda tam oturmayan ölçüler işaretlenir (puana katılmaz, nota şeridinde gri)
        val fixed = com.notauyumu.core.align.HizalamaGuveni.kayitIcin(score, t.ozet, act, duzeltilmis)
        val agree = ScoreAligner.agreement(fixed, act)
        val shifted = fixes.map { it.lineId }.toSet()
        val kayitta = t.ozet.partiler.toSet()
        val lines = fixed.lines.map { l ->
            val pct = ((agree[l.id] ?: 0.0) * 100).roundToInt()
            l.copy(name = when {
                l.id in shifted -> context.getString(R.string.parti_uyum_oktav, l.name, pct)
                // EK2 E2 §5: kayıtta var sayılmayan partiye "uyum %56" yazılmaz (harmonikten gelen sahte uyum olabilir)
                l.id !in duyulan -> context.getString(R.string.parti_kayitta_yok, l.name)
                else -> context.getString(R.string.parti_uyum, l.name, pct)
            })
        }
        val composer = "$ALIGNED_LABEL, ${t.metin}"
        // Görev 4 B: eserin temposu kayıttaki tempo (notadaki ya da varsayılan 90 değil); ekranda bu yazar
        val tempo = t.ozet.tempo.takeIf { it > 0 } ?: fixed.tempoBpm
        val out = fixed.copy(title = context.getString(R.string.eser_kayitla, score.title), composer = composer, lines = lines, tempoBpm = tempo)
        val id = UUID.randomUUID().toString()
        atomikYaz(File(dir, "$id.json"), ScoreCodec.encode(out))
        writePcm(id, audio)
        // Düzeltme ekranı notaların kayıtla uyumunu yeniden çözümleme yapmadan gösterebilsin
        runCatching { File(dir, "$id.act").writeBytes(ActivationStore.encode(act)) }
        val o = JSONObject()
            .put("id", id).put("title", out.title).put("composer", composer)
            .put("lines", JSONArray(out.lines.map { it.name })).put("addedAt", System.currentTimeMillis()).put("rec", true)
            .put("kayitPartileri", JSONArray(fixed.lines.filter { it.id in kayitta }.map { it.id }))
        prefs.edit().putString("pieces", JSONArray(prefs.getString("pieces", "[]")).put(o).toString()).apply()
        progress(1f, context.getString(R.string.asama_hazir))
        return PieceEntry(id, out.title, composer, out.lines.map { it.name }, o.getLong("addedAt"), false, true)
    }

    /** Kayıttan ya da PDF/fotoğraftan çıkarılmış eserin saklama biçimi. */
    private fun writeRecordingScore(s: Score): JSONObject = JSONObject()
        .put("title", s.title)
        .put("composer", s.composer ?: "")
        .put("tempo", s.tempoBpm)
        .put("rec", s.fromRecording)
        .put("measures", JSONArray(s.measures.map { JSONArray(listOf(it.startSec, it.endSec, JSONArray(it.beats), it.label)) }))
        .put("lines", JSONArray(s.lines.map { l ->
            JSONObject().put("id", l.id).put("name", l.name)
                .put("notes", JSONArray(l.notes.map { n -> JSONArray(listOf(n.startSec, n.durationSec, n.midi, n.chordGroup)) }))
        }))

    private fun readRecordingScore(o: JSONObject): Score {
        val ma = o.getJSONArray("measures")
        val measures = (0 until ma.length()).map { i ->
            val m = ma.getJSONArray(i)
            val beats = m.optJSONArray(2)?.let { b -> (0 until b.length()).map { b.getDouble(it) } } ?: emptyList()
            Measure(i + 1, m.optString(3, "${i + 1}"), m.getDouble(0), m.getDouble(1), beats)
        }
        fun measureOf(t: Double) = measures.indexOfLast { it.startSec <= t + 1e-6 }.coerceAtLeast(0) + 1
        var group = 0
        val la = o.getJSONArray("lines")
        val lines = (0 until la.length()).map { i ->
            val l = la.getJSONObject(i)
            val na = l.getJSONArray("notes")
            VoiceLine(l.getString("id"), l.getString("name"), l.getString("name"), (0 until na.length()).map { k ->
                val n = na.getJSONArray(k)
                Note(n.getInt(2), n.getDouble(0), n.getDouble(1), measureOf(n.getDouble(0)), null, if (n.length() > 3) n.getInt(3) else ++group)
            })
        }
        val rec = o.optBoolean("rec", true)
        return Score(o.getString("title"), o.optString("composer").ifEmpty { if (rec) context.getString(R.string.ses_kaydindan) else null }, lines, measures, o.optDouble("tempo", 0.0), fromRecording = rec)
    }

    /** PDF / fotoğraf: homr modeliyle telefonda okunur. [pages] sayfa görüntüleri. */
    fun importScanned(title: String, pages: List<GrayImage>, progress: (Float, String) -> Unit): PieceEntry =
        importScanned(title, pages.size, { pages[it] }, { false }, progress = progress).entry

    /** [importScanned] sonucu: [okunanSayfa] < [toplamSayfa] ise okuma düşük bellek uyarısıyla durdu, eser ilk sayfalardan kuruldu. */
    class OkumaSonucu(val entry: PieceEntry, val okunanSayfa: Int, val toplamSayfa: Int)

    /**
     * G7 §4.4: sayfa sayfa okuma. [sayfa] her sayfayı o an yükler (PDF sayfası ya da fotoğraf); bellekte aynı anda tek
     * sayfa tutulur. ONNX oturumu süreçte tek örnektir ([HomrModel.ortak]). [durdur] her sayfa sonunda sorulur (düşük
     * bellek): true ise o ana kadar okunan sayfalar eser olarak kaydedilir.
     */
    fun importScanned(
        title: String, sayfaSayisi: Int, sayfa: (Int) -> GrayImage, durdur: () -> Boolean,
        /** EK2 E4: ağır iş kimliği; verilirse eser bu kimlikle yazılır (iş yeniden koşsa da tek eser, idempotent). */
        sabitId: String? = null,
        /** EK2 E4: porte okumasının kontrol noktası (önceden okunan porte modelden geçmez). */
        porteOkuyucu: ((GrayImage, (GrayImage) -> List<com.notauyumu.core.omr.OmrSymbol>) -> List<com.notauyumu.core.omr.OmrSymbol>)? = null,
        progress: (Float, String) -> Unit,
    ): OkumaSonucu {
        val (enc, dec) = homrModelFiles { f -> progress(f * 0.05f, context.getString(R.string.asama_nota_okuyucu_hazirlaniyor)) }
        val sonuc = HomrModel.ortak(enc.path, dec.path).use { m ->
            val okuyucu = OmrPipeline.Reader { g -> porteOkuyucu?.invoke(g) { m.read(it) } ?: m.read(g) }
            // K-099 (v6): ölçülmüş telefon yolu, porte yedekleri P3 ve Tesseract'sız tempo işareti okuma (K-098)
            com.notauyumu.core.omr.OmrTelefonAyari.ac()
            OmrPipeline.oku(title, sayfaSayisi, sayfa, okuyucu, durdur = durdur, tempoMetin = com.notauyumu.core.omr.OmrTelefonAyari.BOS_METIN) { f, msg -> progress(0.05f + f * 0.95f, msg) }
        }
        return OkumaSonucu(taranmisEserYaz(sonuc.score, sabitId), sonuc.okunanSayfa, sonuc.toplamSayfa)
    }

    /**
     * Görev 7 §6.3: cihaz kontrolünde Isınma Korali sayfasını (asset) nota okuyucudan geçirir; eser yazılmaz.
     * Dönüş: okunan nota sayısı.
     */
    fun omrDene(): Int {
        val bmp = context.assets.open("cihaz-kontrolu/isinma-korali.png").use { android.graphics.BitmapFactory.decodeStream(it) }
            ?: throw ScoreFormatException(context.getString(R.string.fotograf_acilamadi))
        val g = PageLoader.toGray(bmp).also { bmp.recycle() }
        val (enc, dec) = homrModelFiles { }
        val sonuc = HomrModel.ortak(enc.path, dec.path).use { m ->
            OmrPipeline.oku("Isınma Korali", 1, { g }, OmrPipeline.Reader { m.read(it) }, durdur = { false }) { _, _ -> }
        }
        return sonuc.score.lines.sumOf { it.notes.size }
    }

    /** Okunan notayı eser olarak yazar. EK2 E4: [sabitId] verilirse (ağır iş) aynı kimlikli eser yerine yazılır. */
    fun taranmisEserYaz(score: Score, sabitId: String?): PieceEntry {
        val id = sabitId ?: UUID.randomUUID().toString()
        // Görev 4 B: ScoreCodec formu (tekrar, D.S.) ve eşlik partisini de saklar; eski biçim formu düşürüyordu ve eser
        // tekrarsız çalıyordu
        atomikYaz(File(dir, "$id.json"), ScoreCodec.encode(score))
        val o = JSONObject()
            .put("id", id).put("title", score.title).put("composer", context.getString(R.string.kaynak_pdf_fotograf))
            .put("lines", JSONArray(score.lines.map { it.name })).put("addedAt", System.currentTimeMillis()).put("rec", false)
        // Aynı kimlikli eser varsa (iş yeniden koştu) yerine yazılır, ikinci kez eklenmez
        val liste = JSONArray(prefs.getString("pieces", "[]")).let { a -> JSONArray((0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("id") != id }) }
        prefs.edit().putString("pieces", liste.put(o).toString()).commit()
        return PieceEntry(id, score.title, o.getString("composer"), score.lines.map { it.name }, o.getLong("addedAt"), false)
    }

    /** Uygulamaya gömülü homr modellerini (ilk kullanımda) dosya sistemine çıkarır; ONNX Runtime dosya yolu ister. */
    private fun homrModelFiles(progress: (Float) -> Unit): Pair<File, File> {
        val d = File(context.filesDir, "homr").apply { mkdirs() }
        val names = listOf("encoder.onnx", "decoder.onnx")
        val files = names.map { File(d, it) }
        names.forEachIndexed { i, n ->
            val f = files[i]
            val expected = context.assets.openFd("homr/$n").use { it.length }
            if (!f.exists() || f.length() != expected) {
                val tmp = File(d, "$n.part")
                context.assets.open("homr/$n").use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 20) } }
                tmp.renameTo(f)
            }
            progress((i + 1f) / names.size)
        }
        return files[0] to files[1]
    }

    /**
     * Dosyayı okur, doğrular ve kitaplığa ekler ("Dosya aç", "Birlikte aç", "Paylaş"). Geçersizse [IceRetHatasi]
     * fırlatır (EK2 E1: tür içerikten, boyut okumadan önce, paket geçici klasörde doğrulanıp tek adımda yerleşir).
     */
    fun import(uri: Uri): PieceEntry {
        val g = when (val s = IceGirisi.al(context, uri, Amac.NOTA)) {
            is IceSonuc.Ret -> throw IceRetHatasi(s.hata, Amac.NOTA)
            is IceSonuc.Tamam -> s.deger
        }
        try { return importGelen(g) } finally { g.sil() }
    }

    /** [IceGirisi.al] ile alınmış dosyayı türüne göre ekler: Koro Paketi ya da MusicXML (.musicxml/.xml/.mxl). */
    fun importGelen(g: GelenDosya): PieceEntry = when (g.tur) {
        DosyaTuru.KORO_PAKETI -> importPackageFile(g.dosya).first()
        DosyaTuru.MXL, DosyaTuru.MUSICXML, DosyaTuru.XML -> importMusicXml(g)
        else -> throw IceRetHatasi(IceHata(IceHataKodu.YANLIS_TUR, g.tur, "content=${g.tur}"), Amac.NOTA)
    }

    private fun importMusicXml(g: GelenDosya): PieceEntry {
        if (g.dosya.length() > IceSinirlar.NOTA) throw IceRetHatasi(IceHata(IceHataKodu.COK_BUYUK, g.tur, "size=${g.dosya.length() / IceSinirlar.MB}MB limit=${IceSinirlar.NOTA / IceSinirlar.MB}MB"), Amac.NOTA)
        val bytes = g.dosya.readBytes()
        val name = g.ad?.substringBeforeLast('.') ?: context.getString(R.string.adsiz_eser)
        val score = try { MusicXmlParser.parse(bytes, name) } catch (e: ScoreFormatException) {
            throw IceRetHatasi(IceHata(IceHataKodu.NOTA_BOZUK, g.tur, e.message.orEmpty()), Amac.NOTA)
        }
        Depolama.denetle(context, dir, bytes.size * 2L)
        val id = UUID.randomUUID().toString()
        // Önce geçici adla yazılır, sonra tek adımda yerine taşınır: yarım dosya kalmaz
        val gecici = File(dir, ".$id.yarim")
        gecici.writeBytes(bytes)
        if (!gecici.renameTo(File(dir, id))) { gecici.delete(); throw IceRetHatasi(IceHata(IceHataKodu.DEPOLAMA_DOLU, null, "taşınamadı"), Amac.NOTA) }
        val o = JSONObject()
            .put("id", id).put("title", score.title).put("composer", score.composer ?: "")
            .put("lines", JSONArray(score.lines.map { it.name })).put("addedAt", System.currentTimeMillis())
        val arr = JSONArray(prefs.getString("pieces", "[]")).put(o)
        prefs.edit().putString("pieces", arr.toString()).apply()
        sonuclariDevral(id, bytes)
        return PieceEntry(id, score.title, score.composer, score.lines.map { it.name }, o.getLong("addedAt"), false)
    }

    /**
     * Eseri hemen ve kalıcı siler (cihaz testlerinin temizliği). Koristin en iyi sonuçları ve son partisi silinmez
     * (EK3 X1 madde 4). Arayüzdeki silme geri alınabilir: [eseriCopeTasi].
     */
    fun delete(id: String) { eseriCopeTasi(id)?.let(::eseriKesinlestir) }

    // ---------------------------------------------------------------- EK3 X1: geri alınabilir eser silme

    /** Çöpe taşınmış bir eser: kitaplık kaydı ve eserin bütün dosyaları `scores/cop/<eser>/<islem>/` altında bekler. */
    class EserCopIslemi internal constructor(val eserId: String, val baslik: String, val klasor: File)

    /**
     * Eseri kitaplıktan çıkarır, dosyalarını (nota, ses, etkinlik, parti kayıtları, eksen) çöpe taşır; dosya bu sırada
     * silinmez. Koristin ilerlemesi (en iyi sonuçlar, son parti) hiç silinmez: eser geri alınınca ya da aynı nota yeniden
     * içe alınınca ([sonuclariDevral]) yine görünür. Önce kitaplık kaydı çıkar, sonra dosyalar taşınır: arada süreç ölürse
     * kitaplıkta dosyasız eser kalmaz (taşınamamış dosyalar diskte kalır; veri kaybı olmaz). Örnek eser ve olmayan eser için null.
     */
    fun eseriCopeTasi(id: String): EserCopIslemi? {
        if (yerlesik(id)) return null
        val arr = JSONArray(prefs.getString("pieces", "[]"))
        var kayit: JSONObject? = null
        val kalan = JSONArray()
        for (i in 0 until arr.length()) arr.getJSONObject(i).let { o -> if (kayit == null && o.optString("id") == id) kayit = o else kalan.put(o) }
        val k = kayit ?: return null
        val klasor = File(copKoku, "${dosyaAdi(id)}/$surec-eser-${UUID.randomUUID()}").apply { mkdirs() }
        File(klasor, ESER_KAYDI).writeText(k.toString())
        runCatching { File(dir, id).takeIf { it.isFile }?.let { prefs.edit().putString("silinenOzet|${ozet(it.readBytes())}", id).apply() } }
        prefs.edit().putString("pieces", kalan.toString()).commit()
        dir.listFiles()?.filter { it.isFile && (it.name == id || it.name.startsWith("$id.")) }?.forEach { f -> f.renameTo(File(klasor, f.name)) }
        return EserCopIslemi(id, duz(k.optString("title")), klasor)
    }

    /** Çöpteki eseri kitaplığa ve dosyalarını yerine geri taşır (aynı adla yeni yazılmış dosya varsa yenisi korunur). */
    fun eseriGeriAl(islem: EserCopIslemi): Boolean {
        val kayit = runCatching { JSONObject(File(islem.klasor, ESER_KAYDI).readText()) }.getOrNull() ?: return false
        islem.klasor.listFiles()?.filter { it.name != ESER_KAYDI }?.forEach { f -> File(dir, f.name).let { h -> if (!h.exists()) f.renameTo(h) } }
        val arr = JSONArray(prefs.getString("pieces", "[]"))
        if ((0 until arr.length()).none { arr.getJSONObject(it).optString("id") == islem.eserId }) prefs.edit().putString("pieces", arr.put(kayit).toString()).commit()
        islem.klasor.deleteRecursively(); islem.klasor.parentFile?.delete()
        return true
    }

    /** Geri alma süresi bitti: eserin dosyaları kalıcı silinir; en iyi sonuçlar kalır. */
    fun eseriKesinlestir(islem: EserCopIslemi) { islem.klasor.deleteRecursively(); islem.klasor.parentFile?.delete() }

    /**
     * Silinmiş bir eserin notası (aynı bayt) yeniden içe alınınca eski eserin en iyi sonuçları ve son partisi yeni esere
     * geçer (yeni eserde o partinin sonucu yoksa). Parti kimlikleri aynı notadan aynı çıkar.
     */
    private fun sonuclariDevral(yeniId: String, bytes: ByteArray) {
        val anahtar = "silinenOzet|${ozet(bytes)}"
        val eski = prefs.getString(anahtar, null)?.takeIf { it != yeniId } ?: return
        val best = JSONObject(prefs.getString("best", "{}"))
        best.keys().asSequence().toList().filter { it.startsWith("$eski|") }.forEach { k ->
            val yeni = "$yeniId|${k.removePrefix("$eski|")}"
            if (!best.has(yeni)) best.put(yeni, best.getDouble(k))
        }
        val e = prefs.edit().putString("best", best.toString()).remove(anahtar)
        prefs.getString("lastLine|$eski", null)?.let { if (prefs.getString("lastLine|$yeniId", null) == null) e.putString("lastLine|$yeniId", it) }
        e.apply()
    }

    private fun ozet(b: ByteArray): String = java.security.MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    fun best(pieceId: String, lineId: String): Double? {
        val o = JSONObject(prefs.getString("best", "{}"))
        return if (o.has("$pieceId|$lineId")) o.getDouble("$pieceId|$lineId") else null
    }

    /** Yeni rekor ise kaydeder ve true döner. */
    fun recordScore(pieceId: String, lineId: String, value: Double): Boolean {
        val o = JSONObject(prefs.getString("best", "{}"))
        val key = "$pieceId|$lineId"
        val old = if (o.has(key)) o.getDouble(key) else -1.0
        if (value <= old) return false
        o.put(key, value)
        prefs.edit().putString("best", o.toString()).apply()
        return true
    }

    /** Görev 7 §6.1: bu eser ve partinin son denemeleri (eskiden yeniye, en fazla 10). */
    fun gecmis(pieceId: String, lineId: String): List<com.notauyumu.core.Deneme> =
        com.notauyumu.core.IlerlemeGecmisi.oku(prefs.getString(VeriTasima.GECMIS, null))[com.notauyumu.core.IlerlemeGecmisi.anahtar(pieceId, lineId)].orEmpty()

    /** K-106: bütün eserlerin ve partilerin geçmişi (anahtar "eser|parti"). */
    fun tumGecmis(): Map<String, List<com.notauyumu.core.Deneme>> =
        com.notauyumu.core.IlerlemeGecmisi.oku(prefs.getString(VeriTasima.GECMIS, null))

    /** Görev 7 §6.1: denemeyi geçmişe ekler (en eski düşer); güncel listeyi döner. */
    fun gecmiseEkle(pieceId: String, lineId: String, d: com.notauyumu.core.Deneme): List<com.notauyumu.core.Deneme> {
        val G = com.notauyumu.core.IlerlemeGecmisi
        val hepsi = G.oku(prefs.getString(VeriTasima.GECMIS, null)).toMutableMap()
        val k = G.anahtar(pieceId, lineId)
        val yeni = G.ekle(hepsi[k].orEmpty(), d)
        hepsi[k] = yeni
        prefs.edit().putString(VeriTasima.GECMIS, G.yaz(hepsi)).apply()
        return yeni
    }

    /** Eser, tempo ayarı ([baseTempo]) uygulanmış olarak: çalma, kayıt eşleme ve parti kaydı aynı ekseni kullanır. */
    fun loadTempolu(id: String): Score {
        val raw = load(id)
        val bpm = baseTempo(id)
        return if (bpm != null && raw.tempoBpm > 0) raw.scaled(bpm / raw.tempoBpm) else raw
    }

    /** Eserde kayıt var mı (kayda göre zamanlanmış ya da ayrı parti kaydı): varsayılan "kayıttaki tempo, %100". */
    fun hasRecording(id: String, score: Score): Boolean = score.fromRecording || hasPartRecordings(id)

    /** Eser için kullanıcının girdiği nota temposu (♩/dk); yoksa null. */
    fun baseTempo(pieceId: String): Double? = prefs.getFloat("bpm|$pieceId", -1f).takeIf { it > 0 }?.toDouble()
    fun setBaseTempo(pieceId: String, bpm: Double) = prefs.edit().putFloat("bpm|$pieceId", bpm.toFloat()).apply()

    fun lastLine(pieceId: String): String? = prefs.getString("lastLine|$pieceId", null)
    fun setLastLine(pieceId: String, lineId: String) = prefs.edit().putString("lastLine|$pieceId", lineId).apply()

    /** V12: "Zor aralıkları çalış" geçmişi (yalnız cihazda). */
    fun aralikGecmisi(pieceId: String, lineId: String): com.notauyumu.core.AralikGecmisi =
        com.notauyumu.core.AralikGecmisi.oku(prefs.getString("aralik|$pieceId|$lineId", null))

    fun aralikGecmisiYaz(pieceId: String, lineId: String, h: com.notauyumu.core.AralikGecmisi) =
        prefs.edit().putString("aralik|$pieceId|$lineId", h.yaz()).apply()

    fun loadPrefs(): PracticePrefs {
        val d = PracticePrefs()
        return PracticePrefs(
            tempoPercent = prefs.getInt("tempo", d.tempoPercent),
            toleranceCents = prefs.getInt("tolerans4", d.toleranceCents).takeIf { it == 25 || it == 40 } ?: d.toleranceCents, // Görev 4: eski "tolerance" (20/35/50) okunmaz
            forgiveOctave = prefs.getBoolean("octave2", d.forgiveOctave), // K-018: eski "octave" (varsayılan affet) okunmaz
            ownGain = prefs.getFloat("own", d.ownGain),
            othersGain = prefs.getFloat("others", d.othersGain),
            metronome = prefs.getBoolean("metronome", d.metronome),
            latencyMs = prefs.getInt("latency", d.latencyMs),
            backingGain = prefs.getFloat("backing", d.backingGain),
            accompanimentGain = prefs.getFloat("acc", d.accompanimentGain),
            yeniCanliGosterge = prefs.getBoolean("yeniCanli", d.yeniCanliGosterge),
            kulaklikMikrofonu = prefs.getBoolean("kulaklikMik", d.kulaklikMikrofonu),
        )
    }

    fun savePrefs(p: PracticePrefs) {
        prefs.edit().putInt("tempo", p.tempoPercent).putInt("tolerans4", p.toleranceCents)
            .putBoolean("octave2", p.forgiveOctave).putFloat("own", p.ownGain).putFloat("others", p.othersGain)
            .putBoolean("metronome", p.metronome).putInt("latency", p.latencyMs).putFloat("backing", p.backingGain).putFloat("acc", p.accompanimentGain)
            .putBoolean("yeniCanli", p.yeniCanliGosterge).putBoolean("kulaklikMik", p.kulaklikMikrofonu).apply()
    }

    // ------------------------------------------------------------ Koro Paketi, düzeltme, dışa aktarma

    /** Zip ise ve kökünde paket.json varsa Koro Paketi'dir (içerikten; uzantıya bakılmaz). */
    fun isPackage(bytes: ByteArray): Boolean {
        if (Sihirli.tani(bytes.copyOf(minOf(bytes.size, Sihirli.BAS))) != DosyaTuru.ZIP) return false
        return runCatching {
            java.util.zip.ZipInputStream(bytes.inputStream()).use { z ->
                generateSequence { z.nextEntry }.take(IceSinirlar.ZIP_DOSYA).any { it.name == KoroPaketi.MANIFEST }
            }
        }.getOrDefault(false)
    }

    /** Bellekteki paketi ekler (testler ve eski çağıranlar); asıl yol [importPackageFile]. */
    fun importPackage(bytes: ByteArray): List<PieceEntry> {
        val f = File(IceGirisi.geciciKlasor(context), "bellek-${UUID.randomUUID()}.notauyumu")
        try {
            f.writeBytes(bytes)
            return importPackageFile(f)
        } finally { f.delete() }
    }

    /**
     * Koro Paketi'ndeki bütün eserleri kitaplığa ekler. Aynı paket yeniden açılırsa eserler güncellenir (eser id'si
     * korunur, kişinin en iyi skorları kalır).
     *
     * EK2 E1, atomik içe aktarma: (1) paket geçici klasöre açılır ve çekirdekte doğrulanır ([PaketAcici]); (2) bütün
     * eserlerin dosyaları (nota, çözülmüş sesler) aynı geçici klasörde hazırlanır; (3) ancak hepsi hazırsa dosyalar eser
     * klasörüne taşınır ve kitaplık listesi tek yazımla güncellenir. (1) ya da (2) başarısızsa eser klasörüne ve listeye
     * hiçbir şey yazılmamıştır; geçici klasör silinir.
     */
    fun importPackageFile(paket: File): List<PieceEntry> {
        // GOREV-6 D5: yer yoksa hiçbir şey yazılmadan durulur (ses çözülünce büyür)
        Depolama.denetle(context, dir, paket.length() * 6L)
        val is_ = File(IceGirisi.geciciKlasor(context), "paket-${UUID.randomUUID()}")
        try {
            val pkg = when (val s = PaketAcici.ac(paket, File(is_, "acik"))) {
                is IceSonuc.Ret -> throw IceRetHatasi(s.hata, Amac.KORO_PAKETI)
                is IceSonuc.Tamam -> s.deger
            }
            val hazir = File(is_, "hazir").apply { mkdirs() }
            class Hazir(val id: String, val entry: PieceEntry, val json: JSONObject)
            val out = ArrayList<Hazir>()
            for (e in pkg.manifest.pieces) {
                val score = pkg.notalar[e.id] ?: continue
                if (score.lines.isEmpty()) continue
                val id = "nuk-" + e.id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(60)
                File(hazir, "$id.json").writeText(ScoreCodec.encode(score))
                // Ana eşlik: partisiz (tutti) kayıt; yoksa, nota bir kayda göre zamanlanmışsa ve tek eşlik kaydı varsa (eski
                // biçim) o. Öbür durumlarda partili kayıtların hepsi parti kaydıdır (Ek görev 3 §4).
                val eslikler = e.audio.filter { it.role == PaketSes.ROLE_BACKING }
                val anaEslik = eslikler.firstOrNull { it.lineId == null } ?: eslikler.singleOrNull()?.takeIf { score.fromRecording }
                val partiSesleri = e.audio.filter { it.role == PaketSes.ROLE_BACKING && it.lineId != null && it !== anaEslik && score.lines.any { l -> l.id == it.lineId } }
                // Çözülemeyen ses eseri düşürmez (önceki davranış): o kayıt olmadan eklenir
                fun sesYaz(a: PaketSes, hedef: File) {
                    val f = pkg.dosya(a.path) ?: return
                    runCatching {
                        val pcm = AudioDecoder.decode(context, Uri.fromFile(f)) {}
                        val off = (a.offsetSec * AudioDecoder.TARGET_RATE).toInt().coerceIn(0, 60 * AudioDecoder.TARGET_RATE)
                        pcmYaz(hedef, if (off > 0) FloatArray(off) + pcm else pcm)
                    }.onFailure { if (Depolama.doluMu(it)) throw it }
                }
                for (a in partiSesleri) sesYaz(a, File(hazir, partiDosyasi(id, a.lineId!!).name))
                // Görev 7 §6.2: hazırlayanın hesapladığı arka plan oranı pakette gelir; korist cihazında yeniden hesaplanmaz
                for (a in partiSesleri) arkaPlanOraniYaz(id, a.lineId!!, a.arkaPlanOrani)
                anaEslik?.let { sesYaz(it, File(hazir, "$id.pcm")) }
                val composer = listOfNotNull(e.composer?.takeIf { it.isNotBlank() }, context.getString(R.string.kaynak_koro_paketi, pkg.manifest.title)).joinToString(", ")
                val o = JSONObject()
                    .put("id", id).put("title", e.title).put("composer", composer)
                    .put("lines", JSONArray(score.lines.map { it.name })).put("addedAt", System.currentTimeMillis())
                    .put("rec", score.fromRecording).put("pkg", true)
                out += Hazir(id, PieceEntry(id, e.title, composer, score.lines.map { it.name }, o.getLong("addedAt"), false, score.fromRecording), o)
            }
            if (out.isEmpty()) throw IceRetHatasi(IceHata(IceHataKodu.PAKETTE_ESER_YOK, DosyaTuru.KORO_PAKETI, "no-singable-piece"), Amac.KORO_PAKETI)
            // Yerleştirme: aynı eserin eski türev dosyaları (ses, etkinlik, parti kayıtları, ortak eksen) kalkar, yenileri taşınır
            for (h in out) {
                dir.listFiles()?.filter { f -> f.name == "${h.id}.pcm" || f.name == "${h.id}.act" || f.name == "${h.id}.eksen.json" || (f.name.startsWith("${h.id}.parti-") && f.name.endsWith(".pcm")) }?.forEach { it.delete() }
                hazir.listFiles()?.filter { it.name.startsWith("${h.id}.") }?.forEach { f ->
                    val hedef = File(dir, f.name)
                    if (!f.renameTo(hedef)) { f.copyTo(hedef, overwrite = true); f.delete() }
                }
            }
            val arr = JSONArray(prefs.getString("pieces", "[]"))
            val yeniIdler = out.map { it.id }.toSet()
            val kept = JSONArray()
            for (i in 0 until arr.length()) if (arr.getJSONObject(i).getString("id") !in yeniIdler) kept.put(arr.getJSONObject(i))
            out.forEach { kept.put(it.json) }
            prefs.edit().putString("pieces", kept.toString()).apply()
            return out.map { it.entry }
        } finally {
            is_.deleteRecursively()
        }
    }

    /** Eserin tempo ayarı uygulanmış hâli (paylaşım için). */
    private fun forExport(id: String): Score {
        val raw = load(id)
        val bpm = baseTempo(id)
        // Görev 4 B: parti kayıtları ilk kaydın zamanındaysa eser de o zamanla (açılmış) gider
        if (!raw.fromRecording && eksenOku(id) != null && hasPartRecordings(id)) return calinacak(id).first
        return if (bpm != null && raw.tempoBpm > 0 && !raw.fromRecording) raw.scaled(bpm / raw.tempoBpm) else raw
    }

    fun hasBacking(id: String) = File(dir, "$id.pcm").exists()

    /**
     * Seçilen eserlerden Koro Paketi üretir. [withAudio] açıksa eşlik kaydı AAC olarak eklenir
     * (her yerde, iPhone'da da çalar). Dosya önbellekteki "paylas" klasörüne yazılır.
     */
    fun exportPackage(ids: List<String>, title: String, withAudio: Boolean, progress: (Float, String) -> Unit = { _, _ -> }): File {
        val parcalar = ids.mapIndexedNotNull { i, id -> paketEseri(i, ids.size, id, withAudio, progress) }
        val outDir = File(context.cacheDir, "paylas").apply { deleteRecursively(); mkdirs() }
        return paketYaz(title, parcalar, java.time.Instant.now().toString().substringBefore('.') + "Z", outDir).also {
            progress(1f, context.getString(R.string.asama_hazir))
        }
    }

    /** EK2 E4: paketin bir eseri (manifest kaydı, zip içindeki dosyalar, nota biçimi sürümü). */
    class PaketParcasi(val eser: PaketEser, val dosyalar: Map<String, ByteArray>, val surum: Int)

    /**
     * EK2 E4: paketin [i]. eserini hazırlar (ağır işte "eser-i" adımı; ses sıkıştırma burada). Eser kitaplıkta yoksa null.
     */
    fun paketEseri(i: Int, n: Int, id: String, withAudio: Boolean, progress: (Float, String) -> Unit): PaketParcasi? {
        val entry = entries().firstOrNull { it.id == id } ?: return null
        val files = LinkedHashMap<String, ByteArray>()
        progress(i.toFloat() / n, context.getString(R.string.asama_eser_hazirlaniyor, entry.title))
        val score = forExport(id)
        val sp = KoroPaketi.scorePathFor(i)
        val xp = KoroPaketi.musicXmlPathFor(i)
        files[sp] = ScoreCodec.encode(score).encodeToByteArray()
        files[xp] = MusicXmlWriter.write(score).encodeToByteArray()
        val audio = ArrayList<PaketSes>()
        if (withAudio && score.fromRecording && hasBacking(id)) {
            progress((i + 0.5f) / n, context.getString(R.string.asama_calisma_sesi_sikistiriliyor))
            val ap = KoroPaketi.audioPathFor(i, 0, "m4a")
            val tmp = File(context.cacheDir, "paket-ses-out.m4a")
            AacEncoder.encode(backing(id)!!.samples, AudioDecoder.TARGET_RATE, tmp)
            files[ap] = tmp.readBytes(); tmp.delete()
            audio += PaketSes(ap, "audio/mp4", context.getString(R.string.calisma_sesi), null, PaketSes.ROLE_BACKING, 0.0)
        }
        // Ek görev 3 §4: ayrı parti kayıtları (eserin zaman ekseninde; eski okuyucular yalnız ilk eşliği kullanır)
        if (withAudio) partRecordings(id).forEachIndexed { k, b ->
            progress((i + 0.7f) / n, context.getString(R.string.asama_parti_kayitlari_sikistiriliyor))
            val ap = KoroPaketi.audioPathFor(i, k + 1, "m4a")
            val tmp = File(context.cacheDir, "paket-parti-out.m4a")
            AacEncoder.encode(b.samples, AudioDecoder.TARGET_RATE, tmp)
            files[ap] = tmp.readBytes(); tmp.delete()
            audio += PaketSes(ap, "audio/mp4", context.getString(R.string.parti_kaydi_adi, score.lines.firstOrNull { it.id == b.lineId }?.name ?: context.getString(R.string.parti)), b.lineId, PaketSes.ROLE_BACKING, 0.0,
                b.lineId?.let { arkaPlanOrani(id, it) })
        }
        val eser = PaketEser(id, score.title, score.composer, score.tempoBpm, score.lines.map { it.name }, sp, xp, audio)
        return PaketParcasi(eser, files, ScoreCodec.surum(score))
    }

    /**
     * EK2 E4: hazırlanmış eserlerden paket dosyasını [klasor]'e yazar ("zip" adımı). [olusturma] iş hazırlanırken
     * sabitlenir: aynı girdi aynı baytları verir.
     */
    fun paketYaz(title: String, parcalar: List<PaketParcasi>, olusturma: String, klasor: File): File {
        if (parcalar.isEmpty()) throw ScoreFormatException(context.getString(R.string.eser_secilmedi))
        val pieces = parcalar.map { it.eser }
        val files = LinkedHashMap<String, ByteArray>().apply { parcalar.forEach { putAll(it.dosyalar) } }
        // EK3 X3: alt partili eser varsa paket sürüm 2 (eski uygulama "güncelle" der); yoksa sürüm 1, eski uygulamalar açar
        val surum = parcalar.maxOfOrNull { it.surum } ?: KoroPaketi.ALT_PARTISIZ
        val manifest = PaketManifest(title.ifBlank { pieces.first().title }, pieces, "Nota Uyumu", olusturma, surum)
        klasor.mkdirs()
        val f = File(klasor, safeFileName(manifest.title) + "." + KoroPaketi.EXTENSION)
        f.outputStream().use { PaketZip.write(it, manifest, files) }
        return f
    }

    /** Eseri MusicXML olarak yazar (MuseScore'da açmak için). */
    fun exportMusicXml(id: String): File {
        val score = forExport(id)
        val outDir = File(context.cacheDir, "paylas").apply { deleteRecursively(); mkdirs() }
        return File(outDir, safeFileName(score.title) + ".musicxml").apply { writeText(MusicXmlWriter.write(score)) }
    }

    /** Düzeltilmiş notayı kaydeder; parti adları kitaplık özetinde de güncellenir. */
    /** Düzeltme taslağı (kaydedilmemiş düzeltmeler); uygulama beklenmedik kapanırsa düzeltme ekranı buradan sürer. */
    fun saveDraft(id: String, score: Score) {
        if (yerlesik(id)) return
        val f = File(dir, "$id.taslak.json"); val tmp = File(dir, "$id.taslak.tmp")
        tmp.writeText(ScoreCodec.encode(score)); tmp.renameTo(f)
    }

    fun loadDraft(id: String): Score? = File(dir, "$id.taslak.json").takeIf { it.exists() }?.let { runCatching { ScoreCodec.decode(it.readText()) }.getOrNull() }

    fun deleteDraft(id: String) { File(dir, "$id.taslak.json").delete() }

    fun saveEdited(id: String, score: Score) {
        require(!yerlesik(id))
        atomikYaz(File(dir, "$id.json"), ScoreCodec.encode(score))
        val arr = JSONArray(prefs.getString("pieces", "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getString("id") == id) o.put("lines", JSONArray(score.lines.map { it.name }))
        }
        prefs.edit().putString("pieces", arr.toString()).apply()
    }

    // ---------------------------------------------------------------- EK3 X3: alt partiler

    /**
     * [partName] partisini ikiye böler ([com.notauyumu.core.AltParti.bol]; [yol] null ise önerilen yol) ve eseri kaydeder.
     * Akordan ya da ortak yolla bölünen partinin kaydı varsa 1. alt partiye bağlanır (dosya adı değişir, ses aynı). Dönen:
     * (yeni eser, kaydı taşınan alt partinin adı ya da null).
     */
    fun altPartiBol(id: String, partName: String, yol: com.notauyumu.core.AltPartiYolu?): Pair<Score, String?> {
        val eski = load(id)
        val yeni = com.notauyumu.core.AltParti.bol(eski, partName, yol)
        if (yeni === eski) throw ScoreFormatException(context.getString(R.string.alt_parti_bolunemedi))
        var tasinan: String? = null
        for (l in yeni.lines) {
            val b = l.altParti ?: continue
            if (b.no == 1 && l.id != b.eskiId) partiDosyasi(id, b.eskiId).takeIf { it.exists() }?.let { f -> if (f.renameTo(partiDosyasi(id, l.id))) tasinan = l.name }
        }
        saveEdited(id, yeni)
        return yeni to tasinan
    }

    /** Bölmeyi kaldırır. Alt partilerden birinin kaydı varsa kaldırılmaz (kayıt hangi partiye ait olur, bilinemez). */
    fun altPartiBirlestir(id: String, grup: String): Score {
        val eski = load(id)
        if (eski.lines.any { it.altParti?.grup == grup && partiDosyasi(id, it.id).exists() }) throw ScoreFormatException(context.getString(R.string.alt_parti_kayit_var))
        val yeni = com.notauyumu.core.AltParti.birlestir(eski, grup)
        saveEdited(id, yeni)
        return yeni
    }

    // ---------------------------------------------------------------- EK3 X3 (c): notada olmayan bölünme, kayıttan alt parti

    /** [lineId] alt partisinin saklı kaydının dosyası (ağır işin girdisi; testler aynı dosyayı kancayla çözer). Yoksa null. */
    fun altKayitDosyasi(id: String, lineId: String): File? = partiDosyasi(id, lineId).takeIf { it.isFile }

    /** Alt partinin saklı kaydını Basic Pitch ile çözer (ağır işin "çöz" adımı). */
    fun altKayitCoz(id: String, lineId: String, progress: (Float, String) -> Unit): BasicPitch.Activations {
        val f = altKayitDosyasi(id, lineId) ?: throw ScoreFormatException(context.getString(R.string.alt_kayit_kayit_yok))
        progress(0f, context.getString(R.string.asama_kayit_okunuyor))
        return sestenEtkinlik(pcmOku(f), progress)
    }

    /**
     * Kayıttan alt parti önerisi ([com.notauyumu.core.align.KayittanAltPartiCikarma]): perde kayıttan, ritim portenin
     * ritmine hizalı. Eser değişmez; kabul [altKayitKabul]. Kayıt partiye benzemiyorsa null.
     */
    fun altKayittanOneri(id: String, lineId: String, act: BasicPitch.Activations): com.notauyumu.core.KayittanAltParti.Oneri? =
        com.notauyumu.core.align.KayittanAltPartiCikarma.cikar(load(id), lineId, act)?.oneri

    /** Önerinin kabulü: yalnız [lineId] alt partisinin notaları değişir; grubun iki hattı "kayıttan" yolunda. */
    fun altKayitKabul(id: String, lineId: String, notalar: List<com.notauyumu.core.Note>): Score {
        val yeni = com.notauyumu.core.KayittanAltParti.kabulEt(load(id), lineId, notalar)
        saveEdited(id, yeni)
        return yeni
    }

    /** Hazırlama sırasında saklanan kayıt çözümlemesi (yoksa null). */
    fun activations(id: String): com.notauyumu.core.transcribe.BasicPitch.Activations? =
        File(dir, "$id.act").takeIf { it.exists() }?.let { runCatching { ActivationStore.decode(it.readBytes()) }.getOrNull() }

    private fun safeFileName(s: String): String =
        s.replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), " ").trim().take(60).ifEmpty { "Nota Uyumu" }

    fun displayNameOf(uri: Uri): String? = displayName(uri)

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment
}
