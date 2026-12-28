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
import com.notauyumu.core.PuanYokNedeni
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
import com.notauyumu.studio.data.BellekIzci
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
    /** Görev 6 D1–D2: parti, hazırlayan modu, yardım, gizlilik, hakkında. */
    data object Ayarlar : Screen
    /** v5 F3: Kontrol sekmesi (alt gezinmenin ikinci hedefi) ve sonuç ekranı. */
    data object Kontrol : Screen
    data object KontrolSonuc : Screen
    /** Görev 7 §6.3: Ayarlar → "Cihaz kontrolü" sihirbazı. */
    data object CihazKontrolu : Screen
}

/** Görev 7 §5.3: renk açıklamasının görüldüğü bayrak (`ipuclari` tercihleri). */
internal const val RENK_ACIKLAMASI = "renkAciklamasi"
/** K-108 (B): üç adımlık tanıtım kartının kapatıldığı bayrak (`ipuclari` tercihleri). */
internal const val TANITIM = "tanitim"
/** Görev 7 §5.1: görünüm tercihleri (`calisma_gorunum`). */
internal const val GORUNUM = "gorunum"
internal const val DIGERLERI_GIZLI = "digerleriGizli"

class AppViewModel(app: Application) : AndroidViewModel(app) {
    internal val library = Library(app)

    /** Arayüz metni strings.xml'den (tek kaynak). */
    private fun m(@StringRes id: Int, vararg args: Any): String = getApplication<Application>().getString(id, *args)

    var screen by mutableStateOf<Screen>(Screen.Library); private set
    /** v5 F3: alt gezinme ve Kontrol akışı ekranı değiştirir. */
    internal fun ekranaGit(s: Screen) { screen = s }
    /** Alt gezinme: Kontrol'den Çalış'a (açık A/B sesi susar). */
    internal fun kontrolSekmesindenCik() { kontrol.sesiDurdur(); screen = Screen.Library }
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

    /** EK2 E1: son iletinin teknik ayrıntısı (yalnız "Ayrıntılar" ile görünür); ileti gösterilince arayüz alır. */
    var iletiAyrintisi by mutableStateOf<String?>(null)
    /** Açık "Ayrıntılar" penceresi. */
    var acikAyrinti by mutableStateOf<String?>(null)
    /** K-108 (B): son ileti izinle ilgili; arayüz "Ayarları aç" düğmesiyle gösterir (uygulamanın ayar sayfası). */
    var iletiAyarlar by mutableStateOf(false)

    /** Dosya reddi ya da içe aktarmada beklenmeyen hata: Türkçe ileti + ayrıntı. Hiçbir hata arayüze sızmaz. */
    fun iceReddet(e: Throwable, amac: com.notauyumu.core.ice.Amac) {
        val h = com.notauyumu.studio.data.IceGirisi.hata(e)
        val ctx = getApplication<Application>()
        iletiAyrintisi = com.notauyumu.studio.data.IceMesajlari.ayrinti(ctx, h)
        message = com.notauyumu.studio.data.IceMesajlari.metin(ctx, h, (e as? com.notauyumu.studio.data.IceRetHatasi)?.amac ?: amac)
    }

    /** Sürüm değiştiyse açılışta bir kez gösterilen "Yenilikler". */
    var yenilikler by mutableStateOf<String?>(null)
    val surum: String get() = com.notauyumu.studio.data.SorunRaporu.surum(getApplication()).first

    fun yenilikleriAc() { yenilikler = runCatching { getApplication<Application>().assets.open("yenilikler.txt").bufferedReader().readText() }.getOrNull() }

    private fun yeniliklerKontrol() {
        val sp = getApplication<Application>().getSharedPreferences("surum", android.content.Context.MODE_PRIVATE)
        // Görev 6 D3: yeni kurulumda gösterilmez (söylenecek yenilik yok; ilk sese giden yola dokunuş eklemesin)
        val gorulen = sp.getString("gorulen", null)
        if (gorulen != surum) { if (gorulen != null) yenilikleriAc(); sp.edit().putString("gorulen", surum).apply() }
    }

    // ---------------------------------------------------------------- renk açıklaması (Görev 7 §5.3)

    private val ipuclari get() = getApplication<Application>().getSharedPreferences("ipuclari", android.content.Context.MODE_PRIVATE)

    /** Renk açıklaması açık mı: ilk Söyle'de bir kez kendiliğinden, sonra yalnız "?" ile. */
    var renkAciklamasiAcik by mutableStateOf(false)
        private set

    /** İlk Söyle oturumunda çağrılır; açıklama daha önce kapatıldıysa bir şey yapmaz. */
    fun renkAciklamasiIlkKez() { if (!ipuclari.getBoolean(RENK_ACIKLAMASI, false)) renkAciklamasiAcik = true }

    fun renkAciklamasiAc() { renkAciklamasiAcik = true }

    fun renkAciklamasiKapat() { renkAciklamasiAcik = false; ipuclari.edit().putBoolean(RENK_ACIKLAMASI, true).apply() }

    /** K-108 (B): üç adımlık tanıtım kartı kitaplıkta görünür mü ("Anladım" ile bir kez kapanır). */
    var tanitimAcik by mutableStateOf(!getApplication<Application>().getSharedPreferences("ipuclari", android.content.Context.MODE_PRIVATE).getBoolean(TANITIM, false))
        private set

    fun tanitimiKapat() { tanitimAcik = false; ipuclari.edit().putBoolean(TANITIM, true).apply() }

    // ---------------------------------------------------------------- porte görünümü (Görev 7 §5.1, K-083)

    private val gorunumAyar get() = getApplication<Application>().getSharedPreferences("calisma_gorunum", android.content.Context.MODE_PRIVATE)

    /** Çalışma ekranının görünümü: porte (varsayılan) ya da piyano rulosu; seçim hatırlanır. */
    var gorunum by mutableStateOf(if (gorunumAyar.getString(GORUNUM, null) == CalismaGorunumu.RULO.name) CalismaGorunumu.RULO else CalismaGorunumu.PORTE)
        private set

    fun gorunumSec(g: CalismaGorunumu) { gorunum = g; gorunumAyar.edit().putString(GORUNUM, g.name).apply() }

    /** Portede öbür partiler gizli mi (değilse soluk). */
    var digerleriGizli by mutableStateOf(gorunumAyar.getBoolean(DIGERLERI_GIZLI, false))
        private set

    fun digerleriGizle(gizli: Boolean) { digerleriGizli = gizli; gorunumAyar.edit().putBoolean(DIGERLERI_GIZLI, gizli).apply() }

    /** Porte WebView'ı: eser ekranı açılınca önceden kurulur (kütüphane çalışma ekranından önce yüklenir). */
    internal val porte = PorteOnYukleyici()

    private fun porteOnYukle() {
        if (gorunum != CalismaGorunumu.PORTE) return
        runCatching { porte.hazirla(getApplication()) }
    }

    // ---------------------------------------------------------------- korist (Görev 6 D1–D2)

    /** Korist/hazırlayan modu, koristin partisi, son çalışılan sırası. */
    val korist = KoristDurumu(app)

    /** v5 F3: Kontrol (kaydı esere göre denetleme): gelen ses, eser/parti seçimi, geçmiş, sonuç, A/B dinleme. */
    val kontrol = KontrolDurumu(this)

    /** Eser ekranında açık parti sorusu (null: yok). */
    var partiSorusu by mutableStateOf<PartiSorusu?>(null); private set

    fun ayarlariAc() { screen = Screen.Ayarlar }

    /** "Partin ne?" cevabı (ilk açılış, eser ekranı ya da Ayarlar). Açık eserde parti yeniden eşlenir. */
    fun partiSecildi(kod: String) {
        korist.partiKaydet(kod)
        partiSorusu = null
        val p = piece ?: return
        if (screen != Screen.Piece) return
        val a = korist.acilis(p.score.voices, library.lastLine(p.entry.id))
        a.lineId?.let { lineId = it }
        if (a.sor) partiSorusu = PartiSorusu.YOK
        else altPartiSecimi = korist.altPartiSecimi(p.score.voices, a)
    }

    // ---------------------------------------------------------------- EK3 X3: alt partiler (korist)

    /** Korist bir kez alt parti seçimine yönlendiriliyor (kayıtlı partisi bölünmüş, iki alt parti farklı); null: yok. */
    var altPartiSecimi by mutableStateOf<List<com.notauyumu.core.VoiceLine>?>(null); private set

    /** Alt parti seçildi ([line] null: kapatıldı, soru yine bir daha sorulmaz; seçim bu eserde değişmez). */
    fun altPartiSecildi(line: com.notauyumu.core.VoiceLine?) {
        altPartiSecimi = null
        korist.altPartiSecildi(line?.let { com.notauyumu.core.AltParti.kod(it.name) })
        line?.let { selectLine(it.id) }
    }

    /** Eserde kayıtlı parti yok: seçilen parti bu eser için hatırlanır. */
    fun partiSorusunuKapat(secilen: String?) {
        partiSorusu = null
        if (secilen != null) selectLine(secilen)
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
    /** V4: şefin telefonuna gelen koro sonuç dosyaları (yalnız bu cihazda). */
    private val sefDeposu by lazy { com.notauyumu.studio.data.SefSonuclari(getApplication()) }
    var sefSonuclari by mutableStateOf<List<com.notauyumu.core.KoroSonucu>>(emptyList()); private set
    var sefOzetiAcik by mutableStateOf(false)
    /** V3: sonuç ekranındaki giriş zamanlaması (yalnız bilgi; puanı değiştirmez). */
    var girisOzeti by mutableStateOf<com.notauyumu.core.GirisZamanlamasi.Ozet?>(null); private set
    var newRecord by mutableStateOf(false); private set
    /** Görev 7 §6.1: sonuç ekranındaki eser ve partinin son denemeleri (bu deneme dâhil). */
    var gecmis by mutableStateOf<List<com.notauyumu.core.Deneme>>(emptyList()); private set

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
    /** EK2 E4: uzun işler ağır iştir; iptal izlenen işi durdurur (bir sonraki ilerleme bildiriminde). */
    fun cancelImport() { izlenenIs?.let { com.notauyumu.studio.arkaplan.AgirIsler.iptal(getApplication(), it) } }

    /** İçe aktarma penceresinin başlığı. */
    var importTitle by mutableStateOf(m(R.string.baslik_kayit_cozumleniyor)); private set

    /** PDF ya da fotoğraf(lar)dan nota okur; tamamen telefonda. */

    /**
     * PDF ya da fotoğraf(lar)dan nota okur; tamamen telefonda. EK2 E4: okuma WorkManager işi olarak koşar
     * ([com.notauyumu.studio.arkaplan.AgirIsler]); uygulama kapatılsa da sürer, sayfa sayfa kaldığı yerden devam eder.
     */
    fun importScanned(uris: List<Uri>, kind: PageLoader.Kind = PageLoader.Kind.IMAGE) {
        if (uris.isEmpty() || importProgress != null) return
        importTitle = m(R.string.baslik_nota_okunuyor)
        importProgress = 0f to m(R.string.asama_sayfalar_aciliyor)
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val id = try {
                withContext(Dispatchers.IO) {
                    uris.forEach { com.notauyumu.studio.data.IceGirisi.onDenetle(ctx, it, com.notauyumu.core.ice.Amac.ESER_SAYFASI) }
                    val title = library.displayNameOf(uris.first())?.substringBeforeLast('.')?.takeIf { kind == PageLoader.Kind.PDF } ?: m(R.string.fotograftan_okunan_nota)
                    com.notauyumu.studio.arkaplan.AgirIsler.omrHazirla(ctx, uris, kind == PageLoader.Kind.PDF, title)
                }
            } catch (e: com.notauyumu.studio.data.IceRetHatasi) {
                importProgress = null; iceReddet(e, com.notauyumu.core.ice.Amac.ESER_SAYFASI); return@launch
            } catch (e: ScoreFormatException) {
                importProgress = null; message = e.message; return@launch
            } catch (e: Throwable) {
                importProgress = null
                message = com.notauyumu.studio.data.Depolama.ileti(ctx, e) ?: m(R.string.nota_okunamadi, e.message ?: e.javaClass.simpleName)
                return@launch
            }
            agirIsiIzle(id, ac = true)
        }
    }

    fun importRecording(uri: Uri, kind: Library.RecordingKind, voices: Int) {
        importTitle = m(R.string.baslik_kayit_cozumleniyor)
        pendingAudio = null
        if (importProgress != null) return
        importProgress = 0f to m(R.string.asama_basliyor)
        // EK2 E4: çözümleme ağır iştir (WorkManager); uygulama kapatılsa da sürer, adım adım kaldığı yerden devam eder
        agirIsBaslat(uri, R.string.kayit_cozumlenemedi) { ctx ->
            val title = library.displayNameOf(uri)?.substringBeforeLast('.') ?: m(R.string.ses_kaydi)
            com.notauyumu.studio.arkaplan.KayitTuru.hazirla(ctx, uri, title, kind, voices)
        }
    }

    /** v5 F3: Kontrol ağır işini başlatır (ilerleme penceresi, kuyruk, sonuç; yeni tür, K-044). */
    internal fun kontrolIsiBaslat(hazirla: (android.content.Context) -> String) {
        if (importProgress != null) return
        importTitle = m(R.string.baslik_kontrol_suruyor)
        importProgress = 0f to m(R.string.asama_basliyor)
        agirIsBaslat(null, R.string.is_kontrol_hata, hazirla = hazirla)
    }

    /**
     * EK2 E4: ağır işi başlatır. Ses girdisi önce denetlenir (ret iletisi hemen gelir, iş kurulmaz), sonra iş hazırlanır
     * (girdi iş klasörüne kopyalanır) ve kuyruğa konur; ilerleme ve sonuç [agirIsiIzle] ile. [eskiIs]: parti kaydı
     * sorusundan gelindiyse çözümlemesi devralınan iş; yeni iş hazırlanınca silinir.
     */
    internal fun agirIsBaslat(uri: Uri?, @StringRes hata: Int, eskiIs: String? = null, hazirla: (android.content.Context) -> String) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val id = try {
                withContext(Dispatchers.IO) {
                    // İş klasöründeki kopya (soru cevabı) zaten denetlenmişti
                    if (uri != null && com.notauyumu.studio.arkaplan.PartiTuru.isKimligi(ctx, uri) == null)
                        com.notauyumu.studio.data.IceGirisi.onDenetle(ctx, uri, com.notauyumu.core.ice.Amac.SES_KAYDI)
                    hazirla(ctx)
                }
            } catch (e: com.notauyumu.studio.data.IceRetHatasi) {
                importProgress = null; iceReddet(e, com.notauyumu.core.ice.Amac.SES_KAYDI); null
            } catch (e: ScoreFormatException) {
                importProgress = null; message = e.message; null
            } catch (e: Throwable) {
                importProgress = null
                message = com.notauyumu.studio.data.Depolama.ileti(ctx, e) ?: m(hata, e.message ?: e.javaClass.simpleName); null
            }
            eskiIs?.let { e -> withContext(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, e) } }
            if (id != null) agirIsiIzle(id, ac = true)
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
        if (importProgress != null) return
        importTitle = m(R.string.baslik_kayit_eslestiriliyor)
        importProgress = 0f to m(R.string.asama_basliyor)
        // EK2 E4: ağır iş; parti kaydı sorusundan ("çok partili") gelindiyse çözümleme o işten devralınır
        val eski = com.notauyumu.studio.arkaplan.PartiTuru.isKimligi(getApplication(), uri)
        agirIsBaslat(uri, R.string.eslestirme_yapilamadi, eskiIs = eski) { c ->
            com.notauyumu.studio.arkaplan.EsleTuru.hazirla(c, uri, p.entry.id, p.score.title, oncekiIs = eski)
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

    /**
     * EK2 E2 §4: parti kaydı tek parti olarak kesinleşmedi; soru penceresi açık. Uygulama reddetmez: kullanıcı önerilen
     * partiyi onaylar, başka bir partiyi elle seçer (kalite uyarısıyla kabul) ya da kaydı çok partili olarak eşletir.
     */
    var partiKaydiSorusu by mutableStateOf<com.notauyumu.studio.data.Library.PartiKaydiSorusu?>(null); private set

    fun partiKaydiSorusuKapat() { partiKaydiSorusu?.let { soruIsiniSil(it.uri) }; partiKaydiSorusu = null }

    /** EK2 E4: soru kapandı; kaydın çözümlemesini tutan ağır iş klasörü silinir. */
    private fun soruIsiniSil(uri: Uri) {
        val ctx = getApplication<Application>()
        com.notauyumu.studio.arkaplan.PartiTuru.isKimligi(ctx, uri)?.let { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, it) }
    }

    /** [Evet]: önerilen parti; öbür partilerin izi ya da kanıt zayıflığı varsa kalite uyarısıyla. */
    fun partiKaydiSorusuEvet() {
        val s = partiKaydiSorusu ?: return
        partiKaydiSorusu = null
        s.parti?.let { partiKaydiEkle(s.uri, it, kaliteUyarisi = s.diger.isNotEmpty() || s.kanitZayif) } ?: soruIsiniSil(s.uri)
    }

    /** Elle seçim ("Bu kayıt yalnız: Bas"): her zaman kabul, kalite uyarısıyla. */
    fun partiKaydiSorusuSec(lineId: String) {
        val s = partiKaydiSorusu ?: return
        partiKaydiSorusu = null
        partiKaydiEkle(s.uri, lineId, kaliteUyarisi = true)
    }

    /** [Hayır, çok partili]: kayıt bütün koro kaydı gibi notaya eşlenir (kayıt özeti penceresi). */
    fun partiKaydiSorusuCokPartili() {
        val s = partiKaydiSorusu ?: return
        partiKaydiSorusu = null
        importAligned(s.uri)
    }

    /** EK3 X3 madde 4: parti kaydı bölünmüş bir partiye benziyor; hazırlayan alt partiyi seçer (öneriyle). */
    var altPartiKaydiSorusu by mutableStateOf<com.notauyumu.studio.data.Library.AltPartiSorusu?>(null); private set

    fun altPartiKaydiSorusuKapat() { altPartiKaydiSorusu?.let { soruIsiniSil(it.uri) }; altPartiKaydiSorusu = null }

    /** "Bu kayıt: Tenor 1": seçilen alt partiye eklenir. */
    fun altPartiKaydiSec(lineId: String) {
        val s = altPartiKaydiSorusu ?: return
        altPartiKaydiSorusu = null
        partiKaydiEkle(s.uri, lineId)
    }

    // ---------------------------------------------------------------- EK3 X3: alt partiler (hazırlayan)

    /** "Tenoru ikiye böl" penceresi açık (bölünecek parti); null: kapalı. */
    var altPartiBolAdayi by mutableStateOf<com.notauyumu.core.AltParti.Aday?>(null)

    /** [partName] partisini [yol] ile ikiye böler; eser yeniden yüklenir, açık parti bölündüyse 1. alt partiye geçilir. */
    fun altPartiBol(partName: String, yol: com.notauyumu.core.AltPartiYolu?) {
        altPartiBolAdayi = null
        altPartiDegistir {
            val (s, tasinan) = library.altPartiBol(it, partName, yol)
            val adlar = s.lines.filter { l -> l.altParti != null && l.partName == partName }.sortedBy { l -> l.altParti!!.no }.map { l -> l.name }
            m(R.string.alt_parti_bolundu, partName, adlar.getOrElse(0) { "" }, adlar.getOrElse(1) { "" }) +
                (tasinan?.let { t -> " " + m(R.string.alt_parti_kayit_tasindi, partName, t) } ?: "")
        }
    }

    /** Bölmeyi kaldırır (alt partilerin kaydı yoksa). */
    fun altPartiBirlestir(grup: com.notauyumu.core.AltParti.Grup) {
        altPartiDegistir { library.altPartiBirlestir(it, grup.grup); m(R.string.alt_parti_birlestirildi, grup.partName) }
    }

    private fun altPartiDegistir(is_: (String) -> String) {
        val p = piece ?: return
        if (p.entry.isDemo) return
        silmeyiKesinlestir()
        viewModelScope.launch {
            try {
                val metin = withContext(Dispatchers.IO) { is_(p.entry.id) }
                val (score, yazili) = withContext(Dispatchers.IO) { library.calinacak(p.entry.id) }
                entries = library.entries()
                if (piece === p) {
                    piece = LoadedPiece(p.entry, score, yazili).also { it.backing = p.backing }
                    p.partiKayitlari = null; p.partiEsnetilmis.clear(); partiKayitSurumu++
                    if (score.lines.none { it.id == lineId }) {
                        val eski = p.score.lines.firstOrNull { it.id == lineId }
                        val yeni = score.voices.firstOrNull { it.altParti?.eskiId == lineId || it.altParti?.grup == lineId }
                            ?: eski?.let { e -> score.voices.firstOrNull { it.altParti == null && it.partName == e.partName } }
                            ?: score.voices.firstOrNull() ?: score.lines.first()
                        selectLine(yeni.id)
                    } else hazirla()
                }
                message = metin
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                message = com.notauyumu.studio.data.Depolama.ileti(getApplication(), e) ?: m(R.string.alt_parti_bolunemedi)
            }
        }
    }

    // ---------------------------------------------------------------- EK3 X3 (c): notada olmayan bölünme

    /** Kayıttan çıkan alt parti önerisi (onay ekranı açık); kabul edilene kadar eser değişmez. */
    data class AltKayitOnerisi(val isId: String, val eserId: String, val lineId: String, val ad: String, val oneri: com.notauyumu.core.KayittanAltParti.Oneri)

    var altKayitOnerisi by mutableStateOf<AltKayitOnerisi?>(null); private set

    /** [lineId] alt partisinin saklı kaydından notaları çıkarır (ağır iş; ekran kapalıyken de sürer). */
    fun altKayittanCikar(lineId: String) {
        val p = piece ?: return
        if (importProgress != null || p.entry.isDemo) return
        silmeyiKesinlestir()
        importTitle = m(R.string.baslik_alt_kayit)
        importProgress = 0f to m(R.string.asama_basliyor)
        val ad = p.yazili.lines.firstOrNull { it.id == lineId }?.name ?: lineId
        agirIsBaslat(null, R.string.alt_kayit_olmadi) { c -> com.notauyumu.studio.arkaplan.AltKayitTuru.hazirla(c, p.entry.id, lineId, "${p.score.title}, $ad") }
    }

    private suspend fun altKayitSonucu(id: String, son: com.notauyumu.studio.arkaplan.AgirIsler.Son.Tamam) {
        val ctx = getApplication<Application>()
        val lineId = son.ek["parti"] ?: return
        val o = withContext(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AltKayitTuru.oneri(ctx, id) }
        if (o == null || son.eserId == null) { withContext(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id) }; message = m(R.string.alt_kayit_olmadi, ""); return }
        if (piece?.entry?.id != son.eserId) entries.firstOrNull { it.id == son.eserId }?.let(::openPiece)
        val ad = piece?.yazili?.lines?.firstOrNull { it.id == lineId }?.name ?: lineId
        altKayitOnerisi = AltKayitOnerisi(id, son.eserId, lineId, ad, o)
    }

    /** Vazgeç: eser değişmez, iş klasörü silinir. */
    fun altKayitVazgec() {
        val o = altKayitOnerisi ?: return
        altKayitOnerisi = null
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, o.isId) }
    }

    /** Kabul: alt partinin notaları önerideki gibi olur, grup "kayıttan" yolunda. */
    fun altKayitKabul() {
        val o = altKayitOnerisi ?: return
        altKayitOnerisi = null
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, o.isId) }
        if (piece?.entry?.id != o.eserId) return
        altPartiDegistir { library.altKayitKabul(it, o.lineId, o.oneri.yeniNotalar); m(R.string.alt_kayit_kabul_edildi, o.ad) }
    }

    /** Ek görev 3 §4: bir partinin ayrı kaydı (parti kendiliğinden bulunur, kayıt eserin zamanına oturtulur). */
    fun partiKaydiEkle(uri: Uri, lineId: String? = null, kaliteUyarisi: Boolean = false) {
        val p = piece ?: return
        if (importProgress != null) return
        silmeyiKesinlestir() // EK3 X1: bekleyen silme yeni kaydın üstüne geri gelmesin
        importTitle = m(R.string.baslik_parti_kaydi_ekleniyor)
        importProgress = 0f to m(R.string.asama_basliyor)
        // EK2 E4: ağır iş; sorudan gelindiyse (kayıt iş klasöründe) çözümleme yeniden yapılmaz
        val eski = com.notauyumu.studio.arkaplan.PartiTuru.isKimligi(getApplication(), uri)
        agirIsBaslat(uri, R.string.parti_kaydi_eklenemedi, eskiIs = eski) { c ->
            com.notauyumu.studio.arkaplan.PartiTuru.hazirla(c, uri, p.entry.id, p.score.title, lineId, kaliteUyarisi, library.ilkPartiKaydi(p.entry.id), oncekiIs = eski)
        }
    }

    /** Parti kaydı işi bitti: soru (iş klasörü soru kapanana kadar durur) ya da eklenen kaydın özeti. */
    private suspend fun partiSonucu(id: String, son: com.notauyumu.studio.arkaplan.AgirIsler.Son.Tamam) {
        val ctx = getApplication<Application>()
        val soru = com.notauyumu.studio.arkaplan.PartiTuru.soru(ctx, id, son)
        if (soru != null) {
            if (piece?.entry?.id != son.eserId) entries.firstOrNull { it.id == son.eserId }?.let(::openPiece)
            when (soru) {
                is Library.PartiKaydiSorusu -> partiKaydiSorusu = soru
                is Library.AltPartiSorusu -> altPartiKaydiSorusu = soru
            }
            return
        }
        com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id)
        val p = piece?.takeIf { it.entry.id == son.eserId }
        if (p != null) {
            p.partiKayitlari = null; p.partiEsnetilmis.clear(); partiKayitSurumu++
            // Görev 4 B: ilk parti kaydı ortak ekseni kurdu; eser o kaydın zamanını izler
            val (score, yazili) = withContext(Dispatchers.IO) { library.calinacak(p.entry.id) }
            if (piece === p) {
                piece = LoadedPiece(p.entry, score, yazili).also { it.backing = p.backing }
                if (range.last > score.measures.size) range = 1..score.measures.size
            }
            if (prefs.tempoPercent != 100) updatePrefs(prefs.copy(tempoPercent = 100))
        } else {
            partiKayitSurumu++
            entries.firstOrNull { it.id == son.eserId }?.let(::openPiece)
        }
        message = son.ek["metin"]
    }

    // ---------------------------------------------------------------- EK3 X1: parti kaydı silme ve geri alma

    /** v5 F3: silinen kontrol kaydı çöpte; 10 sn "Geri al" (X1 düzeni). */
    internal fun kontrolSilindi(islem: com.notauyumu.studio.data.KontrolDeposu.CopIslemi) {
        silmeyiKesinlestir()
        geriAlma = GeriAlma(m(R.string.kontrol_silindi), kontrol = islem)
        geriAlmaZamanlayici = viewModelScope.launch { kotlinx.coroutines.delay(GeriAlma.SURE_MS); silmeyiKesinlestir() }
    }

    /** Silinen kayıtlar çöpte bekliyor; [metin] Snackbar'da "Geri al" ile gösterilir. */
    class GeriAlma(val metin: String, internal val islem: Library.CopIslemi? = null, internal val eser: Library.EserCopIslemi? = null,
                   internal val kontrol: com.notauyumu.studio.data.KontrolDeposu.CopIslemi? = null) {
        companion object { const val SURE_MS = 10_000L }
    }

    var geriAlma by mutableStateOf<GeriAlma?>(null); private set
    private var geriAlmaZamanlayici: kotlinx.coroutines.Job? = null

    /** Açık eserde kaydı olan partiler (id → ad), eserdeki sırayla. */
    fun kayitliPartiler(): List<Pair<String, String>> {
        val p = piece ?: return emptyList()
        val adlar = p.yazili.lines.associate { it.id to it.name }
        return library.partiKayitlari(p.entry.id, p.yazili.lines).map { it to (adlar[it] ?: it) }
    }

    /** Yalnız [lineId] partisinin kaydı kaldırılır; öbür partilerin kayıtları ve eksen kalır. */
    fun partiKaydiniSil(lineId: String) {
        val ad = piece?.yazili?.lines?.firstOrNull { it.id == lineId }?.name ?: return
        kayitlariSil(listOf(lineId)) { m(R.string.parti_kaydi_kaldirildi, ad) }
    }

    /** Eserin bütün parti kayıtları (açıkça adlandırılmış toplu silme). */
    fun butunPartiKayitlariniSil() {
        val ids = kayitliPartiler().map { it.first }
        kayitlariSil(ids) { n -> getApplication<Application>().resources.getQuantityString(R.plurals.kayit_kaldirildi, n, n) }
    }

    private fun kayitlariSil(lineIds: List<String>, metin: (Int) -> String) {
        val p = piece ?: return
        silmeyiKesinlestir()
        val islem = library.kayitlariCopeTasi(p.entry.id, lineIds) ?: return
        parcaKayitlariniYenile()
        geriAlma = GeriAlma(metin(islem.partiler.size), islem)
        geriAlmaZamanlayici = viewModelScope.launch { kotlinx.coroutines.delay(GeriAlma.SURE_MS); silmeyiKesinlestir() }
    }

    /** Snackbar'daki "Geri al": çöpteki kayıtlar (ve gerekirse eksen) yerine döner. */
    fun silmeyiGeriAl() {
        val g = geriAlma ?: return
        geriAlmaZamanlayici?.cancel(); geriAlmaZamanlayici = null; geriAlma = null
        g.kontrol?.let { kontrol.silmeyiGeriAl(it); message = m(R.string.kontrol_geri_alindi) }
        g.islem?.let { islem ->
            library.geriAl(islem)
            if (piece?.entry?.id == islem.eserId) parcaKayitlariniYenile() else partiKayitSurumu++
            message = m(R.string.kayit_geri_alindi)
        }
        g.eser?.let { e ->
            library.eseriGeriAl(e)
            entries = library.entries()
            message = m(R.string.eser_geri_alindi)
        }
    }

    /** Geri alma süresi bitti (ya da yeni bir silme, kayıt ekleme başladı): çöpteki dosyalar kalıcı silinir. */
    fun silmeyiKesinlestir() {
        val g = geriAlma ?: return
        geriAlmaZamanlayici?.cancel(); geriAlmaZamanlayici = null; geriAlma = null
        g.islem?.let(library::kesinlestir)
        g.eser?.let(library::eseriKesinlestir)
        g.kontrol?.let(kontrol.depo::kesinlestir)
    }

    private fun parcaKayitlariniYenile() {
        val p = piece ?: return
        p.partiKayitlari = null; p.partiEsnetilmis.clear(); partiKayitSurumu++
        // Görev 4 B: son parti kaydı da gittiyse eser notanın kendi zamanına döner; geri alınınca yine kaydın zamanına
        val (score, yazili) = library.calinacak(p.entry.id)
        piece = LoadedPiece(p.entry, score, yazili).also { it.backing = p.backing }
        if (range.last > score.measures.size) range = 1..score.measures.size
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
                message = com.notauyumu.studio.data.Depolama.ileti(getApplication(), e) ?: m(R.string.kayit_eklenemedi, e.message ?: e.javaClass.simpleName)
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
            } catch (e: com.notauyumu.studio.data.IceRetHatasi) {
                iceReddet(e, com.notauyumu.core.ice.Amac.SES_KAYDI)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                message = com.notauyumu.studio.data.Depolama.ileti(getApplication(), e) ?: m(R.string.eslestirme_yapilamadi, e.message ?: e.javaClass.simpleName)
            } finally {
                importProgress = null
            }
        }
    }

    // ---------------------------------------------------------------- kitaplık

    fun import(uri: Uri) {
        if (busy || importProgress != null) return
        busy = true
        // EK2 E1: tür uzantıyla/MIME ile değil içerikle anlaşılır; boyut okumadan önce denetlenir; her hata iletiye döner
        val amac = com.notauyumu.core.ice.Amac.NOTA
        viewModelScope.launch {
            var gelen: com.notauyumu.studio.data.GelenDosya? = null
            try {
                // V4: koristin sonuç dosyası (içerikten tanınır): şef özetine eklenir, eser açılmaz
                val sonuc = withContext(Dispatchers.IO) { runCatching { sefDeposu.dene(getApplication(), uri) }.getOrNull() }
                if (sonuc != null) {
                    sefSonuclari = withContext(Dispatchers.IO) { sefDeposu.hepsi() }
                    message = m(R.string.sef_sonuc_eklendi, sonuc.partiAdi, (sonuc.genel * 100).roundToInt(), sefSonuclari.size)
                    sefOzetiAcik = true
                    return@launch
                }
                val g = when (val s = withContext(Dispatchers.IO) { com.notauyumu.studio.data.IceGirisi.al(getApplication(), uri, amac) }) {
                    is com.notauyumu.core.ice.IceSonuc.Ret -> throw com.notauyumu.studio.data.IceRetHatasi(s.hata, amac)
                    is com.notauyumu.core.ice.IceSonuc.Tamam -> s.deger
                }
                gelen = g
                if (g.tur == com.notauyumu.core.ice.DosyaTuru.PDF || g.tur.gorselMi) {
                    // Görev 6 D1: korist modunda nota okuma (PDF, fotoğraf) yok; ne yapılacağı söylenir
                    if (!korist.hazirlayan) { message = m(R.string.korist_pdf_uyari); return@launch }
                    busy = false
                    importScanned(listOf(uri), if (g.tur == com.notauyumu.core.ice.DosyaTuru.PDF) PageLoader.Kind.PDF else PageLoader.Kind.IMAGE)
                    return@launch
                }
                val entry = withContext(Dispatchers.IO) { library.importGelen(g) }
                entries = library.entries()
                openPiece(entry)
            } catch (e: Iptal) {
                message = m(R.string.vazgecildi)
            } catch (e: ScoreFormatException) {
                message = e.message
            } catch (e: Throwable) {
                iceReddet(e, amac)
            } finally {
                gelen?.let { g -> withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { g.sil() } }
                busy = false
            }
        }
    }

    fun openPiece(entry: PieceEntry) { viewModelScope.launch { eseriAc(entry) } }

    /** v5 F5: eser ekranını açar ve biten işi bekletir ("Bu bölümü çalış" açılıştan sonra aralık seçer). */
    internal suspend fun eseriAc(entry: PieceEntry) {
        run {
            busy = true
            try {
                // Görev 3 A: dinleme, söyleme ve puanlama formu açılmış sırayla yapılır (Görev 4 B: parti kaydı eksen
                // kurduysa o kaydın zamanıyla)
                val (score, yazili) = withContext(Dispatchers.IO) { library.calinacak(entry.id) }
                piece = LoadedPiece(entry, score, yazili)
                // Görev 4 B: kayıtlı eser kayıttaki tempoda, %100 açılır (yavaşlatma ayarı başka eserden kalmasın)
                if (prefs.tempoPercent != 100 && withContext(Dispatchers.IO) { library.hasRecording(entry.id, yazili) }) updatePrefs(prefs.copy(tempoPercent = 100))
                // Görev 6 D2: bu eserde elle seçilen parti, yoksa kayıtlı partinin en yakın eşleşmesi; yoksa sorulur
                val acilis = korist.acilis(score.voices, library.lastLine(entry.id))
                lineId = acilis.lineId ?: (score.voices.firstOrNull() ?: score.lines.first()).id
                partiSorusu = when {
                    acilis.sor -> PartiSorusu.YOK
                    korist.partiSorulmadi && acilis.lineId == null && score.voices.size > 1 -> PartiSorusu.GENEL
                    else -> null
                }
                // EK3 X3: kayıtlı parti bölünmüş bir partiye düştüyse ve alt partiler farklıysa bir kez sorulur
                altPartiSecimi = if (partiSorusu == null) korist.altPartiSecimi(score.voices, acilis) else null
                range = 1..score.measures.size
                kalinanYeriUygula(entry.id, score.measures.size) // EK2 E4
                screen = Screen.Piece
                hazirla() // Görev 6 D6
                porteOnYukle() // Görev 7 §5.1
            } catch (e: Throwable) {
                message = (e as? ScoreFormatException)?.message ?: m(R.string.eser_acilamadi)
            } finally {
                busy = false
            }
        }
    }

    /**
     * EK3 X1: eser çöpe taşınır, 10 sn Snackbar'da "Geri al" kalır; koristin en iyi sonuçları hiç silinmez (eskiden
     * eserle birlikte siliniyordu: veri kaybı).
     */
    fun deletePiece(entry: PieceEntry) {
        silmeyiKesinlestir()
        val islem = library.eseriCopeTasi(entry.id) ?: return
        entries = library.entries()
        if (piece?.entry?.id == entry.id) { piece = null; screen = Screen.Library }
        geriAlma = GeriAlma(m(R.string.eser_silindi, islem.baslik), eser = islem)
        geriAlmaZamanlayici = viewModelScope.launch { kotlinx.coroutines.delay(GeriAlma.SURE_MS); silmeyiKesinlestir() }
    }

    fun best(lineId: String): Double? = piece?.let { library.best(it.entry.id, lineId) }

    // ---------------------------------------------------------------- ayarlar

    fun selectLine(id: String) {
        lineId = id
        piece?.let { library.setLastLine(it.entry.id, id) }
        hazirla()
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

    fun updatePrefs(p: PracticePrefs) { prefs = p; library.savePrefs(p); if (screen == Screen.Piece) hazirla() }

    var gecikmeOlculuyor by mutableStateOf(false); private set

    /** Otomatik gecikme ölçümü: bipleri çalma motoruyla çal, aynı motorla dinle (bkz. core GecikmeOlcumu). */
    fun gecikmeOlc() {
        if (gecikmeOlculuyor || session != null) return
        gecikmeOlculuyor = true
        viewModelScope.launch {
            try {
                val sonuc = gecikmeOlcHam()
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

    /** Bipleri çalma motoruyla çalıp aynı motorla dinler; gecikme ayarına yazmaz (Ayarlar ve §6.3 cihaz kontrolü). */
    internal suspend fun gecikmeOlcHam(): com.notauyumu.core.GecikmeOlcumu.Sonuc? {
        val s = com.notauyumu.core.GecikmeOlcumu.bipEseri()
        val mix = MixSettings(ownGain = 1f, othersGain = 0f, metronome = false, countIn = false, startingPitch = false)
        val arr = ArrangementBuilder.build(s, s.lines[0].id, mix, 0.0, s.durationSec)
        return withContext(Dispatchers.Default) {
            val e = PracticeEngine(arr, mix, listenToMic = true, latencySec = 0.0)
            e.start()
            try {
                val t0 = System.currentTimeMillis()
                while (!e.finished && e.failure == null && System.currentTimeMillis() - t0 < 15_000) Thread.sleep(50)
            } finally { e.stop() }
            e.failure?.let { throw ScoreFormatException(m(it)) }
            com.notauyumu.core.GecikmeOlcumu.hesapla(e.samples.toList())
        }
    }

    // ---------------------------------------------------------------- Görev 7 §6.3: cihaz kontrolü

    var cihazKontrolu by mutableStateOf<CihazKontroluDurumu?>(null); private set

    fun cihazKontroluAc() {
        if (session != null) return
        val app = getApplication<Application>()
        val olcer = com.notauyumu.studio.audio.CihazOlcerAndroid(
            app, surum,
            gecikmeOlc = { if (gecikmeOlculuyor) null else { gecikmeOlculuyor = true; try { gecikmeOlcHam() } finally { gecikmeOlculuyor = false } } },
            cikislarOku = {
                val c = runCatching { sesYoneticisi().getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).map { cikisTuru(it.type) } }.getOrDefault(emptyList())
                val d = com.notauyumu.core.KulaklikAlgilama.durum(c)
                c.map { com.notauyumu.core.CihazKontrolu.cikisAdi(it) }.distinct() to (if (d == com.notauyumu.core.KulaklikDurumu.BELIRSIZ) null else d == com.notauyumu.core.KulaklikDurumu.TAKILI)
            },
            omrOku = if (korist.hazirlayan) ({ withContext(Dispatchers.Default) { library.omrDene() } }) else null,
        )
        cihazKontrolu = CihazKontroluDurumu(olcer, korist.hazirlayan, viewModelScope, {
            java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.forLanguageTag("tr")).format(java.util.Date())
        }, app::getString)
        screen = Screen.CihazKontrolu
    }

    /** Raporu JSON dosyası ve okunur özet olarak paylaşır (kullanıcının seçtiği uygulamayla; uygulama ağ kullanmaz). */
    fun cihazRaporunuPaylas() {
        val d = cihazKontrolu ?: return
        val ctx = getApplication<Application>()
        val f = java.io.File(java.io.File(ctx.cacheDir, "paylas").apply { mkdirs() }, "cihaz-kontrolu.json").apply { writeText(d.json()) }
        share = ShareRequest(f, "application/json", d.ozet())
    }

    fun selectRange(r: IntRange) {
        val n = piece?.score?.measures?.size ?: return
        val a = r.first.coerceIn(1, n); val b = r.last.coerceIn(a, n)
        range = a..b
        hazirla()
    }

    // ---------------------------------------------------------------- oynatma hazırlığı (Görev 6 D6)

    /** Dinle'ye basıldığında hazırlık bitmemişse "Hazırlanıyor" gösterilir; ekran donmaz. */
    var hazirlaniyor by mutableStateOf(false); private set
    private var hazirlik: kotlinx.coroutines.Job? = null
    /** Son hazırlanan Dinle düzeni ve anahtarı (eser, parti, ayarlar, aralık). */
    @Volatile private var hazirDuzen: Pair<String, Duzen>? = null

    private fun dinleAnahtari(p: LoadedPiece, line: String, pr: com.notauyumu.studio.data.PracticePrefs, r: IntRange) =
        "${p.entry.id}|$line|$pr|$r"

    /**
     * Görev 6 D6: eser ekranı açılır açılmaz (ve parti, tempo, aralık değişince) oynatma hazırlığı arka planda yapılır:
     * kayıtlar diskten okunur, gerekiyorsa perdesi korunarak esnetilir, Dinle düzeni kurulur, sentez kodu ısıtılır.
     * Dinle'ye basıldığında yalnız ses başlatılır.
     */
    fun hazirla() {
        val p = piece ?: return
        val line = lineId ?: return
        val pr = prefs; val r = range
        hazirlik?.cancel()
        val duzenHazir = kotlinx.coroutines.CompletableDeferred<Unit>()
        dinleHazir = duzenHazir
        hazirlik = viewModelScope.launch(Dispatchers.Default) {
            val t0 = System.nanoTime()
            fun ms(t: Long) = (System.nanoTime() - t) / 1_000_000
            try {
                runCatching {
                    val pct = pr.tempoPercent
                    val partiler = p.partiKayitlari ?: library.partRecordings(p.entry.id, p.score.lines).also { p.partiKayitlari = it }
                    if (p.score.fromRecording && pr.backingGain > 0f) {
                        val orig = p.backing ?: library.backing(p.entry.id)?.also { p.backing = it }
                        if (orig != null && pct != 100 && p.stretched[pct] == null)
                            p.stretched[pct] = BackingTrack(com.notauyumu.core.TimeStretch.stretch(orig.samples, orig.sampleRate, pct / 100.0), orig.sampleRate)
                    }
                    kotlinx.coroutines.yield()
                    if (partiler.isNotEmpty() && pct != 100 && p.partiEsnetilmis[pct] == null) p.partiEsnetilmis[pct] = partiler.map { b ->
                        BackingTrack(com.notauyumu.core.TimeStretch.stretch(b.samples, b.sampleRate, pct / 100.0), b.sampleRate, b.lineId)
                    }
                    val kayitMs = ms(t0)
                    kotlinx.coroutines.yield()
                    val t1 = System.nanoTime()
                    val d = duzenKur(p, line, Mode.LISTEN, speaker = false, pr, r) ?: return@runCatching
                    hazirDuzen = dinleAnahtari(p, line, pr, r) to d
                    val duzenMs = ms(t1)
                    duzenHazir.complete(Unit) // Dinle artık başlayabilir; ısıtma arkadan sürer
                    // Sentez kodunu ısıt (ilk basışta sınıf yükleme ve derleme beklemesin); ses çıkmaz
                    val t2 = System.nanoTime()
                    val sr = com.notauyumu.core.SynthRenderer(PracticeEngine.OUT_RATE, d.arrangement, d.mix, d.backing, d.from, d.until, d.partiCal)
                    val buf = FloatArray(1024); repeat(8) { sr.render(buf) }
                    sonHazirlik = "kayitlar=${kayitMs} ms duzen=${duzenMs} ms isitma=${ms(t2)} ms toplam=${ms(t0)} ms"
                }
            } finally { duzenHazir.complete(Unit) }
        }
    }

    /** Dinle düzeni hazır olunca tamamlanır (ısıtma beklenmez). */
    private var dinleHazir: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    /** Son hazırlığın adım süreleri (performans testi ve sorun raporu için). */
    @Volatile var sonHazirlik: String? = null; private set

    /** Bir oturumun çalma düzeni (eşliksiz hariç). */
    private class Duzen(
        val scaled: com.notauyumu.core.Score, val sLine: com.notauyumu.core.VoiceLine, val from: Double, val until: Double,
        val arrangement: com.notauyumu.core.Arrangement, val tamDuzen: com.notauyumu.core.Arrangement, val mix: MixSettings,
        val backing: BackingTrack?, val partiCal: List<BackingTrack>, val partiTum: List<BackingTrack>,
    )

    // ---------------------------------------------------------------- oturum

    fun back() {
        when (screen) {
            Screen.Practice -> stopSession(abandon = true)
            Screen.Result -> screen = Screen.Piece
            Screen.Edit -> closeEditor(save = false)
            Screen.Form -> formDuzen?.let { if (it.dirty) it.cikisSor = true else formuKapat(kaydet = false) }
            Screen.Piece -> { screen = Screen.Library; prepareStep = null }
            Screen.Ayarlar -> screen = Screen.Library
            Screen.CihazKontrolu -> { cihazKontrolu?.iptal(); cihazKontrolu = null; screen = Screen.Ayarlar }
            Screen.Kontrol -> { kontrol.sesiDurdur(); screen = Screen.Library }
            Screen.KontrolSonuc -> { kontrol.sesiDurdur(); screen = Screen.Kontrol }
            Screen.Library -> Unit
        }
    }

    fun startSession(m: Mode, secilenYol: SoyleYolu? = null) {
        val p = piece ?: return
        // GOREV-6 D5: izin sonradan geri alındıysa (ayarlardan) mikrofon açılmaya çalışılmaz; ne yapılacağı söylenir
        if (m == Mode.SING && testMikrofonu == null && !mikrofonIzniVar()) { message = this@AppViewModel.m(R.string.mikrofon_izni_ayarlar); return }
        val yol = if (m == Mode.SING) secilenYol ?: soyleYolu() ?: return else null
        // Görev 6 D6: hazırlık sürüyorsa "Hazırlanıyor" gösterilir, bitince oturum kendiliğinden başlar (ekran donmaz)
        val h = dinleHazir
        if (m == Mode.LISTEN && h != null && !h.isCompleted) {
            if (hazirlaniyor) return
            hazirlaniyor = true
            viewModelScope.launch { h.await(); hazirlaniyor = false; if (screen == Screen.Piece) startSession(m, yol ?: secilenYol) }
            return
        }
        korist.calisildi(p.entry.id) // Görev 6 D1: kitaplıkta son çalışılan en üstte
        // Kayıt %100 dışında çalınacaksa önce perdesi korunarak esnetilir (bir kez; tempo başına saklanır)
        val wantsBacking = p.score.fromRecording && prefs.backingGain > 0f && (m == Mode.LISTEN || yol == SoyleYolu.KULAKLIK)
        val pct = prefs.tempoPercent
        val partiler = p.partiKayitlari ?: library.partRecordings(p.entry.id, p.score.lines).also { p.partiKayitlari = it }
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

    /** Oturumun çalma düzeni (Dinle ve kulaklıkla/hoparlörle söyleme); arka plan hazırlığı da bunu kullanır. */
    private fun duzenKur(p: LoadedPiece, lineId: String, m: Mode, speaker: Boolean, prefs: PracticePrefs, range: IntRange): Duzen? {
        val line = p.score.lines.firstOrNull { it.id == lineId } ?: return null
        val scaled = p.score.scaled(prefs.tempoPercent / 100.0)
        val sLine = scaled.lines.first { it.id == line.id }
        val from = scaled.measures[range.first - 1].startSec
        val until = scaled.measures[range.last - 1].endSec
        // Hoparlörden çalarken mikrofon kendi partini duyup "doğru söylüyorsun" sanmasın: kendi partin kapanır,
        // ön sayımda yalnızca başlangıç notası verilir. Kulaklıkta tam eşlik.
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
        return Duzen(scaled, sLine, from, until, arrangement, tamDuzen, finalMix, backing, partiCal, partiTum)
    }

    /** Görev 5 T1: söylenen parti ve öbür partilerle hedef bilgili perde kararı (analiz hızında). */
    private fun hedefliAkis(score: com.notauyumu.core.Score, line: com.notauyumu.core.VoiceLine) =
        // EK3 X3: kardeş alt partinin ortak notaları arka plan değil (web ile aynı)
        com.notauyumu.core.HedefliAkis(PracticeEngine.ANALYSIS_RATE, line, com.notauyumu.core.AltParti.arkaPlanNotalari(score, line))

    private fun beginSession(m: Mode, yol: SoyleYolu?) {
        val p = piece ?: return
        val line = p.score.lines.firstOrNull { it.id == lineId } ?: return
        stopEngine()
        if (m == Mode.SING && yol == SoyleYolu.ESLIKSIZ) {
            val scaled = p.score.scaled(prefs.tempoPercent / 100.0)
            val sLine = scaled.lines.first { it.id == line.id }
            val from = scaled.measures[range.first - 1].startSec
            val until = scaled.measures[range.last - 1].endSec
            // K-024: yalnız başlangıç notası (istenirse akor), sonra sessizlik; tempo ekranda görsel vuruşla verilir.
            // Mikrofon yalnız koristi duyar; puanlama kulaklıklı yolla aynı.
            val arr = com.notauyumu.core.Esliksiz.duzen(scaled, line.id, from, until, esliksizAkor)
            val eng = PracticeEngine(arr, com.notauyumu.core.Esliksiz.MIX, listenToMic = true, latencySec = prefs.latencyMs / 1000.0, mikrofonKaynagi = testMikrofonu,
                hedefli = hedefliAkis(scaled, sLine), parcaliKayit = parcaliKayitAc(p, sLine, from, until, esliksiz = true), canliSwift = prefs.yeniCanliGosterge,
                mikrofonYolu = mikrofonYolu())
            oturumuBaslat(eng, m, SessionView(scaled, sLine, from, until, arr.countInSec, ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave).canliyla(prefs.yeniCanliGosterge),
                esliksiz = true, vuruslar = com.notauyumu.core.Esliksiz.vuruslar(scaled, from, until, arr.countInSec))
                .also { it.tempoMetni = tempoMetni(p, prefs.tempoPercent, p.partiKayitlari.orEmpty().isNotEmpty()) }, yolIzlensin = false)
            return
        }
        val speaker = m == Mode.SING && yol == SoyleYolu.HOPARLOR
        // Görev 6 D6: Dinle düzeni eser ekranında arka planda hazırlandıysa o kullanılır
        val d = hazirDuzen?.takeIf { m == Mode.LISTEN && it.first == dinleAnahtari(p, line.id, prefs, range) }?.second
            ?: duzenKur(p, line.id, m, speaker, prefs, range) ?: return
        val arrangement = d.arrangement; val finalMix = d.mix; val backing = d.backing; val partiCal = d.partiCal; val partiTum = d.partiTum
        val tamDuzen = d.tamDuzen
        val scaled = d.scaled; val sLine = d.sLine; val from = d.from; val until = d.until
        // Hoparlörle söyleme: kalibrasyon + hedefi bilen değerlendirme (çalan olaylar eser zamanına çevrilir)
        val hoparlor = if (speaker) com.notauyumu.studio.audio.HoparlorAyari(sLine,
            tamDuzen.events.map { it.copy(startSec = it.startSec + tamDuzen.scoreOffsetSec) }, gercekKayit = partiCal.isNotEmpty()) else null
        val eng = PracticeEngine(arrangement, finalMix, listenToMic = m == Mode.SING, latencySec = prefs.latencyMs / 1000.0, backing = backing, backingFrom = from, backingUntil = until, hoparlor = hoparlor, partiKayitlari = partiCal,
            hedefli = if (m == Mode.SING && !speaker) hedefliAkis(scaled, sLine) else null,
            mikrofonKaynagi = if (m == Mode.SING) testMikrofonu else null,
            parcaliKayit = if (m == Mode.SING && !speaker) parcaliKayitAc(p, sLine, from, until, esliksiz = false) else null,
            canliSwift = prefs.yeniCanliGosterge && m == Mode.SING && !speaker,
            mikrofonYolu = if (m == Mode.SING && !speaker) mikrofonYolu() else null)
        eng.ham = hamMikrofon()
        oturumuBaslat(eng, m, SessionView(scaled, sLine, from, until, arrangement.countInSec, ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave).canliyla(prefs.yeniCanliGosterge && !speaker).let { if (speaker) it.copy(sertSinir = true, hataCent = 2 * it.toleranceCents) else it }, speaker, // K-022
                eslik = if (m == Mode.SING && !speaker) com.notauyumu.core.AltParti.arkaPlanNotalari(scaled, sLine) else emptyList()) // K-123
            .also { it.tempoMetni = tempoMetni(p, prefs.tempoPercent, partiTum.isNotEmpty()) },
            yolIzlensin = m == Mode.SING)
    }

    private fun oturumuBaslat(eng: PracticeEngine, m: Mode, s: SessionView, yolIzlensin: Boolean) {
        engine = eng
        if (yolIzlensin) yolIzle(eng)
        // GOREV-6 D5: kulaklık çıkması, arama, başka uygulamanın sesi
        kesinti = com.notauyumu.studio.audio.SesKesintisi(getApplication()) { n -> viewModelScope.launch(Dispatchers.Main) { sesKesildi(n) } }
            .also { it.kulaklikIzlensin = !s.esliksiz; it.baslat() }
        mode = m
        report = null
        girisOzeti = null
        newRecord = false
        session = s
        screen = Screen.Practice
        eng.start()
        arkaPlanBasla(eng, m) // EK2 E4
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

    /**
     * Görev 6 T1/T2: hedefli söylemede oktav şüphesi olan notalar Basic Pitch'le sınanır (yalnız sonuç hesabında; model
     * yüklenemezse ölçümler olduğu gibi kalır). Süre son oturum bilgisine yazılır (S25+ ölçümü için).
     */
    private fun oktavKarari(s: SessionView, ses: com.notauyumu.core.ZamanliSes?, raw: List<com.notauyumu.core.PitchSample>): List<com.notauyumu.core.PitchSample> {
        val (d, ozet) = com.notauyumu.studio.arkaplan.SoyleAnalizi.oktavKarari(getApplication(), s.line, oburNotalar(s.score, s.line), ses, raw)
        ozet?.let { sonOktavKarari = it }
        return d
    }

    /** Oktav kararında hedef partinin dışındaki ses partilerinin notaları. */
    private fun oburNotalar(score: Score, line: VoiceLine) = score.lines.filter { it.id != line.id && !it.accompaniment }.flatMap { it.notes }

    /** Son oturumun oktav kararı özeti (sorun raporunda). */
    var sonOktavKarari: String? = null
        private set

    /** [abandon] = geri tuşu: rapor üretme. Aksi hâlde (bitti ya da "Bitir") rapor üret. */
    fun stopSession(abandon: Boolean) {
        val s = session
        val wasSing = mode == Mode.SING
        val puanYok = engine?.puanYok == true
        val yankiBaskin = engine?.yankiBaskin == true
        sonKalibrasyon = engine?.kalibrasyon?.let { "gecikme=%.3f ERL=%.1f RT60=%.2f bozulma=%.1f gurultu=%.0f kulaklik=%s".format(java.util.Locale.ROOT, it.gecikmeSn, it.erlDb, it.rt60, it.bozulmaDb, it.gurultuDb, it.kulaklik) + (engine?.islemciOrani?.let { o -> " islemci_orani=%.4f cihaz=%s".format(java.util.Locale.ROOT, o, android.os.Build.MODEL) } ?: "") + (engine?.koristYankiDb?.let { o -> " korist_yanki_db=%.1f".format(java.util.Locale.ROOT, o) } ?: "") }
        val durum = hoparlorDurumu
        val sesKaydi = engine?.sesKaydi
        stopEngine()
        arkaPlanBitir() // EK2 E4: bildirim kalkar, parça parça yazılan kayıt silinir (ölçümler bellekte)
        if (puanYok && !abandon && wasSing) { screen = Screen.Piece; message = durum ?: m(R.string.puan_verilemedi); return }
        if (yankiBaskin && !abandon && wasSing) { screen = Screen.Piece; message = m(R.string.puan_yanki_baskin); return }
        if (s == null || abandon || !wasSing) { screen = Screen.Piece; return }
        val until = minOf(s.until, s.now)
        if (until - s.from < 1.5 || s.raw.isEmpty()) { screen = Screen.Piece; message = m(R.string.daha_uzun_soyle); return }
        busy = true
        hataIcinSakla(s, sesKaydi, until)
        // EK2 E4: hedefli söylemede oktav kararı (Basic Pitch) ağır iştir: ekran kapalıyken ya da uygulama kapatılsa da
        // biter, sonuç ekranı aynı. Ses kaydı yoksa model işi yok; puan burada hesaplanır.
        val p0 = piece
        if (sesKaydi != null && sesKaydi.uzunluk > 0 && p0 != null) { soyleIsiBaslat(p0, s, sesKaydi, until); return }
        viewModelScope.launch {
            val kareler = withContext(Dispatchers.Default) { oktavKarari(s, sesKaydi, s.raw.toList()) }
            puanla(s, kareler, until)
        }
    }

    /** Puan verilmeyen sonucun iletisi; metin sonuçtaki gerçek nedene göre ([PuanYokMetni]). */
    private fun puanYokIletisi(r: PerformanceReport): String =
        PuanYokMetni.kaynak(r).let { (id, oranli) -> if (oranli) m(id, (r.evaluatedRatio * 100).toInt()) else m(id) }

    /** Söyle sonucu: ölçümler (oktav kararı uygulanmış) puanlanır, sonuç ekranı açılır. */
    private suspend fun puanla(s: SessionView, kareler: List<PitchSample>, until: Double) {
        hataKareleri = kareler
        val r = withContext(Dispatchers.Default) { Scorer.evaluate(s.line, s.score.measures, kareler, s.settings, s.from, until) }
        if (!r.puanGosterilir) {
            busy = false; screen = Screen.Piece
            message = puanYokIletisi(r)
            return
        }
        val p = piece
        newRecord = p != null && r.notes.isNotEmpty() && range == 1..p.score.measures.size &&
            library.recordScore(p.entry.id, s.line.id, r.overall)
        gecmis = gecmiseYaz(p, s.line.id, r)
        girisOzeti = if (s.esliksiz) null else girisHesapla(s.score, s.line, kareler, s.from, until, s.settings.forgiveOctave)
        report = r
        busy = false
        screen = Screen.Result
    }

    /**
     * V3: susmadan sonraki girişlerin zamanlaması (ön-kayıt docs/olcumler/v3-giris-onkayit.md). Öbür partiler ve eşlik
     * verilir: hedefe yakın perdede çalan öbür nota "erken giriş" sayılmaz. Hata olursa bilgi gösterilmez. Eşliksiz
     * söyleyişte hesaplanmaz: duyulan zaman referansı yok (Y-55'in yeniden deneme şartı dış zaman referansı).
     */
    private fun girisHesapla(score: Score, line: VoiceLine, kareler: List<PitchSample>, bas: Double, bit: Double, oktavAffet: Boolean): com.notauyumu.core.GirisZamanlamasi.Ozet? =
        runCatching {
            val obur = score.lines.filter { it.id != line.id }.flatMap { it.notes }
            com.notauyumu.core.GirisZamanlamasi.analiz(line.notes, kareler, bas, bit, oktavAffet, obur = obur)
        }.getOrNull()

    /** Görev 7 §6.1: puanlanan denemeyi geçmişe ekler (notasız sonuç eklenmez); güncel listeyi döner. */
    private fun gecmiseYaz(p: LoadedPiece?, lineId: String, r: PerformanceReport): List<com.notauyumu.core.Deneme> {
        if (p == null) return emptyList()
        if (r.notes.isEmpty()) return library.gecmis(p.entry.id, lineId)
        return runCatching { library.gecmiseEkle(p.entry.id, lineId, com.notauyumu.core.IlerlemeGecmisi.denemeOf(r, System.currentTimeMillis(), prefs.tempoPercent)) }
            .getOrElse { library.gecmis(p.entry.id, lineId) }
    }

    /** Ağır işe verilmiş canlı Söyle oturumu (sonuç gelince bellekteki oturumla puanlanır). */
    private var soyleOturumu: Pair<String, SessionView>? = null

    private fun soyleIsiBaslat(p: LoadedPiece, s: SessionView, ses: com.notauyumu.core.ZamanliSes, until: Double) {
        val ctx = getApplication<Application>()
        val o = com.notauyumu.studio.arkaplan.YarimOturum(p.entry.id, p.score.title, s.line.id, s.line.name, prefs.tempoPercent, range.first, range.last,
            s.from, until, prefs.toleranceCents, s.settings.forgiveOctave, s.esliksiz, System.currentTimeMillis())
        val raw = s.raw.toList()
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) {
                runCatching {
                    com.notauyumu.studio.arkaplan.SoyleTuru.hazirlaCanli(ctx, o, s.line.notes, com.notauyumu.core.AltParti.arkaPlanNotalari(s.score, s.line),
                        oburNotalar(s.score, s.line), raw, ses)
                }.getOrNull()
            }
            // İş kurulamadıysa (disk) önceki gibi burada
            if (id == null) { puanla(s, withContext(Dispatchers.Default) { oktavKarari(s, ses, raw) }, until); return@launch }
            soyleOturumu = id to s
            agirIsiIzle(id, ac = true)
        }
    }

    /** Söyle işi bitti: canlı oturumsa onunla, değilse (yarım kalan ya da süreç ölümü) diskteki oturumla puanlanır. */
    private suspend fun soyleSonucu(id: String, son: com.notauyumu.studio.arkaplan.AgirIsler.Son) {
        val ctx = getApplication<Application>()
        val canli = soyleOturumu?.takeIf { it.first == id }?.second
        if (canli != null) soyleOturumu = null
        val parcali = com.notauyumu.studio.arkaplan.AgirIsler.bilgi(ctx, id)?.optString("kaynak") == "parcali"
        val c = (son as? com.notauyumu.studio.arkaplan.AgirIsler.Son.Tamam)?.let { withContext(Dispatchers.IO) { com.notauyumu.studio.arkaplan.SoyleTuru.ciktilar(ctx, id) } }
        (son as? com.notauyumu.studio.arkaplan.AgirIsler.Son.Tamam)?.ek?.get("oktav")?.ifEmpty { null }?.let { sonOktavKarari = it }
        withContext(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id) }
        try {
            if (canli != null) {
                // İş olmadıysa ölçümler olduğu gibi (oktav kararı modeli yüklenemediğinde de böyleydi)
                puanla(canli, c?.second ?: canli.raw.toList(), c?.first?.until ?: minOf(canli.until, canli.now))
                return
            }
            val (o, kareler) = c ?: throw ScoreFormatException("")
            val entry = library.entries().firstOrNull { it.id == o.eserId } ?: throw ScoreFormatException("")
            val (score, yazili) = withContext(Dispatchers.IO) { library.calinacak(o.eserId) }
            val scaled = score.scaled(o.tempoYuzde / 100.0)
            val sLine = scaled.lines.first { it.id == o.lineId }
            val ayar = ScoringSettings.toleransla(o.toleransCent.toDouble()).copy(forgiveOctave = o.oktavAffi)
            val s = SessionView(scaled, sLine, o.from, o.until, 0.0, ayar, esliksiz = o.esliksiz)
            val until = if (parcali) minOf(o.until, kareler.lastOrNull()?.timeSec ?: o.from) else o.until
            val r = if (until - o.from < 1.5) null else withContext(Dispatchers.Default) { Scorer.evaluate(sLine, scaled.measures, kareler, ayar, o.from, until) }
            piece = LoadedPiece(entry, score, yazili)
            lineId = o.lineId
            range = o.ilkOlcu.coerceIn(1, score.measures.size)..o.sonOlcu.coerceIn(1, score.measures.size)
            if (r == null || !r.puanGosterilir) {
                screen = Screen.Piece
                // EK3 X2: kapı yüzünden puan yoksa nedeni söylenir; değilse eski metin
                message = if (r?.puanYokNedeni == PuanYokNedeni.KAPI) puanYokIletisi(r) else m(R.string.daha_uzun_soyle)
            }
            else {
                mode = Mode.SING; session = s; gecmis = gecmiseYaz(piece, o.lineId, r)
                girisOzeti = if (o.esliksiz) null else girisHesapla(scaled, sLine, kareler, o.from, until, o.oktavAffi)
                report = r; newRecord = false; screen = Screen.Result
            }
        } catch (e: Throwable) {
            message = m(R.string.yarim_kalan_acilamadi)
        } finally {
            busy = false
        }
    }

    // ---------------------------------------------------------------- düzeltme ve form (Görev 5 T13: ayrı durum sınıfları)

    private val baglam = object : VmBaglam {
        override val library get() = this@AppViewModel.library
        override val kapsam get() = viewModelScope
        override fun m(id: Int, vararg args: Any) = this@AppViewModel.m(id, *args)
        override var message: String?
            get() = this@AppViewModel.message
            set(v) { this@AppViewModel.message = v }
        override fun ekranAc(s: Screen) { screen = s }
        override fun mesgul(b: Boolean) { busy = b }
        override val piece get() = this@AppViewModel.piece
        override var prepareStep: Int?
            get() = this@AppViewModel.prepareStep
            set(v) { this@AppViewModel.prepareStep = v }
        override val entries get() = this@AppViewModel.entries
        override fun girisleriYenile() { this@AppViewModel.entries = this@AppViewModel.library.entries() }
        override fun openPiece(e: PieceEntry) = this@AppViewModel.openPiece(e)
        override fun partiKayitlariDegisti() { partiKayitSurumu++ }
    }
    private val duzeltme = DuzeltmeDurumu(baglam)
    private val formDurumu = FormDuzenDurumu(baglam)

    val editor: EditorState? get() = duzeltme.editor
    fun openEditor(entry: PieceEntry? = piece?.entry) = duzeltme.openEditor(entry)
    fun edit(op: (Score) -> Score) = duzeltme.edit(op)
    fun editInsert(op: (Score) -> Pair<Score, com.notauyumu.core.edit.ScoreEditor.Ref>) = duzeltme.editInsert(op)
    fun toggleAccompaniment() = duzeltme.toggleAccompaniment()
    fun undoEdit() = duzeltme.undoEdit()
    fun closeEditor(save: Boolean) = duzeltme.closeEditor(save)

    val formDuzen: FormDuzenState? get() = formDurumu.formDuzen
    fun formuAc() = formDurumu.formuAc()
    fun formDegistir(op: (com.notauyumu.core.Form) -> com.notauyumu.core.Form) = formDurumu.formDegistir(op)
    fun formGeriAl() = formDurumu.formGeriAl()
    fun formuKapat(kaydet: Boolean) = formDurumu.formuKapat(kaydet)

    // ---------------------------------------------------------------- paylaşım

    /** Seçilen eserleri Koro Paketi olarak paylaşır. */
    fun sharePackage(ids: List<String>, title: String, withAudio: Boolean) {
        if (importProgress != null || ids.isEmpty()) return
        importTitle = m(R.string.baslik_paket_hazirlaniyor)
        importProgress = 0f to m(R.string.asama_basliyor)
        // EK2 E4: paket hazırlama ağır iştir (eser başına kontrol noktası; ses sıkıştırma yeniden yapılmaz)
        agirIsBaslat(null, R.string.paket_hazirlanamadi) { c -> com.notauyumu.studio.arkaplan.PaketTuru.hazirla(c, ids, title, withAudio) }
    }

    /** Paket işi bitti: dosya paylaşım klasörüne kopyalanır ve paylaşım açılır. */
    private suspend fun paketSonucu(id: String, son: com.notauyumu.studio.arkaplan.AgirIsler.Son.Tamam) {
        val ctx = getApplication<Application>()
        try {
            val f = withContext(Dispatchers.IO) {
                val kaynak = com.notauyumu.studio.arkaplan.PaketTuru.dosya(ctx, id, son) ?: throw ScoreFormatException("")
                val outDir = java.io.File(ctx.cacheDir, "paylas").apply { deleteRecursively(); mkdirs() }
                kaynak.copyTo(java.io.File(outDir, kaynak.name), overwrite = true)
            }
            share = ShareRequest(f, "application/octet-stream", paylasimMetni(f.nameWithoutExtension))
            if (prepareStep == 4) prepareStep = null
        } catch (e: Throwable) {
            message = com.notauyumu.studio.data.Depolama.ileti(ctx, e) ?: m(R.string.paket_hazirlanamadi, e.message ?: e.javaClass.simpleName)
        } finally {
            com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id)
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
            appendLine("sira,olcu,nota,degerlendirildi,puan,ortalama_cent,merkez_cent,neden,kontur")
            r.notes.forEachIndexed { i, n ->
                // Görev 7 Ek 1 §1.4: neden kodu ve kısa birimler "kontur" etiketiyle
                appendLine("${i + 1},${n.note.measureIndex},${com.notauyumu.core.Pitch.name(n.note.midi)},${if (n.evaluated) 1 else 0},${"%.2f".format(java.util.Locale.ROOT, n.accuracy)},${n.meanCents?.let { "%.0f".format(java.util.Locale.ROOT, it) } ?: ""},${n.medyanSapma?.let { "%.0f".format(java.util.Locale.ROOT, it) } ?: ""},${n.neden?.name ?: ""},${if (n.kisaBirim) "kontur" else ""}")
            }
            appendLine("# genel=${"%.3f".format(java.util.Locale.ROOT, r.overall)} degerlendirilen=${"%.3f".format(java.util.Locale.ROOT, r.evaluatedRatio)} kalibrasyon=${sonKalibrasyon ?: "-"} ${sonOktavKarari ?: ""}")
        }
        val f = java.io.File(java.io.File(getApplication<Application>().cacheDir, "paylas").apply { mkdirs() }, "sonuc-ayrinti.csv").apply { writeText(csv) }
        share = ShareRequest(f, "text/csv", m(R.string.csv_paylasim_metni, p.score.title))
    }
    private var sonKalibrasyon: String? = null

    // ---------------------------------------------------------------- EK3 X0: "Bu sonuç yanlış" hata paketi

    /** Son puanlanan oturum, puanlamaya giren kareler ve (hedefli söylemede) mikrofon sesi; yalnız bellekte. */
    private var hataOturumu: SessionView? = null
    private var hataBitis = 0.0
    private var hataKareleri: List<PitchSample> = emptyList()
    @androidx.annotation.VisibleForTesting
    internal var hataSesi: com.notauyumu.core.ZamanliSes? = null

    /** V10: sonuç ekranında koristin kendi söyleyişi çalıyor mu. */
    var kendiniDinliyor by mutableStateOf(false)
        private set
    private var kendiniDinleIsi: kotlinx.coroutines.Job? = null

    /** V10: bu oturumun sesi var mı (Söyle'de mikrofon sesi bellekte tutulduysa). */
    fun kendiSesiVar(): Boolean = (hataSesi?.uzunluk ?: 0) > 0

    /** V10: söyleyişi çalar; çalarken basılırsa durdurur. Ses bellekte, dosyaya yazılmaz, gönderilmez. */
    fun kendiniDinle() {
        if (kendiniDinleIsi != null) { kendiniDinlemeyiDurdur(); return }
        val s = hataSesi ?: return
        val ses = com.notauyumu.core.KendiSesi.hazirla(s.tumu(), s.sr) ?: run { message = getApplication<Application>().getString(R.string.kendini_dinle_ses_yok); return }
        kendiniDinliyor = true
        kendiniDinleIsi = viewModelScope.launch {
            try { com.notauyumu.studio.audio.KendiniDinleSesi.cal(ses, s.sr) } finally { kendiniDinliyor = false; kendiniDinleIsi = null }
        }
    }

    fun kendiniDinlemeyiDurdur() { kendiniDinleIsi?.cancel(); kendiniDinleIsi = null; kendiniDinliyor = false }

    /** V11: "Akorda notanı duy" çalıyor mu. */
    var akorCaliyor by mutableStateOf(false)
        private set
    private var akorIsi: kotlinx.coroutines.Job? = null

    /** V11: [olcu] ölçüsünde koristin notasını akorun içinde çalar (akor, öne çıkmış nota, tek nota); çalarken basılırsa durur. */
    fun akordaNotaDinle(score: com.notauyumu.core.Score, lineId: String, olcu: Int) {
        if (akorIsi != null) { akorDurdur(); return }
        val a = com.notauyumu.core.AkordaNota.bul(score, lineId, olcu) ?: return
        val hiz = 44100
        val ses = com.notauyumu.core.AkordaNota.ses(a, hiz)
        akorCaliyor = true
        akorIsi = viewModelScope.launch {
            try { com.notauyumu.studio.audio.KendiniDinleSesi.cal(ses, hiz) } finally { akorCaliyor = false; akorIsi = null }
        }
    }

    fun akorDurdur() { akorIsi?.cancel(); akorIsi = null; akorCaliyor = false }

    /** V12: partinin zor aralıkları, koristin geçmişine göre (zorlanılan önce). */
    fun zorAraliklar(line: com.notauyumu.core.VoiceLine): List<com.notauyumu.core.ZorAraliklar.Aralik> {
        val araliklar = com.notauyumu.core.ZorAraliklar.bul(line)
        val p = piece ?: return araliklar
        return library.aralikGecmisi(p.entry.id, line.id).sirala(araliklar)
    }

    /** V12: bir aralık denemesinin sonucu ("Buldun" ya da süre doldu) geçmişe yazılır. */
    fun aralikSonucu(line: com.notauyumu.core.VoiceLine, a: com.notauyumu.core.ZorAraliklar.Aralik, buldun: Boolean) {
        val p = piece ?: return
        val h = library.aralikGecmisi(p.entry.id, line.id)
        h.ekle(a.ilk.midi, a.ikinci.midi, buldun)
        library.aralikGecmisiYaz(p.entry.id, line.id, h)
    }

    private fun hataIcinSakla(s: SessionView, ses: com.notauyumu.core.ZamanliSes?, bitis: Double) {
        kendiniDinlemeyiDurdur()
        // Ses yalnız düğme görünürken tutulur (bellekte; sonraki oturumda atılır)
        hataOturumu = s; hataSesi = ses?.takeIf { korist.hataDugmesiGorunur }; hataBitis = bitis; hataKareleri = s.raw.toList()
    }

    /** Hata paketini kurar ve dosyaya yazar (cacheDir/paylas). Ağ çağrısı yok (R-1). Rapor yoksa null. */
    @androidx.annotation.VisibleForTesting
    internal fun hataPaketiKur(not: String, kayitEkle: Boolean, simdi: java.util.Date = java.util.Date(), sorun: String? = null): java.io.File? {
        val r = report ?: return null
        val p = piece ?: return null
        val s = hataOturumu ?: return null
        val ctx = getApplication<Application>()
        val (surumAdi, surumKodu) = com.notauyumu.studio.data.SorunRaporu.surum(ctx)
        val tarih = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.ROOT).format(simdi)
        val olculer = p.score.measures
        val yol = when { s.esliksiz -> "esliksiz"; s.speakerMode -> "hoparlor"; else -> "kulaklik" }
        val bilgi = com.notauyumu.core.hata.HataBilgisi(
            uygulamaSurumu = surumAdi, uygulamaKodu = surumKodu, platform = "android",
            cihaz = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
            tarih = tarih, eserBaslik = p.score.title, eserId = p.entry.id, lineId = s.line.id, partiAdi = s.line.name,
            ilkOlcu = range.first, sonOlcu = range.last,
            ilkOlcuEtiketi = olculer.getOrNull(range.first - 1)?.label, sonOlcuEtiketi = olculer.getOrNull(range.last - 1)?.label,
            ayarlar = linkedMapOf(
                "yol" to yol, "tempoYuzde" to prefs.tempoPercent, "gecikmeMs" to prefs.latencyMs, "toleransCent" to prefs.toleranceCents,
                "oktavAffet" to prefs.forgiveOctave, "kendiDuzey" to prefs.ownGain.toDouble(), "digerDuzey" to prefs.othersGain.toDouble(),
                "metronom" to prefs.metronome, "kayitDuzey" to prefs.backingGain.toDouble(), "piyanoDuzey" to prefs.accompanimentGain.toDouble(),
                "esliksizAkor" to esliksizAkor, "hazirlayan" to korist.hazirlayan, "gelistiriciYardimi" to korist.gelistiriciYardimi,
                "hoparlorDeneysel" to com.notauyumu.studio.audio.HoparlorDeneysel.acik,
            ),
            not = not.takeIf { it.isNotBlank() }, onay = kayitEkle, sorun = sorun,
        )
        val ek = linkedMapOf<String, Any?>(
            "kalibrasyon" to sonKalibrasyon, "oktavKarari" to sonOktavKarari, "baslangicSn" to s.from, "bitisSn" to hataBitis,
            "toleransCent" to s.settings.toleranceCents, "hataCent" to s.settings.hataCent, "sertSinir" to s.settings.sertSinir,
            "hamKareSayisi" to s.raw.size,
        )
        val ses = hataSesi?.takeIf { kayitEkle && it.uzunluk > 0 }?.let { com.notauyumu.core.hata.KayitSesi(it.tumu(), it.sr, it.baslangicSn) }
        val zip = com.notauyumu.core.hata.HataPaketi.paketle(bilgi, com.notauyumu.core.hata.HataAnalizi.kur(hataKareleri, r, ek), ses)
        val klasor = java.io.File(ctx.cacheDir, "paylas").apply { mkdirs() }
        // Eski hata paketleri birikmesin (ses içerebilir)
        klasor.listFiles { f -> f.name.startsWith("nota-uyumu-hata-") }?.forEach { it.delete() }
        return java.io.File(klasor, com.notauyumu.core.hata.HataPaketi.dosyaAdi(tarih)).apply { writeBytes(zip) }
    }

    /** "Bu sonuç yanlış" → "Dosyayı hazırla": paket kurulur, sistem paylaşım sayfası açılır. */
    fun hataPaketiPaylas(not: String, kayitEkle: Boolean, sorun: String?) {
        val baslik = piece?.score?.title ?: return
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.Default) { hataPaketiKur(not, kayitEkle, sorun = sorun) } ?: return@launch
                share = ShareRequest(f, "application/zip", m(R.string.hata_paylasim_metni, baslik))
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                message = m(R.string.hata_hazirlanamadi)
            }
        }
    }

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

    /**
     * V4: sonuç ekranından şef için küçük sonuç dosyası (eser, parti, tarih, tempo, ölçü ölçü yüzde; ses ve isim yok).
     * Paylaşım sayfası açılır; uygulama dosyayı kendisi göndermez.
     */
    fun sonucDosyasiPaylas() {
        val r = report ?: return
        val p = piece ?: return
        val lid = lineId ?: return
        val uyari = girisOzeti?.uyarilar?.size ?: 0
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.IO) {
                    val tarih = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date())
                    val k = com.notauyumu.core.KoroSonucu.rapordan(r, p.entry.id, p.score.title, lid, tarih, prefs.tempoPercent, uyari)
                    val klasor = java.io.File(getApplication<Application>().cacheDir, "paylas").apply { mkdirs() }
                    klasor.listFiles { x -> x.name.startsWith("nota-uyumu-sonuc-") }?.forEach { it.delete() }
                    java.io.File(klasor, "nota-uyumu-sonuc-" + tarih.filter { it.isDigit() } + "." + com.notauyumu.core.KoroSonucu.UZANTI).apply { writeText(k.json()) }
                }
                share = ShareRequest(f, "application/octet-stream", m(R.string.sonuc_dosyasi_paylasim, p.score.title, r.lineName))
            } catch (e: Exception) { message = m(R.string.paylasma_acilamadi) }
        }
    }

    /** V4: şef özetindeki dosyaları yeniden okur (kitaplık açılınca). */
    fun sefSonuclariniYukle() {
        viewModelScope.launch { sefSonuclari = withContext(Dispatchers.IO) { runCatching { sefDeposu.hepsi() }.getOrDefault(emptyList()) } }
    }

    /** V4: şef özetinin düz metni (bütün eserler) paylaşılır. */
    fun sefOzetiPaylas(metin: String) {
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.IO) {
                    val klasor = java.io.File(getApplication<Application>().cacheDir, "paylas").apply { mkdirs() }
                    java.io.File(klasor, "koro-sonuclari.txt").apply { writeText(metin) }
                }
                share = ShareRequest(f, "text/plain", metin)
            } catch (e: Exception) { message = m(R.string.paylasma_acilamadi) }
        }
    }

    /** V4: şef özetindeki bütün sonuç dosyaları silinir. */
    fun sefSonuclariniSil() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runCatching { sefDeposu.temizle() } }
            sefSonuclari = emptyList(); sefOzetiAcik = false
        }
    }

    fun hasBacking(id: String) = library.hasBacking(id)

    // ---------------------------------------------------------------- ekran görüntüsü ve davranış testleri

    /**
     * Yalnız testler için (G7 §4.1): ses motoru olmadan, verilen perde ölçümleriyle çalışma oturumu açar. Ölçümleri test
     * üretir (gerçek zincir: OrnekSoyleyis → HedefliOlcer); uygulamada uydurma veri yoktur. [simdi] eser saniyesi:
     * o ana kadarki ölçümler oturuma girer. Sonuç ekranı için ardından [stopSession] (abandon = false) çağrılır; puan,
     * söyleme sonundakiyle aynı yoldan ([Scorer.evaluate]) hesaplanır.
     */
    @androidx.annotation.VisibleForTesting
    internal fun olcumlerleOturumAc(m: Mode, olcumler: List<PitchSample>, simdi: Double) {
        val p = piece ?: return
        val line = p.score.voices.firstOrNull { it.id == lineId } ?: return
        stopEngine()
        val s = SessionView(p.score, line, 0.0, p.score.measures.last().endSec, 2.0, ScoringSettings.toleransla(prefs.toleranceCents.toDouble()).copy(forgiveOctave = prefs.forgiveOctave))
        olcumler.filter { it.timeSec <= simdi }.forEach { s.add(it) }
        s.now = simdi
        mode = m; report = null; girisOzeti = null; newRecord = false; session = s; screen = Screen.Practice
    }

    /** EK2 E4: arka plan servisi kurulduysa Dinle ve Söyle uygulama gizlenince sürer; kurulamadıysa eskisi gibi durur. */
    fun onAppHidden() { if (screen == Screen.Practice && !arkaPlandaSurer) stopSession(abandon = true) }

    fun practiceMeasures(r: IntRange) { selectRange(r); screen = Screen.Piece }

    /** K-091 (v7): çalışma planının döngüsünü önerilen tempoyla aç (tempo null ise şimdiki tempo kalır). */
    fun calismaPlaniniUygula(r: IntRange, tempoYuzde: Int?) {
        if (tempoYuzde != null && tempoYuzde != prefs.tempoPercent) updatePrefs(prefs.copy(tempoPercent = tempoYuzde))
        practiceMeasures(r)
    }

    /** K-105 (v7): çalışma planının döngüsünü önerilen tempoyla aç ve partiyi o ölçülerde dinlet. */
    fun calismaPlaniniDinle(r: IntRange, tempoYuzde: Int?) {
        calismaPlaniniUygula(r, tempoYuzde)
        startSession(Mode.LISTEN)
    }

    /** K-106 (v7 P6): kitaplığın "Bugünün çalışması" önerisi (karar çekirdekte; geçmiş okunamazsa öneri yok). */
    fun gunlukOneri(): com.notauyumu.core.GunlukOneri? = runCatching {
        com.notauyumu.core.GunlukCalisma.sec(library.tumGecmis(), entries.map { it.id }.toSet(), System.currentTimeMillis())
    }.getOrNull()

    /** K-106: öneriyi aç: eser, o parti, o ölçüler ve önerilen tempo (eser açılışı tempoyu sıfırlasa da öneri uygulanır). */
    fun gunlukOneriyiAc(o: com.notauyumu.core.GunlukOneri) {
        val e = entries.firstOrNull { it.id == o.eserId } ?: return
        viewModelScope.launch {
            eseriAc(e)
            val p = piece?.takeIf { it.entry.id == o.eserId } ?: return@launch
            if (p.score.lines.any { it.id == o.parti } && lineId != o.parti) selectLine(o.parti)
            if (o.yer.son <= p.score.measures.size) calismaPlaniniUygula(o.yer.ilk..o.yer.son, o.tempoYuzde)
        }
    }

    /** Android'in ham mikrofon kaynağı (AudioSource.UNPROCESSED) bu cihazda destekleniyor mu (2.3). */
    private fun hamMikrofon(): Boolean = runCatching {
        val am = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        am.getProperty(android.media.AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
    }.getOrDefault(false)

    private fun mikrofonIzniVar(): Boolean = androidx.core.content.ContextCompat.checkSelfPermission(getApplication(), android.Manifest.permission.RECORD_AUDIO) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

    /** K-131: kulaklıklı söylemede mikrofon seçimi (cihaz testinde mikrofon yerine test kaynağı dinlenir). */
    private fun mikrofonYolu(): com.notauyumu.studio.audio.MikrofonYolu? =
        if (testMikrofonu != null) null else com.notauyumu.studio.audio.MikrofonYolu(sesYoneticisi(), prefs.kulaklikMikrofonu)

    /** K-131: söylerken gerçekte dinlenen mikrofon (ekranda gösterilir; bilinmiyorsa null). */
    val mikrofonTuru: com.notauyumu.studio.audio.MikrofonYolu.Tur? get() = engine?.mikrofonTuru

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

    /** K-082 D: deneysel canlı gösterge ayarı (ön-kayıt EK 3 ürün adayı); kapalıyken ayar aynen. */
    private fun ScoringSettings.canliyla(acik: Boolean): ScoringSettings =
        if (acik) copy(canliAlgisal = com.notauyumu.core.CanliAlgisalAyar.URUN_ADAYI) else this

    /** K-082 D: son Söyle oturumunda deneysel canlı zincirin ölçümü (gecikme, işlem yükü); Gelişmiş bölümünde gösterilir. */
    var canliOlcumMetni by mutableStateOf<String?>(null)
        private set

    private fun stopEngine() {
        engine?.let { e ->
            if (e.canliSesSn > 5) canliOlcumMetni = getApplication<Application>().getString(R.string.yeni_canli_olcum,
                Math.round(e.canliSabitGecikmeSn * 1000).toInt(), Math.round(e.canliEnBuyukGecikmeSn * 1000).toInt(),
                Math.round(100 * e.canliIslemSn / e.canliSesSn).toInt())
        }
        yolIzci?.let { izci ->
            val am = getApplication<Application>().getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
            runCatching { am.unregisterAudioDeviceCallback(izci) }
        }
        yolIzci = null
        kesinti?.bitir(); kesinti = null
        engine?.stop(); engine = null
        parcali?.kapat()
    }

    private var kesinti: com.notauyumu.studio.audio.SesKesintisi? = null
    /** Yalnız cihaz testleri (GOREV-6 D6): çalan motor; ses başlama gecikmesi ölçülür. */
    internal val motor: PracticeEngine? get() = engine

    /** GOREV-6 D5: dışarıdan kesinti geldi; oturum puansız biter, ne olduğu ve ne yapılacağı söylenir. */
    internal fun sesKesildi(n: com.notauyumu.studio.audio.SesKesintisi.Neden) {
        if (screen != Screen.Practice || session == null) return
        // EK2 E4: Dinle duraklar (bildirimden ya da kilit ekranından sürdürülebilir); Söyle eskisi gibi puansız biter
        if (mode == Mode.LISTEN && engine?.let { it.duraklat(); it.duraklatildi } == true) { calmaYayinla(); return }
        stopSession(abandon = true)
        message = m(when (n) {
            com.notauyumu.studio.audio.SesKesintisi.Neden.KULAKLIK_CIKTI -> R.string.kesinti_kulaklik
            com.notauyumu.studio.audio.SesKesintisi.Neden.ARAMA -> R.string.kesinti_arama
            com.notauyumu.studio.audio.SesKesintisi.Neden.BASKA_UYGULAMA -> R.string.kesinti_baska
        })
    }

    override fun onCleared() { arkaPlanKapat(); soyleSorusunuKapat(); stopEngine(); silmeyiKesinlestir(); porte.birak() }

    // ---------------------------------------------------------------- EK2 E4: arka planda ve kapalıyken çalışma

    /** Dinle ya da Söyle'nin arka plan servisi kuruldu: uygulama gizlenince oturum sürer. */
    private var arkaPlandaSurer = false
    /** Bu oturumun parça parça diske yazılan Söyle kaydı (süreç ölürse "yarım kalan çalışma"). */
    private var parcali: com.notauyumu.studio.arkaplan.ParcaliKayit? = null
    /** Görünüm modelinin izlediği ağır iş (nota okuma). */
    @Volatile private var izlenenIs: String? = null
    /** Sonucu işlenmiş ağır işler (iki kez işlenmez) ve açtıkları eser (bildirimden sonuca gitmek için). */
    private val islenenIsler = HashMap<String, String?>()
    /** Bildirimden açılmak istenen, henüz süren işler: bitince sonuç açılır. */
    private val acilacakIsler = HashSet<String>()

    /**
     * v5 K10 hikâye 8: sonucu işlenmekte olan Kontrol işleri. Uygulama "Kontrol bitti" bildirimiyle açılınca iş önce açılış
     * denetiminde ([agirIsleriDenetle], "açma") işlenmeye başlar; hemen ardından gelen bildirim isteği ([agirIsSonucunaGit])
     * eskiden yok sayılıyordu (sonuç ekranı açılmıyordu). Şimdi istek bırakılır, sonuç işlenince açılır.
     */
    private val kontrolIslenen = HashSet<String>()
    private val kontrolAcilacak = HashSet<String>()

    private fun kontrolIsSonucu(id: String, ac: Boolean) {
        if (!kontrolIslenen.add(id)) { if (ac) kontrolAcilacak += id; return }
        val onceki = kontrol.gecmis.firstOrNull()?.id
        viewModelScope.launch {
            try { kontrol.isSonucu(id, ac) } finally { kontrolIslenen -= id }
            if (kontrolAcilacak.remove(id) && !ac) {
                // yer bulunamadıysa soru zaten Kontrol ekranında açıktır; bulunduysa yeni kayıt geçmişin başındadır
                if (kontrol.soru == null) kontrol.gecmis.firstOrNull()?.takeIf { it.id != onceki }?.let(kontrol::ac)
            }
        }
    }
    private val arkaPlanAyar get() = getApplication<Application>().getSharedPreferences("arka_plan", android.content.Context.MODE_PRIVATE)

    /** Süreç ölümünden ya da uygulama kapatılmasından kalan Söyle kaydı (açılışta sorulur). */
    class YarimKalan(val klasor: java.io.File, val eserAdi: String, val partiAdi: String, val sureSn: Int)
    var yarimKalan by mutableStateOf<YarimKalan?>(null); private set

    init {
        yarimKalaniBul()
        agirIsleriDenetle()
    }

    private fun parcaliKayitAc(p: LoadedPiece, sLine: VoiceLine, from: Double, until: Double, esliksiz: Boolean): com.notauyumu.studio.arkaplan.ParcaliKayit? {
        parcali?.let { it.kapat(); com.notauyumu.studio.arkaplan.ParcaliKayit.sil(it.klasor) }
        parcali = null
        return runCatching {
            val o = com.notauyumu.studio.arkaplan.YarimOturum(p.entry.id, p.score.title, sLine.id, sLine.name, prefs.tempoPercent, range.first, range.last,
                from, until, prefs.toleranceCents, prefs.forgiveOctave, esliksiz, System.currentTimeMillis())
            val kok = com.notauyumu.studio.arkaplan.ParcaliKayit.kok(getApplication<Application>().filesDir)
            com.notauyumu.studio.arkaplan.ParcaliKayit(java.io.File(kok, "k-${System.currentTimeMillis()}"), o, PracticeEngine.ANALYSIS_RATE, PracticeEngine.HOP)
        }.getOrNull().also { parcali = it }
    }

    /** Oturum başladı: Dinle için Media3 servisi, Söyle için mikrofon ön plan servisi (kullanıcı Söyle'ye bastı, uygulama önde). */
    private fun arkaPlanBasla(eng: PracticeEngine, m: Mode) {
        val ctx = getApplication<Application>()
        arkaPlandaSurer = if (m == Mode.LISTEN) {
            com.notauyumu.studio.arkaplan.CalmaKoprusu.denetim = dinleDenetimi
            calmaYayinla()
            // Bildirimden ölçü atlarken (uygulama gizli) servis zaten çalışıyordur
            com.notauyumu.studio.arkaplan.DinleServisi.baslat(ctx) || !com.notauyumu.studio.arkaplan.OnPlan.onde
        } else {
            com.notauyumu.studio.arkaplan.KayitServisi.durdurIstegi = {
                viewModelScope.launch(Dispatchers.Main) { if (screen == Screen.Practice && mode == Mode.SING) stopSession(abandon = false) }
            }
            com.notauyumu.studio.arkaplan.KayitServisi.gorevKaldirildi = { viewModelScope.launch(Dispatchers.Main.immediate) { arkaPlanKapat() } }
            val p = piece; val s = session
            com.notauyumu.studio.arkaplan.KayitServisi.baslat(ctx, listOfNotNull(p?.score?.title, s?.line?.name).joinToString(" · "))
        }
        // Ekran kapalıyken kare çizilmez; oturumun bitişi ve ölçümler bu nabızla toplanır
        viewModelScope.launch {
            while (engine === eng) {
                kotlinx.coroutines.delay(250)
                if (engine === eng && !com.notauyumu.studio.arkaplan.OnPlan.onde) tick()
            }
        }
    }

    /** Oturum olağan biçimde bitti (sonuç, vazgeçme): bildirimler kalkar, diskteki parçalar silinir. */
    private fun arkaPlanBitir() {
        arkaPlandaSurer = false
        com.notauyumu.studio.arkaplan.CalmaKoprusu.durum.value = null
        com.notauyumu.studio.arkaplan.CalmaKoprusu.denetim = null
        com.notauyumu.studio.arkaplan.KayitServisi.bitir(getApplication())
        com.notauyumu.studio.arkaplan.KayitServisi.durdurIstegi = null
        com.notauyumu.studio.arkaplan.KayitServisi.gorevKaldirildi = null
        parcali?.let { com.notauyumu.studio.arkaplan.ParcaliKayit.sil(it.klasor) }
        parcali = null
    }

    /**
     * Uygulama kapatıldı (son uygulamalardan kaydırma) ya da görünüm modeli kapanıyor: Dinle durur ve kalınan yer
     * saklanır; Söyle kaydı kapatılır, yazılan parçalar "yarım kalan çalışma" olarak diskte kalır.
     */
    internal fun arkaPlanKapat() {
        if (session != null && screen == Screen.Practice) {
            if (mode == Mode.LISTEN) kalinanYeriSakla()
            stopEngine()
            parcali = null
            session = null
            screen = Screen.Piece
        }
        arkaPlandaSurer = false
        com.notauyumu.studio.arkaplan.CalmaKoprusu.durum.value = null
        com.notauyumu.studio.arkaplan.CalmaKoprusu.denetim = null
        com.notauyumu.studio.arkaplan.KayitServisi.bitir(getApplication())
        com.notauyumu.studio.arkaplan.KayitServisi.durdurIstegi = null
        com.notauyumu.studio.arkaplan.KayitServisi.gorevKaldirildi = null
    }

    private fun olcuNo(score: Score, t: Double): Int = (score.measures.indexOfLast { it.startSec <= t + 1e-6 } + 1).coerceIn(1, maxOf(1, score.measures.size))

    private fun simdikiOlcu(): Int {
        val s = session ?: return range.first
        return olcuNo(s.score, maxOf(engine?.scoreTimeSec() ?: s.now, s.from))
    }

    /** Bildirim ve kilit ekranı için Dinle durumu. */
    private fun calmaYayinla() {
        val p = piece ?: return
        val s = session ?: return
        if (mode != Mode.LISTEN) return
        val e = engine
        com.notauyumu.studio.arkaplan.CalmaKoprusu.durum.value = com.notauyumu.studio.arkaplan.CalmaDurumu(
            baslik = p.score.title, altBaslik = s.line.name, caliyor = e != null && !e.duraklatildi && !e.finished, bitti = e?.finished == true,
            sureMs = ((s.score.measures.lastOrNull()?.endSec ?: s.until) * 1000).toLong(), olcu = simdikiOlcu(), tempoYuzde = prefs.tempoPercent)
    }

    /** Dinle'yi verilen ölçüden (aralığın sonu korunarak) yeniden başlatır. */
    private fun dinleOlcudenBaslat(olcu: Int) {
        val p = piece ?: return
        val n = p.score.measures.size
        val a = olcu.coerceIn(1, n)
        range = a..maxOf(a, range.last)
        startSession(Mode.LISTEN)
    }

    private val dinleDenetimi = object : com.notauyumu.studio.arkaplan.CalmaDenetimi {
        private fun dinleniyor() = screen == Screen.Practice && mode == Mode.LISTEN && session != null
        override fun oynat() {
            val e = engine
            if (dinleniyor() && e != null && !e.finished) {
                kesinti?.let { it.bitir(); it.baslat() } // ses odağı yeniden istenir
                e.devam(); calmaYayinla()
            } else if (piece != null) dinleOlcudenBaslat(if (e?.finished == true) range.first else simdikiOlcu())
        }
        override fun duraklat() { if (dinleniyor()) { engine?.duraklat(); calmaYayinla() } }
        override fun olcuAtla(fark: Int) { if (dinleniyor()) dinleOlcudenBaslat(simdikiOlcu() + fark) }
        override fun konumaGit(ms: Long) { val s = session ?: return; if (dinleniyor()) dinleOlcudenBaslat(olcuNo(s.score, ms / 1000.0)) }
        override fun hizAyarla(yuzde: Int) {
            if (!dinleniyor() || yuzde == prefs.tempoPercent) return
            val o = simdikiOlcu()
            updatePrefs(prefs.copy(tempoPercent = yuzde))
            dinleOlcudenBaslat(o)
        }
        override fun konumMs(): Long = ((engine?.scoreTimeSec() ?: session?.now ?: 0.0) * 1000).toLong().coerceAtLeast(0)
        override fun kapat() { arkaPlanKapat() }
    }

    /** Yalnız testler: bildirim ve kilit ekranı denetimlerinin görünüm modeli tarafı. */
    @androidx.annotation.VisibleForTesting
    internal val calmaDenetimi: com.notauyumu.studio.arkaplan.CalmaDenetimi get() = dinleDenetimi

    private fun kalinanYeriSakla() {
        val p = piece ?: return
        arkaPlanAyar.edit().putString("dinle_eser", p.entry.id).putInt("dinle_olcu", simdikiOlcu()).apply()
    }

    /** Uygulama Dinle sırasında kapatıldıysa eser, kalınan ölçüden açılır (bir kez). */
    private fun kalinanYeriUygula(eserId: String, olcuSayisi: Int) {
        val sp = arkaPlanAyar
        if (sp.getString("dinle_eser", null) != eserId) return
        val o = sp.getInt("dinle_olcu", 1)
        sp.edit().remove("dinle_eser").remove("dinle_olcu").apply()
        if (o in 2..olcuSayisi) { range = o..olcuSayisi; message = m(R.string.kalinan_yerden, o) }
    }

    private fun yarimKalaniBul() {
        val dosyalar = getApplication<Application>().filesDir
        yarimKalan = runCatching {
            com.notauyumu.studio.arkaplan.ParcaliKayit.yarimKalanlar(dosyalar).firstNotNullOfOrNull { k ->
                val o = com.notauyumu.studio.arkaplan.ParcaliKayit.oku(k)
                if (o == null || o.sureSn < 1.5) { com.notauyumu.studio.arkaplan.ParcaliKayit.sil(k); null }
                else YarimKalan(k, o.oturum.eserAdi, o.oturum.partiAdi, o.sureSn.roundToInt())
            }
        }.getOrNull()
    }

    fun yarimKalaniSil() {
        yarimKalan?.let { com.notauyumu.studio.arkaplan.ParcaliKayit.sil(it.klasor) }
        yarimKalaniBul()
    }

    /**
     * "Yarım kalan çalışmanı gör": diskteki parçalar canlıdaki zincirle ölçülür ve sonuç ekranı açılır. EK2 E4: ölçüm ve
     * oktav kararı ağır iştir (kayıt klasörü işe taşınır); uygulama kapatılsa da biter.
     */
    fun yarimKalaniGor() {
        val y = yarimKalan ?: return
        yarimKalan = null
        busy = true
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val id = try {
                withContext(Dispatchers.IO) {
                    val o = java.io.File(y.klasor, com.notauyumu.studio.arkaplan.ParcaliKayit.OTURUM).takeIf { it.isFile }
                        ?.let { com.notauyumu.studio.arkaplan.YarimOturum.coz(it.readText()) } ?: throw ScoreFormatException("")
                    if (library.entries().none { it.id == o.eserId }) throw ScoreFormatException("")
                    val scaled = library.calinacak(o.eserId).first.scaled(o.tempoYuzde / 100.0)
                    val sLine = scaled.lines.first { it.id == o.lineId }
                    com.notauyumu.studio.arkaplan.SoyleTuru.hazirlaParcali(ctx, y.klasor, o, sLine.notes,
                        com.notauyumu.core.AltParti.arkaPlanNotalari(scaled, sLine), oburNotalar(scaled, sLine))
                }
            } catch (e: Throwable) {
                com.notauyumu.studio.arkaplan.ParcaliKayit.sil(y.klasor)
                message = m(R.string.yarim_kalan_acilamadi)
                busy = false
                null
            }
            yarimKalaniBul()
            if (id != null) agirIsiIzle(id, ac = true)
        }
    }

    /** Açılışta: kapalıyken biten ağır işlerin sonucu söylenir; süren işler izlenir (WorkManager kaldığı yerden sürdürür). */
    private fun agirIsleriDenetle() {
        val ctx = getApplication<Application>()
        val isler = runCatching { com.notauyumu.studio.arkaplan.AgirIsler.isler(ctx) }.getOrDefault(emptyList())
        isler.forEach { (id, son) -> if (son != null) agirIsSonucu(id, son, ac = false) }
        isler.filter { it.second == null }.forEach { (id, _) -> agirIsiIzle(id, ac = false, yenidenKuyruk = true) }
    }

    /** İşin ilerleme penceresi başlığı. */
    private fun isBasligi(tur: String): Int = when (tur) {
        com.notauyumu.studio.arkaplan.KayitTuru.ad -> R.string.baslik_kayit_cozumleniyor
        com.notauyumu.studio.arkaplan.EsleTuru.ad -> R.string.baslik_kayit_eslestiriliyor
        com.notauyumu.studio.arkaplan.PartiTuru.ad -> R.string.baslik_parti_kaydi_ekleniyor
        com.notauyumu.studio.arkaplan.AltKayitTuru.ad -> R.string.baslik_alt_kayit
        com.notauyumu.studio.arkaplan.PaketTuru.ad -> R.string.baslik_paket_hazirlaniyor
        com.notauyumu.studio.arkaplan.KontrolTuru.ad -> R.string.baslik_kontrol_suruyor
        else -> R.string.baslik_nota_okunuyor
    }

    /**
     * EK2 E4: "iş bitti" bildirimine dokunuldu ([com.notauyumu.studio.arkaplan.Bildirimler.EK_AGIR_IS]): işin sonucuna
     * gidilir (eser açılır, sonuç ekranı, kayıt özeti ya da paylaşım). İş sürüyorsa bitince açılır.
     */
    fun agirIsSonucunaGit(id: String) {
        val ctx = getApplication<Application>()
        if (islenenIsler.containsKey(id)) {
            // v5 hikâye 8: sonucu açılışta işlenmeye başlamış Kontrol işi, işlenince açılır
            if (id in kontrolIslenen) kontrolAcilacak += id
            islenenIsler[id]?.let { e -> entries.firstOrNull { it.id == e }?.let(::openPiece) }; return
        }
        val son = com.notauyumu.studio.arkaplan.AgirIsler.sonuc(ctx, id)
        if (son != null) agirIsSonucu(id, son, ac = true)
        else if (com.notauyumu.studio.arkaplan.AgirIsler.klasor(ctx, id).isDirectory) acilacakIsler += id
    }

    /** Ağır işi kuyruğa koyar (gerekirse) ve bitene kadar ilerlemeyi gösterir. WorkManager yoksa (birim testleri) iş burada koşar. */
    private fun agirIsiIzle(id: String, ac: Boolean, yenidenKuyruk: Boolean = false) {
        val ctx = getApplication<Application>()
        val tur = com.notauyumu.studio.arkaplan.AgirIsler.bilgi(ctx, id)?.optString("tur") ?: com.notauyumu.studio.arkaplan.AgirIsler.turAdi(id)
        // Söyle sonrası analiz ilerleme penceresi açmaz (önceki gibi meşgul göstergesi); öbürleri içe aktarma penceresinde
        val pencere = tur != com.notauyumu.studio.arkaplan.SoyleTuru.ad && (izlenenIs == null || izlenenIs == id)
        if (tur == com.notauyumu.studio.arkaplan.SoyleTuru.ad) busy = true
        if (pencere) {
            izlenenIs = id
            importTitle = m(isBasligi(tur))
            if (importProgress == null) importProgress = 0f to m(if (tur == com.notauyumu.studio.arkaplan.OmrTuru.ad) R.string.asama_sayfalar_aciliyor else R.string.asama_basliyor)
        }
        viewModelScope.launch {
            val kuyrukta = withContext(Dispatchers.IO) {
                if (!yenidenKuyruk) com.notauyumu.studio.arkaplan.AgirIsler.kuyrugaAl(ctx, id)
                else runCatching {
                    // Süren ya da bekleyen iş varsa ona dokunulmaz; yoksa (iş kaydı kaybolduysa) yeniden kuyruğa konur
                    val bitmemis = androidx.work.WorkManager.getInstance(ctx).getWorkInfosByTag("is:$id").get().any { !it.state.isFinished }
                    bitmemis || com.notauyumu.studio.arkaplan.AgirIsler.kuyrugaAl(ctx, id)
                }.getOrDefault(false)
            }
            val son = if (kuyrukta) com.notauyumu.studio.arkaplan.AgirIsler.bekle(ctx, id) { f, l -> if (izlenenIs == id) importProgress = f to l }
            else withContext(Dispatchers.Default) {
                runCatching {
                    com.notauyumu.studio.arkaplan.AgirIsler.calistir(ctx, id) { f, l -> viewModelScope.launch(Dispatchers.Main) { if (izlenenIs == id) importProgress = f to l } }
                }.getOrElse { com.notauyumu.studio.arkaplan.AgirIsler.Son.Hata("diger", null) }
            }
            agirIsSonucu(id, son, ac || id in acilacakIsler)
        }
    }

    private fun agirIsSonucu(id: String, son: com.notauyumu.studio.arkaplan.AgirIsler.Son, ac: Boolean) {
        if (islenenIsler.containsKey(id)) return
        islenenIsler[id] = null
        acilacakIsler -= id
        val ctx = getApplication<Application>()
        if (izlenenIs == id) { izlenenIs = null; importProgress = null }
        val turAdi = com.notauyumu.studio.arkaplan.AgirIsler.bilgi(ctx, id)?.optString("tur") ?: com.notauyumu.studio.arkaplan.AgirIsler.turAdi(id)
        val tur = com.notauyumu.studio.arkaplan.AgirIsler.tur(turAdi) ?: com.notauyumu.studio.arkaplan.OmrTuru
        val baslik = com.notauyumu.studio.arkaplan.AgirIsler.baslik(ctx, id)
        if (turAdi == com.notauyumu.studio.arkaplan.SoyleTuru.ad) { viewModelScope.launch { soyleSonucu(id, son) }; return }
        if (son is com.notauyumu.studio.arkaplan.AgirIsler.Son.Hata) {
            message = when (son.kod) {
                "iptal" -> m(R.string.vazgecildi)
                "bellek_baslayamadi" -> m(R.string.bellek_azaldi_baslayamadi)
                "bellek_yetmedi" -> m(R.string.bellek_yetmedi)
                else -> son.ileti ?: m(tur.olmadiMetni, baslik ?: "")
            }
            kontrol.eserBekleniyor = false // v5 F3: eser hazırlanamadıysa Kontrol akışı da sonlanır
            com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id)
            return
        }
        son as com.notauyumu.studio.arkaplan.AgirIsler.Son.Tamam
        when (turAdi) {
            com.notauyumu.studio.arkaplan.EsleTuru.ad -> viewModelScope.launch {
                val t = withContext(Dispatchers.Default) { com.notauyumu.studio.arkaplan.EsleTuru.taslak(ctx, id) }
                withContext(Dispatchers.IO) { com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id) }
                if (t == null) { message = m(R.string.eslestirme_yapilamadi, ""); return@launch }
                if (piece?.entry?.id != t.scoreId) entries.firstOrNull { it.id == t.scoreId }?.let(::openPiece)
                kayitTaslagi = t
            }
            com.notauyumu.studio.arkaplan.PartiTuru.ad -> viewModelScope.launch { partiSonucu(id, son) }
            com.notauyumu.studio.arkaplan.AltKayitTuru.ad -> viewModelScope.launch { altKayitSonucu(id, son) }
            com.notauyumu.studio.arkaplan.PaketTuru.ad -> viewModelScope.launch { paketSonucu(id, son) }
            com.notauyumu.studio.arkaplan.KontrolTuru.ad -> kontrolIsSonucu(id, ac)
            else -> {
                // v5 F3: "PDF ya da fotoğraf ekle" / "Referans ses ekle" ile gelen eser Kontrol akışını sürdürür (eser açılmaz)
                if (kontrol.eserBekleniyor && son.eserId != null) {
                    entries = library.entries()
                    com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id)
                    entries.firstOrNull { it.id == son.eserId }?.let(kontrol::eserHazir)
                    return
                }
                // Nota okuma, kayıttan eser: eser kitaplıkta
                islenenIsler[id] = son.eserId
                entries = library.entries()
                val e = entries.firstOrNull { it.id == son.eserId }
                if (ac && e != null) { if (prepareStep != null) prepareStep = 2; openPiece(e) }
                else message = m(tur.bittiMetni, baslik ?: e?.title ?: "")
                son.tempo?.let { message = m(R.string.tempo_pdften_okundu, it.roundToInt()) }
                if (son.okunan < son.toplam) message = m(R.string.bellek_azaldi_yarim, son.okunan, son.toplam)
                com.notauyumu.studio.arkaplan.AgirIsler.temizle(ctx, id)
            }
        }
    }

}
