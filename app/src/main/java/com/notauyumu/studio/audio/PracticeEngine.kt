package com.notauyumu.studio.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import androidx.annotation.StringRes
import com.notauyumu.studio.R
import com.notauyumu.core.Arrangement
import com.notauyumu.core.BackingTrack
import com.notauyumu.core.MedianSmoother
import com.notauyumu.core.MixSettings
import com.notauyumu.core.Pitch
import com.notauyumu.core.PitchSample
import com.notauyumu.core.SynthRenderer
import com.notauyumu.core.YinDetector
import com.notauyumu.core.SynthEvent
import com.notauyumu.core.VoiceLine
import com.notauyumu.core.hoparlor.HoparlorDegerlendirici
import com.notauyumu.core.hoparlor.Kalibrasyon
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Hoparlörle söyleme (docs/GOREV-2-EK.md §2): söylenen parti ve hoparlörden çalan perdeli olaylar (eser zamanında).
 * Verilirse oturum kısa bir kalibrasyon sweep'iyle başlar ve mikrofon hedefi bilen zincirle (HoparlorDegerlendirici)
 * değerlendirilir. Kalibrasyon kulaklık algılarsa olağan zincire dönülür.
 */
/** [gercekKayit]: öbür partilerden en az biri gerçek kayıttan çalıyor (tasarlanmış sentez tınısı varsayılmaz). */
class HoparlorAyari(val parti: VoiceLine, val calan: List<SynthEvent>, val gercekKayit: Boolean = false)

/**
 * K-024: hoparlörle puanlama deneysel. Varsayılan kapalı ve arayüzde yok; kod (kalibrasyon, hedefli değerlendirme)
 * ölçüm ve deney için durur. Açıkken kulaklık takılı değilse eski hoparlör modu kullanılır.
 */
object HoparlorDeneysel { @Volatile var acik: Boolean = false }

/**
 * Mikrofon yerine ses veren kaynak (yalnız cihaz testleri: enjekte ses). [oku] 44,1 kHz tek kanal 16 bit örnekleri
 * [buf]'a yazar ve gerçek zamanda bekler; [eserZamani] o anki eser saniyesidir (çalan sesle aynı saat).
 */
fun interface MikrofonKaynagi { fun oku(buf: ShortArray, off: Int, n: Int, eserZamani: Double): Int }

/**
 * Bir çalışma oturumu: sentezlenmiş eşliği çalar, istenirse aynı anda mikrofonu dinler.
 *
 * Saat kaynağı AudioTrack'in oynatma kafasıdır; mikrofon ölçümleri bu saate göre
 * zaman damgası alır, böylece ses ve görüntü aynı zaman çizgisinde kalır.
 */
class PracticeEngine(
    private val arrangement: Arrangement,
    private val mix: MixSettings,
    private val listenToMic: Boolean,
    /** Mikrofon + çıkış gecikmesi telafisi. */
    private val latencySec: Double,
    private val backing: BackingTrack? = null,
    private val backingFrom: Double = 0.0,
    private val backingUntil: Double = Double.MAX_VALUE,
    private val hoparlor: HoparlorAyari? = null,
    /** Ek görev 3 §4: ayrı parti kayıtları (her biri kendi ses düzeyiyle). */
    private val partiKayitlari: List<BackingTrack> = emptyList(),
    /** Verilirse mikrofon yerine bu kaynak dinlenir (cihaz testi). */
    private val mikrofonKaynagi: MikrofonKaynagi? = null,
    /**
     * Görev 5 T1: hedef bilgili perde kararı (kulaklıklı ve eşliksiz söyleme). Verilirse her YIN ölçümü
     * [com.notauyumu.core.HedefliAkis.karar]'dan geçer; ölçümlerle aynı kod. Analiz hızında (22,05 kHz) kurulmalı.
     */
    private val hedefli: com.notauyumu.core.HedefliAkis? = null,
    /**
     * EK2 E4: Söyle kaydı parça parça diske yazılır (analiz hızında, eser zamanıyla); süreç ölse de o ana kadarki
     * bölüm kaybolmaz. Analiz hızında ve [HOP] bloklarıyla kurulmalı.
     */
    private val parcaliKayit: com.notauyumu.studio.arkaplan.ParcaliKayit? = null,
    /**
     * K-082 D (deneysel, varsayılan kapalı): canlı kare perdesi YIN yerine SwiftF0 akışından
     * ([com.notauyumu.core.CanliSwiftGirdi]; yalnız [hedefli] ile, kulaklıklı/eşliksiz söyleme). SwiftF0 ayrı iş
     * parçacığında koşar; mikrofon okuması beklemez. Kareler ≈ [com.notauyumu.core.CanliSwiftGirdi.gecikmeSn] geç gelir.
     */
    private val canliSwift: Boolean = false,
    /** K-131: kulaklık mikrofonu seçimi (null: Android'in seçtiği mikrofon). */
    private val mikrofonYolu: MikrofonYolu? = null,
) {
    /** K-131: kayıt başladıktan sonra gerçekte dinlenen mikrofon (bilinmiyorsa null). */
    val mikrofonTuru: MikrofonYolu.Tur? get() = mikrofonYolu?.tur

    companion object {
        const val OUT_RATE = 44100
        const val IN_RATE = 44100
        const val ANALYSIS_RATE = IN_RATE / 2
        const val WINDOW = 1024 // 22.05 kHz'te ≈46 ms
        const val HOP = 512
    }

    val samples = ConcurrentLinkedQueue<PitchSample>()

    /**
     * Görev 6 T1/T2: hedefli (kulaklıklı ya da eşliksiz) söylemede mikrofon sesi eser zamanıyla bellekte tutulur;
     * sonuç hesabında oktav şüphesi olan notalar Basic Pitch'le sınanır ([com.notauyumu.core.OktavKarari]). Cihazdan
     * çıkmaz, oturum bitince atılır.
     */
    val sesKaydi: com.notauyumu.core.ZamanliSes? = if (hedefli != null) com.notauyumu.core.ZamanliSes(ANALYSIS_RATE) else null

    /** Hata iletisinin kaynağı (strings.xml); arayüz metne çevirir. */
    @Volatile @StringRes var failure: Int? = null; private set
    @Volatile var finished = false; private set
    @Volatile private var running = false

    private var track: AudioTrack? = null
    private var playThread: Thread? = null
    private var micThread: Thread? = null
    @Volatile private var framesWritten = 0L
    @Volatile private var lastHead = 0L

    // ---- Hoparlör modu: kalibrasyon ve referans
    private val kalSr = ANALYSIS_RATE
    private val sweep: FloatArray? = if (hoparlor != null && listenToMic) Kalibrasyon.sinyal(kalSr) else null
    private val kalSn: Double = (sweep?.size ?: 0).toDouble() / kalSr
    private val refHalka = FloatArray(kalSr * 8)
    @Volatile private var refYazilan = 0L
    /** Kalibrasyon sonucu (hoparlör modunda, sweep bitince). */
    @Volatile var kalibrasyon: Kalibrasyon.Sonuc? = null; private set
    /** Arayüz için kısa durum: kalibrasyon sonucu çekirdekten metin olarak gelir ("Hazır", "Ses yüksek, biraz kıs"). */
    @Volatile var hoparlorDurumu: String? = null; private set
    /** Uygulamanın kendi durumu (strings.xml kaynağı); varsa [hoparlorDurumu]'nun önüne geçer. */
    @Volatile @StringRes var hoparlorDurumuKaynak: Int? = if (sweep != null) R.string.ses_ayarlaniyor else null; private set
    /** Ortam puan için güvenilmez (2.9): puan verilmez, canlı perde çalışma modu olarak gösterilir. */
    @Volatile var puanYok = false; private set
    /** K-023: oturum boyunca koristin sesi yankıdan yeterince güçlü değildi; puan gösterilmez. */
    val yankiBaskin: Boolean get() = degerlendirici?.puanGuvenilir == false
    /** Koristin sesi / beklenen yankı (dB, medyan); tanı kaydı için. */
    val koristYankiDb: Double? get() = degerlendirici?.koristYankiDb

    /**
     * Ses yolu oturum sırasında değişti (kulaklık takıldı/çıkarıldı, Bluetooth bağlandı): kalibrasyon artık geçersiz
     * (§2.2). Bu oturumda puan verilmez; baştan başlatınca kalibrasyon yeniden yapılır ve kulaklık yeniden algılanır.
     */
    fun yolDegisti() {
        if (!listenToMic) return
        puanYok = true
        hoparlorDurumuKaynak = R.string.ses_yolu_degisti
    }

    /** Eser zamanı (saniye). Ön sayım sırasında başlangıçtan küçüktür. */
    fun scoreTimeSec(): Double = playbackSec() - kalSn + arrangement.scoreOffsetSec

    private fun playbackSec(): Double {
        val t = track ?: return 0.0
        val head = runCatching { t.playbackHeadPosition.toLong() and 0xFFFFFFFFL }.getOrDefault(lastHead)
        lastHead = head
        return head.toDouble() / OUT_RATE
    }

    /** Android'in ham mikrofon kaynağı (konuşma işleme yok) bu cihazda var mı (2.3). */
    var ham = false

    fun start() {
        running = true
        val minBuf = AudioTrack.getMinBufferSize(OUT_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(OUT_RATE).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minBuf, 4096 * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            failure = R.string.ses_calinamadi
            finished = true
            return
        }
        track = t
        playThread = Thread({ playLoop(t) }, "nu-play").apply { start() }
        if (listenToMic) micThread = Thread({ micLoop() }, "nu-mic").apply { start() }
        if (listenToMic && canliGirdi != null) Thread({ canliLoop() }, "nu-canli").apply { start() }
    }

    /** EK2 E4: Dinle duraklatıldı mı (bildirimden, kilit ekranından ya da kulaklık çıkınca). */
    @Volatile var duraklatildi = false; private set

    /**
     * EK2 E4: Dinle'yi duraklatır (yalnız mikrofonsuz oturum). Çalma kafası durur; yazma iş parçacığı arabellek dolunca
     * bekler, [devam] edince kaldığı yerden sürer. Eser zamanı çalma kafasından geldiği için saat de durur.
     */
    fun duraklat() {
        if (listenToMic || finished) return
        val t = track ?: return
        runCatching { t.pause() }.onSuccess { duraklatildi = true }
    }

    fun devam() {
        val t = track ?: return
        if (!duraklatildi) return
        runCatching { t.play() }.onSuccess { duraklatildi = false }
    }

    fun stop() {
        running = false
        // Duraklatılmış izde bekleyen yazma, arabellek boşaltılınca döner
        if (duraklatildi) runCatching { track?.flush() }
        runCatching { playThread?.join(500) }
        runCatching { micThread?.join(500) }
        runCatching { track?.pause(); track?.flush(); track?.release() }
        track = null
    }

    private fun playLoop(t: AudioTrack) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val renderer = SynthRenderer(OUT_RATE, arrangement, mix, backing, backingFrom, backingUntil, partiKayitlari)
        val buf = FloatArray(1024)
        var more = true
        try {
            t.play()
            sweep?.let { sw ->
                // Kalibrasyon sweep'i (22,05 kHz) çıkışa iki katına örneklenerek yazılır; referansa olduğu gibi girer
                val up = FloatArray(1024)
                var i = 0
                while (i < sw.size && running) {
                    val n = minOf(512, sw.size - i)
                    for (k in 0 until n) {
                        val a = sw[i + k]; val b = if (i + k + 1 < sw.size) sw[i + k + 1] else 0f
                        up[2 * k] = a; up[2 * k + 1] = (a + b) / 2
                        refYaz(a)
                    }
                    var off = 0
                    while (off < 2 * n && running) { val w = t.write(up, off, 2 * n - off, AudioTrack.WRITE_BLOCKING); if (w < 0) throw IllegalStateException("write $w"); off += w }
                    framesWritten += 2 * n
                    i += n
                }
            }
            while (running && more) {
                more = renderer.render(buf)
                if (sweep != null) for (k in 0 until buf.size / 2) refYaz((buf[2 * k] + buf[2 * k + 1]) / 2)
                var off = 0
                while (off < buf.size && running) {
                    val w = t.write(buf, off, buf.size - off, AudioTrack.WRITE_BLOCKING)
                    if (w < 0) throw IllegalStateException("write $w")
                    off += w
                }
                framesWritten += buf.size
            }
            // Arabellekteki son seslerin çalınmasını bekle
            while (running && (t.playbackHeadPosition.toLong() and 0xFFFFFFFFL) < framesWritten - 256) Thread.sleep(15)
        } catch (e: Exception) {
            if (running) failure = R.string.ses_kesildi
        } finally {
            finished = true
        }
    }

    private fun refYaz(v: Float) { refHalka[(refYazilan % refHalka.size).toInt()] = v; refYazilan++ }
    private fun refOku(bas: Long, n: Int): FloatArray = FloatArray(n) { val j = bas + it; if (j < refYazilan && j >= refYazilan - refHalka.size) refHalka[(j % refHalka.size).toInt()] else 0f }

    private var degerlendirici: HoparlorDegerlendirici? = null
    @Volatile private var islemNs = 0L
    @Volatile private var islenenOrnek = 0L

    /** 2.8: hoparlör değerlendirmesinin işlemci yükü (işlem süresi / ses süresi; 0,05 = sesin %5'i kadar süre). */
    val islemciOrani: Double? get() = if (islenenOrnek > kalSr) islemNs / 1e9 / (islenenOrnek.toDouble() / kalSr) else null
    private val mikBirikim = ArrayList<Float>()
    private var mikSayac = 0L

    /** Hoparlör modunda bir mikrofon bloğu (22,05 kHz). Kalibrasyon bitene kadar biriktirir, sonra hedefli zincire verir. */
    private fun hoparlorBlok(blok: FloatArray): Boolean {
        val sw = sweep ?: return false
        val hp = hoparlor ?: return false
        if (kalibrasyon == null) {
            blok.forEach { mikBirikim += it }
            if (mikBirikim.size < sw.size + kalSr / 4) return true
            val kayit = mikBirikim.toFloatArray()
            val k = Kalibrasyon.coz(kayit, kalSr)
            kalibrasyon = k
            puanYok = k.puanYok
            hoparlorDurumu = k.ekranDurumu
            hoparlorDurumuKaynak = null
            if (k.kulaklik) return false
            val d = HoparlorDegerlendirici(kalSr, k, hp.parti, hp.calan, baslangicSn = arrangement.scoreOffsetSec - kalSn, hoparlorTinisi = !hp.gercekKayit)
            degerlendirici = d
            d.isle(kayit, refOku(0, kayit.size)).forEach { samples.add(it) }
            mikSayac = kayit.size.toLong()
            return true
        }
        val d = degerlendirici ?: return false
        val t0 = System.nanoTime()
        d.isle(blok, refOku(mikSayac, blok.size)).forEach { samples.add(it) }
        islemNs += System.nanoTime() - t0
        mikSayac += blok.size
        islenenOrnek += blok.size
        return true
    }

    /** K-082 D ölçümü (yalnız [canliSwift]): işlenen ses (sn), SwiftF0 işlem süresi (sn), en büyük kuyruk gecikmesi (sn). */
    @Volatile var canliSesSn = 0.0; private set
    @Volatile var canliIslemSn = 0.0; private set
    @Volatile var canliEnBuyukGecikmeSn = 0.0; private set
    val canliSabitGecikmeSn: Double get() = canliGirdi?.gecikmeSn ?: 0.0
    private val canliGirdi = if (canliSwift && hedefli != null && hoparlor == null) com.notauyumu.core.CanliSwiftGirdi(ANALYSIS_RATE, hedefli, HOP, WINDOW) else null
    private val canliKuyruk = java.util.concurrent.LinkedBlockingQueue<Pair<FloatArray, Double>>()

    /** SwiftF0 akışı mikrofon iş parçacığını bekletmesin diye ayrı iş parçacığında; kuyruk dolarsa en eski bloklar düşmez, gecikme büyür (ölçülür). */
    private fun canliLoop() {
        val g = canliGirdi ?: return
        while (running && !finished) {
            val (blok, t) = canliKuyruk.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS) ?: continue
            val t0 = System.nanoTime()
            val kareler = runCatching { g.ekle(blok, t) }.getOrElse { emptyList() }
            canliIslemSn += (System.nanoTime() - t0) / 1e9
            canliSesSn += HOP.toDouble() / ANALYSIS_RATE
            samples.addAll(kareler)
            val gec = canliKuyruk.size * HOP.toDouble() / ANALYSIS_RATE
            if (gec > canliEnBuyukGecikmeSn) canliEnBuyukGecikmeSn = gec
        }
    }

    @SuppressLint("MissingPermission") // İzin, oturum başlamadan önce arayüzde alınır.
    private fun micLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val minBuf = AudioRecord.getMinBufferSize(IN_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val enjekte = mikrofonKaynagi
        if (enjekte == null) mikrofonYolu?.hazirla()
        val rec = if (enjekte != null) null else try {
            AudioRecord(if (sweep != null && ham) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION, IN_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, 8192))
        } catch (e: Exception) { null }
        if (enjekte == null && (rec == null || rec.state != AudioRecord.STATE_INITIALIZED)) {
            failure = R.string.mikrofon_acilamadi
            rec?.release()
            mikrofonYolu?.birak()
            return
        }
        if (rec != null) mikrofonYolu?.uygula(rec)
        val yin = YinDetector(ANALYSIS_RATE, WINDOW)
        val smoother = MedianSmoother(5)
        val raw = ShortArray(HOP * 2)
        val window = FloatArray(WINDOW)
        val windowSec = WINDOW.toDouble() / ANALYSIS_RATE
        try {
            rec?.startRecording()
            if (rec != null) mikrofonYolu?.oku(rec)
            while (running && !finished) {
                var got = 0
                while (got < raw.size && running) {
                    val r = enjekte?.oku(raw, got, raw.size - got, scoreTimeSec()) ?: rec!!.read(raw, got, raw.size - got)
                    if (r <= 0) break
                    got += r
                }
                if (got < raw.size) continue
                // Kaydır + 2'ye seyrelt (44.1 → 22.05 kHz, basit alçak geçiren ortalama)
                System.arraycopy(window, HOP, window, 0, WINDOW - HOP)
                for (i in 0 until HOP) window[WINDOW - HOP + i] = (raw[2 * i] + raw[2 * i + 1]) / 65536f
                parcaliKayit?.ekle(window.copyOfRange(WINDOW - HOP, WINDOW), scoreTimeSec() - latencySec)
                if (sweep != null && hoparlorBlok(window.copyOfRange(WINDOW - HOP, WINDOW))) continue
                val yeni = window.copyOfRange(WINDOW - HOP, WINDOW)
                sesKaydi?.ekle(yeni, scoreTimeSec() - latencySec)
                if (canliGirdi != null) {
                    // K-082 D: kare perdesi SwiftF0 akışından (ayrı iş parçacığı; hedefli akış da orada, kareyle eşzamanlı beslenir)
                    canliKuyruk.offer(yeni to (scoreTimeSec() - windowSec / 2 - latencySec))
                    continue
                }
                hedefli?.ekle(yeni)
                val res = yin.detect(window)
                val midi = if (res.freq > 0 && res.confidence > 0.75) Pitch.freqToMidi(res.freq) else null
                val smoothed = smoother.push(midi)
                // Pencerenin ortası ≈ şimdi - pencere/2; bir de cihaz gecikmesi
                val t = scoreTimeSec() - windowSec / 2 - latencySec
                // K-123: pencere düzeyi (yalnız canlı renk okur)
                var e = 0.0
                for (v in window) e += v.toDouble() * v
                samples.add((hedefli?.karar(t, smoothed) ?: PitchSample(t, smoothed)).copy(duzey = kotlin.math.sqrt(e / window.size)))
            }
        } catch (e: Exception) {
            if (running) failure = R.string.mikrofon_kesildi
        } finally {
            runCatching { rec?.stop() }
            rec?.release()
            mikrofonYolu?.birak()
            parcaliKayit?.kapat() // son yarım parça da diske
        }
    }
}
