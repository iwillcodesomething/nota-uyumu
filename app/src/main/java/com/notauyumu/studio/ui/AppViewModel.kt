package com.notauyumu.studio.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import com.notauyumu.studio.R
import androidx.lifecycle.viewModelScope
import com.notauyumu.core.ArrangementBuilder
import com.notauyumu.core.BackingTrack
import com.notauyumu.core.Grade
import com.notauyumu.core.MixSettings
import com.notauyumu.core.Note
import com.notauyumu.core.PerformanceReport
import com.notauyumu.core.Pitch
import com.notauyumu.core.PitchSample
import com.notauyumu.core.Score
import com.notauyumu.core.ScoreFormatException
import com.notauyumu.core.formaGoreAc
import com.notauyumu.core.Scorer
import com.notauyumu.core.ScoringSettings
import com.notauyumu.core.TuningTracker
import com.notauyumu.core.VoiceLine
import com.notauyumu.studio.audio.PracticeEngine
import com.notauyumu.studio.data.Library
import com.notauyumu.studio.data.PageLoader
import com.notauyumu.studio.data.PieceEntry
import com.notauyumu.studio.data.PracticePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface Screen {
    data object Library : Screen
    data object Piece : Screen
    data object Practice : Screen
    data object Result : Screen
    data object Edit : Screen
    data object Form : Screen
}

/** Paylaşılacak dosya: arayüz bunu sistem paylaşım penceresiyle açar (WhatsApp vb.). */
data class ShareRequest(val file: java.io.File, val mime: String, val text: String)

/** Nota düzeltme ekranının durumu. Her işlem yeni bir Score üretir; geri alma yığını tutulur. */
class EditorState(val entry: PieceEntry, initial: Score, val act: com.notauyumu.core.transcribe.BasicPitch.Activations?) {
    var score by mutableStateOf(initial)
    var lineId by mutableStateOf(initial.lines.first().id)
    var selected by mutableStateOf<com.notauyumu.core.edit.ScoreEditor.Ref?>(null)
    var hints by mutableStateOf<Map<String, List<com.notauyumu.core.align.ScoreAligner.NoteHint>>>(emptyMap())
    var dirty by mutableStateOf(false)
    val undo = ArrayDeque<Score>()
    val line: VoiceLine get() = score.lines.first { it.id == lineId }
}

/** Form düzenleyicinin durumu (Görev 3 A.3). Her işlem yeni bir Form üretir; geri alma yığını tutulur. */
class FormDuzenState(val entry: PieceEntry, olcuEtiketleri: List<String>, ilk: com.notauyumu.core.Form) {
    val etiketler: List<String> = olcuEtiketleri
    var form by mutableStateOf(ilk)
    var secili by mutableStateOf<Int?>(null)
    var dirty by mutableStateOf(false)
    /** Değişiklik varken geri tuşuna basıldı: kaydet/kaydetme sorusu. */
    var cikisSor by mutableStateOf(false)
    val undo = ArrayDeque<com.notauyumu.core.Form>()
    val sorunlar: List<com.notauyumu.core.FormDuzenleyici.Sorun> get() = com.notauyumu.core.FormDuzenleyici.denetle(form, etiketler.size)
    val calmaSirasi: List<Int> get() = com.notauyumu.core.FormDuzenleyici.calmaSirasi(form, etiketler.size)
}

enum class Mode { LISTEN, SING }

/** Söyleme yolu (K-024): kulaklıkla tam eşlik, eşliksiz (başlangıç notasından sonra sessiz) ya da deneysel hoparlör. */
enum class SoyleYolu { KULAKLIK, ESLIKSIZ, HOPARLOR }

/**
 * Kulaklık takılı değilken (ya da anlaşılamadığında) "Söyle"nin sorusu. [bekliyor]: kullanıcı "Kulaklık tak"ı seçti,
 * kulaklık algılanınca (ya da "Başla"ya basınca) kulaklıklı oturum başlar.
 */
class SoyleSorusu(val belirsiz: Boolean) { var bekliyor by mutableStateOf(false) }

/** Çizim için zenginleştirilmiş canlı ölçüm. [shownMidi] oktav katlaması uygulanmış perdedir. */
data class LiveSample(val timeSec: Double, val shownMidi: Double?, val grade: Grade)

/**
 * [score]: çalınacak hâli (form açılmış: tekrarlar, dolaplar, D.S./D.C. sırasıyla); [yazili]: notada yazıldığı sırayla
 * (form düzenleyici ve ölçü sayısı için).
 */
class LoadedPiece(val entry: PieceEntry, val score: Score, val yazili: Score = score) {
    var backing: BackingTrack? = null
    /** Perdesi korunarak esnetilmiş kayıtlar (tempo yüzdesi → kayıt). */
    val stretched = HashMap<Int, BackingTrack>()
    /** Ek görev 3 §4: ayrı parti kayıtları (%100) ve tempo yüzdesine göre esnetilmişleri. */
    var partiKayitlari: List<BackingTrack>? = null
    val partiEsnetilmis = HashMap<Int, List<BackingTrack>>()
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val library = Library(app)

    /** Arayüz metni strings.xml'den (tek kaynak). */
    private fun m(@StringRes id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)

    var screen by mutableStateOf<Screen>(Screen.Library); private set
    var entries by mutableStateOf(library.entries()); private set
    private var ileti by mutableStateOf<String?>(null)
    /** Kullanıcıya gösterilecek kısa ileti. Arayüz gösterdikten sonra null yapar; her ileti sorun raporu geçmişine de yazılır. */
    var message: String?
        get() = ileti
        set(v) {
            if (v != null) { iletiGecmisi.addLast(v); if (iletiGecmisi.size > 15) iletiGecmisi.removeFirst() }
            ileti = v
        }
    /** Sorun raporu için son kullanıcı iletileri (en çok 15). */
    private val iletiGecmisi = ArrayDeque<String>()

    /** Sürüm değiştiyse açılışta bir kez gösterilen "Yenilikler". */
    var yenilikler by mutableStateOf<String?>(null)
    val surum: String get() = com.notauyumu.studio.data.SorunRaporu.surum(getApplication()).first

    fun yenilikleriAc() { yenilikler = runCatching { getApplication<Application>().assets.open("yenilikler.txt").bufferedReader().readText() }.getOrNull() }

    private fun yeniliklerKontrol() {
        val sp = getApplication<Application>().getSharedPreferences("surum", android.content.Context.MODE_PRIVATE)
        if (sp.getString("gorulen", null) != surum) { yenilikleriAc(); sp.edit().putString("gorulen", surum).apply() }
    }

    /** Sorun raporunu paylaşma ekranına verir (metin dosyası + metnin kendisi). */
    fun sorunBildir() {
        val ctx = getApplication<Application>()
        val metin = com.notauyumu.studio.data.SorunRaporu.olustur(ctx, iletiGecmisi.toList(), entries.size, screen.javaClass.simpleName)
        val f = java.io.File(java.io.File(ctx.cacheDir, "paylas").apply { mkdirs() }, "sorun-raporu.txt").apply { writeText(metin) }
        share = ShareRequest(f, "text/plain", metin)
    }
    var busy by mutableStateOf(false); private set

    var piece by mutableStateOf<LoadedPiece?>(null); private set
    var lineId by mutableStateOf<String?>(null); private set
    var prefs by mutableStateOf(library.loadPrefs()); private set
    /** Çalışılacak ölçü aralığı (1 tabanlı, kapalı). */
    var range by mutableStateOf(1..1); private set

    // --- oturum durumu ---
    var mode by mutableStateOf(Mode.SING); private set
    var session: SessionView? by mutableStateOf(null); private set
    /** Çizimi tetiklemek için her karede artar. */
    var frame by mutableLongStateOf(0L); private set
    var report by mutableStateOf<PerformanceReport?>(null); private set
    var newRecord by mutableStateOf(false); private set

    private var engine: PracticeEngine? = null

    // --- söyleme yolu seçimi (K-024)
    var soyleSorusu by mutableStateOf<SoyleSorusu?>(null); private set
    private val esliksizAyar get() = getApplication<Application>().getSharedPreferences("esliksiz", android.content.Context.MODE_PRIVATE)
    /** Eşliksiz söylerken başlangıçta akor da çalsın mı (cihazda saklanır). */
    var esliksizAkor by mutableStateOf(runCatching { esliksizAyar.getBoolean("akor", false) }.getOrDefault(false)); private set
    fun esliksizAkorAyarla(v: Boolean) { esliksizAkor = v; esliksizAyar.edit().putBoolean("akor", v).apply() }
    /** Yalnız cihaz testleri: mikrofon yerine enjekte ses. */
    internal var testMikrofonu: com.notauyumu.studio.audio.MikrofonKaynagi? = null

    /** "Kulaklık tak": kulaklık algılanınca kulaklıklı oturum kendiliğinden başlar. */
    fun kulaklikTak() {
        val soru = soyleSorusu ?: return
        if (kulaklikDurumu() == com.notauyumu.core.KulaklikDurumu.TAKILI) { soyleSecildi(SoyleYolu.KULAKLIK); return }
        soru.bekliyor = true
        kulaklikBekle()
    }

    /** Sorudan seçilen yolla oturumu başlatır ("Eşliksiz söyle" ya da beklerken "Başla"). */
    fun soyleSecildi(yol: SoyleYolu) {
        soyleSorusunuKapat()
        startSession(Mode.SING, yol)
    }

    fun soyleSorusunuKapat() {
        soyleSorusu = null
        bekleyenIzci?.let { izci -> runCatching { sesYoneticisi().unregisterAudioDeviceCallback(izci) } }
        bekleyenIzci = null
    }

    private var bekleyenIzci: android.media.AudioDeviceCallback? = null

    private fun kulaklikBekle() {
        if (bekleyenIzci != null) return
        val izci = object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(d: Array<out android.media.AudioDeviceInfo>) {
                if (soyleSorusu?.bekliyor == true && kulaklikDurumu() == com.notauyumu.core.KulaklikDurumu.TAKILI) soyleSecildi(SoyleYolu.KULAKLIK)
            }
        }
        runCatching { sesYoneticisi().registerAudioDeviceCallback(izci, android.os.Handler(android.os.Looper.getMainLooper())) }.onSuccess { bekleyenIzci = izci }
    }

    /** Söyle'ye basılınca yol: kulaklık takılıysa kulaklıklı; değilse soru gösterilir (null döner). */
    private fun soyleYolu(): SoyleYolu? {
        val d = kulaklikDurumu()
        if (d == com.notauyumu.core.KulaklikDurumu.TAKILI) return SoyleYolu.KULAKLIK
        if (com.notauyumu.studio.audio.HoparlorDeneysel.acik) return SoyleYolu.HOPARLOR
        if (screen == Screen.Result) screen = Screen.Piece
        soyleSorusu = SoyleSorusu(belirsiz = d == com.notauyumu.core.KulaklikDurumu.BELIRSIZ)
        return null
    }
    /** Hoparlör modu kalibrasyon durumu (söyleme ekranında gösterilir). */
    val hoparlorDurumu: String? get() = engine?.let { e -> e.hoparlorDurumuKaynak?.let { m(it) } ?: e.hoparlorDurumu }

    // --- düzeltme, paylaşım, eser hazırlama ---
    var editor by mutableStateOf<EditorState?>(null); private set
    var share by mutableStateOf<ShareRequest?>(null)

    init { yeniliklerKontrol() }
    /** "Eser hazırla" adımı: 1 nota, 2 çalışma sesi, 3 düzeltme, 4 paylaşım. null: akış dışında. */
    var prepareStep by mutableStateOf<Int?>(null)

    // --- ses kaydından içe aktarma ---
    /** Seçilmiş ama türü henüz sorulmamış ses dosyası. */
    var pendingAudio by mutableStateOf<Uri?>(null)
    /** İçe aktarma sürüyorsa ilerleme (0..1) ve aşama. */
    var importProgress by mutableStateOf<Pair<Float, String>?>(null); private set

    /** Uzun işlemin (nota okuma, kayıt çözümleme, paket) kullanıcı tarafından iptali. */
    class Iptal : RuntimeException("iptal")
    @Volatile private var iptalIstendi = false
    fun cancelImport() { iptalIstendi = true }

    /** İlerleme bildirimi; iptal istendiyse işi bir sonraki adımda durdurur (ilerleme her sayfada/pencerede çağrılır). */
    private fun ilerleme(): (Float, String) -> Unit {
        iptalIstendi = false
        return { f, label ->
            if (iptalIstendi) throw Iptal()
            viewModelScope.launch(Dispatchers.Main) { importProgress = f to label }
        }
    }

    /** İçe aktarma penceresinin başlığı. */
    var importTitle by mutableStateOf(m(R.string.baslik_kayit_cozumleniyor)); private set

    /** PDF ya da fotoğraf(lar)dan nota okur; tamamen telefonda. */
    /** PDF'in metin katmanından tempo (en çok 64 MB okunur); bulunamazsa null. */
    private fun pdfTempo(ctx: Application, uri: Uri): com.notauyumu.core.PdfTempo.Sonuc? = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use { inp ->
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(65536)
            while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); if (out.size() > 64 shl 20) return@runCatching null }
            com.notauyumu.core.PdfTempo.oku(out.toByteArray())
        }
    }.getOrNull()

    fun importScanned(uris: List<Uri>, kind: PageLoader.Kind = PageLoader.Kind.IMAGE) {
        if (uris.isEmpty() || importProgress != null) return
        var okunanTempo: Double? = null
        importTitle = m(R.string.baslik_nota_okunuyor)
        importProgress = 0f to m(R.string.asama_sayfalar_aciliyor)
        viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val entry = withContext(Dispatchers.Default) {
                    val report = ilerleme()
                    val pages = if (kind == PageLoader.Kind.PDF) PageLoader.pdfPages(ctx, uris.first()) { report(it * 0.05f, m(R.string.asama_pdf_sayfalari)) }
                    else uris.mapIndexed { i, u -> report(0.05f * i / uris.size, m(R.string.asama_fotograf_aciliyor, i + 1)); PageLoader.image(ctx, u) }
                    val title = library.displayNameOf(uris.first())?.substringBeforeLast('.')?.takeIf { kind == PageLoader.Kind.PDF } ?: m(R.string.fotograftan_okunan_nota)
                    val e = library.importScanned(title, pages) { f, label -> report(0.05f + f * 0.95f, label) }
                    // UYUM #186: PDF'in metin katmanındaki tempo işareti ("♩ = 112", "Andante"); taranmış PDF'te yoktur
                    if (kind == PageLoader.Kind.PDF) pdfTempo(ctx, uris.first())?.let { t -> library.setBaseTempo(e.id, t.bpm); okunanTempo = t.bpm }
                    e
                }
                entries = library.entries()
                importProgress = null
                if (prepareStep != null) prepareStep = 2
                openPiece(entry)
                okunanTempo?.let { message = m(R.string.tempo_pdften_okundu, it.roundToInt()) }
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: OutOfMemoryError) {
                message = m(R.string.bellek_yetmedi)
            } catch (e: Throwable) {
                message = m(R.string.nota_okunamadi, e.message ?: e.javaClass.simpleName)
            } finally {
                importProgress = null
            }
        }
    }

    fun importRecording(uri: Uri, kind: Library.RecordingKind, voices: Int) {
        importTitle = m(R.string.baslik_kayit_cozumleniyor)
        pendingAudio = null
        if (importProgress != null) return
        importProgress = 0f to m(R.string.asama_basliyor)
        viewModelScope.launch {
            try {
                val entry = withContext(Dispatchers.Default) {
                    val rep = ilerleme(); library.importRecording(uri, kind, voices) { f, label -> rep(f, label) }
                }
                entries = library.entries()
                importProgress = null
                openPiece(entry)
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                message = m(R.string.kayit_cozumlenemedi, e.message ?: e.javaClass.simpleName)
            } finally {
                importProgress = null
            }
        }
    }

    /** Analiz edilmiş, onay bekleyen kayıt (özet penceresi açık). */
    var kayitTaslagi by mutableStateOf<com.notauyumu.studio.data.Library.KayitTaslagi?>(null)

    /**
     * Açık nota için referans kaydı (Ek görev 3 §1.5): kayıt çözümlenir ve notaya eşlenir; özet ("Bas partisi,
     * ölçü 1–64, notadan 1 yarım ses yüksek") gösterilir. Kullanıcı onaylarsa ya da düzeltirse yeni "· kayıtla" eseri açılır.
     */
    fun importAligned(uri: Uri) {
        val p = piece ?: return
        kayitIsi(m(R.string.baslik_kayit_eslestiriliyor)) {
            val rep = ilerleme(); library.analyzeRecording(p.entry.id, uri) { f, label -> rep(f, label) }
        }
    }

    /** Özette partiler ya da ton farkı yanlışsa: kullanıcının seçimiyle yeniden eşle. */
    fun kayitDuzelt(partiler: List<String>, yarimSes: Int) {
        val t = kayitTaslagi ?: return
        kayitIsi(m(R.string.baslik_yeniden_eslestiriliyor)) { library.reanalyze(t, partiler, yarimSes) }
    }

    /** Parti kayıtları değişince ekran yeniden sorar. */
    var partiKayitSurumu by mutableIntStateOf(0)

    fun partiKaydiVar(): Boolean = piece?.let { library.hasPartRecordings(it.entry.id) } == true

    /** Ek görev 3 §4: bir partinin ayrı kaydı (parti kendiliğinden bulunur, kayıt eserin zamanına oturtulur). */
    fun partiKaydiEkle(uri: Uri) {
        val p = piece ?: return
        if (importProgress != null) return
        importTitle = m(R.string.baslik_parti_kaydi_ekleniyor)
        importProgress = 0f to m(R.string.asama_basliyor)
        viewModelScope.launch {
            try {
                val (_, metin) = withContext(Dispatchers.Default) {
                    val rep = ilerleme(); library.addPartRecording(p.entry.id, uri, null) { f, l -> rep(f, l) }
                }
                p.partiKayitlari = null; p.partiEsnetilmis.clear(); partiKayitSurumu++
                // Görev 4 B: ilk parti kaydı ortak ekseni kurdu; eser o kaydın zamanını izler
                val (score, yazili) = withContext(Dispatchers.IO) { library.calinacak(p.entry.id) }
                if (piece === p) {
                    piece = LoadedPiece(p.entry, score, yazili).also { it.backing = p.backing }
                    if (range.last > score.measures.size) range = 1..score.measures.size
                }
                if (prefs.tempoPercent != 100) updatePrefs(prefs.copy(tempoPercent = 100))
                message = metin
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                message = m(R.string.parti_kaydi_eklenemedi, e.message ?: e.javaClass.simpleName)
            } finally { importProgress = null }
        }
    }

    fun partiKayitlariniSil() {
        val p = piece ?: return
        library.deletePartRecordings(p.entry.id)
        p.partiKayitlari = null; p.partiEsnetilmis.clear(); partiKayitSurumu++
        // Görev 4 B: eser ilk parti kaydının zamanını izliyorduysa notanın kendi zamanına döner
        val (score, yazili) = library.calinacak(p.entry.id)
        piece = LoadedPiece(p.entry, score, yazili).also { it.backing = p.backing }
        if (range.last > score.measures.size) range = 1..score.measures.size
        message = m(R.string.parti_kayitlari_kaldirildi)
    }

    fun kayitVazgec() { kayitTaslagi = null }

    fun kayitOnayla() {
        val t = kayitTaslagi ?: return
        kayitTaslagi = null
        importTitle = m(R.string.baslik_kayit_ekleniyor)
        importProgress = 0.95f to m(R.string.asama_kaydediliyor)
        viewModelScope.launch {
            try {
                val entry = withContext(Dispatchers.Default) { library.commitAligned(t) }
                entries = library.entries()
                importProgress = null
                if (prepareStep != null) { prepareStep = 3; openEditor(entry) } else openPiece(entry)
            } catch (e: Throwable) {
                message = m(R.string.kayit_eklenemedi, e.message ?: e.javaClass.simpleName)
            } finally { importProgress = null }
        }
    }

    private fun kayitIsi(baslik: String, is_: suspend () -> com.notauyumu.studio.data.Library.KayitTaslagi) {
        if (importProgress != null) return
        importTitle = baslik
        importProgress = 0f to m(R.string.asama_basliyor)
        viewModelScope.launch {
            try {
                kayitTaslagi = withContext(Dispatchers.Default) { is_() }
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                message = m(R.string.eslestirme_yapilamadi, e.message ?: e.javaClass.simpleName)
            } finally {
                importProgress = null
            }
        }
    }

    // ---------------------------------------------------------------- kitaplık

    fun import(uri: Uri) {
        if (busy || importProgress != null) return
        val kind = runCatching { PageLoader.kindOf(getApplication(), uri) }.getOrDefault(PageLoader.Kind.MUSICXML)
        if (kind != PageLoader.Kind.MUSICXML) { importScanned(listOf(uri), kind); return }
        busy = true
        viewModelScope.launch {
            try {
                val entry = withContext(Dispatchers.IO) { library.import(uri) }
                entries = library.entries()
                openPiece(entry)
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Exception) {
                message = m(R.string.dosya_acilamadi)
            } finally {
                busy = false
            }
        }
    }

    fun openPiece(entry: PieceEntry) {
        viewModelScope.launch {
            busy = true
            try {
                // Görev 3 A: dinleme, söyleme ve puanlama formu açılmış sırayla yapılır (Görev 4 B: parti kaydı eksen
                // kurduysa o kaydın zamanıyla)
                val (score, yazili) = withContext(Dispatchers.IO) { library.calinacak(entry.id) }
                piece = LoadedPiece(entry, score, yazili)
                // Görev 4 B: kayıtlı eser kayıttaki tempoda, %100 açılır (yavaşlatma ayarı başka eserden kalmasın)
                if (prefs.tempoPercent != 100 && withContext(Dispatchers.IO) { library.hasRecording(entry.id, yazili) }) updatePrefs(prefs.copy(tempoPercent = 100))
                val last = library.lastLine(entry.id)
                lineId = score.voices.firstOrNull { it.id == last }?.id ?: (score.voices.firstOrNull() ?: score.lines.first()).id
                range = 1..score.measures.size
                screen = Screen.Piece
            } catch (e: Exception) {
                message = (e as? ScoreFormatException)?.message ?: m(R.string.eser_acilamadi)
            } finally {
                busy = false
            }
        }
    }

    fun deletePiece(entry: PieceEntry) {
        library.delete(entry.id)
        entries = library.entries()
        if (piece?.entry?.id == entry.id) { piece = null; screen = Screen.Library }
    }

    fun best(lineId: String): Double? = piece?.let { library.best(it.entry.id, lineId) }

    // ---------------------------------------------------------------- ayarlar

    fun selectLine(id: String) {
        lineId = id
        piece?.let { library.setLastLine(it.entry.id, id) }
    }

    /** Görev 4 B: hangi tempo ve hızda çalındığı ("Kayıttaki tempo, %100" ya da "%80, 72 vuruş/dk"). */
    private fun tempoMetni(p: LoadedPiece, yuzde: Int, partiKaydiVar: Boolean): String =
        if (p.score.fromRecording || partiKaydiVar) m(R.string.kayittaki_tempo_yuzde, yuzde)
        else m(R.string.tempo_yuzde_vurus, yuzde, (p.score.tempoBpm * yuzde / 100).roundToInt())

    /** Notadan okunamayan tempoyu eser için ayarlar (♩/dk). */
    fun setBaseTempo(bpm: Int) {
        val p = piece ?: return
        if (p.score.tempoBpm <= 0) return
        // Görev 4 B: parti kaydı varsa eser kaydın zamanını izler; tempo elle değişirse kayıtlar eserle kayar
        if (library.hasPartRecordings(p.entry.id)) return
        val clamped = bpm.coerceIn(30, 240).toDouble()
        library.setBaseTempo(p.entry.id, clamped)
        piece = LoadedPiece(p.entry, p.score.scaled(clamped / p.score.tempoBpm), p.yazili.scaled(clamped / p.yazili.tempoBpm)).also { it.backing = p.backing; it.stretched.putAll(p.stretched) }
    }

    /** Paketle birlikte gruba giden açıklama: dosyanın ne olduğu ve iki platformda nasıl açılacağı, adım adım. */
    private fun paylasimMetni(ad: String) = m(R.string.paket_paylasim_metni, ad)

    fun updatePrefs(p: PracticePrefs) { prefs = p; library.savePrefs(p) }

    var gecikmeOlculuyor by mutableStateOf(false); private set

    /** Otomatik gecikme ölçümü: bipleri çalma motoruyla çal, aynı motorla dinle (bkz. core GecikmeOlcumu). */
    fun gecikmeOlc() {
        if (gecikmeOlculuyor || session != null) return
        gecikmeOlculuyor = true
        viewModelScope.launch {
            try {
                val s = com.notauyumu.core.GecikmeOlcumu.bipEseri()
                val mix = MixSettings(ownGain = 1f, othersGain = 0f, metronome = false, countIn = false, startingPitch = false)
                val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
                val sonuc = withContext(Dispatchers.Default) {
                    val e = PracticeEngine(arr, mix, listenToMic = true, latencySec = 0.0)
                    e.start()
                    val t0 = System.currentTimeMillis()
                    while (!e.finished && e.failure == null && System.currentTimeMillis() - t0 < 15_000) Thread.sleep(50)
                    e.stop()
                    e.failure?.let { throw ScoreFormatException(m(it)) }
                    com.notauyumu.core.GecikmeOlcumu.hesapla(e.samples.toList())
                }
                if (sonuc == null) message = m(R.string.gecikme_olculemedi)
                else {
                    updatePrefs(prefs.copy(latencyMs = (sonuc.gecikmeMs / 10.0).roundToInt() * 10))
                    message = m(R.string.gecikme_olculdu, sonuc.gecikmeMs, sonuc.duyulanBip, com.notauyumu.core.GecikmeOlcumu.BIP_SAYISI)
                }
            } catch (x: ScoreFormatException) {
                message = x.message
            } finally { gecikmeOlculuyor = false }
        }
    }

    fun selectRange(r: IntRange) {
        val n = piece?.score?.measures?.size ?: return
        val a = r.first.coerceIn(1, n); val b = r.last.coerceIn(a, n)
        range = a..b
    }

    // ---------------------------------------------------------------- oturum

    fun back() {
        when (screen) {
            Screen.Practice -> stopSession(abandon = true)
            Screen.Result -> screen = Screen.Piece
            Screen.Edit -> closeEditor(save = false)
            Screen.Form -> formDuzen?.let { if (it.dirty) it.cikisSor = true else formuKapat(kaydet = false) }
            Screen.Piece -> { screen = Screen.Library; prepareStep = null }
            Screen.Library -> Unit
        }
    }

    fun startSession(m: Mode, secilenYol: SoyleYolu? = null) {
        val p = piece ?: return
        val yol = if (m == Mode.SING) secilenYol ?: soyleYolu() ?: return else null
        // Kayıt %100 dışında çalınacaksa önce perdesi korunarak esnetilir (bir kez; tempo başına saklanır)
        val wantsBacking = p.score.fromRecording && prefs.backingGain > 0f && (m == Mode.LISTEN || yol == SoyleYolu.KULAKLIK)
        val pct = prefs.tempoPercent
        val partiler = p.partiKayitlari ?: library.partRecordings(p.entry.id).also { p.partiKayitlari = it }
        val tuttiGerek = wantsBacking && pct != 100 && p.stretched[pct] == null && library.hasBacking(p.entry.id)
        val partiGerek = partiler.isNotEmpty() && pct != 100 && p.partiEsnetilmis[pct] == null && yol != SoyleYolu.ESLIKSIZ
        if (tuttiGerek || partiGerek) {
            if (busy) return
            busy = true
            viewModelScope.launch {
                try {
                    withContext(Dispatchers.Default) {
                        if (tuttiGerek) {
                            val orig = p.backing ?: library.backing(p.entry.id)!!.also { p.backing = it }
                            p.stretched[pct] = BackingTrack(com.notauyumu.core.TimeStretch.stretch(orig.samples, orig.sampleRate, pct / 100.0), orig.sampleRate)
                        }
                        if (partiGerek) p.partiEsnetilmis[pct] = partiler.map { b ->
                            BackingTrack(com.notauyumu.core.TimeStretch.stretch(b.samples, b.sampleRate, pct / 100.0), b.sampleRate, b.lineId)
                        }
                    }
                } catch (e: Throwable) {
                    message = m(R.string.yavaslatilamadi)
                } finally { busy = false }
                beginSession(m, yol)
            }
            return
        }
        beginSession(m, yol)
    }

    /** Görev 5 T1: söylenen parti ve öbür partilerle hedef bilgili perde kararı (analiz hızında). */
    private fun hedefliAkis(score: com.notauyumu.core.Score, line: com.notauyumu.core.VoiceLine) =
        com.notauyumu.core.HedefliAkis(PracticeEngine.ANALYSIS_RATE, line, score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes })

    private fun beginSession(m: Mode, yol: SoyleYolu?) {
        val p = piece ?: return
        val line = p.score.lines.firstOrNull { it.id == lineId } ?: return
        stopEngine()
        val scaled = p.score.scaled(prefs.tempoPercent / 100.0)
        val sLine = scaled.lines.first { it.id == line.id }
        val from = scaled.measures[range.first - 1].startSec
        val until = scaled.measures[range.last - 1].endSec
        if (m == Mode.SING && yol == SoyleYolu.ESLIKSIZ) {
            // K-024: yalnız başlangıç notası (istenirse akor), sonra sessizlik; tempo ekranda görsel vuruşla verilir.
            // Mikrofon yalnız koristi duyar; puanlama kulaklıklı yolla aynı.
            val arr = com.notauyumu.core.Esliksiz.duzen(scaled, line.id, from, until, esliksizAkor)
            val eng = PracticeEngine(arr, com.notauyumu.core.Esliksiz.MIX, listenToMic = true, latencySec = prefs.latencyMs / 1000.0, mikrofonKaynagi = testMikrofonu,
                hedefli = hedefliAkis(scaled, sLine))
            oturumuBaslat(eng, m, SessionView(scaled, sLine, from, until, arr.countInSec, ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave),
                esliksiz = true, vuruslar = com.notauyumu.core.Esliksiz.vuruslar(scaled, from, until, arr.countInSec))
                .also { it.tempoMetni = tempoMetni(p, prefs.tempoPercent, p.partiKayitlari.orEmpty().isNotEmpty()) }, yolIzlensin = false)
            return
        }
        // Hoparlörden çalarken mikrofon kendi partini duyup "doğru söylüyorsun" sanmasın: kendi partin kapanır,
        // ön sayımda yalnızca başlangıç notası verilir. Kulaklıkta tam eşlik.
        val speaker = m == Mode.SING && yol == SoyleYolu.HOPARLOR
        val mix = MixSettings(
            ownGain = when { m == Mode.LISTEN -> maxOf(prefs.ownGain, 0.6f); speaker -> 0f; else -> prefs.ownGain },
            othersGain = if (speaker) prefs.othersGain * 0.6f else prefs.othersGain,
            metronome = prefs.metronome,
            countIn = true,
            accompanimentGain = prefs.accompanimentGain,
            hoparlorTinisi = speaker,
        )
        // Kayıttan çıkarılmış eserde özgün kayıt eşlik eder (yalnızca %100 tempoda; hoparlörde söylerken kapalı)
        val useBacking = p.score.fromRecording && prefs.backingGain > 0f && !speaker
        val backing = if (!useBacking) null else if (prefs.tempoPercent == 100) (p.backing ?: library.backing(p.entry.id).also { p.backing = it })
            else p.stretched[prefs.tempoPercent]
        // Ek görev 3 §4: ayrı parti kayıtları. Kaydı olan partinin sentezi susar, partinin kendi kaydı çalar.
        // Dinlerken ve kulaklıkla söylerken kendi partinin kaydı da çalar; hoparlörle söylerken kendi kaydın çalmaz.
        val partiTum = (if (prefs.tempoPercent == 100) p.partiKayitlari else p.partiEsnetilmis[prefs.tempoPercent]).orEmpty()
        val partiCal = partiTum.filter { !(speaker && it.lineId == line.id) }.map { b ->
            BackingTrack(b.samples, b.sampleRate, b.lineId, if (b.lineId == line.id) mix.ownGain / 0.9f else mix.othersGain / 0.9f)
        }
        val kayitliPartiler = partiTum.mapNotNull { it.lineId }.toSet()
        val anyBacking = backing != null || partiCal.isNotEmpty()
        val finalMix0 = if (anyBacking) mix.copy(backingGain = if (backing != null) prefs.backingGain else maxOf(prefs.backingGain, 0.7f), metronome = false) else mix.copy(metronome = mix.metronome && !p.score.fromRecording)
        val finalMix = if (line.id in kayitliPartiler) finalMix0.copy(ownGain = 0f) else finalMix0
        // Sentez: kaydı olan öbür partiler susturulur (hoparlör değerlendiricisi çalan perdeleri yine tam düzenlemeden bilir)
        val calinan = if (kayitliPartiler.isEmpty()) scaled else scaled.copy(lines = scaled.lines.map { l -> if (l.id != line.id && l.id in kayitliPartiler) l.copy(notes = emptyList()) else l })
        val arrangement = ArrangementBuilder.build(calinan, line.id, finalMix, from, until)
        val tamDuzen = if (calinan === scaled) arrangement else ArrangementBuilder.build(scaled, line.id, finalMix.copy(ownGain = 0f), from, until)
        // Hoparlörle söyleme: kalibrasyon + hedefi bilen değerlendirme (çalan olaylar eser zamanına çevrilir)
        val hoparlor = if (speaker) com.notauyumu.studio.audio.HoparlorAyari(sLine,
            tamDuzen.events.map { it.copy(startSec = it.startSec + tamDuzen.scoreOffsetSec) }, gercekKayit = partiCal.isNotEmpty()) else null
        val eng = PracticeEngine(arrangement, finalMix, listenToMic = m == Mode.SING, latencySec = prefs.latencyMs / 1000.0, backing = backing, backingFrom = from, backingUntil = until, hoparlor = hoparlor, partiKayitlari = partiCal,
            hedefli = if (m == Mode.SING && !speaker) hedefliAkis(scaled, sLine) else null,
            mikrofonKaynagi = if (m == Mode.SING) testMikrofonu else null)
        eng.ham = hamMikrofon()
        oturumuBaslat(eng, m, SessionView(scaled, sLine, from, until, arrangement.countInSec, ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave).let { if (speaker) it.copy(sertSinir = true, hataCent = 2 * it.toleranceCents) else it }, speaker) // K-022
            .also { it.tempoMetni = tempoMetni(p, prefs.tempoPercent, partiTum.isNotEmpty()) },
            yolIzlensin = m == Mode.SING)
    }

    private fun oturumuBaslat(eng: PracticeEngine, m: Mode, s: SessionView, yolIzlensin: Boolean) {
        engine = eng
        if (yolIzlensin) yolIzle(eng)
        mode = m
        report = null
        newRecord = false
        session = s
        screen = Screen.Practice
        eng.start()
    }

    /** Her ekran karesinde çağrılır: mikrofon ölçümlerini toplar, bitişi algılar. */
    fun tick() {
        val eng = engine ?: return
        val s = session ?: return
        s.now = eng.scoreTimeSec()
        while (true) {
            val p = eng.samples.poll() ?: break
            s.add(p)
        }
        eng.failure?.let { message = m(it); stopSession(abandon = true); return }
        frame++
        if (eng.finished) stopSession(abandon = false)
    }

    /** [abandon] = geri tuşu: rapor üretme. Aksi hâlde (bitti ya da "Bitir") rapor üret. */
    fun stopSession(abandon: Boolean) {
        val s = session
        val wasSing = mode == Mode.SING
        val puanYok = engine?.puanYok == true
        val yankiBaskin = engine?.yankiBaskin == true
        sonKalibrasyon = engine?.kalibrasyon?.let { "gecikme=%.3f ERL=%.1f RT60=%.2f bozulma=%.1f gurultu=%.0f kulaklik=%s".format(java.util.Locale.ROOT, it.gecikmeSn, it.erlDb, it.rt60, it.bozulmaDb, it.gurultuDb, it.kulaklik) + (engine?.islemciOrani?.let { o -> " islemci_orani=%.4f cihaz=%s".format(java.util.Locale.ROOT, o, android.os.Build.MODEL) } ?: "") + (engine?.koristYankiDb?.let { o -> " korist_yanki_db=%.1f".format(java.util.Locale.ROOT, o) } ?: "") }
        val durum = hoparlorDurumu
        stopEngine()
        if (puanYok && !abandon && wasSing) { screen = Screen.Piece; message = durum ?: m(R.string.puan_verilemedi); return }
        if (yankiBaskin && !abandon && wasSing) { screen = Screen.Piece; message = m(R.string.puan_yanki_baskin); return }
        if (s == null || abandon || !wasSing) { screen = Screen.Piece; return }
        val until = minOf(s.until, s.now)
        if (until - s.from < 1.5 || s.raw.isEmpty()) { screen = Screen.Piece; message = m(R.string.daha_uzun_soyle); return }
        busy = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.Default) {
                Scorer.evaluate(s.line, s.score.measures, s.raw.toList(), s.settings, s.from, until)
            }
            if (!r.puanGosterilir) {
                busy = false; screen = Screen.Piece
                message = m(R.string.hoparlor_puan_yok, (r.evaluatedRatio * 100).toInt())
                return@launch
            }
            val p = piece
            newRecord = p != null && r.notes.isNotEmpty() && range == 1..p.score.measures.size &&
                library.recordScore(p.entry.id, s.line.id, r.overall)
            report = r
            busy = false
            screen = Screen.Result
        }
    }

    // ---------------------------------------------------------------- düzeltme

    fun openEditor(entry: PieceEntry? = piece?.entry) {
        val e = entry ?: return
        if (e.isDemo) { message = m(R.string.ornek_duzeltilemez); return }
        viewModelScope.launch {
            busy = true
            try {
                val (raw, act) = withContext(Dispatchers.IO) { library.load(e.id) to library.activations(e.id) }
                val taslak = withContext(Dispatchers.IO) { library.loadDraft(e.id) }
                if (raw.lines.isEmpty()) { message = m(R.string.duzeltilecek_nota_yok); return@launch }
                editor = EditorState(e, taslak ?: raw, act).also {
                    if (taslak != null) { it.dirty = true; it.undo.addLast(raw); message = m(R.string.taslak_geri_geldi) }
                    refreshHints(it)
                }
                screen = Screen.Edit
            } catch (x: Exception) {
                message = (x as? ScoreFormatException)?.message ?: m(R.string.eser_acilamadi)
            } finally { busy = false }
        }
    }

    private fun refreshHints(ed: EditorState) {
        val act = ed.act ?: return
        val s = ed.score
        viewModelScope.launch {
            val h = withContext(Dispatchers.Default) { com.notauyumu.core.align.ScoreAligner.noteHints(s, act) }
            if (ed.score === s) ed.hints = h
        }
    }

    /** Seçili nota üzerinde düzeltme uygular. */
    fun edit(op: (Score) -> Score) {
        val ed = editor ?: return
        val before = ed.score
        val after = runCatching { op(before) }.getOrNull() ?: return
        if (after == before) return
        ed.undo.addLast(before); if (ed.undo.size > 200) ed.undo.removeFirst()
        ed.score = after; ed.dirty = true
        refreshHints(ed); taslakKaydet(ed)
    }

    /** Yeni nota ekleyen işlemler: eklenen nota seçilir. */
    fun editInsert(op: (Score) -> Pair<Score, com.notauyumu.core.edit.ScoreEditor.Ref>) {
        val ed = editor ?: return
        val (after, ref) = runCatching { op(ed.score) }.getOrNull() ?: return
        ed.undo.addLast(ed.score)
        ed.score = after; ed.selected = ref; ed.dirty = true
        refreshHints(ed); taslakKaydet(ed)
    }

    /** Seçili partinin rolünü değiştirir: eşlik (piyano) ya da ses partisi. */
    fun toggleAccompaniment() {
        val ed = editor ?: return
        val l = ed.line
        edit { s -> com.notauyumu.core.edit.ScoreEditor.setAccompaniment(s, l.id, !l.accompaniment) }
    }

    fun undoEdit() {
        val ed = editor ?: return
        val prev = ed.undo.removeLastOrNull() ?: return
        ed.score = prev; ed.dirty = ed.undo.isNotEmpty()
        taslakKaydet(ed)
        val sel = ed.selected
        if (sel != null && com.notauyumu.core.edit.ScoreEditor.note(prev, sel) == null) ed.selected = null
        refreshHints(ed)
    }

    private var taslakIsi: kotlinx.coroutines.Job? = null

    /** Düzeltmeler her değişiklikten kısa süre sonra taslak olarak yazılır; uygulama kapansa da kaybolmaz. */
    private fun taslakKaydet(ed: EditorState) {
        taslakIsi?.cancel()
        val s = ed.score; val id = ed.entry.id; val kirli = ed.dirty
        taslakIsi = viewModelScope.launch {
            kotlinx.coroutines.delay(600)
            withContext(Dispatchers.IO) { if (kirli) library.saveDraft(id, s) else library.deleteDraft(id) }
        }
    }

    fun closeEditor(save: Boolean) {
        val ed = editor ?: return
        taslakIsi?.cancel()
        viewModelScope.launch(Dispatchers.IO) { library.deleteDraft(ed.entry.id) }
        if (save && ed.dirty) {
            viewModelScope.launch {
                busy = true
                try {
                    withContext(Dispatchers.IO) { library.saveEdited(ed.entry.id, ed.score) }
                    entries = library.entries()
                    editor = null
                    if (prepareStep != null) prepareStep = 4
                    openPiece(entries.firstOrNull { it.id == ed.entry.id } ?: ed.entry)
                    message = m(R.string.duzeltmeler_kaydedildi)
                } catch (x: Exception) {
                    message = m(R.string.kaydedilemedi, x.message ?: x.javaClass.simpleName)
                } finally { busy = false }
            }
        } else {
            editor = null
            if (save && prepareStep != null) prepareStep = 4
            screen = Screen.Piece
            if (piece?.entry?.id != ed.entry.id) openPiece(ed.entry)
        }
    }

    // ---------------------------------------------------------------- form düzenleyici (Görev 3 A.3)

    var formDuzen by mutableStateOf<FormDuzenState?>(null); private set

    /** Açık eserin formunu düzenlemeye açar. Kayda göre zamanlanmış eserde ölçüler zaten kayıttaki sırada olduğu için açılmaz. */
    fun formuAc() {
        val p = piece ?: return
        if (p.entry.isDemo) { message = m(R.string.form_ornek_degismez); return }
        if (p.yazili.fromRecording) return
        formDuzen = FormDuzenState(p.entry, p.yazili.measures.map { it.label }, p.yazili.form ?: com.notauyumu.core.Form())
        screen = Screen.Form
    }

    fun formDegistir(op: (com.notauyumu.core.Form) -> com.notauyumu.core.Form) {
        val d = formDuzen ?: return
        val yeni = op(d.form)
        if (yeni == d.form) return
        d.undo.addLast(d.form); if (d.undo.size > 200) d.undo.removeFirst()
        d.form = yeni; d.dirty = true
    }

    fun formGeriAl() {
        val d = formDuzen ?: return
        d.form = d.undo.removeLastOrNull() ?: return
        d.dirty = d.undo.isNotEmpty()
    }

    /**
     * Formu kaydeder (kaynak "kullanici"; Koro Paketi'ne de bu form gider) ve eseri yeni sırayla yeniden açar. Parti
     * kayıtları eski çalınma sırasına göre yerleştirildiği için kaldırılır.
     */
    fun formuKapat(kaydet: Boolean) {
        val d = formDuzen ?: return
        d.cikisSor = false
        if (!kaydet || !d.dirty || d.sorunlar.isNotEmpty()) {
            if (kaydet && d.sorunlar.isNotEmpty()) return
            formDuzen = null; screen = Screen.Piece; return
        }
        viewModelScope.launch {
            busy = true
            try {
                val partiVardi = withContext(Dispatchers.IO) {
                    val raw = library.load(d.entry.id)
                    val f = d.form.copy(kaynak = com.notauyumu.core.Form.KAYNAK_KULLANICI)
                    library.saveEdited(d.entry.id, raw.copy(form = f))
                    library.hasPartRecordings(d.entry.id).also { if (it) library.deletePartRecordings(d.entry.id) }
                }
                if (partiVardi) partiKayitSurumu++
                formDuzen = null
                entries = library.entries()
                openPiece(entries.firstOrNull { it.id == d.entry.id } ?: d.entry)
                message = m(if (partiVardi) R.string.form_parti_kayitlari_kalkti else R.string.form_kaydedildi)
            } catch (x: Exception) {
                message = m(R.string.kaydedilemedi, x.message ?: x.javaClass.simpleName)
            } finally { busy = false }
        }
    }

    // ---------------------------------------------------------------- paylaşım

    /** Seçilen eserleri Koro Paketi olarak paylaşır. */
    fun sharePackage(ids: List<String>, title: String, withAudio: Boolean) {
        if (importProgress != null || ids.isEmpty()) return
        importTitle = m(R.string.baslik_paket_hazirlaniyor)
        importProgress = 0f to m(R.string.asama_basliyor)
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.Default) {
                    val rep = ilerleme(); library.exportPackage(ids, title, withAudio) { fr, label -> rep(fr, label) }
                }
                share = ShareRequest(f, "application/octet-stream",
                    paylasimMetni(f.nameWithoutExtension))
                if (prepareStep == 4) prepareStep = null
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                message = m(R.string.paket_hazirlanamadi, e.message ?: e.javaClass.simpleName)
            } finally { importProgress = null }
        }
    }

    fun shareMusicXml() {
        val p = piece ?: return
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.IO) { library.exportMusicXml(p.entry.id) }
                share = ShareRequest(f, "application/vnd.recordare.musicxml+xml", m(R.string.musicxml_paylasim_metni, p.score.title))
            } catch (e: Exception) { message = m(R.string.musicxml_yazilamadi) }
        }
    }

    /** Sonuç kartı: eser, parti, yüzde, en zor 3 ölçü, tarih. */
    /** Nota nota sonuç (CSV): cihaz testinde (docs/CIHAZ-KONTROL.md, hoparlör) beklenen tabloyla karşılaştırmak için. */
    fun ayrintiyiPaylas() {
        val r = report ?: return
        val p = piece ?: return
        val csv = buildString {
            appendLine("sira,olcu,nota,degerlendirildi,puan,ortalama_cent")
            r.notes.forEachIndexed { i, n ->
                appendLine("${i + 1},${n.note.measureIndex},${com.notauyumu.core.Pitch.name(n.note.midi)},${if (n.evaluated) 1 else 0},${"%.2f".format(java.util.Locale.ROOT, n.accuracy)},${n.meanCents?.let { "%.0f".format(java.util.Locale.ROOT, it) } ?: ""}")
            }
            appendLine("# genel=${"%.3f".format(java.util.Locale.ROOT, r.overall)} degerlendirilen=${"%.3f".format(java.util.Locale.ROOT, r.evaluatedRatio)} kalibrasyon=${sonKalibrasyon ?: "-"}")
        }
        val f = java.io.File(java.io.File(getApplication<Application>().cacheDir, "paylas").apply { mkdirs() }, "sonuc-ayrinti.csv").apply { writeText(csv) }
        share = ShareRequest(f, "text/csv", m(R.string.csv_paylasim_metni, p.score.title))
    }
    private var sonKalibrasyon: String? = null

    fun shareResult() {
        val r = report ?: return
        val p = piece ?: return
        val line = p.score.lines.firstOrNull { it.id == lineId }?.name ?: r.lineName
        val full = range == 1..p.score.measures.size
        val rangeLabel = if (full) null else m(R.string.olcu_araligi, p.score.measures[range.first - 1].label, p.score.measures[range.last - 1].label)
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.Default) {
                    ShareCard.save(getApplication(), ShareCard.render(getApplication(), p.score.title, line, r, rangeLabel))
                }
                val weak = r.weakestMeasures(3).joinToString(", ") { it.label }
                share = ShareRequest(f, "image/png",
                    if (weak.isNotEmpty()) m(R.string.sonuc_paylasim_zor, p.score.title, line, (r.overall * 100).roundToInt(), weak) else m(R.string.sonuc_paylasim, p.score.title, line, (r.overall * 100).roundToInt()))
            } catch (e: Exception) { message = m(R.string.kart_hazirlanamadi) }
        }
    }

    fun hasBacking(id: String) = library.hasBacking(id)

    // ---------------------------------------------------------------- ekran görüntüsü testleri

    /** Sahte ölçümler: hedef notaları küçük sapmalarla söyleyen şarkıcı (bazı ölçülerde yarım ses yanlış). */
    private fun ornekOlcumler(score: Score, line: VoiceLine, until: Double): List<PitchSample> {
        val out = ArrayList<PitchSample>()
        var t = 0.0
        while (t < until) {
            val n = line.notes.firstOrNull { t >= it.startSec && t < it.endSec }
            val wrong = n != null && n.measureIndex in setOf(3, 6)
            out += PitchSample(t, n?.let { it.midi + (if (wrong) 0.6 else 0.08 * kotlin.math.sin(t * 7)) })
            t += 0.023
        }
        return out
    }

    /** Yalnız ekran görüntüsü testleri için: ses motoru olmadan örnek çalışma ekranı. */
    internal fun ornekCalismaGoster(m: Mode) {
        val p = piece ?: return
        val line = p.score.voices.firstOrNull { it.id == lineId } ?: return
        val until = p.score.measures.last().endSec
        val s = SessionView(p.score, line, 0.0, until, 2.0, ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave))
        val now = p.score.measures.getOrNull(2)?.startSec?.plus(1.2) ?: 4.0
        ornekOlcumler(p.score, line, now).forEach { s.add(it) }
        s.now = now
        mode = m; session = s; screen = Screen.Practice
    }

    /** Yalnız ekran görüntüsü testleri için: örnek sonuç ekranı. */
    internal fun ornekSonucGoster() {
        val p = piece ?: return
        val line = p.score.voices.firstOrNull { it.id == lineId } ?: return
        val until = p.score.measures.last().endSec
        report = Scorer.evaluate(line, p.score.measures, ornekOlcumler(p.score, line, until), ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave))
        newRecord = true
        screen = Screen.Result
    }

    fun onAppHidden() { if (screen == Screen.Practice) stopSession(abandon = true) }

    fun practiceMeasures(r: IntRange) { selectRange(r); screen = Screen.Piece }

    /** Android'in ham mikrofon kaynağı (AudioSource.UNPROCESSED) bu cihazda destekleniyor mu (2.3). */
    private fun hamMikrofon(): Boolean = runCatching {
        val am = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        am.getProperty(android.media.AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
    }.getOrDefault(false)

    private fun sesYoneticisi() = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager

    /** Kulaklık algılama (K-024): çıkış aygıtlarının türünden; karar çekirdekte (KulaklikAlgilama). */
    fun kulaklikDurumu(): com.notauyumu.core.KulaklikDurumu = runCatching {
        com.notauyumu.core.KulaklikAlgilama.durum(sesYoneticisi().getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).map { cikisTuru(it.type) })
    }.getOrDefault(com.notauyumu.core.KulaklikDurumu.BELIRSIZ)

    @android.annotation.SuppressLint("InlinedApi") // tür sabitleri derlemede gömülür; eski cihazda o tür hiç gelmez
    private fun cikisTuru(t: Int): com.notauyumu.core.CikisAygiti = when (t) {
        android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
        android.media.AudioDeviceInfo.TYPE_TELEPHONY, android.media.AudioDeviceInfo.TYPE_UNKNOWN,
        android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE, android.media.AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> com.notauyumu.core.CikisAygiti.DAHILI
        android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES, android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET -> com.notauyumu.core.CikisAygiti.KABLOLU_KULAKLIK
        android.media.AudioDeviceInfo.TYPE_USB_HEADSET -> com.notauyumu.core.CikisAygiti.USB_KULAKLIK
        android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_BLE_HEADSET -> com.notauyumu.core.CikisAygiti.BLUETOOTH_KULAKLIK
        android.media.AudioDeviceInfo.TYPE_HEARING_AID -> com.notauyumu.core.CikisAygiti.ISITME_CIHAZI
        android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER -> com.notauyumu.core.CikisAygiti.DIS_HOPARLOR
        else -> com.notauyumu.core.CikisAygiti.DIGER
    }

    private var yolIzci: android.media.AudioDeviceCallback? = null

    /** Söylerken kulaklık takılır/çıkarılırsa kalibrasyon geçersizleşir (§2.2): motora bildirilir. */
    private fun yolIzle(eng: com.notauyumu.studio.audio.PracticeEngine) {
        val am = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val izci = object : android.media.AudioDeviceCallback() {
            private var ilk = true // kayıt anında var olan aygıtlar da bildirilir; onlar değişiklik değil
            private fun cikis(d: Array<out android.media.AudioDeviceInfo>) = d.any { it.isSink }
            override fun onAudioDevicesAdded(d: Array<out android.media.AudioDeviceInfo>) { if (ilk) { ilk = false; return }; if (cikis(d)) eng.yolDegisti() }
            override fun onAudioDevicesRemoved(d: Array<out android.media.AudioDeviceInfo>) { if (cikis(d)) eng.yolDegisti() }
        }
        runCatching { am.registerAudioDeviceCallback(izci, android.os.Handler(android.os.Looper.getMainLooper())) }.onSuccess { yolIzci = izci }
    }

    private fun stopEngine() {
        yolIzci?.let { izci ->
            val am = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
            runCatching { am.unregisterAudioDeviceCallback(izci) }
        }
        yolIzci = null
        engine?.stop(); engine = null
    }

    override fun onCleared() { soyleSorusunuKapat(); stopEngine() }
}

/** Ekranın okuduğu canlı oturum verisi. Yalnızca ana iş parçacığında değiştirilir. */
class SessionView(
    val score: Score,
    val line: VoiceLine,
    val from: Double,
    val until: Double,
    val countIn: Double,
    val settings: ScoringSettings,
    /** Kulaklık yok: kendi partin çalınmıyor. */
    val speakerMode: Boolean = false,
    /** Eşliksiz söyle (K-024): başlangıç notasından sonra ses yok, tempo görsel vuruşla. */
    val esliksiz: Boolean = false,
    val vuruslar: List<com.notauyumu.core.Esliksiz.Vurus> = emptyList(),
) {
    /** Şu ana kadar gelmiş son vuruş ve üzerinden geçen süre (sn); vuruş yoksa null. */
    fun vurus(): Pair<com.notauyumu.core.Esliksiz.Vurus, Double>? =
        com.notauyumu.core.Esliksiz.simdikiVurus(vuruslar, now).takeIf { it >= 0 }?.let { vuruslar[it] to (now - vuruslar[it].t) }

    var now: Double = from - countIn
    /** Görev 4 B: çalışma ekranında gösterilecek tempo ve hız. */
    var tempoMetni: String = ""
    val raw = ArrayList<PitchSample>()
    val live = ArrayList<LiveSample>()
    /** Nota başına canlı isabet sayacı: (isabet, toplam). Anahtar: chordGroup. */
    val noteStats = HashMap<Int, IntArray>()
    var lastSungMidi: Double? = null; private set
    var lastCents: Double? = null; private set

    fun targetsAt(t: Double): List<Note> = Scorer.targetsAt(line, t)

    private val tuning = TuningTracker(maxCents = settings.maxTuningCents, kabulCent = settings.akortKabulCent)

    fun add(p: PitchSample) {
        raw += p
        val targets = targetsAt(p.timeSec)
        val m0 = p.midi
        if (settings.adaptTuning && m0 != null && targets.isNotEmpty()) {
            tuning.push(p.timeSec, targets.map { Pitch.centsOff(m0, it.midi, settings.forgiveOctave) }.minBy { abs(it) })
        }
        val grade = Scorer.grade(p.midi, targets.map { it.midi }, settings, if (settings.adaptTuning) tuning.offset() else 0.0)
        val m = p.midi
        var shown = m
        var cents: Double? = null
        if (m != null && targets.isNotEmpty()) {
            val nearest = targets.minBy { abs(Pitch.centsOff(m, it.midi, settings.forgiveOctave)) }
            cents = Pitch.centsOff(m, nearest.midi, settings.forgiveOctave)
            if (settings.forgiveOctave) shown = nearest.midi + cents / 100.0
            val st = noteStats.getOrPut(nearest.chordGroup) { IntArray(2) }
            st[1]++
            if (grade == Grade.HIT) st[0]++
        } else if (targets.isNotEmpty()) {
            val st = noteStats.getOrPut(targets.first().chordGroup) { IntArray(2) }
            st[1]++
        }
        lastSungMidi = m
        lastCents = cents
        live += LiveSample(p.timeSec, shown, grade)
        if (live.size > 6000) live.subList(0, 1000).clear()
    }

    fun noteAccuracy(n: Note): Double? = noteStats[n.chordGroup]?.let { if (it[1] >= 3) it[0].toDouble() / it[1] else null }

    fun measureLabelAt(t: Double): String = score.measureAt(t)?.label ?: ""

    fun progress(): Float = ((now - from) / (until - from)).toFloat().coerceIn(0f, 1f)

    fun countdown(): Int? = if (now < from) ((from - now) / (countIn / maxOf(1, beatsInCountIn())) ).toInt() + 1 else null

    private fun beatsInCountIn(): Int = score.measureAt(from)?.beats?.size?.coerceIn(2, 6) ?: 4

    fun liveCentsLabel(): String? = lastCents?.let { c -> (if (c >= 0) "+" else "−") + abs(c).roundToInt() }
}
